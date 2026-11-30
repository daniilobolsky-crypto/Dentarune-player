package com.dentarune.player.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.util.lerp
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import coil.compose.AsyncImage
import com.dentarune.player.data.model.Album
import com.dentarune.player.data.model.AlbumSortField
import com.dentarune.player.data.model.AppThemeMode
import com.dentarune.player.data.model.Artist
import com.dentarune.player.data.model.ArtistSortField
import com.dentarune.player.data.model.AudioFolder
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.ContinueExhaustedAction
import com.dentarune.player.data.model.ContinueMatchStrategy
import com.dentarune.player.data.model.Playlist
import com.dentarune.player.data.model.PlaylistSortField
import com.dentarune.player.data.model.SortOrder
import com.dentarune.player.data.model.SortScheme
import com.dentarune.player.data.model.TrackSortField
import com.dentarune.player.data.model.sortedForAlbum
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.dentarune.player.ui.components.AddToPlaylistSheet
import com.dentarune.player.ui.components.AppLaunchOverlay
import com.dentarune.player.ui.components.MotionSpecs
import com.dentarune.player.ui.components.SpringPopupContent
import com.dentarune.player.ui.components.appEntryAnimation
import com.dentarune.player.ui.components.AlbumGridItem
import com.dentarune.player.ui.components.AlbumListItem
import com.dentarune.player.ui.components.ArtistGridItem
import com.dentarune.player.ui.components.ArtistListItem
import com.dentarune.player.ui.components.ArtistPhotoPickerSheet
import com.dentarune.player.ui.components.CreatePlaylistSheet
import com.dentarune.player.ui.components.ExpandedGridRowPairBlock
import com.dentarune.player.ui.components.FirstLaunchLanguageDialog
import com.dentarune.player.ui.components.FullscreenPlayer
import com.dentarune.player.ui.components.InlineCardLayoutMode
import com.dentarune.player.ui.components.InlineExpandedSquareCard
import com.dentarune.player.ui.components.computePackedGridLayout
import com.dentarune.player.ui.components.LanCastSheet
import com.dentarune.player.ui.components.LanListenTogetherSheet
import com.dentarune.player.ui.components.LanOrCastModeChooserDialog
import com.dentarune.player.ui.components.ListeningStatsScreen
import com.dentarune.player.ui.components.LocalLyricsSyncActions
import com.dentarune.player.ui.components.LyricsAlternativesSheet
import com.dentarune.player.ui.components.LyricsSyncActions
import com.dentarune.player.ui.components.LyricsSyncEditorScreen
import com.dentarune.player.ui.components.MetadataEditorScreen
import com.dentarune.player.ui.components.MediaInfoScreen
import com.dentarune.player.ui.components.MiniPlayer
import com.dentarune.player.ui.components.OneUIHeader
import com.dentarune.player.ui.components.OneUINotificationBanner
import com.dentarune.player.ui.components.OneUITabRow
import com.dentarune.player.ui.components.PlaylistGridItem
import com.dentarune.player.ui.components.PlaylistListItem
import com.dentarune.player.ui.components.QueueBottomSheet
import com.dentarune.player.ui.components.SettingsScreen
import com.dentarune.player.ui.components.TrackGridItem
import com.dentarune.player.ui.components.TrackListItem
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.dentarune.player.ui.components.LandscapeLibrarySidebar
import com.dentarune.player.ui.components.bounceClick
import com.dentarune.player.ui.components.horizontalFadingEdges
import com.dentarune.player.ui.components.oneUiDrillDownTransition
import com.dentarune.player.ui.components.oneUiLandscapePaneTransition
import com.dentarune.player.ui.components.oneUiLandscapeTabTransition
import com.dentarune.player.ui.components.safeHorizontalSystemPadding
import com.dentarune.player.ui.components.safeTopBarPadding
import com.dentarune.player.ui.components.staggeredMenuEntry
import com.dentarune.player.ui.components.verticalFadingEdge
import com.dentarune.player.ui.glow.ExtractedGlowColors
import com.dentarune.player.ui.glow.rememberAmbientGlow
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.i18n.stringsForLanguage
import com.dentarune.player.ui.layout.LANDSCAPE_SIDEBAR_START_PADDING
import com.dentarune.player.ui.layout.LocalLayoutProfile
import com.dentarune.player.ui.layout.calculateLandscapeMiniPillWidth
import com.dentarune.player.ui.layout.calculateLandscapeSidebarOuterWidth
import com.dentarune.player.ui.layout.calculateLayoutProfile
import com.dentarune.player.ui.theme.AmoledBlack
import com.dentarune.player.ui.theme.AmoledTextPrimary
import com.dentarune.player.ui.theme.AmoledTextSecondary
import com.dentarune.player.ui.theme.AmoledTextTertiary
import com.dentarune.player.ui.theme.AppTheme
import com.dentarune.player.ui.theme.computeCoverThemeGradient
import com.dentarune.player.ui.viewmodel.DetailOpenMode
import com.dentarune.player.ui.viewmodel.MainTab
import com.dentarune.player.ui.viewmodel.MusicPlayerViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Stable
class CollapsingHeaderState(
    private val coroutineScope: CoroutineScope
) {
    var heightPx by mutableFloatStateOf(0f)
    var offsetPx by mutableFloatStateOf(0f)

    val fraction: Float
        get() = if (heightPx > 0f) (1f + offsetPx / heightPx).coerceIn(0f, 1f) else 1f

    var lastFlingVelocityY: Float = 0f

    private var animationJob: Job? = null

    fun cancelAnimation() {
        animationJob?.cancel()
        animationJob = null
    }

    fun snapTo(target: Float) {
        cancelAnimation()
        offsetPx = if (heightPx > 0f) target.coerceIn(-heightPx, 0f) else 0f
    }

    fun animateTo(
        target: Float,
        animationSpec: AnimationSpec<Float> = tween(durationMillis = 200, easing = FastOutSlowInEasing)
    ) {
        cancelAnimation()
        val clampedTarget = if (heightPx > 0f) target.coerceIn(-heightPx, 0f) else 0f
        if (offsetPx == clampedTarget) return

        animationJob = coroutineScope.launch {
            try {
                animate(
                    initialValue = offsetPx,
                    targetValue = clampedTarget,
                    animationSpec = animationSpec
                ) { value, _ ->
                    offsetPx = value
                }
            } finally {
                animationJob = null
            }
        }
    }

    fun expand(
        animationSpec: AnimationSpec<Float> = tween(durationMillis = 200, easing = FastOutSlowInEasing)
    ) {
        animateTo(0f, animationSpec)
    }

    fun settle() {
        if (heightPx <= 0f) return
        val target = when {
            lastFlingVelocityY > 300f -> 0f
            lastFlingVelocityY < -300f -> -heightPx
            fraction >= 0.5f -> 0f
            else -> -heightPx
        }
        animateTo(target)
    }
}

@Composable
fun rememberCollapsingHeaderState(
    coroutineScope: CoroutineScope = rememberCoroutineScope()
): CollapsingHeaderState {
    return remember(coroutineScope) { CollapsingHeaderState(coroutineScope) }
}

private var hasPlayedMainEntryAnimation: Boolean = false

