package com.dentarune.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.dentarune.player.data.model.NotificationCategory
import com.dentarune.player.data.model.OneUINotificationEvent
import com.dentarune.player.ui.theme.AppTheme
import com.dentarune.player.ui.theme.calculateWcagContrast
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OneUINotificationBanner(
    event: OneUINotificationEvent?,
    glowColor: Color,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    val density = LocalDensity.current
    val cutoutTopDp = with(density) { WindowInsets.displayCutout.getTop(this).toDp() }
    val statusTopDp = with(density) { WindowInsets.statusBarsIgnoringVisibility.getTop(this).toDp() }
    val topSafeOffset = maxOf(cutoutTopDp, statusTopDp, 24.dp) + 12.dp
    val horizontalCutoutPadding = WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal).asPaddingValues()

    AnimatedVisibility(
        visible = event != null,
        enter = slideInVertically(
            initialOffsetY = { -it - 40 },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ) + scaleIn(
            initialScale = 0.88f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ) + fadeIn(),
        exit = slideOutVertically(
            targetOffsetY = { -it - 40 },
            animationSpec = spring(stiffness = Spring.StiffnessMedium)
        ) + scaleOut(targetScale = 0.90f) + fadeOut(),
        modifier = modifier
            .zIndex(100f)
            .padding(top = topSafeOffset)
            .padding(horizontalCutoutPadding)
    ) {
        val current = event ?: return@AnimatedVisibility
        val coroutineScope = rememberCoroutineScope()
        val latestOnDismiss by rememberUpdatedState(onDismiss)
        val offsetX = remember(current.id) { Animatable(0f) }
        var bannerWidthPx by remember { mutableFloatStateOf(1f) }
        var isTouching by remember(current.id) { mutableStateOf(false) }
        var isDragging by remember(current.id) { mutableStateOf(false) }

        LaunchedEffect(current.id, isTouching, isDragging) {
            if (!isTouching && !isDragging) {
                val timeoutMs = if (!current.actionLabel.isNullOrBlank()) 6_000L else 4_000L
                delay(timeoutMs)
                latestOnDismiss()
            }
        }

        val rawAccentColor = when (current.category) {
            NotificationCategory.PLAYLIST_REMOVE -> Color(0xFFFF5E8A)
            NotificationCategory.DUPLICATE_SKIPPED -> Color(0xFFFFB74D)
            NotificationCategory.RANDOM_TRACK -> Color(0xFF00E5FF)
            NotificationCategory.PLAYLIST_ADD -> Color(0xFF10B981)
            NotificationCategory.LAN -> Color(0xFFA855F7)
            else -> glowColor
        }
        val accentColor = palette.readableAccent(rawAccentColor)
        val actionTextColor = if (calculateWcagContrast(Color.Black, accentColor) >= 4.5) Color.Black else Color.White

        val icon = when (current.category) {
            NotificationCategory.PLAYLIST_ADD -> Icons.Default.PlaylistAddCheck
            NotificationCategory.PLAYLIST_REMOVE -> Icons.Default.DeleteOutline
            NotificationCategory.DUPLICATE_SKIPPED -> Icons.Default.WarningAmber
            NotificationCategory.RANDOM_TRACK -> Icons.Default.Shuffle
            NotificationCategory.QUEUE_UPDATED -> Icons.Default.QueueMusic
            NotificationCategory.LYRICS_CACHE -> Icons.Default.CloudDownload
            NotificationCategory.LAN -> Icons.Default.WifiTethering
            NotificationCategory.SLEEP_TIMER -> Icons.Default.Timer
            NotificationCategory.INFO -> Icons.Default.CheckCircle
        }

        val capsuleShape = RoundedCornerShape(28.dp)
        val dragFraction = (abs(offsetX.value) / bannerWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val swipeAlpha = (1f - dragFraction * 0.85f).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 560.dp)
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .onSizeChanged { size ->
                    if (size.width > 0) {
                        bannerWidthPx = size.width.toFloat()
                    }
                }
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .graphicsLayer { alpha = swipeAlpha }
                .pointerInput(current.id) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isTouching = true
                        waitForUpOrCancellation()
                        isTouching = false
                    }
                }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        coroutineScope.launch {
                            offsetX.snapTo(offsetX.value + delta)
                        }
                    },
                    onDragStarted = {
                        isDragging = true
                    },
                    onDragStopped = { velocity ->
                        coroutineScope.launch {
                            val width = bannerWidthPx.coerceAtLeast(1f)
                            val shouldDismiss = abs(offsetX.value) > width * 0.35f || abs(velocity) > 1000f
                            if (shouldDismiss) {
                                val targetX = if (offsetX.value != 0f) {
                                    if (offsetX.value > 0f) width * 1.15f else -width * 1.15f
                                } else {
                                    if (velocity >= 0f) width * 1.15f else -width * 1.15f
                                }
                                offsetX.animateTo(
                                    targetValue = targetX,
                                    animationSpec = tween(durationMillis = 160)
                                )
                                isDragging = false
                                latestOnDismiss()
                            } else {
                                offsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                                isDragging = false
                            }
                        }
                    }
                )
                .shadow(
                    elevation = if (palette.isLight) 14.dp else 22.dp,
                    shape = capsuleShape,
                    spotColor = accentColor.copy(alpha = if (palette.isLight) 0.28f else 0.45f)
                )
                .clip(capsuleShape)
                .background(palette.pillBackground)
                .border(
                    width = 1.2.dp,
                    brush = Brush.horizontalGradient(
                        listOf(
                            accentColor.copy(alpha = 0.75f),
                            accentColor.copy(alpha = 0.25f),
                            palette.border
                        )
                    ),
                    shape = capsuleShape
                )
                .clickable { onDismiss() }
                .padding(horizontal = 14.dp, vertical = 11.dp)
                .testTag("oneui_notification_banner")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    val context = LocalContext.current
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accentColor.copy(alpha = 0.16f))
                            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!current.artworkUri.isNullOrBlank()) {
                            AsyncImage(
                                model = remember(current.artworkUri) {
                                    ImageRequest.Builder(context)
                                        .data(current.artworkUri)
                                        .crossfade(false)
                                        .build()
                                },
                                contentDescription = current.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        } else {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = current.title,
                            color = palette.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!current.subtitle.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = current.subtitle,
                                color = palette.textSecondary,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (!current.actionLabel.isNullOrBlank() && current.onAction != null) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(accentColor)
                            .bounceClick(onClick = {
                                current.onAction.invoke()
                                onDismiss()
                            })
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("oneui_notification_action_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = current.actionLabel,
                            color = actionTextColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(palette.cardHighlight)
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = com.dentarune.player.ui.i18n.LocalAppStrings.current.closeAction,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
