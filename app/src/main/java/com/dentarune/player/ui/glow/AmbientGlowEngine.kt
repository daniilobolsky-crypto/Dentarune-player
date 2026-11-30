package com.dentarune.player.ui.glow

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.PowerManager
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.palette.graphics.Palette
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.GlowThemeMode
import com.dentarune.player.ui.theme.AppTheme
import com.dentarune.player.ui.theme.OneUIBlue
import com.dentarune.player.ui.theme.OneUICyan
import com.dentarune.player.ui.theme.OneUIPink
import com.dentarune.player.ui.theme.OneUIViolet
import java.io.File
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Shape

@Immutable
data class ExtractedGlowColors(
    val primary: Color = OneUIViolet,
    val secondary: Color = OneUIBlue,
    val accent: Color = OneUIPink,
    val rawCoverColor: Color = primary,
    val targetRawCoverColor: Color = rawCoverColor,
    val targetPrimary: Color = primary,
    val targetSecondary: Color = secondary,
    val targetAccent: Color = accent
)

object AmbientGlowExtractor {
    private const val PALETTE_BITMAP_MAX_DIM = 64
    private const val PERSISTENT_CACHE_PREFS = "ambient_glow_palette_cache_v2"
    private const val PERSISTENT_CACHE_MAX_ENTRIES = 5000
    private val diskCacheLock = Any()

    private val glowColorCache = object : LruCache<String, ExtractedGlowColors>(512) {}

    fun buildCustomGlowColors(
        baseArgb: Int,
        brightness: Float,
        explicitHue: Float? = null,
        explicitSaturation: Float? = null,
        explicitValue: Float? = null
    ): ExtractedGlowColors {
        val clampedBrightness = brightness.coerceIn(0.2f, 1.0f)

        val h: Float
        val s: Float
        val v: Float
        if (explicitHue != null && explicitSaturation != null && explicitValue != null) {
            h = explicitHue.coerceIn(0f, 360f)
            s = explicitSaturation.coerceIn(0f, 1f)
            v = explicitValue.coerceIn(0.2f, 1.0f)
        } else {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(baseArgb, hsv)
            h = explicitHue?.coerceIn(0f, 360f) ?: hsv[0].coerceIn(0f, 360f)
            s = explicitSaturation?.coerceIn(0f, 1f) ?: hsv[1].coerceIn(0f, 1f)
            v = explicitValue?.coerceIn(0.2f, 1.0f) ?: hsv[2].coerceIn(0.2f, 1.0f)
        }

        val effectiveV = (v.coerceIn(0.2f, 1.0f) * clampedBrightness).coerceIn(0.12f, 1.0f)
        val hForAndroid = if (h >= 360f) 0f else h
        val primaryArgb = android.graphics.Color.HSVToColor(floatArrayOf(hForAndroid, s, effectiveV))

        val isLowSaturation = s < 0.08f
        val secondaryHsv = if (isLowSaturation) {
            floatArrayOf(
                hForAndroid,
                (s * 0.8f).coerceIn(0f, 1f),
                (effectiveV * 0.90f).coerceIn(0.12f, 1f)
            )
        } else {
            floatArrayOf(
                (h + 32f) % 360f,
                (s * 0.92f).coerceIn(0.15f, 1f),
                (effectiveV * 0.92f).coerceIn(0.15f, 1f)
            )
        }

        val accentHsv = if (isLowSaturation) {
            floatArrayOf(
                hForAndroid,
                (s * 0.6f).coerceIn(0f, 1f),
                (effectiveV * 1.05f).coerceIn(0.15f, 1f)
            )
        } else {
            floatArrayOf(
                (h + 328f) % 360f,
                (s * 0.95f).coerceIn(0.18f, 1f),
                (effectiveV * 1.05f).coerceIn(0.18f, 1f)
            )
        }

        return ExtractedGlowColors(
            primary = Color(primaryArgb),
            secondary = Color(android.graphics.Color.HSVToColor(secondaryHsv)),
            accent = Color(android.graphics.Color.HSVToColor(accentHsv))
        )
    }

