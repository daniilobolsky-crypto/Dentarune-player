package com.dentarune.player.data.lyrics

import android.os.SystemClock
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

object LyricsCircuitBreaker {
    data class HostHealth(
        val state: CircuitState = CircuitState.CLOSED,
        val consecutiveFailures: Int = 0,
        val consecutiveAuthFailures: Int = 0,
        val lastAuthFailureTrackKey: String? = null,
        val disabledUntilMs: Long = 0L,
        val probeInFlight: Boolean = false
    )

    const val MAX_CONSECUTIVE_FAILURES = 3
    const val AUTH_FAILURE_SERIES_THRESHOLD = 8
    const val COOLDOWN_MS = 45_000L

    private val healthMap = ConcurrentHashMap<String, HostHealth>()
    private val lock = Any()

    fun resolveHostKey(providerOrHost: String): String {
        val raw = providerOrHost.trim()
        if (raw.isEmpty()) return "unknown"
        if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
            runCatching {
                val host = URI(raw).host
                if (!host.isNullOrBlank()) return host.lowercase(Locale.US)
            }
        }
        return when (raw.lowercase(Locale.US)) {
            "lrclib", "lrclib get", "lrclib search", "lrclib.net" -> "lrclib.net"
            "netease", "music.163.com" -> "music.163.com"
            "qq music", "qqmusic", "c.y.qq.com", "y.qq.com" -> "c.y.qq.com"
            "kugou", "lyrics.kugou.com" -> "lyrics.kugou.com"
            "lyrics.ovh", "api.lyrics.ovh" -> "api.lyrics.ovh"
            "chartlyrics", "api.chartlyrics.com" -> "api.chartlyrics.com"
            else -> raw
        }
    }

    fun getCircuitState(providerOrHost: String, nowMs: Long = System.currentTimeMillis()): CircuitState {
        val key = resolveHostKey(providerOrHost)
        synchronized(lock) {
            val current = healthMap[key] ?: return CircuitState.CLOSED
            return when (current.state) {
                CircuitState.CLOSED -> CircuitState.CLOSED
                CircuitState.OPEN -> {
                    if (current.disabledUntilMs > 0L && nowMs >= current.disabledUntilMs) {
                        val updated = current.copy(state = CircuitState.HALF_OPEN)
                        healthMap[key] = updated
                        CircuitState.HALF_OPEN
                    } else {
                        CircuitState.OPEN
                    }
                }
                CircuitState.HALF_OPEN -> CircuitState.HALF_OPEN
            }
        }
    }

    fun getState(providerOrHost: String, nowMs: Long = System.currentTimeMillis()): CircuitState =
        getCircuitState(providerOrHost, nowMs)

    fun currentState(providerOrHost: String, nowMs: Long = System.currentTimeMillis()): CircuitState =
        getCircuitState(providerOrHost, nowMs)

    fun isOpen(providerOrHost: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        getCircuitState(providerOrHost, nowMs) == CircuitState.OPEN

    fun getStateSummary(providerOrHost: String): String {
        val key = resolveHostKey(providerOrHost)
        synchronized(lock) {
            val state = getCircuitState(key)
            val rem = getRemainingCooldownMs(key)
            val h = healthMap[key]
            return when (state) {
                CircuitState.CLOSED -> "CLOSED"
                CircuitState.OPEN -> "OPEN(${rem}ms)"
                CircuitState.HALF_OPEN -> if (h?.probeInFlight == true) "HALF_OPEN(PROBE_ACTIVE)" else "HALF_OPEN"
            }
        }
    }

    fun isAvailable(providerOrHost: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val key = resolveHostKey(providerOrHost)
        synchronized(lock) {
            val current = healthMap[key] ?: return true
            return when (current.state) {
                CircuitState.CLOSED -> true
                CircuitState.OPEN -> {
                    if (current.disabledUntilMs == 0L || nowMs >= current.disabledUntilMs) {
                        healthMap[key] = current.copy(
                            state = CircuitState.HALF_OPEN,
                            probeInFlight = false
                        )
                        true
                    } else {
                        false
                    }
                }
                CircuitState.HALF_OPEN -> !current.probeInFlight
            }
        }
    }

    fun tryAcquireRequestPermission(providerOrHost: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val key = resolveHostKey(providerOrHost)
        synchronized(lock) {
            val current = healthMap[key] ?: return true
            return when (current.state) {
                CircuitState.CLOSED -> true
                CircuitState.OPEN -> {
                    if (current.disabledUntilMs == 0L || nowMs >= current.disabledUntilMs) {
                        healthMap[key] = current.copy(
                            state = CircuitState.HALF_OPEN,
                            probeInFlight = true
                        )
                        true
                    } else {
                        false
                    }
                }
                CircuitState.HALF_OPEN -> {
                    if (!current.probeInFlight) {
                        healthMap[key] = current.copy(probeInFlight = true)
                        true
                    } else {
                        false
                    }
                }
            }
        }
    }

    fun getRemainingCooldownMs(providerOrHost: String, nowMs: Long = System.currentTimeMillis()): Long {
        val key = resolveHostKey(providerOrHost)
        synchronized(lock) {
            val state = healthMap[key] ?: return 0L
            if (state.disabledUntilMs == 0L) return 0L
            return (state.disabledUntilMs - nowMs).coerceAtLeast(0L)
        }
    }

    fun recordSuccess(providerOrHost: String) {
        val key = resolveHostKey(providerOrHost)
        synchronized(lock) {
            healthMap.remove(key)
        }
    }

    fun recordQueryNotFound(providerOrHost: String) {
        val key = resolveHostKey(providerOrHost)
        synchronized(lock) {
            val prev = healthMap[key] ?: return
            if (prev.state == CircuitState.HALF_OPEN) {
                healthMap.remove(key)
            } else if (prev.consecutiveAuthFailures > 0 || prev.probeInFlight) {
                healthMap[key] = prev.copy(
                    consecutiveAuthFailures = 0,
                    lastAuthFailureTrackKey = null,
                    probeInFlight = false
                )
            }
        }
    }

    fun recordAuthStatus(
        providerOrHost: String,
        trackKey: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val key = resolveHostKey(providerOrHost)
        val normalizedTrackKey = trackKey.trim().lowercase(Locale.US).ifEmpty { "unknown_track" }
        synchronized(lock) {
            val prev = healthMap[key] ?: HostHealth()
            val nextAuthCount = if (prev.lastAuthFailureTrackKey == normalizedTrackKey) {
                prev.consecutiveAuthFailures.coerceAtLeast(1)
            } else {
                prev.consecutiveAuthFailures + 1
            }

            return if (nextAuthCount >= AUTH_FAILURE_SERIES_THRESHOLD) {
                healthMap[key] = prev.copy(
                    state = CircuitState.OPEN,
                    consecutiveFailures = maxOf(prev.consecutiveFailures + 1, MAX_CONSECUTIVE_FAILURES),
                    consecutiveAuthFailures = nextAuthCount,
                    lastAuthFailureTrackKey = normalizedTrackKey,
                    disabledUntilMs = maxOf(prev.disabledUntilMs, nowMs + COOLDOWN_MS),
                    probeInFlight = false
                )
                true
            } else {
                healthMap[key] = prev.copy(
                    consecutiveAuthFailures = nextAuthCount,
                    lastAuthFailureTrackKey = normalizedTrackKey,
                    probeInFlight = false
                )
                false
            }
        }
    }

    fun recordAuthStatus(
        providerOrHost: String,
        trackId: Long,
        isAuthFailure: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!isAuthFailure) {
            recordQueryNotFound(providerOrHost)
            return false
        }
        return recordAuthStatus(providerOrHost, trackKey = "track_$trackId", nowMs = nowMs)
    }

    fun recordFailure(
        providerOrHost: String,
        retryAfterMs: Long = 0L,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val key = resolveHostKey(providerOrHost)
        synchronized(lock) {
            val prev = healthMap[key] ?: HostHealth()
            val nextFailures = prev.consecutiveFailures + 1
            val shouldOpen = prev.state == CircuitState.HALF_OPEN ||
                retryAfterMs > 0L ||
                nextFailures >= MAX_CONSECUTIVE_FAILURES

            val cooldownDuration = when {
                retryAfterMs > 0L -> retryAfterMs.coerceIn(1_000L, 5 * 60_000L)
                shouldOpen -> COOLDOWN_MS
                else -> 0L
            }
            val disabledUntil = if (cooldownDuration > 0L) {
                maxOf(prev.disabledUntilMs, nowMs + cooldownDuration)
            } else {
                prev.disabledUntilMs
            }
            healthMap[key] = prev.copy(
                state = if (shouldOpen) CircuitState.OPEN else CircuitState.CLOSED,
                consecutiveFailures = nextFailures,
                disabledUntilMs = disabledUntil,
                probeInFlight = false
            )
        }
    }

    fun classifyHttpStatus(statusCode: Int): HttpStatusClassification = when {
        statusCode in 200..299 -> HttpStatusClassification.SUCCESS
        statusCode == 400 || statusCode == 404 || statusCode == 410 || statusCode == 422 ->
            HttpStatusClassification.NOT_FOUND_FOR_QUERY
        statusCode == 429 || statusCode in 500..599 || statusCode < 0 ->
            HttpStatusClassification.AVAILABILITY_FAILURE
        else -> HttpStatusClassification.NOT_FOUND_FOR_QUERY
    }

    fun classifyAndRecordHttpStatus(
        providerOrHost: String,
        statusCode: Int,
        retryAfterMs: Long = 0L,
        trackKey: String = ""
    ): HttpStatusClassification {
        return when {
            statusCode in 200..299 -> {

                HttpStatusClassification.SUCCESS
            }
            statusCode == 400 || statusCode == 404 || statusCode == 410 || statusCode == 422 -> {
                recordQueryNotFound(providerOrHost)
                HttpStatusClassification.NOT_FOUND_FOR_QUERY
            }
            statusCode == 401 || statusCode == 403 -> {
                val tripped = recordAuthStatus(providerOrHost, trackKey)
                if (tripped) {
                    HttpStatusClassification.AVAILABILITY_FAILURE
                } else {
                    HttpStatusClassification.NOT_FOUND_FOR_QUERY
                }
            }
            statusCode == 429 || statusCode in 500..599 || statusCode < 0 -> {
                recordFailure(providerOrHost, retryAfterMs)
                HttpStatusClassification.AVAILABILITY_FAILURE
            }
            else -> {

                recordQueryNotFound(providerOrHost)
                HttpStatusClassification.NOT_FOUND_FOR_QUERY
            }
        }
    }

    fun releaseProbeIfInFlight(providerOrHost: String) {
        val key = resolveHostKey(providerOrHost)
        synchronized(lock) {
            val prev = healthMap[key] ?: return
            if (prev.probeInFlight) {
                healthMap[key] = prev.copy(probeInFlight = false)
            }
        }
    }

    fun resetAll() {
        synchronized(lock) {
            healthMap.clear()
        }
        LyricsHostRateLimiter.resetAll()
    }
}

internal object LyricsHttpHelper {
    private const val DEFAULT_TIMEOUT_MS = 7_500

    data class HttpResponse(
        val statusCode: Int,
        val body: String?,
        val retryAfterMs: Long = 0L,
        val networkError: String? = null,
        val elapsedMs: Long = 0L
    ) {
        val isSuccess: Boolean
            get() = networkError == null && statusCode in 200..299 && body != null

        val isQueryNotFound: Boolean
            get() = networkError == null && (statusCode == 400 || statusCode == 404 || statusCode == 410 || statusCode == 422)

        val isAuthStatus: Boolean
            get() = networkError == null && (statusCode == 401 || statusCode == 403)

        val isAvailabilityError: Boolean
            get() = networkError != null || statusCode == 429 || statusCode in 500..599 || statusCode < 0
    }

