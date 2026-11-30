package com.dentarune.player.data.metadata

import androidx.compose.runtime.Immutable

enum class MetadataFieldKey {
    TITLE,
    ARTIST,
    ALBUM,
    ALBUM_ARTIST,
    YEAR,
    TRACK_NUMBER,
    TRACK_TOTAL,
    DISC_NUMBER,
    DISC_TOTAL,
    GENRE,
    COMPOSER,
    COMMENT,
    LYRICS,
    COVER
}

sealed class FieldChange<out T> {
    data object Unchanged : FieldChange<Nothing>()
    data object Clear : FieldChange<Nothing>()
    data class Set<T>(val value: T) : FieldChange<T>()

    val isModified: Boolean
        get() = this !is Unchanged

    val isCleared: Boolean
        get() = this is Clear

    companion object {
        fun fromNullableString(newValue: String?): FieldChange<String> {
            val trimmed = newValue?.trim().orEmpty()
            return if (trimmed.isEmpty()) Clear else Set(trimmed)
        }
    }
}

sealed class CoverChange {
    data object Keep : CoverChange()
    data object Remove : CoverChange()
    data class Set(
        val bytes: ByteArray,
        val mimeType: String = "image/jpeg",
        val width: Int = 0,
        val height: Int = 0,
        val wasResized: Boolean = false,
        val originalByteSize: Int = bytes.size,
        val isLargeSourceWarning: Boolean = false
    ) : CoverChange() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Set) return false
            return bytes.contentEquals(other.bytes) &&
                mimeType == other.mimeType &&
                width == other.width &&
                height == other.height &&
                wasResized == other.wasResized &&
                originalByteSize == other.originalByteSize &&
                isLargeSourceWarning == other.isLargeSourceWarning
        }

        override fun hashCode(): Int {
            var result = bytes.contentHashCode()
            result = 31 * result + mimeType.hashCode()
            result = 31 * result + width
            result = 31 * result + height
            result = 31 * result + wasResized.hashCode()
            return result
        }
    }

    val isModified: Boolean
        get() = this !is Keep
}