    suspend fun extractFromTrack(
        context: Context,
        track: AudioTrack?,
        themeMode: GlowThemeMode = GlowThemeMode.DYNAMIC_COVER,
        customColorArgb: Int = 0xFF9D4EDD.toInt(),
        customBrightness: Float = 1.0f
    ): ExtractedGlowColors = withContext(Dispatchers.IO) {
        if (track == null) {
            return@withContext if (themeMode == GlowThemeMode.CUSTOM_COLOR) {
                buildCustomGlowColors(customColorArgb, customBrightness)
            } else {
                ExtractedGlowColors()
            }
        }

        val cacheKey = buildString {
            append(track.albumId)
            append('|')
            append(track.albumArtUri ?: "")
            append('|')
            append(track.filePath)
        }
        val coverExtracted = synchronized(glowColorCache) {
            glowColorCache.get(cacheKey)
        } ?: readFromPersistentCache(context, cacheKey)?.also { diskCached ->
            synchronized(glowColorCache) {
                glowColorCache.put(cacheKey, diskCached)
            }
        } ?: run {
            val bitmap = loadTrackBitmapDownsampled(context, track)
            val result = if (bitmap != null) {
                var scaled: Bitmap? = null
                try {
                    val target = if (bitmap.width > PALETTE_BITMAP_MAX_DIM || bitmap.height > PALETTE_BITMAP_MAX_DIM) {
                        Bitmap.createScaledBitmap(bitmap, PALETTE_BITMAP_MAX_DIM, PALETTE_BITMAP_MAX_DIM, true).also {
                            scaled = it
                        }
                    } else {
                        bitmap
                    }
                    val palette = Palette.from(target).maximumColorCount(16).generate()
                    val vibrant = palette.getVibrantColor(OneUIViolet.toArgb())
                    val lightVibrant = palette.getLightVibrantColor(OneUICyan.toArgb())
                    val darkVibrant = palette.getDarkVibrantColor(OneUIBlue.toArgb())
                    val dominant = palette.getDominantColor(vibrant)

                    ExtractedGlowColors(
                        primary = Color(boostSaturationAndLightness(vibrant)),
                        secondary = Color(boostSaturationAndLightness(darkVibrant)),
                        accent = Color(boostSaturationAndLightness(if (lightVibrant != OneUICyan.toArgb()) lightVibrant else dominant)),
                        rawCoverColor = Color(dominant)
                    )
                } catch (_: Exception) {
                    deterministicColorsForTrack(track)
                } finally {
                    if (scaled != null && scaled !== bitmap && !scaled!!.isRecycled) {
                        scaled!!.recycle()
                    }
                    if (!bitmap.isRecycled) {
                        bitmap.recycle()
                    }
                }
            } else {
                deterministicColorsForTrack(track)
            }

            synchronized(glowColorCache) {
                glowColorCache.put(cacheKey, result)
            }
            writeToPersistentCache(context, cacheKey, result)
            result
        }

        if (themeMode == GlowThemeMode.CUSTOM_COLOR) {
            val customColors = buildCustomGlowColors(customColorArgb, customBrightness)
            val extractedRawCoverColor = coverExtracted.rawCoverColor
            return@withContext ExtractedGlowColors(
                primary = androidx.compose.ui.graphics.lerp(customColors.primary, extractedRawCoverColor, 0.22f),
                secondary = androidx.compose.ui.graphics.lerp(customColors.secondary, extractedRawCoverColor, 0.22f),
                accent = androidx.compose.ui.graphics.lerp(customColors.accent, extractedRawCoverColor, 0.22f),
                rawCoverColor = extractedRawCoverColor
            )
        }

        coverExtracted
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun decodeDownsampledBytes(bytes: ByteArray): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        val sampleSize = calculateInSampleSize(
            boundsOpts.outWidth,
            boundsOpts.outHeight,
            PALETTE_BITMAP_MAX_DIM,
            PALETTE_BITMAP_MAX_DIM
        )
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    private fun loadTrackBitmapDownsampled(context: Context, track: AudioTrack): Bitmap? {

        val artUriString = track.albumArtUri
        if (!artUriString.isNullOrBlank()) {
            val bitmap = try {
                val uri = Uri.parse(artUriString)
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }
                if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                    val sampleSize = calculateInSampleSize(
                        boundsOpts.outWidth,
                        boundsOpts.outHeight,
                        PALETTE_BITMAP_MAX_DIM,
                        PALETTE_BITMAP_MAX_DIM
                    )
                    val decodeOpts = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, decodeOpts)
                    }
                } else null
            } catch (_: Exception) {
                null
            }
            if (bitmap != null) return bitmap
        }

        if (track.filePath.isNotEmpty()) {
            val file = File(track.filePath)
            if (file.exists() && file.length() > 0) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(track.filePath)
                    val embedded = retriever.embeddedPicture
                    if (embedded != null) {
                        return decodeDownsampledBytes(embedded)
                    }
                } catch (_: Exception) {
                } finally {
                    try {
                        retriever.release()
                    } catch (_: Exception) {
                    }
                }
            }
        }

        return null
    }

    private fun boostSaturationAndLightness(colorInt: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(colorInt, hsl)
        hsl[1] = max(hsl[1], 0.72f)
        hsl[2] = hsl[2].coerceIn(0.45f, 0.68f)
        return ColorUtils.HSLToColor(hsl)
    }

    fun deterministicColorsForTrack(track: AudioTrack): ExtractedGlowColors {
        val palettes = listOf(
            ExtractedGlowColors(Color(0xFF9D4EDD), Color(0xFF3B82F6), Color(0xFFF43F5E)),
            ExtractedGlowColors(Color(0xFF06B6D4), Color(0xFF6366F1), Color(0xFFEC4899)),
            ExtractedGlowColors(Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFF8B5CF6)),
            ExtractedGlowColors(Color(0xFF10B981), Color(0xFF0EA5E9), Color(0xFFA855F7)),
            ExtractedGlowColors(Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFF06B6D4))
        )
        val idx = ((track.title.hashCode() xor track.artist.hashCode()) and Int.MAX_VALUE) % palettes.size
        return palettes[idx]
    }

    private fun readFromPersistentCache(context: Context, key: String): ExtractedGlowColors? {
        val encoded = try {
            synchronized(diskCacheLock) {
                context.applicationContext
                    .getSharedPreferences(PERSISTENT_CACHE_PREFS, Context.MODE_PRIVATE)
                    .getString(key, null)
            }
        } catch (_: Exception) {
            null
        } ?: return null

        val parts = encoded.split(',')
        if (parts.size != 4) return null
        val p = parts[0].toIntOrNull() ?: return null
        val s = parts[1].toIntOrNull() ?: return null
        val a = parts[2].toIntOrNull() ?: return null
        val r = parts[3].toIntOrNull() ?: return null
        return ExtractedGlowColors(
            primary = Color(p),
            secondary = Color(s),
            accent = Color(a),
            rawCoverColor = Color(r)
        )
    }

    private fun writeToPersistentCache(context: Context, key: String, colors: ExtractedGlowColors) {
        try {
            val encoded = buildString(48) {
                append(colors.primary.toArgb())
                append(',')
                append(colors.secondary.toArgb())
                append(',')
                append(colors.accent.toArgb())
                append(',')
                append(colors.rawCoverColor.toArgb())
            }
            synchronized(diskCacheLock) {
                val prefs = context.applicationContext
                    .getSharedPreferences(PERSISTENT_CACHE_PREFS, Context.MODE_PRIVATE)
                val editor = prefs.edit()
                val allEntries = prefs.all
                if (!allEntries.containsKey(key) && allEntries.size >= PERSISTENT_CACHE_MAX_ENTRIES) {
                    val toRemoveCount = (allEntries.size - PERSISTENT_CACHE_MAX_ENTRIES) + 256
                    var removed = 0
                    for (existingKey in allEntries.keys) {
                        if (removed >= toRemoveCount) break
                        editor.remove(existingKey)
                        removed++
                    }
                }
                editor.putString(key, encoded)
                editor.apply()
            }
        } catch (_: Exception) {
        }
    }
}

