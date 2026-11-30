package com.dentarune.player.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.dentarune.player.data.model.AppThemeMode
import kotlin.math.roundToInt

val PureAmoledBlack = Color(0xFF000000)
val DarkCardBackground = Color(0xFF0C0E14)
val DarkCardElevated = Color(0xFF141720)
val DarkCardHighlight = Color(0xFF1C202C)
val DarkBorder = Color(0xFF232736)
val DarkDivider = Color(0xFF181B24)
val DarkTextPrimary = Color(0xFFFFFFFF)
val DarkTextSecondary = Color(0xFF9CA3AF)
val DarkTextTertiary = Color(0xFF6B7280)

val PureLightWhite = Color(0xFFFFFFFF)
val LightCardBackground = Color(0xFFF3F4F8)
val LightCardElevated = Color(0xFFE9EBF2)
val LightCardHighlight = Color(0xFFDDE0EA)
val LightBorder = Color(0xFFD5D8E3)
val LightDivider = Color(0xFFE6E8EF)
val LightTextPrimary = Color(0xFF0B0C10)
val LightTextSecondary = Color(0xFF4B5563)
val LightTextTertiary = Color(0xFF7A8190)

val OneUIBlue = Color(0xFF2D68FF)
val OneUIViolet = Color(0xFF8B5CF6)
val OneUIPink = Color(0xFFEC4899)
val OneUICyan = Color(0xFF06B6D4)

@Immutable
data class AppPalette(
    val background: Color,
    val card: Color,
    val cardElevated: Color,
    val cardHighlight: Color,
    val border: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val onAccent: Color,
    val scrim: Color,
    val isLight: Boolean,
    val pillBackground: Color = if (isLight) Color(0xFFF5F6FA).copy(alpha = 0.96f) else Color(0xFF18181E).copy(alpha = 0.94f),
    val pillBorder: Color = if (isLight) Color(0xFFD5D8E3) else Color.White.copy(alpha = 0.08f),
    val subtleFill: Color = if (isLight) Color(0xFF0B0C10).copy(alpha = 0.06f) else Color.White.copy(alpha = 0.07f),
    val mediumFill: Color = if (isLight) Color(0xFF0B0C10).copy(alpha = 0.10f) else Color.White.copy(alpha = 0.12f),
    val strongFill: Color = if (isLight) Color(0xFF0B0C10).copy(alpha = 0.16f) else Color.White.copy(alpha = 0.18f),
    val subtleBorder: Color = if (isLight) Color(0xFF0B0C10).copy(alpha = 0.12f) else Color.White.copy(alpha = 0.10f),
    val accentBlue: Color = if (isLight) ensureContrastRatio(OneUIBlue, background, 4.5f) else OneUIBlue,
    val accentViolet: Color = if (isLight) ensureContrastRatio(OneUIViolet, background, 4.5f) else OneUIViolet,
    val accentPink: Color = if (isLight) ensureContrastRatio(OneUIPink, background, 4.5f) else OneUIPink,
    val accentCyan: Color = if (isLight) ensureContrastRatio(OneUICyan, background, 4.5f) else OneUICyan
) {

    fun readableAccent(rawAccent: Color, forText: Boolean = false): Color {
        val minRatio = if (forText) 4.5f else 3.0f
        return ensureContrastRatio(rawAccent, background, minRatio)
    }
}

val DarkAppPalette = AppPalette(
    background = PureAmoledBlack,
    card = DarkCardBackground,
    cardElevated = DarkCardElevated,
    cardHighlight = DarkCardHighlight,
    border = DarkBorder,
    divider = DarkDivider,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    textTertiary = DarkTextTertiary,
    onAccent = Color(0xFFFFFFFF),
    scrim = Color(0xB3000000),
    isLight = false
)

