package com.dentarune.player.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Precision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object MotionSpecs {
    val fluidEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
    val pressSquishSpec: SpringSpec<Float> = spring(dampingRatio = 0.72f, stiffness = 580f)
    val pressReleaseSpec: SpringSpec<Float> = spring(dampingRatio = 0.50f, stiffness = 360f)
    val morphSpringSpec: SpringSpec<Float> = spring(dampingRatio = 0.68f, stiffness = 320f)
    val popupSpringSpec: SpringSpec<Float> = spring(dampingRatio = 0.66f, stiffness = 350f)
    val sheetSpringSpec: SpringSpec<Float> = spring(dampingRatio = 0.80f, stiffness = 290f)
    val bloomSpringSpec: SpringSpec<Float> = spring(dampingRatio = 0.72f, stiffness = 240f)
    val coverBreathSpringSpec: SpringSpec<Float> = spring(dampingRatio = 0.62f, stiffness = 250f)
    val heartPopSpringSpec: SpringSpec<Float> = spring(dampingRatio = 0.42f, stiffness = 420f)
    val drillScaleInSpec: SpringSpec<Float> = spring(dampingRatio = 0.72f, stiffness = 330f)
    val drillScaleOutSpec: SpringSpec<Float> = spring(dampingRatio = 0.84f, stiffness = 400f)
}

private val FADE_TRANSPARENT_TO_BLACK = listOf(Color.Transparent, Color.Black)
private val FADE_BLACK_TO_TRANSPARENT = listOf(Color.Black, Color.Transparent)

