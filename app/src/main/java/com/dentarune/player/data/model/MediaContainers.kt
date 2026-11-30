package com.dentarune.player.data.model

import androidx.compose.runtime.Immutable
import com.dentarune.player.ui.i18n.AppLanguage
import com.dentarune.player.ui.i18n.AppStrings
import com.dentarune.player.ui.i18n.stringsForLanguage

private val RELEASE_TYPE_SUFFIX_REGEX = Regex(
    pattern = """(?:\s*[-–—]\s*(?:Single|EP|Album)|\s*\((?:Single|EP)\))\s*$""",
    option = RegexOption.IGNORE_CASE
)

private val SINGLE_SUFFIX_REGEX = Regex(
    pattern = """(?:\s*[-–—]\s*Single|\s*\(Single\))\s*$""",
    option = RegexOption.IGNORE_CASE
)

private val EP_SUFFIX_REGEX = Regex(
    pattern = """(?:\s*[-–—]\s*EP|\s*\(EP\))\s*$""",
    option = RegexOption.IGNORE_CASE
)

private val DASH_VARIANTS_REGEX = Regex("""[\u2010\u2011\u2012\u2013\u2014\u2015\u2212\uFE58\uFE63\uFF0D-]""")
private val SPACES_AROUND_DASHES_REGEX = Regex("""\s*-\s*""")
private val MULTI_SPACE_REGEX = Regex("""\s+""")

fun normalizeForSingleComparison(input: String): String {
    val nfkc = java.text.Normalizer.normalize(input, java.text.Normalizer.Form.NFKC)
    val dashCanonical = nfkc.replace(DASH_VARIANTS_REGEX, "-")
    val dashSpaces = dashCanonical.replace(SPACES_AROUND_DASHES_REGEX, " - ")
    return dashSpaces.replace(MULTI_SPACE_REGEX, " ").trim().lowercase(java.util.Locale.ROOT)
}

fun parseCdTrackNumber(raw: String?): Pair<Int, Int> {
    if (raw.isNullOrBlank()) return 0 to 0
    val trimmed = raw.trim()
    val slashIndex = trimmed.indexOf('/')
    return if (slashIndex != -1) {
        val numPart = trimmed.substring(0, slashIndex).trim()
        val totalPart = trimmed.substring(slashIndex + 1).trim()
        val trackNum = numPart.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val trackTotal = totalPart.toIntOrNull()?.coerceAtLeast(0) ?: 0
        trackNum to trackTotal
    } else {
        val trackNum = trimmed.toIntOrNull()?.coerceAtLeast(0) ?: 0
        trackNum to 0
    }
}

fun String.displayTitleWithoutTypeSuffix(): String {
    val trimmed = this.trim()
    if (trimmed.isEmpty()) return trimmed
    val stripped = trimmed.replace(RELEASE_TYPE_SUFFIX_REGEX, "").trim()
    return if (stripped.isNotEmpty()) stripped else trimmed
}

fun String.extractReleaseTypeBadge(): String? {
    val trimmed = this.trim()
    return when {
        SINGLE_SUFFIX_REGEX.containsMatchIn(trimmed) -> "S"
        EP_SUFFIX_REGEX.containsMatchIn(trimmed) -> "EP"
        else -> null
    }
}

private val KNOWN_UNKNOWN_ALBUM_TITLES: Set<String> by lazy {
    buildSet {
        add("<unknown>")
        add("unknown album")
        AppLanguage.entries.forEach { add(stringsForLanguage(it).unknownAlbumTitle.lowercase(java.util.Locale.ROOT)) }
    }
}

private val KNOWN_UNKNOWN_ARTIST_NAMES: Set<String> by lazy {
    buildSet {
        add("<unknown>")
        add("unknown artist")
        AppLanguage.entries.forEach { add(stringsForLanguage(it).unknownArtistName.lowercase(java.util.Locale.ROOT)) }
    }
}

fun computeCanonicalAlbumId(rawAlbum: String?): Long {
    val cleaned = rawAlbum
        ?.let { java.text.Normalizer.normalize(it, java.text.Normalizer.Form.NFKC) }
        ?.replace(MULTI_SPACE_REGEX, " ")
        ?.trim()
        .orEmpty()
    val canonicalKey = if (cleaned.isEmpty() || cleaned.lowercase(java.util.Locale.ROOT) in KNOWN_UNKNOWN_ALBUM_TITLES) {
        "unknown album"
    } else {
        cleaned.lowercase(java.util.Locale.ROOT)
    }
    var hash = -0x340d631b7bdddcdbL
    for (i in canonicalKey.indices) {
        hash = hash xor canonicalKey[i].code.toLong()
        hash *= 0x100000001b3L
    }
    return (hash and 0x7FFFFFFFFFFFFFFFL).coerceAtLeast(1L)
}

fun formatCombinedAlbumArtists(tracks: List<AudioTrack>): String {
    if (tracks.isEmpty()) return "Unknown Artist"
    val distinctArtists = LinkedHashMap<String, String>()
    for (track in tracks) {
        val candidate = track.displayArtist.trim()
        val lower = candidate.lowercase(java.util.Locale.ROOT)
        if (candidate.isNotEmpty() && lower !in KNOWN_UNKNOWN_ARTIST_NAMES) {
            if (!distinctArtists.containsKey(lower)) {
                distinctArtists[lower] = candidate
            }
        }
    }
    return if (distinctArtists.isEmpty()) {
        tracks.first().displayArtist
    } else {
        distinctArtists.values.joinToString(", ")
    }
}

