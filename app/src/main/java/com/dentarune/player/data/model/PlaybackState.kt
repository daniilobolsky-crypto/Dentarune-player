package com.dentarune.player.data.model

import androidx.compose.runtime.Immutable

enum class RepeatMode {
    CONTINUE,
    ALL,
    ONE,
    OFF;

    fun next(): RepeatMode = when (this) {
        CONTINUE -> ALL
        ALL -> ONE
        ONE -> OFF
        OFF -> CONTINUE
    }
}

enum class ContinueMatchStrategy {
    SAME_ARTISTS,
    ALL_LIBRARY,
    SAME_GENRES
}

enum class ContinueExhaustedAction {
    REPEAT_COMBINED_QUEUE,
    REPEAT_ORIGINAL_QUEUE,
    RESHUFFLE_LIBRARY,
    STOP_PLAYBACK
}

@Immutable
sealed class PlaybackSource {
    data object None : PlaybackSource()
    data class AlbumSource(val albumId: Long, val albumTitle: String) : PlaybackSource()
    data class ArtistSource(val artistName: String) : PlaybackSource()
    data class PlaylistSource(val playlistId: Long, val playlistTitle: String) : PlaybackSource()
}

const val MAX_HISTORY_SIZE = 50

fun buildNormalizedHistory(
    history: List<AudioTrack>,
    appendTrack: AudioTrack? = null,
    excludeTrackId: Long? = null
): List<AudioTrack> {
    val combined = if (appendTrack != null && appendTrack.id != excludeTrackId) {
        history + appendTrack
    } else {
        history
    }
    val seen = HashSet<Long>(minOf(combined.size + 1, MAX_HISTORY_SIZE + 1))
    if (excludeTrackId != null) {
        seen.add(excludeTrackId)
    }
    val deduplicatedReversed = ArrayList<AudioTrack>(minOf(combined.size, MAX_HISTORY_SIZE))
    for (i in combined.lastIndex downTo 0) {
        val t = combined[i]
        if (seen.add(t.id)) {
            deduplicatedReversed.add(t)
            if (deduplicatedReversed.size >= MAX_HISTORY_SIZE) break
        }
    }
    return deduplicatedReversed.asReversed()
}

data class TrimAutoAppendedResult(
    val queue: List<AudioTrack>,
    val queueEntryIds: List<String>,
    val autoAppendedQueueEntryIds: Set<String>,
    val removedIndicesDescending: List<Int>,
    val removedCount: Int
)

fun trimUpcomingAutoAppendedEntries(
    queue: List<AudioTrack>,
    queueEntryIds: List<String>,
    autoAppendedQueueEntryIds: Set<String>,
    currentQueueIndex: Int
): TrimAutoAppendedResult {
    if (autoAppendedQueueEntryIds.isEmpty() || queue.isEmpty()) {
        return TrimAutoAppendedResult(
            queue = queue,
            queueEntryIds = queueEntryIds,
            autoAppendedQueueEntryIds = autoAppendedQueueEntryIds,
            removedIndicesDescending = emptyList(),
            removedCount = 0
        )
    }
    val safeCurrentIdx = currentQueueIndex.coerceAtLeast(-1)
    val maxCheckIndex = minOf(queue.lastIndex, queueEntryIds.lastIndex)
    if (safeCurrentIdx >= maxCheckIndex) {
        val retainedAutoIds = autoAppendedQueueEntryIds.intersect(queueEntryIds.toSet())
        return TrimAutoAppendedResult(
            queue = queue,
            queueEntryIds = queueEntryIds,
            autoAppendedQueueEntryIds = retainedAutoIds,
            removedIndicesDescending = emptyList(),
            removedCount = 0
        )
    }

    val indicesToRemove = HashSet<Int>()
    val removedEntryIds = HashSet<String>()
    for (i in (safeCurrentIdx + 1)..maxCheckIndex) {
        val entryId = queueEntryIds[i]
        if (entryId in autoAppendedQueueEntryIds) {
            indicesToRemove.add(i)
            removedEntryIds.add(entryId)
        }
    }

    if (indicesToRemove.isEmpty()) {
        val retainedAutoIds = autoAppendedQueueEntryIds.intersect(queueEntryIds.toSet())
        return TrimAutoAppendedResult(
            queue = queue,
            queueEntryIds = queueEntryIds,
            autoAppendedQueueEntryIds = retainedAutoIds,
            removedIndicesDescending = emptyList(),
            removedCount = 0
        )
    }

    val filteredQueue = ArrayList<AudioTrack>(queue.size - indicesToRemove.size)
    val filteredEntryIds = ArrayList<String>((queueEntryIds.size - indicesToRemove.size).coerceAtLeast(0))
    for (i in queue.indices) {
        if (i !in indicesToRemove) {
            filteredQueue.add(queue[i])
            if (i < queueEntryIds.size) {
                filteredEntryIds.add(queueEntryIds[i])
            }
        }
    }
    val remainingAutoIds = (autoAppendedQueueEntryIds - removedEntryIds)
        .intersect(filteredEntryIds.toSet())

    return TrimAutoAppendedResult(
        queue = filteredQueue,
        queueEntryIds = filteredEntryIds,
        autoAppendedQueueEntryIds = remainingAutoIds,
        removedIndicesDescending = indicesToRemove.sortedDescending(),
        removedCount = indicesToRemove.size
    )
}

