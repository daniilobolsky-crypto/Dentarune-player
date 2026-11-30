package com.dentarune.player.ui.layout

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class WindowWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

enum class WindowHeightClass {
    SHORT,
    REGULAR,
    TALL
}

data class LayoutProfile(
    val widthClass: WindowWidthClass = WindowWidthClass.COMPACT,
    val heightClass: WindowHeightClass = WindowHeightClass.REGULAR,
    val isLandscape: Boolean = false,
    val screenWidthDp: Dp = 360.dp,
    val screenHeightDp: Dp = 640.dp
) {
    val isShortLandscape: Boolean
        get() = isLandscape && (heightClass == WindowHeightClass.SHORT || screenHeightDp < 500.dp)

    val isTabletLandscape: Boolean
        get() = isLandscape && widthClass == WindowWidthClass.EXPANDED
}

val LocalLayoutProfile = compositionLocalOf { LayoutProfile() }

fun calculateLayoutProfile(
    maxWidth: Dp,
    maxHeight: Dp
): LayoutProfile {
    val safeWidth = if (maxWidth > 0.dp) maxWidth else 360.dp
    val safeHeight = if (maxHeight > 0.dp) maxHeight else 640.dp
    val isLandscape = safeWidth > safeHeight

    val widthClass = when {
        safeWidth < 600.dp -> WindowWidthClass.COMPACT
        safeWidth < 840.dp -> WindowWidthClass.MEDIUM
        else -> WindowWidthClass.EXPANDED
    }

    val heightClass = when {
        safeHeight < 480.dp -> WindowHeightClass.SHORT
        safeHeight < 900.dp -> WindowHeightClass.REGULAR
        else -> WindowHeightClass.TALL
    }

    return LayoutProfile(
        widthClass = widthClass,
        heightClass = heightClass,
        isLandscape = isLandscape,
        screenWidthDp = safeWidth,
        screenHeightDp = safeHeight
    )
}

val LANDSCAPE_SIDEBAR_START_PADDING = 12.dp
val LANDSCAPE_SIDEBAR_END_PADDING = 10.dp

fun calculateLandscapeSidebarOuterWidth(totalWidth: Dp): Dp {
    return (totalWidth * 0.34f)
        .coerceIn(280.dp, 348.dp)
        .coerceAtMost((totalWidth - 280.dp).coerceAtLeast(240.dp))
}

fun calculateLandscapeMiniPillWidth(totalWidth: Dp): Dp {
    return (calculateLandscapeSidebarOuterWidth(totalWidth) -
        LANDSCAPE_SIDEBAR_START_PADDING -
        LANDSCAPE_SIDEBAR_END_PADDING
    ).coerceAtLeast(218.dp)
}