@Immutable
data class TagChanges(
    val title: FieldChange<String> = FieldChange.Unchanged,
    val artist: FieldChange<String> = FieldChange.Unchanged,
    val album: FieldChange<String> = FieldChange.Unchanged,
    val albumArtist: FieldChange<String> = FieldChange.Unchanged,
    val year: FieldChange<Int> = FieldChange.Unchanged,
    val trackNumber: FieldChange<Int> = FieldChange.Unchanged,
    val trackTotal: FieldChange<Int> = FieldChange.Unchanged,
    val discNumber: FieldChange<Int> = FieldChange.Unchanged,
    val discTotal: FieldChange<Int> = FieldChange.Unchanged,
    val genre: FieldChange<String> = FieldChange.Unchanged,
    val composer: FieldChange<String> = FieldChange.Unchanged,
    val comment: FieldChange<String> = FieldChange.Unchanged,
    val lyrics: FieldChange<String> = FieldChange.Unchanged,
    val cover: CoverChange = CoverChange.Keep
) {
    fun hasAnyChange(externalCover: CoverChange? = null): Boolean {
        val effectiveCover = externalCover ?: cover
        return title.isModified ||
            artist.isModified ||
            album.isModified ||
            albumArtist.isModified ||
            year.isModified ||
            trackNumber.isModified ||
            trackTotal.isModified ||
            discNumber.isModified ||
            discTotal.isModified ||
            genre.isModified ||
            composer.isModified ||
            comment.isModified ||
            lyrics.isModified ||
            effectiveCover.isModified
    }

    fun changedFieldKeys(externalCover: CoverChange? = null): Set<MetadataFieldKey> {
        val effectiveCover = externalCover ?: cover
        val keys = LinkedHashSet<MetadataFieldKey>()
        if (title.isModified) keys.add(MetadataFieldKey.TITLE)
        if (artist.isModified) keys.add(MetadataFieldKey.ARTIST)
        if (album.isModified) keys.add(MetadataFieldKey.ALBUM)
        if (albumArtist.isModified) keys.add(MetadataFieldKey.ALBUM_ARTIST)
        if (year.isModified) keys.add(MetadataFieldKey.YEAR)
        if (trackNumber.isModified) keys.add(MetadataFieldKey.TRACK_NUMBER)
        if (trackTotal.isModified) keys.add(MetadataFieldKey.TRACK_TOTAL)
        if (discNumber.isModified) keys.add(MetadataFieldKey.DISC_NUMBER)
        if (discTotal.isModified) keys.add(MetadataFieldKey.DISC_TOTAL)
        if (genre.isModified) keys.add(MetadataFieldKey.GENRE)
        if (composer.isModified) keys.add(MetadataFieldKey.COMPOSER)
        if (comment.isModified) keys.add(MetadataFieldKey.COMMENT)
        if (lyrics.isModified) keys.add(MetadataFieldKey.LYRICS)
        if (effectiveCover.isModified) keys.add(MetadataFieldKey.COVER)
        return keys
    }

    fun clearedFieldKeys(externalCover: CoverChange? = null): Set<MetadataFieldKey> {
        val effectiveCover = externalCover ?: cover
        val keys = LinkedHashSet<MetadataFieldKey>()
        if (title.isCleared) keys.add(MetadataFieldKey.TITLE)
        if (artist.isCleared) keys.add(MetadataFieldKey.ARTIST)
        if (album.isCleared) keys.add(MetadataFieldKey.ALBUM)
        if (albumArtist.isCleared) keys.add(MetadataFieldKey.ALBUM_ARTIST)
        if (year.isCleared) keys.add(MetadataFieldKey.YEAR)
        if (trackNumber.isCleared) keys.add(MetadataFieldKey.TRACK_NUMBER)
        if (trackTotal.isCleared) keys.add(MetadataFieldKey.TRACK_TOTAL)
        if (discNumber.isCleared) keys.add(MetadataFieldKey.DISC_NUMBER)
        if (discTotal.isCleared) keys.add(MetadataFieldKey.DISC_TOTAL)
        if (genre.isCleared) keys.add(MetadataFieldKey.GENRE)
        if (composer.isCleared) keys.add(MetadataFieldKey.COMPOSER)
        if (comment.isCleared) keys.add(MetadataFieldKey.COMMENT)
        if (lyrics.isCleared) keys.add(MetadataFieldKey.LYRICS)
        if (effectiveCover is CoverChange.Remove) keys.add(MetadataFieldKey.COVER)
        return keys
    }

    fun applyTo(original: TrackTags, coverOverride: CoverChange? = null): TrackTags {
        val effectiveCover = coverOverride ?: cover
        fun <T> resolve(change: FieldChange<T>, current: T?): T? = when (change) {
            is FieldChange.Unchanged -> current
            is FieldChange.Clear -> null
            is FieldChange.Set -> change.value
        }

        val newCoverBytes: ByteArray?
        val newCoverMime: String?
        val newCoverW: Int?
        val newCoverH: Int?
        when (effectiveCover) {
            is CoverChange.Keep -> {
                newCoverBytes = original.coverBytes
                newCoverMime = original.coverMimeType
                newCoverW = original.coverWidth
                newCoverH = original.coverHeight
            }
            is CoverChange.Remove -> {
                newCoverBytes = null
                newCoverMime = null
                newCoverW = null
                newCoverH = null
            }
            is CoverChange.Set -> {
                newCoverBytes = effectiveCover.bytes
                newCoverMime = effectiveCover.mimeType
                newCoverW = effectiveCover.width.takeIf { it > 0 }
                newCoverH = effectiveCover.height.takeIf { it > 0 }
            }
        }

        return original.copy(
            title = resolve(title, original.title),
            artist = resolve(artist, original.artist),
            album = resolve(album, original.album),
            albumArtist = resolve(albumArtist, original.albumArtist),
            year = resolve(year, original.year),
            trackNumber = resolve(trackNumber, original.trackNumber),
            trackTotal = resolve(trackTotal, original.trackTotal),
            discNumber = resolve(discNumber, original.discNumber),
            discTotal = resolve(discTotal, original.discTotal),
            genre = resolve(genre, original.genre),
            composer = resolve(composer, original.composer),
            comment = resolve(comment, original.comment),
            lyrics = resolve(lyrics, original.lyrics),
            coverBytes = newCoverBytes,
            coverMimeType = newCoverMime,
            coverWidth = newCoverW,
            coverHeight = newCoverH
        )
    }

    companion object {

        fun diffSingleTrack(
            initial: TrackTags,
            edited: TrackTags,
            coverChange: CoverChange = CoverChange.Keep
        ): TagChanges {
            fun diffStr(before: String?, after: String?): FieldChange<String> {
                val b = before?.trim()?.takeIf { it.isNotEmpty() }
                val a = after?.trim()?.takeIf { it.isNotEmpty() }
                return when {
                    b == a -> FieldChange.Unchanged
                    a == null -> FieldChange.Clear
                    else -> FieldChange.Set(a)
                }
            }

            fun diffInt(before: Int?, after: Int?): FieldChange<Int> {
                val b = before?.takeIf { it > 0 }
                val a = after?.takeIf { it > 0 }
                return when {
                    b == a -> FieldChange.Unchanged
                    a == null -> FieldChange.Clear
                    else -> FieldChange.Set(a)
                }
            }

            return TagChanges(
                title = diffStr(initial.title, edited.title),
                artist = diffStr(initial.artist, edited.artist),
                album = diffStr(initial.album, edited.album),
                albumArtist = diffStr(initial.albumArtist, edited.albumArtist),
                year = diffInt(initial.year, edited.year),
                trackNumber = diffInt(initial.trackNumber, edited.trackNumber),
                trackTotal = diffInt(initial.trackTotal, edited.trackTotal),
                discNumber = diffInt(initial.discNumber, edited.discNumber),
                discTotal = diffInt(initial.discTotal, edited.discTotal),
                genre = diffStr(initial.genre, edited.genre),
                composer = diffStr(initial.composer, edited.composer),
                comment = diffStr(initial.comment, edited.comment),
                lyrics = diffStr(initial.lyrics, edited.lyrics),
                cover = coverChange
            )
        }

        fun buildRestoreChanges(currentTags: TrackTags, targetTags: TrackTags): TagChanges {
            val coverRestore = when {
                targetTags.coverBytes == null && currentTags.coverBytes == null -> CoverChange.Keep
                targetTags.coverBytes == null && currentTags.coverBytes != null -> CoverChange.Remove
                targetTags.coverBytes != null && currentTags.coverBytes != null &&
                    targetTags.coverBytes.contentEquals(currentTags.coverBytes) -> CoverChange.Keep
                targetTags.coverBytes != null -> CoverChange.Set(
                    bytes = targetTags.coverBytes,
                    mimeType = targetTags.coverMimeType ?: "image/jpeg",
                    width = targetTags.coverWidth ?: 0,
                    height = targetTags.coverHeight ?: 0,
                    wasResized = true
                )
                else -> CoverChange.Keep
            }
            return diffSingleTrack(currentTags, targetTags, coverRestore)
        }
    }
}