    suspend fun getResponseAwait(
        urlString: String,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = DEFAULT_TIMEOUT_MS,
        profile: LookupProfile = LookupProfile.INTERACTIVE
    ): HttpResponse {
        LyricsHostRateLimiter.acquirePermit(urlString, profile)
        return executeGet(urlString, headers, timeoutMs)
    }

    fun getResponse(
        urlString: String,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = DEFAULT_TIMEOUT_MS
    ): HttpResponse = executeGet(urlString, headers, timeoutMs)

    private fun executeGet(
        urlString: String,
        headers: Map<String, String>,
        timeoutMs: Int
    ): HttpResponse {
        val startMs = SystemClock.elapsedRealtime()
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("User-Agent", "DentarunePlayer/1.0 (Android)")
                setRequestProperty("Accept", "application/json, text/plain, */*")
                for ((k, v) in headers) {
                    setRequestProperty(k, v)
                }
            }
            val code = conn.responseCode
            val retryAfterHeader = conn.getHeaderField("Retry-After")?.trim()
            val retryAfterMs = retryAfterHeader?.toLongOrNull()?.let { it * 1000L } ?: 0L
            LyricsHostRateLimiter.onHttpResponse(urlString, code, retryAfterMs)
            val elapsed = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
            if (code in 200..299) {
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                HttpResponse(
                    statusCode = code,
                    body = text,
                    retryAfterMs = retryAfterMs,
                    elapsedMs = elapsed
                )
            } else {
                HttpResponse(
                    statusCode = code,
                    body = null,
                    retryAfterMs = retryAfterMs,
                    elapsedMs = elapsed
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val elapsed = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
            HttpResponse(
                statusCode = -1,
                body = null,
                networkError = t.javaClass.simpleName ?: "NetworkError",
                elapsedMs = elapsed
            )
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Throwable) {
            }
        }
    }

    fun get(
        urlString: String,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = DEFAULT_TIMEOUT_MS
    ): String? = getResponse(urlString, headers, timeoutMs).body
}

internal suspend fun acquireHostOrWaitInBulk(
    hostKey: String,
    providerName: String,
    profile: LookupProfile,
    query: LyricsQuery
): ProviderResult.Error? {
    if (LyricsCircuitBreaker.tryAcquireRequestPermission(hostKey)) {
        return null
    }
    val remainingMs = LyricsCircuitBreaker.getRemainingCooldownMs(hostKey)
    if (profile == LookupProfile.BULK && remainingMs in 1L..4_500L) {
        delay(remainingMs + 60L)
        if (LyricsCircuitBreaker.tryAcquireRequestPermission(hostKey)) {
            return null
        }
    }
    val updatedRemaining = LyricsCircuitBreaker.getRemainingCooldownMs(hostKey)
    LyricsSearchTraceLogger.record(
        providerName = providerName,
        host = hostKey,
        queryVariant = "${query.normalizedTitle} | ${query.normalizedArtist}",
        httpCode = 0,
        elapsedMs = 0L,
        outcome = "ERROR",
        reason = "CircuitBreakerOpen(${updatedRemaining}ms)",
        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
    )
    return ProviderResult.Error(
        reason = "CircuitBreakerOpen",
        retryAfterMs = updatedRemaining
    )
}

internal fun evaluateHttpResponseForProvider(
    resp: LyricsHttpHelper.HttpResponse,
    hostKey: String,
    providerName: String,
    variantDesc: String,
    trackKey: String
): HttpStatusClassification {
    val classification = LyricsCircuitBreaker.classifyAndRecordHttpStatus(
        providerOrHost = hostKey,
        statusCode = resp.statusCode,
        retryAfterMs = resp.retryAfterMs,
        trackKey = trackKey
    )
    if (classification != HttpStatusClassification.SUCCESS) {
        LyricsSearchTraceLogger.record(
            providerName = providerName,
            host = hostKey,
            queryVariant = variantDesc,
            httpCode = resp.statusCode,
            elapsedMs = resp.elapsedMs,
            outcome = if (classification == HttpStatusClassification.NOT_FOUND_FOR_QUERY) "NOT_FOUND" else "ERROR",
            reason = resp.networkError ?: "HTTP_${resp.statusCode}",
            circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
        )
    }
    return classification
}

class LocalFileLyricsProvider : LyricsProvider {
    override val name: String = "Local File"
    override val hostKey: String = "local.filesystem"

