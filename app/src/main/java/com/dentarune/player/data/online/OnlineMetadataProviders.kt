package com.dentarune.player.data.online

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

class MusicBrainzRateLimiter(
    private val minIntervalMs: Long = 1000L,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val delayFn: suspend (Long) -> Unit = { ms -> delay(ms) }
) {
    private val mutex = Mutex()
    private var lastRequestTimestampMs: Long = -minIntervalMs

    suspend fun <T> withRateLimit(block: suspend () -> T): T {
        mutex.withLock {
            val now = clockMs()
            val elapsed = now - lastRequestTimestampMs
            if (elapsed < minIntervalMs) {
                val waitMs = minIntervalMs - elapsed
                if (waitMs > 0L) {
                    delayFn(waitMs)
                }
            }
            lastRequestTimestampMs = clockMs()
            return block()
        }
    }
}

object OnlineMetadataParsers {

    const val MUSICBRAINZ_USER_AGENT = "DentarunePlayer/1.0 (https://github.com/daniilobolsky-crypto/Dentarune-player; d93883256@gmail.com)"
    private val ITUNES_ARTWORK_SIZE_REGEX = Regex("""\b\d{2,4}x\d{2,4}(bb|cc|sr|bf)?\b""", RegexOption.IGNORE_CASE)
    private val YEAR_EXTRACT_REGEX = Regex("""\b(19\d{2}|20\d{2})\b""")

    fun resolveItunesCountryCode(locale: Locale = Locale.getDefault()): String {
        val country = locale.country.uppercase(Locale.US)
        if (country.length == 2 && country.all { it in 'A'..'Z' }) {
            return country
        }
        return when (locale.language.lowercase(Locale.US)) {
            "ja" -> "JP"
            "zh" -> "TW"
            "ko" -> "KR"
            "ru" -> "US"
            "de" -> "DE"
            "fr" -> "FR"
            "es" -> "ES"
            "it" -> "IT"
            "pl" -> "PL"
            "pt" -> "BR"
            "id" -> "ID"
            else -> "US"
        }
    }