@OptIn(UnstableApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MainMusicScreen(
    viewModel: MusicPlayerViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackUiState.collectAsStateWithLifecycle()
    val lanSessionState by viewModel.lanSessionState.collectAsStateWithLifecycle()
    val lanIncomingDownloadRequests by viewModel.lanIncomingDownloadRequests.collectAsStateWithLifecycle()
    val discoveredLanPeers by viewModel.discoveredLanPeers.collectAsStateWithLifecycle()
    val castSessionState by viewModel.castSessionState.collectAsStateWithLifecycle()
    val discoveredCastReceivers by viewModel.discoveredCastReceivers.collectAsStateWithLifecycle()
    val driveAccountState by viewModel.driveAccountState.collectAsStateWithLifecycle()
    val driveSelectedAlbumIds by viewModel.driveSelectedAlbumIds.collectAsStateWithLifecycle()
    val driveSyncProgress by viewModel.driveSyncProgress.collectAsStateWithLifecycle()
    val driveCloudFolders by viewModel.driveCloudFolders.collectAsStateWithLifecycle()
    val driveDownloadProgress by viewModel.driveDownloadProgress.collectAsStateWithLifecycle()
    val driveIsRefreshingCloud by viewModel.driveIsRefreshingCloud.collectAsStateWithLifecycle()
    val glowColors = rememberAmbientGlow(
        track = playbackState.currentTrack,
        glowThemeMode = uiState.glowThemeMode,
        customColorArgb = uiState.customThemeColorArgb,
        customBrightness = uiState.customThemeBrightness
    )
    val appStrings = remember(uiState.appLanguage) { stringsForLanguage(uiState.appLanguage) }

    val snackbarHostState = remember { SnackbarHostState() }

    var isGridView by rememberSaveable { mutableStateOf(false) }
    var gridColumns by rememberSaveable { mutableIntStateOf(2) }
    var albumFilterMode by rememberSaveable { mutableIntStateOf(0) }
    var showLibrarySortSheet by rememberSaveable { mutableStateOf(false) }

    var landscapeMiniAnchorBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var measuredMiniHeightDp by remember { mutableStateOf(66.5.dp) }

    var inlineInfoAlbumId by rememberSaveable { mutableStateOf<Long?>(null) }
    var inlineInfoPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }

    val playlistsListState = rememberLazyListState()
    val playlistsGridState = rememberLazyGridState()
    val albumsListState = rememberLazyListState()
    val albumsGridState = rememberLazyGridState()
    val tracksListState = rememberLazyListState()
    val tracksGridState = rememberLazyGridState()
    val artistsListState = rememberLazyListState()
    val artistsGridState = rememberLazyGridState()

    val configuration = LocalConfiguration.current
    val headerState = rememberCollapsingHeaderState(coroutineScope)
    var isSearchFocused by remember { mutableStateOf(false) }
    val isSearchActive = isSearchFocused || uiState.searchQuery.isNotEmpty()

    val isCurrentListScrollable by remember(uiState.currentTab, isGridView) {
        derivedStateOf {
            val state: ScrollableState = when (uiState.currentTab) {
                MainTab.PLAYLISTS -> if (isGridView) playlistsGridState else playlistsListState
                MainTab.ALBUMS -> if (isGridView) albumsGridState else albumsListState
                MainTab.TRACKS -> if (isGridView) tracksGridState else tracksListState
                MainTab.ARTISTS -> if (isGridView) artistsGridState else artistsListState
            }
            state.canScrollForward || state.canScrollBackward
        }
    }

    val headerNestedScrollConnection = remember(headerState, isSearchActive, isCurrentListScrollable) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (isSearchActive || !isCurrentListScrollable) {
                    return Offset.Zero
                }
                if (headerState.heightPx <= 0f) return Offset.Zero

                val delta = available.y
                if (delta == 0f) return Offset.Zero
                val currentOffset = headerState.offsetPx
                if (delta < 0f && currentOffset <= -headerState.heightPx) return Offset.Zero
                if (delta > 0f && currentOffset >= 0f) return Offset.Zero

                headerState.cancelAnimation()
                val newOffset = (currentOffset + delta).coerceIn(-headerState.heightPx, 0f)
                val consumed = newOffset - currentOffset
                headerState.offsetPx = newOffset
                return Offset(0f, consumed)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                headerState.lastFlingVelocityY = available.y
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!isSearchActive && isCurrentListScrollable && headerState.heightPx > 0f) {
                    if (headerState.offsetPx > -headerState.heightPx && headerState.offsetPx < 0f) {
                        headerState.settle()
                    }
                }
                return Velocity.Zero
            }
        }
    }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            headerState.expand()
        }
    }

    LaunchedEffect(isCurrentListScrollable) {
        if (!isCurrentListScrollable && headerState.offsetPx < 0f) {
            headerState.expand()
        }
    }

    val showScrollToTop by remember(uiState.currentTab, isGridView) {
        derivedStateOf {
            when (uiState.currentTab) {
                MainTab.PLAYLISTS -> if (isGridView) playlistsGridState.firstVisibleItemIndex > 3 else playlistsListState.firstVisibleItemIndex > 3
                MainTab.ALBUMS -> if (isGridView) albumsGridState.firstVisibleItemIndex > 3 else albumsListState.firstVisibleItemIndex > 3
                MainTab.TRACKS -> if (isGridView) tracksGridState.firstVisibleItemIndex > 3 else tracksListState.firstVisibleItemIndex > 3
                MainTab.ARTISTS -> if (isGridView) artistsGridState.firstVisibleItemIndex > 3 else artistsListState.firstVisibleItemIndex > 3
            }
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    LaunchedEffect(uiState.externalNavigationCounter) {
        if (uiState.externalNavigationCounter > 0) {
            inlineInfoAlbumId = null
            inlineInfoPlaylistId = null
        }
    }

    val permissionToRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        viewModel.onPermissionResult(isGranted)
    }

    val systemWriteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onSystemWritePermissionResult(result.resultCode == android.app.Activity.RESULT_OK)
    }

    LaunchedEffect(uiState.pendingWriteIntentSender) {
        val sender = uiState.pendingWriteIntentSender ?: return@LaunchedEffect
        systemWriteLauncher.launch(
            androidx.activity.result.IntentSenderRequest.Builder(sender).build()
        )
    }

    val lanFolderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        viewModel.onLanDownloadFolderSelected(treeUri)
    }

    LaunchedEffect(uiState.requestLanFolderPickerCounter) {
        if (uiState.requestLanFolderPickerCounter > 0) {
            lanFolderPickerLauncher.launch(null)
        }
    }

    LaunchedEffect(Unit) {
        var currentPermission = ContextCompat.checkSelfPermission(context, permissionToRequest) == PackageManager.PERMISSION_GRANTED
        if (!currentPermission) {
            kotlinx.coroutines.delay(220L)
            currentPermission = ContextCompat.checkSelfPermission(context, permissionToRequest) == PackageManager.PERMISSION_GRANTED
        }
        viewModel.onPermissionResult(currentPermission)
        androidx.compose.runtime.withFrameNanos { }
        viewModel.onFirstFrameRendered()
    }

    BackHandler(enabled = uiState.isMultiSelectMode) {
        viewModel.clearSelection()
    }

    BackHandler(
        enabled = !uiState.isMultiSelectMode &&
            (uiState.expandedInlineAlbumId != null || uiState.expandedInlinePlaylistId != null)
    ) {
        if (uiState.expandedInlineAlbumId != null) {
            viewModel.selectAlbum(null)
        } else if (uiState.expandedInlinePlaylistId != null) {
            viewModel.selectPlaylist(null)
        }
    }

    val isHeroDetailActive = uiState.selectedAlbum != null ||
        uiState.selectedArtist != null ||
        uiState.selectedPlaylist != null ||
        uiState.isSettingsOpen ||
        uiState.isStatsOpen ||
        inlineInfoAlbumId != null ||
        inlineInfoPlaylistId != null

    val startTab = uiState.tabOrder.firstOrNull() ?: MainTab.PLAYLISTS
    BackHandler(
        enabled = !uiState.isMultiSelectMode &&
            !isHeroDetailActive &&
            uiState.selectedFolder == null &&
            uiState.expandedInlineAlbumId == null &&
            uiState.expandedInlinePlaylistId == null &&
            !uiState.isPlayerExpanded &&
            !uiState.isQueueSheetOpen &&
            !uiState.showLanSheet &&
            !uiState.showCastSheet &&
            !uiState.showNetworkModeChooserDialog &&
            !uiState.showAddToPlaylistSheet &&
            !uiState.showCreatePlaylistSheet &&
            !uiState.showLyricsSyncEditor &&
            uiState.currentTab != startTab
    ) {
        viewModel.setTab(startTab)
    }

    val activeScreenKey = when {
        uiState.isStatsOpen -> "stats"
        uiState.isSettingsOpen -> "settings"
        inlineInfoAlbumId != null -> "inline_info_album_$inlineInfoAlbumId"
        inlineInfoPlaylistId != null -> "inline_info_playlist_$inlineInfoPlaylistId"
        uiState.selectedAlbum != null -> "album_${uiState.selectedAlbum?.id}"
        uiState.selectedArtist != null -> "artist_${uiState.selectedArtist?.name}"
        uiState.selectedPlaylist != null -> "playlist_${uiState.selectedPlaylist?.id}"
        uiState.selectedFolder != null -> "folder_${uiState.selectedFolder?.path}"
        else -> "library_home"
    }

    LaunchedEffect(
        activeScreenKey,
        uiState.currentTab,
        isGridView,
        gridColumns,
        uiState.sortScheme,
        uiState.searchQuery,
        uiState.isMultiSelectMode,
        uiState.appLanguage,
        configuration.orientation
    ) {
        headerState.expand()
    }

    val baseDensity = LocalDensity.current
    val maxFontScale = if (uiState.respectSystemFontScale) {
        com.dentarune.player.RESPECT_SYSTEM_MAX_FONT_SCALE
    } else {
        com.dentarune.player.MAX_APP_FONT_SCALE
    }
    val effectiveDensity = remember(baseDensity.density, baseDensity.fontScale, maxFontScale) {
        androidx.compose.ui.unit.Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale.coerceAtMost(maxFontScale)
        )
    }
    val playEntryAnimationNow = remember {
        if (!hasPlayedMainEntryAnimation) {
            hasPlayedMainEntryAnimation = true
            true
        } else {
            false
        }
    }
    var showLaunchOverlay by remember { mutableStateOf(playEntryAnimationNow) }
    var revealMainContent by remember { mutableStateOf(!playEntryAnimationNow) }

    val lyricsSyncActions = remember(uiState.currentLyricsIsManualSync, viewModel) {
        LyricsSyncActions(
            isManualSync = uiState.currentLyricsIsManualSync,
            onOpenSyncEditor = { mode -> viewModel.openLyricsSyncEditor(mode) },
            onResetManualSync = { viewModel.resetManualLyricsSyncForCurrentTrack() }
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.colors.background)
    ) {
        val liveLayoutProfile = remember(maxWidth, maxHeight) {
            calculateLayoutProfile(maxWidth, maxHeight)
        }
        val isLandscape = liveLayoutProfile.isLandscape
        val effectiveGridColumns = remember(isLandscape, gridColumns) {
            if (isLandscape) gridColumns.coerceIn(3, 5) else gridColumns.coerceIn(2, 4)
        }
        val totalContainerWidth = maxWidth

        LaunchedEffect(isLandscape, totalContainerWidth, uiState.isSettingsOpen, uiState.isStatsOpen, playbackState.currentTrack == null, uiState.isMultiSelectMode) {
            if (!isLandscape || playbackState.currentTrack == null || uiState.isMultiSelectMode || uiState.isSettingsOpen || uiState.isStatsOpen) {
                landscapeMiniAnchorBoundsInRoot = null
            }
        }

        CompositionLocalProvider(
            LocalDensity provides effectiveDensity,
            LocalAppStrings provides appStrings,
            LocalLayoutDirection provides LayoutDirection.Ltr,
            LocalLyricsSyncActions provides lyricsSyncActions,
            LocalLayoutProfile provides liveLayoutProfile
        ) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppTheme.colors.background),
                contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = AppTheme.colors.background
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .appEntryAnimation(
                            enabled = playEntryAnimationNow,
                            triggerReveal = revealMainContent
                        )
                ) {
                    val activeTracksForSelectAll = when {
                        uiState.selectedAlbum != null -> {
                            val alb = uiState.selectedAlbum
                            if (alb != null) uiState.tracks.filter { it.albumId == alb.id }.sortedForAlbum() else uiState.tracks
                        }
                        uiState.expandedInlineAlbumId != null -> uiState.tracks.filter { it.albumId == uiState.expandedInlineAlbumId }.sortedForAlbum()
                        uiState.selectedArtist != null -> {
                            val art = uiState.selectedArtist
                            if (art != null) uiState.tracks.filter { it.hasArtist(art.name) } else uiState.tracks
                        }
                        uiState.selectedPlaylist != null -> {
                            val selPl = uiState.selectedPlaylist
                            if (selPl != null) uiState.tracks.filter { selPl.trackIds.contains(it.id) } else uiState.tracks
                        }
                        uiState.expandedInlinePlaylistId != null -> {
                            val pl = uiState.playlists.find { it.id == uiState.expandedInlinePlaylistId }
                            if (pl != null) uiState.tracks.filter { pl.trackIds.contains(it.id) } else uiState.tracks
                        }
                        uiState.selectedFolder != null -> {
                            val fld = uiState.selectedFolder
                            if (fld != null) uiState.tracks.filter { it.folderName == fld.name } else uiState.tracks
                        }
                        else -> uiState.tracks
                    }

                    val (albumsOnlyCount, singlesOnlyCount) = remember(uiState.albums) {
                        val albumsCount = uiState.albums.count { !it.isSingle }
                        albumsCount to (uiState.albums.size - albumsCount)
                    }

                    val renderLibraryCoreContent: @Composable (Boolean, Dp) -> Unit = { showTopControlsBar, listBottomInset ->
                        if (!uiState.isPermissionChecked || uiState.isLoading || (uiState.hasPermission && !uiState.isInitialCacheLoaded && uiState.tracks.isEmpty())) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = glowColors.primary)
                            }
                        } else if (!uiState.hasPermission && uiState.tracks.isEmpty()) {
                            PermissionRationaleView(
                                onRequestPermission = { permissionLauncher.launch(permissionToRequest) }
                            )
                        } else {
                            LibraryContentView(
                                uiState = uiState,
                                playbackState = playbackState,
                                isGridView = isGridView,
                                gridColumns = effectiveGridColumns,
                                glowColor = glowColors.primary,
                                albumFilterMode = albumFilterMode,
                                onAlbumFilterModeChange = { albumFilterMode = it },
                                showTopControlsBar = showTopControlsBar,
                                listBottomInset = listBottomInset,
                                onToggleViewMode = { isGridView = !isGridView },
                                onSelectGridColumns = { cols ->
                                    gridColumns = cols
                                    isGridView = true
                                },
                                onOpenSortSheet = { showLibrarySortSheet = true },
                                playlistsListState = playlistsListState,
                                playlistsGridState = playlistsGridState,
                                albumsListState = albumsListState,
                                albumsGridState = albumsGridState,
                                tracksListState = tracksListState,
                                tracksGridState = tracksGridState,
                                artistsListState = artistsListState,
                                artistsGridState = artistsGridState,
                                onTrackClick = { track, list, source ->
                                    if (uiState.isMultiSelectMode) {
                                        viewModel.toggleTrackSelection(track.id)
                                    } else {
                                        viewModel.playTrack(track, list, source = source)
                                    }
                                },
                                onShufflePlay = { list, source ->
                                    if (list.isNotEmpty()) {
                                        viewModel.playTrack(list.random(), list, forceShuffle = true, source = source)
                                    }
                                },
                                onTrackLongClick = { track ->
                                    viewModel.startMultiSelect(track.id)
                                },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onAlbumClick = { viewModel.selectAlbum(it) },
                                onPlaySingle = { album ->
                                    val singleTracks = uiState.tracks.filter { it.albumId == album.id }.sortedForAlbum()
                                    if (singleTracks.isNotEmpty()) {
                                        viewModel.playTrack(
                                            singleTracks.first(),
                                            singleTracks,
                                            source = com.dentarune.player.data.model.PlaybackSource.AlbumSource(
                                                album.id,
                                                album.cleanDisplayTitle
                                            )
                                        )
                                    }
                                },
                                onArtistClick = { viewModel.selectArtist(it) },
                                onPlaylistClick = { viewModel.selectPlaylist(it) },
                                onOpenInlineAlbumInfo = { inlineInfoAlbumId = it.id },
                                onOpenInlinePlaylistInfo = { inlineInfoPlaylistId = it.id },
                                onStartMultiSelect = { viewModel.startMultiSelect(null) },
                                onAddAlbumToPlaylist = { albumTracks ->
                                    if (albumTracks.isNotEmpty()) {
                                        viewModel.selectAllTracks(albumTracks.map { it.id })
                                        viewModel.setTrackForAddToPlaylist(null)
                                    }
                                },
                                onUpdatePlaylistCover = { playlistId, uri ->
                                    viewModel.updatePlaylistCover(playlistId, uri)
                                },
                                onDeletePlaylist = { playlistId ->
                                    viewModel.deletePlaylist(playlistId)
                                },
                                onEditAlbumTags = { alb, trks ->
                                    viewModel.openAlbumTagEditor(trks, alb)
                                },
                                onEditPlaylistTags = { trks ->
                                    viewModel.openBatchTagEditor(trks)
                                }
                            )
                        }
                    }

                    val renderDetailScreenByKey: @Composable (String, Boolean) -> Unit = { screenKey, isTwoPaneRight ->
                        when {
                            screenKey == "stats" -> {
                                ListeningStatsScreen(
                                    summary = uiState.statsSummary,
                                    includePartialPlays = uiState.includePartialPlaysInStats,
                                    glowColor = glowColors.primary,
                                    onSelectPeriod = { viewModel.setStatsPeriod(it) },
                                    onToggleIncludePartialPlays = { viewModel.setIncludePartialPlaysInStats(it) },
                                    onResetStats = { viewModel.clearListeningStats() },
                                    onBack = { viewModel.setStatsOpen(false) },
                                    onRefreshStats = { viewModel.forceRefreshListeningStats() },
                                    hasActiveTrack = playbackState.currentTrack != null,
                                    miniPlayerSlotHeight = measuredMiniHeightDp
                                )
                            }

                            screenKey == "settings" -> {
                                SettingsScreen(
                                    allFolders = uiState.allFolders,
                                    includedFolderPaths = uiState.includedFolderPaths,
                                    detailOpenMode = uiState.detailOpenMode,
                                    minTrackDurationSec = uiState.minTrackDurationSec,
                                    appLanguage = uiState.appLanguage,
                                    sortScheme = uiState.sortScheme,
                                    tabOrder = uiState.tabOrder,
                                    appThemeMode = uiState.appThemeMode,
                                    playerCoverBrightness = uiState.playerCoverBrightness,
                                    onChangePlayerCoverBrightness = { viewModel.setPlayerCoverBrightness(it) },
                                    coverGlowIntensity = uiState.coverGlowIntensity,
                                    onChangeCoverGlowIntensity = { viewModel.setCoverGlowIntensity(it) },
                                    glowThemeMode = uiState.glowThemeMode,
                                    customThemeColorArgb = uiState.customThemeColorArgb,
                                    customThemeBrightness = uiState.customThemeBrightness,
                                    crossfadeSec = uiState.crossfadeSec,
                                    volumeNormalizationEnabled = uiState.volumeNormalizationEnabled,
                                    volumeNormalizationPreset = uiState.volumeNormalizationPreset,
                                    onToggleVolumeNormalization = { viewModel.setVolumeNormalizationEnabled(it) },
                                    onSelectVolumeNormalizationPreset = { viewModel.setVolumeNormalizationPreset(it) },
                                    offlineLyricsCachedCount = uiState.offlineLyricsCachedCount,
                                    offlineLyricsCacheSizeBytes = uiState.offlineLyricsCacheSizeBytes,
                                    negativeLyricsCachedCount = uiState.negativeLyricsCachedCount,
                                    failedLyricsCount = uiState.failedLyricsCount,
                                    abandonedLyricsCount = uiState.abandonedLyricsCount,
                                    autoDownloadNewLyrics = uiState.autoDownloadNewLyrics,
                                    autoDownloadLyricsWifiOnly = uiState.autoDownloadLyricsWifiOnly,
                                    autoDownloadChargingIdleOnly = uiState.autoDownloadChargingIdleOnly,
                                    totalTracksCount = uiState.tracks.size,
                                    isPreloadingLyrics = uiState.isPreloadingLyrics,
                                    isPreloadWaitingForNetwork = uiState.isPreloadWaitingForNetwork,
                                    isPreloadWaitingForWifi = uiState.isPreloadWaitingForWifi,
                                    lyricsPreloadLoaded = uiState.lyricsPreloadLoaded,
                                    lyricsPreloadTotal = uiState.lyricsPreloadTotal,
                                    lyricsPreloadSaved = uiState.lyricsPreloadSaved,
                                    lyricsPreloadNotFound = uiState.lyricsPreloadNotFound,
                                    lyricsPreloadFailed = uiState.lyricsPreloadFailed,
                                    lastLyricsDownloadSummary = uiState.lastLyricsDownloadSummary,
                                    isRunningProfileComparison = uiState.isRunningProfileComparison,
                                    profileComparisonReport = uiState.profileComparisonReport,
                                    onRunProfileComparison = { viewModel.runLyricsProfileComparison() },
                                    onClearLyricsSearchLog = { viewModel.clearLyricsSearchTraceLog() },
                                    lanCacheBytes = lanSessionState.cacheBytesUsed,
                                    freeSpaceBytes = lanSessionState.freeDiskBytes,
                                    lanMaxCacheLimitBytes = lanSessionState.maxCacheLimitBytes,
                                    lanAvailableMaxCacheBytes = lanSessionState.availableMaxCacheBytes,
                                    glowColor = glowColors.primary,
                                    onSelectLanguage = { viewModel.setAppLanguage(it) },
                                    onUpdateSortScheme = { viewModel.updateSortScheme(it) },
                                    onUpdateTabOrder = { viewModel.updateTabOrder(it) },
                                    onSelectAppThemeMode = { viewModel.setAppThemeMode(it) },
                                    onSelectGlowTheme = { viewModel.setGlowThemeMode(it) },
                                    onPreviewCustomTheme = { color, br -> viewModel.previewCustomTheme(color, br) },
                                    onCommitCustomTheme = { color, br -> viewModel.commitCustomTheme(color, br) },
                                    onCrossfadeChange = { viewModel.setCrossfadeSec(it) },
                                    onPreloadAllLyrics = { viewModel.preloadAllLyricsOffline() },
                                    onCancelPreloadLyrics = { viewModel.cancelLyricsPreloadWork() },
                                    onRetryNotFoundLyrics = { viewModel.retryNotFoundLyrics() },
                                    onRetryFailedLyrics = { viewModel.retryFailedLyrics() },
                                    onRetryAbandonedLyrics = { viewModel.retryAbandonedLyrics() },
                                    hasAskedNotificationPermission = uiState.hasAskedLyricsNotificationPermission,
                                    onNotificationPermissionAsked = { viewModel.markLyricsNotificationPermissionAsked() },
                                    onClearOfflineLyricsCache = { viewModel.clearOfflineLyricsCache() },
                                    onToggleAutoDownloadNewLyrics = { viewModel.setAutoDownloadNewLyrics(it) },
                                    onToggleAutoDownloadWifiOnly = { viewModel.setAutoDownloadLyricsWifiOnly(it) },
                                    onToggleAutoDownloadChargingIdleOnly = { viewModel.setAutoDownloadChargingIdleOnly(it) },
                                    onUpdateLanMaxCacheLimitBytes = { viewModel.setLanMaxCacheLimitBytes(it) },
                                    onClearLanCache = { viewModel.clearLanCache() },
                                    lanAutoApproveTrackSend = uiState.lanAutoApproveTrackSend,
                                    onToggleLanAutoApproveTrackSend = { viewModel.setLanAutoApproveTrackSend(it) },
                                    lanDownloadFolderUri = uiState.lanDownloadFolderUri,
                                    onPickLanDownloadFolder = { viewModel.requestPickLanDownloadFolder() },
                                    onOpenListeningStats = { viewModel.setStatsOpen(true) },
                                    onToggleFolder = { viewModel.toggleFolderIncluded(it) },
                                    onSelectAllFolders = { viewModel.selectAllFolders() },
                                    onDeselectAllFolders = { viewModel.deselectAllFolders() },
                                    onSelectDetailOpenMode = { viewModel.setDetailOpenMode(it) },
                                    onMinDurationChange = { viewModel.setMinTrackDurationSec(it) },
                                    respectSystemFontScale = uiState.respectSystemFontScale,
                                    onToggleRespectSystemFontScale = { viewModel.setRespectSystemFontScale(it) },
                                    onlineMetadataLookupEnabled = uiState.onlineMetadataLookupEnabled,
                                    onToggleOnlineMetadataLookupEnabled = { viewModel.setOnlineMetadataLookupEnabled(it) },
                                    userProfile = uiState.userProfile,
                                    friends = uiState.friends,
                                    onUpdateDisplayName = { viewModel.updateUserDisplayName(it) },
                                    onAvatarUriSelected = { viewModel.updateUserAvatar(it) },
                                    onAvatarBitmapCropped = { viewModel.updateUserAvatarWithBitmap(it) },
                                    onClearUserAvatar = { viewModel.clearUserAvatar() },
                                    onToggleWelcomeGreeting = { viewModel.setShowWelcomeGreeting(it) },
                                    onAddFriendByIdentifier = { identifier, optionalName ->
                                        viewModel.addFriendByIdentifier(identifier, optionalName)
                                    },
                                    onRemoveFriend = { viewModel.removeFriend(it) },
                                    onQuickConnectPayload = { viewModel.handleQuickConnectPayload(it) },
                                    onEnsureQuickConnectServerActive = { viewModel.ensureQuickConnectServerActive() },
                                    albums = uiState.albums,
                                    driveAccountState = driveAccountState,
                                    driveSelectedAlbumIds = driveSelectedAlbumIds,
                                    driveSyncProgress = driveSyncProgress,
                                    driveCloudFolders = driveCloudFolders,
                                    driveDownloadProgress = driveDownloadProgress,
                                    driveIsRefreshingCloud = driveIsRefreshingCloud,
                                    onSignInDriveWithTokenOrCode = { raw ->
                                        viewModel.signInGoogleDriveWithTokenOrCode(raw)
                                    },
                                    onSignOutDrive = { viewModel.signOutGoogleDrive() },
                                    onToggleDriveAlbumSelected = { albumId ->
                                        viewModel.toggleAlbumForDriveSync(albumId)
                                    },
                                    onSetAllDriveAlbumsSelected = { albumIds, selected ->
                                        viewModel.setAllAlbumsForDriveSync(albumIds, selected)
                                    },
                                    onSyncDriveSelectedAlbums = {
                                        viewModel.syncSelectedAlbumsToGoogleDrive()
                                    },
                                    onRefreshDriveCloudLibrary = {
                                        viewModel.refreshGoogleDriveCloudLibrary()
                                    },
                                    onDownloadDriveTrack = { rf ->
                                        viewModel.downloadGoogleDriveTrack(rf)
                                    },
                                    onDownloadDriveFolder = { folder ->
                                        viewModel.downloadGoogleDriveFolder(folder)
                                    },
                                    settingsScrollTarget = uiState.settingsScrollTarget,
                                    onClearSettingsScrollTarget = { viewModel.clearSettingsScrollTarget() },
                                    onBack = { viewModel.setSettingsOpen(false) },
                                    hasActiveTrack = playbackState.currentTrack != null,
                                    miniPlayerSlotHeight = measuredMiniHeightDp
                                )
                            }

                            screenKey.startsWith("inline_info_album_") -> {
                                val album = uiState.albums.find { it.id == inlineInfoAlbumId }
                                if (album != null) {
                                    val albumTracks = remember(album.id, uiState.tracks) {
                                        uiState.tracks.filter { it.albumId == album.id }.sortedForAlbum()
                                    }
                                    val typeBadgeStr = if (album.isSingle) {
                                        album.localizedTypeLabel(appStrings)
                                    } else {
                                        "${album.localizedTypeLabel(appStrings)} • ${appStrings.formatTracks(albumTracks.size)}"
                                    }
                                    MediaInfoScreen(
                                        screenHeaderTitle = if (album.isSingle) appStrings.singleInfoHeaderTitle else appStrings.albumInfoHeaderTitle,
                                        title = album.displayTitle,
                                        typeBadge = typeBadgeStr,
                                        coverUri = album.albumArtUri,
                                        placeholderIcon = Icons.Default.Album,
                                        tracks = albumTracks,
                                        onBack = { inlineInfoAlbumId = null },
                                        hasActiveTrack = playbackState.currentTrack != null && !isTwoPaneRight
                                    )
                                } else {
                                    LaunchedEffect(Unit) { inlineInfoAlbumId = null }
                                }
                            }

                            screenKey.startsWith("inline_info_playlist_") -> {
                                val playlist = uiState.playlists.find { it.id == inlineInfoPlaylistId }
                                if (playlist != null) {
                                    val playlistTracks = remember(playlist.trackIds, uiState.tracks) {
                                        val trackIdSet = playlist.trackIds.toHashSet()
                                        uiState.tracks.filter { trackIdSet.contains(it.id) }
                                    }
                                    MediaInfoScreen(
                                        screenHeaderTitle = appStrings.playlistInfoHeaderTitle,
                                        title = playlist.localizedTitle(appStrings),
                                        typeBadge = if (playlist.isSystemFavorites) appStrings.favoritesPlaylistTitle else appStrings.customPlaylistBadge,
                                        coverUri = playlist.coverUri,
                                        placeholderIcon = Icons.Default.QueueMusic,
                                        tracks = playlistTracks,
                                        onBack = { inlineInfoPlaylistId = null },
                                        hasActiveTrack = playbackState.currentTrack != null && !isTwoPaneRight
                                    )
                                } else {
                                    LaunchedEffect(Unit) { inlineInfoPlaylistId = null }
                                }
                            }

                            screenKey.startsWith("album_") && uiState.selectedAlbum != null -> {
                                val album = uiState.selectedAlbum!!
                                val albumTracks = remember(album.id, uiState.tracks) {
                                    uiState.tracks.filter { it.albumId == album.id }.sortedForAlbum()
                                }
                                AlbumDetailView(
                                    album = album,
                                    tracks = albumTracks,
                                    currentTrackId = playbackState.currentTrack?.id,
                                    isPlaying = playbackState.isPlaying && !uiState.isPlayerExpanded,
                                    isMultiSelectMode = uiState.isMultiSelectMode,
                                    selectedTrackIds = uiState.selectedTrackIds,
                                    bottomOverlayInset = !isTwoPaneRight && playbackState.currentTrack != null && !uiState.isMultiSelectMode,
                                    onBack = {
                                        if (uiState.isMultiSelectMode) viewModel.clearSelection() else viewModel.selectAlbum(null)
                                    },
                                    onTrackClick = { track, list ->
                                        if (uiState.isMultiSelectMode) {
                                            viewModel.toggleTrackSelection(track.id)
                                        } else {
                                            viewModel.playTrack(
                                                track,
                                                list,
                                                source = com.dentarune.player.data.model.PlaybackSource.AlbumSource(album.id, album.cleanDisplayTitle)
                                            )
                                        }
                                    },
                                    onShufflePlay = { list ->
                                        if (list.isNotEmpty()) {
                                            viewModel.playTrack(
                                                list.random(),
                                                list,
                                                forceShuffle = true,
                                                source = com.dentarune.player.data.model.PlaybackSource.AlbumSource(album.id, album.cleanDisplayTitle)
                                            )
                                        }
                                    },
                                    onTrackLongClick = { track -> viewModel.startMultiSelect(track.id) },
                                    onStartMultiSelect = { viewModel.startMultiSelect(null) },
                                    onAddAlbumToPlaylist = {
                                        if (albumTracks.isNotEmpty()) {
                                            viewModel.selectAllTracks(albumTracks.map { it.id })
                                            viewModel.setTrackForAddToPlaylist(null)
                                        }
                                    },
                                    onEditAlbumTags = { trks ->
                                        viewModel.openAlbumTagEditor(trks, album)
                                    },
                                    onToggleFavorite = { viewModel.toggleFavorite(it) }
                                )
                            }

                            screenKey.startsWith("artist_") && uiState.selectedArtist != null -> {
                                val artist = uiState.selectedArtist!!
                                val artistTracks = remember(artist.name, uiState.tracks) {
                                    uiState.tracks.filter { it.hasArtist(artist.name) }
                                }
                                ArtistDetailView(
                                    artist = artist,
                                    tracks = artistTracks,
                                    currentTrackId = playbackState.currentTrack?.id,
                                    isPlaying = playbackState.isPlaying && !uiState.isPlayerExpanded,
                                    isMultiSelectMode = uiState.isMultiSelectMode,
                                    selectedTrackIds = uiState.selectedTrackIds,
                                    bottomOverlayInset = !isTwoPaneRight && playbackState.currentTrack != null && !uiState.isMultiSelectMode,
                                    onBack = {
                                        if (uiState.isMultiSelectMode) viewModel.clearSelection() else viewModel.selectArtist(null)
                                    },
                                    onTrackClick = { track, list ->
                                        if (uiState.isMultiSelectMode) {
                                            viewModel.toggleTrackSelection(track.id)
                                        } else {
                                            viewModel.playTrack(
                                                track,
                                                list,
                                                source = com.dentarune.player.data.model.PlaybackSource.ArtistSource(artist.displayName)
                                            )
                                        }
                                    },
                                    onShufflePlay = { list ->
                                        if (list.isNotEmpty()) {
                                            viewModel.playTrack(
                                                list.random(),
                                                list,
                                                forceShuffle = true,
                                                source = com.dentarune.player.data.model.PlaybackSource.ArtistSource(artist.displayName)
                                            )
                                        }
                                    },
                                    onTrackLongClick = { track -> viewModel.startMultiSelect(track.id) },
                                    onStartMultiSelect = { viewModel.startMultiSelect(null) },
                                    onEditArtistTags = { trks ->
                                        viewModel.openUnknownArtistTagEditor(trks, artist)
                                    },
                                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                                    onFetchDeezerPhoto = { viewModel.openArtistPhotoPicker(artist.name) },
                                    onSetCustomPhoto = { uri -> viewModel.setArtistCustomPhoto(artist.name, uri) }
                                )
                            }

                            screenKey.startsWith("playlist_") && uiState.selectedPlaylist != null -> {
                                val currentPl = uiState.selectedPlaylist!!
                                PlaylistDetailView(
                                    playlist = currentPl,
                                    allTracks = uiState.tracks,
                                    currentTrackId = playbackState.currentTrack?.id,
                                    isPlaying = playbackState.isPlaying && !uiState.isPlayerExpanded,
                                    isMultiSelectMode = uiState.isMultiSelectMode,
                                    selectedTrackIds = uiState.selectedTrackIds,
                                    bottomOverlayInset = !isTwoPaneRight && playbackState.currentTrack != null && !uiState.isMultiSelectMode,
                                    onBack = {
                                        if (uiState.isMultiSelectMode) viewModel.clearSelection() else viewModel.selectPlaylist(null)
                                    },
                                    onTrackClick = { track, list ->
                                        if (uiState.isMultiSelectMode) {
                                            viewModel.toggleTrackSelection(track.id)
                                        } else {
                                            viewModel.playTrack(
                                                track,
                                                list,
                                                source = com.dentarune.player.data.model.PlaybackSource.PlaylistSource(currentPl.id, currentPl.localizedTitle(appStrings))
                                            )
                                        }
                                    },
                                    onShufflePlay = { list ->
                                        if (list.isNotEmpty()) {
                                            viewModel.playTrack(
                                                list.random(),
                                                list,
                                                forceShuffle = true,
                                                source = com.dentarune.player.data.model.PlaybackSource.PlaylistSource(currentPl.id, currentPl.localizedTitle(appStrings))
                                            )
                                        }
                                    },
                                    onTrackLongClick = { track -> viewModel.startMultiSelect(track.id) },
                                    onStartMultiSelect = { viewModel.startMultiSelect(null) },
                                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                                    onUpdateCover = { uri -> viewModel.updatePlaylistCover(currentPl.id, uri) },
                                    onDeletePlaylist = {
                                        viewModel.deletePlaylist(currentPl.id)
                                        viewModel.selectPlaylist(null)
                                    }
                                )
                            }

                            screenKey.startsWith("folder_") && uiState.selectedFolder != null -> {
                                val folder = uiState.selectedFolder!!
                                val folderTracks = remember(folder.name, uiState.tracks) {
                                    uiState.tracks.filter { it.folderName == folder.name }
                                }
                                FolderDetailView(
                                    folder = folder,
                                    tracks = folderTracks,
                                    currentTrackId = playbackState.currentTrack?.id,
                                    isPlaying = playbackState.isPlaying && !uiState.isPlayerExpanded,
                                    isMultiSelectMode = uiState.isMultiSelectMode,
                                    selectedTrackIds = uiState.selectedTrackIds,
                                    bottomOverlayInset = !isTwoPaneRight && playbackState.currentTrack != null && !uiState.isMultiSelectMode,
                                    onBack = {
                                        if (uiState.isMultiSelectMode) viewModel.clearSelection() else viewModel.selectFolder(null)
                                    },
                                    onTrackClick = { track, list ->
                                        if (uiState.isMultiSelectMode) {
                                            viewModel.toggleTrackSelection(track.id)
                                        } else {
                                            viewModel.playTrack(track, list)
                                        }
                                    },
                                    onTrackLongClick = { track -> viewModel.startMultiSelect(track.id) },
                                    onToggleFavorite = { viewModel.toggleFavorite(it) }
                                )
                            }

                            else -> {
                                if (isTwoPaneRight) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        renderLibraryCoreContent(
                                            false,
                                            if (uiState.isMultiSelectMode) 24.dp else 92.dp
                                        )
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .nestedScroll(headerNestedScrollConnection)
                                    ) {
                                        if (!uiState.isMultiSelectMode) {
                                            val subtitleText = when (uiState.currentTab) {
                                                MainTab.PLAYLISTS -> appStrings.formatPlaylists(uiState.playlists.size)
                                                MainTab.ALBUMS -> appStrings.albumsAndSinglesHeaderSubtitle(albumsOnlyCount, singlesOnlyCount)
                                                MainTab.TRACKS -> appStrings.formatTracks(uiState.tracks.size)
                                                MainTab.ARTISTS -> appStrings.formatArtists(uiState.artists.size)
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clipToBounds()
                                                    .onFocusChanged { focusState ->
                                                        isSearchFocused = focusState.hasFocus
                                                    }
                                                    .layout { measurable, constraints ->
                                                        val placeable = measurable.measure(constraints)
                                                        val measuredHeight = placeable.height.toFloat()
                                                        if (headerState.heightPx != measuredHeight) {
                                                            headerState.heightPx = measuredHeight
                                                            if (headerState.offsetPx < -measuredHeight) {
                                                                headerState.offsetPx = -measuredHeight
                                                            }
                                                        }
                                                        val visible = (placeable.height + headerState.offsetPx).roundToInt().coerceAtLeast(0)
                                                        val parallaxY = (headerState.offsetPx * 0.35f).roundToInt()
                                                        layout(placeable.width, visible) {
                                                            placeable.place(0, parallaxY)
                                                        }
                                                    }
                                                    .graphicsLayer {
                                                        val f = if (headerState.heightPx > 0f) {
                                                            (-headerState.offsetPx / headerState.heightPx).coerceIn(0f, 1f)
                                                        } else 0f
                                                        alpha = (1f - f * 1.15f).coerceIn(0f, 1f)
                                                    }
                                            ) {
                                                OneUIHeader(
                                                    title = appStrings.appTitle,
                                                    subtitle = subtitleText,
                                                    searchQuery = uiState.searchQuery,
                                                    onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                                    onShuffleAll = { viewModel.shuffleAll() },
                                                    onOpenSettings = { viewModel.setSettingsOpen(true) },
                                                    onOpenListenTogether = { viewModel.setShowNetworkModeChooserDialog(true) },
                                                    isLanSessionActive = lanSessionState.isActive || castSessionState.isActive,
                                                    lanRoomCode = lanSessionState.roomCode
                                                )
                                            }

                                            OneUITabRow(
                                                selectedTab = uiState.currentTab,
                                                onTabSelected = { viewModel.setTab(it) },
                                                isGridView = isGridView,
                                                gridColumns = effectiveGridColumns,
                                                tabs = uiState.tabOrder,
                                                onToggleViewMode = { isGridView = !isGridView },
                                                glowColor = glowColors.primary
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f)
                                        ) {
                                            val portraitBottomInset = when {
                                                uiState.isMultiSelectMode -> 24.dp
                                                playbackState.currentTrack != null -> 164.dp
                                                else -> 96.dp
                                            }
                                            renderLibraryCoreContent(true, portraitBottomInset)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val showOverlayFullscreenInLandscape = isLandscape && (uiState.isSettingsOpen || uiState.isStatsOpen)

                    if (isLandscape && !showOverlayFullscreenInLandscape) {
                        val sidebarWidth = calculateLandscapeSidebarOuterWidth(totalContainerWidth)

                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .safeHorizontalSystemPadding(minStart = 0.dp, minEnd = 0.dp)
                        ) {
                            LandscapeLibrarySidebar(
                                selectedTab = uiState.currentTab,
                                tabOrder = uiState.tabOrder,
                                playlistsCount = uiState.playlists.size,
                                albumsCount = uiState.albums.size,
                                albumsOnlyCount = albumsOnlyCount,
                                singlesOnlyCount = singlesOnlyCount,
                                tracksCount = uiState.tracks.size,
                                artistsCount = uiState.artists.size,
                                albumFilterMode = albumFilterMode,
                                onAlbumFilterModeChange = { albumFilterMode = it },
                                sortScheme = uiState.sortScheme,
                                isGridView = isGridView,
                                gridColumns = effectiveGridColumns,
                                searchQuery = uiState.searchQuery,
                                onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                onTabSelected = { tab ->
                                    inlineInfoAlbumId = null
                                    inlineInfoPlaylistId = null
                                    if (uiState.selectedAlbum != null) viewModel.selectAlbum(null)
                                    if (uiState.selectedArtist != null) viewModel.selectArtist(null)
                                    if (uiState.selectedPlaylist != null) viewModel.selectPlaylist(null)
                                    if (uiState.selectedFolder != null) viewModel.selectFolder(null)
                                    viewModel.setTab(tab)
                                },
                                onOpenSortSheet = { showLibrarySortSheet = true },
                                onToggleViewMode = { isGridView = !isGridView },
                                onSelectGridColumns = { cols ->
                                    gridColumns = cols
                                    isGridView = true
                                },
                                onOpenListenTogether = { viewModel.setShowNetworkModeChooserDialog(true) },
                                onShuffleAll = { viewModel.shuffleAll() },
                                onOpenSettings = { viewModel.setSettingsOpen(true) },
                                isLanSessionActive = lanSessionState.isActive || castSessionState.isActive,
                                glowColor = glowColors.primary,
                                hasActiveTrack = playbackState.currentTrack != null,
                                isMultiSelectMode = uiState.isMultiSelectMode,
                                miniPlayerSlotHeight = measuredMiniHeightDp,
                                onMiniPlayerSlotBoundsChanged = { rect ->
                                    landscapeMiniAnchorBoundsInRoot = rect
                                },
                                modifier = Modifier
                                    .width(sidebarWidth)
                                    .safeTopBarPadding(minTop = 6.dp)
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(vertical = 12.dp)
                                    .width(1.dp)
                                    .background(AppTheme.colors.subtleBorder)
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (isHeroDetailActive && !uiState.isMultiSelectMode) {
                                                Modifier
                                            } else {
                                                Modifier.safeTopBarPadding(minTop = 6.dp)
                                            }
                                        )
                                ) {
                                    AnimatedVisibility(
                                        visible = uiState.isMultiSelectMode,
                                        enter = slideInVertically(
                                            animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f)
                                        ) { -it } + fadeIn(tween(200)),
                                        exit = slideOutVertically(animationSpec = tween(180)) { -it } + fadeOut(tween(160))
                                    ) {
                                        MultiSelectTopBar(
                                            selectedCount = uiState.selectedTrackIds.size,
                                            onClose = { viewModel.clearSelection() },
                                            onSelectAll = {
                                                val allIds = activeTracksForSelectAll.map { it.id }
                                                if (uiState.selectedTrackIds.size == allIds.size && allIds.isNotEmpty()) {
                                                    viewModel.clearSelection()
                                                } else {
                                                    viewModel.selectAllTracks(allIds)
                                                }
                                            },
                                            onAddToPlaylist = { viewModel.setTrackForAddToPlaylist(null) },
                                            onPlayNext = { viewModel.playNextSelected(uiState.selectedTrackIds.toList()) },
                                            onAddToQueue = { viewModel.addSelectedToQueue(uiState.selectedTrackIds.toList()) },
                                            onEditBatchTags = {
                                                val selectedTracks = activeTracksForSelectAll.filter { uiState.selectedTrackIds.contains(it.id) }
                                                viewModel.openBatchTagEditor(selectedTracks)
                                            }
                                        )
                                    }

                                    AnimatedContent(
                                        targetState = activeScreenKey,
                                        modifier = Modifier.weight(1f),
                                        transitionSpec = { oneUiLandscapePaneTransition() },
                                        label = "RightPaneDrillDownTransition"
                                    ) { screenKey ->
                                        renderDetailScreenByKey(screenKey, true)
                                    }
                                }

                                androidx.compose.animation.AnimatedVisibility(
                                    visible = !uiState.isMultiSelectMode && !uiState.isPlayerExpanded &&
                                        uiState.selectedAlbum == null && uiState.selectedArtist == null && uiState.selectedPlaylist == null &&
                                        uiState.selectedFolder == null && inlineInfoAlbumId == null && inlineInfoPlaylistId == null,
                                    enter = scaleIn(
                                        initialScale = 0.72f,
                                        animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f)
                                    ) + fadeIn(tween(180)),
                                    exit = scaleOut(targetScale = 0.72f, animationSpec = tween(140)) + fadeOut(tween(140)),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .navigationBarsPadding()
                                        .padding(end = 20.dp, bottom = 18.dp)
                                ) {
                                    FloatingActionButton(
                                        onClick = { viewModel.setShowCreatePlaylistSheet(true) },
                                        containerColor = AppTheme.colors.cardElevated,
                                        contentColor = AppTheme.colors.textPrimary,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .border(1.dp, AppTheme.colors.border, CircleShape)
                                            .size(56.dp)
                                            .bounceClick()
                                            .testTag("global_create_playlist_fab")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = appStrings.createPlaylistAction,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }

                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showScrollToTop && !uiState.isMultiSelectMode && !isHeroDetailActive && uiState.selectedFolder == null,
                                    enter = scaleIn(
                                        initialScale = 0.72f,
                                        animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f)
                                    ) + fadeIn(tween(180)),
                                    exit = scaleOut(targetScale = 0.72f, animationSpec = tween(140)) + fadeOut(tween(140)),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .navigationBarsPadding()
                                        .padding(start = 20.dp, bottom = 18.dp)
                                ) {
                                    FloatingActionButton(
                                        onClick = {
                                            coroutineScope.launch {
                                                when (uiState.currentTab) {
                                                    MainTab.PLAYLISTS -> if (isGridView) playlistsGridState.animateScrollToItem(0) else playlistsListState.animateScrollToItem(0)
                                                    MainTab.ALBUMS -> if (isGridView) albumsGridState.animateScrollToItem(0) else albumsListState.animateScrollToItem(0)
                                                    MainTab.TRACKS -> if (isGridView) tracksGridState.animateScrollToItem(0) else tracksListState.animateScrollToItem(0)
                                                    MainTab.ARTISTS -> if (isGridView) artistsGridState.animateScrollToItem(0) else artistsListState.animateScrollToItem(0)
                                                }
                                            }
                                        },
                                        containerColor = AppTheme.colors.cardElevated,
                                        contentColor = AppTheme.colors.readableAccent(glowColors.primary, forText = true),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .shadow(12.dp, CircleShape, spotColor = glowColors.primary.copy(alpha = 0.4f))
                                            .size(46.dp)
                                            .bounceClick()
                                            .testTag("scroll_to_top_fab")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowUp,
                                            contentDescription = appStrings.scrollToTopLabel,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (isHeroDetailActive && !uiState.isMultiSelectMode) Modifier else Modifier.safeTopBarPadding(minTop = 10.dp))
                        ) {
                            AnimatedVisibility(
                                visible = uiState.isMultiSelectMode && !uiState.isSettingsOpen && !uiState.isStatsOpen,
                                enter = slideInVertically(
                                    animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f)
                                ) { -it } + fadeIn(tween(200)),
                                exit = slideOutVertically(animationSpec = tween(180)) { -it } + fadeOut(tween(160))
                            ) {
                                MultiSelectTopBar(
                                    selectedCount = uiState.selectedTrackIds.size,
                                    onClose = { viewModel.clearSelection() },
                                    onSelectAll = {
                                        val allIds = activeTracksForSelectAll.map { it.id }
                                        if (uiState.selectedTrackIds.size == allIds.size && allIds.isNotEmpty()) {
                                            viewModel.clearSelection()
                                        } else {
                                            viewModel.selectAllTracks(allIds)
                                        }
                                    },
                                    onAddToPlaylist = { viewModel.setTrackForAddToPlaylist(null) },
                                    onPlayNext = { viewModel.playNextSelected(uiState.selectedTrackIds.toList()) },
                                    onAddToQueue = { viewModel.addSelectedToQueue(uiState.selectedTrackIds.toList()) },
                                    onEditBatchTags = {
                                        val selectedTracks = activeTracksForSelectAll.filter { uiState.selectedTrackIds.contains(it.id) }
                                        viewModel.openBatchTagEditor(selectedTracks)
                                    }
                                )
                            }

                            AnimatedContent(
                                targetState = activeScreenKey,
                                modifier = Modifier.weight(1f),
                                transitionSpec = { oneUiDrillDownTransition() },
                                label = "DrillDownTransition"
                            ) { screenKey ->
                                renderDetailScreenByKey(screenKey, false)
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = !uiState.isMultiSelectMode && !uiState.isPlayerExpanded && !uiState.isSettingsOpen && !uiState.isStatsOpen &&
                                uiState.selectedAlbum == null && uiState.selectedArtist == null && uiState.selectedPlaylist == null &&
                                uiState.selectedFolder == null && inlineInfoAlbumId == null && inlineInfoPlaylistId == null,
                            enter = scaleIn(
                                initialScale = 0.72f,
                                animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f)
                            ) + fadeIn(tween(180)),
                            exit = scaleOut(targetScale = 0.72f, animationSpec = tween(140)) + fadeOut(tween(140)),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .navigationBarsPadding()
                                .padding(end = 20.dp, bottom = if (playbackState.currentTrack != null) 92.dp else 24.dp)
                        ) {
                            FloatingActionButton(
                                onClick = { viewModel.setShowCreatePlaylistSheet(true) },
                                containerColor = AppTheme.colors.cardElevated,
                                contentColor = AppTheme.colors.textPrimary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .border(1.dp, AppTheme.colors.border, CircleShape)
                                    .size(56.dp)
                                    .bounceClick()
                                    .testTag("global_create_playlist_fab")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = appStrings.createPlaylistAction,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showScrollToTop && !uiState.isMultiSelectMode && !uiState.isSettingsOpen && !uiState.isStatsOpen &&
                                !isHeroDetailActive && uiState.selectedFolder == null,
                            enter = scaleIn(
                                initialScale = 0.72f,
                                animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f)
                            ) + fadeIn(tween(180)),
                            exit = scaleOut(targetScale = 0.72f, animationSpec = tween(140)) + fadeOut(tween(140)),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .navigationBarsPadding()
                                .padding(start = 20.dp, bottom = if (playbackState.currentTrack != null) 92.dp else 24.dp)
                        ) {
                            FloatingActionButton(
                                onClick = {
                                    headerState.expand()
                                    coroutineScope.launch {
                                        when (uiState.currentTab) {
                                            MainTab.PLAYLISTS -> if (isGridView) playlistsGridState.animateScrollToItem(0) else playlistsListState.animateScrollToItem(0)
                                            MainTab.ALBUMS -> if (isGridView) albumsGridState.animateScrollToItem(0) else albumsListState.animateScrollToItem(0)
                                            MainTab.TRACKS -> if (isGridView) tracksGridState.animateScrollToItem(0) else tracksListState.animateScrollToItem(0)
                                            MainTab.ARTISTS -> if (isGridView) artistsGridState.animateScrollToItem(0) else artistsListState.animateScrollToItem(0)
                                        }
                                    }
                                },
                                containerColor = AppTheme.colors.cardElevated,
                                contentColor = AppTheme.colors.readableAccent(glowColors.primary, forText = true),
                                shape = CircleShape,
                                modifier = Modifier
                                    .shadow(12.dp, CircleShape, spotColor = glowColors.primary.copy(alpha = 0.4f))
                                    .size(46.dp)
                                    .bounceClick()
                                    .testTag("scroll_to_top_fab")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowUp,
                                    contentDescription = appStrings.scrollToTopLabel,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    if (showLibrarySortSheet) {
                        CompactSortBottomSheet(
                            currentTab = uiState.currentTab,
                            sortScheme = uiState.sortScheme,
                            glowColor = glowColors.primary,
                            onUpdateSortScheme = { viewModel.updateSortScheme(it) },
                            onDismiss = { showLibrarySortSheet = false }
                        )
                    }

                    val shouldShowPlayerContainer = playbackState.currentTrack != null &&
                        (uiState.isPlayerExpanded || !uiState.isMultiSelectMode)
                    val canEditQueue = lanSessionState.isCurrentUserAdmin
                    val isCurrentTrackLanNonOwned = remember(
                        playbackState.currentTrack,
                        playbackState.currentQueueIndex,
                        playbackState.queueEntryIds,
                        lanSessionState.isActive,
                        lanSessionState.mode,
                        lanSessionState.localIp,
                        lanSessionState.sharedQueueEntries
                    ) {
                        viewModel.isCurrentTrackLanNonOwned()
                    }
                    val matchedLocalTrackForCurrentLan = remember(
                        isCurrentTrackLanNonOwned,
                        playbackState.currentTrack,
                        uiState.tracks,
                        uiState.favorites,
                        lanSessionState.isActive
                    ) {
                        if (!isCurrentTrackLanNonOwned) {
                            null
                        } else {
                            viewModel.findMatchedLocalTrackForLan(playbackState.currentTrack)
                        }
                    }
                    val effectiveIsCurrentTrackLanNonOwned = isCurrentTrackLanNonOwned && matchedLocalTrackForCurrentLan == null
                    val currentTrackFavoriteOverride = when {
                        matchedLocalTrackForCurrentLan != null -> matchedLocalTrackForCurrentLan.isFavorite
                        isCurrentTrackLanNonOwned -> false
                        else -> null
                    }
                    if (shouldShowPlayerContainer) {
                        UnifiedExpandablePlayerHost(
                            playbackState = playbackState,
                            playbackProgressFlow = viewModel.playbackProgress,
                            glowColors = glowColors,
                            lyrics = uiState.currentLyrics,
                            isLyricsSynced = uiState.currentLyricsSynced,
                            hasWordTiming = uiState.currentLyricsHasWordTiming,
                            isLyricsLoading = uiState.isLyricsLoading,
                            lyricsSourceName = uiState.currentLyricsSource,
                            sleepTimerSec = uiState.sleepTimerSec,
                            isLanSessionActive = lanSessionState.isActive,
                            isCastSessionActive = castSessionState.isActive,
                            canEditQueue = canEditQueue,
                            playerCoverBrightness = uiState.playerCoverBrightness,
                            coverGlowIntensity = uiState.coverGlowIntensity,
                            isPlayerExpanded = uiState.isPlayerExpanded,
                            collapsedMiniBoundsInRoot = if (isLandscape) landscapeMiniAnchorBoundsInRoot else null,
                            onMeasuredMiniHeightDp = { measuredMiniHeightDp = it },
                            onSetPlayerExpanded = { viewModel.setPlayerExpanded(it) },
                            onTogglePlayPause = { viewModel.togglePlayPause() },
                            onSkipNext = { viewModel.skipNext() },
                            onSkipPrevious = { viewModel.skipPrevious() },
                            onSeekTo = { viewModel.seekTo(it) },
                            onToggleShuffle = { viewModel.toggleShuffle() },
                            onToggleRepeat = { viewModel.toggleRepeat() },
                            onSetContinueMatchStrategy = { viewModel.setContinueMatchStrategy(it) },
                            onSetContinueExhaustedAction = { viewModel.setContinueExhaustedAction(it) },
                            onToggleFavorite = { trackId ->
                                viewModel.toggleFavorite(matchedLocalTrackForCurrentLan?.id ?: trackId)
                            },
                            onSetSleepTimer = { viewModel.setSleepTimer(it) },
                            onPlayQueueIndex = { viewModel.playQueueIndex(it) },
                            onPlayFromHistory = { viewModel.playFromHistory(it) },
                            onRemoveQueueIndex = { viewModel.removeQueueIndex(it) },
                            onMoveQueueItem = { from, to -> viewModel.moveQueueItem(from, to) },
                            onRestoreQueueItem = { idx, tr -> viewModel.restoreQueueItem(idx, tr) },
                            onOpenAddToPlaylist = {
                                viewModel.setTrackForAddToPlaylist(matchedLocalTrackForCurrentLan ?: playbackState.currentTrack)
                            },
                            onOpenListenTogether = {
                                viewModel.setShowLanSheet(true)
                            },
                            onOpenCastSheet = {
                                viewModel.setShowCastSheet(true)
                            },
                            isCurrentTrackLanNonOwned = effectiveIsCurrentTrackLanNonOwned,
                            isCurrentTrackFavoriteOverride = currentTrackFavoriteOverride,
                            onRequestDownloadCurrentTrack = {
                                playbackState.currentTrack?.let { viewModel.requestDownloadOrPromptLanTrack(it) }
                            },
                            onRequestFavoriteCurrentLanTrack = {
                                playbackState.currentTrack?.let { viewModel.requestDownloadLanTrackForFavorite(it) }
                            },
                            onRequestAddToPlaylistCurrentLanTrack = {
                                playbackState.currentTrack?.let { viewModel.openAddToPlaylistForLanTrack(it) }
                            },
                            isLyricsPinned = uiState.currentLyricsPinned,
                            isLyricsUserHidden = uiState.currentLyricsUserHidden,
                            onOpenIncorrectLyrics = { viewModel.openLyricsAlternativesSheet(it) },
                            onNavigateToArtist = { viewModel.navigateToArtistFromPlayer(it) },
                            onNavigateToAlbum = { viewModel.navigateToAlbumFromPlayer(it) },
                            onNavigateToPlaylist = { viewModel.navigateToPlaylistFromPlayer(it) }
                        )
                    }

            uiState.artistPhotoPickerArtistName?.let { targetArtistName ->
                ArtistPhotoPickerSheet(
                    artistName = targetArtistName,
                    candidates = uiState.artistPhotoCandidates,
                    isLoading = uiState.isSearchingArtistPhotos,
                    onSelectPhoto = { chosenUrl ->
                        viewModel.setArtistCustomPhoto(targetArtistName, chosenUrl)
                    },
                    onDismiss = {
                        viewModel.dismissArtistPhotoPicker()
                    }
                )
            }

            uiState.activeTagEditorTarget?.let { editorTarget ->
                MetadataEditorScreen(
                    target = editorTarget,
                    tagEngine = viewModel.tagEngine,
                    allLibraryTracks = uiState.tracks,
                    isSaving = uiState.isSavingMetadata,
                    canUndoLastWrite = uiState.lastMetadataUndoSnapshot != null,
                    onlineOrchestrator = viewModel.onlineMetadataOrchestrator,
                    onlineConsentGranted = uiState.onlineMetadataConsentGranted,
                    onlineLookupEnabled = uiState.onlineMetadataLookupEnabled,
                    onGrantOnlineConsent = { viewModel.grantOnlineMetadataConsent() },
                    onWriteSingleTrack = { track, changes, onResult ->
                        viewModel.writeSingleTrackMetadata(track, changes, onResult)
                    },
                    onWriteBatchTracks = { tracks, requests, onProgress, onResult ->
                        viewModel.writeBatchTracksMetadata(tracks, requests, onProgress, onResult)
                    },
                    onUndoLastWrite = { onResult ->
                        viewModel.undoLastMetadataWrite(onResult)
                    },
                    onDismiss = { viewModel.dismissTagEditor() }
                )
            }

            if (uiState.showAddToPlaylistSheet) {
                val isPendingLanPlaylistDownload = uiState.pendingLanAddToPlaylistTrack != null
                AddToPlaylistSheet(
                    track = uiState.trackForAddToPlaylist,
                    selectedTrackIds = uiState.selectedTrackIds.toList(),
                    playlists = uiState.playlists,
                    isPendingLanDownload = isPendingLanPlaylistDownload,
                    onSelectPlaylist = { pl, idsToAdd, skippedCount ->
                        if (isPendingLanPlaylistDownload) {
                            viewModel.startLanDownloadAndAddToPlaylist(pl.id, pl.localizedTitle(appStrings))
                        } else {
                            viewModel.addTracksToPlaylist(pl.id, idsToAdd, skippedCount)
                        }
                    },
                    onRemoveTracksFromPlaylist = { pl, idsToRemove ->
                        viewModel.removeTracksFromPlaylist(pl.id, idsToRemove)
                    },
                    onCreateNewPlaylist = {
                        viewModel.openCreatePlaylistFromAddSheet()
                    },
                    onAddToLibraryOnly = {
                        viewModel.startLanDownloadToLibraryOnly()
                    },
                    onDismiss = {
                        viewModel.dismissAddToPlaylistSheet()
                    }
                )
            }

            if (uiState.showCreatePlaylistSheet) {
                val initialIds = when {
                    uiState.pendingLanAddToPlaylistTrack != null -> emptySet()
                    uiState.trackForAddToPlaylist != null -> setOfNotNull(uiState.trackForAddToPlaylist?.id)
                    else -> uiState.selectedTrackIds
                }
                CreatePlaylistSheet(
                    allTracks = uiState.tracks,
                    initialSelectedTrackIds = initialIds,
                    onCreate = { title, coverUri, trackIds ->
                        viewModel.createPlaylist(title, coverUri, trackIds)
                    },
                    onDismiss = {
                        viewModel.setShowCreatePlaylistSheet(false)
                    }
                )
            }

            if (uiState.isQueueSheetOpen) {
                QueueBottomSheet(
                    queue = playbackState.queue,
                    queueEntryIds = playbackState.queueEntryIds,
                    currentQueueIndex = playbackState.currentQueueIndex,
                    playHistory = playbackState.playHistory,
                    currentTrackId = playbackState.currentTrack?.id,
                    glowColors = glowColors,
                    isPlaying = playbackState.isPlaying,
                    canEditQueue = canEditQueue,
                    playbackSource = playbackState.playbackSource,
                    onTrackSelect = { viewModel.playQueueIndex(it) },
                    onPlayFromHistory = { viewModel.playFromHistory(it) },
                    onRemoveTrack = { viewModel.removeQueueIndex(it) },
                    onMoveQueueItem = { from, to -> viewModel.moveQueueItem(from, to) },
                    onRestoreQueueItem = { idx, tr -> viewModel.restoreQueueItem(idx, tr) },
                    onDismiss = { viewModel.setQueueSheetOpen(false) }
                )
            }

            if (uiState.showLanSheet) {
                LanListenTogetherSheet(
                    sessionState = lanSessionState,
                    allTracks = uiState.tracks,
                    localQueueCount = playbackState.queue.size,
                    glowColor = glowColors.primary,
                    userProfile = uiState.userProfile,
                    friends = uiState.friends,
                    discoveredPeers = discoveredLanPeers,
                    onUpdateDisplayName = { viewModel.updateUserDisplayName(it) },
                    onAvatarUriSelected = { viewModel.updateUserAvatar(it) },
                    onAvatarBitmapCropped = { viewModel.updateUserAvatarWithBitmap(it) },
                    onAddFriendByIdentifier = { identifier, optionalName ->
                        viewModel.addFriendByIdentifier(identifier, optionalName)
                    },
                    onAddFriendFromMember = { member -> viewModel.addFriendFromMember(member) },
                    onAddFriendFromPeer = { peer -> viewModel.addFriendFromPeer(peer) },
                    onListenTogetherWithFriend = { peer -> viewModel.listenTogetherWithFriend(peer) },
                    onJoinDiscoveredRoom = { room -> viewModel.joinLanRoom(room.roomCode, room.ipAddress) },
                    onStartHosting = { mode, includeQueue, visibility ->
                        viewModel.startLanHost(mode, includeQueue, visibility)
                    },
                    onJoinByCode = { code -> viewModel.joinLanRoom(code) },
                    onQuickConnectPayload = { viewModel.handleQuickConnectPayload(it) },
                    onEnsureQuickConnectServerActive = { viewModel.ensureQuickConnectServerActive() },
                    onStopSession = { viewModel.leaveLanSession() },
                    onAddTrackToLanQueue = { track -> viewModel.addTrackToLanSharedQueue(track) },
                    onClearLanCache = { viewModel.clearLanCache() },
                    onDismiss = { viewModel.setShowLanSheet(false) }
                )
            }

            if (uiState.showNetworkModeChooserDialog) {
                LanOrCastModeChooserDialog(
                    isCastActive = castSessionState.isActive,
                    isLanActive = lanSessionState.isActive,
                    glowColor = glowColors.primary,
                    onSelectCast = {
                        viewModel.setShowNetworkModeChooserDialog(false)
                        viewModel.setShowCastSheet(true)
                    },
                    onSelectListenTogether = {
                        viewModel.setShowNetworkModeChooserDialog(false)
                        viewModel.setShowLanSheet(true)
                    },
                    onDismiss = { viewModel.setShowNetworkModeChooserDialog(false) }
                )
            }

            if (uiState.showCastSheet) {
                LanCastSheet(
                    castSessionState = castSessionState,
                    discoveredReceivers = discoveredCastReceivers,
                    userProfile = uiState.userProfile,
                    glowColor = glowColors.primary,
                    canOneClickCast = { receiver -> viewModel.canOneClickCastToReceiver(receiver) },
                    onRefreshReceivers = { viewModel.refreshCastReceivers() },
                    onConnectOneClick = { receiver -> viewModel.connectCastOneClick(receiver) },
                    onConnectByCode = { code -> viewModel.connectCastByCode(code) },
                    onQuickConnectPayload = { viewModel.handleQuickConnectPayload(it) },
                    onEnsureQuickConnectServerActive = { viewModel.ensureQuickConnectServerActive() },
                    onChangeCastVolume = { vol -> viewModel.setCastVolume(vol) },
                    onStopCasting = { viewModel.leaveCastSession() },
                    onDismiss = { viewModel.setShowCastSheet(false) }
                )
            }

            if (uiState.showLyricsAlternativesSheet) {
                LyricsAlternativesSheet(
                    track = playbackState.currentTrack,
                    alternatives = uiState.lyricsAlternatives,
                    isSearching = uiState.isSearchingLyricsAlternatives,
                    isPinned = uiState.currentLyricsPinned,
                    isUserHidden = uiState.currentLyricsUserHidden,
                    expandCustomQuery = uiState.expandCustomQueryInAlternativesSheet,
                    glowColor = glowColors.primary,
                    onSelectCandidate = { viewModel.selectLyricsAlternative(it) },
                    onRestoreAuto = { viewModel.restoreAutoLyricsChoiceForCurrentTrack() },
                    onHideLyrics = { viewModel.hideLyricsForCurrentTrack() },
                    onSearchCustomQuery = { title, artist -> viewModel.searchLyricsAlternatives(title, artist) },
                    onDismiss = { viewModel.dismissLyricsAlternativesSheet() }
                )
            }

            val syncTargetTrack = playbackState.currentTrack
            if (uiState.showLyricsSyncEditor && syncTargetTrack != null) {
                LyricsSyncEditorScreen(
                    track = syncTargetTrack,
                    initialLyrics = uiState.currentLyrics,
                    initialIsSynced = uiState.currentLyricsSynced,
                    initialMode = uiState.lyricsSyncEditorMode,
                    isPlaying = playbackState.isPlaying,
                    positionMsProvider = { viewModel.playbackProgress.value.positionMs },
                    glowColor = glowColors.primary,
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onSeekTo = { viewModel.seekTo(it) },
                    onSetPlaybackSpeed = { viewModel.setPlaybackSpeed(it) },
                    onSaveSync = { syncedLines -> viewModel.saveManualLyricsSync(syncedLines) },
                    onDismiss = { viewModel.dismissLyricsSyncEditor() }
                )
            }

            val pendingLanReq = uiState.pendingLanPlayRequest
            if (pendingLanReq != null) {
                val palette = AppTheme.colors
                AlertDialog(
                    onDismissRequest = { viewModel.dismissLanPlayRequest() },
                    containerColor = palette.card,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textPrimary.copy(alpha = 0.85f),
                    title = {
                        Text(
                            text = appStrings.lanInterceptPlayDialogTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = pendingLanReq.title,
                                color = palette.readableAccent(glowColors.primary, forText = true),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = appStrings.lanInterceptPlayDialogSubtitle(
                                    pendingLanReq.title,
                                    pendingLanReq.tracksToQueue.size
                                ),
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    viewModel.confirmLanPlayRequest(com.dentarune.player.lan.LanAddPlacement.ADD_END)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = glowColors.primary,
                                    contentColor = palette.onAccent
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = appStrings.lanActionAddEnd,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (lanSessionState.isCurrentUserAdmin) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.confirmLanPlayRequest(com.dentarune.player.lan.LanAddPlacement.PLAY_NEXT)
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = palette.textPrimary
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        glowColors.primary.copy(alpha = 0.55f)
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = appStrings.lanActionPlayNext,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.confirmLanPlayRequest(com.dentarune.player.lan.LanAddPlacement.PLAY_NOW)
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = glowColors.primary
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        glowColors.primary.copy(alpha = 0.55f)
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = appStrings.lanActionPlayNow,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { viewModel.dismissLanPlayRequest() }) {
                            Text(
                                text = appStrings.cancelAction,
                                color = palette.textSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                )
            }

            val pendingLanDownload = uiState.pendingLanDownloadPrompt
            if (pendingLanDownload != null) {
                val palette = AppTheme.colors
                AlertDialog(
                    onDismissRequest = { viewModel.dismissLanDownloadPrompt() },
                    containerColor = palette.card,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textPrimary.copy(alpha = 0.85f),
                    title = {
                        Text(
                            text = appStrings.lanRequestDownloadTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = pendingLanDownload.track.displayTitle,
                                color = palette.readableAccent(glowColors.primary, forText = true),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = appStrings.lanRequestDownloadMessage(
                                    trackTitle = pendingLanDownload.track.displayTitle,
                                    ownerName = pendingLanDownload.ownerName
                                ),
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = { viewModel.confirmLanDownloadPrompt() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = glowColors.primary,
                                contentColor = palette.onAccent
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("lan_request_download_confirm_button")
                        ) {
                            Text(
                                text = appStrings.lanRequestDownloadConfirmButton,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { viewModel.dismissLanDownloadPrompt() },
                            modifier = Modifier.testTag("lan_request_download_cancel_button")
                        ) {
                            Text(
                                text = appStrings.cancelAction,
                                color = palette.textSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                )
            }

            val pendingLanAlbumChoice = uiState.pendingLanAlbumDownloadChoice
            if (pendingLanAlbumChoice != null) {
                val palette = AppTheme.colors
                AlertDialog(
                    onDismissRequest = { viewModel.dismissLanAlbumDownloadChoice() },
                    containerColor = palette.card,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textPrimary.copy(alpha = 0.85f),
                    title = {
                        Text(
                            text = appStrings.lanAlbumDownloadChoiceTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = pendingLanAlbumChoice.albumTitle,
                                color = palette.readableAccent(glowColors.primary, forText = true),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = appStrings.lanAlbumDownloadChoiceMessage(
                                    trackTitle = pendingLanAlbumChoice.track.displayTitle,
                                    albumTitle = pendingLanAlbumChoice.albumTitle,
                                    trackCount = pendingLanAlbumChoice.albumTracks.size
                                ),
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { viewModel.confirmLanAlbumDownloadChoice(true) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = glowColors.primary,
                                    contentColor = palette.onAccent
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("lan_download_entire_album_button")
                            ) {
                                Text(
                                    text = appStrings.lanDownloadEntireAlbumOption(pendingLanAlbumChoice.albumTracks.size),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = { viewModel.confirmLanAlbumDownloadChoice(false) },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = palette.textPrimary
                                ),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    glowColors.primary.copy(alpha = 0.55f)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("lan_download_single_track_only_button")
                            ) {
                                Text(
                                    text = appStrings.lanDownloadSingleTrackOnlyOption,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(
                            onClick = { viewModel.dismissLanAlbumDownloadChoice() },
                            modifier = Modifier.testTag("lan_album_download_choice_cancel_button")
                        ) {
                            Text(
                                text = appStrings.cancelAction,
                                color = palette.textSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                )
            }

            val incomingLanDownload = lanIncomingDownloadRequests.firstOrNull()
            if (incomingLanDownload != null) {
                val palette = AppTheme.colors
                AlertDialog(
                    onDismissRequest = {
                        viewModel.respondToIncomingLanDownloadRequest(incomingLanDownload.requestId, false)
                    },
                    containerColor = palette.card,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textPrimary.copy(alpha = 0.85f),
                    title = {
                        Text(
                            text = appStrings.lanIncomingDownloadTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    },
                    text = {
                        val incomingMsg = if (incomingLanDownload.isAlbumRequest && incomingLanDownload.trackCount > 1) {
                            appStrings.lanIncomingAlbumDownloadMessage(
                                requesterName = incomingLanDownload.requesterName,
                                albumTitle = incomingLanDownload.albumTitle.ifBlank { incomingLanDownload.trackTitle },
                                trackCount = incomingLanDownload.trackCount
                            )
                        } else {
                            appStrings.lanIncomingDownloadMessage(
                                requesterName = incomingLanDownload.requesterName,
                                trackTitle = incomingLanDownload.trackTitle
                            )
                        }
                        Text(
                            text = incomingMsg,
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.respondToIncomingLanDownloadRequest(incomingLanDownload.requestId, true)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = glowColors.primary,
                                contentColor = palette.onAccent
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("lan_incoming_download_allow_button")
                        ) {
                            Text(
                                text = appStrings.notificationPermissionAllowButton,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                viewModel.respondToIncomingLanDownloadRequest(incomingLanDownload.requestId, false)
                            },
                            modifier = Modifier.testTag("lan_incoming_download_deny_button")
                        ) {
                            Text(
                                text = appStrings.lanIncomingDownloadDenyButton,
                                color = palette.textSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                )
            }

            val isAnyModalSheetOpen = uiState.showLanSheet ||
                uiState.showCastSheet ||
                uiState.showNetworkModeChooserDialog ||
                uiState.isQueueSheetOpen ||
                uiState.showAddToPlaylistSheet ||
                uiState.showCreatePlaylistSheet ||
                uiState.artistPhotoPickerArtistName != null ||
                uiState.pendingLanPlayRequest != null ||
                uiState.pendingLanDownloadPrompt != null ||
                uiState.pendingLanAlbumDownloadChoice != null ||
                uiState.showLyricsAlternativesSheet ||
                lanIncomingDownloadRequests.isNotEmpty()

            if (isAnyModalSheetOpen && uiState.activeNotification != null) {
                androidx.compose.ui.window.Popup(
                    alignment = Alignment.TopCenter,
                    properties = androidx.compose.ui.window.PopupProperties(
                        focusable = false,
                        dismissOnBackPress = false,
                        dismissOnClickOutside = false,
                        clippingEnabled = false
                    )
                ) {
                    OneUINotificationBanner(
                        event = uiState.activeNotification,
                        glowColor = glowColors.primary,
                        onDismiss = { viewModel.dismissNotification() }
                    )
                }
            } else {
                OneUINotificationBanner(
                    event = uiState.activeNotification,
                    glowColor = glowColors.primary,
                    onDismiss = { viewModel.dismissNotification() },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .zIndex(100f)
                )
            }
            if (uiState.showFirstLaunchLanguageDialog) {
                FirstLaunchLanguageDialog(
                    initialLanguage = uiState.appLanguage,
                    onConfirmLanguage = { chosenLang ->
                        viewModel.confirmFirstLaunchLanguage(chosenLang)
                    }
                )
            }
        }
                }
                if (showLaunchOverlay) {
                    AppLaunchOverlay(
                        backgroundColor = AppTheme.colors.background,
                        accentColor = glowColors.primary,
                        onRevealContent = { revealMainContent = true },
                        onFinished = { showLaunchOverlay = false }
                    )
                }
                }
}
}
}

@Composable
fun MultiSelectTopBar(
    selectedCount: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onEditBatchTags: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = strings.cancelAction,
                    tint = palette.textPrimary
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Text(
                text = strings.selectedCountTitle(selectedCount),
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (selectedCount > 0) palette.textPrimary else palette.textPrimary.copy(alpha = 0.45f)
                    )
                    .clickable(enabled = selectedCount > 0) { onAddToPlaylist() }
                    .testTag("multiselect_add_to_playlist_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlaylistAdd,
                    contentDescription = strings.toPlaylistShortLabel,
                    tint = palette.background,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(palette.cardElevated)
                    .border(1.dp, palette.border, CircleShape)
                    .clickable { onSelectAll() }
                    .testTag("multiselect_select_all_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DoneAll,
                    contentDescription = strings.selectAllAction,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = strings.optionsLabel,
                        tint = palette.textPrimary
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    modifier = Modifier.background(palette.cardElevated)
                ) {
SpringPopupContent {

                    DropdownMenuItem(
                        text = { Text(strings.addToPlaylistAction, color = palette.textPrimary) },
                        leadingIcon = { Icon(Icons.Default.PlaylistAdd, null, tint = palette.textPrimary) },
                        onClick = {
                            showMenu = false
                            onAddToPlaylist()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.playNextAction, color = palette.textPrimary) },
                        leadingIcon = { Icon(Icons.Default.PlayArrow, null, tint = palette.textPrimary) },
                        onClick = {
                            showMenu = false
                            onPlayNext()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.addToQueueAction, color = palette.textPrimary) },
                        leadingIcon = { Icon(Icons.Default.QueueMusic, null, tint = palette.textPrimary) },
                        onClick = {
                            showMenu = false
                            onAddToQueue()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.editMetadataAction, color = palette.textPrimary) },
                        leadingIcon = { Icon(Icons.Default.Edit, null, tint = palette.textPrimary) },
                        onClick = {
                            showMenu = false
                            onEditBatchTags()
                        }
                    )
                
}
}
            }
        }
    }
}

@Composable
private fun InlineExpandableAlbumItem(
    album: Album,
    isExpanded: Boolean,
    isGridView: Boolean,
    tracks: List<AudioTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    isMultiSelectMode: Boolean,
    selectedTrackIds: Set<Long>,
    onToggleExpand: () -> Unit,
    onPlaySingle: () -> Unit = {},
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit,
    onTrackLongClick: (AudioTrack) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onOpenInfo: () -> Unit,
    onStartMultiSelect: () -> Unit,
    onAddAlbumToPlaylist: () -> Unit,
    onEditAlbumTags: (Album, List<AudioTrack>) -> Unit = { _, _ -> },
    layoutMode: InlineCardLayoutMode = if (isGridView) InlineCardLayoutMode.SQUARE_ASPECT else InlineCardLayoutMode.LIST_WRAP_MAX_HEIGHT,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    var showMenu by remember { mutableStateOf(false) }
    val isFixedBounds = layoutMode == InlineCardLayoutMode.FILL_FIXED_BOUNDS

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isFixedBounds) {
                    Modifier.fillMaxHeight()
                } else {
                    Modifier.animateContentSize(
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f)
                    )
                }
            )
    ) {
        if (!isExpanded) {
            if (isGridView) {
                AlbumGridItem(
                    album = album,
                    onClick = onToggleExpand,
                    onPlayClick = onPlaySingle
                )
            } else {
                AlbumListItem(
                    album = album,
                    onClick = onToggleExpand
                )
            }
        }

        val albumExpandEnter = if (isFixedBounds) {
            fadeIn(tween(220)) + scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
            )
        } else {
            expandVertically(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
            ) + scaleIn(
                initialScale = 0.92f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
            ) + fadeIn(tween(220))
        }
        val albumExpandExit = if (isFixedBounds) {
            fadeOut(tween(150)) + scaleOut(targetScale = 0.92f, animationSpec = tween(150))
        } else {
            shrinkVertically(
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f)
            ) + fadeOut(tween(150))
        }

        val gridExpandState = if (isGridView && isExpanded) {
            remember(album.id) {
                MutableTransitionState(false).apply { targetState = true }
            }
        } else {
            null
        }

        val expandedAlbumContent: @Composable () -> Unit = {
            val subtitle = if (album.isSingle) {
                "${album.displayArtist} • ${album.localizedTypeLabel(strings)}"
            } else {
                "${album.displayArtist} • ${album.localizedTypeLabel(strings)} • ${strings.formatTracks(tracks.size)}"
            }
            InlineExpandedSquareCard(
                title = album.displayTitle,
                subtitle = subtitle,
                coverUri = album.albumArtUri,
                placeholderIcon = Icons.Default.Album,
                tracks = tracks,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                isMultiSelectMode = isMultiSelectMode,
                selectedTrackIds = selectedTrackIds,
                showAlbumTrackNumbers = true,
                layoutMode = layoutMode,
                onCollapse = onToggleExpand,
                onPlayAll = { if (tracks.isNotEmpty()) onTrackClick(tracks.first(), tracks) },
                onShuffleAll = { if (tracks.isNotEmpty()) onShufflePlay(tracks) },
                onTrackClick = onTrackClick,
                onTrackLongClick = onTrackLongClick,
                onToggleFavorite = onToggleFavorite,
                showOptionsMenu = showMenu,
                onOptionsClick = { showMenu = true },
                onDismissOptionsMenu = { showMenu = false },
                optionsMenuContent = {
                    DropdownMenuItem(
                        text = { Text(strings.infoShortLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
                        leadingIcon = { Icon(Icons.Default.Info, null, tint = palette.textPrimary, modifier = Modifier.size(19.dp)) },
                        onClick = {
                            showMenu = false
                            onOpenInfo()
                        },
                        modifier = Modifier.staggeredMenuEntry(0)
                    )
                    DropdownMenuItem(
                        text = { Text(strings.selectShortLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
                        leadingIcon = { Icon(Icons.Default.CheckCircle, null, tint = palette.textPrimary, modifier = Modifier.size(19.dp)) },
                        onClick = {
                            showMenu = false
                            onStartMultiSelect()
                        },
                        modifier = Modifier.staggeredMenuEntry(1)
                    )
                    DropdownMenuItem(
                        text = { Text(strings.toPlaylistShortLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
                        leadingIcon = { Icon(Icons.Default.PlaylistAdd, null, tint = palette.textPrimary, modifier = Modifier.size(20.dp)) },
                        onClick = {
                            showMenu = false
                            onAddAlbumToPlaylist()
                        },
                        modifier = Modifier.staggeredMenuEntry(2)
                    )
                    DropdownMenuItem(
                        text = { Text(strings.editMetadataAction, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
                        leadingIcon = { Icon(Icons.Default.Edit, null, tint = palette.textPrimary, modifier = Modifier.size(19.dp)) },
                        onClick = {
                            showMenu = false
                            onEditAlbumTags(album, tracks)
                        },
                        modifier = Modifier.staggeredMenuEntry(3)
                    )
                }
            )
        }

        if (gridExpandState != null) {
            AnimatedVisibility(
                visibleState = gridExpandState,
                modifier = if (isFixedBounds) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
                enter = albumExpandEnter,
                exit = albumExpandExit
            ) {
                expandedAlbumContent()
            }
        } else {
            AnimatedVisibility(
                visible = isExpanded,
                modifier = if (isFixedBounds) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
                enter = albumExpandEnter,
                exit = albumExpandExit
            ) {
                expandedAlbumContent()
            }
        }
    }
}

@Composable
private fun InlineExpandablePlaylistItem(
    playlist: Playlist,
    isExpanded: Boolean,
    isGridView: Boolean,
    tracks: List<AudioTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    isMultiSelectMode: Boolean,
    selectedTrackIds: Set<Long>,
    onToggleExpand: () -> Unit,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit,
    onTrackLongClick: (AudioTrack) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onOpenInfo: () -> Unit,
    onStartMultiSelect: () -> Unit,
    onUpdateCover: (String) -> Unit,
    onDeletePlaylist: () -> Unit,
    onEditPlaylistTags: (List<AudioTrack>) -> Unit = {},
    layoutMode: InlineCardLayoutMode = if (isGridView) InlineCardLayoutMode.SQUARE_ASPECT else InlineCardLayoutMode.LIST_WRAP_MAX_HEIGHT,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    var showMenu by remember { mutableStateOf(false) }
    val isFixedBounds = layoutMode == InlineCardLayoutMode.FILL_FIXED_BOUNDS

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onUpdateCover(uri.toString())
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isFixedBounds) {
                    Modifier.fillMaxHeight()
                } else {
                    Modifier.animateContentSize(
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f)
                    )
                }
            )
    ) {
        if (!isExpanded) {
            if (isGridView) {
                PlaylistGridItem(
                    playlist = playlist,
                    onClick = onToggleExpand
                )
            } else {
                PlaylistListItem(
                    playlist = playlist,
                    onClick = onToggleExpand
                )
            }
        }

        val playlistExpandEnter = if (isFixedBounds) {
            fadeIn(tween(220)) + scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
            )
        } else {
            expandVertically(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
            ) + scaleIn(
                initialScale = 0.92f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
            ) + fadeIn(tween(220))
        }
        val playlistExpandExit = if (isFixedBounds) {
            fadeOut(tween(150)) + scaleOut(targetScale = 0.92f, animationSpec = tween(150))
        } else {
            shrinkVertically(
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f)
            ) + fadeOut(tween(150))
        }

        val gridExpandState = if (isGridView && isExpanded) {
            remember(playlist.id) {
                MutableTransitionState(false).apply { targetState = true }
            }
        } else {
            null
        }

        val expandedPlaylistContent: @Composable () -> Unit = {
            val subtitle = "${strings.formatTracks(tracks.size)} • ${if (playlist.isSystemFavorites) strings.favoritesPlaylistTitle else strings.customPlaylistBadge}"
            InlineExpandedSquareCard(
                title = playlist.localizedTitle(strings),
                subtitle = subtitle,
                coverUri = playlist.coverUri,
                placeholderIcon = Icons.Default.QueueMusic,
                tracks = tracks,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                isMultiSelectMode = isMultiSelectMode,
                selectedTrackIds = selectedTrackIds,
                layoutMode = layoutMode,
                onCollapse = onToggleExpand,
                onPlayAll = { if (tracks.isNotEmpty()) onTrackClick(tracks.first(), tracks) },
                onShuffleAll = { if (tracks.isNotEmpty()) onShufflePlay(tracks) },
                onTrackClick = onTrackClick,
                onTrackLongClick = onTrackLongClick,
                onToggleFavorite = onToggleFavorite,
                showOptionsMenu = showMenu,
                onOptionsClick = { showMenu = true },
                onDismissOptionsMenu = { showMenu = false },
                optionsMenuContent = {
                    DropdownMenuItem(
                        text = { Text(strings.infoShortLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
                        leadingIcon = { Icon(Icons.Default.Info, null, tint = palette.textPrimary, modifier = Modifier.size(19.dp)) },
                        onClick = {
                            showMenu = false
                            onOpenInfo()
                        },
                        modifier = Modifier.staggeredMenuEntry(0)
                    )
                    if (tracks.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text(strings.selectShortLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
                            leadingIcon = { Icon(Icons.Default.CheckCircle, null, tint = palette.textPrimary, modifier = Modifier.size(19.dp)) },
                            onClick = {
                                showMenu = false
                                onStartMultiSelect()
                            },
                            modifier = Modifier.staggeredMenuEntry(1)
                        )
                        DropdownMenuItem(
                            text = { Text(strings.editMetadataAction, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
                            leadingIcon = { Icon(Icons.Default.Edit, null, tint = palette.textPrimary, modifier = Modifier.size(19.dp)) },
                            onClick = {
                                showMenu = false
                                onEditPlaylistTags(tracks)
                            },
                            modifier = Modifier.staggeredMenuEntry(2)
                        )
                    }
                    if (!playlist.isSystemFavorites) {
                        DropdownMenuItem(
                            text = { Text(strings.changeCoverLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
                            onClick = {
                                showMenu = false
                                photoPickerLauncher.launch("image/*")
                            },
                            modifier = Modifier.staggeredMenuEntry(2)
                        )
                        DropdownMenuItem(
                            text = { Text(strings.deletePlaylistLabel, color = Color(0xFFF43F5E), fontWeight = FontWeight.Medium) },
                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color(0xFFF43F5E), modifier = Modifier.size(19.dp)) },
                            onClick = {
                                showMenu = false
                                onDeletePlaylist()
                            },
                            modifier = Modifier.staggeredMenuEntry(3)
                        )
                    }
                }
            )
        }

        if (gridExpandState != null) {
            AnimatedVisibility(
                visibleState = gridExpandState,
                modifier = if (isFixedBounds) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
                enter = playlistExpandEnter,
                exit = playlistExpandExit
            ) {
                expandedPlaylistContent()
            }
        } else {
            AnimatedVisibility(
                visible = isExpanded,
                modifier = if (isFixedBounds) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
                enter = playlistExpandEnter,
                exit = playlistExpandExit
            ) {
                expandedPlaylistContent()
            }
        }
    }
}

@Composable
fun LibraryContentView(
    uiState: com.dentarune.player.ui.viewmodel.MusicUiState,
    playbackState: com.dentarune.player.data.model.PlaybackUiState,
    isGridView: Boolean,
    gridColumns: Int,
    glowColor: Color = Color.White,
    albumFilterMode: Int = 0,
    onAlbumFilterModeChange: (Int) -> Unit = {},
    showTopControlsBar: Boolean = true,
    listBottomInset: Dp? = null,
    onToggleViewMode: () -> Unit = {},
    onSelectGridColumns: (Int) -> Unit = {},
    onOpenSortSheet: () -> Unit = {},
    playlistsListState: androidx.compose.foundation.lazy.LazyListState,
    playlistsGridState: LazyGridState,
    albumsListState: androidx.compose.foundation.lazy.LazyListState,
    albumsGridState: LazyGridState,
    tracksListState: androidx.compose.foundation.lazy.LazyListState,
    tracksGridState: LazyGridState,
    artistsListState: androidx.compose.foundation.lazy.LazyListState,
    artistsGridState: LazyGridState = rememberLazyGridState(),
    onTrackClick: (AudioTrack, List<AudioTrack>, com.dentarune.player.data.model.PlaybackSource) -> Unit,
    onShufflePlay: (List<AudioTrack>, com.dentarune.player.data.model.PlaybackSource) -> Unit,
    onTrackLongClick: (AudioTrack) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onPlaySingle: (Album) -> Unit = {},
    onArtistClick: (Artist) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onOpenInlineAlbumInfo: (Album) -> Unit,
    onOpenInlinePlaylistInfo: (Playlist) -> Unit,
    onStartMultiSelect: () -> Unit,
    onAddAlbumToPlaylist: (List<AudioTrack>) -> Unit,
    onUpdatePlaylistCover: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onEditAlbumTags: (Album, List<AudioTrack>) -> Unit = { _, _ -> },
    onEditPlaylistTags: (List<AudioTrack>) -> Unit = {}
) {
    val appStrings = com.dentarune.player.ui.i18n.LocalAppStrings.current
    val query = remember(uiState.searchQuery) { uiState.searchQuery.trim().lowercase(java.util.Locale.ROOT) }
    val isInlineMode = uiState.detailOpenMode == DetailOpenMode.EXPANDABLE_OVERLAY
    val hasActiveTrack = playbackState.currentTrack != null
    val isLibraryEqualizerActive = playbackState.isPlaying && !uiState.isPlayerExpanded
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val fallbackBottomInset = when {
        uiState.isMultiSelectMode -> 24.dp
        hasActiveTrack -> 164.dp
        else -> 96.dp
    }
    val listBottomPadding = (listBottomInset ?: fallbackBottomInset) + navBottomPadding

    val isLandscape = LocalLayoutProfile.current.isLandscape
    val itemFadeInSpec = remember { tween<Float>(220) }
    val itemPlacementSpec = remember {
        spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.82f, stiffness = 360f)
    }
    val itemFadeOutSpec = remember { tween<Float>(160) }

    AnimatedContent(
        targetState = uiState.currentTab,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            val targetIdx = uiState.tabOrder.indexOf(targetState).takeIf { it >= 0 } ?: targetState.ordinal
            val initialIdx = uiState.tabOrder.indexOf(initialState).takeIf { it >= 0 } ?: initialState.ordinal
            if (isLandscape) {
                oneUiLandscapeTabTransition(direction = if (targetIdx >= initialIdx) 1 else -1)
            } else {
                ((slideInHorizontally(
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 310f)
                ) { width ->
                    if (targetIdx > initialIdx) width / 3 else -width / 3
                } + scaleIn(
                    initialScale = 0.94f,
                    animationSpec = MotionSpecs.morphSpringSpec
                ) + fadeIn(tween(220, easing = MotionSpecs.fluidEasing))) togetherWith (slideOutHorizontally(
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 340f)
                ) { width ->
                    if (targetIdx > initialIdx) -width / 4 else width / 4
                } + scaleOut(
                    targetScale = 0.95f,
                    animationSpec = MotionSpecs.drillScaleOutSpec
                ) + fadeOut(tween(160, easing = MotionSpecs.fluidEasing)))).using(SizeTransform(clip = false))
            }
        },
        label = "MainTabSwitchAnimation"
    ) { tab ->
        when (tab) {
            MainTab.PLAYLISTS -> {
                val filtered = remember(uiState.playlists, query) {
                    if (query.isEmpty()) {
                        uiState.playlists
                    } else {
                        uiState.playlists.filter {
                            it.title.lowercase(java.util.Locale.ROOT).contains(query) ||
                                it.localizedTitle(appStrings).lowercase(java.util.Locale.ROOT).contains(query)
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (showTopControlsBar) {
                        LibrarySortAndViewBar(
                            sortFieldLabel = appStrings.playlistSortFieldLabel(uiState.sortScheme.playlistSortField),
                            sortOrder = uiState.sortScheme.playlistSortOrder,
                            isGridView = isGridView,
                            gridColumns = gridColumns,
                            glowColor = glowColor,
                            onOpenSortSheet = onOpenSortSheet,
                            onToggleViewMode = onToggleViewMode,
                            onSelectGridColumns = onSelectGridColumns
                        )
                    }

                    AnimatedContent(
                        targetState = isGridView to filtered.isEmpty(),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        transitionSpec = {
                            (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220))) togetherWith
                                fadeOut(tween(150))
                        },
                        label = "PlaylistsGridListTransition"
                    ) { (gridMode, empty) ->
                    if (empty) {
                        EmptyTracksView()
                    } else if (gridMode) {
                        val expandedIdx = remember(filtered, isInlineMode, uiState.expandedInlinePlaylistId) {
                            if (!isInlineMode || uiState.expandedInlinePlaylistId == null) {
                                -1
                            } else {
                                filtered.indexOfFirst { it.id == uiState.expandedInlinePlaylistId }
                            }
                        }
                        val packed = remember(filtered, expandedIdx, gridColumns) {
                            computePackedGridLayout(
                                items = filtered,
                                expandedIndex = expandedIdx,
                                columns = gridColumns
                            )
                        }
                        LazyVerticalGrid(
                            state = playlistsGridState,
                            columns = GridCells.Fixed(gridColumns),
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalFadingEdge(playlistsGridState),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = listBottomPadding),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(
                                items = packed.beforeItems,
                                key = { it.id },
                                contentType = { "playlist_grid_item" }
                            ) { playlist ->
                                PlaylistGridItem(
                                    playlist = playlist,
                                    onClick = { onPlaylistClick(playlist) },
                                    modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec)
                                )
                            }

                            packed.expandedItem?.let { expPlaylist ->
                                val renderExpandedCard: @Composable (InlineCardLayoutMode, Modifier) -> Unit = { mode, mod ->
                                    val plTracks = remember(expPlaylist.id, expPlaylist.trackIds, uiState.tracks) {
                                        val trackIdSet = expPlaylist.trackIds.toHashSet()
                                        uiState.tracks.filter { trackIdSet.contains(it.id) }
                                    }
                                    InlineExpandablePlaylistItem(
                                        playlist = expPlaylist,
                                        isExpanded = true,
                                        isGridView = true,
                                        tracks = plTracks,
                                        currentTrackId = playbackState.currentTrack?.id,
                                        isPlaying = isLibraryEqualizerActive,
                                        isMultiSelectMode = uiState.isMultiSelectMode,
                                        selectedTrackIds = uiState.selectedTrackIds,
                                        onToggleExpand = { onPlaylistClick(expPlaylist) },
                                        onTrackClick = { trk, list ->
                                            onTrackClick(
                                                trk,
                                                list,
                                                com.dentarune.player.data.model.PlaybackSource.PlaylistSource(expPlaylist.id, expPlaylist.localizedTitle(appStrings))
                                            )
                                        },
                                        onShufflePlay = { list ->
                                            if (list.isNotEmpty()) {
                                                onShufflePlay(
                                                    list,
                                                    com.dentarune.player.data.model.PlaybackSource.PlaylistSource(expPlaylist.id, expPlaylist.localizedTitle(appStrings))
                                                )
                                            }
                                        },
                                        onTrackLongClick = onTrackLongClick,
                                        onToggleFavorite = onToggleFavorite,
                                        onOpenInfo = { onOpenInlinePlaylistInfo(expPlaylist) },
                                        onStartMultiSelect = onStartMultiSelect,
                                        onUpdateCover = { uri -> onUpdatePlaylistCover(expPlaylist.id, uri) },
                                        onDeletePlaylist = { onDeletePlaylist(expPlaylist.id) },
                                        onEditPlaylistTags = onEditPlaylistTags,
                                        layoutMode = mode,
                                        modifier = mod
                                    )
                                }

                                if (gridColumns >= 3) {
                                    item(
                                        key = "expanded_pair_pl_${expPlaylist.id}",
                                        span = { GridItemSpan(maxLineSpan) },
                                        contentType = { "playlist_expanded_pair" }
                                    ) {
                                        ExpandedGridRowPairBlock(
                                            columns = gridColumns,
                                            blockStartCol = packed.blockStartCol,
                                            horizontalSpacing = 10.dp,
                                            verticalSpacing = 10.dp,
                                            sideItemCount = packed.sideItems.size,
                                            modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec),
                                            expandedContent = { expandedMod ->
                                                renderExpandedCard(InlineCardLayoutMode.FILL_FIXED_BOUNDS, expandedMod)
                                            },
                                            sideItemContent = { sideIdx ->
                                                val sidePlaylist = packed.sideItems[sideIdx]
                                                PlaylistGridItem(
                                                    playlist = sidePlaylist,
                                                    onClick = { onPlaylistClick(sidePlaylist) }
                                                )
                                            }
                                        )
                                    }
                                } else {
                                    item(
                                        key = "expanded_pl_${expPlaylist.id}",
                                        span = { GridItemSpan(minOf(2, maxLineSpan)) },
                                        contentType = { "playlist_expanded_2x2" }
                                    ) {
                                        renderExpandedCard(InlineCardLayoutMode.SQUARE_ASPECT, Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec))
                                    }
                                }
                            }

                            items(
                                items = packed.afterItems,
                                key = { it.id },
                                contentType = { "playlist_grid_item" }
                            ) { playlist ->
                                PlaylistGridItem(
                                    playlist = playlist,
                                    onClick = { onPlaylistClick(playlist) },
                                    modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec)
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = playlistsListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalFadingEdge(playlistsListState),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = listBottomPadding),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filtered, key = { it.id }) { playlist ->
                                if (isInlineMode) {
                                    val isExpanded = playlist.id == uiState.expandedInlinePlaylistId
                                    val plTracks = remember(isExpanded, playlist.trackIds, uiState.tracks) {
                                        if (isExpanded) {
                                            val trackIdSet = playlist.trackIds.toHashSet()
                                            uiState.tracks.filter { trackIdSet.contains(it.id) }
                                        } else {
                                            emptyList()
                                        }
                                    }
                                    InlineExpandablePlaylistItem(
                                        playlist = playlist,
                                        isExpanded = isExpanded,
                                        isGridView = false,
                                        tracks = plTracks,
                                        currentTrackId = playbackState.currentTrack?.id,
                                        isPlaying = isLibraryEqualizerActive,
                                        isMultiSelectMode = uiState.isMultiSelectMode,
                                        selectedTrackIds = uiState.selectedTrackIds,
                                        onToggleExpand = { onPlaylistClick(playlist) },
                                        onTrackClick = { trk, list ->
                                            onTrackClick(
                                                trk,
                                                list,
                                                com.dentarune.player.data.model.PlaybackSource.PlaylistSource(playlist.id, playlist.localizedTitle(appStrings))
                                            )
                                        },
                                        onShufflePlay = { list ->
                                            if (list.isNotEmpty()) {
                                                onShufflePlay(
                                                    list,
                                                    com.dentarune.player.data.model.PlaybackSource.PlaylistSource(playlist.id, playlist.localizedTitle(appStrings))
                                                )
                                            }
                                        },
                                        onTrackLongClick = onTrackLongClick,
                                        onToggleFavorite = onToggleFavorite,
                                        onOpenInfo = { onOpenInlinePlaylistInfo(playlist) },
                                        onStartMultiSelect = onStartMultiSelect,
                                        onUpdateCover = { uri -> onUpdatePlaylistCover(playlist.id, uri) },
                                        onDeletePlaylist = { onDeletePlaylist(playlist.id) },
                                        onEditPlaylistTags = onEditPlaylistTags,
                                        modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec)
                                    )
                                } else {
                                    PlaylistListItem(
                                        playlist = playlist,
                                        onClick = { onPlaylistClick(playlist) },
                                        modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec)
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }

            MainTab.ALBUMS -> {
                val strings = LocalAppStrings.current
                val baseFiltered = remember(uiState.albums, query) {
                    if (query.isEmpty()) {
                        uiState.albums
                    } else {
                        uiState.albums.filter {
                            it.title.lowercase(java.util.Locale.ROOT).contains(query) ||
                                    it.artist.lowercase(java.util.Locale.ROOT).contains(query)
                        }
                    }
                }
                val (albumsOnlyCount, singlesOnlyCount) = remember(baseFiltered) {
                    val aCount = baseFiltered.count { !it.isSingle }
                    aCount to (baseFiltered.size - aCount)
                }

                val filtered = remember(baseFiltered, albumFilterMode) {
                    when (albumFilterMode) {
                        1 -> baseFiltered.filter { !it.isSingle }
                        2 -> baseFiltered.filter { it.isSingle }
                        else -> baseFiltered
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (showTopControlsBar) {

                        val albumFilterScrollState = rememberScrollState()
                        val palette = AppTheme.colors
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalFadingEdges(albumFilterScrollState, edgeWidth = 20.dp)
                                    .horizontalScroll(albumFilterScrollState),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val filterOptions = listOf(
                                    0 to strings.allFilterChip(baseFiltered.size),
                                    1 to strings.albumsFilterChip(albumsOnlyCount),
                                    2 to strings.singlesFilterChip(singlesOnlyCount)
                                )
                                filterOptions.forEach { (mode, label) ->
                                    val isSelected = albumFilterMode == mode
                                    val chipBg by animateColorAsState(
                                        targetValue = if (isSelected) palette.textPrimary else palette.cardElevated,
                                        animationSpec = tween(200),
                                        label = "AlbumFilterChipBg"
                                    )
                                    val chipBorder by animateColorAsState(
                                        targetValue = if (isSelected) palette.textPrimary else palette.border,
                                        animationSpec = tween(200),
                                        label = "AlbumFilterChipBorder"
                                    )
                                    val chipText by animateColorAsState(
                                        targetValue = if (isSelected) palette.background else palette.textSecondary,
                                        animationSpec = tween(200),
                                        label = "AlbumFilterChipText"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(chipBg)
                                            .border(
                                                1.dp,
                                                chipBorder,
                                                RoundedCornerShape(18.dp)
                                            )
                                            .bounceClick(onClick = { onAlbumFilterModeChange(mode) })
                                            .padding(horizontal = 14.dp, vertical = 7.dp)
                                            .testTag("album_filter_$mode"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            color = chipText,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(palette.cardElevated)
                                    .border(1.dp, palette.border, RoundedCornerShape(20.dp))
                                    .bounceClick(onClick = onOpenSortSheet)
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("library_sort_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = strings.catSorting,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            ViewModeToggleButtonWithColumnPicker(
                                isGridView = isGridView,
                                gridColumns = gridColumns,
                                glowColor = glowColor,
                                onToggleViewMode = onToggleViewMode,
                                onSelectGridColumns = onSelectGridColumns
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = isGridView to filtered.isEmpty(),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        transitionSpec = {
                            (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220))) togetherWith
                                fadeOut(tween(150))
                        },
                        label = "AlbumsGridListTransition"
                    ) { (gridMode, empty) ->
                    if (empty) {
                        EmptyTracksView()
                    } else if (gridMode) {
                        val expandedIdx = remember(filtered, isInlineMode, uiState.expandedInlineAlbumId) {
                            if (!isInlineMode || uiState.expandedInlineAlbumId == null) {
                                -1
                            } else {
                                filtered.indexOfFirst { it.id == uiState.expandedInlineAlbumId }
                            }
                        }
                        val packed = remember(filtered, expandedIdx, gridColumns) {
                            computePackedGridLayout(
                                items = filtered,
                                expandedIndex = expandedIdx,
                                columns = gridColumns
                            )
                        }
                        LazyVerticalGrid(
                            state = albumsGridState,
                            columns = GridCells.Fixed(gridColumns),
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalFadingEdge(albumsGridState),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = listBottomPadding),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                items = packed.beforeItems,
                                key = { it.id },
                                contentType = { "album_grid_item" }
                            ) { album ->
                                AlbumGridItem(
                                    album = album,
                                    onClick = { onAlbumClick(album) },
                                    onPlayClick = { onPlaySingle(album) },
                                    modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec)
                                )
                            }

                            packed.expandedItem?.let { expAlbum ->
                                val renderExpandedCard: @Composable (InlineCardLayoutMode, Modifier) -> Unit = { mode, mod ->
                                    val albumTracks = remember(expAlbum.id, uiState.tracks) {
                                        uiState.tracks.filter { it.albumId == expAlbum.id }.sortedForAlbum()
                                    }
                                    InlineExpandableAlbumItem(
                                        album = expAlbum,
                                        isExpanded = true,
                                        isGridView = true,
                                        tracks = albumTracks,
                                        currentTrackId = playbackState.currentTrack?.id,
                                        isPlaying = isLibraryEqualizerActive,
                                        isMultiSelectMode = uiState.isMultiSelectMode,
                                        selectedTrackIds = uiState.selectedTrackIds,
                                        onToggleExpand = { onAlbumClick(expAlbum) },
                                        onTrackClick = { trk, list ->
                                            onTrackClick(
                                                trk,
                                                list,
                                                com.dentarune.player.data.model.PlaybackSource.AlbumSource(expAlbum.id, expAlbum.cleanDisplayTitle)
                                            )
                                        },
                                        onShufflePlay = { list ->
                                            if (list.isNotEmpty()) {
                                                onShufflePlay(
                                                    list,
                                                    com.dentarune.player.data.model.PlaybackSource.AlbumSource(expAlbum.id, expAlbum.cleanDisplayTitle)
                                                )
                                            }
                                        },
                                        onTrackLongClick = onTrackLongClick,
                                        onToggleFavorite = onToggleFavorite,
                                        onOpenInfo = { onOpenInlineAlbumInfo(expAlbum) },
                                        onStartMultiSelect = onStartMultiSelect,
                                        onAddAlbumToPlaylist = { onAddAlbumToPlaylist(albumTracks) },
                                        onEditAlbumTags = onEditAlbumTags,
                                        layoutMode = mode,
                                        modifier = mod
                                    )
                                }

                                if (gridColumns >= 3) {
                                    item(
                                        key = "expanded_pair_alb_${expAlbum.id}",
                                        span = { GridItemSpan(maxLineSpan) },
                                        contentType = { "album_expanded_pair" }
                                    ) {
                                        ExpandedGridRowPairBlock(
                                            columns = gridColumns,
                                            blockStartCol = packed.blockStartCol,
                                            horizontalSpacing = 12.dp,
                                            verticalSpacing = 12.dp,
                                            sideItemCount = packed.sideItems.size,
                                            modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec),
                                            expandedContent = { expandedMod ->
                                                renderExpandedCard(InlineCardLayoutMode.FILL_FIXED_BOUNDS, expandedMod)
                                            },
                                            sideItemContent = { sideIdx ->
                                                val sideAlbum = packed.sideItems[sideIdx]
                                                AlbumGridItem(
                                                    album = sideAlbum,
                                                    onClick = { onAlbumClick(sideAlbum) },
                                                    onPlayClick = { onPlaySingle(sideAlbum) }
                                                )
                                            }
                                        )
                                    }
                                } else {
                                    item(
                                        key = "expanded_alb_${expAlbum.id}",
                                        span = { GridItemSpan(minOf(2, maxLineSpan)) },
                                        contentType = { "album_expanded_2x2" }
                                    ) {
                                        renderExpandedCard(InlineCardLayoutMode.SQUARE_ASPECT, Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec))
                                    }
                                }
                            }

                            items(
                                items = packed.afterItems,
                                key = { it.id },
                                contentType = { "album_grid_item" }
                            ) { album ->
                                AlbumGridItem(
                                    album = album,
                                    onClick = { onAlbumClick(album) },
                                    onPlayClick = { onPlaySingle(album) },
                                    modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec)
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = albumsListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalFadingEdge(albumsListState),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = listBottomPadding),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filtered, key = { it.id }) { album ->
                                if (isInlineMode) {
                                    val isExpanded = album.id == uiState.expandedInlineAlbumId
                                    val albumTracks = remember(isExpanded, album.id, uiState.tracks) {
                                        if (isExpanded) {
                                            uiState.tracks.filter { it.albumId == album.id }.sortedForAlbum()
                                        } else {
                                            emptyList()
                                        }
                                    }
                                    InlineExpandableAlbumItem(
                                        album = album,
                                        isExpanded = isExpanded,
                                        isGridView = false,
                                        tracks = albumTracks,
                                        currentTrackId = playbackState.currentTrack?.id,
                                        isPlaying = isLibraryEqualizerActive,
                                        isMultiSelectMode = uiState.isMultiSelectMode,
                                        selectedTrackIds = uiState.selectedTrackIds,
                                        onToggleExpand = { onAlbumClick(album) },
                                        onTrackClick = { trk, list ->
                                            onTrackClick(
                                                trk,
                                                list,
                                                com.dentarune.player.data.model.PlaybackSource.AlbumSource(album.id, album.cleanDisplayTitle)
                                            )
                                        },
                                        onShufflePlay = { list ->
                                            if (list.isNotEmpty()) {
                                                onShufflePlay(
                                                    list,
                                                    com.dentarune.player.data.model.PlaybackSource.AlbumSource(album.id, album.cleanDisplayTitle)
                                                )
                                            }
                                        },
                                        onTrackLongClick = onTrackLongClick,
                                        onToggleFavorite = onToggleFavorite,
                                        onOpenInfo = { onOpenInlineAlbumInfo(album) },
                                        onStartMultiSelect = onStartMultiSelect,
                                        onAddAlbumToPlaylist = { onAddAlbumToPlaylist(albumTracks) },
                                        onEditAlbumTags = onEditAlbumTags,
                                        modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec)
                                    )
                                } else {
                                    AlbumListItem(
                                        album = album,
                                        onClick = { onAlbumClick(album) },
                                        modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec)
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }

            MainTab.TRACKS -> {
                val filtered = remember(uiState.tracks, query) {
                    if (query.isEmpty()) {
                        uiState.tracks
                    } else {
                        uiState.tracks.filter {
                            it.title.lowercase(java.util.Locale.ROOT).contains(query) ||
                                    it.artist.lowercase(java.util.Locale.ROOT).contains(query) ||
                                    it.album.lowercase(java.util.Locale.ROOT).contains(query)
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (showTopControlsBar) {
                        LibrarySortAndViewBar(
                            sortFieldLabel = appStrings.trackSortFieldLabel(uiState.sortScheme.trackSortField),
                            sortOrder = uiState.sortScheme.trackSortOrder,
                            isGridView = isGridView,
                            gridColumns = gridColumns,
                            glowColor = glowColor,
                            onOpenSortSheet = onOpenSortSheet,
                            onToggleViewMode = onToggleViewMode,
                            onSelectGridColumns = onSelectGridColumns
                        )
                    }

                    AnimatedContent(
                        targetState = isGridView to filtered.isEmpty(),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        transitionSpec = {
                            (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220))) togetherWith
                                fadeOut(tween(150))
                        },
                        label = "TracksGridListTransition"
                    ) { (gridMode, empty) ->
                    if (empty) {
                        EmptyTracksView()
                    } else if (gridMode) {
                        LazyVerticalGrid(
                            state = tracksGridState,
                            columns = GridCells.Fixed(gridColumns),
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalFadingEdge(tracksGridState),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = listBottomPadding),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }, contentType = { "track_grid_item" }) { track ->
                                TrackGridItem(
                                    track = track,
                                    isCurrentTrack = track.id == playbackState.currentTrack?.id,
                                    isPlaying = isLibraryEqualizerActive,
                                    onClick = { onTrackClick(track, filtered, com.dentarune.player.data.model.PlaybackSource.None) },
                                    onToggleFavorite = { onToggleFavorite(track.id) },
                                    isMultiSelectMode = uiState.isMultiSelectMode,
                                    isSelected = uiState.selectedTrackIds.contains(track.id),
                                    onLongClick = { onTrackLongClick(track) },
                                    modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec)
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = tracksListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalFadingEdge(tracksListState),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = listBottomPadding),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filtered, key = { it.id }, contentType = { "track_list_item" }) { track ->
                                TrackListItem(
                                    track = track,
                                    isCurrentTrack = track.id == playbackState.currentTrack?.id,
                                    isPlaying = isLibraryEqualizerActive,
                                    onClick = { onTrackClick(track, filtered, com.dentarune.player.data.model.PlaybackSource.None) },
                                    onToggleFavorite = { onToggleFavorite(track.id) },
                                    isMultiSelectMode = uiState.isMultiSelectMode,
                                    isSelected = uiState.selectedTrackIds.contains(track.id),
                                    onLongClick = { onTrackLongClick(track) },
                                    modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec)
                                )
                            }
                        }
                    }
                    }
                }
            }

            MainTab.ARTISTS -> {
                val filtered = remember(uiState.artists, query) {
                    if (query.isEmpty()) {
                        uiState.artists
                    } else {
                        uiState.artists.filter { it.name.lowercase(java.util.Locale.ROOT).contains(query) }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (showTopControlsBar) {
                        LibrarySortAndViewBar(
                            sortFieldLabel = appStrings.artistSortFieldLabel(uiState.sortScheme.artistSortField),
                            sortOrder = uiState.sortScheme.artistSortOrder,
                            isGridView = isGridView,
                            gridColumns = gridColumns,
                            glowColor = glowColor,
                            onOpenSortSheet = onOpenSortSheet,
                            onToggleViewMode = onToggleViewMode,
                            onSelectGridColumns = onSelectGridColumns
                        )
                    }

                    AnimatedContent(
                        targetState = isGridView to filtered.isEmpty(),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        transitionSpec = {
                            (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220))) togetherWith
                                fadeOut(tween(150))
                        },
                        label = "ArtistsGridListTransition"
                    ) { (gridMode, empty) ->
                    if (empty) {
                        EmptyTracksView()
                    } else if (gridMode) {
                        LazyVerticalGrid(
                            state = artistsGridState,
                            columns = GridCells.Fixed(gridColumns),
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalFadingEdge(artistsGridState),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = listBottomPadding),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.name }, contentType = { "artist_grid_item" }) { artist ->
                                ArtistGridItem(
                                    artist = artist,
                                    onClick = { onArtistClick(artist) },
                                    modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec)
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = artistsListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalFadingEdge(artistsListState),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = listBottomPadding),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filtered, key = { it.name }) { artist ->
                                ArtistListItem(
                                    artist = artist,
                                    onClick = { onArtistClick(artist) },
                                    modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec)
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

@Composable
fun HeroDetailHeader(
    title: String,
    subtitle: String,
    coverUri: String?,
    placeholderIcon: ImageVector,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onOptionsClick: () -> Unit,
    showOptionsMenu: Boolean = false,
    onDismissOptionsMenu: () -> Unit = {},
    optionsMenuContent: (@Composable () -> Unit)? = null,
    expandedHeight: Dp = 340.dp,
    collapseFraction: () -> Float = { 0f },
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val layoutProfile = LocalLayoutProfile.current
    val adaptiveExpandedHeight = if (layoutProfile.isShortLandscape) minOf(expandedHeight, 210.dp) else expandedHeight
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(adaptiveExpandedHeight)
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val f = collapseFraction().coerceIn(0f, 1f)
                val currentHeight = (placeable.height * (1f - f)).roundToInt().coerceAtLeast(0)
                val parallaxY = (-placeable.height * f * 0.35f).roundToInt()
                layout(placeable.width, currentHeight) {
                    placeable.placeRelative(0, parallaxY)
                }
            }
            .graphicsLayer {
                val f = collapseFraction().coerceIn(0f, 1f)
                alpha = (1f - f * 1.15f).coerceIn(0f, 1f)
                val scale = 1f + (1f - f) * 0.04f
                scaleX = scale
                scaleY = scale
            }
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
                    modifier = Modifier.size(72.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to palette.background.copy(alpha = 0.25f),
                            0.50f to palette.background.copy(alpha = 0.48f),
                            0.82f to palette.background.copy(alpha = 0.92f),
                            1.0f to palette.background
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .safeTopBarPadding(minTop = 10.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(palette.cardElevated.copy(alpha = 0.84f))
                    .border(1.dp, palette.border, CircleShape)
                    .bounceClick(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = strings.backAction,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Box {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(palette.cardElevated.copy(alpha = 0.84f))
                        .border(1.dp, palette.border, CircleShape)
                        .bounceClick(onClick = onOptionsClick)
                        .testTag("hero_more_options_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = strings.optionsLabel,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (optionsMenuContent != null) {
                    DropdownMenu(
                        expanded = showOptionsMenu,
                        onDismissRequest = onDismissOptionsMenu,
                        shape = RoundedCornerShape(22.dp),
                        containerColor = palette.cardElevated,
                        border = BorderStroke(1.dp, palette.border)
                    ) {
SpringPopupContent {

                        optionsMenuContent()
                    
}
}
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(palette.textPrimary)
                        .bounceClick(onClick = onPlayAll)
                        .testTag("hero_play_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = strings.playAllAction,
                        tint = palette.background,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.cardElevated.copy(alpha = 0.88f))
                        .border(1.dp, palette.border, CircleShape)
                        .bounceClick(onClick = onShuffleAll)
                        .testTag("hero_shuffle_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = strings.shuffleAll,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AlbumDetailView(
    album: Album,
    tracks: List<AudioTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    isMultiSelectMode: Boolean = false,
    selectedTrackIds: Set<Long> = emptySet(),
    bottomOverlayInset: Boolean = true,
    onBack: () -> Unit,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit = {},
    onTrackLongClick: (AudioTrack) -> Unit = {},
    onStartMultiSelect: () -> Unit = {},
    onAddAlbumToPlaylist: () -> Unit = {},
    onEditAlbumTags: (List<AudioTrack>) -> Unit = {},
    onToggleFavorite: (Long) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showInfoScreen by rememberSaveable { mutableStateOf(false) }

    if (showInfoScreen) {
        val typeBadgeStr = if (album.isSingle) {
            album.localizedTypeLabel(strings)
        } else {
            "${album.localizedTypeLabel(strings)} • ${strings.formatTracks(tracks.size)}"
        }
        MediaInfoScreen(
            screenHeaderTitle = if (album.isSingle) strings.singleInfoHeaderTitle else strings.albumInfoHeaderTitle,
            title = album.displayTitle,
            typeBadge = typeBadgeStr,
            coverUri = album.albumArtUri,
            placeholderIcon = Icons.Default.Album,
            tracks = tracks,
            onBack = { showInfoScreen = false },
            hasActiveTrack = bottomOverlayInset && currentTrackId != null,
            onEditTags = {
                showInfoScreen = false
                onEditAlbumTags(tracks)
            }
        )
        return
    }

    BackHandler { onBack() }

    val totalDurationMs = tracks.sumOf { it.durationMs }
    val totalMinutes = totalDurationMs / 60000
    val totalSeconds = (totalDurationMs % 60000) / 1000
    val durationFormatted = strings.formatMinutesSeconds(totalMinutes, totalSeconds)
    val subtitleStr = if (album.isSingle) {
        "${album.displayArtist} • ${album.localizedTypeLabel(strings)} • $durationFormatted"
    } else {
        "${album.displayArtist} • ${album.localizedTypeLabel(strings)} • ${strings.formatTracks(tracks.size)} • $durationFormatted"
    }

    val laconicMenuContent: @Composable () -> Unit = {
        DropdownMenuItem(
            text = { Text(strings.infoShortLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
            leadingIcon = { Icon(Icons.Default.Info, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(19.dp)) },
            onClick = {
                showOptionsMenu = false
                showInfoScreen = true
            },
            modifier = Modifier.staggeredMenuEntry(0)
        )
        DropdownMenuItem(
            text = { Text(strings.selectShortLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
            leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(19.dp)) },
            onClick = {
                showOptionsMenu = false
                onStartMultiSelect()
            },
            modifier = Modifier.staggeredMenuEntry(1)
        )
        DropdownMenuItem(
            text = { Text(strings.toPlaylistShortLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
            leadingIcon = { Icon(Icons.Default.PlaylistAdd, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(20.dp)) },
            onClick = {
                showOptionsMenu = false
                onAddAlbumToPlaylist()
            },
            modifier = Modifier.staggeredMenuEntry(2)
        )
        DropdownMenuItem(
            text = { Text(strings.editMetadataAction, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(19.dp)) },
            onClick = {
                showOptionsMenu = false
                onEditAlbumTags(tracks)
            },
            modifier = Modifier.staggeredMenuEntry(3)
        )
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val albumDetailListState = rememberLazyListState()
    LazyColumn(
        state = albumDetailListState,
        modifier = Modifier
            .fillMaxSize()
            .verticalFadingEdge(albumDetailListState),
        contentPadding = PaddingValues(bottom = (if (bottomOverlayInset && currentTrackId != null && !isMultiSelectMode) 104.dp else 28.dp) + navBottom),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            HeroDetailHeader(
                title = album.displayTitle,
                subtitle = subtitleStr,
                coverUri = album.albumArtUri,
                placeholderIcon = Icons.Default.Album,
                onBack = onBack,
                onPlayAll = { if (tracks.isNotEmpty()) onTrackClick(tracks.first(), tracks) },
                onShuffleAll = { if (tracks.isNotEmpty()) onShufflePlay(tracks) },
                onOptionsClick = { showOptionsMenu = true },
                showOptionsMenu = showOptionsMenu,
                onDismissOptionsMenu = { showOptionsMenu = false },
                optionsMenuContent = laconicMenuContent
            )
        }

        itemsIndexed(tracks, key = { _, item -> item.id }) { index, track ->
            val displayNum = track.trackNumber.takeIf { it > 0 } ?: (index + 1)
            Box(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .animateItem()
            ) {
                TrackListItem(
                    track = track,
                    isCurrentTrack = track.id == currentTrackId,
                    isPlaying = isPlaying,
                    onClick = { onTrackClick(track, tracks) },
                    onToggleFavorite = { onToggleFavorite(track.id) },
                    isMultiSelectMode = isMultiSelectMode,
                    isSelected = selectedTrackIds.contains(track.id),
                    onLongClick = { onTrackLongClick(track) },
                    albumTrackNumber = displayNum
                )
            }
        }
    }
}

@Composable
fun ArtistDetailView(
    artist: Artist,
    tracks: List<AudioTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    isMultiSelectMode: Boolean = false,
    selectedTrackIds: Set<Long> = emptySet(),
    bottomOverlayInset: Boolean = true,
    onBack: () -> Unit,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit = {},
    onTrackLongClick: (AudioTrack) -> Unit = {},
    onStartMultiSelect: () -> Unit = {},
    onEditArtistTags: (List<AudioTrack>) -> Unit = {},
    onToggleFavorite: (Long) -> Unit,
    onFetchDeezerPhoto: () -> Unit,
    onSetCustomPhoto: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    BackHandler { onBack() }
    var showOptionsMenu by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onSetCustomPhoto(uri.toString())
        }
    }

    val effectiveCover = artist.customPhotoUri ?: tracks.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val artistDetailListState = rememberLazyListState()

    LazyColumn(
        state = artistDetailListState,
        modifier = Modifier
            .fillMaxSize()
            .verticalFadingEdge(artistDetailListState),
        contentPadding = PaddingValues(bottom = (if (bottomOverlayInset && currentTrackId != null && !isMultiSelectMode) 104.dp else 28.dp) + navBottom),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            HeroDetailHeader(
                title = artist.displayName,
                subtitle = strings.artistTracksAndReleasesSubtitle(tracks.size, artist.albumCount),
                coverUri = effectiveCover,
                placeholderIcon = Icons.Default.Person,
                onBack = onBack,
                onPlayAll = { if (tracks.isNotEmpty()) onTrackClick(tracks.first(), tracks) },
                onShuffleAll = { if (tracks.isNotEmpty()) onShufflePlay(tracks) },
                onOptionsClick = { showOptionsMenu = true },
                showOptionsMenu = showOptionsMenu,
                onDismissOptionsMenu = { showOptionsMenu = false },
                optionsMenuContent = {
                    DropdownMenuItem(
                        text = { Text(strings.searchPhotoOnlineLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
                        onClick = {
                            showOptionsMenu = false
                            onFetchDeezerPhoto()
                        },
                        modifier = Modifier.staggeredMenuEntry(0)
                    )
                    DropdownMenuItem(
                        text = { Text(strings.pickPhotoGalleryLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
                        onClick = {
                            showOptionsMenu = false
                            photoPickerLauncher.launch("image/*")
                        },
                        modifier = Modifier.staggeredMenuEntry(1)
                    )
                    DropdownMenuItem(
                        text = { Text(strings.selectTracksMenuLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
                        onClick = {
                            showOptionsMenu = false
                            onStartMultiSelect()
                        },
                        modifier = Modifier.staggeredMenuEntry(2)
                    )
                    DropdownMenuItem(
                        text = { Text(strings.editMetadataAction, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(19.dp)) },
                        onClick = {
                            showOptionsMenu = false
                            onEditArtistTags(tracks)
                        },
                        modifier = Modifier.staggeredMenuEntry(3)
                    )
                }
            )
        }

        items(tracks, key = { it.id }) { track ->
            Box(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .animateItem()
            ) {
                TrackListItem(
                    track = track,
                    isCurrentTrack = track.id == currentTrackId,
                    isPlaying = isPlaying,
                    onClick = { onTrackClick(track, tracks) },
                    onToggleFavorite = { onToggleFavorite(track.id) },
                    isMultiSelectMode = isMultiSelectMode,
                    isSelected = selectedTrackIds.contains(track.id),
                    onLongClick = { onTrackLongClick(track) }
                )
            }
        }
    }
}

@Composable
fun PlaylistDetailView(
    playlist: Playlist,
    allTracks: List<AudioTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    isMultiSelectMode: Boolean = false,
    selectedTrackIds: Set<Long> = emptySet(),
    bottomOverlayInset: Boolean = true,
    onBack: () -> Unit,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit = {},
    onTrackLongClick: (AudioTrack) -> Unit = {},
    onStartMultiSelect: () -> Unit = {},
    onToggleFavorite: (Long) -> Unit,
    onUpdateCover: (String) -> Unit,
    onDeletePlaylist: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showInfoScreen by rememberSaveable { mutableStateOf(false) }

    val playlistTracks = remember(playlist.trackIds, allTracks) {
        val trackIdSet = playlist.trackIds.toHashSet()
        allTracks.filter { trackIdSet.contains(it.id) }
    }

    if (showInfoScreen) {
        MediaInfoScreen(
            screenHeaderTitle = strings.playlistInfoHeaderTitle,
            title = playlist.localizedTitle(strings),
            typeBadge = if (playlist.isSystemFavorites) strings.favoritesPlaylistTitle else strings.customPlaylistBadge,
            coverUri = playlist.coverUri,
            placeholderIcon = Icons.Default.QueueMusic,
            tracks = playlistTracks,
            onBack = { showInfoScreen = false },
            hasActiveTrack = bottomOverlayInset && currentTrackId != null
        )
        return
    }

    BackHandler { onBack() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onUpdateCover(uri.toString())
        }
    }

    val subtitleStr = "${strings.formatTracks(playlistTracks.size)} • ${if (playlist.isSystemFavorites) strings.favoritesPlaylistTitle else strings.customPlaylistBadge}"

    val playlistMenuContent: @Composable () -> Unit = {
        DropdownMenuItem(
            text = { Text(strings.infoShortLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
            leadingIcon = { Icon(Icons.Default.Info, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(19.dp)) },
            onClick = {
                showOptionsMenu = false
                showInfoScreen = true
            },
            modifier = Modifier.staggeredMenuEntry(0)
        )
        if (playlistTracks.isNotEmpty()) {
            DropdownMenuItem(
                text = { Text(strings.selectShortLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(19.dp)) },
                onClick = {
                    showOptionsMenu = false
                    onStartMultiSelect()
                },
                modifier = Modifier.staggeredMenuEntry(1)
            )
        }
        if (!playlist.isSystemFavorites) {
            DropdownMenuItem(
                text = { Text(strings.changeCoverLabel, color = palette.textPrimary, fontWeight = FontWeight.Medium) },
                onClick = {
                    showOptionsMenu = false
                    photoPickerLauncher.launch("image/*")
                },
                modifier = Modifier.staggeredMenuEntry(2)
            )
            DropdownMenuItem(
                text = { Text(strings.deletePlaylistLabel, color = Color(0xFFF43F5E), fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color(0xFFF43F5E), modifier = Modifier.size(19.dp)) },
                onClick = {
                    showOptionsMenu = false
                    onDeletePlaylist()
                },
                modifier = Modifier.staggeredMenuEntry(3)
            )
        }
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val playlistDetailListState = rememberLazyListState()
    LazyColumn(
        state = playlistDetailListState,
        modifier = Modifier
            .fillMaxSize()
            .verticalFadingEdge(playlistDetailListState),
        contentPadding = PaddingValues(bottom = (if (bottomOverlayInset && currentTrackId != null && !isMultiSelectMode) 104.dp else 28.dp) + navBottom),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            HeroDetailHeader(
                title = playlist.localizedTitle(strings),
                subtitle = subtitleStr,
                coverUri = playlist.coverUri,
                placeholderIcon = Icons.Default.QueueMusic,
                onBack = onBack,
                onPlayAll = { if (playlistTracks.isNotEmpty()) onTrackClick(playlistTracks.first(), playlistTracks) },
                onShuffleAll = { if (playlistTracks.isNotEmpty()) onShufflePlay(playlistTracks) },
                onOptionsClick = { showOptionsMenu = true },
                showOptionsMenu = showOptionsMenu,
                onDismissOptionsMenu = { showOptionsMenu = false },
                optionsMenuContent = playlistMenuContent
            )
        }

        if (playlistTracks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.emptyPlaylistTracksText,
                        color = palette.textTertiary,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            items(playlistTracks, key = { it.id }) { track ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .animateItem()
                ) {
                    TrackListItem(
                        track = track,
                        isCurrentTrack = track.id == currentTrackId,
                        isPlaying = isPlaying,
                        onClick = { onTrackClick(track, playlistTracks) },
                        onToggleFavorite = { onToggleFavorite(track.id) },
                        isMultiSelectMode = isMultiSelectMode,
                        isSelected = selectedTrackIds.contains(track.id),
                        onLongClick = { onTrackLongClick(track) }
                    )
                }
            }
        }
    }
}

@Composable
fun FolderDetailView(
    folder: AudioFolder,
    tracks: List<AudioTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    isMultiSelectMode: Boolean = false,
    selectedTrackIds: Set<Long> = emptySet(),
    bottomOverlayInset: Boolean = true,
    onBack: () -> Unit,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onTrackLongClick: (AudioTrack) -> Unit = {},
    onToggleFavorite: (Long) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    BackHandler { onBack() }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val folderDetailListState = rememberLazyListState()

    LazyColumn(
        state = folderDetailListState,
        modifier = Modifier
            .fillMaxSize()
            .verticalFadingEdge(folderDetailListState),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = (if (bottomOverlayInset && currentTrackId != null && !isMultiSelectMode) 104.dp else 24.dp) + navBottom
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backAction, tint = palette.textPrimary)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(folder.name, color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(strings.formatTracks(tracks.size), color = palette.textSecondary, fontSize = 13.sp)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        items(tracks, key = { it.id }) { track ->
            TrackListItem(
                track = track,
                isCurrentTrack = track.id == currentTrackId,
                isPlaying = isPlaying,
                onClick = { onTrackClick(track, tracks) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                isMultiSelectMode = isMultiSelectMode,
                isSelected = selectedTrackIds.contains(track.id),
                onLongClick = { onTrackLongClick(track) }
            )
        }
    }
}

@Composable
fun EmptyTracksView() {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val emptyScrollState = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalFadingEdge(emptyScrollState)
            .verticalScroll(emptyScrollState)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(palette.card)
                .border(1.dp, palette.border, RoundedCornerShape(28.dp))
                .padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.cardElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = strings.emptyLibraryTitle,
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = strings.emptyLibrarySubtitle,
                color = palette.textSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun PermissionRationaleView(
    onRequestPermission: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val rationaleScrollState = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalFadingEdge(rationaleScrollState)
            .verticalScroll(rationaleScrollState)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(palette.card)
                .border(1.dp, palette.border, RoundedCornerShape(28.dp))
                .padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.cardElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = strings.permissionAudioTitle,
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = strings.permissionAudioSubtitle,
                color = palette.textSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.textPrimary)
                    .clickable { onRequestPermission() }
                    .padding(vertical = 12.dp)
                    .testTag("grant_permission_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.grantPermissionButton,
                    color = palette.background,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun UnifiedExpandablePlayerHost(
    playbackState: com.dentarune.player.data.model.PlaybackUiState,
    playbackProgressFlow: kotlinx.coroutines.flow.StateFlow<com.dentarune.player.data.model.PlaybackProgress>,
    glowColors: ExtractedGlowColors,
    lyrics: List<com.dentarune.player.data.model.TimedLyric>,
    isLyricsSynced: Boolean,
    hasWordTiming: Boolean,
    isLyricsLoading: Boolean,
    lyricsSourceName: String,
    sleepTimerSec: Int?,
    isLanSessionActive: Boolean,
    isCastSessionActive: Boolean = false,
    canEditQueue: Boolean = true,
    playerCoverBrightness: Float = 1.0f,
    coverGlowIntensity: Float = 0.80f,
    isLyricsPinned: Boolean = false,
    isLyricsUserHidden: Boolean = false,
    onOpenIncorrectLyrics: (expandCustomQuery: Boolean) -> Unit = {},
    isPlayerExpanded: Boolean,
    collapsedMiniBoundsInRoot: Rect? = null,
    onMeasuredMiniHeightDp: (Dp) -> Unit = {},
    onSetPlayerExpanded: (Boolean) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onSetContinueMatchStrategy: (ContinueMatchStrategy) -> Unit = {},
    onSetContinueExhaustedAction: (ContinueExhaustedAction) -> Unit = {},
    onToggleFavorite: (Long) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onPlayFromHistory: (AudioTrack) -> Unit,
    onRemoveQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onRestoreQueueItem: (Int, AudioTrack) -> Unit = { _, _ -> },
    onOpenAddToPlaylist: () -> Unit,
    onOpenListenTogether: () -> Unit,
    onOpenCastSheet: () -> Unit = {},
    isCurrentTrackLanNonOwned: Boolean = false,
    isCurrentTrackFavoriteOverride: Boolean? = null,
    onRequestDownloadCurrentTrack: () -> Unit = {},
    onRequestFavoriteCurrentLanTrack: () -> Unit = {},
    onRequestAddToPlaylistCurrentLanTrack: () -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToAlbum: (Long) -> Unit = {},
    onNavigateToPlaylist: (Long) -> Unit = {}
) {
    val track = playbackState.currentTrack ?: return
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    val expandProgress = remember { Animatable(if (isPlayerExpanded) 1f else 0f) }

    LaunchedEffect(isPlayerExpanded) {
        val target = if (isPlayerExpanded) 1f else 0f
        if (kotlin.math.abs(expandProgress.targetValue - target) > 0.001f) {
            expandProgress.animateTo(
                targetValue = target,
                animationSpec = MotionSpecs.sheetSpringSpec
            )
        }
    }

    var activeSettleJob by remember { mutableStateOf<Job?>(null) }
    val latestIsPlayerExpanded by rememberUpdatedState(isPlayerExpanded)
    val latestOnSetPlayerExpanded by rememberUpdatedState(onSetPlayerExpanded)

    fun settlePlayerTo(target: Float, initialVelocity: Float = 0f) {
        val expand = target >= 0.5f
        latestOnSetPlayerExpanded(expand)
        activeSettleJob?.cancel()
        activeSettleJob = coroutineScope.launch {
            expandProgress.animateTo(
                targetValue = if (expand) 1f else 0f,
                animationSpec = MotionSpecs.sheetSpringSpec,
                initialVelocity = initialVelocity
            )
        }
    }

    val backEnabled by remember {
        derivedStateOf { isPlayerExpanded || expandProgress.value > 0.02f }
    }
    PredictiveBackHandler(enabled = backEnabled) { backEvents ->
        try {
            backEvents.collect { backEvent ->
                val scrubbedProgress = (1f - backEvent.progress * 0.45f).coerceIn(0f, 1f)
                expandProgress.snapTo(scrubbedProgress)
            }
            settlePlayerTo(0f)
        } catch (_: CancellationException) {
            settlePlayerTo(1f)
        }
    }

    var targetArtworkBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var targetArtworkCornerRadius by remember { mutableStateOf(28.dp) }
    var measuredMiniArtworkBounds by remember { mutableStateOf<Rect?>(null) }
    var measuredMiniHeightPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var hostOriginInRoot by remember { mutableStateOf<Offset?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    hostOriginInRoot = coords.positionInRoot()
                }
            }
    ) {
        val screenWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val screenHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val isLandscape = LocalLayoutProfile.current.isLandscape

        val navBarBottomPx = with(density) {
            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx()
        }
        val miniHorizMarginPx = with(density) { 12.dp.toPx() }
        val miniBottomMarginPx = navBarBottomPx + with(density) { 12.dp.toPx() }

        val initialEstimatedPillHeightDp = (66.5f + ((density.fontScale.coerceAtMost(1.3f) - 1f).coerceAtLeast(0f) * 24f)).dp
        val minPillHeightPx = with(density) { 66.5.dp.toPx() }
        val fallbackPillHeightPx = with(density) { initialEstimatedPillHeightDp.toPx() }
        val miniHeightPx = if (measuredMiniHeightPx > 0f) {
            maxOf(minPillHeightPx, measuredMiniHeightPx)
        } else {
            maxOf(minPillHeightPx, fallbackPillHeightPx)
        }
        val miniHeightDpForSlot = with(density) { miniHeightPx.toDp() }
        LaunchedEffect(miniHeightDpForSlot) {
            onMeasuredMiniHeightDp(miniHeightDpForSlot)
        }

        val layoutDirection = LocalLayoutDirection.current
        val systemStartInsetPx = with(density) {
            WindowInsets.navigationBars
                .union(WindowInsets.displayCutout)
                .asPaddingValues()
                .calculateLeftPadding(layoutDirection)
                .toPx()
        }
        val landscapeFallbackWidthPx = with(density) {
            calculateLandscapeMiniPillWidth(maxWidth).toPx()
        }
        val landscapeFallbackStartPx = systemStartInsetPx + with(density) {
            LANDSCAPE_SIDEBAR_START_PADDING.toPx()
        }

        val useLandscapeAnchor = isLandscape &&
            collapsedMiniBoundsInRoot != null &&
            hostOriginInRoot != null &&
            collapsedMiniBoundsInRoot.width > 120f &&
            collapsedMiniBoundsInRoot.width < screenWidthPx * 0.65f

        val miniWidthPx = if (useLandscapeAnchor) {
            collapsedMiniBoundsInRoot!!.width.coerceAtLeast(1f)
        } else if (isLandscape) {
            landscapeFallbackWidthPx.coerceAtLeast(1f)
        } else {
            (screenWidthPx - 2f * miniHorizMarginPx).coerceAtLeast(1f)
        }
        val miniStartLeftPx = if (useLandscapeAnchor) {
            (collapsedMiniBoundsInRoot!!.left - hostOriginInRoot!!.x)
                .coerceIn(0f, (screenWidthPx - miniWidthPx).coerceAtLeast(0f))
        } else if (isLandscape) {
            landscapeFallbackStartPx.coerceIn(0f, (screenWidthPx - miniWidthPx).coerceAtLeast(0f))
        } else {
            miniHorizMarginPx
        }
        val miniStartTopPx = if (useLandscapeAnchor) {
            (collapsedMiniBoundsInRoot!!.top - hostOriginInRoot!!.y)
                .coerceIn(0f, (screenHeightPx - miniHeightPx).coerceAtLeast(0f))
        } else {
            (screenHeightPx - (miniHeightPx + miniBottomMarginPx)).coerceAtLeast(1f)
        }
        val travelRangePx = miniStartTopPx.coerceAtLeast(1f)

        val commitSwipeDistancePx = with(density) { 105.dp.toPx() }.coerceAtLeast(1f)
        val commitProgressDelta = (commitSwipeDistancePx / travelRangePx).coerceIn(0.06f, 0.35f)

        val latestTravelRangePx by rememberUpdatedState(travelRangePx)
        val latestCommitSwipeDistancePx by rememberUpdatedState(commitSwipeDistancePx)
        val latestCommitProgressDelta by rememberUpdatedState(commitProgressDelta)
        val latestMiniWidthPx by rememberUpdatedState(miniWidthPx)
        val latestMiniHeightPx by rememberUpdatedState(miniHeightPx)

        val nestedScrollConnection = remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    val range = latestTravelRangePx
                    if (source == NestedScrollSource.UserInput &&
                        expandProgress.value in 0.05f..0.999f &&
                        available.y != 0f
                    ) {

                        val nextProgress = (expandProgress.value - available.y / range)
                            .coerceIn(0f, 1f)
                        coroutineScope.launch { expandProgress.snapTo(nextProgress) }
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    val range = latestTravelRangePx

                    if (source == NestedScrollSource.UserInput &&
                        expandProgress.value > 0.05f &&
                        available.y > 0f
                    ) {
                        val nextProgress = (expandProgress.value - available.y / range)
                            .coerceIn(0f, 1f)
                        coroutineScope.launch { expandProgress.snapTo(nextProgress) }
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    val range = latestTravelRangePx
                    val commitDelta = latestCommitProgressDelta
                    if (expandProgress.value in 0.001f..0.999f) {
                        val velocityDpPerSec = available.y / density.density
                        val target = when {
                            velocityDpPerSec < -220f -> 1f
                            velocityDpPerSec > 220f -> 0f
                            expandProgress.value <= (1f - commitDelta) -> 0f
                            else -> 1f
                        }
                        val initialProgressVelocity = (-available.y / range).coerceIn(-8f, 8f)
                        settlePlayerTo(target, initialProgressVelocity)
                        return available
                    }
                    return Velocity.Zero
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    val commitDelta = latestCommitProgressDelta
                    if (expandProgress.value in 0.001f..0.999f &&
                        !expandProgress.isRunning &&
                        activeSettleJob?.isActive != true
                    ) {
                        val target = if (expandProgress.value <= (1f - commitDelta)) 0f else 1f
                        settlePlayerTo(target, 0f)
                    }
                    return Velocity.Zero
                }
            }
        }

        val palette = AppTheme.colors
        val themeMode = AppTheme.mode
        val targetGlow = remember(
            glowColors.targetRawCoverColor,
            glowColors.targetPrimary,
            glowColors.targetSecondary,
            glowColors.targetAccent
        ) {
            ExtractedGlowColors(
                primary = glowColors.targetPrimary,
                secondary = glowColors.targetSecondary,
                accent = glowColors.targetAccent,
                rawCoverColor = glowColors.targetRawCoverColor
            )
        }
        val coverGradient = remember(targetGlow, themeMode, playerCoverBrightness) {
            if (themeMode.isCoverPlayerBackground) {
                computeCoverThemeGradient(
                    rawCoverColor = targetGlow.rawCoverColor,
                    isLightTheme = themeMode == AppThemeMode.LIGHT_COVER,
                    darkBrightnessMultiplier = playerCoverBrightness,
                    glowColors = targetGlow
                )
            } else {
                null
            }
        }
        val pillStartBg = palette.pillBackground
        val fullscreenTopBg by animateColorAsState(
            targetValue = coverGradient?.topColor ?: palette.background,
            animationSpec = tween(450),
            label = "PlayerHostTopBg"
        )
        val fullscreenBottomBg by animateColorAsState(
            targetValue = coverGradient?.bottomColor ?: palette.background,
            animationSpec = tween(450),
            label = "PlayerHostBottomBg"
        )
        val animGlowPrimary by animateColorAsState(
            targetValue = glowColors.targetPrimary,
            animationSpec = tween(450),
            label = "PlayerHostGlowPrimary"
        )
        val animGlowSecondary by animateColorAsState(
            targetValue = glowColors.targetSecondary,
            animationSpec = tween(450),
            label = "PlayerHostGlowSecondary"
        )
        val subtleBorderCornerColor = palette.textPrimary.copy(alpha = 0.10f)
        val fullscreenBgBrush = remember(fullscreenTopBg, fullscreenBottomBg) {
            Brush.verticalGradient(listOf(fullscreenTopBg, fullscreenBottomBg))
        }
        val darkCoverOverlayBrush = remember {
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black))
        }
        val borderBrush = remember(animGlowPrimary, animGlowSecondary, subtleBorderCornerColor) {
            Brush.linearGradient(
                listOf(
                    animGlowPrimary.copy(alpha = 0.45f),
                    animGlowSecondary.copy(alpha = 0.22f),
                    subtleBorderCornerColor
                )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val p = expandProgress.value
                    if (p > 0.001f) {
                        drawRect(palette.scrim, alpha = (p * 0.72f).coerceIn(0f, 0.72f))
                    }
                }
        )

        Box(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val p = expandProgress.value.coerceIn(0f, 1f)
                    val currentWidth = lerp(miniWidthPx, screenWidthPx, p).roundToInt().coerceAtLeast(1)
                    val currentHeight = lerp(miniHeightPx, screenHeightPx, p).roundToInt().coerceAtLeast(1)
                    val currentX = lerp(miniStartLeftPx, 0f, p).roundToInt()
                    val currentY = lerp(miniStartTopPx, 0f, p).roundToInt()

                    val placeable = measurable.measure(
                        Constraints.fixed(currentWidth, currentHeight)
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(currentX, currentY)
                    }
                }
                .graphicsLayer {
                    val p = expandProgress.value.coerceIn(0f, 1f)
                    val radiusPx = lerp(36.dp.toPx(), 0f, p)
                    shape = if (p >= 0.995f) androidx.compose.ui.graphics.RectangleShape else RoundedCornerShape(radiusPx)
                    clip = p < 0.995f
                    shadowElevation = if (p >= 0.995f) 0f else lerp(20.dp.toPx(), 0f, p)
                    spotShadowColor = glowColors.primary.copy(alpha = 0.40f)
                }
                .drawWithContent {
                    val p = expandProgress.value.coerceIn(0f, 1f)
                    val colorProgress = (p * 1.25f).coerceIn(0f, 1f)
                    if (fullscreenTopBg == fullscreenBottomBg) {
                        val bgColor = androidx.compose.ui.graphics.lerp(
                            pillStartBg,
                            fullscreenTopBg,
                            colorProgress
                        )
                        drawRect(bgColor)
                    } else if (colorProgress <= 0.001f) {
                        drawRect(pillStartBg)
                    } else if (colorProgress >= 0.999f) {
                        drawRect(brush = fullscreenBgBrush)
                    } else {
                        drawRect(pillStartBg)
                        drawRect(brush = fullscreenBgBrush, alpha = colorProgress)
                    }
                    if (themeMode == AppThemeMode.DARK_COVER && colorProgress > 0.01f) {
                        drawRect(
                            brush = darkCoverOverlayBrush,
                            alpha = (0.60f * colorProgress).coerceIn(0f, 1f)
                        )
                    }
                    drawContent()

                    val borderAlpha = (1f - (p / 0.55f)).coerceIn(0f, 1f)
                    if (borderAlpha > 0.005f) {
                        val radiusPx = lerp(36.dp.toPx(), 0f, p)
                        val strokeWidthPx = 1.dp.toPx()
                        val halfStroke = strokeWidthPx * 0.5f
                        drawRoundRect(
                            brush = borderBrush,
                            topLeft = Offset(halfStroke, halfStroke),
                            size = Size(
                                (size.width - strokeWidthPx).coerceAtLeast(0f),
                                (size.height - strokeWidthPx).coerceAtLeast(0f)
                            ),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = Stroke(width = strokeWidthPx),
                            alpha = borderAlpha
                        )
                    }
                }
                .nestedScroll(nestedScrollConnection)

                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        if (expandProgress.isRunning && expandProgress.value in 0.01f..0.99f) {
                            activeSettleJob?.cancel()
                            coroutineScope.launch { expandProgress.stop() }
                        }
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                        } while (event.changes.any { it.pressed })
                        coroutineScope.launch {
                            withFrameNanos { }
                            if (!expandProgress.isRunning &&
                                activeSettleJob?.isActive != true &&
                                expandProgress.value in 0.001f..0.999f
                            ) {
                                settlePlayerTo(if (latestIsPlayerExpanded) 1f else 0f)
                            }
                        }
                    }
                }

                .pointerInput(Unit) {
                    val velocityTracker = VelocityTracker()
                    var startProgress = 0f
                    var startFingerScreenY = 0f
                    var lastFingerDeltaY = 0f
                    var isGestureValid = false

                    detectVerticalDragGestures(
                        onDragStart = { localOffset ->
                            val currentP = expandProgress.value
                            val mWidth = latestMiniWidthPx
                            val mHeight = latestMiniHeightPx
                            val range = latestTravelRangePx

                            if (currentP < 0.05f) {
                                val insidePillX = localOffset.x in -4f..(mWidth + 4f)
                                val insidePillY = localOffset.y in -4f..(mHeight + 4f)
                                if (!insidePillX || !insidePillY) {
                                    isGestureValid = false
                                    return@detectVerticalDragGestures
                                }
                            }
                            isGestureValid = true
                            lastFingerDeltaY = 0f
                            activeSettleJob?.cancel()
                            coroutineScope.launch { expandProgress.stop() }
                            velocityTracker.resetTracking()
                            startProgress = currentP
                            val currentContainerTopY = range * (1f - currentP)
                            startFingerScreenY = currentContainerTopY + localOffset.y
                        },
                        onVerticalDrag = { change, _ ->
                            if (!isGestureValid) return@detectVerticalDragGestures
                            change.consume()
                            val range = latestTravelRangePx
                            val containerTopNow = range * (1f - expandProgress.value)
                            val currentFingerScreenY = containerTopNow + change.position.y
                            val screenPos = Offset(change.position.x, currentFingerScreenY)
                            velocityTracker.addPosition(change.uptimeMillis, screenPos)

                            val fingerDeltaY = currentFingerScreenY - startFingerScreenY
                            lastFingerDeltaY = fingerDeltaY
                            val newProgress = (startProgress - (fingerDeltaY / range))
                                .coerceIn(0f, 1f)
                            coroutineScope.launch {
                                expandProgress.snapTo(newProgress)
                            }
                        },
                        onDragEnd = {
                            if (!isGestureValid) return@detectVerticalDragGestures
                            isGestureValid = false
                            val range = latestTravelRangePx
                            val commitDist = latestCommitSwipeDistancePx
                            val velocityY = velocityTracker.calculateVelocity().y
                            val velocityDpPerSec = velocityY / density.density
                            val currentP = expandProgress.value
                            val target = when {
                                velocityDpPerSec < -220f -> 1f
                                velocityDpPerSec > 220f -> 0f
                                startProgress < 0.5f -> {

                                    if (-lastFingerDeltaY >= commitDist || currentP >= 0.5f) 1f else 0f
                                }
                                else -> {

                                    if (lastFingerDeltaY >= commitDist || currentP < 0.5f) 0f else 1f
                                }
                            }
                            val initialProgressVelocity = (-velocityY / range).coerceIn(-8f, 8f)
                            settlePlayerTo(target, initialProgressVelocity)
                        },
                        onDragCancel = {
                            if (!isGestureValid) return@detectVerticalDragGestures
                            isGestureValid = false
                            val target = if (expandProgress.value >= 0.5f) 1f else 0f
                            settlePlayerTo(target, 0f)
                        }
                    )
                }
        ) {

            val shouldComposeFullscreen by remember {
                derivedStateOf { expandProgress.value > 0.005f || isPlayerExpanded }
            }
            if (shouldComposeFullscreen) {
                Box(
                    modifier = Modifier
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(
                                Constraints.fixed(
                                    screenWidthPx.roundToInt(),
                                    screenHeightPx.roundToInt()
                                )
                            )
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.place(0, 0)
                            }
                        }
                ) {
                    FullscreenPlayer(
                        playbackState = playbackState,
                        playbackProgressFlow = playbackProgressFlow,
                        glowColors = glowColors,
                        lyrics = lyrics,
                        isLyricsSynced = isLyricsSynced,
                        hasWordTiming = hasWordTiming,
                        isLyricsLoading = isLyricsLoading,
                        lyricsSourceName = lyricsSourceName,
                        isLyricsPinned = isLyricsPinned,
                        isLyricsUserHidden = isLyricsUserHidden,
                        onOpenIncorrectLyrics = onOpenIncorrectLyrics,
                        sleepTimerSec = sleepTimerSec,
                        isLanSessionActive = isLanSessionActive,
                        isCastSessionActive = isCastSessionActive,
                        canEditQueue = canEditQueue,
                        onCollapse = { settlePlayerTo(0f) },
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        onSeekTo = onSeekTo,
                        onToggleShuffle = onToggleShuffle,
                        onToggleRepeat = onToggleRepeat,
                        onSetContinueMatchStrategy = onSetContinueMatchStrategy,
                        onSetContinueExhaustedAction = onSetContinueExhaustedAction,
                        onToggleFavorite = onToggleFavorite,
                        onSetSleepTimer = onSetSleepTimer,
                        onPlayQueueIndex = onPlayQueueIndex,
                        onRemoveQueueIndex = onRemoveQueueIndex,
                        onMoveQueueItem = onMoveQueueItem,
                        onRestoreQueueItem = onRestoreQueueItem,
                        onPlayFromHistory = onPlayFromHistory,
                        onOpenAddToPlaylist = onOpenAddToPlaylist,
                        onOpenListenTogether = onOpenListenTogether,
                        onOpenCastSheet = onOpenCastSheet,
                        isCurrentTrackLanNonOwned = isCurrentTrackLanNonOwned,
                        isCurrentTrackFavoriteOverride = isCurrentTrackFavoriteOverride,
                        onRequestDownloadCurrentTrack = onRequestDownloadCurrentTrack,
                        onRequestFavoriteCurrentLanTrack = onRequestFavoriteCurrentLanTrack,
                        onRequestAddToPlaylistCurrentLanTrack = onRequestAddToPlaylistCurrentLanTrack,
                        onNavigateToArtist = onNavigateToArtist,
                        onNavigateToAlbum = onNavigateToAlbum,
                        onNavigateToPlaylist = onNavigateToPlaylist,
                        expandProgressProvider = { expandProgress.value },
                        onTargetArtworkBoundsChanged = { rect, radius ->
                            targetArtworkBoundsInRoot = rect
                            targetArtworkCornerRadius = radius
                        },
                        renderOwnBackground = false,
                        playerCoverBrightness = playerCoverBrightness,
                        coverGlowIntensity = coverGlowIntensity
                    )
                }
            }

            val shouldComposeMini by remember {
                derivedStateOf { expandProgress.value < 0.45f }
            }
            if (shouldComposeMini) {
                val miniProgressState = playbackProgressFlow.collectAsStateWithLifecycle()

                Box(
                    modifier = Modifier
                        .layout { measurable, constraints ->
                            val targetW = miniWidthPx.roundToInt().coerceAtLeast(1)
                            val placeable = measurable.measure(
                                Constraints(
                                    minWidth = targetW,
                                    maxWidth = targetW,
                                    minHeight = 0,
                                    maxHeight = Constraints.Infinity
                                )
                            )
                            val measuredH = placeable.height.toFloat()
                            if (measuredH > 0f && kotlin.math.abs(measuredMiniHeightPx - measuredH) > 0.5f) {
                                measuredMiniHeightPx = measuredH
                            }
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.place(0, 0)
                            }
                        }
                ) {
                    MiniPlayer(
                        playbackState = playbackState,
                        glowColors = glowColors,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        onExpandPlayer = { settlePlayerTo(1f) },
                        progressProvider = { miniProgressState.value.progress },
                        expandProgressProvider = { expandProgress.value },
                        showArtworkThumbnail = false,
                        useStandaloneContainerChrome = false,
                        onArtworkBoundsInMiniPlayerChanged = { rect ->
                            if (expandProgress.value < 0.08f) {
                                measuredMiniArtworkBounds = rect
                            }
                        }
                    )
                }
            }

            val morphTargetPlayScale by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (playbackState.isPlaying) 1.0f else 0.86f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 260f),
                label = "MorphTargetPlayScale"
            )
            val showMorphingCover by remember {
                derivedStateOf { expandProgress.value < 0.98f }
            }
            if (showMorphingCover) {
                val defaultStartSizePx = with(density) { 46.dp.toPx() }
                val defaultStartLeftPx = with(density) { 14.dp.toPx() }
                val defaultProgressHeightPx = with(density) { 2.5.dp.toPx() }
                val defaultStartTopPx = ((miniHeightPx - defaultProgressHeightPx - defaultStartSizePx) * 0.5f)
                    .coerceAtLeast(with(density) { 9.dp.toPx() })
                val startCornerPx = with(density) { 16.dp.toPx() }

                val fallbackTargetSizePx = if (isLandscape) {
                    with(density) { 140.dp.toPx() }.coerceAtMost(screenHeightPx * 0.42f)
                } else {
                    (screenWidthPx * 0.76f).coerceAtMost(screenHeightPx * 0.40f)
                }
                val fallbackTargetLeftPx = if (isLandscape) {
                    (screenWidthPx * 0.24f) - fallbackTargetSizePx / 2f
                } else {
                    (screenWidthPx - fallbackTargetSizePx) / 2f
                }
                val fallbackTargetTopPx = if (isLandscape) {
                    (screenHeightPx - fallbackTargetSizePx) * 0.34f
                } else {
                    (screenHeightPx - fallbackTargetSizePx) * 0.26f
                }

                Box(
                    modifier = Modifier
                        .layout { measurable, constraints ->
                            val p = expandProgress.value.coerceIn(0f, 1f)
                            val miniRect = measuredMiniArtworkBounds
                            val startLeftPx = miniRect?.left ?: defaultStartLeftPx
                            val startTopPx = miniRect?.top ?: defaultStartTopPx
                            val startWidthPx = miniRect?.width ?: defaultStartSizePx
                            val startHeightPx = miniRect?.height ?: defaultStartSizePx

                            val endRect = targetArtworkBoundsInRoot
                            val rawEndWidthPx = endRect?.width ?: fallbackTargetSizePx
                            val rawEndHeightPx = endRect?.height ?: fallbackTargetSizePx
                            val endWidthPx = rawEndWidthPx * morphTargetPlayScale
                            val endHeightPx = rawEndHeightPx * morphTargetPlayScale

                            val hostOffsetX = hostOriginInRoot?.x ?: 0f
                            val hostOffsetY = hostOriginInRoot?.y ?: 0f

                            val rawEndLeftPx = if (endRect != null) {
                                val currentContainerLeft = lerp(miniStartLeftPx, 0f, p)
                                (endRect.left - hostOffsetX - currentContainerLeft).coerceAtLeast(0f)
                            } else {
                                fallbackTargetLeftPx
                            }
                            val rawEndTopPx = if (endRect != null) {
                                val currentContainerTop = lerp(miniStartTopPx, 0f, p)
                                (endRect.top - hostOffsetY - currentContainerTop).coerceAtLeast(0f)
                            } else {
                                fallbackTargetTopPx
                            }
                            val endLeftPx = rawEndLeftPx + (rawEndWidthPx - endWidthPx) * 0.5f
                            val endTopPx = rawEndTopPx + (rawEndHeightPx - endHeightPx) * 0.5f

                            val curLeft = lerp(startLeftPx, endLeftPx, p).roundToInt()
                            val curTop = lerp(startTopPx, endTopPx, p).roundToInt()
                            val curWidth = lerp(startWidthPx, endWidthPx, p).roundToInt().coerceAtLeast(1)
                            val curHeight = lerp(startHeightPx, endHeightPx, p).roundToInt().coerceAtLeast(1)

                            val placeable = measurable.measure(
                                Constraints.fixed(curWidth, curHeight)
                            )
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.place(curLeft, curTop)
                            }
                        }
                        .graphicsLayer {
                            val p = expandProgress.value.coerceIn(0f, 1f)
                            val endCornerPx = targetArtworkCornerRadius.toPx()
                            val curCornerPx = lerp(startCornerPx, endCornerPx, p)
                            shape = RoundedCornerShape(curCornerPx)
                            clip = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Crossfade(
                        targetState = track.albumArtUri,
                        animationSpec = tween(280),
                        label = "MorphCoverCrossfade"
                    ) { artUri ->
                        if (!artUri.isNullOrBlank()) {
                            val context = LocalContext.current
                            val coverRequest = remember(artUri) {
                                coil.request.ImageRequest.Builder(context)
                                    .data(artUri)
                                    .size(1024, 1024)
                                    .precision(coil.size.Precision.INEXACT)
                                    .memoryCacheKey("cover_1024_$artUri")
                                    .allowHardware(true)
                                    .crossfade(false)
                                    .build()
                            }
                            AsyncImage(
                                model = coverRequest,
                                contentDescription = track.displayTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                animGlowPrimary.copy(alpha = 0.45f),
                                                animGlowSecondary.copy(alpha = 0.45f)
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.fillMaxSize(0.45f)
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
private fun LibrarySortAndViewBar(
    sortFieldLabel: String,
    sortOrder: SortOrder,
    isGridView: Boolean,
    gridColumns: Int,
    glowColor: Color,
    onOpenSortSheet: () -> Unit,
    onToggleViewMode: () -> Unit,
    onSelectGridColumns: (Int) -> Unit
) {
    val palette = AppTheme.colors
    val strings = LocalAppStrings.current
    val arrow = if (sortOrder == SortOrder.ASC) "↑" else "↓"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.cardElevated)
                .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                .bounceClick(onClick = onOpenSortSheet)
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("library_sort_button"),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = strings.catSorting,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "$sortFieldLabel $arrow",
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        ViewModeToggleButtonWithColumnPicker(
            isGridView = isGridView,
            gridColumns = gridColumns,
            glowColor = glowColor,
            onToggleViewMode = onToggleViewMode,
            onSelectGridColumns = onSelectGridColumns
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ViewModeToggleButtonWithColumnPicker(
    isGridView: Boolean,
    gridColumns: Int,
    glowColor: Color,
    onToggleViewMode: () -> Unit,
    onSelectGridColumns: (Int) -> Unit
) {
    val palette = AppTheme.colors
    val strings = LocalAppStrings.current
    val readableGlow = palette.readableAccent(glowColor, forText = true)
    val layoutProfile = com.dentarune.player.ui.layout.LocalLayoutProfile.current
    val columnOptions = if (layoutProfile.isLandscape) listOf(3, 4, 5) else listOf(2, 3, 4)
    var showColumnsMenu by remember { mutableStateOf(false) }

    val toggleBg by animateColorAsState(
        targetValue = if (isGridView) readableGlow.copy(alpha = if (palette.isLight) 0.14f else 0.22f)
        else palette.cardElevated,
        animationSpec = tween(200),
        label = "ViewModeToggleBg"
    )
    val toggleBorder by animateColorAsState(
        targetValue = if (isGridView) readableGlow.copy(alpha = 0.5f) else palette.border,
        animationSpec = tween(200),
        label = "ViewModeToggleBorder"
    )
    val toggleTint by animateColorAsState(
        targetValue = if (isGridView) readableGlow else palette.textSecondary,
        animationSpec = tween(200),
        label = "ViewModeToggleTint"
    )

    Box {
        Box(
            modifier = Modifier
                .animateContentSize(animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f))
                .clip(RoundedCornerShape(18.dp))
                .background(toggleBg)
                .border(
                    1.dp,
                    toggleBorder,
                    RoundedCornerShape(18.dp)
                )
                .combinedClickable(
                    onClick = onToggleViewMode,
                    onLongClick = { showColumnsMenu = true }
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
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
                    tint = toggleTint,
                    modifier = Modifier.size(18.dp)
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = isGridView,
                    enter = scaleIn(initialScale = 0.72f, animationSpec = tween(160)) + fadeIn(tween(160)),
                    exit = scaleOut(targetScale = 0.72f, animationSpec = tween(120)) + fadeOut(tween(120))
                ) {
                    Text(
                        text = "$gridColumns",
                        color = readableGlow,
                        fontSize = 12.sp,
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

@Composable
private fun CompactSortBottomSheet(
    currentTab: MainTab,
    sortScheme: SortScheme,
    glowColor: Color,
    onUpdateSortScheme: (SortScheme) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val readableGlow = palette.readableAccent(glowColor, forText = true)
    val cardShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)

    BackHandler(onBack = onDismiss)

    val currentOrder = when (currentTab) {
        MainTab.PLAYLISTS -> sortScheme.playlistSortOrder
        MainTab.ALBUMS -> sortScheme.albumSortOrder
        MainTab.TRACKS -> sortScheme.trackSortOrder
        MainTab.ARTISTS -> sortScheme.artistSortOrder
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(75f)
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        val sortSheetScrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .statusBarsPadding()
                .clip(cardShape)
                .background(palette.card)
                .border(1.dp, palette.subtleBorder, cardShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .navigationBarsPadding()
                .verticalFadingEdge(sortSheetScrollState, topEdgeHeight = 16.dp, bottomEdgeHeight = 16.dp)
                .verticalScroll(sortSheetScrollState)
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .testTag("compact_sort_bottom_sheet")
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp, bottom = 10.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(palette.textTertiary.copy(alpha = 0.45f))
                    .align(Alignment.CenterHorizontally)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = null,
                        tint = readableGlow,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.catSorting,
                        color = palette.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.closeAction,
                        tint = palette.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SortOrder.entries.forEach { order ->
                    val isSelected = currentOrder == order
                    val icon = if (order == SortOrder.ASC) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward
                    val label = strings.sortOrderLabel(order)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isSelected) readableGlow.copy(alpha = 0.16f) else palette.cardElevated)
                            .border(
                                1.dp,
                                if (isSelected) readableGlow else palette.border,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                val nextScheme = when (currentTab) {
                                    MainTab.PLAYLISTS -> sortScheme.copy(playlistSortOrder = order)
                                    MainTab.ALBUMS -> sortScheme.copy(albumSortOrder = order)
                                    MainTab.TRACKS -> sortScheme.copy(trackSortOrder = order)
                                    MainTab.ARTISTS -> sortScheme.copy(artistSortOrder = order)
                                }
                                onUpdateSortScheme(nextScheme)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) readableGlow else palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            color = if (isSelected) readableGlow else palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (currentTab) {
                MainTab.TRACKS -> {
                    TrackSortField.entries.forEach { field ->
                        val isSelected = sortScheme.trackSortField == field
                        SortFieldOptionRow(
                            label = strings.trackSortFieldLabel(field),
                            isSelected = isSelected,
                            readableGlow = readableGlow,
                            onClick = {
                                onUpdateSortScheme(sortScheme.copy(trackSortField = field))
                                onDismiss()
                            }
                        )
                    }
                }
                MainTab.ALBUMS -> {
                    AlbumSortField.entries.forEach { field ->
                        val isSelected = sortScheme.albumSortField == field
                        SortFieldOptionRow(
                            label = strings.albumSortFieldLabel(field),
                            isSelected = isSelected,
                            readableGlow = readableGlow,
                            onClick = {
                                onUpdateSortScheme(sortScheme.copy(albumSortField = field))
                                onDismiss()
                            }
                        )
                    }
                }
                MainTab.ARTISTS -> {
                    ArtistSortField.entries.forEach { field ->
                        val isSelected = sortScheme.artistSortField == field
                        SortFieldOptionRow(
                            label = strings.artistSortFieldLabel(field),
                            isSelected = isSelected,
                            readableGlow = readableGlow,
                            onClick = {
                                onUpdateSortScheme(sortScheme.copy(artistSortField = field))
                                onDismiss()
                            }
                        )
                    }
                }
                MainTab.PLAYLISTS -> {
                    PlaylistSortField.entries.forEach { field ->
                        val isSelected = sortScheme.playlistSortField == field
                        SortFieldOptionRow(
                            label = strings.playlistSortFieldLabel(field),
                            isSelected = isSelected,
                            readableGlow = readableGlow,
                            onClick = {
                                onUpdateSortScheme(sortScheme.copy(playlistSortField = field))
                                onDismiss()
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SortFieldOptionRow(
    label: String,
    isSelected: Boolean,
    readableGlow: Color,
    onClick: () -> Unit
) {
    val palette = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) readableGlow.copy(alpha = 0.14f) else palette.cardElevated)
            .border(
                1.dp,
                if (isSelected) readableGlow else palette.border,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = if (isSelected) readableGlow else palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = readableGlow,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