@Composable
fun AppLaunchOverlay(
    backgroundColor: Color,
    accentColor: Color,
    onRevealContent: () -> Unit,
    onFinished: () -> Unit
) {
    val drawProgress = remember { Animatable(0f) }
    val sheenProgress = remember { Animatable(-0.35f) }
    val logoScale = remember { Animatable(0.95f) }
    val overlayAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        delay(110L)
        launch {
            logoScale.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 760, easing = MotionSpecs.fluidEasing)
            )
        }
        drawProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 880, easing = CubicBezierEasing(0.32f, 0.0f, 0.22f, 1.0f))
        )
        sheenProgress.animateTo(
            targetValue = 1.35f,
            animationSpec = tween(durationMillis = 360, easing = MotionSpecs.fluidEasing)
        )
        delay(120L)
        onRevealContent()
        launch {
            logoScale.animateTo(
                targetValue = 1.055f,
                animationSpec = tween(durationMillis = 340, easing = MotionSpecs.fluidEasing)
            )
        }
        overlayAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 340, easing = MotionSpecs.fluidEasing)
        )
        onFinished()
    }

    val logoNavyCenter = remember { Color(0xFF15315E) }
    val logoNavyEdge = remember { Color(0xFF071122) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .drawWithCache {
                val bgBrush = Brush.radialGradient(
                    colors = listOf(logoNavyCenter, logoNavyEdge, backgroundColor),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.maxDimension * 0.72f
                )
                onDrawBehind {
                    drawRect(brush = bgBrush)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 236.dp, height = 112.dp)
                .graphicsLayer {
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                }
                .drawWithCache {
                    val sx = size.width / 300f
                    val sy = size.height / 140f
                    val strokePx = 11.5f * minOf(sx, sy)
                    val strokeStyle = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                    val logoBrush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFFFFF),
                            Color(0xFFE6EDF5),
                            Color(0xFFCBD7E6)
                        ),
                        startY = 20f * sy,
                        endY = 120f * sy
                    )

                    val cPath = Path().apply {
                        arcTo(
                            rect = Rect(
                                left = 34f * sx,
                                top = 34f * sy,
                                right = 106f * sx,
                                bottom = 106f * sy
                            ),
                            startAngleDegrees = -42f,
                            sweepAngleDegrees = -276f,
                            forceMoveTo = true
                        )
                    }

                    val playAndUpperArrowPath = Path().apply {
                        moveTo(118f * sx, 38f * sy)
                        lineTo(118f * sx, 97f * sy)
                        quadraticBezierTo(118f * sx, 108f * sy, 128f * sx, 103f * sy)
                        lineTo(164f * sx, 81f * sy)
                        cubicTo(
                            184f * sx, 68f * sy,
                            195f * sx, 46f * sy,
                            220f * sx, 46f * sy
                        )
                        lineTo(246f * sx, 46f * sy)
                    }

                    val upperDiagPath = Path().apply {
                        moveTo(118f * sx, 38f * sy)
                        quadraticBezierTo(118f * sx, 28f * sy, 128f * sx, 33f * sy)
                        lineTo(167f * sx, 56f * sy)
                    }

                    val lowerArrowPath = Path().apply {
                        moveTo(192f * sx, 77f * sy)
                        cubicTo(
                            203f * sx, 87f * sy,
                            212f * sx, 94f * sy,
                            224f * sx, 94f * sy
                        )
                        lineTo(246f * sx, 94f * sy)
                    }

                    val upperHeadPath = Path().apply {
                        moveTo(234f * sx, 33f * sy)
                        lineTo(248f * sx, 46f * sy)
                        lineTo(234f * sx, 59f * sy)
                    }

                    val lowerHeadPath = Path().apply {
                        moveTo(234f * sx, 81f * sy)
                        lineTo(248f * sx, 94f * sy)
                        lineTo(234f * sx, 107f * sy)
                    }

                    val pmC = PathMeasure().apply { setPath(cPath, false) }
                    val pmMain = PathMeasure().apply { setPath(playAndUpperArrowPath, false) }
                    val pmUpperDiag = PathMeasure().apply { setPath(upperDiagPath, false) }
                    val pmLowerArrow = PathMeasure().apply { setPath(lowerArrowPath, false) }
                    val pmUpperHead = PathMeasure().apply { setPath(upperHeadPath, false) }
                    val pmLowerHead = PathMeasure().apply { setPath(lowerHeadPath, false) }
                    val seg = Path()
                    val sparkRadius = strokePx * 2.1f

                    onDrawBehind {
                        val p = drawProgress.value
                        val cFrac = (p / 0.44f).coerceIn(0f, 1f)
                        val mainFrac = ((p - 0.14f) / 0.72f).coerceIn(0f, 1f)
                        val upperDiagFrac = ((p - 0.20f) / 0.36f).coerceIn(0f, 1f)
                        val lowerArrowFrac = ((p - 0.56f) / 0.30f).coerceIn(0f, 1f)
                        val headFrac = ((p - 0.78f) / 0.22f).coerceIn(0f, 1f)

                        fun drawPartial(pm: PathMeasure, fullPath: Path, frac: Float, showSpark: Boolean) {
                            if (frac <= 0.001f) return
                            if (frac >= 0.999f) {
                                drawPath(path = fullPath, brush = logoBrush, style = strokeStyle)
                                return
                            }
                            val len = pm.length
                            if (len <= 0f) return
                            seg.reset()
                            pm.getSegment(0f, len * frac, seg, true)
                            drawPath(path = seg, brush = logoBrush, style = strokeStyle)
                            if (showSpark && frac in 0.04f..0.96f) {
                                val tip = pm.getPosition(len * frac)
                                val sparkAlpha = (1f - kotlin.math.abs(frac - 0.5f) * 1.4f).coerceIn(0.15f, 0.72f)
                                drawCircle(
                                    color = Color.White.copy(alpha = sparkAlpha * 0.42f),
                                    radius = sparkRadius,
                                    center = tip
                                )
                                drawCircle(
                                    color = accentColor.copy(alpha = sparkAlpha * 0.35f),
                                    radius = sparkRadius * 0.6f,
                                    center = tip
                                )
                            }
                        }

                        drawPartial(pmC, cPath, cFrac, showSpark = true)
                        drawPartial(pmUpperDiag, upperDiagPath, upperDiagFrac, showSpark = false)
                        drawPartial(pmLowerArrow, lowerArrowPath, lowerArrowFrac, showSpark = true)
                        drawPartial(pmMain, playAndUpperArrowPath, mainFrac, showSpark = true)
                        drawPartial(pmUpperHead, upperHeadPath, headFrac, showSpark = false)
                        drawPartial(pmLowerHead, lowerHeadPath, headFrac, showSpark = false)

                        val sheen = sheenProgress.value
                        if (p >= 0.99f && sheen in -0.3f..1.3f) {
                            val band = size.width * 0.22f
                            val cx = size.width * sheen
                            val sheenBrush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.40f),
                                    Color.Transparent
                                ),
                                start = Offset(cx - band, 0f),
                                end = Offset(cx + band * 0.6f, size.height)
                            )
                            drawPath(cPath, brush = sheenBrush, style = strokeStyle)
                            drawPath(upperDiagPath, brush = sheenBrush, style = strokeStyle)
                            drawPath(lowerArrowPath, brush = sheenBrush, style = strokeStyle)
                            drawPath(playAndUpperArrowPath, brush = sheenBrush, style = strokeStyle)
                            drawPath(upperHeadPath, brush = sheenBrush, style = strokeStyle)
                            drawPath(lowerHeadPath, brush = sheenBrush, style = strokeStyle)
                        }
                    }
                }
        )
    }
}

