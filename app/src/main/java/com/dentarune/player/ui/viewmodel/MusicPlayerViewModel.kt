package com.dentarune.player.ui.viewmodel

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.dentarune.player.data.model.Album
import com.dentarune.player.data.model.AppThemeMode
import com.dentarune.player.worker.LyricsDownloadWorker
import com.dentarune.player.data.model.Artist
import com.dentarune.player.data.model.AudioFolder
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.GlowThemeMode
import com.dentarune.player.data.model.ListeningStatisticsSummary
import com.dentarune.player.data.model.LyricsDownloadSummary
import com.dentarune.player.data.model.NotificationCategory
import com.dentarune.player.data.model.OneUINotificationEvent
import com.dentarune.player.data.model.ContinueExhaustedAction
import com.dentarune.player.data.model.ContinueMatchStrategy
import com.dentarune.player.data.model.PlaybackProgress
import com.dentarune.player.data.model.PlaybackSource
import com.dentarune.player.data.model.PlaybackState
import com.dentarune.player.data.model.PlaybackUiState
import com.dentarune.player.data.model.MAX_HISTORY_SIZE
import com.dentarune.player.data.model.Playlist
import com.dentarune.player.data.model.RepeatMode
import com.dentarune.player.data.model.SortScheme
import com.dentarune.player.data.model.StatsPeriod
import com.dentarune.player.data.model.TimedLyric
import com.dentarune.player.data.model.VolumeNormalizationPreset
import com.dentarune.player.data.model.buildNormalizedHistory
import com.dentarune.player.data.model.trimUpcomingAutoAppendedEntries
import com.dentarune.player.data.lyrics.LyricsCandidate
import com.dentarune.player.data.lyrics.LyricsProfileComparisonReport
import com.dentarune.player.data.lyrics.LyricsSearchTraceLogger
import com.dentarune.player.data.lyrics.RankedLyricsAlternative
import com.dentarune.player.data.model.computeCanonicalAlbumId
import com.dentarune.player.data.model.findMatchingLocalTrackByMetadata
import com.dentarune.player.data.model.resolvePrimaryAlbumFolderArtist
import com.dentarune.player.data.model.sortedForAlbum
import com.dentarune.player.data.model.sortedWithScheme
import com.dentarune.player.data.repository.ArtistImageCandidate
import com.dentarune.player.data.repository.AudioRepository
import com.dentarune.player.data.cloud.DriveDownloadProgress
import com.dentarune.player.data.cloud.GoogleDriveAccountState
import com.dentarune.player.data.cloud.GoogleDriveRemoteFile
import com.dentarune.player.data.cloud.GoogleDriveRemoteFolder
import com.dentarune.player.data.cloud.GoogleDriveSyncManager
import com.dentarune.player.data.cloud.GoogleDriveSyncProgress
import com.dentarune.player.data.model.FriendEntry
import com.dentarune.player.data.model.LanDiscoveredPeerOrRoom
import com.dentarune.player.data.model.LanRoomVisibility
import com.dentarune.player.data.model.UserProfile
import com.dentarune.player.lan.CastReceiverDevice
import com.dentarune.player.lan.CastSessionState
import com.dentarune.player.lan.LanAddPlacement
import com.dentarune.player.lan.LanCastManager
import com.dentarune.player.lan.LanDiscretePlaybackEvent
import com.dentarune.player.lan.LanDownloadApprovalStatus
import com.dentarune.player.lan.LanFriendJoinResult
import com.dentarune.player.lan.LanIncomingDownloadRequest
import com.dentarune.player.lan.LanListenTogetherManager
import com.dentarune.player.lan.LanPeerMember
import com.dentarune.player.lan.LanPermissionMode
import com.dentarune.player.lan.LanPlaybackSnapshot
import com.dentarune.player.lan.LanQueueEntry
import com.dentarune.player.lan.SequentialQueueCacheManager
import com.dentarune.player.lan.LanSessionMode
import com.dentarune.player.lan.LanSessionState
import android.content.Intent
import android.media.MediaScannerConnection
import android.os.SystemClock
import com.dentarune.player.navigation.ExternalNavigationEvent
import com.dentarune.player.navigation.SettingsScrollTarget
import com.dentarune.player.service.PlaybackService
import com.dentarune.player.service.PlaybackSessionFlushRegistry
import com.dentarune.player.service.VolumeNormalizationController
import com.dentarune.player.ui.components.LyricsSyncEditorMode
import com.dentarune.player.ui.components.QuickConnectMode
import com.dentarune.player.ui.components.QuickConnectPayload
import com.dentarune.player.ui.components.QuickConnectUriCodec
import com.dentarune.player.ui.i18n.AppLanguage
import com.dentarune.player.ui.i18n.SystemLocaleBridge
import com.dentarune.player.ui.i18n.stringsForLanguage
import java.util.UUID
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class MainTab {
    PLAYLISTS,
    ALBUMS,
    TRACKS,
    ARTISTS
}

enum class DetailOpenMode {
    FULL_SCREEN,
    EXPANDABLE_OVERLAY
}

@Immutable
data class MusicUiState(
    val tracks: List<AudioTrack> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val folders: List<AudioFolder> = emptyList(),
    val allFolders: List<AudioFolder> = emptyList(),
    val includedFolderPaths: Set<String> = emptySet(),
    val detailOpenMode: DetailOpenMode = DetailOpenMode.FULL_SCREEN,
    val minTrackDurationSec: Int = 15,
    val appLanguage: AppLanguage = AppLanguage.RU,
    val sortScheme: SortScheme = SortScheme(),
    val appThemeMode: AppThemeMode = AppThemeMode.DARK_CONTRAST,
    val glowThemeMode: GlowThemeMode = GlowThemeMode.DYNAMIC_COVER,
    val customThemeColorArgb: Int = 0xFF9D4EDD.toInt(),
    val customThemeBrightness: Float = 1.0f,
    val playerCoverBrightness: Float = 1.0f,
    val coverGlowIntensity: Float = 0.80f,
    val crossfadeSec: Int = 0,
    val volumeNormalizationEnabled: Boolean = false,
    val volumeNormalizationPreset: VolumeNormalizationPreset = VolumeNormalizationPreset.NORMAL,
    val respectSystemFontScale: Boolean = false,
    val isSettingsOpen: Boolean = false,
    val isStatsOpen: Boolean = false,
    val statsPeriod: StatsPeriod = StatsPeriod.ALL_TIME,
    val includePartialPlaysInStats: Boolean = false,
    val statsSummary: ListeningStatisticsSummary = ListeningStatisticsSummary(
        period = StatsPeriod.ALL_TIME,
        totalListenTimeMs = 0L,
        totalPlaysCount = 0,
        uniqueTracksCount = 0,
        topTracks = emptyList(),
        topArtists = emptyList(),
        topAlbums = emptyList()
    ),
    val favorites: List<AudioTrack> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val tabOrder: List<MainTab> = MainTab.entries,
    val currentTab: MainTab = MainTab.PLAYLISTS,
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val isInitialCacheLoaded: Boolean = false,
    val isPermissionChecked: Boolean = false,
    val hasPermission: Boolean = false,
    val selectedAlbum: Album? = null,
    val selectedArtist: Artist? = null,
    val selectedFolder: AudioFolder? = null,
    val selectedPlaylist: Playlist? = null,
    val expandedInlineAlbumId: Long? = null,
    val expandedInlinePlaylistId: Long? = null,
    val isPlayerExpanded: Boolean = false,
    val isQueueSheetOpen: Boolean = false,
    val showLanSheet: Boolean = false,
    val showCastSheet: Boolean = false,
    val showNetworkModeChooserDialog: Boolean = false,
    val snackbarMessage: String? = null,
    val activeNotification: OneUINotificationEvent? = null,
    val currentLyrics: List<TimedLyric> = emptyList(),
    val currentLyricsSynced: Boolean = true,
    val currentLyricsHasWordTiming: Boolean = false,
    val isLyricsLoading: Boolean = false,
    val currentLyricsSource: String = "",
    val currentLyricsPinned: Boolean = false,
    val currentLyricsUserHidden: Boolean = false,
    val currentLyricsIsManualSync: Boolean = false,
    val showLyricsSyncEditor: Boolean = false,
    val lyricsSyncEditorMode: LyricsSyncEditorMode = LyricsSyncEditorMode.MARKUP,
    val showLyricsAlternativesSheet: Boolean = false,
    val expandCustomQueryInAlternativesSheet: Boolean = false,
    val lyricsAlternatives: List<RankedLyricsAlternative> = emptyList(),
    val isSearchingLyricsAlternatives: Boolean = false,
    val offlineLyricsCachedCount: Int = 0,
    val offlineLyricsCacheSizeBytes: Long = 0L,
    val negativeLyricsCachedCount: Int = 0,
    val abandonedLyricsCount: Int = 0,
    val failedLyricsCount: Int = 0,
    val userPinnedLyricsCount: Int = 0,
    val autoDownloadNewLyrics: Boolean = false,
    val autoDownloadLyricsWifiOnly: Boolean = true,
    val autoDownloadChargingIdleOnly: Boolean = true,
    val isPreloadingLyrics: Boolean = false,
    val isPreloadWaitingForNetwork: Boolean = false,
    val isPreloadWaitingForWifi: Boolean = false,
    val lyricsPreloadLoaded: Int = 0,
    val lyricsPreloadTotal: Int = 0,
    val lyricsPreloadSaved: Int = 0,
    val lyricsPreloadNotFound: Int = 0,
    val lyricsPreloadFailed: Int = 0,
    val lastLyricsDownloadSummary: LyricsDownloadSummary? = null,
    val isRunningProfileComparison: Boolean = false,
    val profileComparisonReport: LyricsProfileComparisonReport? = null,
    val settingsScrollTarget: SettingsScrollTarget? = null,
    val externalNavigationCounter: Int = 0,
    val showFirstLaunchLanguageDialog: Boolean = false,
    val sleepTimerSec: Int? = null,
    val isMultiSelectMode: Boolean = false,
    val selectedTrackIds: Set<Long> = emptySet(),
    val trackForAddToPlaylist: AudioTrack? = null,
    val showAddToPlaylistSheet: Boolean = false,
    val showCreatePlaylistSheet: Boolean = false,
    val artistPhotoPickerArtistName: String? = null,
    val artistPhotoCandidates: List<ArtistImageCandidate> = emptyList(),
    val isSearchingArtistPhotos: Boolean = false,
    val hasAskedLyricsNotificationPermission: Boolean = false,
    val pendingLanPlayRequest: PendingLanPlayRequest? = null,
    val activeTagEditorTarget: com.dentarune.player.data.metadata.TagEditorTarget? = null,
    val isSavingMetadata: Boolean = false,
    val recentlySavedMetadataTrackIds: Set<Long> = emptySet(),
    val lastMetadataUndoSnapshot: com.dentarune.player.data.metadata.MetadataUndoSnapshot? = null,
    val onlineMetadataConsentGranted: Boolean = false,
    val onlineMetadataLookupEnabled: Boolean = true,
    val pendingWriteIntentSender: android.content.IntentSender? = null,
    val lanAutoApproveTrackSend: Boolean = false,
    val lanDownloadFolderUri: String? = null,
    val pendingLanDownloadPrompt: PendingLanDownloadPrompt? = null,
    val pendingLanAlbumDownloadChoice: PendingLanAlbumDownloadChoice? = null,
    val pendingLanAddToPlaylistTrack: AudioTrack? = null,
    val requestLanFolderPickerCounter: Int = 0,
    val userProfile: UserProfile = UserProfile(),
    val friends: List<FriendEntry> = emptyList()
)

@Immutable
data class PendingLanPlayRequest(
    val title: String,
    val tracksToQueue: List<AudioTrack>
)

enum class LanPostDownloadActionType {
    NONE,
    ADD_TO_FAVORITES,
    ADD_TO_PLAYLIST
}

@Immutable
data class LanPostDownloadAction(
    val type: LanPostDownloadActionType = LanPostDownloadActionType.NONE,
    val targetPlaylistId: Long = -1L,
    val targetPlaylistTitle: String = ""
)

@Immutable
data class PendingLanDownloadPrompt(
    val track: AudioTrack,
    val ownerName: String,
    val ownerIp: String,
    val postAction: LanPostDownloadAction = LanPostDownloadAction(),
    val albumTracksToDownload: List<AudioTrack> = emptyList(),
    val albumTitle: String = ""
)

@Immutable
data class PendingLanAlbumDownloadChoice(
    val track: AudioTrack,
    val albumTitle: String,
    val albumTracks: List<AudioTrack>,
    val ownerName: String,
    val ownerIp: String,
    val postAction: LanPostDownloadAction = LanPostDownloadAction()
)