@Composable
fun rememberSmoothGlowColors(target: ExtractedGlowColors): ExtractedGlowColors {
    val reducedAnimations = AppTheme.reducedAnimations
    if (reducedAnimations) {
        return remember(target) {
            target.copy(
                targetRawCoverColor = target.rawCoverColor,
                targetPrimary = target.primary,
                targetSecondary = target.secondary,
                targetAccent = target.accent
            )
        }
    }
    val primary by animateColorAsState(
        targetValue = target.primary,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "GlowPrimary"
    )
    val secondary by animateColorAsState(
        targetValue = target.secondary,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "GlowSecondary"
    )
    val accent by animateColorAsState(
        targetValue = target.accent,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "GlowAccent"
    )
    val rawCoverColor by animateColorAsState(
        targetValue = target.rawCoverColor,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "GlowRawCover"
    )
    return remember(
        primary, secondary, accent, rawCoverColor,
        target.rawCoverColor, target.primary, target.secondary, target.accent
    ) {
        ExtractedGlowColors(
            primary = primary,
            secondary = secondary,
            accent = accent,
            rawCoverColor = rawCoverColor,
            targetRawCoverColor = target.rawCoverColor,
            targetPrimary = target.primary,
            targetSecondary = target.secondary,
            targetAccent = target.accent
        )
    }
}

