package com.dentarune.player.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Size
import com.dentarune.player.data.model.PlaybackUiState
import com.dentarune.player.ui.glow.ExtractedGlowColors
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.theme.AppTheme

internal fun formatArtistAndAudioMeta(artist: String, formatInfo: String): String {
    val cleanArtist = artist.trim()
    val cleanFormat = formatInfo.trim()
    if (cleanFormat.isEmpty()) return cleanArtist
    if (cleanArtist.isEmpty()) return cleanFormat
    return "\u2068$cleanArtist\u2069 \u2022 \u2068$cleanFormat\u2069"
}

@Composable
fun MiniPlayer(
    playbackState: PlaybackUiState,
    glowColors: ExtractedGlowColors,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit = {},
    onExpandPlayer: () -> Unit,
    progressProvider: () -> Float = { 0f },
    expandProgressProvider: () -> Float = { 0f },
    showArtworkThumbnail: Boolean = true,
    useStandaloneContainerChrome: Boolean = true,
    onArtworkBoundsInMiniPlayerChanged: ((Rect) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val track = playbackState.currentTrack ?: return
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val readableGlow = palette.readableAccent(glowColors.primary, forText = true)
    val capsuleShape = RoundedCornerShape(36.dp)
    var miniContainerBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    val latestOnSkipNext by rememberUpdatedState(onSkipNext)
    val latestOnSkipPrevious by rememberUpdatedState(onSkipPrevious)
    val latestExpandProgressProvider by rememberUpdatedState(expandProgressProvider)

    val containerModifier = if (useStandaloneContainerChrome) {
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .shadow(
                elevation = if (palette.isLight) 12.dp else 20.dp,
                shape = capsuleShape,
                spotColor = readableGlow.copy(alpha = if (palette.isLight) 0.25f else 0.40f)
            )
            .clip(capsuleShape)
            .background(palette.pillBackground)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        readableGlow.copy(alpha = if (palette.isLight) 0.40f else 0.50f),
                        glowColors.secondary.copy(alpha = 0.25f),
                        palette.pillBorder
                    )
                ),
                shape = capsuleShape
            )
    } else {
        modifier.fillMaxWidth()
    }

    Box(
        modifier = containerModifier
            .onGloballyPositioned { coords ->
                if (coords.size.width > 0 && coords.size.height > 0) {
                    miniContainerBoundsInRoot = coords.boundsInRoot()
                }
            }
            .graphicsLayer {
                val p = expandProgressProvider()

                alpha = (1f - (p / 0.4f)).coerceIn(0f, 1f)
            }
            .pointerInput(Unit) {
                var accumulatedHorizontal = 0f
                var skipTriggered = false
                detectHorizontalDragGestures(
                    onDragStart = {
                        accumulatedHorizontal = 0f
                        skipTriggered = false
                    },
                    onDragEnd = {
                        accumulatedHorizontal = 0f
                        skipTriggered = false
                    },
                    onDragCancel = {
                        accumulatedHorizontal = 0f
                        skipTriggered = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (latestExpandProgressProvider() < 0.05f) {
                            change.consume()
                            accumulatedHorizontal += dragAmount
                            if (!skipTriggered && accumulatedHorizontal < -65f) {
                                skipTriggered = true
                                latestOnSkipNext()
                            } else if (!skipTriggered && accumulatedHorizontal > 65f) {
                                skipTriggered = true
                                latestOnSkipPrevious()
                            }
                        }
                    }
                )
            }

            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (expandProgressProvider() < 0.15f) {
                    onExpandPlayer()
                }
            }
            .testTag("mini_player_container")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .onGloballyPositioned { slotCoords ->
                            val containerRect = miniContainerBoundsInRoot
                            if (containerRect != null && slotCoords.size.width > 0 && slotCoords.size.height > 0) {
                                val slotRect = slotCoords.boundsInRoot()
                                onArtworkBoundsInMiniPlayerChanged?.invoke(
                                    Rect(
                                        left = slotRect.left - containerRect.left,
                                        top = slotRect.top - containerRect.top,
                                        right = slotRect.right - containerRect.left,
                                        bottom = slotRect.bottom - containerRect.top
                                    )
                                )
                            }
                        }
                        .clip(RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (showArtworkThumbnail) {
                        SmoothAlbumArtTransition(
                            artUri = track.albumArtUri,
                            trackKey = track.id,
                            contentDescription = track.displayTitle,
                            requestSizePx = 160,
                            cacheKeyPrefix = "thumb_160_",
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(glowColors.primary.copy(alpha = 0.55f), glowColors.secondary.copy(alpha = 0.55f))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                AnimatedContent(
                    targetState = track,
                    contentKey = { "${it.id}_${it.displayTitle}_${it.displayArtist}_${it.displayAlbum}" },
                    transitionSpec = {
                        (slideInVertically(animationSpec = spring(stiffness = 380f, dampingRatio = 0.82f)) { it / 2 } +
                            scaleIn(initialScale = 0.96f, animationSpec = tween(200)) +
                            fadeIn(animationSpec = tween(200)))
                            .togetherWith(
                                slideOutVertically(animationSpec = spring(stiffness = 380f, dampingRatio = 0.82f)) { -it / 2 } +
                                    scaleOut(targetScale = 0.96f, animationSpec = tween(160)) +
                                    fadeOut(animationSpec = tween(160))
                            )
                    },
                    label = "MiniPlayerTrackInfoTransition",
                    modifier = Modifier.weight(1f)
                ) { animatedTrack ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = animatedTrack.displayTitle,
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Start,
                            style = TextStyle(textDirection = TextDirection.Content),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatArtistAndAudioMeta(animatedTrack.displayArtist, animatedTrack.audioFormatInfo),
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Start,
                            style = TextStyle(textDirection = TextDirection.Content),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                val playCapsuleBg by animateColorAsState(
                    targetValue = readableGlow.copy(alpha = if (palette.isLight) 0.16f else 0.22f),
                    animationSpec = tween(320),
                    label = "MiniPlayCapsuleBg"
                )
                val playCapsuleTint by animateColorAsState(
                    targetValue = readableGlow,
                    animationSpec = tween(320),
                    label = "MiniPlayCapsuleTint"
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(playCapsuleBg)
                        .bounceClick(onClick = onTogglePlayPause)
                        .testTag("mini_player_play_pause"),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = playbackState.isPlaying,
                        transitionSpec = {
                            (scaleIn(initialScale = 0.72f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f)) + fadeIn(tween(150))) togetherWith
                                (scaleOut(targetScale = 0.72f, animationSpec = tween(120)) + fadeOut(tween(120)))
                        },
                        label = "MiniPlayPauseIconTransition"
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (playing) strings.pauseLabel else strings.playLabel,
                            tint = playCapsuleTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                val (miniNextOffsetDp, triggerMiniNextAnim) = rememberDirectionalSkipAnim(1f)
                IconButton(
                    onClick = {
                        triggerMiniNextAnim()
                        onSkipNext()
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .bounceClick()
                        .testTag("mini_player_next")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = strings.nextTrack,
                        tint = palette.textPrimary,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer { translationX = miniNextOffsetDp * density }
                    )
                }
            }

            MiniPlayerProgressBar(
                progressProvider = progressProvider,
                color = readableGlow,
                trackColor = palette.border
            )
        }
    }
}

@Composable
private fun MiniPlayerProgressBar(
    progressProvider: () -> Float,
    color: Color,
    trackColor: Color
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.5.dp)
    ) {
        val fraction = progressProvider().coerceIn(0f, 1f)
        drawRect(color = trackColor, size = size)
        if (fraction > 0f) {
            drawRect(
                color = color,
                size = Size(width = size.width * fraction, height = size.height)
            )
        }
    }
}
