package com.dentarune.player.data.model

data class TimedWord(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

const val MIN_LYRIC_GAP_DURATION_MS: Long = 7_000L

fun estimateLyricLineDurationMs(text: String): Long {
    var rawMs = 0L
    for (ch in text) {
        if (ch.isWhitespace()) {
            rawMs += 40L
        } else if (
            ch in '\u3040'..'\u30FF' ||
            ch in '\u31F0'..'\u31FF' ||
            ch in '\u4E00'..'\u9FFF' ||
            ch in '\u3400'..'\u4DBF' ||
            ch in '\uAC00'..'\uD7AF' ||
            ch in '\u1100'..'\u11FF' ||
            ch in '\u3130'..'\u318F'
        ) {
            rawMs += 180L
        } else {
            rawMs += 85L
        }
    }
    return rawMs.coerceIn(2_500L, 6_500L)
}

data class TimedLyric(
    val timeMs: Long,
    val text: String,
    val words: List<TimedWord>? = null,
    val endTimeMs: Long? = words?.maxOfOrNull { it.endMs },
    val endMs: Long? = endTimeMs ?: words?.maxOfOrNull { it.endMs }
) {

    val explicitEndMs: Long?
        get() {
            val wordsEnd = words?.maxOfOrNull { it.endMs } ?: 0L
            val candidate = maxOf(endMs ?: 0L, endTimeMs ?: 0L, wordsEnd)
            return candidate.takeIf { it > timeMs }
        }

    fun effectiveEndTimeMs(nextLineStartMs: Long? = null): Long {
        val explicit = explicitEndMs
        if (explicit != null) return explicit
        val fallback = nextLineStartMs ?: (timeMs + 5_000L)
        return fallback.coerceAtLeast(timeMs + 400L)
    }

    fun computeLineEndForGapMs(nextLineStartMs: Long? = null): Long {
        val rawEnd = explicitEndMs ?: (timeMs + estimateLyricLineDurationMs(text))
        return if (nextLineStartMs != null && nextLineStartMs > timeMs) {
            minOf(rawEnd, nextLineStartMs)
        } else {
            rawEnd
        }
    }
}

enum class LyricsFetchStatus {
    FOUND,
    NOT_FOUND,
    NETWORK_ERROR
}

data class TrackLyricsResult(
    val lines: List<TimedLyric>,
    val isSynced: Boolean = true,
    val sourceName: String = "",
    val hasWordTiming: Boolean = false,
    val fetchStatus: LyricsFetchStatus = if (lines.isNotEmpty()) LyricsFetchStatus.FOUND else LyricsFetchStatus.NOT_FOUND,
    val isPinned: Boolean = false,
    val isHidden: Boolean = false
) {
    val sourceLabel: String get() = sourceName
}

data class LyricsDownloadSummary(
    val totalTracksToSearch: Int = 0,
    val foundCount: Int = 0,
    val notFoundCount: Int = 0,
    val failedCount: Int = 0,
    val interruptedByNetworkOrWifi: Boolean = false,
    val waitingForWifi: Boolean = false
) {
    val loadedCount: Int get() = foundCount
    val hasAnyActivity: Boolean get() = totalTracksToSearch > 0 || foundCount > 0 || notFoundCount > 0 || failedCount > 0
}