val LightAppPalette = AppPalette(
    background = PureLightWhite,
    card = LightCardBackground,
    cardElevated = LightCardElevated,
    cardHighlight = LightCardHighlight,
    border = LightBorder,
    divider = LightDivider,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textTertiary = LightTextTertiary,
    onAccent = Color(0xFFFFFFFF),
    scrim = Color(0x660B0C10),
    isLight = true
)

val LocalAppPalette = compositionLocalOf { DarkAppPalette }
val LocalAppThemeMode = compositionLocalOf { AppThemeMode.DARK_CONTRAST }
val LocalReducedAnimations = compositionLocalOf { false }

object AppTheme {
    val colors: AppPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalAppPalette.current

    val mode: AppThemeMode
        @Composable
        @ReadOnlyComposable
        get() = LocalAppThemeMode.current

    val reducedAnimations: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReducedAnimations.current
}

val AmoledBlack: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppPalette.current.background

val AmoledCardBackground: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppPalette.current.card

val AmoledCardElevated: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppPalette.current.cardElevated

val AmoledCardHighlight: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppPalette.current.cardHighlight

val AmoledBorder: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppPalette.current.border

val AmoledTextPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppPalette.current.textPrimary

val AmoledTextSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppPalette.current.textSecondary

val AmoledTextTertiary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppPalette.current.textTertiary

fun paletteForThemeMode(mode: AppThemeMode): AppPalette =
    if (mode.isLight) LightAppPalette else DarkAppPalette

fun calculateWcagContrast(foreground: Color, background: Color): Double {
    val fgArgb = if (foreground.alpha < 1f) {
        ColorUtils.compositeColors(foreground.toArgb(), background.toArgb())
    } else {
        foreground.toArgb()
    }
    val bgArgb = background.toArgb()
    return ColorUtils.calculateContrast(fgArgb, bgArgb)
}

fun ensureContrastRatio(
    foreground: Color,
    background: Color,
    minRatio: Float = 4.5f
): Color {
    val bgArgb = background.toArgb()
    val fgArgb = foreground.toArgb()
    if (ColorUtils.calculateContrast(fgArgb, bgArgb) >= minRatio) {
        return foreground
    }
    val bgLum = ColorUtils.calculateLuminance(bgArgb)
    val darken = bgLum > 0.45
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(fgArgb, hsl)
    var low = if (darken) 0.0f else hsl[2]
    var high = if (darken) hsl[2] else 1.0f
    var bestRgb = fgArgb
    repeat(14) {
        val mid = (low + high) * 0.5f
        hsl[2] = mid
        val candidateRgb = ColorUtils.HSLToColor(hsl)
        val ratio = ColorUtils.calculateContrast(candidateRgb, bgArgb)
        if (ratio >= minRatio) {
            bestRgb = candidateRgb
            if (darken) {
                low = mid
            } else {
                high = mid
            }
        } else {
            if (darken) {
                high = mid
            } else {
                low = mid
            }
        }
    }
    return Color(bestRgb)
}

@Immutable
data class CoverPlayerGradient(
    val topColor: Color,
    val bottomColor: Color,
    val midColor: Color = lerp(topColor, bottomColor, 0.5f),
    val blobPrimary: Color = topColor,
    val blobSecondary: Color = bottomColor
)

fun colorFromOklabAndHsl(hue: Float, saturation: Float, targetOkL: Float): Color {
    val seedArgb = ColorUtils.HSLToColor(floatArrayOf(hue.coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), 0.5f))
    val oklab = srgbToOklab(seedArgb)
    val curL = targetOkL.coerceIn(0.01f, 0.99f)
    val chromaScale = if (oklab[0] > 0.001f) (curL / oklab[0]).coerceIn(0.1f, 2.0f) else 1f
    val baseA = oklab[1] * chromaScale
    val baseB = oklab[2] * chromaScale
    val argb = oklabToSrgb(curL, baseA, baseB)
    return Color(argb)
}

