package com.dentarune.player.data.metadata

import androidx.compose.runtime.Immutable

@Immutable
data class TrackTags(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val albumArtist: String? = null,
    val year: Int? = null,
    val trackNumber: Int? = null,
    val trackTotal: Int? = null,
    val discNumber: Int? = null,
    val discTotal: Int? = null,
    val genre: String? = null,
    val composer: String? = null,
    val comment: String? = null,
    val lyrics: String? = null,
    val coverBytes: ByteArray? = null,
    val coverMimeType: String? = null,
    val coverWidth: Int? = null,
    val coverHeight: Int? = null,
    val durationMs: Long = 0L,
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
    val channels: Int = 0,
    val formatName: String = "",
    val otherPicturesCount: Int = 0,
    val hasSyncedLyricsFrame: Boolean = false,
    val preservedProperties: Map<String, List<String>> = emptyMap()
) {
    val hasFrontCover: Boolean
        get() = coverBytes != null && coverBytes.isNotEmpty()

    val formattedTrackNumber: String?
        get() = formatNumberAndTotal(trackNumber, trackTotal)

    val formattedDiscNumber: String?
        get() = formatNumberAndTotal(discNumber, discTotal)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TrackTags) return false
        return title == other.title &&
            artist == other.artist &&
            album == other.album &&
            albumArtist == other.albumArtist &&
            year == other.year &&
            trackNumber == other.trackNumber &&
            trackTotal == other.trackTotal &&
            discNumber == other.discNumber &&
            discTotal == other.discTotal &&
            genre == other.genre &&
            composer == other.composer &&
            comment == other.comment &&
            lyrics == other.lyrics &&
            ((coverBytes == null && other.coverBytes == null) ||
                (coverBytes != null && other.coverBytes != null && coverBytes.contentEquals(other.coverBytes))) &&
            coverMimeType == other.coverMimeType &&
            coverWidth == other.coverWidth &&
            coverHeight == other.coverHeight &&
            durationMs == other.durationMs &&
            bitrateKbps == other.bitrateKbps &&
            sampleRateHz == other.sampleRateHz &&
            channels == other.channels &&
            formatName == other.formatName &&
            otherPicturesCount == other.otherPicturesCount &&
            hasSyncedLyricsFrame == other.hasSyncedLyricsFrame &&
            preservedProperties == other.preservedProperties
    }

    override fun hashCode(): Int {
        var result = title?.hashCode() ?: 0
        result = 31 * result + (artist?.hashCode() ?: 0)
        result = 31 * result + (album?.hashCode() ?: 0)
        result = 31 * result + (albumArtist?.hashCode() ?: 0)
        result = 31 * result + (year ?: 0)
        result = 31 * result + (trackNumber ?: 0)
        result = 31 * result + (trackTotal ?: 0)
        result = 31 * result + (discNumber ?: 0)
        result = 31 * result + (discTotal ?: 0)
        result = 31 * result + (genre?.hashCode() ?: 0)
        result = 31 * result + (composer?.hashCode() ?: 0)
        result = 31 * result + (comment?.hashCode() ?: 0)
        result = 31 * result + (lyrics?.hashCode() ?: 0)
        result = 31 * result + (coverBytes?.contentHashCode() ?: 0)
        result = 31 * result + (coverMimeType?.hashCode() ?: 0)
        result = 31 * result + durationMs.hashCode()
        result = 31 * result + formatName.hashCode()
        return result
    }

    companion object {
        private val ARTIST_DELIMITER_REGEX = Regex(
            pattern = """(?:\s+(?:feat\.?|ft\.?|featuring)\s+|[,;&×、])""",
            option = RegexOption.IGNORE_CASE
        )

        private val YEAR_EXTRACTOR_REGEX = Regex("""\b(19\d{2}|20\d{2}|21\d{2}|\d{4})\b""")

        fun parseNumberAndTotal(raw: String?, explicitTotal: String? = null): Pair<Int?, Int?> {
            var number: Int? = null
            var total: Int? = null

            if (!raw.isNullOrBlank()) {
                val cleaned = raw.trim()
                val slashIdx = cleaned.indexOf('/')
                if (slashIdx >= 0) {
                    val left = cleaned.substring(0, slashIdx).trim()
                    val right = cleaned.substring(slashIdx + 1).trim()
                    number = left.toIntOrNull()?.takeIf { it > 0 }
                    total = right.toIntOrNull()?.takeIf { it > 0 }
                } else {
                    number = cleaned.toIntOrNull()?.takeIf { it > 0 }
                }
            }

            if (total == null && !explicitTotal.isNullOrBlank()) {
                total = explicitTotal.trim().toIntOrNull()?.takeIf { it > 0 }
            }

            return number to total
        }

        fun formatNumberAndTotal(number: Int?, total: Int?): String? {
            val validNum = number?.takeIf { it > 0 }
            val validTotal = total?.takeIf { it > 0 }
            return when {
                validNum != null && validTotal != null -> "$validNum/$validTotal"
                validNum != null -> validNum.toString()
                validTotal != null -> "0/$validTotal"
                else -> null
            }
        }

        fun parseYear(raw: String?): Int? {
            if (raw.isNullOrBlank()) return null
            val trimmed = raw.trim()
            trimmed.toIntOrNull()?.takeIf { it in 1000..9999 }?.let { return it }
            val match = YEAR_EXTRACTOR_REGEX.find(trimmed) ?: return null
            return match.groupValues[1].toIntOrNull()?.takeIf { it in 1000..9999 }
        }

        fun normalizeArtists(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            val seenLower = HashSet<String>()
            val result = ArrayList<String>()
            for (part in raw.split(ARTIST_DELIMITER_REGEX)) {
                val trimmed = part.trim()
                if (trimmed.isNotEmpty() && seenLower.add(trimmed.lowercase(java.util.Locale.ROOT))) {
                    result.add(trimmed)
                }
            }
            return result
        }
    }
}