@UnstableApi
class MusicPlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AudioRepository.getInstance(application)
    val writeAccessCoordinator = com.dentarune.player.data.metadata.WriteAccessCoordinator(application)
    val tagEngine: com.dentarune.player.data.metadata.TagEngine get() = repository.tagEngine
    val onlineMetadataOrchestrator: com.dentarune.player.data.online.OnlineMetadataOrchestrator
        get() = repository.onlineMetadataOrchestrator
    private val lanManager = LanListenTogetherManager(
        context = application,
        onStatusNotification = { title, subtitle ->
            viewModelScope.launch(Dispatchers.Main.immediate) {
                postNotification(
                    title = title,
                    subtitle = subtitle,
                    category = NotificationCategory.LAN
                )
            }
        }
    )
    val lanSessionState: StateFlow<LanSessionState> = lanManager.state
    val lanIncomingDownloadRequests: StateFlow<List<LanIncomingDownloadRequest>> = lanManager.incomingDownloadRequests
    val discoveredLanPeers: StateFlow<List<LanDiscoveredPeerOrRoom>> = lanManager.discoveredPeers

    val driveSyncManager = GoogleDriveSyncManager(application)
    val driveAccountState: StateFlow<GoogleDriveAccountState> = driveSyncManager.accountState
    val driveSelectedAlbumIds: StateFlow<Set<Long>> = driveSyncManager.selectedAlbumIds
    val driveSyncProgress: StateFlow<GoogleDriveSyncProgress> = driveSyncManager.syncProgress
    val driveCloudFolders: StateFlow<List<GoogleDriveRemoteFolder>> = driveSyncManager.cloudFolders
    val driveDownloadProgress: StateFlow<DriveDownloadProgress> = driveSyncManager.downloadProgress
    val driveIsRefreshingCloud: StateFlow<Boolean> = driveSyncManager.isRefreshingCloud

    @Volatile
    var effectiveLocalPlayerVolume: Float = 1.0f
        private set

    private fun pushCurrentStateToCastReceiver(incrementQueueVersion: Boolean = true) {
        val curTrack = _playbackState.value.currentTrack
        val curPos = (mediaController?.currentPosition ?: _playbackState.value.currentPositionMs).coerceAtLeast(0L)
        val curPlay = mediaController?.isPlaying ?: _playbackState.value.isPlaying
        castManager.pushPlaybackStateToReceiver(
            track = curTrack,
            positionMs = curPos,
            isPlaying = curPlay,
            incrementQueueVersion = incrementQueueVersion
        )
    }

    private fun handleCastReceiverCommand(command: String, posMs: Long?) {
        when (command) {
            "PLAY" -> if (_playbackState.value.isPlaying.not()) togglePlayPause()
            "PAUSE" -> if (_playbackState.value.isPlaying) togglePlayPause()
            "TOGGLE_PLAY_PAUSE" -> togglePlayPause()
            "NEXT" -> skipNext()
            "PREV" -> skipPrevious()
            "SEEK" -> if (posMs != null) seekTo(posMs)
            "DISCONNECT", "RECEIVER_DISCONNECTED" -> leaveCastSession()
        }
    }

    val castManager: LanCastManager = LanCastManager(
        context = application,
        trackProvider = { trackId ->
            _playbackState.value.queue.find { it.id == trackId }
                ?: _uiState.value.tracks.find { it.id == trackId }
                ?: allRawTracks.find { it.id == trackId }
        },
        nextTrackProvider = {
            val q = _playbackState.value.queue
            val idx = _playbackState.value.currentQueueIndex
            if (idx + 1 in q.indices) q[idx + 1] else null
        },
        lyricsProvider = { trackId ->
            if (_playbackState.value.currentTrack?.id == trackId) {
                _uiState.value.currentLyrics
            } else {
                emptyList()
            }
        },
        onSessionActivated = { _ ->
            viewModelScope.launch(Dispatchers.Main.immediate) {
                if (lanSessionState.value.isActive) {
                    leaveLanSession()
                }
                effectiveLocalPlayerVolume = 0f
                mediaController?.volume = 0f
                pushCurrentStateToCastReceiver(incrementQueueVersion = true)
            }
        },
        onSessionTerminated = {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                effectiveLocalPlayerVolume = 1.0f
                mediaController?.pause()
                mediaController?.volume = 1.0f
                _playbackState.update { it.copy(isPlaying = false) }
            }
        },
        onReceiverCommand = { command, posMs ->
            handleCastReceiverCommand(command, posMs)
        }
    )
    val castSessionState: StateFlow<CastSessionState> = castManager.sessionState
    val discoveredCastReceivers: StateFlow<List<CastReceiverDevice>> = castManager.discoveredReceivers

    private var pendingLanDownloadAfterFolderPick: PendingLanDownloadPrompt? = null

    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var durationReloadJob: Job? = null
    private var loadLibraryJob: Job? = null
    private var lyricsFetchJob: Job? = null
    private var lyricsAlternativesSearchJob: Job? = null
    private var autoDownloadNewLyricsJob: Job? = null
    private var firstFrameRendered: Boolean = false
    private var isAppInForeground: Boolean = true
    private var pendingExternalNavEvent: ExternalNavigationEvent? = null
    private var allRawTracks: List<AudioTrack> = emptyList()
    private var activeSessionId: String = UUID.randomUUID().toString()
    private var activeSessionTrack: AudioTrack? = null
    private var activeSessionDurationMs: Long = 0L
    private var activeSessionListenedMs: Long = 0L
    private var lastPlayStartElapsedMs: Long? = null
    private var pauseFlushJob: Job? = null

    @Volatile
    private var cachedIsPlaying: Boolean = false

    @Volatile
    private var cachedPositionMs: Long = 0L

    @Volatile
    private var lastPositionUpdateElapsedMs: Long = SystemClock.elapsedRealtime()

    @Volatile
    private var hostLanIntendedPlaying: Boolean = false

    @Volatile
    private var hostLanPlayGraceUntilElapsedMs: Long = 0L

    @Volatile
    private var guestLanPlayGraceUntilElapsedMs: Long = 0L

    private var consecutiveGuestPauseSnapshots: Int = 0
    private var lastGuestTrackTransitionElapsedMs: Long = 0L

    private fun markHostLanPlayIntent(playing: Boolean, graceMs: Long = 5_500L) {
        hostLanIntendedPlaying = playing
        hostLanPlayGraceUntilElapsedMs = if (playing) {
            SystemClock.elapsedRealtime() + graceMs
        } else {
            0L
        }
    }

    private fun markGuestLanPlayIntent(graceMs: Long = 6_500L) {
        guestLanPlayGraceUntilElapsedMs = SystemClock.elapsedRealtime() + graceMs
        consecutiveGuestPauseSnapshots = 0
    }

    private fun resolveEffectiveHostPlaying(player: Player?, rawIsPlaying: Boolean): Boolean {
        if (lanSessionState.value.mode != LanSessionMode.HOSTING) return rawIsPlaying
        if (lanSessionState.value.isWaitingForPeersToLoad) return false
        val activeTrackId = _playbackState.value.currentTrack?.id
            ?: lanSessionState.value.sharedQueueEntries.getOrNull(lanSessionState.value.currentIndex)?.track?.id
            ?: 0L
        if (activeTrackId != 0L && !lanManager.isEveryRoomMemberReadyForTrack(activeTrackId)) {
            return false
        }
        if (rawIsPlaying) return true
        val nowElapsed = SystemClock.elapsedRealtime()
        val isPreparingOrBuffering = player != null &&
            player.playWhenReady &&
            player.playbackState != Player.STATE_ENDED &&
            player.playerError == null
        val isWithinPlayGrace = hostLanIntendedPlaying && nowElapsed < hostLanPlayGraceUntilElapsedMs
        return isPreparingOrBuffering || isWithinPlayGrace
    }

    private fun updateCachedPlaybackMetrics(isPlaying: Boolean, positionMs: Long) {
        cachedIsPlaying = resolveEffectiveHostPlaying(mediaController, isPlaying)
        cachedPositionMs = positionMs.coerceAtLeast(0L)
        lastPositionUpdateElapsedMs = SystemClock.elapsedRealtime()
    }

    private var savedPreLanQueue: List<AudioTrack>? = null
    private var savedPreLanQueueEntryIds: List<String>? = null
    private var savedPreLanQueueIndex: Int = 0
    private var savedPreLanPositionMs: Long = 0L
    private var savedPreLanHistory: List<AudioTrack> = emptyList()
    private var isApplyingRemoteLanSync: Boolean = false
    private var isMutatingQueueInternally: Boolean = false

    private fun sampleActivePlayTime() {
        val start = lastPlayStartElapsedMs
        if (start != null) {
            val now = SystemClock.elapsedRealtime()
            val delta = (now - start).coerceAtLeast(0L)
            activeSessionListenedMs += delta
            lastPlayStartElapsedMs = if (cachedIsPlaying) now else null
        }
    }

    private fun startNewPlaySession(track: AudioTrack?, durationMs: Long, isPlayingNow: Boolean) {
        pauseFlushJob?.cancel()
        pauseFlushJob = null
        activeSessionId = UUID.randomUUID().toString()
        activeSessionTrack = track
        activeSessionDurationMs = if (durationMs > 0L) durationMs else (track?.durationMs ?: 0L)
        activeSessionListenedMs = 0L
        lastPlayStartElapsedMs = if (track != null && isPlayingNow) SystemClock.elapsedRealtime() else null
    }

    fun flushActivePlaySession(resetSession: Boolean) {
        pauseFlushJob?.cancel()
        pauseFlushJob = null
        sampleActivePlayTime()
        val track = activeSessionTrack ?: _playbackState.value.currentTrack
        val listened = activeSessionListenedMs
        val duration = if (activeSessionDurationMs > 0L) {
            activeSessionDurationMs
        } else {
            _playbackState.value.durationMs.takeIf { it > 0L } ?: (track?.durationMs ?: 0L)
        }
        val sessionIdToSave = activeSessionId
        if (track != null && listened >= 1_000L) {
            repository.recordPlaySession(
                track = track,
                listenedMs = listened,
                trackDurationMs = duration,
                sessionId = sessionIdToSave
            )
            refreshListeningStats()
        }
        if (resetSession) {
            activeSessionId = UUID.randomUUID().toString()
            activeSessionListenedMs = 0L
            lastPlayStartElapsedMs = if (cachedIsPlaying) SystemClock.elapsedRealtime() else null
        }
    }

    private fun currentStrings() = stringsForLanguage(_uiState.value.appLanguage)

    private val _uiState = MutableStateFlow(
        run {
            val initialLang = repository.getAppLanguage()
            val initialStrings = stringsForLanguage(initialLang)
            val initialTabs = repository.getMainTabOrderNames()
                .mapNotNull { name -> runCatching { MainTab.valueOf(name) }.getOrNull() }
                .let { parsed -> (parsed + MainTab.entries).distinct() }
                .ifEmpty { MainTab.entries }
            val initialAppThemeMode = repository.getAppThemeMode()
            val initialGlowMode = repository.getGlowThemeMode()
            val initialCustomColor = repository.getCustomThemeColorArgb()
            val initialCustomBrightness = repository.getCustomThemeBrightness()
            val requiredPerm = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                android.Manifest.permission.READ_MEDIA_AUDIO
            } else {
                android.Manifest.permission.READ_EXTERNAL_STORAGE
            }
            val initialPermissionGranted = runCatching {
                ContextCompat.checkSelfPermission(
                    application,
                    requiredPerm
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
            val initialUserProfile = repository.getUserProfile()
            val initialFriends = repository.getFriends()
            MusicUiState(
                minTrackDurationSec = repository.getMinTrackDurationSec(),
                detailOpenMode = runCatching {
                    DetailOpenMode.valueOf(repository.getDetailOpenModeName())
                }.getOrDefault(DetailOpenMode.FULL_SCREEN),
                appLanguage = initialLang,
                sortScheme = repository.getSortScheme(),
                appThemeMode = initialAppThemeMode,
                glowThemeMode = initialGlowMode,
                customThemeColorArgb = initialCustomColor,
                customThemeBrightness = initialCustomBrightness,
                playerCoverBrightness = repository.getPlayerCoverBrightness(),
                coverGlowIntensity = repository.getCoverGlowIntensity(),
                crossfadeSec = repository.getCrossfadeSec(),
                volumeNormalizationEnabled = repository.isVolumeNormalizationEnabled(),
                volumeNormalizationPreset = repository.getVolumeNormalizationPreset(),
                respectSystemFontScale = repository.getRespectSystemFontScale(),
                offlineLyricsCachedCount = 0,
                offlineLyricsCacheSizeBytes = 0L,
                negativeLyricsCachedCount = 0,
                abandonedLyricsCount = 0,
                failedLyricsCount = 0,
                userPinnedLyricsCount = 0,
                autoDownloadNewLyrics = repository.getAutoDownloadNewLyrics(),
                autoDownloadLyricsWifiOnly = repository.getAutoDownloadLyricsWifiOnly(),
                onlineMetadataConsentGranted = repository.isOnlineMetadataConsentGranted(),
                onlineMetadataLookupEnabled = repository.isOnlineMetadataLookupEnabled(),
                autoDownloadChargingIdleOnly = repository.getAutoDownloadChargingIdleOnly(),
                lanAutoApproveTrackSend = repository.getLanAutoApproveTrackSend(),
                lanDownloadFolderUri = repository.getLanDownloadFolderUri(),
                lastLyricsDownloadSummary = repository.getLastLyricsDownloadSummary(),
                hasAskedLyricsNotificationPermission = repository.hasAskedNotificationPermissionForLyrics(),
                tabOrder = initialTabs,
                currentTab = initialTabs.firstOrNull() ?: MainTab.TRACKS,
                showFirstLaunchLanguageDialog = !repository.hasUserConfirmedLanguage(),
                hasPermission = initialPermissionGranted,
                isPermissionChecked = initialPermissionGranted,
                isLoading = true,
                includePartialPlaysInStats = repository.getIncludePartialPlaysInStats(),
                userProfile = initialUserProfile,
                friends = initialFriends
            )
        }
    )
    val uiState: StateFlow<MusicUiState> = _uiState.asStateFlow()

    private val _playbackState = MutableStateFlow(
        PlaybackState(
            repeatMode = repository.getSavedRepeatMode(),
            continueMatchStrategy = repository.getContinueMatchStrategy(),
            continueExhaustedAction = repository.getContinueExhaustedAction()
        )
    )
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _playbackUiState = MutableStateFlow(_playbackState.value.toUiState())
    val playbackUiState: StateFlow<PlaybackUiState> = _playbackUiState.asStateFlow()

    private val _playbackProgress = MutableStateFlow(PlaybackProgress())
    val playbackProgress: StateFlow<PlaybackProgress> = _playbackProgress.asStateFlow()

    private fun syncDerivedPlaybackFlows(state: PlaybackState) {
        val nextProgress = state.toProgress()
        if (_playbackProgress.value != nextProgress) {
            _playbackProgress.value = nextProgress
        }
        val nextUi = state.toUiState()
        if (!nextUi.isSameUiStateWithIdentityLists(_playbackUiState.value)) {
            _playbackUiState.value = nextUi
        }
    }

    init {
        viewModelScope.launch(Dispatchers.Unconfined) {
            _playbackState.collect { state ->
                syncDerivedPlaybackFlows(state)
            }
        }
        PlaybackSessionFlushRegistry.onServiceDestroyFlush = {
            flushActivePlaySession(resetSession = false)
        }
        repository.onLibraryMetadataChanged = {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                loadLibrary()
            }
        }
        setupMediaController()
        setupLanCallback()
        VolumeNormalizationController.isEnabled = repository.isVolumeNormalizationEnabled()
        VolumeNormalizationController.preset = repository.getVolumeNormalizationPreset()
        lanManager.updateLocalProfile(_uiState.value.userProfile)
        lanManager.isFriendOrSameAccountPredicate = { incomingDeviceId ->
            val st = _uiState.value
            incomingDeviceId.isNotBlank() && st.friends.any { friend ->
                friend.deviceId.equals(incomingDeviceId, ignoreCase = true)
            }
        }
        loadInitialLyricsAndStatsAsync()
        observeLyricsDownloadWork()
        viewModelScope.launch(Dispatchers.Main) {
            delay(180L)
            if (!_uiState.value.showFirstLaunchLanguageDialog) {
                maybeShowWelcomeGreetingBanner()
            }
        }
    }

    private var refreshListeningStatsJob: Job? = null

    private fun loadInitialLyricsAndStatsAsync() {
        viewModelScope.launch(Dispatchers.IO) {
            val offlineCount = repository.getOfflineLyricsCount()
            val offlineSize = repository.getOfflineLyricsCacheSizeBytes()
            val awaitingRetry = repository.getAwaitingRetryLyricsCount()
            val abandonedCount = repository.getAbandonedLyricsCount()
            val failedCount = repository.getFailedLyricsTrackIds().size
            val pinnedCount = repository.getUserPinnedLyricsCount()
            val period = _uiState.value.statsPeriod
            val includePartial = _uiState.value.includePartialPlaysInStats
            val tracksSnapshot = _uiState.value.tracks.ifEmpty { allRawTracks }
            val summary = repository.getListeningStatistics(period, tracksSnapshot, includePartial)
            withContext(Dispatchers.Main.immediate) {
                _uiState.update { state ->
                    state.copy(
                        offlineLyricsCachedCount = offlineCount,
                        offlineLyricsCacheSizeBytes = offlineSize,
                        negativeLyricsCachedCount = awaitingRetry,
                        abandonedLyricsCount = abandonedCount,
                        failedLyricsCount = failedCount,
                        userPinnedLyricsCount = pinnedCount,
                        statsPeriod = period,
                        statsSummary = summary
                    )
                }
            }
        }
    }

    private var lastHandledSucceededWorkId: UUID? = null

    private fun observeLyricsDownloadWork() {
        val app = getApplication<Application>()
        viewModelScope.launch {
            runCatching {
                WorkManager.getInstance(app)
                    .getWorkInfosForUniqueWorkFlow(LyricsDownloadWorker.UNIQUE_WORK_NAME)
                    .collect { workInfos ->
                        val info = workInfos.firstOrNull() ?: return@collect
                        when (info.state) {
                            WorkInfo.State.ENQUEUED,
                            WorkInfo.State.BLOCKED -> {
                                val current = info.progress.getInt(LyricsDownloadWorker.KEY_PROGRESS_CURRENT, 0)
                                val total = info.progress.getInt(LyricsDownloadWorker.KEY_PROGRESS_TOTAL, 0)
                                val saved = info.progress.getInt(LyricsDownloadWorker.KEY_PROGRESS_SAVED, 0)
                                val notFound = info.progress.getInt(LyricsDownloadWorker.KEY_PROGRESS_NOT_FOUND, 0)
                                val failed = info.progress.getInt(LyricsDownloadWorker.KEY_PROGRESS_FAILED, 0)
                                val waitingWifi = repository.getAutoDownloadLyricsWifiOnly() && !repository.isWifiConnected()
                                _uiState.update { state ->
                                    state.copy(
                                        isPreloadingLyrics = true,
                                        isPreloadWaitingForNetwork = true,
                                        isPreloadWaitingForWifi = waitingWifi,
                                        lyricsPreloadLoaded = if (total > 0) current else state.lyricsPreloadLoaded,
                                        lyricsPreloadTotal = if (total > 0) total else state.lyricsPreloadTotal.coerceAtLeast(1),
                                        lyricsPreloadSaved = if (total > 0) saved else state.lyricsPreloadSaved,
                                        lyricsPreloadNotFound = if (total > 0) notFound else state.lyricsPreloadNotFound,
                                        lyricsPreloadFailed = if (total > 0) failed else state.lyricsPreloadFailed,
                                        offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                                        offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                                        negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                                        abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                                        failedLyricsCount = repository.getFailedLyricsTrackIds().size
                                    )
                                }
                            }

                            WorkInfo.State.RUNNING -> {
                                val current = info.progress.getInt(LyricsDownloadWorker.KEY_PROGRESS_CURRENT, 0)
                                val total = info.progress.getInt(LyricsDownloadWorker.KEY_PROGRESS_TOTAL, 0)
                                val saved = info.progress.getInt(LyricsDownloadWorker.KEY_PROGRESS_SAVED, 0)
                                val notFound = info.progress.getInt(LyricsDownloadWorker.KEY_PROGRESS_NOT_FOUND, 0)
                                val failed = info.progress.getInt(LyricsDownloadWorker.KEY_PROGRESS_FAILED, 0)
                                _uiState.update { state ->
                                    state.copy(
                                        isPreloadingLyrics = true,
                                        isPreloadWaitingForNetwork = false,
                                        lyricsPreloadLoaded = if (total > 0) current else state.lyricsPreloadLoaded,
                                        lyricsPreloadTotal = if (total > 0) total else state.lyricsPreloadTotal.coerceAtLeast(1),
                                        lyricsPreloadSaved = if (total > 0) saved else state.lyricsPreloadSaved,
                                        lyricsPreloadNotFound = if (total > 0) notFound else state.lyricsPreloadNotFound,
                                        lyricsPreloadFailed = if (total > 0) failed else state.lyricsPreloadFailed,
                                        offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                                        offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                                        negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                                        abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                                        failedLyricsCount = repository.getFailedLyricsTrackIds().size
                                    )
                                }
                            }

                            WorkInfo.State.SUCCEEDED -> {
                                val summary = repository.getLastLyricsDownloadSummary()
                                val workMode = info.outputData.getString(LyricsDownloadWorker.KEY_WORK_MODE)
                                val emptyReason = info.outputData.getString(LyricsDownloadWorker.KEY_EMPTY_REASON)
                                if (lastHandledSucceededWorkId != info.id &&
                                    workMode == LyricsDownloadWorker.MODE_PRELOAD_CHECK &&
                                    !emptyReason.isNullOrBlank()
                                ) {
                                    lastHandledSucceededWorkId = info.id
                                    when (emptyReason) {
                                        LyricsDownloadWorker.REASON_NO_NETWORK ->
                                            postNotification(currentStrings().notifLyricsNoNetwork, category = NotificationCategory.LYRICS_CACHE)
                                        LyricsDownloadWorker.REASON_NO_TRACKS ->
                                            postNotification(currentStrings().notifLyricsNoTracksAccess, category = NotificationCategory.LYRICS_CACHE)
                                        LyricsDownloadWorker.REASON_ALL_LOADED ->
                                            postNotification(currentStrings().notifLyricsAllAlreadyLoaded, category = NotificationCategory.LYRICS_CACHE)
                                    }
                                }
                                _uiState.update { state ->
                                    state.copy(
                                        isPreloadingLyrics = false,
                                        isPreloadWaitingForNetwork = false,
                                        lastLyricsDownloadSummary = summary,
                                        offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                                        offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                                        negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                                        abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                                        failedLyricsCount = repository.getFailedLyricsTrackIds().size
                                    )
                                }
                                if (_uiState.value.currentLyrics.isEmpty() && _playbackState.value.currentTrack != null) {
                                    updateLyricsForTrack(_playbackState.value.currentTrack)
                                }
                            }

                            WorkInfo.State.CANCELLED,
                            WorkInfo.State.FAILED -> {
                                if (info.state == WorkInfo.State.FAILED && lastHandledSucceededWorkId != info.id) {
                                    lastHandledSucceededWorkId = info.id
                                    postNotification(
                                        title = currentStrings().lyricsDownloadErrorNotifTitle,
                                        subtitle = currentStrings().lyricsDownloadErrorNotifText,
                                        category = NotificationCategory.LYRICS_CACHE
                                    )
                                }
                                _uiState.update { state ->
                                    state.copy(
                                        isPreloadingLyrics = false,
                                        isPreloadWaitingForNetwork = false,
                                        lastLyricsDownloadSummary = repository.getLastLyricsDownloadSummary(),
                                        offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                                        offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                                        negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                                        abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                                        failedLyricsCount = repository.getFailedLyricsTrackIds().size
                                    )
                                }
                                if (_uiState.value.currentLyrics.isEmpty() && _playbackState.value.currentTrack != null) {
                                    updateLyricsForTrack(_playbackState.value.currentTrack)
                                }
                            }
                        }
                    }
            }
        }
    }

    private fun setupLanCallback() {
        viewModelScope.launch {
            lanSessionState.collect { state ->
                if (state.mode != LanSessionMode.JOINED && latestLanSnapshot != null) {
                    stopLanFineDriftLoop(resetSpeed = true)
                }
            }
        }

        lanManager.onProvideHostPlaybackPosition = {
            val activeTrackId = _playbackState.value.currentTrack?.id
                ?: lanSessionState.value.sharedQueueEntries.getOrNull(lanSessionState.value.currentIndex)?.track?.id
                ?: 0L
            val barrierHolding = lanSessionState.value.isWaitingForPeersToLoad ||
                (activeTrackId != 0L && !lanManager.isEveryRoomMemberReadyForTrack(activeTrackId))
            val playing = if (barrierHolding) false else cachedIsPlaying
            val basePos = cachedPositionMs.coerceAtLeast(0L)
            val computedPos = if (playing) {
                val elapsedDelta = (SystemClock.elapsedRealtime() - lastPositionUpdateElapsedMs).coerceIn(0L, 5_000L)
                basePos + elapsedDelta
            } else {
                basePos
            }
            playing to computedPos
        }

        lanManager.onHostExecuteCommand = { command, payload ->
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                handleHostLanCommand(command, payload)
            } else {
                viewModelScope.launch(Dispatchers.Main.immediate) {
                    handleHostLanCommand(command, payload)
                }
            }
        }

        lanManager.onRoomStateSnapshotApplied = { snapshot ->
            viewModelScope.launch(Dispatchers.Main.immediate) {
                applyGuestRoomSnapshot(snapshot)
            }
        }

        lanManager.onRoomClosedRemotely = { reasonMessage ->
            viewModelScope.launch(Dispatchers.Main.immediate) {
                clearPlaybackAndQueueOnLanExit()
                postNotification(
                    title = reasonMessage,
                    category = NotificationCategory.LAN
                )
            }
        }

        lanManager.onIncomingInviteReceived = { invite ->
            viewModelScope.launch(Dispatchers.Main.immediate) {
                val s = currentStrings()
                postNotification(
                    title = s.lanIncomingInviteTitle(invite.senderName),
                    subtitle = s.lanIncomingInviteSubtitle,
                    category = NotificationCategory.LAN,
                    artworkUri = invite.senderAvatarUrl,
                    actionLabel = s.lanJoinButton,
                    onAction = {
                        joinLanRoom(invite.roomCode, invite.hostIp)
                    }
                )
            }
        }

        lanManager.onDiscretePlaybackEvent = { event ->
            viewModelScope.launch(Dispatchers.Main.immediate) {
                handleDiscreteLanPlaybackEvent(event)
            }
        }

        lanManager.onRemoteTrackCached = { remoteTrack ->
            viewModelScope.launch(Dispatchers.Main.immediate) {
                val cachedArtUri = lanManager.getCachedArtworkFileForTrack(remoteTrack.id)
                    ?.let { Uri.fromFile(it).toString() }

                val player = mediaController
                val currentQueue = _playbackState.value.queue
                val matchingIndices = currentQueue.mapIndexedNotNull { idx, t ->
                    if (t.id == remoteTrack.id) idx else null
                }
                if (matchingIndices.isNotEmpty() && player != null) {
                    val updatedQueue = currentQueue.map { t ->
                        if (t.id == remoteTrack.id) {
                            remoteTrack.copy(albumArtUri = cachedArtUri ?: t.albumArtUri ?: remoteTrack.albumArtUri)
                        } else {
                            t
                        }
                    }
                    val updatedCurrentTrack = _playbackState.value.currentTrack?.let { cur ->
                        if (cur.id == remoteTrack.id) {
                            remoteTrack.copy(albumArtUri = cachedArtUri ?: cur.albumArtUri ?: remoteTrack.albumArtUri)
                        } else {
                            cur
                        }
                    }
                    _playbackState.update {
                        it.copy(
                            queue = updatedQueue,
                            currentTrack = updatedCurrentTrack
                        )
                    }
                    for (idx in matchingIndices) {
                        val effectiveTrack = updatedQueue.getOrNull(idx) ?: remoteTrack
                        if (idx in 0 until player.mediaItemCount) {
                            val wasCurrent = idx == player.currentMediaItemIndex ||
                                (player.currentMediaItemIndex !in 0 until player.mediaItemCount &&
                                    idx == _playbackState.value.currentQueueIndex)
                            if (!wasCurrent) {
                                val prevMutating = isMutatingQueueInternally
                                isMutatingQueueInternally = true
                                try {
                                    player.replaceMediaItems(idx, idx + 1, listOf(buildMediaItem(effectiveTrack)))
                                } finally {
                                    isMutatingQueueInternally = prevMutating
                                }
                            } else {
                                val playerPos = player.currentPosition.coerceAtLeast(0L)
                                val targetPos = computeSafeLanTargetPositionMs(
                                    idx = idx,
                                    playerPos = playerPos,
                                    trackDurationMs = effectiveTrack.durationMs
                                )
                                val prevMutating = isMutatingQueueInternally
                                isMutatingQueueInternally = true
                                var canPlayNow = false
                                try {
                                    player.replaceMediaItems(idx, idx + 1, listOf(buildMediaItem(effectiveTrack)))
                                    player.seekTo(idx, targetPos)
                                    player.prepare()
                                    if (abs(player.playbackParameters.speed - 1.0f) > 0.002f) {
                                        player.playbackParameters = PlaybackParameters.DEFAULT
                                    }
                                    val latestSnap = lanManager.getLatestGuestHostSnapshot() ?: latestLanSnapshot
                                    canPlayNow = if (lanSessionState.value.mode == LanSessionMode.JOINED) {
                                        latestSnap?.let { it.isPlaying && !it.hostWaitingForPeers }
                                            ?: (lanSessionState.value.isPlaying && !lanSessionState.value.isWaitingForPeersToLoad)
                                    } else {
                                        lanSessionState.value.isPlaying &&
                                            !lanSessionState.value.isWaitingForPeersToLoad &&
                                            lanManager.isEveryRoomMemberReadyForTrack(effectiveTrack.id)
                                    }
                                    if (canPlayNow) {
                                        player.play()
                                    } else {
                                        player.pause()
                                    }
                                } finally {
                                    isMutatingQueueInternally = prevMutating
                                }
                                updateCachedPlaybackMetrics(canPlayNow, targetPos)
                                _playbackState.update {
                                    it.copy(
                                        currentTrack = effectiveTrack,
                                        currentPositionMs = targetPos,
                                        isPlaying = canPlayNow
                                    )
                                }
                                updateLyricsForTrack(effectiveTrack)
                                lanManager.notifyLocalTrackPreparedAndReady(effectiveTrack.id, targetPos)
                            }
                        }
                    }
                }
                lanManager.enforceCacheQuotaAndSessionPolicy(
                    playHistoryOldestFirst = _playbackState.value.playHistory,
                    isLanActive = lanSessionState.value.isActive
                )
            }
        }

        lanManager.onRemoteArtworkCached = { trackId, artUri ->
            viewModelScope.launch(Dispatchers.Main.immediate) {
                _playbackState.update { state ->
                    val updatedQueue = state.queue.map { t ->
                        if (t.id == trackId) t.copy(albumArtUri = artUri) else t
                    }
                    val updatedHistory = state.playHistory.map { t ->
                        if (t.id == trackId) t.copy(albumArtUri = artUri) else t
                    }
                    val updatedCurrent = state.currentTrack?.let { cur ->
                        if (cur.id == trackId) cur.copy(albumArtUri = artUri) else cur
                    }
                    state.copy(
                        queue = updatedQueue,
                        playHistory = updatedHistory,
                        currentTrack = updatedCurrent
                    )
                }
            }
        }

        lanManager.onProvideLocalAlbumTracks = { albumId, albumTitle, _, trackId ->
            val pool = allRawTracks.ifEmpty { _uiState.value.tracks }
            val normalizedAlbumTitle = albumTitle.trim()
            val hasValidAlbumTitle = normalizedAlbumTitle.isNotBlank() &&
                !normalizedAlbumTitle.equals("LAN Jam", ignoreCase = true) &&
                !normalizedAlbumTitle.equals("<unknown>", ignoreCase = true) &&
                !normalizedAlbumTitle.equals("Unknown Album", ignoreCase = true)
            val canonicalTargetId = if (hasValidAlbumTitle) {
                computeCanonicalAlbumId(normalizedAlbumTitle)
            } else {
                albumId
            }

            val byAlbumTitleOrId = pool.filter { t ->
                (hasValidAlbumTitle && (
                    computeCanonicalAlbumId(t.album) == canonicalTargetId ||
                        t.album.trim().equals(normalizedAlbumTitle, ignoreCase = true)
                    )) ||
                    (albumId > 0L && (t.albumId == albumId || computeCanonicalAlbumId(t.album) == albumId))
            }.distinctBy { it.id }

            val candidates = if (byAlbumTitleOrId.size >= 2) {
                byAlbumTitleOrId.sortedForAlbum()
            } else {
                val targetTrack = pool.find { it.id == trackId }
                if (targetTrack != null) {
                    val targetTrackCanonicalAlbumId = computeCanonicalAlbumId(targetTrack.album)
                    val sameAlbum = pool.filter {
                        computeCanonicalAlbumId(it.album) == targetTrackCanonicalAlbumId ||
                            (targetTrack.album.isNotBlank() && it.album.trim().equals(targetTrack.album.trim(), ignoreCase = true))
                    }.distinctBy { it.id }
                    if (sameAlbum.size >= 2) sameAlbum.sortedForAlbum() else emptyList()
                } else {
                    emptyList()
                }
            }
            candidates
        }

        lanManager.isAutoApproveTrackSendProvider = {
            _uiState.value.lanAutoApproveTrackSend
        }
    }

    private fun computeSafeLanTargetPositionMs(
        idx: Int,
        playerPos: Long,
        trackDurationMs: Long
    ): Long {
        val rawPos = if (lanSessionState.value.mode == LanSessionMode.HOSTING) {
            if (playerPos > 0L) playerPos else _playbackState.value.currentPositionMs.coerceAtLeast(0L)
        } else {
            val snap = lanManager.getLatestGuestHostSnapshot() ?: latestLanSnapshot
            if (snap != null && snap.currentIndex == idx) {
                lanManager.computeExpectedPlaybackPositionMs(snap, SystemClock.elapsedRealtime())
            } else {
                val lanPos = lanSessionState.value.currentPositionMs.coerceAtLeast(0L)
                when {
                    playerPos > 0L -> playerPos
                    lanSessionState.value.currentIndex == idx -> lanPos
                    else -> 0L
                }
            }
        }
        return if (trackDurationMs > 0L) {
            rawPos.coerceIn(0L, (trackDurationMs - 500L).coerceAtLeast(0L))
        } else {
            rawPos.coerceAtLeast(0L)
        }
    }

    private fun resolveIncomingLanTrackOnHost(parsed: LanQueueEntry): AudioTrack {
        val cachedArtUri = lanManager.getCachedArtworkFileForTrack(parsed.track.id)
            ?.let { Uri.fromFile(it).toString() }
        val cachedFile = lanManager.getCachedAudioFileForTrack(parsed.track.id)
        if (cachedFile != null) {
            lanManager.fetchArtworkFromPeerIfMissing(parsed.addedByPeerIp, parsed.track.id)
            return parsed.track.copy(
                contentUri = Uri.fromFile(cachedFile).toString(),
                filePath = cachedFile.absolutePath,
                albumArtUri = cachedArtUri ?: parsed.track.albumArtUri
            )
        }
        val isFromHostSelf = parsed.addedByPeerIp.isBlank() ||
            parsed.addedByPeerIp == lanSessionState.value.localIp
        val localMatch = (_uiState.value.tracks.find { it.id == parsed.track.id }
            ?: allRawTracks.find { it.id == parsed.track.id })?.takeIf { candidate ->
            val fileExists = candidate.filePath.isBlank() || java.io.File(candidate.filePath).exists()
            fileExists && (
                isFromHostSelf || (
                    candidate.title == parsed.track.title &&
                        candidate.artist == parsed.track.artist &&
                        abs(candidate.durationMs - parsed.track.durationMs) <= 1_000L
                    )
                )
        }
        if (localMatch != null) {
            return localMatch
        }
        val streamOrCacheUri = lanManager.getStreamOrCacheUriForTrack(
            track = parsed.track,
            sourcePeerIp = parsed.addedByPeerIp
        )
        lanManager.ensureTrackCachedOnHost(
            track = parsed.track,
            sourcePeerIp = parsed.addedByPeerIp
        )
        return parsed.track.copy(
            contentUri = streamOrCacheUri,
            filePath = "",
            albumArtUri = cachedArtUri ?: parsed.track.albumArtUri
        )
    }

    private val lanEntryOwnerById = mutableMapOf<String, Pair<String, String>>()
    private var lanErrorRecoveryJob: Job? = null
    private var latestLanSnapshot: LanPlaybackSnapshot? = null

    private fun stopLanFineDriftLoop(resetSpeed: Boolean) {
        latestLanSnapshot = null
        if (resetSpeed) {
            val player = mediaController
            if (player != null && abs(player.playbackParameters.speed - 1.0f) > 0.002f) {
                player.playbackParameters = PlaybackParameters.DEFAULT
            }
        }
    }

    private fun isTrackPlayableFromLocalFile(track: AudioTrack?): Boolean {
        if (track == null) return false
        val uri = track.contentUri
        if (uri.isBlank() || uri.startsWith("http://") || uri.startsWith("https://")) return false
        if (track.filePath.isNotBlank()) {
            val f = java.io.File(track.filePath)
            if (f.exists() && f.length() > 0L) return true
        }
        return uri.startsWith("file://") || uri.startsWith("content://")
    }

    private fun handleDiscreteLanPlaybackEvent(event: LanDiscretePlaybackEvent) {
        if (!lanSessionState.value.isActive) return
        val player = mediaController ?: return
        if (abs(player.playbackParameters.speed - 1.0f) > 0.002f) {
            player.playbackParameters = PlaybackParameters.DEFAULT
        }
        val queue = _playbackState.value.queue
        val safeIdx = if (queue.isEmpty()) 0 else event.queueIndex.coerceIn(0, queue.lastIndex)
        val targetPosMs = event.positionMs.coerceAtLeast(0L)
        val targetTrack = queue.getOrNull(safeIdx)

        isApplyingRemoteLanSync = true
        try {
            when (event.eventType) {
                "START_PLAYBACK", "PLAY" -> {
                    if (targetTrack != null && isTrackPlayableFromLocalFile(targetTrack)) {
                        if (safeIdx in 0 until player.mediaItemCount) {
                            if (player.currentMediaItemIndex != safeIdx) {
                                player.seekTo(safeIdx, targetPosMs)
                            } else if (abs(player.currentPosition - targetPosMs) > 200L) {
                                player.seekTo(targetPosMs)
                            }
                            if (player.playbackState == Player.STATE_IDLE ||
                                player.playbackState == Player.STATE_ENDED ||
                                player.playerError != null
                            ) {
                                player.prepare()
                            }
                            player.play()
                        }
                        updateCachedPlaybackMetrics(true, targetPosMs)
                        _playbackState.update {
                            it.copy(
                                currentQueueIndex = safeIdx,
                                currentTrack = targetTrack,
                                isPlaying = true,
                                currentPositionMs = targetPosMs
                            )
                        }
                    } else if (targetTrack != null) {

                        player.pause()
                    }
                }

                "PAUSE" -> {
                    markHostLanPlayIntent(false)
                    guestLanPlayGraceUntilElapsedMs = 0L
                    consecutiveGuestPauseSnapshots = 2
                    player.pause()
                    if (safeIdx in 0 until player.mediaItemCount && abs(player.currentPosition - targetPosMs) > 150L) {
                        player.seekTo(safeIdx, targetPosMs)
                    }
                    updateCachedPlaybackMetrics(false, targetPosMs)
                    _playbackState.update {
                        it.copy(
                            isPlaying = false,
                            currentPositionMs = targetPosMs
                        )
                    }
                }

                "SEEK" -> {
                    if (safeIdx in 0 until player.mediaItemCount) {
                        player.seekTo(safeIdx, targetPosMs)
                    } else {
                        player.seekTo(targetPosMs)
                    }
                    updateCachedPlaybackMetrics(player.isPlaying, targetPosMs)
                    _playbackState.update {
                        it.copy(currentPositionMs = targetPosMs)
                    }
                }

                "TRACK_CHANGED" -> {
                    if (safeIdx in 0 until player.mediaItemCount) {
                        player.seekTo(safeIdx, targetPosMs)
                        if (targetTrack != null && isTrackPlayableFromLocalFile(targetTrack)) {
                            player.prepare()
                            player.pause()
                            lanManager.notifyLocalTrackPreparedAndReady(targetTrack.id, targetPosMs)
                        }
                    }
                    updateCachedPlaybackMetrics(false, targetPosMs)
                    _playbackState.update {
                        it.copy(
                            currentQueueIndex = safeIdx,
                            currentTrack = targetTrack ?: it.currentTrack,
                            currentPositionMs = targetPosMs,
                            isPlaying = false
                        )
                    }
                    updateLyricsForTrack(targetTrack)
                }
            }
        } finally {
            isApplyingRemoteLanSync = false
        }
    }

    private fun syncHostStateToLanManager(
        incrementQueueVersion: Boolean = true,
        coordinateBufferStart: Boolean = false,
        desiredIsPlayingOverride: Boolean? = null
    ) {
        if (lanSessionState.value.mode != LanSessionMode.HOSTING || isApplyingRemoteLanSync) return
        val state = _playbackState.value
        val player = mediaController
        val liveIsPlaying = resolveEffectiveHostPlaying(
            player = player,
            rawIsPlaying = player?.isPlaying == true || state.isPlaying
        )
        val desiredIsPlaying = desiredIsPlayingOverride
            ?: (liveIsPlaying || hostLanIntendedPlaying || lanSessionState.value.isWaitingForPeersToLoad)
        val livePosMs = (player?.currentPosition ?: state.currentPositionMs).coerceAtLeast(0L)
        updateCachedPlaybackMetrics(liveIsPlaying, livePosMs)
        val entries = state.queue.mapIndexed { idx, track ->
            val eid = state.queueEntryIds.getOrNull(idx) ?: UUID.randomUUID().toString()
            val ownerPair = lanEntryOwnerById[eid]
            LanQueueEntry(
                entryId = eid,
                track = track,
                addedByPeerName = ownerPair?.first?.takeIf { it.isNotBlank() }
                    ?: lanSessionState.value.deviceName,
                addedByPeerIp = ownerPair?.second?.takeIf { it.isNotBlank() }
                    ?: lanSessionState.value.localIp
            )
        }
        if (state.queueEntryIds.size != entries.size) {
            _playbackState.update { it.copy(queueEntryIds = entries.map { e -> e.entryId }) }
        }
        lanManager.updateHostAuthoritativeState(
            entries = entries,
            currentIndex = (player?.currentMediaItemIndex ?: state.currentQueueIndex).coerceAtLeast(0),
            isPlaying = desiredIsPlaying,
            positionMs = livePosMs,
            incrementQueueVersion = incrementQueueVersion,
            coordinateBufferStart = coordinateBufferStart
        )
    }

    private fun handleHostLanCommand(command: String, payload: JSONObject) {
        val player = mediaController ?: return
        val currentState = _playbackState.value
        val currentTracks = currentState.queue.toMutableList()
        val currentEntryIds = currentState.queueEntryIds
            .let { ids ->
                if (ids.size == currentTracks.size) ids.toMutableList()
                else currentTracks.map { UUID.randomUUID().toString() }.toMutableList()
            }

        when (command) {
            "ADD_END", "ADD_NEXT", "PLAY_NOW" -> {
                val entriesArr = payload.optJSONArray("entries") ?: return
                val incomingEntries = mutableListOf<LanQueueEntry>()
                for (i in 0 until entriesArr.length()) {
                    val parsed = lanManager.parseQueueEntryJson(entriesArr.getJSONObject(i))
                    if (parsed.entryId.isNotBlank()) {
                        lanEntryOwnerById[parsed.entryId] = parsed.addedByPeerName to parsed.addedByPeerIp
                    }
                    val resolvedTrack = resolveIncomingLanTrackOnHost(parsed)
                    incomingEntries.add(parsed.copy(track = resolvedTrack))
                }
                if (incomingEntries.isEmpty()) return

                val wasQueueEmpty = currentTracks.isEmpty() || player.mediaItemCount == 0
                val insertIndex = when (command) {
                    "ADD_END" -> currentTracks.size
                    "ADD_NEXT", "PLAY_NOW" -> {
                        if (wasQueueEmpty) 0
                        else (player.currentMediaItemIndex + 1).coerceIn(0, currentTracks.size)
                    }
                    else -> currentTracks.size
                }

                val mediaItemsToInsert = incomingEntries.map { buildMediaItem(it.track) }
                val prevMutating = isMutatingQueueInternally
                isMutatingQueueInternally = true
                try {
                    player.addMediaItems(insertIndex.coerceIn(0, player.mediaItemCount), mediaItemsToInsert)
                } finally {
                    isMutatingQueueInternally = prevMutating
                }
                currentTracks.addAll(insertIndex.coerceIn(0, currentTracks.size), incomingEntries.map { it.track })
                currentEntryIds.addAll(insertIndex.coerceIn(0, currentEntryIds.size), incomingEntries.map { it.entryId })

                val shouldStartNow = wasQueueEmpty || command == "PLAY_NOW"
                val targetIndex = if (shouldStartNow) insertIndex.coerceIn(0, currentTracks.lastIndex)
                else player.currentMediaItemIndex.coerceAtLeast(0)
                val newCurrentTrack = currentTracks.getOrNull(targetIndex)
                val allPeersReady = newCurrentTrack != null &&
                    isTrackPlayableFromLocalFile(newCurrentTrack) &&
                    lanManager.isEveryRoomMemberReadyForTrack(newCurrentTrack.id)

                if (shouldStartNow) {
                    markHostLanPlayIntent(true, graceMs = 6_500L)
                    player.seekTo(targetIndex, 0L)
                    if (newCurrentTrack != null && isTrackPlayableFromLocalFile(newCurrentTrack)) {
                        player.prepare()
                        if (allPeersReady) {
                            player.play()
                        } else {
                            player.pause()
                        }
                        lanManager.notifyLocalTrackPreparedAndReady(newCurrentTrack.id, 0L)
                    } else {
                        player.pause()
                    }
                } else if (player.isPlaying || player.playWhenReady || currentState.isPlaying) {
                    markHostLanPlayIntent(true, graceMs = 4_500L)
                }

                val effectivePlayingNow = if (shouldStartNow) {
                    allPeersReady
                } else {
                    resolveEffectiveHostPlaying(player, player.isPlaying || currentState.isPlaying)
                }
                _playbackState.update {
                    it.copy(
                        queue = currentTracks,
                        queueEntryIds = currentEntryIds,
                        originalContextTracks = if (command == "PLAY_NOW" || wasQueueEmpty) {
                            currentTracks
                        } else {
                            it.originalContextTracks
                        },
                        currentQueueIndex = targetIndex,
                        currentTrack = newCurrentTrack,
                        isPlaying = effectivePlayingNow
                    )
                }
                if (shouldStartNow) {
                    updateLyricsForTrack(newCurrentTrack)
                }
                if (_playbackState.value.repeatMode == RepeatMode.CONTINUE) {
                    ensureContinuePlaybackQueueIfNeeded(
                        player = player,
                        isStateEnded = false,
                        syncToLan = false
                    )
                }
                syncHostStateToLanManager(
                    incrementQueueVersion = true,
                    coordinateBufferStart = shouldStartNow
                )
            }

            "REMOVE" -> {
                val entryId = payload.optString("entryId", "")
                val fallbackIdx = payload.optInt("index", -1)
                val targetIdx = if (entryId.isNotBlank()) {
                    currentEntryIds.indexOf(entryId)
                } else {
                    fallbackIdx
                }
                if (targetIdx in currentTracks.indices && targetIdx in 0 until player.mediaItemCount) {
                    val prevMutating = isMutatingQueueInternally
                    isMutatingQueueInternally = true
                    try {
                        player.removeMediaItem(targetIdx)
                    } finally {
                        isMutatingQueueInternally = prevMutating
                    }
                    currentTracks.removeAt(targetIdx)
                    if (targetIdx in currentEntryIds.indices) {
                        val removedId = currentEntryIds.removeAt(targetIdx)
                        lanEntryOwnerById.remove(removedId)
                    }
                    val newCurrentIdx = player.currentMediaItemIndex.coerceAtLeast(0)
                    _playbackState.update {
                        it.copy(
                            queue = currentTracks,
                            queueEntryIds = currentEntryIds,
                            currentQueueIndex = newCurrentIdx,
                            currentTrack = currentTracks.getOrNull(newCurrentIdx)
                        )
                    }
                    if (_playbackState.value.repeatMode == RepeatMode.CONTINUE) {
                        ensureContinuePlaybackQueueIfNeeded(
                            player = player,
                            isStateEnded = false,
                            syncToLan = false
                        )
                    }
                    syncHostStateToLanManager(incrementQueueVersion = true)
                }
            }

            "RESTORE" -> {
                val entryObj = payload.optJSONObject("entry") ?: return
                val parsed = lanManager.parseQueueEntryJson(entryObj)
                if (parsed.entryId.isNotBlank()) {
                    lanEntryOwnerById[parsed.entryId] = parsed.addedByPeerName to parsed.addedByPeerIp
                }
                val resolvedTrack = resolveIncomingLanTrackOnHost(parsed)
                val safeIdx = payload.optInt("index", currentTracks.size).coerceIn(0, currentTracks.size)

                val prevMutating = isMutatingQueueInternally
                isMutatingQueueInternally = true
                try {
                    player.addMediaItem(safeIdx.coerceIn(0, player.mediaItemCount), buildMediaItem(resolvedTrack))
                } finally {
                    isMutatingQueueInternally = prevMutating
                }
                currentTracks.add(safeIdx, resolvedTrack)
                currentEntryIds.add(safeIdx, parsed.entryId)
                _playbackState.update {
                    it.copy(
                        queue = currentTracks,
                        queueEntryIds = currentEntryIds,
                        currentQueueIndex = player.currentMediaItemIndex.coerceAtLeast(0)
                    )
                }
                syncHostStateToLanManager(incrementQueueVersion = true)
            }

            "MOVE" -> {
                val entryId = payload.optString("entryId", "")
                val fromIdx = if (entryId.isNotBlank()) {
                    currentEntryIds.indexOf(entryId)
                } else {
                    payload.optInt("fromIndex", -1)
                }
                val toIdx = payload.optInt("toIndex", -1)
                if (fromIdx in currentTracks.indices && toIdx in currentTracks.indices && fromIdx != toIdx) {
                    val prevMutating = isMutatingQueueInternally
                    isMutatingQueueInternally = true
                    try {
                        player.moveMediaItem(fromIdx, toIdx)
                    } finally {
                        isMutatingQueueInternally = prevMutating
                    }
                    val movedTrack = currentTracks.removeAt(fromIdx)
                    currentTracks.add(toIdx, movedTrack)
                    if (fromIdx in currentEntryIds.indices) {
                        val movedId = currentEntryIds.removeAt(fromIdx)
                        currentEntryIds.add(toIdx.coerceIn(0, currentEntryIds.size), movedId)
                    }
                    _playbackState.update {
                        it.copy(
                            queue = currentTracks,
                            queueEntryIds = currentEntryIds,
                            currentQueueIndex = player.currentMediaItemIndex.coerceAtLeast(0)
                        )
                    }
                    syncHostStateToLanManager(incrementQueueVersion = true)
                }
            }

            "PLAY_INDEX" -> {
                val entryId = payload.optString("entryId", "")
                val targetIdx = if (entryId.isNotBlank()) {
                    currentEntryIds.indexOf(entryId).takeIf { it >= 0 } ?: payload.optInt("index", -1)
                } else {
                    payload.optInt("index", -1)
                }
                if (targetIdx in 0 until player.mediaItemCount) {
                    markHostLanPlayIntent(true, graceMs = 6_000L)
                    val track = currentTracks.getOrNull(targetIdx)
                    val allReady = track != null &&
                        isTrackPlayableFromLocalFile(track) &&
                        lanManager.isEveryRoomMemberReadyForTrack(track.id)
                    player.seekTo(targetIdx, 0L)
                    player.prepare()
                    if (allReady) {
                        player.play()
                    } else {
                        player.pause()
                    }
                    _playbackState.update {
                        it.copy(
                            currentQueueIndex = targetIdx,
                            currentTrack = track,
                            isPlaying = allReady,
                            currentPositionMs = 0L
                        )
                    }
                    updateLyricsForTrack(track)
                    val didAppendContinue = if (_playbackState.value.repeatMode == RepeatMode.CONTINUE) {
                        ensureContinuePlaybackQueueIfNeeded(
                            player = player,
                            isStateEnded = false,
                            syncToLan = false
                        )
                    } else {
                        false
                    }
                    syncHostStateToLanManager(
                        incrementQueueVersion = didAppendContinue,
                        coordinateBufferStart = true
                    )
                    if (track != null && isTrackPlayableFromLocalFile(track)) {
                        lanManager.notifyLocalTrackPreparedAndReady(track.id, 0L)
                    }
                }
            }

            "PLAY" -> {
                markHostLanPlayIntent(true, graceMs = 5_500L)
                val curIdx = player.currentMediaItemIndex.coerceAtLeast(0)
                val curTrack = currentTracks.getOrNull(curIdx) ?: _playbackState.value.currentTrack
                val posMs = player.currentPosition.coerceAtLeast(0L)
                val allReady = curTrack == null || lanManager.isEveryRoomMemberReadyForTrack(curTrack.id)
                if (
                    player.playbackState == Player.STATE_IDLE ||
                    player.playbackState == Player.STATE_ENDED ||
                    player.playerError != null
                ) {
                    player.prepare()
                }
                if (allReady) {
                    player.play()
                    _playbackState.update { it.copy(isPlaying = true) }
                    syncHostStateToLanManager(incrementQueueVersion = false)
                    lanManager.emitAndBroadcastDiscretePlaybackEvent(
                        eventType = "PLAY",
                        trackId = curTrack?.id ?: 0L,
                        queueIndex = curIdx,
                        positionMs = posMs,
                        isPlaying = true
                    )
                } else {
                    player.pause()
                    _playbackState.update { it.copy(isPlaying = false) }
                    syncHostStateToLanManager(incrementQueueVersion = false)
                    if (curTrack != null && isTrackPlayableFromLocalFile(curTrack)) {
                        lanManager.notifyLocalTrackPreparedAndReady(curTrack.id, posMs)
                    }
                }
            }

            "PAUSE" -> {
                markHostLanPlayIntent(false)
                val curIdx = player.currentMediaItemIndex.coerceAtLeast(0)
                val curTrack = currentTracks.getOrNull(curIdx) ?: _playbackState.value.currentTrack
                val posMs = player.currentPosition.coerceAtLeast(0L)
                player.pause()
                _playbackState.update { it.copy(isPlaying = false, currentPositionMs = posMs) }
                syncHostStateToLanManager(incrementQueueVersion = false, desiredIsPlayingOverride = false)
                lanManager.emitAndBroadcastDiscretePlaybackEvent(
                    eventType = "PAUSE",
                    trackId = curTrack?.id ?: 0L,
                    queueIndex = curIdx,
                    positionMs = posMs,
                    isPlaying = false
                )
            }

            "SEEK" -> {
                val posMs = payload.optLong("positionMs", 0L).coerceAtLeast(0L)
                val curIdx = player.currentMediaItemIndex.coerceAtLeast(0)
                val curTrack = currentTracks.getOrNull(curIdx) ?: _playbackState.value.currentTrack
                player.seekTo(posMs)
                _playbackState.update { it.copy(currentPositionMs = posMs) }
                syncHostStateToLanManager(incrementQueueVersion = false)
                lanManager.emitAndBroadcastDiscretePlaybackEvent(
                    eventType = "SEEK",
                    trackId = curTrack?.id ?: 0L,
                    queueIndex = curIdx,
                    positionMs = posMs,
                    isPlaying = player.isPlaying
                )
            }

            "NEXT" -> {
                markHostLanPlayIntent(true, graceMs = 6_000L)
                var didAppendContinue = false
                if (!player.hasNextMediaItem() && _playbackState.value.repeatMode == RepeatMode.CONTINUE) {
                    didAppendContinue = ensureContinuePlaybackQueueIfNeeded(
                        player = player,
                        isStateEnded = true,
                        syncToLan = false
                    )
                }
                val updatedQueueAfterEndCheck = _playbackState.value.queue
                if (player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                } else if (updatedQueueAfterEndCheck.isNotEmpty() && player.mediaItemCount > 0) {
                    player.seekTo(0, 0L)
                }
                val nextIdx = player.currentMediaItemIndex.coerceAtLeast(0)
                val nextTrack = _playbackState.value.queue.getOrNull(nextIdx)
                val allReady = nextTrack != null &&
                    isTrackPlayableFromLocalFile(nextTrack) &&
                    lanManager.isEveryRoomMemberReadyForTrack(nextTrack.id)
                if (
                    player.playbackState == Player.STATE_IDLE ||
                    player.playbackState == Player.STATE_ENDED ||
                    player.playerError != null
                ) {
                    player.prepare()
                }
                if (allReady) {
                    player.play()
                } else {
                    player.pause()
                }
                _playbackState.update {
                    it.copy(
                        currentQueueIndex = nextIdx,
                        currentTrack = nextTrack,
                        currentPositionMs = 0L,
                        isPlaying = allReady
                    )
                }
                updateLyricsForTrack(nextTrack)
                if (_playbackState.value.repeatMode == RepeatMode.CONTINUE) {
                    if (ensureContinuePlaybackQueueIfNeeded(player, isStateEnded = false, syncToLan = false)) {
                        didAppendContinue = true
                    }
                }
                syncHostStateToLanManager(
                    incrementQueueVersion = didAppendContinue,
                    coordinateBufferStart = true
                )
                if (nextTrack != null && isTrackPlayableFromLocalFile(nextTrack)) {
                    lanManager.notifyLocalTrackPreparedAndReady(nextTrack.id, 0L)
                }
            }

            "PREV" -> {
                markHostLanPlayIntent(true, graceMs = 6_000L)
                val restartSameTrack = player.currentPosition > 3000L || !player.hasPreviousMediaItem()
                if (restartSameTrack) {
                    player.seekTo(0L)
                } else {
                    player.seekToPreviousMediaItem()
                }
                val prevIdx = player.currentMediaItemIndex.coerceAtLeast(0)
                val prevTrack = currentTracks.getOrNull(prevIdx)
                val allReady = prevTrack != null &&
                    isTrackPlayableFromLocalFile(prevTrack) &&
                    lanManager.isEveryRoomMemberReadyForTrack(prevTrack.id)
                if (
                    player.playbackState == Player.STATE_IDLE ||
                    player.playbackState == Player.STATE_ENDED ||
                    player.playerError != null
                ) {
                    player.prepare()
                }
                if (allReady) {
                    player.play()
                    if (restartSameTrack && prevTrack != null) {
                        lanManager.emitAndBroadcastDiscretePlaybackEvent(
                            eventType = "SEEK",
                            trackId = prevTrack.id,
                            queueIndex = prevIdx,
                            positionMs = 0L,
                            isPlaying = true
                        )
                    }
                } else {
                    player.pause()
                }
                _playbackState.update {
                    it.copy(
                        currentQueueIndex = prevIdx,
                        currentTrack = prevTrack,
                        currentPositionMs = 0L,
                        isPlaying = allReady
                    )
                }
                updateLyricsForTrack(prevTrack)
                syncHostStateToLanManager(incrementQueueVersion = false, coordinateBufferStart = true)
                if (prevTrack != null && isTrackPlayableFromLocalFile(prevTrack)) {
                    lanManager.notifyLocalTrackPreparedAndReady(prevTrack.id, 0L)
                }
            }
        }
    }

    private fun applyGuestRoomSnapshot(snapshot: LanPlaybackSnapshot) {
        if (lanSessionState.value.mode != LanSessionMode.JOINED) return
        val player = mediaController ?: return
        latestLanSnapshot = snapshot
        if (abs(player.playbackParameters.speed - 1.0f) > 0.002f) {
            player.playbackParameters = PlaybackParameters.DEFAULT
        }
        isApplyingRemoteLanSync = true
        try {
            val resolvedEntries = snapshot.entries.map { entry ->
                val cachedFile = lanManager.getCachedAudioFileForTrack(entry.track.id)
                val isFromThisGuest = entry.addedByPeerIp.isNotBlank() &&
                    entry.addedByPeerIp == lanSessionState.value.localIp
                val localMatch = (_uiState.value.tracks.find { it.id == entry.track.id }
                    ?: allRawTracks.find { it.id == entry.track.id })?.takeIf { candidate ->
                    val fileExists = candidate.filePath.isBlank() || java.io.File(candidate.filePath).exists()
                    fileExists && (
                        isFromThisGuest || (
                            candidate.title == entry.track.title &&
                                candidate.artist == entry.track.artist &&
                                abs(candidate.durationMs - entry.track.durationMs) <= 1_000L
                            )
                        )
                }
                val cachedArtUri = lanManager.getCachedArtworkFileForTrack(entry.track.id)
                    ?.let { Uri.fromFile(it).toString() }
                val resolvedTrack = when {
                    cachedFile != null -> entry.track.copy(
                        contentUri = Uri.fromFile(cachedFile).toString(),
                        filePath = cachedFile.absolutePath,
                        albumArtUri = cachedArtUri ?: entry.track.albumArtUri ?: localMatch?.albumArtUri
                    )
                    localMatch != null -> localMatch
                    isFromThisGuest && (
                        entry.track.contentUri.startsWith("content://") ||
                            entry.track.contentUri.startsWith("file://")
                        ) -> entry.track
                    else -> entry.track.copy(
                        contentUri = lanManager.getStreamOrCacheUriForTrack(
                            track = entry.track,
                            sourcePeerIp = entry.addedByPeerIp
                        ),
                        filePath = "",
                        albumArtUri = cachedArtUri ?: entry.track.albumArtUri
                    )
                }
                entry.copy(track = resolvedTrack)
            }

            val incomingEntryIds = resolvedEntries.map { it.entryId }
            val incomingTracks = resolvedEntries.map { it.track }
            val currentEntryIds = _playbackState.value.queueEntryIds
            val targetIndex = if (incomingTracks.isEmpty()) -1
            else snapshot.currentIndex.coerceIn(0, incomingTracks.lastIndex)
            val targetTrack = incomingTracks.getOrNull(targetIndex)
            val targetTrackLocallyReady = isTrackPlayableFromLocalFile(targetTrack)
            val liveExpectedPosMs = if (snapshot.isPlaying && !snapshot.hostWaitingForPeers) {
                val computed = lanManager.computeExpectedPlaybackPositionMs(snapshot, SystemClock.elapsedRealtime())
                val dur = targetTrack?.durationMs ?: 0L
                if (dur > 0L) computed.coerceIn(0L, (dur - 500L).coerceAtLeast(0L)) else computed.coerceAtLeast(0L)
            } else {
                snapshot.positionMs.coerceAtLeast(0L)
            }
            val snapshotPosMs = liveExpectedPosMs
            var trackOrQueueSwitched = false

            if (incomingEntryIds != currentEntryIds || player.mediaItemCount != incomingTracks.size) {
                if (incomingTracks.isEmpty()) {
                    player.stop()
                    player.clearMediaItems()
                } else {
                    val activeIdxInPlayer = player.currentMediaItemIndex
                    val currentActiveEntryId = currentEntryIds.getOrNull(activeIdxInPlayer)
                    val targetActiveEntryId = incomingEntryIds.getOrNull(targetIndex)
                    if (currentActiveEntryId != null &&
                        currentActiveEntryId == targetActiveEntryId &&
                        activeIdxInPlayer in 0 until player.mediaItemCount
                    ) {

                        val prevMutating = isMutatingQueueInternally
                        isMutatingQueueInternally = true
                        try {
                            if (activeIdxInPlayer + 1 < player.mediaItemCount) {
                                player.removeMediaItems(activeIdxInPlayer + 1, player.mediaItemCount)
                            }
                            if (activeIdxInPlayer > 0) {
                                player.removeMediaItems(0, activeIdxInPlayer)
                            }
                            if (targetIndex > 0) {
                                val prefixItems = incomingTracks.subList(0, targetIndex).map(::buildMediaItem)
                                player.addMediaItems(0, prefixItems)
                            }
                            if (targetIndex + 1 < incomingTracks.size) {
                                val suffixItems = incomingTracks.subList(targetIndex + 1, incomingTracks.size).map(::buildMediaItem)
                                player.addMediaItems(suffixItems)
                            }
                        } finally {
                            isMutatingQueueInternally = prevMutating
                        }
                    } else {
                        trackOrQueueSwitched = true
                        lastGuestTrackTransitionElapsedMs = SystemClock.elapsedRealtime()
                        val prevMutating = isMutatingQueueInternally
                        isMutatingQueueInternally = true
                        try {
                            player.setMediaItems(
                                incomingTracks.map(::buildMediaItem),
                                targetIndex.coerceAtLeast(0),
                                snapshotPosMs
                            )
                            if (targetTrackLocallyReady) {
                                player.prepare()
                            }
                        } finally {
                            isMutatingQueueInternally = prevMutating
                        }
                    }
                }
            } else if (targetIndex >= 0 && player.currentMediaItemIndex != targetIndex) {
                trackOrQueueSwitched = true
                lastGuestTrackTransitionElapsedMs = SystemClock.elapsedRealtime()
                player.seekTo(targetIndex, snapshotPosMs)
                if (targetTrackLocallyReady) {
                    player.prepare()
                }
            }

            if (targetTrack != null && targetTrackLocallyReady) {
                lanManager.notifyLocalTrackPreparedAndReady(targetTrack.id, snapshotPosMs)
            }

            val nowElapsed = SystemClock.elapsedRealtime()
            val isProtectedByGuestPlayGrace = nowElapsed < guestLanPlayGraceUntilElapsedMs ||
                lanSessionState.value.isTransferringTrack
            val shouldKeepPlaying = !snapshot.hostWaitingForPeers &&
                !snapshot.isWaitingForPeersToLoad &&
                targetTrackLocallyReady &&
                (snapshot.isPlaying ||
                    (isProtectedByGuestPlayGrace && (player.isPlaying || player.playWhenReady || _playbackState.value.isPlaying)))

            if (targetIndex >= 0 && player.mediaItemCount > 0) {
                if (shouldKeepPlaying) {
                    consecutiveGuestPauseSnapshots = 0
                    if (!player.isPlaying && !player.playWhenReady) {
                        if (trackOrQueueSwitched || abs(player.currentPosition - snapshotPosMs) > 250L) {
                            player.seekTo(targetIndex, snapshotPosMs)
                        }
                        if (
                            player.playbackState == Player.STATE_IDLE ||
                            player.playbackState == Player.STATE_ENDED ||
                            player.playerError != null
                        ) {
                            player.prepare()
                        }
                        player.play()
                    } else if (
                        player.playbackState == Player.STATE_IDLE ||
                        player.playbackState == Player.STATE_ENDED ||
                        player.playerError != null
                    ) {
                        player.prepare()
                        player.play()
                    }
                } else if (snapshot.hostWaitingForPeers || snapshot.isWaitingForPeersToLoad || !targetTrackLocallyReady) {
                    if (player.isPlaying || player.playWhenReady) {
                        player.pause()
                    }
                } else {
                    consecutiveGuestPauseSnapshots++
                    if (consecutiveGuestPauseSnapshots >= 2 && (player.isPlaying || player.playWhenReady)) {
                        player.pause()
                    }
                }
            }

            val prevTrackId = _playbackState.value.currentTrack?.id
            val effectivePlaying = shouldKeepPlaying && targetTrack != null
            val effectivePosMs = if (player.isPlaying && !trackOrQueueSwitched) {
                player.currentPosition.coerceAtLeast(0L)
            } else {
                snapshotPosMs
            }
            updateCachedPlaybackMetrics(effectivePlaying, effectivePosMs)
            _playbackState.update {
                it.copy(
                    queue = incomingTracks,
                    queueEntryIds = incomingEntryIds,
                    currentQueueIndex = targetIndex.coerceAtLeast(0),
                    currentTrack = targetTrack,
                    isPlaying = effectivePlaying,
                    currentPositionMs = effectivePosMs,
                    durationMs = targetTrack?.durationMs ?: it.durationMs
                )
            }
            if (prevTrackId != targetTrack?.id) {
                updateLyricsForTrack(targetTrack)
            }
        } finally {
            isApplyingRemoteLanSync = false
        }
    }

    private fun clearPlaybackAndQueueOnLanExit() {

        flushActivePlaySession(resetSession = true)
        activeSessionTrack = null
        activeSessionDurationMs = 0L
        lastPlayStartElapsedMs = null

        stopLanFineDriftLoop(resetSpeed = true)
        stopProgressTracking()
        lanErrorRecoveryJob?.cancel()
        lanErrorRecoveryJob = null
        lanEntryOwnerById.clear()
        savedPreLanQueue = null
        savedPreLanQueueEntryIds = null
        savedPreLanQueueIndex = 0
        savedPreLanPositionMs = 0L
        savedPreLanHistory = emptyList()

        hostLanIntendedPlaying = false
        hostLanPlayGraceUntilElapsedMs = 0L
        guestLanPlayGraceUntilElapsedMs = 0L
        consecutiveGuestPauseSnapshots = 0
        pendingLanDownloadAfterFolderPick = null

        val player = mediaController
        isApplyingRemoteLanSync = true
        try {
            if (player != null) {
                player.playbackParameters = PlaybackParameters.DEFAULT
                player.pause()
                player.stop()
                player.clearMediaItems()
            }
            updateCachedPlaybackMetrics(false, 0L)

            _playbackState.update { state ->
                state.copy(
                    currentTrack = null,
                    isPlaying = false,
                    currentPositionMs = 0L,
                    durationMs = 0L,
                    queue = emptyList(),
                    queueEntryIds = emptyList(),
                    autoAppendedQueueEntryIds = emptySet(),
                    currentQueueIndex = -1,
                    originalContextTracks = emptyList(),
                    playHistory = emptyList(),
                    removedQueueTrackIds = emptySet(),
                    playbackSource = PlaybackSource.None,
                    isBuffering = false
                )
            }
        } finally {
            isApplyingRemoteLanSync = false
        }

        updateLyricsForTrack(null)
        _uiState.update { state ->
            state.copy(
                isPlayerExpanded = false,
                isQueueSheetOpen = false,
                showLyricsSyncEditor = false,
                showLyricsAlternativesSheet = false,
                lyricsAlternatives = emptyList(),
                isSearchingLyricsAlternatives = false,
                pendingLanPlayRequest = null,
                pendingLanDownloadPrompt = null,
                pendingLanAlbumDownloadChoice = null
            )
        }

        repository.clearLastTrackSnapshot()
    }

    fun postNotification(
        title: String,
        subtitle: String? = null,
        category: NotificationCategory = NotificationCategory.INFO,
        artworkUri: String? = null,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ) {
        _uiState.update {
            it.copy(
                activeNotification = OneUINotificationEvent(
                    title = title,
                    subtitle = subtitle,
                    category = category,
                    artworkUri = artworkUri,
                    actionLabel = actionLabel,
                    onAction = onAction
                )
            )
        }
    }

    fun dismissNotification() {
        _uiState.update { it.copy(activeNotification = null) }
    }

    private fun setupMediaController() {
        val context = getApplication<Application>()
        val sessionToken = SessionToken(
            context,
            ComponentName(context, PlaybackService::class.java)
        )
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()

        controllerFuture.addListener({
            try {
                val controller = controllerFuture.get()
                mediaController = controller
                PlaybackSessionFlushRegistry.isUiControllerAttached = true
                val savedRepeat = _playbackState.value.repeatMode
                controller.repeatMode = when (savedRepeat) {
                    RepeatMode.ALL -> Player.REPEAT_MODE_ALL
                    RepeatMode.ONE -> Player.REPEAT_MODE_ONE
                    RepeatMode.CONTINUE, RepeatMode.OFF -> Player.REPEAT_MODE_OFF
                }
                attachPlayerListener(controller)
                syncPlayerState(controller)
                if (controller.mediaItemCount == 0) {
                    restoreLastQueueIfIdle()
                }
            } catch (e: Exception) {
                android.util.Log.w("MusicPlayerViewModel", "Failed to connect MediaController", e)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun buildFallbackTrackFromMediaItem(
        mediaItem: MediaItem,
        fallbackId: Long,
        durationMs: Long
    ): AudioTrack {
        val meta = mediaItem.mediaMetadata
        val uriStr = mediaItem.localConfiguration?.uri?.toString() ?: ""
        val s = currentStrings()
        val albumTitle = meta.albumTitle?.toString() ?: s.unknownAlbumTitle
        return AudioTrack(
            id = fallbackId,
            title = meta.title?.toString() ?: s.unknownTrackTitle,
            artist = meta.artist?.toString() ?: s.unknownArtistName,
            album = albumTitle,
            albumId = computeCanonicalAlbumId(albumTitle),
            durationMs = durationMs.coerceAtLeast(0L),
            contentUri = uriStr,
            filePath = "",
            folderName = s.internalMemoryFolder,
            isFavorite = repository.isFavorite(fallbackId),
            albumArtUri = meta.artworkUri?.toString()
        )
    }

    private fun buildMediaItem(item: AudioTrack): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(item.displayTitle)
            .setArtist(item.displayArtist)
            .setAlbumTitle(item.displayAlbum)
            .setArtworkUri(item.albumArtUri?.let { Uri.parse(it) })
            .build()

        return MediaItem.Builder()
            .setMediaId(item.id.toString())
            .setUri(Uri.parse(item.contentUri))
            .setMediaMetadata(metadata)
            .build()
    }

    private fun attachPlayerListener(player: Player) {
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackStateInt: Int) {
                val playerDuration = player.duration.coerceAtLeast(0L)
                if (playerDuration > 0L) {
                    activeSessionDurationMs = playerDuration
                }
                val isHostBufferingOrRecovering =
                    lanSessionState.value.mode == LanSessionMode.HOSTING &&
                        !player.isPlaying &&
                        (playbackStateInt == Player.STATE_BUFFERING || player.playerError != null)
                val effectivePlaying = if (isHostBufferingOrRecovering) {
                    _playbackState.value.isPlaying || lanSessionState.value.isPlaying
                } else {
                    player.isPlaying
                }
                updateCachedPlaybackMetrics(effectivePlaying, player.currentPosition.coerceAtLeast(0L))
                _playbackState.update {
                    it.copy(
                        isBuffering = playbackStateInt == Player.STATE_BUFFERING,
                        durationMs = playerDuration
                    )
                }
                if (playbackStateInt == Player.STATE_BUFFERING && lanSessionState.value.mode == LanSessionMode.JOINED) {
                    if (abs(player.playbackParameters.speed - 1.0f) > 0.002f) {
                        player.playbackParameters = PlaybackParameters.DEFAULT
                    }
                }
                if (playbackStateInt == Player.STATE_READY) {
                    _playbackState.update { it.copy(durationMs = playerDuration) }
                    if (lanSessionState.value.isActive) {
                        val currentTrack = _playbackState.value.currentTrack
                        if (currentTrack != null && isTrackPlayableFromLocalFile(currentTrack)) {
                            lanManager.notifyLocalTrackPreparedAndReady(
                                trackId = currentTrack.id,
                                positionMs = player.currentPosition.coerceAtLeast(0L)
                            )
                        }
                    }
                } else if (playbackStateInt == Player.STATE_ENDED || playbackStateInt == Player.STATE_IDLE) {
                    flushActivePlaySession(resetSession = playbackStateInt == Player.STATE_ENDED)
                    if (playbackStateInt == Player.STATE_ENDED && _playbackState.value.repeatMode == RepeatMode.CONTINUE) {
                        val wasHosting = lanSessionState.value.mode == LanSessionMode.HOSTING
                        val appended = ensureContinuePlaybackQueueIfNeeded(
                            player = player,
                            isStateEnded = true,
                            syncToLan = false
                        )
                        if (appended) {
                            val targetIdx = (_playbackState.value.currentQueueIndex + 1)
                                .coerceIn(0, (_playbackState.value.queue.size - 1).coerceAtLeast(0))
                            if (targetIdx in 0 until player.mediaItemCount) {
                                val nextTrack = _playbackState.value.queue.getOrNull(targetIdx)
                                player.seekTo(targetIdx, 0L)
                                player.prepare()
                                val allReady = !wasHosting || (nextTrack != null &&
                                    isTrackPlayableFromLocalFile(nextTrack) &&
                                    lanManager.isEveryRoomMemberReadyForTrack(nextTrack.id))
                                if (allReady) {
                                    player.play()
                                } else {
                                    player.pause()
                                }
                                _playbackState.update {
                                    it.copy(
                                        currentQueueIndex = targetIdx,
                                        currentTrack = nextTrack,
                                        currentPositionMs = 0L,
                                        isPlaying = allReady
                                    )
                                }
                                updateLyricsForTrack(nextTrack)
                                if (wasHosting) {
                                    markHostLanPlayIntent(true, graceMs = 6_000L)
                                    syncHostStateToLanManager(
                                        incrementQueueVersion = true,
                                        coordinateBufferStart = true,
                                        desiredIsPlayingOverride = true
                                    )
                                    if (nextTrack != null && isTrackPlayableFromLocalFile(nextTrack)) {
                                        lanManager.notifyLocalTrackPreparedAndReady(nextTrack.id, 0L)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val isWaitingOnPeerBarrier =
                    lanSessionState.value.mode == LanSessionMode.HOSTING &&
                        lanSessionState.value.isWaitingForPeersToLoad
                val isHostBufferingOrError =
                    lanSessionState.value.mode == LanSessionMode.HOSTING &&
                        !isPlaying &&
                        (player.playbackState == Player.STATE_BUFFERING ||
                            player.playerError != null ||
                            resolveEffectiveHostPlaying(player, false))
                if (isHostBufferingOrError) {
                    val preservedPlaying = _playbackState.value.isPlaying || lanSessionState.value.isPlaying || hostLanIntendedPlaying
                    updateCachedPlaybackMetrics(preservedPlaying, player.currentPosition.coerceAtLeast(0L))
                } else {
                    if (!isPlaying && !player.playWhenReady && !isWaitingOnPeerBarrier) {
                        markHostLanPlayIntent(false)
                    }
                    updateCachedPlaybackMetrics(isPlaying, player.currentPosition.coerceAtLeast(0L))
                    _playbackState.update { it.copy(isPlaying = isPlaying) }
                }
                if (isPlaying) {
                    pauseFlushJob?.cancel()
                    pauseFlushJob = null
                    if (activeSessionTrack == null) {
                        activeSessionTrack = _playbackState.value.currentTrack
                        activeSessionDurationMs = player.duration.coerceAtLeast(0L)
                            .takeIf { it > 0L } ?: (_playbackState.value.currentTrack?.durationMs ?: 0L)
                    }
                    if (lastPlayStartElapsedMs == null) {
                        lastPlayStartElapsedMs = SystemClock.elapsedRealtime()
                    }
                    startProgressTracking()
                    if (lanSessionState.value.mode == LanSessionMode.HOSTING && !isApplyingRemoteLanSync) {
                        syncHostStateToLanManager(incrementQueueVersion = false, coordinateBufferStart = false)
                    }
                    if (castSessionState.value.isActive) {
                        player.volume = 0f
                        effectiveLocalPlayerVolume = 0f
                        pushCurrentStateToCastReceiver(incrementQueueVersion = false)
                    }
                } else {
                    sampleActivePlayTime()
                    lastPlayStartElapsedMs = null
                    stopProgressTracking()
                    if (lanSessionState.value.mode == LanSessionMode.JOINED &&
                        abs(player.playbackParameters.speed - 1.0f) > 0.002f
                    ) {
                        player.playbackParameters = PlaybackParameters.DEFAULT
                    }

                    pauseFlushJob?.cancel()
                    pauseFlushJob = viewModelScope.launch {
                        delay(3_000L)
                        flushActivePlaySession(resetSession = false)
                    }

                    if (
                        lanSessionState.value.mode == LanSessionMode.HOSTING &&
                        !isApplyingRemoteLanSync &&
                        !isWaitingOnPeerBarrier &&
                        player.playbackState != Player.STATE_BUFFERING &&
                        player.playerError == null
                    ) {
                        syncHostStateToLanManager(incrementQueueVersion = false, coordinateBufferStart = false)
                    }
                    if (castSessionState.value.isActive) {
                        player.volume = 0f
                        effectiveLocalPlayerVolume = 0f
                        pushCurrentStateToCastReceiver(incrementQueueVersion = false)
                    }
                }
                val curTrack = _playbackState.value.currentTrack
                val curPos = player.currentPosition.coerceAtLeast(0L)
                if (curTrack != null) {
                    repository.saveLastTrackSnapshot(
                        track = curTrack,
                        positionMs = curPos,
                        isPlaying = isPlaying,
                        queueTrackIds = _playbackState.value.queue.map { it.id }
                    )
                } else {
                    repository.updateLastTrackSnapshotPlayingState(isPlaying, curPos)
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                if (!lanSessionState.value.isActive) return
                lanErrorRecoveryJob?.cancel()
                lanErrorRecoveryJob = viewModelScope.launch(Dispatchers.Main.immediate) {
                    delay(600L)
                    if (!lanSessionState.value.isActive) return@launch
                    val currentIdx = player.currentMediaItemIndex.takeIf { it >= 0 }
                        ?: _playbackState.value.currentQueueIndex.coerceAtLeast(0)
                    val queue = _playbackState.value.queue
                    val track = queue.getOrNull(currentIdx) ?: _playbackState.value.currentTrack ?: return@launch
                    val entryId = _playbackState.value.queueEntryIds.getOrNull(currentIdx)
                    val ownerIp = entryId?.let { lanEntryOwnerById[it]?.second }
                        ?: lanSessionState.value.sharedQueueEntries.getOrNull(currentIdx)?.addedByPeerIp
                        ?: ""
                    val cachedFile = lanManager.getCachedAudioFileForTrack(track.id)
                    val resolvedTrack = if (cachedFile != null) {
                        track.copy(
                            contentUri = Uri.fromFile(cachedFile).toString(),
                            filePath = cachedFile.absolutePath
                        )
                    } else {
                        val streamUri = lanManager.getStreamOrCacheUriForTrack(track, ownerIp)
                        if (lanSessionState.value.mode == LanSessionMode.HOSTING && ownerIp.isNotBlank()) {
                            lanManager.ensureTrackCachedOnHost(track, ownerIp)
                        }
                        track.copy(
                            contentUri = streamUri,
                            filePath = ""
                        )
                    }
                    val updatedQueue = queue.toMutableList().apply {
                        if (currentIdx in indices) set(currentIdx, resolvedTrack)
                    }
                    _playbackState.update {
                        it.copy(
                            queue = updatedQueue,
                            currentTrack = resolvedTrack
                        )
                    }
                    if (currentIdx in 0 until player.mediaItemCount) {
                        val playerPos = player.currentPosition.coerceAtLeast(0L)
                        val targetPos = computeSafeLanTargetPositionMs(
                            idx = currentIdx,
                            playerPos = playerPos,
                            trackDurationMs = resolvedTrack.durationMs
                        )
                        player.replaceMediaItems(currentIdx, currentIdx + 1, listOf(buildMediaItem(resolvedTrack)))
                        player.seekTo(currentIdx, targetPos)
                        player.prepare()
                        val shouldPlay = lanSessionState.value.isPlaying || _playbackState.value.isPlaying
                        if (shouldPlay) {
                            player.play()
                        }
                    }
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                updateCachedPlaybackMetrics(player.isPlaying, newPosition.positionMs.coerceAtLeast(0L))
                if (reason == Player.DISCONTINUITY_REASON_SEEK ||
                    reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT
                ) {

                    sampleActivePlayTime()
                    lastPlayStartElapsedMs = if (player.isPlaying) SystemClock.elapsedRealtime() else null
                    if (castSessionState.value.isActive) {
                        castManager.pushPlaybackStateToReceiver(
                            track = _playbackState.value.currentTrack,
                            positionMs = newPosition.positionMs.coerceAtLeast(0L),
                            isPlaying = player.isPlaying,
                            incrementQueueVersion = false
                        )
                    }
                } else if (
                    reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION &&
                    oldPosition.mediaItemIndex == newPosition.mediaItemIndex
                ) {

                    flushActivePlaySession(resetSession = true)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (isMutatingQueueInternally) return

                val stateBefore = _playbackState.value
                val previousTrack = stateBefore.currentTrack

                flushActivePlaySession(resetSession = true)

                if (!lanSessionState.value.isActive &&
                    stateBefore.repeatMode == RepeatMode.ALL &&
                    stateBefore.queue.isNotEmpty() &&
                    (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT ||
                        (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                            player.currentMediaItemIndex == 0 &&
                            stateBefore.currentQueueIndex >= stateBefore.queue.lastIndex))
                ) {
                    restartRepeatAllCycle(player, lastPlayedTrack = previousTrack)
                    return
                }

                if (!lanSessionState.value.isActive) {
                    normalizeQueueAndHistory(player)
                }

                val idx = player.currentMediaItemIndex
                val currentMediaId = mediaItem?.mediaId?.toLongOrNull()
                val currentTrack = _playbackState.value.queue.getOrNull(idx)?.takeIf { currentMediaId == null || it.id == currentMediaId }
                    ?: _playbackState.value.queue.find { it.id == currentMediaId }
                    ?: _playbackState.value.originalContextTracks.find { it.id == currentMediaId }
                    ?: _uiState.value.tracks.find { it.id == currentMediaId }
                    ?: allRawTracks.find { it.id == currentMediaId }
                    ?: mediaItem?.let {
                        buildFallbackTrackFromMediaItem(
                            mediaItem = it,
                            fallbackId = currentMediaId ?: -1L,
                            durationMs = player.duration.coerceAtLeast(0L)
                        )
                    }

                val nowPosMs = player.currentPosition.coerceAtLeast(0L)
                updateCachedPlaybackMetrics(player.isPlaying, nowPosMs)

                startNewPlaySession(
                    track = currentTrack,
                    durationMs = player.duration.coerceAtLeast(0L).takeIf { it > 0L } ?: (currentTrack?.durationMs ?: 0L),
                    isPlayingNow = player.isPlaying
                )

                val safeIdx = player.currentMediaItemIndex.coerceAtLeast(0)
                _playbackState.update { state ->
                    val updatedHistory = if (lanSessionState.value.isActive) {
                        if (
                            previousTrack != null &&
                            currentTrack != null &&
                            previousTrack.id != currentTrack.id
                        ) {
                            buildNormalizedHistory(
                                history = state.playHistory,
                                appendTrack = previousTrack,
                                excludeTrackId = currentTrack.id
                            )
                        } else {
                            state.playHistory
                        }
                    } else {
                        state.queue.take(safeIdx.coerceAtMost(state.queue.size))
                    }

                    state.copy(
                        currentTrack = currentTrack,
                        currentQueueIndex = safeIdx,
                        durationMs = player.duration.coerceAtLeast(0L),
                        currentPositionMs = nowPosMs,
                        playHistory = updatedHistory
                    )
                }

                if (castSessionState.value.isActive) {
                    player.volume = 0f
                    effectiveLocalPlayerVolume = 0f
                    castManager.pushPlaybackStateToReceiver(
                        track = currentTrack,
                        positionMs = nowPosMs,
                        isPlaying = player.isPlaying,
                        incrementQueueVersion = true
                    )
                } else if (_uiState.value.sleepTimerSec == null || (_uiState.value.sleepTimerSec ?: 100) > 30) {
                    player.volume = 1.0f
                    effectiveLocalPlayerVolume = 1.0f
                }

                lanManager.enforceCacheQuotaAndSessionPolicy(
                    playHistoryOldestFirst = _playbackState.value.playHistory,
                    isLanActive = lanSessionState.value.isActive
                )

                updateLyricsForTrack(currentTrack)
                if (currentTrack != null) {
                    repository.saveLastTrackSnapshot(
                        track = currentTrack,
                        positionMs = nowPosMs,
                        isPlaying = player.isPlaying,
                        queueTrackIds = _playbackState.value.queue.map { it.id }
                    )
                }
                var didAppendContinueQueue = false
                if (_playbackState.value.repeatMode == RepeatMode.CONTINUE && player.mediaItemCount > 0) {
                    didAppendContinueQueue = ensureContinuePlaybackQueueIfNeeded(
                        player = player,
                        isStateEnded = false,
                        syncToLan = false
                    )
                }
                if (lanSessionState.value.mode == LanSessionMode.HOSTING && !isApplyingRemoteLanSync) {
                    val hostWantsPlay = player.isPlaying ||
                        player.playWhenReady ||
                        _playbackState.value.isPlaying ||
                        hostLanIntendedPlaying ||
                        lanSessionState.value.isWaitingForPeersToLoad
                    val hostHasLocalTrack = currentTrack != null && isTrackPlayableFromLocalFile(currentTrack)
                    if (currentTrack != null && hostHasLocalTrack) {
                        lanManager.notifyLocalTrackPreparedAndReady(currentTrack.id, nowPosMs)
                    }
                    val allReadyForNewTrack = currentTrack == null || (
                        hostHasLocalTrack && lanManager.isEveryRoomMemberReadyForTrack(currentTrack.id)
                    )
                    if (currentTrack != null && !allReadyForNewTrack) {
                        markHostLanPlayIntent(hostWantsPlay, graceMs = 8_000L)
                        player.pause()
                        player.seekTo(safeIdx, 0L)
                        updateCachedPlaybackMetrics(false, 0L)
                        _playbackState.update {
                            it.copy(
                                isPlaying = false,
                                currentPositionMs = 0L
                            )
                        }
                        syncHostStateToLanManager(
                            incrementQueueVersion = didAppendContinueQueue,
                            coordinateBufferStart = true,
                            desiredIsPlayingOverride = hostWantsPlay
                        )
                        lanManager.emitAndBroadcastDiscretePlaybackEvent(
                            eventType = "TRACK_CHANGED",
                            trackId = currentTrack.id,
                            queueIndex = safeIdx,
                            positionMs = 0L,
                            isPlaying = false
                        )
                    } else {
                        syncHostStateToLanManager(
                            incrementQueueVersion = didAppendContinueQueue,
                            coordinateBufferStart = true,
                            desiredIsPlayingOverride = hostWantsPlay
                        )
                    }
                }
            }

            override fun onRepeatModeChanged(repeatModeInt: Int) {
                val prevMode = _playbackState.value.repeatMode
                val mode = when (repeatModeInt) {
                    Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                    Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                    else -> if (prevMode == RepeatMode.CONTINUE) RepeatMode.CONTINUE else RepeatMode.OFF
                }
                _playbackState.update { it.copy(repeatMode = mode) }
                if (prevMode == RepeatMode.CONTINUE && mode != RepeatMode.CONTINUE) {
                    trimUpcomingAutoAppendedQueue(player)
                }
            }
        })
    }

    private fun syncPlayerState(player: Player) {
        if (player.shuffleModeEnabled) {
            player.shuffleModeEnabled = false
        }
        val currentMediaItem = player.currentMediaItem
        val currentMediaId = currentMediaItem?.mediaId?.toLongOrNull()
        val availableTracks = _uiState.value.tracks.ifEmpty { allRawTracks }
        val isLanActive = lanSessionState.value.isActive
        val sharedEntries = lanSessionState.value.sharedQueueEntries
        val currentQueueSnapshot = _playbackState.value.queue

        val reconstructedQueue = if (player.mediaItemCount > 0) {
            (0 until player.mediaItemCount).map { i ->
                val item = player.getMediaItemAt(i)
                val itemId = item.mediaId.toLongOrNull()
                if (isLanActive) {
                    val queueAtIdx = currentQueueSnapshot.getOrNull(i)?.takeIf { it.id == itemId }
                    val sharedAtIdx = sharedEntries.getOrNull(i)?.track?.takeIf { it.id == itemId }
                    val baseRoomTrack = queueAtIdx ?: sharedAtIdx ?: currentQueueSnapshot.find { it.id == itemId }
                    val cachedFile = itemId?.let { lanManager.getCachedAudioFileForTrack(it) }
                    when {
                        cachedFile != null && baseRoomTrack != null -> baseRoomTrack.copy(
                            contentUri = Uri.fromFile(cachedFile).toString(),
                            filePath = cachedFile.absolutePath
                        )
                        baseRoomTrack != null -> baseRoomTrack
                        cachedFile != null && itemId != null -> buildFallbackTrackFromMediaItem(
                            mediaItem = item,
                            fallbackId = itemId,
                            durationMs = if (i == player.currentMediaItemIndex) player.duration.coerceAtLeast(0L) else 0L
                        ).copy(
                            contentUri = Uri.fromFile(cachedFile).toString(),
                            filePath = cachedFile.absolutePath
                        )
                        else -> availableTracks.find { it.id == itemId }
                            ?: buildFallbackTrackFromMediaItem(
                                mediaItem = item,
                                fallbackId = itemId ?: (-5000L - i),
                                durationMs = if (i == player.currentMediaItemIndex) player.duration.coerceAtLeast(0L) else 0L
                            )
                    }
                } else {
                    availableTracks.find { it.id == itemId }
                        ?: currentQueueSnapshot.getOrNull(i)?.takeIf { it.id == itemId }
                        ?: currentQueueSnapshot.find { it.id == itemId }
                        ?: buildFallbackTrackFromMediaItem(
                            mediaItem = item,
                            fallbackId = itemId ?: (-5000L - i),
                            durationMs = if (i == player.currentMediaItemIndex) player.duration.coerceAtLeast(0L) else 0L
                        )
                }
            }
        } else {
            currentQueueSnapshot
        }

        val currentTrack = if (currentMediaItem != null) {
            if (isLanActive) {
                reconstructedQueue.getOrNull(player.currentMediaItemIndex)?.takeIf { it.id == currentMediaId }
                    ?: reconstructedQueue.find { it.id == currentMediaId }
                    ?: availableTracks.find { it.id == currentMediaId }
                    ?: buildFallbackTrackFromMediaItem(
                        mediaItem = currentMediaItem,
                        fallbackId = currentMediaId ?: -1L,
                        durationMs = player.duration.coerceAtLeast(0L)
                    )
            } else {
                reconstructedQueue.getOrNull(player.currentMediaItemIndex)?.takeIf { it.id == currentMediaId }
                    ?: availableTracks.find { it.id == currentMediaId }
                    ?: reconstructedQueue.find { it.id == currentMediaId }
                    ?: buildFallbackTrackFromMediaItem(
                        mediaItem = currentMediaItem,
                        fallbackId = currentMediaId ?: -1L,
                        durationMs = player.duration.coerceAtLeast(0L)
                    )
            }
        } else {
            null
        }

        val repeat = when (player.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            else -> if (_playbackState.value.repeatMode == RepeatMode.CONTINUE) RepeatMode.CONTINUE else RepeatMode.OFF
        }

        val livePlaying = player.isPlaying
        val livePosMs = player.currentPosition.coerceAtLeast(0L)
        updateCachedPlaybackMetrics(livePlaying, livePosMs)

        _playbackState.update { state ->
            val updatedContext = if (state.originalContextTracks.isNotEmpty() && availableTracks.isNotEmpty()) {
                state.originalContextTracks.map { orig ->
                    availableTracks.find { it.id == orig.id } ?: orig
                }
            } else if (state.originalContextTracks.isEmpty() && reconstructedQueue.isNotEmpty()) {
                reconstructedQueue
            } else {
                state.originalContextTracks
            }
            val syncedEntryIds = when {
                isLanActive && sharedEntries.size == reconstructedQueue.size ->
                    sharedEntries.map { it.entryId }
                state.queueEntryIds.size == reconstructedQueue.size ->
                    state.queueEntryIds
                else ->
                    reconstructedQueue.mapIndexed { idx, _ ->
                        state.queueEntryIds.getOrNull(idx)
                            ?: sharedEntries.getOrNull(idx)?.entryId
                            ?: UUID.randomUUID().toString()
                    }
            }

            val safeIdx = player.currentMediaItemIndex.coerceAtLeast(0)
            state.copy(
                isPlaying = livePlaying,
                repeatMode = repeat,
                currentTrack = currentTrack,
                queue = reconstructedQueue,
                queueEntryIds = syncedEntryIds,
                autoAppendedQueueEntryIds = state.autoAppendedQueueEntryIds.intersect(syncedEntryIds.toSet()),
                originalContextTracks = updatedContext,
                currentQueueIndex = safeIdx,
                playHistory = if (isLanActive) state.playHistory else reconstructedQueue.take(safeIdx.coerceAtMost(reconstructedQueue.size)),
                durationMs = player.duration.coerceAtLeast(0L),
                currentPositionMs = livePosMs
            )
        }
        if (!isLanActive && reconstructedQueue.isNotEmpty()) {
            normalizeQueueAndHistory(player)
        }
        updateLyricsForTrack(_playbackState.value.currentTrack ?: currentTrack)
        if (activeSessionTrack == null && currentTrack != null) {
            startNewPlaySession(
                track = currentTrack,
                durationMs = player.duration.coerceAtLeast(0L).takeIf { it > 0L } ?: currentTrack.durationMs,
                isPlayingNow = livePlaying
            )
        }
        if (currentTrack != null) {
            repository.saveLastTrackSnapshot(
                track = currentTrack,
                positionMs = livePosMs,
                isPlaying = livePlaying,
                queueTrackIds = reconstructedQueue.map { it.id }
            )
        }

        if (livePlaying) {
            startProgressTracking()
        }
    }

    private fun startProgressTracking() {
        progressJob?.cancel()
        val isLanHost = lanSessionState.value.mode == LanSessionMode.HOSTING
        val isCastActive = castSessionState.value.isActive
        if (!isAppInForeground && _uiState.value.crossfadeSec <= 0 && !isLanHost && !isCastActive) {
            progressJob = null
            return
        }
        progressJob = viewModelScope.launch {
            var lastStatsCheckpointElapsedMs = SystemClock.elapsedRealtime()
            while (isActive) {
                val player = mediaController
                if (player == null) {
                    delay(250L)
                    continue
                }
                val pos = player.currentPosition.coerceAtLeast(0L)
                val dur = player.duration.coerceAtLeast(0L)
                val livePlaying = player.isPlaying
                updateCachedPlaybackMetrics(livePlaying, pos)

                val nowElapsed = SystemClock.elapsedRealtime()
                val checkpointIntervalMs = if (_uiState.value.isStatsOpen) 1_000L else 3_000L
                if (livePlaying && (nowElapsed - lastStatsCheckpointElapsedMs) >= checkpointIntervalMs) {
                    lastStatsCheckpointElapsedMs = nowElapsed
                    flushActivePlaySession(resetSession = false)
                    if (castSessionState.value.isActive) {
                        castManager.pushPlaybackStateToReceiver(
                            track = _playbackState.value.currentTrack,
                            positionMs = pos,
                            isPlaying = livePlaying
                        )
                    }
                }

                val crossfadeMs = _uiState.value.crossfadeSec * 1000L
                val isCrossfadeEnabled = crossfadeMs > 0L && dur > crossfadeMs * 2 && (_uiState.value.sleepTimerSec ?: 100) > 30
                val remainingMs = (dur - pos).coerceAtLeast(0L)
                val isInCrossfadeWindow = isCrossfadeEnabled && (remainingMs in 1..crossfadeMs || pos < crossfadeMs)

                if (castSessionState.value.isActive) {
                    player.volume = 0f
                    effectiveLocalPlayerVolume = 0f
                } else if (isCrossfadeEnabled) {
                    if (remainingMs in 1..crossfadeMs) {
                        val v = (remainingMs.toFloat() / crossfadeMs.toFloat()).coerceIn(0.15f, 1.0f)
                        player.volume = v
                        effectiveLocalPlayerVolume = v
                    } else if (pos < crossfadeMs) {
                        val v = (0.25f + 0.75f * (pos.toFloat() / crossfadeMs.toFloat())).coerceIn(0.25f, 1.0f)
                        player.volume = v
                        effectiveLocalPlayerVolume = v
                    } else if (player.volume < 0.99f) {
                        player.volume = 1.0f
                        effectiveLocalPlayerVolume = 1.0f
                    }
                }

                if (isAppInForeground) {
                    _playbackState.update {
                        if (it.currentPositionMs == pos && (dur <= 0L || it.durationMs == dur)) {
                            it
                        } else {
                            it.copy(
                                currentPositionMs = pos,
                                durationMs = if (dur > 0) dur else it.durationMs
                            )
                        }
                    }
                    delay(250L)
                } else {
                    val stillHosting = lanSessionState.value.mode == LanSessionMode.HOSTING
                    val stillCasting = castSessionState.value.isActive

                    if (!livePlaying || (crossfadeMs <= 0L && !stillHosting && !stillCasting)) {
                        break
                    }
                    if (isInCrossfadeWindow) {
                        delay(250L)
                    } else if (stillHosting || stillCasting) {
                        delay(1_000L)
                    } else if (dur > crossfadeMs * 2) {
                        val remainingUntilCrossfadeMs = (dur - crossfadeMs - pos).coerceAtLeast(250L)
                        delay(remainingUntilCrossfadeMs.coerceAtMost(2_000L))
                    } else {
                        delay(1_500L)
                    }
                }
            }
        }
    }

    private fun stopProgressTracking() {
        progressJob?.cancel()
        progressJob = null
    }

    fun onPermissionResult(granted: Boolean) {
        if (!granted) {
            _uiState.update {
                it.copy(
                    hasPermission = false,
                    isPermissionChecked = true,
                    isLoading = false,
                    isInitialCacheLoaded = true
                )
            }
            return
        }
        _uiState.update { state ->
            state.copy(
                hasPermission = true,
                isPermissionChecked = true,
                isLoading = state.tracks.isEmpty() && !state.isInitialCacheLoaded
            )
        }
        loadLibrary()
    }

    fun loadLibrary() {
        loadLibraryJob?.cancel()
        loadLibraryJob = viewModelScope.launch {
            val minDuration = _uiState.value.minTrackDurationSec

            val cachedTracks = repository.getCachedTracks(minDuration)
            if (cachedTracks.isNotEmpty()) {
                allRawTracks = cachedTracks
                val cachedFolders = repository.groupFolders(cachedTracks)
                val cachedPaths = cachedFolders.map { it.path }.toSet()
                val cachedIncluded = repository.getIncludedFolderPaths(cachedPaths)
                applyFolderFilterAndRebuildSuspend(
                    rawTracks = cachedTracks,
                    allFolders = cachedFolders,
                    includedPaths = cachedIncluded,
                    notification = null,
                    isLoading = false
                )
                mediaController?.let { syncPlayerState(it) }
                restoreLastQueueIfIdle()
                refreshListeningStats()
            } else {
                _uiState.update { it.copy(isLoading = true) }
            }

            val (reconciledTracks, hadChanges) = repository.reconcileTracksWithMediaStore(minDuration, cachedTracks)
            val prunedPlaylists = if (reconciledTracks.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    repository.pruneDeletedTrackIdsFromPlaylists(
                        reconciledTracks.mapTo(HashSet(reconciledTracks.size)) { it.id }
                    )
                }
            } else {
                false
            }
            if (hadChanges || prunedPlaylists || cachedTracks.isEmpty()) {
                allRawTracks = reconciledTracks
                val allFolders = repository.groupFolders(reconciledTracks)
                val allPaths = allFolders.map { it.path }.toSet()
                val included = repository.getIncludedFolderPaths(allPaths)
                applyFolderFilterAndRebuildSuspend(
                    rawTracks = reconciledTracks,
                    allFolders = allFolders,
                    includedPaths = included,
                    notification = null,
                    isLoading = false
                )
                mediaController?.let { syncPlayerState(it) }
                restoreLastQueueIfIdle()
                refreshListeningStats()
            } else {
                _uiState.update { it.copy(isLoading = false, isInitialCacheLoaded = true) }
            }
        }
    }

    private fun applyFolderFilterAndRebuild(
        rawTracks: List<AudioTrack>,
        allFolders: List<AudioFolder>,
        includedPaths: Set<String>,
        scheme: SortScheme = _uiState.value.sortScheme,
        notification: String? = null,
        isLoading: Boolean = false
    ) {
        viewModelScope.launch {
            applyFolderFilterAndRebuildSuspend(
                rawTracks = rawTracks,
                allFolders = allFolders,
                includedPaths = includedPaths,
                scheme = scheme,
                notification = notification,
                isLoading = isLoading
            )
        }
    }

    private suspend fun applyFolderFilterAndRebuildSuspend(
        rawTracks: List<AudioTrack>,
        allFolders: List<AudioFolder>,
        includedPaths: Set<String>,
        scheme: SortScheme = _uiState.value.sortScheme,
        notification: String? = null,
        isLoading: Boolean = false
    ) {
        val computed = withContext(Dispatchers.Default) {
            val filtered = rawTracks
                .filter { track -> includedPaths.contains(repository.getTrackFolderPath(track)) }
                .sortedWithScheme(scheme)
            val alb = repository.groupAlbums(filtered).sortedWithScheme(scheme, filtered)
            val art = repository.groupArtists(filtered).sortedWithScheme(scheme)
            val fld = repository.groupFolders(filtered)
            val fav = filtered.filter { it.isFavorite }
            val pl = repository.getPlaylists(filtered).sortedWithScheme(scheme)
            object {
                val filteredTracks = filtered
                val albums = alb
                val artists = art
                val folders = fld
                val favorites = fav
                val playlists = pl
            }
        }

        _uiState.update {
            it.copy(
                tracks = computed.filteredTracks,
                albums = computed.albums,
                artists = computed.artists,
                folders = computed.folders,
                allFolders = allFolders,
                includedFolderPaths = includedPaths,
                sortScheme = scheme,
                favorites = computed.favorites,
                playlists = computed.playlists,
                selectedPlaylist = it.selectedPlaylist?.let { currentSel ->
                    computed.playlists.find { pl -> pl.id == currentSel.id }
                },
                offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                failedLyricsCount = repository.getFailedLyricsTrackIds().size,
                lastLyricsDownloadSummary = repository.getLastLyricsDownloadSummary(),
                isLoading = isLoading,
                isInitialCacheLoaded = true
            )
        }

        if (notification != null) {
            postNotification(title = notification, category = NotificationCategory.INFO)
        }
        if (firstFrameRendered) {
            flushPendingExternalNavigationIfReady()
            scheduleAutoDownloadForNewTracks(delayMs = 6000L)
        }
    }

    fun onFirstFrameRendered() {
        if (!firstFrameRendered) {
            firstFrameRendered = true
            flushPendingExternalNavigationIfReady()
            scheduleAutoDownloadForNewTracks(delayMs = 6000L)
        }
    }

    fun onExternalNavigationEvent(event: ExternalNavigationEvent) {
        if (!firstFrameRendered || _uiState.value.isLoading) {
            pendingExternalNavEvent = event
        } else {
            dispatchExternalNavigationEvent(event)
        }
    }

    private fun flushPendingExternalNavigationIfReady() {
        if (!firstFrameRendered || _uiState.value.isLoading) return
        val pending = pendingExternalNavEvent ?: return
        pendingExternalNavEvent = null
        dispatchExternalNavigationEvent(pending)
    }

    private fun dispatchExternalNavigationEvent(event: ExternalNavigationEvent) {
        when (event) {
            ExternalNavigationEvent.OpenLyricsDownloadSettings -> {
                lanManager.refreshStorageMetrics()
                _uiState.update { state ->
                    state.copy(
                        isPlayerExpanded = false,
                        isQueueSheetOpen = false,
                        showLanSheet = false,
                        showAddToPlaylistSheet = false,
                        showCreatePlaylistSheet = false,
                        artistPhotoPickerArtistName = null,
                        pendingLanPlayRequest = null,
                        isMultiSelectMode = false,
                        selectedTrackIds = emptySet(),
                        selectedAlbum = null,
                        selectedArtist = null,
                        selectedFolder = null,
                        selectedPlaylist = null,
                        expandedInlineAlbumId = null,
                        expandedInlinePlaylistId = null,
                        isStatsOpen = false,
                        isSettingsOpen = true,
                        settingsScrollTarget = SettingsScrollTarget.LYRICS_DOWNLOAD,
                        externalNavigationCounter = state.externalNavigationCounter + 1,
                        offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                        offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                        negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                        abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                        failedLyricsCount = repository.getFailedLyricsTrackIds().size,
                        lastLyricsDownloadSummary = repository.getLastLyricsDownloadSummary()
                    )
                }
            }

            ExternalNavigationEvent.OpenFullscreenPlayer -> {
                ensureTrackLoadedForExternalPlayerOpen()
                _uiState.update { state ->
                    state.copy(
                        isPlayerExpanded = _playbackState.value.currentTrack != null,
                        isQueueSheetOpen = false,
                        showLanSheet = false,
                        showAddToPlaylistSheet = false,
                        showCreatePlaylistSheet = false,
                        artistPhotoPickerArtistName = null,
                        pendingLanPlayRequest = null,
                        isMultiSelectMode = false,
                        selectedTrackIds = emptySet(),
                        isStatsOpen = false,
                        isSettingsOpen = false,
                        externalNavigationCounter = state.externalNavigationCounter + 1
                    )
                }
            }

            is ExternalNavigationEvent.OpenAlbum -> {
                val allAlbums = _uiState.value.albums.ifEmpty {
                    repository.groupAlbums(_uiState.value.tracks.ifEmpty { allRawTracks })
                }
                val matchedAlbum = allAlbums.find { it.id == event.albumId }
                if (matchedAlbum != null) {
                    _uiState.update { state ->
                        val useOverlay = state.detailOpenMode == DetailOpenMode.EXPANDABLE_OVERLAY
                        state.copy(
                            currentTab = MainTab.ALBUMS,
                            selectedAlbum = if (useOverlay) null else matchedAlbum,
                            expandedInlineAlbumId = if (useOverlay) matchedAlbum.id else null,
                            selectedArtist = null,
                            selectedFolder = null,
                            selectedPlaylist = null,
                            expandedInlinePlaylistId = null,
                            isPlayerExpanded = false,
                            isQueueSheetOpen = false,
                            showLanSheet = false,
                            showAddToPlaylistSheet = false,
                            showCreatePlaylistSheet = false,
                            artistPhotoPickerArtistName = null,
                            pendingLanPlayRequest = null,
                            isMultiSelectMode = false,
                            selectedTrackIds = emptySet(),
                            isStatsOpen = false,
                            isSettingsOpen = false,
                            externalNavigationCounter = state.externalNavigationCounter + 1
                        )
                    }
                }
            }

            ExternalNavigationEvent.OpenListeningStats -> {
                flushActivePlaySession(resetSession = false)
                refreshListeningStats()
                _uiState.update { state ->
                    state.copy(
                        isPlayerExpanded = false,
                        isQueueSheetOpen = false,
                        showLanSheet = false,
                        showAddToPlaylistSheet = false,
                        showCreatePlaylistSheet = false,
                        artistPhotoPickerArtistName = null,
                        pendingLanPlayRequest = null,
                        isMultiSelectMode = false,
                        selectedTrackIds = emptySet(),
                        selectedAlbum = null,
                        selectedArtist = null,
                        selectedFolder = null,
                        selectedPlaylist = null,
                        expandedInlineAlbumId = null,
                        expandedInlinePlaylistId = null,
                        isStatsOpen = true,
                        isSettingsOpen = false,
                        externalNavigationCounter = state.externalNavigationCounter + 1
                    )
                }
            }

            ExternalNavigationEvent.OpenLanSheet -> {
                _uiState.update { state ->
                    state.copy(
                        isPlayerExpanded = false,
                        isQueueSheetOpen = false,
                        showLanSheet = true,
                        showAddToPlaylistSheet = false,
                        showCreatePlaylistSheet = false,
                        artistPhotoPickerArtistName = null,
                        pendingLanPlayRequest = null,
                        isMultiSelectMode = false,
                        selectedTrackIds = emptySet(),
                        isStatsOpen = false,
                        isSettingsOpen = false,
                        externalNavigationCounter = state.externalNavigationCounter + 1
                    )
                }
            }

            is ExternalNavigationEvent.QuickConnectUri -> {
                handleQuickConnectUri(event.rawUri)
            }
        }
    }

    fun ensureQuickConnectServerActive() {
        lanManager.setDiscoveryActive(true)
    }

    fun handleQuickConnectUri(
        rawUriOrCode: String,
        fallbackMode: QuickConnectMode = QuickConnectMode.FRIEND
    ) {
        val parsed = QuickConnectUriCodec.parseUriOrCode(rawUriOrCode, fallbackMode) ?: return
        handleQuickConnectPayload(parsed)
    }

    private fun isSelfCandidateDeviceId(candidateId: String?): Boolean {
        val clean = candidateId?.trim().orEmpty()
        if (clean.isEmpty()) return false
        return repository.isSelfDeviceId(clean) ||
            clean.equals(_uiState.value.userProfile.deviceId.trim(), ignoreCase = true)
    }

    private fun notifyCannotAddSelfFriend() {
        postNotification(
            title = currentStrings().friendsCannotAddSelfToast,
            category = NotificationCategory.INFO
        )
    }

    fun handleQuickConnectPayload(payload: QuickConnectPayload) {
        when (payload.mode) {
            QuickConnectMode.FRIEND -> {
                if (payload.deviceOrReceiverId.isNotBlank()) {
                    if (isSelfCandidateDeviceId(payload.deviceOrReceiverId)) {
                        notifyCannotAddSelfFriend()
                        return
                    }
                    addFriendByIdentifier(payload.deviceOrReceiverId, payload.displayName)
                }
                if (payload.code.isNotBlank()) {
                    joinLanRoom(payload.code, payload.ipAddress.ifBlank { null })
                }
            }

            QuickConnectMode.LAN_ROOM -> {
                val targetInput = payload.code.ifBlank { payload.rawUri }
                if (targetInput.isNotBlank()) {
                    joinLanRoom(targetInput, payload.ipAddress.ifBlank { null })
                }
            }

            QuickConnectMode.CAST -> {
                val rawTarget = when {
                    payload.ipAddress.isNotBlank() && payload.code.isNotBlank() -> {
                        val port = payload.port.takeIf { it > 0 } ?: 43993
                        "${payload.ipAddress}:$port:${payload.code}"
                    }
                    payload.code.isNotBlank() -> payload.code
                    else -> payload.rawUri
                }
                if (rawTarget.isNotBlank()) {
                    connectCastByCode(rawTarget)
                }
            }
        }
    }

    private fun persistActiveQueueSnapshot() {
        if (lanSessionState.value.isActive) return
        val state = _playbackState.value
        val track = state.currentTrack ?: return
        val livePos = mediaController?.currentPosition?.coerceAtLeast(0L) ?: state.currentPositionMs
        val livePlaying = mediaController?.isPlaying ?: state.isPlaying
        val liveIdx = mediaController?.currentMediaItemIndex?.takeIf { it >= 0 } ?: state.currentQueueIndex
        repository.saveLastTrackSnapshot(
            track = track,
            positionMs = livePos,
            isPlaying = livePlaying,
            queueTrackIds = state.queue.map { it.id },
            currentQueueIndex = liveIdx
        )
    }

    private fun restoreLastQueueIfIdle() {
        if (lanSessionState.value.isActive) return
        if (_playbackState.value.currentTrack != null) return
        val player = mediaController
        if (player != null && player.mediaItemCount > 0) return
        val snapshot = repository.getLastTrackSnapshot() ?: return
        val availableTracks = _uiState.value.tracks.ifEmpty { allRawTracks }
        if (availableTracks.isEmpty()) return
        val tracksById = availableTracks.associateBy { it.id }
        val restoredQueue = snapshot.queueTrackIds
            .mapNotNull { tracksById[it] }
            .takeIf { it.isNotEmpty() }
            ?: tracksById[snapshot.trackId]?.let { listOf(it) }
            ?: return
        val rawTargetIndex = when {
            snapshot.currentQueueIndex in restoredQueue.indices &&
                restoredQueue[snapshot.currentQueueIndex].id == snapshot.trackId -> snapshot.currentQueueIndex
            else -> restoredQueue.indexOfFirst { it.id == snapshot.trackId }.coerceAtLeast(0)
        }
        val targetTrack = restoredQueue[rawTargetIndex]
        val startPosMs = if (snapshot.trackId == targetTrack.id) {
            snapshot.positionMs.coerceIn(0L, (targetTrack.durationMs - 500L).coerceAtLeast(0L))
        } else {
            0L
        }
        val entryIds = restoredQueue.map { UUID.randomUUID().toString() }
        if (player != null && player.mediaItemCount == 0) {
            val prevMutating = isMutatingQueueInternally
            isMutatingQueueInternally = true
            try {
                player.shuffleModeEnabled = false
                player.setMediaItems(restoredQueue.map(::buildMediaItem), rawTargetIndex, startPosMs)
                player.prepare()
                player.pause()
            } finally {
                isMutatingQueueInternally = prevMutating
            }
        }
        updateCachedPlaybackMetrics(false, startPosMs)
        _playbackState.update {
            it.copy(
                originalContextTracks = availableTracks,
                queue = restoredQueue,
                queueEntryIds = entryIds,
                currentQueueIndex = rawTargetIndex,
                currentTrack = targetTrack,
                playHistory = restoredQueue.take(rawTargetIndex),
                currentPositionMs = startPosMs,
                durationMs = targetTrack.durationMs,
                isPlaying = false
            )
        }
        updateLyricsForTrack(targetTrack)
    }

    private fun ensureTrackLoadedForExternalPlayerOpen() {
        if (_playbackState.value.currentTrack != null) return
        val availableTracks = _uiState.value.tracks.ifEmpty { allRawTracks }
        if (availableTracks.isEmpty()) return
        val snapshot = repository.getLastTrackSnapshot()
        val tracksById = availableTracks.associateBy { it.id }
        val restoredQueue = snapshot?.queueTrackIds
            ?.mapNotNull { tracksById[it] }
            ?.takeIf { it.isNotEmpty() }
            ?: availableTracks
        val rawTargetIndex = when {
            snapshot != null && snapshot.currentQueueIndex in restoredQueue.indices &&
                restoredQueue[snapshot.currentQueueIndex].id == snapshot.trackId -> snapshot.currentQueueIndex
            snapshot != null -> restoredQueue.indexOfFirst { it.id == snapshot.trackId }.coerceAtLeast(0)
            else -> 0
        }
        val targetTrack = restoredQueue[rawTargetIndex]
        val normalizedPrefix = buildNormalizedHistory(
            history = restoredQueue.take(rawTargetIndex),
            excludeTrackId = targetTrack.id
        )
        val upcomingSuffix = restoredQueue.drop(rawTargetIndex + 1)
        val finalRestoredQueue = normalizedPrefix + listOf(targetTrack) + upcomingSuffix
        val targetIndex = normalizedPrefix.size
        val startPosMs = if (snapshot != null && snapshot.trackId == targetTrack.id) {
            snapshot.positionMs.coerceIn(0L, (targetTrack.durationMs - 500L).coerceAtLeast(0L))
        } else {
            0L
        }
        val entryIds = finalRestoredQueue.map { UUID.randomUUID().toString() }
        mediaController?.let { player ->
            if (player.mediaItemCount == 0) {
                val prevMutating = isMutatingQueueInternally
                isMutatingQueueInternally = true
                try {
                    player.shuffleModeEnabled = false
                    player.setMediaItems(finalRestoredQueue.map(::buildMediaItem), targetIndex, startPosMs)
                    player.prepare()
                    player.pause()
                } finally {
                    isMutatingQueueInternally = prevMutating
                }
            }
        }
        updateCachedPlaybackMetrics(false, startPosMs)
        _playbackState.update {
            it.copy(
                originalContextTracks = availableTracks,
                queue = finalRestoredQueue,
                queueEntryIds = entryIds,
                currentQueueIndex = targetIndex,
                currentTrack = targetTrack,
                playHistory = normalizedPrefix,
                currentPositionMs = startPosMs,
                durationMs = targetTrack.durationMs,
                isPlaying = false
            )
        }
        updateLyricsForTrack(targetTrack)
    }

    fun clearSettingsScrollTarget() {
        _uiState.update { it.copy(settingsScrollTarget = null) }
    }

    private fun scheduleAutoDownloadForNewTracks(delayMs: Long = 6000L, updatePolicy: Boolean = false) {
        val app = getApplication<Application>()
        val enabled = _uiState.value.autoDownloadNewLyrics
        val wifiOnly = _uiState.value.autoDownloadLyricsWifiOnly
        val chargingIdleOnly = _uiState.value.autoDownloadChargingIdleOnly

        runCatching {
            LyricsDownloadWorker.ensureLyricsAutoWork(
                context = app,
                enabled = enabled,
                wifiOnly = wifiOnly,
                chargingAndIdleOnly = chargingIdleOnly,
                updatePolicy = updatePolicy
            )
        }.onFailure { err ->
            android.util.Log.w("MusicPlayerViewModel", "Failed to schedule periodic lyrics_auto work", err)
        }

        if (!enabled) {
            autoDownloadNewLyricsJob?.cancel()
            return
        }

        autoDownloadNewLyricsJob?.cancel()
        autoDownloadNewLyricsJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            delay(delayMs)
            val tracksSnapshot = _uiState.value.tracks.ifEmpty { allRawTracks }
            if (tracksSnapshot.isEmpty()) return@launch
            val quickFound = runCatching {
                repository.quickDownloadLyricsForNewTracksOnStartup(tracksSnapshot, maxNewTracks = 20)
            }.getOrDefault(0)
            if (quickFound > 0) {
                _uiState.update {
                    it.copy(
                        offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                        offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                        negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                        abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                        failedLyricsCount = repository.getFailedLyricsTrackIds().size,
                        lastLyricsDownloadSummary = repository.getLastLyricsDownloadSummary()
                    )
                }
            }
        }
    }

    fun setSettingsOpen(open: Boolean) {
        if (open) {
            lanManager.refreshStorageMetrics()
        }
        _uiState.update {
            it.copy(
                isSettingsOpen = open,
                settingsScrollTarget = if (open) it.settingsScrollTarget else null,
                offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                failedLyricsCount = repository.getFailedLyricsTrackIds().size,
                userPinnedLyricsCount = repository.getUserPinnedLyricsCount(),
                lastLyricsDownloadSummary = repository.getLastLyricsDownloadSummary()
            )
        }
    }

    fun setStatsOpen(open: Boolean) {
        _uiState.update { it.copy(isStatsOpen = open) }
        if (open) {
            flushActivePlaySession(resetSession = false)
            refreshListeningStats()
        }
    }

    fun forceRefreshListeningStats() {
        flushActivePlaySession(resetSession = false)
        refreshListeningStats(_uiState.value.statsPeriod)
    }

    fun setStatsPeriod(period: StatsPeriod) {
        _uiState.update { it.copy(statsPeriod = period) }
        refreshListeningStats(period)
    }

    fun setIncludePartialPlaysInStats(include: Boolean) {
        repository.setIncludePartialPlaysInStats(include)
        _uiState.update { it.copy(includePartialPlaysInStats = include) }
        flushActivePlaySession(resetSession = false)
        refreshListeningStats(_uiState.value.statsPeriod, include)
    }

    fun refreshListeningStats(
        period: StatsPeriod = _uiState.value.statsPeriod,
        includePartialPlays: Boolean = _uiState.value.includePartialPlaysInStats
    ) {
        refreshListeningStatsJob?.cancel()
        refreshListeningStatsJob = viewModelScope.launch(Dispatchers.IO) {
            val tracksSnapshot = _uiState.value.tracks.ifEmpty { allRawTracks }
            val summary = repository.getListeningStatistics(period, tracksSnapshot, includePartialPlays)
            withContext(Dispatchers.Main.immediate) {
                _uiState.update {
                    it.copy(
                        statsPeriod = period,
                        includePartialPlaysInStats = includePartialPlays,
                        statsSummary = summary
                    )
                }
            }
        }
    }

    fun clearListeningStats() {
        repository.clearListeningStatistics()
        refreshListeningStats()
        postNotification(currentStrings().notifStatsCleared(), category = NotificationCategory.INFO)
    }

    fun syncWithSystemPerAppLocaleIfPresent() {
        val context = getApplication<Application>()
        val sysLang = SystemLocaleBridge.getSystemPerAppLanguage(context)
        if (sysLang != null) {
            if (!repository.hasUserConfirmedLanguage() || sysLang != _uiState.value.appLanguage) {
                repository.setAppLanguage(sysLang)
                val s = stringsForLanguage(sysLang)
                _uiState.update {
                    it.copy(
                        appLanguage = sysLang,
                        showFirstLaunchLanguageDialog = false
                    )
                }
            }
        } else if (!repository.hasUserConfirmedLanguage()) {
            val detected = SystemLocaleBridge.detectSystemLanguage()
            val s = stringsForLanguage(detected)
            _uiState.update {
                it.copy(
                    appLanguage = detected,
                    showFirstLaunchLanguageDialog = true
                )
            }
        }
    }

    fun onSystemLocaleChangedExternally(newLanguage: AppLanguage) {
        if (_uiState.value.appLanguage != newLanguage) {
            repository.setAppLanguage(newLanguage)
            val s = stringsForLanguage(newLanguage)
            _uiState.update {
                it.copy(
                    appLanguage = newLanguage,
                    showFirstLaunchLanguageDialog = false
                )
            }
        }
    }

    fun confirmFirstLaunchLanguage(language: AppLanguage) {
        setAppLanguage(language)
        maybeShowWelcomeGreetingBanner()
    }

    fun setAppLanguage(language: AppLanguage) {
        val context = getApplication<Application>()
        repository.setAppLanguage(language)
        SystemLocaleBridge.applySystemPerAppLanguage(context, language)
        val s = stringsForLanguage(language)
        _uiState.update {
            it.copy(
                appLanguage = language,
                showFirstLaunchLanguageDialog = false
            )
        }
        refreshListeningStats()
        postNotification(
            title = s.notifLanguageSelected(language.nativeLabel),
            category = NotificationCategory.INFO
        )
    }

    fun updateSortScheme(newScheme: SortScheme) {
        repository.setSortScheme(newScheme)
        applyFolderFilterAndRebuild(
            rawTracks = allRawTracks,
            allFolders = _uiState.value.allFolders,
            includedPaths = _uiState.value.includedFolderPaths,
            scheme = newScheme
        )
    }

    fun updateTabOrder(newOrder: List<MainTab>) {
        val normalized = (newOrder + MainTab.entries).distinct()
        repository.setMainTabOrderNames(normalized.map { it.name })
        _uiState.update { it.copy(tabOrder = normalized) }
    }

    fun setAppThemeMode(mode: AppThemeMode) {
        repository.setAppThemeMode(mode)
        _uiState.update { it.copy(appThemeMode = mode) }
    }

    fun setPlayerCoverBrightness(brightness: Float) {
        val percent = com.dentarune.player.ui.theme.coverBrightnessMultiplierToPercent(brightness)
        val clamped = com.dentarune.player.ui.theme.coverBrightnessPercentToMultiplier(percent)
        repository.setPlayerCoverBrightnessPercent(percent)
        _uiState.update { it.copy(playerCoverBrightness = clamped) }
    }

    fun setCoverGlowIntensity(value: Float) {
        val clamped = value.coerceIn(0.0f, 1.0f)
        repository.setCoverGlowIntensity(clamped)
        _uiState.update { it.copy(coverGlowIntensity = clamped) }
    }

    fun setGlowThemeMode(mode: GlowThemeMode) {
        repository.setGlowThemeMode(mode)
        _uiState.update { it.copy(glowThemeMode = mode) }
    }

    fun previewCustomTheme(colorArgb: Int, brightness: Float) {
        val clamped = brightness.coerceIn(0.2f, 1.0f)
        _uiState.update {
            it.copy(
                glowThemeMode = GlowThemeMode.CUSTOM_COLOR,
                customThemeColorArgb = colorArgb,
                customThemeBrightness = clamped
            )
        }
    }

    fun commitCustomTheme(colorArgb: Int, brightness: Float) {
        val clamped = brightness.coerceIn(0.2f, 1.0f)
        repository.setGlowThemeMode(GlowThemeMode.CUSTOM_COLOR)
        repository.setCustomThemeColorArgb(colorArgb)
        repository.setCustomThemeBrightness(clamped)
        _uiState.update {
            it.copy(
                glowThemeMode = GlowThemeMode.CUSTOM_COLOR,
                customThemeColorArgb = colorArgb,
                customThemeBrightness = clamped
            )
        }
    }

    fun setCrossfadeSec(sec: Int) {
        val clamped = sec.coerceIn(0, 12)
        repository.setCrossfadeSec(clamped)
        _uiState.update { it.copy(crossfadeSec = clamped) }
        if (clamped == 0 && !castSessionState.value.isActive && (_uiState.value.sleepTimerSec ?: 100) > 30) {
            mediaController?.volume = 1.0f
            effectiveLocalPlayerVolume = 1.0f
        }
        if (!isAppInForeground) {
            val needsBackgroundTracking = clamped > 0 ||
                lanSessionState.value.mode == LanSessionMode.HOSTING ||
                castSessionState.value.isActive
            if (!needsBackgroundTracking || mediaController?.isPlaying != true) {
                stopProgressTracking()
            } else {
                startProgressTracking()
            }
        }
    }

    fun setVolumeNormalizationEnabled(enabled: Boolean) {
        repository.setVolumeNormalizationEnabled(enabled)
        VolumeNormalizationController.isEnabled = enabled
        _uiState.update { it.copy(volumeNormalizationEnabled = enabled) }
    }

    fun setVolumeNormalizationPreset(preset: VolumeNormalizationPreset) {
        repository.setVolumeNormalizationPreset(preset)
        VolumeNormalizationController.preset = preset
        _uiState.update { it.copy(volumeNormalizationPreset = preset) }
    }

    fun markLyricsNotificationPermissionAsked() {
        repository.setAskedNotificationPermissionForLyrics(true)
        _uiState.update { it.copy(hasAskedLyricsNotificationPermission = true) }
    }

    fun preloadAllLyricsOffline(onlyFailedTracks: Boolean = false) {
        if (_uiState.value.isPreloadingLyrics) return
        if (!repository.isNetworkConnected()) {
            postNotification(currentStrings().notifLyricsNoNetwork, category = NotificationCategory.LYRICS_CACHE)
            return
        }
        viewModelScope.launch {
            val tracksToLoad = _uiState.value.tracks
                .ifEmpty { allRawTracks }
                .ifEmpty { repository.getLibraryFilteredTracks() }
            if (tracksToLoad.isEmpty()) {
                postNotification(currentStrings().notifLyricsNoTracksAccess, category = NotificationCategory.LYRICS_CACHE)
                return@launch
            }
            val recordedFailedIds = repository.getFailedLyricsTrackIds()
            val missingCount = if (onlyFailedTracks && recordedFailedIds.isNotEmpty()) {
                tracksToLoad.count { !repository.hasOfflineCachedLyrics(it.id) && it.id in recordedFailedIds }
            } else {
                tracksToLoad.count { !repository.hasOfflineCachedLyrics(it.id) }
            }
            if (missingCount == 0) {
                postNotification(currentStrings().notifLyricsAllAlreadyLoaded, category = NotificationCategory.LYRICS_CACHE)
                return@launch
            }
            if (!repository.isWifiConnected()) {
                postNotification(currentStrings().notifLyricsMobileDataWarning, category = NotificationCategory.LYRICS_CACHE)
            }

            _uiState.update {
                it.copy(
                    isPreloadingLyrics = true,
                    isPreloadWaitingForNetwork = false,
                    lyricsPreloadLoaded = 0,
                    lyricsPreloadTotal = missingCount.coerceAtLeast(1),
                    lyricsPreloadSaved = 0,
                    lyricsPreloadNotFound = 0,
                    lyricsPreloadFailed = 0
                )
            }
            val app = getApplication<Application>()
            val enqueued = runCatching {
                LyricsDownloadWorker.enqueuePreloadCheck(app, onlyFailedTracks = onlyFailedTracks)
                true
            }.getOrDefault(false)

            if (!enqueued) {
                val summary = repository.downloadMissingLyrics(
                    tracks = tracksToLoad,
                    onlyFailedTracks = onlyFailedTracks,
                    skipNegativeCached = false
                ) { progress ->
                    _uiState.update {
                        it.copy(
                            lyricsPreloadLoaded = progress.checkedCount,
                            lyricsPreloadTotal = progress.totalCount,
                            lyricsPreloadSaved = progress.savedCount,
                            lyricsPreloadNotFound = progress.notFoundCount,
                            lyricsPreloadFailed = progress.failedCount,
                            offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                            offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                            negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                            abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                            failedLyricsCount = repository.getFailedLyricsTrackIds().size
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        isPreloadingLyrics = false,
                        isPreloadWaitingForNetwork = false,
                        lastLyricsDownloadSummary = summary,
                        offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                        offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                        negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                        abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                        failedLyricsCount = repository.getFailedLyricsTrackIds().size
                    )
                }
                if (_uiState.value.currentLyrics.isEmpty() && _playbackState.value.currentTrack != null) {
                    updateLyricsForTrack(_playbackState.value.currentTrack)
                }
            }
        }
    }

    fun retryNotFoundLyrics() {
        if (_uiState.value.isPreloadingLyrics) return
        repository.resetNegativeLyricsCacheForRetry()
        _uiState.update {
            it.copy(
                negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                abandonedLyricsCount = repository.getAbandonedLyricsCount()
            )
        }
        postNotification(currentStrings().notifLyricsRetryReset, category = NotificationCategory.INFO)
        preloadAllLyricsOffline(onlyFailedTracks = false)
    }

    fun retryAbandonedLyrics() {
        if (_uiState.value.isPreloadingLyrics) return
        repository.resetAbandonedLyricsForRetry()
        _uiState.update {
            it.copy(
                negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                abandonedLyricsCount = repository.getAbandonedLyricsCount()
            )
        }
        postNotification(currentStrings().notifLyricsRetryReset, category = NotificationCategory.INFO)
        preloadAllLyricsOffline(onlyFailedTracks = false)
    }

    fun retryFailedLyrics() {
        if (_uiState.value.isPreloadingLyrics) return
        repository.resetFailedLyricsForRetry()
        preloadAllLyricsOffline(onlyFailedTracks = true)
    }

    fun cancelLyricsPreloadWork() {
        val app = getApplication<Application>()
        runCatching { LyricsDownloadWorker.cancelWork(app) }
        _uiState.update {
            it.copy(
                isPreloadingLyrics = false,
                isPreloadWaitingForNetwork = false,
                lastLyricsDownloadSummary = repository.getLastLyricsDownloadSummary(),
                offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                failedLyricsCount = repository.getFailedLyricsTrackIds().size
            )
        }
    }

    fun clearOfflineLyricsCache() {
        repository.clearOfflineLyricsCache()
        _uiState.update {
            it.copy(
                offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                failedLyricsCount = 0,
                userPinnedLyricsCount = repository.getUserPinnedLyricsCount(),
                lastLyricsDownloadSummary = null
            )
        }
        postNotification(currentStrings().notifLyricsDeletedSuccess, category = NotificationCategory.INFO)
        updateLyricsForTrack(_playbackState.value.currentTrack)
    }

    fun openLyricsAlternativesSheet(expandCustomQuery: Boolean = false) {
        val track = _playbackState.value.currentTrack ?: return
        _uiState.update {
            it.copy(
                showLyricsAlternativesSheet = true,
                expandCustomQueryInAlternativesSheet = expandCustomQuery,
                currentLyricsPinned = repository.isTrackLyricsUserPinned(track.id),
                currentLyricsUserHidden = repository.isTrackLyricsUserHidden(track.id)
            )
        }
        searchLyricsAlternatives(customTitle = null, customArtist = null)
    }

    fun dismissLyricsAlternativesSheet() {
        lyricsAlternativesSearchJob?.cancel()
        lyricsAlternativesSearchJob = null
        _uiState.update {
            it.copy(
                showLyricsAlternativesSheet = false,
                expandCustomQueryInAlternativesSheet = false,
                isSearchingLyricsAlternatives = false
            )
        }
    }

    fun searchLyricsAlternatives(customTitle: String? = null, customArtist: String? = null) {
        val track = _playbackState.value.currentTrack ?: return
        lyricsAlternativesSearchJob?.cancel()
        _uiState.update {
            it.copy(
                lyricsAlternatives = emptyList(),
                isSearchingLyricsAlternatives = true
            )
        }
        lyricsAlternativesSearchJob = viewModelScope.launch {
            val finalRanked = runCatching {
                repository.searchLyricsAlternatives(
                    track = track,
                    customTitle = customTitle,
                    customArtist = customArtist
                ) { partialRanked, _ ->
                    _uiState.update { state ->
                        state.copy(lyricsAlternatives = partialRanked)
                    }
                }
            }.getOrDefault(emptyList())

            _uiState.update { state ->
                state.copy(
                    lyricsAlternatives = finalRanked,
                    isSearchingLyricsAlternatives = false
                )
            }
        }
    }

    fun selectLyricsAlternative(candidate: LyricsCandidate) {
        val track = _playbackState.value.currentTrack ?: return
        lyricsAlternativesSearchJob?.cancel()
        lyricsFetchJob?.cancel()
        viewModelScope.launch {
            val res = repository.applyAndPinLyricsCandidate(track, candidate)
            _uiState.update {
                it.copy(
                    currentLyrics = res.lines,
                    currentLyricsSynced = res.isSynced,
                    currentLyricsHasWordTiming = res.hasWordTiming,
                    currentLyricsSource = res.sourceName,
                    currentLyricsPinned = true,
                    currentLyricsUserHidden = false,
                    currentLyricsIsManualSync = false,
                    isLyricsLoading = false,
                    showLyricsAlternativesSheet = false,
                    expandCustomQueryInAlternativesSheet = false,
                    isSearchingLyricsAlternatives = false,
                    offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                    offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                    negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                    abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                    userPinnedLyricsCount = repository.getUserPinnedLyricsCount()
                )
            }
            postNotification(
                title = currentStrings().notifLyricsPinnedTitle,
                subtitle = res.sourceName.takeIf { it.isNotBlank() },
                category = NotificationCategory.INFO
            )
        }
    }

    fun restoreAutoLyricsChoiceForCurrentTrack() {
        val track = _playbackState.value.currentTrack ?: return
        lyricsAlternativesSearchJob?.cancel()
        viewModelScope.launch {
            repository.resetTrackLyricsChoiceToAuto(track)
            _uiState.update {
                it.copy(
                    showLyricsAlternativesSheet = false,
                    expandCustomQueryInAlternativesSheet = false,
                    isSearchingLyricsAlternatives = false,
                    currentLyricsPinned = false,
                    currentLyricsUserHidden = false,
                    currentLyricsIsManualSync = false,
                    offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                    offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                    negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                    abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                    userPinnedLyricsCount = repository.getUserPinnedLyricsCount()
                )
            }
            postNotification(
                title = currentStrings().notifLyricsChoiceResetTitle,
                category = NotificationCategory.INFO
            )
            updateLyricsForTrack(track)
        }
    }

    fun openLyricsSyncEditor(mode: LyricsSyncEditorMode) {
        if (_playbackState.value.currentTrack == null) return
        _uiState.update {
            it.copy(
                showLyricsSyncEditor = true,
                lyricsSyncEditorMode = mode,
                showLyricsAlternativesSheet = false
            )
        }
    }

    fun dismissLyricsSyncEditor() {
        setPlaybackSpeed(1.0f)
        _uiState.update {
            it.copy(showLyricsSyncEditor = false)
        }
    }

    fun saveManualLyricsSync(lines: List<TimedLyric>) {
        val track = _playbackState.value.currentTrack ?: return
        setPlaybackSpeed(1.0f)
        viewModelScope.launch {
            val s = currentStrings()
            val res = repository.saveManualLyricsSync(
                track = track,
                lines = lines,
                sourceName = s.manualSyncSourceName
            )
            _uiState.update {
                it.copy(
                    currentLyrics = res.lines,
                    currentLyricsSynced = true,
                    currentLyricsHasWordTiming = res.hasWordTiming,
                    currentLyricsSource = res.sourceName,
                    currentLyricsPinned = true,
                    currentLyricsUserHidden = false,
                    currentLyricsIsManualSync = true,
                    showLyricsSyncEditor = false,
                    offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                    offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                    userPinnedLyricsCount = repository.getUserPinnedLyricsCount()
                )
            }
            postNotification(
                title = s.syncSavedSuccessToast,
                subtitle = track.localizedTitle(s),
                category = NotificationCategory.INFO,
                artworkUri = track.albumArtUri
            )
        }
    }

    fun resetManualLyricsSyncForCurrentTrack() {
        restoreAutoLyricsChoiceForCurrentTrack()
    }

    fun setPlaybackSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(safeSpeed)
    }

    fun hideLyricsForCurrentTrack() {
        val track = _playbackState.value.currentTrack ?: return
        lyricsAlternativesSearchJob?.cancel()
        lyricsFetchJob?.cancel()
        viewModelScope.launch {
            repository.hideLyricsForTrack(track)
            _uiState.update {
                it.copy(
                    showLyricsAlternativesSheet = false,
                    expandCustomQueryInAlternativesSheet = false,
                    isSearchingLyricsAlternatives = false,
                    currentLyrics = emptyList(),
                    currentLyricsSynced = false,
                    currentLyricsHasWordTiming = false,
                    currentLyricsSource = "",
                    currentLyricsPinned = false,
                    currentLyricsUserHidden = true,
                    isLyricsLoading = false,
                    offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                    offlineLyricsCacheSizeBytes = repository.getOfflineLyricsCacheSizeBytes(),
                    negativeLyricsCachedCount = repository.getAwaitingRetryLyricsCount(),
                    abandonedLyricsCount = repository.getAbandonedLyricsCount(),
                    userPinnedLyricsCount = repository.getUserPinnedLyricsCount()
                )
            }
            postNotification(
                title = currentStrings().notifLyricsHiddenForTrackTitle,
                category = NotificationCategory.INFO
            )
        }
    }

    fun onAppForegroundChanged(isForeground: Boolean) {
        isAppInForeground = isForeground
        lanManager.setDiscoveryActive(isForeground)
        if (isForeground) {
            val player = mediaController
            if (player != null) {
                if (player.mediaItemCount > 0) {
                    syncPlayerState(player)
                } else {
                    restoreLastQueueIfIdle()
                }
                if (player.isPlaying) {
                    startProgressTracking()
                } else {
                    stopProgressTracking()
                }
            } else if (_playbackState.value.isPlaying) {
                startProgressTracking()
            }
            refreshListeningStats()
            lanManager.refreshStorageMetrics()
        } else {
            persistActiveQueueSnapshot()
            val needsBackgroundTracking = _uiState.value.crossfadeSec > 0 ||
                lanSessionState.value.mode == LanSessionMode.HOSTING ||
                castSessionState.value.isActive
            if (!needsBackgroundTracking || mediaController?.isPlaying != true) {
                stopProgressTracking()
            } else {
                startProgressTracking()
            }
        }
    }

    fun clearLyricsSearchTraceLog() {
        LyricsSearchTraceLogger.clear()
        _uiState.update { it.copy(profileComparisonReport = null) }
    }

    fun runLyricsProfileComparison(sampleSize: Int = 30) {
        if (_uiState.value.isRunningProfileComparison) return
        viewModelScope.launch {
            val pool = _uiState.value.tracks
                .ifEmpty { allRawTracks }
                .ifEmpty { repository.getLibraryFilteredTracks() }
            if (pool.isEmpty()) return@launch
            _uiState.update {
                it.copy(
                    isRunningProfileComparison = true,
                    profileComparisonReport = null
                )
            }
            val report = runCatching {
                repository.runProfileComparisonDiagnostic(tracksPool = pool, sampleSize = sampleSize)
            }.getOrNull()
            _uiState.update {
                it.copy(
                    isRunningProfileComparison = false,
                    profileComparisonReport = report
                )
            }
        }
    }

    fun setAutoDownloadNewLyrics(enabled: Boolean) {
        val currentList = _uiState.value.tracks.ifEmpty { allRawTracks }
        repository.setAutoDownloadNewLyrics(enabled, currentList)
        _uiState.update { it.copy(autoDownloadNewLyrics = enabled) }
        scheduleAutoDownloadForNewTracks(delayMs = 1500L, updatePolicy = true)
    }

    fun setAutoDownloadLyricsWifiOnly(wifiOnly: Boolean) {
        repository.setAutoDownloadLyricsWifiOnly(wifiOnly)
        _uiState.update { it.copy(autoDownloadLyricsWifiOnly = wifiOnly) }
        if (_uiState.value.autoDownloadNewLyrics) {
            scheduleAutoDownloadForNewTracks(delayMs = 2000L, updatePolicy = true)
        }
    }

    fun setAutoDownloadChargingIdleOnly(enabled: Boolean) {
        repository.setAutoDownloadChargingIdleOnly(enabled)
        _uiState.update { it.copy(autoDownloadChargingIdleOnly = enabled) }
        if (_uiState.value.autoDownloadNewLyrics) {
            scheduleAutoDownloadForNewTracks(delayMs = 2000L, updatePolicy = true)
        }
    }

    fun setLanMaxCacheLimitBytes(limitBytes: Long) {
        lanManager.setMaxCacheLimitBytes(
            limitBytes = limitBytes,
            playHistoryTrackIds = _playbackState.value.playHistory.map { it.id }
        )
    }

    fun setShowLanSheet(show: Boolean) {
        lanManager.setLanSheetOpen(show)
        if (!show && !lanSessionState.value.isActive) {
            lanManager.enforceCacheQuotaAndSessionPolicy(
                playHistoryOldestFirst = _playbackState.value.playHistory,
                isLanActive = false
            )
        }
        _uiState.update { it.copy(showLanSheet = show) }
    }

    fun startLanHost(
        permissionMode: LanPermissionMode = LanPermissionMode.HOST_ONLY,
        includeLocalQueue: Boolean = true,
        visibility: LanRoomVisibility = LanRoomVisibility.OPEN
    ) {
        if (castSessionState.value.isActive) {
            leaveCastSession()
        }
        lanEntryOwnerById.clear()
        val player = mediaController
        val initialQueue = if (includeLocalQueue) _playbackState.value.queue else emptyList()
        if (!includeLocalQueue) {
            isApplyingRemoteLanSync = true
            try {
                player?.stop()
                player?.clearMediaItems()
                updateCachedPlaybackMetrics(false, 0L)
                _playbackState.update {
                    it.copy(
                        queue = emptyList(),
                        queueEntryIds = emptyList(),
                        autoAppendedQueueEntryIds = emptySet(),
                        originalContextTracks = emptyList(),
                        removedQueueTrackIds = emptySet(),
                        currentTrack = null,
                        currentQueueIndex = -1,
                        isPlaying = false,
                        currentPositionMs = 0L
                    )
                }
                updateLyricsForTrack(null)
            } finally {
                isApplyingRemoteLanSync = false
            }
        }
        val hostIsPlaying = (player?.isPlaying ?: _playbackState.value.isPlaying) && includeLocalQueue
        val hostPosMs = if (includeLocalQueue) {
            (player?.currentPosition ?: _playbackState.value.currentPositionMs).coerceAtLeast(0L)
        } else {
            0L
        }
        updateCachedPlaybackMetrics(hostIsPlaying, hostPosMs)
        lanManager.startHosting(
            initialQueue = initialQueue,
            initialIndex = _playbackState.value.currentQueueIndex.coerceAtLeast(0),
            isPlaying = hostIsPlaying,
            positionMs = hostPosMs,
            permissionMode = permissionMode,
            visibility = visibility
        )
        val createdEntries = lanSessionState.value.sharedQueueEntries
        if (createdEntries.isNotEmpty()) {
            createdEntries.forEach { e ->
                if (e.entryId.isNotBlank()) {
                    lanEntryOwnerById[e.entryId] = e.addedByPeerName to e.addedByPeerIp
                }
            }
            _playbackState.update {
                it.copy(queueEntryIds = createdEntries.map { e -> e.entryId })
            }
        }
        if (player != null && _playbackState.value.repeatMode == RepeatMode.CONTINUE && _playbackState.value.queue.isNotEmpty()) {
            ensureContinuePlaybackQueueIfNeeded(
                player = player,
                isStateEnded = false,
                syncToLan = true
            )
        }
        val s = currentStrings()
        postNotification(
            title = s.notifLanRoomCreatedTitle(lanSessionState.value.roomCode),
            subtitle = s.notifLanRoomCreatedSubtitle(),
            category = NotificationCategory.LAN
        )
    }

    fun joinLanRoom(code: String, hostIpOverride: String? = null) {
        val trimmedInput = code.trim()
        val cleanCode = if (trimmedInput.contains("://")) trimmedInput else trimmedInput.uppercase(java.util.Locale.ROOT)
        if (cleanCode.length < 4) {
            lanManager.joinWithCode(cleanCode)
            return
        }
        if (castSessionState.value.isActive) {
            leaveCastSession()
        }
        val currentState = _playbackState.value
        val player = mediaController

        savedPreLanQueue = null
        savedPreLanQueueEntryIds = null
        savedPreLanQueueIndex = 0
        savedPreLanPositionMs = 0L
        savedPreLanHistory = emptyList()

        isApplyingRemoteLanSync = true
        try {
            player?.stop()
            player?.clearMediaItems()
            updateCachedPlaybackMetrics(false, 0L)
            _playbackState.update {
                it.copy(
                    queue = emptyList(),
                    queueEntryIds = emptyList(),
                    autoAppendedQueueEntryIds = emptySet(),
                    originalContextTracks = emptyList(),
                    removedQueueTrackIds = emptySet(),
                    playbackSource = PlaybackSource.None,
                    currentTrack = null,
                    currentQueueIndex = -1,
                    isPlaying = false,
                    currentPositionMs = 0L,
                    durationMs = 0L,
                    isBuffering = false
                )
            }
            updateLyricsForTrack(null)
        } finally {
            isApplyingRemoteLanSync = false
        }

        lanManager.joinWithCode(
            inputCode = cleanCode,
            playHistoryIds = currentState.playHistory.map { it.id },
            hostIpOverride = hostIpOverride
        )
        val s = currentStrings()
        postNotification(
            title = s.notifLanJoinedTitle(cleanCode),
            subtitle = s.notifLanJoinedSubtitle(),
            category = NotificationCategory.LAN
        )
    }

    fun leaveLanSession() {
        lanManager.leaveSession()
        clearPlaybackAndQueueOnLanExit()
        lanManager.enforceCacheQuotaAndSessionPolicy(
            playHistoryOldestFirst = emptyList(),
            isLanActive = false
        )
        val s = currentStrings()
        postNotification(
            title = s.notifLanLeftTitle(),
            subtitle = s.notifLanLeftSubtitle(),
            category = NotificationCategory.LAN
        )
    }

    fun addTrackToLanSharedQueue(
        track: AudioTrack,
        placement: LanAddPlacement = LanAddPlacement.ADD_END
    ) {
        if (lanSessionState.value.mode == LanSessionMode.JOINED &&
            (_playbackState.value.isPlaying ||
                _playbackState.value.queue.isEmpty() ||
                placement == LanAddPlacement.PLAY_NOW)
        ) {
            markGuestLanPlayIntent(7_000L)
        } else if (lanSessionState.value.mode == LanSessionMode.HOSTING &&
            (_playbackState.value.isPlaying ||
                _playbackState.value.queue.isEmpty() ||
                placement == LanAddPlacement.PLAY_NOW)
        ) {
            markHostLanPlayIntent(true, graceMs = 6_500L)
        }
        lanManager.addTrackToSharedSession(
            track = track,
            playHistoryIds = _playbackState.value.playHistory.map { it.id },
            placement = placement
        )
        postNotification(
            title = currentStrings().notifLanSharedTrackAdded(),
            subtitle = "${track.displayTitle} • ${track.displayArtist}",
            category = NotificationCategory.LAN,
            artworkUri = track.albumArtUri
        )
    }

    fun confirmLanPlayRequest(placement: LanAddPlacement) {
        val req = _uiState.value.pendingLanPlayRequest ?: return
        _uiState.update { it.copy(pendingLanPlayRequest = null) }
        if (req.tracksToQueue.isEmpty()) return
        if (lanSessionState.value.mode == LanSessionMode.JOINED &&
            (_playbackState.value.isPlaying ||
                _playbackState.value.queue.isEmpty() ||
                placement == LanAddPlacement.PLAY_NOW)
        ) {
            markGuestLanPlayIntent(7_000L)
        } else if (lanSessionState.value.mode == LanSessionMode.HOSTING &&
            (_playbackState.value.isPlaying ||
                _playbackState.value.queue.isEmpty() ||
                placement == LanAddPlacement.PLAY_NOW)
        ) {
            markHostLanPlayIntent(true, graceMs = 6_500L)
        }
        lanManager.addTracksToSharedSession(
            tracks = req.tracksToQueue,
            playHistoryIds = _playbackState.value.playHistory.map { it.id },
            placement = placement
        )
        val first = req.tracksToQueue.first()
        postNotification(
            title = currentStrings().notifLanSharedTrackAdded(),
            subtitle = currentStrings().lanInterceptPlayDialogSubtitle(first.displayTitle, req.tracksToQueue.size),
            category = NotificationCategory.LAN,
            artworkUri = first.albumArtUri
        )
    }

    fun dismissLanPlayRequest() {
        _uiState.update { it.copy(pendingLanPlayRequest = null) }
    }

    fun clearLanCache() {
        lanManager.clearAllLanCache()
        postNotification(
            title = currentStrings().notifLanCacheCleared(),
            category = NotificationCategory.INFO
        )
    }

    fun setLanAutoApproveTrackSend(enabled: Boolean) {
        repository.setLanAutoApproveTrackSend(enabled)
        _uiState.update { it.copy(lanAutoApproveTrackSend = enabled) }
    }

    fun requestPickLanDownloadFolder() {
        _uiState.update { it.copy(requestLanFolderPickerCounter = it.requestLanFolderPickerCounter + 1) }
    }

    fun onLanDownloadFolderSelected(uri: Uri?) {
        val pendingDownload = pendingLanDownloadAfterFolderPick
        pendingLanDownloadAfterFolderPick = null
        if (uri == null) {
            if (pendingDownload != null) {
                postNotification(
                    title = currentStrings().lanDownloadFolderRequiredTitle,
                    category = NotificationCategory.INFO
                )
            }
            return
        }
        val app = getApplication<Application>()
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            app.contentResolver.takePersistableUriPermission(uri, flags)
        }
        val uriString = uri.toString()
        repository.setLanDownloadFolderUri(uriString)
        _uiState.update { it.copy(lanDownloadFolderUri = uriString) }
        if (pendingDownload != null) {
            executeLanTrackDownloadFlow(
                track = pendingDownload.track,
                ownerIp = pendingDownload.ownerIp,
                ownerName = pendingDownload.ownerName,
                treeUriString = uriString,
                postAction = pendingDownload.postAction,
                albumTracksToDownload = pendingDownload.albumTracksToDownload,
                albumTitle = pendingDownload.albumTitle
            )
        }
    }

    private fun resolveLanTrackOwnerInfo(track: AudioTrack?): Pair<String, String> {
        if (track == null) return "" to ""
        val lanState = lanSessionState.value
        if (!lanState.isActive) return "" to ""
        val pb = _playbackState.value
        val currentEntryId = pb.queueEntryIds.getOrNull(pb.currentQueueIndex)
        val ownerPair = currentEntryId?.let { lanEntryOwnerById[it] }
        val matchingEntry = currentEntryId?.let { eid ->
            lanState.sharedQueueEntries.find { it.entryId == eid }
        } ?: lanState.sharedQueueEntries.find { it.track.id == track.id }

        val rawOwnerIp = ownerPair?.second?.ifBlank { null }
            ?: matchingEntry?.addedByPeerIp?.ifBlank { null }
            ?: if (lanState.mode == LanSessionMode.JOINED) lanManager.resolveHostIp().orEmpty() else ""

        val rawOwnerName = ownerPair?.first?.ifBlank { null }
            ?: matchingEntry?.addedByPeerName?.ifBlank { null }
            ?: lanState.members.firstOrNull { it.ipAddress == rawOwnerIp }?.name
            ?: if (lanState.mode == LanSessionMode.JOINED) {
                lanState.members.firstOrNull { it.isHost }?.name
            } else {
                null
            }
            ?: ""

        return rawOwnerName to rawOwnerIp
    }

    fun isTrackLanNonOwned(track: AudioTrack?): Boolean {
        val lanState = lanSessionState.value
        if (!lanState.isActive || track == null) return false
        val (_, ownerIp) = resolveLanTrackOwnerInfo(track)
        val isRemoteCacheOrStream = track.filePath.contains("lan_audio_cache") ||
            track.contentUri.startsWith("http://") ||
            track.contentUri.startsWith("https://")
        return when {
            ownerIp.isNotBlank() && ownerIp != lanState.localIp -> true
            ownerIp.isBlank() && (lanState.mode == LanSessionMode.JOINED || isRemoteCacheOrStream) -> true
            isRemoteCacheOrStream -> true
            else -> false
        }
    }

    fun isCurrentTrackLanNonOwned(): Boolean {
        return isTrackLanNonOwned(_playbackState.value.currentTrack)
    }

    fun findMatchedLocalTrackForLan(track: AudioTrack? = _playbackState.value.currentTrack): AudioTrack? {
        if (track == null || !lanSessionState.value.isActive || !isTrackLanNonOwned(track)) return null
        return findMatchingLocalTrackByMetadata(
            remoteTrack = track,
            localTracks = _uiState.value.tracks
        ) ?: findMatchingLocalTrackByMetadata(
            remoteTrack = track,
            localTracks = allRawTracks
        )
    }

    fun requestDownloadOrPromptLanTrack(track: AudioTrack) {
        if (!lanSessionState.value.isActive) return
        initiateLanDownloadWithAlbumCheck(
            track = track,
            postAction = LanPostDownloadAction(type = LanPostDownloadActionType.NONE),
            requireConfirmationForSingle = true
        )
    }

    fun requestDownloadLanTrackForFavorite(track: AudioTrack) {
        if (!lanSessionState.value.isActive) return
        val matched = findMatchedLocalTrackForLan(track)
        if (matched != null) {
            toggleFavorite(matched.id)
            return
        }
        initiateLanDownloadWithAlbumCheck(
            track = track,
            postAction = LanPostDownloadAction(type = LanPostDownloadActionType.ADD_TO_FAVORITES),
            requireConfirmationForSingle = false
        )
    }

    fun openAddToPlaylistForLanTrack(track: AudioTrack) {
        val matched = findMatchedLocalTrackForLan(track)
        if (matched != null) {
            setTrackForAddToPlaylist(matched)
            return
        }
        _uiState.update {
            it.copy(
                trackForAddToPlaylist = track,
                pendingLanAddToPlaylistTrack = track,
                showAddToPlaylistSheet = true
            )
        }
    }

    fun startLanDownloadToLibraryOnly() {
        val track = _uiState.value.pendingLanAddToPlaylistTrack
            ?: _uiState.value.trackForAddToPlaylist
            ?: return
        _uiState.update {
            it.copy(
                pendingLanAddToPlaylistTrack = null,
                trackForAddToPlaylist = null,
                showAddToPlaylistSheet = false
            )
        }
        if (!lanSessionState.value.isActive) return
        initiateLanDownloadWithAlbumCheck(
            track = track,
            postAction = LanPostDownloadAction(type = LanPostDownloadActionType.NONE),
            requireConfirmationForSingle = false
        )
    }

    fun startLanDownloadAndAddToPlaylist(playlistId: Long, playlistTitle: String) {
        val track = _uiState.value.pendingLanAddToPlaylistTrack ?: return
        _uiState.update {
            it.copy(
                pendingLanAddToPlaylistTrack = null,
                trackForAddToPlaylist = null,
                showAddToPlaylistSheet = false
            )
        }
        if (!lanSessionState.value.isActive) return
        initiateLanDownloadWithAlbumCheck(
            track = track,
            postAction = LanPostDownloadAction(
                type = LanPostDownloadActionType.ADD_TO_PLAYLIST,
                targetPlaylistId = playlistId,
                targetPlaylistTitle = playlistTitle
            ),
            requireConfirmationForSingle = false
        )
    }

    private fun initiateLanDownloadWithAlbumCheck(
        track: AudioTrack,
        postAction: LanPostDownloadAction,
        requireConfirmationForSingle: Boolean
    ) {
        val (ownerName, ownerIp) = resolveLanTrackOwnerInfo(track)
        val resolvedName = ownerName.ifBlank { "LAN Peer" }
        val resolvedIp = ownerIp.ifBlank { lanManager.resolveHostIp().orEmpty() }
        viewModelScope.launch {
            val albumTracks = lanManager.queryOwnerAlbumTracks(track, resolvedIp)
            if (albumTracks.size >= 2) {
                val resolvedAlbumTitle = track.album.trim()
                    .takeIf {
                        it.isNotBlank() &&
                            !it.equals("<unknown>", ignoreCase = true) &&
                            !it.equals("LAN Jam", ignoreCase = true)
                    }
                    ?: albumTracks.firstOrNull()?.album?.trim()
                        ?.takeIf {
                            it.isNotBlank() &&
                                !it.equals("<unknown>", ignoreCase = true) &&
                                !it.equals("LAN Jam", ignoreCase = true)
                        }
                    ?: track.displayAlbum
                _uiState.update {
                    it.copy(
                        pendingLanAlbumDownloadChoice = PendingLanAlbumDownloadChoice(
                            track = track,
                            albumTitle = resolvedAlbumTitle,
                            albumTracks = albumTracks,
                            ownerName = resolvedName,
                            ownerIp = resolvedIp,
                            postAction = postAction
                        )
                    )
                }
            } else if (requireConfirmationForSingle) {
                _uiState.update {
                    it.copy(
                        pendingLanDownloadPrompt = PendingLanDownloadPrompt(
                            track = track,
                            ownerName = resolvedName,
                            ownerIp = resolvedIp,
                            postAction = postAction
                        )
                    )
                }
            } else {
                beginLanTrackDownload(
                    track = track,
                    ownerName = resolvedName,
                    ownerIp = resolvedIp,
                    postAction = postAction
                )
            }
        }
    }

    fun dismissLanAlbumDownloadChoice() {
        _uiState.update { it.copy(pendingLanAlbumDownloadChoice = null) }
    }

    fun confirmLanAlbumDownloadChoice(downloadEntireAlbum: Boolean) {
        val choice = _uiState.value.pendingLanAlbumDownloadChoice ?: return
        _uiState.update { it.copy(pendingLanAlbumDownloadChoice = null) }
        if (downloadEntireAlbum && choice.albumTracks.size >= 2) {
            beginLanTrackDownload(
                track = choice.track,
                ownerName = choice.ownerName,
                ownerIp = choice.ownerIp,
                postAction = choice.postAction,
                albumTracksToDownload = choice.albumTracks,
                albumTitle = choice.albumTitle
            )
        } else {
            beginLanTrackDownload(
                track = choice.track,
                ownerName = choice.ownerName,
                ownerIp = choice.ownerIp,
                postAction = choice.postAction
            )
        }
    }

    fun dismissLanDownloadPrompt() {
        _uiState.update { it.copy(pendingLanDownloadPrompt = null) }
    }

    fun confirmLanDownloadPrompt() {
        val prompt = _uiState.value.pendingLanDownloadPrompt ?: return
        _uiState.update { it.copy(pendingLanDownloadPrompt = null) }
        beginLanTrackDownload(
            track = prompt.track,
            ownerName = prompt.ownerName,
            ownerIp = prompt.ownerIp,
            postAction = prompt.postAction,
            albumTracksToDownload = prompt.albumTracksToDownload,
            albumTitle = prompt.albumTitle
        )
    }

    private fun beginLanTrackDownload(
        track: AudioTrack,
        ownerName: String,
        ownerIp: String,
        postAction: LanPostDownloadAction,
        albumTracksToDownload: List<AudioTrack> = emptyList(),
        albumTitle: String = ""
    ) {
        val savedUri = _uiState.value.lanDownloadFolderUri ?: repository.getLanDownloadFolderUri()
        if (!savedUri.isNullOrBlank() && lanManager.hasValidPersistedSafTreePermission(savedUri)) {
            executeLanTrackDownloadFlow(
                track = track,
                ownerIp = ownerIp,
                ownerName = ownerName,
                treeUriString = savedUri,
                postAction = postAction,
                albumTracksToDownload = albumTracksToDownload,
                albumTitle = albumTitle
            )
        } else {
            pendingLanDownloadAfterFolderPick = PendingLanDownloadPrompt(
                track = track,
                ownerName = ownerName,
                ownerIp = ownerIp,
                postAction = postAction,
                albumTracksToDownload = albumTracksToDownload,
                albumTitle = albumTitle
            )
            _uiState.update {
                it.copy(requestLanFolderPickerCounter = it.requestLanFolderPickerCounter + 1)
            }
        }
    }

    fun respondToIncomingLanDownloadRequest(requestId: String, approved: Boolean) {
        lanManager.respondToDownloadRequest(requestId, approved)
    }

    private fun executeLanTrackDownloadFlow(
        track: AudioTrack,
        ownerIp: String,
        ownerName: String,
        treeUriString: String,
        postAction: LanPostDownloadAction = LanPostDownloadAction(),
        albumTracksToDownload: List<AudioTrack> = emptyList(),
        albumTitle: String = ""
    ) {
        viewModelScope.launch {
            val s = currentStrings()
            val tracksToSave = if (albumTracksToDownload.size >= 2) {
                albumTracksToDownload
            } else {
                listOf(track)
            }
            val isAlbumDownload = tracksToSave.size >= 2
            val effectiveAlbumTitle = albumTitle.ifBlank { track.displayAlbum }

            postNotification(
                title = if (isAlbumDownload) {
                    s.lanAlbumDownloadRequestSentTitle
                } else {
                    s.lanDownloadRequestSentTitle
                },
                subtitle = s.lanDownloadRequestSentSubtitle(ownerName),
                category = NotificationCategory.LAN,
                artworkUri = track.albumArtUri
            )
            val approval = lanManager.requestTrackDownloadFromOwner(
                track = track,
                ownerIp = ownerIp,
                requesterName = lanSessionState.value.deviceName,
                isAlbumRequest = isAlbumDownload,
                albumTitle = effectiveAlbumTitle,
                albumTrackIds = tracksToSave.map { it.id }
            )
            val stringsNow = currentStrings()
            when (approval.status) {
                LanDownloadApprovalStatus.DENIED -> {
                    postNotification(
                        title = if (isAlbumDownload) {
                            stringsNow.lanAlbumDownloadDeniedTitle
                        } else {
                            stringsNow.lanDownloadDeniedTitle
                        },
                        subtitle = if (isAlbumDownload) effectiveAlbumTitle else track.displayTitle,
                        category = NotificationCategory.LAN
                    )
                }
                LanDownloadApprovalStatus.TIMEOUT,
                LanDownloadApprovalStatus.FAILED -> {
                    postNotification(
                        title = if (isAlbumDownload) {
                            stringsNow.lanAlbumDownloadFailedTitle
                        } else {
                            stringsNow.lanDownloadFailedTitle
                        },
                        subtitle = if (isAlbumDownload) effectiveAlbumTitle else track.displayTitle,
                        category = NotificationCategory.LAN
                    )
                }
                LanDownloadApprovalStatus.APPROVED -> {
                    postNotification(
                        title = if (isAlbumDownload) {
                            stringsNow.lanAlbumDownloadInProgressTitle(tracksToSave.size)
                        } else {
                            stringsNow.lanDownloadInProgressTitle
                        },
                        subtitle = if (isAlbumDownload) effectiveAlbumTitle else track.displayTitle,
                        category = NotificationCategory.LAN,
                        artworkUri = track.albumArtUri
                    )

                    val scannedPrimaryTracks = ArrayList<AudioTrack>(tracksToSave.size)
                    val allScannedFolderTracks = LinkedHashMap<Long, AudioTrack>()
                    val allScannedFolderPaths = HashSet<String>()
                    var lastSavedDisplayName = ""
                    val unifiedAlbumArtistFolder = if (isAlbumDownload) {
                        resolvePrimaryAlbumFolderArtist(tracksToSave, track.displayArtist)
                    } else {
                        null
                    }

                    for (itemTrack in tracksToSave) {
                        val saved = lanManager.downloadApprovedTrackAudioOnlyToSafTree(
                            ownerIp = approval.ownerIp,
                            track = itemTrack,
                            extHint = approval.fileExt,
                            treeUriString = treeUriString,
                            preferredArtistFolder = unifiedAlbumArtistFolder,
                            preferredAlbumTitle = if (isAlbumDownload) effectiveAlbumTitle else null
                        ) ?: continue
                        lastSavedDisplayName = saved.displayName

                        val scanResult = repository.scanLanDownloadedTrack(
                            localFilePath = saved.localFilePath,
                            safDocumentUri = saved.documentUri,
                            treeUriString = treeUriString,
                            displayName = saved.displayName,
                            mimeType = saved.mimeType,
                            fallbackTrack = itemTrack,
                            minDurationSec = _uiState.value.minTrackDurationSec,
                            preferredAlbumTitle = if (isAlbumDownload) effectiveAlbumTitle else itemTrack.displayAlbum
                        )
                        scanResult.folderPath?.takeIf { it.isNotBlank() }?.let { allScannedFolderPaths.add(it) }
                        scanResult.folderTracks.forEach { ft ->
                            allScannedFolderTracks[ft.id] = ft
                        }
                        scanResult.primaryTrack?.let { pt ->
                            scannedPrimaryTracks.add(pt)
                            allScannedFolderTracks[pt.id] = pt
                        }
                    }

                    if (scannedPrimaryTracks.isEmpty() && lastSavedDisplayName.isBlank()) {
                        postNotification(
                            title = if (isAlbumDownload) {
                                currentStrings().lanAlbumDownloadFailedTitle
                            } else {
                                currentStrings().lanDownloadFailedTitle
                            },
                            subtitle = if (isAlbumDownload) effectiveAlbumTitle else track.displayTitle,
                            category = NotificationCategory.LAN
                        )
                        return@launch
                    }

                    if (scannedPrimaryTracks.isEmpty()) {
                        if (isAlbumDownload) {
                            postNotification(
                                title = currentStrings().lanAlbumDownloadSavedTitle(
                                    effectiveAlbumTitle,
                                    tracksToSave.size
                                ),
                                subtitle = lastSavedDisplayName,
                                category = NotificationCategory.LAN,
                                artworkUri = track.albumArtUri
                            )
                        } else {
                            postNotification(
                                title = currentStrings().lanDownloadSavedTitle,
                                subtitle = lastSavedDisplayName,
                                category = NotificationCategory.LAN,
                                artworkUri = track.albumArtUri
                            )
                        }
                        return@launch
                    }

                    val scannedFolderList = allScannedFolderTracks.values.toList()
                    val scannedById = scannedFolderList.associateBy { it.id }
                    val scannedByPath = scannedFolderList
                        .filter { it.filePath.isNotBlank() }
                        .associateBy { it.filePath.lowercase(java.util.Locale.ROOT) }
                    val replaced = allRawTracks.map { existing ->
                        scannedById[existing.id]
                            ?: existing.filePath.takeIf { it.isNotBlank() }?.let { scannedByPath[it.lowercase(java.util.Locale.ROOT)] }
                            ?: existing
                    }
                    val existingIds = replaced.mapTo(HashSet()) { it.id }
                    val existingPaths = replaced.mapNotNullTo(HashSet()) {
                        it.filePath.takeIf { p -> p.isNotBlank() }?.lowercase(java.util.Locale.ROOT)
                    }
                    val additions = scannedFolderList.filter { candidate ->
                        candidate.id !in existingIds &&
                            (candidate.filePath.isBlank() || candidate.filePath.lowercase(java.util.Locale.ROOT) !in existingPaths)
                    }
                    val mergedRawTracks = replaced + additions
                    allRawTracks = mergedRawTracks

                    val allFolders = repository.groupFolders(mergedRawTracks)
                    val allFolderPaths = allFolders.mapTo(HashSet()) { it.path }
                    val targetFolderPaths = buildSet {
                        addAll(allScannedFolderPaths)
                        scannedFolderList.forEach { add(repository.getTrackFolderPath(it)) }
                    }.filterTo(HashSet()) { it in allFolderPaths }
                    val updatedIncluded = (repository.getIncludedFolderPaths(allFolderPaths) + targetFolderPaths)
                        .intersect(allFolderPaths)
                    repository.setIncludedFolderPaths(updatedIncluded)

                    applyFolderFilterAndRebuildSuspend(
                        rawTracks = mergedRawTracks,
                        allFolders = allFolders,
                        includedPaths = updatedIncluded,
                        notification = null,
                        isLoading = false
                    )

                    val resolvedPrimaries = scannedPrimaryTracks.map { sp ->
                        mergedRawTracks.find { it.id == sp.id } ?: sp
                    }
                    val resolvedPrimary = resolvedPrimaries.firstOrNull { it.title.equals(track.title, ignoreCase = true) }
                        ?: resolvedPrimaries.first()
                    val notificationArtwork = resolvedPrimary.albumArtUri?.takeIf { it.isNotBlank() } ?: track.albumArtUri
                    when (postAction.type) {
                        LanPostDownloadActionType.ADD_TO_FAVORITES -> {
                            resolvedPrimaries.forEach { ensureTrackFavoritedAndSync(it.id) }
                            postNotification(
                                title = if (isAlbumDownload) {
                                    currentStrings().lanAlbumDownloadSavedAddedToFavoritesTitle
                                } else {
                                    currentStrings().lanDownloadSavedAddedToFavoritesTitle
                                },
                                subtitle = if (isAlbumDownload) {
                                    "$effectiveAlbumTitle (${resolvedPrimaries.size})"
                                } else {
                                    resolvedPrimary.displayTitle
                                },
                                category = NotificationCategory.LAN,
                                artworkUri = notificationArtwork
                            )
                        }
                        LanPostDownloadActionType.ADD_TO_PLAYLIST -> {
                            addTracksToPlaylistInternal(
                                playlistId = postAction.targetPlaylistId,
                                trackIds = resolvedPrimaries.map { it.id }.distinct(),
                                skippedDuplicatesCount = 0,
                                suppressNotification = true
                            )
                            val plTitle = postAction.targetPlaylistTitle.ifBlank {
                                _uiState.value.playlists.find { it.id == postAction.targetPlaylistId }
                                    ?.localizedTitle(currentStrings())
                                    .orEmpty()
                            }
                            postNotification(
                                title = if (isAlbumDownload) {
                                    currentStrings().lanAlbumDownloadSavedAddedToPlaylistTitle(plTitle)
                                } else {
                                    currentStrings().lanDownloadSavedAddedToPlaylistTitle(plTitle)
                                },
                                subtitle = if (isAlbumDownload) {
                                    "$effectiveAlbumTitle (${resolvedPrimaries.size})"
                                } else {
                                    resolvedPrimary.displayTitle
                                },
                                category = NotificationCategory.LAN,
                                artworkUri = notificationArtwork
                            )
                        }
                        LanPostDownloadActionType.NONE -> {
                            if (isAlbumDownload) {
                                postNotification(
                                    title = currentStrings().lanAlbumDownloadSavedTitle(
                                        effectiveAlbumTitle,
                                        resolvedPrimaries.size
                                    ),
                                    subtitle = resolvedPrimary.displayArtist,
                                    category = NotificationCategory.LAN,
                                    artworkUri = notificationArtwork
                                )
                            } else {
                                postNotification(
                                    title = currentStrings().lanDownloadSavedTitle,
                                    subtitle = lastSavedDisplayName.ifBlank { resolvedPrimary.displayTitle },
                                    category = NotificationCategory.LAN,
                                    artworkUri = notificationArtwork
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun toggleFolderIncluded(folderPath: String) {
        val current = _uiState.value.includedFolderPaths
        val updated = if (current.contains(folderPath)) current - folderPath else current + folderPath
        repository.setIncludedFolderPaths(updated)
        applyFolderFilterAndRebuild(allRawTracks, _uiState.value.allFolders, updated)
    }

    fun selectAllFolders() {
        val allPaths = _uiState.value.allFolders.map { it.path }.toSet()
        repository.setIncludedFolderPaths(allPaths)
        applyFolderFilterAndRebuild(allRawTracks, _uiState.value.allFolders, allPaths, notification = currentStrings().notifAllFoldersSelected())
    }

    fun deselectAllFolders() {
        repository.setIncludedFolderPaths(emptySet())
        applyFolderFilterAndRebuild(allRawTracks, _uiState.value.allFolders, emptySet(), notification = currentStrings().notifFolderFilterReset())
    }

    fun setDetailOpenMode(mode: DetailOpenMode) {
        repository.setDetailOpenModeName(mode.name)
        _uiState.update {
            it.copy(
                detailOpenMode = mode,
                selectedAlbum = if (mode == DetailOpenMode.EXPANDABLE_OVERLAY) null else it.selectedAlbum,
                selectedPlaylist = if (mode == DetailOpenMode.EXPANDABLE_OVERLAY) null else it.selectedPlaylist,
                expandedInlineAlbumId = null,
                expandedInlinePlaylistId = null
            )
        }
    }

    fun setMinTrackDurationSec(sec: Int) {
        val clamped = sec.coerceIn(5, 60)
        repository.setMinTrackDurationSec(clamped)
        _uiState.update { it.copy(minTrackDurationSec = clamped) }
        durationReloadJob?.cancel()
        durationReloadJob = viewModelScope.launch {
            delay(250)
            val rawTracks = repository.getTracks(clamped)
            allRawTracks = rawTracks
            val allFolders = repository.groupFolders(rawTracks)
            val allPaths = allFolders.map { it.path }.toSet()
            val included = repository.getIncludedFolderPaths(allPaths)
            applyFolderFilterAndRebuild(rawTracks, allFolders, included)
            mediaController?.let { syncPlayerState(it) }
        }
    }

    private fun normalizeQueueAndHistory(player: Player) {
        if (lanSessionState.value.isActive) return
        var currentIdx = player.currentMediaItemIndex
        val state = _playbackState.value
        if (currentIdx < 0 || state.queue.isEmpty() || player.mediaItemCount == 0) return

        val updatedQueue = state.queue.toMutableList()
        val updatedEntryIds = state.queueEntryIds.toMutableList().apply {
            while (size < updatedQueue.size) add(UUID.randomUUID().toString())
            if (size > updatedQueue.size) {
                subList(updatedQueue.size, size).clear()
            }
        }
        if (currentIdx > updatedQueue.lastIndex) {
            currentIdx = updatedQueue.lastIndex
        }

        val activeTrackId = updatedQueue.getOrNull(currentIdx)?.id
        val seenIds = mutableSetOf<Long>()
        if (activeTrackId != null) {
            seenIds.add(activeTrackId)
        }

        val prevMutating = isMutatingQueueInternally
        isMutatingQueueInternally = true
        try {
            for (i in (currentIdx - 1) downTo 0) {
                val trackId = updatedQueue[i].id
                if (!seenIds.add(trackId)) {
                    if (i < player.mediaItemCount) {
                        player.removeMediaItem(i)
                    }
                    updatedQueue.removeAt(i)
                    if (i < updatedEntryIds.size) {
                        updatedEntryIds.removeAt(i)
                    }
                    currentIdx--
                }
            }

            while (currentIdx > MAX_HISTORY_SIZE && updatedQueue.isNotEmpty()) {
                if (player.mediaItemCount > 0) {
                    player.removeMediaItem(0)
                }
                updatedQueue.removeAt(0)
                if (updatedEntryIds.isNotEmpty()) {
                    updatedEntryIds.removeAt(0)
                }
                currentIdx--
            }
        } finally {
            isMutatingQueueInternally = prevMutating
        }

        val resolvedIdx = player.currentMediaItemIndex
            .takeIf { it in updatedQueue.indices }
            ?: currentIdx.coerceIn(0, (updatedQueue.size - 1).coerceAtLeast(0))
        val newHistory = updatedQueue.take(resolvedIdx)
        val newCurrentTrack = updatedQueue.getOrNull(resolvedIdx) ?: state.currentTrack

        _playbackState.update {
            it.copy(
                queue = updatedQueue.toList(),
                queueEntryIds = updatedEntryIds.toList(),
                autoAppendedQueueEntryIds = it.autoAppendedQueueEntryIds.intersect(updatedEntryIds.toSet()),
                currentQueueIndex = resolvedIdx,
                currentTrack = newCurrentTrack,
                playHistory = newHistory
            )
        }
    }

    private fun restartRepeatAllCycle(
        player: Player,
        lastPlayedTrack: AudioTrack? = _playbackState.value.currentTrack
    ) {
        val state = _playbackState.value
        val baseCycle = state.originalContextTracks
            .filter { it.id !in state.removedQueueTrackIds }
            .ifEmpty {
                state.queue.drop(state.currentQueueIndex.coerceAtLeast(0))
                    .ifEmpty { state.queue }
            }
        if (baseCycle.isEmpty()) return

        val cycleTracks = if (state.isShuffle && baseCycle.size > 1) {
            val shuffled = baseCycle.shuffled()
            if (lastPlayedTrack != null && shuffled.first().id == lastPlayedTrack.id) {
                shuffled.drop(1) + shuffled.first()
            } else {
                shuffled
            }
        } else {
            baseCycle
        }
        val firstOfCycle = cycleTracks.first()
        val newHistory = buildNormalizedHistory(
            history = state.playHistory,
            appendTrack = lastPlayedTrack,
            excludeTrackId = firstOfCycle.id
        )
        val newQueue = newHistory + cycleTracks
        val targetIndex = newHistory.size

        val existingHistoryIds = state.queueEntryIds.take(state.currentQueueIndex.coerceAtLeast(0))
        val historyIdsByTrackId = state.playHistory.mapIndexedNotNull { idx, t ->
            existingHistoryIds.getOrNull(idx)?.let { t.id to it }
        }.toMap()
        val newEntryIds = newHistory.map { historyIdsByTrackId[it.id] ?: UUID.randomUUID().toString() } +
            cycleTracks.map { UUID.randomUUID().toString() }

        val prevMutating = isMutatingQueueInternally
        isMutatingQueueInternally = true
        try {
            player.shuffleModeEnabled = false
            player.setMediaItems(newQueue.map(::buildMediaItem), targetIndex, 0L)
            player.prepare()
            player.play()
        } finally {
            isMutatingQueueInternally = prevMutating
        }

        updateCachedPlaybackMetrics(true, 0L)
        startNewPlaySession(
            track = firstOfCycle,
            durationMs = firstOfCycle.durationMs,
            isPlayingNow = true
        )
        _playbackState.update {
            it.copy(
                queue = newQueue,
                queueEntryIds = newEntryIds,
                autoAppendedQueueEntryIds = emptySet(),
                currentQueueIndex = targetIndex,
                currentTrack = firstOfCycle,
                playHistory = newHistory,
                currentPositionMs = 0L,
                durationMs = firstOfCycle.durationMs,
                isPlaying = true
            )
        }
        lanManager.enforceCacheQuotaAndSessionPolicy(
            playHistoryOldestFirst = newHistory,
            isLanActive = lanSessionState.value.isActive
        )
        updateLyricsForTrack(firstOfCycle)
        repository.saveLastTrackSnapshot(
            track = firstOfCycle,
            positionMs = 0L,
            isPlaying = true,
            queueTrackIds = newQueue.map { it.id }
        )
    }

    fun playTrack(
        track: AudioTrack,
        contextList: List<AudioTrack>,
        forceShuffle: Boolean? = null,
        source: com.dentarune.player.data.model.PlaybackSource = com.dentarune.player.data.model.PlaybackSource.None
    ) {

        if (lanSessionState.value.isActive) {
            val tracksForRoom = when {
                forceShuffle == true && contextList.size > 1 -> {
                    listOf(track) + contextList.filter { it.id != track.id }.shuffled()
                }
                source !is com.dentarune.player.data.model.PlaybackSource.None && contextList.size > 1 -> {
                    val startIdx = contextList.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                    contextList.drop(startIdx)
                }
                else -> listOf(track)
            }
            _uiState.update {
                it.copy(
                    pendingLanPlayRequest = PendingLanPlayRequest(
                        title = track.displayTitle,
                        tracksToQueue = tracksForRoom
                    )
                )
            }
            return
        }

        val player = mediaController ?: return
        val state = _playbackState.value
        val safeContext = if (contextList.isNotEmpty()) contextList else listOf(track)
        val effectiveShuffle = forceShuffle ?: state.isShuffle
        val startIndex = safeContext.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

        val previousCurrent = state.currentTrack

        flushActivePlaySession(resetSession = true)
        startNewPlaySession(
            track = track,
            durationMs = track.durationMs,
            isPlayingNow = true
        )

        val updatedHistory = buildNormalizedHistory(
            history = state.playHistory,
            appendTrack = previousCurrent,
            excludeTrackId = track.id
        )

        val upcomingTracks = if (effectiveShuffle) {
            safeContext.filter { it.id != track.id }.shuffled()
        } else {
            safeContext.drop(startIndex + 1)
        }

        val fullQueue = updatedHistory + listOf(track) + upcomingTracks
        val targetIndex = updatedHistory.size

        val existingHistoryIds = state.queueEntryIds.take(state.currentQueueIndex.coerceAtLeast(0))
        val historyIdsByTrackId = state.playHistory.mapIndexedNotNull { idx, t ->
            existingHistoryIds.getOrNull(idx)?.let { t.id to it }
        }.toMap()
        val fullEntryIds = updatedHistory.map { historyIdsByTrackId[it.id] ?: UUID.randomUUID().toString() } +
            listOf(UUID.randomUUID().toString()) +
            upcomingTracks.map { UUID.randomUUID().toString() }

        val prevMutating = isMutatingQueueInternally
        isMutatingQueueInternally = true
        try {
            player.shuffleModeEnabled = false
            player.setMediaItems(fullQueue.map(::buildMediaItem), targetIndex, 0L)
            player.prepare()
            player.play()
        } finally {
            isMutatingQueueInternally = prevMutating
        }
        updateCachedPlaybackMetrics(true, 0L)

        _playbackState.update {
            it.copy(
                originalContextTracks = safeContext,
                queue = fullQueue,
                queueEntryIds = fullEntryIds,
                autoAppendedQueueEntryIds = emptySet(),
                currentQueueIndex = targetIndex,
                currentTrack = track,
                currentPositionMs = 0L,
                durationMs = track.durationMs,
                isShuffle = effectiveShuffle,
                isPlaying = true,
                playHistory = updatedHistory,
                playbackSource = source,
                removedQueueTrackIds = emptySet()
            )
        }
        if (_playbackState.value.repeatMode == RepeatMode.CONTINUE && upcomingTracks.isEmpty()) {
            ensureContinuePlaybackQueueIfNeeded(player, isStateEnded = false)
        }
        repository.saveLastTrackSnapshot(
            track = track,
            positionMs = 0L,
            isPlaying = true,
            queueTrackIds = _playbackState.value.queue.map { it.id }
        )
        updateLyricsForTrack(track)
        if (castSessionState.value.isActive) {
            player.volume = 0f
            effectiveLocalPlayerVolume = 0f
            pushCurrentStateToCastReceiver(incrementQueueVersion = false)
        }
    }

    fun playFromHistory(track: AudioTrack) {
        if (lanSessionState.value.isActive) {
            _uiState.update {
                it.copy(
                    pendingLanPlayRequest = PendingLanPlayRequest(
                        title = track.displayTitle,
                        tracksToQueue = listOf(track)
                    )
                )
            }
            return
        }
        val player = mediaController ?: return
        val state = _playbackState.value
        val currentIdx = state.currentQueueIndex
        val histIdx = if (currentIdx in 1..state.queue.size) {
            state.queue.take(currentIdx).indexOfLast { it.id == track.id }
        } else {
            -1
        }
        if (histIdx in 0 until currentIdx) {
            flushActivePlaySession(resetSession = true)
            val updatedQueue = state.queue.toMutableList()
            val updatedEntryIds = state.queueEntryIds.toMutableList().apply {
                while (size < updatedQueue.size) add(UUID.randomUUID().toString())
            }
            val movedTrack = updatedQueue.removeAt(histIdx)
            updatedQueue.add(currentIdx, movedTrack)
            val movedEntryId = updatedEntryIds.removeAt(histIdx)
            updatedEntryIds.add(currentIdx, movedEntryId)

            val prevMutating = isMutatingQueueInternally
            isMutatingQueueInternally = true
            try {
                if (histIdx < player.mediaItemCount && currentIdx < player.mediaItemCount) {
                    player.moveMediaItem(histIdx, currentIdx)
                    player.seekTo(currentIdx, 0L)
                    player.play()
                }
            } finally {
                isMutatingQueueInternally = prevMutating
            }

            updateCachedPlaybackMetrics(true, 0L)
            startNewPlaySession(
                track = movedTrack,
                durationMs = movedTrack.durationMs,
                isPlayingNow = true
            )

            _playbackState.update {
                it.copy(
                    queue = updatedQueue,
                    queueEntryIds = updatedEntryIds,
                    currentQueueIndex = currentIdx,
                    currentTrack = movedTrack,
                    playHistory = updatedQueue.take(currentIdx),
                    currentPositionMs = 0L,
                    durationMs = movedTrack.durationMs,
                    isPlaying = true
                )
            }
            normalizeQueueAndHistory(player)
            updateLyricsForTrack(movedTrack)
            repository.saveLastTrackSnapshot(
                track = movedTrack,
                positionMs = 0L,
                isPlaying = true,
                queueTrackIds = _playbackState.value.queue.map { it.id }
            )
        }
    }

    private fun updateLyricsForTrack(track: AudioTrack?) {
        lyricsFetchJob?.cancel()
        lyricsAlternativesSearchJob?.cancel()
        if (track == null) {
            _uiState.update {
                it.copy(
                    currentLyrics = emptyList(),
                    currentLyricsSynced = false,
                    currentLyricsHasWordTiming = false,
                    isLyricsLoading = false,
                    currentLyricsSource = "",
                    currentLyricsPinned = false,
                    currentLyricsUserHidden = false,
                    currentLyricsIsManualSync = false,
                    showLyricsSyncEditor = false,
                    showLyricsAlternativesSheet = false,
                    isSearchingLyricsAlternatives = false
                )
            }
            return
        }
        lyricsFetchJob = viewModelScope.launch {
            val isHidden = repository.isTrackLyricsUserHidden(track.id)
            val isPinned = repository.isTrackLyricsUserPinned(track.id)
            val manualLabel = currentStrings().manualSyncSourceName
            if (isHidden) {
                _uiState.update {
                    it.copy(
                        currentLyrics = emptyList(),
                        currentLyricsSynced = false,
                        currentLyricsHasWordTiming = false,
                        isLyricsLoading = false,
                        currentLyricsSource = "",
                        currentLyricsPinned = false,
                        currentLyricsUserHidden = true,
                        currentLyricsIsManualSync = false
                    )
                }
                return@launch
            }
            _uiState.update {
                it.copy(
                    currentLyrics = emptyList(),
                    isLyricsLoading = true,
                    currentLyricsSource = "",
                    currentLyricsPinned = isPinned,
                    currentLyricsUserHidden = false,
                    currentLyricsIsManualSync = repository.isTrackLyricsManuallySynced(track.id, manualLabel)
                )
            }
            val res = repository.getLyricsResultForTrack(track)
            val isManual = repository.isTrackLyricsManuallySynced(track.id, manualLabel) ||
                (res.isPinned && res.sourceName == manualLabel)
            _uiState.update {
                it.copy(
                    currentLyrics = res.lines,
                    currentLyricsSynced = res.isSynced,
                    currentLyricsHasWordTiming = res.hasWordTiming,
                    isLyricsLoading = false,
                    currentLyricsSource = res.sourceName,
                    currentLyricsPinned = res.isPinned || repository.isTrackLyricsUserPinned(track.id),
                    currentLyricsUserHidden = repository.isTrackLyricsUserHidden(track.id),
                    currentLyricsIsManualSync = isManual,
                    offlineLyricsCachedCount = repository.getOfflineLyricsCount(),
                    userPinnedLyricsCount = repository.getUserPinnedLyricsCount()
                )
            }
        }
    }

    fun togglePlayPause() {
        val lan = lanSessionState.value
        if (lan.isActive) {
            if (!lan.isCurrentUserAdmin) return
            val cmd = if (_playbackState.value.isPlaying) "PAUSE" else "PLAY"
            if (cmd == "PLAY") {
                if (lan.mode == LanSessionMode.HOSTING) {
                    markHostLanPlayIntent(true, graceMs = 5_500L)
                } else {
                    markGuestLanPlayIntent(6_500L)
                }
            } else {
                if (lan.mode == LanSessionMode.HOSTING) {
                    markHostLanPlayIntent(false)
                } else {
                    guestLanPlayGraceUntilElapsedMs = 0L
                    consecutiveGuestPauseSnapshots = 2
                }
            }
            lanManager.sendCommandOrApplyOnHost(cmd)
            return
        }
        val player = mediaController ?: return
        if (player.isPlaying) {
            markHostLanPlayIntent(false)
            player.pause()
            updateCachedPlaybackMetrics(false, player.currentPosition.coerceAtLeast(0L))
        } else {
            markHostLanPlayIntent(true, graceMs = 5_500L)
            if (player.mediaItemCount == 0) {
                val restoredQueue = _playbackState.value.queue
                if (restoredQueue.isNotEmpty()) {
                    val idx = _playbackState.value.currentQueueIndex.coerceIn(0, restoredQueue.lastIndex)
                    val pos = _playbackState.value.currentPositionMs.coerceAtLeast(0L)
                    val prevMutating = isMutatingQueueInternally
                    isMutatingQueueInternally = true
                    try {
                        player.shuffleModeEnabled = false
                        player.setMediaItems(restoredQueue.map(::buildMediaItem), idx, pos)
                        player.prepare()
                        player.play()
                    } finally {
                        isMutatingQueueInternally = prevMutating
                    }
                    updateCachedPlaybackMetrics(true, pos)
                } else if (_uiState.value.tracks.isNotEmpty()) {
                    playTrack(_uiState.value.tracks.first(), _uiState.value.tracks)
                }
            } else {
                player.play()
                updateCachedPlaybackMetrics(true, player.currentPosition.coerceAtLeast(0L))
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val lan = lanSessionState.value
        if (lan.isActive) {
            if (!lan.isCurrentUserAdmin) return
            lanManager.sendCommandOrApplyOnHost(
                command = "SEEK",
                payload = JSONObject().apply { put("positionMs", positionMs.coerceAtLeast(0L)) }
            )
            return
        }
        val player = mediaController ?: return
        val safePos = positionMs.coerceAtLeast(0L)
        sampleActivePlayTime()
        lastPlayStartElapsedMs = if (player.isPlaying) SystemClock.elapsedRealtime() else null
        player.seekTo(safePos)
        updateCachedPlaybackMetrics(player.isPlaying, safePos)
        _playbackState.update { it.copy(currentPositionMs = safePos) }
        repository.updateLastTrackSnapshotPlayingState(player.isPlaying, safePos)
        if (castSessionState.value.isActive) {
            player.volume = 0f
            effectiveLocalPlayerVolume = 0f
            pushCurrentStateToCastReceiver(incrementQueueVersion = false)
        }
    }

    fun skipNext() {
        val lan = lanSessionState.value
        if (lan.isActive) {
            if (!lan.isCurrentUserAdmin) return
            if (lan.mode == LanSessionMode.HOSTING) {
                markHostLanPlayIntent(true, graceMs = 6_000L)
            } else {
                markGuestLanPlayIntent(6_500L)
            }
            lanManager.sendCommandOrApplyOnHost("NEXT")
            return
        }
        val player = mediaController ?: return
        val state = _playbackState.value
        val hasUpcomingInQueue = player.currentMediaItemIndex >= 0 &&
            player.currentMediaItemIndex < player.mediaItemCount - 1
        if (hasUpcomingInQueue) {
            player.seekToNextMediaItem()
        } else if (state.repeatMode == RepeatMode.ALL && state.queue.isNotEmpty()) {
            flushActivePlaySession(resetSession = true)
            restartRepeatAllCycle(player, lastPlayedTrack = state.currentTrack)
        } else if (state.repeatMode == RepeatMode.CONTINUE) {
            val added = ensureContinuePlaybackQueueIfNeeded(player, isStateEnded = true)
            if (added && player.currentMediaItemIndex < player.mediaItemCount - 1) {
                player.seekToNextMediaItem()
                player.play()
            } else if (state.continueExhaustedAction == ContinueExhaustedAction.STOP_PLAYBACK) {
                player.pause()
            } else if (state.queue.isNotEmpty()) {
                flushActivePlaySession(resetSession = true)
                restartRepeatAllCycle(player, lastPlayedTrack = state.currentTrack)
            }
        } else if (state.queue.isNotEmpty()) {
            flushActivePlaySession(resetSession = true)
            restartRepeatAllCycle(player, lastPlayedTrack = state.currentTrack)
        }
    }

    fun skipPrevious() {
        val lan = lanSessionState.value
        if (lan.isActive) {
            if (!lan.isCurrentUserAdmin) return
            if (lan.mode == LanSessionMode.HOSTING) {
                markHostLanPlayIntent(true, graceMs = 6_000L)
            } else {
                markGuestLanPlayIntent(6_500L)
            }
            lanManager.sendCommandOrApplyOnHost("PREV")
            return
        }
        val player = mediaController ?: return
        if (player.currentPosition > 3000L || !player.hasPreviousMediaItem()) {
            player.seekTo(0L)
            updateCachedPlaybackMetrics(player.isPlaying, 0L)
            _playbackState.update { it.copy(currentPositionMs = 0L) }
            repository.updateLastTrackSnapshotPlayingState(player.isPlaying, 0L)
        } else {
            player.seekToPreviousMediaItem()
        }
    }

    fun toggleShuffle() {
        if (lanSessionState.value.isActive && !lanSessionState.value.isCurrentUserAdmin) return
        val player = mediaController ?: return
        player.shuffleModeEnabled = false

        val state = _playbackState.value
        val nextShuffle = !state.isShuffle
        val currentTrack = state.currentTrack
        if (currentTrack == null || player.mediaItemCount == 0) {
            _playbackState.update { it.copy(isShuffle = nextShuffle) }
            return
        }

        val currentIndex = player.currentMediaItemIndex.coerceIn(0, (player.mediaItemCount - 1).coerceAtLeast(0))
        val isLan = lanSessionState.value.isActive
        val prefixQueue = state.queue.take(currentIndex + 1).ifEmpty { listOf(currentTrack) }
        val prefixIds = state.queueEntryIds.take(currentIndex + 1)
            .let { if (it.size == prefixQueue.size) it else prefixQueue.map { UUID.randomUUID().toString() } }

        val upcomingTracks: List<AudioTrack>
        val upcomingEntryIds: List<String>

        if (isLan) {
            val rawUpcoming = if (currentIndex + 1 < state.queue.size) state.queue.drop(currentIndex + 1) else emptyList()
            val rawUpcomingIds = if (currentIndex + 1 < state.queueEntryIds.size) {
                state.queueEntryIds.drop(currentIndex + 1)
            } else {
                rawUpcoming.map { UUID.randomUUID().toString() }
            }
            val paired = rawUpcoming.mapIndexed { idx, t ->
                t to (rawUpcomingIds.getOrNull(idx) ?: UUID.randomUUID().toString())
            }
            val finalPairs = if (nextShuffle) paired.shuffled() else paired
            upcomingTracks = finalPairs.map { it.first }
            upcomingEntryIds = finalPairs.map { it.second }
        } else {
            val removedIds = state.removedQueueTrackIds
            val origContext = state.originalContextTracks.ifEmpty {
                state.queue.ifEmpty { _uiState.value.tracks }
            }
            val context = origContext.filter { it.id !in removedIds }
            val playedIds = state.playHistory.map { it.id }.toSet()

            upcomingTracks = if (nextShuffle) {
                val unplayed = context.filter { it.id != currentTrack.id && it.id !in playedIds }
                val pool = if (unplayed.isNotEmpty()) {
                    unplayed
                } else {
                    context.filter { it.id != currentTrack.id }
                }
                pool.shuffled()
            } else {
                val indexInOriginal = origContext.indexOfFirst { it.id == currentTrack.id }
                if (indexInOriginal != -1) {
                    origContext.drop(indexInOriginal + 1).filter { it.id !in removedIds && it.id != currentTrack.id }
                } else {
                    context.filter { it.id != currentTrack.id }
                }
            }
            upcomingEntryIds = upcomingTracks.map { UUID.randomUUID().toString() }
        }

        val replaceFromIndex = (currentIndex + 1).coerceAtMost(player.mediaItemCount)
        val newMediaItems = upcomingTracks.map(::buildMediaItem)
        val prevMutating = isMutatingQueueInternally
        isMutatingQueueInternally = true
        try {
            player.replaceMediaItems(replaceFromIndex, player.mediaItemCount, newMediaItems)
        } finally {
            isMutatingQueueInternally = prevMutating
        }

        val newFullQueue = prefixQueue + upcomingTracks
        val newFullIds = prefixIds + upcomingEntryIds

        _playbackState.update {
            it.copy(
                isShuffle = nextShuffle,
                queue = newFullQueue,
                queueEntryIds = newFullIds,
                autoAppendedQueueEntryIds = it.autoAppendedQueueEntryIds.intersect(newFullIds.toSet()),
                currentQueueIndex = currentIndex,
                playHistory = prefixQueue.dropLast(1)
            )
        }
        if (lanSessionState.value.mode == LanSessionMode.HOSTING) {
            syncHostStateToLanManager(incrementQueueVersion = true)
        }
    }

    fun toggleRepeat() {
        toggleRepeatInternal(mediaController)
    }

    internal fun toggleRepeatInternal(player: Player?) {
        val prevMode = _playbackState.value.repeatMode
        val nextMode = prevMode.next()
        repository.setSavedRepeatMode(nextMode)
        _playbackState.update { it.copy(repeatMode = nextMode) }
        val activePlayer = player ?: return
        val media3Mode = when (nextMode) {
            RepeatMode.CONTINUE -> Player.REPEAT_MODE_OFF
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
        activePlayer.repeatMode = media3Mode
        if (prevMode == RepeatMode.CONTINUE && nextMode != RepeatMode.CONTINUE) {
            trimUpcomingAutoAppendedQueue(activePlayer)
        } else if (nextMode == RepeatMode.CONTINUE) {
            ensureContinuePlaybackQueueIfNeeded(activePlayer, isStateEnded = false)
        }
    }

    fun setContinueMatchStrategy(strategy: ContinueMatchStrategy) {
        setContinueMatchStrategyInternal(strategy, mediaController)
    }

    internal fun setContinueMatchStrategyInternal(strategy: ContinueMatchStrategy, player: Player?) {
        repository.setContinueMatchStrategy(strategy)
        val prevStrategy = _playbackState.value.continueMatchStrategy
        _playbackState.update { it.copy(continueMatchStrategy = strategy) }
        if (prevStrategy != strategy && _playbackState.value.repeatMode == RepeatMode.CONTINUE) {
            player?.let { activePlayer ->
                val trimmedCount = trimUpcomingAutoAppendedQueue(activePlayer)
                ensureContinuePlaybackQueueIfNeeded(
                    player = activePlayer,
                    isStateEnded = false,
                    forceRebuildAfterTrim = trimmedCount > 0
                )
            }
        }
    }

    fun setContinueExhaustedAction(action: ContinueExhaustedAction) {
        setContinueExhaustedActionInternal(action, mediaController)
    }

    internal fun setContinueExhaustedActionInternal(action: ContinueExhaustedAction, player: Player?) {
        repository.setContinueExhaustedAction(action)
        val prevAction = _playbackState.value.continueExhaustedAction
        _playbackState.update { it.copy(continueExhaustedAction = action) }
        if (prevAction != action && _playbackState.value.repeatMode == RepeatMode.CONTINUE) {
            player?.let { activePlayer ->
                val trimmedCount = trimUpcomingAutoAppendedQueue(activePlayer)
                ensureContinuePlaybackQueueIfNeeded(
                    player = activePlayer,
                    isStateEnded = false,
                    forceRebuildAfterTrim = trimmedCount > 0
                )
            }
        }
    }

    private fun trimUpcomingAutoAppendedQueue(player: Player): Int {
        if (lanSessionState.value.mode == LanSessionMode.JOINED) return 0
        val state = _playbackState.value
        if (state.autoAppendedQueueEntryIds.isEmpty() || state.queue.isEmpty()) return 0

        val currentIdx = player.currentMediaItemIndex
            .takeIf { it in state.queue.indices }
            ?: state.currentQueueIndex

        val trimResult = trimUpcomingAutoAppendedEntries(
            queue = state.queue,
            queueEntryIds = state.queueEntryIds,
            autoAppendedQueueEntryIds = state.autoAppendedQueueEntryIds,
            currentQueueIndex = currentIdx
        )
        if (trimResult.removedCount == 0) {
            if (trimResult.autoAppendedQueueEntryIds != state.autoAppendedQueueEntryIds) {
                _playbackState.update { it.copy(autoAppendedQueueEntryIds = trimResult.autoAppendedQueueEntryIds) }
            }
            return 0
        }

        val prevMutating = isMutatingQueueInternally
        isMutatingQueueInternally = true
        try {
            var rangeStart = -1
            var rangeEndExclusive = -1
            for (idx in trimResult.removedIndicesDescending) {
                if (idx >= player.mediaItemCount) continue
                if (rangeEndExclusive == -1) {
                    rangeStart = idx
                    rangeEndExclusive = idx + 1
                } else if (idx == rangeStart - 1) {
                    rangeStart = idx
                } else {
                    player.removeMediaItems(rangeStart, rangeEndExclusive)
                    rangeStart = idx
                    rangeEndExclusive = idx + 1
                }
            }
            if (rangeEndExclusive != -1) {
                player.removeMediaItems(rangeStart, rangeEndExclusive)
            }
        } finally {
            isMutatingQueueInternally = prevMutating
        }

        if (lanSessionState.value.mode == LanSessionMode.HOSTING) {
            val retainedIdSet = trimResult.queueEntryIds.toSet()
            lanEntryOwnerById.keys.removeAll { it !in retainedIdSet }
        }

        val safeIdx = player.currentMediaItemIndex
            .takeIf { it in trimResult.queue.indices }
            ?: currentIdx.coerceIn(0, (trimResult.queue.size - 1).coerceAtLeast(0))
        val updatedHistory = trimResult.queue.take(safeIdx.coerceAtMost(trimResult.queue.size))
        val updatedCurrentTrack = trimResult.queue.getOrNull(safeIdx) ?: state.currentTrack

        _playbackState.update { current ->
            current.copy(
                queue = trimResult.queue,
                queueEntryIds = trimResult.queueEntryIds,
                autoAppendedQueueEntryIds = trimResult.autoAppendedQueueEntryIds,
                currentQueueIndex = safeIdx,
                currentTrack = updatedCurrentTrack,
                playHistory = updatedHistory
            )
        }
        if (updatedCurrentTrack != null) {
            repository.saveLastTrackSnapshot(
                track = updatedCurrentTrack,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                isPlaying = player.isPlaying,
                queueTrackIds = trimResult.queue.map { it.id }
            )
        }
        if (lanSessionState.value.mode == LanSessionMode.HOSTING) {
            syncHostStateToLanManager(incrementQueueVersion = true)
        }
        return trimResult.removedCount
    }

    internal fun ensureContinuePlaybackQueueIfNeeded(
        player: Player,
        isStateEnded: Boolean,
        forceRebuildAfterTrim: Boolean = false,
        syncToLan: Boolean = true
    ): Boolean {
        val state = _playbackState.value
        val lanMode = lanSessionState.value.mode
        val currentIdx = player.currentMediaItemIndex.coerceAtLeast(0)
        if (!SequentialQueueCacheManager.shouldExtendContinueQueue(
                isLanJoined = lanMode == LanSessionMode.JOINED,
                isLanHosting = lanMode == LanSessionMode.HOSTING,
                isRepeatContinue = state.repeatMode == RepeatMode.CONTINUE,
                queueSize = state.queue.size,
                currentIndex = currentIdx,
                isStateEnded = isStateEnded,
                forceRebuildAfterTrim = forceRebuildAfterTrim
            )
        ) {
            return false
        }

        val library = _uiState.value.tracks.ifEmpty { allRawTracks }
        if (library.isEmpty()) return false

        val removedIds = state.removedQueueTrackIds
        val existingQueueIds = state.queue.map { it.id }.toSet()
        val historyIds = state.playHistory.map { it.id }.toSet()
        val excludeIds = existingQueueIds + historyIds + removedIds

        val seedTracks = if (lanMode == LanSessionMode.HOSTING) {
            state.queue.filter { it.id !in removedIds }
                .ifEmpty { state.originalContextTracks.filter { it.id !in removedIds } }
                .ifEmpty { listOfNotNull(state.currentTrack) }
        } else {
            state.originalContextTracks.ifEmpty { state.queue }.filter { it.id !in removedIds }
                .ifEmpty { listOfNotNull(state.currentTrack) }
        }
        val seedArtists = seedTracks
            .flatMap { it.artist.split(",", ";", "/", "&", "feat.", "ft.", ignoreCase = true) }
            .map { it.trim().lowercase(java.util.Locale.ROOT) }
            .filter { it.isNotBlank() && it != "unknown artist" && it != "<unknown>" }
            .toSet()
        val seedAlbums = seedTracks
            .map { it.album.trim().lowercase(java.util.Locale.ROOT) }
            .filter { it.isNotBlank() && it != "unknown album" && it != "<unknown>" }
            .toSet()
        val seedFolders = seedTracks
            .mapNotNull { it.folderName.trim().lowercase(java.util.Locale.ROOT).takeIf { f -> f.isNotBlank() } }
            .toSet()
        val seedYears = seedTracks.mapNotNull { it.year.takeIf { y -> y in 1900..2100 } }
        val avgSeedYear = if (seedYears.isNotEmpty()) seedYears.average().toInt() else null

        val unplayedCandidates = library.filter { it.id !in excludeIds }

        val matchedCandidates: List<AudioTrack> = when (state.continueMatchStrategy) {
            ContinueMatchStrategy.SAME_ARTISTS -> {
                val sameArtistTracks = unplayedCandidates.filter { candidate ->
                    val lower = candidate.artist.lowercase(java.util.Locale.ROOT)
                    seedArtists.any { lower.contains(it) }
                }.shuffled()
                if (sameArtistTracks.isNotEmpty()) {
                    sameArtistTracks
                } else {
                    unplayedCandidates.shuffled()
                }
            }
            ContinueMatchStrategy.ALL_LIBRARY -> {
                unplayedCandidates.shuffled()
            }
            ContinueMatchStrategy.SAME_GENRES -> {
                val similar = unplayedCandidates.filter { candidate ->
                    val folderMatch = candidate.folderName.trim().lowercase(java.util.Locale.ROOT).let { it.isNotBlank() && it in seedFolders }
                    val yearMatch = avgSeedYear != null && candidate.year in 1900..2100 &&
                        kotlin.math.abs(candidate.year - avgSeedYear) <= 7
                    folderMatch || yearMatch || candidate.album.trim().lowercase(java.util.Locale.ROOT) in seedAlbums
                }.shuffled()
                if (similar.isNotEmpty()) {
                    similar
                } else {
                    unplayedCandidates.shuffled()
                }
            }
        }

        val batchToAdd: List<AudioTrack> = if (matchedCandidates.isNotEmpty()) {
            matchedCandidates.take(25)
        } else {
            when (state.continueExhaustedAction) {
                ContinueExhaustedAction.REPEAT_COMBINED_QUEUE -> {
                    val activePool = state.queue.filter { it.id !in removedIds }
                    if (activePool.isNotEmpty()) activePool else library.filter { it.id !in removedIds }.take(25)
                }
                ContinueExhaustedAction.REPEAT_ORIGINAL_QUEUE -> {
                    val origPool = state.originalContextTracks.filter { it.id !in removedIds }
                        .ifEmpty { state.queue.filter { it.id !in removedIds } }
                    if (origPool.isNotEmpty()) origPool else library.filter { it.id !in removedIds }.take(25)
                }
                ContinueExhaustedAction.RESHUFFLE_LIBRARY -> {
                    library.filter { it.id !in removedIds }.shuffled().take(25)
                }
                ContinueExhaustedAction.STOP_PLAYBACK -> {
                    emptyList()
                }
            }
        }

        if (batchToAdd.isEmpty()) return false

        val prevMutating = isMutatingQueueInternally
        isMutatingQueueInternally = true
        try {
            player.addMediaItems(batchToAdd.map(::buildMediaItem))
        } finally {
            isMutatingQueueInternally = prevMutating
        }
        val newEntries = batchToAdd.map { UUID.randomUUID().toString() }
        if (lanMode == LanSessionMode.HOSTING) {
            val hostOwner = lanSessionState.value.deviceName to lanSessionState.value.localIp
            newEntries.forEach { eid ->
                lanEntryOwnerById[eid] = hostOwner
            }
        }
        _playbackState.update { current ->
            current.copy(
                queue = current.queue + batchToAdd,
                queueEntryIds = current.queueEntryIds + newEntries,
                autoAppendedQueueEntryIds = current.autoAppendedQueueEntryIds + newEntries
            )
        }
        val currentTrackNow = _playbackState.value.currentTrack
        if (currentTrackNow != null) {
            repository.saveLastTrackSnapshot(
                track = currentTrackNow,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                isPlaying = player.isPlaying,
                queueTrackIds = _playbackState.value.queue.map { it.id }
            )
        }
        if (lanMode == LanSessionMode.HOSTING && syncToLan) {
            syncHostStateToLanManager(incrementQueueVersion = true, coordinateBufferStart = false)
        }
        return true
    }

    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch {
            val isFav = repository.toggleFavorite(trackId)
            syncFavoriteFlagInMemory(trackId, isFav)
        }
    }

    private suspend fun ensureTrackFavoritedAndSync(trackId: Long) {
        val isFav = if (repository.isFavorite(trackId)) {
            true
        } else {
            repository.toggleFavorite(trackId)
        }
        syncFavoriteFlagInMemory(trackId, isFav)
    }

    private fun syncFavoriteFlagInMemory(trackId: Long, isFav: Boolean) {
        allRawTracks = allRawTracks.map {
            if (it.id == trackId) it.copy(isFavorite = isFav) else it
        }
        val updatedTracks = _uiState.value.tracks.map {
            if (it.id == trackId) it.copy(isFavorite = isFav) else it
        }
        val updatedQueue = _playbackState.value.queue.map {
            if (it.id == trackId) it.copy(isFavorite = isFav) else it
        }
        val updatedOriginalContext = _playbackState.value.originalContextTracks.map {
            if (it.id == trackId) it.copy(isFavorite = isFav) else it
        }
        val updatedHistory = _playbackState.value.playHistory.map {
            if (it.id == trackId) it.copy(isFavorite = isFav) else it
        }
        val updatedCurrent = if (_playbackState.value.currentTrack?.id == trackId) {
            _playbackState.value.currentTrack?.copy(isFavorite = isFav)
        } else {
            _playbackState.value.currentTrack
        }

        val updatedPlaylists = repository.getPlaylists(updatedTracks).sortedWithScheme(_uiState.value.sortScheme)

        _uiState.update {
            it.copy(
                tracks = updatedTracks,
                favorites = updatedTracks.filter { t -> t.isFavorite },
                playlists = updatedPlaylists,
                selectedPlaylist = it.selectedPlaylist?.let { currentSel ->
                    updatedPlaylists.find { pl -> pl.id == currentSel.id }
                }
            )
        }
        _playbackState.update {
            it.copy(
                queue = updatedQueue,
                originalContextTracks = updatedOriginalContext,
                playHistory = updatedHistory,
                currentTrack = updatedCurrent
            )
        }
    }

    fun playQueueIndex(index: Int) {
        val state = _playbackState.value
        val currentIdx = state.currentQueueIndex
        if (index == currentIdx) return

        val lan = lanSessionState.value
        if (lan.isActive) {
            if (!lan.isCurrentUserAdmin) return
            if (lan.mode == LanSessionMode.HOSTING) {
                markHostLanPlayIntent(true, graceMs = 6_000L)
            } else {
                markGuestLanPlayIntent(6_500L)
            }
            val entryId = state.queueEntryIds.getOrNull(index) ?: ""
            lanManager.sendCommandOrApplyOnHost(
                command = "PLAY_INDEX",
                payload = JSONObject().apply {
                    put("index", index)
                    put("entryId", entryId)
                }
            )
            return
        }
        if (index < currentIdx) {
            val target = state.queue.getOrNull(index) ?: return
            playFromHistory(target)
            return
        }
        val player = mediaController ?: return
        if (index !in 0 until player.mediaItemCount || index !in state.queue.indices) return

        flushActivePlaySession(resetSession = true)
        val updatedQueue = state.queue.toMutableList()
        val updatedEntryIds = state.queueEntryIds.toMutableList().apply {
            while (size < updatedQueue.size) add(UUID.randomUUID().toString())
        }

        val prevMutating = isMutatingQueueInternally
        isMutatingQueueInternally = true
        try {
            if (index > currentIdx + 1) {
                player.removeMediaItems(currentIdx + 1, index)
                updatedQueue.subList(currentIdx + 1, index).clear()
                updatedEntryIds.subList(currentIdx + 1, index).clear()
            }
            val targetIdx = (currentIdx + 1).coerceAtMost(updatedQueue.lastIndex)
            val targetTrack = updatedQueue[targetIdx]
            _playbackState.update {
                it.copy(
                    queue = updatedQueue,
                    queueEntryIds = updatedEntryIds,
                    autoAppendedQueueEntryIds = it.autoAppendedQueueEntryIds.intersect(updatedEntryIds.toSet()),
                    currentQueueIndex = targetIdx,
                    currentTrack = targetTrack,
                    playHistory = updatedQueue.take(targetIdx),
                    currentPositionMs = 0L,
                    durationMs = targetTrack.durationMs,
                    isPlaying = true
                )
            }
            player.seekTo(targetIdx, 0L)
            player.play()
        } finally {
            isMutatingQueueInternally = prevMutating
        }

        normalizeQueueAndHistory(player)
        val activeTrack = _playbackState.value.currentTrack
        updateCachedPlaybackMetrics(true, 0L)
        startNewPlaySession(
            track = activeTrack,
            durationMs = activeTrack?.durationMs ?: 0L,
            isPlayingNow = true
        )
        lanManager.enforceCacheQuotaAndSessionPolicy(
            playHistoryOldestFirst = _playbackState.value.playHistory,
            isLanActive = false
        )
        updateLyricsForTrack(activeTrack)
        if (activeTrack != null) {
            repository.saveLastTrackSnapshot(
                track = activeTrack,
                positionMs = 0L,
                isPlaying = true,
                queueTrackIds = _playbackState.value.queue.map { it.id }
            )
        }
        if (_playbackState.value.repeatMode == RepeatMode.CONTINUE &&
            player.mediaItemCount > 0 &&
            player.currentMediaItemIndex >= player.mediaItemCount - 1
        ) {
            ensureContinuePlaybackQueueIfNeeded(player, isStateEnded = false)
        }
    }

    fun canModifyQueueInCurrentSession(): Boolean {
        return lanSessionState.value.isCurrentUserAdmin
    }

    fun removeQueueIndex(index: Int) {
        if (!canModifyQueueInCurrentSession()) return
        if (index <= _playbackState.value.currentQueueIndex) return
        val lan = lanSessionState.value
        if (lan.isActive) {
            val entryId = _playbackState.value.queueEntryIds.getOrNull(index) ?: ""
            lanManager.sendCommandOrApplyOnHost(
                command = "REMOVE",
                payload = JSONObject().apply {
                    put("index", index)
                    put("entryId", entryId)
                }
            )
            return
        }
        val player = mediaController ?: return
        if (index in 0 until player.mediaItemCount) {
            val removedTrackId = _playbackState.value.queue.getOrNull(index)?.id
            val removedEntryId = _playbackState.value.queueEntryIds.getOrNull(index)
            val prevMutating = isMutatingQueueInternally
            isMutatingQueueInternally = true
            try {
                player.removeMediaItem(index)
            } finally {
                isMutatingQueueInternally = prevMutating
            }
            val updatedQueue = _playbackState.value.queue.toMutableList().apply {
                if (index < size) removeAt(index)
            }
            val updatedIds = _playbackState.value.queueEntryIds.toMutableList().apply {
                if (index < size) removeAt(index)
            }
            val safeIdx = player.currentMediaItemIndex.coerceAtLeast(0)
            _playbackState.update {
                it.copy(
                    queue = updatedQueue,
                    queueEntryIds = updatedIds,
                    autoAppendedQueueEntryIds = if (removedEntryId != null) {
                        it.autoAppendedQueueEntryIds - removedEntryId
                    } else {
                        it.autoAppendedQueueEntryIds
                    },
                    currentQueueIndex = safeIdx,
                    currentTrack = updatedQueue.getOrNull(safeIdx),
                    playHistory = updatedQueue.take(safeIdx.coerceAtMost(updatedQueue.size)),
                    removedQueueTrackIds = if (removedTrackId != null) {
                        it.removedQueueTrackIds + removedTrackId
                    } else {
                        it.removedQueueTrackIds
                    }
                )
            }
        }
    }

    fun restoreQueueItem(index: Int, track: AudioTrack) {
        if (!canModifyQueueInCurrentSession()) return
        val minUpcomingIndex = _playbackState.value.currentQueueIndex + 1
        val lan = lanSessionState.value
        if (lan.isActive) {
            val restoredEntry = LanQueueEntry(
                entryId = UUID.randomUUID().toString(),
                track = track,
                addedByPeerName = lan.deviceName,
                addedByPeerIp = lan.localIp
            )
            lanManager.sendCommandOrApplyOnHost(
                command = "RESTORE",
                payload = JSONObject().apply {
                    put("index", index.coerceAtLeast(minUpcomingIndex))
                    put("entry", lanManager.serializeQueueEntryJson(restoredEntry))
                },
                tracksToUpload = listOf(track),
                playHistoryIds = _playbackState.value.playHistory.map { it.id }
            )
            return
        }
        val player = mediaController ?: return
        val safeIndex = index.coerceIn(minUpcomingIndex.coerceAtMost(player.mediaItemCount), player.mediaItemCount)
        val prevMutating = isMutatingQueueInternally
        isMutatingQueueInternally = true
        try {
            player.addMediaItem(safeIndex, buildMediaItem(track))
        } finally {
            isMutatingQueueInternally = prevMutating
        }
        val updatedQueue = _playbackState.value.queue.toMutableList().apply {
            add(safeIndex.coerceIn(0, size), track)
        }
        val updatedIds = _playbackState.value.queueEntryIds.toMutableList().apply {
            add(safeIndex.coerceIn(0, size), UUID.randomUUID().toString())
        }
        val safeIdx = player.currentMediaItemIndex.coerceAtLeast(0)
        _playbackState.update {
            it.copy(
                queue = updatedQueue,
                queueEntryIds = updatedIds,
                currentQueueIndex = safeIdx,
                playHistory = updatedQueue.take(safeIdx.coerceAtMost(updatedQueue.size)),
                removedQueueTrackIds = it.removedQueueTrackIds - track.id
            )
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (!canModifyQueueInCurrentSession()) return
        val state = _playbackState.value
        val currentIdx = state.currentQueueIndex

        if (fromIndex <= currentIdx || toIndex <= currentIdx || fromIndex == toIndex) return
        if (fromIndex !in state.queue.indices || toIndex !in state.queue.indices) return

        val baseIds = if (state.queueEntryIds.size == state.queue.size) {
            state.queueEntryIds
        } else {
            state.queue.mapIndexed { idx, track ->
                state.queueEntryIds.getOrNull(idx)?.takeIf { it.isNotBlank() }
                    ?: "entry_${track.id}_$idx"
            }
        }
        val movedEntryId = baseIds.getOrNull(fromIndex) ?: ""

        val updatedQueue = state.queue.toMutableList().apply {
            val item = removeAt(fromIndex)
            add(toIndex, item)
        }
        val updatedIds = baseIds.toMutableList().apply {
            val id = removeAt(fromIndex)
            add(toIndex, id)
        }

        val lan = lanSessionState.value
        if (lan.isActive) {
            _playbackState.update {
                it.copy(
                    queue = updatedQueue,
                    queueEntryIds = updatedIds
                )
            }
            lanManager.sendCommandOrApplyOnHost(
                command = "MOVE",
                payload = JSONObject().apply {
                    put("entryId", movedEntryId)
                    put("fromIndex", fromIndex)
                    put("toIndex", toIndex)
                }
            )
            return
        }

        val player = mediaController
        if (player != null) {
            val count = player.mediaItemCount
            if (fromIndex in 0 until count && toIndex in 0 until count) {
                val prevMutating = isMutatingQueueInternally
                isMutatingQueueInternally = true
                try {
                    player.moveMediaItem(fromIndex, toIndex)
                } finally {
                    isMutatingQueueInternally = prevMutating
                }
            }
        }

        _playbackState.update {
            it.copy(
                queue = updatedQueue,
                queueEntryIds = updatedIds,
                currentQueueIndex = player?.currentMediaItemIndex?.coerceAtLeast(0) ?: it.currentQueueIndex
            )
        }
    }

    fun setTab(tab: MainTab) {
        _uiState.update {
            it.copy(
                currentTab = tab,
                selectedAlbum = null,
                selectedArtist = null,
                selectedFolder = null,
                selectedPlaylist = null,
                expandedInlineAlbumId = null,
                expandedInlinePlaylistId = null
            )
        }
    }

    fun selectPlaylist(playlist: Playlist?) {
        _uiState.update { state ->
            if (state.detailOpenMode == DetailOpenMode.EXPANDABLE_OVERLAY) {
                val targetId = playlist?.id
                state.copy(
                    selectedPlaylist = null,
                    expandedInlinePlaylistId = if (state.expandedInlinePlaylistId == targetId) null else targetId
                )
            } else {
                state.copy(
                    selectedPlaylist = playlist,
                    expandedInlinePlaylistId = null
                )
            }
        }
    }

    fun createPlaylist(title: String, coverUri: String?, trackIds: List<Long>) {
        val cleanTitle = title.trim().take(80).ifBlank { currentStrings().newPlaylistDefaultName }
        val pendingLanTrack = _uiState.value.pendingLanAddToPlaylistTrack
        val validTrackIds = (if (pendingLanTrack != null) {
            trackIds.filter { id -> id != pendingLanTrack.id || allRawTracks.any { it.id == id } }
        } else {
            trackIds
        }).distinct()
        val newPl = repository.createPlaylist(cleanTitle, coverUri, validTrackIds)
        val refreshed = repository.getPlaylists(_uiState.value.tracks).sortedWithScheme(_uiState.value.sortScheme)
        _uiState.update {
            it.copy(
                playlists = refreshed,
                showCreatePlaylistSheet = false,
                showAddToPlaylistSheet = false,
                trackForAddToPlaylist = null,
                pendingLanAddToPlaylistTrack = null,
                isMultiSelectMode = false,
                selectedTrackIds = emptySet()
            )
        }
        val s = currentStrings()
        val plTitle = newPl.localizedTitle(s)
        postNotification(
            title = s.notifPlaylistCreatedTitle(plTitle),
            subtitle = s.formatTracksCount(validTrackIds.size),
            category = NotificationCategory.PLAYLIST_ADD,
            artworkUri = newPl.coverUri
        )
        if (pendingLanTrack != null && lanSessionState.value.isActive) {
            initiateLanDownloadWithAlbumCheck(
                track = pendingLanTrack,
                postAction = LanPostDownloadAction(
                    type = LanPostDownloadActionType.ADD_TO_PLAYLIST,
                    targetPlaylistId = newPl.id,
                    targetPlaylistTitle = plTitle
                ),
                requireConfirmationForSingle = false
            )
        }
    }

    fun deletePlaylist(playlistId: Long) {
        val success = repository.deletePlaylist(playlistId)
        if (success) {
            val refreshed = repository.getPlaylists(_uiState.value.tracks).sortedWithScheme(_uiState.value.sortScheme)
            _uiState.update {
                it.copy(
                    playlists = refreshed,
                    selectedPlaylist = if (it.selectedPlaylist?.id == playlistId) null else it.selectedPlaylist,
                    expandedInlinePlaylistId = if (it.expandedInlinePlaylistId == playlistId) null else it.expandedInlinePlaylistId
                )
            }
            postNotification(
                title = currentStrings().notifPlaylistDeleted(),
                category = NotificationCategory.PLAYLIST_REMOVE
            )
        }
    }

    fun addTracksToPlaylist(playlistId: Long, trackIds: List<Long>, skippedDuplicatesCount: Int = 0) {
        addTracksToPlaylistInternal(
            playlistId = playlistId,
            trackIds = trackIds,
            skippedDuplicatesCount = skippedDuplicatesCount,
            suppressNotification = false
        )
    }

    private fun addTracksToPlaylistInternal(
        playlistId: Long,
        trackIds: List<Long>,
        skippedDuplicatesCount: Int = 0,
        suppressNotification: Boolean = false
    ) {
        val updated = repository.addTracksToPlaylist(playlistId, trackIds)
        if (updated != null) {
            val refreshed = repository.getPlaylists(_uiState.value.tracks).sortedWithScheme(_uiState.value.sortScheme)
            _uiState.update {
                it.copy(
                    playlists = refreshed,
                    selectedPlaylist = if (it.selectedPlaylist?.id == playlistId) {
                        refreshed.find { pl -> pl.id == playlistId } ?: updated
                    } else {
                        it.selectedPlaylist
                    },
                    trackForAddToPlaylist = null,
                    pendingLanAddToPlaylistTrack = null,
                    showAddToPlaylistSheet = false,
                    isMultiSelectMode = false,
                    selectedTrackIds = emptySet()
                )
            }
            if (!suppressNotification) {
                val s = currentStrings()
                val plTitle = updated.localizedTitle(s)
                if (skippedDuplicatesCount > 0) {
                    postNotification(
                        title = s.notifPlaylistTracksAddedTitle(plTitle),
                        subtitle = s.notifPlaylistDuplicatesSkippedSubtitle(trackIds.size, skippedDuplicatesCount),
                        category = NotificationCategory.DUPLICATE_SKIPPED,
                        artworkUri = updated.coverUri
                    )
                } else {
                    postNotification(
                        title = s.notifPlaylistTracksAddedTitle(plTitle),
                        subtitle = s.formatTracksCount(trackIds.size),
                        category = NotificationCategory.PLAYLIST_ADD,
                        artworkUri = updated.coverUri
                    )
                }
            }
        }
    }

    fun removeTracksFromPlaylist(playlistId: Long, trackIds: List<Long>) {
        val updated = repository.removeTracksFromPlaylist(playlistId, trackIds)
        if (updated != null) {
            val refreshed = repository.getPlaylists(_uiState.value.tracks).sortedWithScheme(_uiState.value.sortScheme)
            _uiState.update {
                it.copy(
                    playlists = refreshed,
                    selectedPlaylist = if (it.selectedPlaylist?.id == playlistId) {
                        refreshed.find { pl -> pl.id == playlistId } ?: updated
                    } else {
                        it.selectedPlaylist
                    },
                    trackForAddToPlaylist = null,
                    showAddToPlaylistSheet = false,
                    isMultiSelectMode = false,
                    selectedTrackIds = emptySet()
                )
            }
            val s = currentStrings()
            postNotification(
                title = s.notifPlaylistTracksRemovedTitle(updated.localizedTitle(s)),
                subtitle = s.formatTracksCount(trackIds.size),
                category = NotificationCategory.PLAYLIST_REMOVE,
                artworkUri = updated.coverUri
            )
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        removeTracksFromPlaylist(playlistId, listOf(trackId))
    }

    fun updatePlaylistCover(playlistId: Long, coverUri: String?) {
        val updated = repository.updatePlaylistCover(playlistId, coverUri)
        if (updated != null) {
            val refreshed = repository.getPlaylists(_uiState.value.tracks).sortedWithScheme(_uiState.value.sortScheme)
            _uiState.update {
                it.copy(
                    playlists = refreshed,
                    selectedPlaylist = if (it.selectedPlaylist?.id == playlistId) {
                        refreshed.find { pl -> pl.id == playlistId } ?: updated
                    } else {
                        it.selectedPlaylist
                    }
                )
            }
            val s = currentStrings()
            postNotification(
                title = s.notifPlaylistCoverUpdated(),
                subtitle = updated.localizedTitle(s),
                category = NotificationCategory.PLAYLIST_ADD,
                artworkUri = coverUri
            )
        }
    }

    fun openArtistPhotoPicker(artistName: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    artistPhotoPickerArtistName = artistName,
                    artistPhotoCandidates = emptyList(),
                    isSearchingArtistPhotos = true
                )
            }
            val candidates = repository.searchArtistImagesCandidates(artistName)
            _uiState.update {
                it.copy(
                    artistPhotoCandidates = candidates,
                    isSearchingArtistPhotos = false
                )
            }
        }
    }

    fun dismissArtistPhotoPicker() {
        _uiState.update {
            it.copy(
                artistPhotoPickerArtistName = null,
                artistPhotoCandidates = emptyList(),
                isSearchingArtistPhotos = false
            )
        }
    }

    fun setArtistCustomPhoto(artistName: String, photoUri: String) {
        repository.saveArtistPhoto(artistName, photoUri)
        val updatedArtists = repository.groupArtists(_uiState.value.tracks).sortedWithScheme(_uiState.value.sortScheme)
        _uiState.update {
            it.copy(
                artists = updatedArtists,
                selectedArtist = updatedArtists.find { a -> a.name == artistName },
                artistPhotoPickerArtistName = null,
                artistPhotoCandidates = emptyList(),
                isSearchingArtistPhotos = false
            )
        }
        postNotification(
            title = currentStrings().notifArtistPhotoUpdated(),
            subtitle = artistName,
            category = NotificationCategory.INFO,
            artworkUri = photoUri
        )
    }

    fun setTrackForAddToPlaylist(track: AudioTrack?) {
        _uiState.update {
            it.copy(
                trackForAddToPlaylist = track,
                pendingLanAddToPlaylistTrack = null,
                showAddToPlaylistSheet = true
            )
        }
    }

    fun dismissAddToPlaylistSheet() {
        _uiState.update {
            it.copy(
                trackForAddToPlaylist = null,
                pendingLanAddToPlaylistTrack = null,
                showAddToPlaylistSheet = false
            )
        }
    }

    fun openCreatePlaylistFromAddSheet() {
        _uiState.update {
            it.copy(
                showAddToPlaylistSheet = false,
                showCreatePlaylistSheet = true
            )
        }
    }

    fun setShowCreatePlaylistSheet(show: Boolean) {
        _uiState.update {
            if (show) {
                it.copy(showCreatePlaylistSheet = true)
            } else {
                it.copy(
                    showCreatePlaylistSheet = false,
                    pendingLanAddToPlaylistTrack = null,
                    trackForAddToPlaylist = null
                )
            }
        }
    }

    fun startMultiSelect(initialTrackId: Long? = null) {
        val initialSet = if (initialTrackId != null) setOf(initialTrackId) else emptySet()
        _uiState.update {
            it.copy(
                isMultiSelectMode = true,
                selectedTrackIds = initialSet,
                showAddToPlaylistSheet = false,
                trackForAddToPlaylist = null
            )
        }
    }

    fun toggleTrackSelection(trackId: Long) {
        _uiState.update {
            val current = it.selectedTrackIds
            val updated = if (current.contains(trackId)) current - trackId else current + trackId
            it.copy(
                selectedTrackIds = updated,
                isMultiSelectMode = updated.isNotEmpty()
            )
        }
    }

    fun selectAllTracks(trackIds: List<Long>) {
        _uiState.update { it.copy(selectedTrackIds = trackIds.toSet(), isMultiSelectMode = true) }
    }

    fun clearSelection() {
        _uiState.update {
            it.copy(
                isMultiSelectMode = false,
                selectedTrackIds = emptySet(),
                showAddToPlaylistSheet = false,
                trackForAddToPlaylist = null
            )
        }
    }

    fun playNextSelected(trackIds: List<Long>) {
        val selectedTracks = _uiState.value.tracks.filter { trackIds.contains(it.id) }
        if (selectedTracks.isEmpty()) return
        if (lanSessionState.value.isActive) {
            if (lanSessionState.value.mode == LanSessionMode.JOINED &&
                (_playbackState.value.isPlaying || _playbackState.value.queue.isEmpty())
            ) {
                markGuestLanPlayIntent(7_000L)
            } else if (lanSessionState.value.mode == LanSessionMode.HOSTING &&
                (_playbackState.value.isPlaying || _playbackState.value.queue.isEmpty())
            ) {
                markHostLanPlayIntent(true, graceMs = 6_500L)
            }
            val placement = if (lanSessionState.value.isCurrentUserAdmin) {
                LanAddPlacement.PLAY_NEXT
            } else {
                LanAddPlacement.ADD_END
            }
            lanManager.addTracksToSharedSession(
                tracks = selectedTracks,
                playHistoryIds = _playbackState.value.playHistory.map { it.id },
                placement = placement
            )
            clearSelection()
            val s = currentStrings()
            postNotification(
                title = if (placement == LanAddPlacement.PLAY_NEXT) {
                    s.notifPlayNextAdded(selectedTracks.size)
                } else {
                    s.notifAddedToQueue(selectedTracks.size)
                },
                subtitle = selectedTracks.first().localizedTitle(s),
                category = NotificationCategory.PLAYLIST_ADD,
                artworkUri = selectedTracks.first().albumArtUri
            )
            return
        }
        val player = mediaController ?: return
        val nextIndex = (player.currentMediaItemIndex + 1).coerceAtMost(player.mediaItemCount)
        val mediaItems = selectedTracks.map(::buildMediaItem)
        val prevMutating = isMutatingQueueInternally
        isMutatingQueueInternally = true
        try {
            player.addMediaItems(nextIndex, mediaItems)
        } finally {
            isMutatingQueueInternally = prevMutating
        }
        val newIds = selectedTracks.map { java.util.UUID.randomUUID().toString() }
        val updatedQueue = _playbackState.value.queue.toMutableList().apply {
            addAll(nextIndex.coerceAtMost(size), selectedTracks)
        }
        val updatedIds = _playbackState.value.queueEntryIds.toMutableList().apply {
            while (size < _playbackState.value.queue.size) add(java.util.UUID.randomUUID().toString())
            addAll(nextIndex.coerceAtMost(size), newIds)
        }
        _playbackState.update { it.copy(queue = updatedQueue, queueEntryIds = updatedIds) }
        clearSelection()
        val s = currentStrings()
        postNotification(
            title = s.notifPlayNextAdded(selectedTracks.size),
            subtitle = selectedTracks.first().localizedTitle(s),
            category = NotificationCategory.PLAYLIST_ADD,
            artworkUri = selectedTracks.first().albumArtUri
        )
    }

    fun addSelectedToQueue(trackIds: List<Long>) {
        val selectedTracks = _uiState.value.tracks.filter { trackIds.contains(it.id) }
        if (selectedTracks.isEmpty()) return
        if (lanSessionState.value.isActive) {
            if (lanSessionState.value.mode == LanSessionMode.JOINED &&
                (_playbackState.value.isPlaying || _playbackState.value.queue.isEmpty())
            ) {
                markGuestLanPlayIntent(7_000L)
            } else if (lanSessionState.value.mode == LanSessionMode.HOSTING &&
                (_playbackState.value.isPlaying || _playbackState.value.queue.isEmpty())
            ) {
                markHostLanPlayIntent(true, graceMs = 6_500L)
            }
            lanManager.addTracksToSharedSession(
                tracks = selectedTracks,
                playHistoryIds = _playbackState.value.playHistory.map { it.id },
                placement = LanAddPlacement.ADD_END
            )
            clearSelection()
            val s = currentStrings()
            postNotification(
                title = s.notifAddedToQueue(selectedTracks.size),
                subtitle = selectedTracks.first().localizedTitle(s),
                category = NotificationCategory.PLAYLIST_ADD,
                artworkUri = selectedTracks.first().albumArtUri
            )
            return
        }
        val player = mediaController ?: return
        val mediaItems = selectedTracks.map(::buildMediaItem)
        val prevMutating = isMutatingQueueInternally
        isMutatingQueueInternally = true
        try {
            player.addMediaItems(mediaItems)
        } finally {
            isMutatingQueueInternally = prevMutating
        }
        val newIds = selectedTracks.map { java.util.UUID.randomUUID().toString() }
        val updatedQueue = _playbackState.value.queue + selectedTracks
        val updatedIds = _playbackState.value.queueEntryIds.toMutableList().apply {
            while (size < _playbackState.value.queue.size) add(java.util.UUID.randomUUID().toString())
            addAll(newIds)
        }
        _playbackState.update { it.copy(queue = updatedQueue, queueEntryIds = updatedIds) }
        clearSelection()
        val s = currentStrings()
        postNotification(
            title = s.notifAddedToQueue(selectedTracks.size),
            subtitle = selectedTracks.first().localizedTitle(s),
            category = NotificationCategory.PLAYLIST_ADD,
            artworkUri = selectedTracks.first().albumArtUri
        )
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectAlbum(album: Album?) {
        _uiState.update { state ->
            if (state.detailOpenMode == DetailOpenMode.EXPANDABLE_OVERLAY) {
                val targetId = album?.id
                state.copy(
                    selectedAlbum = null,
                    expandedInlineAlbumId = if (state.expandedInlineAlbumId == targetId) null else targetId
                )
            } else {
                state.copy(
                    selectedAlbum = album,
                    expandedInlineAlbumId = null
                )
            }
        }
    }

    fun selectArtist(artist: Artist?) {
        _uiState.update { it.copy(selectedArtist = artist) }
    }

    fun navigateToArtistFromPlayer(artistName: String) {
        val trimmed = artistName.trim()
        val foundArtist = _uiState.value.artists.find { it.name.equals(trimmed, ignoreCase = true) }
            ?: Artist(name = trimmed, trackCount = _uiState.value.tracks.count { it.hasArtist(trimmed) }, albumCount = 1)
        _uiState.update {
            it.copy(
                isPlayerExpanded = false,
                currentTab = MainTab.ARTISTS,
                selectedArtist = foundArtist,
                selectedAlbum = null,
                selectedPlaylist = null,
                selectedFolder = null,
                expandedInlineAlbumId = null,
                expandedInlinePlaylistId = null
            )
        }
    }

    fun navigateToAlbumFromPlayer(albumId: Long) {
        val currentTrack = _playbackState.value.currentTrack
        val foundAlbum = _uiState.value.albums.find { it.id == albumId }
            ?: _uiState.value.albums.find {
                !currentTrack?.displayAlbum.isNullOrBlank() &&
                    it.title.equals(currentTrack?.displayAlbum, ignoreCase = true)
            }
        _uiState.update {
            it.copy(
                isPlayerExpanded = false,
                currentTab = MainTab.ALBUMS,
                selectedAlbum = foundAlbum,
                selectedArtist = null,
                selectedPlaylist = null,
                selectedFolder = null,
                expandedInlineAlbumId = null,
                expandedInlinePlaylistId = null
            )
        }
    }

    fun navigateToPlaylistFromPlayer(playlistId: Long) {
        val foundPlaylist = _uiState.value.playlists.find { it.id == playlistId }
        _uiState.update {
            it.copy(
                isPlayerExpanded = false,
                currentTab = MainTab.PLAYLISTS,
                selectedPlaylist = foundPlaylist,
                selectedAlbum = null,
                selectedArtist = null,
                selectedFolder = null,
                expandedInlineAlbumId = null,
                expandedInlinePlaylistId = null
            )
        }
    }

    fun selectFolder(folder: AudioFolder?) {
        _uiState.update { it.copy(selectedFolder = folder) }
    }

    fun setPlayerExpanded(expanded: Boolean) {
        _uiState.update { it.copy(isPlayerExpanded = expanded) }
    }

    fun setQueueSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isQueueSheetOpen = open) }
    }

    fun setRespectSystemFontScale(enabled: Boolean) {
        repository.setRespectSystemFontScale(enabled)
        _uiState.update { it.copy(respectSystemFontScale = enabled) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun shuffleAll() {
        val tracks = _uiState.value.tracks
        if (tracks.isEmpty()) return
        val firstTrack = tracks.random()
        playTrack(firstTrack, tracks, forceShuffle = true)
        val s = currentStrings()
        postNotification(
            title = s.notifShuffleStartedTitle(firstTrack.localizedTitle(s)),
            subtitle = "${firstTrack.localizedArtist(s)} • ${s.formatTracksCount(tracks.size)}",
            category = NotificationCategory.RANDOM_TRACK,
            artworkUri = firstTrack.albumArtUri
        )
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        val s = currentStrings()
        if (minutes == null || minutes <= 0) {
            _uiState.update { it.copy(sleepTimerSec = null) }
            if (castSessionState.value.isActive) {
                mediaController?.volume = 0f
                effectiveLocalPlayerVolume = 0f
            } else {
                mediaController?.volume = 1.0f
                effectiveLocalPlayerVolume = 1.0f
            }
            postNotification(
                title = s.notifSleepTimerOff(),
                category = NotificationCategory.SLEEP_TIMER
            )
            return
        }
        val safeMinutes = minutes.coerceIn(1, 720)
        if (castSessionState.value.isActive) {
            mediaController?.volume = 0f
            effectiveLocalPlayerVolume = 0f
        } else {
            mediaController?.volume = 1.0f
            effectiveLocalPlayerVolume = 1.0f
        }
        var remainingSec = safeMinutes * 60
        _uiState.update { it.copy(sleepTimerSec = remainingSec) }
        postNotification(
            title = s.notifSleepTimerSetTitle(safeMinutes),
            subtitle = s.notifSleepTimerSetSubtitle(30),
            category = NotificationCategory.SLEEP_TIMER
        )
        sleepTimerJob = viewModelScope.launch {
            while (isActive && remainingSec > 0) {
                delay(1000)
                remainingSec--
                _uiState.update { it.copy(sleepTimerSec = remainingSec) }
                if (remainingSec in 1..30) {
                    val fadeFraction = remainingSec / 30f
                    if (castSessionState.value.isActive) {
                        mediaController?.volume = 0f
                        effectiveLocalPlayerVolume = 0f
                    } else {
                        mediaController?.volume = fadeFraction
                        effectiveLocalPlayerVolume = fadeFraction
                    }
                }
            }
            mediaController?.pause()
            if (castSessionState.value.isActive) {
                mediaController?.volume = 0f
                effectiveLocalPlayerVolume = 0f
            } else {
                mediaController?.volume = 1.0f
                effectiveLocalPlayerVolume = 1.0f
            }
            _uiState.update { it.copy(sleepTimerSec = null) }
            val finishedStrings = currentStrings()
            postNotification(
                title = finishedStrings.notifSleepTimerFinishedTitle(),
                subtitle = finishedStrings.notifSleepTimerFinishedSubtitle(),
                category = NotificationCategory.SLEEP_TIMER
            )
        }
    }

    override fun onCleared() {
        persistActiveQueueSnapshot()
        flushActivePlaySession(resetSession = false)
        PlaybackSessionFlushRegistry.isUiControllerAttached = false
        PlaybackSessionFlushRegistry.onServiceDestroyFlush = null
        repository.onLibraryMetadataChanged = null
        stopProgressTracking()
        stopLanFineDriftLoop(resetSpeed = true)
        pauseFlushJob?.cancel()
        sleepTimerJob?.cancel()
        lanManager.stopAllDiscovery()
        lanManager.leaveSession()
        castManager.release()
        mediaController?.release()
        mediaController = null
        super.onCleared()
    }

    fun openTrackTagEditor(track: AudioTrack) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val effectiveTags = repository.tagEngine.readTrackTagsCached(track, forceRefresh = false)
                .getOrElse {
                    com.dentarune.player.data.metadata.TrackTags(
                        title = track.title.takeIf { it.isNotBlank() },
                        artist = track.artist.takeIf { it.isNotBlank() },
                        album = track.album.takeIf { it.isNotBlank() },
                        year = track.year.takeIf { it > 0 },
                        trackNumber = track.tagTrackNumber.takeIf { it > 0 },
                        trackTotal = track.tagTrackTotal.takeIf { it > 0 }
                    )
                }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    activeTagEditorTarget = com.dentarune.player.data.metadata.TagEditorTarget.SingleTrack(
                        trackId = track.id,
                        audioTrack = track,
                        initialTags = effectiveTags
                    )
                )
            }
        }
    }

    fun openAlbumTagEditor(albumTracks: List<AudioTrack>, album: Album? = null) {
        if (albumTracks.isEmpty()) return
        val first = albumTracks.first()
        val strings = currentStrings()
        val headerTitle = album?.localizedTitle(strings) ?: first.displayAlbum
        val headerSubtitle = album?.localizedArtist(strings) ?: first.displayArtist
        val coverUri = album?.albumArtUri ?: albumTracks.firstNotNullOfOrNull { it.albumArtUri }
        _uiState.update {
            it.copy(
                recentlySavedMetadataTrackIds = emptySet(),
                activeTagEditorTarget = com.dentarune.player.data.metadata.TagEditorTarget.AlbumTracksList(
                    albumId = album?.id ?: first.albumId,
                    headerTitle = headerTitle,
                    headerSubtitle = headerSubtitle,
                    coverUri = coverUri,
                    tracks = albumTracks,
                    isUnknownArtistMode = false
                )
            )
        }
    }

    fun openUnknownArtistTagEditor(
        artistTracks: List<AudioTrack>,
        artist: Artist? = null,
        preselectedIds: Set<Long> = emptySet()
    ) {
        if (artistTracks.isEmpty()) return
        val strings = currentStrings()
        val headerTitle = artist?.localizedName(strings) ?: strings.unknownArtistName
        val coverUri = artist?.customPhotoUri ?: artistTracks.firstNotNullOfOrNull { it.albumArtUri }
        _uiState.update {
            it.copy(
                recentlySavedMetadataTrackIds = emptySet(),
                activeTagEditorTarget = com.dentarune.player.data.metadata.TagEditorTarget.AlbumTracksList(
                    albumId = -1L,
                    headerTitle = headerTitle,
                    headerSubtitle = strings.unknownArtistMetadataScreenTitle,
                    coverUri = coverUri,
                    tracks = artistTracks,
                    isUnknownArtistMode = true,
                    preselectedTrackIds = preselectedIds.ifEmpty { artistTracks.map { tr -> tr.id }.toSet() }
                )
            )
        }
    }

    fun openBatchTagEditor(selectedTracks: List<AudioTrack>) {
        if (selectedTracks.isEmpty()) return
        if (selectedTracks.size == 1) {
            openTrackTagEditor(selectedTracks.first())
        } else {
            openUnknownArtistTagEditor(
                artistTracks = selectedTracks,
                artist = null,
                preselectedIds = selectedTracks.map { it.id }.toSet()
            )
        }
    }

    fun dismissTagEditor() {
        _uiState.update {
            it.copy(
                activeTagEditorTarget = null,
                isSavingMetadata = false,
                recentlySavedMetadataTrackIds = emptySet()
            )
        }
    }

    fun grantOnlineMetadataConsent() {
        repository.setOnlineMetadataConsentGranted(true)
        _uiState.update {
            it.copy(
                onlineMetadataConsentGranted = true,
                onlineMetadataLookupEnabled = repository.isOnlineMetadataLookupEnabled()
            )
        }
    }

    fun setOnlineMetadataLookupEnabled(enabled: Boolean) {
        if (enabled && !repository.isOnlineMetadataConsentGranted()) {
            repository.setOnlineMetadataConsentGranted(true)
        }
        repository.setOnlineMetadataLookupEnabled(enabled)
        _uiState.update {
            it.copy(
                onlineMetadataConsentGranted = repository.isOnlineMetadataConsentGranted(),
                onlineMetadataLookupEnabled = enabled
            )
        }
    }

    private var pendingDeferredWriteAction: (() -> Unit)? = null

    fun onSystemWritePermissionResult(granted: Boolean) {
        _uiState.update { it.copy(pendingWriteIntentSender = null) }
        val resolution = writeAccessCoordinator.onPermissionResult(granted)
        if (granted) {
            val action = pendingDeferredWriteAction
            pendingDeferredWriteAction = null
            action?.invoke()
        } else {
            pendingDeferredWriteAction = null
            writeAccessCoordinator.clearPendingSession()
        }
    }

    fun writeSingleTrackMetadata(
        track: AudioTrack,
        changes: com.dentarune.player.data.metadata.TagChanges,
        onResult: (com.dentarune.player.data.metadata.WriteResult, String) -> Unit
    ) {
        val uri = Uri.parse(track.contentUri)
        val singleReq = com.dentarune.player.data.metadata.BatchWriteRequest(
            trackId = track.id,
            uri = uri,
            filePath = track.filePath,
            changes = changes,
            coverOverride = changes.cover
        )
        val access = writeAccessCoordinator.prepareWriteAccess(listOf(singleReq))
        if (access is com.dentarune.player.data.metadata.WriteAccessResolution.NeedsSystemWriteDialog) {
            pendingDeferredWriteAction = {
                executeWriteSingleTrackMetadataInternal(track, changes, onResult)
            }
            _uiState.update {
                it.copy(
                    pendingWriteIntentSender = access.intentSender,
                    isSavingMetadata = false
                )
            }
            return
        }

        executeWriteSingleTrackMetadataInternal(track, changes, onResult)
    }

    private fun executeWriteSingleTrackMetadataInternal(
        track: AudioTrack,
        changes: com.dentarune.player.data.metadata.TagChanges,
        onResult: (com.dentarune.player.data.metadata.WriteResult, String) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingMetadata = true) }
            val strings = currentStrings()
            var playbackPauseState: PlaybackWritePauseState? = null
            var playbackHandled = false
            try {
                val undoEntry = repository.tagEngine.captureUndoEntry(track)
                playbackPauseState = pauseIfPlayingTracks(listOf(track))
                val uri = Uri.parse(track.contentUri)
                val res = repository.tagEngine.write(
                    uri = uri,
                    changes = changes,
                    cover = changes.cover,
                    trackId = track.id,
                    filePath = track.filePath
                )
                when (res) {
                    is com.dentarune.player.data.metadata.WriteResult.Success -> {
                        playbackHandled = true
                        handlePostMetadataSaveSuccess(listOf(track), playbackPauseState)
                        _uiState.update { state ->
                            val nextTarget = when (val cur = state.activeTagEditorTarget) {
                                is com.dentarune.player.data.metadata.TagEditorTarget.SingleTrack -> null
                                is com.dentarune.player.data.metadata.TagEditorTarget.AlbumTracksList -> {
                                    val refreshed = resolveTracksByIds(cur.tracks.map { it.id }, fallback = cur.tracks)
                                    cur.copy(tracks = refreshed)
                                }
                                null -> null
                            }
                            state.copy(
                                isSavingMetadata = false,
                                activeTagEditorTarget = nextTarget,
                                recentlySavedMetadataTrackIds = state.recentlySavedMetadataTrackIds + track.id,
                                lastMetadataUndoSnapshot = com.dentarune.player.data.metadata.MetadataUndoSnapshot(
                                    entries = listOf(undoEntry)
                                )
                            )
                        }
                        onResult(res, strings.tagSaveSuccess)
                    }
                    is com.dentarune.player.data.metadata.WriteResult.Failure -> {
                        playbackHandled = true
                        resumePlaybackIfPaused(playbackPauseState)
                        _uiState.update { it.copy(isSavingMetadata = false) }
                        onResult(res, mapWriteErrorReason(res.reason, strings))
                    }
                }
            } catch (t: Throwable) {
                if (!playbackHandled) {
                    resumePlaybackIfPaused(playbackPauseState)
                }
                _uiState.update { it.copy(isSavingMetadata = false) }
                val fail = com.dentarune.player.data.metadata.WriteResult.Failure(
                    uri = Uri.parse(track.contentUri),
                    trackId = track.id,
                    reason = com.dentarune.player.data.metadata.WriteErrorReason.IO_ERROR,
                    details = t.message ?: strings.tagSaveErrorVerify
                )
                onResult(fail, fail.details)
            }
        }
    }

    fun writeBatchTracksMetadata(
        tracks: List<AudioTrack>,
        requests: List<com.dentarune.player.data.metadata.BatchWriteRequest>,
        onProgress: (completed: Int, total: Int) -> Unit,
        onResult: (com.dentarune.player.data.metadata.BatchWriteSummary, String) -> Unit
    ) {
        if (requests.isEmpty()) return
        val access = writeAccessCoordinator.prepareWriteAccess(requests)
        if (access is com.dentarune.player.data.metadata.WriteAccessResolution.NeedsSystemWriteDialog) {
            pendingDeferredWriteAction = {
                executeWriteBatchTracksMetadataInternal(tracks, requests, onProgress, onResult)
            }
            _uiState.update {
                it.copy(
                    pendingWriteIntentSender = access.intentSender,
                    isSavingMetadata = false
                )
            }
            return
        }

        executeWriteBatchTracksMetadataInternal(tracks, requests, onProgress, onResult)
    }

    private fun executeWriteBatchTracksMetadataInternal(
        tracks: List<AudioTrack>,
        requests: List<com.dentarune.player.data.metadata.BatchWriteRequest>,
        onProgress: (completed: Int, total: Int) -> Unit,
        onResult: (com.dentarune.player.data.metadata.BatchWriteSummary, String) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingMetadata = true) }
            val strings = currentStrings()
            var playbackPauseState: PlaybackWritePauseState? = null
            var playbackHandled = false
            try {
                val trackById = tracks.associateBy { it.id }
                val undoEntries = withContext(Dispatchers.IO) {
                    requests.mapNotNull { req ->
                        val tr = trackById[req.trackId] ?: return@mapNotNull null
                        repository.tagEngine.captureUndoEntry(tr)
                    }
                }

                playbackPauseState = pauseIfPlayingTracks(tracks)
                val summary = repository.tagEngine.writeBatch(requests) { completed, total, _ ->
                    onProgress(completed, total)
                    true
                }
                val savedIds = summary.succeeded.map { it.trackId }.toSet()
                playbackHandled = true
                if (savedIds.isNotEmpty()) {
                    val affected = tracks.filter { savedIds.contains(it.id) }
                    handlePostMetadataSaveSuccess(affected, playbackPauseState)
                } else {
                    resumePlaybackIfPaused(playbackPauseState)
                }

                _uiState.update { state ->
                    val updatedTarget = (state.activeTagEditorTarget as? com.dentarune.player.data.metadata.TagEditorTarget.AlbumTracksList)?.let { listTarget ->
                        val refreshed = resolveTracksByIds(listTarget.tracks.map { it.id }, fallback = listTarget.tracks)
                        listTarget.copy(tracks = refreshed)
                    } ?: state.activeTagEditorTarget

                    state.copy(
                        isSavingMetadata = false,
                        activeTagEditorTarget = updatedTarget,
                        recentlySavedMetadataTrackIds = state.recentlySavedMetadataTrackIds + savedIds,
                        lastMetadataUndoSnapshot = if (savedIds.isNotEmpty() && undoEntries.isNotEmpty()) {
                            com.dentarune.player.data.metadata.MetadataUndoSnapshot(
                                entries = undoEntries.filter { it.track.id in savedIds }
                            )
                        } else {
                            state.lastMetadataUndoSnapshot
                        }
                    )
                }
                val msg = strings.tagBatchSummaryToast(summary.succeededCount, summary.totalRequested)
                onResult(summary, msg)
            } catch (t: Throwable) {
                if (!playbackHandled) {
                    resumePlaybackIfPaused(playbackPauseState)
                }
                _uiState.update { it.copy(isSavingMetadata = false) }
                val emptySummary = com.dentarune.player.data.metadata.BatchWriteSummary(
                    totalRequested = requests.size,
                    succeeded = emptyList(),
                    failed = emptyList()
                )
                onResult(emptySummary, t.message ?: strings.tagSaveErrorVerify)
            }
        }
    }

    fun undoLastMetadataWrite(
        onResult: (Boolean, Map<Long, com.dentarune.player.data.metadata.TrackTags>, String) -> Unit
    ) {
        val snapshot = _uiState.value.lastMetadataUndoSnapshot ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingMetadata = true) }
            val strings = currentStrings()
            var playbackPauseState: PlaybackWritePauseState? = null
            var playbackHandled = false
            try {
                val affectedTracks = snapshot.entries.map { it.track }
                playbackPauseState = pauseIfPlayingTracks(affectedTracks)
                val restoredMap = LinkedHashMap<Long, com.dentarune.player.data.metadata.TrackTags>()
                val restoredTracks = ArrayList<AudioTrack>()

                for (entry in snapshot.entries) {
                    val res = repository.tagEngine.restoreUndoEntry(entry)
                    if (res is com.dentarune.player.data.metadata.WriteResult.Success) {
                        restoredMap[entry.track.id] = res.updatedTags
                        restoredTracks.add(entry.track)
                    }
                }

                playbackHandled = true
                if (restoredTracks.isNotEmpty()) {
                    handlePostMetadataSaveSuccess(restoredTracks, playbackPauseState)
                } else {
                    resumePlaybackIfPaused(playbackPauseState)
                }

                _uiState.update { state ->
                    val updatedTarget = (state.activeTagEditorTarget as? com.dentarune.player.data.metadata.TagEditorTarget.AlbumTracksList)?.let { listTarget ->
                        val refreshed = resolveTracksByIds(listTarget.tracks.map { it.id }, fallback = listTarget.tracks)
                        listTarget.copy(tracks = refreshed)
                    } ?: state.activeTagEditorTarget

                    state.copy(
                        isSavingMetadata = false,
                        activeTagEditorTarget = updatedTarget,
                        recentlySavedMetadataTrackIds = state.recentlySavedMetadataTrackIds - restoredMap.keys,
                        lastMetadataUndoSnapshot = null
                    )
                }
                onResult(restoredMap.isNotEmpty(), restoredMap, strings.tagUndoSuccessToast)
            } catch (t: Throwable) {
                if (!playbackHandled) {
                    resumePlaybackIfPaused(playbackPauseState)
                }
                _uiState.update { it.copy(isSavingMetadata = false) }
                onResult(false, emptyMap(), t.message ?: strings.tagSaveErrorVerify)
            }
        }
    }

    private data class PlaybackWritePauseState(
        val wasPlaying: Boolean,
        val positionMs: Long,
        val trackId: Long
    )

    private fun pauseIfPlayingTracks(affectedTracks: List<AudioTrack>): PlaybackWritePauseState? {
        val playingTrack = _playbackState.value.currentTrack ?: return null
        if (affectedTracks.none { it.id == playingTrack.id }) return null
        val player = mediaController ?: return null
        val wasPlaying = player.isPlaying
        val pos = player.currentPosition.coerceAtLeast(0L)
        if (wasPlaying) {
            player.pause()
        }
        return PlaybackWritePauseState(
            wasPlaying = wasPlaying,
            positionMs = pos,
            trackId = playingTrack.id
        )
    }

    private fun resumePlaybackIfPaused(pauseState: PlaybackWritePauseState?) {
        if (pauseState == null) return
        val player = mediaController ?: return
        if (pauseState.wasPlaying) {
            player.seekTo(pauseState.positionMs)
            player.play()
        }
    }

    private fun resolveTracksByIds(trackIds: List<Long>, fallback: List<AudioTrack>): List<AudioTrack> {
        val byId = allRawTracks.associateBy { it.id }
        val fallbackById = fallback.associateBy { it.id }
        return trackIds.mapNotNull { id -> byId[id] ?: fallbackById[id] }
    }

    private suspend fun handlePostMetadataSaveSuccess(
        affectedTracks: List<AudioTrack>,
        pauseState: PlaybackWritePauseState? = null
    ) {
        val affectedUris = affectedTracks.mapNotNull { tr ->
            if (tr.filePath.isNotBlank()) tr.filePath else null
        }.toTypedArray()
        if (affectedUris.isNotEmpty()) {
            android.media.MediaScannerConnection.scanFile(
                getApplication(),
                affectedUris,
                null,
                null
            )
        }

        val freshTagsByTrackId = withContext(Dispatchers.IO) {
            affectedTracks.associate { track ->
                val f = java.io.File(track.filePath)
                val tags = if (f.exists()) {
                    repository.tagEngine.readFromFile(f)
                } else {
                    repository.tagEngine.read(Uri.parse(track.contentUri))
                }
                repository.tagEngine.putCachedTags(track.id, track.filePath, track.dateAddedSec, tags)
                track.id to tags
            }
        }

        val imageLoader = coil.Coil.imageLoader(getApplication())
        imageLoader.memoryCache?.clear()
        imageLoader.diskCache?.clear()

        val mediaStoreTracks = repository.getTracks(_uiState.value.minTrackDurationSec)
        val baseTracks = if (mediaStoreTracks.isNotEmpty()) mediaStoreTracks else allRawTracks

        val updatedRawTracks = baseTracks.map { tr ->
            val fresh = freshTagsByTrackId[tr.id] ?: return@map tr
            val newTitle = fresh.title?.trim()?.takeIf { it.isNotEmpty() } ?: tr.title
            val newArtist = fresh.artist?.trim()?.takeIf { it.isNotEmpty() } ?: tr.artist
            val newAlbum = fresh.album?.trim().orEmpty()
            val newYear = fresh.year ?: 0
            val newTrackNum = fresh.trackNumber ?: 0
            val newTrackTotal = fresh.trackTotal ?: 0
            val newAlbumId = computeCanonicalAlbumId(newAlbum)
            tr.copy(
                title = newTitle,
                artist = newArtist,
                album = newAlbum,
                albumId = newAlbumId,
                year = newYear,
                trackNumber = newTrackNum,
                tagTrackNumber = newTrackNum,
                tagTrackTotal = newTrackTotal
            )
        }

        allRawTracks = updatedRawTracks
        repository.saveTracksToCache(updatedRawTracks)
        val allFolders = repository.groupFolders(updatedRawTracks)
        val allPaths = allFolders.map { it.path }.toSet()
        val included = repository.getIncludedFolderPaths(allPaths)
        applyFolderFilterAndRebuild(updatedRawTracks, allFolders, included)

        val playingTrack = _playbackState.value.currentTrack
        if (playingTrack != null && freshTagsByTrackId.containsKey(playingTrack.id)) {
            val updatedTrack = updatedRawTracks.find { it.id == playingTrack.id } ?: playingTrack
            val player = mediaController
            if (player != null) {
                val mediaMetadata = MediaMetadata.Builder()
                    .setTitle(updatedTrack.displayTitle)
                    .setArtist(updatedTrack.displayArtist)
                    .setAlbumTitle(updatedTrack.displayAlbum)
                    .setArtworkUri(updatedTrack.albumArtUri?.let { Uri.parse(it) })
                    .build()
                player.playlistMetadata = mediaMetadata
                if (pauseState != null && pauseState.wasPlaying) {
                    player.seekTo(pauseState.positionMs)
                    player.play()
                }
            }
            _playbackState.update {
                it.copy(currentTrack = updatedTrack)
            }
        }
    }

    private fun mapWriteErrorReason(
        reason: com.dentarune.player.data.metadata.WriteErrorReason,
        strings: com.dentarune.player.ui.i18n.AppStrings
    ): String = when (reason) {
        com.dentarune.player.data.metadata.WriteErrorReason.NO_PERMISSION -> strings.tagSaveErrorNoPermission
        com.dentarune.player.data.metadata.WriteErrorReason.READ_ONLY -> strings.tagSaveErrorReadOnly
        com.dentarune.player.data.metadata.WriteErrorReason.UNSUPPORTED_FORMAT -> strings.tagSaveErrorUnsupported
        com.dentarune.player.data.metadata.WriteErrorReason.INSUFFICIENT_STORAGE -> strings.tagSaveErrorStorage
        com.dentarune.player.data.metadata.WriteErrorReason.DRM_PROTECTED -> strings.tagSaveErrorDrm
        com.dentarune.player.data.metadata.WriteErrorReason.SD_CARD_RESTRICTED -> strings.tagSaveErrorSdCard
        com.dentarune.player.data.metadata.WriteErrorReason.VERIFICATION_FAILED -> strings.tagSaveErrorVerify
        com.dentarune.player.data.metadata.WriteErrorReason.FILE_NOT_FOUND -> strings.tagSaveErrorReadOnly
        com.dentarune.player.data.metadata.WriteErrorReason.IO_ERROR -> strings.tagSaveErrorVerify
    }

    fun maybeShowWelcomeGreetingBanner() {
        if (hasShownWelcomeGreetingInProcess) return
        val profile = _uiState.value.userProfile
        if (!profile.showWelcomeGreeting) return
        hasShownWelcomeGreetingInProcess = true
        val s = currentStrings()
        val displayName = profile.displayName.ifBlank { android.os.Build.MODEL ?: "Listener" }
        postNotification(
            title = s.welcomeGreetingTitle(displayName),
            subtitle = s.welcomeGreetingSubtitle,
            category = NotificationCategory.INFO,
            artworkUri = profile.avatarUri
        )
    }

    fun updateUserDisplayName(name: String) {
        val cleanName = name.trim().take(36)
        if (cleanName.isBlank()) return
        val saved = repository.saveUserProfile(
            _uiState.value.userProfile.copy(displayName = cleanName)
        )
        _uiState.update { it.copy(userProfile = saved) }
        lanManager.updateLocalProfile(saved)
        val s = currentStrings()
        postNotification(
            title = s.profileSavedNotificationTitle,
            subtitle = saved.displayName,
            category = NotificationCategory.INFO,
            artworkUri = saved.avatarUri
        )
    }

    fun updateUserAvatar(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = repository.updateUserAvatarFromUri(uri) ?: return@launch
            withContext(Dispatchers.Main.immediate) {
                _uiState.update { it.copy(userProfile = updated) }
                lanManager.updateLocalProfile(updated)
                val s = currentStrings()
                postNotification(
                    title = s.profileSavedNotificationTitle,
                    subtitle = updated.displayName,
                    category = NotificationCategory.INFO,
                    artworkUri = updated.avatarUri
                )
            }
        }
    }

    fun updateUserAvatarWithBitmap(bitmap: android.graphics.Bitmap) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = repository.saveUserAvatarBitmap(bitmap) ?: return@launch
            withContext(Dispatchers.Main.immediate) {
                _uiState.update { it.copy(userProfile = updated) }
                lanManager.updateLocalProfile(updated)
                val s = currentStrings()
                postNotification(
                    title = s.profileSavedNotificationTitle,
                    subtitle = updated.displayName,
                    category = NotificationCategory.INFO,
                    artworkUri = updated.avatarUri
                )
            }
        }
    }

    fun clearUserAvatar() {
        val updated = repository.clearUserAvatar()
        _uiState.update { it.copy(userProfile = updated) }
        lanManager.updateLocalProfile(updated)
    }

    fun setShowWelcomeGreeting(enabled: Boolean) {
        val updated = repository.saveUserProfile(
            _uiState.value.userProfile.copy(showWelcomeGreeting = enabled)
        )
        _uiState.update { it.copy(userProfile = updated) }
    }

    fun addFriendByIdentifier(identifier: String, optionalName: String = "") {
        val clean = identifier.trim()
        if (clean.isBlank()) return
        val parsed = if (clean.contains("://")) {
            QuickConnectUriCodec.parseUriOrCode(clean, QuickConnectMode.FRIEND)
        } else {
            null
        }
        val targetDeviceId = parsed?.deviceOrReceiverId?.trim()?.ifBlank { clean } ?: clean
        if (isSelfCandidateDeviceId(targetDeviceId)) {
            notifyCannotAddSelfFriend()
            return
        }
        if (parsed != null && parsed.deviceOrReceiverId.isNotBlank()) {
            val friend = FriendEntry(
                displayName = optionalName.trim().ifBlank {
                    parsed.displayName.ifBlank { parsed.deviceOrReceiverId.uppercase(java.util.Locale.ROOT) }
                },
                deviceId = parsed.deviceOrReceiverId.uppercase(java.util.Locale.ROOT)
            )
            val updated = repository.addOrUpdateFriend(friend)
            _uiState.update { it.copy(friends = updated) }
            postNotification(
                title = currentStrings().friendsAddedToast,
                subtitle = friend.displayName,
                category = NotificationCategory.INFO
            )
            return
        }
        val friend = FriendEntry(
            displayName = optionalName.trim().ifBlank { clean.uppercase(java.util.Locale.ROOT) },
            deviceId = clean.uppercase(java.util.Locale.ROOT)
        )
        val updated = repository.addOrUpdateFriend(friend)
        _uiState.update { it.copy(friends = updated) }
        postNotification(
            title = currentStrings().friendsAddedToast,
            subtitle = friend.displayName,
            category = NotificationCategory.INFO
        )
    }

    fun addFriendFromMember(member: LanPeerMember) {
        val discoveredMatch = discoveredLanPeers.value.firstOrNull { peer ->
            (member.deviceId.isNotBlank() && peer.deviceId.equals(member.deviceId, ignoreCase = true)) ||
                peer.ipAddress == member.ipAddress
        }
        val cleanName = member.name.removeSuffix(" ${currentStrings().lanHostSuffix}").trim()
            .ifBlank { discoveredMatch?.displayName ?: member.ipAddress }
        val resolvedDeviceId = member.deviceId.ifBlank { discoveredMatch?.deviceId ?: "" }
        if (resolvedDeviceId.isBlank()) return
        if (isSelfCandidateDeviceId(resolvedDeviceId)) {
            notifyCannotAddSelfFriend()
            return
        }
        val friend = FriendEntry(
            displayName = cleanName,
            deviceId = resolvedDeviceId,
            avatarUri = member.avatarUrl ?: discoveredMatch?.avatarEndpointUrl
        )
        val updated = repository.addOrUpdateFriend(friend)
        _uiState.update { it.copy(friends = updated) }
        postNotification(
            title = currentStrings().friendsAddedToast,
            subtitle = cleanName,
            category = NotificationCategory.INFO,
            artworkUri = friend.avatarUri
        )
    }

    fun addFriendFromPeer(peer: LanDiscoveredPeerOrRoom) {
        if (isSelfCandidateDeviceId(peer.deviceId)) {
            notifyCannotAddSelfFriend()
            return
        }
        val friend = FriendEntry(
            displayName = peer.displayName,
            deviceId = peer.deviceId,
            avatarUri = peer.avatarEndpointUrl
        )
        val updated = repository.addOrUpdateFriend(friend)
        _uiState.update { it.copy(friends = updated) }
        postNotification(
            title = currentStrings().friendsAddedToast,
            subtitle = peer.displayName,
            category = NotificationCategory.INFO,
            artworkUri = peer.avatarEndpointUrl
        )
    }

    fun removeFriend(friendId: String) {
        val updated = repository.removeFriend(friendId)
        _uiState.update { it.copy(friends = updated) }
    }

    fun listenTogetherWithFriend(peer: LanDiscoveredPeerOrRoom) {
        viewModelScope.launch {
            if (peer.isHostingRoom) {
                if (peer.roomVisibility == LanRoomVisibility.OPEN && peer.roomCode.isNotBlank()) {
                    joinLanRoom(peer.roomCode, peer.ipAddress)
                    return@launch
                }
                when (val result = lanManager.requestFriendJoinRoom(peer)) {
                    is LanFriendJoinResult.Approved -> {
                        joinLanRoom(result.roomCode, result.hostIp)
                    }
                    is LanFriendJoinResult.Denied -> {
                        val s = currentStrings()
                        postNotification(
                            title = s.lanFriendJoinDeniedTitle,
                            subtitle = s.lanFriendJoinDeniedSubtitle,
                            category = NotificationCategory.LAN
                        )
                    }
                    is LanFriendJoinResult.Failed -> {
                        val s = currentStrings()
                        postNotification(
                            title = s.lanFriendJoinDeniedTitle,
                            subtitle = s.lanFriendJoinDeniedSubtitle,
                            category = NotificationCategory.LAN
                        )
                    }
                }
            } else {
                val activeState = lanSessionState.value
                val roomCode = if (activeState.mode == LanSessionMode.HOSTING && activeState.roomCode.isNotBlank()) {
                    activeState.roomCode
                } else {
                    startLanHost(
                        permissionMode = LanPermissionMode.EVERYONE,
                        includeLocalQueue = _playbackState.value.queue.isNotEmpty(),
                        visibility = LanRoomVisibility.OPEN
                    )
                    lanSessionState.value.roomCode
                }
                if (roomCode.isNotBlank()) {
                    val sent = lanManager.sendLanInviteToPeer(peer, roomCode)
                    if (sent) {
                        val s = currentStrings()
                        postNotification(
                            title = s.lanInviteSentTitle,
                            subtitle = peer.displayName,
                            category = NotificationCategory.LAN,
                            artworkUri = peer.avatarEndpointUrl
                        )
                    }
                }
            }
        }
    }

    private fun handleGoogleDriveAuthResult(result: Result<GoogleDriveAccountState>) {
        val s = currentStrings()
        result.onSuccess { account ->
            val currentProfile = _uiState.value.userProfile
            val nextDisplayName = if (currentProfile.displayName.isBlank() && !account.displayName.isNullOrBlank()) {
                account.displayName
            } else {
                currentProfile.displayName
            }
            val savedProfile = repository.saveUserProfile(
                currentProfile.copy(
                    displayName = nextDisplayName,
                    googleDisplayName = account.displayName ?: currentProfile.googleDisplayName,
                    googleAvatarUrl = account.avatarUrl ?: currentProfile.googleAvatarUrl
                )
            )
            _uiState.update { it.copy(userProfile = savedProfile) }
            lanManager.updateLocalProfile(savedProfile)
            postNotification(
                title = s.driveConnectedStatusTitle,
                subtitle = account.email ?: account.displayName,
                category = NotificationCategory.INFO,
                artworkUri = savedProfile.avatarUri ?: account.avatarUrl
            )
        }.onFailure { err ->
            postNotification(
                title = s.driveAuthFailedTitle,
                subtitle = err.message,
                category = NotificationCategory.INFO
            )
        }
    }

    fun signInGoogleDriveWithTokenOrCode(rawInput: String) {
        viewModelScope.launch {
            val result = driveSyncManager.signInWithTokenOrCodeInput(rawInput)
            handleGoogleDriveAuthResult(result)
        }
    }

    fun updateUserGoogleAccount(displayName: String? = null, avatarUrl: String? = null) {
        val currentProfile = _uiState.value.userProfile
        val savedProfile = repository.saveUserProfile(
            currentProfile.copy(
                googleDisplayName = displayName,
                googleAvatarUrl = avatarUrl
            )
        )
        _uiState.update { it.copy(userProfile = savedProfile) }
        lanManager.updateLocalProfile(savedProfile)
    }

    fun signOutGoogleDrive() {
        driveSyncManager.signOut()
        updateUserGoogleAccount(displayName = null, avatarUrl = null)
        postNotification(
            title = currentStrings().driveSignedOutTitle,
            category = NotificationCategory.INFO
        )
    }

    fun toggleAlbumForDriveSync(albumId: Long) {
        driveSyncManager.toggleAlbumSelectedForSync(albumId)
    }

    fun setAllAlbumsForDriveSync(albumIds: Collection<Long>, selected: Boolean) {
        driveSyncManager.setAllAlbumsSelectedForSync(albumIds, selected)
    }

    fun syncSelectedAlbumsToGoogleDrive() {
        viewModelScope.launch {
            val st = _uiState.value
            val selectedIds = driveSelectedAlbumIds.value
            val selectedAlbums = st.albums.filter { it.id in selectedIds }
            val result = driveSyncManager.syncSelectedAlbums(
                selectedAlbums = selectedAlbums,
                allTracks = allRawTracks.ifEmpty { st.tracks }
            )
            val s = currentStrings()
            result.onSuccess { summary ->
                postNotification(
                    title = s.driveSyncCompletedSummary(
                        uploaded = summary.uploadedCount,
                        skipped = summary.skippedCount,
                        failed = summary.failedCount
                    ),
                    category = NotificationCategory.INFO
                )
            }.onFailure { err ->
                postNotification(
                    title = s.driveSyncFailedTitle,
                    subtitle = err.localizedMessage,
                    category = NotificationCategory.INFO
                )
            }
        }
    }

    fun refreshGoogleDriveCloudLibrary() {
        viewModelScope.launch {
            val result = driveSyncManager.refreshCloudLibrary()
            result.onFailure { err ->
                postNotification(
                    title = currentStrings().driveSyncFailedTitle,
                    subtitle = err.localizedMessage,
                    category = NotificationCategory.INFO
                )
            }
        }
    }

    fun downloadGoogleDriveTrack(remoteFile: GoogleDriveRemoteFile) {
        downloadGoogleDriveFilesInternal(listOf(remoteFile), subtitleHint = remoteFile.name)
    }

    fun downloadGoogleDriveFolder(remoteFolder: GoogleDriveRemoteFolder) {
        if (remoteFolder.files.isEmpty()) return
        downloadGoogleDriveFilesInternal(remoteFolder.files, subtitleHint = remoteFolder.name)
    }

    private fun downloadGoogleDriveFilesInternal(
        files: List<GoogleDriveRemoteFile>,
        subtitleHint: String
    ) {
        viewModelScope.launch {
            val preferredSafUri = _uiState.value.lanDownloadFolderUri ?: repository.getLanDownloadFolderUri()
            val result = driveSyncManager.downloadRemoteFiles(
                files = files,
                preferredSafTreeUri = preferredSafUri
            )
            val s = currentStrings()
            result.onSuccess { downloadedList ->
                val pathsToScan = downloadedList.mapNotNull { it.filePath?.takeIf { p -> p.isNotBlank() } }
                if (pathsToScan.isNotEmpty()) {
                    val latch = kotlinx.coroutines.CompletableDeferred<Unit>()
                    var remaining = pathsToScan.size
                    runCatching {
                        MediaScannerConnection.scanFile(
                            getApplication(),
                            pathsToScan.toTypedArray(),
                            null
                        ) { _, _ ->
                            synchronized(latch) {
                                remaining--
                                if (remaining <= 0) {
                                    latch.complete(Unit)
                                }
                            }
                        }
                    }.onFailure {
                        latch.complete(Unit)
                    }
                    kotlinx.coroutines.withTimeoutOrNull(3_500L) { latch.await() }
                }

                val downloadedFolderPaths = downloadedList.mapNotNullTo(HashSet()) {
                    it.folderPath?.takeIf { fp -> fp.isNotBlank() }
                }
                if (downloadedFolderPaths.isNotEmpty()) {
                    val currentAllFolderPaths = _uiState.value.allFolders.mapTo(HashSet()) { it.path } + downloadedFolderPaths
                    val updatedIncluded = repository.getIncludedFolderPaths(currentAllFolderPaths) + downloadedFolderPaths
                    repository.setIncludedFolderPaths(updatedIncluded)
                }

                loadLibrary()
                postNotification(
                    title = s.driveDownloadCompletedTitle,
                    subtitle = subtitleHint,
                    category = NotificationCategory.INFO
                )
            }.onFailure { err ->
                postNotification(
                    title = s.driveDownloadFailedTitle,
                    subtitle = err.localizedMessage ?: subtitleHint,
                    category = NotificationCategory.INFO
                )
            }
        }
    }

    fun setShowNetworkModeChooserDialog(show: Boolean) {
        _uiState.update { it.copy(showNetworkModeChooserDialog = show) }
    }

    fun setShowCastSheet(show: Boolean) {
        if (show) {
            castManager.startDiscovery()
        }
        _uiState.update {
            it.copy(
                showCastSheet = show,
                showNetworkModeChooserDialog = if (show) false else it.showNetworkModeChooserDialog
            )
        }
    }

    fun refreshCastReceivers() {
        castManager.refreshDiscovery()
    }

    fun canOneClickCastToReceiver(receiver: CastReceiverDevice): Boolean {
        return castManager.canOneClickCast(receiver)
    }

    fun connectCastOneClick(receiver: CastReceiverDevice) {
        val profile = _uiState.value.userProfile
        val hostName = profile.displayName.ifBlank { profile.googleDisplayName.orEmpty().ifBlank { "Dentarune Host" } }
        castManager.connectOneClick(
            receiver = receiver,
            hostDeviceId = profile.deviceId,
            hostName = hostName,
            onConnected = { connected ->
                postNotification(
                    title = currentStrings().notifCastStartedTitle(connected.receiverName),
                    category = NotificationCategory.LAN
                )
            },
            onError = { reason ->
                postNotification(
                    title = currentStrings().notifCastFailedTitle(reason),
                    category = NotificationCategory.LAN
                )
            }
        )
    }

    fun connectCastByCode(codeInput: String) {
        val profile = _uiState.value.userProfile
        val hostName = profile.displayName.ifBlank { profile.googleDisplayName.orEmpty().ifBlank { "Dentarune Host" } }
        castManager.connectByCode(
            rawCodeInput = codeInput,
            hostDeviceId = profile.deviceId,
            hostName = hostName,
            onConnected = { connected ->
                postNotification(
                    title = currentStrings().notifCastStartedTitle(connected.receiverName),
                    category = NotificationCategory.LAN
                )
            },
            onError = { reason ->
                postNotification(
                    title = currentStrings().notifCastFailedTitle(reason),
                    category = NotificationCategory.LAN
                )
            }
        )
    }

    fun setCastVolume(volume: Float) {
        castManager.setCastVolume(volume)
    }

    fun leaveCastSession() {
        val wasActive = castSessionState.value.isActive
        castManager.stopCastSession()
        mediaController?.pause()
        mediaController?.volume = 1.0f
        effectiveLocalPlayerVolume = 1.0f
        _playbackState.update { it.copy(isPlaying = false) }
        if (wasActive) {
            postNotification(
                title = currentStrings().notifCastStoppedTitle,
                category = NotificationCategory.LAN
            )
        }
    }

    @VisibleForTesting
    fun startPlaySessionForTest(track: AudioTrack, durationMs: Long = track.durationMs, listenedMs: Long = 0L) {
        startNewPlaySession(track = track, durationMs = durationMs, isPlayingNow = true)
        activeSessionListenedMs = listenedMs
        lastPlayStartElapsedMs = SystemClock.elapsedRealtime()
        _playbackState.update {
            it.copy(
                currentTrack = track,
                durationMs = durationMs,
                isPlaying = true
            )
        }
    }

    companion object {
        @Volatile
        private var hasShownWelcomeGreetingInProcess: Boolean = false

        @VisibleForTesting
        fun resetWelcomeGreetingForTest() {
            hasShownWelcomeGreetingInProcess = false
        }
    }
}