    fun transformItunesArtworkUrl(url: String, targetSize: Int = 1200): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ""
        val sizeToken = "${targetSize}x${targetSize}bb"
        return if (ITUNES_ARTWORK_SIZE_REGEX.containsMatchIn(trimmed)) {
            ITUNES_ARTWORK_SIZE_REGEX.replace(trimmed, sizeToken)
        } else {
            trimmed.replace("100x100bb", sizeToken)
        }
    }

    fun extractYearFromDate(dateStr: String?): Int? {
        if (dateStr.isNullOrBlank()) return null
        val match = YEAR_EXTRACT_REGEX.find(dateStr) ?: return null
        return match.value.toIntOrNull()
    }

    fun parseMusicBrainzRecordingsJson(jsonString: String): List<MetadataSuggestion> {
        if (jsonString.isBlank()) return emptyList()
        val root = runCatching { JSONObject(jsonString) }.getOrNull() ?: return emptyList()
        val recordings = root.optJSONArray("recordings") ?: return emptyList()
        val results = mutableListOf<MetadataSuggestion>()

        for (i in 0 until recordings.length()) {
            val rec = recordings.optJSONObject(i) ?: continue
            val recordingId = rec.optString("id").trim()
            val title = rec.optString("title").trim()
            if (title.isEmpty()) continue

            val lengthMs = if (rec.has("length") && !rec.isNull("length")) {
                rec.optLong("length", 0L).takeIf { it > 0L }
            } else null

            val artistPair = parseMusicBrainzArtistCredit(rec.optJSONArray("artist-credit"))
            val primaryArtist = artistPair.first
            val allArtists = artistPair.second

            val genre = extractTopMusicBrainzTag(rec.optJSONArray("tags"))
            val firstReleaseDate = rec.optString("first-release-date").trim()
            val recordingYear = extractYearFromDate(firstReleaseDate)

            val releases = rec.optJSONArray("releases")
            if (releases != null && releases.length() > 0) {
                val maxReleases = minOf(releases.length(), 2)
                for (rIdx in 0 until maxReleases) {
                    val rel = releases.optJSONObject(rIdx) ?: continue
                    val releaseId = rel.optString("id").trim()
                    val albumTitle = rel.optString("title").trim()
                    val releaseYear = extractYearFromDate(rel.optString("date")) ?: recordingYear
                    val relArtistPair = parseMusicBrainzArtistCredit(rel.optJSONArray("artist-credit"))
                    val albumArtist = relArtistPair.first.takeIf { it.isNotBlank() }

                    var trackNumber: Int? = null
                    var trackTotal: Int? = null
                    var discNumber: Int? = null
                    var discTotal: Int? = null

                    val mediaArr = rel.optJSONArray("media")
                    if (mediaArr != null && mediaArr.length() > 0) {
                        discTotal = mediaArr.length()
                        val mediaObj = mediaArr.optJSONObject(0)
                        if (mediaObj != null) {
                            discNumber = mediaObj.optInt("position", 1).takeIf { it > 0 } ?: 1
                            trackTotal = mediaObj.optInt("track-count", 0).takeIf { it > 0 }
                            val trackArr = mediaObj.optJSONArray("track")
                            if (trackArr != null && trackArr.length() > 0) {
                                val trkObj = trackArr.optJSONObject(0)
                                val numStr = trkObj?.optString("number")?.trim().orEmpty()
                                trackNumber = numStr.toIntOrNull()
                                    ?: mediaObj.optInt("track-offset", -1).let { if (it >= 0) it + 1 else null }
                            } else if (mediaObj.has("track-offset")) {
                                trackNumber = mediaObj.optInt("track-offset", 0) + 1
                            }
                        }
                    }

                    val coverCandidates = if (releaseId.isNotEmpty()) {
                        listOf(
                            CoverCandidate(
                                url = "https://coverartarchive.org/release/$releaseId/front-1200",
                                thumbnailUrl = "https://coverartarchive.org/release/$releaseId/front-500",
                                fallbackUrl = "https://coverartarchive.org/release/$releaseId/front-500",
                                source = MetadataSourceType.COVER_ART_ARCHIVE,
                                releaseTitle = albumTitle
                            )
                        )
                    } else emptyList()

                    results += MetadataSuggestion(
                        id = "mb:${recordingId}:${releaseId.ifEmpty { rIdx.toString() }}",
                        source = MetadataSourceType.MUSICBRAINZ,
                        title = title,
                        artist = primaryArtist,
                        allArtists = allArtists,
                        albumArtist = albumArtist,
                        album = albumTitle,
                        year = releaseYear,
                        trackNumber = trackNumber,
                        trackTotal = trackTotal,
                        discNumber = discNumber,
                        discTotal = discTotal,
                        genre = genre,
                        durationMs = lengthMs,
                        releaseId = releaseId.takeIf { it.isNotEmpty() },
                        coverCandidates = coverCandidates
                    )
                }
            } else {
                results += MetadataSuggestion(
                    id = "mb:$recordingId",
                    source = MetadataSourceType.MUSICBRAINZ,
                    title = title,
                    artist = primaryArtist,
                    allArtists = allArtists,
                    album = "",
                    year = recordingYear,
                    genre = genre,
                    durationMs = lengthMs
                )
            }
        }
        return results
    }

    fun parseMusicBrainzReleasesJson(jsonString: String): List<AlbumSuggestion> {
        if (jsonString.isBlank()) return emptyList()
        val root = runCatching { JSONObject(jsonString) }.getOrNull() ?: return emptyList()
        val releases = root.optJSONArray("releases") ?: return emptyList()
        val results = mutableListOf<AlbumSuggestion>()

        for (i in 0 until releases.length()) {
            val rel = releases.optJSONObject(i) ?: continue
            val releaseId = rel.optString("id").trim()
            val albumTitle = rel.optString("title").trim()
            if (releaseId.isEmpty() || albumTitle.isEmpty()) continue

            val artistPair = parseMusicBrainzArtistCredit(rel.optJSONArray("artist-credit"))
            val year = extractYearFromDate(rel.optString("date"))
            val trackCount = rel.optInt("track-count", 0).takeIf { it > 0 }
                ?: run {
                    val media = rel.optJSONArray("media")
                    var sum = 0
                    if (media != null) {
                        for (m in 0 until media.length()) {
                            sum += media.optJSONObject(m)?.optInt("track-count", 0) ?: 0
                        }
                    }
                    sum.takeIf { it > 0 }
                }
            val genre = extractTopMusicBrainzTag(rel.optJSONArray("tags"))

            val coverCandidates = listOf(
                CoverCandidate(
                    url = "https://coverartarchive.org/release/$releaseId/front-1200",
                    thumbnailUrl = "https://coverartarchive.org/release/$releaseId/front-500",
                    fallbackUrl = "https://coverartarchive.org/release/$releaseId/front-500",
                    source = MetadataSourceType.COVER_ART_ARCHIVE,
                    releaseTitle = albumTitle
                )
            )

            results += AlbumSuggestion(
                id = "mb-rel:$releaseId",
                source = MetadataSourceType.MUSICBRAINZ,
                album = albumTitle,
                artist = artistPair.first,
                allArtists = artistPair.second,
                year = year,
                trackCount = trackCount,
                genre = genre,
                releaseId = releaseId,
                coverCandidates = coverCandidates
            )
        }
        return results
    }

    fun parseMusicBrainzReleaseTracksJson(jsonString: String): List<ReleaseTrackItem> {
        if (jsonString.isBlank()) return emptyList()
        val root = runCatching { JSONObject(jsonString) }.getOrNull() ?: return emptyList()
        val mediaArr = root.optJSONArray("media") ?: return emptyList()
        val tracks = mutableListOf<ReleaseTrackItem>()

        for (m in 0 until mediaArr.length()) {
            val mediaObj = mediaArr.optJSONObject(m) ?: continue
            val discNumber = mediaObj.optInt("position", m + 1).coerceAtLeast(1)
            val tracksArr = mediaObj.optJSONArray("tracks") ?: continue
            for (t in 0 until tracksArr.length()) {
                val trk = tracksArr.optJSONObject(t) ?: continue
                val pos = trk.optInt("position", t + 1).coerceAtLeast(1)
                val title = trk.optString("title").trim()
                if (title.isEmpty()) continue
                val len = trk.optLong("length", 0L).takeIf { it > 0L }
                val artistPair = parseMusicBrainzArtistCredit(trk.optJSONArray("artist-credit"))
                tracks += ReleaseTrackItem(
                    trackNumber = pos,
                    discNumber = discNumber,
                    title = title,
                    artist = artistPair.first,
                    durationMs = len
                )
            }
        }
        return tracks
    }

    fun parseCoverArtArchiveJson(
        jsonString: String,
        releaseTitle: String = ""
    ): List<CoverCandidate> {
        if (jsonString.isBlank()) return emptyList()
        val root = runCatching { JSONObject(jsonString) }.getOrNull() ?: return emptyList()
        val images = root.optJSONArray("images") ?: return emptyList()
        val candidates = mutableListOf<CoverCandidate>()

        for (i in 0 until images.length()) {
            val img = images.optJSONObject(i) ?: continue
            val isFront = img.optBoolean("front", false)
            if (!isFront && images.length() > 1) continue

            val originalUrl = img.optString("image").trim().replace("http://", "https://")
            val thumbs = img.optJSONObject("thumbnails")
            val thumb1200 = (thumbs?.optString("1200")?.trim().orEmpty()
                .ifEmpty { thumbs?.optString("large")?.trim().orEmpty() })
                .replace("http://", "https://")
            val thumb500 = (thumbs?.optString("500")?.trim().orEmpty()
                .ifEmpty { thumbs?.optString("small")?.trim().orEmpty() })
                .replace("http://", "https://")

            val primaryUrl = thumb1200.ifEmpty { originalUrl.ifEmpty { thumb500 } }
            val previewUrl = thumb500.ifEmpty { primaryUrl }
            val fallbackUrl = originalUrl.takeIf { it.isNotEmpty() && it != primaryUrl } ?: thumb500.takeIf { it.isNotEmpty() }

            if (primaryUrl.isNotEmpty()) {
                candidates += CoverCandidate(
                    url = primaryUrl,
                    thumbnailUrl = previewUrl,
                    fallbackUrl = fallbackUrl,
                    source = MetadataSourceType.COVER_ART_ARCHIVE,
                    releaseTitle = releaseTitle
                )
            }
        }
        return candidates
    }

    fun parseItunesTracksJson(jsonString: String): List<MetadataSuggestion> {
        if (jsonString.isBlank()) return emptyList()
        val root = runCatching { JSONObject(jsonString) }.getOrNull() ?: return emptyList()
        val resultsArr = root.optJSONArray("results") ?: return emptyList()
        val suggestions = mutableListOf<MetadataSuggestion>()

        for (i in 0 until resultsArr.length()) {
            val item = resultsArr.optJSONObject(i) ?: continue
            val trackName = item.optString("trackName").trim()
            if (trackName.isEmpty()) continue
            val artistName = item.optString("artistName").trim()
            val collectionName = item.optString("collectionName").trim()
            val collectionArtist = item.optString("collectionArtistName").trim().takeIf { it.isNotEmpty() }
            val year = extractYearFromDate(item.optString("releaseDate"))
            val trackNumber = item.optInt("trackNumber", 0).takeIf { it > 0 }
            val trackCount = item.optInt("trackCount", 0).takeIf { it > 0 }
            val discNumber = item.optInt("discNumber", 0).takeIf { it > 0 }
            val discCount = item.optInt("discCount", 0).takeIf { it > 0 }
            val genre = item.optString("primaryGenreName").trim().takeIf { it.isNotEmpty() }
            val durationMs = item.optLong("trackTimeMillis", 0L).takeIf { it > 0L }
            val trackId = item.optLong("trackId", i.toLong())
            val collectionId = item.optLong("collectionId", 0L).takeIf { it > 0L }?.toString()

            val artwork100 = item.optString("artworkUrl100").trim()
            val coverCandidates = if (artwork100.isNotEmpty()) {
                val url1200 = transformItunesArtworkUrl(artwork100, 1200)
                val url600 = transformItunesArtworkUrl(artwork100, 600)
                listOf(
                    CoverCandidate(
                        url = url1200,
                        thumbnailUrl = url600,
                        fallbackUrl = url600,
                        source = MetadataSourceType.ITUNES,
                        releaseTitle = collectionName
                    )
                )
            } else emptyList()

            suggestions += MetadataSuggestion(
                id = "itunes:$trackId",
                source = MetadataSourceType.ITUNES,
                title = trackName,
                artist = artistName,
                allArtists = if (artistName.isNotEmpty()) listOf(artistName) else emptyList(),
                albumArtist = collectionArtist ?: artistName.takeIf { it.isNotEmpty() },
                album = collectionName,
                year = year,
                trackNumber = trackNumber,
                trackTotal = trackCount,
                discNumber = discNumber,
                discTotal = discCount,
                genre = genre,
                durationMs = durationMs,
                releaseId = collectionId,
                coverCandidates = coverCandidates
            )
        }
        return suggestions
    }

    fun parseItunesAlbumsJson(jsonString: String): List<AlbumSuggestion> {
        if (jsonString.isBlank()) return emptyList()
        val root = runCatching { JSONObject(jsonString) }.getOrNull() ?: return emptyList()
        val resultsArr = root.optJSONArray("results") ?: return emptyList()
        val suggestions = mutableListOf<AlbumSuggestion>()

        for (i in 0 until resultsArr.length()) {
            val item = resultsArr.optJSONObject(i) ?: continue
            val wrapperType = item.optString("wrapperType").trim()
            if (wrapperType.isNotEmpty() && !wrapperType.equals("collection", ignoreCase = true)) continue
            val collectionName = item.optString("collectionName").trim()
            if (collectionName.isEmpty()) continue
            val artistName = item.optString("artistName").trim()
            val year = extractYearFromDate(item.optString("releaseDate"))
            val trackCount = item.optInt("trackCount", 0).takeIf { it > 0 }
            val genre = item.optString("primaryGenreName").trim().takeIf { it.isNotEmpty() }
            val collectionId = item.optLong("collectionId", i.toLong()).toString()
            val artwork100 = item.optString("artworkUrl100").trim()

            val coverCandidates = if (artwork100.isNotEmpty()) {
                val url1200 = transformItunesArtworkUrl(artwork100, 1200)
                val url600 = transformItunesArtworkUrl(artwork100, 600)
                listOf(
                    CoverCandidate(
                        url = url1200,
                        thumbnailUrl = url600,
                        fallbackUrl = url600,
                        source = MetadataSourceType.ITUNES,
                        releaseTitle = collectionName
                    )
                )
            } else emptyList()

            suggestions += AlbumSuggestion(
                id = "itunes-alb:$collectionId",
                source = MetadataSourceType.ITUNES,
                album = collectionName,
                artist = artistName,
                allArtists = if (artistName.isNotEmpty()) listOf(artistName) else emptyList(),
                year = year,
                trackCount = trackCount,
                genre = genre,
                releaseId = collectionId,
                coverCandidates = coverCandidates
            )
        }
        return suggestions
    }

    fun parseItunesLookupTracksJson(jsonString: String): List<ReleaseTrackItem> {
        if (jsonString.isBlank()) return emptyList()
        val root = runCatching { JSONObject(jsonString) }.getOrNull() ?: return emptyList()
        val resultsArr = root.optJSONArray("results") ?: return emptyList()
        val tracks = mutableListOf<ReleaseTrackItem>()

        for (i in 0 until resultsArr.length()) {
            val item = resultsArr.optJSONObject(i) ?: continue
            if (!item.optString("wrapperType").equals("track", ignoreCase = true)) continue
            val title = item.optString("trackName").trim()
            if (title.isEmpty()) continue
            val trackNum = item.optInt("trackNumber", tracks.size + 1).coerceAtLeast(1)
            val discNum = item.optInt("discNumber", 1).coerceAtLeast(1)
            val artist = item.optString("artistName").trim()
            val durationMs = item.optLong("trackTimeMillis", 0L).takeIf { it > 0L }
            tracks += ReleaseTrackItem(
                trackNumber = trackNum,
                discNumber = discNum,
                title = title,
                artist = artist,
                durationMs = durationMs
            )
        }
        return tracks
    }

    fun parseDeezerTracksJson(jsonString: String): List<MetadataSuggestion> {
        if (jsonString.isBlank()) return emptyList()
        val root = runCatching { JSONObject(jsonString) }.getOrNull() ?: return emptyList()
        val dataArr = root.optJSONArray("data") ?: return emptyList()
        val suggestions = mutableListOf<MetadataSuggestion>()

        for (i in 0 until dataArr.length()) {
            val item = dataArr.optJSONObject(i) ?: continue
            val id = item.optLong("id", i.toLong()).toString()
            val title = item.optString("title").trim()
            if (title.isEmpty()) continue
            val durationSec = item.optLong("duration", 0L)
            val durationMs = if (durationSec > 0L) durationSec * 1000L else null
            val artistObj = item.optJSONObject("artist")
            val artistName = artistObj?.optString("name")?.trim().orEmpty()
            val albumObj = item.optJSONObject("album")
            val albumTitle = albumObj?.optString("title")?.trim().orEmpty()
            val albumId = albumObj?.optLong("id", 0L)?.takeIf { it > 0L }?.toString()
            val coverXl = albumObj?.optString("cover_xl")?.trim().orEmpty()
            val coverBig = albumObj?.optString("cover_big")?.trim().orEmpty()
            val primaryCover = coverXl.ifEmpty { coverBig }
            val thumbCover = coverBig.ifEmpty { coverXl }

            val coverCandidates = if (primaryCover.isNotEmpty()) {
                listOf(
                    CoverCandidate(
                        url = primaryCover,
                        thumbnailUrl = thumbCover,
                        fallbackUrl = coverBig.takeIf { it.isNotEmpty() && it != primaryCover },
                        source = MetadataSourceType.DEEZER,
                        releaseTitle = albumTitle
                    )
                )
            } else emptyList()

            suggestions += MetadataSuggestion(
                id = "deezer:$id",
                source = MetadataSourceType.DEEZER,
                title = title,
                artist = artistName,
                allArtists = if (artistName.isNotEmpty()) listOf(artistName) else emptyList(),
                albumArtist = artistName.takeIf { it.isNotEmpty() },
                album = albumTitle,
                durationMs = durationMs,
                releaseId = albumId,
                coverCandidates = coverCandidates
            )
        }
        return suggestions
    }

    fun parseDeezerAlbumsJson(jsonString: String): List<AlbumSuggestion> {
        if (jsonString.isBlank()) return emptyList()
        val root = runCatching { JSONObject(jsonString) }.getOrNull() ?: return emptyList()
        val dataArr = root.optJSONArray("data") ?: return emptyList()
        val suggestions = mutableListOf<AlbumSuggestion>()

        for (i in 0 until dataArr.length()) {
            val item = dataArr.optJSONObject(i) ?: continue
            val albumId = item.optLong("id", i.toLong()).toString()
            val albumTitle = item.optString("title").trim()
            if (albumTitle.isEmpty()) continue
            val artistObj = item.optJSONObject("artist")
            val artistName = artistObj?.optString("name")?.trim().orEmpty()
            val trackCount = item.optInt("nb_tracks", 0).takeIf { it > 0 }
            val coverXl = item.optString("cover_xl").trim()
            val coverBig = item.optString("cover_big").trim()
            val primaryCover = coverXl.ifEmpty { coverBig }
            val thumbCover = coverBig.ifEmpty { coverXl }

            val coverCandidates = if (primaryCover.isNotEmpty()) {
                listOf(
                    CoverCandidate(
                        url = primaryCover,
                        thumbnailUrl = thumbCover,
                        fallbackUrl = coverBig.takeIf { it.isNotEmpty() && it != primaryCover },
                        source = MetadataSourceType.DEEZER,
                        releaseTitle = albumTitle
                    )
                )
            } else emptyList()

            suggestions += AlbumSuggestion(
                id = "deezer-alb:$albumId",
                source = MetadataSourceType.DEEZER,
                album = albumTitle,
                artist = artistName,
                allArtists = if (artistName.isNotEmpty()) listOf(artistName) else emptyList(),
                trackCount = trackCount,
                releaseId = albumId,
                coverCandidates = coverCandidates
            )
        }
        return suggestions
    }

    fun parseDeezerAlbumDetailsJson(jsonString: String): AlbumSuggestion? {
        if (jsonString.isBlank()) return null
        val root = runCatching { JSONObject(jsonString) }.getOrNull() ?: return null
        val albumId = root.optLong("id", 0L).takeIf { it > 0L }?.toString() ?: return null
        val albumTitle = root.optString("title").trim()
        if (albumTitle.isEmpty()) return null
        val artistName = root.optJSONObject("artist")?.optString("name")?.trim().orEmpty()
        val year = extractYearFromDate(root.optString("release_date"))
        val trackCount = root.optInt("nb_tracks", 0).takeIf { it > 0 }
        val genresArr = root.optJSONObject("genres")?.optJSONArray("data")
        val genre = genresArr?.optJSONObject(0)?.optString("name")?.trim()?.takeIf { it.isNotEmpty() }

        val coverXl = root.optString("cover_xl").trim()
        val coverBig = root.optString("cover_big").trim()
        val primaryCover = coverXl.ifEmpty { coverBig }
        val thumbCover = coverBig.ifEmpty { coverXl }
        val coverCandidates = if (primaryCover.isNotEmpty()) {
            listOf(
                CoverCandidate(
                    url = primaryCover,
                    thumbnailUrl = thumbCover,
                    fallbackUrl = coverBig.takeIf { it.isNotEmpty() && it != primaryCover },
                    source = MetadataSourceType.DEEZER,
                    releaseTitle = albumTitle
                )
            )
        } else emptyList()

        val tracksArr = root.optJSONObject("tracks")?.optJSONArray("data")
        val tracks = mutableListOf<ReleaseTrackItem>()
        if (tracksArr != null) {
            for (i in 0 until tracksArr.length()) {
                val trk = tracksArr.optJSONObject(i) ?: continue
                val title = trk.optString("title").trim()
                if (title.isEmpty()) continue
                val trkArtist = trk.optJSONObject("artist")?.optString("name")?.trim().orEmpty()
                val durSec = trk.optLong("duration", 0L)
                tracks += ReleaseTrackItem(
                    trackNumber = i + 1,
                    discNumber = 1,
                    title = title,
                    artist = trkArtist.ifEmpty { artistName },
                    durationMs = if (durSec > 0L) durSec * 1000L else null
                )
            }
        }

        return AlbumSuggestion(
            id = "deezer-alb:$albumId",
            source = MetadataSourceType.DEEZER,
            album = albumTitle,
            artist = artistName,
            allArtists = if (artistName.isNotEmpty()) listOf(artistName) else emptyList(),
            year = year,
            trackCount = trackCount ?: tracks.size.takeIf { it > 0 },
            genre = genre,
            releaseId = albumId,
            coverCandidates = coverCandidates,
            tracks = tracks
        )
    }

    private fun parseMusicBrainzArtistCredit(creditArray: JSONArray?): Pair<String, List<String>> {
        if (creditArray == null || creditArray.length() == 0) return "" to emptyList()
        val fullBuilder = StringBuilder()
        val artistNames = mutableListOf<String>()
        for (i in 0 until creditArray.length()) {
            val item = creditArray.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
                .ifEmpty { item.optJSONObject("artist")?.optString("name")?.trim().orEmpty() }
            val joinPhrase = item.optString("joinphrase")
            if (name.isNotEmpty()) {
                artistNames += name
                fullBuilder.append(name)
                fullBuilder.append(joinPhrase)
            }
        }
        val combined = fullBuilder.toString().trim().ifEmpty { artistNames.firstOrNull().orEmpty() }
        return combined to artistNames.distinct()
    }

    private fun extractTopMusicBrainzTag(tagsArray: JSONArray?): String? {
        if (tagsArray == null || tagsArray.length() == 0) return null
        var bestName: String? = null
        var bestCount = Int.MIN_VALUE
        for (i in 0 until tagsArray.length()) {
            val tag = tagsArray.optJSONObject(i) ?: continue
            val name = tag.optString("name").trim()
            val count = tag.optInt("count", 0)
            if (name.isNotEmpty() && count > bestCount) {
                bestCount = count
                bestName = name.replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
                }
            }
        }
        return bestName
    }
}

