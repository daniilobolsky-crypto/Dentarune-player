package com.dentarune.player.ui.components

import android.content.Context
import android.os.PowerManager
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dentarune.player.data.model.Album
import com.dentarune.player.data.model.Artist
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.Playlist
import com.dentarune.player.ui.layout.LocalLayoutProfile
import com.dentarune.player.ui.theme.AppTheme
import com.dentarune.player.ui.theme.OneUIPink

private val TrackRowShape = RoundedCornerShape(20.dp)
private val TrackThumbShape = RoundedCornerShape(16.dp)

@Composable
fun rememberFavoritePopScale(isFavorite: Boolean): Float {
    var prevFav by remember { mutableStateOf(isFavorite) }
    var scale by remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    LaunchedEffect(isFavorite) {
        if (prevFav != isFavorite) {
            prevFav = isFavorite
            if (isFavorite) {
                scale = 0.82f
                androidx.compose.animation.core.animate(
                    initialValue = 0.82f,
                    targetValue = 1.32f,
                    animationSpec = spring(dampingRatio = 0.45f, stiffness = 520f)
                ) { value, _ -> scale = value }
                androidx.compose.animation.core.animate(
                    initialValue = scale,
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 380f)
                ) { value, _ -> scale = value }
            } else {
                scale = 1f
            }
        }
    }
    return scale
}

enum class InlineCardLayoutMode {
    SQUARE_ASPECT,
    FILL_FIXED_BOUNDS,
    LIST_WRAP_MAX_HEIGHT
}

data class PackedGridLayoutResult<T>(
    val beforeItems: List<T>,
    val expandedItem: T?,
    val blockStartCol: Int,
    val sideItems: List<T>,
    val afterItems: List<T>
)

fun <T> computePackedGridLayout(
    items: List<T>,
    expandedIndex: Int,
    columns: Int
): PackedGridLayoutResult<T> {
    if (columns < 2 || expandedIndex !in items.indices) {
        return PackedGridLayoutResult(
            beforeItems = items,
            expandedItem = null,
            blockStartCol = 0,
            sideItems = emptyList(),
            afterItems = emptyList()
        )
    }

    if (columns == 2) {
        val pairStartIndex = (expandedIndex / 2) * 2
        val beforeItems = items.subList(0, pairStartIndex)
        val expandedItem = items[expandedIndex]
        val afterItems = if (expandedIndex == pairStartIndex) {
            items.subList(expandedIndex + 1, items.size)
        } else {

            buildList(items.size - pairStartIndex - 1) {
                add(items[pairStartIndex])
                addAll(items.subList(expandedIndex + 1, items.size))
            }
        }
        return PackedGridLayoutResult(
            beforeItems = beforeItems,
            expandedItem = expandedItem,
            blockStartCol = 0,
            sideItems = emptyList(),
            afterItems = afterItems
        )
    }

    val pairStartIndex = (expandedIndex / columns) * columns
    val colInRow = expandedIndex - pairStartIndex
    val blockStartCol = colInRow.coerceAtMost(columns - 2)
    val beforeItems = items.subList(0, pairStartIndex)
    val expandedItem = items[expandedIndex]

    val remainingAfterPairStart = ArrayList<T>(items.size - pairStartIndex - 1)
    for (i in pairStartIndex until items.size) {
        if (i != expandedIndex) remainingAfterPairStart.add(items[i])
    }
    val sideCapacity = 2 * (columns - 2)
    val sideItems = remainingAfterPairStart.take(sideCapacity)
    val afterItems = remainingAfterPairStart.drop(sideItems.size)

    return PackedGridLayoutResult(
        beforeItems = beforeItems,
        expandedItem = expandedItem,
        blockStartCol = blockStartCol,
        sideItems = sideItems,
        afterItems = afterItems
    )
}