    override suspend fun fetch(query: LyricsQuery): LyricsCandidate? = withContext(Dispatchers.IO) {
        try {
            if (query.filePath.isBlank()) return@withContext null
            val audioFile = File(query.filePath)
            val parent = audioFile.parentFile ?: return@withContext null
            val baseName = audioFile.nameWithoutExtension

            val lrcCandidates = listOf(
                File(parent, "$baseName.lrc"),
                File(parent, "$baseName.LRC"),
                File(parent, "${query.rawTitle}.lrc")
            )
            for (file in lrcCandidates) {
                if (file.exists() && file.canRead()) {
                    val content = file.readText(Charsets.UTF_8)
                    LyricsFormatParser.parseSmart(content, query.durationMs, "Local .lrc")?.let {
                        return@withContext it.withMetadata(
                            title = query.rawTitle,
                            artist = query.rawArtist,
                            album = query.rawAlbum,
                            durationSec = query.durationSec,
                            isTrustedLocalSource = true
                        )
                    }
                }
            }

            val ttmlFile = File(parent, "$baseName.ttml")
            if (ttmlFile.exists() && ttmlFile.canRead()) {
                val content = ttmlFile.readText(Charsets.UTF_8)
                LyricsFormatParser.parseTtml(content, "Local .ttml")?.let {
                    return@withContext it.withMetadata(
                        title = query.rawTitle,
                        artist = query.rawArtist,
                        album = query.rawAlbum,
                        durationSec = query.durationSec,
                        isTrustedLocalSource = true
                    )
                }
            }

            val txtFile = File(parent, "$baseName.txt")
            if (txtFile.exists() && txtFile.canRead()) {
                val content = txtFile.readText(Charsets.UTF_8)
                LyricsFormatParser.parseSmart(content, query.durationMs, "Local .txt")?.let {
                    return@withContext it.withMetadata(
                        title = query.rawTitle,
                        artist = query.rawArtist,
                        album = query.rawAlbum,
                        durationSec = query.durationSec,
                        isTrustedLocalSource = true
                    )
                }
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    override suspend fun fetchAlternatives(
        query: LyricsQuery,
        maxResults: Int,
        profile: LookupProfile
    ): List<LyricsCandidate> = withContext(Dispatchers.IO) {
        try {
            if (query.filePath.isBlank()) return@withContext emptyList()
            val audioFile = File(query.filePath)
            val parent = audioFile.parentFile ?: return@withContext emptyList()
            val baseName = audioFile.nameWithoutExtension
            val results = mutableListOf<LyricsCandidate>()

            val lrcCandidates = listOf(
                File(parent, "$baseName.lrc"),
                File(parent, "$baseName.LRC"),
                File(parent, "${query.rawTitle}.lrc")
            ).distinctBy { it.absolutePath }
            for (file in lrcCandidates) {
                if (file.exists() && file.canRead()) {
                    val content = file.readText(Charsets.UTF_8)
                    LyricsFormatParser.parseSmart(content, query.durationMs, "Local .lrc")?.let {
                        results.add(
                            it.withMetadata(
                                title = query.rawTitle,
                                artist = query.rawArtist,
                                album = query.rawAlbum,
                                durationSec = query.durationSec,
                                isTrustedLocalSource = true
                            )
                        )
                    }
                }
            }

            val ttmlFile = File(parent, "$baseName.ttml")
            if (ttmlFile.exists() && ttmlFile.canRead()) {
                val content = ttmlFile.readText(Charsets.UTF_8)
                LyricsFormatParser.parseTtml(content, "Local .ttml")?.let {
                    results.add(
                        it.withMetadata(
                            title = query.rawTitle,
                            artist = query.rawArtist,
                            album = query.rawAlbum,
                            durationSec = query.durationSec,
                            isTrustedLocalSource = true
                        )
                    )
                }
            }

            val txtFile = File(parent, "$baseName.txt")
            if (txtFile.exists() && txtFile.canRead()) {
                val content = txtFile.readText(Charsets.UTF_8)
                LyricsFormatParser.parseSmart(content, query.durationMs, "Local .txt")?.let {
                    results.add(
                        it.withMetadata(
                            title = query.rawTitle,
                            artist = query.rawArtist,
                            album = query.rawAlbum,
                            durationSec = query.durationSec,
                            isTrustedLocalSource = true
                        )
                    )
                }
            }
            results.take(maxResults)
        } catch (_: Throwable) {
            emptyList()
        }
    }
}

internal object SearchEntryMetadataRanker {
    data class RankedEntry<T>(
        val payload: T,
        val title: String,
        val artist: String,
        val album: String,
        val durationSec: Int?,
        val evaluation: LyricsScriptDetector.MetadataEvaluation,
        val preScore: Int
    )

    fun <T> rankEntries(
        query: LyricsQuery,
        entries: List<Triple<T, Triple<String, String, String>, Int?>>,
        maxDurationDiffSec: Int = 8
    ): List<RankedEntry<T>> {
        val ranked = mutableListOf<RankedEntry<T>>()
        for ((index, item) in entries.withIndex()) {
            val (payload, meta, durSec) = item
            val (title, artist, album) = meta
            if (durSec != null && query.durationSec > 0 && abs(query.durationSec - durSec) > maxDurationDiffSec) {
                continue
            }
            val probe = LyricsCandidate(
                lines = emptyList(),
                isSynced = true,
                hasWordTiming = false,
                scriptType = LyricsScriptDetector.detectTrackScript(title, artist, album),
                sourceName = "SearchProbe",
                candidateDurationSec = durSec,
                matchedTitle = title.takeIf { it.isNotBlank() },
                matchedArtist = artist.takeIf { it.isNotBlank() },
                matchedAlbum = album.takeIf { it.isNotBlank() }
            )
            val eval = LyricsScriptDetector.evaluateMetadataMatch(query, probe)
            if (eval.isTitleRejected) continue
            if (!eval.isStrictMatch && !eval.isRelaxedMatch && !eval.isTitleOnlyMatch) continue

            val durBonus = if (durSec != null && query.durationSec > 0) {
                val diff = abs(query.durationSec - durSec)
                when {
                    diff <= 1 -> 300
                    diff <= 3 -> 200
                    diff <= 6 -> 50
                    else -> -400
                }
            } else {
                0
            }
            val stagePriority = when {
                eval.isStrictMatch -> 4_000
                eval.isRelaxedMatch -> 2_000
                eval.isTitleOnlyMatch -> 1_000
                else -> 0
            }
            val preScore = stagePriority + eval.scoreDelta + durBonus - (index * 15)
            ranked.add(
                RankedEntry(
                    payload = payload,
                    title = title,
                    artist = artist,
                    album = album,
                    durationSec = durSec,
                    evaluation = eval,
                    preScore = preScore
                )
            )
        }
        return ranked.sortedByDescending { it.preScore }
    }

    fun <T> rankEntriesForAlternatives(
        query: LyricsQuery,
        entries: List<Triple<T, Triple<String, String, String>, Int?>>
    ): List<RankedEntry<T>> {
        val ranked = mutableListOf<RankedEntry<T>>()
        for ((index, item) in entries.withIndex()) {
            val (payload, meta, durSec) = item
            val (title, artist, album) = meta
            val probe = LyricsCandidate(
                lines = List(3) { com.dentarune.player.data.model.TimedLyric(0L, "probe") },
                isSynced = true,
                hasWordTiming = false,
                scriptType = LyricsScriptDetector.detectTrackScript(title, artist, album),
                sourceName = "SearchProbe",
                candidateDurationSec = durSec,
                matchedTitle = title.takeIf { it.isNotBlank() },
                matchedArtist = artist.takeIf { it.isNotBlank() },
                matchedAlbum = album.takeIf { it.isNotBlank() }
            )
            if (!LyricsScriptDetector.isAcceptableAlternativeCandidate(query, probe)) {
                continue
            }
            val eval = LyricsScriptDetector.evaluateMetadataMatch(query, probe)
            val durBonus = if (durSec != null && query.durationSec > 0) {
                val diff = abs(query.durationSec - durSec)
                when {
                    diff <= 2 -> 350
                    diff <= 5 -> 200
                    diff <= 12 -> 50
                    diff <= 25 -> -150
                    else -> -450
                }
            } else {
                0
            }
            val stagePriority = when {
                eval.isStrictMatch -> 4_000
                eval.isRelaxedMatch -> 2_200
                eval.isTitleOnlyMatch -> 1_100
                !eval.isTitleRejected -> 300
                else -> -300
            }
            val preScore = stagePriority + eval.scoreDelta + durBonus - (index * 15)
            ranked.add(
                RankedEntry(
                    payload = payload,
                    title = title,
                    artist = artist,
                    album = album,
                    durationSec = durSec,
                    evaluation = eval,
                    preScore = preScore
                )
            )
        }
        return ranked.sortedByDescending { it.preScore }
    }
}

class LrcLibGetProvider : LyricsProvider {
    override val name: String = "LRCLIB"
    override val hostKey: String = "lrclib.net"

    override suspend fun fetch(query: LyricsQuery): LyricsCandidate? =
        (fetchResult(query, LyricsLookupContextHolder.current().profile) as? ProviderResult.Found)?.candidate

    override suspend fun fetchResult(query: LyricsQuery): ProviderResult =
        fetchResult(query, LyricsLookupContextHolder.current().profile)

    override suspend fun fetchResult(query: LyricsQuery, profile: LookupProfile): ProviderResult = withContext(Dispatchers.IO) {
        acquireHostOrWaitInBulk(hostKey, name, profile, query)?.let { return@withContext it }

        val trackKey = "${query.normalizedTitle}|${query.normalizedArtist}"
        val startElapsed = SystemClock.elapsedRealtime()
        val result = withTimeoutOrNull(profile.providerTimeoutMs) {
            var hadAvailabilityError = false
            var maxRetryAfterMs = 0L
            var lastHttpCode = 200
            val collected = mutableListOf<LyricsCandidate>()

            for (variant in query.variants.take(2)) {
                if (variant.title.isBlank() || variant.artist.isBlank()) continue
                val variantDesc = "${variant.title} | ${variant.artist}"
                val encTitle = URLEncoder.encode(variant.title, "UTF-8")
                val encArtist = URLEncoder.encode(variant.artist, "UTF-8")
                val encAlbum = URLEncoder.encode(variant.album, "UTF-8")
                val url = buildString {
                    append("https://lrclib.net/api/get?track_name=").append(encTitle)
                    append("&artist_name=").append(encArtist)
                    if (variant.album.isNotBlank()) {
                        append("&album_name=").append(encAlbum)
                    }
                    if (query.durationSec > 0) {
                        append("&duration=").append(query.durationSec)
                    }
                }

                val resp = LyricsHttpHelper.getResponseAwait(url, timeoutMs = profile.httpTimeoutMs, profile = profile)
                lastHttpCode = resp.statusCode
                when (evaluateHttpResponseForProvider(resp, hostKey, name, variantDesc, trackKey)) {
                    HttpStatusClassification.NOT_FOUND_FOR_QUERY -> continue
                    HttpStatusClassification.AVAILABILITY_FAILURE -> {
                        hadAvailabilityError = true
                        maxRetryAfterMs = maxOf(maxRetryAfterMs, resp.retryAfterMs)
                        continue
                    }
                    HttpStatusClassification.SUCCESS -> Unit
                }

                val body = resp.body ?: continue

                runCatching {
                    val json = JSONObject(body)
                    val trackName = json.optString("trackName", "").ifBlank { json.optString("name", "") }
                    val artistName = json.optString("artistName", "")
                    val albumName = json.optString("albumName", "")
                    val candDur = json.optDouble("duration", -1.0).takeIf { it > 0 }?.toInt()
                    val synced = json.optString("syncedLyrics", "")
                    if (synced.isNotBlank() && synced != "null") {
                        LyricsFormatParser.parseSmart(synced, query.durationMs, "LRCLIB", candDur)?.let { parsed ->
                            collected.add(
                                parsed.withMetadata(
                                    title = trackName,
                                    artist = artistName,
                                    album = albumName,
                                    durationSec = candDur
                                )
                            )
                        }
                    } else {
                        val plain = json.optString("plainLyrics", "")
                        if (plain.isNotBlank() && plain != "null") {
                            LyricsFormatParser.parseSmart(plain, query.durationMs, "LRCLIB", candDur)?.let { parsed ->
                                collected.add(
                                    parsed.withMetadata(
                                        title = trackName,
                                        artist = artistName,
                                        album = albumName,
                                        durationSec = candDur
                                    )
                                )
                            }
                        }
                    }
                }.onFailure {
                    LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                }

                val bestNow = LyricsScriptDetector.selectBestCandidate(query, collected)
                if (bestNow != null) {
                    LyricsCircuitBreaker.recordSuccess(hostKey)
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = variantDesc,
                        httpCode = resp.statusCode,
                        elapsedMs = resp.elapsedMs,
                        outcome = "FOUND",
                        reason = if (bestNow.isSynced) "synced" else "plain",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                    return@withTimeoutOrNull ProviderResult.Found(bestNow)
                } else {
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = variantDesc,
                        httpCode = resp.statusCode,
                        elapsedMs = resp.elapsedMs,
                        outcome = "NOT_FOUND",
                        reason = "EmptyOrMetadataMismatch",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                }
            }

            val best = LyricsScriptDetector.selectBestCandidate(query, collected)
            if (best != null) {
                LyricsCircuitBreaker.recordSuccess(hostKey)
                ProviderResult.Found(best)
            } else if (hadAvailabilityError && collected.isEmpty()) {
                ProviderResult.Error("HttpOrNetworkError($lastHttpCode)", maxRetryAfterMs)
            } else {
                LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                ProviderResult.NotFound
            }
        }
        if (result == null) {
            val elapsed = SystemClock.elapsedRealtime() - startElapsed
            LyricsCircuitBreaker.recordFailure(hostKey)
            LyricsSearchTraceLogger.record(
                providerName = name,
                host = hostKey,
                queryVariant = "${query.normalizedTitle} | ${query.normalizedArtist}",
                httpCode = -1,
                elapsedMs = elapsed,
                outcome = "ERROR",
                reason = "ProviderTimeout",
                circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
            )
            ProviderResult.Error("Timeout")
        } else {
            LyricsCircuitBreaker.releaseProbeIfInFlight(hostKey)
            result
        }
    }

    override suspend fun fetchAlternatives(
        query: LyricsQuery,
        maxResults: Int,
        profile: LookupProfile
    ): List<LyricsCandidate> {
        val single = (fetchResult(query, profile) as? ProviderResult.Found)?.candidate
        return listOfNotNull(single).take(maxResults)
    }
}

class LrcLibSearchProvider : LyricsProvider {
    override val name: String = "LRCLIB Search"
    override val hostKey: String = "lrclib.net"

    override suspend fun fetch(query: LyricsQuery): LyricsCandidate? =
        (fetchResult(query, LyricsLookupContextHolder.current().profile) as? ProviderResult.Found)?.candidate

    override suspend fun fetchResult(query: LyricsQuery): ProviderResult =
        fetchResult(query, LyricsLookupContextHolder.current().profile)

    override suspend fun fetchResult(query: LyricsQuery, profile: LookupProfile): ProviderResult = withContext(Dispatchers.IO) {
        acquireHostOrWaitInBulk(hostKey, name, profile, query)?.let { return@withContext it }

        val trackKey = "${query.normalizedTitle}|${query.normalizedArtist}"
        val startElapsed = SystemClock.elapsedRealtime()
        val result = withTimeoutOrNull(profile.providerTimeoutMs) {
            val candidates = mutableListOf<LyricsCandidate>()
            var hadAvailabilityError = false
            var maxRetryAfterMs = 0L
            var lastHttpCode = 200

            for (variant in query.variants.take(2)) {
                val q = listOf(variant.artist, variant.title).filter { it.isNotBlank() }.joinToString(" ")
                if (q.isBlank()) continue
                val encodedQ = URLEncoder.encode(q, "UTF-8")
                val resp = LyricsHttpHelper.getResponseAwait(
                    "https://lrclib.net/api/search?q=$encodedQ",
                    timeoutMs = profile.httpTimeoutMs,
                    profile = profile
                )
                lastHttpCode = resp.statusCode
                when (evaluateHttpResponseForProvider(resp, hostKey, name, q, trackKey)) {
                    HttpStatusClassification.NOT_FOUND_FOR_QUERY -> continue
                    HttpStatusClassification.AVAILABILITY_FAILURE -> {
                        hadAvailabilityError = true
                        maxRetryAfterMs = maxOf(maxRetryAfterMs, resp.retryAfterMs)
                        continue
                    }
                    HttpStatusClassification.SUCCESS -> Unit
                }

                val body = resp.body ?: continue
                runCatching {
                    val arr = JSONArray(body)
                    val limit = arr.length().coerceAtMost(10)

                    for (i in 0 until limit) {
                        val item = arr.optJSONObject(i) ?: continue
                        val trackName = item.optString("trackName", "").ifBlank { item.optString("name", "") }
                        val artistName = item.optString("artistName", "")
                        val albumName = item.optString("albumName", "")
                        val itemDur = item.optDouble("duration", -1.0).takeIf { it > 0 }?.toInt()
                        val synced = item.optString("syncedLyrics", "")
                        if (synced.isNotBlank() && synced != "null") {
                            LyricsFormatParser.parseSmart(synced, query.durationMs, "LRCLIB", itemDur)?.let { parsed ->
                                candidates.add(
                                    parsed.withMetadata(
                                        title = trackName,
                                        artist = artistName,
                                        album = albumName,
                                        durationSec = itemDur
                                    )
                                )
                            }
                        } else {
                            val plain = item.optString("plainLyrics", "")
                            if (plain.isNotBlank() && plain != "null") {
                                LyricsFormatParser.parseSmart(plain, query.durationMs, "LRCLIB", itemDur)?.let { parsed ->
                                    candidates.add(
                                        parsed.withMetadata(
                                            title = trackName,
                                            artist = artistName,
                                            album = albumName,
                                            durationSec = itemDur
                                        )
                                    )
                                }
                            }
                        }
                    }
                }.onFailure {
                    LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                }

                val hasStrictSynced = candidates.any { cand ->
                    cand.isSynced &&
                        LyricsNormalizer.isDurationAcceptable(query.durationSec, cand.candidateDurationSec, 3, cand) &&
                        LyricsScriptDetector.evaluateMetadataMatch(query, cand).isStrictMatch
                }
                if (hasStrictSynced) {
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = q,
                        httpCode = resp.statusCode,
                        elapsedMs = resp.elapsedMs,
                        outcome = "FOUND",
                        reason = "StrictSynced",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                    break
                } else {
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = q,
                        httpCode = resp.statusCode,
                        elapsedMs = resp.elapsedMs,
                        outcome = if (candidates.isNotEmpty()) "CANDIDATES(${candidates.size})" else "NOT_FOUND",
                        reason = "SearchCompleted",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                }
            }

            if (candidates.isNotEmpty()) {
                LyricsCircuitBreaker.recordSuccess(hostKey)
                val closeMatches = candidates.filter {
                    LyricsNormalizer.isDurationAcceptable(query.durationSec, it.candidateDurationSec, 6, it)
                }
                val best = LyricsScriptDetector.selectBestCandidate(query, closeMatches)
                    ?: LyricsScriptDetector.selectBestCandidate(query, candidates)
                if (best != null) ProviderResult.Found(best) else ProviderResult.NotFound
            } else if (hadAvailabilityError) {
                ProviderResult.Error("HttpOrNetworkError($lastHttpCode)", maxRetryAfterMs)
            } else {
                LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                ProviderResult.NotFound
            }
        }
        if (result == null) {
            val elapsed = SystemClock.elapsedRealtime() - startElapsed
            LyricsCircuitBreaker.recordFailure(hostKey)
            LyricsSearchTraceLogger.record(
                providerName = name,
                host = hostKey,
                queryVariant = "${query.normalizedTitle} | ${query.normalizedArtist}",
                httpCode = -1,
                elapsedMs = elapsed,
                outcome = "ERROR",
                reason = "ProviderTimeout",
                circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
            )
            ProviderResult.Error("Timeout")
        } else {
            LyricsCircuitBreaker.releaseProbeIfInFlight(hostKey)
            result
        }
    }

    override suspend fun fetchAlternatives(
        query: LyricsQuery,
        maxResults: Int,
        profile: LookupProfile
    ): List<LyricsCandidate> = withContext(Dispatchers.IO) {
        if (acquireHostOrWaitInBulk(hostKey, name, profile, query) != null) return@withContext emptyList()
        val trackKey = "${query.normalizedTitle}|${query.normalizedArtist}"
        val cap = maxResults.coerceAtLeast(10)
        val result = withTimeoutOrNull(profile.providerTimeoutMs) {
            val candidates = mutableListOf<LyricsCandidate>()
            for (variant in query.variants.take(2)) {
                val q = listOf(variant.artist, variant.title).filter { it.isNotBlank() }.joinToString(" ")
                if (q.isBlank()) continue
                val encodedQ = URLEncoder.encode(q, "UTF-8")
                val resp = LyricsHttpHelper.getResponseAwait(
                    "https://lrclib.net/api/search?q=$encodedQ",
                    timeoutMs = profile.httpTimeoutMs,
                    profile = profile
                )
                if (evaluateHttpResponseForProvider(resp, hostKey, name, q, trackKey) != HttpStatusClassification.SUCCESS) {
                    continue
                }
                val body = resp.body ?: continue
                runCatching {
                    val arr = JSONArray(body)
                    val limit = arr.length().coerceAtMost(10)
                    for (i in 0 until limit) {
                        val item = arr.optJSONObject(i) ?: continue
                        val trackName = item.optString("trackName", "").ifBlank { item.optString("name", "") }
                        val artistName = item.optString("artistName", "")
                        val albumName = item.optString("albumName", "")
                        val itemDur = item.optDouble("duration", -1.0).takeIf { it > 0 }?.toInt()
                        val synced = item.optString("syncedLyrics", "")
                        val plain = item.optString("plainLyrics", "")
                        if (synced.isNotBlank() && synced != "null") {
                            LyricsFormatParser.parseSmart(synced, query.durationMs, "LRCLIB", itemDur)?.let { parsed ->
                                val cand = parsed.withMetadata(
                                    title = trackName,
                                    artist = artistName,
                                    album = albumName,
                                    durationSec = itemDur
                                )
                                if (LyricsScriptDetector.isAcceptableAlternativeCandidate(query, cand)) {
                                    candidates.add(cand)
                                }
                            }
                        } else if (plain.isNotBlank() && plain != "null") {
                            LyricsFormatParser.parseSmart(plain, query.durationMs, "LRCLIB", itemDur)?.let { parsed ->
                                val cand = parsed.withMetadata(
                                    title = trackName,
                                    artist = artistName,
                                    album = albumName,
                                    durationSec = itemDur
                                )
                                if (LyricsScriptDetector.isAcceptableAlternativeCandidate(query, cand)) {
                                    candidates.add(cand)
                                }
                            }
                        }
                    }
                }
                LyricsSearchTraceLogger.record(
                    providerName = name,
                    host = hostKey,
                    queryVariant = q,
                    httpCode = resp.statusCode,
                    elapsedMs = resp.elapsedMs,
                    outcome = if (candidates.isNotEmpty()) "ALT_CANDIDATES(${candidates.size})" else "NOT_FOUND",
                    reason = "AlternativesSearch",
                    circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                )
                if (candidates.size >= 5) break
            }
            if (candidates.isNotEmpty()) {
                LyricsCircuitBreaker.recordSuccess(hostKey)
            }
            candidates.take(cap)
        } ?: emptyList()
        LyricsCircuitBreaker.releaseProbeIfInFlight(hostKey)
        result
    }
}

class NetEaseLyricsProvider : LyricsProvider {
    override val name: String = "NetEase"
    override val hostKey: String = "music.163.com"

    override suspend fun fetch(query: LyricsQuery): LyricsCandidate? =
        (fetchResult(query, LyricsLookupContextHolder.current().profile) as? ProviderResult.Found)?.candidate

    override suspend fun fetchResult(query: LyricsQuery): ProviderResult =
        fetchResult(query, LyricsLookupContextHolder.current().profile)

    override suspend fun fetchResult(query: LyricsQuery, profile: LookupProfile): ProviderResult = withContext(Dispatchers.IO) {
        acquireHostOrWaitInBulk(hostKey, name, profile, query)?.let { return@withContext it }

        val trackKey = "${query.normalizedTitle}|${query.normalizedArtist}"
        val startElapsed = SystemClock.elapsedRealtime()
        val result = withTimeoutOrNull(profile.providerTimeoutMs) {
            val headers = mapOf(
                "Referer" to "https://music.163.com",
                "Origin" to "https://music.163.com"
            )
            var hadAvailabilityError = false
            var maxRetryAfterMs = 0L
            var lastHttpCode = 200
            val parsedCandidates = mutableListOf<LyricsCandidate>()

            for (variant in query.variants.take(2)) {
                val keyword = listOf(variant.title, variant.artist).filter { it.isNotBlank() }.joinToString(" ")
                if (keyword.isBlank()) continue
                val encKeyword = URLEncoder.encode(keyword, "UTF-8")
                val searchUrl = "https://music.163.com/api/search/get?s=$encKeyword&type=1&offset=0&limit=8"
                val searchResp = LyricsHttpHelper.getResponseAwait(
                    searchUrl,
                    headers = headers,
                    timeoutMs = profile.httpTimeoutMs,
                    profile = profile
                )
                lastHttpCode = searchResp.statusCode
                when (evaluateHttpResponseForProvider(searchResp, hostKey, name, keyword, trackKey)) {
                    HttpStatusClassification.NOT_FOUND_FOR_QUERY -> continue
                    HttpStatusClassification.AVAILABILITY_FAILURE -> {
                        hadAvailabilityError = true
                        maxRetryAfterMs = maxOf(maxRetryAfterMs, searchResp.retryAfterMs)
                        continue
                    }
                    HttpStatusClassification.SUCCESS -> Unit
                }

                val searchBody = searchResp.body ?: continue
                val rawEntries = mutableListOf<Triple<Long, Triple<String, String, String>, Int?>>()
                var apiAvailabilityFailure = false

                runCatching {
                    val root = JSONObject(searchBody)
                    val apiCode = root.optInt("code", 200)

                    if (apiCode == 429 || apiCode in 500..599) {
                        apiAvailabilityFailure = true
                        lastHttpCode = apiCode
                        LyricsCircuitBreaker.recordFailure(hostKey)
                        LyricsHostRateLimiter.onHttpResponse(hostKey, apiCode)
                    } else if (apiCode != 200) {
                        LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                    } else {
                        val songs = root.optJSONObject("result")?.optJSONArray("songs")
                        if (songs != null && songs.length() > 0) {
                            val limit = songs.length().coerceAtMost(8)
                            for (i in 0 until limit) {
                                val song = songs.optJSONObject(i) ?: continue
                                val id = song.optLong("id", -1L)
                                if (id <= 0L) continue
                                val songTitle = song.optString("name", "")
                                val artistsArr = song.optJSONArray("artists") ?: song.optJSONArray("ar")
                                val artistNames = buildList {
                                    if (artistsArr != null) {
                                        for (aIdx in 0 until artistsArr.length()) {
                                            val aName = artistsArr.optJSONObject(aIdx)?.optString("name", "").orEmpty().trim()
                                            if (aName.isNotEmpty()) add(aName)
                                        }
                                    }
                                }.joinToString(", ")
                                val albumObj = song.optJSONObject("album") ?: song.optJSONObject("al")
                                val albumName = albumObj?.optString("name", "").orEmpty()
                                val durMs = song.optLong("duration", 0L).takeIf { it > 0L } ?: song.optLong("dt", 0L)
                                val durSec = if (durMs > 0L) (durMs / 1000L).toInt() else null
                                rawEntries.add(Triple(id, Triple(songTitle, artistNames, albumName), durSec))
                            }
                        }
                    }
                }.onFailure {
                    LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                }

                if (apiAvailabilityFailure) {
                    hadAvailabilityError = true
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = keyword,
                        httpCode = lastHttpCode,
                        elapsedMs = searchResp.elapsedMs,
                        outcome = "ERROR",
                        reason = "ApiRateOrServerError($lastHttpCode)",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                    continue
                }

                if (rawEntries.isEmpty()) {
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = keyword,
                        httpCode = searchResp.statusCode,
                        elapsedMs = searchResp.elapsedMs,
                        outcome = "NOT_FOUND",
                        reason = "NoSearchHits",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                    continue
                }

                val rankedSongs = SearchEntryMetadataRanker.rankEntries(query, rawEntries, maxDurationDiffSec = 8)
                val maxSongsToInspect = if (profile == LookupProfile.BULK) 2 else 3
                for (ranked in rankedSongs.take(maxSongsToInspect)) {
                    val songId = ranked.payload
                    val lyricUrl = "https://music.163.com/api/song/lyric?id=$songId&lv=1&kv=1&tv=-1&yv=1"
                    val lyricResp = LyricsHttpHelper.getResponseAwait(
                        lyricUrl,
                        headers = headers,
                        timeoutMs = profile.httpTimeoutMs,
                        profile = profile
                    )
                    lastHttpCode = lyricResp.statusCode
                    when (evaluateHttpResponseForProvider(lyricResp, hostKey, name, "$keyword#$songId", trackKey)) {
                        HttpStatusClassification.NOT_FOUND_FOR_QUERY -> continue
                        HttpStatusClassification.AVAILABILITY_FAILURE -> {
                            hadAvailabilityError = true
                            maxRetryAfterMs = maxOf(maxRetryAfterMs, lyricResp.retryAfterMs)
                            continue
                        }
                        HttpStatusClassification.SUCCESS -> Unit
                    }

                    val lyricBody = lyricResp.body ?: continue
                    runCatching {
                        val lyricJson = JSONObject(lyricBody)
                        val lyricCode = lyricJson.optInt("code", 200)
                        if (lyricCode == 429 || lyricCode in 500..599) {
                            hadAvailabilityError = true
                            LyricsCircuitBreaker.recordFailure(hostKey)
                            LyricsHostRateLimiter.onHttpResponse(hostKey, lyricCode)
                        } else if (lyricCode == 200) {
                            val yrcText = lyricJson.optJSONObject("yrc")?.optString("lyric", "").orEmpty()
                            var addedForSong = false
                            if (yrcText.isNotBlank()) {
                                LyricsFormatParser.parseNetEaseYrc(yrcText, name, ranked.durationSec)?.let { parsed ->
                                    parsedCandidates.add(
                                        parsed.withMetadata(
                                            title = ranked.title,
                                            artist = ranked.artist,
                                            album = ranked.album,
                                            durationSec = ranked.durationSec
                                        )
                                    )
                                    addedForSong = true
                                }
                            }
                            if (!addedForSong) {
                                val lrcText = lyricJson.optJSONObject("lrc")?.optString("lyric", "").orEmpty()
                                if (lrcText.isNotBlank()) {
                                    LyricsFormatParser.parseSmart(lrcText, query.durationMs, name, ranked.durationSec)?.let { parsed ->
                                        parsedCandidates.add(
                                            parsed.withMetadata(
                                                title = ranked.title,
                                                artist = ranked.artist,
                                                album = ranked.album,
                                                durationSec = ranked.durationSec
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }.onFailure {
                        LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                    }

                    val latest = parsedCandidates.lastOrNull()
                    if (latest != null && ranked.evaluation.isStrictMatch && latest.isSynced) {
                        val scriptMatches = !query.trackScript.isCjkOrHangul || latest.scriptType.isCjkOrHangul
                        if (scriptMatches) break
                    }
                }

                val bestFromVariant = LyricsScriptDetector.selectBestCandidate(query, parsedCandidates)
                if (bestFromVariant != null && LyricsScriptDetector.evaluateMetadataMatch(query, bestFromVariant).isStrictMatch) {
                    LyricsCircuitBreaker.recordSuccess(hostKey)
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = keyword,
                        httpCode = lastHttpCode,
                        elapsedMs = SystemClock.elapsedRealtime() - startElapsed,
                        outcome = "FOUND",
                        reason = if (bestFromVariant.hasWordTiming) "yrc_word_synced" else "synced",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                    return@withTimeoutOrNull ProviderResult.Found(bestFromVariant)
                }
            }

            val best = LyricsScriptDetector.selectBestCandidate(query, parsedCandidates)
            if (best != null) {
                LyricsCircuitBreaker.recordSuccess(hostKey)
                LyricsSearchTraceLogger.record(
                    providerName = name,
                    host = hostKey,
                    queryVariant = "${query.normalizedTitle} | ${query.normalizedArtist}",
                    httpCode = lastHttpCode,
                    elapsedMs = SystemClock.elapsedRealtime() - startElapsed,
                    outcome = "FOUND",
                    reason = "MatchedCandidate",
                    circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                )
                ProviderResult.Found(best)
            } else if (hadAvailabilityError && parsedCandidates.isEmpty()) {
                ProviderResult.Error("HttpOrNetworkError($lastHttpCode)", maxRetryAfterMs)
            } else {
                LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                ProviderResult.NotFound
            }
        }
        if (result == null) {
            val elapsed = SystemClock.elapsedRealtime() - startElapsed
            LyricsCircuitBreaker.recordFailure(hostKey)
            LyricsSearchTraceLogger.record(
                providerName = name,
                host = hostKey,
                queryVariant = "${query.normalizedTitle} | ${query.normalizedArtist}",
                httpCode = -1,
                elapsedMs = elapsed,
                outcome = "ERROR",
                reason = "ProviderTimeout",
                circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
            )
            ProviderResult.Error("Timeout")
        } else {
            LyricsCircuitBreaker.releaseProbeIfInFlight(hostKey)
            result
        }
    }

    override suspend fun fetchAlternatives(
        query: LyricsQuery,
        maxResults: Int,
        profile: LookupProfile
    ): List<LyricsCandidate> = withContext(Dispatchers.IO) {
        if (acquireHostOrWaitInBulk(hostKey, name, profile, query) != null) return@withContext emptyList()
        val trackKey = "${query.normalizedTitle}|${query.normalizedArtist}"
        val cap = maxResults.coerceIn(1, 5)
        val result = withTimeoutOrNull(profile.providerTimeoutMs) {
            val headers = mapOf(
                "Referer" to "https://music.163.com",
                "Origin" to "https://music.163.com"
            )
            val parsedCandidates = mutableListOf<LyricsCandidate>()
            for (variant in query.variants.take(1)) {
                val keyword = listOf(variant.title, variant.artist).filter { it.isNotBlank() }.joinToString(" ")
                if (keyword.isBlank()) continue
                val encKeyword = URLEncoder.encode(keyword, "UTF-8")
                val searchUrl = "https://music.163.com/api/search/get?s=$encKeyword&type=1&offset=0&limit=10"
                val searchResp = LyricsHttpHelper.getResponseAwait(
                    searchUrl,
                    headers = headers,
                    timeoutMs = profile.httpTimeoutMs,
                    profile = profile
                )
                if (evaluateHttpResponseForProvider(searchResp, hostKey, name, keyword, trackKey) != HttpStatusClassification.SUCCESS) {
                    continue
                }
                val searchBody = searchResp.body ?: continue
                val rawEntries = mutableListOf<Triple<Long, Triple<String, String, String>, Int?>>()
                runCatching {
                    val root = JSONObject(searchBody)
                    if (root.optInt("code", 200) == 200) {
                        val songs = root.optJSONObject("result")?.optJSONArray("songs")
                        if (songs != null && songs.length() > 0) {
                            val limit = songs.length().coerceAtMost(10)
                            for (i in 0 until limit) {
                                val song = songs.optJSONObject(i) ?: continue
                                val id = song.optLong("id", -1L)
                                if (id <= 0L) continue
                                val songTitle = song.optString("name", "")
                                val artistsArr = song.optJSONArray("artists") ?: song.optJSONArray("ar")
                                val artistNames = buildList {
                                    if (artistsArr != null) {
                                        for (aIdx in 0 until artistsArr.length()) {
                                            val aName = artistsArr.optJSONObject(aIdx)?.optString("name", "").orEmpty().trim()
                                            if (aName.isNotEmpty()) add(aName)
                                        }
                                    }
                                }.joinToString(", ")
                                val albumObj = song.optJSONObject("album") ?: song.optJSONObject("al")
                                val albumName = albumObj?.optString("name", "").orEmpty()
                                val durMs = song.optLong("duration", 0L).takeIf { it > 0L } ?: song.optLong("dt", 0L)
                                val durSec = if (durMs > 0L) (durMs / 1000L).toInt() else null
                                rawEntries.add(Triple(id, Triple(songTitle, artistNames, albumName), durSec))
                            }
                        }
                    }
                }
                val rankedSongs = SearchEntryMetadataRanker.rankEntriesForAlternatives(query, rawEntries)
                for (ranked in rankedSongs.take(cap)) {
                    val songId = ranked.payload
                    val lyricUrl = "https://music.163.com/api/song/lyric?id=$songId&lv=1&kv=1&tv=-1&yv=1"
                    val lyricResp = LyricsHttpHelper.getResponseAwait(
                        lyricUrl,
                        headers = headers,
                        timeoutMs = profile.httpTimeoutMs,
                        profile = profile
                    )
                    if (evaluateHttpResponseForProvider(lyricResp, hostKey, name, "$keyword#$songId", trackKey) != HttpStatusClassification.SUCCESS) {
                        continue
                    }
                    val lyricBody = lyricResp.body ?: continue
                    runCatching {
                        val lyricJson = JSONObject(lyricBody)
                        if (lyricJson.optInt("code", 200) == 200) {
                            val yrcText = lyricJson.optJSONObject("yrc")?.optString("lyric", "").orEmpty()
                            var added = false
                            if (yrcText.isNotBlank()) {
                                LyricsFormatParser.parseNetEaseYrc(yrcText, name, ranked.durationSec)?.let { parsed ->
                                    parsedCandidates.add(
                                        parsed.withMetadata(
                                            title = ranked.title,
                                            artist = ranked.artist,
                                            album = ranked.album,
                                            durationSec = ranked.durationSec
                                        )
                                    )
                                    added = true
                                }
                            }
                            if (!added) {
                                val lrcText = lyricJson.optJSONObject("lrc")?.optString("lyric", "").orEmpty()
                                if (lrcText.isNotBlank()) {
                                    LyricsFormatParser.parseSmart(lrcText, query.durationMs, name, ranked.durationSec)?.let { parsed ->
                                        parsedCandidates.add(
                                            parsed.withMetadata(
                                                title = ranked.title,
                                                artist = ranked.artist,
                                                album = ranked.album,
                                                durationSec = ranked.durationSec
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (parsedCandidates.isNotEmpty()) {
                LyricsCircuitBreaker.recordSuccess(hostKey)
            }
            parsedCandidates.take(cap)
        } ?: emptyList()
        LyricsCircuitBreaker.releaseProbeIfInFlight(hostKey)
        result
    }
}

class QqMusicLyricsProvider : LyricsProvider {
    override val name: String = "QQ Music"
    override val hostKey: String = "c.y.qq.com"

    override suspend fun fetch(query: LyricsQuery): LyricsCandidate? =
        (fetchResult(query, LyricsLookupContextHolder.current().profile) as? ProviderResult.Found)?.candidate

    override suspend fun fetchResult(query: LyricsQuery): ProviderResult =
        fetchResult(query, LyricsLookupContextHolder.current().profile)

    override suspend fun fetchResult(query: LyricsQuery, profile: LookupProfile): ProviderResult = withContext(Dispatchers.IO) {
        acquireHostOrWaitInBulk(hostKey, name, profile, query)?.let { return@withContext it }

        val trackKey = "${query.normalizedTitle}|${query.normalizedArtist}"
        val startElapsed = SystemClock.elapsedRealtime()
        val result = withTimeoutOrNull(profile.providerTimeoutMs) {
            val headers = mapOf(
                "Referer" to "https://y.qq.com/",
                "Origin" to "https://y.qq.com"
            )
            var hadAvailabilityError = false
            var maxRetryAfterMs = 0L
            var lastHttpCode = 200
            val parsedCandidates = mutableListOf<LyricsCandidate>()

            for (variant in query.variants.take(2)) {
                val keyword = listOf(variant.title, variant.artist).filter { it.isNotBlank() }.joinToString(" ")
                if (keyword.isBlank()) continue
                val encKeyword = URLEncoder.encode(keyword, "UTF-8")
                val searchUrl = "https://c.y.qq.com/soso/fcgi-bin/client_search_cp?w=$encKeyword&p=1&n=8&format=json"
                val searchResp = LyricsHttpHelper.getResponseAwait(
                    searchUrl,
                    headers = headers,
                    timeoutMs = profile.httpTimeoutMs,
                    profile = profile
                )
                lastHttpCode = searchResp.statusCode
                when (evaluateHttpResponseForProvider(searchResp, hostKey, name, keyword, trackKey)) {
                    HttpStatusClassification.NOT_FOUND_FOR_QUERY -> continue
                    HttpStatusClassification.AVAILABILITY_FAILURE -> {
                        hadAvailabilityError = true
                        maxRetryAfterMs = maxOf(maxRetryAfterMs, searchResp.retryAfterMs)
                        continue
                    }
                    HttpStatusClassification.SUCCESS -> Unit
                }

                val rawSearch = searchResp.body ?: continue
                val rawEntries = mutableListOf<Triple<String, Triple<String, String, String>, Int?>>()
                runCatching {
                    val cleanSearch = unwrapJsonp(rawSearch)
                    val searchObj = JSONObject(cleanSearch)
                    val songList = searchObj.optJSONObject("data")
                        ?.optJSONObject("song")
                        ?.optJSONArray("list")
                    if (songList != null && songList.length() > 0) {
                        val limit = songList.length().coerceAtMost(8)
                        for (i in 0 until limit) {
                            val item = songList.optJSONObject(i) ?: continue
                            val mid = item.optString("songmid", "").ifBlank { item.optString("mid", "") }
                            if (mid.isBlank()) continue
                            val songName = item.optString("songname", "").ifBlank { item.optString("name", "") }
                            val singerArr = item.optJSONArray("singer")
                            val singerNames = buildList {
                                if (singerArr != null) {
                                    for (sIdx in 0 until singerArr.length()) {
                                        val sName = singerArr.optJSONObject(sIdx)?.optString("name", "").orEmpty().trim()
                                        if (sName.isNotEmpty()) add(sName)
                                    }
                                }
                            }.joinToString(", ")
                            val albumName = item.optString("albumname", "").ifBlank {
                                item.optJSONObject("album")?.optString("name", "").orEmpty()
                            }
                            val intervalSec = item.optInt("interval", -1).takeIf { it > 0 }
                            rawEntries.add(Triple(mid, Triple(songName, singerNames, albumName), intervalSec))
                        }
                    }
                }.onFailure {
                    LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                }

                if (rawEntries.isEmpty()) {
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = keyword,
                        httpCode = searchResp.statusCode,
                        elapsedMs = searchResp.elapsedMs,
                        outcome = "NOT_FOUND",
                        reason = "NoSearchHits",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                    continue
                }

                val rankedSongs = SearchEntryMetadataRanker.rankEntries(query, rawEntries, maxDurationDiffSec = 8)
                val maxSongsToInspect = if (profile == LookupProfile.BULK) 2 else 3
                for (ranked in rankedSongs.take(maxSongsToInspect)) {
                    val songMid = ranked.payload
                    val lyricUrl = "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid=$songMid&format=json&nobase64=0"
                    val lyricResp = LyricsHttpHelper.getResponseAwait(
                        lyricUrl,
                        headers = headers,
                        timeoutMs = profile.httpTimeoutMs,
                        profile = profile
                    )
                    lastHttpCode = lyricResp.statusCode
                    when (evaluateHttpResponseForProvider(lyricResp, hostKey, name, "$keyword#$songMid", trackKey)) {
                        HttpStatusClassification.NOT_FOUND_FOR_QUERY -> continue
                        HttpStatusClassification.AVAILABILITY_FAILURE -> {
                            hadAvailabilityError = true
                            maxRetryAfterMs = maxOf(maxRetryAfterMs, lyricResp.retryAfterMs)
                            continue
                        }
                        HttpStatusClassification.SUCCESS -> Unit
                    }

                    val rawLyric = lyricResp.body ?: continue
                    var matchedStrictSynced = false
                    runCatching {
                        val lyricJson = JSONObject(unwrapJsonp(rawLyric))
                        val encodedLyric = lyricJson.optString("lyric", "")
                        if (encodedLyric.isNotBlank()) {
                            val decodedBytes = try {
                                Base64.decode(encodedLyric, Base64.DEFAULT)
                            } catch (_: IllegalArgumentException) {
                                encodedLyric.toByteArray(Charsets.UTF_8)
                            }
                            val decodedText = String(decodedBytes, Charsets.UTF_8)
                            if (decodedText.isNotBlank()) {
                                LyricsFormatParser.parseSmart(decodedText, query.durationMs, name, ranked.durationSec)?.let { parsed ->
                                    val enriched = parsed.withMetadata(
                                        title = ranked.title,
                                        artist = ranked.artist,
                                        album = ranked.album,
                                        durationSec = ranked.durationSec
                                    )
                                    parsedCandidates.add(enriched)
                                    if (ranked.evaluation.isStrictMatch && enriched.isSynced) {
                                        val scriptMatches = !query.trackScript.isCjkOrHangul || enriched.scriptType.isCjkOrHangul
                                        if (scriptMatches) matchedStrictSynced = true
                                    }
                                }
                            }
                        }
                    }.onFailure {
                        LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                    }
                    if (matchedStrictSynced) break
                }

                val bestFromVariant = LyricsScriptDetector.selectBestCandidate(query, parsedCandidates)
                if (bestFromVariant != null && LyricsScriptDetector.evaluateMetadataMatch(query, bestFromVariant).isStrictMatch) {
                    LyricsCircuitBreaker.recordSuccess(hostKey)
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = keyword,
                        httpCode = lastHttpCode,
                        elapsedMs = SystemClock.elapsedRealtime() - startElapsed,
                        outcome = "FOUND",
                        reason = "StrictMatch",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                    return@withTimeoutOrNull ProviderResult.Found(bestFromVariant)
                }
            }

            val best = LyricsScriptDetector.selectBestCandidate(query, parsedCandidates)
            if (best != null) {
                LyricsCircuitBreaker.recordSuccess(hostKey)
                LyricsSearchTraceLogger.record(
                    providerName = name,
                    host = hostKey,
                    queryVariant = "${query.normalizedTitle} | ${query.normalizedArtist}",
                    httpCode = lastHttpCode,
                    elapsedMs = SystemClock.elapsedRealtime() - startElapsed,
                    outcome = "FOUND",
                    reason = "MatchedCandidate",
                    circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                )
                ProviderResult.Found(best)
            } else if (hadAvailabilityError && parsedCandidates.isEmpty()) {
                ProviderResult.Error("HttpOrNetworkError($lastHttpCode)", maxRetryAfterMs)
            } else {
                LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                ProviderResult.NotFound
            }
        }
        if (result == null) {
            val elapsed = SystemClock.elapsedRealtime() - startElapsed
            LyricsCircuitBreaker.recordFailure(hostKey)
            LyricsSearchTraceLogger.record(
                providerName = name,
                host = hostKey,
                queryVariant = "${query.normalizedTitle} | ${query.normalizedArtist}",
                httpCode = -1,
                elapsedMs = elapsed,
                outcome = "ERROR",
                reason = "ProviderTimeout",
                circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
            )
            ProviderResult.Error("Timeout")
        } else {
            LyricsCircuitBreaker.releaseProbeIfInFlight(hostKey)
            result
        }
    }

    override suspend fun fetchAlternatives(
        query: LyricsQuery,
        maxResults: Int,
        profile: LookupProfile
    ): List<LyricsCandidate> = withContext(Dispatchers.IO) {
        if (acquireHostOrWaitInBulk(hostKey, name, profile, query) != null) return@withContext emptyList()
        val trackKey = "${query.normalizedTitle}|${query.normalizedArtist}"
        val cap = maxResults.coerceIn(1, 5)
        val result = withTimeoutOrNull(profile.providerTimeoutMs) {
            val headers = mapOf(
                "Referer" to "https://y.qq.com/",
                "Origin" to "https://y.qq.com"
            )
            val parsedCandidates = mutableListOf<LyricsCandidate>()
            for (variant in query.variants.take(1)) {
                val keyword = listOf(variant.title, variant.artist).filter { it.isNotBlank() }.joinToString(" ")
                if (keyword.isBlank()) continue
                val encKeyword = URLEncoder.encode(keyword, "UTF-8")
                val searchUrl = "https://c.y.qq.com/soso/fcgi-bin/client_search_cp?w=$encKeyword&p=1&n=10&format=json"
                val searchResp = LyricsHttpHelper.getResponseAwait(
                    searchUrl,
                    headers = headers,
                    timeoutMs = profile.httpTimeoutMs,
                    profile = profile
                )
                if (evaluateHttpResponseForProvider(searchResp, hostKey, name, keyword, trackKey) != HttpStatusClassification.SUCCESS) {
                    continue
                }
                val rawSearch = searchResp.body ?: continue
                val rawEntries = mutableListOf<Triple<String, Triple<String, String, String>, Int?>>()
                runCatching {
                    val cleanSearch = unwrapJsonp(rawSearch)
                    val searchObj = JSONObject(cleanSearch)
                    val songList = searchObj.optJSONObject("data")
                        ?.optJSONObject("song")
                        ?.optJSONArray("list")
                    if (songList != null && songList.length() > 0) {
                        val limit = songList.length().coerceAtMost(10)
                        for (i in 0 until limit) {
                            val item = songList.optJSONObject(i) ?: continue
                            val mid = item.optString("songmid", "").ifBlank { item.optString("mid", "") }
                            if (mid.isBlank()) continue
                            val songName = item.optString("songname", "").ifBlank { item.optString("name", "") }
                            val singerArr = item.optJSONArray("singer")
                            val singerNames = buildList {
                                if (singerArr != null) {
                                    for (sIdx in 0 until singerArr.length()) {
                                        val sName = singerArr.optJSONObject(sIdx)?.optString("name", "").orEmpty().trim()
                                        if (sName.isNotEmpty()) add(sName)
                                    }
                                }
                            }.joinToString(", ")
                            val albumName = item.optString("albumname", "").ifBlank {
                                item.optJSONObject("album")?.optString("name", "").orEmpty()
                            }
                            val intervalSec = item.optInt("interval", -1).takeIf { it > 0 }
                            rawEntries.add(Triple(mid, Triple(songName, singerNames, albumName), intervalSec))
                        }
                    }
                }
                val rankedSongs = SearchEntryMetadataRanker.rankEntriesForAlternatives(query, rawEntries)
                for (ranked in rankedSongs.take(cap)) {
                    val songMid = ranked.payload
                    val lyricUrl = "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid=$songMid&format=json&nobase64=0"
                    val lyricResp = LyricsHttpHelper.getResponseAwait(
                        lyricUrl,
                        headers = headers,
                        timeoutMs = profile.httpTimeoutMs,
                        profile = profile
                    )
                    if (evaluateHttpResponseForProvider(lyricResp, hostKey, name, "$keyword#$songMid", trackKey) != HttpStatusClassification.SUCCESS) {
                        continue
                    }
                    val rawLyric = lyricResp.body ?: continue
                    runCatching {
                        val lyricJson = JSONObject(unwrapJsonp(rawLyric))
                        val encodedLyric = lyricJson.optString("lyric", "")
                        if (encodedLyric.isNotBlank()) {
                            val decodedBytes = try {
                                Base64.decode(encodedLyric, Base64.DEFAULT)
                            } catch (_: IllegalArgumentException) {
                                encodedLyric.toByteArray(Charsets.UTF_8)
                            }
                            val decodedText = String(decodedBytes, Charsets.UTF_8)
                            if (decodedText.isNotBlank()) {
                                LyricsFormatParser.parseSmart(decodedText, query.durationMs, name, ranked.durationSec)?.let { parsed ->
                                    parsedCandidates.add(
                                        parsed.withMetadata(
                                            title = ranked.title,
                                            artist = ranked.artist,
                                            album = ranked.album,
                                            durationSec = ranked.durationSec
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (parsedCandidates.isNotEmpty()) {
                LyricsCircuitBreaker.recordSuccess(hostKey)
            }
            parsedCandidates.take(cap)
        } ?: emptyList()
        LyricsCircuitBreaker.releaseProbeIfInFlight(hostKey)
        result
    }

    private fun unwrapJsonp(raw: String): String {
        val trimmed = raw.trim()
        val firstBrace = trimmed.indexOf('{')
        val lastBrace = trimmed.lastIndexOf('}')
        return if (firstBrace >= 0 && lastBrace > firstBrace) {
            trimmed.substring(firstBrace, lastBrace + 1)
        } else {
            trimmed
        }
    }
}

class KugouLyricsProvider : LyricsProvider {
    override val name: String = "Kugou"
    override val hostKey: String = "lyrics.kugou.com"

    override suspend fun fetch(query: LyricsQuery): LyricsCandidate? =
        (fetchResult(query, LyricsLookupContextHolder.current().profile) as? ProviderResult.Found)?.candidate

    override suspend fun fetchResult(query: LyricsQuery): ProviderResult =
        fetchResult(query, LyricsLookupContextHolder.current().profile)

    override suspend fun fetchResult(query: LyricsQuery, profile: LookupProfile): ProviderResult = withContext(Dispatchers.IO) {
        acquireHostOrWaitInBulk(hostKey, name, profile, query)?.let { return@withContext it }

        val trackKey = "${query.normalizedTitle}|${query.normalizedArtist}"
        val startElapsed = SystemClock.elapsedRealtime()
        val result = withTimeoutOrNull(profile.providerTimeoutMs) {
            var hadAvailabilityError = false
            var maxRetryAfterMs = 0L
            var lastHttpCode = 200
            val parsedCandidates = mutableListOf<LyricsCandidate>()

            for (variant in query.variants.take(2)) {
                val keyword = listOf(variant.artist, variant.title).filter { it.isNotBlank() }.joinToString(" - ")
                if (keyword.isBlank()) continue
                val encKeyword = URLEncoder.encode(keyword, "UTF-8")
                val durMs = query.durationMs.coerceAtLeast(1_000L)
                val searchUrl = "https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&keyword=$encKeyword&duration=$durMs"
                val searchResp = LyricsHttpHelper.getResponseAwait(
                    searchUrl,
                    timeoutMs = profile.httpTimeoutMs,
                    profile = profile
                )
                lastHttpCode = searchResp.statusCode
                when (evaluateHttpResponseForProvider(searchResp, hostKey, name, keyword, trackKey)) {
                    HttpStatusClassification.NOT_FOUND_FOR_QUERY -> continue
                    HttpStatusClassification.AVAILABILITY_FAILURE -> {
                        hadAvailabilityError = true
                        maxRetryAfterMs = maxOf(maxRetryAfterMs, searchResp.retryAfterMs)
                        continue
                    }
                    HttpStatusClassification.SUCCESS -> Unit
                }

                val searchBody = searchResp.body ?: continue
                val rawEntries = mutableListOf<Triple<Pair<String, String>, Triple<String, String, String>, Int?>>()
                runCatching {
                    val searchJson = JSONObject(searchBody)
                    val candidatesArr = searchJson.optJSONArray("candidates")
                    if (candidatesArr != null && candidatesArr.length() > 0) {
                        val limit = candidatesArr.length().coerceAtMost(8)
                        for (cIdx in 0 until limit) {
                            val candObj = candidatesArr.optJSONObject(cIdx) ?: continue
                            val cId = candObj.optString("id", "")
                            val aKey = candObj.optString("accesskey", "")
                            if (cId.isBlank() || aKey.isBlank()) continue
                            val songName = candObj.optString("song", "")
                                .ifBlank { candObj.optString("SongName", "") }
                                .ifBlank { candObj.optString("soundname", "") }
                            val singerName = candObj.optString("singer", "")
                                .ifBlank { candObj.optString("SingerName", "") }
                            val albumName = candObj.optString("album_name", "")
                                .ifBlank { candObj.optString("AlbumName", "") }
                            val cDurMs = candObj.optLong("duration", 0L).takeIf { it > 0L }
                                ?: candObj.optLong("Duration", 0L)
                            val cDurSec = if (cDurMs > 0L) {
                                if (cDurMs > 1000L) (cDurMs / 1000L).toInt() else cDurMs.toInt()
                            } else {
                                null
                            }
                            rawEntries.add(Triple(cId to aKey, Triple(songName, singerName, albumName), cDurSec))
                        }
                    }
                }.onFailure {
                    LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                }

                if (rawEntries.isEmpty()) {
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = keyword,
                        httpCode = searchResp.statusCode,
                        elapsedMs = searchResp.elapsedMs,
                        outcome = "NOT_FOUND",
                        reason = "NoSearchHits",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                    continue
                }

                val rankedCandidates = SearchEntryMetadataRanker.rankEntries(query, rawEntries, maxDurationDiffSec = 8)
                val maxSongsToInspect = if (profile == LookupProfile.BULK) 2 else 3
                for (ranked in rankedCandidates.take(maxSongsToInspect)) {
                    val (candId, accessKey) = ranked.payload
                    val dlUrl = "https://lyrics.kugou.com/download?ver=1&client=pc&id=$candId&accesskey=$accessKey&fmt=lrc&charset=utf8"
                    val dlResp = LyricsHttpHelper.getResponseAwait(
                        dlUrl,
                        timeoutMs = profile.httpTimeoutMs,
                        profile = profile
                    )
                    lastHttpCode = dlResp.statusCode
                    when (evaluateHttpResponseForProvider(dlResp, hostKey, name, "$keyword#$candId", trackKey)) {
                        HttpStatusClassification.NOT_FOUND_FOR_QUERY -> continue
                        HttpStatusClassification.AVAILABILITY_FAILURE -> {
                            hadAvailabilityError = true
                            maxRetryAfterMs = maxOf(maxRetryAfterMs, dlResp.retryAfterMs)
                            continue
                        }
                        HttpStatusClassification.SUCCESS -> Unit
                    }

                    val dlBody = dlResp.body ?: continue
                    var matchedStrictSynced = false
                    runCatching {
                        val dlJson = JSONObject(dlBody)
                        val contentB64 = dlJson.optString("content", "")
                        if (contentB64.isNotBlank()) {
                            val decoded = String(Base64.decode(contentB64, Base64.DEFAULT), Charsets.UTF_8)
                            LyricsFormatParser.parseSmart(decoded, query.durationMs, name, ranked.durationSec)?.let { parsed ->
                                val enriched = parsed.withMetadata(
                                    title = ranked.title,
                                    artist = ranked.artist,
                                    album = ranked.album,
                                    durationSec = ranked.durationSec
                                )
                                parsedCandidates.add(enriched)
                                if (ranked.evaluation.isStrictMatch && enriched.isSynced) {
                                    val scriptMatches = !query.trackScript.isCjkOrHangul || enriched.scriptType.isCjkOrHangul
                                    if (scriptMatches) matchedStrictSynced = true
                                }
                            }
                        }
                    }.onFailure {
                        LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                    }
                    if (matchedStrictSynced) break
                }

                val bestFromVariant = LyricsScriptDetector.selectBestCandidate(query, parsedCandidates)
                if (bestFromVariant != null && LyricsScriptDetector.evaluateMetadataMatch(query, bestFromVariant).isStrictMatch) {
                    LyricsCircuitBreaker.recordSuccess(hostKey)
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = keyword,
                        httpCode = lastHttpCode,
                        elapsedMs = SystemClock.elapsedRealtime() - startElapsed,
                        outcome = "FOUND",
                        reason = "StrictMatch",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                    return@withTimeoutOrNull ProviderResult.Found(bestFromVariant)
                }
            }

            val best = LyricsScriptDetector.selectBestCandidate(query, parsedCandidates)
            if (best != null) {
                LyricsCircuitBreaker.recordSuccess(hostKey)
                LyricsSearchTraceLogger.record(
                    providerName = name,
                    host = hostKey,
                    queryVariant = "${query.normalizedTitle} | ${query.normalizedArtist}",
                    httpCode = lastHttpCode,
                    elapsedMs = SystemClock.elapsedRealtime() - startElapsed,
                    outcome = "FOUND",
                    reason = "MatchedCandidate",
                    circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                )
                ProviderResult.Found(best)
            } else if (hadAvailabilityError && parsedCandidates.isEmpty()) {
                ProviderResult.Error("HttpOrNetworkError($lastHttpCode)", maxRetryAfterMs)
            } else {
                LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                ProviderResult.NotFound
            }
        }
        if (result == null) {
            val elapsed = SystemClock.elapsedRealtime() - startElapsed
            LyricsCircuitBreaker.recordFailure(hostKey)
            LyricsSearchTraceLogger.record(
                providerName = name,
                host = hostKey,
                queryVariant = "${query.normalizedTitle} | ${query.normalizedArtist}",
                httpCode = -1,
                elapsedMs = elapsed,
                outcome = "ERROR",
                reason = "ProviderTimeout",
                circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
            )
            ProviderResult.Error("Timeout")
        } else {
            LyricsCircuitBreaker.releaseProbeIfInFlight(hostKey)
            result
        }
    }

    override suspend fun fetchAlternatives(
        query: LyricsQuery,
        maxResults: Int,
        profile: LookupProfile
    ): List<LyricsCandidate> = withContext(Dispatchers.IO) {
        if (acquireHostOrWaitInBulk(hostKey, name, profile, query) != null) return@withContext emptyList()
        val trackKey = "${query.normalizedTitle}|${query.normalizedArtist}"
        val cap = maxResults.coerceIn(1, 5)
        val result = withTimeoutOrNull(profile.providerTimeoutMs) {
            val parsedCandidates = mutableListOf<LyricsCandidate>()
            for (variant in query.variants.take(1)) {
                val keyword = listOf(variant.artist, variant.title).filter { it.isNotBlank() }.joinToString(" - ")
                if (keyword.isBlank()) continue
                val encKeyword = URLEncoder.encode(keyword, "UTF-8")
                val durMs = query.durationMs.coerceAtLeast(1_000L)
                val searchUrl = "https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&keyword=$encKeyword&duration=$durMs"
                val searchResp = LyricsHttpHelper.getResponseAwait(
                    searchUrl,
                    timeoutMs = profile.httpTimeoutMs,
                    profile = profile
                )
                if (evaluateHttpResponseForProvider(searchResp, hostKey, name, keyword, trackKey) != HttpStatusClassification.SUCCESS) {
                    continue
                }
                val searchBody = searchResp.body ?: continue
                val rawEntries = mutableListOf<Triple<Pair<String, String>, Triple<String, String, String>, Int?>>()
                runCatching {
                    val searchJson = JSONObject(searchBody)
                    val candidatesArr = searchJson.optJSONArray("candidates")
                    if (candidatesArr != null && candidatesArr.length() > 0) {
                        val limit = candidatesArr.length().coerceAtMost(10)
                        for (cIdx in 0 until limit) {
                            val candObj = candidatesArr.optJSONObject(cIdx) ?: continue
                            val cId = candObj.optString("id", "")
                            val aKey = candObj.optString("accesskey", "")
                            if (cId.isBlank() || aKey.isBlank()) continue
                            val songName = candObj.optString("song", "")
                                .ifBlank { candObj.optString("SongName", "") }
                                .ifBlank { candObj.optString("soundname", "") }
                            val singerName = candObj.optString("singer", "")
                                .ifBlank { candObj.optString("SingerName", "") }
                            val albumName = candObj.optString("album_name", "")
                                .ifBlank { candObj.optString("AlbumName", "") }
                            val cDurMs = candObj.optLong("duration", 0L).takeIf { it > 0L }
                                ?: candObj.optLong("Duration", 0L)
                            val cDurSec = if (cDurMs > 0L) {
                                if (cDurMs > 1000L) (cDurMs / 1000L).toInt() else cDurMs.toInt()
                            } else {
                                null
                            }
                            rawEntries.add(Triple(cId to aKey, Triple(songName, singerName, albumName), cDurSec))
                        }
                    }
                }
                val rankedCandidates = SearchEntryMetadataRanker.rankEntriesForAlternatives(query, rawEntries)
                for (ranked in rankedCandidates.take(cap)) {
                    val (candId, accessKey) = ranked.payload
                    val dlUrl = "https://lyrics.kugou.com/download?ver=1&client=pc&id=$candId&accesskey=$accessKey&fmt=lrc&charset=utf8"
                    val dlResp = LyricsHttpHelper.getResponseAwait(
                        dlUrl,
                        timeoutMs = profile.httpTimeoutMs,
                        profile = profile
                    )
                    if (evaluateHttpResponseForProvider(dlResp, hostKey, name, "$keyword#$candId", trackKey) != HttpStatusClassification.SUCCESS) {
                        continue
                    }
                    val dlBody = dlResp.body ?: continue
                    runCatching {
                        val dlJson = JSONObject(dlBody)
                        val contentB64 = dlJson.optString("content", "")
                        if (contentB64.isNotBlank()) {
                            val decoded = String(Base64.decode(contentB64, Base64.DEFAULT), Charsets.UTF_8)
                            LyricsFormatParser.parseSmart(decoded, query.durationMs, name, ranked.durationSec)?.let { parsed ->
                                parsedCandidates.add(
                                    parsed.withMetadata(
                                        title = ranked.title,
                                        artist = ranked.artist,
                                        album = ranked.album,
                                        durationSec = ranked.durationSec
                                    )
                                )
                            }
                        }
                    }
                }
            }
            if (parsedCandidates.isNotEmpty()) {
                LyricsCircuitBreaker.recordSuccess(hostKey)
            }
            parsedCandidates.take(cap)
        } ?: emptyList()
        LyricsCircuitBreaker.releaseProbeIfInFlight(hostKey)
        result
    }
}

class LyricsOvhProvider : LyricsProvider {
    override val name: String = "Lyrics.ovh"
    override val hostKey: String = "api.lyrics.ovh"

    override suspend fun fetch(query: LyricsQuery): LyricsCandidate? =
        (fetchResult(query, LyricsLookupContextHolder.current().profile) as? ProviderResult.Found)?.candidate

    override suspend fun fetchResult(query: LyricsQuery): ProviderResult =
        fetchResult(query, LyricsLookupContextHolder.current().profile)

    override suspend fun fetchResult(query: LyricsQuery, profile: LookupProfile): ProviderResult = withContext(Dispatchers.IO) {
        acquireHostOrWaitInBulk(hostKey, name, profile, query)?.let { return@withContext it }

        val trackKey = "${query.normalizedTitle}|${query.normalizedArtist}"
        val startElapsed = SystemClock.elapsedRealtime()
        val result = withTimeoutOrNull(profile.providerTimeoutMs) {
            var hadAvailabilityError = false
            var maxRetryAfterMs = 0L
            var lastHttpCode = 200

            for (variant in query.variants.take(2)) {
                if (variant.artist.isBlank() || variant.title.isBlank()) continue
                val variantDesc = "${variant.title} | ${variant.artist}"
                val encArtist = URLEncoder.encode(variant.artist, "UTF-8").replace("+", "%20")
                val encTitle = URLEncoder.encode(variant.title, "UTF-8").replace("+", "%20")
                val resp = LyricsHttpHelper.getResponseAwait(
                    "https://api.lyrics.ovh/v1/$encArtist/$encTitle",
                    timeoutMs = profile.httpTimeoutMs,
                    profile = profile
                )
                lastHttpCode = resp.statusCode
                when (evaluateHttpResponseForProvider(resp, hostKey, name, variantDesc, trackKey)) {
                    HttpStatusClassification.NOT_FOUND_FOR_QUERY -> continue
                    HttpStatusClassification.AVAILABILITY_FAILURE -> {
                        hadAvailabilityError = true
                        maxRetryAfterMs = maxOf(maxRetryAfterMs, resp.retryAfterMs)
                        continue
                    }
                    HttpStatusClassification.SUCCESS -> Unit
                }

                val body = resp.body ?: continue
                var matchedCandidate: LyricsCandidate? = null
                runCatching {
                    val json = JSONObject(body)
                    val raw = json.optString("lyrics", "")
                    if (raw.isNotBlank()) {
                        LyricsFormatParser.parseSmart(raw, query.durationMs, name)?.let { parsed ->
                            val enriched = parsed.withMetadata(
                                title = variant.title,
                                artist = variant.artist,
                                isExactQueryMatch = true
                            )
                            if (LyricsScriptDetector.isMetadataAcceptable(query, enriched)) {
                                matchedCandidate = enriched
                            }
                        }
                    }
                }.onFailure {
                    LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                }

                if (matchedCandidate != null) {
                    LyricsCircuitBreaker.recordSuccess(hostKey)
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = variantDesc,
                        httpCode = resp.statusCode,
                        elapsedMs = resp.elapsedMs,
                        outcome = "FOUND",
                        reason = "plain",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                    return@withTimeoutOrNull ProviderResult.Found(matchedCandidate!!)
                } else {
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = variantDesc,
                        httpCode = resp.statusCode,
                        elapsedMs = resp.elapsedMs,
                        outcome = "NOT_FOUND",
                        reason = "EmptyOrRejected",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                }
            }

            if (hadAvailabilityError) {
                ProviderResult.Error("HttpOrNetworkError($lastHttpCode)", maxRetryAfterMs)
            } else {
                LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                ProviderResult.NotFound
            }
        }
        if (result == null) {
            val elapsed = SystemClock.elapsedRealtime() - startElapsed
            LyricsCircuitBreaker.recordFailure(hostKey)
            LyricsSearchTraceLogger.record(
                providerName = name,
                host = hostKey,
                queryVariant = "${query.normalizedTitle} | ${query.normalizedArtist}",
                httpCode = -1,
                elapsedMs = elapsed,
                outcome = "ERROR",
                reason = "ProviderTimeout",
                circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
            )
            ProviderResult.Error("Timeout")
        } else {
            LyricsCircuitBreaker.releaseProbeIfInFlight(hostKey)
            result
        }
    }

    override suspend fun fetchAlternatives(
        query: LyricsQuery,
        maxResults: Int,
        profile: LookupProfile
    ): List<LyricsCandidate> {
        val single = (fetchResult(query, profile) as? ProviderResult.Found)?.candidate
        return listOfNotNull(single).take(maxResults)
    }
}

class ChartLyricsProvider : LyricsProvider {
    override val name: String = "ChartLyrics"
    override val hostKey: String = "api.chartlyrics.com"

    override suspend fun fetch(query: LyricsQuery): LyricsCandidate? =
        (fetchResult(query, LyricsLookupContextHolder.current().profile) as? ProviderResult.Found)?.candidate

    override suspend fun fetchResult(query: LyricsQuery): ProviderResult =
        fetchResult(query, LyricsLookupContextHolder.current().profile)

    override suspend fun fetchResult(query: LyricsQuery, profile: LookupProfile): ProviderResult = withContext(Dispatchers.IO) {
        acquireHostOrWaitInBulk(hostKey, name, profile, query)?.let { return@withContext it }

        val trackKey = "${query.normalizedTitle}|${query.normalizedArtist}"
        val startElapsed = SystemClock.elapsedRealtime()
        val result = withTimeoutOrNull(profile.providerTimeoutMs) {
            var hadAvailabilityError = false
            var maxRetryAfterMs = 0L
            var lastHttpCode = 200

            for (variant in query.variants.take(2)) {
                if (variant.artist.isBlank() || variant.title.isBlank()) continue
                val variantDesc = "${variant.title} | ${variant.artist}"
                val encArtist = URLEncoder.encode(variant.artist, "UTF-8")
                val encTitle = URLEncoder.encode(variant.title, "UTF-8")
                val url = "http://api.chartlyrics.com/apiv1.asmx/SearchLyricDirect?artist=$encArtist&song=$encTitle"
                val resp = LyricsHttpHelper.getResponseAwait(
                    url,
                    timeoutMs = profile.httpTimeoutMs,
                    profile = profile
                )
                lastHttpCode = resp.statusCode
                when (evaluateHttpResponseForProvider(resp, hostKey, name, variantDesc, trackKey)) {
                    HttpStatusClassification.NOT_FOUND_FOR_QUERY -> continue
                    HttpStatusClassification.AVAILABILITY_FAILURE -> {
                        hadAvailabilityError = true
                        maxRetryAfterMs = maxOf(maxRetryAfterMs, resp.retryAfterMs)
                        continue
                    }
                    HttpStatusClassification.SUCCESS -> Unit
                }

                val xml = resp.body ?: continue
                var matchedCandidate: LyricsCandidate? = null
                runCatching {
                    val startTag = "<Lyric>"
                    val endTag = "</Lyric>"
                    val sIdx = xml.indexOf(startTag)
                    val eIdx = xml.indexOf(endTag)
                    if (sIdx != -1 && eIdx > sIdx) {
                        val rawLyric = xml.substring(sIdx + startTag.length, eIdx)
                            .replace("&amp;", "&")
                            .replace("&quot;", "\"")
                            .replace("&#39;", "'")
                            .trim()
                        val xmlSong = extractXmlTag(xml, "LyricSong").ifBlank { variant.title }
                        val xmlArtist = extractXmlTag(xml, "LyricArtist").ifBlank { variant.artist }
                        if (rawLyric.length > 25) {
                            LyricsFormatParser.parseSmart(rawLyric, query.durationMs, name)?.let { parsed ->
                                val enriched = parsed.withMetadata(
                                    title = xmlSong,
                                    artist = xmlArtist,
                                    isExactQueryMatch = true
                                )
                                if (LyricsScriptDetector.isMetadataAcceptable(query, enriched)) {
                                    matchedCandidate = enriched
                                }
                            }
                        }
                    }
                }.onFailure {
                    LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                }

                if (matchedCandidate != null) {
                    LyricsCircuitBreaker.recordSuccess(hostKey)
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = variantDesc,
                        httpCode = resp.statusCode,
                        elapsedMs = resp.elapsedMs,
                        outcome = "FOUND",
                        reason = "plain",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                    return@withTimeoutOrNull ProviderResult.Found(matchedCandidate!!)
                } else {
                    LyricsSearchTraceLogger.record(
                        providerName = name,
                        host = hostKey,
                        queryVariant = variantDesc,
                        httpCode = resp.statusCode,
                        elapsedMs = resp.elapsedMs,
                        outcome = "NOT_FOUND",
                        reason = "EmptyOrRejected",
                        circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
                    )
                }
            }

            if (hadAvailabilityError) {
                ProviderResult.Error("HttpOrNetworkError($lastHttpCode)", maxRetryAfterMs)
            } else {
                LyricsCircuitBreaker.recordQueryNotFound(hostKey)
                ProviderResult.NotFound
            }
        }
        if (result == null) {
            val elapsed = SystemClock.elapsedRealtime() - startElapsed
            LyricsCircuitBreaker.recordFailure(hostKey)
            LyricsSearchTraceLogger.record(
                providerName = name,
                host = hostKey,
                queryVariant = "${query.normalizedTitle} | ${query.normalizedArtist}",
                httpCode = -1,
                elapsedMs = elapsed,
                outcome = "ERROR",
                reason = "ProviderTimeout",
                circuitState = LyricsCircuitBreaker.getStateSummary(hostKey)
            )
            ProviderResult.Error("Timeout")
        } else {
            LyricsCircuitBreaker.releaseProbeIfInFlight(hostKey)
            result
        }
    }

    override suspend fun fetchAlternatives(
        query: LyricsQuery,
        maxResults: Int,
        profile: LookupProfile
    ): List<LyricsCandidate> {
        val single = (fetchResult(query, profile) as? ProviderResult.Found)?.candidate
        return listOfNotNull(single).take(maxResults)
    }

    private fun extractXmlTag(xml: String, tagName: String): String {
        val open = "<$tagName>"
        val close = "</$tagName>"
        val s = xml.indexOf(open)
        val e = xml.indexOf(close)
        if (s == -1 || e <= s) return ""
        return xml.substring(s + open.length, e)
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .trim()
    }
}