fun srgbToOklab(argb: Int): FloatArray {
    fun srgbChannelToLinear(c: Int): Double {
        val v = (c and 0xFF) / 255.0
        return if (v <= 0.04045) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
    }
    val r = srgbChannelToLinear(argb shr 16)
    val g = srgbChannelToLinear(argb shr 8)
    val b = srgbChannelToLinear(argb)

    val l = 0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b
    val m = 0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b
    val s = 0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b

    val lCbrt = Math.cbrt(l)
    val mCbrt = Math.cbrt(m)
    val sCbrt = Math.cbrt(s)

    val okL = (0.2104542553 * lCbrt + 0.7936177850 * mCbrt - 0.0040720468 * sCbrt).toFloat()
    val okA = (1.9779984951 * lCbrt - 2.4285922050 * mCbrt + 0.4505937099 * sCbrt).toFloat()
    val okB = (0.0259040371 * lCbrt + 0.7827717662 * mCbrt - 0.8086757660 * sCbrt).toFloat()
    return floatArrayOf(okL, okA, okB)
}

fun oklabToSrgb(okL: Float, okA: Float, okB: Float): Int {
    val lCbrt = okL + 0.3963377774 * okA + 0.2158037573 * okB
    val mCbrt = okL - 0.1055613458 * okA - 0.0638541728 * okB
    val sCbrt = okL - 0.0894841775 * okA - 1.2914855480 * okB

    val l = lCbrt * lCbrt * lCbrt
    val m = mCbrt * mCbrt * mCbrt
    val s = sCbrt * sCbrt * sCbrt

    val rLin = +4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s
    val gLin = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s
    val bLin = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s

    fun linearToSrgbByte(c: Double): Int {
        val clamped = c.coerceIn(0.0, 1.0)
        val encoded = if (clamped <= 0.0031308) {
            12.92 * clamped
        } else {
            1.055 * Math.pow(clamped, 1.0 / 2.4) - 0.055
        }
        return (encoded * 255.0 + 0.5).toInt().coerceIn(0, 255)
    }

    val r = linearToSrgbByte(rLin)
    val g = linearToSrgbByte(gLin)
    val b = linearToSrgbByte(bLin)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

private val coverThemeGradientCache = android.util.LruCache<String, CoverPlayerGradient>(256)
private val coverPlayerPaletteCache = android.util.LruCache<String, AppPalette>(256)

fun computeCoverThemeGradient(
    rawCoverColor: Color,
    isLightTheme: Boolean,
    darkBrightnessMultiplier: Float = 1.0f,
    glowColors: com.dentarune.player.ui.glow.ExtractedGlowColors? = null
): CoverPlayerGradient {
    val mult = darkBrightnessMultiplier.coerceIn(0.5f, 1.5f)
    val cacheKey = buildString(64) {
        append(rawCoverColor.toArgb())
        append('|')
        append(isLightTheme)
        append('|')
        append(mult.toBits())
        append('|')
        if (glowColors != null) {
            append(glowColors.primary.toArgb())
            append('|')
            append(glowColors.secondary.toArgb())
            append('|')
            append(glowColors.accent.toArgb())
        } else {
            append("null")
        }
    }
    synchronized(coverThemeGradientCache) {
        coverThemeGradientCache.get(cacheKey)?.let { return it }
    }

    val primaryColor = glowColors?.primary ?: rawCoverColor
    val secondaryColor = glowColors?.secondary ?: rawCoverColor
    val accentColor = glowColors?.accent ?: primaryColor

    val hslRaw = FloatArray(3).apply { ColorUtils.colorToHSL(rawCoverColor.toArgb(), this) }
    val hslPrimary = FloatArray(3).apply { ColorUtils.colorToHSL(primaryColor.toArgb(), this) }
    val hslSecondary = FloatArray(3).apply { ColorUtils.colorToHSL(secondaryColor.toArgb(), this) }
    val hslAccent = FloatArray(3).apply { ColorUtils.colorToHSL(accentColor.toArgb(), this) }

    val result = if (!isLightTheme) {

        val targetOkLA = if (mult <= 1.0f) {
            0.25f + (0.43f - 0.25f) * ((mult - 0.5f) / 0.5f)
        } else {
            0.43f + (0.52f - 0.43f) * ((mult - 1.0f) / 0.5f)
        }
        val targetOkLB = if (mult <= 1.0f) {
            0.16f + (0.28f - 0.16f) * ((mult - 0.5f) / 0.5f)
        } else {
            0.28f + (0.35f - 0.28f) * ((mult - 1.0f) / 0.5f)
        }
        val targetOkLC = if (mult <= 1.0f) {
            0.10f + (0.16f - 0.10f) * ((mult - 0.5f) / 0.5f)
        } else {
            0.16f + (0.22f - 0.16f) * ((mult - 1.0f) / 0.5f)
        }

        val rawSat = hslRaw[1]
        val isGray = rawSat < 0.15f
        val hueA = if (!isGray) hslRaw[0] else if (hslPrimary[1] >= 0.15f) hslPrimary[0] else if (hslAccent[1] >= 0.15f) hslAccent[0] else 270f
        val satA = if (isGray) 0.38f else rawSat.coerceIn(0.55f, 0.80f)

        var hueC = if (hslSecondary[1] >= 0.15f) hslSecondary[0] else (hueA + 35f) % 360f
        val diff = kotlin.math.abs(hueA - hueC).let { if (it > 180f) 360f - it else it }
        if (diff < 25f) {
            hueC = (hueA + 35f) % 360f
        }
        val satC = (satA * 0.80f).coerceIn(0.45f, 0.60f)

        val topColor = colorFromOklabAndHsl(hueA, satA, targetOkLA)
        val midColor = colorFromOklabAndHsl(hueA, (satA * 0.90f).coerceIn(0.40f, 0.75f), targetOkLB)
        val baseBottomColor = colorFromOklabAndHsl(hueC, satC, targetOkLC)
        val bottomColor = if (glowColors != null) {
            androidx.compose.ui.graphics.lerp(baseBottomColor, primaryColor, 0.28f)
        } else {
            baseBottomColor
        }

        val blobPrimary = colorFromOklabAndHsl(hueA, satA.coerceAtLeast(0.60f), (targetOkLA * 1.08f).coerceAtMost(0.55f))
        val baseBlobSecondary = colorFromOklabAndHsl(hueC, satC.coerceAtLeast(0.50f), (targetOkLC * 1.25f).coerceAtMost(0.40f))
        val blobSecondary = if (glowColors != null) {
            androidx.compose.ui.graphics.lerp(baseBlobSecondary, primaryColor, 0.28f)
        } else {
            baseBlobSecondary
        }

        CoverPlayerGradient(
            topColor = topColor,
            midColor = midColor,
            bottomColor = bottomColor,
            blobPrimary = blobPrimary,
            blobSecondary = blobSecondary
        )
    } else {

        val isGray = hslRaw[1] < 0.15f
        val hueA = if (!isGray) hslRaw[0] else if (hslAccent[1] >= 0.15f) hslAccent[0] else 270f
        val satA = if (isGray) 0.45f else (hslRaw[1] * mult).coerceIn(0.45f, 0.85f)
        val lightA = 0.78f
        val topColor = Color(ColorUtils.HSLToColor(floatArrayOf(hueA, satA, lightA)))

        val satB = (0.50f * mult).coerceIn(0.30f, 0.65f)
        val lightB = 0.86f
        val midColor = Color(ColorUtils.HSLToColor(floatArrayOf(hueA, satB, lightB)))

        var hueC = if (hslPrimary[1] >= 0.15f) hslPrimary[0] else (hueA + 30f) % 360f
        val diff = kotlin.math.abs(hueA - hueC).let { if (it > 180f) 360f - it else it }
        if (diff < 20f) hueC = (hueA + 30f) % 360f
        val satC = (0.45f * mult).coerceIn(0.25f, 0.60f)
        val lightC = 0.91f
        val baseBottomColor = Color(ColorUtils.HSLToColor(floatArrayOf(hueC, satC, lightC)))
        val bottomColor = if (glowColors != null) {
            androidx.compose.ui.graphics.lerp(baseBottomColor, primaryColor, 0.28f)
        } else {
            baseBottomColor
        }

        val blobPrimary = Color(ColorUtils.HSLToColor(floatArrayOf(hueA, satA, 0.82f)))
        val baseBlobSecondary = Color(ColorUtils.HSLToColor(floatArrayOf(hueC, satC, 0.88f)))
        val blobSecondary = if (glowColors != null) {
            androidx.compose.ui.graphics.lerp(baseBlobSecondary, primaryColor, 0.28f)
        } else {
            baseBlobSecondary
        }

        CoverPlayerGradient(
            topColor = topColor,
            midColor = midColor,
            bottomColor = bottomColor,
            blobPrimary = blobPrimary,
            blobSecondary = blobSecondary
        )
    }

    synchronized(coverThemeGradientCache) {
        coverThemeGradientCache.put(cacheKey, result)
    }
    return result
}

fun buildCoverPlayerPalette(
    topColor: Color,
    bottomColor: Color,
    midColor: Color = lerp(topColor, bottomColor, 0.5f),
    blobPrimary: Color = topColor,
    blobSecondary: Color = bottomColor
): AppPalette {
    val cacheKey = buildString(64) {
        append(topColor.toArgb())
        append('|')
        append(bottomColor.toArgb())
        append('|')
        append(midColor.toArgb())
        append('|')
        append(blobPrimary.toArgb())
        append('|')
        append(blobSecondary.toArgb())
    }
    synchronized(coverPlayerPaletteCache) {
        coverPlayerPaletteCache.get(cacheKey)?.let { return it }
    }

    val checkStops = listOf(topColor, midColor, bottomColor, blobPrimary, blobSecondary)
    val maxLum = checkStops.maxOf { ColorUtils.calculateLuminance(it.toArgb()) }
    val minLum = checkStops.minOf { ColorUtils.calculateLuminance(it.toArgb()) }
    val avgLum = (maxLum + minLum) / 2.0
    val useDarkText = avgLum > 0.38

    var primary = if (useDarkText) LightTextPrimary else DarkTextPrimary
    var secondary = if (useDarkText) lerp(LightTextPrimary, midColor, 0.28f) else lerp(DarkTextPrimary, midColor, 0.28f)
    var tertiary = if (useDarkText) lerp(LightTextPrimary, midColor, 0.45f) else lerp(DarkTextPrimary, midColor, 0.45f)

    for (stop in checkStops) {
        primary = ensureContrastRatio(primary, stop, 4.5f)
        secondary = ensureContrastRatio(secondary, stop, 4.5f)
        tertiary = ensureContrastRatio(tertiary, stop, 3.0f)
    }

    val card = if (useDarkText) {
        lerp(midColor, PureLightWhite, 0.45f)
    } else {
        lerp(midColor, PureAmoledBlack, 0.28f)
    }
    val cardElevated = if (useDarkText) {
        lerp(midColor, PureLightWhite, 0.62f)
    } else {
        lerp(midColor, PureTextWhiteForLerp, 0.08f)
    }
    val cardHighlight = if (useDarkText) {
        lerp(midColor, LightTextPrimary, 0.09f)
    } else {
        lerp(midColor, PureTextWhiteForLerp, 0.14f)
    }
    val border = if (useDarkText) {
        lerp(midColor, LightTextPrimary, 0.15f)
    } else {
        lerp(midColor, PureTextWhiteForLerp, 0.16f)
    }
    val divider = if (useDarkText) {
        lerp(midColor, LightTextPrimary, 0.10f)
    } else {
        lerp(midColor, PureTextWhiteForLerp, 0.10f)
    }

    val result = AppPalette(
        background = midColor,
        card = card,
        cardElevated = cardElevated,
        cardHighlight = cardHighlight,
        border = border,
        divider = divider,
        textPrimary = primary,
        textSecondary = secondary,
        textTertiary = tertiary,
        onAccent = Color.White,
        scrim = if (useDarkText) Color(0x660B0C10) else Color(0xB3000000),
        isLight = useDarkText
    )
    synchronized(coverPlayerPaletteCache) {
        coverPlayerPaletteCache.put(cacheKey, result)
    }
    return result
}

private val PureTextWhiteForLerp = Color(0xFFFFFFFF)

fun coverBrightnessMultiplierToPercent(multiplier: Float): Int {
    val clamped = multiplier.coerceIn(0.5f, 1.5f)
    return ((clamped - 0.5f) * 100f).roundToInt().coerceIn(0, 100)
}

fun coverBrightnessPercentToMultiplier(percent: Int): Float {
    val clamped = percent.coerceIn(0, 100)
    return (0.5f + clamped / 100f).coerceIn(0.5f, 1.5f)
}

@Immutable
data class CustomThemeHsvState(
    val hue: Float,
    val saturation: Float,
    val value: Float
) {
    fun toArgb(): Int = customHsvToArgb(hue, saturation, value)
}

fun customHsvToArgb(hue: Float, saturation: Float, value: Float): Int {
    val clampedH = hue.coerceIn(0f, 360f)
    val hForAndroid = if (clampedH >= 360f) 0f else clampedH
    val clampedS = saturation.coerceIn(0f, 1f)
    val clampedV = value.coerceIn(0.2f, 1f)
    return android.graphics.Color.HSVToColor(floatArrayOf(hForAndroid, clampedS, clampedV))
}

fun syncCustomHsvWithExternalArgb(
    current: CustomThemeHsvState,
    externalArgb: Int
): CustomThemeHsvState {
    if (current.toArgb() == externalArgb) {
        return current
    }
    val arr = FloatArray(3)
    android.graphics.Color.colorToHSV(externalArgb, arr)
    val newSat = arr[1].coerceIn(0f, 1f)
    val rawVal = arr[2]
    val newVal = rawVal.coerceIn(0.2f, 1f)
    val preserveHue = newSat <= 0.0001f || rawVal <= 0.2001f
    val newHue = if (preserveHue) {
        current.hue.coerceIn(0f, 360f)
    } else {
        arr[0].coerceIn(0f, 360f)
    }
    return CustomThemeHsvState(
        hue = newHue,
        saturation = newSat,
        value = newVal
    )
}

object CustomThemeHsvSessionStore {
    @Volatile
    private var lastState: CustomThemeHsvState? = null

    fun save(state: CustomThemeHsvState) {
        lastState = CustomThemeHsvState(
            hue = state.hue.coerceIn(0f, 360f),
            saturation = state.saturation.coerceIn(0f, 1f),
            value = state.value.coerceIn(0.2f, 1f)
        )
    }

    fun resolveInitial(externalArgb: Int): CustomThemeHsvState {
        val cached = lastState
        if (cached != null) {
            val synced = syncCustomHsvWithExternalArgb(cached, externalArgb)
            lastState = synced
            return synced
        }
        val arr = FloatArray(3)
        android.graphics.Color.colorToHSV(externalArgb, arr)
        return CustomThemeHsvState(
            hue = arr[0].coerceIn(0f, 360f),
            saturation = arr[1].coerceIn(0f, 1f),
            value = arr[2].coerceIn(0.2f, 1f)
        ).also { lastState = it }
    }

    fun clearForTest() {
        lastState = null
    }
}