@Composable
fun ExpandedGridRowPairBlock(
    columns: Int,
    blockStartCol: Int,
    horizontalSpacing: Dp,
    verticalSpacing: Dp,
    sideItemCount: Int,
    expandedContent: @Composable (Modifier) -> Unit,
    sideItemContent: @Composable (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Layout(
        content = {
            Box(modifier = Modifier.fillMaxSize()) {
                expandedContent(Modifier.fillMaxSize())
            }
            for (i in 0 until sideItemCount) {
                Box {
                    sideItemContent(i)
                }
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
            )
    ) { measurables, constraints ->
        val totalWidthPx = constraints.maxWidth
        val hGapPx = horizontalSpacing.roundToPx()
        val vGapPx = verticalSpacing.roundToPx()
        val safeCols = columns.coerceAtLeast(3)
        val colWidthPx = ((totalWidthPx - hGapPx * (safeCols - 1)).coerceAtLeast(safeCols)) / safeCols
        val expandedWidthPx = colWidthPx * 2 + hGapPx
        val safeStartCol = blockStartCol.coerceIn(0, safeCols - 2)

        val sideMeasurables = measurables.drop(1)
        val sidePlaceables = sideMeasurables.map { measurable ->
            measurable.measure(Constraints.fixedWidth(colWidthPx))
        }

        val singleCardHeightPx = if (sidePlaceables.isNotEmpty()) {
            sidePlaceables.maxOf { it.height }
        } else {
            colWidthPx + 64.dp.roundToPx()
        }
        val expandedHeightPx = if (sidePlaceables.isNotEmpty()) {
            singleCardHeightPx * 2 + vGapPx
        } else {
            expandedWidthPx
        }

        val expandedPlaceable = measurables[0].measure(
            Constraints.fixed(width = expandedWidthPx, height = expandedHeightPx)
        )

        val sideCols = (0 until safeCols).filter { it != safeStartCol && it != safeStartCol + 1 }
        val sideSlotsPerRow = sideCols.size.coerceAtLeast(1)

        layout(totalWidthPx, expandedHeightPx) {
            val expandedX = safeStartCol * (colWidthPx + hGapPx)
            expandedPlaceable.placeRelative(x = expandedX, y = 0)

            sidePlaceables.forEachIndexed { idx, placeable ->
                val row = idx / sideSlotsPerRow
                val col = sideCols[idx % sideSlotsPerRow]
                val x = col * (colWidthPx + hGapPx)
                val y = row * (singleCardHeightPx + vGapPx)
                placeable.placeRelative(x = x, y = y)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InlineExpandedSquareCard(
    title: String,
    subtitle: String,
    coverUri: String?,
    placeholderIcon: ImageVector,
    tracks: List<AudioTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    isMultiSelectMode: Boolean,
    selectedTrackIds: Set<Long>,
    onCollapse: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onTrackLongClick: (AudioTrack) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    showOptionsMenu: Boolean,
    onOptionsClick: () -> Unit,
    onDismissOptionsMenu: () -> Unit,
    optionsMenuContent: @Composable () -> Unit,
    showAlbumTrackNumbers: Boolean = false,
    layoutMode: InlineCardLayoutMode = InlineCardLayoutMode.SQUARE_ASPECT,
    modifier: Modifier = Modifier
) {
    val strings = com.dentarune.player.ui.i18n.LocalAppStrings.current
    val palette = AppTheme.colors
    val inlineNestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset = Offset.Zero

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = Velocity.Zero
        }
    }

    val cardCorner = if (layoutMode == InlineCardLayoutMode.LIST_WRAP_MAX_HEIGHT) 22.dp else 28.dp
    val cardShape = RoundedCornerShape(cardCorner)
    val sizedModifier = when (layoutMode) {
        InlineCardLayoutMode.FILL_FIXED_BOUNDS -> modifier.fillMaxSize()
        InlineCardLayoutMode.SQUARE_ASPECT -> modifier.fillMaxWidth().aspectRatio(1f)
        InlineCardLayoutMode.LIST_WRAP_MAX_HEIGHT -> modifier.fillMaxWidth().heightIn(max = 360.dp)
    }

    BoxWithConstraints(
        modifier = sizedModifier
            .clip(cardShape)
            .background(Color(0xFF14141C))
            .border(1.dp, Color(0x44FFFFFF), cardShape)
            .testTag("inline_expanded_square_card")
    ) {
        val isListWrapMode = layoutMode == InlineCardLayoutMode.LIST_WRAP_MAX_HEIGHT
        val isTwoRowHeader = !isListWrapMode && maxWidth < 245.dp
        val isUltraCompactCell = !isListWrapMode && maxWidth < 185.dp
        val isCompactCell = maxWidth < 340.dp
        val btnSize = when {
            isUltraCompactCell -> 25.dp
            isTwoRowHeader -> 30.dp
            isCompactCell -> 34.dp
            else -> 40.dp
        }
        val iconSize = when {
            isUltraCompactCell -> 13.dp
            isTwoRowHeader -> 15.dp
            isCompactCell -> 16.dp
            else -> 19.dp
        }
        val playIconSize = when {
            isUltraCompactCell -> 15.dp
            isTwoRowHeader -> 17.dp
            isCompactCell -> 18.dp
            else -> 21.dp
        }
        val headerPad = when {
            isUltraCompactCell -> 7.dp
            isCompactCell -> 9.dp
            else -> 12.dp
        }

        if (!coverUri.isNullOrBlank()) {
            AsyncImage(
                model = coverUri,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF28283E), Color(0xFF12121C))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = placeholderIcon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.2f),
                    modifier = Modifier.size(if (isCompactCell) 64.dp else 96.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color(0xBF000000))
        )

        val columnModifier = if (isListWrapMode) {
            Modifier.fillMaxWidth()
        } else {
            Modifier.fillMaxSize()
        }

        Column(modifier = columnModifier) {
            if (isTwoRowHeader) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = headerPad, end = headerPad, top = headerPad, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(btnSize)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.78f))
                            .border(1.dp, Color(0x40FFFFFF), CircleShape)
                            .bounceClick(onClick = onCollapse)
                            .testTag("inline_card_collapse_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.collapseAction,
                            tint = Color.White,
                            modifier = Modifier.size(iconSize)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (isUltraCompactCell) 3.dp else 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(btnSize)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.78f))
                                .border(1.dp, Color(0x55FFFFFF), CircleShape)
                                .bounceClick(onClick = onPlayAll)
                                .testTag("inline_card_play_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = strings.playAction,
                                tint = Color.White,
                                modifier = Modifier.size(playIconSize)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(btnSize)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.78f))
                                .border(1.dp, Color(0x40FFFFFF), CircleShape)
                                .bounceClick(onClick = onShuffleAll)
                                .testTag("inline_card_shuffle_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shuffle,
                                contentDescription = strings.shuffleAction,
                                tint = Color.White,
                                modifier = Modifier.size(iconSize)
                            )
                        }
                        Box {
                            Box(
                                modifier = Modifier
                                    .size(btnSize)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.78f))
                                    .border(1.dp, Color(0x40FFFFFF), CircleShape)
                                    .bounceClick(onClick = onOptionsClick)
                                    .testTag("inline_card_more_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = strings.optionsLabel,
                                    tint = Color.White,
                                    modifier = Modifier.size(iconSize)
                                )
                            }
                            DropdownMenu(
                                expanded = showOptionsMenu,
                                onDismissRequest = onDismissOptionsMenu,
                                shape = RoundedCornerShape(22.dp),
                                containerColor = palette.cardElevated,
                                border = BorderStroke(1.dp, palette.border)
                            ) {
SpringPopupContent {

                                optionsMenuContent()
                            
}
}
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = headerPad)
                        .padding(bottom = 4.dp)
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = if (isUltraCompactCell) 12.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        color = Color(0xFFAEAEB8),
                        fontSize = if (isUltraCompactCell) 9.5.sp else 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = headerPad, vertical = headerPad),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(btnSize)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.78f))
                            .border(1.dp, Color(0x40FFFFFF), CircleShape)
                            .bounceClick(onClick = onCollapse)
                            .testTag("inline_card_collapse_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.collapseAction,
                            tint = Color.White,
                            modifier = Modifier.size(iconSize)
                        )
                    }

                    Spacer(modifier = Modifier.width(if (isCompactCell) 6.dp else 10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = if (isCompactCell) 14.sp else 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            color = Color(0xFFAEAEB8),
                            fontSize = if (isCompactCell) 10.5.sp else 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(if (isCompactCell) 5.dp else 8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (isCompactCell) 4.dp else 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(btnSize)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.78f))
                                .border(1.dp, Color(0x55FFFFFF), CircleShape)
                                .bounceClick(onClick = onPlayAll)
                                .testTag("inline_card_play_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = strings.playAction,
                                tint = Color.White,
                                modifier = Modifier.size(playIconSize)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(btnSize)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.78f))
                                .border(1.dp, Color(0x40FFFFFF), CircleShape)
                                .bounceClick(onClick = onShuffleAll)
                                .testTag("inline_card_shuffle_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shuffle,
                                contentDescription = strings.shuffleAction,
                                tint = Color.White,
                                modifier = Modifier.size(iconSize)
                            )
                        }

                        Box {
                            Box(
                                modifier = Modifier
                                    .size(btnSize)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.78f))
                                    .border(1.dp, Color(0x40FFFFFF), CircleShape)
                                    .bounceClick(onClick = onOptionsClick)
                                    .testTag("inline_card_more_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = strings.optionsLabel,
                                    tint = Color.White,
                                    modifier = Modifier.size(iconSize)
                                )
                            }

                            DropdownMenu(
                                expanded = showOptionsMenu,
                                onDismissRequest = onDismissOptionsMenu,
                                shape = RoundedCornerShape(22.dp),
                                containerColor = palette.cardElevated,
                                border = BorderStroke(1.dp, palette.border)
                            ) {
SpringPopupContent {

                                optionsMenuContent()
                            
}
}
                        }
                    }
                }
            }

            if (tracks.isEmpty()) {
                Box(
                    modifier = if (isListWrapMode) {
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(16.dp)
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.emptyListTracksText,
                        color = Color(0xFFAEAEB8),
                        fontSize = 13.sp
                    )
                }
            } else {
                val inlineListState = rememberLazyListState()
                val listModifier = if (isListWrapMode) {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                }
                CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                    LazyColumn(
                        state = inlineListState,
                        modifier = listModifier
                            .nestedScroll(inlineNestedScrollConnection)
                            .verticalFadingEdge(inlineListState, topEdgeHeight = 14.dp, bottomEdgeHeight = 14.dp),
                        contentPadding = PaddingValues(
                            start = if (isTwoRowHeader) 7.dp else 12.dp,
                            end = if (isTwoRowHeader) 7.dp else 12.dp,
                            top = if (isTwoRowHeader) 4.dp else 6.dp,
                            bottom = if (isTwoRowHeader) 8.dp else 10.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (isTwoRowHeader) 4.dp else 6.dp)
                    ) {
                        itemsIndexed(tracks, key = { _, item -> item.id }) { index, track ->
                            val displayNum = if (showAlbumTrackNumbers) {
                                track.trackNumber.takeIf { it > 0 } ?: (index + 1)
                            } else null
                            TrackListItem(
                                track = track,
                                isCurrentTrack = track.id == currentTrackId,
                                isPlaying = isPlaying,
                                onClick = { onTrackClick(track, tracks) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                isMultiSelectMode = isMultiSelectMode,
                                isSelected = selectedTrackIds.contains(track.id),
                                onLongClick = { onTrackLongClick(track) },
                                albumTrackNumber = displayNum,
                                compact = isTwoRowHeader,
                                hideThumbnail = isUltraCompactCell
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TrackListItem(
    track: AudioTrack,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    isMultiSelectMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: () -> Unit = {},
    albumTrackNumber: Int? = null,
    compact: Boolean = false,
    hideThumbnail: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    val targetCardBackground = when {
        isSelected -> palette.cardHighlight
        isCurrentTrack -> palette.cardElevated
        else -> palette.card
    }
    val targetCardBorder = when {
        isSelected -> palette.textPrimary
        isCurrentTrack -> palette.textPrimary.copy(alpha = 0.40f)
        else -> palette.border
    }
    val cardBackground by animateColorAsState(
        targetValue = targetCardBackground,
        animationSpec = tween(220),
        label = "TrackItemBg"
    )
    val cardBorder by animateColorAsState(
        targetValue = targetCardBorder,
        animationSpec = tween(220),
        label = "TrackItemBorder"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1.0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 320f),
        label = "TrackItemPressScale"
    )
    val rowShape = if (compact) RoundedCornerShape(14.dp) else TrackRowShape
    val thumbSize = if (compact) 34.dp else 48.dp
    val thumbShape = if (compact) RoundedCornerShape(10.dp) else TrackThumbShape

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                if (pressScale != 1f) {
                    scaleX = pressScale
                    scaleY = pressScale
                }
            }
            .background(cardBackground, rowShape)
            .border(1.dp, cardBorder, rowShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(
                horizontal = if (compact) 8.dp else 14.dp,
                vertical = if (compact) 6.dp else 11.dp
            )
            .testTag("track_item_${track.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (albumTrackNumber != null) {
            AnimatedContent(
                targetState = isCurrentTrack,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.8f, animationSpec = tween(180))) togetherWith
                        (fadeOut(tween(140)) + scaleOut(targetScale = 0.8f, animationSpec = tween(140)))
                },
                label = "AlbumTrackNumberEqualizer",
                modifier = Modifier
                    .width(if (compact) 18.dp else 26.dp)
                    .padding(end = if (compact) 4.dp else 6.dp),
                contentAlignment = Alignment.Center
            ) { current ->
                if (current) {
                    MiniEqualizerBars(isPlaying = isPlaying, barColor = palette.textPrimary)
                } else {
                    Text(
                        text = albumTrackNumber.toString(),
                        color = palette.textTertiary,
                        fontSize = if (compact) 11.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        if (!hideThumbnail) {

            Box(
                modifier = Modifier
                    .size(thumbSize)
                    .clip(thumbShape)
                    .background(palette.cardHighlight),
                contentAlignment = Alignment.Center
            ) {
                if (!track.albumArtUri.isNullOrBlank()) {
                    val context = LocalContext.current
                    val imageRequest = remember(track.albumArtUri) {
                        coil.request.ImageRequest.Builder(context)
                            .data(track.albumArtUri)
                            .size(160)
                            .memoryCacheKey("thumb_160_${track.albumArtUri}")
                            .allowHardware(true)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = track.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(thumbSize)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(thumbSize)
                            .background(palette.cardHighlight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(if (compact) 16.dp else 22.dp)
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = isCurrentTrack && albumTrackNumber == null,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(160)),
                    modifier = Modifier.matchParentSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.50f)),
                        contentAlignment = Alignment.Center
                    ) {
                        MiniEqualizerBars(isPlaying = isPlaying)
                    }
                }
            }

            Spacer(modifier = Modifier.width(if (compact) 8.dp else 12.dp))
        }

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = track.displayTitle,
                color = palette.textPrimary,
                fontSize = if (compact) 12.5.sp else 15.sp,
                fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track.displayArtist,
                    color = palette.textSecondary,
                    fontSize = if (compact) 10.5.sp else 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!hideThumbnail) {
                    Text(
                        text = " • ${track.getFormattedDuration()}",
                        color = palette.textTertiary,
                        fontSize = if (compact) 10.sp else 12.sp
                    )
                }
            }
        }

        AnimatedContent(
            targetState = isMultiSelectMode,
            transitionSpec = {
                (scaleIn(initialScale = 0.78f, animationSpec = spring(dampingRatio = 0.76f, stiffness = 400f)) + fadeIn(tween(180))) togetherWith
                    (scaleOut(targetScale = 0.78f, animationSpec = tween(140)) + fadeOut(tween(140)))
            },
            label = "TrackItemTrailingAction"
        ) { multiSelect ->
            if (multiSelect) {
                val checkBg by animateColorAsState(
                    targetValue = if (isSelected) palette.textPrimary else palette.cardHighlight,
                    animationSpec = tween(180),
                    label = "TrackItemCheckBg"
                )
                val checkBorder by animateColorAsState(
                    targetValue = if (isSelected) palette.textPrimary else palette.border,
                    animationSpec = tween(180),
                    label = "TrackItemCheckBorder"
                )
                Box(
                    modifier = Modifier
                        .size(if (compact) 22.dp else 26.dp)
                        .clip(CircleShape)
                        .background(checkBg)
                        .border(1.5.dp, checkBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isSelected,
                        enter = scaleIn(initialScale = 0.55f, animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f)) + fadeIn(tween(130)),
                        exit = scaleOut(targetScale = 0.55f, animationSpec = tween(110)) + fadeOut(tween(110))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = palette.background,
                            modifier = Modifier.size(if (compact) 13.dp else 16.dp)
                        )
                    }
                }
            } else {
                val strings = com.dentarune.player.ui.i18n.LocalAppStrings.current
                val favScale = rememberFavoritePopScale(track.isFavorite)
                val favTint by animateColorAsState(
                    targetValue = if (track.isFavorite) OneUIPink else palette.textTertiary,
                    animationSpec = tween(220),
                    label = "TrackItemFavTint"
                )
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(if (compact) 30.dp else 40.dp)
                        .graphicsLayer {
                            scaleX = favScale
                            scaleY = favScale
                        }
                        .testTag("track_fav_${track.id}")
                ) {
                    Icon(
                        imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (track.isFavorite) strings.inFavoritesLabel else strings.addToFavoritesLabel,
                        tint = favTint,
                        modifier = Modifier
                            .size(if (compact) 16.dp else 20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MiniEqualizerBars(
    isPlaying: Boolean,
    barColor: Color = Color.White
) {
    val context = LocalContext.current
    val reducedAnimations = AppTheme.reducedAnimations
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
    val isPowerSaveMode = remember(context, isResumed) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    }

    val h1State: State<Float>?
    val h2State: State<Float>?
    val h3State: State<Float>?
    if (isPlaying && isResumed && !reducedAnimations && !isPowerSaveMode) {
        val transition = rememberInfiniteTransition(label = "EqualizerTransition")
        h1State = transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(400),
                repeatMode = AnimRepeatMode.Reverse
            ),
            label = "Bar1"
        )
        h2State = transition.animateFloat(
            initialValue = 0.8f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(350),
                repeatMode = AnimRepeatMode.Reverse
            ),
            label = "Bar2"
        )
        h3State = transition.animateFloat(
            initialValue = 0.4f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(450),
                repeatMode = AnimRepeatMode.Reverse
            ),
            label = "Bar3"
        )
    } else {
        h1State = null
        h2State = null
        h3State = null
    }

    Canvas(
        modifier = Modifier
            .width(15.dp)
            .height(18.dp)
    ) {
        val maxH = size.height
        val barWidthPx = 3.dp.toPx()
        val gapPx = 3.dp.toPx()
        val radiusPx = barWidthPx * 0.5f
        val cornerRadius = CornerRadius(radiusPx, radiusPx)

        val bar1H = if (h1State != null) maxH * h1State.value else 8.dp.toPx()
        val bar2H = if (h2State != null) maxH * h2State.value else 12.dp.toPx()
        val bar3H = if (h3State != null) maxH * h3State.value else 6.dp.toPx()

        drawRoundRect(
            color = barColor,
            topLeft = Offset(0f, maxH - bar1H),
            size = Size(barWidthPx, bar1H),
            cornerRadius = cornerRadius
        )
        drawRoundRect(
            color = barColor.copy(alpha = 0.8f),
            topLeft = Offset(barWidthPx + gapPx, maxH - bar2H),
            size = Size(barWidthPx, bar2H),
            cornerRadius = cornerRadius
        )
        drawRoundRect(
            color = barColor.copy(alpha = 0.6f),
            topLeft = Offset((barWidthPx + gapPx) * 2f, maxH - bar3H),
            size = Size(barWidthPx, bar3H),
            cornerRadius = cornerRadius
        )
    }
}

