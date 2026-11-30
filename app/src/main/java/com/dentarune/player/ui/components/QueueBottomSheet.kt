package com.dentarune.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.ui.glow.ExtractedGlowColors
import com.dentarune.player.ui.glow.ambientFrostedBorder
import com.dentarune.player.ui.theme.AmoledBlack
import com.dentarune.player.ui.theme.AmoledCardElevated
import com.dentarune.player.ui.theme.AmoledCardHighlight
import com.dentarune.player.ui.theme.AmoledTextPrimary
import com.dentarune.player.ui.theme.AmoledTextSecondary
import com.dentarune.player.ui.theme.AmoledTextTertiary
import com.dentarune.player.ui.theme.AppTheme
import kotlinx.coroutines.delay

private data class RemovedQueueUndoState(
    val actualQueueIndex: Int,
    val track: AudioTrack,
    val timestampMs: Long = System.currentTimeMillis()
)

internal fun buildStableUpcomingQueueKeys(
    upcomingQueue: List<AudioTrack>,
    upcomingQueueEntryIds: List<String> = emptyList()
): List<String> {
    if (upcomingQueue.isEmpty()) return emptyList()
    val occurrenceByTrackId = HashMap<Long, Int>(upcomingQueue.size)
    val usedKeys = HashSet<String>(upcomingQueue.size)
    return upcomingQueue.mapIndexed { idx, track ->
        val occ = occurrenceByTrackId.getOrDefault(track.id, 0)
        occurrenceByTrackId[track.id] = occ + 1
        val entryId = upcomingQueueEntryIds.getOrNull(idx)?.takeIf { it.isNotBlank() }
        val baseKey = if (entryId != null) {
            "q_entry_$entryId"
        } else {
            "q_track_${track.id}_occ_$occ"
        }
        if (usedKeys.add(baseKey)) {
            baseKey
        } else {
            val fallback = "${baseKey}_occ_$occ"
            usedKeys.add(fallback)
            fallback
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    queue: List<AudioTrack>,
    queueEntryIds: List<String> = emptyList(),
    currentQueueIndex: Int = 0,
    playHistory: List<AudioTrack> = emptyList(),
    currentTrackId: Long?,
    glowColors: ExtractedGlowColors,
    isPlaying: Boolean,
    canEditQueue: Boolean = true,
    playbackSource: com.dentarune.player.data.model.PlaybackSource = com.dentarune.player.data.model.PlaybackSource.None,
    onTrackSelect: (Int) -> Unit,
    onRemoveTrack: (Int) -> Unit,
    onMoveQueueItem: (fromActualIndex: Int, toActualIndex: Int) -> Unit = { _, _ -> },
    onRestoreQueueItem: (actualIndex: Int, track: AudioTrack) -> Unit = { _, _ -> },
    onPlayFromHistory: (AudioTrack) -> Unit = {},
    onDismiss: () -> Unit
) {
    val strings = com.dentarune.player.ui.i18n.LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentTrack = queue.getOrNull(currentQueueIndex) ?: queue.find { it.id == currentTrackId }
    val upcomingQueue = remember(queue, currentQueueIndex) {
        if (currentQueueIndex in queue.indices) queue.drop(currentQueueIndex + 1) else queue
    }
    val upcomingQueueEntryIds = remember(queueEntryIds, currentQueueIndex) {
        if (queueEntryIds.isEmpty()) {
            emptyList()
        } else if (currentQueueIndex in queueEntryIds.indices) {
            queueEntryIds.drop(currentQueueIndex + 1)
        } else {
            queueEntryIds
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AmoledBlack,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(AmoledTextTertiary.copy(alpha = 0.5f))
            )
        },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier
            .fillMaxHeight(0.78f)
            .ambientFrostedBorder(glowColor = glowColors.primary, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .testTag("queue_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 640.dp)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.queueSheetTitle,
                        color = AmoledTextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.queueNextAndHistorySubtitle(upcomingQueue.size, playHistory.size),
                        color = AmoledTextSecondary,
                        fontSize = 13.sp
                    )
                    val sourceText = when (playbackSource) {
                        is com.dentarune.player.data.model.PlaybackSource.AlbumSource -> strings.queuePlayingFromAlbum(playbackSource.albumTitle)
                        is com.dentarune.player.data.model.PlaybackSource.ArtistSource -> strings.queuePlayingFromArtist(playbackSource.artistName)
                        is com.dentarune.player.data.model.PlaybackSource.PlaylistSource -> strings.queuePlayingFromPlaylist(playbackSource.playlistTitle)
                        com.dentarune.player.data.model.PlaybackSource.None -> null
                    }
                    if (sourceText != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = sourceText,
                            color = AppTheme.colors.readableAccent(glowColors.primary, forText = true),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.closeAction,
                        tint = AmoledTextSecondary
                    )
                }
            }

            if (currentTrack == null && upcomingQueue.isEmpty() && playHistory.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.queueEmptyText,
                        color = AmoledTextTertiary,
                        fontSize = 15.sp
                    )
                }
            } else {
                QueueHistoryAndUpcomingList(
                    currentTrack = currentTrack,
                    currentQueueIndex = currentQueueIndex.coerceAtLeast(0),
                    upcomingQueue = upcomingQueue,
                    upcomingQueueEntryIds = upcomingQueueEntryIds,
                    playHistory = playHistory,
                    glowColors = glowColors,
                    isPlaying = isPlaying,
                    canEditQueue = canEditQueue,
                    playbackSource = playbackSource,
                    onPlayQueueIndex = onTrackSelect,
                    onRemoveQueueIndex = onRemoveTrack,
                    onMoveQueueItem = onMoveQueueItem,
                    onRestoreQueueItem = onRestoreQueueItem,
                    onPlayFromHistory = onPlayFromHistory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueHistoryAndUpcomingList(
    currentTrack: AudioTrack?,
    currentQueueIndex: Int,
    upcomingQueue: List<AudioTrack>,
    upcomingQueueEntryIds: List<String> = emptyList(),
    playHistory: List<AudioTrack>,
    glowColors: ExtractedGlowColors,
    isPlaying: Boolean,
    canEditQueue: Boolean = true,
    playbackSource: com.dentarune.player.data.model.PlaybackSource = com.dentarune.player.data.model.PlaybackSource.None,
    onPlayQueueIndex: (Int) -> Unit,
    onRemoveQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (fromActualIndex: Int, toActualIndex: Int) -> Unit = { _, _ -> },
    onRestoreQueueItem: (actualIndex: Int, track: AudioTrack) -> Unit = { _, _ -> },
    onPlayFromHistory: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = com.dentarune.player.ui.i18n.LocalAppStrings.current
    val palette = AppTheme.colors
    val readableGlow = palette.readableAccent(glowColors.primary)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val lazyListState = rememberLazyListState()

    var isHistoryExpanded by remember { mutableStateOf(false) }
    var recentlyRemoved by remember { mutableStateOf<RemovedQueueUndoState?>(null) }

    LaunchedEffect(playHistory.isEmpty()) {
        if (playHistory.isEmpty()) {
            isHistoryExpanded = false
        }
    }

    val upcomingItemKeys = remember(upcomingQueue, upcomingQueueEntryIds) {
        buildStableUpcomingQueueKeys(upcomingQueue, upcomingQueueEntryIds)
    }

    var draggedKey by remember { mutableStateOf<String?>(null) }
    var activeDraggedRelIdx by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val resetDragState = remember {
        {
            draggedKey = null
            activeDraggedRelIdx = -1
            dragOffsetY = 0f
        }
    }

    LaunchedEffect(canEditQueue, upcomingItemKeys, draggedKey) {
        val k = draggedKey
        if (!canEditQueue || k == null) {
            if (k != null) resetDragState()
        } else {
            val idx = upcomingItemKeys.indexOf(k)
            if (idx < 0) {
                resetDragState()
            } else {
                activeDraggedRelIdx = idx
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            resetDragState()
        }
    }

    val firstUpcomingLazyIndex = remember(playHistory.size, isHistoryExpanded, currentTrack != null) {
        val historyCount = if (playHistory.isNotEmpty()) {
            1 + if (isHistoryExpanded) playHistory.size else 0
        } else {
            0
        }
        val nowPlayingCount = if (currentTrack != null) 2 else 0
        val upNextHeaderCount = 1
        historyCount + nowPlayingCount + upNextHeaderCount
    }

    val latestUpcomingQueue by rememberUpdatedState(upcomingQueue)
    val latestUpcomingItemKeys by rememberUpdatedState(upcomingItemKeys)
    val latestFirstUpcomingLazyIndex by rememberUpdatedState(firstUpcomingLazyIndex)
    val latestCurrentQueueIndex by rememberUpdatedState(currentQueueIndex)
    val latestCanEditQueue by rememberUpdatedState(canEditQueue)
    val latestOnMoveQueueItem by rememberUpdatedState(onMoveQueueItem)
    val fallbackRowStepPx = with(density) { 63.dp.toPx() }
    val autoScrollEdgeZonePx = with(density) { 68.dp.toPx() }
    val maxAutoScrollPxPerFrame = with(density) { 14.dp.toPx() }

    val trySwapDraggedItemWithNeighbors: () -> Unit = {
        val key = draggedKey
        val maxRelIdx = latestUpcomingQueue.lastIndex
        val currentRelIdx = if (activeDraggedRelIdx in 0..maxRelIdx) {
            activeDraggedRelIdx
        } else if (key != null) {
            latestUpcomingItemKeys.indexOf(key)
        } else {
            -1
        }

        if (key != null && currentRelIdx in 0..maxRelIdx && maxRelIdx >= 1) {
            val baseLazyIdx = latestFirstUpcomingLazyIndex
            val visibleItems = lazyListState.layoutInfo.visibleItemsInfo
            val currentSlotInfo = visibleItems.firstOrNull { it.index == baseLazyIdx + currentRelIdx }
                ?: visibleItems.firstOrNull { it.key == key }

            if (currentSlotInfo != null) {
                val draggedCenterY = currentSlotInfo.offset + (currentSlotInfo.size / 2f) + dragOffsetY
                val visibleUpcomingSlots = visibleItems.filter {
                    val rel = it.index - baseLazyIdx
                    rel in 0..maxRelIdx
                }

                val targetSlot = when {
                    dragOffsetY > 0f -> {
                        visibleUpcomingSlots
                            .filter { (it.index - baseLazyIdx) > currentRelIdx && (it.offset + it.size / 2f) < draggedCenterY }
                            .maxByOrNull { it.index }
                    }
                    dragOffsetY < 0f -> {
                        visibleUpcomingSlots
                            .filter { (it.index - baseLazyIdx) < currentRelIdx && (it.offset + it.size / 2f) > draggedCenterY }
                            .minByOrNull { it.index }
                    }
                    else -> null
                }

                if (targetSlot != null) {
                    val targetRelIdx = (targetSlot.index - baseLazyIdx).coerceIn(0, maxRelIdx)
                    if (targetRelIdx != currentRelIdx) {
                        val offsetDelta = (targetSlot.offset - currentSlotInfo.offset).toFloat()
                        val baseQueueIdx = latestCurrentQueueIndex + 1
                        latestOnMoveQueueItem(
                            baseQueueIdx + currentRelIdx,
                            baseQueueIdx + targetRelIdx
                        )
                        activeDraggedRelIdx = targetRelIdx
                        dragOffsetY -= offsetDelta
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            } else {

                if (dragOffsetY > fallbackRowStepPx * 0.65f && currentRelIdx < maxRelIdx) {
                    val targetRelIdx = currentRelIdx + 1
                    val baseQueueIdx = latestCurrentQueueIndex + 1
                    latestOnMoveQueueItem(baseQueueIdx + currentRelIdx, baseQueueIdx + targetRelIdx)
                    activeDraggedRelIdx = targetRelIdx
                    dragOffsetY -= fallbackRowStepPx
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                } else if (dragOffsetY < -fallbackRowStepPx * 0.65f && currentRelIdx > 0) {
                    val targetRelIdx = currentRelIdx - 1
                    val baseQueueIdx = latestCurrentQueueIndex + 1
                    latestOnMoveQueueItem(baseQueueIdx + currentRelIdx, baseQueueIdx + targetRelIdx)
                    activeDraggedRelIdx = targetRelIdx
                    dragOffsetY += fallbackRowStepPx
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        }
    }

    LaunchedEffect(draggedKey) {
        val key = draggedKey ?: return@LaunchedEffect
        while (draggedKey == key && latestCanEditQueue) {
            withFrameNanos { }
            val baseLazyIdx = latestFirstUpcomingLazyIndex
            val currentRelIdx = if (activeDraggedRelIdx >= 0) activeDraggedRelIdx else latestUpcomingItemKeys.indexOf(key)
            if (currentRelIdx < 0) break

            val layoutInfo = lazyListState.layoutInfo
            val slotInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == baseLazyIdx + currentRelIdx }
                ?: layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
                ?: continue

            val visualTop = slotInfo.offset + dragOffsetY
            val visualBottom = visualTop + slotInfo.size
            val viewportStart = layoutInfo.viewportStartOffset.toFloat()
            val viewportEnd = layoutInfo.viewportEndOffset.toFloat()

            var scrollDelta = 0f
            if (visualBottom > viewportEnd - autoScrollEdgeZonePx && lazyListState.canScrollForward) {
                val depth = ((visualBottom - (viewportEnd - autoScrollEdgeZonePx)) / autoScrollEdgeZonePx).coerceIn(0.12f, 1f)
                scrollDelta = maxAutoScrollPxPerFrame * depth * depth
            } else if (visualTop < viewportStart + autoScrollEdgeZonePx && lazyListState.canScrollBackward) {
                val depth = (((viewportStart + autoScrollEdgeZonePx) - visualTop) / autoScrollEdgeZonePx).coerceIn(0.12f, 1f)
                scrollDelta = -maxAutoScrollPxPerFrame * depth * depth
            }

            if (scrollDelta != 0f) {
                val consumed = lazyListState.scrollBy(scrollDelta)
                if (consumed != 0f) {
                    dragOffsetY += consumed
                    trySwapDraggedItemWithNeighbors()
                }
            }
        }
    }

    LaunchedEffect(recentlyRemoved?.timestampMs) {
        val currentUndo = recentlyRemoved ?: return@LaunchedEffect
        delay(4500L)
        if (recentlyRemoved?.timestampMs == currentUndo.timestampMs) {
            recentlyRemoved = null
        }
    }

    val reversedHistory = remember(playHistory) { playHistory.asReversed() }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxSize()
                .verticalFadingEdge(lazyListState, topEdgeHeight = 18.dp, bottomEdgeHeight = 18.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {

            if (playHistory.isNotEmpty()) {
                item(key = "history_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.card)
                            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                            .clickable { isHistoryExpanded = !isHistoryExpanded }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .animateItem(
                                fadeInSpec = tween(220),
                                placementSpec = spring(dampingRatio = 0.82f, stiffness = 400f)
                            )
                            .testTag("queue_history_header"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = AmoledTextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.queueHistoryHeader(playHistory.size),
                                color = AmoledTextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(
                            imageVector = if (isHistoryExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isHistoryExpanded) strings.queueHideHistory else strings.queueShowHistory,
                            tint = AmoledTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (isHistoryExpanded) {
                    itemsIndexed(
                        items = reversedHistory,
                        key = { _, item -> "hist_${item.id}" }
                    ) { idx, histTrack ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.card.copy(alpha = if (palette.isLight) 0.75f else 0.85f))
                                .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
                                .clickable { onPlayFromHistory(histTrack) }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .animateItem(
                                    fadeInSpec = tween(220),
                                    placementSpec = spring(dampingRatio = 0.82f, stiffness = 400f)
                                )
                                .testTag("history_item_$idx"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AmoledCardHighlight),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!histTrack.albumArtUri.isNullOrBlank()) {
                                    val context = androidx.compose.ui.platform.LocalContext.current
                                    val imageRequest = remember(histTrack.albumArtUri) {
                                        coil.request.ImageRequest.Builder(context)
                                            .data(histTrack.albumArtUri)
                                            .size(160)
                                            .memoryCacheKey("thumb_160_${histTrack.albumArtUri}")
                                            .crossfade(false)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = imageRequest,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(36.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.MusicNote,
                                        contentDescription = null,
                                        tint = AmoledTextTertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = histTrack.displayTitle,
                                    color = AmoledTextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${histTrack.displayArtist} • ${strings.queuePlayedBadge}",
                                    color = AmoledTextTertiary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (currentTrack != null) {
                item(key = "now_playing_header") {
                    val sourceText = when (playbackSource) {
                        is com.dentarune.player.data.model.PlaybackSource.AlbumSource -> strings.queuePlayingFromAlbum(playbackSource.albumTitle)
                        is com.dentarune.player.data.model.PlaybackSource.ArtistSource -> strings.queuePlayingFromArtist(playbackSource.artistName)
                        is com.dentarune.player.data.model.PlaybackSource.PlaylistSource -> strings.queuePlayingFromPlaylist(playbackSource.playlistTitle)
                        com.dentarune.player.data.model.PlaybackSource.None -> null
                    }
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .animateItem(
                                fadeInSpec = tween(220),
                                placementSpec = spring(dampingRatio = 0.82f, stiffness = 400f)
                            )
                    ) {
                        Text(
                            text = strings.queueNowPlayingHeader,
                            color = AmoledTextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (sourceText != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = sourceText,
                                color = readableGlow,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                item(key = "now_playing_item_${currentTrack.id}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(AmoledCardElevated)
                            .border(
                                1.dp,
                                glowColors.primary.copy(alpha = 0.55f),
                                RoundedCornerShape(18.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .animateItem(
                                fadeInSpec = tween(220),
                                placementSpec = spring(dampingRatio = 0.82f, stiffness = 400f)
                            )
                            .testTag("queue_now_playing_item"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AmoledCardHighlight),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!currentTrack.albumArtUri.isNullOrBlank()) {
                                val context = androidx.compose.ui.platform.LocalContext.current
                                val imageRequest = remember(currentTrack.albumArtUri) {
                                    coil.request.ImageRequest.Builder(context)
                                        .data(currentTrack.albumArtUri)
                                        .size(160)
                                        .memoryCacheKey("thumb_160_${currentTrack.albumArtUri}")
                                        .crossfade(false)
                                        .build()
                                }
                                AsyncImage(
                                    model = imageRequest,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(42.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = AmoledTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(Color.Black.copy(alpha = 0.50f)),
                                contentAlignment = Alignment.Center
                            ) {
                                MiniEqualizerBars(isPlaying = isPlaying)
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentTrack.displayTitle,
                                color = readableGlow,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${currentTrack.displayArtist} • ${currentTrack.getFormattedDuration()}",
                                color = AmoledTextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item(key = "up_next_header") {
                Text(
                    text = strings.queueUpNextHeader(upcomingQueue.size),
                    color = AmoledTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 2.dp)
                        .animateItem(
                            fadeInSpec = tween(220),
                            placementSpec = spring(dampingRatio = 0.82f, stiffness = 400f)
                        )
                )
            }

            if (upcomingQueue.isEmpty()) {
                item(key = "up_next_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp)
                            .animateItem(
                                fadeInSpec = tween(220),
                                placementSpec = spring(dampingRatio = 0.82f, stiffness = 400f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.queueNoMoreTracks,
                            color = AmoledTextTertiary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = upcomingQueue,
                    key = { relativeIndex, _ ->
                        upcomingItemKeys.getOrElse(relativeIndex) { "q_fallback_$relativeIndex" }
                    },
                    contentType = { _, _ -> "upcoming_queue_item" }
                ) { relativeIndex, item ->
                    val itemKey = upcomingItemKeys.getOrElse(relativeIndex) { "q_fallback_$relativeIndex" }
                    val actualQueueIndex = currentQueueIndex + 1 + relativeIndex
                    val isBeingDragged = draggedKey == itemKey
                    val isAnyItemBeingDragged = draggedKey != null
                    val currentRelativeIdxState by rememberUpdatedState(relativeIndex)
                    val currentActualIdxState by rememberUpdatedState(actualQueueIndex)
                    val currentItemState by rememberUpdatedState(item)

                    val dismissState = rememberSwipeToDismissBoxState(
                        positionalThreshold = { totalDistance -> totalDistance * 0.40f },
                        confirmValueChange = { targetValue ->
                            if (targetValue == SwipeToDismissBoxValue.EndToStart &&
                                latestCanEditQueue &&
                                draggedKey == null
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val removedIdx = currentActualIdxState
                                val removedTrack = currentItemState
                                recentlyRemoved = RemovedQueueUndoState(
                                    actualQueueIndex = removedIdx,
                                    track = removedTrack
                                )
                                onRemoveQueueIndex(removedIdx)
                                true
                            } else {
                                false
                            }
                        }
                    )

                    LaunchedEffect(itemKey, dismissState.currentValue) {
                        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled &&
                            upcomingQueue.any { it.id == item.id }
                        ) {
                            dismissState.reset()
                        }
                    }

                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        enableDismissFromEndToStart = canEditQueue && !isAnyItemBeingDragged,
                        backgroundContent = {
                            val isSwipingLeft = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart ||
                                dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
                            val dangerBg = if (palette.isLight) Color(0xFFFFE4EC) else Color(0xFF4A1822)
                            val dangerTint = if (palette.isLight) Color(0xFFD81B60) else Color(0xFFFF6B8B)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSwipingLeft) dangerBg else Color.Transparent
                                    )
                                    .border(
                                        width = if (isSwipingLeft) 1.dp else 0.dp,
                                        color = if (isSwipingLeft) dangerTint.copy(alpha = 0.45f) else Color.Transparent,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .padding(horizontal = 18.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                if (isSwipingLeft) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = strings.queueRemoveTrack,
                                        tint = dangerTint,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .zIndex(if (isBeingDragged) 10f else 0f)
                            .then(
                                if (isBeingDragged) {
                                    Modifier
                                } else {
                                    Modifier.animateItem(
                                        fadeInSpec = tween(220),
                                        placementSpec = spring(dampingRatio = 0.82f, stiffness = 400f),
                                        fadeOutSpec = tween(180)
                                    )
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    if (isBeingDragged) {
                                        translationY = dragOffsetY
                                        scaleX = 1.03f
                                        scaleY = 1.03f
                                        shadowElevation = 18.dp.toPx()
                                    }
                                }
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isBeingDragged) palette.cardElevated else palette.card
                                )
                                .border(
                                    width = if (isBeingDragged) 1.5.dp else 1.dp,
                                    color = if (isBeingDragged) glowColors.primary.copy(alpha = 0.8f) else palette.border,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable(enabled = !isAnyItemBeingDragged) {
                                    onPlayQueueIndex(actualQueueIndex)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("queue_item_$relativeIndex"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AmoledCardHighlight),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!item.albumArtUri.isNullOrBlank()) {
                                    val context = androidx.compose.ui.platform.LocalContext.current
                                    val imageRequest = remember(item.albumArtUri) {
                                        coil.request.ImageRequest.Builder(context)
                                            .data(item.albumArtUri)
                                            .size(160)
                                            .memoryCacheKey("thumb_160_${item.albumArtUri}")
                                            .crossfade(false)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = imageRequest,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(40.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.MusicNote,
                                        contentDescription = null,
                                        tint = AmoledTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.displayTitle,
                                    color = AmoledTextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${item.displayArtist} • ${item.getFormattedDuration()}",
                                    color = AmoledTextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (canEditQueue) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)

                                        .pointerInput(itemKey, canEditQueue) {
                                            if (!canEditQueue) return@pointerInput
                                            try {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        draggedKey = itemKey
                                                        activeDraggedRelIdx = currentRelativeIdxState
                                                        dragOffsetY = 0f
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    },
                                                    onDragEnd = {
                                                        resetDragState()
                                                    },
                                                    onDragCancel = {
                                                        resetDragState()
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        if (draggedKey != itemKey) return@detectDragGesturesAfterLongPress
                                                        dragOffsetY += dragAmount.y
                                                        trySwapDraggedItemWithNeighbors()
                                                    }
                                                )
                                            } finally {
                                                if (draggedKey == itemKey) {
                                                    resetDragState()
                                                }
                                            }
                                        }
                                        .testTag("queue_drag_handle_$relativeIndex"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DragHandle,
                                        contentDescription = strings.queueDragHandleDesc,
                                        tint = if (isBeingDragged) glowColors.primary else AmoledTextTertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = recentlyRemoved != null,
            enter = fadeIn(tween(180)) + expandVertically(expandFrom = Alignment.Bottom),
            exit = fadeOut(tween(180)) + shrinkVertically(shrinkTowards = Alignment.Bottom),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            val removedSnapshot = recentlyRemoved
            if (removedSnapshot != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.cardElevated)
                        .border(1.dp, glowColors.primary.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("queue_undo_banner"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.queueItemRemovedMessage}: ${removedSnapshot.track.displayTitle}",
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = strings.undoAction,
                        color = readableGlow,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onRestoreQueueItem(
                                    removedSnapshot.actualQueueIndex,
                                    removedSnapshot.track
                                )
                                recentlyRemoved = null
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("queue_undo_button")
                    )
                }
            }
        }
    }
}
