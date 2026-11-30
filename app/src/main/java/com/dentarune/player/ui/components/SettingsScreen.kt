package com.dentarune.player.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.dentarune.player.data.cloud.DriveDownloadProgress
import com.dentarune.player.data.cloud.GoogleDriveAccountState
import com.dentarune.player.data.cloud.GoogleDriveRemoteFile
import com.dentarune.player.data.cloud.GoogleDriveRemoteFolder
import com.dentarune.player.data.cloud.GoogleDriveSyncManager
import com.dentarune.player.data.cloud.GoogleDriveSyncProgress
import com.dentarune.player.data.lyrics.LyricsProfileComparisonReport
import com.dentarune.player.data.lyrics.LyricsSearchTraceLogger
import com.dentarune.player.data.lyrics.LyricsTraceEntry
import com.dentarune.player.data.model.Album
import com.dentarune.player.data.model.AppThemeMode
import com.dentarune.player.data.model.AudioFolder
import com.dentarune.player.data.model.FriendEntry
import com.dentarune.player.data.model.GlowThemeMode
import com.dentarune.player.data.model.LyricsDownloadSummary
import com.dentarune.player.data.model.SortScheme
import com.dentarune.player.data.model.UserProfile
import com.dentarune.player.data.model.VolumeNormalizationPreset
import com.dentarune.player.navigation.SettingsScrollTarget
import com.dentarune.player.ui.i18n.AppLanguage
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.i18n.stringsForLanguage
import androidx.compose.runtime.saveable.rememberSaveable
import com.dentarune.player.ui.theme.AmoledBlack
import com.dentarune.player.ui.theme.AmoledTextPrimary
import com.dentarune.player.ui.theme.AmoledTextSecondary
import com.dentarune.player.ui.theme.AmoledTextTertiary
import com.dentarune.player.ui.theme.AppTheme
import com.dentarune.player.ui.theme.CustomThemeHsvSessionStore
import com.dentarune.player.ui.theme.CustomThemeHsvState
import com.dentarune.player.ui.theme.computeCoverThemeGradient
import com.dentarune.player.ui.theme.coverBrightnessMultiplierToPercent
import com.dentarune.player.ui.theme.coverBrightnessPercentToMultiplier
import com.dentarune.player.ui.theme.customHsvToArgb
import com.dentarune.player.ui.theme.syncCustomHsvWithExternalArgb
import com.dentarune.player.ui.viewmodel.DetailOpenMode
import com.dentarune.player.ui.viewmodel.MainTab
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.verticalScroll
import com.dentarune.player.ui.layout.LANDSCAPE_SIDEBAR_END_PADDING
import com.dentarune.player.ui.layout.LANDSCAPE_SIDEBAR_START_PADDING
import com.dentarune.player.ui.layout.LocalLayoutProfile
import com.dentarune.player.ui.layout.WindowWidthClass
import com.dentarune.player.ui.layout.calculateLandscapeMiniPillWidth
import java.util.Locale
import kotlinx.coroutines.delay

import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.ui.platform.LocalUriHandler

const val SETTINGS_ITEM_KEY_LISTEN_TOGETHER = "settings_listen_together_section"
const val SETTINGS_ITEM_KEY_LYRICS_DOWNLOAD = "settings_lyrics_download_section"

private fun onAccentContrastColor(background: Color): Color =
    if (com.dentarune.player.ui.theme.calculateWcagContrast(Color.Black, background) >= 4.5) {
        Color.Black
    } else {
        Color.White
    }