sealed class MultiTrackFieldValue<out T> {
    data class Uniform<T>(val value: T?) : MultiTrackFieldValue<T>()
    data object Mixed : MultiTrackFieldValue<Nothing>()

    fun valueOrNull(): T? = (this as? Uniform<T>)?.value
}

@Immutable
data class MultiTrackTagSummary(
    val trackCount: Int,
    val album: MultiTrackFieldValue<String>,
    val albumArtist: MultiTrackFieldValue<String>,
    val artist: MultiTrackFieldValue<String>,
    val year: MultiTrackFieldValue<Int>,
    val genre: MultiTrackFieldValue<String>,
    val composer: MultiTrackFieldValue<String>,
    val trackTotal: MultiTrackFieldValue<Int>,
    val discTotal: MultiTrackFieldValue<Int>,
    val coverBytes: MultiTrackFieldValue<ByteArray>,
    val coverMimeType: String?
) {
    companion object {
        fun fromTracks(tracks: List<TrackTags>): MultiTrackTagSummary {
            if (tracks.isEmpty()) {
                return MultiTrackTagSummary(
                    trackCount = 0,
                    album = MultiTrackFieldValue.Uniform(null),
                    albumArtist = MultiTrackFieldValue.Uniform(null),
                    artist = MultiTrackFieldValue.Uniform(null),
                    year = MultiTrackFieldValue.Uniform(null),
                    genre = MultiTrackFieldValue.Uniform(null),
                    composer = MultiTrackFieldValue.Uniform(null),
                    trackTotal = MultiTrackFieldValue.Uniform(null),
                    discTotal = MultiTrackFieldValue.Uniform(null),
                    coverBytes = MultiTrackFieldValue.Uniform(null),
                    coverMimeType = null
                )
            }

            fun <T> aggregate(selector: (TrackTags) -> T?): MultiTrackFieldValue<T> {
                val first = selector(tracks.first())
                val allSame = tracks.all { selector(it) == first }
                return if (allSame) MultiTrackFieldValue.Uniform(first) else MultiTrackFieldValue.Mixed
            }

            fun aggregateBytes(selector: (TrackTags) -> ByteArray?): MultiTrackFieldValue<ByteArray> {
                val first = selector(tracks.first())
                val allSame = tracks.all { candidate ->
                    val bytes = selector(candidate)
                    when {
                        first == null && bytes == null -> true
                        first != null && bytes != null -> first.contentEquals(bytes)
                        else -> false
                    }
                }
                return if (allSame) MultiTrackFieldValue.Uniform(first) else MultiTrackFieldValue.Mixed
            }

            return MultiTrackTagSummary(
                trackCount = tracks.size,
                album = aggregate { it.album?.trim()?.takeIf(String::isNotEmpty) },
                albumArtist = aggregate { it.albumArtist?.trim()?.takeIf(String::isNotEmpty) },
                artist = aggregate { it.artist?.trim()?.takeIf(String::isNotEmpty) },
                year = aggregate { it.year?.takeIf { y -> y > 0 } },
                genre = aggregate { it.genre?.trim()?.takeIf(String::isNotEmpty) },
                composer = aggregate { it.composer?.trim()?.takeIf(String::isNotEmpty) },
                trackTotal = aggregate { it.trackTotal?.takeIf { t -> t > 0 } },
                discTotal = aggregate { it.discTotal?.takeIf { d -> d > 0 } },
                coverBytes = aggregateBytes { it.coverBytes },
                coverMimeType = tracks.firstNotNullOfOrNull { it.coverMimeType }
            )
        }
    }
}

