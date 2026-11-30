package com.dentarune.player.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.dentarune.player.data.metadata.AlbumCoverAndArtistEditDraft
import com.dentarune.player.data.metadata.AlbumOutlierAnalysis
import com.dentarune.player.data.metadata.AutoNumberPreviewItem
import com.dentarune.player.data.metadata.AutoNumberSequentialBuilder
import com.dentarune.player.data.metadata.BatchWriteRequest
import com.dentarune.player.data.metadata.BatchWriteSummary
import com.dentarune.player.data.metadata.CoverArtProcessor
import com.dentarune.player.data.metadata.CoverChange
import com.dentarune.player.data.metadata.FilenamePattern
import com.dentarune.player.data.metadata.FilenameTagParser
import com.dentarune.player.data.metadata.MetadataFieldKey
import com.dentarune.player.data.metadata.MetadataTrackRowState
import com.dentarune.player.data.metadata.MultiTrackTagSummary
import com.dentarune.player.data.metadata.SingleTrackEditorDraft
import com.dentarune.player.data.metadata.TagChanges
import com.dentarune.player.data.metadata.TagEditorTarget
import com.dentarune.player.data.metadata.TagEngine
import com.dentarune.player.data.metadata.FieldChange
import com.dentarune.player.data.metadata.TrackTags
import com.dentarune.player.data.metadata.WriteResult
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.online.MetadataSuggestion
import com.dentarune.player.data.online.OnlineMetadataOrchestrator
import com.dentarune.player.data.online.ReleaseTrackAlignmentItem
import com.dentarune.player.data.online.TrackQuery
import com.dentarune.player.ui.i18n.AppStrings
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.theme.AppPalette
import com.dentarune.player.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private typealias AppColorPalette = AppPalette

private val AppPalette.backgroundBase: Color get() = background
private val AppPalette.surfaceContainer: Color get() = card
private val AppPalette.surfaceElevated: Color get() = cardElevated
private val AppPalette.backgroundElevated: Color get() = cardHighlight
private val AppPalette.glassBorder: Color get() = border
private val AppPalette.accent: Color get() = accentBlue
private val AppPalette.danger: Color get() = accentPink
private val AppPalette.warning: Color get() = accentViolet

