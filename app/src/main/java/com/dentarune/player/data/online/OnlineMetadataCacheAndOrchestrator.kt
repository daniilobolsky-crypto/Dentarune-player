package com.dentarune.player.data.online

import android.graphics.BitmapFactory
import com.dentarune.player.data.match.MetadataMatcher
import com.dentarune.player.data.metadata.CoverArtProcessor
import com.dentarune.player.data.metadata.CoverChange
import com.dentarune.player.data.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.Collections
import java.util.LinkedHashMap
import java.util.concurrent.TimeUnit

class OnlineMetadataCache(
    private val cacheDir: File?,
    private val ttlMs: Long = SEVEN_DAYS_MS,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val maxMemoryEntries: Int = 64
) {
    companion object {
        const val SEVEN_DAYS_MS: Long = 7L * 24L * 60L * 60L * 1000L
    }

    private data class CacheEntry<T>(
        val timestampMs: Long,
        val value: T
    )

    private val trackLru = Collections.synchronizedMap(
        object : LinkedHashMap<String, CacheEntry<List<MetadataSuggestion>>>(32, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<String, CacheEntry<List<MetadataSuggestion>>>?
            ): Boolean = size > maxMemoryEntries
        }
    )

    private val albumLru = Collections.synchronizedMap(
        object : LinkedHashMap<String, CacheEntry<List<AlbumSuggestion>>>(32, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<String, CacheEntry<List<AlbumSuggestion>>>?
            ): Boolean = size > maxMemoryEntries
        }
    )

    fun getTracks(query: TrackQuery): List<MetadataSuggestion>? {
        val key = query.normalizedCacheKey()
        val now = clockMs()
        trackLru[key]?.let { entry ->
            if (now - entry.timestampMs <= ttlMs) {
                return entry.value
            } else {
                trackLru.remove(key)
            }
        }
        val file = diskFileForKey("trk", key) ?: return null
        if (!file.exists()) return null
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val savedAt = root.optLong("timestampMs", 0L)
            if (now - savedAt > ttlMs) {
                file.delete()
                null
            } else {
                val list = deserializeTrackSuggestions(root.optJSONArray("items"))
                trackLru[key] = CacheEntry(savedAt, list)
                list
            }
        }.getOrNull()
    }

    fun putTracks(query: TrackQuery, suggestions: List<MetadataSuggestion>) {
        if (suggestions.isEmpty()) return
        val key = query.normalizedCacheKey()
        val now = clockMs()
        trackLru[key] = CacheEntry(now, suggestions)
        val file = diskFileForKey("trk", key) ?: return
        runCatching {
            file.parentFile?.mkdirs()
            val root = JSONObject().apply {
                put("timestampMs", now)
                put("items", serializeTrackSuggestions(suggestions))
            }
            file.writeText(root.toString(), Charsets.UTF_8)
        }
    }

    fun getAlbums(query: AlbumQuery): List<AlbumSuggestion>? {
        val key = query.normalizedCacheKey()
        val now = clockMs()
        albumLru[key]?.let { entry ->
            if (now - entry.timestampMs <= ttlMs) {
                return entry.value
            } else {
                albumLru.remove(key)
            }
        }
        val file = diskFileForKey("alb", key) ?: return null
        if (!file.exists()) return null
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val savedAt = root.optLong("timestampMs", 0L)
            if (now - savedAt > ttlMs) {
                file.delete()
                null
            } else {
                val list = deserializeAlbumSuggestions(root.optJSONArray("items"))
                albumLru[key] = CacheEntry(savedAt, list)
                list
            }
        }.getOrNull()
    }

    fun putAlbums(query: AlbumQuery, suggestions: List<AlbumSuggestion>) {
        if (suggestions.isEmpty()) return
        val key = query.normalizedCacheKey()
        val now = clockMs()
        albumLru[key] = CacheEntry(now, suggestions)
        val file = diskFileForKey("alb", key) ?: return
        runCatching {
            file.parentFile?.mkdirs()
            val root = JSONObject().apply {
                put("timestampMs", now)
                put("items", serializeAlbumSuggestions(suggestions))
            }
            file.writeText(root.toString(), Charsets.UTF_8)
        }
    }

    private fun diskFileForKey(prefix: String, key: String): File? {
        val base = cacheDir ?: return null
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { String.format(java.util.Locale.ROOT, "%02x", it) }.take(32)
        return File(base, "${prefix}_$hex.json")
    }

    private fun serializeTrackSuggestions(items: List<MetadataSuggestion>): JSONArray {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("source", item.source.name)
                    put("title", item.title)
                    put("artist", item.artist)
                    put("allArtists", JSONArray(item.allArtists))
                    put("albumArtist", item.albumArtist ?: JSONObject.NULL)
                    put("album", item.album)
                    put("year", item.year ?: JSONObject.NULL)
                    put("trackNumber", item.trackNumber ?: JSONObject.NULL)
                    put("trackTotal", item.trackTotal ?: JSONObject.NULL)
                    put("discNumber", item.discNumber ?: JSONObject.NULL)
                    put("discTotal", item.discTotal ?: JSONObject.NULL)
                    put("genre", item.genre ?: JSONObject.NULL)
                    put("durationMs", item.durationMs ?: JSONObject.NULL)
                    put("releaseId", item.releaseId ?: JSONObject.NULL)
                    put("matchScore", item.matchScore)
                    put("covers", serializeCoverCandidates(item.coverCandidates))
                }
            )
        }
        return arr
    }

    private fun deserializeTrackSuggestions(arr: JSONArray?): List<MetadataSuggestion> {
        if (arr == null) return emptyList()
        val out = mutableListOf<MetadataSuggestion>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val allArtistsArr = obj.optJSONArray("allArtists")
            val allArtists = mutableListOf<String>()
            if (allArtistsArr != null) {
                for (j in 0 until allArtistsArr.length()) {
                    val a = allArtistsArr.optString(j).trim()
                    if (a.isNotEmpty()) allArtists += a
                }
            }
            out += MetadataSuggestion(
                id = obj.optString("id"),
                source = runCatching { MetadataSourceType.valueOf(obj.optString("source")) }
                    .getOrDefault(MetadataSourceType.ITUNES),
                title = obj.optString("title"),
                artist = obj.optString("artist"),
                allArtists = allArtists,
                albumArtist = obj.optString("albumArtist").takeIf { it.isNotBlank() && it != "null" },
                album = obj.optString("album"),
                year = if (obj.isNull("year")) null else obj.optInt("year").takeIf { it > 0 },
                trackNumber = if (obj.isNull("trackNumber")) null else obj.optInt("trackNumber").takeIf { it > 0 },
                trackTotal = if (obj.isNull("trackTotal")) null else obj.optInt("trackTotal").takeIf { it > 0 },
                discNumber = if (obj.isNull("discNumber")) null else obj.optInt("discNumber").takeIf { it > 0 },
                discTotal = if (obj.isNull("discTotal")) null else obj.optInt("discTotal").takeIf { it > 0 },
                genre = obj.optString("genre").takeIf { it.isNotBlank() && it != "null" },
                durationMs = if (obj.isNull("durationMs")) null else obj.optLong("durationMs").takeIf { it > 0L },
                releaseId = obj.optString("releaseId").takeIf { it.isNotBlank() && it != "null" },
                coverCandidates = deserializeCoverCandidates(obj.optJSONArray("covers")),
                matchScore = obj.optDouble("matchScore", 0.0)
            )
        }
        return out
    }

    private fun serializeAlbumSuggestions(items: List<AlbumSuggestion>): JSONArray {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("source", item.source.name)
                    put("album", item.album)
                    put("artist", item.artist)
                    put("allArtists", JSONArray(item.allArtists))
                    put("year", item.year ?: JSONObject.NULL)
                    put("trackCount", item.trackCount ?: JSONObject.NULL)
                    put("genre", item.genre ?: JSONObject.NULL)
                    put("releaseId", item.releaseId ?: JSONObject.NULL)
                    put("matchScore", item.matchScore)
                    put("covers", serializeCoverCandidates(item.coverCandidates))
                    val tracksArr = JSONArray()
                    for (t in item.tracks) {
                        tracksArr.put(
                            JSONObject().apply {
                                put("trackNumber", t.trackNumber)
                                put("discNumber", t.discNumber)
                                put("title", t.title)
                                put("artist", t.artist)
                                put("durationMs", t.durationMs ?: JSONObject.NULL)
                            }
                        )
                    }
                    put("tracks", tracksArr)
                }
            )
        }
        return arr
    }

    private fun deserializeAlbumSuggestions(arr: JSONArray?): List<AlbumSuggestion> {
        if (arr == null) return emptyList()
        val out = mutableListOf<AlbumSuggestion>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val allArtistsArr = obj.optJSONArray("allArtists")
            val allArtists = mutableListOf<String>()
            if (allArtistsArr != null) {
                for (j in 0 until allArtistsArr.length()) {
                    val a = allArtistsArr.optString(j).trim()
                    if (a.isNotEmpty()) allArtists += a
                }
            }
            val tracksArr = obj.optJSONArray("tracks")
            val tracks = mutableListOf<ReleaseTrackItem>()
            if (tracksArr != null) {
                for (j in 0 until tracksArr.length()) {
                    val t = tracksArr.optJSONObject(j) ?: continue
                    tracks += ReleaseTrackItem(
                        trackNumber = t.optInt("trackNumber", j + 1),
                        discNumber = t.optInt("discNumber", 1),
                        title = t.optString("title"),
                        artist = t.optString("artist"),
                        durationMs = if (t.isNull("durationMs")) null else t.optLong("durationMs").takeIf { it > 0L }
                    )
                }
            }
            out += AlbumSuggestion(
                id = obj.optString("id"),
                source = runCatching { MetadataSourceType.valueOf(obj.optString("source")) }
                    .getOrDefault(MetadataSourceType.ITUNES),
                album = obj.optString("album"),
                artist = obj.optString("artist"),
                allArtists = allArtists,
                year = if (obj.isNull("year")) null else obj.optInt("year").takeIf { it > 0 },
                trackCount = if (obj.isNull("trackCount")) null else obj.optInt("trackCount").takeIf { it > 0 },
                genre = obj.optString("genre").takeIf { it.isNotBlank() && it != "null" },
                releaseId = obj.optString("releaseId").takeIf { it.isNotBlank() && it != "null" },
                coverCandidates = deserializeCoverCandidates(obj.optJSONArray("covers")),
                tracks = tracks,
                matchScore = obj.optDouble("matchScore", 0.0)
            )
        }
        return out
    }

    private fun serializeCoverCandidates(covers: List<CoverCandidate>): JSONArray {
        val arr = JSONArray()
        for (c in covers) {
            arr.put(
                JSONObject().apply {
                    put("url", c.url)
                    put("thumbnailUrl", c.thumbnailUrl)
                    put("fallbackUrl", c.fallbackUrl ?: JSONObject.NULL)
                    put("widthPx", c.widthPx)
                    put("heightPx", c.heightPx)
                    put("source", c.source.name)
                    put("releaseTitle", c.releaseTitle)
                    put("isBest", c.isBest)
                    put("verifiedHeader", c.verifiedHeader)
                }
            )
        }
        return arr
    }

    private fun deserializeCoverCandidates(arr: JSONArray?): List<CoverCandidate> {
        if (arr == null) return emptyList()
        val out = mutableListOf<CoverCandidate>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            out += CoverCandidate(
                url = obj.optString("url"),
                thumbnailUrl = obj.optString("thumbnailUrl"),
                fallbackUrl = obj.optString("fallbackUrl").takeIf { it.isNotBlank() && it != "null" },
                widthPx = obj.optInt("widthPx", 0),
                heightPx = obj.optInt("heightPx", 0),
                source = runCatching { MetadataSourceType.valueOf(obj.optString("source")) }
                    .getOrDefault(MetadataSourceType.ITUNES),
                releaseTitle = obj.optString("releaseTitle"),
                isBest = obj.optBoolean("isBest", false),
                verifiedHeader = obj.optBoolean("verifiedHeader", false)
            )
        }
        return out
    }
}