private fun drawableToSoftwareBitmap(drawable: Drawable): Bitmap? {
    if (drawable is BitmapDrawable) {
        val bmp = drawable.bitmap ?: return null
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
            bmp.config == Bitmap.Config.HARDWARE
        ) {
            bmp.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bmp
        }
    }
    val w = drawable.intrinsicWidth.coerceIn(1, 1024)
    val h = drawable.intrinsicHeight.coerceIn(1, 1024)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    drawable.setBounds(0, 0, w, h)
    drawable.draw(canvas)
    return bmp
}

private fun computeBitmapVisualSignature(bitmap: Bitmap): Long {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return 0L
    var hash = 1469598103934665603L
    val aspectBucket = ((w.toLong() * 100L) / h.toLong())
    hash = (hash xor aspectBucket) * 1099511628211L
    val grid = 5
    for (gy in 0 until grid) {
        val py = (((gy + 0.5f) / grid) * h).toInt().coerceIn(0, h - 1)
        for (gx in 0 until grid) {
            val px = (((gx + 0.5f) / grid) * w).toInt().coerceIn(0, w - 1)
            val pixel = bitmap.getPixel(px, py)
            val r = (pixel ushr 16) and 0xF8
            val g = (pixel ushr 8) and 0xF8
            val b = pixel and 0xF8
            val quantized = (r shl 16) or (g shl 8) or b
            hash = (hash xor quantized.toLong()) * 1099511628211L
        }
    }
    return hash
}