class MusicBrainzMetadataProvider(
    private val httpClient: OkHttpClient,
    private val rateLimiter: MusicBrainzRateLimiter = MusicBrainzRateLimiter()
) : MetadataSourceProvider {

    override val sourceType: MetadataSourceType = MetadataSourceType.MUSICBRAINZ

    private val client: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(7, TimeUnit.SECONDS)
            .build()
    }

    override suspend fun searchTracks(query: TrackQuery, limit: Int): List<MetadataSuggestion> =
        withContext(Dispatchers.IO) {
            if (query.title.isBlank()) return@withContext emptyList()
            val luceneParts = mutableListOf<String>()
            luceneParts += "recording:\"${escapeLucene(query.title)}\""
            if (query.artist.isNotBlank()) {
                luceneParts += "artist:\"${escapeLucene(query.artist)}\""
            }
            if (query.album.isNotBlank()) {
                luceneParts += "release:\"${escapeLucene(query.album)}\""
            }
            val encodedQuery = URLEncoder.encode(luceneParts.joinToString(" AND "), "UTF-8")
            val url = "https://musicbrainz.org/ws/2/recording?query=$encodedQuery&limit=${limit.coerceIn(1, 15)}&fmt=json"
            val body = executeMusicBrainzGet(url) ?: return@withContext emptyList()
            OnlineMetadataParsers.parseMusicBrainzRecordingsJson(body)
        }

    override suspend fun searchAlbums(query: AlbumQuery, limit: Int): List<AlbumSuggestion> =
        withContext(Dispatchers.IO) {
            if (query.album.isBlank()) return@withContext emptyList()
            val luceneParts = mutableListOf<String>()
            luceneParts += "release:\"${escapeLucene(query.album)}\""
            if (query.artist.isNotBlank()) {
                luceneParts += "artist:\"${escapeLucene(query.artist)}\""
            }
            val encodedQuery = URLEncoder.encode(luceneParts.joinToString(" AND "), "UTF-8")
            val url = "https://musicbrainz.org/ws/2/release?query=$encodedQuery&limit=${limit.coerceIn(1, 15)}&fmt=json"
            val body = executeMusicBrainzGet(url) ?: return@withContext emptyList()
            OnlineMetadataParsers.parseMusicBrainzReleasesJson(body)
        }

    suspend fun fetchReleaseTracks(releaseMbid: String): List<ReleaseTrackItem> =
        withContext(Dispatchers.IO) {
            if (releaseMbid.isBlank()) return@withContext emptyList()
            val url = "https://musicbrainz.org/ws/2/release/${URLEncoder.encode(releaseMbid, "UTF-8")}?inc=recordings+artist-credits&fmt=json"
            val body = executeMusicBrainzGet(url) ?: return@withContext emptyList()
            OnlineMetadataParsers.parseMusicBrainzReleaseTracksJson(body)
        }

    suspend fun fetchCoverArtArchiveForRelease(
        releaseMbid: String,
        releaseTitle: String = ""
    ): List<CoverCandidate> = withContext(Dispatchers.IO) {
        if (releaseMbid.isBlank()) return@withContext emptyList()
        val url = "https://coverartarchive.org/release/${URLEncoder.encode(releaseMbid, "UTF-8")}"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", OnlineMetadataParsers.MUSICBRAINZ_USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()
        val body = runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        }.getOrNull() ?: return@withContext emptyList()
        OnlineMetadataParsers.parseCoverArtArchiveJson(body, releaseTitle)
    }

    private suspend fun executeMusicBrainzGet(url: String): String? {
        return rateLimiter.withRateLimit {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", OnlineMetadataParsers.MUSICBRAINZ_USER_AGENT)
                .header("Accept", "application/json")
                .get()
                .build()
            runCatching {
                client.newCall(req).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    response.body?.string()
                }
            }.getOrNull()
        }
    }

    private fun escapeLucene(input: String): String {
        return input.replace("\"", "\\\"").trim()
    }
}

