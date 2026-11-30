package com.dentarune.player.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.theme.AppTheme
import com.dentarune.player.ui.viewmodel.MainTab

@Composable
fun OneUITabRow(
    selectedTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    tabs: List<MainTab> = MainTab.entries,
    isGridView: Boolean = false,
    gridColumns: Int = 2,
    onToggleViewMode: () -> Unit = {},
    glowColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val scrollState = rememberScrollState()
    val inactiveBg = palette.cardElevated
    val inactiveBorder = palette.border
    val activePillBg = palette.textPrimary
    val activePillText = palette.background
    val pillShape = remember { RoundedCornerShape(22.dp) }

    val tabCoordinates = remember { mutableMapOf<MainTab, Pair<Int, Int>>() }

    LaunchedEffect(selectedTab) {
        val bounds = tabCoordinates[selectedTab]
        if (bounds != null) {
            val (itemStart, itemEnd) = bounds
            val currentScroll = scrollState.value
            val visibleWidth = scrollState.viewportSize
            if (visibleWidth > 0) {
                if (itemStart < currentScroll) {
                    scrollState.animateScrollTo(itemStart, MotionSpecs.morphSpringSpec)
                } else if (itemEnd > currentScroll + visibleWidth) {
                    scrollState.animateScrollTo(
                        (itemEnd - visibleWidth).coerceAtLeast(0),
                        MotionSpecs.morphSpringSpec
                    )
                }
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalFadingEdges(scrollState, edgeWidth = 24.dp)
                .horizontalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val isSelected = tab == selectedTab
                val tabTitle = when (tab) {
                    MainTab.PLAYLISTS -> strings.playlistsTab
                    MainTab.ALBUMS -> strings.albumsTab
                    MainTab.TRACKS -> strings.tracksTab
                    MainTab.ARTISTS -> strings.artistsTab
                }

                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) activePillBg else inactiveBg,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                    label = "TabBgColor"
                )

                val textColor by animateColorAsState(
                    targetValue = if (isSelected) activePillText else palette.textSecondary,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                    label = "TabTextColor"
                )

                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) activePillBg else inactiveBorder,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                    label = "TabBorderColor"
                )

                val tabScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.0f else 0.955f,
                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 340f),
                    label = "TabScale"
                )

                Box(
                    modifier = Modifier
                        .onGloballyPositioned { layoutCoordinates: LayoutCoordinates ->
                            val position = layoutCoordinates.positionInParent()
                            val start = position.x.toInt()
                            val end = start + layoutCoordinates.size.width
                            tabCoordinates[tab] = start to end
                        }
                        .graphicsLayer {
                            scaleX = tabScale
                            scaleY = tabScale
                        }
                        .animateContentSize(
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 340f)
                        )
                        .clip(pillShape)
                        .background(bgColor)
                        .border(
                            1.dp,
                            borderColor,
                            pillShape
                        )
                        .bounceClick(onClick = { onTabSelected(tab) })
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                        .testTag("tab_${tab.name.lowercase(java.util.Locale.ROOT)}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tabTitle,
                        color = textColor,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
