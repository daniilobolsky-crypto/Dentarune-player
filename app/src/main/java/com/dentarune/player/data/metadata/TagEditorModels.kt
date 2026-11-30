package com.dentarune.player.data.metadata

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.dentarune.player.data.model.AudioTrack

sealed class TagEditorTarget {
    abstract val title: String
    abstract val subtitle: String
    abstract val trackCount: Int
    abstract val targetUris: List<Uri>

    data class SingleTrack(
        val trackId: Long,
        val audioTrack: AudioTrack,
        val initialTags: TrackTags
    ) : TagEditorTarget() {
        override val title: String get() = audioTrack.displayTitle
        override val subtitle: String get() = audioTrack.displayArtist
        override val trackCount: Int get() = 1
        override val targetUris: List<Uri> get() = listOf(Uri.parse(audioTrack.contentUri))
    }

    data class AlbumTracksList(
        val albumId: Long,
        val headerTitle: String,
        val headerSubtitle: String,
        val coverUri: String?,
        val tracks: List<AudioTrack>,
        val isUnknownArtistMode: Boolean = false,
        val preselectedTrackIds: Set<Long> = emptySet()
    ) : TagEditorTarget() {
        override val title: String get() = headerTitle
        override val subtitle: String get() = headerSubtitle
        override val trackCount: Int get() = tracks.size
        override val targetUris: List<Uri> get() = tracks.map { Uri.parse(it.contentUri) }

        fun resolveTargetTracksForSharedEdit(selectedIds: Set<Long>): List<AudioTrack> {
            return if (!isUnknownArtistMode) {
                tracks
            } else {
                tracks.filter { selectedIds.contains(it.id) }
            }
        }
    }
}

@Immutable
sealed class MetadataTrackRowState {
    data object Loading : MetadataTrackRowState()
    data class Loaded(
        val tags: TrackTags,
        val isSavedInSession: Boolean = false
    ) : MetadataTrackRowState()
    data class Error(
        val reason: String
    ) : MetadataTrackRowState()
}

@Immutable
data class AutoNumberPreviewItem(
    val track: AudioTrack,
    val currentTags: TrackTags?,
    val previousTrackNumber: Int?,
    val previousTrackTotal: Int?,
    val newTrackNumber: Int,
    val newTrackTotal: Int
) {
    val previousFormatted: String
        get() = if (previousTrackNumber == null || previousTrackNumber <= 0) {
            "—"
        } else {
            TrackTags.formatNumberAndTotal(previousTrackNumber, previousTrackTotal) ?: "—"
        }

    val newFormatted: String
        get() = "$newTrackNumber/$newTrackTotal"

    val hasChange: Boolean
        get() = previousTrackNumber != newTrackNumber || previousTrackTotal != newTrackTotal
}

object AutoNumberSequentialBuilder {
    fun buildPreview(
        orderedTracks: List<AudioTrack>,
        loadedTagsById: Map<Long, TrackTags>
    ): List<AutoNumberPreviewItem> {
        val total = orderedTracks.size
        return orderedTracks.mapIndexed { index, track ->
            val tags = loadedTagsById[track.id]
            AutoNumberPreviewItem(
                track = track,
                currentTags = tags,
                previousTrackNumber = tags?.trackNumber,
                previousTrackTotal = tags?.trackTotal,
                newTrackNumber = index + 1,
                newTrackTotal = total
            )
        }
    }

    fun buildBatchRequests(previewItems: List<AutoNumberPreviewItem>): List<BatchWriteRequest> {
        return previewItems.map { item ->
            BatchWriteRequest(
                trackId = item.track.id,
                uri = Uri.parse(item.track.contentUri),
                filePath = item.track.filePath,
                changes = TagChanges(
                    trackNumber = FieldChange.Set(item.newTrackNumber),
                    trackTotal = FieldChange.Set(item.newTrackTotal)
                )
            )
        }
    }
}

@Immutable
data class MetadataUndoTrackEntry(
    val track: AudioTrack,
    val previousTags: TrackTags,
    val backupFilePath: String? = null
)

@Immutable
data class MetadataUndoSnapshot(
    val entries: List<MetadataUndoTrackEntry>,
    val timestampMs: Long = System.currentTimeMillis()
) {
    val trackIds: Set<Long>
        get() = entries.mapTo(LinkedHashSet()) { it.track.id }
}

enum class FilenamePattern(val label: String, val patternExample: String) {
    ARTIST_HYPHEN_TITLE("{Artist} - {Title}", "Daft Punk - Get Lucky.mp3"),
    TRACK_HYPHEN_TITLE("{Track} - {Title}", "01 - Get Lucky.mp3"),
    TRACK_DOT_TITLE("{Track}. {Title}", "01. Get Lucky.mp3"),
    ARTIST_ALBUM_TRACK_TITLE("{Artist} - {Album} - {Track} - {Title}", "Daft Punk - RAM - 01 - Get Lucky.mp3"),
    TITLE_ONLY("{Title}", "Get Lucky.mp3")
}

object FilenameTagParser {
    data class ParsedFilenameResult(
        val title: String? = null,
        val artist: String? = null,
        val album: String? = null,
        val trackNumber: Int? = null
    )

    fun parse(filenameWithExt: String, pattern: FilenamePattern): ParsedFilenameResult {
        val baseName = filenameWithExt.substringBeforeLast('.').trim()
        if (baseName.isEmpty()) return ParsedFilenameResult()

        return when (pattern) {
            FilenamePattern.ARTIST_HYPHEN_TITLE -> {
                val parts = baseName.split(" - ")
                if (parts.size >= 2) {
                    ParsedFilenameResult(
                        artist = parts[0].trim(),
                        title = parts.drop(1).joinToString(" - ").trim()
                    )
                } else {
                    ParsedFilenameResult(title = baseName)
                }
            }
            FilenamePattern.TRACK_HYPHEN_TITLE -> {
                val parts = baseName.split(" - ")
                if (parts.size >= 2) {
                    val num = parts[0].trim().toIntOrNull()
                    ParsedFilenameResult(
                        trackNumber = num,
                        title = parts.drop(1).joinToString(" - ").trim()
                    )
                } else {
                    ParsedFilenameResult(title = baseName)
                }
            }
            FilenamePattern.TRACK_DOT_TITLE -> {
                val dotIdx = baseName.indexOf('.')
                if (dotIdx > 0) {
                    val num = baseName.substring(0, dotIdx).trim().toIntOrNull()
                    val title = baseName.substring(dotIdx + 1).trim()
                    ParsedFilenameResult(trackNumber = num, title = title.ifEmpty { baseName })
                } else {
                    ParsedFilenameResult(title = baseName)
                }
            }
            FilenamePattern.ARTIST_ALBUM_TRACK_TITLE -> {
                val parts = baseName.split(" - ")
                if (parts.size >= 4) {
                    ParsedFilenameResult(
                        artist = parts[0].trim(),
                        album = parts[1].trim(),
                        trackNumber = parts[2].trim().toIntOrNull(),
                        title = parts.drop(3).joinToString(" - ").trim()
                    )
                } else {
                    ParsedFilenameResult(title = baseName)
                }
            }
            FilenamePattern.TITLE_ONLY -> {
                ParsedFilenameResult(title = baseName)
            }
        }
    }
}
