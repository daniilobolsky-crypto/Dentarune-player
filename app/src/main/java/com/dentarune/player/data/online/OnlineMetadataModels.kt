package com.dentarune.player.data.online

import com.dentarune.player.data.match.MetadataMatcher

data class TrackQuery(
    val title: String,
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    val year: Int? = null
) {
    fun normalizedCacheKey(): String {
        val normTitle = MetadataMatcher.normalizeText(title, stripBrackets = false)
        val normArtist = MetadataMatcher.normalizeText(artist, stripBrackets = false)
        val normAlbum = MetadataMatcher.normalizeText(album, stripBrackets = false)
        val durBucket = if (durationMs > 0L) (durationMs / 1000L).toString() else "0"
        return "track|$normTitle|$normArtist|$normAlbum|$durBucket|${year ?: 0}"
    }
}

data class AlbumQuery(
    val album: String,
    val artist: String = "",
    val year: Int? = null,
    val trackCount: Int? = null
) {
    fun normalizedCacheKey(): String {
        val normAlbum = MetadataMatcher.normalizeText(album, stripBrackets = false)
        val normArtist = MetadataMatcher.normalizeText(artist, stripBrackets = false)
        return "album|$normAlbum|$normArtist|${year ?: 0}|${trackCount ?: 0}"
    }
}

enum class MetadataSourceType(val displayName: String) {
    MUSICBRAINZ("MusicBrainz"),
    COVER_ART_ARCHIVE("Cover Art Archive"),
    ITUNES("iTunes"),
    DEEZER("Deezer")
}

enum class MatchConfidenceLevel {
    HIGH,
    MEDIUM,
    LOW;

    companion object {
        fun fromScore(score: Double): MatchConfidenceLevel = when {
            score >= 0.80 -> HIGH
            score >= 0.58 -> MEDIUM
            else -> LOW
        }
    }
}

data class CoverCandidate(
    val url: String,
    val thumbnailUrl: String,
    val fallbackUrl: String? = null,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val source: MetadataSourceType,
    val releaseTitle: String = "",
    val dHash: Long? = null,
    val isBest: Boolean = false,
    val verifiedHeader: Boolean = false
) {
    val isSquareWithinFivePercent: Boolean
        get() {
            if (widthPx <= 0 || heightPx <= 0) return true
            val maxDim = maxOf(widthPx, heightPx).toDouble()
            val minDim = minOf(widthPx, heightPx).toDouble()
            return ((maxDim - minDim) / maxDim) <= 0.05
        }

    val meetsMinimumSize: Boolean
        get() = widthPx >= 300 && heightPx >= 300

    val areaPx: Long
        get() = widthPx.toLong() * heightPx.toLong()
}

data class MetadataSuggestion(
    val id: String,
    val source: MetadataSourceType,
    val title: String,
    val artist: String,
    val allArtists: List<String> = emptyList(),
    val albumArtist: String? = null,
    val album: String = "",
    val year: Int? = null,
    val trackNumber: Int? = null,
    val trackTotal: Int? = null,
    val discNumber: Int? = null,
    val discTotal: Int? = null,
    val genre: String? = null,
    val durationMs: Long? = null,
    val releaseId: String? = null,
    val coverCandidates: List<CoverCandidate> = emptyList(),
    val matchScore: Double = 0.0
) {
    val confidence: MatchConfidenceLevel
        get() = MatchConfidenceLevel.fromScore(matchScore)

    fun deduplicationKey(): String {
        val normTitle = MetadataMatcher.normalizeText(title, stripBrackets = true)
        val primaryArtist = MetadataMatcher.extractPrimaryArtist(MetadataMatcher.normalizeArtist(artist))
        val normArtist = MetadataMatcher.normalizeText(primaryArtist.ifEmpty { artist }, stripBrackets = true)
        val normAlbum = MetadataMatcher.normalizeText(album, stripBrackets = true)
        return "$normTitle|$normArtist|$normAlbum|${year ?: 0}"
    }
}

data class ReleaseTrackItem(
    val trackNumber: Int,
    val discNumber: Int = 1,
    val title: String,
    val artist: String = "",
    val durationMs: Long? = null
)

data class AlbumSuggestion(
    val id: String,
    val source: MetadataSourceType,
    val album: String,
    val artist: String,
    val allArtists: List<String> = emptyList(),
    val year: Int? = null,
    val trackCount: Int? = null,
    val genre: String? = null,
    val releaseId: String? = null,
    val coverCandidates: List<CoverCandidate> = emptyList(),
    val tracks: List<ReleaseTrackItem> = emptyList(),
    val matchScore: Double = 0.0
) {
    val confidence: MatchConfidenceLevel
        get() = MatchConfidenceLevel.fromScore(matchScore)

    fun deduplicationKey(): String {
        val normAlbum = MetadataMatcher.normalizeText(album, stripBrackets = true)
        val primaryArtist = MetadataMatcher.extractPrimaryArtist(MetadataMatcher.normalizeArtist(artist))
        val normArtist = MetadataMatcher.normalizeText(primaryArtist.ifEmpty { artist }, stripBrackets = true)
        return "$normAlbum|$normArtist|${year ?: 0}"
    }
}

enum class SourceState {
    LOADING,
    SUCCESS,
    EMPTY,
    ERROR
}

data class SourceLookupStatus(
    val source: MetadataSourceType,
    val state: SourceState,
    val count: Int = 0
)

data class OnlineTrackLookupState(
    val isLoading: Boolean = false,
    val isVerifyingCovers: Boolean = false,
    val isOffline: Boolean = false,
    val sourceStatuses: List<SourceLookupStatus> = emptyList(),
    val suggestions: List<MetadataSuggestion> = emptyList(),
    val verifiedCovers: List<CoverCandidate> = emptyList(),
    val errorMessage: String? = null
)

data class OnlineAlbumLookupState(
    val isLoading: Boolean = false,
    val isVerifyingCovers: Boolean = false,
    val isOffline: Boolean = false,
    val sourceStatuses: List<SourceLookupStatus> = emptyList(),
    val suggestions: List<AlbumSuggestion> = emptyList(),
    val verifiedCovers: List<CoverCandidate> = emptyList(),
    val errorMessage: String? = null
)

data class ReleaseTrackAlignmentItem(
    val audioId: Long,
    val currentTrackNumber: Int?,
    val currentTitle: String,
    val currentYear: Int?,
    val currentGenre: String,
    val proposedTrackNumber: Int,
    val proposedTrackTotal: Int?,
    val proposedTitle: String,
    val proposedYear: Int?,
    val proposedGenre: String?,
    val matchSimilarity: Double,
    val selected: Boolean = true
)

interface MetadataSourceProvider {
    val sourceType: MetadataSourceType
    suspend fun searchTracks(query: TrackQuery, limit: Int = 8): List<MetadataSuggestion>
    suspend fun searchAlbums(query: AlbumQuery, limit: Int = 8): List<AlbumSuggestion>
}
