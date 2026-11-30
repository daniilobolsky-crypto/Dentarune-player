package com.dentarune.player.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.ui.theme.AppTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaInfoScreen(
    screenHeaderTitle: String,
    title: String,
    typeBadge: String,
    coverUri: String?,
    placeholderIcon: ImageVector = Icons.Default.Album,
    tracks: List<AudioTrack>,
    onBack: () -> Unit,
    hasActiveTrack: Boolean = false,
    hasCustomLyricsChoice: Boolean = false,
    onResetLyricsChoice: (() -> Unit)? = null,
    onEditTags: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val strings = com.dentarune.player.ui.i18n.LocalAppStrings.current
    val palette = AppTheme.colors

    val totalDurationMs = tracks.sumOf { it.durationMs }
    val totalMinutes = totalDurationMs / 60000
    val totalSeconds = (totalDurationMs % 60000) / 1000
    val durationFormatted = strings.formatMinutesSeconds(totalMinutes, totalSeconds)

    val individualArtists = tracks
        .flatMap { it.individualArtists }
        .distinctBy { it.lowercase(java.util.Locale.ROOT) }

    val years = tracks.mapNotNull { if (it.year > 0) it.year else null }.distinct().sorted()
    val formats = tracks.map { it.audioFormatInfo }.distinct()
    val folders = tracks.map { it.folderName }.filter { it.isNotBlank() }.distinct()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
        contentAlignment = Alignment.TopCenter
    ) {
        val infoScrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 720.dp)
                .safeHorizontalSystemPadding(minStart = 0.dp, minEnd = 0.dp)
                .safeTopBarPadding(minTop = 10.dp)
                .navigationBarsPadding()
                .verticalFadingEdge(infoScrollState)
                .verticalScroll(infoScrollState)
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    top = 12.dp,
                    bottom = if (hasActiveTrack) 96.dp else 20.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(palette.cardElevated)
                    .border(1.dp, palette.border, CircleShape)
                    .clickable { onBack() }
                    .testTag("media_info_back_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = strings.backAction,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Text(
                text = screenHeaderTitle,
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            if (onEditTags != null) {
                IconButton(
                    onClick = onEditTags,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = strings.editMetadataAction,
                        tint = palette.accentBlue
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .size(190.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(palette.cardElevated)
                .border(1.dp, palette.border, RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (!coverUri.isNullOrBlank()) {
                AsyncImage(
                    model = coverUri,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(palette.cardHighlight, palette.card)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = placeholderIcon,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(palette.cardElevated)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 5.dp)
        ) {
            Text(
                text = typeBadge,
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.card)
                .border(1.dp, palette.border, RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            InfoRowItem(label = strings.infoTitleLabel, value = title)
            InfoDivider()
            InfoRowItem(label = strings.infoTypeLabel, value = typeBadge)
            InfoDivider()
            InfoRowItem(label = strings.infoTrackCountLabel, value = strings.formatTracksCount(tracks.size))
            InfoDivider()
            InfoRowItem(label = strings.infoTotalDurationLabel, value = durationFormatted)

            if (years.isNotEmpty()) {
                InfoDivider()
                InfoRowItem(label = strings.infoReleaseYearLabel, value = years.joinToString(", "))
            }

            if (formats.isNotEmpty()) {
                InfoDivider()
                InfoRowItem(label = strings.infoFormatLabel, value = formats.joinToString(" / "))
            }

            if (folders.isNotEmpty()) {
                InfoDivider()
                InfoRowItem(label = strings.infoFolderLabel, value = folders.joinToString(", "))
            }
        }

        if (individualArtists.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.card)
                    .border(1.dp, palette.border, RoundedCornerShape(24.dp))
                    .padding(20.dp)
            ) {
                Text(
                    text = strings.infoArtistsHeader(individualArtists.size),
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    individualArtists.forEach { artistName ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.cardElevated)
                                .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = artistName,
                                color = palette.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        if (hasCustomLyricsChoice && onResetLyricsChoice != null) {
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = onResetLyricsChoice,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("media_info_reset_lyrics_choice_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = strings.resetLyricsChoiceMediaInfoButton,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.resetLyricsChoiceMediaInfoButton,
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(if (hasActiveTrack) 104.dp else 32.dp))
    }
}
}

@Composable
private fun InfoRowItem(label: String, value: String) {
    val palette = AppTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = palette.textTertiary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun InfoDivider() {
    val palette = AppTheme.colors
    HorizontalDivider(color = palette.divider, thickness = 1.dp)
}