fun resolvePrimaryAlbumFolderArtist(
    tracks: List<AudioTrack>,
    fallbackArtist: String = "Unknown Artist"
): String {
    val cleanFallback = fallbackArtist
        .split(',', ';')
        .firstOrNull()
        ?.trim()
        .orEmpty()
        .ifEmpty { fallbackArtist.trim() }
        .ifEmpty { "Unknown Artist" }
    if (tracks.isEmpty()) return cleanFallback

    val counts = LinkedHashMap<String, Int>()
    val displayByKey = LinkedHashMap<String, String>()
    for (track in tracks) {
        val raw = track.displayArtist.trim()
        val primary = raw.split(',', ';').firstOrNull()?.trim().orEmpty().ifEmpty { raw }
        val lower = primary.lowercase(java.util.Locale.ROOT)
        if (primary.isNotEmpty() && lower !in KNOWN_UNKNOWN_ARTIST_NAMES) {
            counts[lower] = (counts[lower] ?: 0) + 1
            if (!displayByKey.containsKey(lower)) {
                displayByKey[lower] = primary
            }
        }
    }
    if (counts.isEmpty()) {
        return cleanFallback
    }
    val bestKey = counts.entries.maxByOrNull { it.value }?.key ?: return cleanFallback
    return displayByKey[bestKey] ?: cleanFallback
}

fun isMeaningfulAlbumTitle(albumTitle: String?, folderName: String? = null): Boolean {
    if (albumTitle.isNullOrBlank()) return false
    val trimmed = albumTitle.trim()
    val lower = trimmed.lowercase(java.util.Locale.ROOT)
    if (lower in KNOWN_UNKNOWN_ALBUM_TITLES) return false
    if (lower == "lan jam" || lower == "lan_audio_cache") return false
    if (!folderName.isNullOrBlank() && trimmed.equals(folderName.trim(), ignoreCase = true)) {
        return false
    }
    return true
}

fun resolveDownloadedLanTrackAlbumTitle(
    rawScannedAlbum: String?,
    fallbackAlbum: String?,
    preferredAlbumTitle: String? = null,
    folderName: String? = null
): String {
    val preferred = preferredAlbumTitle?.trim()?.takeIf { isMeaningfulAlbumTitle(it, null) }
    val fallback = fallbackAlbum?.trim()?.takeIf { isMeaningfulAlbumTitle(it, null) }
    val raw = rawScannedAlbum?.trim()

    return when {
        raw != null && isMeaningfulAlbumTitle(raw, folderName) -> raw
        preferred != null -> preferred
        fallback != null -> fallback
        !raw.isNullOrBlank() &&
            raw.lowercase(java.util.Locale.ROOT) !in KNOWN_UNKNOWN_ALBUM_TITLES &&
            !raw.equals("LAN Jam", ignoreCase = true) -> raw
        else -> fallbackAlbum?.trim()?.takeIf { it.isNotBlank() } ?: rawScannedAlbum.orEmpty()
    }
}

@Immutable
data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val trackCount: Int,
    val albumArtUri: String? = null,
    val isSingle: Boolean = false
) {
    val displayTitle: String
        get() = if (title.isBlank() || title.trim().lowercase(java.util.Locale.ROOT) in KNOWN_UNKNOWN_ALBUM_TITLES) {
            stringsForLanguage(AppLanguage.EN).unknownAlbumTitle
        } else title

    val cleanDisplayTitle: String
        get() = displayTitle.displayTitleWithoutTypeSuffix()

    val releaseTypeBadge: String?
        get() = if (isSingle) "S" else if (EP_SUFFIX_REGEX.containsMatchIn(title.trim())) "EP" else null

    val displayArtist: String
        get() = if (artist.isBlank() || artist.trim().lowercase(java.util.Locale.ROOT) in KNOWN_UNKNOWN_ARTIST_NAMES) {
            stringsForLanguage(AppLanguage.EN).unknownArtistName
        } else artist

    fun localizedTitle(strings: AppStrings): String =
        if (title.isBlank() || title.trim().lowercase(java.util.Locale.ROOT) in KNOWN_UNKNOWN_ALBUM_TITLES) {
            strings.unknownAlbumTitle
        } else {
            title.displayTitleWithoutTypeSuffix()
        }

    fun localizedArtist(strings: AppStrings): String =
        if (artist.isBlank() || artist.trim().lowercase(java.util.Locale.ROOT) in KNOWN_UNKNOWN_ARTIST_NAMES) {
            strings.unknownArtistName
        } else {
            artist
        }

    fun localizedTypeLabel(strings: AppStrings): String =
        if (isSingle) strings.singleTypeLabel else strings.albumTypeLabel
}

@Immutable
data class Artist(
    val name: String,
    val trackCount: Int,
    val albumCount: Int,
    val customPhotoUri: String? = null
) {
    val isUnknownArtist: Boolean
        get() = name.isBlank() || name.trim().lowercase(java.util.Locale.ROOT) in KNOWN_UNKNOWN_ARTIST_NAMES

    val displayName: String
        get() = if (isUnknownArtist) {
            stringsForLanguage(AppLanguage.EN).unknownArtistName
        } else name

    fun localizedName(strings: AppStrings): String =
        if (isUnknownArtist) {
            strings.unknownArtistName
        } else {
            name
        }
}

@Immutable
data class Playlist(
    val id: Long,
    val title: String,
    val coverUri: String? = null,
    val trackIds: List<Long> = emptyList(),
    val isSystemFavorites: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val displayTitle: String
        get() = if (title.isBlank()) stringsForLanguage(AppLanguage.EN).untitledPlaylistName else title

    fun localizedTitle(strings: AppStrings): String = when {
        isSystemFavorites -> strings.favoriteLabel
        title.isBlank() -> strings.untitledPlaylistName
        else -> title
    }
}

@Immutable
data class AudioFolder(
    val path: String,
    val name: String,
    val trackCount: Int
)