class MultiTrackDirtyTracker(val summary: MultiTrackTagSummary) {
    private val changes = mutableMapOf<MetadataFieldKey, FieldChange<Any>>()
    var coverChange: CoverChange = CoverChange.Keep
        private set

    fun editStringField(key: MetadataFieldKey, newValue: String?) {
        val cleaned = newValue?.trim()?.takeIf { it.isNotEmpty() }
        val initialUniform = when (key) {
            MetadataFieldKey.ALBUM -> summary.album
            MetadataFieldKey.ALBUM_ARTIST -> summary.albumArtist
            MetadataFieldKey.ARTIST -> summary.artist
            MetadataFieldKey.GENRE -> summary.genre
            MetadataFieldKey.COMPOSER -> summary.composer
            else -> MultiTrackFieldValue.Mixed
        }
        if (initialUniform is MultiTrackFieldValue.Uniform && initialUniform.value == cleaned) {
            changes.remove(key)
        } else if (cleaned == null) {
            changes[key] = FieldChange.Clear
        } else {
            changes[key] = FieldChange.Set(cleaned)
        }
    }

    fun editIntField(key: MetadataFieldKey, newValue: Int?) {
        val cleaned = newValue?.takeIf { it > 0 }
        val initialUniform = when (key) {
            MetadataFieldKey.YEAR -> summary.year
            MetadataFieldKey.TRACK_TOTAL -> summary.trackTotal
            MetadataFieldKey.DISC_TOTAL -> summary.discTotal
            else -> MultiTrackFieldValue.Mixed
        }
        if (initialUniform is MultiTrackFieldValue.Uniform && initialUniform.value == cleaned) {
            changes.remove(key)
        } else if (cleaned == null) {
            changes[key] = FieldChange.Clear
        } else {
            changes[key] = FieldChange.Set(cleaned)
        }
    }

    fun revertField(key: MetadataFieldKey) {
        if (key == MetadataFieldKey.COVER) {
            coverChange = CoverChange.Keep
        } else {
            changes.remove(key)
        }
    }

    fun updateCover(change: CoverChange) {
        coverChange = change
    }

    @Suppress("UNCHECKED_CAST")
    fun buildTagChanges(): TagChanges {
        return TagChanges(
            album = (changes[MetadataFieldKey.ALBUM] as? FieldChange<String>) ?: FieldChange.Unchanged,
            albumArtist = (changes[MetadataFieldKey.ALBUM_ARTIST] as? FieldChange<String>) ?: FieldChange.Unchanged,
            artist = (changes[MetadataFieldKey.ARTIST] as? FieldChange<String>) ?: FieldChange.Unchanged,
            year = (changes[MetadataFieldKey.YEAR] as? FieldChange<Int>) ?: FieldChange.Unchanged,
            genre = (changes[MetadataFieldKey.GENRE] as? FieldChange<String>) ?: FieldChange.Unchanged,
            composer = (changes[MetadataFieldKey.COMPOSER] as? FieldChange<String>) ?: FieldChange.Unchanged,
            trackTotal = (changes[MetadataFieldKey.TRACK_TOTAL] as? FieldChange<Int>) ?: FieldChange.Unchanged,
            discTotal = (changes[MetadataFieldKey.DISC_TOTAL] as? FieldChange<Int>) ?: FieldChange.Unchanged,
            cover = coverChange
        )
    }
}

