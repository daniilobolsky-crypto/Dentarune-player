package com.dentarune.player.data.lyrics

import android.util.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min
import kotlin.random.Random

enum class LookupProfile(
    val trackBudgetMs: Long,
    val batchTimeoutMs: Long,
    val providerTimeoutMs: Long,
    val httpTimeoutMs: Int,
    val maxConcurrentProviders: Int
) {
    INTERACTIVE(
        trackBudgetMs = 12_000L,
        batchTimeoutMs = 10_500L,
        providerTimeoutMs = 9_500L,
        httpTimeoutMs = 7_500,
        maxConcurrentProviders = 3
    ),
    BULK(
        trackBudgetMs = 22_000L,
        batchTimeoutMs = 14_000L,
        providerTimeoutMs = 11_000L,
        httpTimeoutMs = 7_500,
        maxConcurrentProviders = 2
    )
}

enum class CircuitState {
    CLOSED,
    OPEN,
    HALF_OPEN
}

enum class HttpStatusClassification {

    SUCCESS,

    NOT_FOUND_FOR_QUERY,

    AVAILABILITY_FAILURE
}

object LyricsHostRateLimiter {
    private const val MAX_TOKENS = 2.5
    private const val REFILL_TOKENS_PER_SEC = 2.5
    private const val BASE_429_BACKOFF_MS = 2_000L
    private const val MAX_429_BACKOFF_MS = 60_000L

    private class HostBucket {
        var tokens: Double = MAX_TOKENS
        var lastRefillMs: Long = nowMs()
        var blockedUntilMs: Long = 0L
        var consecutive429Count: Int = 0
    }

    private val buckets = ConcurrentHashMap<String, HostBucket>()

    @Volatile
    var enabled: Boolean = true

    private fun nowMs(): Long = System.currentTimeMillis()

    fun extractHost(urlOrHost: String): String {
        val trimmed = urlOrHost.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            runCatching {
                val host = URI(trimmed).host
                if (!host.isNullOrBlank()) return host.lowercase(Locale.US)
            }
        }
        return LyricsCircuitBreaker.resolveHostKey(trimmed)
    }

    suspend fun acquirePermit(urlOrHost: String, profile: LookupProfile = LookupProfile.BULK) {
        if (!enabled) return
        val host = extractHost(urlOrHost)
        val bucket = buckets.getOrPut(host) { HostBucket() }

        val waitMs: Long = synchronized(bucket) {
            val now = nowMs()
            val effectiveStart = maxOf(now, bucket.blockedUntilMs)
            val elapsedSec = ((now - bucket.lastRefillMs).coerceAtLeast(0L)).toDouble() / 1000.0
            if (elapsedSec > 0.0) {
                bucket.tokens = min(MAX_TOKENS, bucket.tokens + elapsedSec * REFILL_TOKENS_PER_SEC)
                bucket.lastRefillMs = now
            }

            val cost = if (profile == LookupProfile.INTERACTIVE) 0.75 else 1.0
            if (bucket.tokens >= cost && now >= bucket.blockedUntilMs) {
                bucket.tokens -= cost
                0L
            } else {
                val deficit = (cost - bucket.tokens).coerceAtLeast(0.0)
                val tokenWaitMs = ((deficit / REFILL_TOKENS_PER_SEC) * 1000.0).toLong()
                val blockWaitMs = (bucket.blockedUntilMs - now).coerceAtLeast(0L)
                val totalWait = maxOf(tokenWaitMs, blockWaitMs)
                bucket.tokens = (bucket.tokens - cost).coerceAtLeast(-MAX_TOKENS)
                bucket.lastRefillMs = effectiveStart
                totalWait
            }
        }

        if (waitMs > 0L) {
            delay(waitMs.coerceAtMost(MAX_429_BACKOFF_MS))
        }
    }

    fun onHttpResponse(urlOrHost: String, statusCode: Int, retryAfterMs: Long = 0L) {
        val host = extractHost(urlOrHost)
        val bucket = buckets.getOrPut(host) { HostBucket() }
        synchronized(bucket) {
            val now = nowMs()
            if (statusCode == 429) {
                bucket.consecutive429Count += 1
                val shift = (bucket.consecutive429Count - 1).coerceIn(0, 5)
                val expBackoff = (BASE_429_BACKOFF_MS * (1L shl shift)).coerceAtMost(MAX_429_BACKOFF_MS)
                val jitter = Random.nextLong(100L, 750L)
                val pauseMs = maxOf(retryAfterMs, expBackoff + jitter).coerceAtMost(MAX_429_BACKOFF_MS)
                bucket.blockedUntilMs = maxOf(bucket.blockedUntilMs, now + pauseMs)
                bucket.tokens = 0.0
            } else if (statusCode in 200..499) {
                bucket.consecutive429Count = 0
                if (retryAfterMs > 0L) {
                    bucket.blockedUntilMs = maxOf(bucket.blockedUntilMs, now + retryAfterMs.coerceAtMost(MAX_429_BACKOFF_MS))
                }
            } else if (retryAfterMs > 0L) {
                bucket.blockedUntilMs = maxOf(bucket.blockedUntilMs, now + retryAfterMs.coerceAtMost(MAX_429_BACKOFF_MS))
            }
        }
    }

    fun resetAll() {
        buckets.clear()
    }
}