@Composable
fun AlbumGridItem(
    album: Album,
    onClick: () -> Unit,
    onPlayClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    val layoutProfile = LocalLayoutProfile.current
    val isTabletLandscape = layoutProfile.isTabletLandscape
    val strings = com.dentarune.player.ui.i18n.LocalAppStrings.current
    val subLabel = if (album.isSingle) {
        "${album.localizedArtist(strings)} • ${strings.singleLabel}"
    } else {
        "${album.localizedArtist(strings)} • ${strings.formatTracksCount(album.trackCount)}"
    }

    if (isTabletLandscape) {

        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(palette.card)
                .border(1.dp, palette.border, RoundedCornerShape(22.dp))
                .bounceClick(onClick = onClick)
                .testTag("album_item_${album.id}"),
            contentAlignment = Alignment.Center
        ) {
            if (!album.albumArtUri.isNullOrBlank()) {
                val context = LocalContext.current
                val imageRequest = remember(album.albumArtUri) {
                    coil.request.ImageRequest.Builder(context)
                        .data(album.albumArtUri)
                        .size(420)
                        .crossfade(160)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = album.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.cardHighlight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Album,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }

            if (album.isSingle) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC12121A))
                        .border(1.dp, Color(0x44FFFFFF), CircleShape)
                        .bounceClick(onClick = onPlayClick)
                        .testTag("album_single_play_${album.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = strings.playAction,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xCC12121A))
                        .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = strings.singleLabel,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color(0xCC000000),
                                Color(0xF0000000)
                            )
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Column {
                    Text(
                        text = album.cleanDisplayTitle,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subLabel,
                        color = Color(0xFFD6D6E2),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(palette.card)
            .border(1.dp, palette.border, RoundedCornerShape(24.dp))
            .bounceClick(onClick = onClick)
            .padding(10.dp)
            .testTag("album_item_${album.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(palette.cardHighlight),
            contentAlignment = Alignment.Center
        ) {
            if (!album.albumArtUri.isNullOrBlank()) {
                val context = LocalContext.current
                val imageRequest = remember(album.albumArtUri) {
                    coil.request.ImageRequest.Builder(context)
                        .data(album.albumArtUri)
                        .size(420)
                        .crossfade(160)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = album.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(palette.cardHighlight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Album,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            if (album.isSingle) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC12121A))
                        .border(1.dp, Color(0x44FFFFFF), CircleShape)
                        .bounceClick(onClick = onPlayClick)
                        .testTag("album_single_play_${album.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = strings.playAction,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xCC12121A))
                        .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = strings.singleLabel,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = album.cleanDisplayTitle,
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subLabel,
            color = palette.textSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TrackGridItem(
    track: AudioTrack,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit = {},
    isMultiSelectMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    val targetBg = when {
        isSelected -> palette.cardHighlight
        isCurrentTrack -> palette.cardElevated
        else -> palette.card
    }
    val targetBorder = when {
        isSelected -> palette.textPrimary
        isCurrentTrack -> palette.textPrimary.copy(alpha = 0.4f)
        else -> palette.border
    }
    val bg by animateColorAsState(targetValue = targetBg, animationSpec = tween(250), label = "TrackGridBg")
    val borderCol by animateColorAsState(targetValue = targetBorder, animationSpec = tween(250), label = "TrackGridBorder")

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1.0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 320f),
        label = "TrackGridPressScale"
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(22.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(22.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(10.dp)
            .testTag("track_grid_${track.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.cardHighlight),
            contentAlignment = Alignment.Center
        ) {
            if (!track.albumArtUri.isNullOrBlank()) {
                val context = LocalContext.current
                val imageRequest = remember(track.albumArtUri) {
                    coil.request.ImageRequest.Builder(context)
                        .data(track.albumArtUri)
                        .size(420)
                        .crossfade(160)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = track.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(palette.cardHighlight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = isCurrentTrack,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(160)),
                modifier = Modifier.matchParentSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    MiniEqualizerBars(isPlaying = isPlaying)
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = isMultiSelectMode,
                enter = scaleIn(initialScale = 0.7f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 400f)) + fadeIn(tween(160)),
                exit = scaleOut(targetScale = 0.7f, animationSpec = tween(140)) + fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                val gridCheckBg by animateColorAsState(
                    targetValue = if (isSelected) palette.textPrimary else Color(0xCC181822),
                    animationSpec = tween(180),
                    label = "TrackGridCheckBg"
                )
                val gridCheckBorder by animateColorAsState(
                    targetValue = if (isSelected) palette.textPrimary else Color.White,
                    animationSpec = tween(180),
                    label = "TrackGridCheckBorder"
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(gridCheckBg)
                        .border(1.5.dp, gridCheckBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isSelected,
                        enter = scaleIn(initialScale = 0.55f, animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f)) + fadeIn(tween(130)),
                        exit = scaleOut(targetScale = 0.55f, animationSpec = tween(110)) + fadeOut(tween(110))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = palette.background,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = track.displayTitle,
            color = palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = track.displayArtist,
            color = palette.textSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ArtistListItem(
    artist: Artist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.card)
            .border(1.dp, palette.border, RoundedCornerShape(20.dp))
            .bounceClick(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("artist_item_${artist.name.hashCode()}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(palette.cardHighlight),
            contentAlignment = Alignment.Center
        ) {
            if (!artist.customPhotoUri.isNullOrBlank()) {
                val context = LocalContext.current
                val imageRequest = remember(artist.customPhotoUri) {
                    coil.request.ImageRequest.Builder(context)
                        .data(artist.customPhotoUri)
                        .size(160)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = artist.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.displayName,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val strings = com.dentarune.player.ui.i18n.LocalAppStrings.current
            Text(
                text = strings.artistTracksAndReleasesSubtitle(artist.trackCount, artist.albumCount),
                color = palette.textSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
fun AlbumListItem(
    album: Album,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.card)
            .border(1.dp, palette.border, RoundedCornerShape(20.dp))
            .bounceClick(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("album_list_item_${album.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(palette.cardHighlight),
            contentAlignment = Alignment.Center
        ) {
            if (!album.albumArtUri.isNullOrBlank()) {
                val context = LocalContext.current
                val imageRequest = remember(album.albumArtUri) {
                    coil.request.ImageRequest.Builder(context)
                        .data(album.albumArtUri)
                        .size(160)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = album.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Album,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.cleanDisplayTitle,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val strings = com.dentarune.player.ui.i18n.LocalAppStrings.current
            val subText = if (album.isSingle) {
                "${album.localizedArtist(strings)} • ${strings.singleLabel}"
            } else {
                "${album.localizedArtist(strings)} • ${strings.albumLabel} • ${strings.formatTracksCount(album.trackCount)}"
            }
            Text(
                text = subText,
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PlaylistGridItem(
    playlist: Playlist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    val layoutProfile = LocalLayoutProfile.current
    val cardCorner = if (layoutProfile.isTabletLandscape) 22.dp else 24.dp
    val isFav = playlist.isSystemFavorites
    val favAccent = if (palette.isLight) Color(0xFFD81B60) else Color(0xFFFF5E8A)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(cardCorner))
            .background(palette.card)
            .border(
                1.dp,
                if (isFav) favAccent.copy(alpha = 0.5f) else palette.border,
                RoundedCornerShape(cardCorner)
            )
            .bounceClick(onClick = onClick)
            .padding(10.dp)
            .testTag("playlist_item_${playlist.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(if (layoutProfile.isTabletLandscape) 18.dp else 20.dp))
                .background(if (isFav) Color(0xFF080B24) else palette.cardHighlight),
            contentAlignment = Alignment.Center
        ) {
            if (!playlist.coverUri.isNullOrBlank()) {
                val context = LocalContext.current
                val imageRequest = remember(playlist.coverUri) {
                    coil.request.ImageRequest.Builder(context)
                        .data(playlist.coverUri)
                        .size(420)
                        .crossfade(160)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = playlist.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(palette.cardHighlight, palette.cardElevated)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.QueueMusic,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            val strings = com.dentarune.player.ui.i18n.LocalAppStrings.current
            if (isFav) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFF2A6D).copy(alpha = 0.85f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = strings.favoriteStarBadge,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val strings = com.dentarune.player.ui.i18n.LocalAppStrings.current
        Text(
            text = playlist.localizedTitle(strings),
            color = if (isFav) favAccent else palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = strings.formatTracksCount(playlist.trackIds.size),
            color = palette.textSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PlaylistListItem(
    playlist: Playlist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    val isFav = playlist.isSystemFavorites
    val favAccent = if (palette.isLight) Color(0xFFD81B60) else Color(0xFFFF5E8A)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.card)
            .border(
                1.dp,
                if (isFav) favAccent.copy(alpha = 0.5f) else palette.border,
                RoundedCornerShape(20.dp)
            )
            .bounceClick(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("playlist_list_item_${playlist.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (isFav) Color(0xFF080B24) else palette.cardHighlight),
            contentAlignment = Alignment.Center
        ) {
            if (!playlist.coverUri.isNullOrBlank()) {
                val context = LocalContext.current
                val imageRequest = remember(playlist.coverUri) {
                    coil.request.ImageRequest.Builder(context)
                        .data(playlist.coverUri)
                        .size(160)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = playlist.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.QueueMusic,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        val strings = com.dentarune.player.ui.i18n.LocalAppStrings.current
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.localizedTitle(strings),
                color = if (isFav) favAccent else palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = strings.formatTracksCount(playlist.trackIds.size),
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ArtistGridItem(
    artist: Artist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    val strings = com.dentarune.player.ui.i18n.LocalAppStrings.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(palette.card)
            .border(1.dp, palette.border, RoundedCornerShape(24.dp))
            .bounceClick(onClick = onClick)
            .padding(12.dp)
            .testTag("artist_grid_item_${artist.name}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(CircleShape)
                .background(palette.cardHighlight)
                .border(1.dp, palette.border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (!artist.customPhotoUri.isNullOrBlank()) {
                val context = LocalContext.current
                val imageRequest = remember(artist.customPhotoUri) {
                    coil.request.ImageRequest.Builder(context)
                        .data(artist.customPhotoUri)
                        .size(420)
                        .crossfade(160)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = artist.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = artist.displayName,
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = strings.artistTracksAndReleasesSubtitle(artist.trackCount, artist.albumCount),
            color = palette.textSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