@Composable
fun MetadataEditorScreen(
    target: TagEditorTarget,
    tagEngine: TagEngine,
    allLibraryTracks: List<AudioTrack>,
    isSaving: Boolean,
    canUndoLastWrite: Boolean,
    onlineOrchestrator: OnlineMetadataOrchestrator? = null,
    onlineConsentGranted: Boolean = false,
    onlineLookupEnabled: Boolean = true,
    onGrantOnlineConsent: () -> Unit = {},
    onWriteSingleTrack: (
        track: AudioTrack,
        changes: TagChanges,
        onResult: (WriteResult, String) -> Unit
    ) -> Unit,
    onWriteBatchTracks: (
        tracks: List<AudioTrack>,
        requests: List<BatchWriteRequest>,
        onProgress: (completed: Int, total: Int) -> Unit,
        onResult: (BatchWriteSummary, String) -> Unit
    ) -> Unit,
    onUndoLastWrite: (onResult: (Boolean, Map<Long, TrackTags>, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    when (target) {
        is TagEditorTarget.SingleTrack -> {
            SingleTrackMetadataEditorScreen(
                track = target.audioTrack,
                initialTags = target.initialTags,
                isSaving = isSaving,
                canUndoLastWrite = canUndoLastWrite,
                onlineOrchestrator = onlineOrchestrator,
                onlineConsentGranted = onlineConsentGranted,
                onlineLookupEnabled = onlineLookupEnabled,
                onGrantOnlineConsent = onGrantOnlineConsent,
                onSaveTrack = { changes, onDone ->
                    onWriteSingleTrack(target.audioTrack, changes) { res, msg ->
                        onDone(res, msg)
                    }
                },
                onUndoLastWrite = { onDone ->
                    onUndoLastWrite { ok, restoredMap, msg ->
                        onDone(ok, restoredMap[target.trackId], msg)
                    }
                },
                onDismiss = onDismiss
            )
        }

        is TagEditorTarget.AlbumTracksList -> {
            AlbumMetadataTracksScreen(
                target = target,
                tagEngine = tagEngine,
                allLibraryTracks = allLibraryTracks,
                isSaving = isSaving,
                canUndoLastWrite = canUndoLastWrite,
                onlineOrchestrator = onlineOrchestrator,
                onlineConsentGranted = onlineConsentGranted,
                onlineLookupEnabled = onlineLookupEnabled,
                onGrantOnlineConsent = onGrantOnlineConsent,
                onWriteSingleTrack = onWriteSingleTrack,
                onWriteBatchTracks = onWriteBatchTracks,
                onUndoLastWrite = onUndoLastWrite,
                onDismiss = onDismiss
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlbumMetadataTracksScreen(
    target: TagEditorTarget.AlbumTracksList,
    tagEngine: TagEngine,
    allLibraryTracks: List<AudioTrack>,
    isSaving: Boolean,
    canUndoLastWrite: Boolean,
    onlineOrchestrator: OnlineMetadataOrchestrator? = null,
    onlineConsentGranted: Boolean = false,
    onlineLookupEnabled: Boolean = true,
    onGrantOnlineConsent: () -> Unit = {},
    onWriteSingleTrack: (
        track: AudioTrack,
        changes: TagChanges,
        onResult: (WriteResult, String) -> Unit
    ) -> Unit,
    onWriteBatchTracks: (
        tracks: List<AudioTrack>,
        requests: List<BatchWriteRequest>,
        onProgress: (completed: Int, total: Int) -> Unit,
        onResult: (BatchWriteSummary, String) -> Unit
    ) -> Unit,
    onUndoLastWrite: (onResult: (Boolean, Map<Long, TrackTags>, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val context = LocalContext.current

    val boundTracks = remember(target.tracks, allLibraryTracks) {
        val byId = allLibraryTracks.associateBy { it.id }
        target.tracks.map { original -> byId[original.id] ?: original }
    }

    val rowStates = remember(target.albumId, target.isUnknownArtistMode) {
        mutableStateMapOf<Long, MetadataTrackRowState>()
    }

    var isSelectionMode by rememberSaveable(target.isUnknownArtistMode) {
        mutableStateOf(target.isUnknownArtistMode)
    }
    var selectedTrackIds by rememberSaveable(target.isUnknownArtistMode) {
        mutableStateOf(
            if (target.preselectedTrackIds.isNotEmpty()) {
                target.preselectedTrackIds
            } else if (target.isUnknownArtistMode) {
                target.tracks.map { it.id }.toSet()
            } else {
                emptySet()
            }
        )
    }

    var editingSingleTrack by remember { mutableStateOf<Pair<AudioTrack, TrackTags>?>(null) }

    var showSharedEditDialog by rememberSaveable { mutableStateOf(false) }

    var showHeaderOverflow by remember { mutableStateOf(false) }
    var showAutoNumberDialog by rememberSaveable { mutableStateOf(false) }
    var batchProgressCompleted by remember { mutableIntStateOf(0) }
    var batchProgressTotal by remember { mutableIntStateOf(0) }
    var batchErrorFailures by remember { mutableStateOf<List<WriteResult.Failure>>(emptyList()) }

    LaunchedEffect(boundTracks) {
        val toLoad = boundTracks.filter { tr ->
            val existing = rowStates[tr.id]
            existing == null || existing is MetadataTrackRowState.Loading
        }
        toLoad.forEach { tr ->
            val cached = tagEngine.getCachedTagsIfFresh(tr)
            if (cached != null) {
                rowStates[tr.id] = MetadataTrackRowState.Loaded(cached)
            } else {
                rowStates[tr.id] = MetadataTrackRowState.Loading
            }
        }
        val remaining = boundTracks.filter { rowStates[it.id] is MetadataTrackRowState.Loading }
        for (batch in remaining.chunked(6)) {
            val batchResults = withContext(Dispatchers.IO) {
                batch.map { tr -> tr.id to tagEngine.readTrackTagsCached(tr, forceRefresh = false) }
            }
            for ((id, res) in batchResults) {
                rowStates[id] = res.fold(
                    onSuccess = { tags -> MetadataTrackRowState.Loaded(tags) },
                    onFailure = { err ->
                        MetadataTrackRowState.Error(err.message ?: strings.tagReadFailedLabel)
                    }
                )
            }
        }
    }

    val loadedTagsMap by remember {
        derivedStateOf {
            buildMap<Long, TrackTags> {
                for ((id, st) in rowStates) {
                    if (st is MetadataTrackRowState.Loaded) {
                        put(id, st.tags)
                    }
                }
            }
        }
    }

    val outlierAnalysis by remember {
        derivedStateOf {
            AlbumOutlierAnalysis.fromLoadedTags(loadedTagsMap.values)
        }
    }

    val effectiveHeaderTitle = remember(target, outlierAnalysis, strings) {
        if (target.isUnknownArtistMode) {
            strings.unknownArtistMetadataScreenTitle
        } else {
            outlierAnalysis.majorityAlbum ?: target.headerTitle
        }
    }
    val effectiveHeaderSubtitle = remember(target, outlierAnalysis, boundTracks.size, strings) {
        val countStr = strings.formatTracks(boundTracks.size)
        if (target.isUnknownArtistMode) {
            "${target.headerTitle} • $countStr"
        } else {
            val artistStr = outlierAnalysis.majorityAlbumArtist
                ?: outlierAnalysis.majorityArtist
                ?: target.headerSubtitle
            "$artistStr • $countStr"
        }
    }

    val firstEmbeddedCoverBytes = remember(loadedTagsMap, boundTracks) {
        boundTracks.firstNotNullOfOrNull { tr ->
            loadedTagsMap[tr.id]?.coverBytes?.takeIf { it.isNotEmpty() }
        }
    }

    val activeSingle = editingSingleTrack
    if (activeSingle != null) {
        SingleTrackMetadataEditorScreen(
            track = activeSingle.first,
            initialTags = activeSingle.second,
            isSaving = isSaving,
            canUndoLastWrite = canUndoLastWrite,
            onlineOrchestrator = onlineOrchestrator,
            onlineConsentGranted = onlineConsentGranted,
            onlineLookupEnabled = onlineLookupEnabled,
            onGrantOnlineConsent = onGrantOnlineConsent,
            onSaveTrack = { changes, onDone ->
                onWriteSingleTrack(activeSingle.first, changes) { res, msg ->
                    if (res is WriteResult.Success) {
                        rowStates[activeSingle.first.id] = MetadataTrackRowState.Loaded(
                            tags = res.updatedTags,
                            isSavedInSession = true
                        )
                        editingSingleTrack = null
                    }
                    onDone(res, msg)
                }
            },
            onUndoLastWrite = { onDone ->
                onUndoLastWrite { ok, restoredMap, msg ->
                    restoredMap.forEach { (id, tags) ->
                        rowStates[id] = MetadataTrackRowState.Loaded(tags, isSavedInSession = false)
                    }
                    onDone(ok, restoredMap[activeSingle.first.id], msg)
                }
            },
            onDismiss = { editingSingleTrack = null }
        )
        return
    }

    BackHandler(enabled = !isSaving) {
        onDismiss()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("album_metadata_tracks_screen"),
        color = palette.backgroundBase
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeHorizontalSystemPadding(minStart = 0.dp, minEnd = 0.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        modifier = Modifier.testTag("album_metadata_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.cancelAction,
                            tint = palette.textPrimary
                        )
                    }

                    Text(
                        text = if (target.isUnknownArtistMode) {
                            strings.unknownArtistMetadataScreenTitle
                        } else {
                            strings.albumMetadataScreenTitle
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    )

                    Box {
                        IconButton(
                            onClick = { showHeaderOverflow = true },
                            enabled = !isSaving && boundTracks.isNotEmpty(),
                            modifier = Modifier.testTag("metadata_album_overflow_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = strings.editMetadataAction,
                                tint = palette.textPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = showHeaderOverflow,
                            onDismissRequest = { showHeaderOverflow = false },
                            modifier = Modifier.background(palette.surfaceElevated)
                        ) {
                            SpringPopupContent {

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = strings.tagAutoNumberMenuAction,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.FormatListNumbered,
                                        contentDescription = null,
                                        tint = palette.accent
                                    )
                                },
                                onClick = {
                                    showHeaderOverflow = false
                                    showAutoNumberDialog = true
                                },
                                modifier = Modifier.testTag("metadata_auto_number_menu_item")
                            )
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = palette.surfaceContainer,
                    border = BorderStroke(1.dp, palette.glassBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            EmbeddedOrUriCoverThumbnail(
                                coverBytes = firstEmbeddedCoverBytes,
                                fallbackUri = target.coverUri,
                                sizeDp = 64,
                                cornerDp = 14,
                                palette = palette
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = effectiveHeaderTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = effectiveHeaderSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (!target.isUnknownArtistMode) {

                                OutlinedButton(
                                    onClick = { showSharedEditDialog = true },
                                    enabled = !isSaving && boundTracks.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("metadata_album_edit_shared_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.tagHeaderEditButton,
                                        color = palette.accent,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        if (target.isUnknownArtistMode) {
                            HorizontalDivider(color = palette.divider)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val allIds = remember(boundTracks) { boundTracks.map { it.id }.toSet() }
                                val allSelected = selectedTrackIds.size == allIds.size && allIds.isNotEmpty()

                                TextButton(
                                    onClick = {
                                        isSelectionMode = true
                                        selectedTrackIds = if (allSelected) emptySet() else allIds
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("metadata_unknown_artist_select_all_button")
                                ) {
                                    Icon(
                                        imageVector = if (allSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (allSelected) strings.tagClearSelectionAction else strings.selectAll,
                                        color = palette.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Button(
                                    onClick = { showSharedEditDialog = true },
                                    enabled = !isSaving && selectedTrackIds.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accent,
                                        contentColor = palette.onAccent
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("metadata_unknown_artist_edit_selected_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${strings.tagEditArtistAndCoverAction} (${selectedTrackIds.size})",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (isSaving && batchProgressTotal > 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = strings.tagBatchProgressMessage(batchProgressCompleted, batchProgressTotal),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accent
                        )
                        LinearProgressIndicator(
                            progress = {
                                (batchProgressCompleted.toFloat() / batchProgressTotal.coerceAtLeast(1)).coerceIn(0f, 1f)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            color = palette.accent,
                            trackColor = palette.surfaceContainer
                        )
                    }
                }

                AnimatedVisibility(
                    visible = canUndoLastWrite && !isSaving,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    MetadataUndoBanner(
                        palette = palette,
                        strings = strings,
                        onUndo = {
                            onUndoLastWrite { _, restoredMap, msg ->
                                restoredMap.forEach { (id, tags) ->
                                    rowStates[id] = MetadataTrackRowState.Loaded(tags, isSavedInSession = false)
                                }
                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                val trackListState = rememberLazyListState()
                LazyColumn(
                    state = trackListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalFadingEdge(trackListState, topEdgeHeight = 16.dp, bottomEdgeHeight = 16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(boundTracks, key = { _, tr -> tr.id }) { index, track ->
                        val rowState = rowStates[track.id] ?: MetadataTrackRowState.Loading
                        val isTrackSelected = selectedTrackIds.contains(track.id)

                        MetadataTrackRow(
                            index = index,
                            track = track,
                            rowState = rowState,
                            outlierAnalysis = outlierAnalysis,
                            showSelectionCheckbox = target.isUnknownArtistMode && isSelectionMode,
                            isSelected = isTrackSelected,
                            palette = palette,
                            strings = strings,
                            onToggleSelect = {
                                selectedTrackIds = if (isTrackSelected) {
                                    selectedTrackIds - track.id
                                } else {
                                    selectedTrackIds + track.id
                                }
                            },
                            onOpenTrackEditor = {
                                val loadedTags = (rowState as? MetadataTrackRowState.Loaded)?.tags ?: TrackTags()
                                editingSingleTrack = track to loadedTags
                            }
                        )
                    }
                }
            }
        }
    }

    if (showSharedEditDialog) {
        val targetTracksForB3 = remember(target, boundTracks, selectedTrackIds) {
            if (!target.isUnknownArtistMode) {
                boundTracks
            } else {
                boundTracks.filter { selectedTrackIds.contains(it.id) }
            }
        }
        val targetTagsList = remember(targetTracksForB3, loadedTagsMap) {
            targetTracksForB3.map { tr -> loadedTagsMap[tr.id] ?: TrackTags() }
        }
        val summary = remember(targetTagsList) {
            MultiTrackTagSummary.fromTracks(targetTagsList)
        }

        AlbumCoverAndArtistDialog(
            albumTitle = effectiveHeaderTitle,
            targetTracks = targetTracksForB3,
            summary = summary,
            isSaving = isSaving,
            progressCompleted = batchProgressCompleted,
            progressTotal = batchProgressTotal,
            onlineOrchestrator = onlineOrchestrator,
            onlineConsentGranted = onlineConsentGranted,
            onlineLookupEnabled = onlineLookupEnabled,
            onGrantOnlineConsent = onGrantOnlineConsent,
            onConfirmWrite = { changes, releaseAlignments ->
                val alignmentByTrackId = releaseAlignments.associateBy { it.audioId }
                val requests = targetTracksForB3.map { tr ->
                    val align = alignmentByTrackId[tr.id]
                    val perTrackChanges = if (align != null) {
                        changes.copy(
                            title = if (align.proposedTitle.isNotBlank()) FieldChange.Set(align.proposedTitle) else changes.title,
                            trackNumber = if (align.proposedTrackNumber > 0) FieldChange.Set(align.proposedTrackNumber) else changes.trackNumber,
                            trackTotal = if (align.proposedTrackTotal != null && align.proposedTrackTotal > 0) FieldChange.Set(align.proposedTrackTotal) else changes.trackTotal,
                            year = if (align.proposedYear != null && align.proposedYear > 0) FieldChange.Set(align.proposedYear) else changes.year,
                            genre = if (!align.proposedGenre.isNullOrBlank()) FieldChange.Set(align.proposedGenre) else changes.genre
                        )
                    } else {
                        changes
                    }
                    BatchWriteRequest(
                        trackId = tr.id,
                        uri = Uri.parse(tr.contentUri),
                        filePath = tr.filePath,
                        changes = perTrackChanges,
                        coverOverride = perTrackChanges.cover
                    )
                }
                batchProgressCompleted = 0
                batchProgressTotal = requests.size
                onWriteBatchTracks(
                    targetTracksForB3,
                    requests,
                    { done, total ->
                        batchProgressCompleted = done
                        batchProgressTotal = total
                    },
                    { batchSummary, msg ->
                        batchProgressTotal = 0
                        batchSummary.succeeded.forEach { s ->
                            rowStates[s.trackId] = MetadataTrackRowState.Loaded(
                                tags = s.updatedTags,
                                isSavedInSession = true
                            )
                        }
                        if (batchSummary.failed.isNotEmpty()) {
                            batchErrorFailures = batchSummary.failed
                        }
                        showSharedEditDialog = false
                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                    }
                )
            },
            onDismiss = {
                if (!isSaving) showSharedEditDialog = false
            }
        )
    }

    if (showAutoNumberDialog) {
        val previewItems = remember(boundTracks, loadedTagsMap) {
            AutoNumberSequentialBuilder.buildPreview(boundTracks, loadedTagsMap)
        }
        AutoNumberPreviewDialog(
            previewItems = previewItems,
            isSaving = isSaving,
            palette = palette,
            strings = strings,
            onConfirm = {
                val requests = AutoNumberSequentialBuilder.buildBatchRequests(previewItems)
                batchProgressCompleted = 0
                batchProgressTotal = requests.size
                onWriteBatchTracks(
                    boundTracks,
                    requests,
                    { done, total ->
                        batchProgressCompleted = done
                        batchProgressTotal = total
                    },
                    { batchSummary, _ ->
                        batchProgressTotal = 0
                        batchSummary.succeeded.forEach { s ->
                            rowStates[s.trackId] = MetadataTrackRowState.Loaded(
                                tags = s.updatedTags,
                                isSavedInSession = true
                            )
                        }
                        if (batchSummary.failed.isNotEmpty()) {
                            batchErrorFailures = batchSummary.failed
                        }
                        showAutoNumberDialog = false
                        android.widget.Toast.makeText(
                            context,
                            strings.tagAutoNumberAppliedToast(boundTracks.size),
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            },
            onDismiss = { if (!isSaving) showAutoNumberDialog = false }
        )
    }

    if (batchErrorFailures.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { batchErrorFailures = emptyList() },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    text = strings.tagBatchErrorsHeader(batchErrorFailures.size),
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                val errorScrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalFadingEdge(errorScrollState, topEdgeHeight = 14.dp, bottomEdgeHeight = 14.dp)
                        .verticalScroll(errorScrollState),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    batchErrorFailures.forEach { failure ->
                        val tr = boundTracks.find { it.id == failure.trackId }
                        Text(
                            text = "• ${tr?.displayTitle ?: failure.uri.lastPathSegment.orEmpty()}: ${failure.details}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { batchErrorFailures = emptyList() }) {
                    Text(text = strings.cancelAction, color = palette.accent)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetadataTrackRow(
    index: Int,
    track: AudioTrack,
    rowState: MetadataTrackRowState,
    outlierAnalysis: AlbumOutlierAnalysis,
    showSelectionCheckbox: Boolean,
    isSelected: Boolean,
    palette: AppColorPalette,
    strings: AppStrings,
    onToggleSelect: () -> Unit,
    onOpenTrackEditor: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                enabled = rowState !is MetadataTrackRowState.Loading,
                onClick = onOpenTrackEditor
            )
            .testTag("metadata_track_row_${track.id}"),
        shape = RoundedCornerShape(16.dp),
        color = palette.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected && showSelectionCheckbox) {
                palette.accent.copy(alpha = 0.65f)
            } else {
                palette.glassBorder
            }
        )
    ) {
        when (rowState) {
            is MetadataTrackRowState.Loading -> {
                MetadataTrackSkeletonRow(palette = palette)
            }

            is MetadataTrackRowState.Error -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = palette.danger,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.filePath.substringAfterLast('/').ifBlank { track.displayTitle },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${strings.tagReadFailedLabel}: ${rowState.reason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.danger,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            is MetadataTrackRowState.Loaded -> {
                val tags = rowState.tags
                val missingKeys = remember(tags) { AlbumOutlierAnalysis.missingKeyFields(tags) }
                val outlierKeys = remember(tags, outlierAnalysis) { outlierAnalysis.outlierKeysFor(tags) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (showSelectionCheckbox) {
                        IconButton(
                            onClick = onToggleSelect,
                            modifier = Modifier
                                .size(32.dp)
                                .align(Alignment.CenterVertically)
                                .testTag("metadata_track_select_${track.id}")
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (isSelected) palette.accent else palette.textTertiary
                            )
                        }
                    }

                    EmbeddedOrUriCoverThumbnail(
                        coverBytes = tags.coverBytes,
                        fallbackUri = null,
                        sizeDp = 50,
                        cornerDp = 10,
                        palette = palette
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val titleMissing = MetadataFieldKey.TITLE in missingKeys
                            if (titleMissing) {
                                MissingKeyFieldDot(color = palette.warning)
                            }
                            Text(
                                text = tags.title?.takeIf { it.isNotBlank() } ?: "—",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (titleMissing) palette.textTertiary else palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (rowState.isSavedInSession) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = palette.accent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = strings.tagRowSavedBadge,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.accent
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val artistMissing = MetadataFieldKey.ARTIST in missingKeys
                            val artistOutlier = MetadataFieldKey.ARTIST in outlierKeys
                            if (artistMissing) {
                                MissingKeyFieldDot(color = palette.warning)
                            }
                            Text(
                                text = tags.artist?.takeIf { it.isNotBlank() } ?: "—",
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    artistMissing -> palette.textTertiary
                                    artistOutlier -> palette.accent
                                    else -> palette.textSecondary
                                },
                                fontWeight = if (artistOutlier) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )

                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textTertiary
                            )

                            val albumMissing = MetadataFieldKey.ALBUM in missingKeys
                            val albumOutlier = MetadataFieldKey.ALBUM in outlierKeys
                            if (albumMissing) {
                                MissingKeyFieldDot(color = palette.warning)
                            }
                            Text(
                                text = tags.album?.takeIf { it.isNotBlank() } ?: "—",
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    albumMissing -> palette.textTertiary
                                    albumOutlier -> palette.accent
                                    else -> palette.textSecondary
                                },
                                fontWeight = if (albumOutlier) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }

                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {

                            val trkFormatted = tags.formattedTrackNumber
                            MetadataTagChip(
                                label = trkFormatted?.let { "#$it" } ?: "#—",
                                isEmpty = MetadataFieldKey.TRACK_NUMBER in missingKeys,
                                isKeyField = true,
                                isOutlier = MetadataFieldKey.TRACK_TOTAL in outlierKeys,
                                palette = palette
                            )

                            val yearStr = tags.year?.takeIf { it > 0 }?.toString()
                            MetadataTagChip(
                                label = yearStr ?: "—",
                                isEmpty = MetadataFieldKey.YEAR in missingKeys,
                                isKeyField = true,
                                isOutlier = MetadataFieldKey.YEAR in outlierKeys,
                                palette = palette
                            )

                            val discStr = tags.formattedDiscNumber
                            MetadataTagChip(
                                label = strings.tagDiscChipLabel(discStr ?: "—"),
                                isEmpty = discStr == null,
                                isKeyField = false,
                                isOutlier = MetadataFieldKey.DISC_NUMBER in outlierKeys ||
                                    MetadataFieldKey.DISC_TOTAL in outlierKeys,
                                palette = palette
                            )

                            val genreStr = tags.genre?.takeIf { it.isNotBlank() }
                            MetadataTagChip(
                                label = genreStr ?: "—",
                                isEmpty = genreStr == null,
                                isKeyField = false,
                                isOutlier = MetadataFieldKey.GENRE in outlierKeys,
                                palette = palette
                            )

                            val formatLabel = buildString {
                                val fmt = tags.formatName.ifBlank { track.primaryFormatBadge }
                                append(fmt)
                                if (tags.bitrateKbps > 0) {
                                    append(" • ")
                                    append(tags.bitrateKbps)
                                    append(" kbps")
                                }
                            }
                            MetadataTagChip(
                                label = formatLabel,
                                isEmpty = false,
                                isKeyField = false,
                                isOutlier = false,
                                palette = palette
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = strings.editTrackTagsTitle,
                        tint = palette.textTertiary,
                        modifier = Modifier
                            .size(18.dp)
                            .align(Alignment.CenterVertically)
                    )
                }
            }
        }
    }
}

@Composable
private fun MissingKeyFieldDot(color: Color) {
    Box(
        modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun MetadataTagChip(
    label: String,
    isEmpty: Boolean,
    isKeyField: Boolean,
    isOutlier: Boolean,
    palette: AppColorPalette
) {
    val bgColor = when {
        isOutlier -> palette.accent.copy(alpha = 0.15f)
        else -> palette.backgroundElevated.copy(alpha = 0.65f)
    }
    val borderColor = when {
        isOutlier -> palette.accent.copy(alpha = 0.55f)
        else -> palette.glassBorder
    }
    val textColor = when {
        isOutlier -> palette.accent
        isEmpty -> palette.textTertiary
        else -> palette.textSecondary
    }

    Surface(
        shape = RoundedCornerShape(7.dp),
        color = bgColor,
        border = BorderStroke(0.8.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isEmpty && isKeyField) {
                MissingKeyFieldDot(color = palette.warning)
            }
            Text(
                text = label,
                fontSize = 11.sp,
                color = textColor,
                fontWeight = if (isOutlier) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MetadataTrackSkeletonRow(palette: AppColorPalette) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.surfaceElevated)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.surfaceElevated)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.4f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.surfaceElevated.copy(alpha = 0.7f))
            )
        }
    }
}

@Composable
fun SingleTrackMetadataEditorScreen(
    track: AudioTrack,
    initialTags: TrackTags,
    isSaving: Boolean,
    canUndoLastWrite: Boolean,
    onlineOrchestrator: OnlineMetadataOrchestrator? = null,
    onlineConsentGranted: Boolean = false,
    onlineLookupEnabled: Boolean = true,
    onGrantOnlineConsent: () -> Unit = {},
    onSaveTrack: (
        changes: TagChanges,
        onResult: (WriteResult, String) -> Unit
    ) -> Unit,
    onUndoLastWrite: (onResult: (Boolean, TrackTags?, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var baselineTags by remember(track.id, initialTags) { mutableStateOf(initialTags) }
    var draft by remember(track.id, baselineTags) {
        mutableStateOf(SingleTrackEditorDraft(initialTags = baselineTags))
    }

    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var showClearFieldsConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showFilenamePatternMenu by remember { mutableStateOf(false) }
    var showOnlineConsentDialog by rememberSaveable { mutableStateOf(false) }
    var showOnlineLookupDialog by rememberSaveable { mutableStateOf(false) }
    var onlineLookupInitialCoverFocus by rememberSaveable { mutableStateOf(false) }
    var quickMatchSuggestion by remember { mutableStateOf<MetadataSuggestion?>(null) }
    var quickMatchDismissed by rememberSaveable(track.id) { mutableStateOf(false) }

    val requestOpenOnlineLookup: (Boolean) -> Unit = { coverFocus ->
        onlineLookupInitialCoverFocus = coverFocus
        if (!onlineConsentGranted) {
            showOnlineConsentDialog = true
        } else {
            showOnlineLookupDialog = true
        }
    }

    LaunchedEffect(track.id, onlineConsentGranted, onlineLookupEnabled, onlineOrchestrator, quickMatchDismissed) {
        val orchestrator = onlineOrchestrator ?: return@LaunchedEffect
        if (!onlineConsentGranted || !onlineLookupEnabled || quickMatchDismissed) {
            quickMatchSuggestion = null
            return@LaunchedEffect
        }
        val qTitle = draft.title.trim().ifEmpty { track.displayTitle }
        val qArtist = draft.artist.trim().ifEmpty { track.displayArtist }
        val qAlbum = draft.album.trim()
        if (qTitle.isBlank()) return@LaunchedEffect
        val query = TrackQuery(
            title = qTitle,
            artist = qArtist,
            album = qAlbum,
            durationMs = track.durationMs,
            year = draft.year.trim().toIntOrNull()
        )
        orchestrator.observeTrackLookup(query, forceRefresh = false).collectLatest { state ->
            val top = state.suggestions.firstOrNull()
            if (top != null && top.matchScore >= 0.85) {
                quickMatchSuggestion = top
            }
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val processed = CoverArtProcessor.processFromUri(context, uri)
                if (processed != null) {
                    draft = draft.updateCover(processed)
                }
            }
        }
    }

    val attemptClose = {
        if (!isSaving) {
            if (draft.hasChanges) {
                showDiscardDialog = true
            } else {
                onDismiss()
            }
        }
    }

    val executeSave = {
        val changes = draft.buildTagChanges()
        if (changes.hasAnyChange()) {
            onSaveTrack(changes) { res, msg ->
                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                if (res is WriteResult.Success) {
                    baselineTags = res.updatedTags
                    draft = SingleTrackEditorDraft(initialTags = res.updatedTags)
                }
            }
        }
    }

    BackHandler(enabled = !isSaving) {
        attemptClose()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("single_track_metadata_editor_screen"),
        color = palette.backgroundBase
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeHorizontalSystemPadding(minStart = 0.dp, minEnd = 0.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = attemptClose,
                        enabled = !isSaving,
                        modifier = Modifier.testTag("metadata_single_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.cancelAction,
                            tint = palette.textPrimary
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = strings.editTrackTagsTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.filePath.substringAfterLast('/').ifBlank { track.displayTitle },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = { requestOpenOnlineLookup(false) },
                        enabled = !isSaving && onlineOrchestrator != null,
                        modifier = Modifier.testTag("metadata_single_fetch_online_stub")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = strings.onlineLookupSheetTitle,
                            tint = if (onlineOrchestrator != null) palette.accent else palette.textTertiary.copy(alpha = 0.45f)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showFilenamePatternMenu = true },
                            enabled = !isSaving,
                            modifier = Modifier.testTag("metadata_single_autofill_filename_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoFixHigh,
                                contentDescription = strings.tagAutoFillAction,
                                tint = palette.accent
                            )
                        }
                        DropdownMenu(
                            expanded = showFilenamePatternMenu,
                            onDismissRequest = { showFilenamePatternMenu = false },
                            modifier = Modifier.background(palette.surfaceElevated)
                        ) {
                            SpringPopupContent {

                            val fileName = remember(track.filePath, track.displayTitle) {
                                File(track.filePath).name.ifBlank { "${track.displayTitle}.mp3" }
                            }
                            FilenamePattern.entries.forEach { pat ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(pat.label, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                            Text(pat.patternExample, color = palette.textSecondary, fontSize = 11.sp)
                                        }
                                    },
                                    onClick = {
                                        showFilenamePatternMenu = false
                                        val parsed = FilenameTagParser.parse(fileName, pat)
                                        var next = draft
                                        parsed.title?.let { next = next.updateField(MetadataFieldKey.TITLE, it) }
                                        parsed.artist?.let { next = next.updateField(MetadataFieldKey.ARTIST, it) }
                                        parsed.album?.let { next = next.updateField(MetadataFieldKey.ALBUM, it) }
                                        parsed.trackNumber?.let { next = next.updateField(MetadataFieldKey.TRACK_NUMBER, it.toString()) }
                                        draft = next
                                    }
                                )
                            }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Button(
                        onClick = {
                            if (draft.clearedNonEmptyFieldKeys.isNotEmpty()) {
                                showClearFieldsConfirmDialog = true
                            } else {
                                executeSave()
                            }
                        },
                        enabled = draft.canSave && !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                            disabledContainerColor = palette.surfaceContainer,
                            disabledContentColor = palette.textTertiary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("metadata_single_save_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = palette.onAccent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.tagSaveAction,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = canUndoLastWrite && !isSaving,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    MetadataUndoBanner(
                        palette = palette,
                        strings = strings,
                        onUndo = {
                            onUndoLastWrite { ok, restoredTags, msg ->
                                if (ok && restoredTags != null) {
                                    baselineTags = restoredTags
                                    draft = SingleTrackEditorDraft(initialTags = restoredTags)
                                }
                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }

                val formScrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalFadingEdge(formScrollState, topEdgeHeight = 16.dp, bottomEdgeHeight = 16.dp)
                        .verticalScroll(formScrollState)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {

                    val activeQuickMatch = quickMatchSuggestion
                    if (activeQuickMatch != null && !quickMatchDismissed) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("metadata_smart_quick_match_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = palette.accent.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudDownload,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.onlineSmartQuickMatchBanner(
                                        activeQuickMatch.title,
                                        activeQuickMatch.artist.ifBlank { strings.unknownArtistName },
                                        activeQuickMatch.source.displayName
                                    ),
                                    color = palette.textPrimary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Button(
                                    onClick = {
                                        var next = draft
                                        if (next.title.isBlank() && activeQuickMatch.title.isNotBlank()) {
                                            next = next.updateField(MetadataFieldKey.TITLE, activeQuickMatch.title)
                                        }
                                        if (next.artist.isBlank() && activeQuickMatch.artist.isNotBlank()) {
                                            next = next.updateField(MetadataFieldKey.ARTIST, activeQuickMatch.artist)
                                        }
                                        if (next.album.isBlank() && activeQuickMatch.album.isNotBlank()) {
                                            next = next.updateField(MetadataFieldKey.ALBUM, activeQuickMatch.album)
                                        }
                                        if (next.albumArtist.isBlank() && !activeQuickMatch.albumArtist.isNullOrBlank()) {
                                            next = next.updateField(MetadataFieldKey.ALBUM_ARTIST, activeQuickMatch.albumArtist)
                                        }
                                        if (next.year.isBlank() && activeQuickMatch.year != null && activeQuickMatch.year > 0) {
                                            next = next.updateField(MetadataFieldKey.YEAR, activeQuickMatch.year.toString())
                                        }
                                        if (next.trackNumber.isBlank() && activeQuickMatch.trackNumber != null && activeQuickMatch.trackNumber > 0) {
                                            next = next.updateField(MetadataFieldKey.TRACK_NUMBER, activeQuickMatch.trackNumber.toString())
                                        }
                                        if (next.trackTotal.isBlank() && activeQuickMatch.trackTotal != null && activeQuickMatch.trackTotal > 0) {
                                            next = next.updateField(MetadataFieldKey.TRACK_TOTAL, activeQuickMatch.trackTotal.toString())
                                        }
                                        if (next.discNumber.isBlank() && activeQuickMatch.discNumber != null && activeQuickMatch.discNumber > 0) {
                                            next = next.updateField(MetadataFieldKey.DISC_NUMBER, activeQuickMatch.discNumber.toString())
                                        }
                                        if (next.discTotal.isBlank() && activeQuickMatch.discTotal != null && activeQuickMatch.discTotal > 0) {
                                            next = next.updateField(MetadataFieldKey.DISC_TOTAL, activeQuickMatch.discTotal.toString())
                                        }
                                        if (next.genre.isBlank() && !activeQuickMatch.genre.isNullOrBlank()) {
                                            next = next.updateField(MetadataFieldKey.GENRE, activeQuickMatch.genre)
                                        }
                                        draft = next
                                        val bestCover = activeQuickMatch.coverCandidates.firstOrNull { it.isBest }
                                            ?: activeQuickMatch.coverCandidates.firstOrNull()
                                        if (!baselineTags.hasFrontCover && bestCover != null && onlineOrchestrator != null) {
                                            scope.launch {
                                                onlineOrchestrator.downloadAndProcessCover(bestCover).onSuccess { setCover ->
                                                    draft = draft.updateCover(setCover)
                                                }
                                            }
                                        }
                                        quickMatchDismissed = true
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accent,
                                        contentColor = palette.onAccent
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("metadata_smart_quick_match_apply_button")
                                ) {
                                    Text(
                                        text = strings.onlineSmartApplyButton,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { quickMatchDismissed = true },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.cancelAction,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    SingleTrackCoverSectionCard(
                        initialTags = baselineTags,
                        coverChange = draft.coverChange,
                        isCoverDirty = draft.isFieldDirty(MetadataFieldKey.COVER),
                        palette = palette,
                        strings = strings,
                        onPickFromGallery = { imagePickerLauncher.launch("image/*") },
                        onRemoveCover = { draft = draft.updateCover(CoverChange.Remove) },
                        onRevertCover = { draft = draft.revertField(MetadataFieldKey.COVER) },
                        onFetchOnline = if (onlineOrchestrator != null) {
                            { requestOpenOnlineLookup(true) }
                        } else null
                    )

                    MetadataEditableFieldWithCurrentInFile(
                        fieldKey = MetadataFieldKey.TITLE,
                        label = strings.tagFieldTitle,
                        value = draft.title,
                        currentInFileText = strings.tagCurrentlyInFileLabel(
                            draft.currentInFileDisplay(MetadataFieldKey.TITLE, strings.tagEmptyValueLabel)
                        ),
                        isDirty = draft.isFieldDirty(MetadataFieldKey.TITLE),
                        warningText = if (draft.isTitleEmptyWarning) strings.tagEmptyTitleWarning else null,
                        isError = false,
                        palette = palette,
                        strings = strings,
                        onValueChange = { draft = draft.updateField(MetadataFieldKey.TITLE, it) },
                        onRevert = { draft = draft.revertField(MetadataFieldKey.TITLE) }
                    )

                    MetadataEditableFieldWithCurrentInFile(
                        fieldKey = MetadataFieldKey.ARTIST,
                        label = strings.tagFieldArtist,
                        value = draft.artist,
                        currentInFileText = strings.tagCurrentlyInFileLabel(
                            draft.currentInFileDisplay(MetadataFieldKey.ARTIST, strings.tagEmptyValueLabel)
                        ),
                        isDirty = draft.isFieldDirty(MetadataFieldKey.ARTIST),
                        palette = palette,
                        strings = strings,
                        onValueChange = { draft = draft.updateField(MetadataFieldKey.ARTIST, it) },
                        onRevert = { draft = draft.revertField(MetadataFieldKey.ARTIST) }
                    )

                    MetadataEditableFieldWithCurrentInFile(
                        fieldKey = MetadataFieldKey.ALBUM,
                        label = strings.tagFieldAlbum,
                        value = draft.album,
                        currentInFileText = strings.tagCurrentlyInFileLabel(
                            draft.currentInFileDisplay(MetadataFieldKey.ALBUM, strings.tagEmptyValueLabel)
                        ),
                        isDirty = draft.isFieldDirty(MetadataFieldKey.ALBUM),
                        palette = palette,
                        strings = strings,
                        onValueChange = { draft = draft.updateField(MetadataFieldKey.ALBUM, it) },
                        onRevert = { draft = draft.revertField(MetadataFieldKey.ALBUM) }
                    )

                    MetadataEditableFieldWithCurrentInFile(
                        fieldKey = MetadataFieldKey.ALBUM_ARTIST,
                        label = strings.tagFieldAlbumArtist,
                        value = draft.albumArtist,
                        currentInFileText = strings.tagCurrentlyInFileLabel(
                            draft.currentInFileDisplay(MetadataFieldKey.ALBUM_ARTIST, strings.tagEmptyValueLabel)
                        ),
                        isDirty = draft.isFieldDirty(MetadataFieldKey.ALBUM_ARTIST),
                        palette = palette,
                        strings = strings,
                        onValueChange = { draft = draft.updateField(MetadataFieldKey.ALBUM_ARTIST, it) },
                        onRevert = { draft = draft.revertField(MetadataFieldKey.ALBUM_ARTIST) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            MetadataEditableFieldWithCurrentInFile(
                                fieldKey = MetadataFieldKey.YEAR,
                                label = strings.tagFieldYear,
                                value = draft.year,
                                currentInFileText = strings.tagCurrentlyInFileLabel(
                                    draft.currentInFileDisplay(MetadataFieldKey.YEAR, strings.tagEmptyValueLabel)
                                ),
                                isDirty = draft.isFieldDirty(MetadataFieldKey.YEAR),
                                warningText = if (!draft.isYearValid) strings.tagInvalidYearWarning else null,
                                isError = !draft.isYearValid,
                                keyboardType = KeyboardType.Number,
                                palette = palette,
                                strings = strings,
                                onValueChange = { draft = draft.updateField(MetadataFieldKey.YEAR, it) },
                                onRevert = { draft = draft.revertField(MetadataFieldKey.YEAR) }
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            MetadataEditableFieldWithCurrentInFile(
                                fieldKey = MetadataFieldKey.GENRE,
                                label = strings.tagFieldGenre,
                                value = draft.genre,
                                currentInFileText = strings.tagCurrentlyInFileLabel(
                                    draft.currentInFileDisplay(MetadataFieldKey.GENRE, strings.tagEmptyValueLabel)
                                ),
                                isDirty = draft.isFieldDirty(MetadataFieldKey.GENRE),
                                palette = palette,
                                strings = strings,
                                onValueChange = { draft = draft.updateField(MetadataFieldKey.GENRE, it) },
                                onRevert = { draft = draft.revertField(MetadataFieldKey.GENRE) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            MetadataEditableFieldWithCurrentInFile(
                                fieldKey = MetadataFieldKey.TRACK_NUMBER,
                                label = strings.tagFieldTrackNumber,
                                value = draft.trackNumber,
                                currentInFileText = strings.tagCurrentlyInFileLabel(
                                    draft.currentInFileDisplay(MetadataFieldKey.TRACK_NUMBER, strings.tagEmptyValueLabel)
                                ),
                                isDirty = draft.isFieldDirty(MetadataFieldKey.TRACK_NUMBER),
                                keyboardType = KeyboardType.Number,
                                palette = palette,
                                strings = strings,
                                onValueChange = { draft = draft.updateField(MetadataFieldKey.TRACK_NUMBER, it) },
                                onRevert = { draft = draft.revertField(MetadataFieldKey.TRACK_NUMBER) }
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            MetadataEditableFieldWithCurrentInFile(
                                fieldKey = MetadataFieldKey.TRACK_TOTAL,
                                label = strings.tagFieldTrackTotal,
                                value = draft.trackTotal,
                                currentInFileText = strings.tagCurrentlyInFileLabel(
                                    draft.currentInFileDisplay(MetadataFieldKey.TRACK_TOTAL, strings.tagEmptyValueLabel)
                                ),
                                isDirty = draft.isFieldDirty(MetadataFieldKey.TRACK_TOTAL),
                                keyboardType = KeyboardType.Number,
                                palette = palette,
                                strings = strings,
                                onValueChange = { draft = draft.updateField(MetadataFieldKey.TRACK_TOTAL, it) },
                                onRevert = { draft = draft.revertField(MetadataFieldKey.TRACK_TOTAL) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            MetadataEditableFieldWithCurrentInFile(
                                fieldKey = MetadataFieldKey.DISC_NUMBER,
                                label = strings.tagFieldDiscNumber,
                                value = draft.discNumber,
                                currentInFileText = strings.tagCurrentlyInFileLabel(
                                    draft.currentInFileDisplay(MetadataFieldKey.DISC_NUMBER, strings.tagEmptyValueLabel)
                                ),
                                isDirty = draft.isFieldDirty(MetadataFieldKey.DISC_NUMBER),
                                keyboardType = KeyboardType.Number,
                                palette = palette,
                                strings = strings,
                                onValueChange = { draft = draft.updateField(MetadataFieldKey.DISC_NUMBER, it) },
                                onRevert = { draft = draft.revertField(MetadataFieldKey.DISC_NUMBER) }
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            MetadataEditableFieldWithCurrentInFile(
                                fieldKey = MetadataFieldKey.DISC_TOTAL,
                                label = strings.tagFieldDiscTotal,
                                value = draft.discTotal,
                                currentInFileText = strings.tagCurrentlyInFileLabel(
                                    draft.currentInFileDisplay(MetadataFieldKey.DISC_TOTAL, strings.tagEmptyValueLabel)
                                ),
                                isDirty = draft.isFieldDirty(MetadataFieldKey.DISC_TOTAL),
                                keyboardType = KeyboardType.Number,
                                palette = palette,
                                strings = strings,
                                onValueChange = { draft = draft.updateField(MetadataFieldKey.DISC_TOTAL, it) },
                                onRevert = { draft = draft.revertField(MetadataFieldKey.DISC_TOTAL) }
                            )
                        }
                    }

                    MetadataEditableFieldWithCurrentInFile(
                        fieldKey = MetadataFieldKey.COMPOSER,
                        label = strings.tagFieldComposer,
                        value = draft.composer,
                        currentInFileText = strings.tagCurrentlyInFileLabel(
                            draft.currentInFileDisplay(MetadataFieldKey.COMPOSER, strings.tagEmptyValueLabel)
                        ),
                        isDirty = draft.isFieldDirty(MetadataFieldKey.COMPOSER),
                        palette = palette,
                        strings = strings,
                        onValueChange = { draft = draft.updateField(MetadataFieldKey.COMPOSER, it) },
                        onRevert = { draft = draft.revertField(MetadataFieldKey.COMPOSER) }
                    )

                    MetadataEditableFieldWithCurrentInFile(
                        fieldKey = MetadataFieldKey.COMMENT,
                        label = strings.tagFieldComment,
                        value = draft.comment,
                        currentInFileText = strings.tagCurrentlyInFileLabel(
                            draft.currentInFileDisplay(MetadataFieldKey.COMMENT, strings.tagEmptyValueLabel)
                        ),
                        isDirty = draft.isFieldDirty(MetadataFieldKey.COMMENT),
                        singleLine = false,
                        minLines = 2,
                        palette = palette,
                        strings = strings,
                        onValueChange = { draft = draft.updateField(MetadataFieldKey.COMMENT, it) },
                        onRevert = { draft = draft.revertField(MetadataFieldKey.COMMENT) }
                    )

                    MetadataEditableFieldWithCurrentInFile(
                        fieldKey = MetadataFieldKey.LYRICS,
                        label = strings.tagFieldLyrics,
                        value = draft.lyrics,
                        currentInFileText = strings.tagCurrentlyInFileLabel(
                            draft.currentInFileDisplay(MetadataFieldKey.LYRICS, strings.tagEmptyValueLabel)
                        ),
                        isDirty = draft.isFieldDirty(MetadataFieldKey.LYRICS),
                        singleLine = false,
                        minLines = 4,
                        palette = palette,
                        strings = strings,
                        onValueChange = { draft = draft.updateField(MetadataFieldKey.LYRICS, it) },
                        onRevert = { draft = draft.revertField(MetadataFieldKey.LYRICS) }
                    )

                    Spacer(modifier = Modifier.height(28.dp))
                }
            }
        }
    }

    if (showClearFieldsConfirmDialog) {
        val clearedNames = remember(draft.clearedNonEmptyFieldKeys, strings) {
            draft.clearedNonEmptyFieldKeys.joinToString(", ") { key ->
                fieldKeyDisplayName(key, strings)
            }
        }
        AlertDialog(
            onDismissRequest = { showClearFieldsConfirmDialog = false },
            containerColor = palette.surfaceElevated,
            title = {
                Text(text = strings.tagClearFieldsConfirmTitle, color = palette.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(text = strings.tagClearFieldsConfirmMessage(clearedNames), color = palette.textSecondary)
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearFieldsConfirmDialog = false
                        executeSave()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                ) {
                    Text(strings.tagSaveAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearFieldsConfirmDialog = false }) {
                    Text(strings.cancelAction, color = palette.textSecondary)
                }
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = palette.surfaceElevated,
            title = {
                Text(text = strings.tagDiscardUnsavedTitle, color = palette.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(text = strings.tagDiscardUnsavedMessage, color = palette.textSecondary)
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardDialog = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.danger, contentColor = Color.White)
                ) {
                    Text(strings.tagDiscardConfirmAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(strings.cancelAction, color = palette.textSecondary)
                }
            }
        )
    }

    if (showOnlineConsentDialog) {
        OnlineMetadataConsentDialog(
            onAllow = {
                showOnlineConsentDialog = false
                onGrantOnlineConsent()
                showOnlineLookupDialog = true
            },
            onDismiss = { showOnlineConsentDialog = false }
        )
    }

    if (showOnlineLookupDialog && onlineOrchestrator != null) {
        OnlineTrackLookupDialog(
            currentDraft = draft,
            durationMs = track.durationMs,
            orchestrator = onlineOrchestrator,
            isOnlineLookupEnabled = onlineLookupEnabled,
            initialCoverSectionFocus = onlineLookupInitialCoverFocus,
            onApplyDraft = { updatedDraft ->
                draft = updatedDraft
                quickMatchDismissed = true
            },
            onDismiss = { showOnlineLookupDialog = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MetadataEditableFieldWithCurrentInFile(
    fieldKey: MetadataFieldKey,
    label: String,
    value: String,
    currentInFileText: String,
    isDirty: Boolean,
    warningText: String? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    palette: AppColorPalette,
    strings: AppStrings,
    onValueChange: (String) -> Unit,
    onRevert: () -> Unit
) {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoViewRequester),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = {
                    Text(
                        text = label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = singleLine,
                minLines = minLines,
                maxLines = if (singleLine) 1 else 8,
                isError = isError,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = if (isError) palette.danger else palette.accent,
                    unfocusedBorderColor = when {
                        isError -> palette.danger
                        isDirty -> palette.accent.copy(alpha = 0.85f)
                        else -> palette.glassBorder
                    },
                    focusedContainerColor = if (isDirty) palette.accent.copy(alpha = 0.06f) else palette.surfaceContainer,
                    unfocusedContainerColor = if (isDirty) palette.accent.copy(alpha = 0.06f) else palette.surfaceContainer,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    focusedLabelColor = if (isError) palette.danger else palette.accent,
                    unfocusedLabelColor = if (isDirty) palette.accent else palette.textSecondary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .onFocusEvent { st ->
                        if (st.isFocused) {
                            scope.launch {
                                delay(120)
                                bringIntoViewRequester.bringIntoView()
                            }
                        }
                    }
                    .testTag("metadata_input_${fieldKey.name}")
            )

            if (isDirty) {
                IconButton(
                    onClick = onRevert,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accent.copy(alpha = 0.14f))
                        .testTag("metadata_revert_${fieldKey.name}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = strings.tagRevertFieldAction,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Text(
            text = currentInFileText,
            fontSize = 12.sp,
            color = palette.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(start = 4.dp)
                .testTag("metadata_current_in_file_${fieldKey.name}")
        )

        if (!warningText.isNullOrBlank()) {
            Row(
                modifier = Modifier.padding(start = 4.dp, top = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = if (isError) palette.danger else palette.warning,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = warningText,
                    fontSize = 11.sp,
                    color = if (isError) palette.danger else palette.warning
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SingleTrackCoverSectionCard(
    initialTags: TrackTags,
    coverChange: CoverChange,
    isCoverDirty: Boolean,
    palette: AppColorPalette,
    strings: AppStrings,
    onPickFromGallery: () -> Unit,
    onRemoveCover: () -> Unit,
    onRevertCover: () -> Unit,
    onFetchOnline: (() -> Unit)? = null
) {
    val initialDimensionsLabel = remember(initialTags, strings) {
        if (initialTags.hasFrontCover) {
            val fmt = when {
                initialTags.coverMimeType?.contains("png", ignoreCase = true) == true -> "PNG"
                initialTags.coverMimeType?.contains("webp", ignoreCase = true) == true -> "WEBP"
                else -> "JPEG"
            }
            val w = initialTags.coverWidth ?: 0
            val h = initialTags.coverHeight ?: 0
            if (w > 0 && h > 0) {
                strings.tagCoverDimensionsFormat(w, h, fmt)
            } else {
                fmt
            }
        } else {
            strings.tagCoverNoEmbeddedLabel
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (isCoverDirty) palette.accent.copy(alpha = 0.06f) else palette.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (isCoverDirty) palette.accent.copy(alpha = 0.8f) else palette.glassBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.tagFieldCover,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                if (isCoverDirty) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = strings.tagCoverBeforeAfterLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent
                        )
                        IconButton(
                            onClick = onRevertCover,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.accent.copy(alpha = 0.14f))
                                .testTag("metadata_revert_COVER")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = strings.tagRevertFieldAction,
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EmbeddedOrUriCoverThumbnail(
                        coverBytes = initialTags.coverBytes,
                        fallbackUri = null,
                        sizeDp = if (isCoverDirty) 64 else 80,
                        cornerDp = 12,
                        palette = palette
                    )

                    if (isCoverDirty) {
                        Text(
                            text = "→",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent
                        )
                        val afterBytes = (coverChange as? CoverChange.Set)?.bytes
                        EmbeddedOrUriCoverThumbnail(
                            coverBytes = afterBytes,
                            fallbackUri = null,
                            sizeDp = 64,
                            cornerDp = 12,
                            palette = palette
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickFromGallery,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("metadata_cover_replace_gallery_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = strings.tagCoverReplaceFromGalleryAction,
                                fontSize = 12.sp,
                                color = palette.textPrimary,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = onRemoveCover,
                            enabled = initialTags.hasFrontCover || coverChange is CoverChange.Set,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.glassBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("metadata_cover_remove_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = palette.danger,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.tagCoverDeleteAction,
                                fontSize = 12.sp,
                                color = palette.textPrimary,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = { onFetchOnline?.invoke() },
                            enabled = onFetchOnline != null,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (onFetchOnline != null) palette.accent.copy(alpha = 0.6f) else palette.glassBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("metadata_cover_fetch_online_stub")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                tint = if (onFetchOnline != null) palette.accent else palette.textTertiary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.onlineLookupSheetTitle,
                                fontSize = 12.sp,
                                color = if (onFetchOnline != null) palette.textPrimary else palette.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Text(
                text = strings.tagCurrentlyInFileLabel(initialDimensionsLabel),
                fontSize = 12.sp,
                color = palette.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (coverChange is CoverChange.Set && coverChange.isLargeSourceWarning) {
                Text(
                    text = strings.tagCoverLargeWarning,
                    fontSize = 11.sp,
                    color = palette.warning
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlbumCoverAndArtistDialog(
    albumTitle: String = "",
    targetTracks: List<AudioTrack>,
    summary: MultiTrackTagSummary,
    isSaving: Boolean,
    progressCompleted: Int,
    progressTotal: Int,
    onlineOrchestrator: OnlineMetadataOrchestrator? = null,
    onlineConsentGranted: Boolean = false,
    onlineLookupEnabled: Boolean = true,
    onGrantOnlineConsent: () -> Unit = {},
    onConfirmWrite: (TagChanges, List<ReleaseTrackAlignmentItem>) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var draft by remember(summary) {
        mutableStateOf(AlbumCoverAndArtistEditDraft(summary = summary))
    }
    var pendingReleaseAlignments by remember(summary) {
        mutableStateOf<List<ReleaseTrackAlignmentItem>>(emptyList())
    }
    var showOnlineConsentDialog by rememberSaveable { mutableStateOf(false) }
    var showOnlineAlbumLookupDialog by rememberSaveable { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val processed = CoverArtProcessor.processFromUri(context, uri)
                if (processed != null) {
                    draft = draft.updateCover(processed)
                }
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .widthIn(max = 640.dp)
                .testTag("album_cover_and_artist_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.glassBorder)
        ) {
            val dialogScrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalFadingEdge(dialogScrollState, topEdgeHeight = 14.dp, bottomEdgeHeight = 14.dp)
                    .verticalScroll(dialogScrollState)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.albumCoverAndArtistSheetTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        enabled = !isSaving
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.cancelAction,
                            tint = palette.textSecondary
                        )
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (draft.isCoverDirty) palette.accent.copy(alpha = 0.06f) else palette.surfaceContainer,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (draft.isCoverDirty) palette.accent.copy(alpha = 0.8f) else palette.glassBorder
                    )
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
                                text = strings.tagFieldCover,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            if (draft.isCoverDirty) {
                                IconButton(
                                    onClick = { draft = draft.revertCover() },
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.accent.copy(alpha = 0.14f))
                                        .testTag("metadata_b3_revert_cover")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = strings.tagRevertFieldAction,
                                        tint = palette.accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val currentBytes = when (val c = draft.coverChange) {
                                is CoverChange.Set -> c.bytes
                                is CoverChange.Remove -> null
                                is CoverChange.Keep -> summary.coverBytes.valueOrNull()
                            }
                            EmbeddedOrUriCoverThumbnail(
                                coverBytes = currentBytes,
                                fallbackUri = null,
                                sizeDp = 64,
                                cornerDp = 12,
                                palette = palette
                            )

                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { imagePickerLauncher.launch("image/*") },
                                    enabled = !isSaving,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("metadata_b3_cover_gallery_button")
                                ) {
                                    Text(strings.tagCoverReplaceFromGalleryAction, fontSize = 12.sp, color = palette.textPrimary)
                                }
                                OutlinedButton(
                                    onClick = { draft = draft.updateCover(CoverChange.Remove) },
                                    enabled = !isSaving,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("metadata_b3_cover_remove_button")
                                ) {
                                    Text(strings.tagCoverDeleteAction, fontSize = 12.sp, color = palette.danger)
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (!onlineConsentGranted) {
                                            showOnlineConsentDialog = true
                                        } else {
                                            showOnlineAlbumLookupDialog = true
                                        }
                                    },
                                    enabled = !isSaving && onlineOrchestrator != null,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (onlineOrchestrator != null) palette.accent.copy(alpha = 0.6f) else palette.glassBorder
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("metadata_b3_cover_online_stub")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDownload,
                                        contentDescription = null,
                                        tint = if (onlineOrchestrator != null) palette.accent else palette.textTertiary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = strings.onlineLookupSheetTitle,
                                        fontSize = 12.sp,
                                        color = if (onlineOrchestrator != null) palette.textPrimary else palette.textTertiary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (draft.isArtistDirty) palette.accent.copy(alpha = 0.06f) else palette.surfaceContainer,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (draft.isArtistDirty) palette.accent.copy(alpha = 0.8f) else palette.glassBorder
                    )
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
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = draft.artistInput,
                                onValueChange = { draft = draft.updateArtist(it) },
                                enabled = !isSaving,
                                label = { Text(strings.tagFieldArtist) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.accent,
                                    unfocusedBorderColor = if (draft.isArtistDirty) palette.accent else palette.glassBorder,
                                    focusedTextColor = palette.textPrimary,
                                    unfocusedTextColor = palette.textPrimary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("metadata_b3_artist_input")
                            )

                            if (draft.isArtistDirty) {
                                IconButton(
                                    onClick = { draft = draft.revertArtist() },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.accent.copy(alpha = 0.14f))
                                        .testTag("metadata_b3_revert_artist")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = strings.tagRevertFieldAction,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = strings.tagCurrentlyInFilesLabel(
                                draft.currentInFilesArtistDisplay(
                                    emptyLabel = strings.tagEmptyValueLabel,
                                    mixedLabel = strings.tagMixedValuesShort
                                )
                            ),
                            fontSize = 12.sp,
                            color = palette.textTertiary,
                            modifier = Modifier.testTag("metadata_b3_current_in_files_artist")
                        )

                        HorizontalDivider(color = palette.divider)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = strings.tagAlsoReplaceTrackArtistToggle,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textPrimary
                                )
                                if (draft.alsoReplaceTrackArtist) {
                                    Text(
                                        text = strings.tagAlsoReplaceTrackArtistWarning,
                                        fontSize = 11.sp,
                                        color = palette.warning
                                    )
                                }
                            }
                            Switch(
                                checked = draft.alsoReplaceTrackArtist,
                                onCheckedChange = { draft = draft.toggleAlsoReplaceTrackArtist(it) },
                                enabled = !isSaving,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onAccent,
                                    checkedTrackColor = palette.accent
                                ),
                                modifier = Modifier.testTag("metadata_b3_also_replace_track_artist_switch")
                            )
                        }
                    }
                }

                Text(
                    text = strings.tagWillModifyFilesSummary(targetTracks.size),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary,
                    modifier = Modifier.testTag("metadata_b3_will_modify_summary")
                )

                if (isSaving && progressTotal > 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.tagBatchProgressMessage(progressCompleted, progressTotal),
                            fontSize = 12.sp,
                            color = palette.accent
                        )
                        LinearProgressIndicator(
                            progress = {
                                (progressCompleted.toFloat() / progressTotal.coerceAtLeast(1)).coerceIn(0f, 1f)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            color = palette.accent
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { if (!isSaving) onDismiss() },
                        enabled = !isSaving
                    ) {
                        Text(strings.cancelAction, color = palette.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val changes = draft.buildTagChanges()
                            if (changes.hasAnyChange() || pendingReleaseAlignments.isNotEmpty()) {
                                onConfirmWrite(changes, pendingReleaseAlignments)
                            }
                        },
                        enabled = (draft.hasChanges || pendingReleaseAlignments.isNotEmpty()) && !isSaving && targetTracks.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier.testTag("metadata_b3_save_button")
                    ) {
                        Text(strings.tagSaveAction, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showOnlineConsentDialog) {
        OnlineMetadataConsentDialog(
            onAllow = {
                showOnlineConsentDialog = false
                onGrantOnlineConsent()
                showOnlineAlbumLookupDialog = true
            },
            onDismiss = { showOnlineConsentDialog = false }
        )
    }

    if (showOnlineAlbumLookupDialog && onlineOrchestrator != null) {
        val effectiveAlbumTitle = remember(albumTitle, summary, targetTracks) {
            albumTitle.takeIf { it.isNotBlank() }
                ?: summary.album.valueOrNull()
                ?: targetTracks.firstOrNull()?.displayAlbum.orEmpty()
        }
        OnlineAlbumLookupDialog(
            albumTitle = effectiveAlbumTitle,
            currentDraft = draft,
            localAlbumTracks = targetTracks,
            orchestrator = onlineOrchestrator,
            isOnlineLookupEnabled = onlineLookupEnabled,
            onApplyAlbumAndOptionalTracks = { updatedDraft, alignments ->
                draft = updatedDraft
                pendingReleaseAlignments = alignments
            },
            onDismiss = { showOnlineAlbumLookupDialog = false }
        )
    }
}

@Composable
private fun AutoNumberPreviewDialog(
    previewItems: List<AutoNumberPreviewItem>,
    isSaving: Boolean,
    palette: AppColorPalette,
    strings: AppStrings,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = palette.surfaceElevated,
        title = {
            Text(
                text = strings.tagAutoNumberConfirmTitle,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            val previewScrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalFadingEdge(previewScrollState, topEdgeHeight = 14.dp, bottomEdgeHeight = 14.dp)
                    .verticalScroll(previewScrollState),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.tagAutoNumberConfirmMessage(previewItems.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                HorizontalDivider(color = palette.divider)
                previewItems.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = item.currentTags?.title?.takeIf { it.isNotBlank() } ?: item.track.displayTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        Text(
                            text = "${item.previousFormatted} → ${item.newFormatted}",
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (item.hasChange) FontWeight.Bold else FontWeight.Normal,
                            color = if (item.hasChange) palette.accent else palette.textTertiary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isSaving && previewItems.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier.testTag("metadata_auto_number_confirm_button")
            ) {
                Text(strings.tagSaveAction)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving
            ) {
                Text(strings.cancelAction, color = palette.textSecondary)
            }
        }
    )
}

@Composable
private fun MetadataUndoBanner(
    palette: AppColorPalette,
    strings: AppStrings,
    onUndo: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        color = palette.surfaceElevated,
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = strings.tagUndoWriteBannerText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onUndo,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.testTag("metadata_undo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = strings.tagUndoAction,
                    color = palette.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun EmbeddedOrUriCoverThumbnail(
    coverBytes: ByteArray?,
    fallbackUri: String?,
    sizeDp: Int,
    cornerDp: Int,
    palette: AppColorPalette
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val targetPx = remember(sizeDp, density) { (sizeDp * density.density * 2f).toInt().coerceAtLeast(128) }
    val decodedBitmap = remember(coverBytes, targetPx) {
        if (coverBytes != null && coverBytes.isNotEmpty()) {
            try {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(coverBytes, 0, coverBytes.size, boundsOpts)
                var inSample = 1
                val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
                while (maxDim > 0 && (maxDim / (inSample * 2)) >= targetPx) {
                    inSample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = inSample }
                BitmapFactory.decodeByteArray(coverBytes, 0, coverBytes.size, decodeOpts)?.asImageBitmap()
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
    }

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(cornerDp.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.glassBorder, RoundedCornerShape(cornerDp.dp)),
        contentAlignment = Alignment.Center
    ) {
        when {
            decodedBitmap != null -> {
                Image(
                    bitmap = decodedBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            !fallbackUri.isNullOrBlank() -> {
                AsyncImage(
                    model = fallbackUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = palette.textTertiary,
                    modifier = Modifier.size((sizeDp * 0.45f).dp)
                )
            }
        }
    }
}

private fun fieldKeyDisplayName(key: MetadataFieldKey, strings: AppStrings): String = when (key) {
    MetadataFieldKey.TITLE -> strings.tagFieldTitle
    MetadataFieldKey.ARTIST -> strings.tagFieldArtist
    MetadataFieldKey.ALBUM -> strings.tagFieldAlbum
    MetadataFieldKey.ALBUM_ARTIST -> strings.tagFieldAlbumArtist
    MetadataFieldKey.YEAR -> strings.tagFieldYear
    MetadataFieldKey.TRACK_NUMBER -> strings.tagFieldTrackNumber
    MetadataFieldKey.TRACK_TOTAL -> strings.tagFieldTrackTotal
    MetadataFieldKey.DISC_NUMBER -> strings.tagFieldDiscNumber
    MetadataFieldKey.DISC_TOTAL -> strings.tagFieldDiscTotal
    MetadataFieldKey.GENRE -> strings.tagFieldGenre
    MetadataFieldKey.COMPOSER -> strings.tagFieldComposer
    MetadataFieldKey.COMMENT -> strings.tagFieldComment
    MetadataFieldKey.LYRICS -> strings.tagFieldLyrics
    MetadataFieldKey.COVER -> strings.tagFieldCover
}