data class LyricsTraceEntry(
    val timestampMs: Long,
    val trackId: Long,
    val trackTitle: String,
    val trackArtist: String,
    val profile: String,
    val providerName: String,
    val host: String,
    val queryVariant: String,
    val httpCode: Int,
    val elapsedMs: Long,
    val outcome: String,
    val reason: String,
    val circuitState: String
) {
    val hostKey: String get() = host
    val durationMs: Long get() = elapsedMs
    val breakerState: String get() = circuitState

    fun formatLogLine(): String {
        val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(timestampMs))
        val httpStr = when {
            httpCode > 0 -> "HTTP $httpCode"
            httpCode == 0 -> "LOCAL/SKIP"
            else -> "NET_ERR"
        }
        val reasonSuffix = if (reason.isNotBlank()) " ($reason)" else ""
        return "[$timeFmt] [$profile] #$trackId \"$trackTitle - $trackArtist\" | $providerName ($host) | q=\"$queryVariant\" | $httpStr | ${elapsedMs}ms | $outcome$reasonSuffix | CB=$circuitState"
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("timestampMs", timestampMs)
        put("trackId", trackId)
        put("trackTitle", trackTitle)
        put("trackArtist", trackArtist)
        put("profile", profile)
        put("providerName", providerName)
        put("host", host)
        put("queryVariant", queryVariant)
        put("httpCode", httpCode)
        put("elapsedMs", elapsedMs)
        put("outcome", outcome)
        put("reason", reason)
        put("circuitState", circuitState)
    }

    companion object {
        fun fromJson(obj: JSONObject): LyricsTraceEntry = LyricsTraceEntry(
            timestampMs = obj.optLong("timestampMs", System.currentTimeMillis()),
            trackId = obj.optLong("trackId", -1L),
            trackTitle = obj.optString("trackTitle", ""),
            trackArtist = obj.optString("trackArtist", ""),
            profile = obj.optString("profile", "INTERACTIVE"),
            providerName = obj.optString("providerName", ""),
            host = obj.optString("host", ""),
            queryVariant = obj.optString("queryVariant", ""),
            httpCode = obj.optInt("httpCode", 0),
            elapsedMs = obj.optLong("elapsedMs", 0L),
            outcome = obj.optString("outcome", ""),
            reason = obj.optString("reason", ""),
            circuitState = obj.optString("circuitState", "CLOSED")
        )
    }
}

object LyricsLookupContextHolder {
    data class ActiveLookupContext(
        val trackId: Long = -1L,
        val trackTitle: String = "",
        val trackArtist: String = "",
        val profile: LookupProfile = LookupProfile.INTERACTIVE,
        val profileLabel: String = profile.name
    )

    private val threadLocal = ThreadLocal<ActiveLookupContext>()

    @Volatile
    private var fallbackContext: ActiveLookupContext = ActiveLookupContext()

    fun current(): ActiveLookupContext = threadLocal.get() ?: fallbackContext

