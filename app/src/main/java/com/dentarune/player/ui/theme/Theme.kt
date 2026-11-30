package com.dentarune.player.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.dentarune.player.data.model.AppThemeMode

private const val THEME_TRANSITION_MS = 280

@Composable
private fun rememberAnimatedPalette(target: AppPalette): AppPalette {
    val spec = tween<Color>(durationMillis = THEME_TRANSITION_MS, easing = FastOutSlowInEasing)
    val background by animateColorAsState(target.background, spec, label = "ThemeBg")
    val card by animateColorAsState(target.card, spec, label = "ThemeCard")
    val cardElevated by animateColorAsState(target.cardElevated, spec, label = "ThemeCardElevated")
    val cardHighlight by animateColorAsState(target.cardHighlight, spec, label = "ThemeCardHighlight")
    val border by animateColorAsState(target.border, spec, label = "ThemeBorder")
    val divider by animateColorAsState(target.divider, spec, label = "ThemeDivider")
    val textPrimary by animateColorAsState(target.textPrimary, spec, label = "ThemeTextPrimary")
    val textSecondary by animateColorAsState(target.textSecondary, spec, label = "ThemeTextSecondary")
    val textTertiary by animateColorAsState(target.textTertiary, spec, label = "ThemeTextTertiary")
    val pillBg by animateColorAsState(target.pillBackground, spec, label = "ThemePillBg")
    val pillBorder by animateColorAsState(target.pillBorder, spec, label = "ThemePillBorder")
    val subtleFill by animateColorAsState(target.subtleFill, spec, label = "ThemeSubtleFill")
    val mediumFill by animateColorAsState(target.mediumFill, spec, label = "ThemeMediumFill")
    val strongFill by animateColorAsState(target.strongFill, spec, label = "ThemeStrongFill")
    val subtleBorder by animateColorAsState(target.subtleBorder, spec, label = "ThemeSubtleBorder")
    val accentBlue by animateColorAsState(target.accentBlue, spec, label = "ThemeAccentBlue")
    val accentViolet by animateColorAsState(target.accentViolet, spec, label = "ThemeAccentViolet")
    val accentPink by animateColorAsState(target.accentPink, spec, label = "ThemeAccentPink")
    val accentCyan by animateColorAsState(target.accentCyan, spec, label = "ThemeAccentCyan")

    return remember(
        background, card, cardElevated, cardHighlight, border, divider,
        textPrimary, textSecondary, textTertiary, target.isLight,
        pillBg, pillBorder, subtleFill, mediumFill, strongFill, subtleBorder,
        accentBlue, accentViolet, accentPink, accentCyan
    ) {
        AppPalette(
            background = background,
            card = card,
            cardElevated = cardElevated,
            cardHighlight = cardHighlight,
            border = border,
            divider = divider,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            textTertiary = textTertiary,
            onAccent = target.onAccent,
            scrim = target.scrim,
            isLight = target.isLight,
            pillBackground = pillBg,
            pillBorder = pillBorder,
            subtleFill = subtleFill,
            mediumFill = mediumFill,
            strongFill = strongFill,
            subtleBorder = subtleBorder,
            accentBlue = accentBlue,
            accentViolet = accentViolet,
            accentPink = accentPink,
            accentCyan = accentCyan
        )
    }
}

private fun buildMaterialColorScheme(palette: AppPalette): ColorScheme {
    return if (palette.isLight) {
        lightColorScheme(
            primary = palette.accentBlue,
            onPrimary = palette.onAccent,
            primaryContainer = palette.cardElevated,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.accentViolet,
            onSecondary = palette.onAccent,
            secondaryContainer = palette.card,
            onSecondaryContainer = palette.textSecondary,
            tertiary = palette.accentPink,
            onTertiary = palette.onAccent,
            tertiaryContainer = palette.cardHighlight,
            onTertiaryContainer = palette.textPrimary,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.background,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.card,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.card,
            surfaceContainer = palette.card,
            surfaceContainerHigh = palette.cardElevated,
            surfaceContainerHighest = palette.cardHighlight,
            outline = palette.border,
            outlineVariant = palette.divider,
            scrim = palette.scrim
        )
    } else {
        darkColorScheme(
            primary = palette.accentBlue,
            onPrimary = palette.onAccent,
            primaryContainer = palette.cardElevated,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.accentViolet,
            onSecondary = palette.onAccent,
            secondaryContainer = palette.card,
            onSecondaryContainer = palette.textSecondary,
            tertiary = palette.accentPink,
            onTertiary = palette.onAccent,
            tertiaryContainer = palette.cardHighlight,
            onTertiaryContainer = palette.textPrimary,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.background,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.card,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.card,
            surfaceContainer = palette.card,
            surfaceContainerHigh = palette.cardElevated,
            surfaceContainerHighest = palette.cardHighlight,
            outline = palette.border,
            outlineVariant = palette.divider,
            scrim = palette.scrim
        )
    }
}

@Composable
fun DentarunePlayerTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK_CONTRAST,
    reducedAnimations: Boolean = false,
    content: @Composable () -> Unit
) {
    val targetPalette = paletteForThemeMode(themeMode)
    val activePalette = if (reducedAnimations) {
        targetPalette
    } else {
        rememberAnimatedPalette(targetPalette)
    }
    val colorScheme = remember(activePalette) { buildMaterialColorScheme(activePalette) }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val barArgb = targetPalette.background.toArgb()
                window.statusBarColor = barArgb
                window.navigationBarColor = barArgb
                window.setBackgroundDrawable(ColorDrawable(barArgb))
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = targetPalette.isLight
                    isAppearanceLightNavigationBars = targetPalette.isLight
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalAppPalette provides activePalette,
        LocalAppThemeMode provides themeMode,
        LocalReducedAnimations provides reducedAnimations
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}

