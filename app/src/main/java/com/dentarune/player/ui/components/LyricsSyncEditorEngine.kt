package com.dentarune.player.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import com.dentarune.player.data.model.MIN_LYRIC_GAP_DURATION_MS
import com.dentarune.player.data.model.TimedLyric
import com.dentarune.player.data.model.TimedWord
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

enum class LyricsSyncEditorMode {
    MARKUP,
    REVIEW
}

@Immutable
data class LyricsSyncActions(
    val isManualSync: Boolean = false,
    val onOpenSyncEditor: (LyricsSyncEditorMode) -> Unit = {},
    val onResetManualSync: () -> Unit = {}
)

val LocalLyricsSyncActions = compositionLocalOf { LyricsSyncActions() }

@Immutable
data class SyncDraftLine(
    val id: String,
    val text: String,
    val timeMs: Long?,
    val explicitEndMs: Long? = null,
    val words: List<TimedWord>? = null
)

@Immutable
data class PauseHintSuggestion(
    val previousLineIndex: Int,
    val suggestedEndMs: Long
)

@Immutable
data class SyncValidationReport(
    val correctedLines: List<SyncDraftLine>,
    val autoFixedMonotonicCount: Int,
    val duplicateTimeLineIds: Set<String>,
    val pastTrackEndLineIds: Set<String>
)

@Immutable
data class ReviewPauseSegment(
    val afterLineIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long
)

object LyricsSyncEditorEngine {

    const val DEFAULT_REACTION_COMPENSATION_MS: Long = 150L
    const val MIN_REACTION_COMPENSATION_MS: Long = 0L
    const val MAX_REACTION_COMPENSATION_MS: Long = 400L

    fun buildInitialDraftLines(
        lyrics: List<TimedLyric>,
        isSynced: Boolean
    ): List<SyncDraftLine> {
        return lyrics
            .filter { it.text.isNotBlank() }
            .mapIndexed { idx, line ->
                val explicitEnd = line.endMs ?: line.endTimeMs
                SyncDraftLine(
                    id = "sync_line_${idx}_${line.text.hashCode()}",
                    text = line.text.trim(),
                    timeMs = if (isSynced) line.timeMs.coerceAtLeast(0L) else null,
                    explicitEndMs = if (isSynced) explicitEnd?.takeIf { it > line.timeMs } else null,
                    words = if (isSynced) line.words else null
                )
            }
    }

    fun computeTapStartMs(
        rawPositionMs: Long,
        reactionCompensationMs: Long = DEFAULT_REACTION_COMPENSATION_MS
    ): Long {
        val comp = reactionCompensationMs.coerceIn(
            MIN_REACTION_COMPENSATION_MS,
            MAX_REACTION_COMPENSATION_MS
        )
        return (rawPositionMs - comp).coerceAtLeast(0L)
    }

    fun estimateLineDurationMs(text: String): Long {
        return com.dentarune.player.data.model.estimateLyricLineDurationMs(text)
    }

    fun computeEffectiveLineEndMs(
        lineStartMs: Long,
        text: String,
        explicitEndMs: Long?,
        nextLineStartMs: Long?
    ): Long {
        val estimatedEnd = lineStartMs + estimateLineDurationMs(text)
        val rawEnd = if (explicitEndMs != null && explicitEndMs > lineStartMs) {
            explicitEndMs
        } else {
            estimatedEnd
        }
        return if (nextLineStartMs != null && nextLineStartMs > lineStartMs) {
            min(rawEnd, nextLineStartMs)
        } else {
            rawEnd
        }
    }

    fun checkPauseHintSuggestion(
        previousLineIndex: Int,
        previousLine: SyncDraftLine,
        currentTapStartMs: Long
    ): PauseHintSuggestion? {
        val prevStart = previousLine.timeMs ?: return null
        if (previousLine.explicitEndMs != null && previousLine.explicitEndMs > prevStart) {
            return null
        }
        val estimatedDuration = estimateLineDurationMs(previousLine.text)
        val thresholdDelta = max(8_000L, estimatedDuration + 5_000L)
        val actualDelta = currentTapStartMs - prevStart
        if (actualDelta > thresholdDelta) {
            val suggestedEnd = (prevStart + estimatedDuration).coerceAtMost(currentTapStartMs - 500L)
            if (suggestedEnd > prevStart) {
                return PauseHintSuggestion(
                    previousLineIndex = previousLineIndex,
                    suggestedEndMs = suggestedEnd
                )
            }
        }
        return null
    }

    fun validateAndFixDraftLines(
        lines: List<SyncDraftLine>,
        trackDurationMs: Long
    ): SyncValidationReport {
        val corrected = ArrayList<SyncDraftLine>(lines.size)
        var autoFixedCount = 0
        var lastTimeMs = -1L

        for (line in lines) {
            val t = line.timeMs
            if (t == null) {
                corrected.add(line)
                continue
            }
            val fixedStart = if (lastTimeMs >= 0L && t < lastTimeMs) {
                autoFixedCount++
                lastTimeMs + 10L
            } else {
                t.coerceAtLeast(0L)
            }
            val fixedEnd = line.explicitEndMs?.let { end ->
                if (end <= fixedStart) null else end
            }
            val wordsDropped = fixedStart != t
            corrected.add(
                line.copy(
                    timeMs = fixedStart,
                    explicitEndMs = fixedEnd,
                    words = if (wordsDropped) null else line.words
                )
            )
            lastTimeMs = fixedStart
        }

        val duplicateIds = mutableSetOf<String>()
        val pastEndIds = mutableSetOf<String>()
        val timeCounts = HashMap<Long, MutableList<String>>()

        for (line in corrected) {
            val t = line.timeMs ?: continue
            timeCounts.getOrPut(t) { mutableListOf() }.add(line.id)
            if (trackDurationMs > 0L && t > trackDurationMs) {
                pastEndIds.add(line.id)
            }
        }
        for ((_, ids) in timeCounts) {
            if (ids.size > 1) {
                duplicateIds.addAll(ids)
            }
        }

        return SyncValidationReport(
            correctedLines = corrected,
            autoFixedMonotonicCount = autoFixedCount,
            duplicateTimeLineIds = duplicateIds,
            pastTrackEndLineIds = pastEndIds
        )
    }