@Immutable
data class SingleTrackEditorDraft(
    val initialTags: TrackTags,
    val title: String = initialTags.title.orEmpty(),
    val artist: String = initialTags.artist.orEmpty(),
    val album: String = initialTags.album.orEmpty(),
    val albumArtist: String = initialTags.albumArtist.orEmpty(),
    val year: String = initialTags.year?.takeIf { it > 0 }?.toString().orEmpty(),
    val trackNumber: String = initialTags.trackNumber?.takeIf { it > 0 }?.toString().orEmpty(),
    val trackTotal: String = initialTags.trackTotal?.takeIf { it > 0 }?.toString().orEmpty(),
    val discNumber: String = initialTags.discNumber?.takeIf { it > 0 }?.toString().orEmpty(),
    val discTotal: String = initialTags.discTotal?.takeIf { it > 0 }?.toString().orEmpty(),
    val genre: String = initialTags.genre.orEmpty(),
    val composer: String = initialTags.composer.orEmpty(),
    val comment: String = initialTags.comment.orEmpty(),
    val lyrics: String = initialTags.lyrics.orEmpty(),
    val coverChange: CoverChange = CoverChange.Keep
) {
    fun currentValueString(key: MetadataFieldKey): String = when (key) {
        MetadataFieldKey.TITLE -> title
        MetadataFieldKey.ARTIST -> artist
        MetadataFieldKey.ALBUM -> album
        MetadataFieldKey.ALBUM_ARTIST -> albumArtist
        MetadataFieldKey.YEAR -> year
        MetadataFieldKey.TRACK_NUMBER -> trackNumber
        MetadataFieldKey.TRACK_TOTAL -> trackTotal
        MetadataFieldKey.DISC_NUMBER -> discNumber
        MetadataFieldKey.DISC_TOTAL -> discTotal
        MetadataFieldKey.GENRE -> genre
        MetadataFieldKey.COMPOSER -> composer
        MetadataFieldKey.COMMENT -> comment
        MetadataFieldKey.LYRICS -> lyrics
        MetadataFieldKey.COVER -> ""
    }

    fun initialValueString(key: MetadataFieldKey): String? = when (key) {
        MetadataFieldKey.TITLE -> initialTags.title?.trim()?.takeIf { it.isNotEmpty() }
        MetadataFieldKey.ARTIST -> initialTags.artist?.trim()?.takeIf { it.isNotEmpty() }
        MetadataFieldKey.ALBUM -> initialTags.album?.trim()?.takeIf { it.isNotEmpty() }
        MetadataFieldKey.ALBUM_ARTIST -> initialTags.albumArtist?.trim()?.takeIf { it.isNotEmpty() }
        MetadataFieldKey.YEAR -> initialTags.year?.takeIf { it > 0 }?.toString()
        MetadataFieldKey.TRACK_NUMBER -> initialTags.trackNumber?.takeIf { it > 0 }?.toString()
        MetadataFieldKey.TRACK_TOTAL -> initialTags.trackTotal?.takeIf { it > 0 }?.toString()
        MetadataFieldKey.DISC_NUMBER -> initialTags.discNumber?.takeIf { it > 0 }?.toString()
        MetadataFieldKey.DISC_TOTAL -> initialTags.discTotal?.takeIf { it > 0 }?.toString()
        MetadataFieldKey.GENRE -> initialTags.genre?.trim()?.takeIf { it.isNotEmpty() }
        MetadataFieldKey.COMPOSER -> initialTags.composer?.trim()?.takeIf { it.isNotEmpty() }
        MetadataFieldKey.COMMENT -> initialTags.comment?.trim()?.takeIf { it.isNotEmpty() }
        MetadataFieldKey.LYRICS -> initialTags.lyrics?.trim()?.takeIf { it.isNotEmpty() }
        MetadataFieldKey.COVER -> null
    }

    fun currentInFileDisplay(key: MetadataFieldKey, emptyLabel: String): String {
        val raw = initialValueString(key) ?: return emptyLabel
        return if (key == MetadataFieldKey.LYRICS && raw.length > 64) {
            raw.take(64).replace('\n', ' ') + "…"
        } else {
            raw
        }
    }

    fun isFieldDirty(key: MetadataFieldKey): Boolean {
        if (key == MetadataFieldKey.COVER) {
            return when (coverChange) {
                is CoverChange.Keep -> false
                is CoverChange.Remove -> initialTags.hasFrontCover
                is CoverChange.Set -> true
            }
        }
        val initialNorm = initialValueString(key)
        val currentNorm = when (key) {
            MetadataFieldKey.YEAR,
            MetadataFieldKey.TRACK_NUMBER,
            MetadataFieldKey.TRACK_TOTAL,
            MetadataFieldKey.DISC_NUMBER,
            MetadataFieldKey.DISC_TOTAL -> {
                val trimmed = currentValueString(key).trim()
                if (trimmed.isEmpty()) null else trimmed.toIntOrNull()?.takeIf { it > 0 }?.toString() ?: trimmed
            }
            else -> currentValueString(key).trim().takeIf { it.isNotEmpty() }
        }
        return initialNorm != currentNorm
    }

    val dirtyFieldKeys: Set<MetadataFieldKey>
        get() = MetadataFieldKey.entries.filterTo(LinkedHashSet()) { isFieldDirty(it) }

    val hasChanges: Boolean
        get() = dirtyFieldKeys.isNotEmpty()

    val isYearValid: Boolean
        get() {
            val trimmed = year.trim()
            if (trimmed.isEmpty()) return true
            val parsed = trimmed.toIntOrNull() ?: return false
            return trimmed.length == 4 && parsed in 1000..9999
        }

    val isTitleEmptyWarning: Boolean
        get() = title.trim().isEmpty()

    val canSave: Boolean
        get() = hasChanges && isYearValid

    fun updateField(key: MetadataFieldKey, rawInput: String): SingleTrackEditorDraft {
        val sanitized = when (key) {
            MetadataFieldKey.YEAR -> rawInput.filter { it.isDigit() }.take(4)
            MetadataFieldKey.TRACK_NUMBER,
            MetadataFieldKey.TRACK_TOTAL,
            MetadataFieldKey.DISC_NUMBER,
            MetadataFieldKey.DISC_TOTAL -> rawInput.filter { it.isDigit() }.take(4)
            else -> rawInput
        }
        return when (key) {
            MetadataFieldKey.TITLE -> copy(title = sanitized)
            MetadataFieldKey.ARTIST -> copy(artist = sanitized)
            MetadataFieldKey.ALBUM -> copy(album = sanitized)
            MetadataFieldKey.ALBUM_ARTIST -> copy(albumArtist = sanitized)
            MetadataFieldKey.YEAR -> copy(year = sanitized)
            MetadataFieldKey.TRACK_NUMBER -> copy(trackNumber = sanitized)
            MetadataFieldKey.TRACK_TOTAL -> copy(trackTotal = sanitized)
            MetadataFieldKey.DISC_NUMBER -> copy(discNumber = sanitized)
            MetadataFieldKey.DISC_TOTAL -> copy(discTotal = sanitized)
            MetadataFieldKey.GENRE -> copy(genre = sanitized)
            MetadataFieldKey.COMPOSER -> copy(composer = sanitized)
            MetadataFieldKey.COMMENT -> copy(comment = sanitized)
            MetadataFieldKey.LYRICS -> copy(lyrics = sanitized)
            MetadataFieldKey.COVER -> this
        }
    }

    fun updateCover(change: CoverChange): SingleTrackEditorDraft = copy(coverChange = change)

    fun revertField(key: MetadataFieldKey): SingleTrackEditorDraft = when (key) {
        MetadataFieldKey.TITLE -> copy(title = initialTags.title.orEmpty())
        MetadataFieldKey.ARTIST -> copy(artist = initialTags.artist.orEmpty())
        MetadataFieldKey.ALBUM -> copy(album = initialTags.album.orEmpty())
        MetadataFieldKey.ALBUM_ARTIST -> copy(albumArtist = initialTags.albumArtist.orEmpty())
        MetadataFieldKey.YEAR -> copy(year = initialTags.year?.takeIf { it > 0 }?.toString().orEmpty())
        MetadataFieldKey.TRACK_NUMBER -> copy(trackNumber = initialTags.trackNumber?.takeIf { it > 0 }?.toString().orEmpty())
        MetadataFieldKey.TRACK_TOTAL -> copy(trackTotal = initialTags.trackTotal?.takeIf { it > 0 }?.toString().orEmpty())
        MetadataFieldKey.DISC_NUMBER -> copy(discNumber = initialTags.discNumber?.takeIf { it > 0 }?.toString().orEmpty())
        MetadataFieldKey.DISC_TOTAL -> copy(discTotal = initialTags.discTotal?.takeIf { it > 0 }?.toString().orEmpty())
        MetadataFieldKey.GENRE -> copy(genre = initialTags.genre.orEmpty())
        MetadataFieldKey.COMPOSER -> copy(composer = initialTags.composer.orEmpty())
        MetadataFieldKey.COMMENT -> copy(comment = initialTags.comment.orEmpty())
        MetadataFieldKey.LYRICS -> copy(lyrics = initialTags.lyrics.orEmpty())
        MetadataFieldKey.COVER -> copy(coverChange = CoverChange.Keep)
    }

    fun toEditedTrackTags(): TrackTags = initialTags.copy(
        title = title.trim().takeIf { it.isNotEmpty() },
        artist = artist.trim().takeIf { it.isNotEmpty() },
        album = album.trim().takeIf { it.isNotEmpty() },
        albumArtist = albumArtist.trim().takeIf { it.isNotEmpty() },
        year = year.trim().toIntOrNull()?.takeIf { it in 1000..9999 },
        trackNumber = trackNumber.trim().toIntOrNull()?.takeIf { it > 0 },
        trackTotal = trackTotal.trim().toIntOrNull()?.takeIf { it > 0 },
        discNumber = discNumber.trim().toIntOrNull()?.takeIf { it > 0 },
        discTotal = discTotal.trim().toIntOrNull()?.takeIf { it > 0 },
        genre = genre.trim().takeIf { it.isNotEmpty() },
        composer = composer.trim().takeIf { it.isNotEmpty() },
        comment = comment.trim().takeIf { it.isNotEmpty() },
        lyrics = lyrics.trim().takeIf { it.isNotEmpty() }
    )

    fun buildTagChanges(): TagChanges {
        val effectiveCover = if (coverChange is CoverChange.Remove && !initialTags.hasFrontCover) {
            CoverChange.Keep
        } else {
            coverChange
        }
        return TagChanges.diffSingleTrack(initialTags, toEditedTrackTags(), effectiveCover)
    }

    val clearedNonEmptyFieldKeys: Set<MetadataFieldKey>
        get() = buildTagChanges().clearedFieldKeys()
}