@Composable
fun rememberAmbientGlow(
    track: AudioTrack?,
    glowThemeMode: GlowThemeMode = GlowThemeMode.DYNAMIC_COVER,
    customColorArgb: Int = 0xFF9D4EDD.toInt(),
    customBrightness: Float = 1.0f
): ExtractedGlowColors {
    val context = LocalContext.current
    var targetColors by remember {
        mutableStateOf(
            if (glowThemeMode == GlowThemeMode.CUSTOM_COLOR) {
                val customColors = AmbientGlowExtractor.buildCustomGlowColors(customColorArgb, customBrightness)
                if (track != null) {
                    val fallbackCover = AmbientGlowExtractor.deterministicColorsForTrack(track).rawCoverColor
                    ExtractedGlowColors(
                        primary = androidx.compose.ui.graphics.lerp(customColors.primary, fallbackCover, 0.22f),
                        secondary = androidx.compose.ui.graphics.lerp(customColors.secondary, fallbackCover, 0.22f),
                        accent = androidx.compose.ui.graphics.lerp(customColors.accent, fallbackCover, 0.22f),
                        rawCoverColor = fallbackCover
                    )
                } else {
                    customColors
                }
            } else if (track != null) {
                AmbientGlowExtractor.deterministicColorsForTrack(track)
            } else {
                ExtractedGlowColors()
            }
        )
    }

    LaunchedEffect(track?.id, track?.albumArtUri, glowThemeMode, customColorArgb, customBrightness) {
        targetColors = AmbientGlowExtractor.extractFromTrack(
            context = context,
            track = track,
            themeMode = glowThemeMode,
            customColorArgb = customColorArgb,
            customBrightness = customBrightness
        )
    }

    return rememberSmoothGlowColors(targetColors)
}

