package com.dentarune.player.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dentarune.player.data.model.MIN_LYRIC_GAP_DURATION_MS
import com.dentarune.player.data.model.TimedLyric
import com.dentarune.player.data.model.TimedWord
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.theme.AppTheme
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

internal const val LYRICS_USER_SCROLL_IDLE_RETURN_MS = 7_000L

internal sealed interface LyricsDisplayItem {
    val itemKey: Any

    data class Line(
        val index: Int,
        val lyric: TimedLyric,
        val resolvedEndMs: Long
    ) : LyricsDisplayItem {
        override val itemKey: Any = "line_${index}_${lyric.timeMs}"
    }

    data class Gap(
        val startMs: Long,
        val endMs: Long,
        val afterLineIndex: Int = -1
    ) : LyricsDisplayItem {
        override val itemKey: Any = "gap_$startMs"
    }
}

internal fun buildLyricsDisplayItems(
    lyrics: List<TimedLyric>,
    isSynced: Boolean
): List<LyricsDisplayItem> {
    if (lyrics.isEmpty()) return emptyList()
    if (!isSynced) {
        return lyrics.mapIndexed { idx, line ->
            LyricsDisplayItem.Line(index = idx, lyric = line, resolvedEndMs = line.timeMs)
        }
    }

    val items = ArrayList<LyricsDisplayItem>(lyrics.size * 2)
    val firstStartMs = lyrics.first().timeMs
    if (firstStartMs >= MIN_LYRIC_GAP_DURATION_MS) {
        items.add(
            LyricsDisplayItem.Gap(
                startMs = 0L,
                endMs = firstStartMs,
                afterLineIndex = -1
            )
        )
    }

    var maxClusterEndMs = 0L
    for (i in lyrics.indices) {
        val current = lyrics[i]
        val nextDistinctStartMs = (i + 1 until lyrics.size)
            .asSequence()
            .map { lyrics[it].timeMs }
            .firstOrNull { it > current.timeMs }
        val minSingDurationMs = if (nextDistinctStartMs != null && nextDistinctStartMs > current.timeMs) {
            minOf(2_000L, (nextDistinctStartMs - current.timeMs) / 2L)
        } else {
            2_000L
        }
        val rawResolvedEndMs = current.computeLineEndForGapMs(nextDistinctStartMs)
        val resolvedEndMs = if (nextDistinctStartMs != null && nextDistinctStartMs > current.timeMs) {
            maxOf(rawResolvedEndMs, current.timeMs + minSingDurationMs).coerceAtMost(nextDistinctStartMs)
        } else {
            maxOf(rawResolvedEndMs, current.timeMs + minSingDurationMs)
        }
        maxClusterEndMs = maxOf(maxClusterEndMs, resolvedEndMs)

        items.add(
            LyricsDisplayItem.Line(
                index = i,
                lyric = current,
                resolvedEndMs = resolvedEndMs
            )
        )

        if (i + 1 < lyrics.size) {
            val nextStartMs = lyrics[i + 1].timeMs
            if (nextStartMs - maxClusterEndMs >= MIN_LYRIC_GAP_DURATION_MS) {
                items.add(
                    LyricsDisplayItem.Gap(
                        startMs = maxClusterEndMs,
                        endMs = nextStartMs,
                        afterLineIndex = i
                    )
                )
            }
        }
    }

    return items
}

internal data class GapIndicatorVisualState(
    val overallProgress: Float,
    val dotFills: FloatArray,
    val dotPulses: FloatArray,
    val breathingScale: Float,
    val exitScaleMultiplier: Float,
    val groupScale: Float,
    val groupAlpha: Float
)