private enum class SettingsCategory {
    PROFILE,
    THEME,
    INTERFACE,
    PLAYBACK,
    FOLDERS,
    GOOGLE_DRIVE,
    LISTEN_TOGETHER,
    LYRICS_AND_DATA,
    LANGUAGE
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    allFolders: List<AudioFolder>,
    includedFolderPaths: Set<String>,
    detailOpenMode: DetailOpenMode,
    minTrackDurationSec: Int,
    appLanguage: AppLanguage,
    sortScheme: SortScheme,
    tabOrder: List<MainTab> = MainTab.entries,
    appThemeMode: AppThemeMode = AppThemeMode.DARK_CONTRAST,
    playerCoverBrightness: Float = 1.0f,
    onChangePlayerCoverBrightness: (Float) -> Unit = {},
    coverGlowIntensity: Float = 0.80f,
    onChangeCoverGlowIntensity: (Float) -> Unit = {},
    glowThemeMode: GlowThemeMode,
    customThemeColorArgb: Int = 0xFF9D4EDD.toInt(),
    customThemeBrightness: Float = 1.0f,
    crossfadeSec: Int,
    volumeNormalizationEnabled: Boolean = false,
    volumeNormalizationPreset: VolumeNormalizationPreset = VolumeNormalizationPreset.NORMAL,
    onToggleVolumeNormalization: (Boolean) -> Unit = {},
    onSelectVolumeNormalizationPreset: (VolumeNormalizationPreset) -> Unit = {},
    offlineLyricsCachedCount: Int,
    offlineLyricsCacheSizeBytes: Long = 0L,
    negativeLyricsCachedCount: Int = 0,
    failedLyricsCount: Int = 0,
    abandonedLyricsCount: Int = 0,
    userPinnedLyricsCount: Int = 0,
    autoDownloadNewLyrics: Boolean = false,
    autoDownloadLyricsWifiOnly: Boolean = true,
    autoDownloadChargingIdleOnly: Boolean = true,
    totalTracksCount: Int,
    isPreloadingLyrics: Boolean,
    isPreloadWaitingForNetwork: Boolean = false,
    isPreloadWaitingForWifi: Boolean = false,
    lyricsPreloadLoaded: Int,
    lyricsPreloadTotal: Int,
    lyricsPreloadSaved: Int = 0,
    lyricsPreloadNotFound: Int = 0,
    lyricsPreloadFailed: Int = 0,
    lastLyricsDownloadSummary: LyricsDownloadSummary? = null,
    isRunningProfileComparison: Boolean = false,
    profileComparisonReport: LyricsProfileComparisonReport? = null,
    onRunProfileComparison: () -> Unit = {},
    onClearLyricsSearchLog: () -> Unit = {},
    lanCacheBytes: Long,
    freeSpaceBytes: Long,
    lanMaxCacheLimitBytes: Long = -1L,
    lanAvailableMaxCacheBytes: Long = 500L * 1024L * 1024L,
    glowColor: Color,
    onSelectLanguage: (AppLanguage) -> Unit,
    onUpdateSortScheme: (SortScheme) -> Unit,
    onUpdateTabOrder: (List<MainTab>) -> Unit = {},
    onSelectAppThemeMode: (AppThemeMode) -> Unit = {},
    onSelectGlowTheme: (GlowThemeMode) -> Unit,
    onPreviewCustomTheme: (Int, Float) -> Unit = { _, _ -> },
    onCommitCustomTheme: (Int, Float) -> Unit = { _, _ -> },
    onCrossfadeChange: (Int) -> Unit,
    onPreloadAllLyrics: () -> Unit,
    onRetryNotFoundLyrics: () -> Unit = {},
    onRetryFailedLyrics: () -> Unit = {},
    onRetryAbandonedLyrics: () -> Unit = {},
    onCancelPreloadLyrics: () -> Unit = {},
    hasAskedNotificationPermission: Boolean = false,
    onNotificationPermissionAsked: () -> Unit = {},
    onClearOfflineLyricsCache: () -> Unit,
    onToggleAutoDownloadNewLyrics: (Boolean) -> Unit = {},
    onToggleAutoDownloadWifiOnly: (Boolean) -> Unit = {},
    onToggleAutoDownloadChargingIdleOnly: (Boolean) -> Unit = {},
    onUpdateLanMaxCacheLimitBytes: (Long) -> Unit = {},
    onClearLanCache: () -> Unit,
    lanAutoApproveTrackSend: Boolean = false,
    onToggleLanAutoApproveTrackSend: (Boolean) -> Unit = {},
    lanDownloadFolderUri: String? = null,
    onPickLanDownloadFolder: () -> Unit = {},
    onOpenListeningStats: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onSelectAllFolders: () -> Unit,
    onDeselectAllFolders: () -> Unit,
    onSelectDetailOpenMode: (DetailOpenMode) -> Unit,
    onMinDurationChange: (Int) -> Unit,
    respectSystemFontScale: Boolean = false,
    onToggleRespectSystemFontScale: (Boolean) -> Unit = {},
    onlineMetadataLookupEnabled: Boolean = true,
    onToggleOnlineMetadataLookupEnabled: (Boolean) -> Unit = {},
    userProfile: UserProfile = UserProfile(),
    friends: List<FriendEntry> = emptyList(),
    onUpdateDisplayName: (String) -> Unit = {},
    onAvatarUriSelected: (Uri) -> Unit = {},
    onAvatarBitmapCropped: (android.graphics.Bitmap) -> Unit = {},
    onClearUserAvatar: () -> Unit = {},
    onToggleWelcomeGreeting: (Boolean) -> Unit = {},
    onAddFriendByIdentifier: (identifier: String, optionalName: String) -> Unit = { _, _ -> },
    onRemoveFriend: (String) -> Unit = {},
    onQuickConnectPayload: (QuickConnectPayload) -> Unit = {},
    onEnsureQuickConnectServerActive: () -> Unit = {},
    albums: List<Album> = emptyList(),
    driveAccountState: GoogleDriveAccountState = GoogleDriveAccountState(),
    driveSelectedAlbumIds: Set<Long> = emptySet(),
    driveSyncProgress: GoogleDriveSyncProgress = GoogleDriveSyncProgress(),
    driveCloudFolders: List<GoogleDriveRemoteFolder> = emptyList(),
    driveDownloadProgress: DriveDownloadProgress = DriveDownloadProgress(),
    driveIsRefreshingCloud: Boolean = false,
    onSignInDriveWithTokenOrCode: (String) -> Unit = {},
    onSignOutDrive: () -> Unit = {},
    onToggleDriveAlbumSelected: (Long) -> Unit = {},
    onSetAllDriveAlbumsSelected: (Collection<Long>, Boolean) -> Unit = { _, _ -> },
    onSyncDriveSelectedAlbums: () -> Unit = {},
    onRefreshDriveCloudLibrary: () -> Unit = {},
    onDownloadDriveTrack: (GoogleDriveRemoteFile) -> Unit = {},
    onDownloadDriveFolder: (GoogleDriveRemoteFolder) -> Unit = {},
    settingsScrollTarget: SettingsScrollTarget? = null,
    onClearSettingsScrollTarget: () -> Unit = {},
    onBack: () -> Unit,
    hasActiveTrack: Boolean = false,
    miniPlayerSlotHeight: Dp = 68.dp,
    modifier: Modifier = Modifier
) {

    var mobileOpenedCategory by rememberSaveable { mutableStateOf<SettingsCategory?>(null) }

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val cardBg = palette.card
    val cardBorder = palette.border
    val settingsListState = rememberLazyListState()
    var highlightLyricsSection by remember { mutableStateOf(false) }
    var highlightLanSection by remember { mutableStateOf(false) }
    var showLyricsSearchLogDialog by remember { mutableStateOf(false) }
    var showOnlineDataSourcesDialog by remember { mutableStateOf(false) }
    val traceEntries by LyricsSearchTraceLogger.entries.collectAsState()

    val layoutProfile = LocalLayoutProfile.current
    val useTwoPane = layoutProfile.isLandscape || layoutProfile.widthClass != WindowWidthClass.COMPACT
    BackHandler {
        if (!useTwoPane && mobileOpenedCategory != null) {
            mobileOpenedCategory = null
        } else {
            onBack()
        }
    }
    var selectedCategory by rememberSaveable { mutableStateOf(SettingsCategory.PROFILE) }
    val detailListState = rememberLazyListState()
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LaunchedEffect(settingsScrollTarget) {
        when (settingsScrollTarget) {
            SettingsScrollTarget.LYRICS_DOWNLOAD -> {
                onClearSettingsScrollTarget()
                selectedCategory = SettingsCategory.LYRICS_AND_DATA
                if (!useTwoPane) mobileOpenedCategory = SettingsCategory.LYRICS_AND_DATA
                highlightLyricsSection = true
                runCatching {
                    detailListState.animateScrollToItem(index = 0)
                }
                delay(1350L)
                highlightLyricsSection = false
            }
            SettingsScrollTarget.LISTEN_TOGETHER -> {
                onClearSettingsScrollTarget()
                selectedCategory = SettingsCategory.LISTEN_TOGETHER
                if (!useTwoPane) mobileOpenedCategory = SettingsCategory.LISTEN_TOGETHER
                highlightLanSection = true
                runCatching {
                    detailListState.animateScrollToItem(index = 0)
                }
                delay(1350L)
                highlightLanSection = false
            }
            null -> Unit
        }
    }

    var showNotificationRationaleDialog by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->

        onPreloadAllLyrics()
    }

    val handleStartPreloadLyrics = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted && !hasAskedNotificationPermission) {
                showNotificationRationaleDialog = true
            } else {
                onPreloadAllLyrics()
            }
        } else {
            onPreloadAllLyrics()
        }
    }

    if (showNotificationRationaleDialog) {
        AlertDialog(
            onDismissRequest = {
                showNotificationRationaleDialog = false
                onNotificationPermissionAsked()
                onPreloadAllLyrics()
            },
            modifier = Modifier.widthIn(max = 640.dp),
            containerColor = palette.card,
            titleContentColor = palette.textPrimary,
            textContentColor = AmoledTextPrimary,
            title = {
                Text(
                    text = strings.notificationPermissionRationaleTitle,
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = strings.notificationPermissionRationaleMessage,
                    color = AmoledTextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotificationRationaleDialog = false
                        onNotificationPermissionAsked()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onPreloadAllLyrics()
                        }
                    },
                    modifier = Modifier.testTag("allow_lyrics_notif_permission_button")
                ) {
                    Text(
                        text = strings.notificationPermissionAllowButton,
                        color = palette.readableAccent(glowColor, forText = true),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNotificationRationaleDialog = false
                        onNotificationPermissionAsked()
                        onPreloadAllLyrics()
                    },
                    modifier = Modifier.testTag("skip_lyrics_notif_permission_button")
                ) {
                    Text(
                        text = strings.notificationPermissionSkipButton,
                        color = AmoledTextSecondary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .then(
                    if (useTwoPane) {
                        Modifier
                            .fillMaxSize()
                            .safeHorizontalSystemPadding(minStart = 0.dp, minEnd = 0.dp)
                    } else {
                        Modifier
                            .fillMaxHeight()
                            .widthIn(max = 720.dp)
                    }
                )
                .safeTopBarPadding(minTop = if (useTwoPane) 8.dp else 10.dp)
        ) {
            val railStartPadding = if (layoutProfile.isLandscape) LANDSCAPE_SIDEBAR_START_PADDING else 16.dp

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = railStartPadding,
                        end = 16.dp,
                        top = if (useTwoPane) 8.dp else 12.dp,
                        bottom = if (useTwoPane) 8.dp else 12.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(palette.cardElevated)
                        .border(1.dp, palette.border, CircleShape)
                        .bounceClick {
                        if (!useTwoPane && mobileOpenedCategory != null) {
                            mobileOpenedCategory = null
                        } else {
                            onBack()
                        }
                    }
                    .testTag("settings_back_button"),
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

                val activeMobileCat = if (!useTwoPane) mobileOpenedCategory else null
                val headerTitle = when (activeMobileCat) {
                    SettingsCategory.PROFILE -> strings.catProfileAndFriends
                    SettingsCategory.THEME -> strings.themeSectionTitle
                    SettingsCategory.INTERFACE -> strings.catInterface
                    SettingsCategory.PLAYBACK -> strings.playbackSectionTitle
                    SettingsCategory.FOLDERS -> strings.musicFoldersLabel
                    SettingsCategory.GOOGLE_DRIVE -> strings.catGoogleDrive
                    SettingsCategory.LISTEN_TOGETHER -> strings.catListenTogether
                    SettingsCategory.LYRICS_AND_DATA -> strings.catLyricsData
                    SettingsCategory.LANGUAGE -> strings.catLanguage
                    null -> strings.settingsTitle
                }
                val headerSubtitle = if (activeMobileCat != null) {
                    strings.settingsTitle
                } else if (!useTwoPane) {
                    strings.settingsCategoriesSubtitle
                } else {
                    strings.settingsSubtitle
                }
                Column {
                    Text(
                        text = headerTitle,
                        color = AmoledTextPrimary,
                        fontSize = if (useTwoPane) 22.sp else 24.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = headerSubtitle,
                        color = AmoledTextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            if (useTwoPane) {
                val railWidth = if (layoutProfile.isLandscape) {
                    calculateLandscapeMiniPillWidth(layoutProfile.screenWidthDp)
                } else {
                    240.dp
                }
                val railEndSpacing = if (layoutProfile.isLandscape) LANDSCAPE_SIDEBAR_END_PADDING else 16.dp
                val categoryEntries = listOf(
                    Triple(SettingsCategory.PROFILE, Icons.Default.Person, strings.catProfileAndFriends),
                    Triple(SettingsCategory.THEME, Icons.Default.Palette, strings.themeSectionTitle),
                    Triple(SettingsCategory.INTERFACE, Icons.Default.Layers, strings.catInterface),
                    Triple(SettingsCategory.PLAYBACK, Icons.Default.GraphicEq, strings.playbackSectionTitle),
                    Triple(
                        SettingsCategory.FOLDERS,
                        Icons.Default.Folder,
                        "${strings.musicFoldersLabel} (${includedFolderPaths.size}/${allFolders.size})"
                    ),
                    Triple(SettingsCategory.GOOGLE_DRIVE, Icons.Default.CloudSync, strings.catGoogleDrive),
                    Triple(SettingsCategory.LISTEN_TOGETHER, Icons.Default.WifiTethering, strings.catListenTogether),
                    Triple(SettingsCategory.LYRICS_AND_DATA, Icons.Default.Lyrics, strings.catLyricsData),
                    Triple(SettingsCategory.LANGUAGE, Icons.Default.Language, strings.catLanguage)
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = railStartPadding, end = 16.dp)
                ) {

                    val railScrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .width(railWidth)
                            .fillMaxHeight()
                            .verticalFadingEdge(railScrollState)
                            .verticalScroll(railScrollState)
                            .padding(top = 6.dp)
                            .testTag("settings_category_rail"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            glowColor.copy(alpha = if (palette.isLight) 0.16f else 0.24f),
                                            palette.cardElevated
                                        )
                                    )
                                )
                                .border(1.dp, glowColor.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                                .bounceClick(onClick = onOpenListeningStats)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .testTag("settings_open_stats_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(glowColor.copy(alpha = 0.25f))
                                    .border(1.dp, glowColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BarChart,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.openStatisticsButton,
                                    color = palette.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = strings.statsSubtitle,
                                    color = AmoledTextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        categoryEntries.forEach { (category, icon, title) ->
                            val isSelected = selectedCategory == category
                            val isHighlightTarget = (category == SettingsCategory.LYRICS_AND_DATA && highlightLyricsSection) ||
                                (category == SettingsCategory.LISTEN_TOGETHER && highlightLanSection)
                            val rowBg by animateColorAsState(
                                targetValue = when {
                                    isSelected -> glowColor.copy(alpha = if (palette.isLight) 0.14f else 0.20f)
                                    else -> palette.card
                                },
                                animationSpec = tween(200),
                                label = "SettingsRailBg"
                            )
                            val rowBorder by animateColorAsState(
                                targetValue = when {
                                    isSelected || isHighlightTarget -> glowColor
                                    else -> palette.border
                                },
                                animationSpec = tween(200),
                                label = "SettingsRailBorder"
                            )
                            val rowIconTint by animateColorAsState(
                                targetValue = if (isSelected) glowColor else AmoledTextSecondary,
                                animationSpec = tween(200),
                                label = "SettingsRailIconTint"
                            )
                            val rowTextColor by animateColorAsState(
                                targetValue = if (isSelected) palette.textPrimary else AmoledTextSecondary,
                                animationSpec = tween(200),
                                label = "SettingsRailTextColor"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(rowBg)
                                    .border(
                                        width = if (isSelected || isHighlightTarget) 1.5.dp else 1.dp,
                                        color = rowBorder,
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .bounceClick { selectedCategory = category }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("settings_category_${category.name.lowercase(Locale.ROOT)}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = rowIconTint,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = title,
                                    color = rowTextColor,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(
                            modifier = Modifier
                                .navigationBarsPadding()
                                .height(if (hasActiveTrack) miniPlayerSlotHeight + 24.dp else 20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(railEndSpacing))

                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(vertical = 8.dp)
                            .width(1.dp)
                            .background(palette.border.copy(alpha = 0.6f))
                    )

                    Spacer(modifier = Modifier.width(16.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("settings_detail_pane"),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        AnimatedContent(
                            targetState = selectedCategory,
                            transitionSpec = {
                                (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                                    slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 32 })
                                    .togetherWith(fadeOut(tween(140, easing = FastOutSlowInEasing)))
                                    .using(SizeTransform(clip = false))
                            },
                            label = "SettingsCategoryDetail"
                        ) { category ->
                            LazyColumn(
                                state = detailListState,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .widthIn(max = 720.dp)
                                    .verticalFadingEdge(detailListState)
                                    .testTag("settings_lazy_column"),
                                contentPadding = PaddingValues(
                                    top = 6.dp,
                                    bottom = (if (!layoutProfile.isLandscape && hasActiveTrack) miniPlayerSlotHeight + 28.dp else 28.dp) + navBottomPadding
                                ),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                when (category) {
                                    SettingsCategory.PROFILE -> {
                                        item {
                                            SettingsProfileCardContent(
                                                userProfile = userProfile,
                                                friends = friends,
                                                glowColor = glowColor,
                                                cardBg = cardBg,
                                                cardBorder = cardBorder,
                                                onUpdateDisplayName = onUpdateDisplayName,
                                                onAvatarUriSelected = onAvatarUriSelected,
                                                onAvatarBitmapCropped = onAvatarBitmapCropped,
                                                onClearUserAvatar = onClearUserAvatar,
                                                onToggleWelcomeGreeting = onToggleWelcomeGreeting,
                                                onAddFriendByIdentifier = onAddFriendByIdentifier,
                                                onRemoveFriend = onRemoveFriend,
                                                onQuickConnectPayload = onQuickConnectPayload,
                                                onEnsureQuickConnectServerActive = onEnsureQuickConnectServerActive
                                            )
                                        }
                                    }

                                    SettingsCategory.THEME -> {
                                        item {
                                            SettingsThemeCardContent(
                                                appThemeMode = appThemeMode,
                                                playerCoverBrightness = playerCoverBrightness,
                                                coverGlowIntensity = coverGlowIntensity,
                                                glowThemeMode = glowThemeMode,
                                                customThemeColorArgb = customThemeColorArgb,
                                                customThemeBrightness = customThemeBrightness,
                                                glowColor = glowColor,
                                                cardBg = cardBg,
                                                cardBorder = cardBorder,
                                                onSelectAppThemeMode = onSelectAppThemeMode,
                                                onChangePlayerCoverBrightness = onChangePlayerCoverBrightness,
                                                onChangeCoverGlowIntensity = onChangeCoverGlowIntensity,
                                                onSelectGlowTheme = onSelectGlowTheme,
                                                onPreviewCustomTheme = onPreviewCustomTheme,
                                                onCommitCustomTheme = onCommitCustomTheme
                                            )
                                        }
                                    }

                                    SettingsCategory.PLAYBACK -> {
                                        item {
                                            SettingsPlaybackCardContent(
                                                crossfadeSec = crossfadeSec,
                                                minTrackDurationSec = minTrackDurationSec,
                                                volumeNormalizationEnabled = volumeNormalizationEnabled,
                                                volumeNormalizationPreset = volumeNormalizationPreset,
                                                glowColor = glowColor,
                                                cardBg = cardBg,
                                                cardBorder = cardBorder,
                                                onCrossfadeChange = onCrossfadeChange,
                                                onMinDurationChange = onMinDurationChange,
                                                onToggleVolumeNormalization = onToggleVolumeNormalization,
                                                onSelectVolumeNormalizationPreset = onSelectVolumeNormalizationPreset
                                            )
                                        }
                                    }

                                    SettingsCategory.LYRICS_AND_DATA -> {
                                        item(key = SETTINGS_ITEM_KEY_LYRICS_DOWNLOAD) {
                                            SettingsLyricsAndDataCardContent(
                                                highlightLyricsSection = highlightLyricsSection,
                                                offlineLyricsCachedCount = offlineLyricsCachedCount,
                                                offlineLyricsCacheSizeBytes = offlineLyricsCacheSizeBytes,
                                                negativeLyricsCachedCount = negativeLyricsCachedCount,
                                                failedLyricsCount = failedLyricsCount,
                                                abandonedLyricsCount = abandonedLyricsCount,
                                                userPinnedLyricsCount = userPinnedLyricsCount,
                                                autoDownloadNewLyrics = autoDownloadNewLyrics,
                                                autoDownloadLyricsWifiOnly = autoDownloadLyricsWifiOnly,
                                                autoDownloadChargingIdleOnly = autoDownloadChargingIdleOnly,
                                                totalTracksCount = totalTracksCount,
                                                isPreloadingLyrics = isPreloadingLyrics,
                                                isPreloadWaitingForNetwork = isPreloadWaitingForNetwork,
                                                isPreloadWaitingForWifi = isPreloadWaitingForWifi,
                                                lyricsPreloadLoaded = lyricsPreloadLoaded,
                                                lyricsPreloadTotal = lyricsPreloadTotal,
                                                lyricsPreloadSaved = lyricsPreloadSaved,
                                                lyricsPreloadNotFound = lyricsPreloadNotFound,
                                                lyricsPreloadFailed = lyricsPreloadFailed,
                                                lastLyricsDownloadSummary = lastLyricsDownloadSummary,
                                                isRunningProfileComparison = isRunningProfileComparison,
                                                profileComparisonReport = profileComparisonReport,
                                                traceEntries = traceEntries,
                                                onlineMetadataLookupEnabled = onlineMetadataLookupEnabled,
                                                glowColor = glowColor,
                                                cardBg = cardBg,
                                                cardBorder = cardBorder,
                                                onStartPreloadLyrics = handleStartPreloadLyrics,
                                                onRetryNotFoundLyrics = onRetryNotFoundLyrics,
                                                onRetryFailedLyrics = onRetryFailedLyrics,
                                                onRetryAbandonedLyrics = onRetryAbandonedLyrics,
                                                onCancelPreloadLyrics = onCancelPreloadLyrics,
                                                onClearOfflineLyricsCache = onClearOfflineLyricsCache,
                                                onToggleAutoDownloadNewLyrics = onToggleAutoDownloadNewLyrics,
                                                onToggleAutoDownloadWifiOnly = onToggleAutoDownloadWifiOnly,
                                                onToggleAutoDownloadChargingIdleOnly = onToggleAutoDownloadChargingIdleOnly,
                                                onRunProfileComparison = onRunProfileComparison,
                                                onClearLyricsSearchLog = onClearLyricsSearchLog,
                                                onToggleOnlineMetadataLookupEnabled = onToggleOnlineMetadataLookupEnabled,
                                                showLyricsSearchLogDialog = showLyricsSearchLogDialog,
                                                onShowLyricsSearchLogDialogChange = { showLyricsSearchLogDialog = it },
                                                showOnlineDataSourcesDialog = showOnlineDataSourcesDialog,
                                                onShowOnlineDataSourcesDialogChange = { showOnlineDataSourcesDialog = it }
                                            )
                                        }
                                    }

                                    SettingsCategory.LISTEN_TOGETHER -> {
                                        item(key = SETTINGS_ITEM_KEY_LISTEN_TOGETHER) {
                                            SettingsListenTogetherCardContent(
                                                highlightLanSection = highlightLanSection,
                                                lanCacheBytes = lanCacheBytes,
                                                freeSpaceBytes = freeSpaceBytes,
                                                lanMaxCacheLimitBytes = lanMaxCacheLimitBytes,
                                                lanAvailableMaxCacheBytes = lanAvailableMaxCacheBytes,
                                                lanAutoApproveTrackSend = lanAutoApproveTrackSend,
                                                lanDownloadFolderUri = lanDownloadFolderUri,
                                                glowColor = glowColor,
                                                cardBg = cardBg,
                                                cardBorder = cardBorder,
                                                onUpdateLanMaxCacheLimitBytes = onUpdateLanMaxCacheLimitBytes,
                                                onClearLanCache = onClearLanCache,
                                                onToggleLanAutoApproveTrackSend = onToggleLanAutoApproveTrackSend,
                                                onPickLanDownloadFolder = onPickLanDownloadFolder
                                            )
                                        }
                                    }

                                    SettingsCategory.GOOGLE_DRIVE -> {
                                        item(key = "settings_google_drive_section") {
                                            SettingsGoogleDriveCardContent(
                                                albums = albums,
                                                driveAccountState = driveAccountState,
                                                driveSelectedAlbumIds = driveSelectedAlbumIds,
                                                driveSyncProgress = driveSyncProgress,
                                                driveCloudFolders = driveCloudFolders,
                                                driveDownloadProgress = driveDownloadProgress,
                                                driveIsRefreshingCloud = driveIsRefreshingCloud,
                                                glowColor = glowColor,
                                                cardBg = cardBg,
                                                cardBorder = cardBorder,
                                                onSignInDriveWithTokenOrCode = onSignInDriveWithTokenOrCode,
                                                onSignOutDrive = onSignOutDrive,
                                                onToggleDriveAlbumSelected = onToggleDriveAlbumSelected,
                                                onSetAllDriveAlbumsSelected = onSetAllDriveAlbumsSelected,
                                                onSyncDriveSelectedAlbums = onSyncDriveSelectedAlbums,
                                                onRefreshDriveCloudLibrary = onRefreshDriveCloudLibrary,
                                                onDownloadDriveTrack = onDownloadDriveTrack,
                                                onDownloadDriveFolder = onDownloadDriveFolder
                                            )
                                        }
                                    }

                                    SettingsCategory.INTERFACE -> {
                                        item {
                                            SettingsInterfaceCardContent(
                                                tabOrder = tabOrder,
                                                detailOpenMode = detailOpenMode,
                                                respectSystemFontScale = respectSystemFontScale,
                                                glowColor = glowColor,
                                                cardBg = cardBg,
                                                cardBorder = cardBorder,
                                                onUpdateTabOrder = onUpdateTabOrder,
                                                onSelectDetailOpenMode = onSelectDetailOpenMode,
                                                onToggleRespectSystemFontScale = onToggleRespectSystemFontScale
                                            )
                                        }
                                    }

                                    SettingsCategory.FOLDERS -> {
                                        item {
                                            SettingsFoldersHeaderCard(
                                                allFoldersSize = allFolders.size,
                                                includedCount = includedFolderPaths.size,
                                                glowColor = glowColor,
                                                cardBg = cardBg,
                                                cardBorder = cardBorder,
                                                onSelectAllFolders = onSelectAllFolders,
                                                onDeselectAllFolders = onDeselectAllFolders
                                            )
                                        }
                                        items(allFolders, key = { it.path }) { folder ->
                                            SettingsFolderItemRow(
                                                folder = folder,
                                                isChecked = includedFolderPaths.contains(folder.path),
                                                onToggle = { onToggleFolder(folder.path) }
                                            )
                                        }
                                    }

                                    SettingsCategory.LANGUAGE -> {
                                        item {
                                            SettingsLanguageCardContent(
                                                appLanguage = appLanguage,
                                                glowColor = glowColor,
                                                cardBg = cardBg,
                                                cardBorder = cardBorder,
                                                onSelectLanguage = onSelectLanguage
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val mobileCategoryEntries = listOf(
                    Triple(
                        SettingsCategory.PROFILE,
                        Icons.Default.Person,
                        userProfile.displayName.ifBlank { strings.profileDisplayNamePlaceholder } + " • " + friends.size
                    ),
                    Triple(
                        SettingsCategory.THEME,
                        Icons.Default.Palette,
                        strings.appThemeModeTitle(appThemeMode)
                    ),
                    Triple(
                        SettingsCategory.INTERFACE,
                        Icons.Default.Layers,
                        if (detailOpenMode == DetailOpenMode.FULL_SCREEN) strings.openModeFullScreenTitle else strings.openModeInlineTitle
                    ),
                    Triple(
                        SettingsCategory.PLAYBACK,
                        Icons.Default.GraphicEq,
                        (if (crossfadeSec == 0) strings.crossfadeOff else strings.formatSeconds(crossfadeSec)) +
                            " • " +
                            if (volumeNormalizationEnabled) volumeNormalizationPreset.name else strings.volumeNormStatusOff
                    ),
                    Triple(
                        SettingsCategory.FOLDERS,
                        Icons.Default.Folder,
                        "${includedFolderPaths.size} / ${allFolders.size}"
                    ),
                    Triple(
                        SettingsCategory.GOOGLE_DRIVE,
                        Icons.Default.CloudSync,
                        if (driveAccountState.isConnected) {
                            driveAccountState.email ?: driveAccountState.displayName ?: strings.driveConnectedStatusTitle
                        } else {
                            strings.driveSignInBrowserButton
                        }
                    ),
                    Triple(
                        SettingsCategory.LISTEN_TOGETHER,
                        Icons.Default.WifiTethering,
                        strings.formatStorageSize(lanCacheBytes)
                    ),
                    Triple(
                        SettingsCategory.LYRICS_AND_DATA,
                        Icons.Default.Lyrics,
                        "$offlineLyricsCachedCount / $totalTracksCount"
                    ),
                    Triple(
                        SettingsCategory.LANGUAGE,
                        Icons.Default.Language,
                        appLanguage.nativeName
                    )
                )

                androidx.compose.animation.AnimatedContent(
                    targetState = mobileOpenedCategory,
                    transitionSpec = {
                        val enteringDetail = targetState != null && initialState == null
                        if (enteringDetail) {
                            (androidx.compose.animation.slideInHorizontally(spring(dampingRatio = 0.84f, stiffness = 330f)) { it / 4 } +
                                fadeIn(tween(220, easing = MotionSpecs.fluidEasing)) +
                                androidx.compose.animation.scaleIn(initialScale = 0.96f, animationSpec = MotionSpecs.morphSpringSpec))
                                .togetherWith(
                                    androidx.compose.animation.slideOutHorizontally(tween(170, easing = MotionSpecs.fluidEasing)) { -it / 6 } +
                                        fadeOut(tween(150, easing = MotionSpecs.fluidEasing)) +
                                        androidx.compose.animation.scaleOut(targetScale = 0.97f, animationSpec = MotionSpecs.drillScaleOutSpec)
                                )
                        } else {
                            (androidx.compose.animation.slideInHorizontally(spring(dampingRatio = 0.84f, stiffness = 330f)) { -it / 6 } +
                                fadeIn(tween(220, easing = MotionSpecs.fluidEasing)) +
                                androidx.compose.animation.scaleIn(initialScale = 0.97f, animationSpec = MotionSpecs.morphSpringSpec))
                                .togetherWith(
                                    androidx.compose.animation.slideOutHorizontally(tween(170, easing = MotionSpecs.fluidEasing)) { it / 4 } +
                                        fadeOut(tween(150, easing = MotionSpecs.fluidEasing)) +
                                        androidx.compose.animation.scaleOut(targetScale = 0.96f, animationSpec = MotionSpecs.drillScaleOutSpec)
                                )
                        }
                    },
                    label = "MobileSettingsCategoryDrillDown"
                ) { openedCat ->
                    if (openedCat == null) {
                        LazyColumn(
                            state = settingsListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalFadingEdge(settingsListState)
                                .testTag("settings_lazy_column"),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 10.dp,
                                bottom = (if (hasActiveTrack) 124.dp else 28.dp) + navBottomPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "mobile_stats_banner") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(26.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    glowColor.copy(alpha = if (palette.isLight) 0.16f else 0.24f),
                                                    palette.cardElevated
                                                )
                                            )
                                        )
                                        .border(1.dp, glowColor.copy(alpha = 0.55f), RoundedCornerShape(26.dp))
                                        .bounceClick(onClick = onOpenListeningStats)
                                        .padding(18.dp)
                                        .testTag("settings_open_stats_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(glowColor.copy(alpha = 0.25f))
                                                .border(1.dp, glowColor.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.BarChart,
                                                contentDescription = null,
                                                tint = palette.textPrimary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column {
                                            Text(
                                                text = strings.openStatisticsButton,
                                                color = palette.textPrimary,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Black
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = strings.statsSubtitle,
                                                color = AmoledTextSecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(palette.textPrimary)
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = strings.openShortButton,
                                            color = palette.background,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            items(
                                items = mobileCategoryEntries,
                                key = { it.first.name }
                            ) { (cat, icon, catSubtitle) ->
                                val catTitle = when (cat) {
                                    SettingsCategory.PROFILE -> strings.catProfileAndFriends
                                    SettingsCategory.THEME -> strings.themeSectionTitle
                                    SettingsCategory.INTERFACE -> strings.catInterface
                                    SettingsCategory.PLAYBACK -> strings.playbackSectionTitle
                                    SettingsCategory.FOLDERS -> strings.musicFoldersLabel
                                    SettingsCategory.GOOGLE_DRIVE -> strings.catGoogleDrive
                                    SettingsCategory.LISTEN_TOGETHER -> strings.catListenTogether
                                    SettingsCategory.LYRICS_AND_DATA -> strings.catLyricsData
                                    SettingsCategory.LANGUAGE -> strings.catLanguage
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(cardBg)
                                        .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                                        .bounceClick {
                                            selectedCategory = cat
                                            mobileOpenedCategory = cat
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                        .testTag("settings_category_${cat.name.lowercase(Locale.ROOT)}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(glowColor.copy(alpha = if (palette.isLight) 0.14f else 0.18f))
                                            .border(1.dp, glowColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = glowColor,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = catTitle,
                                            color = palette.textPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = catSubtitle,
                                            color = AmoledTextSecondary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = AmoledTextTertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        val mobileDetailListState = rememberLazyListState()
                        LazyColumn(
                            state = mobileDetailListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalFadingEdge(mobileDetailListState)
                                .testTag("settings_category_detail_lazy_column"),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 10.dp,
                                bottom = (if (hasActiveTrack) 124.dp else 28.dp) + navBottomPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            when (openedCat) {
                                SettingsCategory.PROFILE -> item {
                                    SettingsProfileCardContent(
                                        userProfile = userProfile,
                                        friends = friends,
                                        glowColor = glowColor,
                                        cardBg = cardBg,
                                        cardBorder = cardBorder,
                                        onUpdateDisplayName = onUpdateDisplayName,
                                        onAvatarUriSelected = onAvatarUriSelected,
                                        onAvatarBitmapCropped = onAvatarBitmapCropped,
                                        onClearUserAvatar = onClearUserAvatar,
                                        onToggleWelcomeGreeting = onToggleWelcomeGreeting,
                                        onAddFriendByIdentifier = onAddFriendByIdentifier,
                                        onRemoveFriend = onRemoveFriend,
                                        onQuickConnectPayload = onQuickConnectPayload,
                                        onEnsureQuickConnectServerActive = onEnsureQuickConnectServerActive
                                    )
                                }
                                SettingsCategory.THEME -> item {
                                    SettingsThemeCardContent(
                                        appThemeMode = appThemeMode,
                                        playerCoverBrightness = playerCoverBrightness,
                                        coverGlowIntensity = coverGlowIntensity,
                                        glowThemeMode = glowThemeMode,
                                        customThemeColorArgb = customThemeColorArgb,
                                        customThemeBrightness = customThemeBrightness,
                                        glowColor = glowColor,
                                        cardBg = cardBg,
                                        cardBorder = cardBorder,
                                        onSelectAppThemeMode = onSelectAppThemeMode,
                                        onChangePlayerCoverBrightness = onChangePlayerCoverBrightness,
                                        onChangeCoverGlowIntensity = onChangeCoverGlowIntensity,
                                        onSelectGlowTheme = onSelectGlowTheme,
                                        onPreviewCustomTheme = onPreviewCustomTheme,
                                        onCommitCustomTheme = onCommitCustomTheme
                                    )
                                }
                                SettingsCategory.INTERFACE -> item {
                                    SettingsInterfaceCardContent(
                                        tabOrder = tabOrder,
                                        detailOpenMode = detailOpenMode,
                                        respectSystemFontScale = respectSystemFontScale,
                                        glowColor = glowColor,
                                        cardBg = cardBg,
                                        cardBorder = cardBorder,
                                        onUpdateTabOrder = onUpdateTabOrder,
                                        onSelectDetailOpenMode = onSelectDetailOpenMode,
                                        onToggleRespectSystemFontScale = onToggleRespectSystemFontScale
                                    )
                                }
                                SettingsCategory.PLAYBACK -> item {
                                    SettingsPlaybackCardContent(
                                        crossfadeSec = crossfadeSec,
                                        minTrackDurationSec = minTrackDurationSec,
                                        volumeNormalizationEnabled = volumeNormalizationEnabled,
                                        volumeNormalizationPreset = volumeNormalizationPreset,
                                        glowColor = glowColor,
                                        cardBg = cardBg,
                                        cardBorder = cardBorder,
                                        onCrossfadeChange = onCrossfadeChange,
                                        onMinDurationChange = onMinDurationChange,
                                        onToggleVolumeNormalization = onToggleVolumeNormalization,
                                        onSelectVolumeNormalizationPreset = onSelectVolumeNormalizationPreset
                                    )
                                }
                                SettingsCategory.FOLDERS -> {
                                    item {
                                        SettingsFoldersHeaderCard(
                                            allFoldersSize = allFolders.size,
                                            includedCount = includedFolderPaths.size,
                                            glowColor = glowColor,
                                            cardBg = cardBg,
                                            cardBorder = cardBorder,
                                            onSelectAllFolders = onSelectAllFolders,
                                            onDeselectAllFolders = onDeselectAllFolders
                                        )
                                    }
                                    items(allFolders, key = { it.path }) { folder ->
                                        SettingsFolderItemRow(
                                            folder = folder,
                                            isChecked = includedFolderPaths.contains(folder.path),
                                            onToggle = { onToggleFolder(folder.path) }
                                        )
                                    }
                                }
                                SettingsCategory.GOOGLE_DRIVE -> item(key = "settings_google_drive_section") {
                                    SettingsGoogleDriveCardContent(
                                        albums = albums,
                                        driveAccountState = driveAccountState,
                                        driveSelectedAlbumIds = driveSelectedAlbumIds,
                                        driveSyncProgress = driveSyncProgress,
                                        driveCloudFolders = driveCloudFolders,
                                        driveDownloadProgress = driveDownloadProgress,
                                        driveIsRefreshingCloud = driveIsRefreshingCloud,
                                        glowColor = glowColor,
                                        cardBg = cardBg,
                                        cardBorder = cardBorder,
                                        onSignInDriveWithTokenOrCode = onSignInDriveWithTokenOrCode,
                                        onSignOutDrive = onSignOutDrive,
                                        onToggleDriveAlbumSelected = onToggleDriveAlbumSelected,
                                        onSetAllDriveAlbumsSelected = onSetAllDriveAlbumsSelected,
                                        onSyncDriveSelectedAlbums = onSyncDriveSelectedAlbums,
                                        onRefreshDriveCloudLibrary = onRefreshDriveCloudLibrary,
                                        onDownloadDriveTrack = onDownloadDriveTrack,
                                        onDownloadDriveFolder = onDownloadDriveFolder
                                    )
                                }
                                SettingsCategory.LISTEN_TOGETHER -> item(key = SETTINGS_ITEM_KEY_LISTEN_TOGETHER) {
                                    SettingsListenTogetherCardContent(
                                        highlightLanSection = highlightLanSection,
                                        lanCacheBytes = lanCacheBytes,
                                        freeSpaceBytes = freeSpaceBytes,
                                        lanMaxCacheLimitBytes = lanMaxCacheLimitBytes,
                                        lanAvailableMaxCacheBytes = lanAvailableMaxCacheBytes,
                                        lanAutoApproveTrackSend = lanAutoApproveTrackSend,
                                        lanDownloadFolderUri = lanDownloadFolderUri,
                                        glowColor = glowColor,
                                        cardBg = cardBg,
                                        cardBorder = cardBorder,
                                        onUpdateLanMaxCacheLimitBytes = onUpdateLanMaxCacheLimitBytes,
                                        onClearLanCache = onClearLanCache,
                                        onToggleLanAutoApproveTrackSend = onToggleLanAutoApproveTrackSend,
                                        onPickLanDownloadFolder = onPickLanDownloadFolder
                                    )
                                }
                                SettingsCategory.LYRICS_AND_DATA -> item(key = SETTINGS_ITEM_KEY_LYRICS_DOWNLOAD) {
                                    SettingsLyricsAndDataCardContent(
                                        highlightLyricsSection = highlightLyricsSection,
                                        offlineLyricsCachedCount = offlineLyricsCachedCount,
                                        offlineLyricsCacheSizeBytes = offlineLyricsCacheSizeBytes,
                                        negativeLyricsCachedCount = negativeLyricsCachedCount,
                                        failedLyricsCount = failedLyricsCount,
                                        abandonedLyricsCount = abandonedLyricsCount,
                                        userPinnedLyricsCount = userPinnedLyricsCount,
                                        autoDownloadNewLyrics = autoDownloadNewLyrics,
                                        autoDownloadLyricsWifiOnly = autoDownloadLyricsWifiOnly,
                                        autoDownloadChargingIdleOnly = autoDownloadChargingIdleOnly,
                                        totalTracksCount = totalTracksCount,
                                        isPreloadingLyrics = isPreloadingLyrics,
                                        isPreloadWaitingForNetwork = isPreloadWaitingForNetwork,
                                        isPreloadWaitingForWifi = isPreloadWaitingForWifi,
                                        lyricsPreloadLoaded = lyricsPreloadLoaded,
                                        lyricsPreloadTotal = lyricsPreloadTotal,
                                        lyricsPreloadSaved = lyricsPreloadSaved,
                                        lyricsPreloadNotFound = lyricsPreloadNotFound,
                                        lyricsPreloadFailed = lyricsPreloadFailed,
                                        lastLyricsDownloadSummary = lastLyricsDownloadSummary,
                                        isRunningProfileComparison = isRunningProfileComparison,
                                        profileComparisonReport = profileComparisonReport,
                                        traceEntries = traceEntries,
                                        onlineMetadataLookupEnabled = onlineMetadataLookupEnabled,
                                        glowColor = glowColor,
                                        cardBg = cardBg,
                                        cardBorder = cardBorder,
                                        onStartPreloadLyrics = handleStartPreloadLyrics,
                                        onRetryNotFoundLyrics = onRetryNotFoundLyrics,
                                        onRetryFailedLyrics = onRetryFailedLyrics,
                                        onRetryAbandonedLyrics = onRetryAbandonedLyrics,
                                        onCancelPreloadLyrics = onCancelPreloadLyrics,
                                        onClearOfflineLyricsCache = onClearOfflineLyricsCache,
                                        onToggleAutoDownloadNewLyrics = onToggleAutoDownloadNewLyrics,
                                        onToggleAutoDownloadWifiOnly = onToggleAutoDownloadWifiOnly,
                                        onToggleAutoDownloadChargingIdleOnly = onToggleAutoDownloadChargingIdleOnly,
                                        onRunProfileComparison = onRunProfileComparison,
                                        onClearLyricsSearchLog = onClearLyricsSearchLog,
                                        onToggleOnlineMetadataLookupEnabled = onToggleOnlineMetadataLookupEnabled,
                                        showLyricsSearchLogDialog = showLyricsSearchLogDialog,
                                        onShowLyricsSearchLogDialogChange = { showLyricsSearchLogDialog = it },
                                        showOnlineDataSourcesDialog = showOnlineDataSourcesDialog,
                                        onShowOnlineDataSourcesDialogChange = { showOnlineDataSourcesDialog = it }
                                    )
                                }
                                SettingsCategory.LANGUAGE -> item {
                                    SettingsLanguageCardContent(
                                        appLanguage = appLanguage,
                                        glowColor = glowColor,
                                        cardBg = cardBg,
                                        cardBorder = cardBorder,
                                        onSelectLanguage = onSelectLanguage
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
private fun SettingsThemeCardContent(
    appThemeMode: AppThemeMode,
    playerCoverBrightness: Float,
    coverGlowIntensity: Float,
    glowThemeMode: GlowThemeMode,
    customThemeColorArgb: Int,
    customThemeBrightness: Float,
    glowColor: Color,
    cardBg: Color,
    cardBorder: Color,
    onSelectAppThemeMode: (AppThemeMode) -> Unit,
    onChangePlayerCoverBrightness: (Float) -> Unit,
    onChangeCoverGlowIntensity: (Float) -> Unit,
    onSelectGlowTheme: (GlowThemeMode) -> Unit,
    onPreviewCustomTheme: (Int, Float) -> Unit,
    onCommitCustomTheme: (Int, Float) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
                SettingsGroupCard(
                    icon = Icons.Default.Palette,
                    title = strings.themeSectionTitle,
                    subtitle = strings.themeSectionSubtitle,
                    glowColor = glowColor,
                    cardBg = cardBg,
                    cardBorder = cardBorder
                ) {

                    val themeModes = listOf(
                        AppThemeMode.DARK_COVER,
                        AppThemeMode.DARK_CONTRAST,
                        AppThemeMode.LIGHT_COVER,
                        AppThemeMode.LIGHT_CONTRAST
                    )
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isNarrow = maxWidth < 310.dp
                        if (isNarrow) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                themeModes.forEach { mode ->
                                    AppThemeModeCard(
                                        mode = mode,
                                        isSelected = appThemeMode == mode,
                                        accentColor = glowColor,
                                        title = strings.appThemeModeTitle(mode),
                                        subtitle = strings.appThemeModeSubtitle(mode),
                                        onClick = { onSelectAppThemeMode(mode) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                themeModes.chunked(2).forEach { rowModes ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowModes.forEach { mode ->
                                            AppThemeModeCard(
                                                mode = mode,
                                                isSelected = appThemeMode == mode,
                                                accentColor = glowColor,
                                                title = strings.appThemeModeTitle(mode),
                                                subtitle = strings.appThemeModeSubtitle(mode),
                                                onClick = { onSelectAppThemeMode(mode) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = appThemeMode == AppThemeMode.DARK_COVER || appThemeMode == AppThemeMode.LIGHT_COVER,
                        enter = expandVertically(
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
                        ) + fadeIn(tween(220)),
                        exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(tween(160))
                    ) {
                        val brightnessPercent = coverBrightnessMultiplierToPercent(playerCoverBrightness)
                        val sampleColor = remember(glowColor) {
                            if (glowColor == Color.Unspecified || glowColor.alpha <= 0.01f) {
                                Color(0xFF6C5CE7)
                            } else {
                                glowColor
                            }
                        }
                        val playerCoverBrightnessStops = remember(sampleColor, palette.isLight) {
                            val steps = 9
                            (0 until steps).map { i ->
                                val pct = (100f * i / (steps - 1).toFloat()).roundToInt()
                                val mult = coverBrightnessPercentToMultiplier(pct)
                                computeCoverThemeGradient(
                                    rawCoverColor = sampleColor,
                                    isLightTheme = palette.isLight,
                                    darkBrightnessMultiplier = mult
                                ).topColor
                            }
                        }
                        val currentThumbColor = remember(sampleColor, palette.isLight, brightnessPercent) {
                            computeCoverThemeGradient(
                                rawCoverColor = sampleColor,
                                isLightTheme = palette.isLight,
                                darkBrightnessMultiplier = coverBrightnessPercentToMultiplier(brightnessPercent)
                            ).topColor
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.cardElevated)
                                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("player_cover_brightness_container")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.playerCoverBrightnessLabel,
                                        color = palette.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "$brightnessPercent%",
                                        color = palette.readableAccent(glowColor, forText = true),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                GradientSlider(
                                    value = brightnessPercent.toFloat(),
                                    valueRange = 0f..100f,
                                    steps = 99,
                                    onValueChange = { rawPercent ->
                                        val snappedPercent = rawPercent.roundToInt().coerceIn(0, 100)
                                        onChangePlayerCoverBrightness(coverBrightnessPercentToMultiplier(snappedPercent))
                                    },
                                    stops = playerCoverBrightnessStops,
                                    thumbColor = currentThumbColor,
                                    contentDescription = "${strings.playerCoverBrightnessLabel} ($brightnessPercent%, 0–100%)",
                                    testTag = "player_cover_brightness_slider"
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    run {
                        val glowPercent = (coverGlowIntensity.coerceIn(0f, 1f) * 100f).roundToInt().coerceIn(0, 100)
                        val sampleGlowColor = remember(glowColor) {
                            if (glowColor == Color.Unspecified || glowColor.alpha <= 0.01f) {
                                Color(0xFF6C5CE7)
                            } else {
                                glowColor
                            }
                        }
                        val coverGlowStops = remember(sampleGlowColor, palette.cardHighlight) {
                            listOf(
                                palette.cardHighlight,
                                sampleGlowColor.copy(alpha = 0.35f),
                                sampleGlowColor.copy(alpha = 0.68f),
                                sampleGlowColor
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.cardElevated)
                                .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("cover_glow_intensity_container")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.coverGlowIntensityLabel,
                                    color = palette.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "$glowPercent%",
                                    color = palette.readableAccent(glowColor, forText = true),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            GradientSlider(
                                value = (coverGlowIntensity * 100f).roundToInt().toFloat(),
                                valueRange = 0f..100f,
                                steps = 99,
                                onValueChange = { rawPercent ->
                                    val snappedPercent = rawPercent.roundToInt().coerceIn(0, 100)
                                    onChangeCoverGlowIntensity(snappedPercent / 100f)
                                },
                                stops = coverGlowStops,
                                thumbColor = sampleGlowColor,
                                contentDescription = "${strings.coverGlowIntensityLabel} ($glowPercent%, 0–100%)",
                                testTag = "cover_glow_intensity_slider"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = strings.glowColorSubheader,
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlowThemeMode.entries.forEach { mode ->
                            val isSelected = mode == glowThemeMode
                            val chipBg by animateColorAsState(
                                targetValue = if (isSelected) glowColor.copy(alpha = 0.16f) else palette.cardElevated,
                                animationSpec = tween(200),
                                label = "GlowThemeModeBg"
                            )
                            val chipBorder by animateColorAsState(
                                targetValue = if (isSelected) glowColor else palette.border,
                                animationSpec = tween(200),
                                label = "GlowThemeModeBorder"
                            )
                            val previewColors = when (mode) {
                                GlowThemeMode.DYNAMIC_COVER -> listOf(Color(0xFF7A22FF), Color(0xFF00E5FF))
                                GlowThemeMode.CUSTOM_COLOR -> {
                                    val customPair = com.dentarune.player.ui.glow.AmbientGlowExtractor.buildCustomGlowColors(
                                        customThemeColorArgb,
                                        customThemeBrightness
                                    )
                                    listOf(customPair.primary, customPair.secondary)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(chipBg)
                                    .border(
                                        1.dp,
                                        chipBorder,
                                        RoundedCornerShape(18.dp)
                                    )
                                    .bounceClick(onClick = { onSelectGlowTheme(mode) })
                                    .testTag("theme_mode_${mode.name.lowercase(Locale.ROOT)}")
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(previewColors))
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = strings.glowThemeModeLabel(mode),
                                        color = palette.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = isSelected,
                                    enter = scaleIn(tween(180)) + fadeIn(tween(180)),
                                    exit = scaleOut(tween(140)) + fadeOut(tween(140))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = glowThemeMode == GlowThemeMode.CUSTOM_COLOR,
                        enter = expandVertically(
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
                        ) + fadeIn(tween(220)),
                        exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(tween(160))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            CustomThemeColorPicker(
                                customColorArgb = customThemeColorArgb,
                                brightness = customThemeBrightness,
                                onPreviewCustomTheme = onPreviewCustomTheme,
                                onCommitCustomTheme = onCommitCustomTheme
                            )
                        }
                    }
                }
}

@Composable
private fun SettingsPlaybackCardContent(
    crossfadeSec: Int,
    minTrackDurationSec: Int,
    volumeNormalizationEnabled: Boolean,
    volumeNormalizationPreset: VolumeNormalizationPreset,
    glowColor: Color,
    cardBg: Color,
    cardBorder: Color,
    onCrossfadeChange: (Int) -> Unit,
    onMinDurationChange: (Int) -> Unit,
    onToggleVolumeNormalization: (Boolean) -> Unit,
    onSelectVolumeNormalizationPreset: (VolumeNormalizationPreset) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
                SettingsGroupCard(
                    icon = Icons.Default.GraphicEq,
                    title = strings.playbackSectionTitle,
                    subtitle = strings.playbackSectionSubtitle,
                    glowColor = glowColor,
                    cardBg = cardBg,
                    cardBorder = cardBorder
                ) {

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = glowColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.crossfadeLabel,
                                color = AmoledTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.textPrimary)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (crossfadeSec == 0) strings.crossfadeOff else strings.formatSeconds(crossfadeSec),
                                color = palette.background,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Slider(
                        value = crossfadeSec.toFloat(),
                        onValueChange = { onCrossfadeChange(it.roundToInt()) },
                        valueRange = 0f..12f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.textPrimary,
                            activeTrackColor = glowColor,
                            inactiveTrackColor = palette.cardHighlight
                        )
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = null,
                                tint = glowColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.minDurationLabel,
                                color = AmoledTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.textPrimary)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = strings.formatSeconds(minTrackDurationSec),
                                color = palette.background,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Slider(
                        value = minTrackDurationSec.toFloat(),
                        onValueChange = { onMinDurationChange(it.roundToInt()) },
                        valueRange = 5f..60f,
                        steps = 10,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.textPrimary,
                            activeTrackColor = glowColor,
                            inactiveTrackColor = palette.cardHighlight
                        ),
                        modifier = Modifier.testTag("settings_duration_slider")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.cardElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.volumeNormalizationTitle,
                                    color = palette.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = strings.volumeNormalizationSubtitle,
                                    color = AmoledTextSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Switch(
                                checked = volumeNormalizationEnabled,
                                onCheckedChange = onToggleVolumeNormalization,
                                modifier = Modifier.testTag("settings_volume_normalization_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onAccent,
                                    checkedTrackColor = glowColor,
                                    uncheckedThumbColor = AmoledTextSecondary,
                                    uncheckedTrackColor = palette.cardHighlight
                                )
                            )
                        }

                        AnimatedVisibility(visible = volumeNormalizationEnabled) {
                            Column {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    VolumeNormalizationPreset.entries.forEach { preset ->
                                        val isSelected = volumeNormalizationPreset == preset
                                        val label = when (preset) {
                                            VolumeNormalizationPreset.QUIET -> strings.volumeNormPresetQuiet
                                            VolumeNormalizationPreset.NORMAL -> strings.volumeNormPresetNormal
                                            VolumeNormalizationPreset.LOUD -> strings.volumeNormPresetLoud
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isSelected) glowColor else palette.cardHighlight)
                                                .border(
                                                    1.dp,
                                                    if (isSelected) glowColor else palette.border,
                                                    RoundedCornerShape(12.dp)
                                                )
                                                .bounceClick { onSelectVolumeNormalizationPreset(preset) }
                                                .padding(horizontal = 8.dp, vertical = 9.dp)
                                                .testTag("settings_volume_norm_preset_${preset.name.lowercase(Locale.ROOT)}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (isSelected) onAccentContrastColor(glowColor) else palette.textPrimary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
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
}

@Composable
private fun SettingsLyricsAndDataCardContent(
    highlightLyricsSection: Boolean,
    offlineLyricsCachedCount: Int,
    offlineLyricsCacheSizeBytes: Long,
    negativeLyricsCachedCount: Int,
    failedLyricsCount: Int,
    abandonedLyricsCount: Int,
    userPinnedLyricsCount: Int,
    autoDownloadNewLyrics: Boolean,
    autoDownloadLyricsWifiOnly: Boolean,
    autoDownloadChargingIdleOnly: Boolean,
    totalTracksCount: Int,
    isPreloadingLyrics: Boolean,
    isPreloadWaitingForNetwork: Boolean,
    isPreloadWaitingForWifi: Boolean,
    lyricsPreloadLoaded: Int,
    lyricsPreloadTotal: Int,
    lyricsPreloadSaved: Int,
    lyricsPreloadNotFound: Int,
    lyricsPreloadFailed: Int,
    lastLyricsDownloadSummary: LyricsDownloadSummary?,
    isRunningProfileComparison: Boolean,
    profileComparisonReport: LyricsProfileComparisonReport?,
    traceEntries: List<LyricsTraceEntry>,
    onlineMetadataLookupEnabled: Boolean,
    glowColor: Color,
    cardBg: Color,
    cardBorder: Color,
    onStartPreloadLyrics: () -> Unit,
    onRetryNotFoundLyrics: () -> Unit,
    onRetryFailedLyrics: () -> Unit,
    onRetryAbandonedLyrics: () -> Unit,
    onCancelPreloadLyrics: () -> Unit,
    onClearOfflineLyricsCache: () -> Unit,
    onToggleAutoDownloadNewLyrics: (Boolean) -> Unit,
    onToggleAutoDownloadWifiOnly: (Boolean) -> Unit,
    onToggleAutoDownloadChargingIdleOnly: (Boolean) -> Unit,
    onRunProfileComparison: () -> Unit,
    onClearLyricsSearchLog: () -> Unit,
    onToggleOnlineMetadataLookupEnabled: (Boolean) -> Unit,
    showLyricsSearchLogDialog: Boolean,
    onShowLyricsSearchLogDialogChange: (Boolean) -> Unit,
    showOnlineDataSourcesDialog: Boolean,
    onShowOnlineDataSourcesDialogChange: (Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
                var showClearLyricsConfirmDialog by remember { mutableStateOf(false) }
                val formattedLyricsCacheSize = strings.formatStorageSize(offlineLyricsCacheSizeBytes)

                val pulseAlpha = if (highlightLyricsSection) {
                    val infiniteTransition = rememberInfiniteTransition(label = "LyricsSectionHighlightPulse")
                    val animatedAlpha by infiniteTransition.animateFloat(
                        initialValue = 0.35f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "LyricsHighlightBorderAlpha"
                    )
                    animatedAlpha
                } else {
                    0f
                }

                SettingsGroupCard(
                    icon = Icons.Default.Lyrics,
                    title = strings.catLyricsData,
                    subtitle = strings.preloadLyricsHint,
                    glowColor = glowColor,
                    cardBg = if (highlightLyricsSection) palette.cardElevated else cardBg,
                    cardBorder = if (highlightLyricsSection) glowColor.copy(alpha = pulseAlpha) else cardBorder,
                    borderWidth = if (highlightLyricsSection) 2.dp else 1.dp,
                    modifier = Modifier.testTag("settings_lyrics_group_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.cardElevated)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.lyricsSavedLocallyLabel,
                                color = AmoledTextSecondary,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "${strings.lyricsSavedCountOfTotal(offlineLyricsCachedCount, totalTracksCount)} • $formattedLyricsCacheSize",
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.lyricsLookupStateSummary(
                                    found = offlineLyricsCachedCount,
                                    awaitingRetry = negativeLyricsCachedCount + failedLyricsCount,
                                    abandoned = abandonedLyricsCount,
                                    manualSelected = userPinnedLyricsCount
                                ),
                                color = AmoledTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                lineHeight = 14.sp,
                                modifier = Modifier.testTag("lyrics_lookup_state_summary_text")
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = strings.lyricsDataStorageHint,
                                color = AmoledTextTertiary,
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = offlineLyricsCachedCount > 0,
                            enter = scaleIn(tween(180)) + fadeIn(tween(180)),
                            exit = scaleOut(tween(140)) + fadeOut(tween(140))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFFF43F5E).copy(alpha = 0.14f))
                                        .border(1.dp, Color(0xFFF43F5E).copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                        .bounceClick(onClick = { showClearLyricsConfirmDialog = true })
                                        .testTag("clear_offline_lyrics_button")
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteSweep,
                                            contentDescription = null,
                                            tint = Color(0xFFF43F5E),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = strings.lyricsClearCacheButton,
                                            color = Color(0xFFF43F5E),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showClearLyricsConfirmDialog) {
                        AlertDialog(
                            onDismissRequest = { showClearLyricsConfirmDialog = false },
                            modifier = Modifier.widthIn(max = 640.dp),
                            containerColor = palette.card,
                            titleContentColor = palette.textPrimary,
                            textContentColor = AmoledTextPrimary,
                            title = {
                                Text(
                                    text = strings.clearLyricsConfirmTitle,
                                    color = palette.textPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            text = {
                                Text(
                                    text = strings.clearLyricsConfirmMessage(
                                        count = offlineLyricsCachedCount,
                                        formattedSize = formattedLyricsCacheSize
                                    ),
                                    color = AmoledTextSecondary,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp
                                )
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        showClearLyricsConfirmDialog = false
                                        onClearOfflineLyricsCache()
                                    },
                                    modifier = Modifier.testTag("confirm_clear_offline_lyrics_button")
                                ) {
                                    Text(
                                        text = strings.deleteLyricsShortButton,
                                        color = Color(0xFFF43F5E),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = { showClearLyricsConfirmDialog = false }
                                ) {
                                    Text(
                                        text = strings.cancelAction,
                                        color = AmoledTextSecondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(glowColor, glowColor.copy(alpha = 0.75f))
                                )
                            )
                            .bounceClick(enabled = !isPreloadingLyrics, onClick = onStartPreloadLyrics)
                            .padding(vertical = 12.dp)
                            .testTag("settings_preload_lyrics_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val onGlowColor = onAccentContrastColor(glowColor)
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                tint = onGlowColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.lyricsFindAndDownloadButton,
                                color = onGlowColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = isPreloadingLyrics,
                        transitionSpec = {
                            (expandVertically(
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
                            ) + fadeIn(tween(220)))
                                .togetherWith(shrinkVertically(tween(180)) + fadeOut(tween(160)))
                                .using(SizeTransform(clip = false))
                        },
                        label = "LyricsPreloadProgressState"
                    ) { preloading ->
                        if (preloading) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(palette.cardElevated)
                                        .border(1.dp, glowColor.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("lyrics_live_progress_block"),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val progress = if (lyricsPreloadTotal > 0) {
                                        (lyricsPreloadLoaded.toFloat() / lyricsPreloadTotal.toFloat()).coerceIn(0f, 1f)
                                    } else 0f
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = glowColor,
                                        trackColor = palette.cardHighlight
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = when {
                                                isPreloadWaitingForWifi && lyricsPreloadLoaded == 0 ->
                                                    strings.lyricsPreloadWaitingWifi
                                                isPreloadWaitingForNetwork && lyricsPreloadLoaded == 0 ->
                                                    strings.lyricsPreloadWaitingNetwork
                                                else -> strings.lyricsLiveDownloadStatus(
                                                    checked = lyricsPreloadLoaded,
                                                    total = lyricsPreloadTotal,
                                                    loaded = lyricsPreloadSaved,
                                                    notFound = lyricsPreloadNotFound,
                                                    failed = lyricsPreloadFailed
                                                )
                                            },
                                            color = palette.readableAccent(glowColor, forText = true),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            lineHeight = 16.sp,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("lyrics_live_progress_text")
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0xFFF43F5E).copy(alpha = 0.14f))
                                                .border(1.dp, Color(0xFFF43F5E).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                                .bounceClick(onClick = onCancelPreloadLyrics)
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                                .testTag("cancel_preload_lyrics_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = strings.stopAction,
                                                color = Color(0xFFF43F5E),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            val summary = lastLyricsDownloadSummary
                            val showSummaryText = summary != null && summary.hasAnyActivity
                            val showRetryNotFound = (summary?.notFoundCount ?: 0) > 0 || negativeLyricsCachedCount > 0
                            val showRetryFailed = (summary?.failedCount ?: 0) > 0 || failedLyricsCount > 0
                            val showRetryAbandoned = abandonedLyricsCount > 0

                            if (showSummaryText || showRetryNotFound || showRetryFailed || showRetryAbandoned) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(palette.cardElevated)
                                            .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                                            .animateContentSize(spring(dampingRatio = 0.82f, stiffness = 360f))
                                            .padding(horizontal = 14.dp, vertical = 12.dp)
                                            .testTag("lyrics_download_summary_block"),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (showSummaryText && summary != null) {
                                            Text(
                                                text = strings.lyricsDownloadCompleteSummary(
                                                    loaded = summary.loadedCount,
                                                    notFound = summary.notFoundCount,
                                                    failed = summary.failedCount
                                                ),
                                                color = AmoledTextPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                lineHeight = 16.sp,
                                                modifier = Modifier.testTag("lyrics_download_summary_text")
                                            )
                                        }

                                        if (showRetryNotFound) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(palette.cardHighlight)
                                                    .border(1.dp, glowColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                                    .bounceClick(onClick = onRetryNotFoundLyrics)
                                                    .padding(vertical = 10.dp, horizontal = 14.dp)
                                                    .testTag("settings_retry_not_found_lyrics_button"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = strings.retryNotFoundLyricsShortButton,
                                                    color = palette.readableAccent(glowColor, forText = true),
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        if (showRetryAbandoned) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(palette.cardHighlight)
                                                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                                                    .bounceClick(onClick = onRetryAbandonedLyrics)
                                                    .padding(vertical = 10.dp, horizontal = 14.dp)
                                                    .testTag("settings_retry_abandoned_lyrics_button"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = strings.retryAbandonedLyricsButton,
                                                    color = AmoledTextSecondary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        if (showRetryFailed) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(Color(0xFFF43F5E).copy(alpha = 0.14f))
                                                    .border(1.dp, Color(0xFFF43F5E).copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                                    .bounceClick(onClick = onRetryFailedLyrics)
                                                    .padding(vertical = 10.dp, horizontal = 14.dp)
                                                    .testTag("settings_retry_failed_lyrics_button"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = strings.retryFailedLyricsButton,
                                                    color = Color(0xFFF43F5E),
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.cardElevated)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.autoDownloadNewLyricsTitle,
                                    color = palette.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = strings.autoDownloadNewLyricsSubtitle,
                                    color = AmoledTextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Switch(
                                checked = autoDownloadNewLyrics,
                                onCheckedChange = onToggleAutoDownloadNewLyrics,
                                modifier = Modifier.testTag("auto_download_new_lyrics_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onAccent,
                                    checkedTrackColor = glowColor,
                                    uncheckedThumbColor = AmoledTextSecondary,
                                    uncheckedTrackColor = palette.cardHighlight
                                )
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = autoDownloadNewLyrics,
                            enter = expandVertically(
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
                            ) + fadeIn(tween(220)),
                            exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(tween(160))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.card)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.autoDownloadWifiOnlyTitle,
                                        color = AmoledTextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = autoDownloadLyricsWifiOnly,
                                        onCheckedChange = onToggleAutoDownloadWifiOnly,
                                        modifier = Modifier.testTag("auto_download_wifi_only_switch"),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = palette.onAccent,
                                            checkedTrackColor = glowColor,
                                            uncheckedThumbColor = AmoledTextSecondary,
                                            uncheckedTrackColor = palette.cardHighlight
                                        )
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.card)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.autoDownloadChargingIdleOnlyTitle,
                                        color = AmoledTextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = autoDownloadChargingIdleOnly,
                                        onCheckedChange = onToggleAutoDownloadChargingIdleOnly,
                                        modifier = Modifier.testTag("auto_download_charging_idle_only_switch"),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = palette.onAccent,
                                            checkedTrackColor = glowColor,
                                            uncheckedThumbColor = AmoledTextSecondary,
                                            uncheckedTrackColor = palette.cardHighlight
                                        )
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.cardElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                            .bounceClick(onClick = { onShowLyricsSearchLogDialogChange(true) })
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("settings_open_lyrics_trace_log_button"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.lyricsSearchLogTitle,
                                color = palette.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = strings.lyricsSearchLogSubtitle,
                                color = AmoledTextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(glowColor.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${traceEntries.size}",
                                color = palette.readableAccent(glowColor, forText = true),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (showLyricsSearchLogDialog) {
                        LyricsSearchLogDialog(
                            entries = traceEntries,
                            glowColor = glowColor,
                            isRunningProfileComparison = isRunningProfileComparison,
                            profileComparisonReport = profileComparisonReport,
                            onRunProfileComparison = onRunProfileComparison,
                            onClearLog = {
                                LyricsSearchTraceLogger.clear()
                                onClearLyricsSearchLog()
                            },
                            onDismiss = { onShowLyricsSearchLogDialogChange(false) }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.cardElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.settingsOnlineMetadataTitle,
                                    color = palette.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = strings.settingsOnlineMetadataSubtitle,
                                    color = AmoledTextSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Switch(
                                checked = onlineMetadataLookupEnabled,
                                onCheckedChange = onToggleOnlineMetadataLookupEnabled,
                                modifier = Modifier.testTag("settings_online_metadata_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onAccent,
                                    checkedTrackColor = glowColor,
                                    uncheckedThumbColor = AmoledTextSecondary,
                                    uncheckedTrackColor = palette.cardHighlight
                                )
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.card)
                                .bounceClick(onClick = { onShowOnlineDataSourcesDialogChange(true) })
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("settings_data_sources_item"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.settingsDataSourcesItemTitle,
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "MusicBrainz • CAA • iTunes • Deezer",
                                color = palette.readableAccent(glowColor, forText = true),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (showOnlineDataSourcesDialog) {
                        OnlineDataSourcesInfoDialog(
                            onDismiss = { onShowOnlineDataSourcesDialogChange(false) }
                        )
                    }
                }
}

@Composable
private fun SettingsListenTogetherCardContent(
    highlightLanSection: Boolean,
    lanCacheBytes: Long,
    freeSpaceBytes: Long,
    lanMaxCacheLimitBytes: Long,
    lanAvailableMaxCacheBytes: Long,
    lanAutoApproveTrackSend: Boolean,
    lanDownloadFolderUri: String?,
    glowColor: Color,
    cardBg: Color,
    cardBorder: Color,
    onUpdateLanMaxCacheLimitBytes: (Long) -> Unit,
    onClearLanCache: () -> Unit,
    onToggleLanAutoApproveTrackSend: (Boolean) -> Unit,
    onPickLanDownloadFolder: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors

    val pulseAlpha = if (highlightLanSection) {
        val infiniteTransition = rememberInfiniteTransition(label = "LanSectionHighlightPulse")
        val animatedAlpha by infiniteTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "LanHighlightBorderAlpha"
        )
        animatedAlpha
    } else {
        0f
    }

    SettingsGroupCard(
        icon = Icons.Default.WifiTethering,
        title = strings.catListenTogether,
        subtitle = strings.lanSettingsSectionSubtitle,
        glowColor = glowColor,
        cardBg = if (highlightLanSection) palette.cardElevated else cardBg,
        cardBorder = if (highlightLanSection) glowColor.copy(alpha = pulseAlpha) else cardBorder,
        borderWidth = if (highlightLanSection) 2.dp else 1.dp,
        modifier = Modifier.testTag("settings_listen_together_group_card")
    ) {

        val mbUnit = 1024L * 1024L
        val maxAvailBytes = lanAvailableMaxCacheBytes.coerceAtLeast(500L * mbUnit)
        val presetMbSteps = listOf(500L, 1024L, 2048L, 5120L, 10240L, 20480L, 51200L, 102400L)
        val stepValuesBytes = remember(maxAvailBytes) {
            val filtered = presetMbSteps
                .map { it * mbUnit }
                .filter { it < maxAvailBytes }
            (filtered + listOf(-1L)).distinct()
        }
        val currentStepIndex = remember(lanMaxCacheLimitBytes, stepValuesBytes) {
            if (lanMaxCacheLimitBytes <= 0L) {
                stepValuesBytes.lastIndex
            } else {
                val idx = stepValuesBytes.indexOfFirst { it > 0L && it >= lanMaxCacheLimitBytes }
                if (idx >= 0) idx else stepValuesBytes.lastIndex
            }
        }
        val selectedLimitBytes = stepValuesBytes.getOrElse(currentStepIndex) { -1L }
        val limitDisplayLabel = if (selectedLimitBytes <= 0L) {
            "${strings.lanCacheMaximumOption} (${strings.formatStorageSize(maxAvailBytes)})"
        } else {
            strings.formatStorageSize(selectedLimitBytes)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.cardElevated)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.lanCacheMaxLimitLabel,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(glowColor.copy(alpha = 0.20f))
                        .border(1.dp, glowColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = limitDisplayLabel,
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (stepValuesBytes.size > 1) {
                Slider(
                    value = currentStepIndex.toFloat(),
                    onValueChange = { rawIdx ->
                        val idx = rawIdx.roundToInt().coerceIn(0, stepValuesBytes.lastIndex)
                        val chosenBytes = stepValuesBytes[idx]
                        if (chosenBytes != lanMaxCacheLimitBytes) {
                            onUpdateLanMaxCacheLimitBytes(chosenBytes)
                        }
                    },
                    valueRange = 0f..stepValuesBytes.lastIndex.toFloat(),
                    steps = (stepValuesBytes.size - 2).coerceAtLeast(0),
                    modifier = Modifier.testTag("lan_cache_limit_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = palette.textPrimary,
                        activeTrackColor = glowColor,
                        inactiveTrackColor = palette.cardHighlight
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.lanCacheUsedShort(strings.formatStorageSize(lanCacheBytes)),
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    val freeMb = (freeSpaceBytes / mbUnit).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
                    Text(
                        text = strings.lanCacheStatusLine(
                            usedMb = strings.formatStorageSize(lanCacheBytes),
                            freeMb = strings.formatMegabytes(freeMb)
                        ),
                        color = AmoledTextSecondary,
                        fontSize = 11.sp
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.cardHighlight)
                        .bounceClick(onClick = onClearLanCache)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CleaningServices,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.clearCacheButton,
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.cardElevated)
                .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.lanAutoApproveSendTitle,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = strings.lanAutoApproveSendSubtitle,
                    color = AmoledTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Switch(
                checked = lanAutoApproveTrackSend,
                onCheckedChange = onToggleLanAutoApproveTrackSend,
                modifier = Modifier.testTag("settings_lan_auto_approve_switch"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.onAccent,
                    checkedTrackColor = glowColor,
                    uncheckedThumbColor = AmoledTextSecondary,
                    uncheckedTrackColor = palette.cardHighlight
                )
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        val folderDisplayName = remember(lanDownloadFolderUri) {
            formatSafTreeFolderDisplayName(lanDownloadFolderUri)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.cardElevated)
                .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                .bounceClick(onClick = onPickLanDownloadFolder)
                .testTag("settings_lan_download_folder_row")
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = glowColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.lanDownloadFolderTitle,
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = folderDisplayName ?: strings.lanDownloadFolderNotSelected,
                        color = if (folderDisplayName != null) palette.readableAccent(glowColor, forText = true) else AmoledTextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.cardHighlight)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.lanDownloadFolderChooseAction,
                    color = palette.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

    }
}

private fun formatSafTreeFolderDisplayName(uriString: String?): String? {
    if (uriString.isNullOrBlank()) return null
    return runCatching {
        val uri = android.net.Uri.parse(uriString)
        val docId = android.provider.DocumentsContract.getTreeDocumentId(uri)
        val afterColon = docId.substringAfter(':', docId).trim('/')
        afterColon.ifBlank { docId }
    }.getOrNull()
}

@Composable
private fun SettingsInterfaceCardContent(
    tabOrder: List<MainTab>,
    detailOpenMode: DetailOpenMode,
    respectSystemFontScale: Boolean,
    glowColor: Color,
    cardBg: Color,
    cardBorder: Color,
    onUpdateTabOrder: (List<MainTab>) -> Unit,
    onSelectDetailOpenMode: (DetailOpenMode) -> Unit,
    onToggleRespectSystemFontScale: (Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
                SettingsGroupCard(
                    icon = Icons.Default.Layers,
                    title = strings.catInterface,
                    subtitle = strings.interfaceSectionSubtitle,
                    glowColor = glowColor,
                    cardBg = cardBg,
                    cardBorder = cardBorder
                ) {
                    TabOrderReorderSection(
                        tabOrder = tabOrder,
                        glowColor = glowColor,
                        onUpdateTabOrder = onUpdateTabOrder
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    val modes = listOf(
                        Triple(
                            DetailOpenMode.FULL_SCREEN,
                            strings.openModeFullScreenTitle,
                            strings.openModeFullScreenDesc
                        ),
                        Triple(
                            DetailOpenMode.EXPANDABLE_OVERLAY,
                            strings.openModeInlineTitle,
                            strings.openModeInlineDesc
                        )
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        modes.forEach { (mode, title, desc) ->
                            val isSelected = detailOpenMode == mode
                            val rowBg by animateColorAsState(
                                targetValue = if (isSelected) glowColor.copy(alpha = 0.14f) else palette.cardElevated,
                                animationSpec = tween(200),
                                label = "DetailModeBg"
                            )
                            val rowBorder by animateColorAsState(
                                targetValue = if (isSelected) glowColor else palette.border,
                                animationSpec = tween(200),
                                label = "DetailModeBorder"
                            )
                            val iconTint by animateColorAsState(
                                targetValue = if (isSelected) palette.textPrimary else AmoledTextSecondary,
                                animationSpec = tween(200),
                                label = "DetailModeIconTint"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(rowBg)
                                    .border(
                                        1.5.dp,
                                        rowBorder,
                                        RoundedCornerShape(20.dp)
                                    )
                                    .bounceClick(onClick = { onSelectDetailOpenMode(mode) })
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("settings_mode_${mode.name.lowercase(Locale.ROOT)}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (mode == DetailOpenMode.FULL_SCREEN) Icons.Default.ViewAgenda else Icons.Default.Layers,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        color = palette.textPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = desc,
                                        color = AmoledTextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = isSelected,
                                    enter = scaleIn(tween(180)) + fadeIn(tween(180)),
                                    exit = scaleOut(tween(140)) + fadeOut(tween(140))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(palette.textPrimary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = palette.background,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.cardElevated)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = strings.fontScaleLimitNotice,
                            color = AmoledTextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_font_scale_limit_notice")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.respectSystemFontScaleTitle,
                                    color = palette.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = strings.respectSystemFontScaleSubtitle,
                                    color = AmoledTextSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Switch(
                                checked = respectSystemFontScale,
                                onCheckedChange = onToggleRespectSystemFontScale,
                                modifier = Modifier.testTag("respect_system_font_scale_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onAccent,
                                    checkedTrackColor = glowColor,
                                    uncheckedThumbColor = AmoledTextSecondary,
                                    uncheckedTrackColor = palette.cardHighlight
                                )
                            )
                        }
                    }
                }
}

@Composable
private fun SettingsFoldersHeaderCard(
    allFoldersSize: Int,
    includedCount: Int,
    glowColor: Color,
    cardBg: Color,
    cardBorder: Color,
    onSelectAllFolders: () -> Unit,
    onDeselectAllFolders: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
                SettingsGroupCard(
                    icon = Icons.Default.Folder,
                    title = "${strings.musicFoldersLabel} ($includedCount/$allFoldersSize)",
                    subtitle = strings.foldersSectionSubtitle,
                    glowColor = glowColor,
                    cardBg = cardBg,
                    cardBorder = cardBorder
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.textPrimary)
                                .bounceClick(onClick = onSelectAllFolders)
                                .padding(vertical = 9.dp)
                                .testTag("folders_select_all_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.selectAllAction,
                                color = palette.background,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.cardElevated)
                                .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                                .bounceClick(onClick = onDeselectAllFolders)
                                .padding(vertical = 9.dp)
                                .testTag("folders_deselect_all_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.deselectAllAction,
                                color = palette.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
}

@Composable
private fun SettingsFolderItemRow(
    folder: AudioFolder,
    isChecked: Boolean,
    onToggle: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val rowBg by animateColorAsState(
        targetValue = if (isChecked) palette.cardElevated else palette.card,
        animationSpec = tween(180),
        label = "FolderRowBg"
    )
    val rowBorder by animateColorAsState(
        targetValue = if (isChecked) palette.border else palette.divider,
        animationSpec = tween(180),
        label = "FolderRowBorder"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isChecked) palette.textPrimary else AmoledTextTertiary,
        animationSpec = tween(180),
        label = "FolderIconTint"
    )
    val titleColor by animateColorAsState(
        targetValue = if (isChecked) AmoledTextPrimary else AmoledTextSecondary,
        animationSpec = tween(180),
        label = "FolderTitleColor"
    )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(rowBg)
                        .border(
                            1.dp,
                            rowBorder,
                            RoundedCornerShape(20.dp)
                        )
                        .bounceClick(onClick = onToggle)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("folder_filter_item_${folder.name.hashCode()}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.cardHighlight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder.name,
                            color = titleColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${strings.formatTracksCount(folder.trackCount)} • ${folder.path}",
                            color = AmoledTextTertiary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Checkbox(
                        checked = isChecked,
                        onCheckedChange = { onToggle() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = palette.textPrimary,
                            checkmarkColor = palette.background,
                            uncheckedColor = AmoledTextTertiary
                        )
                    )
                }
}

@Composable
private fun SettingsLanguageCardContent(
    appLanguage: AppLanguage,
    glowColor: Color,
    cardBg: Color,
    cardBorder: Color,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
                var languageDropdownExpanded by remember { mutableStateOf(false) }
                SettingsGroupCard(
                    icon = Icons.Default.Language,
                    title = strings.catLanguage,
                    subtitle = strings.languageSectionSubtitle,
                    glowColor = glowColor,
                    cardBg = cardBg,
                    cardBorder = cardBorder
                ) {
                    var languageAnchorWidthPx by remember { mutableIntStateOf(0) }
                    val density = LocalDensity.current

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val maxContainerWidthDp = maxWidth
                        val measuredAnchorWidthDp = with(density) { languageAnchorWidthPx.toDp() }
                        val languageMenuWidthDp = if (measuredAnchorWidthDp > 0.dp) {
                            measuredAnchorWidthDp.coerceAtMost(maxContainerWidthDp)
                        } else {
                            minOf(maxContainerWidthDp, 420.dp)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    if (coords.size.width > 0) {
                                        languageAnchorWidthPx = coords.size.width
                                    }
                                }
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.cardElevated)
                                .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                                .bounceClick { languageDropdownExpanded = true }
                                .padding(horizontal = 16.dp, vertical = 13.dp)
                                .testTag("settings_language_dropdown_trigger"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(glowColor.copy(alpha = 0.22f))
                                        .border(1.dp, glowColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = appLanguage.badge,
                                        color = palette.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Text(
                                    text = appLanguage.nativeName,
                                    color = palette.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = AmoledTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        CompactScrollableLanguageDropdownMenu(
                            expanded = languageDropdownExpanded,
                            selectedLanguage = appLanguage,
                            menuWidthDp = languageMenuWidthDp,
                            accentColor = glowColor,
                            selectedBadgeTextColor = palette.textPrimary,
                            containerBg = palette.card,
                            borderColor = palette.border,
                            onDismissRequest = { languageDropdownExpanded = false },
                            onSelectLanguage = { lang ->
                                languageDropdownExpanded = false
                                onSelectLanguage(lang)
                            }
                        )
                    }
                }
}

@Composable
private fun AppThemeModeCard(
    mode: AppThemeMode,
    isSelected: Boolean,
    accentColor: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    val cardBg by animateColorAsState(
        targetValue = if (isSelected) accentColor.copy(alpha = if (palette.isLight) 0.12f else 0.16f) else palette.cardElevated,
        animationSpec = tween(200),
        label = "AppThemeCardBg"
    )
    val cardBorder by animateColorAsState(
        targetValue = if (isSelected) accentColor else palette.border,
        animationSpec = tween(200),
        label = "AppThemeCardBorder"
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(cardBg)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = cardBorder,
                shape = RoundedCornerShape(20.dp)
            )
            .bounceClick(onClick = onClick)
            .testTag("app_theme_mode_${mode.name.lowercase(Locale.ROOT)}")
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            AppThemeMiniPhonePreview(
                mode = mode,
                accentColor = accentColor
            )
            AnimatedContent(
                targetState = isSelected,
                transitionSpec = {
                    (scaleIn(tween(180)) + fadeIn(tween(180)))
                        .togetherWith(scaleOut(tween(140)) + fadeOut(tween(140)))
                },
                label = "AppThemeCardCheckBadge"
            ) { selected ->
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = onAccentContrastColor(accentColor),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .border(1.dp, palette.border, CircleShape)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AppThemeMiniPhonePreview(
    mode: AppThemeMode,
    accentColor: Color
) {
    val isLightMode = mode.isLight
    val isCoverGradient = mode.isCoverPlayerBackground

    val bgBrush = when (mode) {
        AppThemeMode.DARK_COVER -> Brush.linearGradient(
            colors = listOf(Color(0xFF4A2B6F), Color(0xFF2C1645), Color(0xFF140B21)),
            start = Offset.Zero,
            end = Offset(120f, 160f)
        )
        AppThemeMode.DARK_CONTRAST -> Brush.verticalGradient(
            listOf(Color(0xFF000000), Color(0xFF000000))
        )
        AppThemeMode.LIGHT_COVER -> Brush.linearGradient(
            colors = listOf(Color(0xFFE8D4FF), Color(0xFFF3EBFF), Color(0xFFFAF6FF)),
            start = Offset.Zero,
            end = Offset(120f, 160f)
        )
        AppThemeMode.LIGHT_CONTRAST -> Brush.verticalGradient(
            listOf(Color(0xFFFFFFFF), Color(0xFFFFFFFF))
        )
    }

    val phoneBorderColor = if (isLightMode) Color(0xFFD6DAE3) else Color(0xFF323244)
    val innerCardBg = when (mode) {
        AppThemeMode.DARK_COVER -> Color.White.copy(alpha = 0.14f)
        AppThemeMode.DARK_CONTRAST -> Color(0xFF161620)
        AppThemeMode.LIGHT_COVER -> Color.Black.copy(alpha = 0.08f)
        AppThemeMode.LIGHT_CONTRAST -> Color(0xFFF1F3F8)
    }
    val textLinePrimary = if (isLightMode) Color(0xFF16171C) else Color(0xFFF4F4F8)
    val textLineSecondary = if (isLightMode) Color(0xFF7B8090) else Color(0xFF8E90A2)

    Box(
        modifier = Modifier
            .width(46.dp)
            .height(60.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgBrush)
            .border(1.dp, phoneBorderColor, RoundedCornerShape(10.dp))
    ) {
        if (!isCoverGradient) {

            val glowAlpha = if (isLightMode) 0.28f else 0.48f
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(9.dp)
                    .align(Alignment.CenterStart)
                    .background(
                        Brush.horizontalGradient(
                            listOf(accentColor.copy(alpha = glowAlpha), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(9.dp)
                    .align(Alignment.CenterEnd)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, accentColor.copy(alpha = glowAlpha))
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(accentColor, Color(0xFF7A22FF))
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(5.dp))
                    .background(innerCardBg)
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(textLinePrimary)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.52f)
                        .height(2.dp)
                        .clip(CircleShape)
                        .background(textLineSecondary)
                )
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    glowColor: Color,
    cardBg: Color,
    cardBorder: Color,
    borderWidth: Dp = 1.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(cardBg)
            .border(borderWidth, cardBorder, RoundedCornerShape(26.dp))
            .animateContentSize(animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = glowColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                color = AmoledTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            color = AmoledTextSecondary,
            fontSize = 12.sp
        )

        Spacer(modifier = Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun TabOrderReorderSection(
    tabOrder: List<MainTab>,
    glowColor: Color,
    onUpdateTabOrder: (List<MainTab>) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val density = LocalDensity.current
    val hapticFeedback = LocalHapticFeedback.current
    val latestOnUpdateTabOrder by rememberUpdatedState(onUpdateTabOrder)
    val spacingPx = with(density) { 6.dp.toPx() }
    var measuredRowHeightPx by remember { mutableFloatStateOf(with(density) { 44.dp.toPx() }) }
    val localOrder = remember { mutableStateListOf<MainTab>().apply { addAll(tabOrder) } }
    var draggingTab by remember { mutableStateOf<MainTab?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(tabOrder) {
        if (draggingTab == null && localOrder.toList() != tabOrder) {
            localOrder.clear()
            localOrder.addAll(tabOrder)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.cardElevated)
            .border(1.dp, palette.border, RoundedCornerShape(18.dp))
            .padding(12.dp)
            .testTag("settings_tab_order_section")
    ) {
        Text(
            text = strings.tabOrderTitle,
            color = palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = strings.tabOrderSubtitle,
            color = AmoledTextSecondary,
            fontSize = 11.sp
        )
        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            localOrder.forEachIndexed { index, tab ->
                key(tab) {
                    val isDragging = draggingTab == tab
                    val tabTitle = when (tab) {
                        MainTab.PLAYLISTS -> strings.playlistsTab
                        MainTab.ALBUMS -> strings.albumsTab
                        MainTab.TRACKS -> strings.tracksTab
                        MainTab.ARTISTS -> strings.artistsTab
                    }

                    val tabRowBg by animateColorAsState(
                        targetValue = if (isDragging) palette.cardHighlight else palette.card,
                        animationSpec = tween(180),
                        label = "TabOrderRowBg"
                    )
                    val tabRowBorder by animateColorAsState(
                        targetValue = if (isDragging) glowColor else if (index == 0) glowColor.copy(alpha = 0.55f) else palette.border,
                        animationSpec = tween(180),
                        label = "TabOrderRowBorder"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                if (coords.size.height > 0) {
                                    measuredRowHeightPx = coords.size.height.toFloat()
                                }
                            }
                            .zIndex(if (isDragging) 2f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                                scaleX = if (isDragging) 1.03f else 1f
                                scaleY = if (isDragging) 1.03f else 1f
                                shadowElevation = if (isDragging) with(density) { 12.dp.toPx() } else 0f
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(tabRowBg)
                            .border(
                                1.dp,
                                tabRowBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .semantics {
                                customActions = buildList {
                                    if (index > 0) {
                                        add(
                                            CustomAccessibilityAction(label = strings.moveUpAction) {
                                                val currentIdx = localOrder.indexOf(tab)
                                                if (currentIdx > 0) {
                                                    val moved = localOrder.removeAt(currentIdx)
                                                    localOrder.add(currentIdx - 1, moved)
                                                    onUpdateTabOrder(localOrder.toList())
                                                    true
                                                } else {
                                                    false
                                                }
                                            }
                                        )
                                    }
                                    if (index < localOrder.lastIndex) {
                                        add(
                                            CustomAccessibilityAction(label = strings.moveDownAction) {
                                                val currentIdx = localOrder.indexOf(tab)
                                                if (currentIdx in 0 until localOrder.lastIndex) {
                                                    val moved = localOrder.removeAt(currentIdx)
                                                    localOrder.add(currentIdx + 1, moved)
                                                    onUpdateTabOrder(localOrder.toList())
                                                    true
                                                } else {
                                                    false
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                            .pointerInput(tab) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingTab = tab
                                        dragOffsetY = 0f
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDragEnd = {
                                        val finalOrder = localOrder.toList()
                                        draggingTab = null
                                        dragOffsetY = 0f
                                        latestOnUpdateTabOrder(finalOrder)
                                    },
                                    onDragCancel = {
                                        val finalOrder = localOrder.toList()
                                        draggingTab = null
                                        dragOffsetY = 0f
                                        latestOnUpdateTabOrder(finalOrder)
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetY += dragAmount.y
                                        val stepPx = (measuredRowHeightPx + spacingPx).coerceAtLeast(1f)
                                        val currentIndex = localOrder.indexOf(tab)
                                        if (currentIndex != -1) {
                                            val steps = (dragOffsetY / stepPx).roundToInt()
                                            val targetIndex = (currentIndex + steps).coerceIn(0, localOrder.lastIndex)
                                            if (targetIndex != currentIndex) {
                                                val moved = localOrder.removeAt(currentIndex)
                                                localOrder.add(targetIndex, moved)
                                                dragOffsetY -= (targetIndex - currentIndex) * stepPx
                                                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    }
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("tab_order_item_${tab.name.lowercase(Locale.ROOT)}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DragHandle,
                                contentDescription = null,
                                tint = if (isDragging || index == 0) glowColor else AmoledTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "${index + 1}. $tabTitle",
                                color = palette.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (index == 0 || isDragging) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FirstLaunchLanguageDialog(
    initialLanguage: AppLanguage,
    onConfirmLanguage: (AppLanguage) -> Unit
) {
    var pickedLanguage by remember(initialLanguage) { mutableStateOf(initialLanguage) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    val previewStrings = stringsForLanguage(pickedLanguage)
    val palette = AppTheme.colors
    val accentViolet = Color(0xFF7A22FF)
    val accentCyan = if (palette.isLight) Color(0xFF0284C7) else Color(0xFF38BDF8)

    AlertDialog(
        onDismissRequest = { onConfirmLanguage(pickedLanguage) },
        modifier = Modifier.widthIn(max = 640.dp),
        containerColor = palette.card,
            titleContentColor = palette.textPrimary,
            textContentColor = AmoledTextSecondary,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        tint = accentCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = previewStrings.chooseLanguageDialogTitle,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            },
            text = {
                val dialogScrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .verticalFadingEdge(dialogScrollState, topEdgeHeight = 14.dp, bottomEdgeHeight = 14.dp)
                        .verticalScroll(dialogScrollState),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = previewStrings.chooseLanguageDialogSubtitle,
                        color = AmoledTextSecondary,
                        fontSize = 13.sp
                    )

                    var dialogAnchorWidthPx by remember { mutableIntStateOf(0) }
                    val density = LocalDensity.current

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val maxDialogAnchorWidthDp = maxWidth
                        val measuredDialogAnchorDp = with(density) { dialogAnchorWidthPx.toDp() }
                        val dialogMenuWidthDp = if (measuredDialogAnchorDp > 0.dp) {
                            measuredDialogAnchorDp.coerceAtMost(maxDialogAnchorWidthDp)
                        } else {
                            minOf(maxDialogAnchorWidthDp, 460.dp)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    if (coords.size.width > 0) {
                                        dialogAnchorWidthPx = coords.size.width
                                    }
                                }
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.cardElevated)
                                .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                                .bounceClick { dropdownExpanded = true }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(accentViolet.copy(alpha = 0.25f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = pickedLanguage.badge,
                                        color = accentCyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Text(
                                    text = pickedLanguage.nativeName,
                                    color = palette.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = AmoledTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        CompactScrollableLanguageDropdownMenu(
                            expanded = dropdownExpanded,
                            selectedLanguage = pickedLanguage,
                            menuWidthDp = dialogMenuWidthDp,
                            accentColor = accentViolet,
                            selectedBadgeTextColor = accentCyan,
                            checkmarkTint = accentCyan,
                            containerBg = palette.cardElevated,
                            borderColor = palette.border,
                            onDismissRequest = { dropdownExpanded = false },
                            onSelectLanguage = { lang ->
                                dropdownExpanded = false
                                pickedLanguage = lang
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onConfirmLanguage(pickedLanguage) },
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentViolet.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = previewStrings.confirmAction,
                        color = accentCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
}

@Composable
fun GradientSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    stops: List<Color>,
    thumbColor: Color,
    contentDescription: String? = null,
    testTag: String? = null
) {
    val palette = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val minVal = valueRange.start
    val maxVal = valueRange.endInclusive
    val span = (maxVal - minVal).coerceAtLeast(0.0001f)
    val fraction = ((value - minVal) / span).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .semantics(mergeDescendants = true) {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = value,
                    range = valueRange,
                    steps = steps
                )
                setProgress { targetValue ->
                    val clamped = targetValue.coerceIn(minVal, maxVal)
                    if (clamped != value) {
                        onValueChange(clamped)
                        onValueChangeFinished?.invoke()
                        true
                    } else {
                        false
                    }
                }
            }
            .pointerInput(valueRange) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val rPx = 13.dp.toPx()
                    val totalW = size.width.toFloat()
                    val usableSpan = (totalW - 2f * rPx).coerceAtLeast(1f)
                    fun updateFromOffset(pos: Offset) {
                        val newFraction = ((pos.x - rPx) / usableSpan).coerceIn(0f, 1f)
                        val newValue = minVal + newFraction * span
                        latestOnValueChange(newValue.coerceIn(minVal, maxVal))
                    }
                    updateFromOffset(down.position)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (change.pressed) {
                            change.consume()
                            updateFromOffset(change.position)
                        }
                    } while (event.changes.any { it.pressed })
                    latestOnValueChangeFinished?.invoke()
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rPx = 13.dp.toPx()
            val trackHeightPx = 16.dp.toPx()
            val trackTop = (size.height - trackHeightPx) / 2f
            val trackCorner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)
            val trackSize = androidx.compose.ui.geometry.Size(size.width, trackHeightPx)
            val trackTopLeft = Offset(0f, trackTop)

            drawRoundRect(
                color = palette.cardElevated,
                topLeft = trackTopLeft,
                size = trackSize,
                cornerRadius = trackCorner
            )

            if (stops.isNotEmpty()) {
                val gradientBrush = if (stops.size == 1) {
                    androidx.compose.ui.graphics.SolidColor(stops.first())
                } else {
                    Brush.horizontalGradient(
                        colors = stops,
                        startX = rPx,
                        endX = (size.width - rPx).coerceAtLeast(rPx + 1f),
                        tileMode = TileMode.Clamp
                    )
                }
                drawRoundRect(
                    brush = gradientBrush,
                    topLeft = trackTopLeft,
                    size = trackSize,
                    cornerRadius = trackCorner
                )
            }

            drawRoundRect(
                color = palette.border,
                topLeft = trackTopLeft,
                size = trackSize,
                cornerRadius = trackCorner,
                style = Stroke(width = 1.dp.toPx())
            )

            val usableSpan = (size.width - 2f * rPx).coerceAtLeast(0f)
            val cx = rPx + fraction * usableSpan
            val cy = size.height / 2f
            val thumbCenter = Offset(cx, cy)

            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = 12.dp.toPx(),
                center = thumbCenter
            )

            drawCircle(
                color = thumbColor,
                radius = 9.dp.toPx(),
                center = thumbCenter
            )

            drawCircle(
                color = Color.White,
                radius = 9.dp.toPx(),
                center = thumbCenter,
                style = Stroke(width = 2.4.dp.toPx())
            )
        }
    }
}

@Composable
private fun CustomThemeColorPicker(
    customColorArgb: Int,
    brightness: Float,
    onPreviewCustomTheme: (Int, Float) -> Unit,
    onCommitCustomTheme: (Int, Float) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val latestOnPreviewCustomTheme by rememberUpdatedState(onPreviewCustomTheme)
    val latestOnCommitCustomTheme by rememberUpdatedState(onCommitCustomTheme)
    val initialHsv = remember { CustomThemeHsvSessionStore.resolveInitial(customColorArgb) }

    var hue by rememberSaveable { mutableFloatStateOf(initialHsv.hue.coerceIn(0f, 360f)) }
    var saturation by rememberSaveable { mutableFloatStateOf(initialHsv.saturation.coerceIn(0f, 1f)) }
    var value by rememberSaveable { mutableFloatStateOf(initialHsv.value.coerceIn(0.2f, 1f)) }
    var localBrightness by rememberSaveable { mutableFloatStateOf(brightness.coerceIn(0.2f, 1.0f)) }

    LaunchedEffect(brightness) {
        val clampedB = brightness.coerceIn(0.2f, 1.0f)
        if (kotlin.math.abs(localBrightness - clampedB) > 0.0005f) {
            localBrightness = clampedB
        }
    }

    fun currentArgb(h: Float = hue, s: Float = saturation, v: Float = value): Int {
        return customHsvToArgb(h, s, v)
    }

    LaunchedEffect(customColorArgb) {
        val current = CustomThemeHsvState(hue = hue, saturation = saturation, value = value)
        if (current.toArgb() != customColorArgb) {
            val synced = syncCustomHsvWithExternalArgb(current, customColorArgb)
            hue = synced.hue
            saturation = synced.saturation
            value = synced.value
            CustomThemeHsvSessionStore.save(synced)
        }
    }

    val pureHueColor = remember(hue) {
        Color(customHsvToArgb(hue, 1f, 1f))
    }
    val previewPair = remember(hue, saturation, value, localBrightness) {
        com.dentarune.player.ui.glow.AmbientGlowExtractor.buildCustomGlowColors(
            baseArgb = currentArgb(hue, saturation, value),
            brightness = localBrightness,
            explicitHue = hue,
            explicitSaturation = saturation,
            explicitValue = value
        )
    }

    val brightnessStops = remember(hue, saturation, value) {
        val baseArgb = currentArgb(hue, saturation, value)
        val steps = 9
        (0 until steps).map { i ->
            val b = 0.2f + (0.8f * i / (steps - 1).toFloat())
            com.dentarune.player.ui.glow.AmbientGlowExtractor.buildCustomGlowColors(
                baseArgb = baseArgb,
                brightness = b,
                explicitHue = hue,
                explicitSaturation = saturation,
                explicitValue = value
            ).primary
        }
    }

    val rainbowColors = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.cardElevated)
            .border(1.dp, palette.border, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .testTag("custom_color_2d_square")
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val rx = 12.dp.toPx()
                        val ry = 12.dp.toPx()
                        val usableW = (size.width.toFloat() - 2f * rx).coerceAtLeast(1f)
                        val usableH = (size.height.toFloat() - 2f * ry).coerceAtLeast(1f)
                        fun updateFromOffset(pos: Offset) {
                            saturation = ((pos.x - rx) / usableW).coerceIn(0f, 1f)
                            val normV = (1f - ((pos.y - ry) / usableH)).coerceIn(0f, 1f)
                            value = (0.2f + 0.8f * normV).coerceIn(0.2f, 1f)
                            CustomThemeHsvSessionStore.save(
                                CustomThemeHsvState(hue = hue, saturation = saturation, value = value)
                            )
                            latestOnPreviewCustomTheme(currentArgb(hue, saturation, value), localBrightness)
                        }
                        updateFromOffset(down.position)
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (change.pressed) {
                                change.consume()
                                updateFromOffset(change.position)
                            }
                        } while (event.changes.any { it.pressed })
                        CustomThemeHsvSessionStore.save(
                            CustomThemeHsvState(hue = hue, saturation = saturation, value = value)
                        )
                        latestOnCommitCustomTheme(currentArgb(hue, saturation, value), localBrightness)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rx = 12.dp.toPx()
                val ry = 12.dp.toPx()
                val trackCorner = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                val trackSize = androidx.compose.ui.geometry.Size(size.width, size.height)
                val trackTopLeft = Offset.Zero

                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.White, pureHueColor),
                        startX = rx,
                        endX = (size.width - rx).coerceAtLeast(rx + 1f),
                        tileMode = TileMode.Clamp
                    ),
                    topLeft = trackTopLeft,
                    size = trackSize,
                    cornerRadius = trackCorner
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f)),
                        startY = ry,
                        endY = (size.height - ry).coerceAtLeast(ry + 1f),
                        tileMode = TileMode.Clamp
                    ),
                    topLeft = trackTopLeft,
                    size = trackSize,
                    cornerRadius = trackCorner
                )

                drawRoundRect(
                    color = palette.border,
                    topLeft = trackTopLeft,
                    size = trackSize,
                    cornerRadius = trackCorner,
                    style = Stroke(width = 1.dp.toPx())
                )

                val usableW = (size.width - 2f * rx).coerceAtLeast(0f)
                val usableH = (size.height - 2f * ry).coerceAtLeast(0f)
                val cx = rx + saturation.coerceIn(0f, 1f) * usableW
                val normV = ((value - 0.2f) / 0.8f).coerceIn(0f, 1f)
                val cy = ry + (1f - normV) * usableH
                val thumbCenter = Offset(cx, cy)

                drawCircle(
                    color = Color.Black.copy(alpha = 0.55f),
                    radius = 12.dp.toPx(),
                    center = thumbCenter
                )
                drawCircle(
                    color = previewPair.primary,
                    radius = 9.dp.toPx(),
                    center = thumbCenter
                )
                drawCircle(
                    color = Color.White,
                    radius = 9.dp.toPx(),
                    center = thumbCenter,
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.customColorHueLabel,
                    color = AmoledTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${hue.roundToInt()}°",
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .testTag("custom_color_hue_bar")
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val rPx = 11.dp.toPx()
                            val usableSpan = (size.width.toFloat() - 2f * rPx).coerceAtLeast(1f)
                            fun updateHueFromOffset(pos: Offset) {
                                val norm = ((pos.x - rPx) / usableSpan).coerceIn(0f, 1f)
                                hue = (norm * 360f).coerceIn(0f, 360f)
                                CustomThemeHsvSessionStore.save(
                                    CustomThemeHsvState(hue = hue, saturation = saturation, value = value)
                                )
                                latestOnPreviewCustomTheme(currentArgb(hue, saturation, value), localBrightness)
                            }
                            updateHueFromOffset(down.position)
                            do {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (change.pressed) {
                                    change.consume()
                                    updateHueFromOffset(change.position)
                                }
                            } while (event.changes.any { it.pressed })
                            CustomThemeHsvSessionStore.save(
                                CustomThemeHsvState(hue = hue, saturation = saturation, value = value)
                            )
                            latestOnCommitCustomTheme(currentArgb(hue, saturation, value), localBrightness)
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val rPx = 11.dp.toPx()
                    val trackHeightPx = 16.dp.toPx()
                    val trackTop = (size.height - trackHeightPx) / 2f
                    val trackCorner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)
                    val trackSize = androidx.compose.ui.geometry.Size(size.width, trackHeightPx)
                    val trackTopLeft = Offset(0f, trackTop)

                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = rainbowColors,
                            startX = rPx,
                            endX = (size.width - rPx).coerceAtLeast(rPx + 1f),
                            tileMode = TileMode.Clamp
                        ),
                        topLeft = trackTopLeft,
                        size = trackSize,
                        cornerRadius = trackCorner
                    )

                    drawRoundRect(
                        color = palette.border,
                        topLeft = trackTopLeft,
                        size = trackSize,
                        cornerRadius = trackCorner,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    val usableSpan = (size.width - 2f * rPx).coerceAtLeast(0f)
                    val cx = rPx + (hue / 360f).coerceIn(0f, 1f) * usableSpan
                    val cy = size.height / 2f
                    val thumbCenter = Offset(cx, cy)

                    drawCircle(
                        color = Color.Black.copy(alpha = 0.55f),
                        radius = 11.dp.toPx(),
                        center = thumbCenter
                    )
                    drawCircle(
                        color = pureHueColor,
                        radius = 8.dp.toPx(),
                        center = thumbCenter
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 8.dp.toPx(),
                        center = thumbCenter,
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.customColorBrightnessLabel,
                    color = AmoledTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${(localBrightness * 100).roundToInt()}%",
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            GradientSlider(
                value = localBrightness,
                valueRange = 0.2f..1.0f,
                onValueChange = { newVal ->
                    localBrightness = newVal.coerceIn(0.2f, 1.0f)
                    latestOnPreviewCustomTheme(currentArgb(hue, saturation, value), localBrightness)
                },
                onValueChangeFinished = {
                    latestOnCommitCustomTheme(currentArgb(hue, saturation, value), localBrightness)
                },
                stops = brightnessStops,
                thumbColor = previewPair.primary,
                contentDescription = strings.customColorBrightnessLabel,
                testTag = "custom_color_brightness_slider",
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            previewPair.primary.copy(alpha = 0.22f),
                            previewPair.secondary.copy(alpha = 0.16f),
                            palette.card
                        )
                    )
                )
                .border(1.dp, previewPair.primary.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(previewPair.primary, previewPair.secondary)
                            )
                        )
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = strings.customColorPreviewTitle,
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(
                            Locale.ROOT,
                            "#%06X",
                            0xFFFFFF and previewPair.primary.toArgb()
                        ),
                        color = AmoledTextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(previewPair.primary)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = onAccentContrastColor(previewPair.primary),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactScrollableLanguageDropdownMenu(
    expanded: Boolean,
    selectedLanguage: AppLanguage,
    menuWidthDp: Dp,
    accentColor: Color,
    selectedBadgeTextColor: Color,
    checkmarkTint: Color = accentColor,
    containerBg: Color,
    borderColor: Color,
    onDismissRequest: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    val listState = rememberLazyListState()
    val languages = AppLanguage.entries

    LaunchedEffect(expanded, selectedLanguage) {
        if (expanded) {
            val selectedIdx = languages.indexOf(selectedLanguage).coerceAtLeast(0)
            val targetScrollIdx = (selectedIdx - 2).coerceIn(0, (languages.size - 1).coerceAtLeast(0))
            listState.scrollToItem(targetScrollIdx)
        }
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = Modifier
            .width(menuWidthDp)
            .heightIn(max = 280.dp)
            .background(containerBg)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
    ) {
        SpringPopupContent {

        val scrollFraction by remember {
                derivedStateOf {
                    val total = languages.size.coerceAtLeast(1)
                    val visibleCount = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
                    val maxFirstIndex = (total - visibleCount).coerceAtLeast(1)
                    (listState.firstVisibleItemIndex.toFloat() / maxFirstIndex.toFloat()).coerceIn(0f, 1f)
                }
            }
            val thumbHeightFraction by remember {
                derivedStateOf {
                    val total = languages.size.coerceAtLeast(1)
                    val visibleCount = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(5)
                    (visibleCount.toFloat() / total.toFloat()).coerceIn(0.22f, 1f)
                }
            }

            Box(
                modifier = Modifier
                    .width(menuWidthDp)
                    .height(270.dp)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(end = 6.dp)
                        .verticalFadingEdge(listState, topEdgeHeight = 14.dp, bottomEdgeHeight = 14.dp),
                    contentPadding = PaddingValues(vertical = 4.dp, horizontal = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(
                        items = languages,
                        key = { it.code }
                    ) { lang ->
                        val isSelected = lang == selectedLanguage
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) accentColor.copy(alpha = 0.16f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    onSelectLanguage(lang)
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("lang_chip_${lang.code}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (isSelected) accentColor.copy(alpha = 0.28f)
                                            else AppTheme.colors.textPrimary.copy(alpha = 0.07f)
                                        )
                                        .padding(horizontal = 7.dp, vertical = 3.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = lang.badge,
                                        color = if (isSelected) selectedBadgeTextColor else AmoledTextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = lang.nativeName,
                                    color = if (isSelected) AppTheme.colors.textPrimary else AmoledTextSecondary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (isSelected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = checkmarkTint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                val trackHeightDp = 250.dp
                val thumbHeightDp = (trackHeightDp.value * thumbHeightFraction).dp.coerceAtLeast(36.dp)
                val maxThumbOffsetDp = (trackHeightDp - thumbHeightDp).coerceAtLeast(0.dp)
                val thumbOffsetTopDp = (maxThumbOffsetDp.value * scrollFraction).dp

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 4.dp)
                        .width(3.5.dp)
                        .height(trackHeightDp)
                        .clip(CircleShape)
                        .background(AppTheme.colors.textPrimary.copy(alpha = 0.08f))
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = thumbOffsetTopDp)
                            .width(3.5.dp)
                            .height(thumbHeightDp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.72f))
                    )
                }
            }
        }
    }
}

@Composable
fun LyricsSearchLogDialog(
    entries: List<LyricsTraceEntry>,
    glowColor: Color,
    isRunningProfileComparison: Boolean,
    profileComparisonReport: LyricsProfileComparisonReport?,
    onRunProfileComparison: () -> Unit,
    onClearLog: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val reversedEntries = remember(entries) { entries.asReversed() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 640.dp)
                .heightIn(min = 320.dp, max = 640.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(palette.card)
                .border(1.dp, glowColor.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                .padding(18.dp)
                .testTag("lyrics_search_log_dialog")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.lyricsSearchLogTitle,
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = strings.lyricsSearchLogSubtitle,
                        color = AmoledTextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_lyrics_trace_log_button")
                ) {
                    Text(
                        text = strings.cancelAction,
                        color = AmoledTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(glowColor.copy(alpha = 0.2f))
                        .border(1.dp, glowColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .bounceClick {
                            val formattedText = buildString {
                                if (profileComparisonReport != null) {
                                    appendLine(
                                        strings.lyricsCompareResultSummary(
                                            total = profileComparisonReport.totalCompared,
                                            matched = profileComparisonReport.matchedCount,
                                            diffs = profileComparisonReport.divergences.size
                                        )
                                    )
                                    profileComparisonReport.divergences.forEach { d ->
                                        appendLine(
                                            "DIFF [${d.trackId}] ${d.trackArtist} - ${d.trackTitle}: BULK=${d.bulkOutcome} vs INTERACTIVE=${d.interactiveOutcome} | ${d.bulkReason}"
                                        )
                                    }
                                    appendLine("---")
                                }
                                append(LyricsSearchTraceLogger.formatAllForClipboard())
                            }
                            runCatching {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("LyricsSearchLog", formattedText))
                                Toast.makeText(context, strings.lyricsLogCopiedToast, Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(vertical = 10.dp, horizontal = 12.dp)
                        .testTag("copy_lyrics_trace_log_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.copyAction,
                        color = palette.readableAccent(glowColor, forText = true),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1.3f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.cardElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .bounceClick(enabled = !isRunningProfileComparison, onClick = onRunProfileComparison)
                        .padding(vertical = 10.dp, horizontal = 10.dp)
                        .testTag("run_profile_comparison_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isRunningProfileComparison) {
                            strings.lyricsCompareRunningText
                        } else {
                            strings.lyricsCompareProfilesAction
                        },
                        color = AmoledTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (entries.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFF43F5E).copy(alpha = 0.14f))
                            .border(1.dp, Color(0xFFF43F5E).copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .bounceClick(onClick = onClearLog)
                            .padding(vertical = 10.dp, horizontal = 10.dp)
                            .testTag("clear_lyrics_trace_log_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.reset,
                            color = Color(0xFFF43F5E),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (profileComparisonReport != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.cardElevated)
                        .border(1.dp, glowColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(10.dp)
                        .testTag("profile_comparison_report_card"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = strings.lyricsCompareResultSummary(
                            total = profileComparisonReport.totalCompared,
                            matched = profileComparisonReport.matchedCount,
                            diffs = profileComparisonReport.divergences.size
                        ),
                        color = palette.readableAccent(glowColor, forText = true),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    profileComparisonReport.divergences.take(6).forEach { diff ->
                        Text(
                            text = "${diff.trackArtist} - ${diff.trackTitle}: BULK=${diff.bulkOutcome} | INTERACTIVE=${diff.interactiveOutcome} (${diff.bulkReason})",
                            color = AmoledTextPrimary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 14.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (reversedEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.lyricsLogEmptyText,
                        color = AmoledTextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.testTag("lyrics_trace_log_empty_text")
                    )
                }
            } else {
                val logListState = rememberLazyListState()
                LazyColumn(
                    state = logListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalFadingEdge(logListState, topEdgeHeight = 16.dp, bottomEdgeHeight = 16.dp)
                        .testTag("lyrics_trace_log_list"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(
                        items = reversedEntries,
                        key = { index, it -> "${index}_${it.timestampMs}_${it.trackId}_${it.providerName}_${it.queryVariant.hashCode()}" }
                    ) { _, entry ->
                        if (entry.outcome == "RUN_SUMMARY") {
                            val checkedVal = entry.httpCode ?: 0
                            val reqsVal = entry.circuitState.removePrefix("reqs=").toIntOrNull() ?: 0
                            val durSecVal = (entry.elapsedMs / 1000L).toInt().coerceAtLeast(0)
                            val stopCode = entry.reason.ifBlank { "COMPLETED" }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(glowColor.copy(alpha = 0.14f))
                                    .border(1.dp, glowColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "[${entry.profile}] ${entry.trackTitle}",
                                    color = palette.readableAccent(glowColor, forText = true),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = strings.lyricsRunLogSummaryLine(
                                        mode = entry.profile,
                                        tracksChecked = checkedVal,
                                        requestsCount = reqsVal,
                                        durationSec = durSecVal,
                                        stopReasonCode = stopCode
                                    ),
                                    color = palette.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            val badgeColor = when (entry.outcome) {
                                "FOUND" -> Color(0xFF10B981)
                                "NOT_FOUND" -> Color(0xFF94A3B8)
                                else -> Color(0xFFF43F5E)
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.cardElevated)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "[${entry.profile}] ${entry.providerName} (${entry.hostKey})",
                                        color = palette.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${entry.outcome} • HTTP ${entry.httpCode?.toString() ?: "-"} • ${entry.elapsedMs}ms",
                                        color = badgeColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Text(
                                    text = "${entry.trackArtist} - ${entry.trackTitle} | q=\"${entry.queryVariant}\"",
                                    color = AmoledTextSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "reason=${entry.reason} | CB=${entry.circuitState}",
                                    color = AmoledTextTertiary,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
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
}

@Composable
private fun SettingsProfileCardContent(
    userProfile: UserProfile,
    friends: List<FriendEntry>,
    glowColor: Color,
    cardBg: Color,
    cardBorder: Color,
    onUpdateDisplayName: (String) -> Unit,
    onAvatarUriSelected: (Uri) -> Unit,
    onAvatarBitmapCropped: (android.graphics.Bitmap) -> Unit = {},
    onClearUserAvatar: () -> Unit,
    onToggleWelcomeGreeting: (Boolean) -> Unit,
    onAddFriendByIdentifier: (identifier: String, optionalName: String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onQuickConnectPayload: (QuickConnectPayload) -> Unit = {},
    onEnsureQuickConnectServerActive: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val readableAccent = palette.readableAccent(glowColor)

    var nameInput by remember(userProfile.displayName) { mutableStateOf(userProfile.displayName) }
    var friendIdInput by rememberSaveable { mutableStateOf("") }
    var friendNameInput by rememberSaveable { mutableStateOf("") }
    var pendingCropAvatarUri by remember { mutableStateOf<Uri?>(null) }
    var showQrNfcDialog by rememberSaveable { mutableStateOf(false) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCropAvatarUri = uri
        }
    }

    val cropUri = pendingCropAvatarUri
    if (cropUri != null) {
        AvatarCropDialog(
            sourceUri = cropUri,
            glowColor = glowColor,
            onConfirmCrop = { croppedBitmap ->
                pendingCropAvatarUri = null
                onAvatarBitmapCropped(croppedBitmap)
            },
            onDismiss = { pendingCropAvatarUri = null }
        )
    }

    if (showQrNfcDialog && userProfile.deviceId.isNotBlank()) {
        val friendUri = remember(userProfile.deviceId, userProfile.displayName) {
            QuickConnectUriCodec.buildFriendUri(
                deviceId = userProfile.deviceId,
                displayName = userProfile.displayName
            )
        }
        QuickConnectQrNfcDialog(
            title = strings.qrNfcDialogTitleFriend,
            displayCode = userProfile.deviceId,
            connectionUri = friendUri,
            fallbackMode = QuickConnectMode.FRIEND,
            glowColor = glowColor,
            onPayloadScanned = { payload ->
                showQrNfcDialog = false
                onQuickConnectPayload(payload)
            },
            onDismiss = { showQrNfcDialog = false },
            onDialogOpened = onEnsureQuickConnectServerActive
        )
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = glowColor,
        unfocusedBorderColor = cardBorder,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        cursorColor = glowColor,
        focusedContainerColor = palette.cardElevated,
        unfocusedContainerColor = palette.cardElevated
    )

    SettingsGroupCard(
        icon = Icons.Default.Person,
        title = strings.profileSectionTitle,
        subtitle = strings.profileSectionSubtitle,
        glowColor = glowColor,
        cardBg = cardBg,
        cardBorder = cardBorder
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .bounceClick {
                        avatarPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .testTag("settings_profile_avatar_button"),
                contentAlignment = Alignment.BottomEnd
            ) {
                UserAvatarBadge(
                    avatarUrl = userProfile.avatarUri,
                    displayName = userProfile.displayName,
                    size = 64.dp,
                    glowColor = glowColor
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(glowColor)
                        .border(1.5.dp, palette.background, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoCamera,
                        contentDescription = strings.profileAvatarChangeButton,
                        tint = onAccentContrastColor(glowColor),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(glowColor.copy(alpha = 0.16f))
                            .border(1.dp, glowColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .bounceClick {
                                avatarPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("settings_profile_change_avatar_pill")
                    ) {
                        Text(
                            text = strings.profileAvatarChangeButton,
                            color = readableAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!userProfile.avatarUri.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardElevated)
                                .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                                .bounceClick(onClick = onClearUserAvatar)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("settings_profile_reset_avatar_pill")
                        ) {
                            Text(
                                text = strings.profileAvatarResetButton,
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (userProfile.deviceId.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardElevated)
                                .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                                .bounceClick {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("device_id", userProfile.deviceId))
                                    Toast.makeText(context, strings.profileDeviceIdCopiedToast, Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("settings_profile_copy_device_id"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${strings.profileDeviceIdLabel}: ${userProfile.deviceId}",
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = strings.copyAction,
                                tint = readableAccent,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(glowColor.copy(alpha = 0.16f))
                                .border(1.dp, glowColor.copy(alpha = 0.48f), RoundedCornerShape(12.dp))
                                .bounceClick { showQrNfcDialog = true }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("settings_profile_qr_nfc_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCode2,
                                contentDescription = strings.qrNfcQuickConnectButton,
                                tint = readableAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = strings.qrNfcQuickConnectButton,
                                color = readableAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = strings.profileDisplayNameLabel,
            color = palette.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                placeholder = {
                    Text(
                        text = strings.profileDisplayNamePlaceholder,
                        color = palette.textTertiary,
                        fontSize = 13.sp
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_profile_name_input")
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (nameInput.trim().isNotEmpty()) glowColor else palette.cardElevated
                    )
                    .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                    .bounceClick(enabled = nameInput.trim().isNotEmpty()) {
                        onUpdateDisplayName(nameInput.trim())
                    }
                    .testTag("settings_profile_name_save"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = strings.saveAction,
                    tint = if (nameInput.trim().isNotEmpty()) onAccentContrastColor(glowColor) else palette.textTertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.cardElevated)
                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.profileWelcomeGreetingTitle,
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = strings.profileWelcomeGreetingSubtitle,
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = userProfile.showWelcomeGreeting,
                onCheckedChange = onToggleWelcomeGreeting,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.background,
                    checkedTrackColor = glowColor,
                    uncheckedThumbColor = palette.textSecondary,
                    uncheckedTrackColor = palette.card
                ),
                modifier = Modifier.testTag("settings_profile_welcome_switch")
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.PersonAdd,
                contentDescription = null,
                tint = readableAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = strings.friendsSectionTitle,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = friendIdInput,
            onValueChange = { friendIdInput = it },
            placeholder = {
                Text(
                    text = strings.friendsAddPlaceholder,
                    color = palette.textTertiary,
                    fontSize = 12.sp
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_friend_id_input")
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = friendNameInput,
                onValueChange = { friendNameInput = it },
                placeholder = {
                    Text(
                        text = strings.friendsAddNamePlaceholder,
                        color = palette.textTertiary,
                        fontSize = 12.sp
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_friend_name_input")
            )
            val canAddFriend = friendIdInput.trim().isNotBlank()
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (canAddFriend) glowColor else palette.cardElevated)
                    .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                    .bounceClick(enabled = canAddFriend) {
                        val idClean = friendIdInput.trim()
                        val nameClean = friendNameInput.trim()
                        if (idClean.isNotBlank()) {
                            onAddFriendByIdentifier(idClean, nameClean)
                            friendIdInput = ""
                            friendNameInput = ""
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("settings_friend_add_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.friendsAddButton,
                    color = if (canAddFriend) onAccentContrastColor(glowColor) else palette.textTertiary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (friends.isEmpty()) {
            Text(
                text = strings.friendsEmptyHint,
                color = palette.textTertiary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                friends.forEach { friend ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.cardElevated)
                            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("settings_friend_row_${friend.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        UserAvatarBadge(
                            avatarUrl = friend.avatarUri,
                            displayName = friend.displayName,
                            size = 38.dp,
                            glowColor = glowColor
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = friend.displayName,
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (friend.deviceId.isNotBlank()) {
                                Text(
                                    text = friend.deviceId,
                                    color = palette.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = { onRemoveFriend(friend.id) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("settings_friend_remove_${friend.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.removeShort,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGoogleDriveCardContent(
    albums: List<Album>,
    driveAccountState: GoogleDriveAccountState,
    driveSelectedAlbumIds: Set<Long>,
    driveSyncProgress: GoogleDriveSyncProgress,
    driveCloudFolders: List<GoogleDriveRemoteFolder>,
    driveDownloadProgress: DriveDownloadProgress,
    driveIsRefreshingCloud: Boolean,
    glowColor: Color,
    cardBg: Color,
    cardBorder: Color,
    onSignInDriveWithTokenOrCode: (String) -> Unit,
    onSignOutDrive: () -> Unit,
    onToggleDriveAlbumSelected: (Long) -> Unit,
    onSetAllDriveAlbumsSelected: (Collection<Long>, Boolean) -> Unit,
    onSyncDriveSelectedAlbums: () -> Unit,
    onRefreshDriveCloudLibrary: () -> Unit,
    onDownloadDriveTrack: (GoogleDriveRemoteFile) -> Unit,
    onDownloadDriveFolder: (GoogleDriveRemoteFolder) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val readableAccent = palette.readableAccent(glowColor)

    var tokenOrCodeInput by rememberSaveable { mutableStateOf("") }
    var releaseFilterMode by rememberSaveable { mutableIntStateOf(0) }
    var showCloudLibraryDialog by rememberSaveable { mutableStateOf(false) }

    val albumsOnlyCount = remember(albums) { albums.count { !it.isSingle } }
    val singlesOnlyCount = remember(albums) { albums.count { it.isSingle } }
    val filteredReleases = remember(albums, releaseFilterMode) {
        when (releaseFilterMode) {
            1 -> albums.filter { !it.isSingle }
            2 -> albums.filter { it.isSingle }
            else -> albums
        }
    }
    val selectedAlbumsCount = remember(albums, driveSelectedAlbumIds) {
        albums.count { it.id in driveSelectedAlbumIds }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = glowColor,
        unfocusedBorderColor = cardBorder,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        cursorColor = glowColor,
        focusedContainerColor = palette.cardElevated,
        unfocusedContainerColor = palette.cardElevated
    )

    if (showCloudLibraryDialog) {
        GoogleDriveCloudLibraryDialog(
            cloudFolders = driveCloudFolders,
            downloadProgress = driveDownloadProgress,
            isRefreshing = driveIsRefreshingCloud,
            glowColor = glowColor,
            onRefresh = onRefreshDriveCloudLibrary,
            onDownloadTrack = onDownloadDriveTrack,
            onDownloadFolder = onDownloadDriveFolder,
            onDismiss = { showCloudLibraryDialog = false }
        )
    }

    SettingsGroupCard(
        icon = Icons.Default.CloudSync,
        title = strings.catGoogleDrive,
        subtitle = strings.driveSectionSubtitle,
        glowColor = glowColor,
        cardBg = cardBg,
        cardBorder = cardBorder,
        modifier = Modifier.testTag("settings_google_drive_group_card")
    ) {
        val context = LocalContext.current
        val uriHandler = LocalUriHandler.current
        val oauthPlaygroundUrl =
            "https://developers.google.com/oauthplayground/#step1&scopes=https%3A%2F%2Fwww.googleapis.com%2Fauth%2Fdrive.file%20https%3A%2F%2Fwww.googleapis.com%2Fauth%2Fuserinfo.profile%20https%3A%2F%2Fwww.googleapis.com%2Fauth%2Fuserinfo.email&url=https%3A%2F%2F&content_type=application%2Fjson&http_method=GET&useDefaultOauthCred=unchecked"

        if (driveAccountState.isConnected) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.cardElevated)
                    .border(1.dp, glowColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(14.dp)
                    .testTag("drive_connected_account_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UserAvatarBadge(
                    avatarUrl = driveAccountState.avatarUrl,
                    displayName = driveAccountState.displayName ?: driveAccountState.email ?: "G",
                    size = 44.dp,
                    glowColor = glowColor
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = driveAccountState.displayName ?: strings.driveConnectedStatusTitle,
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!driveAccountState.email.isNullOrBlank()) {
                        Text(
                            text = driveAccountState.email,
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.cardElevated)
                    .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                    .bounceClick(onClick = onSignOutDrive)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("drive_sign_out_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.driveSignOutButton,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.cardElevated)
                    .border(1.dp, glowColor.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .padding(14.dp)
                    .testTag("drive_setup_instructions_card"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.driveSetupGuideTitle,
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.card)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.driveMethodATitle,
                        color = readableAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(glowColor.copy(alpha = 0.16f))
                            .border(1.dp, glowColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .bounceClick {
                                runCatching { uriHandler.openUri(oauthPlaygroundUrl) }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("drive_guide_open_playground_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "1. ${strings.driveMethodAStep1Button}",
                            color = readableAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = strings.driveMethodAStep1Button,
                            tint = readableAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Text(
                        text = strings.driveMethodAStep2Text,
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                    Text(
                        text = strings.driveMethodAStep3Text,
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(glowColor)
                            .bounceClick {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clipped = clipboard?.primaryClip
                                    ?.takeIf { it.itemCount > 0 }
                                    ?.getItemAt(0)
                                    ?.coerceToText(context)
                                    ?.toString()
                                    ?.trim()
                                    .orEmpty()
                                if (clipped.isNotEmpty()) {
                                    tokenOrCodeInput = clipped
                                    onSignInDriveWithTokenOrCode(clipped)
                                } else if (tokenOrCodeInput.trim().isNotEmpty()) {
                                    onSignInDriveWithTokenOrCode(tokenOrCodeInput.trim())
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("drive_paste_and_connect_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentPaste,
                                contentDescription = null,
                                tint = onAccentContrastColor(glowColor),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.driveMethodAPasteAndConnectButton,
                                color = onAccentContrastColor(glowColor),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = strings.driveTokenSignInToggle,
                color = palette.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = tokenOrCodeInput,
                    onValueChange = { tokenOrCodeInput = it },
                    placeholder = {
                        Text(
                            text = strings.driveTokenInputPlaceholder,
                            color = palette.textTertiary,
                            fontSize = 12.sp
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drive_token_input")
                )
                val canConnectToken = tokenOrCodeInput.trim().isNotEmpty()
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (canConnectToken) glowColor else palette.cardElevated)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .bounceClick(enabled = canConnectToken) {
                            val raw = tokenOrCodeInput.trim()
                            if (raw.isNotEmpty()) {
                                onSignInDriveWithTokenOrCode(raw)
                                tokenOrCodeInput = ""
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("drive_token_connect_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.driveTokenConnectButton,
                        color = if (canConnectToken) onAccentContrastColor(glowColor) else palette.textTertiary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.cardElevated)
                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = strings.driveSyncMemoTitle,
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = strings.driveSyncMemoBullet1,
                color = palette.textSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
            Text(
                text = strings.driveSyncMemoBullet2,
                color = palette.textSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
            Text(
                text = strings.driveSyncMemoBullet3,
                color = palette.textSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "${strings.driveReleasesSectionTitle} ($selectedAlbumsCount/${albums.size})",
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (albums.isEmpty()) {
            Text(
                text = strings.driveNoIncludedReleasesHint,
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        } else {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val filterChips = listOf(
                    Triple(0, strings.allFilterChip(albums.size), "drive_release_filter_all"),
                    Triple(1, strings.albumsFilterChip(albumsOnlyCount), "drive_release_filter_albums"),
                    Triple(2, strings.singlesFilterChip(singlesOnlyCount), "drive_release_filter_singles")
                )
                filterChips.forEach { (mode, label, tag) ->
                    val isChipSelected = releaseFilterMode == mode
                    Box(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isChipSelected) glowColor else palette.cardElevated)
                            .border(
                                width = 1.dp,
                                color = if (isChipSelected) glowColor else cardBorder,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .bounceClick { releaseFilterMode = mode }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag(tag),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isChipSelected) onAccentContrastColor(glowColor) else palette.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isChipSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val visibleIds = remember(filteredReleases) { filteredReleases.map { it.id } }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardElevated)
                        .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                        .bounceClick(enabled = visibleIds.isNotEmpty()) {
                            onSetAllDriveAlbumsSelected(visibleIds, true)
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("drive_select_all_releases_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.selectAllAction,
                        color = readableAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardElevated)
                        .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                        .bounceClick(enabled = visibleIds.isNotEmpty()) {
                            onSetAllDriveAlbumsSelected(visibleIds, false)
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("drive_deselect_all_releases_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.deselectAllAction,
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filteredReleases.isEmpty()) {
                Text(
                    text = strings.driveNoMatchingFilterHint,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filteredReleases.forEach { album ->
                        val isSelectedForSync = album.id in driveSelectedAlbumIds
                        val firstArtistLabel = remember(album.artist, strings.unknownArtistName) {
                            GoogleDriveSyncManager.extractAllArtists(album.displayArtist).firstOrNull()
                                ?: album.localizedArtist(strings)
                        }
                        val releaseBadgeSubtitle = if (album.isSingle) {
                            "${album.cleanDisplayTitle} - Single"
                        } else {
                            "${strings.albumTypeLabel} • ${strings.formatTracks(album.trackCount)}"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.cardElevated)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelectedForSync) glowColor.copy(alpha = 0.55f) else cardBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .bounceClick { onToggleDriveAlbumSelected(album.id) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("drive_sync_release_row_${album.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Checkbox(
                                checked = isSelectedForSync,
                                onCheckedChange = { onToggleDriveAlbumSelected(album.id) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = glowColor,
                                    uncheckedColor = palette.textSecondary,
                                    checkmarkColor = onAccentContrastColor(glowColor)
                                )
                            )
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.cardHighlight)
                                    .border(1.dp, cardBorder, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!album.albumArtUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = album.albumArtUri,
                                        contentDescription = album.cleanDisplayTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Album,
                                        contentDescription = null,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = album.cleanDisplayTitle,
                                    color = palette.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = firstArtistLabel,
                                    color = palette.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = releaseBadgeSubtitle,
                                    color = if (album.isSingle) readableAccent else palette.textTertiary,
                                    fontSize = 11.sp,
                                    fontWeight = if (album.isSingle) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val canSyncNow = driveAccountState.isConnected &&
            selectedAlbumsCount > 0 &&
            !driveSyncProgress.isSyncing

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (canSyncNow) glowColor else palette.cardElevated)
                .border(1.dp, if (canSyncNow) glowColor else cardBorder, RoundedCornerShape(16.dp))
                .bounceClick(enabled = canSyncNow, onClick = onSyncDriveSelectedAlbums)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("drive_sync_now_button"),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudUpload,
                    contentDescription = null,
                    tint = if (canSyncNow) onAccentContrastColor(glowColor) else palette.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = strings.driveSyncNowButton,
                    color = if (canSyncNow) onAccentContrastColor(glowColor) else palette.textTertiary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (driveSyncProgress.isSyncing) {
            Spacer(modifier = Modifier.height(10.dp))
            val fraction = if (driveSyncProgress.totalToUpload > 0) {
                (driveSyncProgress.uploadedCount.toFloat() / driveSyncProgress.totalToUpload.toFloat())
                    .coerceIn(0f, 1f)
            } else {
                0f
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.cardElevated)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = strings.driveSyncProgressLabel(
                        driveSyncProgress.uploadedCount,
                        driveSyncProgress.totalToUpload
                    ),
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                LinearProgressIndicator(
                    progress = { fraction },
                    color = glowColor,
                    trackColor = palette.cardHighlight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
                if (driveSyncProgress.currentFileName.isNotBlank()) {
                    Text(
                        text = "${driveSyncProgress.currentFolderName} • ${driveSyncProgress.currentFileName}",
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else if (driveSyncProgress.lastCompletedSummary != null) {
            val sum = driveSyncProgress.lastCompletedSummary
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = strings.driveSyncCompletedSummary(
                    uploaded = sum.uploadedCount,
                    skipped = sum.skippedCount,
                    failed = sum.failedCount
                ),
                color = readableAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(palette.cardElevated)
                .border(1.dp, glowColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .bounceClick {
                    showCloudLibraryDialog = true
                    if (driveAccountState.isConnected) {
                        onRefreshDriveCloudLibrary()
                    }
                }
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("drive_open_cloud_library_button"),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudDownload,
                    contentDescription = null,
                    tint = readableAccent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = strings.driveOpenCloudLibraryButton,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun GoogleDriveCloudLibraryDialog(
    cloudFolders: List<GoogleDriveRemoteFolder>,
    downloadProgress: DriveDownloadProgress,
    isRefreshing: Boolean,
    glowColor: Color,
    onRefresh: () -> Unit,
    onDownloadTrack: (GoogleDriveRemoteFile) -> Unit,
    onDownloadFolder: (GoogleDriveRemoteFolder) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val readableAccent = palette.readableAccent(glowColor)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 640.dp)
                .heightIn(min = 280.dp, max = 620.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(palette.card)
                .border(1.dp, glowColor.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
                .padding(18.dp)
                .testTag("drive_cloud_library_dialog")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.driveOpenCloudLibraryButton,
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = strings.driveCloudLibrarySubtitle,
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isRefreshing,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("drive_cloud_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = strings.driveCloudRefreshButton,
                            tint = readableAccent
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("drive_cloud_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.backAction,
                            tint = palette.textSecondary
                        )
                    }
                }
            }

            if (isRefreshing) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    color = glowColor,
                    trackColor = palette.cardHighlight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }

            if (downloadProgress.isDownloading) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardElevated)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = strings.driveDownloadingProgressLabel(
                            downloadProgress.downloadedCount,
                            downloadProgress.totalCount
                        ),
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (downloadProgress.currentFileName.isNotBlank()) {
                        Text(
                            text = downloadProgress.currentFileName,
                            color = palette.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (cloudFolders.isEmpty() && !isRefreshing) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.driveCloudEmptyHint,
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(cloudFolders, key = { it.id }) { folder ->
                        val releaseDisplayHeader = if (folder.artistName.isNotBlank()) {
                            "${folder.artistName} — ${folder.name}"
                        } else {
                            folder.name
                        }
                        val releaseMetaLine = buildString {
                            if (folder.artistName.isNotBlank() || folder.isSingle) {
                                append(if (folder.isSingle) strings.singleTypeLabel else strings.albumTypeLabel)
                                append(" • ")
                            }
                            append(strings.formatTracks(folder.files.size))
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.cardElevated)
                                .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (folder.artistName.isNotBlank()) Icons.Default.Album else Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = readableAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = releaseDisplayHeader,
                                            color = palette.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = releaseMetaLine,
                                            color = if (folder.isSingle) readableAccent else palette.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                if (folder.files.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(glowColor.copy(alpha = 0.20f))
                                            .border(1.dp, glowColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                            .bounceClick(
                                                enabled = !downloadProgress.isDownloading,
                                                onClick = { onDownloadFolder(folder) }
                                            )
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                            .testTag("drive_download_folder_${folder.name}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = strings.driveDownloadWholeReleaseButton,
                                            color = readableAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            folder.files.forEach { rf ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.card)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MusicNote,
                                            contentDescription = null,
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = rf.name,
                                                color = palette.textPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (rf.sizeBytes > 0L) {
                                                Text(
                                                    text = strings.formatStorageSize(rf.sizeBytes),
                                                    color = palette.textTertiary,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(glowColor)
                                            .bounceClick(
                                                enabled = !downloadProgress.isDownloading,
                                                onClick = { onDownloadTrack(rf) }
                                            )
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                            .testTag("drive_download_file_${rf.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = strings.driveDownloadTrackButton,
                                            color = onAccentContrastColor(glowColor),
                                            fontSize = 11.sp,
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
}