@Composable
fun AmbientGlowHalo(
    glowColors: ExtractedGlowColors = ExtractedGlowColors(),
    colors: ExtractedGlowColors = glowColors,
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier,
    intensity: Float = 0.52f,
    spreadFactor: Float = 1.0f,
    visibilityAlpha: Float = 1f,
    visibilityAlphaProvider: (() -> Float)? = null,
    scaleMultiplierProvider: () -> Float = { 1f }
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

    val useSimplifiedGlow = reducedAnimations || isPowerSaveMode
    val shouldAnimatePulse = isPlaying && isResumed && !useSimplifiedGlow

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val appearAlphaState = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (useSimplifiedGlow) 180 else 450,
            easing = FastOutSlowInEasing
        ),
        label = "GlowAppearAlpha"
    )

    val pulseScaleState: State<Float>?
    val pulseAlphaState: State<Float>?
    if (shouldAnimatePulse) {
        val transition = rememberInfiniteTransition(label = "GlowPulse")
        pulseScaleState = transition.animateFloat(
            initialValue = 0.97f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "PulseScale"
        )
        pulseAlphaState = transition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "PulseAlpha"
        )
    } else {
        pulseScaleState = null
        pulseAlphaState = null
    }
    val staticPulseAlpha = if (isPlaying) 0.94f else 0.72f

    val basePrimaryAlpha = (intensity * 1.0f).coerceIn(0f, 0.92f)
    val baseSecondaryAlpha = (intensity * 0.84f).coerceIn(0f, 0.86f)

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {

                alpha = 1f
                val pulseScale = pulseScaleState?.value ?: 1.0f
                val externalScale = scaleMultiplierProvider().coerceIn(0.5f, 1.5f)
                scaleX = pulseScale * externalScale
                scaleY = pulseScale * externalScale
            }
            .drawWithCache {
                val maxSafeRadius = (size.minDimension * 0.48f).coerceAtLeast(1f)
                val baseRadius = (maxSafeRadius * spreadFactor.coerceIn(0.6f, 1.0f)).coerceAtLeast(1f)
                val centerPrimary = Offset(size.width * 0.50f, size.height * 0.50f)
                val primaryBrush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to colors.primary.copy(alpha = basePrimaryAlpha),
                        0.52f to colors.primary.copy(alpha = basePrimaryAlpha * 0.85f),
                        0.74f to colors.primary.copy(alpha = basePrimaryAlpha * 0.42f),
                        0.90f to colors.primary.copy(alpha = basePrimaryAlpha * 0.14f),
                        1.0f to Color.Transparent
                    ),
                    center = centerPrimary,
                    radius = baseRadius
                )

                val secondaryRadius = (baseRadius * 0.86f).coerceAtLeast(1f)
                val centerSecondary = Offset(size.width * 0.52f, size.height * 0.52f)
                val secondaryBrush = if (!useSimplifiedGlow) {
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to colors.secondary.copy(alpha = baseSecondaryAlpha),
                            0.55f to colors.accent.copy(alpha = baseSecondaryAlpha * 0.72f),
                            0.78f to colors.accent.copy(alpha = baseSecondaryAlpha * 0.32f),
                            1.0f to Color.Transparent
                        ),
                        center = centerSecondary,
                        radius = secondaryRadius
                    )
                } else {
                    null
                }

                onDrawBehind {
                    val pulseAlphaFactor = pulseAlphaState?.value ?: staticPulseAlpha
                    val appearAlpha = appearAlphaState.value
                    val resolvedVisibilityAlpha = (visibilityAlphaProvider?.invoke() ?: visibilityAlpha).coerceIn(0f, 1f)
                    val effectiveAlpha = (pulseAlphaFactor * appearAlpha * resolvedVisibilityAlpha).coerceIn(0f, 1f)
                    if (effectiveAlpha > 0.005f) {
                        drawCircle(
                            brush = primaryBrush,
                            radius = baseRadius,
                            center = centerPrimary,
                            alpha = effectiveAlpha
                        )
                        if (secondaryBrush != null) {
                            drawCircle(
                                brush = secondaryBrush,
                                radius = secondaryRadius,
                                center = centerSecondary,
                                alpha = effectiveAlpha
                            )
                        }
                    }
                }
            }
    )
}

@Composable
fun Modifier.ambientFrostedBorder(
    glowColor: Color,
    cornerRadius: Dp = 28.dp,
    shape: Shape = RoundedCornerShape(cornerRadius),
    subtleCornerColor: Color = Color.White.copy(alpha = 0.12f),
    borderWidth: Dp = 1.dp
): Modifier {
    val brush = remember(glowColor, subtleCornerColor) {
        Brush.linearGradient(
            colors = listOf(
                glowColor.copy(alpha = 0.42f),
                subtleCornerColor,
                glowColor.copy(alpha = 0.22f)
            )
        )
    }
    return this.border(width = borderWidth, brush = brush, shape = shape)
}