    fun applyGlobalOffset(
        lines: List<SyncDraftLine>,
        offsetMs: Long
    ): List<SyncDraftLine> {
        if (offsetMs == 0L) return lines
        return lines.map { line ->
            val newStart = line.timeMs?.let { (it + offsetMs).coerceAtLeast(0L) }
            val newEnd = line.explicitEndMs?.let { (it + offsetMs).coerceAtLeast(0L) }
                ?.takeIf { newStart == null || it > newStart }
            val newWords = line.words?.map { w ->
                val ws = (w.startMs + offsetMs).coerceAtLeast(0L)
                val we = (w.endMs + offsetMs).coerceAtLeast(ws)
                w.copy(startMs = ws, endMs = we)
            }
            line.copy(
                timeMs = newStart,
                explicitEndMs = newEnd,
                words = newWords
            )
        }
    }

    fun computePauseSegments(lines: List<SyncDraftLine>): List<ReviewPauseSegment> {
        val result = mutableListOf<ReviewPauseSegment>()
        if (lines.isEmpty()) return result

        val firstStart = lines.first().timeMs
        if (firstStart != null && firstStart >= MIN_LYRIC_GAP_DURATION_MS) {
            result.add(
                ReviewPauseSegment(
                    afterLineIndex = -1,
                    startMs = 0L,
                    endMs = firstStart,
                    durationMs = firstStart
                )
            )
        }

        for (i in 0 until lines.lastIndex) {
            val cur = lines[i]
            val next = lines[i + 1]
            val curStart = cur.timeMs ?: continue
            val nextStart = next.timeMs ?: continue
            if (nextStart <= curStart) continue

            val curEnd = computeEffectiveLineEndMs(
                lineStartMs = curStart,
                text = cur.text,
                explicitEndMs = cur.explicitEndMs,
                nextLineStartMs = nextStart
            )
            val gap = nextStart - curEnd
            if (gap >= MIN_LYRIC_GAP_DURATION_MS) {
                result.add(
                    ReviewPauseSegment(
                        afterLineIndex = i,
                        startMs = curEnd,
                        endMs = nextStart,
                        durationMs = gap
                    )
                )
            }
        }
        return result
    }

    fun toTimedLyrics(
        lines: List<SyncDraftLine>,
        globalOffsetMs: Long = 0L
    ): List<TimedLyric> {
        val shifted = applyGlobalOffset(lines, globalOffsetMs)
        val validated = validateAndFixDraftLines(shifted, trackDurationMs = 0L).correctedLines
        return validated.mapIndexed { idx, item ->
            val startMs = item.timeMs ?: (idx * 3_000L)
            val nextStartMs = validated.getOrNull(idx + 1)?.timeMs
            val effectiveEnd = if (item.explicitEndMs != null && item.explicitEndMs > startMs) {
                if (nextStartMs != null && nextStartMs > startMs) {
                    min(item.explicitEndMs, nextStartMs)
                } else {
                    item.explicitEndMs
                }
            } else if (nextStartMs != null && nextStartMs > startMs) {
                val estEnd = startMs + estimateLineDurationMs(item.text)
                if (nextStartMs - estEnd >= MIN_LYRIC_GAP_DURATION_MS) {
                    estEnd
                } else {
                    null
                }
            } else {
                null
            }
            TimedLyric(
                timeMs = startMs,
                text = item.text,
                words = item.words,
                endTimeMs = effectiveEnd,
                endMs = effectiveEnd
            )
        }
    }

    fun formatTimestampMmSsCc(timeMs: Long?): String {
        if (timeMs == null || timeMs < 0L) return "--:--.--"
        val totalCentis = timeMs / 10L
        val centis = (totalCentis % 100L).toInt()
        val totalSeconds = totalCentis / 100L
        val seconds = (totalSeconds % 60L).toInt()
        val minutes = (totalSeconds / 60L).toInt()
        return String.format(Locale.ROOT, "%02d:%02d.%02d", minutes, seconds, centis)
    }

    fun parseTimestampMmSsCc(input: String): Long? {
        val trimmed = input.trim().removePrefix("[").removeSuffix("]")
        if (trimmed.isBlank()) return null
        val parts = trimmed.split(":")
        return try {
            when (parts.size) {
                2 -> {
                    val mins = parts[0].trim().toLong()
                    val secParts = parts[1].trim().replace(',', '.').split(".")
                    val secs = secParts[0].toLong()
                    val fracStr = secParts.getOrNull(1).orEmpty().padEnd(3, '0').take(3)
                    val millis = fracStr.toLongOrNull() ?: 0L
                    if (mins < 0 || secs !in 0..59) return null
                    (mins * 60_000L) + (secs * 1_000L) + millis
                }
                1 -> {
                    val secParts = parts[0].trim().replace(',', '.').split(".")
                    val secs = secParts[0].toLong()
                    val fracStr = secParts.getOrNull(1).orEmpty().padEnd(3, '0').take(3)
                    val millis = fracStr.toLongOrNull() ?: 0L
                    if (secs < 0) return null
                    (secs * 1_000L) + millis
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }
}