@Immutable
data class AlbumCoverAndArtistEditDraft(
    val summary: MultiTrackTagSummary,
    val artistInput: String = summary.albumArtist.valueOrNull()
        ?: summary.artist.valueOrNull()
        ?: "",
    val isArtistTouched: Boolean = false,
    val alsoReplaceTrackArtist: Boolean = true,
    val coverChange: CoverChange = CoverChange.Keep
) {
    private val initialEffectiveArtist: MultiTrackFieldValue<String>
        get() = when {
            summary.albumArtist is MultiTrackFieldValue.Mixed || summary.artist is MultiTrackFieldValue.Mixed -> {
                if (summary.albumArtist is MultiTrackFieldValue.Uniform && !summary.albumArtist.value.isNullOrBlank()) {
                    summary.albumArtist
                } else {
                    MultiTrackFieldValue.Mixed
                }
            }
            summary.albumArtist is MultiTrackFieldValue.Uniform && !summary.albumArtist.value.isNullOrBlank() -> summary.albumArtist
            else -> summary.artist
        }

    fun currentInFilesArtistDisplay(emptyLabel: String, mixedLabel: String): String {
        return when (val v = initialEffectiveArtist) {
            is MultiTrackFieldValue.Mixed -> mixedLabel
            is MultiTrackFieldValue.Uniform -> v.value?.takeIf { it.isNotBlank() } ?: emptyLabel
        }
    }

    val isArtistDirty: Boolean
        get() {
            if (!isArtistTouched) return false
            val cleaned = artistInput.trim().takeIf { it.isNotEmpty() }
            val initVal = initialEffectiveArtist
            return !(initVal is MultiTrackFieldValue.Uniform && initVal.value == cleaned)
        }

    val isCoverDirty: Boolean
        get() = when (coverChange) {
            is CoverChange.Keep -> false
            is CoverChange.Remove -> {
                val initCover = summary.coverBytes
                !(initCover is MultiTrackFieldValue.Uniform && initCover.value == null)
            }
            is CoverChange.Set -> true
        }

    val hasChanges: Boolean
        get() = isArtistDirty || isCoverDirty

    fun updateArtist(newValue: String): AlbumCoverAndArtistEditDraft =
        copy(artistInput = newValue, isArtistTouched = true)

    fun revertArtist(): AlbumCoverAndArtistEditDraft =
        copy(
            artistInput = summary.albumArtist.valueOrNull()
                ?: summary.artist.valueOrNull()
                ?: "",
            isArtistTouched = false
        )

    fun toggleAlsoReplaceTrackArtist(enabled: Boolean): AlbumCoverAndArtistEditDraft =
        copy(alsoReplaceTrackArtist = enabled)

    fun updateCover(change: CoverChange): AlbumCoverAndArtistEditDraft =
        copy(coverChange = change)

    fun revertCover(): AlbumCoverAndArtistEditDraft =
        copy(coverChange = CoverChange.Keep)

    fun buildTagChanges(): TagChanges {
        val artistFieldChange: FieldChange<String> = if (isArtistDirty) {
            FieldChange.fromNullableString(artistInput)
        } else {
            FieldChange.Unchanged
        }

        val effectiveCover: CoverChange = if (isCoverDirty) coverChange else CoverChange.Keep

        return TagChanges(
            albumArtist = artistFieldChange,
            artist = if (isArtistDirty && alsoReplaceTrackArtist) artistFieldChange else FieldChange.Unchanged,
            cover = effectiveCover
        )
    }
}