@Immutable
data class PlaybackState(
    val currentTrack: AudioTrack? = null,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isBuffering: Boolean = false,
    val isShuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.CONTINUE,
    val continueMatchStrategy: ContinueMatchStrategy = ContinueMatchStrategy.SAME_ARTISTS,
    val continueExhaustedAction: ContinueExhaustedAction = ContinueExhaustedAction.REPEAT_COMBINED_QUEUE,
    val removedQueueTrackIds: Set<Long> = emptySet(),
    val queue: List<AudioTrack> = emptyList(),
    val queueEntryIds: List<String> = emptyList(),
    val autoAppendedQueueEntryIds: Set<String> = emptySet(),
    val currentQueueIndex: Int = -1,
    val originalContextTracks: List<AudioTrack> = emptyList(),
    val playHistory: List<AudioTrack> = emptyList(),
    val playbackSource: PlaybackSource = PlaybackSource.None
) {
    val upcomingQueue: List<AudioTrack>
        get() = when {
            queue.isEmpty() || currentQueueIndex >= queue.size -> emptyList()
            currentQueueIndex in queue.indices -> queue.drop(currentQueueIndex + 1)
            else -> queue
        }

    val upcomingQueueEntryIds: List<String>
        get() = when {
            queueEntryIds.isEmpty() || currentQueueIndex >= queueEntryIds.size -> emptyList()
            currentQueueIndex in queueEntryIds.indices -> queueEntryIds.drop(currentQueueIndex + 1)
            else -> queueEntryIds
        }

    val progress: Float
        get() = if (durationMs > 0) (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    fun formatDuration(): String = formatTimeSeconds((durationMs / 1000L).coerceAtLeast(0L))

    fun toUiState(): PlaybackUiState = PlaybackUiState(
        currentTrack = currentTrack,
        isPlaying = isPlaying,
        durationMs = durationMs,
        isBuffering = isBuffering,
        isShuffle = isShuffle,
        repeatMode = repeatMode,
        continueMatchStrategy = continueMatchStrategy,
        continueExhaustedAction = continueExhaustedAction,
        removedQueueTrackIds = removedQueueTrackIds,
        queue = queue,
        queueEntryIds = queueEntryIds,
        autoAppendedQueueEntryIds = autoAppendedQueueEntryIds,
        currentQueueIndex = currentQueueIndex,
        originalContextTracks = originalContextTracks,
        playHistory = playHistory,
        playbackSource = playbackSource
    )

    fun toProgress(): PlaybackProgress = PlaybackProgress(
        positionMs = currentPositionMs,
        durationMs = durationMs
    )
}

@Immutable
data class PlaybackUiState(
    val currentTrack: AudioTrack? = null,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0L,
    val isBuffering: Boolean = false,
    val isShuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.CONTINUE,
    val continueMatchStrategy: ContinueMatchStrategy = ContinueMatchStrategy.SAME_ARTISTS,
    val continueExhaustedAction: ContinueExhaustedAction = ContinueExhaustedAction.REPEAT_COMBINED_QUEUE,
    val removedQueueTrackIds: Set<Long> = emptySet(),
    val queue: List<AudioTrack> = emptyList(),
    val queueEntryIds: List<String> = emptyList(),
    val autoAppendedQueueEntryIds: Set<String> = emptySet(),
    val currentQueueIndex: Int = -1,
    val originalContextTracks: List<AudioTrack> = emptyList(),
    val playHistory: List<AudioTrack> = emptyList(),
    val playbackSource: PlaybackSource = PlaybackSource.None
) {
    val upcomingQueue: List<AudioTrack>
        get() = when {
            queue.isEmpty() || currentQueueIndex >= queue.size -> emptyList()
            currentQueueIndex in queue.indices -> queue.drop(currentQueueIndex + 1)
            else -> queue
        }

    val upcomingQueueEntryIds: List<String>
        get() = when {
            queueEntryIds.isEmpty() || currentQueueIndex >= queueEntryIds.size -> emptyList()
            currentQueueIndex in queueEntryIds.indices -> queueEntryIds.drop(currentQueueIndex + 1)
            else -> queueEntryIds
        }

    fun formatDuration(): String = formatTimeSeconds((durationMs / 1000L).coerceAtLeast(0L))

    fun isSameUiStateWithIdentityLists(other: PlaybackUiState): Boolean {
        return currentTrack == other.currentTrack &&
            isPlaying == other.isPlaying &&
            durationMs == other.durationMs &&
            isBuffering == other.isBuffering &&
            isShuffle == other.isShuffle &&
            repeatMode == other.repeatMode &&
            continueMatchStrategy == other.continueMatchStrategy &&
            continueExhaustedAction == other.continueExhaustedAction &&
            removedQueueTrackIds == other.removedQueueTrackIds &&
            autoAppendedQueueEntryIds == other.autoAppendedQueueEntryIds &&
            currentQueueIndex == other.currentQueueIndex &&
            playbackSource == other.playbackSource &&
            queue === other.queue &&
            queueEntryIds === other.queueEntryIds &&
            originalContextTracks === other.originalContextTracks &&
            playHistory === other.playHistory
    }
}

@Immutable
data class PlaybackProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    fun formatPosition(): String = formatTimeSeconds((positionMs / 1000L).coerceAtLeast(0L))

    fun formatDuration(): String = formatTimeSeconds((durationMs / 1000L).coerceAtLeast(0L))
}

fun formatTimeSeconds(totalSeconds: Long): String {
    val clamped = totalSeconds.coerceAtLeast(0L)
    val minutes = clamped / 60L
    val seconds = clamped % 60L
    return if (seconds < 10L) "$minutes:0$seconds" else "$minutes:$seconds"
}