    fun set(ctx: ActiveLookupContext) {
        threadLocal.set(ctx)
        fallbackContext = ctx
    }

    fun set(
        trackId: Long,
        trackTitle: String,
        trackArtist: String,
        profile: LookupProfile,
        profileLabel: String = profile.name
    ) {
        set(
            ActiveLookupContext(
                trackId = trackId,
                trackTitle = trackTitle,
                trackArtist = trackArtist,
                profile = profile,
                profileLabel = profileLabel
            )
        )
    }

    fun clear() {
        threadLocal.remove()
    }
}

object LyricsSearchTraceLogger {
    private const val TAG = "LyricsTrace"
    const val MAX_ENTRIES = 500
    private const val TRACE_FILE_NAME = "lyrics_search_trace_log.json"

    private val lock = Any()
    private val fileWriteLock = Any()
    private val ringBuffer = ArrayDeque<LyricsTraceEntry>(MAX_ENTRIES + 16)
    private val _entriesFlow = MutableStateFlow<List<LyricsTraceEntry>>(emptyList())
    val entriesFlow: StateFlow<List<LyricsTraceEntry>> = _entriesFlow.asStateFlow()
    val entries: StateFlow<List<LyricsTraceEntry>> get() = entriesFlow
    private val totalRequestCounter = java.util.concurrent.atomic.AtomicLong(0L)

    @Volatile
    private var storageDir: File? = null

    fun getTotalRequestCount(): Long = totalRequestCounter.get()

    fun init(filesDir: File) {
        if (storageDir == null) {
            synchronized(lock) {
                if (storageDir == null) {
                    storageDir = filesDir
                    loadFromDiskLocked(File(filesDir, TRACE_FILE_NAME))
                }
            }
        }
    }

    fun record(
        providerName: String,
        host: String,
        queryVariant: String,
        httpCode: Int,
        elapsedMs: Long,
        outcome: String,
        reason: String = "",
        circuitState: String = LyricsCircuitBreaker.getStateSummary(host),
        trackIdOverride: Long? = null,
        trackTitleOverride: String? = null,
        trackArtistOverride: String? = null,
        profileOverride: String? = null
    ) {
        if (outcome != "RUN_SUMMARY" && outcome != "MANUAL_SELECTION") {
            totalRequestCounter.incrementAndGet()
        }
        val ctx = LyricsLookupContextHolder.current()
        val entry = LyricsTraceEntry(
            timestampMs = System.currentTimeMillis(),
            trackId = trackIdOverride ?: ctx.trackId,
            trackTitle = trackTitleOverride ?: ctx.trackTitle,
            trackArtist = trackArtistOverride ?: ctx.trackArtist,
            profile = profileOverride ?: ctx.profileLabel,
            providerName = providerName,
            host = host,
            queryVariant = queryVariant,
            httpCode = httpCode,
            elapsedMs = elapsedMs.coerceAtLeast(0L),
            outcome = outcome,
            reason = reason,
            circuitState = circuitState
        )

        runCatching {
            Log.d(TAG, entry.formatLogLine())
        }

        val snapshot: List<LyricsTraceEntry>
        val jsonTextToWrite: String?
        synchronized(lock) {
            if (ringBuffer.size >= MAX_ENTRIES) {
                ringBuffer.removeFirst()
            }
            ringBuffer.addLast(entry)
            snapshot = ringBuffer.toList().asReversed()
            _entriesFlow.value = snapshot
            jsonTextToWrite = if (storageDir != null) {
                JSONArray().apply {
                    for (item in ringBuffer) put(item.toJson())
                }.toString()
            } else null
        }
        val dir = storageDir
        if (dir != null && jsonTextToWrite != null) {
            synchronized(fileWriteLock) {
                runCatching {
                    File(dir, TRACE_FILE_NAME).writeText(jsonTextToWrite, Charsets.UTF_8)
                }
            }
        }
    }

    fun recordManualSelection(
        trackId: Long,
        trackTitle: String,
        trackArtist: String,
        sourceName: String,
        action: String
    ) {
        record(
            providerName = sourceName.ifBlank { "Manual" },
            host = "user.manual",
            queryVariant = "$trackTitle | $trackArtist",
            httpCode = 0,
            elapsedMs = 0L,
            outcome = "MANUAL_SELECTION",
            reason = "manual=true, action=$action, source=$sourceName",
            circuitState = "PINNED",
            trackIdOverride = trackId,
            trackTitleOverride = trackTitle,
            trackArtistOverride = trackArtist,
            profileOverride = "MANUAL"
        )
    }