class ITunesMetadataProvider(
    private val httpClient: OkHttpClient,
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) : MetadataSourceProvider {

    override val sourceType: MetadataSourceType = MetadataSourceType.ITUNES

    private val client: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(7, TimeUnit.SECONDS)
            .build()
    }

    override suspend fun searchTracks(query: TrackQuery, limit: Int): List<MetadataSuggestion> =
        withContext(Dispatchers.IO) {
            val term = listOf(query.artist, query.title, query.album)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString(" ")
            if (term.isBlank()) return@withContext emptyList()
            val primaryCountry = OnlineMetadataParsers.resolveItunesCountryCode(localeProvider())
            val primaryResults = queryItunesTracks(term, primaryCountry, limit)
            if (primaryResults.isNotEmpty() || primaryCountry == "US") {
                primaryResults
            } else {
                queryItunesTracks(term, "US", limit)
            }
        }

    override suspend fun searchAlbums(query: AlbumQuery, limit: Int): List<AlbumSuggestion> =
        withContext(Dispatchers.IO) {
            val term = listOf(query.artist, query.album)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString(" ")
            if (term.isBlank()) return@withContext emptyList()
            val primaryCountry = OnlineMetadataParsers.resolveItunesCountryCode(localeProvider())
            val primaryResults = queryItunesAlbums(term, primaryCountry, limit)
            if (primaryResults.isNotEmpty() || primaryCountry == "US") {
                primaryResults
            } else {
                queryItunesAlbums(term, "US", limit)
            }
        }

    suspend fun fetchAlbumTracks(collectionId: String): List<ReleaseTrackItem> =
        withContext(Dispatchers.IO) {
            if (collectionId.isBlank()) return@withContext emptyList()
            val country = OnlineMetadataParsers.resolveItunesCountryCode(localeProvider())
            val url = "https://itunes.apple.com/lookup?id=${URLEncoder.encode(collectionId, "UTF-8")}&entity=song&country=$country"
            val body = executeGet(url) ?: return@withContext emptyList()
            OnlineMetadataParsers.parseItunesLookupTracksJson(body)
        }

    private fun queryItunesTracks(term: String, country: String, limit: Int): List<MetadataSuggestion> {
        val encoded = URLEncoder.encode(term, "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=song&country=$country&limit=${limit.coerceIn(1, 20)}"
        val body = executeGet(url) ?: return emptyList()
        return OnlineMetadataParsers.parseItunesTracksJson(body)
    }

    private fun queryItunesAlbums(term: String, country: String, limit: Int): List<AlbumSuggestion> {
        val encoded = URLEncoder.encode(term, "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=album&country=$country&limit=${limit.coerceIn(1, 20)}"
        val body = executeGet(url) ?: return emptyList()
        return OnlineMetadataParsers.parseItunesAlbumsJson(body)
    }

    private fun executeGet(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", OnlineMetadataParsers.MUSICBRAINZ_USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        }.getOrNull()
    }
}

class DeezerMetadataProvider(
    private val httpClient: OkHttpClient
) : MetadataSourceProvider {

    override val sourceType: MetadataSourceType = MetadataSourceType.DEEZER

    private val client: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(7, TimeUnit.SECONDS)
            .build()
    }

    override suspend fun searchTracks(query: TrackQuery, limit: Int): List<MetadataSuggestion> =
        withContext(Dispatchers.IO) {
            val term = listOf(query.artist, query.title)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString(" ")
            if (term.isBlank()) return@withContext emptyList()
            val encoded = URLEncoder.encode(term, "UTF-8")
            val url = "https://api.deezer.com/search/track?q=$encoded&limit=${limit.coerceIn(1, 20)}"
            val body = executeGet(url) ?: return@withContext emptyList()
            OnlineMetadataParsers.parseDeezerTracksJson(body)
        }

    override suspend fun searchAlbums(query: AlbumQuery, limit: Int): List<AlbumSuggestion> =
        withContext(Dispatchers.IO) {
            val term = listOf(query.artist, query.album)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString(" ")
            if (term.isBlank()) return@withContext emptyList()
            val encoded = URLEncoder.encode(term, "UTF-8")
            val url = "https://api.deezer.com/search/album?q=$encoded&limit=${limit.coerceIn(1, 20)}"
            val body = executeGet(url) ?: return@withContext emptyList()
            val initial = OnlineMetadataParsers.parseDeezerAlbumsJson(body)

            initial.mapIndexed { index, suggestion ->
                val relId = suggestion.releaseId
                if (index < 2 && !relId.isNullOrBlank()) {
                    val details = fetchAlbumDetails(relId)
                    if (details != null) {
                        suggestion.copy(
                            year = details.year ?: suggestion.year,
                            genre = details.genre ?: suggestion.genre,
                            trackCount = details.trackCount ?: suggestion.trackCount,
                            tracks = details.tracks
                        )
                    } else suggestion
                } else suggestion
            }
        }

    suspend fun fetchAlbumDetails(albumId: String): AlbumSuggestion? =
        withContext(Dispatchers.IO) {
            if (albumId.isBlank()) return@withContext null
            val url = "https://api.deezer.com/album/${URLEncoder.encode(albumId, "UTF-8")}"
            val body = executeGet(url) ?: return@withContext null
            OnlineMetadataParsers.parseDeezerAlbumDetailsJson(body)
        }

    private fun executeGet(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", OnlineMetadataParsers.MUSICBRAINZ_USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        }.getOrNull()
    }
}