class CoverCandidateVerifier(
    private val httpClient: OkHttpClient,
    maxConcurrentDownloads: Int = 3
) {
    private val semaphore = Semaphore(maxConcurrentDownloads)

    private val client: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(7, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    suspend fun verifyAndRankCandidates(
        rawCandidates: List<CoverCandidate>,
        maxVerifiedCount: Int = 9
    ): List<CoverCandidate> = withContext(Dispatchers.IO) {
        val uniqueByUrl = rawCandidates
            .filter { it.url.isNotBlank() }
            .distinctBy { it.url }
            .take(maxVerifiedCount)

        val verified = coroutineScope {
            uniqueByUrl.map { candidate ->
                async {
                    semaphore.withPermit {
                        verifySingleCandidate(candidate)
                    }
                }
            }.awaitAll().filterNotNull()
        }

        filterDeduplicateAndMarkBest(verified)
    }

    suspend fun downloadAndProcessCover(candidate: CoverCandidate): Result<CoverChange.Set> =
        withContext(Dispatchers.IO) {
            semaphore.withPermit {
                val primaryBytes = downloadBytes(candidate.url, maxBytes = 12 * 1024 * 1024)
                val rawBytes = if (primaryBytes != null && verifyMinimumDimensions(primaryBytes)) {
                    primaryBytes
                } else if (!candidate.fallbackUrl.isNullOrBlank()) {
                    val fbBytes = downloadBytes(candidate.fallbackUrl, maxBytes = 12 * 1024 * 1024)
                    if (fbBytes != null && verifyMinimumDimensions(fbBytes)) fbBytes else null
                } else null

                if (rawBytes == null) {
                    return@withPermit Result.failure(
                        IllegalArgumentException("Cover art is unavailable or smaller than 300x300 px")
                    )
                }
                val processed = CoverArtProcessor.processBytes(rawBytes)
                    ?: return@withPermit Result.failure(
                        IllegalArgumentException("Failed to decode cover art bytes")
                    )
                Result.success(processed)
            }
        }

    private fun verifySingleCandidate(candidate: CoverCandidate): CoverCandidate? {
        val primaryAttempt = inspectUrlDimensionsAndHash(candidate.url)
        if (primaryAttempt != null && primaryAttempt.first >= 300 && primaryAttempt.second >= 300) {
            return candidate.copy(
                widthPx = primaryAttempt.first,
                heightPx = primaryAttempt.second,
                dHash = primaryAttempt.third,
                verifiedHeader = true
            )
        }
        val fbUrl = candidate.fallbackUrl
        if (!fbUrl.isNullOrBlank() && fbUrl != candidate.url) {
            val fallbackAttempt = inspectUrlDimensionsAndHash(fbUrl)
            if (fallbackAttempt != null && fallbackAttempt.first >= 300 && fallbackAttempt.second >= 300) {
                return candidate.copy(
                    url = fbUrl,
                    widthPx = fallbackAttempt.first,
                    heightPx = fallbackAttempt.second,
                    dHash = fallbackAttempt.third,
                    verifiedHeader = true
                )
            }
        }
        return null
    }

    private fun inspectUrlDimensionsAndHash(url: String): Triple<Int, Int, Long?>? {
        val headerBytes = downloadBytes(url, maxBytes = 96 * 1024, rangeHeader = "bytes=0-98303")
            ?: downloadBytes(url, maxBytes = 96 * 1024, rangeHeader = null)
            ?: return null

        val dims = CoverArtProcessor.parseImageDimensionsFromHeader(headerBytes)
        if (dims == null || dims.first < 300 || dims.second < 300) {
            return null
        }

        val dHash = computeDHashFromBytes(headerBytes)
        return Triple(dims.first, dims.second, dHash)
    }

    private fun downloadBytes(
        url: String,
        maxBytes: Int,
        rangeHeader: String? = null
    ): ByteArray? {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", OnlineMetadataParsers.MUSICBRAINZ_USER_AGENT)
            .get()
        if (rangeHeader != null) {
            builder.header("Range", rangeHeader)
        }
        return runCatching {
            client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) return@use null
                val stream = resp.body?.byteStream() ?: return@use null
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (total < maxBytes) {
                    val toRead = minOf(buf.size, maxBytes - total)
                    val read = stream.read(buf, 0, toRead)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                    total += read
                }
                out.toByteArray().takeIf { it.isNotEmpty() }
            }
        }.getOrNull()
    }

    companion object {
        fun verifyMinimumDimensions(bytes: ByteArray, minWidth: Int = 300, minHeight: Int = 300): Boolean {
            val dims = CoverArtProcessor.parseImageDimensionsFromHeader(bytes) ?: return false
            return dims.first >= minWidth && dims.second >= minHeight
        }

        fun computeDHashFromBytes(bytes: ByteArray): Long? {
            return runCatching {
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                try {
                    val scaled = android.graphics.Bitmap.createScaledBitmap(bitmap, 9, 8, true)
                    try {
                        val lum = IntArray(9 * 8)
                        val pixels = IntArray(9 * 8)
                        scaled.getPixels(pixels, 0, 9, 0, 0, 9, 8)
                        for (i in pixels.indices) {
                            val c = pixels[i]
                            val r = (c shr 16) and 0xFF
                            val g = (c shr 8) and 0xFF
                            val b = c and 0xFF
                            lum[i] = (r * 299 + g * 587 + b * 114) / 1000
                        }
                        MetadataMatcher.computeDHash64(lum)
                    } finally {
                        if (scaled !== bitmap) scaled.recycle()
                    }
                } finally {
                    bitmap.recycle()
                }
            }.getOrNull()
        }

        fun filterDeduplicateAndMarkBest(candidates: List<CoverCandidate>): List<CoverCandidate> {
            val valid = candidates.filter { it.meetsMinimumSize }
            if (valid.isEmpty()) return emptyList()

            val sorted = valid.sortedWith(
                compareByDescending<CoverCandidate> { it.isSquareWithinFivePercent }
                    .thenByDescending { it.areaPx }
            )

            val deduplicated = mutableListOf<CoverCandidate>()
            for (cand in sorted) {
                val hash = cand.dHash
                val isDuplicate = if (hash != null) {
                    deduplicated.any { existing ->
                        val existingHash = existing.dHash
                        existingHash != null && MetadataMatcher.hammingDistance64(hash, existingHash) <= 6
                    }
                } else {
                    deduplicated.any { it.url == cand.url }
                }
                if (!isDuplicate) {
                    deduplicated += cand
                }
            }

            if (deduplicated.isEmpty()) return emptyList()
            val bestIdx = deduplicated.indices.maxByOrNull { deduplicated[it].areaPx } ?: 0
            return deduplicated.mapIndexed { index, coverCandidate ->
                coverCandidate.copy(isBest = index == bestIdx)
            }
        }
    }
}