@Immutable
data class AlbumOutlierAnalysis(
    val majorityArtist: String? = null,
    val majorityAlbum: String? = null,
    val majorityAlbumArtist: String? = null,
    val majorityYear: Int? = null,
    val majorityTrackTotal: Int? = null,
    val majorityDiscNumber: Int? = null,
    val majorityDiscTotal: Int? = null,
    val majorityGenre: String? = null,
    val loadedCount: Int = 0
) {
    fun outlierKeysFor(tags: TrackTags): Set<MetadataFieldKey> {
        if (loadedCount < 2) return emptySet()
        val outliers = LinkedHashSet<MetadataFieldKey>()
        val trkArtist = tags.artist?.trim()?.takeIf { it.isNotEmpty() }
        val trkAlbum = tags.album?.trim()?.takeIf { it.isNotEmpty() }
        val trkAlbumArtist = tags.albumArtist?.trim()?.takeIf { it.isNotEmpty() }
        val trkYear = tags.year?.takeIf { it > 0 }
        val trkTotal = tags.trackTotal?.takeIf { it > 0 }
        val dscNum = tags.discNumber?.takeIf { it > 0 }
        val dscTotal = tags.discTotal?.takeIf { it > 0 }
        val trkGenre = tags.genre?.trim()?.takeIf { it.isNotEmpty() }

        if (majorityArtist != null && trkArtist != null && !trkArtist.equals(majorityArtist, ignoreCase = true)) {
            outliers.add(MetadataFieldKey.ARTIST)
        }
        if (majorityAlbum != null && trkAlbum != null && !trkAlbum.equals(majorityAlbum, ignoreCase = true)) {
            outliers.add(MetadataFieldKey.ALBUM)
        }
        if (majorityAlbumArtist != null && trkAlbumArtist != null && !trkAlbumArtist.equals(majorityAlbumArtist, ignoreCase = true)) {
            outliers.add(MetadataFieldKey.ALBUM_ARTIST)
        }
        if (majorityYear != null && trkYear != null && trkYear != majorityYear) {
            outliers.add(MetadataFieldKey.YEAR)
        }
        if (majorityTrackTotal != null && trkTotal != null && trkTotal != majorityTrackTotal) {
            outliers.add(MetadataFieldKey.TRACK_TOTAL)
        }
        if (majorityDiscNumber != null && dscNum != null && dscNum != majorityDiscNumber) {
            outliers.add(MetadataFieldKey.DISC_NUMBER)
        }
        if (majorityDiscTotal != null && dscTotal != null && dscTotal != majorityDiscTotal) {
            outliers.add(MetadataFieldKey.DISC_TOTAL)
        }
        if (majorityGenre != null && trkGenre != null && !trkGenre.equals(majorityGenre, ignoreCase = true)) {
            outliers.add(MetadataFieldKey.GENRE)
        }
        return outliers
    }

    companion object {
        fun missingKeyFields(tags: TrackTags): Set<MetadataFieldKey> {
            val missing = LinkedHashSet<MetadataFieldKey>()
            if (tags.title.isNullOrBlank()) missing.add(MetadataFieldKey.TITLE)
            if (tags.artist.isNullOrBlank()) missing.add(MetadataFieldKey.ARTIST)
            if (tags.album.isNullOrBlank()) missing.add(MetadataFieldKey.ALBUM)
            if (tags.year == null || tags.year <= 0) missing.add(MetadataFieldKey.YEAR)
            if (tags.trackNumber == null || tags.trackNumber <= 0) missing.add(MetadataFieldKey.TRACK_NUMBER)
            return missing
        }

        fun fromLoadedTags(tagsList: Collection<TrackTags>): AlbumOutlierAnalysis {
            if (tagsList.isEmpty()) return AlbumOutlierAnalysis()

            fun <T : Any> majorityOf(values: List<T>): T? {
                if (values.isEmpty()) return null
                return values.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
            }

            return AlbumOutlierAnalysis(
                majorityArtist = majorityOf(tagsList.mapNotNull { it.artist?.trim()?.takeIf(String::isNotEmpty) }),
                majorityAlbum = majorityOf(tagsList.mapNotNull { it.album?.trim()?.takeIf(String::isNotEmpty) }),
                majorityAlbumArtist = majorityOf(tagsList.mapNotNull { it.albumArtist?.trim()?.takeIf(String::isNotEmpty) }),
                majorityYear = majorityOf(tagsList.mapNotNull { it.year?.takeIf { y -> y > 0 } }),
                majorityTrackTotal = majorityOf(tagsList.mapNotNull { it.trackTotal?.takeIf { t -> t > 0 } }),
                majorityDiscNumber = majorityOf(tagsList.mapNotNull { it.discNumber?.takeIf { d -> d > 0 } }),
                majorityDiscTotal = majorityOf(tagsList.mapNotNull { it.discTotal?.takeIf { d -> d > 0 } }),
                majorityGenre = majorityOf(tagsList.mapNotNull { it.genre?.trim()?.takeIf(String::isNotEmpty) }),
                loadedCount = tagsList.size
            )
        }
    }
}