@Composable
fun SmoothAlbumArtTransition(
    artUri: String?,
    trackKey: Long,
    contentDescription: String?,
    requestSizePx: Int = 1024,
    cacheKeyPrefix: String = "cover_1024_",
    modifier: Modifier = Modifier,
    placeholder: @Composable () -> Unit
) {
    val context = LocalContext.current
    var displayedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var previousBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var displayedSignature by remember { mutableStateOf<Long?>(null) }
    var displayedUri by remember { mutableStateOf<String?>(null) }
    var lastTrackKey by remember { mutableStateOf<Long?>(null) }
    val transitionProgress = remember { Animatable(1f) }
    val sameCoverPulse = remember { Animatable(1f) }

    LaunchedEffect(artUri, trackKey) {
        val isTrackSwitch = lastTrackKey != null && lastTrackKey != trackKey
        lastTrackKey = trackKey

        if (artUri.isNullOrBlank()) {
            if (displayedBitmap != null) {
                previousBitmap = displayedBitmap
                displayedBitmap = null
                displayedSignature = null
                displayedUri = null
                transitionProgress.snapTo(0f)
                transitionProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 280, easing = MotionSpecs.fluidEasing)
                )
                previousBitmap = null
            }
            return@LaunchedEffect
        }

        if (artUri == displayedUri && displayedBitmap != null) {
            if (isTrackSwitch) {
                sameCoverPulse.animateTo(0.986f, tween(durationMillis = 105, easing = MotionSpecs.fluidEasing))
                sameCoverPulse.animateTo(1.0f, spring(dampingRatio = 0.72f, stiffness = 360f))
            }
            return@LaunchedEffect
        }

        val decodedPair = withContext(Dispatchers.IO) {
            val request = ImageRequest.Builder(context)
                .data(artUri)
                .size(requestSizePx, requestSizePx)
                .precision(Precision.INEXACT)
                .memoryCacheKey("$cacheKeyPrefix$artUri")
                .allowHardware(false)
                .crossfade(false)
                .build()
            val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
            val drawable = (result as? SuccessResult)?.drawable ?: return@withContext null
            val bmp = drawableToSoftwareBitmap(drawable) ?: return@withContext null
            val sig = computeBitmapVisualSignature(bmp)
            bmp.asImageBitmap() to sig
        }

        if (decodedPair == null) {
            if (displayedBitmap != null) {
                previousBitmap = displayedBitmap
                displayedBitmap = null
                displayedSignature = null
                displayedUri = null
                transitionProgress.snapTo(0f)
                transitionProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 280, easing = MotionSpecs.fluidEasing)
                )
                previousBitmap = null
            }
            return@LaunchedEffect
        }

        val (newImageBitmap, newSig) = decodedPair
        displayedUri = artUri

        if (displayedBitmap == null) {
            displayedBitmap = newImageBitmap
            displayedSignature = newSig
            transitionProgress.snapTo(0f)
            transitionProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = MotionSpecs.fluidEasing)
            )
            return@LaunchedEffect
        }

        if (displayedSignature == newSig) {
            if (isTrackSwitch) {
                sameCoverPulse.animateTo(0.986f, tween(durationMillis = 105, easing = MotionSpecs.fluidEasing))
                sameCoverPulse.animateTo(1.0f, spring(dampingRatio = 0.72f, stiffness = 360f))
            }
            return@LaunchedEffect
        }

        previousBitmap = displayedBitmap
        displayedBitmap = newImageBitmap
        displayedSignature = newSig
        transitionProgress.snapTo(0f)
        transitionProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 360, easing = MotionSpecs.fluidEasing)
        )
        previousBitmap = null
    }

    Box(
        modifier = modifier.graphicsLayer {
            val pulse = sameCoverPulse.value
            scaleX = pulse
            scaleY = pulse
        },
        contentAlignment = Alignment.Center
    ) {
        if (displayedBitmap == null && previousBitmap == null) {
            placeholder()
        }
        val prev = previousBitmap
        if (prev != null) {
            Image(
                bitmap = prev,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = transitionProgress.value
                        alpha = (1f - p).coerceIn(0f, 1f)
                        val s = 1f - 0.045f * p
                        scaleX = s
                        scaleY = s
                    }
            )
        }
        val cur = displayedBitmap
        if (cur != null) {
            Image(
                bitmap = cur,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = transitionProgress.value
                        alpha = p.coerceIn(0f, 1f)
                        val s = 1.045f - 0.045f * p
                        scaleX = s
                        scaleY = s
                    }
            )
        }
    }
}

@Composable
fun SpringPopupContent(
    pivotX: Float = 0.85f,
    pivotY: Float = 0f,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val initialShiftPx = with(density) { -16.dp.toPx() }
    val scaleAnim = remember { Animatable(0.82f) }
    val alphaAnim = remember { Animatable(0f) }
    val offsetYAnim = remember { Animatable(initialShiftPx) }

    LaunchedEffect(Unit) {
        launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 160, easing = MotionSpecs.fluidEasing)
            )
        }
        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = MotionSpecs.popupSpringSpec
            )
        }
        launch {
            offsetYAnim.animateTo(
                targetValue = 0f,
                animationSpec = MotionSpecs.popupSpringSpec
            )
        }
    }

    Column(
        modifier = Modifier.graphicsLayer {
            alpha = alphaAnim.value
            scaleX = scaleAnim.value
            scaleY = scaleAnim.value
            translationY = offsetYAnim.value
            transformOrigin = TransformOrigin(pivotX, pivotY)
        },
        content = content
    )
}

