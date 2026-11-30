package com.dentarune.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.Playlist
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.theme.AmoledTextPrimary
import com.dentarune.player.ui.theme.AmoledTextSecondary
import com.dentarune.player.ui.theme.AppTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    track: AudioTrack?,
    selectedTrackIds: List<Long> = emptyList(),
    playlists: List<Playlist>,
    isPendingLanDownload: Boolean = false,
    onAddToLibraryOnly: () -> Unit = {},
    onSelectPlaylist: (playlist: Playlist, trackIdsToAdd: List<Long>, skippedDuplicatesCount: Int) -> Unit,
    onRemoveTracksFromPlaylist: (playlist: Playlist, trackIdsToRemove: List<Long>) -> Unit,
    onCreateNewPlaylist: () -> Unit,
    onDismiss: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val warnAccent = if (palette.isLight) Color(0xFFD97706) else Color(0xFFFFB74D)
    val warnCardBg = if (palette.isLight) Color(0xFFFFF8EB) else Color(0xFF1F1A14)
    val dangerAccent = if (palette.isLight) Color(0xFFD81B60) else Color(0xFFFF5E8A)
    val dangerCardBg = if (palette.isLight) Color(0xFFFFEEF3) else Color(0xFF2D1620)
    val candidateIds = remember(track, selectedTrackIds, isPendingLanDownload) {
        if (isPendingLanDownload) {
            emptyList()
        } else if (track != null) {
            listOf(track.id)
        } else {
            selectedTrackIds
        }
    }
    val isSingleTrackMode = candidateIds.size == 1 && !isPendingLanDownload
    val selectablePlaylists = remember(playlists) {
        playlists.filter { !it.isSystemFavorites }
    }

    var pendingDuplicatePlaylist by remember { mutableStateOf<Playlist?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.card,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 640.dp)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.addToPlaylistTitle,
                        color = AmoledTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val subtitle = if (track != null) {
                        track.displayTitle
                    } else {
                        strings.formatTracksCount(candidateIds.size)
                    }
                    Text(
                        text = subtitle,
                        color = AmoledTextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isPendingLanDownload) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.lanSelectPlaylistToDownloadHint,
                            color = palette.accentCyan,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("lan_select_playlist_hint")
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.cancelAction,
                        tint = AmoledTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedVisibility(
                visible = pendingDuplicatePlaylist != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val targetPl = pendingDuplicatePlaylist
                if (targetPl != null) {
                    val existingIds = candidateIds.filter { targetPl.trackIds.contains(it) }
                    val newIdsOnly = candidateIds.filter { !targetPl.trackIds.contains(it) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(warnCardBg)
                            .border(1.dp, warnAccent.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                            .padding(14.dp)
                            .testTag("duplicate_playlist_warning_card")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = warnAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.skipDuplicatesWarningTitle,
                                color = warnAccent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = if (newIdsOnly.isNotEmpty()) {
                                strings.duplicateWarningPrompt(
                                    playlistTitle = targetPl.displayTitle,
                                    existing = existingIds.size,
                                    total = candidateIds.size,
                                    remaining = newIdsOnly.size
                                )
                            } else {
                                strings.allDuplicatesPrompt(
                                    playlistTitle = targetPl.displayTitle,
                                    existing = existingIds.size
                                )
                            },
                            color = palette.textPrimary,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (newIdsOnly.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFFFFB74D))
                                        .bounceClick(onClick = {
                                            onSelectPlaylist(targetPl, newIdsOnly, existingIds.size)
                                            pendingDuplicatePlaylist = null
                                            onDismiss()
                                        })
                                        .padding(vertical = 10.dp, horizontal = 8.dp)
                                        .testTag("skip_duplicates_confirm_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${strings.skipDuplicatesAction} (${existingIds.size})",
                                        color = Color.Black,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(dangerCardBg)
                                    .border(1.dp, dangerAccent, RoundedCornerShape(14.dp))
                                    .bounceClick(onClick = {
                                        onRemoveTracksFromPlaylist(targetPl, existingIds)
                                        pendingDuplicatePlaylist = null
                                        onDismiss()
                                    })
                                    .padding(vertical = 10.dp, horizontal = 8.dp)
                                    .testTag("remove_duplicates_confirm_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${strings.removeFromPlaylist} (${existingIds.size})",
                                    color = dangerAccent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (isPendingLanDownload) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(palette.accentCyan.copy(alpha = if (palette.isLight) 0.14f else 0.18f))
                        .border(1.dp, palette.accentCyan.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                        .bounceClick(onClick = {
                            onAddToLibraryOnly()
                            onDismiss()
                        })
                        .padding(horizontal = 14.dp, vertical = 13.dp)
                        .testTag("lan_add_to_library_only_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.accentCyan),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.addToLibraryOnlyAction,
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.lanAddToLibrarySubtitle,
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.cardElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(20.dp))
                    .clickable {
                        onCreateNewPlaylist()
                    }
                    .padding(horizontal = 14.dp, vertical = 13.dp)
                    .testTag("sheet_create_new_playlist_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.textPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = palette.background,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Text(
                    text = strings.createNewPlaylist,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val playlistsListState = rememberLazyListState()
            LazyColumn(
                state = playlistsListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalFadingEdge(playlistsListState, topEdgeHeight = 16.dp, bottomEdgeHeight = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(selectablePlaylists, key = { it.id }) { playlist ->
                    val matchingTrackIds = remember(playlist.trackIds, candidateIds) {
                        candidateIds.filter { playlist.trackIds.contains(it) }
                    }
                    val allAlreadyInPlaylist = candidateIds.isNotEmpty() && matchingTrackIds.size == candidateIds.size
                    val someAlreadyInPlaylist = matchingTrackIds.isNotEmpty() && matchingTrackIds.size < candidateIds.size

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                when {
                                    allAlreadyInPlaylist -> if (palette.isLight) Color(0xFFFFF0F5) else Color(0xFF1E1722)
                                    someAlreadyInPlaylist -> warnCardBg
                                    else -> palette.card
                                }
                            )
                            .border(
                                1.dp,
                                when {
                                    allAlreadyInPlaylist -> dangerAccent.copy(alpha = 0.55f)
                                    someAlreadyInPlaylist -> warnAccent.copy(alpha = 0.55f)
                                    else -> palette.border
                                },
                                RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                when {
                                    isSingleTrackMode && allAlreadyInPlaylist -> {

                                        onRemoveTracksFromPlaylist(playlist, matchingTrackIds)
                                        onDismiss()
                                    }
                                    matchingTrackIds.isNotEmpty() -> {

                                        pendingDuplicatePlaylist = playlist
                                    }
                                    else -> {
                                        onSelectPlaylist(playlist, candidateIds, 0)
                                        onDismiss()
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("add_to_playlist_${playlist.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.cardHighlight),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!playlist.coverUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = playlist.coverUri,
                                    contentDescription = playlist.displayTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.QueueMusic,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.localizedTitle(strings),
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = strings.formatTracksCount(playlist.trackIds.size),
                                    color = palette.textSecondary,
                                    fontSize = 12.sp
                                )
                                if (allAlreadyInPlaylist) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = dangerAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = strings.alreadyInPlaylist,
                                        color = dangerAccent,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else if (someAlreadyInPlaylist) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = strings.duplicatesBadge(matchingTrackIds.size, candidateIds.size),
                                        color = warnAccent,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (isSingleTrackMode && allAlreadyInPlaylist) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(dangerCardBg)
                                    .border(1.dp, dangerAccent, RoundedCornerShape(14.dp))
                                    .bounceClick(onClick = {
                                        onRemoveTracksFromPlaylist(playlist, matchingTrackIds)
                                        onDismiss()
                                    })
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("remove_from_playlist_btn_${playlist.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = dangerAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = strings.removeShort,
                                        color = dangerAccent,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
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
