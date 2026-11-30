package com.dentarune.player.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.dentarune.player.ui.theme.AppTheme

@Composable
fun WaveformSeekBar(
    progressProvider: () -> Float,
    durationMs: Long,
    trackId: Long,
    glowColor: Color,
    isPlaying: Boolean,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val palette = AppTheme.colors
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)

    val hapticSteps = 48
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }
    var lastDragBarIndex by remember { mutableIntStateOf(-1) }
    var lastHapticUptimeMs by remember { mutableLongStateOf(0L) }

    val barHeightDp by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 6.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 400f),
        label = "SeekBarThickness"
    )

    val trackBackgroundColor = palette.textPrimary.copy(alpha = if (palette.isLight) 0.18f else 0.22f)
    val trackFilledColor = palette.textPrimary.copy(alpha = if (isDragging) 0.98f else 0.86f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .testTag("waveform_seek_bar")
            .pointerInput(trackId, durationMs) {
                detectTapGestures { offset ->
                    if (size.width <= 0 || durationMs <= 0L) return@detectTapGestures
                    val newProgress = (offset.x / size.width.toFloat()).takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
                    val targetMs = (newProgress * durationMs).toLong().coerceIn(0L, durationMs)
                    latestOnSeekTo(targetMs)
                }
            }
            .pointerInput(trackId, durationMs) {
                detectDragGestures(
                    onDragStart = { offset ->
                        if (size.width <= 0 || durationMs <= 0L) return@detectDragGestures
                        isDragging = true
                        val newProgress = (offset.x / size.width.toFloat()).takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
                        dragProgress = newProgress
                        lastDragBarIndex = (newProgress * (hapticSteps - 1)).toInt().coerceIn(0, hapticSteps - 1)
                    },
                    onDrag = { change, _ ->
                        if (size.width <= 0 || durationMs <= 0L) return@detectDragGestures
                        change.consume()
                        val newProgress = (change.position.x / size.width.toFloat()).takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
                        dragProgress = newProgress
                        val newBarIdx = (newProgress * (hapticSteps - 1)).toInt().coerceIn(0, hapticSteps - 1)
                        if (newBarIdx != lastDragBarIndex) {
                            lastDragBarIndex = newBarIdx
                            val now = SystemClock.uptimeMillis()
                            if (now - lastHapticUptimeMs >= 35L) {
                                lastHapticUptimeMs = now
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    },
                    onDragEnd = {
                        val wasDragging = isDragging
                        isDragging = false
                        lastDragBarIndex = -1
                        if (wasDragging && durationMs > 0L) {
                            val safeProgress = dragProgress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
                            val targetMs = (safeProgress * durationMs).toLong().coerceIn(0L, durationMs)
                            latestOnSeekTo(targetMs)
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                        lastDragBarIndex = -1
                    }
                )
            }
    ) {
        val rawProgress = if (isDragging) dragProgress else progressProvider()
        val displayProgress = rawProgress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        val totalWidth = size.width
        val canvasHeight = size.height
        val barH = barHeightDp.toPx().coerceAtMost(canvasHeight)
        val y = (canvasHeight - barH) / 2f
        val cornerRadius = CornerRadius(barH / 2f, barH / 2f)

        drawRoundRect(
            color = trackBackgroundColor,
            topLeft = Offset(0f, y),
            size = Size(totalWidth, barH),
            cornerRadius = cornerRadius
        )

        val filledRight = (totalWidth * displayProgress).coerceIn(0f, totalWidth)
        if (filledRight > 0.5f) {
            clipRect(left = 0f, top = 0f, right = filledRight, bottom = canvasHeight) {
                drawRoundRect(
                    color = trackFilledColor,
                    topLeft = Offset(0f, y),
                    size = Size(totalWidth, barH),
                    cornerRadius = cornerRadius
                )
            }
        }
    }
}