fun Modifier.favoriteHeartPop(isFavorite: Boolean): Modifier = composed {
    val scaleAnim = remember { Animatable(1f) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(isFavorite) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        if (isFavorite) {
            scaleAnim.snapTo(0.76f)
            scaleAnim.animateTo(1.30f, animationSpec = tween(durationMillis = 110, easing = MotionSpecs.fluidEasing))
            scaleAnim.animateTo(1.0f, animationSpec = MotionSpecs.heartPopSpringSpec)
        } else {
            scaleAnim.snapTo(1.12f)
            scaleAnim.animateTo(1.0f, animationSpec = MotionSpecs.morphSpringSpec)
        }
    }

    this.graphicsLayer {
        scaleX = scaleAnim.value
        scaleY = scaleAnim.value
    }
}

fun Modifier.appEntryAnimation(
    enabled: Boolean = true,
    triggerReveal: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed this

    val density = LocalDensity.current
    val initialOffsetPx = with(density) { 14.dp.toPx() }
    val scaleAnim = remember { Animatable(0.97f) }
    val alphaAnim = remember { Animatable(0f) }
    val offsetYAnim = remember { Animatable(initialOffsetPx) }

    LaunchedEffect(triggerReveal) {
        if (!triggerReveal) return@LaunchedEffect
        launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 300, easing = MotionSpecs.fluidEasing)
            )
        }
        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 340, easing = MotionSpecs.fluidEasing)
            )
        }
        launch {
            offsetYAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 340, easing = MotionSpecs.fluidEasing)
            )
        }
    }

    this.graphicsLayer {
        alpha = alphaAnim.value
        scaleX = scaleAnim.value
        scaleY = scaleAnim.value
        translationY = offsetYAnim.value
    }
}

fun Modifier.bounceClick(
    scaleDown: Float = 0.90f,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val activePressed = isPressed && enabled
    val scaleXAnim by animateFloatAsState(
        targetValue = if (activePressed) scaleDown else 1f,
        animationSpec = if (activePressed) MotionSpecs.pressSquishSpec else MotionSpecs.pressReleaseSpec,
        label = "PressScaleX"
    )
    val scaleYAnim by animateFloatAsState(
        targetValue = if (activePressed) (scaleDown * 0.98f).coerceAtLeast(0.84f) else 1f,
        animationSpec = if (activePressed) MotionSpecs.pressSquishSpec else MotionSpecs.pressReleaseSpec,
        label = "PressScaleY"
    )

    val baseModifier = this.graphicsLayer {
        scaleX = scaleXAnim
        scaleY = scaleYAnim
    }

    if (onClick != null) {
        baseModifier.clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.foundation.LocalIndication.current,
            enabled = enabled,
            onClick = onClick
        )
    } else {
        baseModifier
    }
}

fun Modifier.staggeredMenuEntry(index: Int): Modifier = composed {
    val alphaAnim = remember { Animatable(0f) }
    val translationYAnim = remember { Animatable(26f) }
    val scaleAnim = remember { Animatable(0.93f) }

    LaunchedEffect(Unit) {
        delay((index.coerceIn(0, 12)) * 28L)
        launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = MotionSpecs.fluidEasing)
            )
        }
        launch {
            translationYAnim.animateTo(
                targetValue = 0f,
                animationSpec = MotionSpecs.popupSpringSpec
            )
        }
        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = MotionSpecs.popupSpringSpec
            )
        }
    }

    this.graphicsLayer {
        alpha = alphaAnim.value
        translationY = translationYAnim.value
        scaleX = scaleAnim.value
        scaleY = scaleAnim.value
    }
}