internal fun computeGapIndicatorVisualState(
    startMs: Long,
    endMs: Long,
    posMs: Long,
    breathingTimeMs: Long = posMs
): GapIndicatorVisualState {
    val safeEndMs = maxOf(startMs + 1L, endMs)
    val durationMs = (safeEndMs - startMs).coerceAtLeast(1L)
    val clampedPos = posMs.coerceIn(startMs, safeEndMs)
    val overallProgress = ((clampedPos - startMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    val dotFills = FloatArray(3)
    val dotPulses = FloatArray(3)
    for (dotIdx in 0..2) {
        val thirdStart = dotIdx / 3f
        val rawDotP = ((overallProgress - thirdStart) * 3f).coerceIn(0f, 1f)
        val smoothFill = FastOutSlowInEasing.transform(rawDotP)
        dotFills[dotIdx] = smoothFill
        dotPulses[dotIdx] = if (rawDotP > 0f && rawDotP < 1f) {
            sin(PI * rawDotP.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    val breathingPhase = (breathingTimeMs.toDouble() / 1_200.0) * 2.0 * PI
    val breathingScale = 1f + 0.08f * sin(breathingPhase).toFloat()

    val exitWindowMs = minOf(450L, (durationMs / 4L).coerceAtLeast(1L))
    val remainingMs = (endMs - clampedPos).coerceAtLeast(0L)
    val exitScaleMultiplier: Float
    val groupAlpha: Float
    if (remainingMs < exitWindowMs) {
        val rawExit = 1f - (remainingMs.toFloat() / exitWindowMs.toFloat())
        val easedExit = FastOutSlowInEasing.transform(rawExit.coerceIn(0f, 1f))
        exitScaleMultiplier = 1f + 0.18f * easedExit
        groupAlpha = (1f - easedExit).coerceIn(0f, 1f)
    } else {
        exitScaleMultiplier = 1f
        groupAlpha = 1f
    }

    return GapIndicatorVisualState(
        overallProgress = overallProgress,
        dotFills = dotFills,
        dotPulses = dotPulses,
        breathingScale = breathingScale,
        exitScaleMultiplier = exitScaleMultiplier,
        groupScale = breathingScale * exitScaleMultiplier,
        groupAlpha = groupAlpha
    )
}

@Composable
fun LyricsView(
    lyrics: List<TimedLyric>,
    currentPositionMs: Long,
    glowColor: Color,
    isPlaying: Boolean = true,
    isSynced: Boolean = true,
    hasWordTiming: Boolean = false,
    sourceName: String = "",
    isLoading: Boolean = false,
    isPinned: Boolean = false,
    isUserHidden: Boolean = false,
    isManualSync: Boolean = LocalLyricsSyncActions.current.isManualSync,
    onOpenIncorrectLyrics: (expandCustomQuery: Boolean) -> Unit = {},
    onOpenSyncEditor: (LyricsSyncEditorMode) -> Unit = LocalLyricsSyncActions.current.onOpenSyncEditor,
    onResetManualSync: () -> Unit = LocalLyricsSyncActions.current.onResetManualSync,
    onSeekTo: (Long) -> Unit = {},
    isLandscape: Boolean = false,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val readableGlow = palette.readableAccent(glowColor)
    val onReadableGlow = if (com.dentarune.player.ui.theme.calculateWcagContrast(Color.Black, readableGlow) >= 4.5) {
        Color.Black
    } else {
        Color.White
    }
    val density = LocalDensity.current
    val layoutProfile = com.dentarune.player.ui.layout.LocalLayoutProfile.current
    val lyricsScaleFactor = if (layoutProfile.widthClass != com.dentarune.player.ui.layout.WindowWidthClass.COMPACT) 1.20f else 1.0f

    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val currentPosState = rememberUpdatedState(currentPositionMs)
    val extrapolatedPositionState = remember { mutableLongStateOf(currentPositionMs) }
    val lineSyncPositionState = remember { mutableLongStateOf(currentPositionMs) }
    val anchorPositionState = remember { mutableLongStateOf(currentPositionMs) }
    val anchorElapsedMsState = remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    val effectiveHasWordTiming = remember(lyrics, hasWordTiming, isSynced) {
        isSynced && (hasWordTiming || lyrics.any { !it.words.isNullOrEmpty() })
    }

    LaunchedEffect(currentPositionMs, isSynced) {
        if (isSynced) {
            anchorPositionState.longValue = currentPositionMs
            anchorElapsedMsState.longValue = SystemClock.elapsedRealtime()
            extrapolatedPositionState.longValue = currentPositionMs
            lineSyncPositionState.longValue = currentPositionMs
        }
    }

    val displayItems = remember(lyrics, isSynced) {
        buildLyricsDisplayItems(lyrics = lyrics, isSynced = isSynced)
    }

    LaunchedEffect(displayItems, currentPositionMs, isPlaying, isSynced, isResumed) {
        if (!isSynced) return@LaunchedEffect
        if (!isPlaying || !isResumed) {
            lineSyncPositionState.longValue = currentPositionMs
            return@LaunchedEffect
        }
        while (true) {
            val nowPos = anchorPositionState.longValue +
                (SystemClock.elapsedRealtime() - anchorElapsedMsState.longValue).coerceIn(0L, 1_200L)
            lineSyncPositionState.longValue = nowPos
            var nextBoundaryMs = Long.MAX_VALUE
            for (item in displayItems) {
                when (item) {
                    is LyricsDisplayItem.Line -> {
                        if (item.lyric.timeMs > nowPos && item.lyric.timeMs < nextBoundaryMs) {
                            nextBoundaryMs = item.lyric.timeMs
                        }
                    }
                    is LyricsDisplayItem.Gap -> {
                        if (item.startMs > nowPos && item.startMs < nextBoundaryMs) {
                            nextBoundaryMs = item.startMs
                        }
                        if (item.endMs > nowPos && item.endMs < nextBoundaryMs) {
                            nextBoundaryMs = item.endMs
                        }
                    }
                }
            }
            if (nextBoundaryMs == Long.MAX_VALUE) break
            val waitMs = (nextBoundaryMs - nowPos).coerceIn(8L, 260L)
            kotlinx.coroutines.delay(waitMs)
        }
    }

    val activeGap by remember(displayItems, isSynced) {
        derivedStateOf {
            val posMs = lineSyncPositionState.longValue
            if (!isSynced) {
                null
            } else {
                displayItems.asSequence()
                    .filterIsInstance<LyricsDisplayItem.Gap>()
                    .firstOrNull { posMs >= it.startMs && posMs < it.endMs }
            }
        }
    }

    val shouldRunHighFreqLoop = isPlaying && isSynced && isResumed && (effectiveHasWordTiming || activeGap != null)

    LaunchedEffect(isPlaying, isResumed, isSynced) {
        if (isPlaying && isResumed && isSynced) {
            anchorPositionState.longValue = currentPosState.value
            anchorElapsedMsState.longValue = SystemClock.elapsedRealtime()
        }
    }

    LaunchedEffect(shouldRunHighFreqLoop, isSynced) {
        if (shouldRunHighFreqLoop) {
            while (true) {
                withFrameNanos {
                    val deltaMs = (SystemClock.elapsedRealtime() - anchorElapsedMsState.longValue)
                        .coerceIn(0L, 1_200L)
                    extrapolatedPositionState.longValue = anchorPositionState.longValue + deltaMs
                }
            }
        } else if (isSynced) {
            extrapolatedPositionState.longValue = currentPosState.value
        }
    }

    val activeIndices by remember(lyrics, isSynced) {
        derivedStateOf {
            val posMs = lineSyncPositionState.longValue
            val gap = activeGap
            if (!isSynced || lyrics.isEmpty() || gap != null) {
                emptySet()
            } else if (posMs < lyrics.first().timeMs) {
                emptySet()
            } else {
                computeActiveLyricIndices(lyrics, posMs)
            }
        }
    }

    val lastStartedLineIndex by remember(lyrics, isSynced) {
        derivedStateOf {
            val posMs = lineSyncPositionState.longValue
            if (!isSynced || lyrics.isEmpty()) {
                -1
            } else {
                val gap = activeGap
                if (gap != null) {
                    gap.afterLineIndex
                } else {
                    lyrics.indexOfLast { it.timeMs <= posMs }
                }
            }
        }
    }

    val activeDisplayIndex by remember(displayItems, lyrics, isSynced) {
        derivedStateOf {
            val posMs = lineSyncPositionState.longValue
            if (!isSynced || displayItems.isEmpty()) {
                -1
            } else {
                val gap = activeGap
                if (gap != null) {
                    displayItems.indexOfFirst {
                        it is LyricsDisplayItem.Gap && it.startMs == gap.startMs
                    }
                } else {
                    val lineIdx = lyrics.indexOfLast { it.timeMs <= posMs }.coerceAtLeast(0)
                    displayItems.indexOfFirst {
                        it is LyricsDisplayItem.Line && it.index == lineIdx
                    }
                }
            }
        }
    }

    var isFingerDown by remember { mutableStateOf(false) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var isUserScrolledAway by remember { mutableStateOf(false) }
    var lastUserInteractionTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(lyrics, isSynced) {
        isUserScrolledAway = false
        isFingerDown = false
    }

    suspend fun scrollToActiveItem(targetIndex: Int) {
        if (!isSynced || targetIndex < 0 || displayItems.isEmpty()) return
        val basePortraitOffsetPx = with(density) { 62.dp.roundToPx() }
        val fallbackSingleRowStepPx = with(density) { (24.dp + 16.dp + 14.dp).roundToPx() }
        val layoutInfo = listState.layoutInfo
        val measuredSingleRowStepPx = layoutInfo.visibleItemsInfo
            .filter { it.index != targetIndex && it.size > with(density) { 30.dp.roundToPx() } }
            .map { it.size }
            .minOrNull()
            ?.coerceIn(
                with(density) { 40.dp.roundToPx() },
                with(density) { 68.dp.roundToPx() }
            ) ?: fallbackSingleRowStepPx

        val targetDownwardOffsetPx = if (isLandscape) {
            (basePortraitOffsetPx - measuredSingleRowStepPx)
                .coerceAtLeast(with(density) { 8.dp.roundToPx() })
        } else {
            basePortraitOffsetPx
        }

        isProgrammaticScroll = true
        try {
            val visibleTarget = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
            if (visibleTarget != null) {
                val exactDeltaPx = (visibleTarget.offset - targetDownwardOffsetPx).toFloat()
                if (abs(exactDeltaPx) > 1.5f) {
                    listState.animateScrollBy(
                        value = exactDeltaPx,
                        animationSpec = spring(
                            dampingRatio = 0.88f,
                            stiffness = 145f,
                            visibilityThreshold = 0.5f
                        )
                    )
                }
            } else {
                listState.animateScrollToItem(
                    index = targetIndex,
                    scrollOffset = -targetDownwardOffsetPx
                )
            }
        } finally {
            isProgrammaticScroll = false
        }
    }

    LaunchedEffect(listState.isScrollInProgress, isProgrammaticScroll, isSynced) {
        if (isSynced && listState.isScrollInProgress && !isProgrammaticScroll) {
            isUserScrolledAway = true
            lastUserInteractionTick = SystemClock.elapsedRealtime()
        }
    }

    LaunchedEffect(activeDisplayIndex, isSynced, isLandscape) {
        if (isSynced && activeDisplayIndex >= 0 && displayItems.isNotEmpty()) {
            if (!isUserScrolledAway && !isFingerDown) {
                scrollToActiveItem(activeDisplayIndex)
            }
        }
    }

    LaunchedEffect(
        isSynced,
        isUserScrolledAway,
        isFingerDown,
        listState.isScrollInProgress,
        lastUserInteractionTick
    ) {
        if (isSynced && isUserScrolledAway && !isFingerDown && !listState.isScrollInProgress) {
            kotlinx.coroutines.delay(LYRICS_USER_SCROLL_IDLE_RETURN_MS)
            if (!isFingerDown && !listState.isScrollInProgress && activeDisplayIndex >= 0) {
                isUserScrolledAway = false
                scrollToActiveItem(activeDisplayIndex)
            }
        }
    }

    if (lyrics.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.lyricsLoadingLabel,
                        color = palette.textTertiary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else if (isUserHidden) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(palette.cardElevated)
                            .border(1.dp, palette.border, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicOff,
                            contentDescription = null,
                            tint = palette.textTertiary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = strings.lyricsHiddenForTrackTitle,
                        color = palette.textSecondary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("lyrics_hidden_for_track_text")
                    )
                    Button(
                        onClick = { onOpenIncorrectLyrics(true) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = readableGlow,
                            contentColor = onReadableGlow
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 11.dp),
                        modifier = Modifier.testTag("lyrics_hidden_find_manually_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.findLyricsManuallyButton,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(readableGlow.copy(alpha = 0.14f))
                            .border(1.dp, readableGlow.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = readableGlow,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = strings.lyricsNotFoundEmptyTitle,
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("lyrics_not_found_empty_text")
                    )
                    Text(
                        text = strings.lyricsNotFoundEmptySubtitle,
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .testTag("lyrics_not_found_empty_subtitle")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = { onOpenIncorrectLyrics(true) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = readableGlow,
                            contentColor = onReadableGlow
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
                        modifier = Modifier.testTag("lyrics_empty_find_manually_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.findLyricsManuallyButton,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    OutlinedButton(
                        onClick = { onOpenIncorrectLyrics(false) },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("lyrics_empty_change_search_params_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = strings.changeSearchParamsButton,
                            tint = palette.textTertiary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.changeSearchParamsButton,
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isSynced) readableGlow.copy(alpha = 0.16f) else palette.cardElevated
                    )
                    .border(
                        width = 1.dp,
                        color = if (isSynced) readableGlow.copy(alpha = 0.45f) else palette.border,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (isSynced) readableGlow else palette.textSecondary)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        effectiveHasWordTiming -> strings.wordSyncedBadge
                        isSynced -> strings.syncedBadge
                        else -> strings.unsyncedBadge
                    },
                    color = if (isSynced) palette.textPrimary else palette.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            var showHeaderFlagMenu by remember { mutableStateOf(false) }

            Box {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showHeaderFlagMenu = true }
                        .testTag("lyrics_header_incorrect_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Flag,
                        contentDescription = strings.incorrectLyricsLink,
                        tint = palette.textTertiary.copy(alpha = 0.65f),
                        modifier = Modifier.size(16.dp)
                    )
                }
                LyricsFlagDropdownMenu(
                    expanded = showHeaderFlagMenu,
                    isSynced = isSynced,
                    isManualSync = isManualSync,
                    readableGlow = readableGlow,
                    onDismiss = { showHeaderFlagMenu = false },
                    onChangeLyrics = {
                        showHeaderFlagMenu = false
                        onOpenIncorrectLyrics(false)
                    },
                    onOpenSyncEditor = { mode ->
                        showHeaderFlagMenu = false
                        onOpenSyncEditor(mode)
                    },
                    onResetManualSync = {
                        showHeaderFlagMenu = false
                        onResetManualSync()
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val listContentPadding = if (isLandscape) {
            PaddingValues(top = 32.dp, bottom = 56.dp, start = 14.dp, end = 14.dp)
        } else {
            PaddingValues(top = 36.dp, bottom = 84.dp, start = 14.dp, end = 14.dp)
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalFadingEdge(listState, topEdgeHeight = 32.dp, bottomEdgeHeight = 36.dp)
                .pointerInput(isSynced) {
                    if (!isSynced) return@pointerInput
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        isFingerDown = true
                        lastUserInteractionTick = SystemClock.elapsedRealtime()
                        try {
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.any { it.positionChanged() }) {
                                    isUserScrolledAway = true
                                    lastUserInteractionTick = SystemClock.elapsedRealtime()
                                }
                            } while (event.changes.any { it.pressed })
                        } finally {
                            isFingerDown = false
                            lastUserInteractionTick = SystemClock.elapsedRealtime()
                        }
                    }
                }
                .clipToBounds(),
            contentPadding = listContentPadding,
            verticalArrangement = Arrangement.Top
        ) {
            itemsIndexed(
                items = displayItems,
                key = { _, item -> item.itemKey }
            ) { _, item ->
                when (item) {
                    is LyricsDisplayItem.Gap -> {
                        val isGapActive = isSynced && activeGap?.startMs == item.startMs
                        LyricGapIndicatorItem(
                            gap = item,
                            isActive = isGapActive,
                            glowColor = glowColor,
                            positionMsProvider = { extrapolatedPositionState.longValue },
                            onSeekTo = { targetMs ->
                                isUserScrolledAway = false
                                onSeekTo(targetMs)
                            }
                        )
                    }

                    is LyricsDisplayItem.Line -> {
                        val index = item.index
                        val lyric = item.lyric
                        val isActive = isSynced && index in activeIndices
                        val gap = activeGap
                        val distanceFromActive = when {
                            !isSynced -> 0
                            isActive -> 0
                            gap != null -> {
                                if (index <= gap.afterLineIndex) {
                                    (gap.afterLineIndex - index) + 1
                                } else {
                                    index - gap.afterLineIndex
                                }
                            }
                            activeIndices.isNotEmpty() -> activeIndices.minOf { abs(index - it) }
                            lastStartedLineIndex >= 0 -> abs(index - lastStartedLineIndex).coerceAtLeast(1)
                            else -> (index + 1).coerceAtLeast(1)
                        }

                        val targetScale = when {
                            !isSynced -> 1.0f
                            isActive -> 1.05f
                            distanceFromActive == 1 -> 0.95f
                            else -> 0.91f
                        }

                        val targetAlpha = when {
                            !isSynced -> 1.0f
                            isActive -> 1.0f
                            distanceFromActive == 1 -> 0.56f
                            distanceFromActive == 2 -> 0.34f
                            distanceFromActive == 3 -> 0.22f
                            else -> 0.15f
                        }
                        val focusFraction by animateFloatAsState(
                            targetValue = if (isSynced && isActive) 1f else 0f,
                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 185f),
                            label = "LyricFocusFraction"
                        )
                        val scale by animateFloatAsState(
                            targetValue = targetScale,
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 195f),
                            label = "LyricScale"
                        )
                        val alpha by animateFloatAsState(
                            targetValue = targetAlpha,
                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 180f),
                            label = "LyricAlpha"
                        )


                        val clickModifier = if (isSynced) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                isUserScrolledAway = false
                                onSeekTo(lyric.timeMs)
                            }
                        } else {
                            Modifier
                        }

                        val isLastLine = index == lyrics.lastIndex
                        val isPastLine = isSynced && !isActive && index <= lastStartedLineIndex
                        val activeShadowAlpha = if (palette.isLight) 0.08f else 0.16f

                        val targetTextColor = when {
                            !isSynced -> palette.textPrimary.copy(alpha = 0.90f)
                            isActive -> palette.textPrimary
                            isPastLine -> palette.textSecondary
                            else -> palette.textPrimary.copy(alpha = 0.72f)
                        }
                        val animatedTextColor by animateColorAsState(
                            targetValue = targetTextColor,
                            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                            label = "LyricTextColor"
                        )
                        val verticalFloatShiftPx = with(density) { 4.dp.toPx() }
                        val targetShiftFactor = when {
                            !isSynced || isActive -> 0f
                            isPastLine -> -1f
                            else -> 1f
                        }
                        val animatedShiftFactor by animateFloatAsState(
                            targetValue = targetShiftFactor,
                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 185f),
                            label = "LyricVerticalShift"
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = if (isLastLine) 0.dp else 16.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationY = animatedShiftFactor * verticalFloatShiftPx
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                    this.alpha = alpha
                                }
                                .then(clickModifier)
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            val words = lyric.words
                            if ((isActive || focusFraction > 0.03f) && isSynced && !words.isNullOrEmpty()) {

                                WordSyncedActiveLyricLine(
                                    text = lyric.text,
                                    words = words,
                                    glowColor = readableGlow,
                                    positionMsProvider = { extrapolatedPositionState.longValue }
                                )
                            } else {

                                Text(
                                    text = lyric.text,
                                    color = animatedTextColor,
                                    fontSize = if (isSynced) (25f * lyricsScaleFactor).sp else (22f * lyricsScaleFactor).sp,
                                    fontWeight = if (isSynced) FontWeight.Bold else FontWeight.SemiBold,
                                    lineHeight = if (isSynced) (33f * lyricsScaleFactor).sp else (30f * lyricsScaleFactor).sp,
                                    textAlign = TextAlign.Start,
                                    style = if (isSynced && focusFraction > 0.02f) {
                                        TextStyle(
                                            shadow = Shadow(
                                                color = palette.textPrimary.copy(alpha = activeShadowAlpha * focusFraction),
                                                offset = Offset.Zero,
                                                blurRadius = 10f * focusFraction
                                            )
                                        )
                                    } else {
                                        TextStyle.Default
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            item(key = "incorrect_lyrics_footer") {
                var showFooterFlagMenu by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showFooterFlagMenu = true }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("lyrics_footer_incorrect_link")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = strings.incorrectLyricsLink,
                                tint = palette.textTertiary.copy(alpha = 0.6f),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.incorrectLyricsLink,
                                color = palette.textTertiary.copy(alpha = 0.6f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        LyricsFlagDropdownMenu(
                            expanded = showFooterFlagMenu,
                            isSynced = isSynced,
                            isManualSync = isManualSync,
                            readableGlow = readableGlow,
                            onDismiss = { showFooterFlagMenu = false },
                            onChangeLyrics = {
                                showFooterFlagMenu = false
                                onOpenIncorrectLyrics(false)
                            },
                            onOpenSyncEditor = { mode ->
                                showFooterFlagMenu = false
                                onOpenSyncEditor(mode)
                            },
                            onResetManualSync = {
                                showFooterFlagMenu = false
                                onResetManualSync()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsFlagDropdownMenu(
    expanded: Boolean,
    isSynced: Boolean,
    isManualSync: Boolean,
    readableGlow: Color,
    onDismiss: () -> Unit,
    onChangeLyrics: () -> Unit,
    onOpenSyncEditor: (LyricsSyncEditorMode) -> Unit,
    onResetManualSync: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = palette.cardElevated
    ) {
        SpringPopupContent {

        DropdownMenuItem(
            text = {
                Text(
                    text = strings.flagMenuChangeLyrics,
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = readableGlow,
                    modifier = Modifier.size(18.dp)
                )
            },
            onClick = onChangeLyrics,
            modifier = Modifier.testTag("lyrics_flag_menu_change_lyrics")
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = if (isSynced) strings.flagMenuFixSync else strings.flagMenuSyncManually,
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = readableGlow,
                    modifier = Modifier.size(18.dp)
                )
            },
            onClick = {
                onOpenSyncEditor(if (isSynced) LyricsSyncEditorMode.REVIEW else LyricsSyncEditorMode.MARKUP)
            },
            modifier = Modifier.testTag("lyrics_flag_menu_sync")
        )
        if (isManualSync) {
            HorizontalDivider(color = palette.subtleBorder)
            DropdownMenuItem(
                text = {
                    Text(
                        text = strings.flagMenuResetManualSync,
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Replay,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = onResetManualSync,
                modifier = Modifier.testTag("lyrics_flag_menu_reset_manual")
            )
        }
        }
    }
}

@Composable
private fun LyricGapIndicatorItem(
    gap: LyricsDisplayItem.Gap,
    isActive: Boolean,
    glowColor: Color,
    positionMsProvider: () -> Long,
    onSeekTo: (Long) -> Unit
) {
    val palette = AppTheme.colors
    val unfilledDotColor = palette.textTertiary.copy(alpha = if (palette.isLight) 0.40f else 0.55f)
    val filledDotColor = palette.textPrimary
    val haloGlowMultiplier = if (palette.isLight) 0.55f else 1.0f

    AnimatedVisibility(
        visible = isActive,
        enter = expandVertically(
            expandFrom = Alignment.CenterVertically,
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 320f)
        ) + fadeIn(animationSpec = tween(durationMillis = 220)),
        exit = shrinkVertically(
            shrinkTowards = Alignment.CenterVertically,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 360f)
        ) + fadeOut(animationSpec = tween(durationMillis = 180))
    ) {
        val layoutProfile = com.dentarune.player.ui.layout.LocalLayoutProfile.current
        val lyricsScaleFactor = if (layoutProfile.widthClass != com.dentarune.player.ui.layout.WindowWidthClass.COMPACT) 1.20f else 1.0f
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp)
                .height((44 * lyricsScaleFactor).dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    onSeekTo(gap.startMs)
                }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Canvas(
                modifier = Modifier.fillMaxSize()
            ) {
                val posMs = positionMsProvider()
                val visual = computeGapIndicatorVisualState(
                    startMs = gap.startMs,
                    endMs = gap.endMs,
                    posMs = posMs,
                    breathingTimeMs = SystemClock.elapsedRealtime()
                )
                if (visual.groupAlpha <= 0.005f) return@Canvas

                val dotDiameterPx = (10.dp * lyricsScaleFactor).toPx()
                val dotRadiusPx = dotDiameterPx * 0.5f
                val dotSpacingPx = (8.dp * lyricsScaleFactor).toPx()
                val stepPx = dotDiameterPx + dotSpacingPx
                val totalGroupWidthPx = 3f * dotDiameterPx + 2f * dotSpacingPx
                val centerY = size.height * 0.5f

                val groupCenterX = totalGroupWidthPx * 0.5f
                val groupPivot = Offset(groupCenterX, centerY)

                withTransform({
                    scale(
                        scaleX = visual.groupScale,
                        scaleY = visual.groupScale,
                        pivot = groupPivot
                    )
                }) {
                    for (dotIdx in 0..2) {
                        val centerX = dotRadiusPx + dotIdx * stepPx
                        val dotCenter = Offset(centerX, centerY)
                        val fill = visual.dotFills[dotIdx].coerceIn(0f, 1f)
                        val pulse = visual.dotPulses[dotIdx].coerceIn(0f, 1f)
                        val dotRadius = dotRadiusPx * (1f + 0.12f * pulse)

                        if (fill > 0.02f) {
                            val haloRadius = dotRadius * (2.1f + 0.5f * fill)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        glowColor.copy(alpha = 0.52f * haloGlowMultiplier * fill * visual.groupAlpha),
                                        glowColor.copy(alpha = 0.18f * haloGlowMultiplier * fill * visual.groupAlpha),
                                        Color.Transparent
                                    ),
                                    center = dotCenter,
                                    radius = haloRadius
                                ),
                                radius = haloRadius,
                                center = dotCenter
                            )
                        }

                        val baseDotColor = lerp(unfilledDotColor, filledDotColor, fill)
                        drawCircle(
                            color = baseDotColor.copy(alpha = (baseDotColor.alpha * visual.groupAlpha).coerceIn(0f, 1f)),
                            radius = dotRadius,
                            center = dotCenter
                        )
                    }
                }
            }
        }
    }
}

internal fun computeActiveLyricIndices(
    lyrics: List<TimedLyric>,
    currentPositionMs: Long
): Set<Int> {
    if (lyrics.isEmpty()) return emptySet()
    val primaryIdx = lyrics.indexOfLast { it.timeMs <= currentPositionMs }
    if (primaryIdx < 0) return emptySet()

    val primaryLine = lyrics[primaryIdx]
    val result = LinkedHashSet<Int>()
    val primaryExplicitEnd = primaryLine.explicitEndMs ?: 0L
    if (primaryExplicitEnd == 0L || currentPositionMs <= primaryExplicitEnd + 150L) {
        result.add(primaryIdx)
    }

    val searchFloor = (primaryIdx - 3).coerceAtLeast(0)
    for (idx in searchFloor until primaryIdx) {
        val candidate = lyrics[idx]
        if (candidate.timeMs > currentPositionMs) continue
        val explicitEnd = candidate.explicitEndMs ?: 0L
        if (explicitEnd > primaryLine.timeMs && currentPositionMs < explicitEnd) {
            result.add(idx)
        }
    }

    if (result.isEmpty()) {
        result.add(primaryIdx)
    }
    return result
}

internal data class WordCharSpan(
    val startChar: Int,
    val endCharExclusive: Int,
    val startMs: Long,
    val endMs: Long
)

private fun normalizeFullwidthChar(ch: Char): Char = when (ch) {
    in '\uFF01'..'\uFF5E' -> (ch.code - 0xFEE0).toChar()
    '\u3000' -> ' '
    else -> ch
}

internal fun mapWordsToCharSpans(
    text: String,
    words: List<TimedWord>
): List<WordCharSpan> {
    if (text.isEmpty() || words.isEmpty()) return emptyList()
    val normalizedText = buildString(text.length) {
        for (ch in text) append(normalizeFullwidthChar(ch))
    }
    val result = ArrayList<WordCharSpan>(words.size)
    var cursor = 0
    for (word in words) {
        val token = buildString(word.text.length) {
            for (ch in word.text.trim()) append(normalizeFullwidthChar(ch))
        }
        if (token.isEmpty()) continue
        val matchIdx = normalizedText.indexOf(token, startIndex = cursor, ignoreCase = true)
        if (matchIdx >= 0) {
            val endIdx = (matchIdx + token.length).coerceAtMost(text.length)
            if (endIdx > matchIdx) {
                result.add(
                    WordCharSpan(
                        startChar = matchIdx,
                        endCharExclusive = endIdx,
                        startMs = word.startMs,
                        endMs = word.endMs.coerceAtLeast(word.startMs + 1L)
                    )
                )
                cursor = endIdx
            }
        }
    }
    if (result.isEmpty()) {
        val minStart = words.minOf { it.startMs }
        val maxEnd = words.maxOf { it.endMs }.coerceAtLeast(minStart + 1L)
        return listOf(
            WordCharSpan(
                startChar = 0,
                endCharExclusive = text.length,
                startMs = minStart,
                endMs = maxEnd
            )
        )
    }
    return result
}

private data class PrecomputedWordLineSlice(
    val lineIndex: Int,
    val bounds: Rect
)

private data class PrecomputedWordBoxInfo(
    val span: WordCharSpan,
    val slices: List<PrecomputedWordLineSlice>
)

private data class LineTimedSegment(
    val left: Float,
    val right: Float,
    val startMs: Long,
    val endMs: Long
)

private data class PrecomputedVisualLineSweep(
    val lineIndex: Int,
    val lineLeft: Float,
    val lineRight: Float,
    val lineTop: Float,
    val lineBottom: Float,
    val segments: List<LineTimedSegment>
)

@Composable
private fun WordSyncedActiveLyricLine(
    text: String,
    words: List<TimedWord>,
    glowColor: Color,
    positionMsProvider: () -> Long
) {
    var textLayoutResult by remember(text) { mutableStateOf<TextLayoutResult?>(null) }

    val density = LocalDensity.current
    val layoutProfile = com.dentarune.player.ui.layout.LocalLayoutProfile.current
    val lyricsScaleFactor = if (layoutProfile.widthClass != com.dentarune.player.ui.layout.WindowWidthClass.COMPACT) 1.20f else 1.0f

    val baseTextStyle = remember(lyricsScaleFactor) {
        TextStyle(
            fontSize = (25f * lyricsScaleFactor).sp,
            fontWeight = FontWeight.Bold,
            lineHeight = (33f * lyricsScaleFactor).sp,
            textAlign = TextAlign.Start
        )
    }

    val wordCharSpans = remember(text, words) {
        mapWordsToCharSpans(text, words)
    }

    val precomputedWords = remember(textLayoutResult, text, wordCharSpans) {
        val layout = textLayoutResult ?: return@remember emptyList<PrecomputedWordBoxInfo>()
        if (text.isEmpty() || wordCharSpans.isEmpty()) return@remember emptyList<PrecomputedWordBoxInfo>()

        wordCharSpans.mapNotNull { span ->
            val startIdx = span.startChar.coerceIn(0, text.length - 1)
            val endIdx = (span.endCharExclusive - 1).coerceIn(startIdx, text.length - 1)
            val lineRects = LinkedHashMap<Int, Rect>()
            for (c in startIdx..endIdx) {
                if (text[c].isWhitespace()) continue
                val box = runCatching { layout.getBoundingBox(c) }.getOrNull() ?: continue
                val lineIdx = runCatching { layout.getLineForOffset(c) }.getOrDefault(0)
                val lineTop = runCatching { layout.getLineTop(lineIdx) }.getOrDefault(box.top)
                val lineBottom = runCatching { layout.getLineBottom(lineIdx) }.getOrDefault(box.bottom)
                val existing = lineRects[lineIdx]
                if (existing == null) {
                    lineRects[lineIdx] = Rect(
                        left = box.left,
                        top = minOf(box.top, lineTop),
                        right = box.right,
                        bottom = maxOf(box.bottom, lineBottom)
                    )
                } else {
                    lineRects[lineIdx] = Rect(
                        left = minOf(existing.left, box.left),
                        top = minOf(existing.top, minOf(box.top, lineTop)),
                        right = maxOf(existing.right, box.right),
                        bottom = maxOf(existing.bottom, maxOf(box.bottom, lineBottom))
                    )
                }
            }
            if (lineRects.isEmpty()) return@mapNotNull null
            PrecomputedWordBoxInfo(
                span = span,
                slices = lineRects.entries.map { (lineIdx, rect) ->
                    PrecomputedWordLineSlice(lineIndex = lineIdx, bounds = rect)
                }
            )
        }
    }

    val precomputedLines = remember(textLayoutResult, precomputedWords) {
        val layout = textLayoutResult ?: return@remember emptyList<PrecomputedVisualLineSweep>()
        val lineCount = layout.lineCount
        if (lineCount <= 0 || precomputedWords.isEmpty()) return@remember emptyList<PrecomputedVisualLineSweep>()

        val perLineSegments = Array(lineCount) { mutableListOf<LineTimedSegment>() }
        for (wordInfo in precomputedWords) {
            val span = wordInfo.span
            val totalWidth = wordInfo.slices
                .sumOf { (it.bounds.right - it.bounds.left).coerceAtLeast(1f).toDouble() }
                .toFloat()
                .coerceAtLeast(1f)
            val totalDur = (span.endMs - span.startMs).coerceAtLeast(1L)
            var consumed = 0f
            for (slice in wordInfo.slices) {
                val w = (slice.bounds.right - slice.bounds.left).coerceAtLeast(1f)
                val segStart = span.startMs + ((consumed / totalWidth) * totalDur).toLong()
                consumed += w
                val segEnd = (span.startMs + ((consumed / totalWidth) * totalDur).toLong()).coerceAtLeast(segStart + 1L)
                if (slice.lineIndex in 0 until lineCount) {
                    perLineSegments[slice.lineIndex].add(
                        LineTimedSegment(
                            left = slice.bounds.left,
                            right = slice.bounds.right,
                            startMs = segStart,
                            endMs = segEnd
                        )
                    )
                }
            }
        }

        (0 until lineCount).map { lineIdx ->
            val segs = perLineSegments[lineIdx].sortedBy { it.startMs }
            PrecomputedVisualLineSweep(
                lineIndex = lineIdx,
                lineLeft = runCatching { layout.getLineLeft(lineIdx) }.getOrDefault(0f),
                lineRight = runCatching { layout.getLineRight(lineIdx) }.getOrDefault(layout.size.width.toFloat()),
                lineTop = runCatching { layout.getLineTop(lineIdx) }.getOrDefault(0f),
                lineBottom = runCatching { layout.getLineBottom(lineIdx) }.getOrDefault(layout.size.height.toFloat()),
                segments = segs
            )
        }
    }

    val palette = AppTheme.colors
    val sungColor = palette.textPrimary
    val unsungColor = palette.textPrimary.copy(alpha = if (palette.isLight) 0.32f else 0.36f)
    val softGlowColor = remember(sungColor, glowColor, palette.isLight) {
        if (palette.isLight) {
            androidx.compose.ui.graphics.lerp(sungColor, glowColor, 0.30f)
        } else {
            androidx.compose.ui.graphics.lerp(sungColor, glowColor, 0.28f)
        }
    }
    val featherPx = remember(density) { (14f * density.density).coerceIn(18f, 44f) }

    Text(
        text = text,
        color = sungColor,
        style = baseTextStyle,
        onTextLayout = { textLayoutResult = it },
        modifier = Modifier
            .fillMaxWidth()
            .drawWithContent {
                val layout = textLayoutResult ?: return@drawWithContent
                val posMs = positionMsProvider()
                if (text.isEmpty() || precomputedLines.isEmpty()) {
                    drawText(
                        textLayoutResult = layout,
                        color = sungColor
                    )
                    return@drawWithContent
                }

                drawText(
                    textLayoutResult = layout,
                    color = unsungColor
                )

                for (lineInfo in precomputedLines) {
                    val segs = lineInfo.segments
                    if (segs.isEmpty()) continue
                    val firstSeg = segs.first()
                    val lastSeg = segs.last()
                    if (posMs <= firstSeg.startMs) continue

                    val clipTop = lineInfo.lineTop - 6f
                    val clipBottom = lineInfo.lineBottom + 6f

                    if (posMs >= lastSeg.endMs) {
                        withTransform({
                            clipRect(
                                left = lineInfo.lineLeft - 8f,
                                top = clipTop,
                                right = lineInfo.lineRight + 8f,
                                bottom = clipBottom
                            )
                        }) {
                            drawText(
                                textLayoutResult = layout,
                                color = sungColor
                            )
                        }
                        continue
                    }

                    var sweepX = lineInfo.lineLeft
                    for (i in segs.indices) {
                        val s = segs[i]
                        if (posMs < s.startMs) {
                            if (i > 0) {
                                val prev = segs[i - 1]
                                val gapDur = (s.startMs - prev.endMs).coerceAtLeast(1L).toFloat()
                                val gapFrac = ((posMs - prev.endMs).toFloat() / gapDur).coerceIn(0f, 1f)
                                sweepX = prev.right + (s.left - prev.right) * gapFrac
                            } else {
                                sweepX = lineInfo.lineLeft
                            }
                            break
                        } else if (posMs <= s.endMs) {
                            val dur = (s.endMs - s.startMs).coerceAtLeast(1L).toFloat()
                            val p = ((posMs - s.startMs).toFloat() / dur).coerceIn(0f, 1f)
                            sweepX = s.left + (s.right - s.left) * p
                            break
                        } else {
                            sweepX = s.right
                        }
                    }

                    val lineSpan = (lineInfo.lineRight - lineInfo.lineLeft).coerceAtLeast(1f)
                    val clampedSweepX = sweepX.coerceIn(lineInfo.lineLeft, lineInfo.lineRight)
                    val progressRatio = ((clampedSweepX - lineInfo.lineLeft) / lineSpan).coerceIn(0f, 1f)
                    val leadFeather = featherPx * (0.45f + 0.55f * (1f - progressRatio))
                    val gradStart = (clampedSweepX - leadFeather * 0.5f)
                    val gradEnd = (clampedSweepX + leadFeather * 0.65f).coerceAtLeast(gradStart + 1f)
                    val sweepBrush = Brush.horizontalGradient(
                        colors = listOf(sungColor, Color.Transparent),
                        startX = gradStart,
                        endX = gradEnd
                    )

                    withTransform({
                        clipRect(
                            left = lineInfo.lineLeft - 8f,
                            top = clipTop,
                            right = (gradEnd + 4f).coerceAtMost(lineInfo.lineRight + 8f),
                            bottom = clipBottom
                        )
                    }) {
                        drawText(
                            textLayoutResult = layout,
                            brush = sweepBrush,
                            alpha = 1f
                        )
                    }
                }

                for (wordInfo in precomputedWords) {
                    val span = wordInfo.span
                    val durMs = (span.endMs - span.startMs).coerceAtLeast(1L)
                    if (durMs < 650L) continue
                    if (posMs <= span.startMs + 220L || posMs >= span.endMs + 260L) continue

                    val holdElapsed = (posMs - (span.startMs + 220L)).coerceAtLeast(0L).toFloat()
                    val rawRamp = (holdElapsed / 480f).coerceIn(0f, 1f)
                    val smoothRamp = rawRamp * rawRamp * (3f - 2f * rawRamp)
                    val fadeOut = if (posMs > span.endMs) {
                        val t = 1f - ((posMs - span.endMs).toFloat() / 260f).coerceIn(0f, 1f)
                        t * t
                    } else {
                        1f
                    }
                    val durationWeight = ((durMs - 650f) / 750f).coerceIn(0.35f, 1.0f)
                    val sustainGlow = (smoothRamp * fadeOut * durationWeight).coerceIn(0f, 1f)
                    if (sustainGlow <= 0.01f) continue

                    val shadowAlpha = (if (palette.isLight) 0.14f else 0.24f) * sustainGlow
                    val glowBlur = (5f + 5f * sustainGlow) * density.density
                    val glowShadow = Shadow(
                        color = softGlowColor.copy(alpha = shadowAlpha),
                        offset = Offset.Zero,
                        blurRadius = glowBlur
                    )

                    for (slice in wordInfo.slices) {
                        val rect = slice.bounds
                        withTransform({
                            clipRect(
                                left = rect.left - 2f,
                                top = rect.top - 8f,
                                right = rect.right + 2f,
                                bottom = rect.bottom + 8f
                            )
                        }) {
                            drawText(
                                textLayoutResult = layout,
                                color = sungColor.copy(alpha = 0.16f * sustainGlow),
                                shadow = glowShadow
                            )
                        }
                    }
                }
            }
    )
}
