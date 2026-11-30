package com.dentarune.player.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.dentarune.player.MainActivity
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.RepeatMode
import com.dentarune.player.data.repository.AudioRepository
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@UnstableApi
class PlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @Volatile
    private var isAppendingContinueTracks = false
    @Volatile
    private var isCurrentlyInForeground = false
    private var pauseForegroundReleaseJob: Job? = null

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val initRepo = AudioRepository.getInstance(this)
        VolumeNormalizationController.isEnabled = initRepo.isVolumeNormalizationEnabled()
        VolumeNormalizationController.preset = initRepo.getVolumeNormalizationPreset()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(LoudnessNormalizingAudioProcessor()))
                    .build()
            }
        }

        val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val savedRepeat = initRepo.getSavedRepeatMode()
        exoPlayer.repeatMode = when (savedRepeat) {
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            RepeatMode.CONTINUE, RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        }

        exoPlayer.addListener(object : Player.Listener {
            override fun onMetadata(metadata: androidx.media3.common.Metadata) {
                val trackId = exoPlayer.currentMediaItem?.mediaId?.toLongOrNull() ?: return
                for (i in 0 until metadata.length()) {
                    val entry = metadata.get(i)
                    val entryStr = entry.toString()
                    val isR128 = entryStr.contains("R128_TRACK_GAIN", ignoreCase = true)
                    val isReplayGain = entryStr.contains("REPLAYGAIN_TRACK_GAIN", ignoreCase = true)
                    if (isReplayGain || isR128) {
                        val valuePart = entryStr.substringAfter("value=", entryStr.substringAfter("=", ""))
                        val db = if (isR128) {
                            val rawInt = Regex("""[+-]?\d+""").find(valuePart)?.value?.toIntOrNull()
                            rawInt?.let { it / 256.0f }
                        } else {
                            VolumeNormalizationController.parseReplayGainDbFromRawText(valuePart)
                        }
                        if (db != null) {
                            VolumeNormalizationController.cacheTrackReplayGain(trackId, db)
                            break
                        }
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    pauseForegroundReleaseJob?.cancel()
                    pauseForegroundReleaseJob = null
                }
                persistCurrentPlayerQueueSnapshot(exoPlayer, overridePlaying = isPlaying)
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                if (exoPlayer.mediaItemCount > 0) {
                    persistCurrentPlayerQueueSnapshot(exoPlayer)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && !PlaybackSessionFlushRegistry.isUiControllerAttached) {
                    val repo = AudioRepository.getInstance(this@PlaybackService)
                    if (repo.getSavedRepeatMode() == RepeatMode.CONTINUE) {
                        appendContinuePlaybackTracksInService(exoPlayer, startImmediately = true)
                    }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val item = mediaItem ?: return
                val trackId = item.mediaId.toLongOrNull() ?: return
                VolumeNormalizationController.onTrackChanged(trackId)
                persistCurrentPlayerQueueSnapshot(exoPlayer)
                if (!PlaybackSessionFlushRegistry.isUiControllerAttached) {
                    val repo = AudioRepository.getInstance(this@PlaybackService)
                    if (repo.getSavedRepeatMode() == RepeatMode.CONTINUE &&
                        exoPlayer.mediaItemCount > 0 &&
                        exoPlayer.currentMediaItemIndex >= exoPlayer.mediaItemCount - 2
                    ) {
                        appendContinuePlaybackTracksInService(exoPlayer, startImmediately = false)
                    }
                }
            }
        })

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val sessionCallback = object : MediaSession.Callback {
            override fun onPlaybackResumption(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo
            ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
                serviceScope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            val repo = AudioRepository.getInstance(this@PlaybackService)
                            val snapshot = repo.getLastTrackSnapshot()
                            val libraryTracks = repo.getLibraryFilteredTracks()
                            val tracksById = libraryTracks.associateBy { it.id }
                            val restoredTracks = snapshot?.queueTrackIds
                                ?.mapNotNull { tracksById[it] }
                                ?.takeIf { it.isNotEmpty() }
                                ?: libraryTracks.take(50)
                            if (restoredTracks.isEmpty()) {
                                return@withContext MediaSession.MediaItemsWithStartPosition(
                                    emptyList(),
                                    C.INDEX_UNSET,
                                    C.TIME_UNSET
                                )
                            }
                            val startIdx = when {
                                snapshot != null && snapshot.currentQueueIndex in restoredTracks.indices &&
                                    restoredTracks[snapshot.currentQueueIndex].id == snapshot.trackId ->
                                    snapshot.currentQueueIndex
                                snapshot != null ->
                                    restoredTracks.indexOfFirst { it.id == snapshot.trackId }.coerceAtLeast(0)
                                else -> 0
                            }
                            val targetTrack = restoredTracks[startIdx]
                            val startPos = if (snapshot != null && snapshot.trackId == targetTrack.id) {
                                snapshot.positionMs.coerceIn(0L, (targetTrack.durationMs - 500L).coerceAtLeast(0L))
                            } else {
                                0L
                            }
                            val mediaItems = restoredTracks.map(::buildServiceMediaItem)
                            MediaSession.MediaItemsWithStartPosition(mediaItems, startIdx, startPos)
                        }
                    }.getOrElse {
                        MediaSession.MediaItemsWithStartPosition(emptyList(), C.INDEX_UNSET, C.TIME_UNSET)
                    }
                    future.set(result)
                }
                return future
            }
        }

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(pendingIntent)
            .setCallback(sessionCallback)
            .build()

        player = exoPlayer
    }

    private fun buildServiceMediaItem(track: AudioTrack): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(track.displayTitle)
            .setArtist(track.displayArtist)
            .setAlbumTitle(track.displayAlbum)
        if (!track.albumArtUri.isNullOrBlank()) {
            metadataBuilder.setArtworkUri(Uri.parse(track.albumArtUri))
        }
        return MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(Uri.parse(track.contentUri))
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    private fun persistCurrentPlayerQueueSnapshot(
        exoPlayer: ExoPlayer,
        overridePlaying: Boolean? = null,
        sync: Boolean = false
    ) {
        val count = exoPlayer.mediaItemCount
        if (count <= 0) return
        val currentIdx = exoPlayer.currentMediaItemIndex.coerceIn(0, count - 1)
        val item = exoPlayer.getMediaItemAt(currentIdx)
        val trackId = item.mediaId.toLongOrNull() ?: return
        val meta = item.mediaMetadata
        val uriStr = item.localConfiguration?.uri?.toString().orEmpty()
        val queueIds = (0 until count).mapNotNull { idx ->
            exoPlayer.getMediaItemAt(idx).mediaId.toLongOrNull()
        }
        val durationMs = exoPlayer.duration.coerceAtLeast(0L)
        val positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        val isPlayingNow = overridePlaying ?: exoPlayer.isPlaying
        val writeBlock = {
            val repo = AudioRepository.getInstance(this@PlaybackService)
            val existing = repo.getLastTrackSnapshot()
            val track = AudioTrack(
                id = trackId,
                title = meta.title?.toString().orEmpty(),
                artist = meta.artist?.toString().orEmpty(),
                album = meta.albumTitle?.toString().orEmpty(),
                albumId = existing?.takeIf { it.trackId == trackId }?.albumId ?: 0L,
                durationMs = durationMs.takeIf { it > 0L }
                    ?: existing?.takeIf { it.trackId == trackId }?.durationMs
                    ?: 0L,
                contentUri = uriStr.ifBlank { existing?.takeIf { it.trackId == trackId }?.contentUri.orEmpty() },
                filePath = "",
                folderName = "",
                albumArtUri = meta.artworkUri?.toString()
                    ?: existing?.takeIf { it.trackId == trackId }?.albumArtUri
            )
            repo.saveLastTrackSnapshot(
                track = track,
                positionMs = positionMs,
                isPlaying = isPlayingNow,
                queueTrackIds = queueIds,
                currentQueueIndex = currentIdx
            )
        }
        if (sync) {
            writeBlock()
        } else {
            serviceScope.launch(Dispatchers.IO) { writeBlock() }
        }
    }

    private fun appendContinuePlaybackTracksInService(
        exoPlayer: ExoPlayer,
        startImmediately: Boolean
    ) {
        if (isAppendingContinueTracks) return
        isAppendingContinueTracks = true
        serviceScope.launch {
            try {
                val existingIds = LinkedHashSet<Long>()
                val count = exoPlayer.mediaItemCount
                for (i in 0 until count) {
                    exoPlayer.getMediaItemAt(i).mediaId.toLongOrNull()?.let { existingIds.add(it) }
                }
                val candidates = withContext(Dispatchers.IO) {
                    val repo = AudioRepository.getInstance(this@PlaybackService)
                    val library = repo.getLibraryFilteredTracks()
                    if (library.isEmpty()) return@withContext emptyList<AudioTrack>()
                    val strategy = repo.getContinueMatchStrategy()
                    val exhaustedAction = repo.getContinueExhaustedAction()
                    val tracksById = library.associateBy { it.id }
                    val seedTracks = existingIds.mapNotNull { tracksById[it] }.takeLast(15)
                    val unplayed = library.filter { it.id !in existingIds }

                    val matched = when (strategy) {
                        com.dentarune.player.data.model.ContinueMatchStrategy.SAME_ARTISTS -> {
                            val seedArtists = seedTracks
                                .flatMap { it.artist.split(",", ";", "/", "&", "feat.", "ft.", ignoreCase = true) }
                                .map { it.trim().lowercase(java.util.Locale.ROOT) }
                                .filter { it.isNotBlank() && it != "unknown artist" && it != "<unknown>" }
                                .toSet()
                            unplayed.filter { c ->
                                val lower = c.artist.lowercase(java.util.Locale.ROOT)
                                seedArtists.any { lower.contains(it) }
                            }.shuffled().ifEmpty { unplayed.shuffled() }
                        }
                        com.dentarune.player.data.model.ContinueMatchStrategy.SAME_GENRES -> {
                            val seedFolders = seedTracks.mapNotNull { it.folderName.trim().lowercase(java.util.Locale.ROOT).takeIf { f -> f.isNotBlank() } }.toSet()
                            val seedAlbums = seedTracks.map { it.album.trim().lowercase(java.util.Locale.ROOT) }.filter { it.isNotBlank() }.toSet()
                            val years = seedTracks.mapNotNull { it.year.takeIf { y -> y in 1900..2100 } }
                            val avgYear = if (years.isNotEmpty()) years.average().toInt() else null
                            unplayed.filter { c ->
                                val folderOk = c.folderName.trim().lowercase(java.util.Locale.ROOT).let { it.isNotBlank() && it in seedFolders }
                                val yearOk = avgYear != null && c.year in 1900..2100 && kotlin.math.abs(c.year - avgYear) <= 7
                                folderOk || yearOk || c.album.trim().lowercase(java.util.Locale.ROOT) in seedAlbums
                            }.shuffled().ifEmpty { unplayed.shuffled() }
                        }
                        com.dentarune.player.data.model.ContinueMatchStrategy.ALL_LIBRARY -> unplayed.shuffled()
                    }

                    if (matched.isNotEmpty()) {
                        matched.take(25)
                    } else {
                        when (exhaustedAction) {
                            com.dentarune.player.data.model.ContinueExhaustedAction.STOP_PLAYBACK -> emptyList()
                            com.dentarune.player.data.model.ContinueExhaustedAction.REPEAT_COMBINED_QUEUE,
                            com.dentarune.player.data.model.ContinueExhaustedAction.REPEAT_ORIGINAL_QUEUE -> {
                                existingIds.mapNotNull { tracksById[it] }.ifEmpty { library }.take(25)
                            }
                            com.dentarune.player.data.model.ContinueExhaustedAction.RESHUFFLE_LIBRARY -> {
                                library.shuffled().take(25)
                            }
                        }
                    }
                }
                if (candidates.isNotEmpty() && player === exoPlayer && !PlaybackSessionFlushRegistry.isUiControllerAttached) {
                    val prevCount = exoPlayer.mediaItemCount
                    exoPlayer.addMediaItems(candidates.map(::buildServiceMediaItem))
                    if (startImmediately) {
                        exoPlayer.seekTo(prevCount, 0L)
                        exoPlayer.prepare()
                        exoPlayer.play()
                    }
                    persistCurrentPlayerQueueSnapshot(exoPlayer)
                }
            } finally {
                isAppendingContinueTracks = false
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        val activePlayer = player
        val hasLoadedQueue = activePlayer != null &&
            activePlayer.mediaItemCount > 0 &&
            activePlayer.playbackState != Player.STATE_IDLE &&
            activePlayer.playbackState != Player.STATE_ENDED

        if (startInForegroundRequired) {
            pauseForegroundReleaseJob?.cancel()
            pauseForegroundReleaseJob = null
            isCurrentlyInForeground = true
            super.onUpdateNotification(session, true)
            return
        }

        if (isCurrentlyInForeground && hasLoadedQueue) {
            val keptForeground = runCatching {
                super.onUpdateNotification(session, true)
                true
            }.getOrDefault(false)
            if (keptForeground) {
                schedulePausedForegroundRelease(session)
                return
            }
            isCurrentlyInForeground = false
        }

        pauseForegroundReleaseJob?.cancel()
        pauseForegroundReleaseJob = null
        isCurrentlyInForeground = false
        super.onUpdateNotification(session, false)
    }

    private fun schedulePausedForegroundRelease(session: MediaSession) {
        pauseForegroundReleaseJob?.cancel()
        pauseForegroundReleaseJob = serviceScope.launch {
            delay(15L * 60L * 1000L)
            val activePlayer = player
            if (activePlayer == null || (!activePlayer.isPlaying && !activePlayer.playWhenReady)) {
                isCurrentlyInForeground = false
                runCatching {
                    super.onUpdateNotification(session, false)
                }
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        PlaybackSessionFlushRegistry.onServiceDestroyFlush?.invoke()
        val activePlayer = player
        if (activePlayer != null && activePlayer.mediaItemCount > 0) {
            persistCurrentPlayerQueueSnapshot(activePlayer)
            return
        }
        stopSelf()
    }

    override fun onDestroy() {
        PlaybackSessionFlushRegistry.onServiceDestroyFlush?.invoke()
        player?.let { persistCurrentPlayerQueueSnapshot(it, overridePlaying = false, sync = true) }
        AudioRepository.getInstance(this).updateLastTrackSnapshotPlayingState(isPlaying = false)
        serviceScope.cancel()
        mediaSession?.release()
        mediaSession = null
        player?.release()
        player = null
        super.onDestroy()
    }
}

object PlaybackSessionFlushRegistry {
    @Volatile
    var onServiceDestroyFlush: (() -> Unit)? = null

    @Volatile
    var isUiControllerAttached: Boolean = false
}
