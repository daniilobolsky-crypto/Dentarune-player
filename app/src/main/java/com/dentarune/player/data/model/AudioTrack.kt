package com.dentarune.player.data.model

import androidx.compose.runtime.Immutable
import com.dentarune.player.ui.i18n.AppStrings

private val ARTIST_SPLIT_REGEX = Regex("""(?:\s+(?:feat\.?|ft\.?|featuring)\s+|[,;&×、])""", RegexOption.IGNORE_CASE)

@Immutable
data class AudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: String,
    val filePath: String = "",
    val folderName: String = "",
    val year: Int = 0,
    val discNumber: Int = 1,
    val trackNumber: Int = 0,
    val trackIndexInAlbum: Int = 0,
    val isFavorite: Boolean = false,
    val albumArtUri: String? = null,
    val audioFormatInfo: String = "MP3 • 320 kbps",
    val isHiRes: Boolean = false,
    val dateAddedSec: Long = 0L,
    val tagTrackNumber: Int = 0,
    val tagTrackTotal: Int = 0
) {
    val primaryFormatBadge: String
        get() = when {
            audioFormatInfo.contains("FLAC", ignoreCase = true) -> "FLAC"
            audioFormatInfo.contains("ALAC", ignoreCase = true) -> "ALAC"
            audioFormatInfo.contains("AIFF", ignoreCase = true) -> "AIFF"
            audioFormatInfo.contains("WAV", ignoreCase = true) -> "WAV"
            audioFormatInfo.contains("OPUS", ignoreCase = true) -> "OPUS"
            audioFormatInfo.contains("OGG", ignoreCase = true) -> "OGG"
            audioFormatInfo.contains("AAC", ignoreCase = true) -> "AAC"
            audioFormatInfo.contains("M4A", ignoreCase = true) -> "M4A"
            audioFormatInfo.contains("MP3", ignoreCase = true) -> "MP3"
            else -> audioFormatInfo.substringBefore('•').trim().takeIf { it.isNotEmpty() } ?: "AUDIO"
        }

    @get:JvmName("formattedDurationValue")
    val formattedDuration: String = run {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        if (seconds < 10L) "$minutes:0$seconds" else "$minutes:$seconds"
    }

    fun getFormattedDuration(): String = formattedDuration

    val displayArtist: String
        get() = if (artist.isBlank() || artist.equals("<unknown>", ignoreCase = true)) "Unknown Artist" else artist

    val displayAlbum: String
        get() = if (album.isBlank() || album.equals("<unknown>", ignoreCase = true)) "Unknown Album" else album

    val displayTitle: String
        get() = if (title.isBlank()) "Unknown Track" else title

    fun localizedTitle(strings: AppStrings): String =
        if (title.isBlank() || title.equals("Unknown Track", ignoreCase = true)) strings.unknownTrackTitle else title

    fun localizedArtist(strings: AppStrings): String =
        if (artist.isBlank() || artist.equals("<unknown>", ignoreCase = true) || artist.equals("Unknown Artist", ignoreCase = true)) {
            strings.unknownArtistName
        } else artist

    val individualArtists: List<String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        displayArtist
            .split(ARTIST_SPLIT_REGEX)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf(displayArtist) }
    }

    fun hasArtist(artistName: String): Boolean {
        val target = artistName.trim()
        return individualArtists.any { it.equals(target, ignoreCase = true) } ||
            displayArtist.equals(target, ignoreCase = true)
    }
}

fun List<AudioTrack>.sortedForAlbum(): List<AudioTrack> =
    sortedWith(
        compareBy<AudioTrack>(
            { if (it.discNumber > 0) it.discNumber else Int.MAX_VALUE },
            { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE },
            { it.displayTitle.lowercase(java.util.Locale.ROOT) },
            { it.id }
        )
    )

private val LAN_FEAT_BRACKET_REGEX = Regex(
    """\s*[\(\[]\s*(?:feat\.?|ft\.?|featuring)\s+[^\)\]]+[\)\]]""",
    RegexOption.IGNORE_CASE
)
private val LAN_FEAT_SUFFIX_REGEX = Regex(
    """\s+(?:feat\.?|ft\.?|featuring)\s+.+$""",
    RegexOption.IGNORE_CASE
)
private val LAN_WHITESPACE_REGEX = Regex("""\s+""")

