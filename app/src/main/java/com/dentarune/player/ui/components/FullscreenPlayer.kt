package com.dentarune.player.ui.components

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import com.dentarune.player.data.model.ContinueExhaustedAction
import com.dentarune.player.data.model.ContinueMatchStrategy
import com.dentarune.player.data.model.PlaybackSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.dentarune.player.data.model.AppThemeMode
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.PlaybackProgress
import com.dentarune.player.data.model.PlaybackState
import com.dentarune.player.data.model.PlaybackUiState
import com.dentarune.player.data.model.RepeatMode
import com.dentarune.player.data.model.TimedLyric
import com.dentarune.player.ui.glow.AmbientGlowHalo
import com.dentarune.player.ui.glow.ExtractedGlowColors
import com.dentarune.player.ui.glow.ambientFrostedBorder
import kotlinx.coroutines.flow.StateFlow
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.theme.AmoledBorder
import com.dentarune.player.ui.theme.AmoledTextPrimary
import com.dentarune.player.ui.theme.AmoledTextSecondary
import com.dentarune.player.ui.theme.AmoledTextTertiary
import com.dentarune.player.ui.theme.AppTheme
import com.dentarune.player.ui.theme.LocalAppPalette
import com.dentarune.player.ui.theme.OneUIPink
import com.dentarune.player.ui.theme.buildCoverPlayerPalette
import com.dentarune.player.ui.theme.calculateWcagContrast
import com.dentarune.player.ui.theme.computeCoverThemeGradient
import kotlin.math.roundToInt

enum class PortraitViewMode {
    ARTWORK,
    QUEUE,
    LYRICS
}

private enum class RightPaneTab {
    QUEUE,
    LYRICS
}

@Composable
fun FullscreenPlayer(
    playbackState: PlaybackState,
    glowColors: ExtractedGlowColors,
    lyrics: List<TimedLyric>,
    isLyricsSynced: Boolean = true,
    hasWordTiming: Boolean = false,
    isLyricsLoading: Boolean = false,
    lyricsSourceName: String = "",
    isLyricsPinned: Boolean = false,
    isLyricsUserHidden: Boolean = false,
    onOpenIncorrectLyrics: (expandCustomQuery: Boolean) -> Unit = {},
    sleepTimerSec: Int?,
    isLanSessionActive: Boolean = false,
    isCastSessionActive: Boolean = false,
    canEditQueue: Boolean = true,
    onCollapse: () -> Unit,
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
    onRemoveQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onRestoreQueueItem: (Int, AudioTrack) -> Unit = { _, _ -> },
    onPlayFromHistory: (AudioTrack) -> Unit = {},
    onOpenAddToPlaylist: () -> Unit = {},
    onOpenListenTogether: () -> Unit = {},
    onOpenCastSheet: () -> Unit = {},
    isCurrentTrackLanNonOwned: Boolean = false,
    isCurrentTrackFavoriteOverride: Boolean? = null,
    onRequestDownloadCurrentTrack: () -> Unit = {},
    onRequestFavoriteCurrentLanTrack: () -> Unit = {},
    onRequestAddToPlaylistCurrentLanTrack: () -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToAlbum: (Long) -> Unit = {},
    onNavigateToPlaylist: (Long) -> Unit = {},
    expandProgressProvider: () -> Float = { 1f },
    onTargetArtworkBoundsChanged: (boundsInRoot: Rect, cornerRadius: Dp) -> Unit = { _, _ -> },
    renderOwnBackground: Boolean = true,
    playerCoverBrightness: Float = 1.0f,
    coverGlowIntensity: Float = 0.80f,
    playbackProgressFlow: StateFlow<PlaybackProgress>? = null,
    modifier: Modifier = Modifier
) {
    FullscreenPlayer(
        playbackState = playbackState.toUiState(),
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
        onCollapse = onCollapse,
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
        expandProgressProvider = expandProgressProvider,
        onTargetArtworkBoundsChanged = onTargetArtworkBoundsChanged,
        renderOwnBackground = renderOwnBackground,
        playerCoverBrightness = playerCoverBrightness,
        coverGlowIntensity = coverGlowIntensity,
        playbackProgressFlow = playbackProgressFlow,
        fallbackPositionMs = playbackState.currentPositionMs,
        modifier = modifier
    )
}