    fun recordRunSummary(
        mode: String,
        tracksChecked: Int,
        requestsCount: Int,
        durationMs: Long,
        stopReasonCode: String
    ) {
        val durationSec = (durationMs / 1000L).toInt().coerceAtLeast(0)
        record(
            providerName = "RUN_SUMMARY",
            host = mode,
            queryVariant = "tracks=$tracksChecked, reqs=$requestsCount, ${durationSec}s",
            httpCode = tracksChecked,
            elapsedMs = durationMs.coerceAtLeast(0L),
            outcome = "RUN_SUMMARY",
            reason = stopReasonCode,
            circuitState = "reqs=$requestsCount",
            trackIdOverride = -100L,
            trackTitleOverride = "tracks=$tracksChecked, reqs=$requestsCount, ${durationSec}s",
            trackArtistOverride = mode,
            profileOverride = mode
        )
    }

    fun record(
        trackId: Long,
        trackTitle: String,
        profile: String,
        providerName: String,
        hostKey: String,
        queryVariant: String,
        httpCode: Int?,
        durationMs: Long,
        outcome: String,
        reason: String,
        breakerState: CircuitState
    ) {
        record(
            providerName = providerName,
            host = hostKey,
            queryVariant = queryVariant,
            httpCode = httpCode ?: 0,
            elapsedMs = durationMs,
            outcome = outcome,
            reason = reason,
            circuitState = breakerState.name,
            trackIdOverride = trackId,
            trackTitleOverride = trackTitle,
            profileOverride = profile
        )
    }

    fun logAttempt(
        providerName: String,
        hostKey: String,
        queryVariant: String,
        httpCode: Int?,
        elapsedMs: Long,
        outcome: String,
        reason: String = "",
        circuitState: String = LyricsCircuitBreaker.getStateSummary(hostKey)
    ) {
        record(
            providerName = providerName,
            host = hostKey,
            queryVariant = queryVariant,
            httpCode = httpCode ?: 0,
            elapsedMs = elapsedMs,
            outcome = outcome,
            reason = reason,
            circuitState = circuitState
        )
    }

    fun getEntries(): List<LyricsTraceEntry> {
        synchronized(lock) {
            return ringBuffer.toList().asReversed()
        }
    }

    fun clear() {
        totalRequestCounter.set(0L)
        val dir: File?
        synchronized(lock) {
            ringBuffer.clear()
            _entriesFlow.value = emptyList()
            dir = storageDir
        }
        if (dir != null) {
            synchronized(fileWriteLock) {
                runCatching {
                    File(dir, TRACE_FILE_NAME).delete()
                }
            }
        }
    }

    fun formatAllForCopy(): String {
        val list = getEntries()
        if (list.isEmpty()) return ""
        return list.joinToString("\n") { it.formatLogLine() }
    }

    fun formatAllForClipboard(): String = formatAllForCopy()

    private fun loadFromDiskLocked(file: File) {
        runCatching {
            if (!file.exists() || file.length() == 0L) return
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            ringBuffer.clear()
            val startIdx = (arr.length() - MAX_ENTRIES).coerceAtLeast(0)
            for (i in startIdx until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                ringBuffer.addLast(LyricsTraceEntry.fromJson(obj))
            }
            _entriesFlow.value = ringBuffer.toList().asReversed()
        }
    }

}

data class LyricsProfileDivergenceItem(
    val trackId: Long,
    val trackTitle: String,
    val trackArtist: String,
    val bulkOutcome: String,
    val interactiveOutcome: String,
    val bulkReason: String = ""
)

data class LyricsProfileComparisonReport(
    val totalCompared: Int,
    val matchedCount: Int,
    val interactiveOnlyCount: Int = 0,
    val bulkOnlyCount: Int = 0,
    val divergences: List<LyricsProfileDivergenceItem> = emptyList()
)

