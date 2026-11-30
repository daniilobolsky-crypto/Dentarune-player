package com.dentarune.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dentarune.player.data.model.SortOrder
import com.dentarune.player.data.model.SortScheme
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.layout.LANDSCAPE_SIDEBAR_END_PADDING
import com.dentarune.player.ui.layout.LANDSCAPE_SIDEBAR_START_PADDING
import com.dentarune.player.ui.layout.LocalLayoutProfile
import com.dentarune.player.ui.theme.AppTheme
import com.dentarune.player.ui.viewmodel.MainTab

@Composable
fun LandscapeLibrarySidebar(
    selectedTab: MainTab,
    tabOrder: List<MainTab>,
    playlistsCount: Int,
    albumsCount: Int,
    albumsOnlyCount: Int,
    singlesOnlyCount: Int,
    tracksCount: Int,
    artistsCount: Int,
    albumFilterMode: Int,
    onAlbumFilterModeChange: (Int) -> Unit,
    sortScheme: SortScheme,
    isGridView: Boolean,
    gridColumns: Int,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onTabSelected: (MainTab) -> Unit,
    onOpenSortSheet: () -> Unit,
    onToggleViewMode: () -> Unit,
    onSelectGridColumns: (Int) -> Unit,
    onOpenListenTogether: () -> Unit,
    onShuffleAll: () -> Unit,
    onOpenSettings: () -> Unit,
    isLanSessionActive: Boolean,
    glowColor: Color,
    hasActiveTrack: Boolean,
    isMultiSelectMode: Boolean,
    miniPlayerSlotHeight: Dp,
    onMiniPlayerSlotBoundsChanged: (Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val focusManager = LocalFocusManager.current
    val layoutProfile = LocalLayoutProfile.current
    val readableGlow = palette.readableAccent(glowColor, forText = true)
    val isCompactHeight = layoutProfile.isShortLandscape

    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(
                start = LANDSCAPE_SIDEBAR_START_PADDING,
                end = LANDSCAPE_SIDEBAR_END_PADDING,
                top = if (isCompactHeight) 2.dp else 6.dp
            )
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = if (isCompactHeight) 2.dp else 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.appTitle,
                color = palette.textPrimary,
                fontSize = if (isCompactHeight) 18.sp else 21.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                val lanActiveTint = palette.readableAccent(Color(0xFF10B981), forText = true)
                val lanIdleTint = palette.accentViolet
                val lanBgStart by animateColorAsState(
                    targetValue = when {
                        isLanSessionActive && palette.isLight -> Color(0xFFD1FAE5)
                        isLanSessionActive -> Color(0xFF0E2F2A)
                        else -> palette.cardElevated
                    },
                    animationSpec = tween(240),
                    label = "SidebarLanBgStart"
                )
                val lanBgEnd by animateColorAsState(
                    targetValue = when {
                        isLanSessionActive && palette.isLight -> Color(0xFFE0F2FE)
                        isLanSessionActive -> Color(0xFF102A3A)
                        else -> palette.card
                    },
                    animationSpec = tween(240),
                    label = "SidebarLanBgEnd"
                )
                val lanBorderStart by animateColorAsState(
                    targetValue = if (isLanSessionActive) Color(0xFF10B981) else palette.border,
                    animationSpec = tween(240),
                    label = "SidebarLanBorderStart"
                )
                val lanBorderEnd by animateColorAsState(
                    targetValue = if (isLanSessionActive) palette.accentCyan else palette.divider,
                    animationSpec = tween(240),
                    label = "SidebarLanBorderEnd"
                )
                val lanIconTint by animateColorAsState(
                    targetValue = if (isLanSessionActive) lanActiveTint else lanIdleTint,
                    animationSpec = tween(240),
                    label = "SidebarLanIconTint"
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(lanBgStart, lanBgEnd)))
                        .border(
                            width = 1.dp,
                            brush = Brush.horizontalGradient(listOf(lanBorderStart, lanBorderEnd)),
                            shape = CircleShape
                        )
                        .bounceClick(onClick = onOpenListenTogether)
                        .testTag("header_listen_together_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WifiTethering,
                        contentDescription = strings.listenTogetherShort,
                        tint = lanIconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(palette.cardElevated, palette.card)))
                        .border(
                            width = 1.dp,
                            brush = Brush.horizontalGradient(listOf(palette.accentViolet, palette.accentCyan)),
                            shape = CircleShape
                        )
                        .bounceClick(onClick = onShuffleAll)
                        .testTag("shuffle_all_header_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = strings.shuffleAll,
                        tint = palette.accentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(palette.cardElevated)
                        .border(1.dp, palette.border, CircleShape)
                        .bounceClick(onClick = onOpenSettings)
                        .testTag("header_settings_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = strings.settingsTitle,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(if (isCompactHeight) 6.dp else 10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.cardElevated)
                .border(1.dp, palette.border, RoundedCornerShape(20.dp))
                .padding(horizontal = 12.dp, vertical = if (isCompactHeight) 7.dp else 9.dp)
                .testTag("search_bar_container")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = strings.searchPlaceholder,
                            color = palette.textTertiary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        cursorBrush = SolidColor(palette.textPrimary),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = palette.textPrimary,
                            fontSize = 13.sp
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_text_input")
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = searchQuery.isNotEmpty(),
                    enter = scaleIn(initialScale = 0.72f, animationSpec = tween(150)) + fadeIn(tween(150)),
                    exit = scaleOut(targetScale = 0.72f, animationSpec = tween(120)) + fadeOut(tween(120))
                ) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.closeAction,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(if (isCompactHeight) 6.dp else 10.dp))

        val tabsScrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalFadingEdge(tabsScrollState, topEdgeHeight = 16.dp, bottomEdgeHeight = 16.dp)
                .verticalScroll(tabsScrollState)
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 4.dp else 6.dp)
        ) {
            tabOrder.forEach { tab ->
                val isSelected = tab == selectedTab
                val (tabTitle, tabIcon, countText) = when (tab) {
                    MainTab.PLAYLISTS -> Triple(strings.playlistsTab, Icons.Default.QueueMusic, playlistsCount.toString())
                    MainTab.ALBUMS -> Triple(strings.albumsTab, Icons.Default.Album, albumsCount.toString())
                    MainTab.TRACKS -> Triple(strings.tracksTab, Icons.Default.MusicNote, tracksCount.toString())
                    MainTab.ARTISTS -> Triple(strings.artistsTab, Icons.Default.Person, artistsCount.toString())
                }

                val tabRowBg by animateColorAsState(
                    targetValue = if (isSelected) readableGlow.copy(alpha = if (palette.isLight) 0.14f else 0.18f)
                    else palette.card.copy(alpha = 0.7f),
                    animationSpec = tween(220),
                    label = "SidebarTabRowBg"
                )
                val tabRowBorder by animateColorAsState(
                    targetValue = if (isSelected) readableGlow.copy(alpha = 0.50f) else palette.subtleBorder,
                    animationSpec = tween(220),
                    label = "SidebarTabRowBorder"
                )
                val tabIconTint by animateColorAsState(
                    targetValue = if (isSelected) readableGlow else palette.textSecondary,
                    animationSpec = tween(220),
                    label = "SidebarTabIconTint"
                )
                val tabTitleColor by animateColorAsState(
                    targetValue = if (isSelected) palette.textPrimary else palette.textSecondary,
                    animationSpec = tween(220),
                    label = "SidebarTabTitleColor"
                )
                val tabBadgeBg by animateColorAsState(
                    targetValue = if (isSelected) readableGlow.copy(alpha = 0.18f) else palette.cardElevated,
                    animationSpec = tween(220),
                    label = "SidebarTabBadgeBg"
                )
                val tabBadgeText by animateColorAsState(
                    targetValue = if (isSelected) readableGlow else palette.textTertiary,
                    animationSpec = tween(220),
                    label = "SidebarTabBadgeText"
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(tabRowBg)
                            .border(
                                width = 1.dp,
                                color = tabRowBorder,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .bounceClick(onClick = { onTabSelected(tab) })
                            .padding(
                                horizontal = 14.dp,
                                vertical = if (isCompactHeight) 9.dp else 11.dp
                            )
                            .testTag("tab_${tab.name.lowercase(java.util.Locale.ROOT)}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = tabIcon,
                            contentDescription = null,
                            tint = tabIconTint,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = tabTitle,
                            color = tabTitleColor,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(tabBadgeBg)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = countText,
                                color = tabBadgeText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = isSelected,
                        enter = expandVertically(animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)) + fadeIn(tween(200)),
                        exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(tween(150))
                    ) {
                        val (sortLabel, sortOrder) = when (tab) {
                            MainTab.PLAYLISTS -> strings.playlistSortFieldLabel(sortScheme.playlistSortField) to sortScheme.playlistSortOrder
                            MainTab.ALBUMS -> strings.albumSortFieldLabel(sortScheme.albumSortField) to sortScheme.albumSortOrder
                            MainTab.TRACKS -> strings.trackSortFieldLabel(sortScheme.trackSortField) to sortScheme.trackSortOrder
                            MainTab.ARTISTS -> strings.artistSortFieldLabel(sortScheme.artistSortField) to sortScheme.artistSortOrder
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {

                            if (tab == MainTab.ALBUMS) {
                                val filterScrollState = rememberScrollState()
                                val filterOptions = listOf(
                                    0 to strings.allFilterChip(albumsCount),
                                    1 to strings.albumsFilterChip(albumsOnlyCount),
                                    2 to strings.singlesFilterChip(singlesOnlyCount)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalFadingEdges(filterScrollState, edgeWidth = 14.dp)
                                        .horizontalScroll(filterScrollState),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    filterOptions.forEach { (mode, label) ->
                                        val isFilterSelected = albumFilterMode == mode
                                        val chipBg by animateColorAsState(
                                            targetValue = if (isFilterSelected) palette.textPrimary else palette.cardElevated,
                                            animationSpec = tween(200),
                                            label = "SidebarAlbumFilterBg"
                                        )
                                        val chipBorder by animateColorAsState(
                                            targetValue = if (isFilterSelected) palette.textPrimary else palette.border,
                                            animationSpec = tween(200),
                                            label = "SidebarAlbumFilterBorder"
                                        )
                                        val chipText by animateColorAsState(
                                            targetValue = if (isFilterSelected) palette.background else palette.textSecondary,
                                            animationSpec = tween(200),
                                            label = "SidebarAlbumFilterText"
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(chipBg)
                                                .border(
                                                    1.dp,
                                                    chipBorder,
                                                    RoundedCornerShape(16.dp)
                                                )
                                                .bounceClick(onClick = { onAlbumFilterModeChange(mode) })
                                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                                .testTag("album_filter_$mode"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                color = chipText,
                                                fontSize = 11.sp,
                                                fontWeight = if (isFilterSelected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            val arrow = if (sortOrder == SortOrder.ASC) "\u2191" else "\u2193"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(palette.cardElevated)
                                        .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                                        .bounceClick(onClick = onOpenSortSheet)
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                        .testTag("library_sort_button"),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Sort,
                                            contentDescription = strings.catSorting,
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "$sortLabel $arrow",
                                            color = palette.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                SidebarViewModeButton(
                                    isGridView = isGridView,
                                    gridColumns = gridColumns,
                                    glowColor = glowColor,
                                    onToggleViewMode = onToggleViewMode,
                                    onSelectGridColumns = onSelectGridColumns
                                )
                            }
                        }
                    }
                }
            }
        }

        if (hasActiveTrack && !isMultiSelectMode) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(top = 6.dp, bottom = 12.dp)
                    .height(miniPlayerSlotHeight)
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached && coords.size.width > 0 && coords.size.height > 0) {
                            onMiniPlayerSlotBoundsChanged(coords.boundsInRoot())
                        }
                    }
                    .testTag("landscape_mini_player_anchor")
            )
        } else {
            Spacer(
                modifier = Modifier
                    .navigationBarsPadding()
                    .height(8.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SidebarViewModeButton(
    isGridView: Boolean,
    gridColumns: Int,
    glowColor: Color,
    onToggleViewMode: () -> Unit,
    onSelectGridColumns: (Int) -> Unit
) {
    val palette = AppTheme.colors
    val strings = LocalAppStrings.current
    val readableGlow = palette.readableAccent(glowColor, forText = true)
    val columnOptions = listOf(3, 4, 5)
    var showColumnsMenu by remember { mutableStateOf(false) }

    val btnBg by animateColorAsState(
        targetValue = if (isGridView) readableGlow.copy(alpha = if (palette.isLight) 0.14f else 0.22f)
        else palette.cardElevated,
        animationSpec = tween(200),
        label = "SidebarViewModeBg"
    )
    val btnBorder by animateColorAsState(
        targetValue = if (isGridView) readableGlow.copy(alpha = 0.5f) else palette.border,
        animationSpec = tween(200),
        label = "SidebarViewModeBorder"
    )
    val btnTint by animateColorAsState(
        targetValue = if (isGridView) readableGlow else palette.textSecondary,
        animationSpec = tween(200),
        label = "SidebarViewModeTint"
    )

    Box {
        Box(
            modifier = Modifier
                .animateContentSize(animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f))
                .clip(RoundedCornerShape(16.dp))
                .background(btnBg)
                .border(
                    1.dp,
                    btnBorder,
                    RoundedCornerShape(16.dp)
                )
                .combinedClickable(
                    onClick = onToggleViewMode,
                    onLongClick = { showColumnsMenu = true }
                )
                .padding(horizontal = 10.dp, vertical = 7.dp)
                .testTag("library_view_toggle_button"),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isGridView) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList,
                    contentDescription = if (isGridView) strings.viewModeGridLabel else strings.viewModeListLabel,
                    tint = btnTint,
                    modifier = Modifier.size(17.dp)
                )
                AnimatedVisibility(
                    visible = isGridView,
                    enter = scaleIn(initialScale = 0.72f, animationSpec = tween(160)) + fadeIn(tween(160)),
                    exit = scaleOut(targetScale = 0.72f, animationSpec = tween(120)) + fadeOut(tween(120))
                ) {
                    Text(
                        text = "$gridColumns",
                        color = readableGlow,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        DropdownMenu(
            expanded = showColumnsMenu,
            onDismissRequest = { showColumnsMenu = false },
            modifier = Modifier.background(palette.cardElevated)
        ) {
SpringPopupContent {

            columnOptions.forEach { cols ->
                val isSelected = isGridView && gridColumns == cols
                DropdownMenuItem(
                    text = {
                        Text(
                            text = strings.gridColumnsOptionLabel(cols),
                            color = if (isSelected) readableGlow else palette.textPrimary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = readableGlow,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        showColumnsMenu = false
                        onSelectGridColumns(cols)
                    }
                )
            }
        
}
}
    }
}
