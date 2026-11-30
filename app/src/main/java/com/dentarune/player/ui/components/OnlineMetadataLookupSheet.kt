package com.dentarune.player.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.dentarune.player.data.metadata.AlbumCoverAndArtistEditDraft
import com.dentarune.player.data.metadata.MetadataFieldKey
import com.dentarune.player.data.metadata.SingleTrackEditorDraft
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.online.AlbumQuery
import com.dentarune.player.data.online.AlbumSuggestion
import com.dentarune.player.data.online.CoverCandidate
import com.dentarune.player.data.online.MatchConfidenceLevel
import com.dentarune.player.data.online.MetadataSuggestion
import com.dentarune.player.data.online.OnlineAlbumLookupState
import com.dentarune.player.data.online.OnlineMetadataOrchestrator
import com.dentarune.player.data.online.OnlineTrackLookupState
import com.dentarune.player.data.online.ReleaseTrackAlignmentItem
import com.dentarune.player.data.online.SourceLookupStatus
import com.dentarune.player.data.online.SourceState
import com.dentarune.player.data.online.TrackQuery
import com.dentarune.player.ui.i18n.AppStrings
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.theme.AppPalette
import com.dentarune.player.ui.theme.AppTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun OnlineMetadataConsentDialog(
    onAllow: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val colors = AppTheme.colors

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
                .testTag("online_consent_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = colors.cardElevated,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = null,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = strings.onlineConsentDialogTitle,
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = strings.onlineConsentDialogMessage,
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("online_consent_later_button")
                    ) {
                        Text(
                            text = strings.onlineConsentNotNowAction,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onAllow,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentBlue,
                            contentColor = colors.onAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("online_consent_allow_button")
                    ) {
                        Text(
                            text = strings.onlineConsentAllowAction,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OnlineDataSourcesInfoDialog(
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val colors = AppTheme.colors
    val uriHandler = LocalUriHandler.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp)
                .testTag("online_data_sources_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = colors.cardElevated,
            border = BorderStroke(1.dp, colors.border)
        ) {
            val dialogScrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalFadingEdge(dialogScrollState, topEdgeHeight = 14.dp, bottomEdgeHeight = 14.dp)
                    .verticalScroll(dialogScrollState),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = colors.accentBlue
                        )
                        Text(
                            text = strings.settingsDataSourcesItemTitle,
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.cancelAction,
                            tint = colors.textSecondary
                        )
                    }
                }

                Text(
                    text = strings.settingsDataSourcesAttributionNote,
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )

                SourceLinkCard(
                    title = "MusicBrainz (MetaBrainz Foundation)",
                    url = "https://musicbrainz.org/doc/About/Data_License",
                    colors = colors,
                    onClick = {
                        runCatching { uriHandler.openUri("https://musicbrainz.org/doc/About/Data_License") }
                    }
                )

                SourceLinkCard(
                    title = "Cover Art Archive (Internet Archive & MusicBrainz)",
                    url = "https://coverartarchive.org",
                    colors = colors,
                    onClick = {
                        runCatching { uriHandler.openUri("https://coverartarchive.org") }
                    }
                )

                SourceLinkCard(
                    title = "Apple iTunes Search API",
                    url = "https://performance-partners.apple.com/search-api",
                    colors = colors,
                    onClick = {
                        runCatching { uriHandler.openUri("https://performance-partners.apple.com/search-api") }
                    }
                )

                SourceLinkCard(
                    title = "Deezer Open API",
                    url = "https://developers.deezer.com",
                    colors = colors,
                    onClick = {
                        runCatching { uriHandler.openUri("https://developers.deezer.com") }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentBlue,
                            contentColor = colors.onAccent
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = strings.cancelAction,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceLinkCard(
    title: String,
    url: String,
    colors: AppPalette,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = colors.card,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = url,
                    color = colors.accentBlue,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.OpenInNew,
                contentDescription = title,
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private enum class TrackFieldKey {
    TITLE,
    ARTIST,
    ALBUM,
    ALBUM_ARTIST,
    YEAR,
    TRACK_NUMBER,
    TRACK_TOTAL,
    DISC_NUMBER,
    DISC_TOTAL,
    GENRE
}

private data class FieldRowItem(
    val key: TrackFieldKey,
    val label: String,
    val currentValue: String,
    val proposedValue: String
) {
    val isCurrentEmpty: Boolean
        get() = currentValue.isBlank()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnlineTrackLookupDialog(
    currentDraft: SingleTrackEditorDraft,
    durationMs: Long,
    orchestrator: OnlineMetadataOrchestrator,
    isOnlineLookupEnabled: Boolean,
    initialCoverSectionFocus: Boolean = false,
    onApplyDraft: (SingleTrackEditorDraft) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val colors = AppTheme.colors
    val scope = rememberCoroutineScope()

    var lookupState by remember { mutableStateOf(OnlineTrackLookupState(isLoading = true)) }
    var refreshTrigger by remember { mutableStateOf(0) }
    var selectedSuggestion by remember { mutableStateOf<MetadataSuggestion?>(null) }
    var selectedCoverCandidate by remember { mutableStateOf<CoverCandidate?>(null) }
    var isDownloadingCover by remember { mutableStateOf(false) }
    var coverErrorMessage by remember { mutableStateOf<String?>(null) }

    val query = remember(currentDraft.title, currentDraft.artist, currentDraft.album, currentDraft.year, durationMs) {
        TrackQuery(
            title = currentDraft.title.trim(),
            artist = currentDraft.artist.trim(),
            album = currentDraft.album.trim(),
            durationMs = durationMs,
            year = currentDraft.year.trim().toIntOrNull()
        )
    }

    LaunchedEffect(query, refreshTrigger, isOnlineLookupEnabled) {
        if (!isOnlineLookupEnabled) {
            lookupState = OnlineTrackLookupState(
                isLoading = false,
                errorMessage = strings.onlineLookupDisabledInSettingsMessage
            )
            return@LaunchedEffect
        }
        orchestrator.observeTrackLookup(query, forceRefresh = refreshTrigger > 0)
            .collectLatest { state ->
                lookupState = state
                if (initialCoverSectionFocus && selectedSuggestion == null && state.suggestions.isNotEmpty() && !state.isLoading) {
                    selectedSuggestion = state.suggestions.first()
                }
            }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 640.dp)
                .heightIn(max = 720.dp)
                .testTag("online_track_lookup_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = colors.cardElevated,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (selectedSuggestion != null) {
                            IconButton(
                                onClick = {
                                    selectedSuggestion = null
                                    selectedCoverCandidate = null
                                    coverErrorMessage = null
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = strings.cancelAction,
                                    tint = colors.textPrimary
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                tint = colors.accentBlue,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = strings.onlineLookupSheetTitle,
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isOnlineLookupEnabled && selectedSuggestion == null) {
                            IconButton(
                                onClick = { refreshTrigger++ },
                                modifier = Modifier.testTag("online_lookup_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = strings.onlineLookupRetryButton,
                                    tint = colors.textSecondary
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.cancelAction,
                                tint = colors.textSecondary
                            )
                        }
                    }
                }

                if (lookupState.sourceStatuses.isNotEmpty()) {
                    SourceStatusChipsRow(
                        statuses = lookupState.sourceStatuses,
                        isVerifyingCovers = lookupState.isVerifyingCovers,
                        colors = colors,
                        strings = strings
                    )
                }

                val currentSelection = selectedSuggestion
                if (!isOnlineLookupEnabled) {
                    EmptyOrErrorBanner(
                        message = strings.onlineLookupDisabledInSettingsMessage,
                        showRetry = false,
                        onRetry = {},
                        colors = colors,
                        strings = strings
                    )
                } else if (lookupState.isOffline && lookupState.suggestions.isEmpty()) {
                    EmptyOrErrorBanner(
                        message = strings.onlineLookupNoNetworkMessage,
                        showRetry = true,
                        onRetry = { refreshTrigger++ },
                        colors = colors,
                        strings = strings
                    )
                } else if (currentSelection != null) {
                    val coverOptions = remember(currentSelection, lookupState.verifiedCovers) {
                        (currentSelection.coverCandidates + lookupState.verifiedCovers).distinctBy { it.url }
                    }
                    LaunchedEffect(coverOptions) {
                        if (selectedCoverCandidate == null) {
                            selectedCoverCandidate = coverOptions.firstOrNull { it.isBest } ?: coverOptions.firstOrNull()
                        }
                    }

                    TrackFieldAndCoverSelectionPane(
                        currentDraft = currentDraft,
                        suggestion = currentSelection,
                        coverCandidates = coverOptions,
                        selectedCover = selectedCoverCandidate,
                        onSelectCover = { selectedCoverCandidate = it },
                        isDownloadingCover = isDownloadingCover,
                        coverErrorMessage = coverErrorMessage,
                        colors = colors,
                        strings = strings,
                        onApply = { updatedDraftWithoutCover, chosenCover ->
                            if (chosenCover == null) {
                                onApplyDraft(updatedDraftWithoutCover)
                                onDismiss()
                            } else {
                                isDownloadingCover = true
                                coverErrorMessage = null
                                scope.launch {
                                    val result = orchestrator.downloadAndProcessCover(chosenCover)
                                    isDownloadingCover = false
                                    result.onSuccess { processedSet ->
                                        onApplyDraft(updatedDraftWithoutCover.updateCover(processedSet))
                                        onDismiss()
                                    }.onFailure {
                                        coverErrorMessage = strings.onlineCoverTooSmallRejectedToast
                                    }
                                }
                            }
                        }
                    )
                } else {
                    if (lookupState.isLoading && lookupState.suggestions.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = colors.accentBlue,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = strings.onlineLookupSearchingLabel,
                                    color = colors.textSecondary,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else if (lookupState.suggestions.isEmpty()) {
                        EmptyOrErrorBanner(
                            message = strings.onlineLookupNoResultsMessage,
                            showRetry = true,
                            onRetry = { refreshTrigger++ },
                            colors = colors,
                            strings = strings
                        )
                    } else {
                        val suggestionsListState = rememberLazyListState()
                        LazyColumn(
                            state = suggestionsListState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalFadingEdge(suggestionsListState, topEdgeHeight = 14.dp, bottomEdgeHeight = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = lookupState.suggestions,
                                key = { index, item -> "${index}_${item.id}" }
                            ) { index, item ->
                                TrackSuggestionCard(
                                    suggestion = item,
                                    index = index,
                                    colors = colors,
                                    strings = strings,
                                    onClick = { selectedSuggestion = item }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackFieldAndCoverSelectionPane(
    currentDraft: SingleTrackEditorDraft,
    suggestion: MetadataSuggestion,
    coverCandidates: List<CoverCandidate>,
    selectedCover: CoverCandidate?,
    onSelectCover: (CoverCandidate?) -> Unit,
    isDownloadingCover: Boolean,
    coverErrorMessage: String?,
    colors: AppPalette,
    strings: AppStrings,
    onApply: (SingleTrackEditorDraft, CoverCandidate?) -> Unit
) {
    val rows = remember(currentDraft, suggestion, strings) {
        buildList {
            if (suggestion.title.isNotBlank()) {
                add(FieldRowItem(TrackFieldKey.TITLE, strings.tagFieldTitle, currentDraft.title, suggestion.title))
            }
            if (suggestion.artist.isNotBlank()) {
                add(FieldRowItem(TrackFieldKey.ARTIST, strings.tagFieldArtist, currentDraft.artist, suggestion.artist))
            }
            if (suggestion.album.isNotBlank()) {
                add(FieldRowItem(TrackFieldKey.ALBUM, strings.tagFieldAlbum, currentDraft.album, suggestion.album))
            }
            if (!suggestion.albumArtist.isNullOrBlank()) {
                add(FieldRowItem(TrackFieldKey.ALBUM_ARTIST, strings.tagFieldAlbumArtist, currentDraft.albumArtist, suggestion.albumArtist))
            }
            if (suggestion.year != null && suggestion.year > 0) {
                add(FieldRowItem(TrackFieldKey.YEAR, strings.tagFieldYear, currentDraft.year, suggestion.year.toString()))
            }
            if (suggestion.trackNumber != null && suggestion.trackNumber > 0) {
                add(FieldRowItem(TrackFieldKey.TRACK_NUMBER, strings.tagFieldTrackNumber, currentDraft.trackNumber, suggestion.trackNumber.toString()))
            }
            if (suggestion.trackTotal != null && suggestion.trackTotal > 0) {
                add(FieldRowItem(TrackFieldKey.TRACK_TOTAL, strings.tagFieldTrackTotal, currentDraft.trackTotal, suggestion.trackTotal.toString()))
            }
            if (suggestion.discNumber != null && suggestion.discNumber > 0) {
                add(FieldRowItem(TrackFieldKey.DISC_NUMBER, strings.tagFieldDiscNumber, currentDraft.discNumber, suggestion.discNumber.toString()))
            }
            if (suggestion.discTotal != null && suggestion.discTotal > 0) {
                add(FieldRowItem(TrackFieldKey.DISC_TOTAL, strings.tagFieldDiscTotal, currentDraft.discTotal, suggestion.discTotal.toString()))
            }
            if (!suggestion.genre.isNullOrBlank()) {
                add(FieldRowItem(TrackFieldKey.GENRE, strings.tagFieldGenre, currentDraft.genre, suggestion.genre))
            }
        }
    }

    val checkedMap = remember(suggestion.id) {
        mutableStateMapOf<TrackFieldKey, Boolean>().apply {
            for (r in rows) {
                put(r.key, r.isCurrentEmpty && r.proposedValue.isNotBlank())
            }
        }
    }

    val fieldsScrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalFadingEdge(fieldsScrollState, topEdgeHeight = 14.dp, bottomEdgeHeight = 14.dp)
            .verticalScroll(fieldsScrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    for (r in rows) {
                        if (r.proposedValue.isNotBlank()) {
                            checkedMap[r.key] = true
                        }
                    }
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.border),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("online_fields_replace_all_button")
            ) {
                Text(
                    text = strings.onlineReplaceAllAction,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = {
                    for (r in rows) {
                        checkedMap[r.key] = r.isCurrentEmpty && r.proposedValue.isNotBlank()
                    }
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.border),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("online_fields_only_empty_button")
            ) {
                Text(
                    text = strings.onlineOnlyEmptyAction,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = colors.card,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(36.dp))
                    Text(
                        text = strings.onlineFieldTableHeaderField,
                        color = colors.textTertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = strings.onlineFieldTableHeaderCurrent,
                        color = colors.textTertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = strings.onlineFieldTableHeaderSuggested,
                        color = colors.textTertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1.1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HorizontalDivider(color = colors.divider)

                for (row in rows) {
                    val isChecked = checkedMap[row.key] == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { checkedMap[row.key] = !isChecked }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checkedMap[row.key] = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = colors.accentBlue,
                                uncheckedColor = colors.textTertiary,
                                checkmarkColor = colors.onAccent
                            ),
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = row.label,
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = row.currentValue.ifBlank { strings.tagEmptyValueLabel },
                            color = if (row.isCurrentEmpty) colors.textTertiary else colors.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = row.proposedValue,
                            color = if (isChecked) colors.accentBlue else colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1.1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider(color = colors.divider.copy(alpha = 0.5f))
                }
            }
        }

        if (coverCandidates.isNotEmpty()) {
            Text(
                text = strings.onlineCoversSectionTitle,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            CoverCandidatesHorizontalGrid(
                candidates = coverCandidates,
                selectedCandidate = selectedCover,
                onSelectCandidate = { cand ->
                    onSelectCover(if (selectedCover?.url == cand.url) null else cand)
                },
                colors = colors,
                strings = strings
            )
        }

        if (!coverErrorMessage.isNullOrBlank()) {
            Text(
                text = coverErrorMessage,
                color = colors.accentPink,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isDownloadingCover) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    color = colors.accentBlue,
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
                Text(
                    text = strings.onlineCoverDownloadingLabel,
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Button(
                onClick = {
                    var updated = currentDraft
                    for (r in rows) {
                        if (checkedMap[r.key] == true && r.proposedValue.isNotBlank()) {
                            updated = when (r.key) {
                                TrackFieldKey.TITLE -> updated.updateField(MetadataFieldKey.TITLE, r.proposedValue)
                                TrackFieldKey.ARTIST -> updated.updateField(MetadataFieldKey.ARTIST, r.proposedValue)
                                TrackFieldKey.ALBUM -> updated.updateField(MetadataFieldKey.ALBUM, r.proposedValue)
                                TrackFieldKey.ALBUM_ARTIST -> updated.updateField(MetadataFieldKey.ALBUM_ARTIST, r.proposedValue)
                                TrackFieldKey.YEAR -> updated.updateField(MetadataFieldKey.YEAR, r.proposedValue)
                                TrackFieldKey.TRACK_NUMBER -> updated.updateField(MetadataFieldKey.TRACK_NUMBER, r.proposedValue)
                                TrackFieldKey.TRACK_TOTAL -> updated.updateField(MetadataFieldKey.TRACK_TOTAL, r.proposedValue)
                                TrackFieldKey.DISC_NUMBER -> updated.updateField(MetadataFieldKey.DISC_NUMBER, r.proposedValue)
                                TrackFieldKey.DISC_TOTAL -> updated.updateField(MetadataFieldKey.DISC_TOTAL, r.proposedValue)
                                TrackFieldKey.GENRE -> updated.updateField(MetadataFieldKey.GENRE, r.proposedValue)
                            }
                        }
                    }
                    onApply(updated, selectedCover)
                },
                enabled = !isDownloadingCover,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentBlue,
                    contentColor = colors.onAccent
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("online_apply_selected_button")
            ) {
                Text(
                    text = strings.onlineApplySelectedAction,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun OnlineAlbumLookupDialog(
    albumTitle: String,
    currentDraft: AlbumCoverAndArtistEditDraft,
    localAlbumTracks: List<AudioTrack>,
    orchestrator: OnlineMetadataOrchestrator,
    isOnlineLookupEnabled: Boolean,
    onApplyAlbumAndOptionalTracks: (
        updatedDraft: AlbumCoverAndArtistEditDraft,
        releaseTrackAlignments: List<ReleaseTrackAlignmentItem>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val colors = AppTheme.colors
    val scope = rememberCoroutineScope()

    var lookupState by remember { mutableStateOf(OnlineAlbumLookupState(isLoading = true)) }
    var refreshTrigger by remember { mutableStateOf(0) }
    var selectedAlbum by remember { mutableStateOf<AlbumSuggestion?>(null) }
    var selectedCover by remember { mutableStateOf<CoverCandidate?>(null) }
    var replaceArtistChecked by remember { mutableStateOf(currentDraft.artistInput.isBlank()) }
    var fillTracksFromRelease by remember { mutableStateOf(false) }
    var isLoadingReleaseTracks by remember { mutableStateOf(false) }
    var trackAlignments by remember { mutableStateOf<List<ReleaseTrackAlignmentItem>>(emptyList()) }
    var isDownloadingCover by remember { mutableStateOf(false) }
    var coverErrorMessage by remember { mutableStateOf<String?>(null) }

    val query = remember(albumTitle, currentDraft.artistInput, localAlbumTracks.size) {
        val dominantYear = localAlbumTracks.mapNotNull { it.year.takeIf { y -> y > 0 } }.firstOrNull()
        AlbumQuery(
            album = albumTitle.trim(),
            artist = currentDraft.artistInput.trim(),
            year = dominantYear,
            trackCount = localAlbumTracks.size.takeIf { it > 0 }
        )
    }

    LaunchedEffect(query, refreshTrigger, isOnlineLookupEnabled) {
        if (!isOnlineLookupEnabled) {
            lookupState = OnlineAlbumLookupState(
                isLoading = false,
                errorMessage = strings.onlineLookupDisabledInSettingsMessage
            )
            return@LaunchedEffect
        }
        orchestrator.observeAlbumLookup(query, forceRefresh = refreshTrigger > 0)
            .collectLatest { state ->
                lookupState = state
            }
    }

    LaunchedEffect(selectedAlbum, fillTracksFromRelease) {
        val chosen = selectedAlbum ?: return@LaunchedEffect
        if (!fillTracksFromRelease) {
            trackAlignments = emptyList()
            return@LaunchedEffect
        }
        isLoadingReleaseTracks = true
        val relTracks = orchestrator.fetchAlbumReleaseTracks(chosen)
        trackAlignments = OnlineMetadataOrchestrator.alignAlbumTracksWithRelease(
            localTracks = localAlbumTracks,
            releaseTracks = relTracks,
            releaseYear = chosen.year,
            releaseGenre = chosen.genre
        )
        isLoadingReleaseTracks = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 640.dp)
                .heightIn(max = 720.dp)
                .testTag("online_album_lookup_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = colors.cardElevated,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (selectedAlbum != null) {
                            IconButton(
                                onClick = {
                                    selectedAlbum = null
                                    selectedCover = null
                                    fillTracksFromRelease = false
                                    trackAlignments = emptyList()
                                    coverErrorMessage = null
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = strings.cancelAction,
                                    tint = colors.textPrimary
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                tint = colors.accentBlue,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = strings.onlineLookupSheetTitle,
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isOnlineLookupEnabled && selectedAlbum == null) {
                            IconButton(
                                onClick = { refreshTrigger++ },
                                modifier = Modifier.testTag("online_album_lookup_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = strings.onlineLookupRetryButton,
                                    tint = colors.textSecondary
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.cancelAction,
                                tint = colors.textSecondary
                            )
                        }
                    }
                }

                if (lookupState.sourceStatuses.isNotEmpty()) {
                    SourceStatusChipsRow(
                        statuses = lookupState.sourceStatuses,
                        isVerifyingCovers = lookupState.isVerifyingCovers,
                        colors = colors,
                        strings = strings
                    )
                }

                val currentSelection = selectedAlbum
                if (!isOnlineLookupEnabled) {
                    EmptyOrErrorBanner(
                        message = strings.onlineLookupDisabledInSettingsMessage,
                        showRetry = false,
                        onRetry = {},
                        colors = colors,
                        strings = strings
                    )
                } else if (lookupState.isOffline && lookupState.suggestions.isEmpty()) {
                    EmptyOrErrorBanner(
                        message = strings.onlineLookupNoNetworkMessage,
                        showRetry = true,
                        onRetry = { refreshTrigger++ },
                        colors = colors,
                        strings = strings
                    )
                } else if (currentSelection != null) {
                    val coverOptions = remember(currentSelection, lookupState.verifiedCovers) {
                        (currentSelection.coverCandidates + lookupState.verifiedCovers).distinctBy { it.url }
                    }
                    LaunchedEffect(coverOptions) {
                        if (selectedCover == null) {
                            selectedCover = coverOptions.firstOrNull { it.isBest } ?: coverOptions.firstOrNull()
                        }
                    }

                    val coverScrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalFadingEdge(coverScrollState, topEdgeHeight = 14.dp, bottomEdgeHeight = 14.dp)
                            .verticalScroll(coverScrollState),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (currentSelection.artist.isNotBlank()) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { replaceArtistChecked = !replaceArtistChecked },
                                shape = RoundedCornerShape(12.dp),
                                color = colors.card,
                                border = BorderStroke(1.dp, colors.border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = replaceArtistChecked,
                                        onCheckedChange = { replaceArtistChecked = it },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = colors.accentBlue,
                                            uncheckedColor = colors.textTertiary,
                                            checkmarkColor = colors.onAccent
                                        )
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.tagFieldArtist,
                                            color = colors.textTertiary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${currentDraft.artistInput.ifBlank { strings.tagEmptyValueLabel }} → ${currentSelection.artist}",
                                            color = colors.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (coverOptions.isNotEmpty()) {
                            Text(
                                text = strings.onlineCoversSectionTitle,
                                color = colors.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            CoverCandidatesHorizontalGrid(
                                candidates = coverOptions,
                                selectedCandidate = selectedCover,
                                onSelectCandidate = { cand ->
                                    selectedCover = if (selectedCover?.url == cand.url) null else cand
                                },
                                colors = colors,
                                strings = strings
                            )
                        }

                        if (localAlbumTracks.isNotEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = colors.card,
                                border = BorderStroke(1.dp, colors.border)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = strings.onlineFillTracksFromReleaseToggle,
                                            color = colors.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Switch(
                                            checked = fillTracksFromRelease,
                                            onCheckedChange = { fillTracksFromRelease = it },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = colors.onAccent,
                                                checkedTrackColor = colors.accentBlue
                                            ),
                                            modifier = Modifier.testTag("online_fill_tracks_from_release_switch")
                                        )
                                    }

                                    if (fillTracksFromRelease) {
                                        if (isLoadingReleaseTracks) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    color = colors.accentBlue,
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp
                                                )
                                                Text(
                                                    text = strings.onlineLookupSearchingLabel,
                                                    color = colors.textSecondary,
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        } else if (trackAlignments.isNotEmpty()) {
                                            Text(
                                                text = strings.onlineFillTracksPreviewHeader,
                                                color = colors.textTertiary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            for ((idx, alignItem) in trackAlignments.withIndex()) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            trackAlignments = trackAlignments.toMutableList().also {
                                                                it[idx] = alignItem.copy(selected = !alignItem.selected)
                                                            }
                                                        }
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Checkbox(
                                                        checked = alignItem.selected,
                                                        onCheckedChange = { checked ->
                                                            trackAlignments = trackAlignments.toMutableList().also {
                                                                it[idx] = alignItem.copy(selected = checked)
                                                            }
                                                        },
                                                        colors = CheckboxDefaults.colors(
                                                            checkedColor = colors.accentBlue,
                                                            uncheckedColor = colors.textTertiary,
                                                            checkmarkColor = colors.onAccent
                                                        ),
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "${alignItem.proposedTrackNumber}/${alignItem.proposedTrackTotal ?: "-"}",
                                                        color = colors.accentBlue,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.width(42.dp),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${alignItem.currentTitle} → ${alignItem.proposedTitle}",
                                                        color = colors.textPrimary,
                                                        fontSize = 12.sp,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val currentCoverError = coverErrorMessage
                        if (!currentCoverError.isNullOrBlank()) {
                            Text(
                                text = currentCoverError,
                                color = colors.accentPink,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isDownloadingCover) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = colors.accentBlue,
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = strings.onlineCoverDownloadingLabel,
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = {
                                    val draftWithArtist = if (replaceArtistChecked && currentSelection.artist.isNotBlank()) {
                                        currentDraft.updateArtist(currentSelection.artist)
                                    } else {
                                        currentDraft
                                    }
                                    val selectedTrackUpdates = if (fillTracksFromRelease) {
                                        trackAlignments.filter { it.selected }
                                    } else emptyList()

                                    val chosenCover = selectedCover
                                    if (chosenCover == null) {
                                        onApplyAlbumAndOptionalTracks(draftWithArtist, selectedTrackUpdates)
                                        onDismiss()
                                    } else {
                                        isDownloadingCover = true
                                        coverErrorMessage = null
                                        scope.launch {
                                            val result = orchestrator.downloadAndProcessCover(chosenCover)
                                            isDownloadingCover = false
                                            result.onSuccess { processedSet ->
                                                onApplyAlbumAndOptionalTracks(
                                                    draftWithArtist.updateCover(processedSet),
                                                    selectedTrackUpdates
                                                )
                                                onDismiss()
                                            }.onFailure {
                                                coverErrorMessage = strings.onlineCoverTooSmallRejectedToast
                                            }
                                        }
                                    }
                                },
                                enabled = !isDownloadingCover,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accentBlue,
                                    contentColor = colors.onAccent
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("online_album_apply_selected_button")
                            ) {
                                Text(
                                    text = strings.onlineApplySelectedAction,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    if (lookupState.isLoading && lookupState.suggestions.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = colors.accentBlue,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = strings.onlineLookupSearchingLabel,
                                    color = colors.textSecondary,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else if (lookupState.suggestions.isEmpty()) {
                        EmptyOrErrorBanner(
                            message = strings.onlineLookupNoResultsMessage,
                            showRetry = true,
                            onRetry = { refreshTrigger++ },
                            colors = colors,
                            strings = strings
                        )
                    } else {
                        val albumSuggestionsListState = rememberLazyListState()
                        LazyColumn(
                            state = albumSuggestionsListState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalFadingEdge(albumSuggestionsListState, topEdgeHeight = 14.dp, bottomEdgeHeight = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = lookupState.suggestions,
                                key = { index, item -> "${index}_${item.id}" }
                            ) { index, item ->
                                AlbumSuggestionCard(
                                    suggestion = item,
                                    index = index,
                                    colors = colors,
                                    strings = strings,
                                    onClick = { selectedAlbum = item }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackSuggestionCard(
    suggestion: MetadataSuggestion,
    index: Int,
    colors: AppPalette,
    strings: AppStrings,
    onClick: () -> Unit
) {
    val thumbUrl = suggestion.coverCandidates.firstOrNull()?.thumbnailUrl
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("online_track_suggestion_$index"),
        shape = RoundedCornerShape(14.dp),
        color = colors.card,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.cardElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(22.dp)
                )
                if (!thumbUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = thumbUrl,
                        contentDescription = suggestion.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "${suggestion.title} — ${suggestion.artist.ifBlank { strings.unknownArtistName }}",
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val metaParts = buildList {
                    if (suggestion.album.isNotBlank()) add(suggestion.album)
                    if (suggestion.year != null && suggestion.year > 0) add(suggestion.year.toString())
                    add(suggestion.source.displayName)
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            MatchConfidenceBadge(
                confidence = suggestion.confidence,
                colors = colors,
                strings = strings
            )
        }
    }
}

@Composable
private fun AlbumSuggestionCard(
    suggestion: AlbumSuggestion,
    index: Int,
    colors: AppPalette,
    strings: AppStrings,
    onClick: () -> Unit
) {
    val thumbUrl = suggestion.coverCandidates.firstOrNull()?.thumbnailUrl
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("online_album_suggestion_$index"),
        shape = RoundedCornerShape(14.dp),
        color = colors.card,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.cardElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Album,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(22.dp)
                )
                if (!thumbUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = thumbUrl,
                        contentDescription = suggestion.album,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "${suggestion.album} — ${suggestion.artist.ifBlank { strings.unknownArtistName }}",
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val metaParts = buildList {
                    if (suggestion.year != null && suggestion.year > 0) add(suggestion.year.toString())
                    if (suggestion.trackCount != null && suggestion.trackCount > 0) add("${suggestion.trackCount}")
                    add(suggestion.source.displayName)
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            MatchConfidenceBadge(
                confidence = suggestion.confidence,
                colors = colors,
                strings = strings
            )
        }
    }
}

@Composable
private fun MatchConfidenceBadge(
    confidence: MatchConfidenceLevel,
    colors: AppPalette,
    strings: AppStrings
) {
    val (label, bgColor, fgColor) = when (confidence) {
        MatchConfidenceLevel.HIGH -> Triple(
            strings.onlineMatchHighBadge,
            colors.accentBlue.copy(alpha = 0.16f),
            colors.accentBlue
        )
        MatchConfidenceLevel.MEDIUM -> Triple(
            strings.onlineMatchMediumBadge,
            colors.accentViolet.copy(alpha = 0.18f),
            colors.accentViolet
        )
        MatchConfidenceLevel.LOW -> Triple(
            strings.onlineMatchLowBadge,
            colors.background,
            colors.textTertiary
        )
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.4f))
    ) {
        Text(
            text = label,
            color = fgColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CoverCandidatesHorizontalGrid(
    candidates: List<CoverCandidate>,
    selectedCandidate: CoverCandidate?,
    onSelectCandidate: (CoverCandidate) -> Unit,
    colors: AppPalette,
    strings: AppStrings
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        for ((idx, cand) in candidates.withIndex()) {
            val isSelected = selectedCandidate?.url == cand.url
            val borderColor = if (isSelected) colors.accentBlue else colors.border
            val borderWidth = if (isSelected) 2.dp else 1.dp

            Surface(
                modifier = Modifier
                    .width(126.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectCandidate(cand) }
                    .testTag("online_cover_candidate_$idx"),
                shape = RoundedCornerShape(12.dp),
                color = colors.card,
                border = BorderStroke(borderWidth, borderColor)
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(108.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.cardElevated)
                    ) {
                        AsyncImage(
                            model = cand.thumbnailUrl.ifBlank { cand.url },
                            contentDescription = cand.releaseTitle.ifBlank { cand.source.displayName },
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        if (cand.isBest) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(4.dp),
                                shape = RoundedCornerShape(6.dp),
                                color = colors.accentBlue
                            ) {
                                Text(
                                    text = strings.onlineCoverBestBadge,
                                    color = colors.onAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    val sizeText = if (cand.widthPx > 0 && cand.heightPx > 0) {
                        "${cand.widthPx}×${cand.heightPx}"
                    } else {
                        "≥300×300"
                    }
                    Text(
                        text = "$sizeText • ${cand.source.displayName}",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceStatusChipsRow(
    statuses: List<SourceLookupStatus>,
    isVerifyingCovers: Boolean,
    colors: AppPalette,
    strings: AppStrings
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (st in statuses) {
            val stateLabel = when (st.state) {
                SourceState.LOADING -> strings.onlineSourceStatusLoading
                SourceState.SUCCESS -> "${st.count}"
                SourceState.EMPTY -> strings.onlineSourceStatusEmpty
                SourceState.ERROR -> strings.onlineSourceStatusError
            }
            val dotColor = when (st.state) {
                SourceState.LOADING -> colors.accentViolet
                SourceState.SUCCESS -> colors.accentBlue
                SourceState.EMPTY -> colors.textTertiary
                SourceState.ERROR -> colors.accentPink
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = colors.card,
                border = BorderStroke(1.dp, colors.border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = "${st.source.displayName}: $stateLabel",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (isVerifyingCovers) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = colors.card,
                border = BorderStroke(1.dp, colors.border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CircularProgressIndicator(
                        color = colors.accentBlue,
                        modifier = Modifier.size(10.dp),
                        strokeWidth = 1.5.dp
                    )
                    Text(
                        text = "CAA",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyOrErrorBanner(
    message: String,
    showRetry: Boolean,
    onRetry: () -> Unit,
    colors: AppPalette,
    strings: AppStrings
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        shape = RoundedCornerShape(14.dp),
        color = colors.card,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.WifiOff,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = message,
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
            if (showRetry) {
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.onlineLookupRetryButton,
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