class OnlineMetadataOrchestrator(
    private val musicBrainzProvider: MusicBrainzMetadataProvider,
    private val iTunesProvider: ITunesMetadataProvider,
    private val deezerProvider: DeezerMetadataProvider,
    private val coverVerifier: CoverCandidateVerifier,
    private val cache: OnlineMetadataCache
) {
    constructor(httpClient: OkHttpClient, cacheDir: File? = null) : this(
        musicBrainzProvider = MusicBrainzMetadataProvider(httpClient),
        iTunesProvider = ITunesMetadataProvider(httpClient),
        deezerProvider = DeezerMetadataProvider(httpClient),
        coverVerifier = CoverCandidateVerifier(httpClient),
        cache = OnlineMetadataCache(cacheDir)
    )

    fun observeTrackLookup(
        query: TrackQuery,
        forceRefresh: Boolean = false
    ): Flow<OnlineTrackLookupState> = flow {
        if (!forceRefresh) {
            val cached = cache.getTracks(query)
            if (!cached.isNullOrEmpty()) {
                val rawCovers = cached.flatMap { it.coverCandidates }
                emit(
                    OnlineTrackLookupState(
                        isLoading = false,
                        isVerifyingCovers = true,
                        sourceStatuses = listOf(
                            SourceLookupStatus(MetadataSourceType.MUSICBRAINZ, SourceState.SUCCESS),
                            SourceLookupStatus(MetadataSourceType.ITUNES, SourceState.SUCCESS),
                            SourceLookupStatus(MetadataSourceType.DEEZER, SourceState.SUCCESS)
                        ),
                        suggestions = cached
                    )
                )
                val verifiedCovers = coverVerifier.verifyAndRankCandidates(rawCovers)
                emit(
                    OnlineTrackLookupState(
                        isLoading = false,
                        isVerifyingCovers = false,
                        sourceStatuses = listOf(
                            SourceLookupStatus(MetadataSourceType.MUSICBRAINZ, SourceState.SUCCESS),
                            SourceLookupStatus(MetadataSourceType.ITUNES, SourceState.SUCCESS),
                            SourceLookupStatus(MetadataSourceType.DEEZER, SourceState.SUCCESS)
                        ),
                        suggestions = attachVerifiedCoversToTrackSuggestions(cached, verifiedCovers),
                        verifiedCovers = verifiedCovers
                    )
                )
                return@flow
            }
        }

        val providers = listOf(musicBrainzProvider, iTunesProvider, deezerProvider)
        val statusMap = LinkedHashMap<MetadataSourceType, SourceLookupStatus>().apply {
            for (p in providers) {
                put(p.sourceType, SourceLookupStatus(p.sourceType, SourceState.LOADING))
            }
        }
        emit(
            OnlineTrackLookupState(
                isLoading = true,
                sourceStatuses = statusMap.values.toList()
            )
        )

        val collectedRaw = mutableListOf<MetadataSuggestion>()
        var errorCount = 0

        coroutineScope {
            val jobs = providers.map { provider ->
                async(Dispatchers.IO) {
                    val result = runCatching {
                        withTimeoutOrNull(7500L) {
                            provider.searchTracks(query, limit = 8)
                        } ?: error("Timeout")
                    }
                    provider.sourceType to result
                }
            }

            for (job in jobs) {
                val (sourceType, result) = job.await()
                result.onSuccess { list ->
                    collectedRaw += list
                    statusMap[sourceType] = SourceLookupStatus(
                        source = sourceType,
                        state = if (list.isEmpty()) SourceState.EMPTY else SourceState.SUCCESS,
                        count = list.size
                    )
                }.onFailure {
                    errorCount++
                    statusMap[sourceType] = SourceLookupStatus(
                        source = sourceType,
                        state = SourceState.ERROR,
                        count = 0
                    )
                }

                val ranked = rankAndDeduplicateTrackSuggestions(query, collectedRaw, maxSuggestions = 8)
                emit(
                    OnlineTrackLookupState(
                        isLoading = statusMap.values.any { it.state == SourceState.LOADING },
                        isVerifyingCovers = true,
                        isOffline = errorCount == providers.size,
                        sourceStatuses = statusMap.values.toList(),
                        suggestions = ranked
                    )
                )
            }
        }

        val finalRanked = rankAndDeduplicateTrackSuggestions(query, collectedRaw, maxSuggestions = 8)
        if (finalRanked.isNotEmpty()) {
            cache.putTracks(query, finalRanked)
        }

        val caaExtras = mutableListOf<CoverCandidate>()
        val topMbReleaseId = finalRanked
            .firstOrNull { it.source == MetadataSourceType.MUSICBRAINZ && !it.releaseId.isNullOrBlank() }
            ?.releaseId
        if (!topMbReleaseId.isNullOrBlank()) {
            val caaList = runCatching {
                withTimeoutOrNull(5000L) {
                    musicBrainzProvider.fetchCoverArtArchiveForRelease(topMbReleaseId)
                }
            }.getOrNull().orEmpty()
            caaExtras += caaList
        }

        val allRawCovers = caaExtras + finalRanked.flatMap { it.coverCandidates }
        val verifiedCovers = coverVerifier.verifyAndRankCandidates(allRawCovers)
        val enrichedSuggestions = attachVerifiedCoversToTrackSuggestions(finalRanked, verifiedCovers)

        emit(
            OnlineTrackLookupState(
                isLoading = false,
                isVerifyingCovers = false,
                isOffline = errorCount == providers.size && finalRanked.isEmpty(),
                sourceStatuses = statusMap.values.toList(),
                suggestions = enrichedSuggestions,
                verifiedCovers = verifiedCovers
            )
        )
    }

    fun observeAlbumLookup(
        query: AlbumQuery,
        forceRefresh: Boolean = false
    ): Flow<OnlineAlbumLookupState> = flow {
        if (!forceRefresh) {
            val cached = cache.getAlbums(query)
            if (!cached.isNullOrEmpty()) {
                val rawCovers = cached.flatMap { it.coverCandidates }
                val verifiedCovers = coverVerifier.verifyAndRankCandidates(rawCovers)
                emit(
                    OnlineAlbumLookupState(
                        isLoading = false,
                        isVerifyingCovers = false,
                        sourceStatuses = listOf(
                            SourceLookupStatus(MetadataSourceType.MUSICBRAINZ, SourceState.SUCCESS),
                            SourceLookupStatus(MetadataSourceType.ITUNES, SourceState.SUCCESS),
                            SourceLookupStatus(MetadataSourceType.DEEZER, SourceState.SUCCESS)
                        ),
                        suggestions = attachVerifiedCoversToAlbumSuggestions(cached, verifiedCovers),
                        verifiedCovers = verifiedCovers
                    )
                )
                return@flow
            }
        }

        val providers = listOf(musicBrainzProvider, iTunesProvider, deezerProvider)
        val statusMap = LinkedHashMap<MetadataSourceType, SourceLookupStatus>().apply {
            for (p in providers) {
                put(p.sourceType, SourceLookupStatus(p.sourceType, SourceState.LOADING))
            }
        }
        emit(
            OnlineAlbumLookupState(
                isLoading = true,
                sourceStatuses = statusMap.values.toList()
            )
        )

        val collectedRaw = mutableListOf<AlbumSuggestion>()
        var errorCount = 0

        coroutineScope {
            val jobs = providers.map { provider ->
                async(Dispatchers.IO) {
                    val result = runCatching {
                        withTimeoutOrNull(7500L) {
                            provider.searchAlbums(query, limit = 8)
                        } ?: error("Timeout")
                    }
                    provider.sourceType to result
                }
            }

            for (job in jobs) {
                val (sourceType, result) = job.await()
                result.onSuccess { list ->
                    collectedRaw += list
                    statusMap[sourceType] = SourceLookupStatus(
                        source = sourceType,
                        state = if (list.isEmpty()) SourceState.EMPTY else SourceState.SUCCESS,
                        count = list.size
                    )
                }.onFailure {
                    errorCount++
                    statusMap[sourceType] = SourceLookupStatus(
                        source = sourceType,
                        state = SourceState.ERROR,
                        count = 0
                    )
                }

                val ranked = rankAndDeduplicateAlbumSuggestions(query, collectedRaw, maxSuggestions = 8)
                emit(
                    OnlineAlbumLookupState(
                        isLoading = statusMap.values.any { it.state == SourceState.LOADING },
                        isVerifyingCovers = true,
                        isOffline = errorCount == providers.size,
                        sourceStatuses = statusMap.values.toList(),
                        suggestions = ranked
                    )
                )
            }
        }

        val finalRanked = rankAndDeduplicateAlbumSuggestions(query, collectedRaw, maxSuggestions = 8)
        if (finalRanked.isNotEmpty()) {
            cache.putAlbums(query, finalRanked)
        }

        val caaExtras = mutableListOf<CoverCandidate>()
        val topMbReleaseId = finalRanked
            .firstOrNull { it.source == MetadataSourceType.MUSICBRAINZ && !it.releaseId.isNullOrBlank() }
            ?.releaseId
        if (!topMbReleaseId.isNullOrBlank()) {
            val caaList = runCatching {
                withTimeoutOrNull(5000L) {
                    musicBrainzProvider.fetchCoverArtArchiveForRelease(topMbReleaseId)
                }
            }.getOrNull().orEmpty()
            caaExtras += caaList
        }

        val allRawCovers = caaExtras + finalRanked.flatMap { it.coverCandidates }
        val verifiedCovers = coverVerifier.verifyAndRankCandidates(allRawCovers)
        val enrichedSuggestions = attachVerifiedCoversToAlbumSuggestions(finalRanked, verifiedCovers)

        emit(
            OnlineAlbumLookupState(
                isLoading = false,
                isVerifyingCovers = false,
                isOffline = errorCount == providers.size && finalRanked.isEmpty(),
                sourceStatuses = statusMap.values.toList(),
                suggestions = enrichedSuggestions,
                verifiedCovers = verifiedCovers
            )
        )
    }

    suspend fun fetchAlbumReleaseTracks(suggestion: AlbumSuggestion): List<ReleaseTrackItem> =
        withContext(Dispatchers.IO) {
            if (suggestion.tracks.isNotEmpty()) return@withContext suggestion.tracks
            val releaseId = suggestion.releaseId ?: return@withContext emptyList()
            when (suggestion.source) {
                MetadataSourceType.MUSICBRAINZ, MetadataSourceType.COVER_ART_ARCHIVE ->
                    musicBrainzProvider.fetchReleaseTracks(releaseId)
                MetadataSourceType.ITUNES ->
                    iTunesProvider.fetchAlbumTracks(releaseId)
                MetadataSourceType.DEEZER ->
                    deezerProvider.fetchAlbumDetails(releaseId)?.tracks.orEmpty()
            }
        }

    suspend fun downloadAndProcessCover(candidate: CoverCandidate): Result<CoverChange.Set> =
        coverVerifier.downloadAndProcessCover(candidate)

    companion object {
        fun rankAndDeduplicateTrackSuggestions(
            query: TrackQuery,
            raw: List<MetadataSuggestion>,
            maxSuggestions: Int = 8
        ): List<MetadataSuggestion> {
            val scored = raw.map { suggestion ->
                val score = MetadataMatcher.evaluateGenericTrackMatch(
                    queryTitle = query.title,
                    queryArtist = query.artist,
                    queryAlbum = query.album,
                    queryDurationMs = query.durationMs,
                    queryYear = query.year,
                    candidateTitle = suggestion.title,
                    candidateArtists = suggestion.allArtists.ifEmpty { listOf(suggestion.artist) },
                    candidateAlbum = suggestion.album,
                    candidateDurationMs = suggestion.durationMs,
                    candidateYear = suggestion.year
                )
                suggestion.copy(matchScore = score)
            }

            val grouped = LinkedHashMap<String, MetadataSuggestion>()
            for (cand in scored.sortedByDescending { it.matchScore }) {
                val key = cand.deduplicationKey()
                val existing = grouped[key]
                if (existing == null) {
                    grouped[key] = cand
                } else {
                    grouped[key] = mergeTrackSuggestions(existing, cand)
                }
            }
            return grouped.values
                .sortedByDescending { it.matchScore }
                .take(maxSuggestions)
        }

        fun rankAndDeduplicateAlbumSuggestions(
            query: AlbumQuery,
            raw: List<AlbumSuggestion>,
            maxSuggestions: Int = 8
        ): List<AlbumSuggestion> {
            val scored = raw.map { suggestion ->
                val score = MetadataMatcher.evaluateAlbumMatch(
                    queryAlbum = query.album,
                    queryArtist = query.artist,
                    queryYear = query.year,
                    queryTrackCount = query.trackCount,
                    candidateAlbum = suggestion.album,
                    candidateArtists = suggestion.allArtists.ifEmpty { listOf(suggestion.artist) },
                    candidateYear = suggestion.year,
                    candidateTrackCount = suggestion.trackCount
                )
                suggestion.copy(matchScore = score)
            }

            val grouped = LinkedHashMap<String, AlbumSuggestion>()
            for (cand in scored.sortedByDescending { it.matchScore }) {
                val key = cand.deduplicationKey()
                val existing = grouped[key]
                if (existing == null) {
                    grouped[key] = cand
                } else {
                    grouped[key] = mergeAlbumSuggestions(existing, cand)
                }
            }
            return grouped.values
                .sortedByDescending { it.matchScore }
                .take(maxSuggestions)
        }

        fun alignAlbumTracksWithRelease(
            localTracks: List<AudioTrack>,
            releaseTracks: List<ReleaseTrackItem>,
            releaseYear: Int?,
            releaseGenre: String?
        ): List<ReleaseTrackAlignmentItem> {
            if (localTracks.isEmpty() || releaseTracks.isEmpty()) return emptyList()
            val totalTracks = releaseTracks.size
            val usedReleaseIndices = mutableSetOf<Int>()
            val alignments = mutableListOf<ReleaseTrackAlignmentItem>()

            for ((localIdx, audio) in localTracks.withIndex()) {
                val rawTagTitle = audio.title.trim().ifEmpty { audio.displayTitle }
                val currentTrackNo = audio.tagTrackNumber.takeIf { it > 0 } ?: audio.trackNumber.takeIf { it > 0 }
                val currentYear = audio.year.takeIf { it > 0 }
                val currentGenre = ""

                var bestIdx = -1
                var bestScore = -1.0

                for ((rIdx, relTrack) in releaseTracks.withIndex()) {
                    if (rIdx in usedReleaseIndices) continue
                    val titleSim = MetadataMatcher.fieldSimilarity(rawTagTitle, relTrack.title, stripBrackets = true)
                    val trackNumBonus = when {
                        currentTrackNo != null && currentTrackNo == relTrack.trackNumber -> 0.35
                        currentTrackNo == null && (localIdx + 1) == relTrack.trackNumber -> 0.15
                        else -> 0.0
                    }
                    val combined = (titleSim * 0.75 + trackNumBonus).coerceAtMost(1.0)
                    if (combined > bestScore) {
                        bestScore = combined
                        bestIdx = rIdx
                    }
                }

                if (bestIdx >= 0) {
                    usedReleaseIndices += bestIdx
                    val matched = releaseTracks[bestIdx]
                    alignments += ReleaseTrackAlignmentItem(
                        audioId = audio.id,
                        currentTrackNumber = currentTrackNo,
                        currentTitle = rawTagTitle,
                        currentYear = currentYear,
                        currentGenre = currentGenre,
                        proposedTrackNumber = matched.trackNumber,
                        proposedTrackTotal = totalTracks,
                        proposedTitle = matched.title,
                        proposedYear = releaseYear ?: currentYear,
                        proposedGenre = releaseGenre ?: currentGenre.takeIf { it.isNotEmpty() },
                        matchSimilarity = bestScore,
                        selected = bestScore >= 0.45
                    )
                }
            }
            return alignments
        }

        private fun mergeTrackSuggestions(
            primary: MetadataSuggestion,
            secondary: MetadataSuggestion
        ): MetadataSuggestion {
            val mergedCovers = (primary.coverCandidates + secondary.coverCandidates).distinctBy { it.url }
            return primary.copy(
                albumArtist = primary.albumArtist ?: secondary.albumArtist,
                year = primary.year ?: secondary.year,
                trackNumber = primary.trackNumber ?: secondary.trackNumber,
                trackTotal = primary.trackTotal ?: secondary.trackTotal,
                discNumber = primary.discNumber ?: secondary.discNumber,
                discTotal = primary.discTotal ?: secondary.discTotal,
                genre = primary.genre ?: secondary.genre,
                durationMs = primary.durationMs ?: secondary.durationMs,
                releaseId = primary.releaseId ?: secondary.releaseId,
                coverCandidates = mergedCovers,
                matchScore = maxOf(primary.matchScore, secondary.matchScore)
            )
        }

        private fun mergeAlbumSuggestions(
            primary: AlbumSuggestion,
            secondary: AlbumSuggestion
        ): AlbumSuggestion {
            val mergedCovers = (primary.coverCandidates + secondary.coverCandidates).distinctBy { it.url }
            return primary.copy(
                year = primary.year ?: secondary.year,
                trackCount = primary.trackCount ?: secondary.trackCount,
                genre = primary.genre ?: secondary.genre,
                releaseId = primary.releaseId ?: secondary.releaseId,
                coverCandidates = mergedCovers,
                tracks = primary.tracks.ifEmpty { secondary.tracks },
                matchScore = maxOf(primary.matchScore, secondary.matchScore)
            )
        }

        private fun attachVerifiedCoversToTrackSuggestions(
            suggestions: List<MetadataSuggestion>,
            verifiedCovers: List<CoverCandidate>
        ): List<MetadataSuggestion> {
            if (verifiedCovers.isEmpty()) return suggestions
            val verifiedByUrl = verifiedCovers.associateBy { it.url }
            return suggestions.map { s ->
                val matched = s.coverCandidates.mapNotNull { raw ->
                    verifiedByUrl[raw.url] ?: verifiedByUrl[raw.fallbackUrl]
                }
                s.copy(coverCandidates = matched.ifEmpty { verifiedCovers.take(2) })
            }
        }

        private fun attachVerifiedCoversToAlbumSuggestions(
            suggestions: List<AlbumSuggestion>,
            verifiedCovers: List<CoverCandidate>
        ): List<AlbumSuggestion> {
            if (verifiedCovers.isEmpty()) return suggestions
            val verifiedByUrl = verifiedCovers.associateBy { it.url }
            return suggestions.map { s ->
                val matched = s.coverCandidates.mapNotNull { raw ->
                    verifiedByUrl[raw.url] ?: verifiedByUrl[raw.fallbackUrl]
                }
                s.copy(coverCandidates = matched.ifEmpty { verifiedCovers.take(2) })
            }
        }
    }
}