fun <S> AnimatedContentTransitionScope<S>.oneUiDrillDownTransition(): ContentTransform {
    return ((scaleIn(
        initialScale = 0.90f,
        animationSpec = MotionSpecs.drillScaleInSpec
    ) + slideInVertically(
        animationSpec = spring(
            dampingRatio = MotionSpecs.morphSpringSpec.dampingRatio,
            stiffness = MotionSpecs.morphSpringSpec.stiffness
        )
    ) { it / 20 } + fadeIn(tween(220, easing = MotionSpecs.fluidEasing))) togetherWith (scaleOut(
        targetScale = 0.94f,
        animationSpec = MotionSpecs.drillScaleOutSpec
    ) + fadeOut(tween(150, easing = MotionSpecs.fluidEasing)))).using(SizeTransform(clip = false))
}

fun <S> AnimatedContentTransitionScope<S>.oneUiLandscapePaneTransition(): ContentTransform {
    return ((fadeIn(tween(240, easing = MotionSpecs.fluidEasing)) +
        slideInVertically(
            animationSpec = spring(dampingRatio = 0.76f, stiffness = 300f)
        ) { it / 22 } +
        scaleIn(
            initialScale = 0.955f,
            animationSpec = MotionSpecs.morphSpringSpec
        )) togetherWith (fadeOut(tween(160, easing = MotionSpecs.fluidEasing)) +
        scaleOut(
            targetScale = 0.975f,
            animationSpec = MotionSpecs.drillScaleOutSpec
        ))).using(SizeTransform(clip = false))
}

fun <S> AnimatedContentTransitionScope<S>.oneUiLandscapeTabTransition(direction: Int): ContentTransform {
    val sign = if (direction >= 0) 1 else -1
    return ((fadeIn(tween(220, easing = MotionSpecs.fluidEasing)) +
        slideInVertically(
            animationSpec = spring(dampingRatio = 0.74f, stiffness = 310f)
        ) { height -> sign * (height / 18) } +
        scaleIn(
            initialScale = 0.96f,
            animationSpec = MotionSpecs.morphSpringSpec
        )) togetherWith (fadeOut(tween(150, easing = MotionSpecs.fluidEasing)) +
        slideOutVertically(
            animationSpec = tween(160, easing = MotionSpecs.fluidEasing)
        ) { height -> -sign * (height / 26) })).using(SizeTransform(clip = false))
}

fun Modifier.safeTopBarPadding(minTop: Dp = 10.dp): Modifier = composed {
    val layoutDirection = LocalLayoutDirection.current
    val combinedInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues()
    val topInset = combinedInsets.calculateTopPadding().coerceAtLeast(minTop)
    val startInset = combinedInsets.calculateLeftPadding(layoutDirection)
    val endInset = combinedInsets.calculateRightPadding(layoutDirection)
    this.padding(start = startInset, top = topInset, end = endInset)
}

fun Modifier.safeHorizontalSystemPadding(
    minStart: Dp = 0.dp,
    minEnd: Dp = 0.dp
): Modifier = composed {
    val layoutDirection = LocalLayoutDirection.current
    val combinedInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout).asPaddingValues()
    val startInset = maxOf(combinedInsets.calculateLeftPadding(layoutDirection), minStart)
    val endInset = maxOf(combinedInsets.calculateRightPadding(layoutDirection), minEnd)
    this.padding(start = startInset, end = endInset)
}

fun Modifier.horizontalFadingEdges(
    scrollState: ScrollState,
    edgeWidth: Dp = 28.dp
): Modifier = this
    .graphicsLayer {
        compositingStrategy = if (scrollState.canScrollBackward || scrollState.canScrollForward) {
            CompositingStrategy.Offscreen
        } else {
            CompositingStrategy.Auto
        }
    }
    .drawWithContent {
        drawContent()
        val widthPx = size.width
        val heightPx = size.height
        val edgeWidthPx = edgeWidth.toPx().coerceAtMost(widthPx / 2f)
        if (edgeWidthPx <= 0f) return@drawWithContent

        if (scrollState.canScrollBackward) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = FADE_TRANSPARENT_TO_BLACK,
                    startX = 0f,
                    endX = edgeWidthPx
                ),
                topLeft = Offset.Zero,
                size = Size(edgeWidthPx, heightPx),
                blendMode = BlendMode.DstIn
            )
        }

        if (scrollState.canScrollForward) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = FADE_BLACK_TO_TRANSPARENT,
                    startX = widthPx - edgeWidthPx,
                    endX = widthPx
                ),
                topLeft = Offset(widthPx - edgeWidthPx, 0f),
                size = Size(edgeWidthPx, heightPx),
                blendMode = BlendMode.DstIn
            )
        }
    }