@Composable
fun FullscreenPlayer(
    playbackState: PlaybackUiState,
    glowColors: ExtractedGlowColors,
    lyrics: List<TimedLyric>,
    isLyricsSynced: Boolean = true,
    hasWordTiming: Boolean = false,
    isLyricsLoading: Boolean = false,
    lyricsSourceName: String = "",
    isLyricsPinned: Boolean = false,
    isLyricsUserHidden: Boolean = false,
    onOpenIncorrectLyrics: (expandCustomQuery: Boolean) -> Unit = {},
    sleepTimerSec: Int?,
    isLanSessionActive: Boolean = false,
    isCastSessionActive: Boolean = false,
    canEditQueue: Boolean = true,
    onCollapse: () -> Unit,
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
    onRemoveQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onRestoreQueueItem: (Int, AudioTrack) -> Unit = { _, _ -> },
    onPlayFromHistory: (AudioTrack) -> Unit = {},
    onOpenAddToPlaylist: () -> Unit = {},
    onOpenListenTogether: () -> Unit = {},
    onOpenCastSheet: () -> Unit = {},
    isCurrentTrackLanNonOwned: Boolean = false,
    isCurrentTrackFavoriteOverride: Boolean? = null,
    onRequestDownloadCurrentTrack: () -> Unit = {},
    onRequestFavoriteCurrentLanTrack: () -> Unit = {},
    onRequestAddToPlaylistCurrentLanTrack: () -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToAlbum: (Long) -> Unit = {},
    onNavigateToPlaylist: (Long) -> Unit = {},
    expandProgressProvider: () -> Float = { 1f },
    onTargetArtworkBoundsChanged: (boundsInRoot: Rect, cornerRadius: Dp) -> Unit = { _, _ -> },
    renderOwnBackground: Boolean = true,
    playerCoverBrightness: Float = 1.0f,
    coverGlowIntensity: Float = 0.80f,
    playbackProgressFlow: StateFlow<PlaybackProgress>? = null,
    fallbackPositionMs: Long = 0L,
    modifier: Modifier = Modifier
) {
    val track = playbackState.currentTrack ?: return
    val isTrackFavorite = isCurrentTrackFavoriteOverride ?: track.isFavorite
    val view = LocalView.current
    val strings = LocalAppStrings.current
    val appThemeMode = AppTheme.mode
    val basePalette = AppTheme.colors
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
    val coverGradient = remember(targetGlow, appThemeMode, playerCoverBrightness) {
        computeCoverThemeGradient(
            rawCoverColor = targetGlow.rawCoverColor,
            isLightTheme = appThemeMode == AppThemeMode.LIGHT_COVER,
            darkBrightnessMultiplier = playerCoverBrightness,
            glowColors = targetGlow
        )
    }
    val animTopColor by animateColorAsState(coverGradient.topColor, animationSpec = tween(600), label = "animTopColor")
    val animMidColor by animateColorAsState(coverGradient.midColor, animationSpec = tween(600), label = "animMidColor")
    val animBottomColor by animateColorAsState(coverGradient.bottomColor, animationSpec = tween(600), label = "animBottomColor")
    val animBlobPrimary by animateColorAsState(coverGradient.blobPrimary, animationSpec = tween(600), label = "animBlobPrimary")
    val animBlobSecondary by animateColorAsState(coverGradient.blobSecondary, animationSpec = tween(600), label = "animBlobSecondary")

    val playerPalette = remember(coverGradient, appThemeMode, basePalette) {
        if (appThemeMode.isCoverPlayerBackground) {
            buildCoverPlayerPalette(
                topColor = coverGradient.topColor,
                bottomColor = coverGradient.bottomColor,
                midColor = coverGradient.midColor,
                blobPrimary = coverGradient.blobPrimary,
                blobSecondary = coverGradient.blobSecondary
            )
        } else {
            basePalette
        }
    }

    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showContinueOptionsSheet by remember { mutableStateOf(false) }
    var showTrackNavigationSheet by remember { mutableStateOf(false) }
    var trackNavigationIncludeArtists by remember { mutableStateOf(true) }
    var selectedRightTab by remember { mutableStateOf(RightPaneTab.QUEUE) }
    var portraitMode by remember { mutableStateOf(PortraitViewMode.ARTWORK) }

    val hasLyrics = lyrics.isNotEmpty()
    val canOpenLyrics = true
    val upcomingQueue = remember(playbackState.queue, playbackState.currentQueueIndex) {
        playbackState.upcomingQueue
    }
    val upcomingQueueEntryIds = remember(playbackState.queueEntryIds, playbackState.currentQueueIndex) {
        playbackState.upcomingQueueEntryIds
    }

    val portraitPlayCorner by animateDpAsState(
        targetValue = if (playbackState.isPlaying) 20.dp else 33.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 400f),
        label = "PortraitPlayCorner"
    )
    val landscapePlayCorner by animateDpAsState(
        targetValue = if (playbackState.isPlaying) 16.dp else 24.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 400f),
        label = "LandscapePlayCorner"
    )

    val controlsDelayedAlphaModifier = Modifier.graphicsLayer {
        val p = expandProgressProvider()
        alpha = ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
    }

    val backgroundModifier = if (!renderOwnBackground) {
        Modifier
    } else if (appThemeMode.isCoverPlayerBackground) {
        val isDark = appThemeMode == AppThemeMode.DARK_COVER
        val scrimAlpha = if (isDark) 0.32f else 0.12f
        Modifier.drawWithCache {
            val diagonalBrush = Brush.linearGradient(
                colors = listOf(animTopColor, animMidColor, animBottomColor),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
            val blob1Brush = Brush.radialGradient(
                colors = listOf(animBlobPrimary.copy(alpha = if (isDark) 0.40f else 0.45f), Color.Transparent),
                center = Offset(size.width * 0.10f, size.height * 0.12f),
                radius = size.width * 0.90f
            )
            val blob2Brush = Brush.radialGradient(
                colors = listOf(animBlobSecondary.copy(alpha = if (isDark) 0.30f else 0.30f), Color.Transparent),
                center = Offset(size.width * 0.90f, size.height * 0.82f),
                radius = size.width * 0.80f
            )
            val bottomScrimBrush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = scrimAlpha)),
                startY = size.height * 0.45f,
                endY = size.height
            )
            onDrawBehind {
                drawRect(diagonalBrush)
                drawRect(blob1Brush)
                drawRect(blob2Brush)
                drawRect(bottomScrimBrush)
            }
        }
    } else {
        Modifier.background(playerPalette.background)
    }

    CompositionLocalProvider(LocalAppPalette provides playerPalette) {
        val palette = AppTheme.colors
        val readableGlow = palette.readableAccent(glowColors.primary)
        val playButtonIconTint = if (calculateWcagContrast(Color.White, glowColors.primary) >= 2.6f) {
            Color.White
        } else {
            Color.Black
        }

        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .then(backgroundModifier)
        ) {
            val layoutProfile = com.dentarune.player.ui.layout.LocalLayoutProfile.current
            val isLandscape = layoutProfile.isLandscape
            val isCompactWidth = maxWidth < 350.dp
            val isExpandedSettled by remember(expandProgressProvider) {
                derivedStateOf { expandProgressProvider() >= 0.98f }
            }
            val shouldHideLandscapeBars by remember(expandProgressProvider) {
                derivedStateOf { isLandscape && expandProgressProvider() > 0.12f }
            }
            val isGlowVisibleDuringTransition by remember(expandProgressProvider) {
                derivedStateOf { expandProgressProvider() > 0.08f }
            }

            val artworkPlayScale by animateFloatAsState(
                targetValue = if (playbackState.isPlaying) 1.0f else 0.86f,
                animationSpec = MotionSpecs.coverBreathSpringSpec,
                label = "ArtworkPlayScale"
            )

            DisposableEffect(isLandscape, shouldHideLandscapeBars, isExpandedSettled, palette.isLight, basePalette.isLight) {
                val window = (view.context as? Activity)?.window
                if (window != null) {
                    val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                    insetsController.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (isExpandedSettled) {
                        insetsController.isAppearanceLightNavigationBars = palette.isLight
                        insetsController.isAppearanceLightStatusBars = palette.isLight
                    }
                    if (shouldHideLandscapeBars) {
                        insetsController.hide(WindowInsetsCompat.Type.systemBars())
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        insetsController.hide(WindowInsetsCompat.Type.statusBars())
                        insetsController.show(WindowInsetsCompat.Type.navigationBars())
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
                onDispose {
                    val win = (view.context as? Activity)?.window
                    if (win != null) {
                        val insets = WindowCompat.getInsetsController(win, win.decorView)
                        insets.systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        insets.isAppearanceLightNavigationBars = basePalette.isLight
                        insets.isAppearanceLightStatusBars = basePalette.isLight
                        insets.hide(WindowInsetsCompat.Type.statusBars())
                        insets.show(WindowInsetsCompat.Type.navigationBars())
                        win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
            }

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .safeTopBarPadding(minTop = 6.dp)
                    .safeHorizontalSystemPadding(minStart = 16.dp, minEnd = 16.dp)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(0.47f)
                        .fillMaxHeight()
                ) {
                    val leftMaxWidth = maxWidth
                    val leftMaxHeight = maxHeight
                    val isShortHeight = leftMaxHeight < 430.dp
                    val isTightWidth = leftMaxWidth < 330.dp

                    val reservedHeight = if (isShortHeight) 196.dp else 232.dp
                    val availableArtHeight = (leftMaxHeight - reservedHeight).coerceAtLeast(72.dp)
                    val maxArtByWidth = leftMaxWidth * 0.88f
                    val maxArtCap = if (layoutProfile.widthClass == com.dentarune.player.ui.layout.WindowWidthClass.EXPANDED) 384.dp else 294.dp
                    val coverSizeDp = minOf(availableArtHeight, maxArtByWidth, maxArtCap).coerceAtLeast(72.dp)
                    val coverCornerDp = if (coverSizeDp < 110.dp) 18.dp else 26.dp

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(end = 6.dp, bottom = if (isShortHeight) 4.dp else 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(controlsDelayedAlphaModifier),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onCollapse,
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("landscape_collapse_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = strings.collapsePlayer,
                                    tint = AmoledTextPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (track.audioFormatInfo.isNotBlank() && leftMaxWidth >= 300.dp) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(palette.subtleFill)
                                            .border(1.dp, palette.subtleBorder, RoundedCornerShape(14.dp))
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = track.audioFormatInfo,
                                            color = readableGlow,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                }

                                val sleepBg by animateColorAsState(
                                    targetValue = if (sleepTimerSec != null) glowColors.primary.copy(alpha = 0.25f) else palette.subtleFill,
                                    animationSpec = tween(220),
                                    label = "LandscapeSleepBg"
                                )
                                val sleepBorder by animateColorAsState(
                                    targetValue = if (sleepTimerSec != null) readableGlow else palette.subtleBorder,
                                    animationSpec = tween(220),
                                    label = "LandscapeSleepBorder"
                                )
                                val sleepTextColor by animateColorAsState(
                                    targetValue = if (sleepTimerSec != null) readableGlow else palette.textSecondary,
                                    animationSpec = tween(220),
                                    label = "LandscapeSleepText"
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(sleepBg)
                                        .border(1.dp, sleepBorder, RoundedCornerShape(14.dp))
                                        .clickable { showSleepTimerSheet = true }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("sleep_timer_pill")
                                ) {
                                    val timerLabel = if (sleepTimerSec != null) {
                                        "%02d:%02d".format(java.util.Locale.ROOT, sleepTimerSec / 60, sleepTimerSec % 60)
                                    } else {
                                        strings.sleepTimerShort
                                    }
                                    Text(
                                        text = timerLabel,
                                        color = sleepTextColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val landscapeCastTint by animateColorAsState(
                                targetValue = if (isCastSessionActive) readableGlow else AmoledTextTertiary,
                                animationSpec = tween(240),
                                label = "LandscapeCastTint"
                            )
                            val landscapeLanTint by animateColorAsState(
                                targetValue = if (isLanSessionActive) readableGlow else AmoledTextTertiary,
                                animationSpec = tween(240),
                                label = "LandscapeLanTint"
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = onOpenCastSheet,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("landscape_cast_button")
                                ) {
                                    Icon(
                                        imageVector = if (isCastSessionActive) Icons.Default.CastConnected else Icons.Default.Cast,
                                        contentDescription = strings.castModeTitle,
                                        tint = landscapeCastTint,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onOpenListenTogether,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("landscape_listen_together_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Group,
                                        contentDescription = strings.listenTogether,
                                        tint = landscapeLanTint,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier.size(coverSizeDp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isGlowVisibleDuringTransition && coverGlowIntensity > 0.005f) {
                                AmbientGlowHalo(
                                    glowColors = glowColors,
                                    isPlaying = playbackState.isPlaying,
                                    intensity = coverGlowIntensity.coerceIn(0f, 1f),
                                    scaleMultiplierProvider = { artworkPlayScale },
                                    visibilityAlphaProvider = {
                                        ((expandProgressProvider() - 0.12f) / 0.88f).coerceIn(0f, 1f)
                                    },
                                    modifier = Modifier.requiredSize(coverSizeDp * 1.48f)
                                )
                            }

                            val landscapeCoverShape = RoundedCornerShape(coverCornerDp)
                            Box(
                                modifier = Modifier
                                    .size(coverSizeDp)
                                    .onGloballyPositioned { coords ->
                                        if (coords.isAttached) {
                                            onTargetArtworkBoundsChanged(coords.boundsInRoot(), coverCornerDp)
                                        }
                                    }
                                    .graphicsLayer {
                                        alpha = if (expandProgressProvider() >= 0.98f) 1f else 0f
                                        scaleX = artworkPlayScale
                                        scaleY = artworkPlayScale
                                        shape = landscapeCoverShape
                                        clip = true
                                    }
                                    .border(1.dp, AmoledBorder, landscapeCoverShape)
                            ) {
                                SmoothAlbumArtTransition(
                                    artUri = track.albumArtUri,
                                    trackKey = track.id,
                                    contentDescription = track.displayTitle,
                                    requestSizePx = 1024,
                                    cacheKeyPrefix = "cover_1024_",
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(glowColors.primary.copy(alpha = 0.45f), glowColors.secondary.copy(alpha = 0.45f))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MusicNote,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(coverSizeDp * 0.36f)
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = track,
                            contentKey = { "${it.id}_${it.displayTitle}_${it.displayArtist}_${it.displayAlbum}" },
                            transitionSpec = {
                                (slideInVertically(
                                    animationSpec = spring(
                                        dampingRatio = MotionSpecs.morphSpringSpec.dampingRatio,
                                        stiffness = MotionSpecs.morphSpringSpec.stiffness
                                    )
                                ) { it / 2 } +
                                    scaleIn(initialScale = 0.90f, animationSpec = MotionSpecs.morphSpringSpec) +
                                    fadeIn(animationSpec = tween(220, easing = MotionSpecs.fluidEasing)))
                                    .togetherWith(
                                        slideOutVertically(
                                            animationSpec = spring(
                                                dampingRatio = MotionSpecs.drillScaleOutSpec.dampingRatio,
                                                stiffness = MotionSpecs.drillScaleOutSpec.stiffness
                                            )
                                        ) { -it / 2 } +
                                            scaleOut(targetScale = 0.92f, animationSpec = tween(170, easing = MotionSpecs.fluidEasing)) +
                                            fadeOut(animationSpec = tween(170, easing = MotionSpecs.fluidEasing))
                                    )
                            },
                            label = "LandscapeTrackInfoTransition",
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 440.dp)
                                .then(controlsDelayedAlphaModifier)
                        ) { animatedTrack ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = animatedTrack.displayTitle,
                                    color = AmoledTextPrimary,
                                    fontSize = if (isShortHeight) 15.sp else 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center,
                                    style = TextStyle(textDirection = TextDirection.Content),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            trackNavigationIncludeArtists = true
                                            showTrackNavigationSheet = true
                                        }
                                        .basicMarquee(
                                            iterations = Int.MAX_VALUE,
                                            initialDelayMillis = 2000,
                                            repeatDelayMillis = 2500,
                                            velocity = 20.dp
                                        )
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${animatedTrack.displayArtist} • ${animatedTrack.displayAlbum}",
                                    color = AmoledTextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center,
                                    style = TextStyle(textDirection = TextDirection.Content),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            trackNavigationIncludeArtists = true
                                            showTrackNavigationSheet = true
                                        }
                                        .basicMarquee(
                                            iterations = Int.MAX_VALUE,
                                            initialDelayMillis = 2000,
                                            repeatDelayMillis = 2500,
                                            velocity = 20.dp
                                        )
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 440.dp)
                                .then(controlsDelayedAlphaModifier)
                        ) {
                            PlayerWaveformProgressSection(
                                uiState = playbackState,
                                playbackProgressFlow = playbackProgressFlow,
                                fallbackPositionMs = fallbackPositionMs,
                                trackId = track.id,
                                glowColor = glowColors.primary,
                                onSeekTo = onSeekTo,
                                barHeight = if (isShortHeight) 28.dp else 34.dp,
                                timeFontSize = if (isShortHeight) 10.sp else 11.sp
                            )
                        }

                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            val btnSize = if (isTightWidth) 30.dp else 34.dp
                            val playBtnSize = if (isTightWidth) 42.dp else 46.dp
                            val pillSize = if (isTightWidth) 32.dp else 36.dp
                            val itemSpacing = if (isTightWidth) 3.dp else 6.dp

                            Box(
                                modifier = Modifier
                                    .then(controlsDelayedAlphaModifier)
                                    .clip(RoundedCornerShape(30.dp))
                                    .background(palette.card.copy(alpha = if (palette.isLight) 0.88f else 0.92f))
                                    .border(1.dp, palette.subtleBorder, RoundedCornerShape(30.dp))
                                    .padding(horizontal = if (isTightWidth) 8.dp else 12.dp, vertical = 5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(itemSpacing)
                                ) {

                                    val landscapeShuffleScale by animateFloatAsState(
                                        targetValue = if (playbackState.isShuffle) 1.15f else 1.0f,
                                        animationSpec = spring(dampingRatio = 0.45f, stiffness = 520f),
                                        label = "landscapeShuffleScale"
                                    )
                                    val landscapeShuffleBg by animateColorAsState(
                                        targetValue = if (playbackState.isShuffle) readableGlow.copy(alpha = 0.16f) else Color.Transparent,
                                        animationSpec = tween(200),
                                        label = "landscapeShuffleBg"
                                    )
                                    val landscapeShuffleTint by animateColorAsState(
                                        targetValue = if (playbackState.isShuffle) readableGlow else palette.textSecondary,
                                        animationSpec = tween(200),
                                        label = "landscapeShuffleTint"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(btnSize)
                                            .clip(CircleShape)
                                            .background(landscapeShuffleBg)
                                            .bounceClick(onClick = onToggleShuffle)
                                            .testTag("landscape_shuffle_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Shuffle,
                                            contentDescription = strings.shuffleMusic,
                                            tint = landscapeShuffleTint,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .graphicsLayer {
                                                    scaleX = landscapeShuffleScale
                                                    scaleY = landscapeShuffleScale
                                                }
                                        )
                                    }

                                    val (landscapePrevOffsetDp, triggerLandscapePrevAnim) = rememberDirectionalSkipAnim(-1f)
                                    IconButton(
                                        onClick = {
                                            triggerLandscapePrevAnim()
                                            onSkipPrevious()
                                        },
                                        modifier = Modifier.size(btnSize)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SkipPrevious,
                                            contentDescription = strings.previousTrack,
                                            tint = AmoledTextPrimary,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .graphicsLayer { translationX = landscapePrevOffsetDp * density }
                                        )
                                    }

                                    val landscapePlayShape = RoundedCornerShape(landscapePlayCorner)
                                    Box(
                                        modifier = Modifier
                                            .size(playBtnSize)
                                            .clip(landscapePlayShape)
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(glowColors.primary, glowColors.secondary)
                                                )
                                            )
                                            .bounceClick(onClick = onTogglePlayPause)
                                            .testTag("landscape_play_pause"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AnimatedContent(
                                            targetState = playbackState.isPlaying,
                                            transitionSpec = {
                                                (scaleIn(initialScale = 0.52f, animationSpec = MotionSpecs.heartPopSpringSpec) +
                                                    fadeIn(tween(150, easing = MotionSpecs.fluidEasing))) togetherWith
                                                    (scaleOut(targetScale = 0.62f, animationSpec = tween(110, easing = MotionSpecs.fluidEasing)) +
                                                        fadeOut(tween(110, easing = MotionSpecs.fluidEasing)))
                                            },
                                            label = "LandscapePlayPauseIconTransition"
                                        ) { playing ->
                                            Icon(
                                                imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                contentDescription = if (playing) strings.pauseLabel else strings.playLabel,
                                                tint = playButtonIconTint,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }

                                    val (landscapeNextOffsetDp, triggerLandscapeNextAnim) = rememberDirectionalSkipAnim(1f)
                                    IconButton(
                                        onClick = {
                                            triggerLandscapeNextAnim()
                                            onSkipNext()
                                        },
                                        modifier = Modifier.size(btnSize)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SkipNext,
                                            contentDescription = strings.nextTrack,
                                            tint = AmoledTextPrimary,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .graphicsLayer { translationX = landscapeNextOffsetDp * density }
                                        )
                                    }

                                    val landscapeRepeatScale by animateFloatAsState(
                                        targetValue = if (playbackState.repeatMode != RepeatMode.OFF) 1.15f else 1.0f,
                                        animationSpec = spring(dampingRatio = 0.45f, stiffness = 520f),
                                        label = "landscapeRepeatScale"
                                    )
                                    val landscapeRepeatBg by animateColorAsState(
                                        targetValue = if (playbackState.repeatMode != RepeatMode.OFF) readableGlow.copy(alpha = 0.16f) else Color.Transparent,
                                        animationSpec = tween(200),
                                        label = "landscapeRepeatBg"
                                    )
                                    val landscapeRepeatTint by animateColorAsState(
                                        targetValue = if (playbackState.repeatMode != RepeatMode.OFF) readableGlow else palette.textSecondary,
                                        animationSpec = tween(200),
                                        label = "landscapeRepeatTint"
                                    )
                                    val repeatIcon = when (playbackState.repeatMode) {
                                        RepeatMode.CONTINUE -> Icons.Default.AllInclusive
                                        RepeatMode.ONE -> Icons.Default.RepeatOne
                                        RepeatMode.ALL, RepeatMode.OFF -> Icons.Default.Repeat
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(btnSize)
                                            .clip(CircleShape)
                                            .background(landscapeRepeatBg)
                                            .bounceClick(onClick = onToggleRepeat)
                                            .testTag("landscape_repeat_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = repeatIcon,
                                            contentDescription = strings.repeatLabel,
                                            tint = landscapeRepeatTint,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .graphicsLayer {
                                                    scaleX = landscapeRepeatScale
                                                    scaleY = landscapeRepeatScale
                                                }
                                        )
                                    }

                                    if (playbackState.repeatMode == RepeatMode.CONTINUE) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .bounceClick(onClick = { showContinueOptionsSheet = true })
                                                .testTag("landscape_continue_options_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MoreVert,
                                                contentDescription = strings.continueOptionsSheetTitle,
                                                tint = readableGlow,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 1.dp)
                                            .width(1.dp)
                                            .height(20.dp)
                                            .background(palette.subtleBorder)
                                    )

                                    val landscapeFavScale = rememberFavoritePopScale(isTrackFavorite)
                                    val landscapeFavTint by animateColorAsState(
                                        targetValue = if (isTrackFavorite) OneUIPink else palette.textPrimary,
                                        animationSpec = tween(220),
                                        label = "landscapeFavTint"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(pillSize)
                                            .graphicsLayer {
                                                scaleX = landscapeFavScale
                                                scaleY = landscapeFavScale
                                            }
                                            .clip(CircleShape)
                                            .background(palette.mediumFill)
                                            .border(1.dp, palette.subtleBorder, CircleShape)
                                            .bounceClick(
                                                onClick = {
                                                    if (isCurrentTrackLanNonOwned) {
                                                        onRequestFavoriteCurrentLanTrack()
                                                    } else {
                                                        onToggleFavorite(track.id)
                                                    }
                                                }
                                            )
                                            .testTag("landscape_favorite_pill"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isTrackFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = if (isCurrentTrackLanNonOwned) {
                                                strings.lanDownloadActionDesc
                                            } else {
                                                strings.favoriteLabel
                                            },
                                            tint = landscapeFavTint,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(pillSize)
                                            .clip(CircleShape)
                                            .background(palette.mediumFill)
                                            .border(1.dp, palette.subtleBorder, CircleShape)
                                            .bounceClick(
                                                onClick = {
                                                    if (isCurrentTrackLanNonOwned) {
                                                        onRequestAddToPlaylistCurrentLanTrack()
                                                    } else {
                                                        onOpenAddToPlaylist()
                                                    }
                                                }
                                            )
                                            .testTag("landscape_add_to_playlist_pill"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = if (isCurrentTrackLanNonOwned) {
                                                strings.lanDownloadActionDesc
                                            } else {
                                                strings.addToPlaylistTitle
                                            },
                                            tint = palette.textPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(0.53f)
                        .fillMaxHeight()
                        .padding(start = 16.dp)
                        .then(controlsDelayedAlphaModifier)
                        .clip(RoundedCornerShape(30.dp))
                        .background(palette.card.copy(alpha = if (palette.isLight) 0.85f else 0.82f))
                        .ambientFrostedBorder(glowColor = glowColors.primary, shape = RoundedCornerShape(30.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(palette.subtleFill)
                                .border(1.dp, palette.subtleBorder, RoundedCornerShape(20.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isLandscapeLyricsSelected = selectedRightTab == RightPaneTab.LYRICS
                            val isLandscapeQueueSelected = selectedRightTab == RightPaneTab.QUEUE
                            val landscapeLyricsTabBg by animateColorAsState(
                                targetValue = if (isLandscapeLyricsSelected) readableGlow.copy(alpha = 0.20f) else Color.Transparent,
                                animationSpec = tween(200),
                                label = "LandscapeLyricsTabBg"
                            )
                            val landscapeLyricsTabTint by animateColorAsState(
                                targetValue = if (isLandscapeLyricsSelected) readableGlow else palette.textSecondary,
                                animationSpec = tween(200),
                                label = "LandscapeLyricsTabTint"
                            )
                            val landscapeQueueTabBg by animateColorAsState(
                                targetValue = if (isLandscapeQueueSelected) readableGlow.copy(alpha = 0.20f) else Color.Transparent,
                                animationSpec = tween(200),
                                label = "LandscapeQueueTabBg"
                            )
                            val landscapeQueueTabTint by animateColorAsState(
                                targetValue = if (isLandscapeQueueSelected) readableGlow else palette.textSecondary,
                                animationSpec = tween(200),
                                label = "LandscapeQueueTabTint"
                            )

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(landscapeLyricsTabBg)
                                    .clickable { selectedRightTab = RightPaneTab.LYRICS }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("landscape_lyrics_tab_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (isLyricsLoading && !hasLyrics) {
                                    CircularProgressIndicator(
                                        color = readableGlow,
                                        strokeWidth = 1.8.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Notes,
                                        contentDescription = strings.lyricsLabel,
                                        tint = landscapeLyricsTabTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.lyricsLabel,
                                    color = landscapeLyricsTabTint,
                                    fontSize = 13.sp,
                                    fontWeight = if (isLandscapeLyricsSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(landscapeQueueTabBg)
                                    .clickable { selectedRightTab = RightPaneTab.QUEUE }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("landscape_queue_tab_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                                    contentDescription = strings.queueLabel,
                                    tint = landscapeQueueTabTint,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.queueLabel,
                                    color = landscapeQueueTabTint,
                                    fontSize = 13.sp,
                                    fontWeight = if (isLandscapeQueueSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        AnimatedContent(
                            targetState = selectedRightTab,
                            transitionSpec = {
                                val slideDir = if (targetState == RightPaneTab.QUEUE) 1 else -1
                                (slideInHorizontally(
                                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 360f)
                                ) { it / 4 * slideDir } + fadeIn(tween(200))) togetherWith
                                    (slideOutHorizontally(
                                        animationSpec = tween(160)
                                    ) { -it / 4 * slideDir } + fadeOut(tween(150)))
                            },
                            label = "LandscapeRightPaneTabContent",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) { tabPane ->
                            if (tabPane == RightPaneTab.QUEUE) {
                                QueueHistoryAndUpcomingList(
                                    currentTrack = track,
                                    currentQueueIndex = playbackState.currentQueueIndex.coerceAtLeast(0),
                                    upcomingQueue = upcomingQueue,
                                    upcomingQueueEntryIds = upcomingQueueEntryIds,
                                    playHistory = playbackState.playHistory,
                                    glowColors = glowColors,
                                    isPlaying = playbackState.isPlaying,
                                    canEditQueue = canEditQueue,
                                    playbackSource = playbackState.playbackSource,
                                    onPlayQueueIndex = onPlayQueueIndex,
                                    onRemoveQueueIndex = onRemoveQueueIndex,
                                    onMoveQueueItem = onMoveQueueItem,
                                    onRestoreQueueItem = onRestoreQueueItem,
                                    onPlayFromHistory = onPlayFromHistory,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                FullscreenLyricsSection(
                                    lyrics = lyrics,
                                    playbackProgressFlow = playbackProgressFlow,
                                    fallbackPositionMs = fallbackPositionMs,
                                    glowColor = glowColors.primary,
                                    isPlaying = playbackState.isPlaying,
                                    isSynced = isLyricsSynced,
                                    hasWordTiming = hasWordTiming,
                                    sourceName = lyricsSourceName,
                                    isLoading = isLyricsLoading,
                                    isPinned = isLyricsPinned,
                                    isUserHidden = isLyricsUserHidden,
                                    onOpenIncorrectLyrics = onOpenIncorrectLyrics,
                                    onSeekTo = onSeekTo,
                                    isLandscape = true,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        } else {

            val density = LocalDensity.current
            val isQueueOrLyrics = portraitMode != PortraitViewMode.ARTWORK

            val modeProgress by animateFloatAsState(
                targetValue = if (isQueueOrLyrics) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 340f),
                label = "PortraitModeProgress"
            )

            var portraitRootBounds by remember { mutableStateOf<Rect?>(null) }
            var middleSectionBounds by remember { mutableStateOf<Rect?>(null) }
            var bottomRowBounds by remember { mutableStateOf<Rect?>(null) }
            var portraitArtworkBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
            var portraitCoverSizeDp by remember { mutableStateOf(300.dp) }

            LaunchedEffect(portraitMode) {
                if (portraitMode == PortraitViewMode.ARTWORK) {
                    portraitArtworkBoundsInRoot?.let { rect ->
                        onTargetArtworkBoundsChanged(rect, 28.dp)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            portraitRootBounds = coords.boundsInRoot()
                        }
                    }
            ) {

                val isHaloModeVisible = modeProgress < 0.995f
                if (isGlowVisibleDuringTransition && isHaloModeVisible && coverGlowIntensity > 0.005f) {
                    val haloSizeDp = portraitCoverSizeDp * 1.65f
                    Layout(
                        content = {
                            AmbientGlowHalo(
                                glowColors = glowColors,
                                isPlaying = playbackState.isPlaying,
                                intensity = coverGlowIntensity.coerceIn(0f, 1f),
                                scaleMultiplierProvider = { artworkPlayScale },
                                visibilityAlphaProvider = {
                                    val expandGlowFactor = ((expandProgressProvider() - 0.12f) / 0.88f).coerceIn(0f, 1f)
                                    ((1f - modeProgress) * expandGlowFactor).coerceIn(0f, 1f)
                                },
                                modifier = Modifier.requiredSize(haloSizeDp)
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    ) { measurables, constraints ->
                        val placeable = measurables.firstOrNull()?.measure(constraints.copy(minWidth = 0, minHeight = 0))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            if (placeable != null) {
                                val bounds = portraitArtworkBoundsInRoot
                                val rootBounds = portraitRootBounds
                                val centerX = if (bounds != null && rootBounds != null) {
                                    (bounds.left + bounds.right) / 2f - rootBounds.left
                                } else {
                                    constraints.maxWidth / 2f
                                }
                                val centerY = if (bounds != null && rootBounds != null) {
                                    (bounds.top + bounds.bottom) / 2f - rootBounds.top
                                } else {
                                    constraints.maxHeight * 0.42f
                                }
                                val x = (centerX - placeable.width / 2f).toInt()
                                val y = (centerY - placeable.height / 2f).toInt()
                                placeable.place(x, y)
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeTopBarPadding(minTop = 10.dp)
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .padding(horizontal = 12.dp)
                            .zIndex(2f)
                            .then(controlsDelayedAlphaModifier),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onCollapse,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("fullscreen_collapse_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = strings.collapsePlayer,
                                tint = AmoledTextPrimary,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        val portraitSleepBg by animateColorAsState(
                            targetValue = if (sleepTimerSec != null) glowColors.primary.copy(alpha = 0.25f) else palette.subtleFill,
                            animationSpec = tween(220),
                            label = "PortraitSleepBg"
                        )
                        val portraitSleepBorder by animateColorAsState(
                            targetValue = if (sleepTimerSec != null) readableGlow else palette.subtleBorder,
                            animationSpec = tween(220),
                            label = "PortraitSleepBorder"
                        )
                        val portraitSleepText by animateColorAsState(
                            targetValue = if (sleepTimerSec != null) readableGlow else palette.textSecondary,
                            animationSpec = tween(220),
                            label = "PortraitSleepText"
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(portraitSleepBg)
                                .border(1.dp, portraitSleepBorder, RoundedCornerShape(16.dp))
                                .clickable { showSleepTimerSheet = true }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("sleep_timer_pill")
                        ) {
                            val label = if (sleepTimerSec != null) {
                                "%02d:%02d".format(java.util.Locale.ROOT, sleepTimerSec / 60, sleepTimerSec % 60)
                            } else {
                                strings.sleepTimerShort
                            }
                            Text(
                                text = label,
                                color = portraitSleepText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val portraitLanTint by animateColorAsState(
                            targetValue = if (isLanSessionActive) readableGlow else AmoledTextTertiary,
                            animationSpec = tween(240),
                            label = "PortraitLanTint"
                        )
                        IconButton(
                            onClick = onOpenListenTogether,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("fullscreen_listen_together_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Group,
                                contentDescription = strings.listenTogether,
                                tint = portraitLanTint,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 4.dp)
                            .onGloballyPositioned { coords ->
                                if (coords.isAttached) {
                                    middleSectionBounds = coords.boundsInRoot()
                                }
                            }
                    ) {

                        androidx.compose.animation.AnimatedVisibility(
                            visible = isQueueOrLyrics,
                            enter = slideInVertically(
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                                initialOffsetY = { -it / 2 }
                            ) + fadeIn(
                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                            ),
                            exit = slideOutVertically(
                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
                                targetOffsetY = { -it / 2 }
                            ) + fadeOut(
                                animationSpec = tween(180)
                            ),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 12.dp)
                                .zIndex(2f)
                                .then(controlsDelayedAlphaModifier)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 720.dp)
                            ) {
                                PortraitMiniHeader(
                                    track = track,
                                    glowColors = glowColors,
                                    isShuffle = playbackState.isShuffle,
                                    repeatMode = playbackState.repeatMode,
                                    onToggleShuffle = onToggleShuffle,
                                    onToggleRepeat = onToggleRepeat,
                                    onOpenContinueOptions = { showContinueOptionsSheet = true },
                                    onArtworkPositioned = { rect ->
                                        if (isQueueOrLyrics) {
                                            onTargetArtworkBoundsChanged(rect, 14.dp)
                                        }
                                    },
                                    expandProgressProvider = expandProgressProvider,
                                    modeProgressProvider = { modeProgress },
                                    showStationaryPills = modeProgress >= 0.98f,
                                    onOpenTrackTitleNavigation = {
                                        trackNavigationIncludeArtists = true
                                        showTrackNavigationSheet = true
                                    },
                                    onOpenTrackNavigation = {
                                        trackNavigationIncludeArtists = true
                                        showTrackNavigationSheet = true
                                    }
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }

                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {

                            AnimatedContent(
                                targetState = portraitMode,
                                transitionSpec = {
                                    val enteringOverlay = targetState != PortraitViewMode.ARTWORK && initialState == PortraitViewMode.ARTWORK
                                    val exitingOverlay = targetState == PortraitViewMode.ARTWORK && initialState != PortraitViewMode.ARTWORK

                                    when {
                                        enteringOverlay -> {
                                            (slideInVertically(
                                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 310f),
                                                initialOffsetY = { it / 5 }
                                            ) + scaleIn(
                                                initialScale = 0.93f,
                                                animationSpec = MotionSpecs.morphSpringSpec
                                            ) + fadeIn(animationSpec = tween(220, easing = MotionSpecs.fluidEasing))).togetherWith(
                                                slideOutVertically(
                                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
                                                    targetOffsetY = { -it / 7 }
                                                ) + scaleOut(
                                                    targetScale = 0.94f,
                                                    animationSpec = MotionSpecs.drillScaleOutSpec
                                                ) + fadeOut(animationSpec = tween(160, easing = MotionSpecs.fluidEasing))
                                            ).using(SizeTransform(clip = false))
                                        }
                                        exitingOverlay -> {
                                            (slideInVertically(
                                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 310f),
                                                initialOffsetY = { -it / 7 }
                                            ) + scaleIn(
                                                initialScale = 0.93f,
                                                animationSpec = MotionSpecs.morphSpringSpec
                                            ) + fadeIn(animationSpec = tween(220, easing = MotionSpecs.fluidEasing))).togetherWith(
                                                slideOutVertically(
                                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
                                                    targetOffsetY = { it / 5 }
                                                ) + scaleOut(
                                                    targetScale = 0.94f,
                                                    animationSpec = MotionSpecs.drillScaleOutSpec
                                                ) + fadeOut(animationSpec = tween(160, easing = MotionSpecs.fluidEasing))
                                            ).using(SizeTransform(clip = false))
                                        }
                                        else -> {
                                            (slideInVertically(
                                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
                                                initialOffsetY = { it / 8 }
                                            ) + fadeIn(animationSpec = tween(200))).togetherWith(
                                                slideOutVertically(
                                                    animationSpec = tween(160),
                                                    targetOffsetY = { -it / 10 }
                                                ) + fadeOut(animationSpec = tween(160))
                                            ).using(SizeTransform(clip = false))
                                        }
                                    }
                                },
                                label = "PortraitMiddleTransition"
                            ) { mode ->
                                when (mode) {
                                    PortraitViewMode.ARTWORK -> {
                                        BoxWithConstraints(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.TopCenter
                                        ) {
                                            val targetCoverWidth = if (layoutProfile.widthClass != com.dentarune.player.ui.layout.WindowWidthClass.COMPACT) {
                                                minOf(maxWidth * 0.92f, 572.dp)
                                            } else {
                                                minOf(maxWidth * 0.94f, 430.dp)
                                            }
                                            val maxCoverByHeight = (maxHeight - 104.dp).coerceAtLeast(180.dp)
                                            val coverSizeDp = minOf(targetCoverWidth, maxCoverByHeight)
                                            if (portraitCoverSizeDp != coverSizeDp) {
                                                portraitCoverSizeDp = coverSizeDp
                                            }

                                            Column(
                                                modifier = Modifier.fillMaxSize(),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {

                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxWidth(),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(coverSizeDp)
                                                            .aspectRatio(1f),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        val portraitCoverShape = RoundedCornerShape(28.dp)
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .onGloballyPositioned { coords ->
                                                                    if (coords.isAttached) {
                                                                        val rect = coords.boundsInRoot()
                                                                        portraitArtworkBoundsInRoot = rect
                                                                        if (!isQueueOrLyrics) {
                                                                            onTargetArtworkBoundsChanged(rect, 28.dp)
                                                                        }
                                                                    }
                                                                }
                                                                .graphicsLayer {

                                                                    alpha = if (expandProgressProvider() >= 0.98f) 1f else 0f
                                                                    scaleX = artworkPlayScale
                                                                    scaleY = artworkPlayScale
                                                                    shape = portraitCoverShape
                                                                    clip = true
                                                                }
                                                                .border(1.dp, AmoledBorder.copy(alpha = 0.7f), portraitCoverShape)
                                                                .testTag("fullscreen_album_art")
                                                        ) {
                                                            SmoothAlbumArtTransition(
                                                                artUri = track.albumArtUri,
                                                                trackKey = track.id,
                                                                contentDescription = track.displayTitle,
                                                                requestSizePx = 1024,
                                                                cacheKeyPrefix = "cover_1024_",
                                                                modifier = Modifier.fillMaxSize()
                                                            ) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .fillMaxSize()
                                                                        .background(
                                                                            Brush.linearGradient(
                                                                                listOf(glowColors.primary.copy(alpha = 0.45f), glowColors.secondary.copy(alpha = 0.45f))
                                                                            )
                                                                        ),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Default.MusicNote,
                                                                        contentDescription = null,
                                                                        tint = Color.White,
                                                                        modifier = Modifier.size(72.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .widthIn(max = 560.dp)
                                                        .padding(horizontal = 10.dp)
                                                        .then(controlsDelayedAlphaModifier),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    AnimatedContent(
                                                        targetState = track,
                                                        contentKey = { "${it.id}_${it.displayTitle}_${it.displayArtist}_${it.displayAlbum}" },
                                                        transitionSpec = {
                                                            (slideInVertically(animationSpec = spring(stiffness = 380f, dampingRatio = 0.82f)) { it / 2 } +
                                                                scaleIn(initialScale = 0.96f, animationSpec = tween(220)) +
                                                                fadeIn(animationSpec = tween(220)))
                                                                .togetherWith(
                                                                    slideOutVertically(animationSpec = spring(stiffness = 380f, dampingRatio = 0.82f)) { -it / 2 } +
                                                                        scaleOut(targetScale = 0.96f, animationSpec = tween(180)) +
                                                                        fadeOut(animationSpec = tween(180))
                                                                )
                                                        },
                                                        label = "PortraitTrackInfoTransition",
                                                        modifier = Modifier.weight(1f)
                                                    ) { animatedTrack ->
                                                        Column(modifier = Modifier.fillMaxWidth()) {
                                                            Text(
                                                                text = animatedTrack.displayTitle,
                                                                color = AmoledTextPrimary,
                                                                fontSize = 21.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                                textAlign = TextAlign.Start,
                                                                style = TextStyle(textDirection = TextDirection.Content),
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .clickable {
                                                                        trackNavigationIncludeArtists = true
                                                                        showTrackNavigationSheet = true
                                                                    }
                                                                    .basicMarquee(
                                                                        iterations = Int.MAX_VALUE,
                                                                        initialDelayMillis = 2000,
                                                                        repeatDelayMillis = 2500,
                                                                        velocity = 20.dp
                                                                    )
                                                            )
                                                            Spacer(modifier = Modifier.height(3.dp))
                                                            Text(
                                                                text = "${animatedTrack.displayArtist} • ${animatedTrack.displayAlbum}",
                                                                color = AmoledTextSecondary,
                                                                fontSize = 13.sp,
                                                                maxLines = 1,
                                                                textAlign = TextAlign.Start,
                                                                style = TextStyle(textDirection = TextDirection.Content),
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .clickable {
                                                                        trackNavigationIncludeArtists = true
                                                                        showTrackNavigationSheet = true
                                                                    }
                                                                    .basicMarquee(
                                                                        iterations = Int.MAX_VALUE,
                                                                        initialDelayMillis = 2000,
                                                                        repeatDelayMillis = 2500,
                                                                        velocity = 20.dp
                                                                    )
                                                            )
                                                        }
                                                    }

                                                    Spacer(modifier = Modifier.width(8.dp))

                                                    Box(
                                                        modifier = Modifier
                                                            .size(42.dp)
                                                            .clip(CircleShape)
                                                            .background(palette.mediumFill)
                                                            .border(1.dp, palette.subtleBorder, CircleShape)
                                                            .bounceClick(
                                                                onClick = {
                                                                    if (isCurrentTrackLanNonOwned) {
                                                                        onRequestAddToPlaylistCurrentLanTrack()
                                                                    } else {
                                                                        onOpenAddToPlaylist()
                                                                    }
                                                                }
                                                            )
                                                            .testTag("fullscreen_add_to_playlist_pill"),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Add,
                                                            contentDescription = if (isCurrentTrackLanNonOwned) {
                                                                strings.lanDownloadActionDesc
                                                            } else {
                                                                strings.addToPlaylistTitle
                                                            },
                                                            tint = palette.textPrimary,
                                                            modifier = Modifier.size(22.dp)
                                                        )
                                                    }

                                                    Spacer(modifier = Modifier.width(8.dp))

                                                    val favScale = rememberFavoritePopScale(isTrackFavorite)
                                                    val portraitFavBorder by animateColorAsState(
                                                        targetValue = if (isTrackFavorite) OneUIPink.copy(alpha = 0.65f) else palette.subtleBorder,
                                                        animationSpec = tween(220),
                                                        label = "PortraitFavBorder"
                                                    )
                                                    val portraitFavTint by animateColorAsState(
                                                        targetValue = if (isTrackFavorite) OneUIPink else palette.textSecondary,
                                                        animationSpec = tween(220),
                                                        label = "PortraitFavTint"
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .graphicsLayer {
                                                                scaleX = favScale
                                                                scaleY = favScale
                                                            }
                                                            .clip(CircleShape)
                                                            .background(palette.mediumFill)
                                                            .border(
                                                                width = 1.dp,
                                                                color = portraitFavBorder,
                                                                shape = CircleShape
                                                            )
                                                            .bounceClick(
                                                                onClick = {
                                                                    if (isCurrentTrackLanNonOwned) {
                                                                        onRequestFavoriteCurrentLanTrack()
                                                                    } else {
                                                                        onToggleFavorite(track.id)
                                                                    }
                                                                }
                                                            )
                                                            .testTag("fullscreen_favorite_button"),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isTrackFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                            contentDescription = if (isCurrentTrackLanNonOwned) {
                                                                strings.lanDownloadActionDesc
                                                            } else {
                                                                strings.favoriteLabel
                                                            },
                                                            tint = portraitFavTint,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }

                                                if (track.audioFormatInfo.isNotBlank() || (!hasLyrics && !isLyricsLoading)) {
                                                    Spacer(modifier = Modifier.height(8.dp))

                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .widthIn(max = 560.dp)
                                                            .padding(horizontal = 10.dp)
                                                            .then(controlsDelayedAlphaModifier),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        if (track.audioFormatInfo.isNotBlank()) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(10.dp))
                                                                    .background(palette.subtleFill)
                                                                    .border(1.dp, palette.subtleBorder, RoundedCornerShape(10.dp))
                                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                                            ) {
                                                                Text(
                                                                    text = track.audioFormatInfo,
                                                                    color = palette.textSecondary,
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    maxLines = 1
                                                                )
                                                            }
                                                        }

                                                        if (!hasLyrics && !isLyricsLoading) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(14.dp))
                                                                    .background(readableGlow.copy(alpha = 0.12f))
                                                                    .border(1.dp, readableGlow.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                                                    .clickable { onOpenIncorrectLyrics(true) }
                                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                                                    .testTag("fullscreen_find_lyrics_quick_button"),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Default.Search,
                                                                        contentDescription = strings.findLyricsQuickAction,
                                                                        tint = readableGlow,
                                                                        modifier = Modifier.size(13.dp)
                                                                    )
                                                                    Text(
                                                                        text = strings.findLyricsQuickAction,
                                                                        color = palette.textPrimary,
                                                                        fontSize = 11.sp,
                                                                        fontWeight = FontWeight.SemiBold
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

                                                Spacer(modifier = Modifier.height(10.dp))
                                            }
                                        }
                                    }

                                    PortraitViewMode.QUEUE -> {
                                        QueueHistoryAndUpcomingList(
                                            currentTrack = track,
                                            currentQueueIndex = playbackState.currentQueueIndex.coerceAtLeast(0),
                                            upcomingQueue = upcomingQueue,
                                            upcomingQueueEntryIds = upcomingQueueEntryIds,
                                            playHistory = playbackState.playHistory,
                                            glowColors = glowColors,
                                            isPlaying = playbackState.isPlaying,
                                            canEditQueue = canEditQueue,
                                            playbackSource = playbackState.playbackSource,
                                            onPlayQueueIndex = onPlayQueueIndex,
                                            onRemoveQueueIndex = onRemoveQueueIndex,
                                            onMoveQueueItem = onMoveQueueItem,
                                            onRestoreQueueItem = onRestoreQueueItem,
                                            onPlayFromHistory = onPlayFromHistory,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(top = 68.dp, start = 12.dp, end = 12.dp)
                                                .widthIn(max = 720.dp)
                                                .then(controlsDelayedAlphaModifier)
                                        )
                                    }

                                    PortraitViewMode.LYRICS -> {
                                        FullscreenLyricsSection(
                                            lyrics = lyrics,
                                            playbackProgressFlow = playbackProgressFlow,
                                            fallbackPositionMs = fallbackPositionMs,
                                            glowColor = glowColors.primary,
                                            isPlaying = playbackState.isPlaying,
                                            isSynced = isLyricsSynced,
                                            hasWordTiming = hasWordTiming,
                                            sourceName = lyricsSourceName,
                                            isLoading = isLyricsLoading,
                                            isPinned = isLyricsPinned,
                                            isUserHidden = isLyricsUserHidden,
                                            onOpenIncorrectLyrics = onOpenIncorrectLyrics,
                                            onSeekTo = onSeekTo,
                                            isLandscape = false,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(top = 68.dp, start = 12.dp, end = 12.dp)
                                                .widthIn(max = 720.dp)
                                                .then(controlsDelayedAlphaModifier)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .padding(horizontal = 12.dp)
                            .then(controlsDelayedAlphaModifier)
                    ) {
                        PlayerWaveformProgressSection(
                            uiState = playbackState,
                            playbackProgressFlow = playbackProgressFlow,
                            fallbackPositionMs = fallbackPositionMs,
                            trackId = track.id,
                            glowColor = glowColors.primary,
                            onSeekTo = onSeekTo,
                            barHeight = 44.dp,
                            timeFontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        PortraitAdaptiveControlsRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                                .padding(horizontal = 12.dp)
                                .then(controlsDelayedAlphaModifier)
                                .onGloballyPositioned { coords ->
                                    if (coords.isAttached) {
                                        bottomRowBounds = coords.boundsInRoot()
                                    }
                                }
                        ) {

                            val (portraitPrevOffsetDp, triggerPortraitPrevAnim) = rememberDirectionalSkipAnim(-1f)
                            IconButton(
                                onClick = {
                                    triggerPortraitPrevAnim()
                                    onSkipPrevious()
                                },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SkipPrevious,
                                    contentDescription = strings.previousTrack,
                                    tint = AmoledTextPrimary,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer { translationX = portraitPrevOffsetDp * this.density }
                                )
                            }

                            val portraitPlayShape = RoundedCornerShape(portraitPlayCorner)
                            Box(
                                modifier = Modifier
                                    .size(66.dp)
                                    .shadow(16.dp, portraitPlayShape, spotColor = glowColors.primary.copy(alpha = 0.6f))
                                    .clip(portraitPlayShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(glowColors.primary, glowColors.secondary)
                                        )
                                    )
                                    .bounceClick(onClick = onTogglePlayPause)
                                    .testTag("portrait_play_pause"),
                                contentAlignment = Alignment.Center
                            ) {
                                AnimatedContent(
                                    targetState = playbackState.isPlaying,
                                    transitionSpec = {
                                        (scaleIn(initialScale = 0.52f, animationSpec = MotionSpecs.heartPopSpringSpec) +
                                            fadeIn(tween(150, easing = MotionSpecs.fluidEasing))) togetherWith
                                            (scaleOut(targetScale = 0.62f, animationSpec = tween(110, easing = MotionSpecs.fluidEasing)) +
                                                fadeOut(tween(110, easing = MotionSpecs.fluidEasing)))
                                    },
                                    label = "PortraitPlayPauseIconTransition"
                                ) { playing ->
                                    Icon(
                                        imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (playing) strings.pauseLabel else strings.playLabel,
                                        tint = playButtonIconTint,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }

                            val (portraitNextOffsetDp, triggerPortraitNextAnim) = rememberDirectionalSkipAnim(1f)
                            IconButton(
                                onClick = {
                                    triggerPortraitNextAnim()
                                    onSkipNext()
                                },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SkipNext,
                                    contentDescription = strings.nextTrack,
                                    tint = AmoledTextPrimary,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer { translationX = portraitNextOffsetDp * this.density }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .then(controlsDelayedAlphaModifier),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        val isPortraitQueueSelected = portraitMode == PortraitViewMode.QUEUE
                        val portraitQueueBg by animateColorAsState(
                            targetValue = if (isPortraitQueueSelected) readableGlow.copy(alpha = 0.18f) else Color.Transparent,
                            animationSpec = tween(200),
                            label = "PortraitQueueTabBg"
                        )
                        val portraitQueueTint by animateColorAsState(
                            targetValue = if (isPortraitQueueSelected) readableGlow else palette.textSecondary.copy(alpha = 0.75f),
                            animationSpec = tween(200),
                            label = "PortraitQueueTabTint"
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(portraitQueueBg, CircleShape)
                                    .clickable {
                                        portraitMode = if (portraitMode == PortraitViewMode.QUEUE) {
                                            PortraitViewMode.ARTWORK
                                        } else {
                                            PortraitViewMode.QUEUE
                                        }
                                    }
                                    .testTag("portrait_queue_tab_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                                    contentDescription = strings.queueLabel,
                                    tint = portraitQueueTint,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        val portraitCastBg by animateColorAsState(
                            targetValue = if (isCastSessionActive) readableGlow.copy(alpha = 0.18f) else Color.Transparent,
                            animationSpec = tween(200),
                            label = "PortraitCastTabBg"
                        )
                        val portraitCastTint by animateColorAsState(
                            targetValue = if (isCastSessionActive) readableGlow else palette.textSecondary.copy(alpha = 0.75f),
                            animationSpec = tween(200),
                            label = "PortraitCastTabTint"
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(portraitCastBg, CircleShape)
                                    .clickable(onClick = onOpenCastSheet)
                                    .testTag("portrait_cast_tab_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isCastSessionActive) Icons.Default.CastConnected else Icons.Default.Cast,
                                    contentDescription = strings.castModeTitle,
                                    tint = portraitCastTint,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = canOpenLyrics,
                            enter = expandHorizontally(
                                animationSpec = spring(dampingRatio = 0.80f, stiffness = 360f),
                                expandFrom = Alignment.Start
                            ) + fadeIn(animationSpec = tween(200)),
                            exit = shrinkHorizontally(
                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f),
                                shrinkTowards = Alignment.Start
                            ) + fadeOut(animationSpec = tween(160)),
                            modifier = if (canOpenLyrics) Modifier.weight(1f) else Modifier
                        ) {
                            val isPortraitLyricsSelected = canOpenLyrics && portraitMode == PortraitViewMode.LYRICS
                            val portraitLyricsBg by animateColorAsState(
                                targetValue = if (isPortraitLyricsSelected) readableGlow.copy(alpha = 0.18f) else Color.Transparent,
                                animationSpec = tween(200),
                                label = "PortraitLyricsTabBg"
                            )
                            val portraitLyricsTint by animateColorAsState(
                                targetValue = if (isPortraitLyricsSelected) readableGlow else palette.textSecondary.copy(alpha = 0.75f),
                                animationSpec = tween(200),
                                label = "PortraitLyricsTabTint"
                            )
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(portraitLyricsBg, CircleShape)
                                        .clickable(enabled = canOpenLyrics) {
                                            portraitMode = if (portraitMode == PortraitViewMode.LYRICS) {
                                                PortraitViewMode.ARTWORK
                                            } else {
                                                PortraitViewMode.LYRICS
                                            }
                                        }
                                        .testTag("portrait_lyrics_tab_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isLyricsLoading && !hasLyrics) {
                                        CircularProgressIndicator(
                                            color = readableGlow,
                                            strokeWidth = 1.8.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Notes,
                                            contentDescription = strings.lyricsLabel,
                                            tint = portraitLyricsTint,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showContinueOptionsSheet) {
            ContinuePlaybackOptionsSheet(
                currentStrategy = playbackState.continueMatchStrategy,
                currentExhaustedAction = playbackState.continueExhaustedAction,
                glowColor = glowColors.primary,
                onSelectStrategy = onSetContinueMatchStrategy,
                onSelectExhaustedAction = onSetContinueExhaustedAction,
                onDismiss = { showContinueOptionsSheet = false }
            )
        }

        if (showSleepTimerSheet) {
            SleepTimerSheet(
                activeRemainingSec = sleepTimerSec,
                glowColor = glowColors.primary,
                onSetTimerMinutes = onSetSleepTimer,
                onDismiss = { showSleepTimerSheet = false }
            )
        }

        if (showTrackNavigationSheet) {
            TrackNavigationBottomSheet(
                track = track,
                playbackSource = playbackState.playbackSource,
                glowColor = glowColors.primary,
                includeArtists = trackNavigationIncludeArtists,
                onNavigateToArtist = onNavigateToArtist,
                onNavigateToAlbum = onNavigateToAlbum,
                onNavigateToPlaylist = onNavigateToPlaylist,
                onCollapse = onCollapse,
                onDismiss = { showTrackNavigationSheet = false }
            )
        }
        }
    }
}

@Composable
private fun PortraitAdaptiveControlsRow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val rowWidth = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val rowHeight = placeables.maxOfOrNull { it.height } ?: with(density) { 66.dp.roundToPx() }

        val wPrev = with(density) { 42.dp.toPx() }
        val wPlay = with(density) { 66.dp.toPx() }
        val wNext = with(density) { 42.dp.toPx() }

        val totalW3 = wPrev + wPlay + wNext
        val gap3 = ((rowWidth - totalW3) / 4f).coerceAtLeast(0f)
        val x3Prev = gap3.roundToInt()
        val x3Play = (gap3 * 2f + wPrev).roundToInt()
        val x3Next = (gap3 * 3f + wPrev + wPlay).roundToInt()

        layout(constraints.maxWidth, rowHeight) {
            if (placeables.size >= 3) {
                placeables[0].place(x3Prev, (rowHeight - placeables[0].height) / 2)
                placeables[1].place(x3Play, (rowHeight - placeables[1].height) / 2)
                placeables[2].place(x3Next, (rowHeight - placeables[2].height) / 2)
            }
        }
    }
}

@Composable
private fun FullscreenLyricsSection(
    lyrics: List<TimedLyric>,
    playbackProgressFlow: StateFlow<PlaybackProgress>?,
    fallbackPositionMs: Long,
    glowColor: Color,
    isPlaying: Boolean,
    isSynced: Boolean,
    hasWordTiming: Boolean,
    sourceName: String,
    isLoading: Boolean,
    isPinned: Boolean,
    isUserHidden: Boolean,
    onOpenIncorrectLyrics: (expandCustomQuery: Boolean) -> Unit,
    onSeekTo: (Long) -> Unit,
    isLandscape: Boolean,
    modifier: Modifier = Modifier
) {
    val progressState = playbackProgressFlow?.collectAsStateWithLifecycle()
    val currentPositionMs = progressState?.value?.positionMs ?: fallbackPositionMs
    LyricsView(
        lyrics = lyrics,
        currentPositionMs = currentPositionMs,
        glowColor = glowColor,
        isPlaying = isPlaying,
        isSynced = isSynced,
        hasWordTiming = hasWordTiming,
        sourceName = sourceName,
        isLoading = isLoading,
        isPinned = isPinned,
        isUserHidden = isUserHidden,
        onOpenIncorrectLyrics = onOpenIncorrectLyrics,
        onSeekTo = onSeekTo,
        isLandscape = isLandscape,
        modifier = modifier
    )
}

@Composable
private fun PlayerWaveformProgressSection(
    uiState: PlaybackUiState,
    playbackProgressFlow: StateFlow<PlaybackProgress>?,
    fallbackPositionMs: Long,
    trackId: Long,
    glowColor: Color,
    onSeekTo: (Long) -> Unit,
    barHeight: androidx.compose.ui.unit.Dp,
    timeFontSize: androidx.compose.ui.unit.TextUnit
) {
    val palette = AppTheme.colors
    val progressState = playbackProgressFlow?.collectAsStateWithLifecycle()
    val currentPositionMs = progressState?.value?.positionMs ?: fallbackPositionMs
    val durationMs = (progressState?.value?.durationMs ?: 0L).takeIf { it > 0L } ?: uiState.durationMs
    val currentSec = (currentPositionMs / 1000L).coerceAtLeast(0L)
    val durationSec = (durationMs / 1000L).coerceAtLeast(0L)
    val remainingSec = (durationSec - currentSec).coerceAtLeast(0L)
    val formattedPosition = remember(currentSec) {
        "%d:%02d".format(java.util.Locale.ROOT, currentSec / 60L, currentSec % 60L)
    }
    val formattedRemaining = remember(remainingSec) {
        "-%d:%02d".format(java.util.Locale.ROOT, remainingSec / 60L, remainingSec % 60L)
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier = Modifier.fillMaxWidth()) {
            WaveformSeekBar(
                progressProvider = {
                    val pos = progressState?.value?.positionMs ?: fallbackPositionMs
                    val dur = (progressState?.value?.durationMs ?: 0L).takeIf { it > 0L } ?: uiState.durationMs
                    if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
                },
                durationMs = durationMs,
                trackId = trackId,
                glowColor = glowColor,
                isPlaying = uiState.isPlaying,
                onSeekTo = onSeekTo,
                modifier = Modifier.height(barHeight)
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formattedPosition,
                    color = AmoledTextTertiary,
                    fontSize = timeFontSize,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = formattedRemaining,
                    color = AmoledTextTertiary,
                    fontSize = timeFontSize,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun PortraitMiniHeader(
    track: AudioTrack,
    glowColors: ExtractedGlowColors,
    isShuffle: Boolean,
    repeatMode: RepeatMode,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onOpenContinueOptions: () -> Unit = {},
    onArtworkPositioned: (Rect) -> Unit = {},
    expandProgressProvider: () -> Float = { 1f },
    modeProgressProvider: () -> Float = { 1f },
    showStationaryPills: Boolean = true,
    onOpenTrackTitleNavigation: () -> Unit = {},
    onOpenTrackNavigation: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val readableGlow = palette.readableAccent(glowColors.primary)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier = modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .onGloballyPositioned { coords ->
                            if (coords.isAttached) {
                                onArtworkPositioned(coords.boundsInRoot())
                            }
                        }
                        .graphicsLayer {
                            alpha = if (expandProgressProvider() >= 0.98f) 1f else 0f
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.cardHighlight),
                    contentAlignment = Alignment.Center
                ) {
                    if (!track.albumArtUri.isNullOrBlank()) {
                        val context = androidx.compose.ui.platform.LocalContext.current
                        val imageRequest = remember(track.albumArtUri) {
                            coil.request.ImageRequest.Builder(context)
                                .data(track.albumArtUri)
                                .size(160)
                                .memoryCacheKey("thumb_160_${track.albumArtUri}")
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = imageRequest,
                            contentDescription = track.displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(52.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            val mp = modeProgressProvider().coerceIn(0f, 1f)
                            alpha = mp
                            translationY = (1f - mp) * -8.dp.toPx()
                        }
                ) {
                    Text(
                        text = track.displayTitle,
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        textAlign = TextAlign.Start,
                        style = TextStyle(textDirection = TextDirection.Content),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenTrackTitleNavigation() }
                            .basicMarquee(
                                iterations = Int.MAX_VALUE,
                                initialDelayMillis = 2000,
                                repeatDelayMillis = 2500,
                                velocity = 20.dp
                            )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${track.displayArtist} • ${track.displayAlbum}",
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        textAlign = TextAlign.Start,
                        style = TextStyle(textDirection = TextDirection.Content),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenTrackNavigation() }
                            .basicMarquee(
                                iterations = Int.MAX_VALUE,
                                initialDelayMillis = 2000,
                                repeatDelayMillis = 2500,
                                velocity = 20.dp
                            )
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    modifier = Modifier.graphicsLayer {
                        val mp = modeProgressProvider().coerceIn(0f, 1f)
                        alpha = mp
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .bounceClick(enabled = showStationaryPills, onClick = onToggleShuffle)
                            .testTag("portrait_mini_header_shuffle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = strings.shuffleMusic,
                            tint = if (isShuffle) readableGlow else palette.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    val icon = when (repeatMode) {
                        RepeatMode.CONTINUE -> Icons.Default.AllInclusive
                        RepeatMode.ONE -> Icons.Default.RepeatOne
                        RepeatMode.ALL, RepeatMode.OFF -> Icons.Default.Repeat
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .bounceClick(enabled = showStationaryPills, onClick = onToggleRepeat)
                            .testTag("portrait_mini_header_repeat"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = strings.repeatLabel,
                            tint = if (repeatMode != RepeatMode.OFF) readableGlow else palette.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    if (repeatMode == RepeatMode.CONTINUE) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .bounceClick(enabled = showStationaryPills, onClick = onOpenContinueOptions)
                                .testTag("portrait_mini_header_continue_options"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = strings.continueOptionsSheetTitle,
                                tint = readableGlow,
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
internal fun rememberDirectionalSkipAnim(direction: Float): Pair<Float, () -> Unit> {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val trigger = remember(direction, scope) {
        {
            scope.launch {
                offset.snapTo(0f)
                offset.animateTo(
                    targetValue = direction * 6f,
                    animationSpec = tween(durationMillis = 65)
                )
                offset.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.45f, stiffness = 550f)
                )
            }
            Unit
        }
    }
    return offset.value to trigger
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackNavigationBottomSheet(
    track: AudioTrack,
    playbackSource: PlaybackSource,
    glowColor: Color,
    includeArtists: Boolean = true,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToAlbum: (Long) -> Unit,
    onNavigateToPlaylist: (Long) -> Unit,
    onCollapse: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val readableGlow = palette.readableAccent(glowColor, forText = true)
    val cardShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.card.copy(alpha = 1f),
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = 0.58f),
        shape = cardShape,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(palette.textTertiary.copy(alpha = 0.45f))
            )
        },
        modifier = Modifier.widthIn(max = 640.dp)
    ) {
        val navSheetScrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 640.dp)
                .navigationBarsPadding()
                .verticalFadingEdge(navSheetScrollState, topEdgeHeight = 0.dp, bottomEdgeHeight = 16.dp)
                .verticalScroll(navSheetScrollState)
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .testTag("track_navigation_sheet")
        ) {

            Text(
                text = "${track.displayTitle} — ${track.displayArtist}",
                color = palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            if (includeArtists) {
                val artists = remember(track.individualArtists, track.displayArtist) {
                    if (track.individualArtists.isNotEmpty()) track.individualArtists else listOf(track.displayArtist)
                }
                artists.forEach { artistName ->
                    TrackNavigationItem(
                        icon = Icons.Default.Person,
                        label = strings.goToArtistAction(artistName),
                        accentColor = readableGlow,
                        onClick = {
                            onDismiss()
                            onCollapse()
                            onNavigateToArtist(artistName)
                        }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            if (track.albumId != 0L && track.displayAlbum.isNotBlank()) {
                TrackNavigationItem(
                    icon = Icons.Default.Album,
                    label = strings.goToAlbumAction(track.displayAlbum),
                    accentColor = readableGlow,
                    onClick = {
                        onDismiss()
                        onCollapse()
                        onNavigateToAlbum(track.albumId)
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            if (playbackSource is PlaybackSource.PlaylistSource) {
                TrackNavigationItem(
                    icon = Icons.Default.QueueMusic,
                    label = strings.goToPlaylistAction(playbackSource.playlistTitle),
                    accentColor = readableGlow,
                    onClick = {
                        onDismiss()
                        onCollapse()
                        onNavigateToPlaylist(playbackSource.playlistId)
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TrackNavigationItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    val palette = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.subtleFill)
            .border(1.dp, palette.subtleBorder, RoundedCornerShape(16.dp))
            .bounceClick(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContinuePlaybackOptionsSheet(
    currentStrategy: ContinueMatchStrategy,
    currentExhaustedAction: ContinueExhaustedAction,
    glowColor: Color,
    onSelectStrategy: (ContinueMatchStrategy) -> Unit,
    onSelectExhaustedAction: (ContinueExhaustedAction) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val readableGlow = palette.readableAccent(glowColor, forText = true)
    val cardShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.card.copy(alpha = 1f),
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = 0.58f),
        shape = cardShape,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(palette.textTertiary.copy(alpha = 0.45f))
            )
        },
        modifier = Modifier.widthIn(max = 640.dp)
    ) {
        val continueSheetScrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 640.dp)
                .navigationBarsPadding()
                .verticalFadingEdge(continueSheetScrollState, topEdgeHeight = 0.dp, bottomEdgeHeight = 16.dp)
                .verticalScroll(continueSheetScrollState)
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .testTag("continue_playback_options_sheet")
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.AllInclusive,
                        contentDescription = null,
                        tint = readableGlow,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.continueOptionsSheetTitle,
                        color = palette.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = strings.continueFilter1Title,
                color = readableGlow,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            ContinueMatchStrategy.entries.forEach { strategy ->
                val isSelected = strategy == currentStrategy
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isSelected) readableGlow.copy(alpha = 0.14f) else palette.cardElevated)
                        .border(
                            1.dp,
                            if (isSelected) readableGlow else palette.subtleBorder,
                            RoundedCornerShape(18.dp)
                        )
                        .clickable { onSelectStrategy(strategy) }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("continue_strategy_${strategy.name}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.continueStrategyLabel(strategy),
                            color = if (isSelected) readableGlow else palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (isSelected) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = readableGlow,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = strings.continueFilter2Title,
                color = readableGlow,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            ContinueExhaustedAction.entries.forEach { action ->
                val isSelected = action == currentExhaustedAction
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isSelected) readableGlow.copy(alpha = 0.14f) else palette.cardElevated)
                        .border(
                            1.dp,
                            if (isSelected) readableGlow else palette.subtleBorder,
                            RoundedCornerShape(18.dp)
                        )
                        .clickable { onSelectExhaustedAction(action) }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("continue_exhausted_${action.name}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.continueExhaustedLabel(action),
                            color = if (isSelected) readableGlow else palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (isSelected) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = readableGlow,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

