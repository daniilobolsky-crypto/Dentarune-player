package com.dentarune.player.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dentarune.player.data.model.ListeningStatisticsSummary
import com.dentarune.player.data.model.StatRankItem
import com.dentarune.player.data.model.StatsPeriod
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.layout.LocalLayoutProfile
import com.dentarune.player.ui.theme.AppTheme
import com.dentarune.player.ui.theme.calculateWcagContrast

@Composable
fun ListeningStatsScreen(
    summary: ListeningStatisticsSummary,
    glowColor: Color,
    onSelectPeriod: (StatsPeriod) -> Unit,
    onResetStats: () -> Unit,
    onBack: () -> Unit,
    onRefreshStats: () -> Unit = {},
    hasActiveTrack: Boolean = false,
    includePartialPlays: Boolean = false,
    onToggleIncludePartialPlays: (Boolean) -> Unit = {},
    miniPlayerSlotHeight: Dp = 68.dp,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        onRefreshStats()
    }

    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val layoutProfile = LocalLayoutProfile.current
    val isLandscape = layoutProfile.isLandscape
    val readableGlow = palette.readableAccent(glowColor)
    val onGlowText = if (calculateWcagContrast(Color.Black, glowColor) >= 4.5f) Color.Black else Color.White
    val cardBg = palette.card
    val cardBorder = palette.border
    val dangerBg = if (palette.isLight) Color(0xFFFFEEF3) else Color(0xFF24161C)
    val dangerBorder = if (palette.isLight) Color(0xFFF8BBD0) else Color(0xFF4A2532)
    val dangerTint = if (palette.isLight) Color(0xFFD81B60) else Color(0xFFFF6B8B)

    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .then(
                    if (isLandscape) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .fillMaxHeight()
                            .widthIn(max = 720.dp)
                    }
                )
                .safeHorizontalSystemPadding(minStart = 0.dp, minEnd = 0.dp)
                .safeTopBarPadding(minTop = if (isLandscape) 6.dp else 10.dp)
        ) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = if (isLandscape) 8.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isLandscape) 38.dp else 42.dp)
                            .clip(CircleShape)
                            .background(palette.card)
                            .border(1.dp, palette.border, CircleShape)
                            .bounceClick(onClick = onBack)
                            .testTag("stats_back_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.backAction,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = strings.statsTitle,
                            color = palette.textPrimary,
                            fontSize = if (isLandscape) 20.sp else 22.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.statsSubtitle,
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isLandscape) 38.dp else 40.dp)
                            .clip(CircleShape)
                            .background(palette.card)
                            .border(1.dp, palette.border, CircleShape)
                            .bounceClick(onClick = onRefreshStats)
                            .testTag("stats_refresh_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = strings.statsRefreshAction,
                            tint = readableGlow,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (summary.totalPlaysCount > 0 || summary.totalListeningMs > 0L) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(dangerBg)
                                .border(1.dp, dangerBorder, RoundedCornerShape(16.dp))
                                .bounceClick(onClick = onResetStats)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("stats_reset_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = strings.reset,
                                    tint = dangerTint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.reset,
                                    color = dangerTint,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            val periods = listOf(
                StatsPeriod.TODAY to strings.statsToday,
                StatsPeriod.DAYS_7 to strings.formatDays(7),
                StatsPeriod.DAYS_30 to strings.formatDays(30),
                StatsPeriod.ALL_TIME to strings.statsAllTime
            )
            val periodScrollState = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalFadingEdges(periodScrollState, edgeWidth = 24.dp)
                    .horizontalScroll(periodScrollState)
                    .padding(horizontal = if (isLandscape) 16.dp else 20.dp, vertical = if (isLandscape) 4.dp else 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                periods.forEach { (period, label) ->
                    val isSelected = summary.period == period
                    val chipBg by animateColorAsState(
                        targetValue = if (isSelected) glowColor else palette.card,
                        animationSpec = tween(200),
                        label = "StatsPeriodChipBg"
                    )
                    val chipBorder by animateColorAsState(
                        targetValue = if (isSelected) glowColor else palette.border,
                        animationSpec = tween(200),
                        label = "StatsPeriodChipBorder"
                    )
                    val chipTextColor by animateColorAsState(
                        targetValue = if (isSelected) onGlowText else palette.textPrimary,
                        animationSpec = tween(200),
                        label = "StatsPeriodChipTextColor"
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(chipBg)
                            .border(
                                width = 1.dp,
                                color = chipBorder,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .bounceClick(onClick = { onSelectPeriod(period) })
                            .padding(horizontal = 16.dp, vertical = if (isLandscape) 7.dp else 9.dp)
                            .testTag("stats_period_${period.name.lowercase(java.util.Locale.ROOT)}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = chipTextColor,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isLandscape) 16.dp else 20.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.card)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .bounceClick(onClick = { onToggleIncludePartialPlays(!includePartialPlays) })
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("stats_include_partial_plays_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = includePartialPlays,
                    onCheckedChange = { onToggleIncludePartialPlays(it) },
                    modifier = Modifier.testTag("stats_include_partial_plays_toggle"),
                    colors = CheckboxDefaults.colors(
                        checkedColor = glowColor,
                        checkmarkColor = onGlowText,
                        uncheckedColor = palette.textSecondary
                    )
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.statsIncludePartialPlaysLabel,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val itemFadeInSpec = remember { tween<Float>(durationMillis = 220) }
            val itemPlacementSpec = remember {
                spring<IntOffset>(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow
                )
            }
            val itemFadeOutSpec = remember { tween<Float>(durationMillis = 160) }

            AnimatedContent(
                targetState = summary.period,
                transitionSpec = {
                    (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.98f, animationSpec = tween(220, easing = FastOutSlowInEasing)))
                        .togetherWith(fadeOut(tween(150, easing = FastOutSlowInEasing)))
                        .using(SizeTransform(clip = false))
                },
                label = "StatsPeriodDashboard",
                modifier = Modifier.weight(1f)
            ) { _ ->
                if (isLandscape) {

                    val leftScrollState = rememberScrollState()
                    val rightListState = rememberLazyListState()
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                                .verticalFadingEdge(leftScrollState)
                                .verticalScroll(leftScrollState)
                                .padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StatHeroMetricsCard(
                                summary = summary,
                                glowColor = glowColor,
                                cardBg = cardBg,
                                compact = true
                            )

                            val breakdownItems = when {
                                summary.topArtists.isNotEmpty() -> summary.topArtists
                                summary.topTracks.isNotEmpty() -> summary.topTracks
                                else -> emptyList()
                            }
                            if (breakdownItems.isNotEmpty()) {
                                val breakdownTitle = if (summary.topArtists.isNotEmpty()) {
                                    strings.statsTopArtistsTitle
                                } else {
                                    strings.statsTopTracksTitle
                                }
                                val breakdownIcon = if (summary.topArtists.isNotEmpty()) {
                                    Icons.Default.Person
                                } else {
                                    Icons.Default.MusicNote
                                }
                                StatDurationShareCard(
                                    title = breakdownTitle,
                                    subtitle = strings.statsListenTimeLabel,
                                    icon = breakdownIcon,
                                    items = breakdownItems,
                                    totalListeningMs = summary.totalListeningMs,
                                    glowColor = glowColor,
                                    cardBg = cardBg,
                                    cardBorder = cardBorder
                                )
                            }

                            Spacer(
                                modifier = Modifier
                                    .navigationBarsPadding()
                                    .height(if (hasActiveTrack) miniPlayerSlotHeight + 24.dp else 16.dp)
                            )
                        }

                        LazyColumn(
                            state = rightListState,
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                                .verticalFadingEdge(rightListState),
                            contentPadding = PaddingValues(
                                top = 8.dp,
                                bottom = 20.dp + navBottomPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (summary.totalPlaysCount == 0 && summary.totalListeningMs == 0L) {
                                item(key = "stats_empty_landscape") {
                                    Box(
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = itemFadeInSpec,
                                            placementSpec = itemPlacementSpec,
                                            fadeOutSpec = itemFadeOutSpec
                                        )
                                    ) {
                                        StatEmptyCard(
                                            glowColor = glowColor,
                                            cardBg = cardBg,
                                            cardBorder = cardBorder
                                        )
                                    }
                                }
                            } else {
                                if (summary.topTracks.isNotEmpty()) {
                                    item(key = "stats_top_tracks_landscape") {
                                        Box(
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = itemPlacementSpec,
                                                fadeOutSpec = itemFadeOutSpec
                                            )
                                        ) {
                                            StatLeaderboardCard(
                                                title = strings.statsTopTracksTitle,
                                                subtitle = strings.statsTopTracksSubtitle,
                                                icon = Icons.Default.MusicNote,
                                                items = summary.topTracks,
                                                glowColor = glowColor,
                                                cardBg = cardBg,
                                                cardBorder = cardBorder,
                                                placeholderIcon = Icons.Default.MusicNote
                                            )
                                        }
                                    }
                                }

                                if (summary.topArtists.isNotEmpty()) {
                                    item(key = "stats_top_artists_landscape") {
                                        Box(
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = itemPlacementSpec,
                                                fadeOutSpec = itemFadeOutSpec
                                            )
                                        ) {
                                            StatLeaderboardCard(
                                                title = strings.statsTopArtistsTitle,
                                                subtitle = strings.statsTopArtistsSubtitle,
                                                icon = Icons.Default.Person,
                                                items = summary.topArtists,
                                                glowColor = glowColor,
                                                cardBg = cardBg,
                                                cardBorder = cardBorder,
                                                placeholderIcon = Icons.Default.Person
                                            )
                                        }
                                    }
                                }

                                if (summary.topAlbums.isNotEmpty()) {
                                    item(key = "stats_top_albums_landscape") {
                                        Box(
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = itemPlacementSpec,
                                                fadeOutSpec = itemFadeOutSpec
                                            )
                                        ) {
                                            StatLeaderboardCard(
                                                title = strings.statsTopAlbumsTitle,
                                                subtitle = strings.statsTopAlbumsSubtitle,
                                                icon = Icons.Default.Album,
                                                items = summary.topAlbums,
                                                glowColor = glowColor,
                                                cardBg = cardBg,
                                                cardBorder = cardBorder,
                                                placeholderIcon = Icons.Default.Album
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {

                    val portraitListState = rememberLazyListState()
                    val bottomClearance = if (hasActiveTrack) {
                        maxOf(104.dp, miniPlayerSlotHeight + 32.dp)
                    } else {
                        28.dp
                    }
                    LazyColumn(
                        state = portraitListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalFadingEdge(portraitListState),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 12.dp,
                            bottom = bottomClearance + navBottomPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item(key = "stats_hero_portrait") {
                            Box(
                                modifier = Modifier.animateItem(
                                    fadeInSpec = itemFadeInSpec,
                                    placementSpec = itemPlacementSpec,
                                    fadeOutSpec = itemFadeOutSpec
                                )
                            ) {
                                StatHeroMetricsCard(
                                    summary = summary,
                                    glowColor = glowColor,
                                    cardBg = cardBg,
                                    compact = false
                                )
                            }
                        }

                        if (summary.totalPlaysCount == 0 && summary.totalListeningMs == 0L) {
                            item(key = "stats_empty_portrait") {
                                Box(
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = itemFadeInSpec,
                                        placementSpec = itemPlacementSpec,
                                        fadeOutSpec = itemFadeOutSpec
                                    )
                                ) {
                                    StatEmptyCard(
                                        glowColor = glowColor,
                                        cardBg = cardBg,
                                        cardBorder = cardBorder
                                    )
                                }
                            }
                        } else {
                            if (summary.topTracks.isNotEmpty()) {
                                item(key = "stats_top_tracks_portrait") {
                                    Box(
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = itemFadeInSpec,
                                            placementSpec = itemPlacementSpec,
                                            fadeOutSpec = itemFadeOutSpec
                                        )
                                    ) {
                                        StatLeaderboardCard(
                                            title = strings.statsTopTracksTitle,
                                            subtitle = strings.statsTopTracksSubtitle,
                                            icon = Icons.Default.MusicNote,
                                            items = summary.topTracks,
                                            glowColor = glowColor,
                                            cardBg = cardBg,
                                            cardBorder = cardBorder,
                                            placeholderIcon = Icons.Default.MusicNote
                                        )
                                    }
                                }
                            }

                            if (summary.topArtists.isNotEmpty()) {
                                item(key = "stats_top_artists_portrait") {
                                    Box(
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = itemFadeInSpec,
                                            placementSpec = itemPlacementSpec,
                                            fadeOutSpec = itemFadeOutSpec
                                        )
                                    ) {
                                        StatLeaderboardCard(
                                            title = strings.statsTopArtistsTitle,
                                            subtitle = strings.statsTopArtistsSubtitle,
                                            icon = Icons.Default.Person,
                                            items = summary.topArtists,
                                            glowColor = glowColor,
                                            cardBg = cardBg,
                                            cardBorder = cardBorder,
                                            placeholderIcon = Icons.Default.Person
                                        )
                                    }
                                }
                            }

                            if (summary.topAlbums.isNotEmpty()) {
                                item(key = "stats_top_albums_portrait") {
                                    Box(
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = itemFadeInSpec,
                                            placementSpec = itemPlacementSpec,
                                            fadeOutSpec = itemFadeOutSpec
                                        )
                                    ) {
                                        StatLeaderboardCard(
                                            title = strings.statsTopAlbumsTitle,
                                            subtitle = strings.statsTopAlbumsSubtitle,
                                            icon = Icons.Default.Album,
                                            items = summary.topAlbums,
                                            glowColor = glowColor,
                                            cardBg = cardBg,
                                            cardBorder = cardBorder,
                                            placeholderIcon = Icons.Default.Album
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatHeroMetricsCard(
    summary: ListeningStatisticsSummary,
    glowColor: Color,
    cardBg: Color,
    compact: Boolean
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        glowColor.copy(alpha = 0.22f),
                        cardBg
                    )
                )
            )
            .border(1.dp, glowColor.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
            .padding(if (compact) 14.dp else 18.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)
        ) {
            StatMetricBox(
                icon = Icons.Default.Schedule,
                label = strings.statsListenTimeLabel,
                value = strings.formatCompactDuration(summary.totalListeningMs),
                glowColor = glowColor,
                compact = compact,
                modifier = Modifier.weight(1f)
            )
            StatMetricBox(
                icon = Icons.Default.GraphicEq,
                label = strings.statsPlaysLabel,
                value = summary.totalPlaysCount.toString(),
                glowColor = glowColor,
                compact = compact,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)
        ) {
            StatMetricBox(
                icon = Icons.Default.MusicNote,
                label = strings.statsUniqueTracksLabel,
                value = summary.uniqueTracksCount.toString(),
                glowColor = glowColor,
                compact = compact,
                modifier = Modifier.weight(1f)
            )
            StatMetricBox(
                icon = Icons.Default.Person,
                label = strings.statsArtistsLabel,
                value = summary.uniqueArtistsCount.toString(),
                glowColor = glowColor,
                compact = compact,
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = strings.statsCountThresholdHint,
            color = palette.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
                .testTag("stats_count_threshold_hint")
        )
    }
}

@Composable
private fun StatDurationShareCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    items: List<StatRankItem>,
    totalListeningMs: Long,
    glowColor: Color,
    cardBg: Color,
    cardBorder: Color
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val readableGlow = palette.readableAccent(glowColor)
    val topItems = items.take(4)
    val denomMs = totalListeningMs.coerceAtLeast(topItems.sumOf { it.totalDurationMs }).coerceAtLeast(1L)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = readableGlow,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = subtitle,
                color = palette.textTertiary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }

        var stackedBarRevealed by remember(topItems, denomMs) { mutableStateOf(false) }
        LaunchedEffect(topItems, denomMs) {
            stackedBarRevealed = true
        }
        val stackedBarFraction by animateFloatAsState(
            targetValue = if (stackedBarRevealed) 1f else 0.01f,
            animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
            label = "StatsDurationShareReveal"
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(palette.cardHighlight)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth(stackedBarFraction.coerceIn(0.01f, 1f))
                    .fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                topItems.forEachIndexed { idx, item ->
                    val share = (item.totalDurationMs.toFloat() / denomMs.toFloat()).coerceAtLeast(0.06f)
                    val segmentAlpha = (1f - idx * 0.20f).coerceAtLeast(0.32f)
                    Box(
                        modifier = Modifier
                            .weight(share)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(glowColor.copy(alpha = segmentAlpha))
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            topItems.forEachIndexed { idx, item ->
                val pct = ((item.totalDurationMs.toFloat() / denomMs.toFloat()) * 100f)
                    .toInt()
                    .coerceIn(1, 100)
                val dotAlpha = (1f - idx * 0.20f).coerceAtLeast(0.32f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(glowColor.copy(alpha = dotAlpha))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = item.title,
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${strings.formatCompactDuration(item.totalDurationMs)} · $pct%",
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun StatEmptyCard(
    glowColor: Color,
    cardBg: Color,
    cardBorder: Color
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(26.dp))
            .padding(vertical = 36.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.BarChart,
                contentDescription = null,
                tint = palette.readableAccent(glowColor),
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = strings.statsEmptyTitle,
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = strings.statsEmptySubtitle,
                color = palette.textSecondary,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun StatMetricBox(
    icon: ImageVector,
    label: String,
    value: String,
    glowColor: Color,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    val readableGlow = palette.readableAccent(glowColor)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(palette.cardElevated)
            .border(1.dp, palette.border, RoundedCornerShape(18.dp))
            .padding(if (compact) 11.dp else 14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = readableGlow,
            modifier = Modifier.size(if (compact) 16.dp else 18.dp)
        )
        Spacer(modifier = Modifier.height(if (compact) 6.dp else 8.dp))
        Text(
            text = value,
            color = palette.textPrimary,
            fontSize = if (compact) 18.sp else 20.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = palette.textSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatLeaderboardCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    items: List<StatRankItem>,
    glowColor: Color,
    cardBg: Color,
    cardBorder: Color,
    placeholderIcon: ImageVector
) {
    val palette = AppTheme.colors
    val readableGlow = palette.readableAccent(glowColor)
    val onGlowText = if (calculateWcagContrast(Color.Black, glowColor) >= 4.5f) Color.Black else Color.White
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(26.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = readableGlow,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            }
        }

        var barsRevealed by remember(items) { mutableStateOf(false) }
        LaunchedEffect(items) {
            barsRevealed = true
        }

        items.forEachIndexed { index, item ->
            val targetBarFraction = if (barsRevealed) item.fractionOfMax.coerceIn(0.06f, 1f) else 0f
            val animatedBarFraction by animateFloatAsState(
                targetValue = targetBarFraction,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                label = "StatsLeaderboardBar_${index}"
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.cardElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                    .padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (index == 0) glowColor else palette.cardHighlight),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${index + 1}",
                            color = if (index == 0) onGlowText else palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardHighlight),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!item.coverUri.isNullOrBlank()) {
                            AsyncImage(
                                model = item.coverUri,
                                contentDescription = item.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = placeholderIcon,
                                contentDescription = null,
                                tint = palette.textTertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.subtitle,
                            color = palette.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    val strings = LocalAppStrings.current
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${item.playCount}×",
                            color = readableGlow,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = strings.formatCompactDuration(item.totalDurationMs),
                            color = palette.textTertiary,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(palette.cardHighlight)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedBarFraction)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(glowColor)
                    )
                }
            }
        }
    }
}