private fun ContentDrawScope.drawVerticalFadingEdgeMasks(
    canScrollBackward: Boolean,
    canScrollForward: Boolean,
    topEdgeHeight: Dp,
    bottomEdgeHeight: Dp
) {
    if (!canScrollBackward && !canScrollForward) return
    val widthPx = size.width
    val heightPx = size.height
    if (widthPx <= 0f || heightPx <= 0f) return
    val topEdgePx = topEdgeHeight.toPx().coerceAtMost(heightPx * 0.45f)
    val bottomEdgePx = bottomEdgeHeight.toPx().coerceAtMost(heightPx * 0.45f)

    if (canScrollBackward && topEdgePx > 0f) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = FADE_TRANSPARENT_TO_BLACK,
                startY = 0f,
                endY = topEdgePx
            ),
            topLeft = Offset.Zero,
            size = Size(widthPx, topEdgePx),
            blendMode = BlendMode.DstIn
        )
    }

    if (canScrollForward && bottomEdgePx > 0f) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = FADE_BLACK_TO_TRANSPARENT,
                startY = heightPx - bottomEdgePx,
                endY = heightPx
            ),
            topLeft = Offset(0f, heightPx - bottomEdgePx),
            size = Size(widthPx, bottomEdgePx),
            blendMode = BlendMode.DstIn
        )
    }
}

fun Modifier.verticalFadingEdge(
    scrollState: ScrollState,
    topEdgeHeight: Dp = 20.dp,
    bottomEdgeHeight: Dp = 20.dp
): Modifier = this
    .graphicsLayer {
        compositingStrategy = if (scrollState.canScrollBackward || scrollState.canScrollForward) {
            CompositingStrategy.Offscreen
        } else {
            CompositingStrategy.Auto
        }
    }
    .drawWithContent {
        drawContent()
        drawVerticalFadingEdgeMasks(
            canScrollBackward = scrollState.canScrollBackward,
            canScrollForward = scrollState.canScrollForward,
            topEdgeHeight = topEdgeHeight,
            bottomEdgeHeight = bottomEdgeHeight
        )
    }

fun Modifier.verticalFadingEdge(
    lazyListState: LazyListState,
    topEdgeHeight: Dp = 20.dp,
    bottomEdgeHeight: Dp = 20.dp
): Modifier = this
    .graphicsLayer {
        compositingStrategy = if (lazyListState.canScrollBackward || lazyListState.canScrollForward) {
            CompositingStrategy.Offscreen
        } else {
            CompositingStrategy.Auto
        }
    }
    .drawWithContent {
        drawContent()
        drawVerticalFadingEdgeMasks(
            canScrollBackward = lazyListState.canScrollBackward,
            canScrollForward = lazyListState.canScrollForward,
            topEdgeHeight = topEdgeHeight,
            bottomEdgeHeight = bottomEdgeHeight
        )
    }

fun Modifier.verticalFadingEdge(
    lazyGridState: LazyGridState,
    topEdgeHeight: Dp = 20.dp,
    bottomEdgeHeight: Dp = 20.dp
): Modifier = this
    .graphicsLayer {
        compositingStrategy = if (lazyGridState.canScrollBackward || lazyGridState.canScrollForward) {
            CompositingStrategy.Offscreen
        } else {
            CompositingStrategy.Auto
        }
    }
    .drawWithContent {
        drawContent()
        drawVerticalFadingEdgeMasks(
            canScrollBackward = lazyGridState.canScrollBackward,
            canScrollForward = lazyGridState.canScrollForward,
            topEdgeHeight = topEdgeHeight,
            bottomEdgeHeight = bottomEdgeHeight
        )
    }