fun normalizeTrackTitleForLanMatch(rawTitle: String): String {
    val nfkc = java.text.Normalizer.normalize(rawTitle, java.text.Normalizer.Form.NFKC)
    val trimmed = nfkc.trim()
    if (trimmed.isEmpty() ||
        trimmed.equals("Unknown Track", ignoreCase = true) ||
        trimmed.equals("<unknown>", ignoreCase = true)
    ) {
        return ""
    }
    return trimmed
        .replace(LAN_FEAT_BRACKET_REGEX, "")
        .replace(LAN_FEAT_SUFFIX_REGEX, "")
        .replace(LAN_WHITESPACE_REGEX, " ")
        .trim()
        .lowercase(java.util.Locale.ROOT)
}

fun normalizeArtistForLanMatch(rawArtist: String): String {
    val nfkc = java.text.Normalizer.normalize(rawArtist, java.text.Normalizer.Form.NFKC)
    val trimmed = nfkc.trim()
    if (trimmed.isEmpty() ||
        trimmed.equals("Unknown Artist", ignoreCase = true) ||
        trimmed.equals("<unknown>", ignoreCase = true)
    ) {
        return ""
    }
    return trimmed
        .replace(LAN_WHITESPACE_REGEX, " ")
        .trim()
        .lowercase(java.util.Locale.ROOT)
}

fun isRealLocalLibraryTrack(track: AudioTrack): Boolean {
    if (track.filePath.contains("lan_audio_cache")) return false
    if (track.contentUri.startsWith("http://", ignoreCase = true) ||
        track.contentUri.startsWith("https://", ignoreCase = true)
    ) {
        return false
    }
    return track.contentUri.isNotBlank() || track.filePath.isNotBlank()
}

fun findMatchingLocalTrackByMetadata(
    remoteTrack: AudioTrack,
    localTracks: List<AudioTrack>
): AudioTrack? {
    val targetTitle = normalizeTrackTitleForLanMatch(remoteTrack.displayTitle)
    if (targetTitle.isEmpty()) return null

    val targetArtistFull = normalizeArtistForLanMatch(remoteTrack.displayArtist)
    val targetIndividualArtists = remoteTrack.individualArtists
        .map { normalizeArtistForLanMatch(it) }
        .filter { it.isNotEmpty() }
        .toSet()

    val candidates = localTracks.filter { candidate ->
        if (!isRealLocalLibraryTrack(candidate)) return@filter false
        val candTitle = normalizeTrackTitleForLanMatch(candidate.displayTitle)
        if (candTitle != targetTitle) return@filter false
        if (remoteTrack.durationMs > 0L && candidate.durationMs > 0L &&
            kotlin.math.abs(candidate.durationMs - remoteTrack.durationMs) > 15_000L
        ) {
            return@filter false
        }

        val candArtistFull = normalizeArtistForLanMatch(candidate.displayArtist)
        if (targetArtistFull.isEmpty() && candArtistFull.isEmpty()) {
            val targetAlbum = normalizeTrackTitleForLanMatch(remoteTrack.album)
            val candAlbum = normalizeTrackTitleForLanMatch(candidate.album)
            val durDiff = kotlin.math.abs(candidate.durationMs - remoteTrack.durationMs)
            return@filter (targetAlbum.isNotEmpty() && targetAlbum == candAlbum) || durDiff <= 3_000L
        }
        if (targetArtistFull.isEmpty() || candArtistFull.isEmpty()) return@filter false
        if (candArtistFull == targetArtistFull) return@filter true

        val candIndividualArtists = candidate.individualArtists
            .map { normalizeArtistForLanMatch(it) }
            .filter { it.isNotEmpty() }
            .toSet()
        targetIndividualArtists.isNotEmpty() &&
            candIndividualArtists.isNotEmpty() &&
            targetIndividualArtists.intersect(candIndividualArtists).isNotEmpty()
    }
    if (candidates.isEmpty()) return null
    return candidates.minByOrNull { candidate ->
        val exactArtistPenalty = if (normalizeArtistForLanMatch(candidate.displayArtist) == targetArtistFull) 0L else 10_000L
        val durDiff = kotlin.math.abs(candidate.durationMs - remoteTrack.durationMs)
        exactArtistPenalty + durDiff
    }
}
