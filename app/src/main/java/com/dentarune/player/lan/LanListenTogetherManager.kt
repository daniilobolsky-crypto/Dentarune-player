package com.dentarune.player.lan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.LanDiscoveredPeerOrRoom
import com.dentarune.player.data.model.LanRoomVisibility
import com.dentarune.player.data.model.UserProfile
import com.dentarune.player.data.model.computeCanonicalAlbumId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object RoomCodeCodec {
    const val ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    private val rng = java.security.SecureRandom()

    fun encodeLanRoomCode(ip: String): String {
        val parts = ip.split(".")
        val oct3 = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 255) ?: 1
        val oct4 = parts.getOrNull(3)?.toIntOrNull()?.coerceIn(0, 255) ?: 100
        val pin14 = rng.nextInt(1 shl 14)
        val packed30 = ((oct3 and 0xFF) shl 22) or ((oct4 and 0xFF) shl 14) or (pin14 and 0x3FFF)
        val chars = CharArray(6)
        for (i in 0 until 6) {
            val shift = (5 - i) * 5
            val idx = (packed30 ushr shift) and 0x1F
            chars[i] = ALPHABET[idx]
        }
        return String(chars)
    }

    fun sanitizeCodeInput(raw: String): String =
        raw.trim()
            .replace(" ", "")
            .replace("-", "")
            .uppercase(java.util.Locale.US)

    fun decodeLanIpFromRoomCode(prefixIp: String, code: String): String? {
        val trimmed = code.trim()
        if (trimmed.contains(".")) {
            val candidate = trimmed.substringBefore(":").trim()
            val octets = candidate.split(".")
            if (octets.size == 4 && octets.all { it.toIntOrNull() in 0..255 }) {
                return candidate
            }
            return null
        }
        val clean = sanitizeCodeInput(trimmed)
        if (clean.length == 6 && clean.all { ALPHABET.indexOf(it) >= 0 }) {
            var packed30 = 0
            for (ch in clean) {
                packed30 = (packed30 shl 5) or ALPHABET.indexOf(ch)
            }
            val oct3 = (packed30 ushr 22) and 0xFF
            val oct4 = (packed30 ushr 14) and 0xFF
            val localParts = prefixIp.split(".")
            val net1 = localParts.getOrNull(0) ?: "192"
            val net2 = localParts.getOrNull(1) ?: "168"
            return "$net1.$net2.$oct3.$oct4"
        }
        if (clean.length == 4 && clean.all { it in '0'..'9' || it in 'A'..'F' }) {
            return runCatching {
                val oct3 = clean.substring(0, 2).toInt(16)
                val oct4 = clean.substring(2, 4).toInt(16)
                val localParts = prefixIp.split(".")
                val net1 = localParts.getOrNull(0) ?: "192"
                val net2 = localParts.getOrNull(1) ?: "168"
                "$net1.$net2.$oct3.$oct4"
            }.getOrNull()
        }
        return null
    }
}

enum class LanSessionMode {
    INACTIVE,
    HOSTING,
    JOINED
}

enum class LanPermissionMode {
    HOST_ONLY,
    EVERYONE
}

enum class LanAddPlacement {
    ADD_END,
    PLAY_NEXT,
    PLAY_NOW
}

@Immutable
data class LanQueueEntry(
    val entryId: String = UUID.randomUUID().toString(),
    val track: AudioTrack,
    val addedByPeerName: String = "",
    val addedByPeerIp: String = ""
)

@Immutable
data class LanPeerMember(
    val id: String,
    val name: String,
    val ipAddress: String,
    val isHost: Boolean = false,
    val isAdmin: Boolean = false,
    val isBufferReady: Boolean = true,
    val cachedTracksCount: Int = 0,
    val deviceId: String = "",
    val avatarUrl: String? = null
)

@Immutable
data class LanCachedTrackEntry(
    val trackId: Long,
    val title: String,
    val artist: String,
    val localFilePath: String,
    val sizeBytes: Long,
    val cachedAtMs: Long,
    val addedByPeer: String
)

@Immutable
data class LanClockSyncSample(
    val rttMs: Long,
    val clockOffsetMs: Long
)

enum class LanDriftAction {
    IN_SYNC,
    RESET_NORMAL_SPEED,
    SOFT_SPEED_ADJUST,
    HARD_SEEK
}

@Immutable
data class LanDriftDecision(
    val action: LanDriftAction,
    val targetPositionMs: Long,
    val targetSpeed: Float,
    val signedDriftMs: Long
)

@Immutable
data class TrackReadyState(
    val trackId: Long,
    val peerId: String,
    val fileSizeBytes: Long = 0L,
    val isValid: Boolean = false,
    val isReady: Boolean = false
)

@Immutable
data class LanDiscretePlaybackEvent(
    val eventType: String,
    val trackId: Long,
    val queueIndex: Int,
    val positionMs: Long,
    val isPlaying: Boolean,
    val queueVersion: Long = 0L
)

@Immutable
data class LanPlaybackSnapshot(
    val queueVersion: Long,
    val queueChecksum: Long,
    val permissionMode: LanPermissionMode,
    val entries: List<LanQueueEntry>,
    val currentIndex: Int,
    val isPlaying: Boolean,
    val positionMs: Long,
    val hostElapsedRealtimeMs: Long,
    val scheduledStartElapsedMs: Long = 0L,
    val estimatedRttMs: Long = 0L,
    val hostClockOffsetMs: Long = 0L,
    val sentAtHostTimeMs: Long = hostElapsedRealtimeMs,
    val receivedAtGuestElapsedMs: Long = 0L,
    val isClockCalibrated: Boolean = false,
    val isWaitingForPeersToLoad: Boolean = false,
    val hostWaitingForPeers: Boolean = false,
    val isLocalTrackCached: Boolean = true
)

@Immutable
data class LanSessionState(
    val mode: LanSessionMode = LanSessionMode.INACTIVE,
    val permissionMode: LanPermissionMode = LanPermissionMode.HOST_ONLY,
    val roomVisibility: LanRoomVisibility = LanRoomVisibility.OPEN,
    val roomCode: String = "",
    val localIp: String = "127.0.0.1",
    val port: Int = 43990,
    val deviceName: String = android.os.Build.MODEL ?: "Dentarune Device",
    val members: List<LanPeerMember> = emptyList(),
    val sharedQueueEntries: List<LanQueueEntry> = emptyList(),
    val sharedQueueTrackIds: List<Long> = emptyList(),
    val queueVersion: Long = 0L,
    val queueChecksum: Long = 0L,
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val cachedTracks: List<LanCachedTrackEntry> = emptyList(),
    val cacheSizeBytes: Long = 0L,
    val freeDiskSpaceBytes: Long = 0L,
    val maxCacheLimitBytes: Long = -1L,
    val availableMaxCacheBytes: Long = 500L * 1024L * 1024L,
    val lastCacheCleanupMessage: String? = null,
    val isTransferringTrack: Boolean = false,
    val estimatedRttMs: Long = 0L,
    val isWaitingForPeersToLoad: Boolean = false,
    val trackReadyStates: Map<Long, Map<String, TrackReadyState>> = emptyMap()
) {
    val isActive: Boolean
        get() = mode != LanSessionMode.INACTIVE

    val isCurrentUserAdmin: Boolean
        get() = !isActive || mode == LanSessionMode.HOSTING || permissionMode == LanPermissionMode.EVERYONE

    val currentPositionMs: Long
        get() = positionMs

    val cacheBytesUsed: Long
        get() = cacheSizeBytes

    val freeDiskBytes: Long
        get() = freeDiskSpaceBytes

    val formattedCacheSize: String
        get() {
            val mb = cacheSizeBytes.toDouble() / (1024.0 * 1024.0)
            return "%.1f MB".format(java.util.Locale.US, mb)
        }

    val formattedFreeSpace: String
        get() {
            val mb = freeDiskSpaceBytes / (1024L * 1024L)
            return if (mb >= 1024) "%.1f GB".format(java.util.Locale.US, mb / 1024.0) else "$mb MB"
        }
}

@Immutable
data class LanIncomingDownloadRequest(
    val requestId: String,
    val trackId: Long,
    val trackTitle: String,
    val trackArtist: String,
    val requesterName: String,
    val requesterIp: String,
    val ownerIp: String,
    val isAlbumRequest: Boolean = false,
    val albumTitle: String = "",
    val trackCount: Int = 1
)

enum class LanDownloadApprovalStatus {
    APPROVED,
    DENIED,
    TIMEOUT,
    FAILED
}

data class LanDownloadApprovalResult(
    val status: LanDownloadApprovalStatus,
    val ownerIp: String = "",
    val fileExt: String = "mp3"
)

data class LanSavedAudioResult(
    val documentUri: String,
    val displayName: String,
    val mimeType: String,
    val localFilePath: String?
)

@Immutable
data class LanIncomingInvite(
    val senderName: String,
    val senderDeviceId: String,
    val senderIp: String,
    val roomCode: String,
    val hostIp: String,
    val roomVisibility: LanRoomVisibility = LanRoomVisibility.OPEN,
    val senderAvatarUrl: String? = null
)

sealed class LanFriendJoinResult {
    data class Approved(val roomCode: String, val hostIp: String) : LanFriendJoinResult()
    data class Denied(val reason: String = "denied") : LanFriendJoinResult()
    data class Failed(val error: String = "failed") : LanFriendJoinResult()
}

class LanListenTogetherManager(
    private val context: Context,
    private val onRemoteTrackReceivedAndQueued: (AudioTrack, Boolean) -> Unit = { _, _ -> },
    private val onStatusNotification: (String, String?) -> Unit = { _, _ -> }
) {
    var onRemoteTrackCached: ((AudioTrack) -> Unit)? = null
    var onRemoteArtworkCached: ((Long, String) -> Unit)? = null
    var onRoomStateSnapshotApplied: ((LanPlaybackSnapshot) -> Unit)? = null
    var onDiscretePlaybackEvent: ((LanDiscretePlaybackEvent) -> Unit)? = null
    var onHostExecuteCommand: ((command: String, payload: JSONObject) -> Unit)? = null
    var onRoomClosedRemotely: ((reasonMessage: String) -> Unit)? = null
    var onProvideHostPlaybackPosition: (() -> Pair<Boolean, Long>)? = null
    var onProvideLocalAlbumTracks: ((albumId: Long, albumTitle: String, artistName: String, trackId: Long) -> List<AudioTrack>)? = null
    var isAutoApproveTrackSendProvider: () -> Boolean = { false }
    var onAutoApprovedTrackSend: ((requesterName: String, trackTitle: String) -> Unit)? = null
    var isFriendOrSameAccountPredicate: (deviceId: String) -> Boolean = { false }
    var onIncomingInviteReceived: ((LanIncomingInvite) -> Unit)? = null

    val httpPort: Int
        get() = DEFAULT_PORT

    private fun currentStrings(): com.dentarune.player.ui.i18n.AppStrings {
        val lang = com.dentarune.player.ui.i18n.SystemLocaleBridge.resolveCurrentLanguage(context)
        return com.dentarune.player.ui.i18n.stringsForLanguage(lang)
    }

    companion object {
        const val MIN_FREE_SPACE_BYTES = 100L * 1024L * 1024L
        const val RESERVE_FREE_SPACE_BYTES = 1024L * 1024L * 1024L
        const val MIN_CONFIGURABLE_LIMIT_BYTES = 500L * 1024L * 1024L
        const val DEFAULT_PORT = 43990
        const val DISCOVERY_UDP_PORT = 43991
        const val BEACON_INTERVAL_MS = 2500L
        const val PEER_STALE_TIMEOUT_MS = 8500L
        const val SYNC_INTERVAL_MS = 1200L
        const val CLOCK_SYNC_BURST_COUNT = 3
        const val CLOCK_SYNC_WINDOW_SIZE = 5
        const val DRIFT_TOLERANCE_MS = 35L
        const val SOFT_SYNC_SETTLED_DRIFT_MS = 28L
        const val HARD_SYNC_DRIFT_THRESHOLD_MS = 150L
        const val SOFT_SYNC_SPEED_UP = 1.03f
        const val SOFT_SYNC_SLOW_DOWN = 0.97f
        const val SEEK_LATENCY_COMPENSATION_MS = 35L
        const val HOST_FAILOVER_MISSED_PINGS = 3
        const val BUFFER_READY_TIMEOUT_MS = 3000L
        const val SCHEDULED_START_LEAD_MS = 350L
        const val STREAM_BUFFER_SIZE = 64 * 1024
        const val MAX_HOST_PROACTIVE_PUSH_AHEAD = 1
        private const val ARTWORK_MAX_DIM_PX = 720
        private const val ARTWORK_NOT_FOUND_COOLDOWN_MS = 15_000L
        private val INVALID_FILENAME_CHARS_REGEX = Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]")
        private val MULTI_WHITESPACE_REGEX = Regex("\\s+")
        private val AUDIO_EXT_SANITIZE_REGEX = Regex("[^a-z0-9]")

        private fun sanitizeAudioExtension(rawExt: String?): String {
            val cleaned = rawExt.orEmpty()
                .trim()
                .lowercase(Locale.ROOT)
                .replace(AUDIO_EXT_SANITIZE_REGEX, "")
            return if (cleaned.length in 2..5) cleaned else "mp3"
        }

        fun computeClockSyncSample(
            clientSendMs: Long,
            hostReceiveMs: Long,
            hostSendMs: Long,
            clientReceiveMs: Long
        ): LanClockSyncSample {
            val serverProcessingMs = (hostSendMs - hostReceiveMs).coerceAtLeast(0L)
            val totalRoundTripMs = (clientReceiveMs - clientSendMs).coerceAtLeast(0L)
            val rttMs = (totalRoundTripMs - serverProcessingMs).coerceAtLeast(0L)
            val offsetMs = ((hostReceiveMs - clientSendMs) + (hostSendMs - clientReceiveMs)) / 2L
            return LanClockSyncSample(rttMs = rttMs, clockOffsetMs = offsetMs)
        }

        fun computeExpectedPlaybackPositionMs(
            snapshot: LanPlaybackSnapshot,
            guestNowElapsedMs: Long
        ): Long {
            val basePos = snapshot.positionMs.coerceAtLeast(0L)
            if (!snapshot.isPlaying) return basePos
            if (snapshot.isClockCalibrated && snapshot.sentAtHostTimeMs > 0L) {
                val estimatedHostNowMs = guestNowElapsedMs + snapshot.hostClockOffsetMs
                val elapsedSinceHostSendMs = (estimatedHostNowMs - snapshot.sentAtHostTimeMs)
                    .coerceIn(0L, 120_000L)
                return (basePos + elapsedSinceHostSendMs).coerceAtLeast(0L)
            }
            val localDeltaSinceReceiveMs = if (snapshot.receivedAtGuestElapsedMs > 0L) {
                (guestNowElapsedMs - snapshot.receivedAtGuestElapsedMs).coerceIn(0L, 120_000L)
            } else {
                0L
            }
            return (basePos + (snapshot.estimatedRttMs / 2L) + localDeltaSinceReceiveMs).coerceAtLeast(0L)
        }

        fun computeFailoverSeed(
            roomCode: String,
            queueVersion: Long,
            failedHostIp: String
        ): Long {
            var h = 1125899906842597L
            for (ch in roomCode) h = 31L * h + ch.code.toLong()
            h = 31L * h + queueVersion
            for (ch in failedHostIp) h = 31L * h + ch.code.toLong()
            return h
        }

        fun selectNextHostMember(
            members: List<LanPeerMember>,
            leavingHostIp: String,
            permissionMode: LanPermissionMode,
            seed: Long? = null,
            random: kotlin.random.Random? = null
        ): LanPeerMember? {
            val remaining = members.filter { it.ipAddress.isNotBlank() && it.ipAddress != leavingHostIp }
            if (remaining.isEmpty()) return null
            if (permissionMode == LanPermissionMode.EVERYONE) {
                return remaining.first()
            }
            val sortedCandidates = remaining.sortedBy { it.ipAddress }
            val rng = random ?: seed?.let { kotlin.random.Random(it) } ?: kotlin.random.Random.Default
            return sortedCandidates[rng.nextInt(sortedCandidates.size)]
        }

        fun evaluateGuestDriftCorrection(
            expectedPosMs: Long,
            localPosMs: Long,
            currentSpeed: Float,
            trackDurationMs: Long = 0L
        ): LanDriftDecision {
            val clampedExpected = if (trackDurationMs > 0L) {
                expectedPosMs.coerceIn(0L, (trackDurationMs - 200L).coerceAtLeast(0L))
            } else {
                expectedPosMs.coerceAtLeast(0L)
            }
            val signedDriftMs = clampedExpected - localPosMs.coerceAtLeast(0L)
            val absDriftMs = kotlin.math.abs(signedDriftMs)
            val isAdjustingSpeed = kotlin.math.abs(currentSpeed - 1.0f) > 0.005f

            return when {
                absDriftMs > HARD_SYNC_DRIFT_THRESHOLD_MS -> {
                    val compensated = clampedExpected + SEEK_LATENCY_COMPENSATION_MS
                    val seekTarget = if (trackDurationMs > 0L) {
                        compensated.coerceIn(0L, (trackDurationMs - 200L).coerceAtLeast(0L))
                    } else {
                        compensated.coerceAtLeast(0L)
                    }
                    LanDriftDecision(
                        action = LanDriftAction.HARD_SEEK,
                        targetPositionMs = seekTarget,
                        targetSpeed = 1.0f,
                        signedDriftMs = signedDriftMs
                    )
                }
                absDriftMs >= DRIFT_TOLERANCE_MS || (isAdjustingSpeed && absDriftMs >= SOFT_SYNC_SETTLED_DRIFT_MS) -> {
                    LanDriftDecision(
                        action = LanDriftAction.SOFT_SPEED_ADJUST,
                        targetPositionMs = clampedExpected,
                        targetSpeed = if (signedDriftMs > 0L) SOFT_SYNC_SPEED_UP else SOFT_SYNC_SLOW_DOWN,
                        signedDriftMs = signedDriftMs
                    )
                }
                isAdjustingSpeed -> {
                    LanDriftDecision(
                        action = LanDriftAction.RESET_NORMAL_SPEED,
                        targetPositionMs = clampedExpected,
                        targetSpeed = 1.0f,
                        signedDriftMs = signedDriftMs
                    )
                }
                else -> {
                    LanDriftDecision(
                        action = LanDriftAction.IN_SYNC,
                        targetPositionMs = clampedExpected,
                        targetSpeed = 1.0f,
                        signedDriftMs = signedDriftMs
                    )
                }
            }
        }

        fun sanitizeSafFolderComponent(rawName: String, fallback: String): String {
            val cleaned = rawName
                .trim()
                .takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                ?: fallback
            val sanitized = cleaned
                .replace(INVALID_FILENAME_CHARS_REGEX, "_")
                .replace(MULTI_WHITESPACE_REGEX, " ")
                .trim()
                .trim('.')
                .take(80)
            return sanitized.ifBlank { fallback }
        }

        fun resolveTrackArtistAndAlbumFolderNames(
            track: AudioTrack,
            unknownArtistFallback: String = "Unknown Artist"
        ): Pair<String, String> {
            val rawArtist = track.artist.trim()
                .takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                ?: track.displayArtist.trim()
                    .takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                ?: unknownArtistFallback
            val safeTitle = sanitizeSafFolderComponent(
                rawName = track.displayTitle,
                fallback = "Track_${track.id}"
            )
            val rawAlbum = track.album.trim()
                .takeIf {
                    it.isNotBlank() &&
                        !it.equals("<unknown>", ignoreCase = true) &&
                        !it.equals("LAN Jam", ignoreCase = true) &&
                        !it.equals("Unknown Album", ignoreCase = true)
                }
                ?: safeTitle
            val artistFolder = sanitizeSafFolderComponent(rawArtist, unknownArtistFallback)
            val albumFolder = sanitizeSafFolderComponent(rawAlbum, safeTitle)
            return artistFolder to albumFolder
        }

        fun findExistingChildNameCaseInsensitive(
            existingNames: Iterable<String>,
            targetName: String
        ): String? {
            val trimmedTarget = targetName.trim()
            if (trimmedTarget.isEmpty()) return null
            return existingNames.firstOrNull { it.trim().equals(trimmedTarget, ignoreCase = true) }
        }

        fun resolveUnifiedAlbumFolderSegments(
            existingArtistToAlbums: Map<String, List<String>>,
            track: AudioTrack,
            preferredArtistFolder: String? = null,
            preferredAlbumTitle: String? = null,
            unknownArtistFallback: String = "Unknown Artist"
        ): Pair<String, String> {
            val (defaultArtist, defaultAlbum) = resolveTrackArtistAndAlbumFolderNames(
                track = track,
                unknownArtistFallback = unknownArtistFallback
            )
            val desiredAlbum = preferredAlbumTitle?.trim()
                ?.takeIf {
                    it.isNotBlank() &&
                        !it.equals("<unknown>", ignoreCase = true) &&
                        !it.equals("LAN Jam", ignoreCase = true) &&
                        !it.equals("Unknown Album", ignoreCase = true)
                }
                ?.let { sanitizeSafFolderComponent(it, defaultAlbum) }
                ?: defaultAlbum

            for ((existingArtist, albumFolders) in existingArtistToAlbums) {
                val matchedAlbum = findExistingChildNameCaseInsensitive(albumFolders, desiredAlbum)
                if (matchedAlbum != null) {
                    return existingArtist to matchedAlbum
                }
            }

            val singlePreferredArtist = preferredArtistFolder
                ?.split(',', ';')
                ?.firstOrNull()
                ?.trim()
                ?.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
            val desiredArtist = singlePreferredArtist
                ?.let { sanitizeSafFolderComponent(it, defaultArtist) }
                ?: defaultArtist

            val matchedArtist = findExistingChildNameCaseInsensitive(
                existingNames = existingArtistToAlbums.keys,
                targetName = desiredArtist
            ) ?: desiredArtist

            return matchedArtist to desiredAlbum
        }

        fun verifyCachedAudioFileIntegrity(
            file: File?,
            expectedSizeBytes: Long = 0L
        ): Boolean {
            if (file == null || !file.exists() || !file.isFile) return false
            val actualLength = file.length()
            if (actualLength <= 0L) return false
            if (expectedSizeBytes > 0L && actualLength != expectedSizeBytes) return false

            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(file.absolutePath)
                val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
                val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                !durationStr.isNullOrBlank() || !hasAudio.isNullOrBlank() || !mime.isNullOrBlank() || actualLength > 128L
            } catch (e: RuntimeException) {

                if (e.message?.contains("Stub!", ignoreCase = true) == true) {
                    actualLength > 0L && (expectedSizeBytes <= 0L || actualLength == expectedSizeBytes)
                } else {
                    false
                }
            } catch (_: Exception) {
                false
            } finally {
                runCatching { retriever.release() }
            }
        }

        fun shouldMarkJoinerAsLateCatchUp(
            isRoomPlaying: Boolean,
            isWaitingForPeersToLoad: Boolean,
            activeTrackId: Long
        ): Boolean = isRoomPlaying && !isWaitingForPeersToLoad && activeTrackId != 0L

        fun areAllRoomPeersReadyForTrack(
            trackId: Long,
            memberPeerIds: Iterable<String>,
            readyTable: Map<Long, Map<String, TrackReadyState>>,
            deferredCatchUpPeerIds: Set<String> = emptySet()
        ): Boolean {
            val peers = memberPeerIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            if (peers.isEmpty() || trackId == 0L) return false
            val barrierPeers = peers.filterNot { it in deferredCatchUpPeerIds }.ifEmpty { peers }
            val perTrack = readyTable[trackId] ?: return false
            return barrierPeers.all { peerId ->
                val state = perTrack[peerId]
                state != null && state.isValid && state.isReady
            }
        }
    }

    private val prefs = context.getSharedPreferences("dentarune_lan_prefs", Context.MODE_PRIVATE)
    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    private val cacheDir = File(context.filesDir, "lan_audio_cache").apply {
        runCatching { if (!exists()) mkdirs() }
    }
    private val artworkCacheDir = File(context.filesDir, "lan_artwork_cache").apply {
        runCatching { if (!exists()) mkdirs() }
    }

    @Volatile
    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null
    private var syncJob: Job? = null
    private var preloadJob: Job? = null
    private val downloadMutex = Mutex()
    private val cacheLock = Any()

    @Volatile
    private var hostIpAddress: String? = null
    private var networkCallbackRegistered = false

    private val hostedTrackFiles = ConcurrentHashMap<Long, AudioTrack>()
    private val cachedEntriesMap = ConcurrentHashMap<Long, LanCachedTrackEntry>()
    private val peerLastSeenMs = ConcurrentHashMap<String, Long>()
    private val peerBufferReadyMap = ConcurrentHashMap<String, Boolean>()
    private val trackReadyByTrackId = ConcurrentHashMap<Long, ConcurrentHashMap<String, TrackReadyState>>()
    private val pushedPeerTracks = ConcurrentHashMap.newKeySet<String>()
    private val lateJoiningCatchUpTrackByPeer = ConcurrentHashMap<String, Long>()
    @Volatile
    private var hostDesiredIsPlaying: Boolean = false
    @Volatile
    private var currentPreloadingTrackId: Long = 0L
    @Volatile
    private var preloadExhaustedAtVersionAndIndex: Pair<Long, Int>? = null
    @Volatile
    private var latestGuestHostSnapshot: LanPlaybackSnapshot? = null
    private val activeSocketClients = ConcurrentHashMap.newKeySet<Socket>()
    private val inFlightArtworkTrackIds = ConcurrentHashMap.newKeySet<Long>()
    private val missingArtworkCheckMs = ConcurrentHashMap<Long, Long>()
    private val pendingDownloadDecisions = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val _incomingDownloadRequests = MutableStateFlow<List<LanIncomingDownloadRequest>>(emptyList())
    val incomingDownloadRequests: StateFlow<List<LanIncomingDownloadRequest>> = _incomingDownloadRequests.asStateFlow()

    @Volatile
    private var localUserProfile: UserProfile = UserProfile()

    @Volatile
    private var isDiscoveryRequested: Boolean = false

    @Volatile
    private var isLanSheetCurrentlyOpen: Boolean = false

    private var udpBroadcastJob: Job? = null
    private var udpListenerJob: Job? = null
    private var httpFallbackScanJob: Job? = null
    private val discoveredPeersMap = ConcurrentHashMap<String, LanDiscoveredPeerOrRoom>()
    private val _discoveredPeers = MutableStateFlow<List<LanDiscoveredPeerOrRoom>>(emptyList())
    val discoveredPeers: StateFlow<List<LanDiscoveredPeerOrRoom>> = _discoveredPeers.asStateFlow()

    private val clockSyncLock = Any()
    private val clockSyncWindow = ArrayDeque<LanClockSyncSample>()

    @Volatile
    private var isClockCalibrated: Boolean = false

    @Volatile
    private var estimatedClockOffsetMs: Long = 0L

    @Volatile
    private var estimatedRttMs: Long = 0L

    private fun resetClockSyncState() {
        synchronized(clockSyncLock) {
            clockSyncWindow.clear()
            isClockCalibrated = false
            estimatedClockOffsetMs = 0L
            estimatedRttMs = 0L
        }
    }

    private fun updateClockSyncFromServerTimestamps(
        clientSendMs: Long,
        hostReceiveMs: Long,
        hostSendMs: Long,
        clientReceiveMs: Long
    ) {
        if (clientSendMs <= 0L || clientReceiveMs < clientSendMs) return
        val safeHostRx = if (hostReceiveMs > 0L) hostReceiveMs else hostSendMs
        val safeHostTx = if (hostSendMs > 0L) hostSendMs else safeHostRx
        if (safeHostRx <= 0L || safeHostTx <= 0L) return

        val sample = computeClockSyncSample(
            clientSendMs = clientSendMs,
            hostReceiveMs = safeHostRx,
            hostSendMs = safeHostTx,
            clientReceiveMs = clientReceiveMs
        )
        synchronized(clockSyncLock) {
            clockSyncWindow.addLast(sample)
            while (clockSyncWindow.size > CLOCK_SYNC_WINDOW_SIZE) {
                clockSyncWindow.removeFirst()
            }
            val bestSample = clockSyncWindow.minByOrNull { it.rttMs } ?: sample
            estimatedRttMs = bestSample.rttMs
            estimatedClockOffsetMs = if (!isClockCalibrated || kotlin.math.abs(bestSample.clockOffsetMs - estimatedClockOffsetMs) > 150L) {
                bestSample.clockOffsetMs
            } else {

                ((estimatedClockOffsetMs * 65L) + (bestSample.clockOffsetMs * 35L)) / 100L
            }
            isClockCalibrated = true
        }
    }

    fun computeExpectedPlaybackPositionMs(
        snapshot: LanPlaybackSnapshot,
        guestNowElapsedMs: Long = SystemClock.elapsedRealtime()
    ): Long = Companion.computeExpectedPlaybackPositionMs(snapshot, guestNowElapsedMs)

    private val _state = MutableStateFlow(
        LanSessionState(
            localIp = "192.168.1.100",
            freeDiskSpaceBytes = runCatching { cacheDir.usableSpace }.getOrDefault(0L),
            maxCacheLimitBytes = prefs.getLong("lan_cache_limit_bytes", -1L),
            availableMaxCacheBytes = computeAvailableMaxCacheBytes()
        )
    )
    val state: StateFlow<LanSessionState> = _state.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            handleNetworkUpdated()
        }

        override fun onLinkPropertiesChanged(network: Network, linkProperties: android.net.LinkProperties) {
            handleNetworkUpdated()
        }
    }

    init {
        scope.launch(Dispatchers.IO) {

            runCatching {
                val legacyCacheDir = File(context.cacheDir, "lan_jam_cache")
                if (legacyCacheDir.exists()) {
                    legacyCacheDir.deleteRecursively()
                }
            }
            val detectedIp = detectLocalIpv4AddressIo()
            _state.update { it.copy(localIp = detectedIp) }
            refreshCacheMetrics()
            enforceCachePolicySync(
                requiredBytes = 0L,
                protectedTrackIds = emptySet(),
                playHistoryTrackIds = emptyList(),
                isSessionActive = false,
                forceQuotaCheck = false
            )
        }
    }

    private fun registerWifiNetworkCallback() {
        if (networkCallbackRegistered) return
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val req = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                .build()
            cm.registerNetworkCallback(req, networkCallback)
            networkCallbackRegistered = true
        }
    }

    private fun unregisterWifiNetworkCallback() {
        if (!networkCallbackRegistered) return
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            cm.unregisterNetworkCallback(networkCallback)
        }
        networkCallbackRegistered = false
    }

    private fun handleNetworkUpdated() {
        scope.launch(Dispatchers.IO) {
            val newIp = detectLocalIpv4AddressIo()
            val prevIp = _state.value.localIp
            if (newIp != prevIp) {
                _state.update { st ->
                    val updatedRoomCode = if (st.mode == LanSessionMode.HOSTING) encodeRoomCode(newIp) else st.roomCode
                    st.copy(localIp = newIp, roomCode = updatedRoomCode)
                }
                if (_state.value.isActive) {
                    startLanSocketServer()
                }
            }
        }
    }

    private fun computeAvailableMaxCacheBytes(): Long {
        return try {
            val stat = android.os.StatFs(cacheDir.absolutePath)
            val avail = stat.availableBytes
            (avail - RESERVE_FREE_SPACE_BYTES).coerceAtLeast(MIN_CONFIGURABLE_LIMIT_BYTES)
        } catch (_: Exception) {
            val usable = runCatching { cacheDir.usableSpace }.getOrDefault(MIN_CONFIGURABLE_LIMIT_BYTES)
            (usable - RESERVE_FREE_SPACE_BYTES).coerceAtLeast(MIN_CONFIGURABLE_LIMIT_BYTES)
        }
    }

    fun getSavedMaxCacheLimitBytes(): Long =
        prefs.getLong("lan_cache_limit_bytes", -1L)

    fun setMaxCacheLimitBytes(limitBytes: Long, playHistoryTrackIds: List<Long> = emptyList()) {
        val normalized = if (limitBytes <= 0L) -1L else limitBytes.coerceAtLeast(MIN_CONFIGURABLE_LIMIT_BYTES)
        prefs.edit().putLong("lan_cache_limit_bytes", normalized).apply()
        val availMax = computeAvailableMaxCacheBytes()
        _state.update {
            it.copy(
                maxCacheLimitBytes = normalized,
                availableMaxCacheBytes = availMax
            )
        }
        enforceCachePolicy(
            playHistoryTrackIds = playHistoryTrackIds,
            isSessionActive = _state.value.isActive,
            forceQuotaCheck = true
        )
    }

    fun refreshStorageMetrics() {
        scope.launch(Dispatchers.IO) {
            refreshCacheMetrics()
        }
    }

    private suspend fun detectLocalIpv4AddressIo(): String = withContext(Dispatchers.IO) {
        detectLocalIpv4AddressBlocking()
    }

    private fun detectLocalIpv4AddressBlocking(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching "192.168.1.100"
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (iface.isLoopback || !iface.isUp) continue
                val addresses = iface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith("192.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            return@runCatching ip
                        }
                    }
                }
            }
            "192.168.1.100"
        }.getOrDefault("192.168.1.100")
    }

    private fun encodeRoomCode(ip: String): String =
        RoomCodeCodec.encodeLanRoomCode(ip)

    private fun decodeIpFromRoomCode(prefixIp: String, code: String): String? =
        RoomCodeCodec.decodeLanIpFromRoomCode(prefixIp, code)

    fun computeQueueChecksum(entries: List<LanQueueEntry>): Long {
        var hash = 1125899906842597L
        for (entry in entries) {
            for (ch in entry.entryId) {
                hash = 31L * hash + ch.code.toLong()
            }
            hash = 31L * hash + entry.track.id
        }
        return hash
    }

    fun getStreamOrCacheUriForTrack(track: AudioTrack, sourcePeerIp: String? = null): String {
        val cachedFile = getCachedAudioFileForTrack(track.id)
        if (cachedFile != null && verifyCachedAudioFileIntegrity(cachedFile)) {
            return Uri.fromFile(cachedFile).toString()
        }
        val st = _state.value
        val isOwnTrack = (!sourcePeerIp.isNullOrBlank() && sourcePeerIp == st.localIp) ||
            hostedTrackFiles.containsKey(track.id)
        if (isOwnTrack) {
            val localKnown = hostedTrackFiles[track.id] ?: track
            if (localKnown.filePath.isNotBlank()) {
                val localFile = File(localKnown.filePath)
                if (localFile.exists() && localFile.length() > 0L) {
                    return Uri.fromFile(localFile).toString()
                }
            }
            if ((localKnown.contentUri.startsWith("content://") || localKnown.contentUri.startsWith("file://")) &&
                (!sourcePeerIp.isNullOrBlank() && sourcePeerIp == st.localIp || localKnown.contentUri.startsWith("file://"))
            ) {
                return localKnown.contentUri
            }
        }
        if (track.filePath.isNotBlank()) {
            val localFile = File(track.filePath)
            if (localFile.exists() && localFile.length() > 0L) {
                return Uri.fromFile(localFile).toString()
            }
        }
        if (track.contentUri.startsWith("file://")) {
            val path = runCatching { Uri.parse(track.contentUri).path }.getOrNull()
            if (!path.isNullOrBlank() && File(path).let { it.exists() && it.length() > 0L }) {
                return track.contentUri
            }
        }
        return ""
    }

    private fun resolveVerifiedLocalFileSizeForTrack(trackId: Long): Long {
        val cached = getCachedAudioFileForTrack(trackId)
        if (cached != null && verifyCachedAudioFileIntegrity(cached)) {
            return cached.length()
        }
        val known = hostedTrackFiles[trackId]
            ?: _state.value.sharedQueueEntries.find { it.track.id == trackId }?.track
        if (known != null) {
            if (known.filePath.isNotBlank()) {
                val f = File(known.filePath)
                if (verifyCachedAudioFileIntegrity(f)) {
                    return f.length()
                }
            }
            if (known.contentUri.startsWith("content://")) {
                val len = queryContentUriLength(known.contentUri)
                if (len > 0L) return len
            }
        }
        return 0L
    }

    private fun snapshotTrackReadyStates(): Map<Long, Map<String, TrackReadyState>> {
        val result = LinkedHashMap<Long, Map<String, TrackReadyState>>()
        for ((trackId, peerMap) in trackReadyByTrackId) {
            result[trackId] = HashMap(peerMap)
        }
        return result
    }

    fun recordPeerTrackReadyState(
        trackId: Long,
        peerIp: String,
        fileSizeBytes: Long,
        isValid: Boolean,
        isReady: Boolean
    ) {
        if (trackId == 0L || peerIp.isBlank()) return
        val perTrack = trackReadyByTrackId.getOrPut(trackId) { ConcurrentHashMap() }
        val effectiveReady = isReady && isValid
        perTrack[peerIp] = TrackReadyState(
            trackId = trackId,
            peerId = peerIp,
            fileSizeBytes = fileSizeBytes,
            isValid = isValid,
            isReady = effectiveReady
        )
        peerBufferReadyMap[peerIp] = effectiveReady
        if (effectiveReady) {
            lateJoiningCatchUpTrackByPeer.remove(peerIp, trackId)
        }
        val activeTrackId = _state.value.sharedQueueEntries
            .getOrNull(_state.value.currentIndex)?.track?.id ?: 0L
        val tableSnapshot = snapshotTrackReadyStates()
        _state.update { st ->
            val updatedMembers = st.members.map { m ->
                val readyForActive = if (activeTrackId != 0L) {
                    tableSnapshot[activeTrackId]?.get(m.ipAddress)?.let { it.isValid && it.isReady } ?: false
                } else {
                    true
                }
                m.copy(isBufferReady = readyForActive)
            }
            st.copy(
                members = updatedMembers,
                trackReadyStates = tableSnapshot
            )
        }
    }

    private fun currentDeferredCatchUpPeersForTrack(trackId: Long): Set<String> {
        if (trackId == 0L || lateJoiningCatchUpTrackByPeer.isEmpty()) return emptySet()
        val deferred = HashSet<String>()
        val it = lateJoiningCatchUpTrackByPeer.entries.iterator()
        while (it.hasNext()) {
            val entry = it.next()
            if (entry.value == trackId) {
                deferred.add(entry.key)
            } else {
                it.remove()
            }
        }
        return deferred
    }

    fun isEveryRoomMemberReadyForTrack(trackId: Long): Boolean {
        if (trackId == 0L) return false
        val st = _state.value
        val memberIps = st.members.map { it.ipAddress }.ifEmpty { listOf(st.localIp) }
        return areAllRoomPeersReadyForTrack(
            trackId = trackId,
            memberPeerIds = memberIps,
            readyTable = snapshotTrackReadyStates(),
            deferredCatchUpPeerIds = currentDeferredCatchUpPeersForTrack(trackId)
        )
    }

    fun notifyLocalTrackPreparedAndReady(trackId: Long, positionMs: Long = 0L) {
        if (trackId == 0L || !_state.value.isActive) return
        scope.launch(Dispatchers.IO) {
            val fileSize = resolveVerifiedLocalFileSizeForTrack(trackId)
            val isValid = fileSize > 0L
            val localIp = _state.value.localIp
            recordPeerTrackReadyState(
                trackId = trackId,
                peerIp = localIp,
                fileSizeBytes = fileSize,
                isValid = isValid,
                isReady = isValid
            )
            if (_state.value.mode == LanSessionMode.HOSTING) {
                evaluateHostTrackReadinessBarrier()
            } else if (_state.value.mode == LanSessionMode.JOINED) {
                val targetHostIp = hostIpAddress
                if (!targetHostIp.isNullOrBlank()) {
                    sendTrackCachedAndReadyToHost(
                        hostIp = targetHostIp,
                        trackId = trackId,
                        peerIp = localIp,
                        fileSizeBytes = fileSize,
                        isValid = isValid,
                        positionMs = positionMs
                    )
                }
            }
        }
    }

    private fun evaluateHostTrackReadinessBarrier() {
        val st = _state.value
        if (st.mode != LanSessionMode.HOSTING) return
        val activeEntry = st.sharedQueueEntries.getOrNull(st.currentIndex) ?: return
        val activeTrackId = activeEntry.track.id
        lateJoiningCatchUpTrackByPeer.entries.removeIf { it.value != activeTrackId }
        val allReady = isEveryRoomMemberReadyForTrack(activeTrackId)
        if (allReady) {
            val shouldStartPlaying = hostDesiredIsPlaying
            val targetPosMs = st.positionMs.coerceAtLeast(0L)
            val wasWaiting = st.isWaitingForPeersToLoad
            val wasPlaying = st.isPlaying
            _state.update { cur ->
                cur.copy(
                    isWaitingForPeersToLoad = false,
                    isPlaying = shouldStartPlaying
                )
            }
            if (shouldStartPlaying && (wasWaiting || !wasPlaying)) {
                emitAndBroadcastDiscretePlaybackEvent(
                    eventType = "START_PLAYBACK",
                    trackId = activeTrackId,
                    queueIndex = st.currentIndex,
                    positionMs = targetPosMs,
                    isPlaying = true
                )
            } else if (wasWaiting) {
                scope.launch(Dispatchers.IO) {
                    broadcastStateSnapshotToAllPeers()
                }
            }
        } else {
            _state.update { cur ->
                cur.copy(
                    isWaitingForPeersToLoad = true,
                    isPlaying = false
                )
            }
        }
    }

    fun emitAndBroadcastDiscretePlaybackEvent(
        eventType: String,
        trackId: Long,
        queueIndex: Int,
        positionMs: Long,
        isPlaying: Boolean
    ) {
        val qv = _state.value.queueVersion
        val event = LanDiscretePlaybackEvent(
            eventType = eventType,
            trackId = trackId,
            queueIndex = queueIndex,
            positionMs = positionMs.coerceAtLeast(0L),
            isPlaying = isPlaying,
            queueVersion = qv
        )
        scope.launch(Dispatchers.Main) {
            onDiscretePlaybackEvent?.invoke(event)
        }
        if (_state.value.mode == LanSessionMode.HOSTING) {
            scope.launch(Dispatchers.IO) {
                broadcastEventToPeers(
                    eventType = eventType,
                    eventJson = JSONObject().apply {
                        put("trackId", trackId)
                        put("queueIndex", queueIndex)
                        put("positionMs", positionMs.coerceAtLeast(0L))
                        put("isPlaying", isPlaying)
                        put("queueVersion", qv)
                    }
                )
                broadcastStateSnapshotToAllPeers()
            }
        }
    }

    private fun distributeUpcomingWindowToGuests() {
        val st = _state.value
        if (st.mode != LanSessionMode.HOSTING || st.sharedQueueEntries.isEmpty()) return
        val guests = st.members.filter {
            it.ipAddress.isNotBlank() &&
                it.ipAddress != st.localIp &&
                !lateJoiningCatchUpTrackByPeer.containsKey(it.ipAddress)
        }
        if (guests.isEmpty()) return
        val safeIdx = st.currentIndex.coerceIn(0, st.sharedQueueEntries.lastIndex)
        val endIdx = minOf(safeIdx + MAX_HOST_PROACTIVE_PUSH_AHEAD, st.sharedQueueEntries.lastIndex)
        val windowEntries = (safeIdx..endIdx).map { st.sharedQueueEntries[it] }
        scope.launch(Dispatchers.IO) {
            for (entry in windowEntries) {
                val track = hostedTrackFiles[entry.track.id] ?: entry.track
                for (guest in guests) {
                    val alreadyReady = trackReadyByTrackId[track.id]?.get(guest.ipAddress)?.let {
                        it.isValid && it.isReady
                    } == true
                    val pushKey = "${guest.ipAddress}_${track.id}"
                    if (!alreadyReady && pushedPeerTracks.add(pushKey)) {
                        launch(Dispatchers.IO) {
                            val ok = pushTrackBinaryToPeer(guest.ipAddress, track, entry.addedByPeerIp.ifBlank { st.localIp })
                            if (!ok) {
                                pushedPeerTracks.remove(pushKey)
                            }
                        }
                    }
                }
            }
        }
    }

    fun ensureTrackCachedOnHost(track: AudioTrack, sourcePeerIp: String?) {
        val peerIp = sourcePeerIp?.takeIf { it.isNotBlank() && it != _state.value.localIp } ?: return
        hostedTrackFiles.putIfAbsent(track.id, track)
        fetchArtworkFromPeerIfMissing(peerIp, track.id)
        val existingCached = getCachedAudioFileForTrack(track.id)
        if (existingCached != null && verifyCachedAudioFileIntegrity(existingCached)) {
            val localIpNow = _state.value.localIp
            recordPeerTrackReadyState(
                trackId = track.id,
                peerIp = localIpNow,
                fileSizeBytes = existingCached.length(),
                isValid = true,
                isReady = true
            )
            recordPeerTrackReadyState(
                trackId = track.id,
                peerIp = peerIp,
                fileSizeBytes = existingCached.length(),
                isValid = true,
                isReady = true
            )
            evaluateHostTrackReadinessBarrier()
            distributeUpcomingWindowToGuests()
            return
        }
        scope.launch(Dispatchers.IO) {
            val downloaded = fetchTrackFromHostIfMissing(peerIp, track.id)
            if (downloaded != null) {
                val len = File(downloaded.filePath).length()
                val localIpNow = _state.value.localIp
                recordPeerTrackReadyState(
                    trackId = downloaded.id,
                    peerIp = localIpNow,
                    fileSizeBytes = len,
                    isValid = true,
                    isReady = true
                )
                recordPeerTrackReadyState(
                    trackId = downloaded.id,
                    peerIp = peerIp,
                    fileSizeBytes = len,
                    isValid = true,
                    isReady = true
                )
                evaluateHostTrackReadinessBarrier()
                withContext(Dispatchers.Main) {
                    onRemoteTrackCached?.invoke(downloaded)
                }

                if (_state.value.mode == LanSessionMode.HOSTING) {
                    val otherGuests = _state.value.members.filter {
                        it.ipAddress != _state.value.localIp && it.ipAddress != peerIp
                    }
                    otherGuests.forEach { guest ->
                        launch(Dispatchers.IO) {
                            pushTrackBinaryToPeer(guest.ipAddress, downloaded, peerIp)
                        }
                    }
                }
            }
        }
    }

    fun getCachedArtworkFileForTrack(trackId: Long): File? {
        val f = File(artworkCacheDir, "lan_art_${trackId}.jpg")
        return if (f.exists() && f.length() > 0L) f else null
    }

    private fun hasArtworkForTrack(track: AudioTrack): Boolean {
        if (getCachedArtworkFileForTrack(track.id) != null) return true
        if (!track.albumArtUri.isNullOrBlank()) return true
        if (track.filePath.isNotBlank() && File(track.filePath).exists()) return true
        return track.contentUri.startsWith("content://")
    }

    private fun decodeAndScaleBitmapToJpeg(bytes: ByteArray): ByteArray? {
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while ((bounds.outWidth / sampleSize) > ARTWORK_MAX_DIM_PX * 2 ||
            (bounds.outHeight / sampleSize) > ARTWORK_MAX_DIM_PX * 2
        ) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        var scaled: Bitmap? = null
        return try {
            val maxSide = maxOf(raw.width, raw.height)
            val target = if (maxSide > ARTWORK_MAX_DIM_PX) {
                val ratio = ARTWORK_MAX_DIM_PX.toFloat() / maxSide.toFloat()
                val targetW = (raw.width * ratio).toInt().coerceAtLeast(1)
                val targetH = (raw.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(raw, targetW, targetH, true).also { scaled = it }
            } else {
                raw
            }
            val baos = ByteArrayOutputStream()
            target.compress(Bitmap.CompressFormat.JPEG, 85, baos)
            baos.toByteArray().takeIf { it.isNotEmpty() }
        } finally {
            if (scaled != null && scaled !== raw && !scaled!!.isRecycled) {
                scaled!!.recycle()
            }
            if (!raw.isRecycled) {
                raw.recycle()
            }
        }
    }

    private fun extractScaledJpegArtworkBytes(track: AudioTrack?): ByteArray? {
        if (track == null) return null
        val artUriStr = track.albumArtUri
        if (!artUriStr.isNullOrBlank() && !artUriStr.startsWith("http://") && !artUriStr.startsWith("https://")) {
            val rawUriBytes = runCatching {
                val uri = Uri.parse(artUriStr)
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (rawUriBytes != null && rawUriBytes.isNotEmpty()) {
                decodeAndScaleBitmapToJpeg(rawUriBytes)?.let { return it }
            }
        }
        val cachedAudio = getCachedAudioFileForTrack(track.id)
        val retriever = MediaMetadataRetriever()
        val embedded: ByteArray? = try {
            when {
                track.filePath.isNotBlank() && File(track.filePath).exists() -> {
                    retriever.setDataSource(track.filePath)
                    retriever.embeddedPicture
                }
                cachedAudio != null && cachedAudio.exists() -> {
                    retriever.setDataSource(cachedAudio.absolutePath)
                    retriever.embeddedPicture
                }
                track.contentUri.startsWith("content://") -> {
                    retriever.setDataSource(context, Uri.parse(track.contentUri))
                    retriever.embeddedPicture
                }
                track.contentUri.startsWith("file://") -> {
                    val path = Uri.parse(track.contentUri).path
                    if (!path.isNullOrBlank() && File(path).exists()) {
                        retriever.setDataSource(path)
                        retriever.embeddedPicture
                    } else null
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
        return embedded?.let { decodeAndScaleBitmapToJpeg(it) }
    }

    private fun saveArtworkBytesToCache(trackId: Long, bytes: ByteArray): File? {
        if (bytes.isEmpty()) return null
        return runCatching {
            if (!artworkCacheDir.exists()) artworkCacheDir.mkdirs()
            val target = File(artworkCacheDir, "lan_art_${trackId}.jpg")
            val tmp = File(artworkCacheDir, "lan_art_${trackId}_${System.nanoTime()}.jpg.tmp")
            FileOutputStream(tmp).use { fos ->
                fos.write(bytes)
                fos.flush()
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                runCatching { tmp.delete() }
            }
            if (target.exists() && target.length() > 0L) target else null
        }.getOrNull()
    }

    private fun downloadArtworkBytesOverHttp(peerIp: String, trackId: Long): ByteArray? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("http://$peerIp:$DEFAULT_PORT/artwork/$trackId")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3000
                readTimeout = 5000
                useCaches = false
            }
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                conn.inputStream.use { it.readBytes() }.takeIf { it.isNotEmpty() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun resolveArtworkJpegBytesForTrack(trackId: Long): ByteArray? {
        getCachedArtworkFileForTrack(trackId)?.let { cached ->
            val bytes = runCatching { cached.readBytes() }.getOrNull()
            if (bytes != null && bytes.isNotEmpty()) return bytes
        }
        val trackMeta = hostedTrackFiles[trackId]
            ?: _state.value.sharedQueueEntries.find { it.track.id == trackId }?.track
        extractScaledJpegArtworkBytes(trackMeta)?.let { bytes ->
            saveArtworkBytesToCache(trackId, bytes)
            return bytes
        }
        if (_state.value.mode == LanSessionMode.HOSTING) {
            val ownerIp = _state.value.sharedQueueEntries
                .find { it.track.id == trackId }
                ?.addedByPeerIp
                ?.takeIf { it.isNotBlank() && it != _state.value.localIp }
            if (ownerIp != null) {
                downloadArtworkBytesOverHttp(ownerIp, trackId)?.let { bytes ->
                    saveArtworkBytesToCache(trackId, bytes)
                    return bytes
                }
            }
        }
        return null
    }

    fun fetchArtworkFromPeerIfMissing(sourcePeerIp: String?, trackId: Long) {
        if (getCachedArtworkFileForTrack(trackId) != null) return
        val lastMiss = missingArtworkCheckMs[trackId]
        if (lastMiss != null && (SystemClock.elapsedRealtime() - lastMiss) < ARTWORK_NOT_FOUND_COOLDOWN_MS) {
            return
        }
        val st = _state.value
        val candidateIps = buildList {
            if (st.mode == LanSessionMode.JOINED) {
                hostIpAddress?.takeIf { it.isNotBlank() && it != st.localIp }?.let { add(it) }
            }
            sourcePeerIp?.takeIf { it.isNotBlank() && it != st.localIp }?.let { add(it) }
        }.distinct()
        if (candidateIps.isEmpty()) return
        if (!inFlightArtworkTrackIds.add(trackId)) return

        scope.launch(Dispatchers.IO) {
            try {
                performArtworkDownloadAndApply(candidateIps, trackId)
            } finally {
                inFlightArtworkTrackIds.remove(trackId)
            }
        }
    }

    private suspend fun fetchArtworkFromPeerIfMissingBlocking(
        sourcePeerIp: String?,
        trackId: Long,
        timeoutMs: Long = 1500L
    ): String? {
        getCachedArtworkFileForTrack(trackId)?.let { return Uri.fromFile(it).toString() }
        val lastMiss = missingArtworkCheckMs[trackId]
        if (lastMiss != null && (SystemClock.elapsedRealtime() - lastMiss) < ARTWORK_NOT_FOUND_COOLDOWN_MS) {
            return null
        }
        val st = _state.value
        val candidateIps = buildList {
            if (st.mode == LanSessionMode.JOINED) {
                hostIpAddress?.takeIf { it.isNotBlank() && it != st.localIp }?.let { add(it) }
            }
            sourcePeerIp?.takeIf { it.isNotBlank() && it != st.localIp }?.let { add(it) }
        }.distinct()
        if (candidateIps.isEmpty()) return null
        return withTimeoutOrNull(timeoutMs) {
            withContext(Dispatchers.IO) {
                if (!inFlightArtworkTrackIds.add(trackId)) {

                    repeat(10) {
                        delay(100L)
                        getCachedArtworkFileForTrack(trackId)?.let { return@withContext Uri.fromFile(it).toString() }
                        if (!inFlightArtworkTrackIds.contains(trackId)) return@repeat
                    }
                    return@withContext getCachedArtworkFileForTrack(trackId)?.let { Uri.fromFile(it).toString() }
                }
                try {
                    performArtworkDownloadAndApply(candidateIps, trackId)
                } finally {
                    inFlightArtworkTrackIds.remove(trackId)
                }
            }
        }
    }

    private suspend fun performArtworkDownloadAndApply(candidateIps: List<String>, trackId: Long): String? {
        var savedFile: File? = null
        for (ip in candidateIps) {
            val bytes = downloadArtworkBytesOverHttp(ip, trackId)
            if (bytes != null && bytes.isNotEmpty()) {
                savedFile = saveArtworkBytesToCache(trackId, bytes)
                if (savedFile != null) break
            }
        }
        return if (savedFile != null) {
            val artUri = Uri.fromFile(savedFile).toString()
            missingArtworkCheckMs.remove(trackId)
            hostedTrackFiles[trackId]?.let { existing ->
                hostedTrackFiles[trackId] = existing.copy(albumArtUri = artUri)
            }
            _state.update { cur ->
                cur.copy(
                    sharedQueueEntries = cur.sharedQueueEntries.map { entry ->
                        if (entry.track.id == trackId) {
                            entry.copy(track = entry.track.copy(albumArtUri = artUri))
                        } else {
                            entry
                        }
                    }
                )
            }
            withContext(Dispatchers.Main) {
                onRemoteArtworkCached?.invoke(trackId, artUri)
            }
            artUri
        } else {
            missingArtworkCheckMs[trackId] = SystemClock.elapsedRealtime()
            null
        }
    }

    fun startHosting(
        initialQueue: List<AudioTrack> = emptyList(),
        initialIndex: Int = 0,
        isPlaying: Boolean = false,
        positionMs: Long = 0L,
        permissionMode: LanPermissionMode = LanPermissionMode.HOST_ONLY,
        visibility: LanRoomVisibility = LanRoomVisibility.OPEN
    ) {
        stopSession(clearCache = false, notifyLeave = false)
        registerWifiNetworkCallback()
        val localIp = _state.value.localIp.takeIf { it != "127.0.0.1" } ?: detectLocalIpv4AddressBlocking()
        val roomCode = encodeRoomCode(localIp)
        val s = currentStrings()
        val profile = localUserProfile
        val selfName = profile.displayName.ifBlank { _state.value.deviceName }
        val localAvatarUrl = resolveLocalAvatarFile()?.let { Uri.fromFile(it).toString() }
        val selfPeer = LanPeerMember(
            id = "host_$localIp",
            name = "$selfName ${s.lanHostSuffix}",
            ipAddress = localIp,
            isHost = true,
            isAdmin = true,
            isBufferReady = true,
            cachedTracksCount = initialQueue.size,
            deviceId = profile.deviceId,
            avatarUrl = localAvatarUrl
        )

        hostedTrackFiles.clear()
        peerLastSeenMs.clear()
        peerBufferReadyMap.clear()
        trackReadyByTrackId.clear()
        pushedPeerTracks.clear()
        lateJoiningCatchUpTrackByPeer.clear()
        currentPreloadingTrackId = 0L
        preloadExhaustedAtVersionAndIndex = null
        latestGuestHostSnapshot = null
        peerBufferReadyMap[localIp] = true
        hostDesiredIsPlaying = isPlaying

        val initialEntries = initialQueue.map { track ->
            hostedTrackFiles[track.id] = track
            val perTrack = trackReadyByTrackId.getOrPut(track.id) { ConcurrentHashMap() }
            perTrack[localIp] = TrackReadyState(
                trackId = track.id,
                peerId = localIp,
                fileSizeBytes = resolveTrackByteLength(track, null).coerceAtLeast(1L),
                isValid = true,
                isReady = true
            )
            LanQueueEntry(
                entryId = UUID.randomUUID().toString(),
                track = track,
                addedByPeerName = selfName,
                addedByPeerIp = localIp
            )
        }
        val checksum = computeQueueChecksum(initialEntries)

        _state.update {
            it.copy(
                mode = LanSessionMode.HOSTING,
                permissionMode = permissionMode,
                roomVisibility = visibility,
                roomCode = roomCode,
                localIp = localIp,
                deviceName = selfName,
                members = listOf(selfPeer),
                sharedQueueEntries = initialEntries,
                sharedQueueTrackIds = initialEntries.map { e -> e.track.id }.distinct(),
                queueVersion = 1L,
                queueChecksum = checksum,
                currentIndex = initialIndex.coerceIn(0, (initialEntries.size - 1).coerceAtLeast(0)),
                isPlaying = isPlaying,
                positionMs = positionMs.coerceAtLeast(0L),
                isWaitingForPeersToLoad = false,
                trackReadyStates = snapshotTrackReadyStates()
            )
        }

        ensureLanSocketServerRunning()
        startHostHeartbeatLoop()

        scope.launch(Dispatchers.IO) {
            val freshIp = detectLocalIpv4AddressIo()
            if (freshIp != localIp && _state.value.mode == LanSessionMode.HOSTING) {
                val updatedCode = encodeRoomCode(freshIp)
                _state.update { st ->
                    st.copy(
                        localIp = freshIp,
                        roomCode = updatedCode,
                        members = st.members.map { m ->
                            if (m.isHost) m.copy(id = "host_$freshIp", ipAddress = freshIp) else m
                        }
                    )
                }
            }
            refreshCacheMetrics()
        }
    }

    fun joinWithCode(
        inputCode: String,
        playHistoryIds: List<Long> = emptyList(),
        hostIpOverride: String? = null
    ) {
        val s = currentStrings()
        val rawTrimmed = inputCode.trim()
        val isConnectUri = rawTrimmed.contains("://")
        val parsedUri = if (isConnectUri) runCatching { Uri.parse(rawTrimmed) }.getOrNull() else null
        val parsedUriCode = parsedUri?.let {
            it.getQueryParameter("code") ?: it.getQueryParameter("room")
        }
        val parsedUriIp = parsedUri?.let { u ->
            u.getQueryParameter("ip")?.takeIf { it.isNotBlank() }
                ?: u.host?.takeIf { h ->
                    val parts = h.split(".")
                    parts.size == 4 && parts.all { p -> p.toIntOrNull() in 0..255 }
                }
        }

        val cleanCode = RoomCodeCodec.sanitizeCodeInput(parsedUriCode ?: rawTrimmed)
        val localIp = _state.value.localIp.takeIf { it != "127.0.0.1" } ?: detectLocalIpv4AddressBlocking()
        val targetHostIp = hostIpOverride?.takeIf { it.isNotBlank() && it != "127.0.0.1" }
            ?: parsedUriIp?.takeIf { it.isNotBlank() && it != "127.0.0.1" }
            ?: decodeIpFromRoomCode(localIp, parsedUriCode ?: rawTrimmed)

        if (cleanCode.length < 4 || targetHostIp.isNullOrBlank()) {
            onStatusNotification(s.lanInvalidCodeTitle, s.lanInvalidCodeSubtitle)
            return
        }

        val currentState = _state.value
        if ((currentState.mode == LanSessionMode.HOSTING && currentState.roomCode.equals(cleanCode, ignoreCase = true)) ||
            (localIp != "127.0.0.1" && targetHostIp == localIp)
        ) {
            onStatusNotification(s.lanInvalidCodeTitle, s.lanInvalidCodeSubtitle)
            return
        }
        if (currentState.mode == LanSessionMode.JOINED &&
            currentState.roomCode.equals(cleanCode, ignoreCase = true) &&
            hostIpAddress == targetHostIp
        ) {
            return
        }

        stopSession(clearCache = false, notifyLeave = false)
        registerWifiNetworkCallback()
        hostIpAddress = targetHostIp

        val profile = localUserProfile
        val selfName = profile.displayName.ifBlank { _state.value.deviceName }
        val localAvatarUrl = resolveLocalAvatarFile()?.let { Uri.fromFile(it).toString() }
        val selfMember = LanPeerMember(
            id = "peer_$localIp",
            name = selfName,
            ipAddress = localIp,
            isHost = false,
            isAdmin = false,
            deviceId = profile.deviceId,
            avatarUrl = localAvatarUrl
        )
        val hostMember = LanPeerMember(
            id = "host_$targetHostIp",
            name = s.lanHostDeviceName(targetHostIp),
            ipAddress = targetHostIp,
            isHost = true,
            isAdmin = true
        )

        _state.update {
            it.copy(
                mode = LanSessionMode.JOINED,
                roomCode = cleanCode,
                localIp = localIp,
                deviceName = selfName,
                members = listOf(hostMember, selfMember),
                sharedQueueEntries = emptyList(),
                sharedQueueTrackIds = emptyList(),
                queueVersion = 0L,
                queueChecksum = 0L
            )
        }

        ensureLanSocketServerRunning()
        startPeerSyncLoop(targetHostIp, cleanCode, playHistoryIds)
    }

    fun updateHostAuthoritativeState(
        entries: List<LanQueueEntry>,
        currentIndex: Int,
        isPlaying: Boolean,
        positionMs: Long,
        incrementQueueVersion: Boolean = true,
        coordinateBufferStart: Boolean = false
    ) {
        if (_state.value.mode != LanSessionMode.HOSTING) return
        val localIpNow = _state.value.localIp
        entries.forEach { entry ->
            val existing = hostedTrackFiles[entry.track.id]
            if (existing == null || entry.track.filePath.isNotBlank()) {
                hostedTrackFiles[entry.track.id] = entry.track
            }
            if (isTrackAvailableLocallyOnDevice(entry.track.id)) {
                val perTrack = trackReadyByTrackId.getOrPut(entry.track.id) { ConcurrentHashMap() }
                if (perTrack[localIpNow]?.isReady != true) {
                    perTrack[localIpNow] = TrackReadyState(
                        trackId = entry.track.id,
                        peerId = localIpNow,
                        fileSizeBytes = resolveVerifiedLocalFileSizeForTrack(entry.track.id).coerceAtLeast(1L),
                        isValid = true,
                        isReady = true
                    )
                }
            }
        }

        hostDesiredIsPlaying = isPlaying
        val nextVersion = if (incrementQueueVersion) _state.value.queueVersion + 1L else _state.value.queueVersion
        val nextChecksum = computeQueueChecksum(entries)
        val safeIndex = if (entries.isEmpty()) 0 else currentIndex.coerceIn(0, entries.lastIndex)
        val activeTrackId = entries.getOrNull(safeIndex)?.track?.id ?: 0L
        lateJoiningCatchUpTrackByPeer.entries.removeIf { it.value != activeTrackId }
        val allPeersReady = if (activeTrackId != 0L) {
            isEveryRoomMemberReadyForTrack(activeTrackId)
        } else {
            true
        }
        val effectiveIsPlaying = isPlaying && allPeersReady
        val waitingForPeers = isPlaying && !allPeersReady && entries.isNotEmpty()

        _state.update { st ->
            st.copy(
                sharedQueueEntries = entries,
                sharedQueueTrackIds = entries.map { it.track.id }.distinct(),
                queueVersion = nextVersion,
                queueChecksum = nextChecksum,
                currentIndex = safeIndex,
                isPlaying = effectiveIsPlaying,
                positionMs = positionMs.coerceAtLeast(0L),
                isWaitingForPeersToLoad = waitingForPeers,
                trackReadyStates = snapshotTrackReadyStates()
            )
        }

        distributeUpcomingWindowToGuests()

        val scheduledStart = if (coordinateBufferStart && effectiveIsPlaying) {
            SystemClock.elapsedRealtime() + SCHEDULED_START_LEAD_MS
        } else {
            0L
        }

        scope.launch(Dispatchers.IO) {
            broadcastStateSnapshotToAllPeers(scheduledStartElapsedMs = scheduledStart)
        }
    }

    fun sendCommandOrApplyOnHost(
        command: String,
        payload: JSONObject = JSONObject(),
        tracksToUpload: List<AudioTrack> = emptyList(),
        playHistoryIds: List<Long> = emptyList()
    ) {
        val currentState = _state.value
        if (!currentState.isActive) return

        if (command != "ADD_END" && !currentState.isCurrentUserAdmin) {
            return
        }

        if (currentState.mode == LanSessionMode.HOSTING) {
            scope.launch(Dispatchers.IO) {
                tracksToUpload.forEach { track ->
                    hostedTrackFiles[track.id] = track
                }
                withContext(Dispatchers.Main) {
                    onHostExecuteCommand?.invoke(command, payload)
                }
            }
        } else {
            val targetHostIp = hostIpAddress ?: return
            scope.launch(Dispatchers.IO) {

                tracksToUpload.forEach { track ->
                    hostedTrackFiles[track.id] = track
                }
                if (tracksToUpload.isNotEmpty()) {

                    pushTrackBinaryToPeer(targetHostIp, tracksToUpload.first(), currentState.deviceName)
                }
                sendCommandToHostSocket(targetHostIp, command, payload)

                for (track in tracksToUpload.drop(1)) {
                    if (!isActive || _state.value.mode != LanSessionMode.JOINED) break
                    pushTrackBinaryToPeer(targetHostIp, track, currentState.deviceName)
                }
            }
        }
    }

    fun addTrackToSharedSession(
        track: AudioTrack,
        playHistoryIds: List<Long>,
        placement: LanAddPlacement = LanAddPlacement.ADD_END
    ) {
        addTracksToSharedSession(listOf(track), playHistoryIds, placement)
    }

    fun addTracksToSharedSession(
        tracks: List<AudioTrack>,
        playHistoryIds: List<Long>,
        placement: LanAddPlacement = LanAddPlacement.ADD_END
    ) {
        if (!_state.value.isActive || tracks.isEmpty()) return
        val effectivePlacement = if (_state.value.isCurrentUserAdmin) {
            placement
        } else {
            LanAddPlacement.ADD_END
        }
        val cmdName = when (effectivePlacement) {
            LanAddPlacement.ADD_END -> "ADD_END"
            LanAddPlacement.PLAY_NEXT -> "ADD_NEXT"
            LanAddPlacement.PLAY_NOW -> "PLAY_NOW"
        }
        val entriesJson = JSONArray()
        tracks.forEach { t ->
            hostedTrackFiles[t.id] = t
            entriesJson.put(
                serializeQueueEntryJson(
                    LanQueueEntry(
                        entryId = UUID.randomUUID().toString(),
                        track = t,
                        addedByPeerName = _state.value.deviceName,
                        addedByPeerIp = _state.value.localIp
                    )
                )
            )
        }
        val payload = JSONObject().apply {
            put("senderName", _state.value.deviceName)
            put("senderIp", _state.value.localIp)
            put("entries", entriesJson)
        }
        sendCommandOrApplyOnHost(
            command = cmdName,
            payload = payload,
            tracksToUpload = tracks,
            playHistoryIds = playHistoryIds
        )
    }

    private fun getActiveAndUpcomingTrackIds(): Set<Long> {
        val st = _state.value
        val entries = st.sharedQueueEntries
        if (entries.isEmpty()) return emptySet()
        val start = st.currentIndex.coerceIn(0, entries.lastIndex)
        val result = HashSet<Long>()
        for (idx in start..entries.lastIndex) {
            result.add(entries[idx].track.id)
        }
        return result
    }

    fun getLatestGuestHostSnapshot(): LanPlaybackSnapshot? = latestGuestHostSnapshot

    private fun resolveTrackExtension(track: AudioTrack): String {
        val fromPath = track.filePath.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)
        if (fromPath.length in 2..4 && fromPath.all { it.isLetterOrDigit() }) {
            return fromPath
        }
        if (track.contentUri.startsWith("content://")) {
            val mime = runCatching {
                context.contentResolver.getType(Uri.parse(track.contentUri))?.lowercase(java.util.Locale.ROOT)
            }.getOrNull()
            if (!mime.isNullOrBlank()) {
                when {
                    mime.contains("wav") -> return "wav"
                    mime.contains("flac") -> return "flac"
                    mime.contains("mp4") || mime.contains("m4a") || mime.contains("aac") -> return "m4a"
                    mime.contains("ogg") || mime.contains("vorbis") -> return "ogg"
                    mime.contains("opus") -> return "opus"
                    mime.contains("mpeg") || mime.contains("mp3") -> return "mp3"
                }
            }
        }
        val fmt = track.audioFormatInfo.uppercase(java.util.Locale.ROOT)
        when {
            fmt.contains("WAV") -> return "wav"
            fmt.contains("FLAC") -> return "flac"
            fmt.contains("M4A") || fmt.contains("AAC") || fmt.contains("ALAC") -> return "m4a"
            fmt.contains("OGG") -> return "ogg"
            fmt.contains("OPUS") -> return "opus"
        }
        return "mp3"
    }

    private fun resolveMimeType(ext: String): String {
        return when (ext.lowercase(java.util.Locale.ROOT)) {
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "ogg", "oga" -> "audio/ogg"
            "m4a", "mp4", "aac" -> "audio/mp4"
            "opus" -> "audio/opus"
            else -> "audio/mpeg"
        }
    }

    private fun queryContentUriLength(contentUriStr: String): Long {
        if (contentUriStr.isBlank() || contentUriStr.startsWith("http://") || contentUriStr.startsWith("https://")) {
            return 0L
        }
        val uri = runCatching { Uri.parse(contentUriStr) }.getOrNull() ?: return 0L
        runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length > 0L) return afd.length
            }
        }
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        val size = cursor.getLong(idx)
                        if (size > 0L) return size
                    }
                }
            }
        }
        return 0L
    }

    private fun resolveTrackByteLength(track: AudioTrack?, cachedFile: File?): Long {
        if (cachedFile != null && cachedFile.exists() && cachedFile.length() > 0L) {
            return cachedFile.length()
        }
        if (track == null) return 0L
        if (track.filePath.isNotBlank()) {
            val f = File(track.filePath)
            if (f.exists() && f.length() > 0L) return f.length()
        }
        if (track.contentUri.isNotBlank() && !track.contentUri.startsWith("http")) {
            val len = queryContentUriLength(track.contentUri)
            if (len > 0L) return len
        }
        return 0L
    }

    private fun openTrackInputStream(track: AudioTrack?, cachedFile: File? = null): InputStream? {
        if (cachedFile != null && cachedFile.exists() && cachedFile.length() > 0L) {
            return runCatching { FileInputStream(cachedFile) }.getOrNull()
        }
        if (track == null) return null
        if (track.filePath.isNotBlank()) {
            val f = File(track.filePath)
            if (f.exists() && f.length() > 0L) {
                val fis = runCatching { FileInputStream(f) }.getOrNull()
                if (fis != null) return fis
            }
        }
        if (track.contentUri.isNotBlank() && !track.contentUri.startsWith("http")) {
            val uri = runCatching { Uri.parse(track.contentUri) }.getOrNull()
            if (uri != null) {
                return runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
            }
        }
        return null
    }

    private fun isTrackAvailableLocallyOnDevice(trackId: Long): Boolean {
        if (getCachedAudioFileForTrack(trackId) != null) return true
        val localTrack = hostedTrackFiles[trackId] ?: return false
        if (localTrack.filePath.isNotBlank()) {
            val f = File(localTrack.filePath)
            if (f.exists() && f.length() > 0L) return true
        }
        if (localTrack.contentUri.startsWith("content://") || localTrack.contentUri.startsWith("file://")) {
            return true
        }
        return false
    }

    fun getCachedAudioFileForTrack(trackId: Long): File? {
        val entry = cachedEntriesMap[trackId]
        if (entry != null) {
            val f = File(entry.localFilePath)
            if (f.exists() && f.length() > 0L) return f
        }
        val existing = runCatching {
            cacheDir.listFiles()?.firstOrNull {
                it.name.startsWith("lan_track_${trackId}.") && !it.name.endsWith(".tmp") && it.length() > 0L
            }
        }.getOrNull()
        return existing
    }

    fun enforceCachePolicy(
        playHistoryTrackIds: List<Long>,
        isSessionActive: Boolean = _state.value.isActive,
        forceQuotaCheck: Boolean = false
    ) {
        scope.launch(Dispatchers.IO) {
            enforceCachePolicySync(
                requiredBytes = 0L,
                protectedTrackIds = getActiveAndUpcomingTrackIds(),
                playHistoryTrackIds = playHistoryTrackIds,
                isSessionActive = isSessionActive,
                forceQuotaCheck = forceQuotaCheck
            )
        }
    }

    private fun extractTrackIdFromCacheFileName(fileName: String): Long? {
        if (!fileName.startsWith("lan_track_") || fileName.endsWith(".tmp")) return null
        return fileName.removePrefix("lan_track_").substringBefore('.').toLongOrNull()
    }

    private fun deleteCachedTrackFilesLocked(trackIds: List<Long>): Int {
        if (trackIds.isEmpty()) return 0
        var evictedCount = 0
        val localIpNow = _state.value.localIp
        val diskFiles = cacheDir.listFiles() ?: emptyArray()
        for (tid in trackIds) {
            val matching = diskFiles.filter { extractTrackIdFromCacheFileName(it.name) == tid }
            var deletedAny = false
            for (f in matching) {
                if (runCatching { f.delete() }.getOrDefault(false)) {
                    deletedAny = true
                }
            }
            val removedEntry = cachedEntriesMap.remove(tid)
            if (removedEntry != null) {
                val entryFile = File(removedEntry.localFilePath)
                if (entryFile.exists() && runCatching { entryFile.delete() }.getOrDefault(false)) {
                    deletedAny = true
                }
            }
            val artFile = File(artworkCacheDir, "lan_art_${tid}.jpg")
            if (artFile.exists()) {
                runCatching { artFile.delete() }
            }
            trackReadyByTrackId[tid]?.remove(localIpNow)
            pushedPeerTracks.removeIf { it.endsWith("_$tid") }
            if (deletedAny) evictedCount++
        }
        return evictedCount
    }

    private fun enforceCachePolicyForSequentialTarget(
        queueTrackIds: List<Long>,
        currentIndex: Int,
        targetQueueIndex: Int,
        targetTrackId: Long,
        requiredBytes: Long,
        playHistoryTrackIds: List<Long> = emptyList()
    ): Boolean {
        synchronized(cacheLock) {
            return runCatching {
                if (!cacheDir.exists()) cacheDir.mkdirs()
                val s = currentStrings()
                val nowMs = System.currentTimeMillis()
                (cacheDir.listFiles() ?: emptyArray()).forEach { f ->
                    if (f.name.endsWith(".tmp") && (nowMs - f.lastModified() > 60_000L)) {
                        runCatching { f.delete() }
                    }
                }

                val availMax = computeAvailableMaxCacheBytes()
                val savedLimit = getSavedMaxCacheLimitBytes()
                val effectiveLimitBytes = if (savedLimit <= 0L) availMax else minOf(savedLimit, availMax)
                val usable = runCatching { cacheDir.usableSpace }.getOrDefault(MIN_FREE_SPACE_BYTES * 2)

                val cachedSizes = LinkedHashMap<Long, Long>()
                val lastModifiedById = LinkedHashMap<Long, Long>()
                (cacheDir.listFiles() ?: emptyArray())
                    .filter { !it.name.endsWith(".tmp") }
                    .forEach { file ->
                        val tid = extractTrackIdFromCacheFileName(file.name)
                        if (tid != null) {
                            cachedSizes[tid] = (cachedSizes[tid] ?: 0L) + file.length()
                            lastModifiedById[tid] = file.lastModified()
                        } else {
                            runCatching { file.delete() }
                        }
                    }

                val plan = SequentialQueueCacheManager.planCacheEvictionForTarget(
                    queueTrackIds = queueTrackIds,
                    currentIndex = currentIndex,
                    targetQueueIndex = targetQueueIndex,
                    targetTrackId = targetTrackId,
                    requiredBytes = requiredBytes.coerceAtLeast(0L),
                    cachedTrackSizes = cachedSizes,
                    cacheLimitBytes = effectiveLimitBytes,
                    usableDiskBytes = usable,
                    minFreeSpaceBytes = MIN_FREE_SPACE_BYTES,
                    playHistoryOldestFirst = playHistoryTrackIds,
                    lastModifiedByTrackId = lastModifiedById
                )

                val evictedCount = deleteCachedTrackFilesLocked(plan.trackIdsToEvict)
                refreshCacheMetrics(
                    cleanupNote = if (evictedCount > 0) s.lanAutoCleanupNote(evictedCount) else null
                )
                if (evictedCount > 0) {
                    onStatusNotification(
                        s.notifLanCacheClearedTitle,
                        s.lanAutoCleanupNote(evictedCount)
                    )
                }
                plan.hasRoomAfterEviction
            }.getOrDefault(true)
        }
    }

    private fun enforceCachePolicySync(
        requiredBytes: Long,
        protectedTrackIds: Set<Long>,
        playHistoryTrackIds: List<Long>,
        isSessionActive: Boolean = _state.value.isActive,
        forceQuotaCheck: Boolean = false
    ) {
        synchronized(cacheLock) {
            runCatching {
                if (!cacheDir.exists()) cacheDir.mkdirs()
                val s = currentStrings()
                if (!isSessionActive && !forceQuotaCheck) {
                    val files = cacheDir.listFiles() ?: emptyArray()
                    var deletedCount = 0
                    files.forEach { f ->
                        if (runCatching { f.delete() }.getOrDefault(false)) deletedCount++
                    }
                    (artworkCacheDir.listFiles() ?: emptyArray()).forEach { f ->
                        runCatching { f.delete() }
                    }
                    cachedEntriesMap.clear()
                    inFlightArtworkTrackIds.clear()
                    missingArtworkCheckMs.clear()
                    refreshCacheMetrics(
                        cleanupNote = if (deletedCount > 0) "${s.notifLanCacheClearedTitle} (${s.formatFiles(deletedCount)})" else null
                    )
                    return
                }

                val nowMs = System.currentTimeMillis()
                (cacheDir.listFiles() ?: emptyArray()).forEach { f ->
                    if (f.name.endsWith(".tmp") && (nowMs - f.lastModified() > 60_000L)) {
                        runCatching { f.delete() }
                    }
                }

                val availMax = computeAvailableMaxCacheBytes()
                val savedLimit = getSavedMaxCacheLimitBytes()
                val effectiveLimitBytes = if (savedLimit <= 0L) availMax else minOf(savedLimit, availMax)
                val neededExtra = requiredBytes.coerceAtLeast(0L)
                val usable = runCatching { cacheDir.usableSpace }.getOrDefault(MIN_FREE_SPACE_BYTES * 2)

                val cachedSizes = LinkedHashMap<Long, Long>()
                val lastModifiedById = LinkedHashMap<Long, Long>()
                (cacheDir.listFiles() ?: emptyArray())
                    .filter { !it.name.endsWith(".tmp") }
                    .forEach { file ->
                        val tid = extractTrackIdFromCacheFileName(file.name)
                        if (tid != null) {
                            cachedSizes[tid] = (cachedSizes[tid] ?: 0L) + file.length()
                            lastModifiedById[tid] = file.lastModified()
                        } else {
                            runCatching { file.delete() }
                        }
                    }

                val st = _state.value
                val queueTrackIds = st.sharedQueueEntries.map { it.track.id }
                val safeCurrentIdx = if (queueTrackIds.isEmpty()) 0 else st.currentIndex.coerceIn(0, queueTrackIds.lastIndex)

                val toEvict = if (neededExtra <= 0L) {
                    SequentialQueueCacheManager.planCacheEvictionForQuotaShrink(
                        queueTrackIds = queueTrackIds,
                        currentIndex = safeCurrentIdx,
                        cachedTrackSizes = cachedSizes,
                        cacheLimitBytes = effectiveLimitBytes,
                        usableDiskBytes = usable,
                        minFreeSpaceBytes = MIN_FREE_SPACE_BYTES,
                        playHistoryOldestFirst = playHistoryTrackIds,
                        lastModifiedByTrackId = lastModifiedById
                    ).trackIdsToEvict
                } else {
                    val targetId = protectedTrackIds.firstOrNull { tid ->
                        !cachedSizes.containsKey(tid) && queueTrackIds.contains(tid)
                    } ?: protectedTrackIds.lastOrNull() ?: 0L
                    val upcomingIndex = queueTrackIds.drop(safeCurrentIdx).indexOf(targetId)
                        .let { if (it >= 0) safeCurrentIdx + it else queueTrackIds.size }
                    SequentialQueueCacheManager.planCacheEvictionForTarget(
                        queueTrackIds = queueTrackIds,
                        currentIndex = safeCurrentIdx,
                        targetQueueIndex = upcomingIndex,
                        targetTrackId = targetId,
                        requiredBytes = neededExtra,
                        cachedTrackSizes = cachedSizes,
                        cacheLimitBytes = effectiveLimitBytes,
                        usableDiskBytes = usable,
                        minFreeSpaceBytes = MIN_FREE_SPACE_BYTES,
                        playHistoryOldestFirst = playHistoryTrackIds,
                        lastModifiedByTrackId = lastModifiedById
                    ).trackIdsToEvict
                }

                val evictedCount = deleteCachedTrackFilesLocked(toEvict)
                refreshCacheMetrics(
                    cleanupNote = if (evictedCount > 0) s.lanAutoCleanupNote(evictedCount) else null
                )
                if (evictedCount > 0) {
                    onStatusNotification(
                        s.notifLanCacheClearedTitle,
                        s.lanAutoCleanupNote(evictedCount)
                    )
                }
            }
        }
    }

    fun clearCacheManually() {
        scope.launch(Dispatchers.IO) {
            synchronized(cacheLock) {
                val s = currentStrings()
                val files = cacheDir.listFiles() ?: emptyArray()
                var count = 0
                files.forEach { if (runCatching { it.delete() }.getOrDefault(false)) count++ }
                (artworkCacheDir.listFiles() ?: emptyArray()).forEach { f ->
                    runCatching { f.delete() }
                }
                cachedEntriesMap.clear()
                inFlightArtworkTrackIds.clear()
                missingArtworkCheckMs.clear()
                refreshCacheMetrics(s.lanFilesDeletedNote(count))
                onStatusNotification(s.notifLanCacheClearedTitle, s.lanFilesDeletedNote(count))
            }
        }
    }

    fun clearAllLanCache() {
        clearCacheManually()
    }

    fun leaveSession() {
        val snapshot = _state.value
        var migrationArgs: Triple<LanPeerMember, String, List<LanPeerMember>>? = null
        var leaveTargetHostIp: String? = null

        if (snapshot.mode == LanSessionMode.HOSTING) {
            val otherPeers = snapshot.members.filter { it.ipAddress != snapshot.localIp }
            if (otherPeers.isNotEmpty()) {
                val nextHost = selectNextHostMember(
                    members = snapshot.members,
                    leavingHostIp = snapshot.localIp,
                    permissionMode = snapshot.permissionMode
                )
                if (nextHost != null) {
                    migrationArgs = Triple(nextHost, encodeRoomCode(nextHost.ipAddress), otherPeers)
                }
            }
        } else if (snapshot.mode == LanSessionMode.JOINED) {
            leaveTargetHostIp = hostIpAddress
        }

        stopSession(clearCache = true, notifyLeave = false)

        if (migrationArgs != null) {
            val (nextHost, newRoomCode, otherPeers) = migrationArgs
            val leavingHostIp = snapshot.localIp
            val permMode = snapshot.permissionMode
            scope.launch(Dispatchers.IO) {
                runCatching {
                    notifyHostMigrationToPeers(
                        newHost = nextHost,
                        newRoomCode = newRoomCode,
                        peers = otherPeers,
                        leavingHostIp = leavingHostIp,
                        permissionMode = permMode
                    )
                }
            }
        } else if (!leaveTargetHostIp.isNullOrBlank()) {
            val targetHostIp = leaveTargetHostIp
            val deviceName = snapshot.deviceName
            val localIp = snapshot.localIp
            scope.launch(Dispatchers.IO) {
                runCatching { sendLeaveToHost(targetHostIp, deviceName, localIp) }
            }
        }
    }

    fun enforceCacheQuotaAndSessionPolicy(
        playHistoryOldestFirst: List<AudioTrack>,
        isLanActive: Boolean = _state.value.isActive
    ) {
        enforceCachePolicy(
            playHistoryTrackIds = playHistoryOldestFirst.map { it.id },
            isSessionActive = isLanActive
        )
    }

    fun stopSession(clearCache: Boolean = true, notifyLeave: Boolean = true) {
        unregisterWifiNetworkCallback()
        syncJob?.cancel()
        syncJob = null
        preloadJob?.cancel()
        preloadJob = null
        hostIpAddress = null
        resetClockSyncState()

        if (!isDiscoveryRequested) {
            serverJob?.cancel()
            serverJob = null
            val oldServer = serverSocket
            serverSocket = null
            if (oldServer != null) {
                scope.launch(Dispatchers.IO) {
                    runCatching { oldServer.close() }
                }
            }
            val clientsToClose = activeSocketClients.toList()
            activeSocketClients.clear()
            if (clientsToClose.isNotEmpty()) {
                scope.launch(Dispatchers.IO) {
                    clientsToClose.forEach { s -> runCatching { s.close() } }
                }
            }
        }
        pendingDownloadDecisions.values.forEach { deferred ->
            runCatching { deferred.complete(false) }
        }
        pendingDownloadDecisions.clear()
        _incomingDownloadRequests.value = emptyList()

        val wasActive = _state.value.isActive
        trackReadyByTrackId.clear()
        pushedPeerTracks.clear()
        lateJoiningCatchUpTrackByPeer.clear()
        currentPreloadingTrackId = 0L
        preloadExhaustedAtVersionAndIndex = null
        latestGuestHostSnapshot = null
        hostDesiredIsPlaying = false
        _state.update {
            it.copy(
                mode = LanSessionMode.INACTIVE,
                roomVisibility = LanRoomVisibility.OPEN,
                roomCode = "",
                members = emptyList(),
                sharedQueueEntries = emptyList(),
                sharedQueueTrackIds = emptyList(),
                queueVersion = 0L,
                queueChecksum = 0L,
                isTransferringTrack = false,
                estimatedRttMs = 0L,
                isWaitingForPeersToLoad = false,
                trackReadyStates = emptyMap()
            )
        }

        if (clearCache) {
            enforceCachePolicy(playHistoryTrackIds = emptyList(), isSessionActive = false)
        }
        if (wasActive && notifyLeave) {
            val s = currentStrings()
            onStatusNotification(s.notifLanLeftTitle(), s.notifLanLeftSubtitle())
        }
    }

    private fun refreshCacheMetrics(cleanupNote: String? = null) {
        runCatching {
            val files = cacheDir.listFiles() ?: emptyArray()
            val totalBytes = files.filter { !it.name.endsWith(".tmp") }.sumOf { it.length() }
            val usableBytes = runCatching { cacheDir.usableSpace }.getOrDefault(0L)
            val availMax = computeAvailableMaxCacheBytes()
            val savedLimit = getSavedMaxCacheLimitBytes()
            _state.update {
                it.copy(
                    cachedTracks = cachedEntriesMap.values.sortedByDescending { e -> e.cachedAtMs },
                    cacheSizeBytes = totalBytes,
                    freeDiskSpaceBytes = usableBytes,
                    maxCacheLimitBytes = savedLimit,
                    availableMaxCacheBytes = availMax,
                    lastCacheCleanupMessage = cleanupNote ?: it.lastCacheCleanupMessage
                )
            }
        }
    }

    private fun ensureLanSocketServerRunning() {
        val currentSocket = serverSocket
        if (serverJob?.isActive == true && currentSocket != null && !currentSocket.isClosed) {
            return
        }
        startLanSocketServer()
    }

    private fun startLanSocketServer() {
        serverJob?.cancel()
        serverJob = scope.launch(Dispatchers.IO) {
            withContext(Dispatchers.IO) {
                runCatching {
                    serverSocket?.let { prev ->
                        runCatching { prev.close() }
                    }
                    serverSocket = null

                    val socket = ServerSocket()
                    socket.reuseAddress = true
                    socket.bind(InetSocketAddress(DEFAULT_PORT))
                    serverSocket = socket

                    while (isActive && !socket.isClosed) {
                        val client = runCatching { socket.accept() }.getOrElse { err ->
                            if (err is CancellationException) throw err
                            null
                        } ?: if (socket.isClosed || !isActive) {
                            break
                        } else {
                            delay(100L)
                            continue
                        }
                        activeSocketClients.add(client)
                        launch(Dispatchers.IO) {
                            try {
                                handleClientSocket(client)
                            } finally {
                                activeSocketClients.remove(client)
                            }
                        }
                    }
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                }
            }
        }
    }

    private fun startHostHeartbeatLoop() {
        syncJob?.cancel()
        syncJob = scope.launch(Dispatchers.IO) {
            withContext(Dispatchers.IO) {
                while (isActive && _state.value.mode == LanSessionMode.HOSTING) {
                    delay(SYNC_INTERVAL_MS)
                    if (!isActive || _state.value.mode != LanSessionMode.HOSTING) break
                    runCatching {
                        val posPair = onProvideHostPlaybackPosition?.invoke()
                        if (posPair != null) {
                            _state.update { st ->
                                val activeTrackId = st.sharedQueueEntries.getOrNull(st.currentIndex)?.track?.id ?: 0L
                                val canPlay = !st.isWaitingForPeersToLoad &&
                                    (activeTrackId == 0L || isEveryRoomMemberReadyForTrack(activeTrackId))
                                st.copy(
                                    isPlaying = if (canPlay) posPair.first else false,
                                    positionMs = posPair.second.coerceAtLeast(0L)
                                )
                            }
                        }
                        broadcastStateSnapshotToAllPeers()
                    }.onFailure { err ->
                        if (err is CancellationException) throw err
                    }
                }
            }
        }
    }

    private suspend fun handleClientSocket(client: Socket) = withContext(Dispatchers.IO) {
        try {
            runCatching {
                client.reuseAddress = true
                client.soTimeout = 7000
            }
            val rawInput = client.getInputStream()
            val requestLine = readAsciiLineFromStream(rawInput) ?: return@withContext
            val remoteIp = client.inetAddress?.hostAddress ?: "peer"
            peerLastSeenMs[remoteIp] = SystemClock.elapsedRealtime()

            when {

                requestLine.startsWith("GET /peer-avatar/") ||
                    requestLine.startsWith("HEAD /peer-avatar/") -> {
                    client.soTimeout = 10_000
                    val isHeadRequest = requestLine.startsWith("HEAD ")
                    val pathPart = requestLine
                        .substringAfter(" ")
                        .substringBefore(" ")
                        .trim()
                    val requestedDeviceId = pathPart
                        .removePrefix("/peer-avatar/")
                        .substringBefore("?")
                        .trim()
                    drainHttpHeaders(rawInput)
                    val out = client.getOutputStream()
                    val myDeviceId = localUserProfile.deviceId
                    val matchesDevice = requestedDeviceId.isBlank() ||
                        requestedDeviceId == "self" ||
                        myDeviceId.isBlank() ||
                        requestedDeviceId.equals(myDeviceId, ignoreCase = true)
                    val avatarFile = if (matchesDevice) resolveLocalAvatarFile() else null
                    val avatarBytes = avatarFile?.let { runCatching { it.readBytes() }.getOrNull() }
                    if (avatarBytes == null || avatarBytes.isEmpty()) {
                        out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
                        out.flush()
                        return@withContext
                    }
                    val headers = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("Content-Type: image/jpeg\r\n")
                        append("Content-Length: ${avatarBytes.size}\r\n")
                        append("Cache-Control: no-cache\r\n")
                        append("Connection: close\r\n\r\n")
                    }
                    out.write(headers.toByteArray(Charsets.UTF_8))
                    if (!isHeadRequest) {
                        out.write(avatarBytes)
                    }
                    out.flush()
                }

                requestLine.startsWith("GET /qr-connect") ||
                    requestLine.startsWith("HEAD /qr-connect") ||
                    requestLine.startsWith("GET /connect") ||
                    requestLine.startsWith("HEAD /connect") -> {
                    client.soTimeout = 5_000
                    val isHeadRequest = requestLine.startsWith("HEAD ")
                    val rawTarget = requestLine
                        .substringAfter(" ")
                        .substringBefore(" ")
                        .trim()
                    drainHttpHeaders(rawInput)
                    val out = client.getOutputStream()
                    val htmlBytes = buildQrConnectRedirectHtml(rawTarget).toByteArray(Charsets.UTF_8)
                    val headers = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("Content-Type: text/html; charset=utf-8\r\n")
                        append("Content-Length: ${htmlBytes.size}\r\n")
                        append("Cache-Control: no-store\r\n")
                        append("Connection: close\r\n\r\n")
                    }
                    out.write(headers.toByteArray(Charsets.UTF_8))
                    if (!isHeadRequest) {
                        out.write(htmlBytes)
                    }
                    out.flush()
                }

                requestLine.startsWith("GET /lan-beacon") ||
                    requestLine.startsWith("HEAD /lan-beacon") -> {
                    client.soTimeout = 5_000
                    val isHeadRequest = requestLine.startsWith("HEAD ")
                    drainHttpHeaders(rawInput)
                    val out = client.getOutputStream()
                    val payloadBytes = buildBeaconPayloadJson().toString().toByteArray(Charsets.UTF_8)
                    val headers = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("Content-Type: application/json; charset=utf-8\r\n")
                        append("Content-Length: ${payloadBytes.size}\r\n")
                        append("Cache-Control: no-store\r\n")
                        append("Connection: close\r\n\r\n")
                    }
                    out.write(headers.toByteArray(Charsets.UTF_8))
                    if (!isHeadRequest) {
                        out.write(payloadBytes)
                    }
                    out.flush()
                }

                requestLine.startsWith("POST /lan-friend-join") -> {
                    client.soTimeout = 5_000
                    val body = readHttpRequestBody(rawInput)
                    val reqJson = runCatching { JSONObject(body) }.getOrNull() ?: JSONObject()
                    val reqDeviceId = reqJson.optString("deviceId", "").trim()
                    val st = _state.value
                    val out = client.getOutputStream()
                    if (st.mode != LanSessionMode.HOSTING) {
                        val errBytes = JSONObject().put("status", "not_hosting").toString().toByteArray(Charsets.UTF_8)
                        writeJsonHttpResponse(out, 404, "Not Found", errBytes)
                        return@withContext
                    }
                    val allowed = st.roomVisibility == LanRoomVisibility.OPEN ||
                        isFriendOrSameAccountPredicate(reqDeviceId)
                    if (allowed) {
                        val okBytes = JSONObject().apply {
                            put("status", "ok")
                            put("roomCode", st.roomCode)
                            put("hostIp", st.localIp)
                            put("roomVisibility", st.roomVisibility.name)
                        }.toString().toByteArray(Charsets.UTF_8)
                        writeJsonHttpResponse(out, 200, "OK", okBytes)
                    } else {
                        val deniedBytes = JSONObject().put("status", "denied").toString().toByteArray(Charsets.UTF_8)
                        writeJsonHttpResponse(out, 403, "Forbidden", deniedBytes)
                    }
                }

                requestLine.startsWith("POST /lan-invite") -> {
                    client.soTimeout = 5_000
                    val body = readHttpRequestBody(rawInput)
                    val reqJson = runCatching { JSONObject(body) }.getOrNull() ?: JSONObject()
                    val out = client.getOutputStream()
                    val senderName = reqJson.optString("senderName", "").ifBlank { remoteIp }
                    val senderDeviceId = reqJson.optString("senderDeviceId", "").trim()
                    val senderIp = reqJson.optString("senderIp", "").ifBlank { remoteIp }
                    val roomCode = reqJson.optString("roomCode", "").trim()
                    val hostIp = reqJson.optString("hostIp", "").ifBlank { senderIp }
                    val visibility = runCatching {
                        LanRoomVisibility.valueOf(reqJson.optString("roomVisibility", LanRoomVisibility.OPEN.name))
                    }.getOrDefault(LanRoomVisibility.OPEN)
                    val senderHasAvatar = reqJson.optBoolean("senderHasAvatar", false)
                    val senderAvatarUrl = if (senderHasAvatar && senderIp.isNotBlank()) {
                        "http://$senderIp:$DEFAULT_PORT/peer-avatar/${senderDeviceId.ifBlank { "self" }}"
                    } else {
                        null
                    }
                    if (roomCode.isNotBlank()) {
                        val invite = LanIncomingInvite(
                            senderName = senderName,
                            senderDeviceId = senderDeviceId,
                            senderIp = senderIp,
                            roomCode = roomCode,
                            hostIp = hostIp,
                            roomVisibility = visibility,
                            senderAvatarUrl = senderAvatarUrl
                        )
                        scope.launch(Dispatchers.Main) {
                            onIncomingInviteReceived?.invoke(invite)
                        }
                    }
                    val okBytes = JSONObject().put("status", "ok").toString().toByteArray(Charsets.UTF_8)
                    writeJsonHttpResponse(out, 200, "OK", okBytes)
                }

                requestLine.startsWith("GET /artwork/") ||
                    requestLine.startsWith("HEAD /artwork/") -> {
                    client.soTimeout = 10_000
                    val isHeadRequest = requestLine.startsWith("HEAD ")
                    val pathPart = requestLine
                        .substringAfter(" ")
                        .substringBefore(" ")
                        .trim()
                    val trackId = pathPart
                        .removePrefix("/artwork/")
                        .substringBefore("?")
                        .substringBefore(".")
                        .trim()
                        .toLongOrNull()
                    while (true) {
                        val headerLine = readAsciiLineFromStream(rawInput) ?: break
                        if (headerLine.isEmpty()) break
                    }
                    val out = client.getOutputStream()
                    if (trackId == null) {
                        out.write("HTTP/1.1 400 Bad Request\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
                        out.flush()
                        return@withContext
                    }
                    val artBytes = resolveArtworkJpegBytesForTrack(trackId)
                    if (artBytes == null || artBytes.isEmpty()) {
                        out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
                        out.flush()
                        return@withContext
                    }
                    val headers = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("Content-Type: image/jpeg\r\n")
                        append("Content-Length: ${artBytes.size}\r\n")
                        append("Cache-Control: max-age=3600\r\n")
                        append("Connection: close\r\n\r\n")
                    }
                    out.write(headers.toByteArray(Charsets.UTF_8))
                    if (!isHeadRequest) {
                        out.write(artBytes)
                    }
                    out.flush()
                }

                requestLine.startsWith("GET /stream/") ||
                    requestLine.startsWith("GET /audio/") ||
                    requestLine.startsWith("GET /download/") ||
                    requestLine.startsWith("HEAD /stream/") ||
                    requestLine.startsWith("HEAD /audio/") ||
                    requestLine.startsWith("HEAD /download/") -> {
                    client.soTimeout = 30_000
                    val isHeadRequest = requestLine.startsWith("HEAD ")
                    val pathPart = requestLine
                        .substringAfter(" ")
                        .substringBefore(" ")
                        .trim()
                    val trackIdStr = pathPart
                        .removePrefix("/stream/")
                        .removePrefix("/audio/")
                        .removePrefix("/download/")
                        .substringBefore("?")
                        .substringBefore(".")
                        .trim()
                    val trackId = trackIdStr.toLongOrNull()

                    var rangeStart = 0L
                    var rangeEnd = -1L
                    var suffixBytes = -1L
                    var hasRange = false
                    while (true) {
                        val headerLine = readAsciiLineFromStream(rawInput) ?: break
                        if (headerLine.isEmpty()) break
                        if (headerLine.startsWith("Range:", ignoreCase = true)) {
                            val spec = headerLine.substringAfter(":").trim()
                            if (spec.startsWith("bytes=", ignoreCase = true)) {
                                val rangeSpec = spec.substringAfter("=").substringBefore(",").trim()
                                val startStr = rangeSpec.substringBefore("-").trim()
                                val endStr = rangeSpec.substringAfter("-", "").trim()
                                if (startStr.isEmpty() && endStr.isNotEmpty()) {
                                    val parsedSuffix = endStr.toLongOrNull()
                                    if (parsedSuffix != null && parsedSuffix > 0L) {
                                        suffixBytes = parsedSuffix
                                        hasRange = true
                                    }
                                } else {
                                    val parsedStart = startStr.toLongOrNull()
                                    if (parsedStart != null && parsedStart >= 0L) {
                                        rangeStart = parsedStart
                                        hasRange = true
                                    }
                                    val parsedEnd = endStr.toLongOrNull()
                                    if (parsedEnd != null && parsedEnd >= rangeStart) {
                                        rangeEnd = parsedEnd
                                    }
                                }
                            }
                        }
                    }

                    val out = client.getOutputStream()
                    if (trackId == null) {
                        out.write("HTTP/1.1 400 Bad Request\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
                        out.flush()
                        return@withContext
                    }

                    val cachedFile = getCachedAudioFileForTrack(trackId)
                    val trackMeta = hostedTrackFiles[trackId]
                        ?: _state.value.sharedQueueEntries.find { it.track.id == trackId }?.track
                    val directLocalFile = when {
                        cachedFile != null && cachedFile.exists() && cachedFile.length() > 0L -> cachedFile
                        trackMeta != null && trackMeta.filePath.isNotBlank() -> {
                            File(trackMeta.filePath).takeIf { it.exists() && it.length() > 0L }
                        }
                        else -> null
                    }
                    val totalBytes = directLocalFile?.length() ?: resolveTrackByteLength(trackMeta, cachedFile)

                    if (totalBytes <= 0L) {
                        out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
                        out.flush()
                        return@withContext
                    }

                    if (suffixBytes > 0L) {
                        rangeStart = (totalBytes - suffixBytes).coerceAtLeast(0L)
                        rangeEnd = totalBytes - 1L
                    }

                    if (hasRange && rangeStart >= totalBytes) {
                        val header416 = buildString {
                            append("HTTP/1.1 416 Range Not Satisfiable\r\n")
                            append("Content-Range: bytes */$totalBytes\r\n")
                            append("Accept-Ranges: bytes\r\n")
                            append("Content-Length: 0\r\n")
                            append("Connection: close\r\n\r\n")
                        }
                        out.write(header416.toByteArray(Charsets.UTF_8))
                        out.flush()
                        return@withContext
                    }

                    val ext = directLocalFile?.extension?.ifBlank { null }
                        ?: trackMeta?.let { resolveTrackExtension(it) }
                        ?: "mp3"
                    val mimeType = resolveMimeType(ext)
                    val safeStart = if (hasRange) rangeStart.coerceIn(0L, totalBytes - 1L) else 0L
                    val safeEnd = if (hasRange && rangeEnd in safeStart until totalBytes) rangeEnd else (totalBytes - 1L)
                    val contentLength = (safeEnd - safeStart + 1L).coerceAtLeast(0L)

                    val responseHeaders = if (hasRange) {
                        buildString {
                            append("HTTP/1.1 206 Partial Content\r\n")
                            append("Content-Type: $mimeType\r\n")
                            append("X-Audio-Ext: $ext\r\n")
                            append("Accept-Ranges: bytes\r\n")
                            append("Content-Range: bytes $safeStart-$safeEnd/$totalBytes\r\n")
                            append("Content-Length: $contentLength\r\n")
                            append("Connection: close\r\n\r\n")
                        }
                    } else {
                        buildString {
                            append("HTTP/1.1 200 OK\r\n")
                            append("Content-Type: $mimeType\r\n")
                            append("X-Audio-Ext: $ext\r\n")
                            append("Accept-Ranges: bytes\r\n")
                            append("Content-Length: $totalBytes\r\n")
                            append("Connection: close\r\n\r\n")
                        }
                    }

                    if (isHeadRequest) {
                        out.write(responseHeaders.toByteArray(Charsets.UTF_8))
                        out.flush()
                        return@withContext
                    }

                    if (directLocalFile != null) {
                        java.io.RandomAccessFile(directLocalFile, "r").use { raf ->
                            if (safeStart > 0L) {
                                raf.seek(safeStart)
                            }
                            out.write(responseHeaders.toByteArray(Charsets.UTF_8))
                            out.flush()
                            val buf = ByteArray(STREAM_BUFFER_SIZE)
                            var remaining = contentLength
                            while (remaining > 0L) {
                                val toRead = minOf(buf.size.toLong(), remaining).toInt()
                                val read = raf.read(buf, 0, toRead)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                                remaining -= read
                            }
                            out.flush()
                        }
                    } else {
                        val inputStream = openTrackInputStream(trackMeta, cachedFile)
                        if (inputStream == null) {
                            out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
                            out.flush()
                            return@withContext
                        }
                        inputStream.use { input ->
                            if (safeStart > 0L) {
                                val soughtViaChannel = if (input is FileInputStream) {
                                    runCatching {
                                        input.channel.position(safeStart)
                                        true
                                    }.getOrDefault(false)
                                } else {
                                    false
                                }
                                if (!soughtViaChannel) {
                                    skipExactBytes(input, safeStart)
                                }
                            }
                            out.write(responseHeaders.toByteArray(Charsets.UTF_8))
                            out.flush()
                            streamExactBytes(input, out, contentLength)
                            out.flush()
                        }
                    }
                }

                requestLine.startsWith("JOIN ") -> {
                    val s = currentStrings()
                    val payloadRaw = requestLine.removePrefix("JOIN ").trim()
                    val reqObj = runCatching { JSONObject(payloadRaw) }.getOrNull()
                    val peerName = reqObj?.optString("deviceName")?.ifBlank { payloadRaw }
                        ?: payloadRaw.ifBlank { s.lanPeerDefaultName(remoteIp) }
                    val peerDeviceId = reqObj?.optString("deviceId", "")?.trim().orEmpty()
                    val peerHasAvatar = reqObj?.optBoolean("hasAvatar", false) ?: false
                    val peerAvatarUrl = if (peerHasAvatar) {
                        "http://$remoteIp:$DEFAULT_PORT/peer-avatar/${peerDeviceId.ifBlank { "self" }}"
                    } else {
                        null
                    }

                    val stBeforeJoin = _state.value
                    val isEveryoneAdmin = stBeforeJoin.permissionMode == LanPermissionMode.EVERYONE
                    val activeTrackId = stBeforeJoin.sharedQueueEntries
                        .getOrNull(stBeforeJoin.currentIndex)?.track?.id ?: 0L
                    val isLateCatchUp = shouldMarkJoinerAsLateCatchUp(
                        isRoomPlaying = stBeforeJoin.isPlaying,
                        isWaitingForPeersToLoad = stBeforeJoin.isWaitingForPeersToLoad,
                        activeTrackId = activeTrackId
                    )
                    if (isLateCatchUp) {
                        lateJoiningCatchUpTrackByPeer[remoteIp] = activeTrackId
                    } else {
                        lateJoiningCatchUpTrackByPeer.remove(remoteIp)
                    }
                    val newMember = LanPeerMember(
                        id = "peer_$remoteIp",
                        name = peerName,
                        ipAddress = remoteIp,
                        isHost = false,
                        isAdmin = isEveryoneAdmin,
                        isBufferReady = !isLateCatchUp && activeTrackId == 0L,
                        cachedTracksCount = 0,
                        deviceId = peerDeviceId,
                        avatarUrl = peerAvatarUrl
                    )
                    var wasNewPeer = false
                    _state.update { st ->
                        wasNewPeer = st.members.none { it.ipAddress == remoteIp }
                        val updatedMembers = (st.members.filter { it.ipAddress != remoteIp } + newMember)
                        st.copy(members = updatedMembers)
                    }
                    if (!isLateCatchUp) {
                        distributeUpcomingWindowToGuests()
                    }
                    val resp = buildStateSnapshotJson(
                        clientSendElapsedMs = 0L,
                        scheduledStartElapsedMs = 0L
                    )
                    client.getOutputStream().write((resp.toString() + "\n").toByteArray(Charsets.UTF_8))
                    client.getOutputStream().flush()

                    if (wasNewPeer) {
                        val count = _state.value.members.size
                        onStatusNotification(
                            s.notifLanPeerJoined(peerName, count),
                            s.lanRoomCodeLabel(_state.value.roomCode)
                        )
                        broadcastEventToPeers(
                            eventType = "PEER_JOINED",
                            eventJson = JSONObject().apply {
                                put("peerName", peerName)
                                put("membersCount", count)
                            },
                            excludeIp = remoteIp
                        )
                    }
                }

                requestLine.startsWith("SYNC_PING ") -> {
                    val hostReceiveElapsed = SystemClock.elapsedRealtime()
                    val jsonPart = requestLine.removePrefix("SYNC_PING ").trim()
                    val reqObj = runCatching { JSONObject(jsonPart) }.getOrNull() ?: JSONObject()
                    val clientSendElapsed = reqObj.optLong("clientSendElapsedMs", 0L)
                    val pingType = reqObj.optString("type", "")
                    if (pingType == "CLOCK_PING") {
                        val pong = JSONObject().apply {
                            put("status", "ok")
                            put("type", "SYNC_PONG")
                            put("clientSendElapsedMs", clientSendElapsed)
                            put("hostReceiveElapsedMs", hostReceiveElapsed)
                            put("sentAtHostTimeMs", SystemClock.elapsedRealtime())
                        }
                        client.getOutputStream().write((pong.toString() + "\n").toByteArray(Charsets.UTF_8))
                        client.getOutputStream().flush()
                        return@withContext
                    }
                    val peerName = reqObj.optString("deviceName", "")
                    val peerDeviceId = reqObj.optString("deviceId", "").trim()
                    val peerHasAvatar = reqObj.optBoolean("hasAvatar", false)
                    val peerAvatarUrl = if (peerHasAvatar) {
                        "http://$remoteIp:$DEFAULT_PORT/peer-avatar/${peerDeviceId.ifBlank { "self" }}"
                    } else {
                        null
                    }
                    if (peerName.isNotBlank()) {
                        val isEveryoneAdmin = _state.value.permissionMode == LanPermissionMode.EVERYONE
                        _state.update { st ->
                            val existing = st.members.firstOrNull { it.ipAddress == remoteIp }
                            if (existing != null) {
                                val updated = st.members.map { m ->
                                    if (m.ipAddress == remoteIp && !m.isHost) {
                                        m.copy(
                                            name = peerName,
                                            deviceId = peerDeviceId.ifBlank { m.deviceId },
                                            avatarUrl = peerAvatarUrl ?: m.avatarUrl
                                        )
                                    } else {
                                        m
                                    }
                                }
                                st.copy(members = updated)
                            } else {
                                st.copy(
                                    members = st.members + LanPeerMember(
                                        id = "peer_$remoteIp",
                                        name = peerName,
                                        ipAddress = remoteIp,
                                        isHost = false,
                                        isAdmin = isEveryoneAdmin,
                                        deviceId = peerDeviceId,
                                        avatarUrl = peerAvatarUrl
                                    )
                                )
                            }
                        }
                    }
                    val resp = buildStateSnapshotJson(
                        clientSendElapsedMs = clientSendElapsed,
                        scheduledStartElapsedMs = 0L,
                        hostReceiveElapsedMs = hostReceiveElapsed
                    )
                    client.getOutputStream().write((resp.toString() + "\n").toByteArray(Charsets.UTF_8))
                    client.getOutputStream().flush()
                }

                requestLine.startsWith("LEAVE ") -> {
                    val jsonPart = requestLine.removePrefix("LEAVE ").trim()
                    val obj = runCatching { JSONObject(jsonPart) }.getOrNull()
                    val peerName = obj?.optString("deviceName")?.ifBlank { remoteIp } ?: remoteIp
                    lateJoiningCatchUpTrackByPeer.remove(remoteIp)
                    peerBufferReadyMap.remove(remoteIp)
                    peerLastSeenMs.remove(remoteIp)
                    trackReadyByTrackId.values.forEach { it.remove(remoteIp) }
                    pushedPeerTracks.removeIf { it.startsWith("${remoteIp}_") }
                    _state.update { st ->
                        st.copy(
                            members = st.members.filterNot { it.ipAddress == remoteIp },
                            trackReadyStates = snapshotTrackReadyStates()
                        )
                    }
                    if (_state.value.mode == LanSessionMode.HOSTING) {
                        evaluateHostTrackReadinessBarrier()
                    }
                    val s = currentStrings()
                    val count = _state.value.members.size
                    onStatusNotification(
                        s.notifLanPeerLeft(peerName, count),
                        null
                    )
                    broadcastStateSnapshotToAllPeers()
                    broadcastEventToPeers(
                        eventType = "PEER_LEFT",
                        eventJson = JSONObject().apply {
                            put("peerName", peerName)
                            put("membersCount", count)
                        }
                    )
                }

                requestLine.startsWith("COMMAND ") -> {
                    if (_state.value.mode != LanSessionMode.HOSTING) return@withContext
                    val jsonPart = requestLine.removePrefix("COMMAND ").trim()
                    val cmdObj = JSONObject(jsonPart)
                    val command = cmdObj.optString("command")
                    val payload = cmdObj.optJSONObject("payload") ?: JSONObject()
                    val senderName = payload.optString("senderName", remoteIp)

                    val isSenderAllowed = command == "ADD_END" ||
                        _state.value.permissionMode == LanPermissionMode.EVERYONE ||
                        remoteIp == _state.value.localIp

                    if (!isSenderAllowed) {
                        val denied = JSONObject().apply {
                            put("status", "denied")
                        }
                        client.getOutputStream().write((denied.toString() + "\n").toByteArray(Charsets.UTF_8))
                        client.getOutputStream().flush()
                        return@withContext
                    }

                    withContext(Dispatchers.Main) {
                        onHostExecuteCommand?.invoke(command, payload)
                    }

                    val ack = buildStateSnapshotJson(clientSendElapsedMs = 0L, scheduledStartElapsedMs = 0L)
                    client.getOutputStream().write((ack.toString() + "\n").toByteArray(Charsets.UTF_8))
                    client.getOutputStream().flush()

                    if (command == "ADD_END" || command == "ADD_NEXT" || command == "PLAY_NOW") {
                        val entriesArr = payload.optJSONArray("entries")
                        val addedCount = entriesArr?.length() ?: 1
                        val s = currentStrings()
                        onStatusNotification(
                            s.notifLanPeerAddedTrack(senderName, addedCount),
                            null
                        )
                        broadcastEventToPeers(
                            eventType = "PEER_ADDED_TRACK",
                            eventJson = JSONObject().apply {
                                put("peerName", senderName)
                                put("count", addedCount)
                            }
                        )
                    }
                }

                requestLine.startsWith("STATE_SNAPSHOT ") -> {
                    if (_state.value.mode == LanSessionMode.JOINED) {
                        val jsonPart = requestLine.removePrefix("STATE_SNAPSHOT ").trim()
                        val obj = JSONObject(jsonPart)
                        handleIncomingHostSnapshot(obj)
                    }
                }

                requestLine.startsWith("EVENT ") -> {
                    val jsonPart = requestLine.removePrefix("EVENT ").trim()
                    val obj = JSONObject(jsonPart)
                    handleIncomingEvent(obj)
                }

                requestLine.startsWith("BUFFER_READY ") -> {
                    val jsonPart = requestLine.removePrefix("BUFFER_READY ").trim()
                    val obj = runCatching { JSONObject(jsonPart) }.getOrNull()
                    val readyIp = obj?.optString("ip", remoteIp) ?: remoteIp
                    peerBufferReadyMap[readyIp] = true
                    lateJoiningCatchUpTrackByPeer.remove(readyIp)
                    val activeTrackId = _state.value.sharedQueueEntries
                        .getOrNull(_state.value.currentIndex)?.track?.id ?: 0L
                    if (activeTrackId != 0L) {
                        recordPeerTrackReadyState(
                            trackId = activeTrackId,
                            peerIp = readyIp,
                            fileSizeBytes = obj?.optLong("fileSize", 1L)?.coerceAtLeast(1L) ?: 1L,
                            isValid = true,
                            isReady = true
                        )
                        if (_state.value.mode == LanSessionMode.HOSTING) {
                            evaluateHostTrackReadinessBarrier()
                        }
                    }
                }

                requestLine.startsWith("TRACK_CACHED_AND_READY ") -> {
                    val jsonPart = requestLine.removePrefix("TRACK_CACHED_AND_READY ").trim()
                    val obj = runCatching { JSONObject(jsonPart) }.getOrNull()
                    if (obj != null) {
                        val readyTrackId = obj.optLong("trackId", 0L)
                        val peerId = obj.optString("peerId", remoteIp).ifBlank { remoteIp }
                        val fileSize = obj.optLong("fileSize", 0L)
                        val isValid = obj.optBoolean("isValid", fileSize > 0L)
                        if (readyTrackId != 0L) {
                            recordPeerTrackReadyState(
                                trackId = readyTrackId,
                                peerIp = peerId,
                                fileSizeBytes = fileSize,
                                isValid = isValid,
                                isReady = isValid
                            )
                            if (_state.value.mode == LanSessionMode.HOSTING) {
                                evaluateHostTrackReadinessBarrier()
                            }
                        }
                    }
                    runCatching {
                        val out = client.getOutputStream()
                        out.write("OK\n".toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }

                requestLine.startsWith("QUERY_ALBUM_TRACKS ") -> {
                    client.soTimeout = 12_000
                    val jsonPart = requestLine.removePrefix("QUERY_ALBUM_TRACKS ").trim()
                    val reqObj = runCatching { JSONObject(jsonPart) }.getOrNull()
                    val out = client.getOutputStream()
                    if (reqObj == null) {
                        val fail = JSONObject().apply { put("status", "failed") }
                        out.write((fail.toString() + "\n").toByteArray(Charsets.UTF_8))
                        out.flush()
                        return@withContext
                    }
                    val targetOwnerIp = reqObj.optString("ownerIp", "").trim()
                    val localIpNow = _state.value.localIp
                    val isAlreadyRelayed = reqObj.optBoolean("relayed", false)
                    val isTargetAnotherPeer = targetOwnerIp.isNotBlank() &&
                        targetOwnerIp != localIpNow &&
                        targetOwnerIp != "127.0.0.1" &&
                        _state.value.members.any { it.ipAddress == targetOwnerIp && !it.isHost }
                    if (_state.value.mode == LanSessionMode.HOSTING &&
                        !isAlreadyRelayed &&
                        isTargetAnotherPeer
                    ) {
                        val relayedJson = forwardAlbumQueryToOwner(
                            ownerIp = targetOwnerIp,
                            rawReq = JSONObject(reqObj.toString()).apply {
                                put("relayed", true)
                            }
                        )
                        out.write((relayedJson.toString() + "\n").toByteArray(Charsets.UTF_8))
                        out.flush()
                        return@withContext
                    }

                    val trackId = reqObj.optLong("trackId", 0L)
                    val albumId = reqObj.optLong("albumId", 0L)
                    val albumTitle = reqObj.optString("album", "").trim()
                    val artistName = reqObj.optString("artist", "").trim()

                    val providerTracks = runCatching {
                        onProvideLocalAlbumTracks?.invoke(albumId, albumTitle, artistName, trackId)
                    }.getOrNull().orEmpty()

                    val targetCanonicalAlbumId = if (albumTitle.isNotBlank()) {
                        computeCanonicalAlbumId(albumTitle)
                    } else {
                        albumId
                    }
                    val resolvedTracks = if (providerTracks.isNotEmpty()) {
                        providerTracks
                    } else {
                        hostedTrackFiles.values.filter { candidate ->
                            (targetCanonicalAlbumId > 0L && computeCanonicalAlbumId(candidate.album) == targetCanonicalAlbumId) ||
                                (albumId > 0L && candidate.albumId == albumId) ||
                                (albumTitle.isNotBlank() &&
                                    !albumTitle.equals("LAN Jam", ignoreCase = true) &&
                                    candidate.album.trim().equals(albumTitle, ignoreCase = true))
                        }.distinctBy { it.id }
                            .sortedWith(compareBy<AudioTrack>({ it.discNumber }, { it.trackNumber }, { it.displayTitle }))
                    }

                    val tracksArr = JSONArray()
                    resolvedTracks.forEach { t ->
                        hostedTrackFiles[t.id] = t
                        tracksArr.put(
                            serializeQueueEntryJson(
                                LanQueueEntry(
                                    entryId = "album_${t.id}",
                                    track = t,
                                    addedByPeerName = _state.value.deviceName,
                                    addedByPeerIp = localIpNow
                                )
                            )
                        )
                    }
                    val resp = JSONObject().apply {
                        put("status", "ok")
                        put("ownerIp", localIpNow)
                        put("tracks", tracksArr)
                    }
                    out.write((resp.toString() + "\n").toByteArray(Charsets.UTF_8))
                    out.flush()
                }

                requestLine.startsWith("DOWNLOAD_REQUEST ") -> {
                    client.soTimeout = 50_000
                    val jsonPart = requestLine.removePrefix("DOWNLOAD_REQUEST ").trim()
                    val reqObj = runCatching { JSONObject(jsonPart) }.getOrNull()
                    val out = client.getOutputStream()
                    if (reqObj == null) {
                        val fail = JSONObject().apply { put("status", "failed") }
                        out.write((fail.toString() + "\n").toByteArray(Charsets.UTF_8))
                        out.flush()
                        return@withContext
                    }
                    val targetOwnerIp = reqObj.optString("ownerIp", "").trim()
                    val localIpNow = _state.value.localIp
                    val isAlreadyRelayed = reqObj.optBoolean("relayed", false)
                    val isTargetAnotherPeer = targetOwnerIp.isNotBlank() &&
                        targetOwnerIp != localIpNow &&
                        targetOwnerIp != "127.0.0.1" &&
                        _state.value.members.any { it.ipAddress == targetOwnerIp && !it.isHost }
                    if (_state.value.mode == LanSessionMode.HOSTING &&
                        !isAlreadyRelayed &&
                        isTargetAnotherPeer
                    ) {
                        val relayedJson = forwardDownloadRequestToOwner(
                            ownerIp = targetOwnerIp,
                            rawReq = JSONObject(reqObj.toString()).apply {
                                put("relayed", true)
                                if (optString("requesterIp", "").isBlank()) {
                                    put("requesterIp", remoteIp)
                                }
                            }
                        )
                        out.write((relayedJson.toString() + "\n").toByteArray(Charsets.UTF_8))
                        out.flush()
                        return@withContext
                    }

                    val requestId = reqObj.optString("requestId", UUID.randomUUID().toString())
                        .ifBlank { UUID.randomUUID().toString() }
                    val trackId = reqObj.optLong("trackId", 0L)
                    val trackTitle = reqObj.optString("trackTitle", "LAN Track").ifBlank { "LAN Track" }
                    val trackArtist = reqObj.optString("trackArtist", "").ifBlank { "LAN Peer" }
                    val isAlbumRequest = reqObj.optBoolean("isAlbum", false)
                    val albumTitle = reqObj.optString("albumTitle", "").ifBlank { trackTitle }
                    val albumId = reqObj.optLong("albumId", 0L)
                    val trackIdsArr = reqObj.optJSONArray("trackIds")
                    val requestedTrackIds = buildList {
                        if (trackIdsArr != null) {
                            for (i in 0 until trackIdsArr.length()) {
                                val id = trackIdsArr.optLong(i, 0L)
                                if (id != 0L) add(id)
                            }
                        }
                        if (isEmpty() && trackId != 0L) add(trackId)
                    }
                    val requesterName = reqObj.optString("requesterName", remoteIp).ifBlank { remoteIp }
                    val requesterIp = reqObj.optString("requesterIp", remoteIp).ifBlank { remoteIp }

                    if (isAlbumRequest || requestedTrackIds.size > 1) {
                        runCatching {
                            onProvideLocalAlbumTracks?.invoke(albumId, albumTitle, trackArtist, trackId)
                                ?.forEach { t -> hostedTrackFiles[t.id] = t }
                        }
                    }

                    val cachedFile = getCachedAudioFileForTrack(trackId)
                    val trackMeta = hostedTrackFiles[trackId]
                        ?: _state.value.sharedQueueEntries.find { it.track.id == trackId }?.track
                    val byteLen = resolveTrackByteLength(trackMeta, cachedFile)
                    if (byteLen <= 0L) {
                        val missing = JSONObject().apply { put("status", "failed") }
                        out.write((missing.toString() + "\n").toByteArray(Charsets.UTF_8))
                        out.flush()
                        return@withContext
                    }
                    val ext = cachedFile?.extension?.ifBlank { null }
                        ?: trackMeta?.let { resolveTrackExtension(it) }
                        ?: "mp3"

                    if (isAutoApproveTrackSendProvider()) {
                        onAutoApprovedTrackSend?.invoke(
                            requesterName,
                            if (isAlbumRequest && albumTitle.isNotBlank()) albumTitle else trackTitle
                        )
                        val approvedJson = JSONObject().apply {
                            put("status", "approved")
                            put("ext", ext)
                            put("ownerIp", localIpNow)
                        }
                        out.write((approvedJson.toString() + "\n").toByteArray(Charsets.UTF_8))
                        out.flush()
                        return@withContext
                    }

                    val decisionDeferred = CompletableDeferred<Boolean>()
                    pendingDownloadDecisions[requestId] = decisionDeferred
                    val incomingReq = LanIncomingDownloadRequest(
                        requestId = requestId,
                        trackId = trackId,
                        trackTitle = trackTitle,
                        trackArtist = trackArtist,
                        requesterName = requesterName,
                        requesterIp = requesterIp,
                        ownerIp = localIpNow,
                        isAlbumRequest = isAlbumRequest && requestedTrackIds.size > 1,
                        albumTitle = albumTitle,
                        trackCount = requestedTrackIds.size.coerceAtLeast(1)
                    )
                    _incomingDownloadRequests.update { list ->
                        list.filterNot { it.requestId == requestId } + incomingReq
                    }

                    val approved: Boolean? = try {
                        withTimeoutOrNull(45_000L) {
                            decisionDeferred.await()
                        }
                    } finally {
                        pendingDownloadDecisions.remove(requestId)
                        _incomingDownloadRequests.update { list ->
                            list.filterNot { it.requestId == requestId }
                        }
                    }

                    val respJson = when (approved) {
                        true -> JSONObject().apply {
                            put("status", "approved")
                            put("ext", ext)
                            put("ownerIp", localIpNow)
                        }
                        false -> JSONObject().apply { put("status", "denied") }
                        null -> JSONObject().apply { put("status", "timeout") }
                    }
                    out.write((respJson.toString() + "\n").toByteArray(Charsets.UTF_8))
                    out.flush()
                }

                requestLine.startsWith("FETCH_TRACK ") -> {

                    client.soTimeout = 30_000
                    val trackId = requestLine.removePrefix("FETCH_TRACK ").trim().toLongOrNull() ?: return@withContext
                    val cachedFile = getCachedAudioFileForTrack(trackId)
                    val trackMeta = hostedTrackFiles[trackId]
                        ?: _state.value.sharedQueueEntries.find { it.track.id == trackId }?.track
                    val byteLength = resolveTrackByteLength(trackMeta, cachedFile)
                    val out = client.getOutputStream()

                    if (byteLength > 0L) {
                        val inputStream = openTrackInputStream(trackMeta, cachedFile)
                        if (inputStream != null) {
                            val ext = cachedFile?.extension?.ifBlank { null }
                                ?: trackMeta?.let { resolveTrackExtension(it) }
                                ?: "mp3"
                            val header = JSONObject().apply {
                                put("status", "ok")
                                put("id", trackId)
                                put("title", trackMeta?.displayTitle ?: "LAN Track")
                                put("artist", trackMeta?.displayArtist ?: "LAN Peer")
                                put("album", trackMeta?.displayAlbum ?: "LAN Jam")
                                put("durationMs", trackMeta?.durationMs ?: 180_000L)
                                put("ext", ext)
                                put("byteLength", byteLength)
                            }
                            out.write((header.toString() + "\n").toByteArray(Charsets.UTF_8))
                            out.flush()
                            inputStream.use { input ->
                                streamExactBytes(input, out, byteLength)
                            }
                            out.flush()
                        } else {
                            val err = JSONObject().apply { put("status", "missing") }
                            out.write((err.toString() + "\n").toByteArray(Charsets.UTF_8))
                            out.flush()
                        }
                    } else {
                        val err = JSONObject().apply { put("status", "missing") }
                        out.write((err.toString() + "\n").toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }

                requestLine.startsWith("PUSH_TRACK ") -> {
                    client.soTimeout = 30_000
                    val jsonPart = requestLine.removePrefix("PUSH_TRACK ").trim()
                    val obj = JSONObject(jsonPart)
                    val trackId = obj.optLong("id", System.currentTimeMillis())
                    val title = obj.optString("title", "LAN Track")
                    val artist = obj.optString("artist", "LAN Peer")
                    val album = obj.optString("album", "LAN Jam")
                    val durationMs = obj.optLong("durationMs", 180000L)
                    val ext = sanitizeAudioExtension(obj.optString("ext", "mp3"))
                    val addedBy = obj.optString("addedBy", remoteIp)
                    val byteLen = obj.optLong("byteLength", 0L)

                    if (byteLen > 0L) {

                        enforceCachePolicySync(
                            requiredBytes = byteLen,
                            protectedTrackIds = getActiveAndUpcomingTrackIds() + trackId,
                            playHistoryTrackIds = emptyList(),
                            isSessionActive = true,
                            forceQuotaCheck = true
                        )

                        val cacheFile = File(cacheDir, "lan_track_$trackId.$ext")
                        val tempFile = File(cacheDir, "lan_track_${trackId}_${System.nanoTime()}.$ext.tmp")
                        var cacheUpdated = false
                        try {
                            FileOutputStream(tempFile).use { fos ->
                                streamExactBytes(rawInput, fos, byteLen)
                                runCatching { fos.fd.sync() }
                            }
                            if (tempFile.exists() && tempFile.length() == byteLen && verifyCachedAudioFileIntegrity(tempFile, byteLen)) {
                                if (!tempFile.renameTo(cacheFile)) {
                                    FileInputStream(tempFile).use { fis ->
                                        FileOutputStream(cacheFile).use { fos ->
                                            fis.copyTo(fos, bufferSize = STREAM_BUFFER_SIZE)
                                            runCatching { fos.fd.sync() }
                                        }
                                    }
                                    runCatching { tempFile.delete() }
                                }
                                cacheUpdated = cacheFile.exists() && cacheFile.length() == byteLen
                            } else {
                                runCatching { tempFile.delete() }
                            }
                        } catch (ce: CancellationException) {
                            runCatching { tempFile.delete() }
                            throw ce
                        } catch (_: Exception) {
                            runCatching { tempFile.delete() }
                        }

                        if (cacheUpdated) {
                            val existingCachedArt = getCachedArtworkFileForTrack(trackId)
                            val track = AudioTrack(
                                id = trackId,
                                title = title,
                                artist = artist,
                                album = album,
                                albumId = computeCanonicalAlbumId(album),
                                durationMs = durationMs,
                                contentUri = Uri.fromFile(cacheFile).toString(),
                                filePath = cacheFile.absolutePath,
                                folderName = currentStrings().lanCacheFolderName,
                                albumArtUri = existingCachedArt?.let { Uri.fromFile(it).toString() }
                            )
                            hostedTrackFiles[trackId] = track
                            cachedEntriesMap[trackId] = LanCachedTrackEntry(
                                trackId = trackId,
                                title = title,
                                artist = artist,
                                localFilePath = cacheFile.absolutePath,
                                sizeBytes = cacheFile.length(),
                                cachedAtMs = System.currentTimeMillis(),
                                addedByPeer = addedBy
                            )
                            val localIpNow = _state.value.localIp
                            val verifiedLen = cacheFile.length()
                            recordPeerTrackReadyState(
                                trackId = trackId,
                                peerIp = localIpNow,
                                fileSizeBytes = verifiedLen,
                                isValid = true,
                                isReady = true
                            )
                            recordPeerTrackReadyState(
                                trackId = trackId,
                                peerIp = remoteIp,
                                fileSizeBytes = verifiedLen,
                                isValid = true,
                                isReady = true
                            )
                            if (addedBy.isNotBlank() && _state.value.members.any { it.ipAddress == addedBy }) {
                                recordPeerTrackReadyState(
                                    trackId = trackId,
                                    peerIp = addedBy,
                                    fileSizeBytes = verifiedLen,
                                    isValid = true,
                                    isReady = true
                                )
                            }
                            refreshCacheMetrics()
                            fetchArtworkFromPeerIfMissing(remoteIp, trackId)

                            runCatching {
                                val out = client.getOutputStream()
                                out.write("OK\n".toByteArray(Charsets.UTF_8))
                                out.flush()
                            }
                            if (_state.value.mode == LanSessionMode.JOINED) {
                                val targetHostIp = (hostIpAddress ?: remoteIp).takeIf { it.isNotBlank() }
                                if (targetHostIp != null) {
                                    scope.launch(Dispatchers.IO) {
                                        sendTrackCachedAndReadyToHost(
                                            hostIp = targetHostIp,
                                            trackId = trackId,
                                            peerIp = localIpNow,
                                            fileSizeBytes = verifiedLen,
                                            isValid = true,
                                            positionMs = 0L
                                        )
                                    }
                                }
                            } else if (_state.value.mode == LanSessionMode.HOSTING) {
                                evaluateHostTrackReadinessBarrier()
                                distributeUpcomingWindowToGuests()
                            }
                            withContext(Dispatchers.Main) {
                                onRemoteTrackReceivedAndQueued(track, false)
                                onRemoteTrackCached?.invoke(track)
                            }
                        } else {
                            runCatching { cacheFile.delete() }
                            runCatching {
                                val out = client.getOutputStream()
                                out.write("ERR\n".toByteArray(Charsets.UTF_8))
                                out.flush()
                            }
                        }
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
        } finally {
            runCatching { client.close() }
        }
    }

    private fun readAsciiLineFromStream(input: InputStream, maxBytes: Int = 65536): String? {
        val out = java.io.ByteArrayOutputStream(256)
        var readAny = false
        while (out.size() < maxBytes) {
            val b = input.read()
            if (b == -1) {
                return if (readAny) out.toString(Charsets.UTF_8.name()).trimEnd('\r') else null
            }
            readAny = true
            if (b == '\n'.code) {
                break
            }
            out.write(b)
        }
        return out.toString(Charsets.UTF_8.name()).trimEnd('\r')
    }

    private fun skipExactBytes(input: InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        val skipBuf = ByteArray(8192)
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val read = input.read(skipBuf, 0, minOf(skipBuf.size.toLong(), remaining).toInt())
                if (read <= 0) break
                remaining -= read
            }
        }
    }

    private fun streamExactBytes(input: InputStream, output: OutputStream, totalBytes: Long) {
        val buf = ByteArray(STREAM_BUFFER_SIZE)
        var remaining = totalBytes
        while (remaining > 0L) {
            val toRead = minOf(buf.size.toLong(), remaining).toInt()
            val read = input.read(buf, 0, toRead)
            if (read <= 0) break
            output.write(buf, 0, read)
            remaining -= read
        }
    }

    private fun buildStateSnapshotJson(
        clientSendElapsedMs: Long,
        scheduledStartElapsedMs: Long,
        hostReceiveElapsedMs: Long = 0L
    ): JSONObject {
        val st = _state.value
        val membersArr = JSONArray()
        st.members.forEach { m ->
            val networkAvatarUrl = when {
                !m.avatarUrl.isNullOrBlank() && m.avatarUrl.startsWith("http") -> m.avatarUrl
                !m.avatarUrl.isNullOrBlank() && m.ipAddress.isNotBlank() ->
                    "http://${m.ipAddress}:${st.port}/peer-avatar/${m.deviceId.ifBlank { "self" }}"
                else -> ""
            }
            membersArr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("ipAddress", m.ipAddress)
                    put("isHost", m.isHost)
                    put("isAdmin", m.isHost || st.permissionMode == LanPermissionMode.EVERYONE)
                    put("cachedTracksCount", m.cachedTracksCount)
                    put("deviceId", m.deviceId)
                    put("avatarUrl", networkAvatarUrl)
                }
            )
        }
        val entriesArr = JSONArray()
        st.sharedQueueEntries.forEach { entry ->
            entriesArr.put(serializeQueueEntryJson(entry))
        }

        val posPair = runCatching { onProvideHostPlaybackPosition?.invoke() }.getOrNull()
        val activeTrackId = st.sharedQueueEntries.getOrNull(st.currentIndex)?.track?.id ?: 0L
        val canPlay = !st.isWaitingForPeersToLoad &&
            (activeTrackId == 0L || isEveryRoomMemberReadyForTrack(activeTrackId))
        val liveIsPlaying = if (canPlay) (posPair?.first ?: st.isPlaying) else false
        val livePositionMs = posPair?.second?.coerceAtLeast(0L) ?: st.positionMs
        val sentAtHostTimeMs = SystemClock.elapsedRealtime()

        return JSONObject().apply {
            put("status", "ok")
            put("type", "SYNC_PONG")
            put("roomCode", st.roomCode)
            put("permissionMode", st.permissionMode.name)
            put("roomVisibility", st.roomVisibility.name)
            put("queueVersion", st.queueVersion)
            put("queueChecksum", st.queueChecksum)
            put("currentIndex", st.currentIndex)
            put("isPlaying", liveIsPlaying)
            put("positionMs", livePositionMs)
            put("hostElapsedRealtimeMs", sentAtHostTimeMs)
            put("sentAtHostTimeMs", sentAtHostTimeMs)
            put("hostReceiveElapsedMs", if (hostReceiveElapsedMs > 0L) hostReceiveElapsedMs else sentAtHostTimeMs)
            put("clientSendElapsedMs", clientSendElapsedMs)
            put("scheduledStartElapsedMs", scheduledStartElapsedMs)
            put("isWaitingForPeersToLoad", st.isWaitingForPeersToLoad)
            put("members", membersArr)
            put("entries", entriesArr)
        }
    }

    fun serializeQueueEntryJson(entry: LanQueueEntry): JSONObject {
        val t = entry.track
        return JSONObject().apply {
            put("entryId", entry.entryId)
            put("addedByPeerName", entry.addedByPeerName)
            put("addedByPeerIp", entry.addedByPeerIp)
            put("id", t.id)
            put("title", t.displayTitle)
            put("artist", t.displayArtist)
            put("album", t.displayAlbum)
            put("albumId", computeCanonicalAlbumId(t.album))
            put("trackNumber", t.trackNumber)
            put("discNumber", t.discNumber)
            put("year", t.year)
            put("durationMs", t.durationMs)
            put("hasArtwork", hasArtworkForTrack(t))
        }
    }

    fun parseQueueEntryJson(obj: JSONObject): LanQueueEntry {
        val trackId = obj.optLong("id")
        val entryId = obj.optString("entryId").ifBlank { UUID.randomUUID().toString() }
        val title = obj.optString("title", "LAN Track")
        val artist = obj.optString("artist", "LAN Peer")
        val album = obj.optString("album", "LAN Jam")
        val trackNumberFromJson = obj.optInt("trackNumber", 0)
        val discNumberFromJson = obj.optInt("discNumber", 0)
        val yearFromJson = obj.optInt("year", 0)
        val durationMs = obj.optLong("durationMs", 180_000L)
        val hasArtwork = obj.optBoolean("hasArtwork", true)
        val addedByPeerName = obj.optString("addedByPeerName", "")
        val addedByPeerIp = obj.optString("addedByPeerIp", "")
        val cachedFile = getCachedAudioFileForTrack(trackId)
        val cachedArtFile = getCachedArtworkFileForTrack(trackId)
        val localKnown = hostedTrackFiles[trackId]
        val localFileExists = localKnown != null &&
            localKnown.filePath.isNotBlank() &&
            File(localKnown.filePath).exists()

        val artSourceIp = when {
            _state.value.mode == LanSessionMode.JOINED ->
                hostIpAddress?.takeIf { it.isNotBlank() } ?: addedByPeerIp
            else -> addedByPeerIp
        }
        val resolvedArtUri = when {
            cachedArtFile != null -> Uri.fromFile(cachedArtFile).toString()
            localKnown?.albumArtUri?.let { it.isNotBlank() && !it.startsWith("http") } == true ->
                localKnown.albumArtUri
            hasArtwork && artSourceIp.isNotBlank() && artSourceIp != _state.value.localIp -> {
                fetchArtworkFromPeerIfMissing(artSourceIp, trackId)
                "http://$artSourceIp:$DEFAULT_PORT/artwork/$trackId"
            }
            else -> localKnown?.albumArtUri
        }

        val canonicalAlbumId = computeCanonicalAlbumId(album)
        val baseTrack = AudioTrack(
            id = trackId,
            title = title,
            artist = artist,
            album = album,
            albumId = canonicalAlbumId,
            durationMs = durationMs,
            contentUri = "",
            filePath = "",
            folderName = localKnown?.folderName ?: currentStrings().lanCacheFolderName,
            albumArtUri = resolvedArtUri,
            trackNumber = localKnown?.trackNumber?.takeIf { it > 0 } ?: trackNumberFromJson,
            discNumber = localKnown?.discNumber?.takeIf { it > 0 } ?: discNumberFromJson,
            year = localKnown?.year?.takeIf { it > 0 } ?: yearFromJson
        )

        val resolvedContentUri = when {
            cachedFile != null && verifyCachedAudioFileIntegrity(cachedFile) -> Uri.fromFile(cachedFile).toString()
            localFileExists && localKnown != null -> Uri.fromFile(File(localKnown.filePath)).toString()
            localKnown != null && addedByPeerIp == _state.value.localIp && localKnown.contentUri.isNotBlank() -> localKnown.contentUri
            else -> getStreamOrCacheUriForTrack(baseTrack, addedByPeerIp)
        }
        val resolvedFilePath = when {
            cachedFile != null && verifyCachedAudioFileIntegrity(cachedFile) -> cachedFile.absolutePath
            localFileExists && localKnown != null -> localKnown.filePath
            else -> ""
        }

        return LanQueueEntry(
            entryId = entryId,
            track = baseTrack.copy(
                contentUri = resolvedContentUri,
                filePath = resolvedFilePath
            ),
            addedByPeerName = addedByPeerName,
            addedByPeerIp = addedByPeerIp
        )
    }

    private suspend fun handleIncomingHostSnapshot(obj: JSONObject) = withContext(Dispatchers.IO) {
        val nowElapsed = SystemClock.elapsedRealtime()
        val clientSendElapsed = obj.optLong("clientSendElapsedMs", 0L)
        val sentAtHostTimeMs = obj.optLong(
            "sentAtHostTimeMs",
            obj.optLong("hostElapsedRealtimeMs", nowElapsed)
        )
        val hostReceiveElapsed = obj.optLong("hostReceiveElapsedMs", sentAtHostTimeMs)
        if (clientSendElapsed > 0L && nowElapsed >= clientSendElapsed) {
            updateClockSyncFromServerTimestamps(
                clientSendMs = clientSendElapsed,
                hostReceiveMs = hostReceiveElapsed,
                hostSendMs = sentAtHostTimeMs,
                clientReceiveMs = nowElapsed
            )
        }

        val permMode = runCatching {
            LanPermissionMode.valueOf(obj.optString("permissionMode", LanPermissionMode.HOST_ONLY.name))
        }.getOrDefault(LanPermissionMode.HOST_ONLY)
        val incomingVisibility = runCatching {
            LanRoomVisibility.valueOf(obj.optString("roomVisibility", LanRoomVisibility.OPEN.name))
        }.getOrDefault(LanRoomVisibility.OPEN)
        val incomingVersion = obj.optLong("queueVersion", 0L)
        val incomingChecksum = obj.optLong("queueChecksum", 0L)
        val currentIndex = obj.optInt("currentIndex", 0)
        val isPlaying = obj.optBoolean("isPlaying", false)
        val hostPosMs = obj.optLong("positionMs", 0L).coerceAtLeast(0L)
        val scheduledStartElapsedMs = obj.optLong("scheduledStartElapsedMs", 0L)
        val hostWaitingForPeers = obj.optBoolean("isWaitingForPeersToLoad", false)

        val membersArr = obj.optJSONArray("members")
        val parsedMembers = mutableListOf<LanPeerMember>()
        if (membersArr != null) {
            for (i in 0 until membersArr.length()) {
                val m = membersArr.getJSONObject(i)
                val isHost = m.optBoolean("isHost", false)
                parsedMembers.add(
                    LanPeerMember(
                        id = m.optString("id"),
                        name = m.optString("name"),
                        ipAddress = m.optString("ipAddress"),
                        isHost = isHost,
                        isAdmin = isHost || permMode == LanPermissionMode.EVERYONE,
                        cachedTracksCount = m.optInt("cachedTracksCount", 0),
                        deviceId = m.optString("deviceId", ""),
                        avatarUrl = m.optString("avatarUrl", "").ifBlank { null }
                    )
                )
            }
        }

        val entriesArr = obj.optJSONArray("entries")
        val parsedEntries = mutableListOf<LanQueueEntry>()
        if (entriesArr != null) {
            for (i in 0 until entriesArr.length()) {
                parsedEntries.add(parseQueueEntryJson(entriesArr.getJSONObject(i)))
            }
        }

        val resolvedEntries = parsedEntries.map { entry ->
            val cached = getCachedAudioFileForTrack(entry.track.id)
            when {
                cached != null && verifyCachedAudioFileIntegrity(cached) -> entry.copy(
                    track = entry.track.copy(
                        contentUri = Uri.fromFile(cached).toString(),
                        filePath = cached.absolutePath
                    )
                )
                entry.track.contentUri.startsWith("file://") ||
                    (entry.track.contentUri.startsWith("content://") && entry.addedByPeerIp == _state.value.localIp) -> entry
                else -> {
                    val localOrCachedUri = getStreamOrCacheUriForTrack(entry.track, entry.addedByPeerIp)
                    entry.copy(
                        track = entry.track.copy(
                            contentUri = localOrCachedUri
                        )
                    )
                }
            }
        }

        val activeEntry = resolvedEntries.getOrNull(currentIndex.coerceIn(0, (resolvedEntries.size - 1).coerceAtLeast(0)))
        val isActiveTrackLocallyReady = activeEntry != null && isTrackAvailableLocallyOnDevice(activeEntry.track.id)
        val effectiveWaiting = hostWaitingForPeers || (activeEntry != null && !isActiveTrackLocallyReady)
        val hostIsPlaying = isPlaying && !hostWaitingForPeers

        val snapshot = LanPlaybackSnapshot(
            queueVersion = incomingVersion,
            queueChecksum = incomingChecksum,
            permissionMode = permMode,
            entries = resolvedEntries,
            currentIndex = currentIndex,
            isPlaying = hostIsPlaying,
            positionMs = hostPosMs,
            hostElapsedRealtimeMs = sentAtHostTimeMs,
            scheduledStartElapsedMs = scheduledStartElapsedMs,
            estimatedRttMs = estimatedRttMs,
            hostClockOffsetMs = estimatedClockOffsetMs,
            sentAtHostTimeMs = sentAtHostTimeMs,
            receivedAtGuestElapsedMs = nowElapsed,
            isClockCalibrated = isClockCalibrated,
            isWaitingForPeersToLoad = effectiveWaiting,
            hostWaitingForPeers = hostWaitingForPeers,
            isLocalTrackCached = isActiveTrackLocallyReady
        )
        latestGuestHostSnapshot = snapshot

        _state.update { st ->
            st.copy(
                permissionMode = permMode,
                roomVisibility = incomingVisibility,
                members = if (parsedMembers.isNotEmpty()) parsedMembers else st.members,
                sharedQueueEntries = resolvedEntries,
                sharedQueueTrackIds = resolvedEntries.map { it.track.id }.distinct(),
                queueVersion = incomingVersion,
                queueChecksum = incomingChecksum,
                currentIndex = currentIndex,
                isPlaying = hostIsPlaying && isActiveTrackLocallyReady,
                positionMs = hostPosMs,
                estimatedRttMs = estimatedRttMs,
                isWaitingForPeersToLoad = effectiveWaiting
            )
        }

        withContext(Dispatchers.Main) {
            onRoomStateSnapshotApplied?.invoke(snapshot)
        }

        val targetHost = hostIpAddress
        if (!targetHost.isNullOrBlank() && parsedEntries.isNotEmpty()) {
            val safeIdx = currentIndex.coerceIn(0, parsedEntries.lastIndex)
            val prevExhausted = preloadExhaustedAtVersionAndIndex
            if (prevExhausted != null && prevExhausted != (incomingVersion to safeIdx)) {
                preloadExhaustedAtVersionAndIndex = null
            }

            val queueTrackIds = parsedEntries.map { it.track.id }
            val orderedTargets = SequentialQueueCacheManager.buildSequentialTargetOrder(queueTrackIds, safeIdx)
            val localIpNow = _state.value.localIp
            val cachedReadyIds = HashSet<Long>()
            for ((_, tid) in orderedTargets) {
                if (isTrackAvailableLocallyOnDevice(tid)) {
                    cachedReadyIds.add(tid)
                    val alreadyMarked = trackReadyByTrackId[tid]?.get(localIpNow)?.isReady == true
                    val verifiedSize = resolveVerifiedLocalFileSizeForTrack(tid)
                    if (verifiedSize > 0L) {
                        recordPeerTrackReadyState(
                            trackId = tid,
                            peerIp = localIpNow,
                            fileSizeBytes = verifiedSize,
                            isValid = true,
                            isReady = true
                        )
                        if (!alreadyMarked) {
                            scope.launch(Dispatchers.IO) {
                                sendTrackCachedAndReadyToHost(
                                    hostIp = targetHost,
                                    trackId = tid,
                                    peerIp = localIpNow,
                                    fileSizeBytes = verifiedSize,
                                    isValid = true,
                                    positionMs = if (tid == activeEntry?.track?.id) hostPosMs else 0L
                                )
                            }
                        }
                    }
                }
            }

            if (activeEntry != null && isActiveTrackLocallyReady && getCachedArtworkFileForTrack(activeEntry.track.id) == null) {
                fetchArtworkFromPeerIfMissing(activeEntry.addedByPeerIp.ifBlank { targetHost }, activeEntry.track.id)
            }

            val nextMissing = SequentialQueueCacheManager.findNextMissingQueueItem(
                queueTrackIds = queueTrackIds,
                currentIndex = safeIdx,
                cachedTrackIds = cachedReadyIds
            )
            if (nextMissing != null) {
                val activeTrackId = activeEntry?.track?.id ?: 0L
                if (activeTrackId != 0L &&
                    !isActiveTrackLocallyReady &&
                    preloadJob?.isActive == true &&
                    currentPreloadingTrackId != activeTrackId
                ) {

                    preloadJob?.cancel()
                }
                ensureGuestSequentialPreloadRunning(targetHost)
            } else {
                sendBufferReadyToHost(targetHost)
            }
        }
    }

    private fun ensureGuestSequentialPreloadRunning(hostIp: String) {
        if (preloadJob?.isActive == true) return
        preloadJob = scope.launch(Dispatchers.IO) {
            downloadMutex.withLock {
                try {
                    while (isActive && _state.value.mode == LanSessionMode.JOINED) {
                        val st = _state.value
                        val entries = st.sharedQueueEntries
                        if (entries.isEmpty()) break
                        val safeIdx = st.currentIndex.coerceIn(0, entries.lastIndex)
                        val qv = st.queueVersion
                        val queueTrackIds = entries.map { it.track.id }
                        val cachedIds = HashSet<Long>()
                        for (idx in safeIdx..entries.lastIndex) {
                            val tid = entries[idx].track.id
                            if (isTrackAvailableLocallyOnDevice(tid)) cachedIds.add(tid)
                        }
                        val nextMissing = SequentialQueueCacheManager.findNextMissingQueueItem(
                            queueTrackIds = queueTrackIds,
                            currentIndex = safeIdx,
                            cachedTrackIds = cachedIds
                        ) ?: break

                        val (targetQueueIndex, trackId) = nextMissing
                        if (targetQueueIndex > safeIdx && preloadExhaustedAtVersionAndIndex == (qv to safeIdx)) {
                            break
                        }

                        currentPreloadingTrackId = trackId
                        val currentHostIp = hostIpAddress ?: hostIp
                        val downloadedTrack = fetchTrackFromHostIfMissing(
                            hostIp = currentHostIp,
                            trackId = trackId,
                            queueTrackIds = queueTrackIds,
                            currentIndex = safeIdx,
                            targetQueueIndex = targetQueueIndex,
                            queueVersion = qv
                        )
                        if (downloadedTrack == null) {
                            if (targetQueueIndex == safeIdx) {

                                delay(350L)
                                if (_state.value.sharedQueueEntries.getOrNull(_state.value.currentIndex)?.track?.id != trackId) {
                                    continue
                                }
                            }
                            break
                        }

                        val isNowActive = _state.value.sharedQueueEntries
                            .getOrNull(_state.value.currentIndex)?.track?.id == downloadedTrack.id
                        if (isNowActive) {
                            val latestSnap = latestGuestHostSnapshot
                            val ageMs = if (latestSnap != null && latestSnap.receivedAtGuestElapsedMs > 0L) {
                                SystemClock.elapsedRealtime() - latestSnap.receivedAtGuestElapsedMs
                            } else {
                                Long.MAX_VALUE
                            }
                            if (latestSnap == null ||
                                !latestSnap.isClockCalibrated ||
                                (latestSnap.isPlaying && !latestSnap.hostWaitingForPeers && ageMs > 400L)
                            ) {
                                refreshSingleHostSyncSnapshot(currentHostIp)
                            }
                            val refreshedSnap = latestGuestHostSnapshot
                            val hostPlayingNow = refreshedSnap?.let { it.isPlaying && !it.hostWaitingForPeers } ?: false
                            val hostWaitingNow = refreshedSnap?.hostWaitingForPeers ?: false
                            _state.update { cur ->
                                cur.copy(
                                    sharedQueueEntries = cur.sharedQueueEntries.map { entry ->
                                        if (entry.track.id == downloadedTrack.id) {
                                            entry.copy(
                                                track = entry.track.copy(
                                                    contentUri = downloadedTrack.contentUri,
                                                    filePath = downloadedTrack.filePath,
                                                    albumArtUri = downloadedTrack.albumArtUri ?: entry.track.albumArtUri
                                                )
                                            )
                                        } else {
                                            entry
                                        }
                                    },
                                    isPlaying = hostPlayingNow,
                                    isWaitingForPeersToLoad = hostWaitingNow
                                )
                            }
                        }

                        withContext(Dispatchers.Main) {
                            onRemoteTrackCached?.invoke(downloadedTrack)
                        }
                    }

                    if (isActive && _state.value.mode == LanSessionMode.JOINED) {
                        val stNow = _state.value
                        val activeIdNow = stNow.sharedQueueEntries.getOrNull(stNow.currentIndex)?.track?.id ?: 0L
                        if (activeIdNow != 0L && isTrackAvailableLocallyOnDevice(activeIdNow)) {
                            sendBufferReadyToHost(hostIpAddress ?: hostIp)
                        }
                    }
                } finally {
                    currentPreloadingTrackId = 0L
                }
            }
        }
    }

    private suspend fun refreshSingleHostSyncSnapshot(targetHostIp: String) = withContext(Dispatchers.IO) {
        withTimeoutOrNull(900L) {
            runCatching {
                val clientSendElapsed = SystemClock.elapsedRealtime()
                Socket().use { socket ->
                    socket.reuseAddress = true
                    socket.connect(InetSocketAddress(targetHostIp, DEFAULT_PORT), 700)
                    socket.soTimeout = 700
                    val pingJson = JSONObject().apply {
                        put("deviceName", _state.value.deviceName)
                        put("clientSendElapsedMs", clientSendElapsed)
                        put("queueVersion", _state.value.queueVersion)
                        put("queueChecksum", _state.value.queueChecksum)
                    }
                    val out = socket.getOutputStream()
                    out.write("SYNC_PING $pingJson\n".toByteArray(Charsets.UTF_8))
                    out.flush()
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    val line = reader.readLine()
                    val receiveElapsed = SystemClock.elapsedRealtime()
                    if (!line.isNullOrBlank()) {
                        val obj = JSONObject(line)
                        val hostRx = obj.optLong("hostReceiveElapsedMs", 0L)
                        val hostTx = obj.optLong("sentAtHostTimeMs", obj.optLong("hostElapsedRealtimeMs", 0L))
                        updateClockSyncFromServerTimestamps(
                            clientSendMs = clientSendElapsed,
                            hostReceiveMs = hostRx,
                            hostSendMs = hostTx,
                            clientReceiveMs = receiveElapsed
                        )
                        val isPlaying = obj.optBoolean("isPlaying", false)
                        val hostWaiting = obj.optBoolean("isWaitingForPeersToLoad", false)
                        val posMs = obj.optLong("positionMs", 0L).coerceAtLeast(0L)
                        val currentIdx = obj.optInt("currentIndex", _state.value.currentIndex)
                        val qv = obj.optLong("queueVersion", _state.value.queueVersion)
                        val prev = latestGuestHostSnapshot
                        if (prev != null) {
                            latestGuestHostSnapshot = prev.copy(
                                queueVersion = qv,
                                currentIndex = currentIdx,
                                isPlaying = isPlaying && !hostWaiting,
                                positionMs = posMs,
                                hostElapsedRealtimeMs = hostTx,
                                estimatedRttMs = estimatedRttMs,
                                hostClockOffsetMs = estimatedClockOffsetMs,
                                sentAtHostTimeMs = hostTx,
                                receivedAtGuestElapsedMs = receiveElapsed,
                                isClockCalibrated = isClockCalibrated,
                                isWaitingForPeersToLoad = hostWaiting,
                                hostWaitingForPeers = hostWaiting
                            )
                        }
                        _state.update { cur ->
                            cur.copy(
                                estimatedRttMs = estimatedRttMs,
                                positionMs = posMs,
                                isWaitingForPeersToLoad = hostWaiting
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun handleIncomingEvent(obj: JSONObject) = withContext(Dispatchers.IO) {
        val eventType = obj.optString("eventType")
        val s = currentStrings()
        when (eventType) {
            "PEER_JOINED" -> {
                val peerName = obj.optString("peerName")
                val count = obj.optInt("membersCount", _state.value.members.size)
                onStatusNotification(s.notifLanPeerJoined(peerName, count), null)
            }

            "PEER_LEFT" -> {
                val peerName = obj.optString("peerName")
                val count = obj.optInt("membersCount", _state.value.members.size)
                onStatusNotification(s.notifLanPeerLeft(peerName, count), null)
            }

            "PEER_ADDED_TRACK" -> {
                val peerName = obj.optString("peerName")
                val count = obj.optInt("count", 1)
                onStatusNotification(s.notifLanPeerAddedTrack(peerName, count), null)
            }

            "ROOM_CLOSED" -> {
                stopSession(clearCache = true, notifyLeave = false)
                withContext(Dispatchers.Main) {
                    onRoomClosedRemotely?.invoke(s.notifLanRoomClosedByHost)
                }
            }

            "HOST_MIGRATED" -> {
                val newHostIp = obj.optString("newHostIp")
                val newHostName = obj.optString("newHostName")
                val newRoomCode = obj.optString("newRoomCode", _state.value.roomCode)
                val leavingHostIp = obj.optString("leavingHostIp", "")
                val permMode = runCatching {
                    LanPermissionMode.valueOf(
                        obj.optString("permissionMode", _state.value.permissionMode.name)
                    )
                }.getOrDefault(_state.value.permissionMode)
                applyHostMigration(
                    newHostIp = newHostIp,
                    newHostName = newHostName,
                    newRoomCode = newRoomCode,
                    leavingHostIp = leavingHostIp,
                    permMode = permMode,
                    notifyOtherPeers = false
                )
            }

            "START_PLAYBACK", "PLAY", "PAUSE", "SEEK", "TRACK_CHANGED", "QUEUE_UPDATED" -> {
                val trackId = obj.optLong("trackId", 0L)
                val queueIndex = obj.optInt("queueIndex", _state.value.currentIndex)
                val posMs = obj.optLong("positionMs", _state.value.positionMs).coerceAtLeast(0L)
                val playing = obj.optBoolean("isPlaying", eventType == "START_PLAYBACK" || eventType == "PLAY")
                val qv = obj.optLong("queueVersion", _state.value.queueVersion)
                _state.update { st ->
                    st.copy(
                        currentIndex = queueIndex.coerceIn(0, (st.sharedQueueEntries.size - 1).coerceAtLeast(0)),
                        positionMs = posMs,
                        isPlaying = playing,
                        isWaitingForPeersToLoad = if (eventType == "START_PLAYBACK" || eventType == "PLAY") false else st.isWaitingForPeersToLoad
                    )
                }
                val discreteEvent = LanDiscretePlaybackEvent(
                    eventType = eventType,
                    trackId = trackId,
                    queueIndex = queueIndex,
                    positionMs = posMs,
                    isPlaying = playing,
                    queueVersion = qv
                )
                withContext(Dispatchers.Main) {
                    onDiscretePlaybackEvent?.invoke(discreteEvent)
                }
            }
        }
    }

    private suspend fun applyHostMigration(
        newHostIp: String,
        newHostName: String,
        newRoomCode: String,
        leavingHostIp: String,
        permMode: LanPermissionMode,
        notifyOtherPeers: Boolean
    ) {
        if (newHostIp.isBlank()) return
        val s = currentStrings()
        val myIp = _state.value.localIp
        resetClockSyncState()

        if (newHostIp == myIp) {

            syncJob?.cancel()
            hostIpAddress = null
            _state.value.sharedQueueEntries.forEach { entry ->
                val cached = getCachedAudioFileForTrack(entry.track.id)
                val trackToHost = if (cached != null) {
                    entry.track.copy(
                        contentUri = Uri.fromFile(cached).toString(),
                        filePath = cached.absolutePath
                    )
                } else {
                    entry.track
                }
                hostedTrackFiles[entry.track.id] = trackToHost
            }
            var remainingOtherPeers: List<LanPeerMember> = emptyList()
            _state.update { st ->
                val filteredMembers = st.members.filterNot { m ->
                    leavingHostIp.isNotBlank() && m.ipAddress == leavingHostIp && m.ipAddress != myIp
                }
                val updatedMembers = filteredMembers.map { m ->
                    val isNewHost = m.ipAddress == myIp
                    m.copy(
                        isHost = isNewHost,
                        isAdmin = isNewHost || permMode == LanPermissionMode.EVERYONE
                    )
                }
                remainingOtherPeers = updatedMembers.filter { it.ipAddress != myIp }
                st.copy(
                    mode = LanSessionMode.HOSTING,
                    permissionMode = permMode,
                    roomCode = newRoomCode,
                    members = updatedMembers,
                    estimatedRttMs = 0L
                )
            }
            startHostHeartbeatLoop()
            if (notifyOtherPeers && remainingOtherPeers.isNotEmpty()) {
                val promotedSelf = _state.value.members.firstOrNull { it.ipAddress == myIp }
                    ?: LanPeerMember(
                        id = "host_$myIp",
                        name = newHostName.ifBlank { _state.value.deviceName },
                        ipAddress = myIp,
                        isHost = true,
                        isAdmin = true
                    )
                notifyHostMigrationToPeers(
                    newHost = promotedSelf,
                    newRoomCode = newRoomCode,
                    peers = remainingOtherPeers,
                    leavingHostIp = leavingHostIp,
                    permissionMode = permMode
                )
            }
            broadcastStateSnapshotToAllPeers()
            onStatusNotification(s.notifLanHostMigrated(newHostName), s.lanRoomCodeLabel(newRoomCode))
        } else {
            hostIpAddress = newHostIp
            _state.update { st ->
                val filteredMembers = st.members.filterNot { m ->
                    leavingHostIp.isNotBlank() && m.ipAddress == leavingHostIp && m.ipAddress != myIp
                }
                val updatedMembers = filteredMembers.map { m ->
                    val isNewHost = m.ipAddress == newHostIp
                    m.copy(
                        isHost = isNewHost,
                        isAdmin = isNewHost || permMode == LanPermissionMode.EVERYONE
                    )
                }
                st.copy(
                    permissionMode = permMode,
                    roomCode = newRoomCode,
                    members = updatedMembers
                )
            }
            startPeerSyncLoop(newHostIp, newRoomCode, emptyList())
            onStatusNotification(s.notifLanHostMigrated(newHostName), s.lanRoomCodeLabel(newRoomCode))
        }
    }

    private suspend fun performClockSyncBurst(targetIp: String) = withContext(Dispatchers.IO) {
        repeat(CLOCK_SYNC_BURST_COUNT) { idx ->
            if (!isActive || _state.value.mode != LanSessionMode.JOINED) return@withContext
            runCatching {
                val clientSendElapsed = SystemClock.elapsedRealtime()
                Socket().use { socket ->
                    socket.reuseAddress = true
                    socket.connect(InetSocketAddress(targetIp, DEFAULT_PORT), 2000)
                    socket.soTimeout = 2500
                    val pingJson = JSONObject().apply {
                        put("type", "CLOCK_PING")
                        put("clientSendElapsedMs", clientSendElapsed)
                    }
                    val out = socket.getOutputStream()
                    out.write("SYNC_PING $pingJson\n".toByteArray(Charsets.UTF_8))
                    out.flush()
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    val line = reader.readLine()
                    val clientReceiveElapsed = SystemClock.elapsedRealtime()
                    if (!line.isNullOrBlank()) {
                        val pong = JSONObject(line)
                        val hostRx = pong.optLong("hostReceiveElapsedMs", 0L)
                        val hostTx = pong.optLong("sentAtHostTimeMs", hostRx)
                        updateClockSyncFromServerTimestamps(
                            clientSendMs = clientSendElapsed,
                            hostReceiveMs = hostRx,
                            hostSendMs = hostTx,
                            clientReceiveMs = clientReceiveElapsed
                        )
                        _state.update { st -> st.copy(estimatedRttMs = estimatedRttMs) }
                    }
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
            }
            if (idx < CLOCK_SYNC_BURST_COUNT - 1) {
                delay(50L)
            }
        }
    }

    private fun startPeerSyncLoop(hostIp: String, code: String, playHistoryIds: List<Long>) {
        syncJob?.cancel()
        syncJob = scope.launch(Dispatchers.IO) {
            withContext(Dispatchers.IO) {
                var consecutivePingFailures = 0

                runCatching {
                    Socket().use { socket ->
                        socket.reuseAddress = true
                        socket.connect(InetSocketAddress(hostIp, DEFAULT_PORT), 2500)
                        socket.soTimeout = 4000
                        val profile = localUserProfile
                        val hasAvatar = resolveLocalAvatarFile() != null
                        val joinJson = JSONObject().apply {
                            put("deviceName", profile.displayName.ifBlank { _state.value.deviceName })
                            put("roomCode", code)
                            put("deviceId", profile.deviceId)
                            put("hasAvatar", hasAvatar)
                        }
                        val out = socket.getOutputStream()
                        out.write("JOIN $joinJson\n".toByteArray(Charsets.UTF_8))
                        out.flush()
                        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                        val line = reader.readLine()
                        if (!line.isNullOrBlank()) {
                            handleIncomingHostSnapshot(JSONObject(line))
                        }
                    }
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                }

                performClockSyncBurst(hostIpAddress ?: hostIp)

                enforceCachePolicySync(
                    requiredBytes = 0L,
                    protectedTrackIds = getActiveAndUpcomingTrackIds(),
                    playHistoryTrackIds = playHistoryIds,
                    isSessionActive = true
                )

                while (isActive && _state.value.mode == LanSessionMode.JOINED) {
                    delay(SYNC_INTERVAL_MS)
                    if (!isActive || _state.value.mode != LanSessionMode.JOINED) break
                    val targetIp = hostIpAddress ?: hostIp
                    val pingSucceeded = runCatching {
                        val sendElapsed = SystemClock.elapsedRealtime()
                        Socket().use { socket ->
                            socket.reuseAddress = true
                            socket.connect(InetSocketAddress(targetIp, DEFAULT_PORT), 2000)
                            socket.soTimeout = 3500
                            val profile = localUserProfile
                            val hasAvatar = resolveLocalAvatarFile() != null
                            val pingJson = JSONObject().apply {
                                put("deviceName", profile.displayName.ifBlank { _state.value.deviceName })
                                put("deviceId", profile.deviceId)
                                put("hasAvatar", hasAvatar)
                                put("clientSendElapsedMs", sendElapsed)
                                put("queueVersion", _state.value.queueVersion)
                                put("queueChecksum", _state.value.queueChecksum)
                            }
                            val out = socket.getOutputStream()
                            out.write("SYNC_PING $pingJson\n".toByteArray(Charsets.UTF_8))
                            out.flush()
                            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                            val line = reader.readLine()
                            if (!line.isNullOrBlank()) {
                                handleIncomingHostSnapshot(JSONObject(line))
                                true
                            } else {
                                false
                            }
                        }
                    }.getOrElse { err ->
                        if (err is CancellationException) throw err
                        false
                    }

                    if (pingSucceeded) {
                        consecutivePingFailures = 0
                    } else {
                        consecutivePingFailures++
                        if (consecutivePingFailures >= HOST_FAILOVER_MISSED_PINGS &&
                            _state.value.mode == LanSessionMode.JOINED
                        ) {
                            val st = _state.value
                            val failedHostIp = hostIpAddress ?: hostIp
                            val seed = computeFailoverSeed(
                                roomCode = st.roomCode,
                                queueVersion = st.queueVersion,
                                failedHostIp = failedHostIp
                            )
                            val electedHost = selectNextHostMember(
                                members = st.members,
                                leavingHostIp = failedHostIp,
                                permissionMode = st.permissionMode,
                                seed = seed
                            )
                            if (electedHost != null) {
                                val nextCode = encodeRoomCode(electedHost.ipAddress)
                                applyHostMigration(
                                    newHostIp = electedHost.ipAddress,
                                    newHostName = electedHost.name,
                                    newRoomCode = nextCode,
                                    leavingHostIp = failedHostIp,
                                    permMode = st.permissionMode,
                                    notifyOtherPeers = electedHost.ipAddress == st.localIp
                                )
                                break
                            } else {
                                val msg = currentStrings().notifLanRoomClosedByHost
                                stopSession(clearCache = true, notifyLeave = false)
                                withContext(Dispatchers.Main) {
                                    onRoomClosedRemotely?.invoke(msg)
                                }
                                break
                            }
                        }
                    }
                }
            }
        }
    }

    private suspend fun fetchTrackFromHostIfMissing(
        hostIp: String,
        trackId: Long,
        queueTrackIds: List<Long> = emptyList(),
        currentIndex: Int = 0,
        targetQueueIndex: Int = 0,
        queueVersion: Long = 0L
    ): AudioTrack? =
        withContext(Dispatchers.IO) {
            val alreadyCached = getCachedAudioFileForTrack(trackId)
            if (alreadyCached != null && verifyCachedAudioFileIntegrity(alreadyCached)) {
                val localIpNow = _state.value.localIp
                val verifiedSize = alreadyCached.length()
                val fallbackSourceIp = _state.value.sharedQueueEntries
                    .find { it.track.id == trackId }
                    ?.addedByPeerIp
                    ?.takeIf { it.isNotBlank() && it != localIpNow }
                    ?: hostIp
                val cachedArtUri = fetchArtworkFromPeerIfMissingBlocking(fallbackSourceIp, trackId, timeoutMs = 1500L)
                    ?: getCachedArtworkFileForTrack(trackId)?.let { Uri.fromFile(it).toString() }
                recordPeerTrackReadyState(
                    trackId = trackId,
                    peerIp = localIpNow,
                    fileSizeBytes = verifiedSize,
                    isValid = true,
                    isReady = true
                )
                if (_state.value.mode == LanSessionMode.JOINED) {
                    val targetHostIp = (hostIpAddress ?: hostIp).takeIf { it.isNotBlank() }
                    if (targetHostIp != null) {
                        sendTrackCachedAndReadyToHost(
                            hostIp = targetHostIp,
                            trackId = trackId,
                            peerIp = localIpNow,
                            fileSizeBytes = verifiedSize,
                            isValid = true,
                            positionMs = 0L
                        )
                    }
                } else if (_state.value.mode == LanSessionMode.HOSTING) {
                    evaluateHostTrackReadinessBarrier()
                }
                val known = hostedTrackFiles[trackId]
                val albumTitle = known?.displayAlbum ?: "LAN Jam"
                return@withContext AudioTrack(
                    id = trackId,
                    title = known?.displayTitle ?: "LAN Track",
                    artist = known?.displayArtist ?: "LAN Peer",
                    album = albumTitle,
                    albumId = computeCanonicalAlbumId(albumTitle),
                    durationMs = known?.durationMs ?: 180_000L,
                    contentUri = Uri.fromFile(alreadyCached).toString(),
                    filePath = alreadyCached.absolutePath,
                    folderName = currentStrings().lanCacheFolderName,
                    albumArtUri = cachedArtUri ?: known?.albumArtUri
                )
            }
            val fromHost = fetchTrackFromPeerSocket(
                peerIp = hostIp,
                trackId = trackId,
                queueTrackIds = queueTrackIds,
                currentIndex = currentIndex,
                targetQueueIndex = targetQueueIndex,
                queueVersion = queueVersion
            )
            if (fromHost != null) return@withContext fromHost
            if (preloadExhaustedAtVersionAndIndex == (queueVersion to currentIndex) && targetQueueIndex > currentIndex) {
                return@withContext null
            }

            val fallbackPeerIp = _state.value.sharedQueueEntries
                .find { it.track.id == trackId }
                ?.addedByPeerIp
                ?.takeIf { it.isNotBlank() && it != hostIp && it != _state.value.localIp }
            if (fallbackPeerIp != null) {
                return@withContext fetchTrackFromPeerSocket(
                    peerIp = fallbackPeerIp,
                    trackId = trackId,
                    queueTrackIds = queueTrackIds,
                    currentIndex = currentIndex,
                    targetQueueIndex = targetQueueIndex,
                    queueVersion = queueVersion
                )
            }
            null
        }

    private suspend fun fetchTrackFromPeerSocket(
        peerIp: String,
        trackId: Long,
        queueTrackIds: List<Long> = emptyList(),
        currentIndex: Int = 0,
        targetQueueIndex: Int = 0,
        queueVersion: Long = 0L
    ): AudioTrack? =
        withContext(Dispatchers.IO) {
            var tempFile: File? = null
            try {
                _state.update { it.copy(isTransferringTrack = true) }
                Socket().use { socket ->
                    socket.reuseAddress = true
                    socket.connect(InetSocketAddress(peerIp, DEFAULT_PORT), 3000)
                    socket.soTimeout = 15_000
                    val out = socket.getOutputStream()
                    out.write("FETCH_TRACK $trackId\n".toByteArray(Charsets.UTF_8))
                    out.flush()

                    val input = socket.getInputStream()
                    val headerLine = readAsciiLineFromStream(input)?.trim() ?: return@withContext null
                    if (headerLine.isBlank()) return@withContext null
                    val header = JSONObject(headerLine)
                    if (header.optString("status") != "ok") return@withContext null

                    val title = header.optString("title", "LAN Track")
                    val artist = header.optString("artist", "LAN Peer")
                    val album = header.optString("album", "LAN Jam")
                    val durationMs = header.optLong("durationMs", 180_000L)
                    val ext = sanitizeAudioExtension(header.optString("ext", "mp3"))
                    val byteLen = header.optLong("byteLength", 0L)
                    if (byteLen <= 0L) return@withContext null

                    if (queueTrackIds.isNotEmpty() && _state.value.mode == LanSessionMode.JOINED) {
                        val hasRoom = enforceCachePolicyForSequentialTarget(
                            queueTrackIds = queueTrackIds,
                            currentIndex = currentIndex,
                            targetQueueIndex = targetQueueIndex,
                            targetTrackId = trackId,
                            requiredBytes = byteLen
                        )
                        if (!hasRoom && targetQueueIndex > currentIndex) {
                            preloadExhaustedAtVersionAndIndex = (queueVersion to currentIndex)
                            return@withContext null
                        }
                    } else {
                        enforceCachePolicySync(
                            requiredBytes = byteLen,
                            protectedTrackIds = getActiveAndUpcomingTrackIds() + trackId,
                            playHistoryTrackIds = emptyList(),
                            isSessionActive = true,
                            forceQuotaCheck = true
                        )
                    }

                    val targetFile = File(cacheDir, "lan_track_$trackId.$ext")
                    val tmp = File(cacheDir, "lan_track_${trackId}_${System.nanoTime()}.$ext.tmp")
                    tempFile = tmp
                    FileOutputStream(tmp).use { fos ->
                        streamExactBytes(input, fos, byteLen)
                        runCatching { fos.fd.sync() }
                    }
                    if (tmp.exists() && tmp.length() == byteLen && verifyCachedAudioFileIntegrity(tmp, byteLen)) {
                        if (!tmp.renameTo(targetFile)) {
                            FileInputStream(tmp).use { fis ->
                                FileOutputStream(targetFile).use { fos ->
                                    fis.copyTo(fos, bufferSize = STREAM_BUFFER_SIZE)
                                    runCatching { fos.fd.sync() }
                                }
                            }
                            runCatching { tmp.delete() }
                        }

                        val artUri = fetchArtworkFromPeerIfMissingBlocking(peerIp, trackId, timeoutMs = 1500L)
                            ?: getCachedArtworkFileForTrack(trackId)?.let { Uri.fromFile(it).toString() }

                        val cachedTrack = AudioTrack(
                            id = trackId,
                            title = title,
                            artist = artist,
                            album = album,
                            albumId = computeCanonicalAlbumId(album),
                            durationMs = durationMs,
                            contentUri = Uri.fromFile(targetFile).toString(),
                            filePath = targetFile.absolutePath,
                            folderName = currentStrings().lanCacheFolderName,
                            albumArtUri = artUri
                        )
                        val verifiedSize = targetFile.length()
                        val localIpNow = _state.value.localIp
                        hostedTrackFiles[trackId] = cachedTrack
                        cachedEntriesMap[trackId] = LanCachedTrackEntry(
                            trackId = trackId,
                            title = title,
                            artist = artist,
                            localFilePath = targetFile.absolutePath,
                            sizeBytes = verifiedSize,
                            cachedAtMs = System.currentTimeMillis(),
                            addedByPeer = peerIp
                        )
                        recordPeerTrackReadyState(
                            trackId = trackId,
                            peerIp = localIpNow,
                            fileSizeBytes = verifiedSize,
                            isValid = true,
                            isReady = true
                        )
                        recordPeerTrackReadyState(
                            trackId = trackId,
                            peerIp = peerIp,
                            fileSizeBytes = verifiedSize,
                            isValid = true,
                            isReady = true
                        )
                        refreshCacheMetrics()
                        if (_state.value.mode == LanSessionMode.JOINED) {
                            val targetHostIp = (hostIpAddress ?: peerIp).takeIf { it.isNotBlank() }
                            if (targetHostIp != null) {
                                sendTrackCachedAndReadyToHost(
                                    hostIp = targetHostIp,
                                    trackId = trackId,
                                    peerIp = localIpNow,
                                    fileSizeBytes = verifiedSize,
                                    isValid = true,
                                    positionMs = 0L
                                )
                            }
                        } else if (_state.value.mode == LanSessionMode.HOSTING) {
                            evaluateHostTrackReadinessBarrier()
                            distributeUpcomingWindowToGuests()
                        }
                        return@withContext cachedTrack
                    } else {
                        runCatching { tmp.delete() }
                    }
                }
            } catch (ce: CancellationException) {
                tempFile?.let { runCatching { it.delete() } }
                throw ce
            } catch (_: Exception) {
                tempFile?.let { runCatching { it.delete() } }
            } finally {
                _state.update { it.copy(isTransferringTrack = false) }
            }
            null
        }

    private suspend fun sendCommandToHostSocket(hostIp: String, command: String, payload: JSONObject) =
        withContext(Dispatchers.IO) {
            runCatching {
                Socket().use { socket ->
                    socket.reuseAddress = true
                    socket.connect(InetSocketAddress(hostIp, DEFAULT_PORT), 2500)
                    socket.soTimeout = 5000
                    val wrapper = JSONObject().apply {
                        put("command", command)
                        put("payload", payload)
                    }
                    val out = socket.getOutputStream()
                    out.write("COMMAND $wrapper\n".toByteArray(Charsets.UTF_8))
                    out.flush()
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    val respLine = reader.readLine()
                    if (!respLine.isNullOrBlank()) {
                        val respObj = JSONObject(respLine)
                        if (respObj.optString("status") == "ok") {
                            handleIncomingHostSnapshot(respObj)
                        }
                    }
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
            }
        }

    private suspend fun broadcastStateSnapshotToAllPeers(scheduledStartElapsedMs: Long = 0L) =
        withContext(Dispatchers.IO) {
            val st = _state.value
            if (st.mode != LanSessionMode.HOSTING) return@withContext
            val peers = st.members.filter { it.ipAddress != st.localIp }
            if (peers.isEmpty()) return@withContext
            val snapshotJson = buildStateSnapshotJson(
                clientSendElapsedMs = 0L,
                scheduledStartElapsedMs = scheduledStartElapsedMs
            )
            peers.forEach { peer ->
                runCatching {
                    Socket().use { socket ->
                        socket.reuseAddress = true
                        socket.connect(InetSocketAddress(peer.ipAddress, DEFAULT_PORT), 2000)
                        socket.soTimeout = 3000
                        val out = socket.getOutputStream()
                        out.write("STATE_SNAPSHOT $snapshotJson\n".toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                }
            }
        }

    private suspend fun broadcastEventToPeers(
        eventType: String,
        eventJson: JSONObject,
        excludeIp: String? = null
    ) = withContext(Dispatchers.IO) {
        val st = _state.value
        val peers = st.members.filter { it.ipAddress != st.localIp && it.ipAddress != excludeIp }
        if (peers.isEmpty()) return@withContext
        val payload = JSONObject(eventJson.toString()).apply {
            put("eventType", eventType)
        }
        peers.forEach { peer ->
            runCatching {
                Socket().use { socket ->
                    socket.reuseAddress = true
                    socket.connect(InetSocketAddress(peer.ipAddress, DEFAULT_PORT), 2000)
                    socket.soTimeout = 3000
                    val out = socket.getOutputStream()
                    out.write("EVENT $payload\n".toByteArray(Charsets.UTF_8))
                    out.flush()
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
            }
        }
    }

    private suspend fun notifyHostMigrationToPeers(
        newHost: LanPeerMember,
        newRoomCode: String,
        peers: List<LanPeerMember>,
        leavingHostIp: String = _state.value.localIp,
        permissionMode: LanPermissionMode = _state.value.permissionMode
    ) = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("eventType", "HOST_MIGRATED")
            put("newHostIp", newHost.ipAddress)
            put("newHostName", newHost.name)
            put("newRoomCode", newRoomCode)
            put("leavingHostIp", leavingHostIp)
            put("permissionMode", permissionMode.name)
        }
        kotlinx.coroutines.coroutineScope {
            peers.forEach { peer ->
                launch(Dispatchers.IO) {
                    runCatching {
                        Socket().use { socket ->
                            socket.reuseAddress = true
                            socket.connect(InetSocketAddress(peer.ipAddress, DEFAULT_PORT), 1200)
                            socket.soTimeout = 2000
                            val out = socket.getOutputStream()
                            out.write("EVENT $payload\n".toByteArray(Charsets.UTF_8))
                            out.flush()
                        }
                    }.onFailure { err ->
                        if (err is CancellationException) throw err
                    }
                }
            }
        }
    }

    private suspend fun sendLeaveToHost(hostIp: String, deviceName: String, localIp: String) =
        withContext(Dispatchers.IO) {
            runCatching {
                Socket().use { socket ->
                    socket.reuseAddress = true
                    socket.connect(InetSocketAddress(hostIp, DEFAULT_PORT), 1800)
                    socket.soTimeout = 2500
                    val obj = JSONObject().apply {
                        put("deviceName", deviceName)
                        put("ipAddress", localIp)
                    }
                    val out = socket.getOutputStream()
                    out.write("LEAVE $obj\n".toByteArray(Charsets.UTF_8))
                    out.flush()
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
            }
        }

    private suspend fun sendBufferReadyToHost(hostIp: String) = withContext(Dispatchers.IO) {
        runCatching {
            Socket().use { socket ->
                socket.reuseAddress = true
                socket.connect(InetSocketAddress(hostIp, DEFAULT_PORT), 1500)
                socket.soTimeout = 2500
                val obj = JSONObject().apply {
                    put("ip", _state.value.localIp)
                }
                val out = socket.getOutputStream()
                out.write("BUFFER_READY $obj\n".toByteArray(Charsets.UTF_8))
                out.flush()
            }
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    private suspend fun sendTrackCachedAndReadyToHost(
        hostIp: String,
        trackId: Long,
        peerIp: String,
        fileSizeBytes: Long,
        isValid: Boolean,
        positionMs: Long = 0L
    ) = withContext(Dispatchers.IO) {
        runCatching {
            Socket().use { socket ->
                socket.reuseAddress = true
                socket.connect(InetSocketAddress(hostIp, DEFAULT_PORT), 2000)
                socket.soTimeout = 3000
                val obj = JSONObject().apply {
                    put("trackId", trackId)
                    put("peerId", peerIp)
                    put("fileSize", fileSizeBytes)
                    put("isValid", isValid)
                    put("positionMs", positionMs)
                }
                val out = socket.getOutputStream()
                out.write("TRACK_CACHED_AND_READY $obj\n".toByteArray(Charsets.UTF_8))
                out.flush()
                readAsciiLineFromStream(socket.getInputStream())
            }
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    private suspend fun pushTrackBinaryToPeer(peerIp: String, track: AudioTrack, addedBy: String): Boolean =
        withContext(Dispatchers.IO) {
            var uploaded = false
            runCatching {
                val cachedFile = getCachedAudioFileForTrack(track.id)
                val byteLength = resolveTrackByteLength(track, cachedFile)
                if (byteLength <= 0L) return@runCatching
                val ext = cachedFile?.extension?.ifBlank { null } ?: resolveTrackExtension(track)
                val inputStream = openTrackInputStream(track, cachedFile) ?: return@runCatching

                _state.update { it.copy(isTransferringTrack = true) }
                try {
                    inputStream.use { input ->
                        Socket().use { socket ->
                            socket.reuseAddress = true
                            socket.connect(InetSocketAddress(peerIp, DEFAULT_PORT), 3000)
                            socket.soTimeout = 30_000
                            val headerJson = JSONObject().apply {
                                put("id", track.id)
                                put("title", track.displayTitle)
                                put("artist", track.displayArtist)
                                put("album", track.displayAlbum)
                                put("durationMs", track.durationMs)
                                put("ext", ext)
                                put("addedBy", addedBy)
                                put("byteLength", byteLength)
                            }
                            val out = socket.getOutputStream()
                            out.write("PUSH_TRACK $headerJson\n".toByteArray(Charsets.UTF_8))
                            out.flush()
                            streamExactBytes(input, out, byteLength)
                            out.flush()

                            val ackLine = readAsciiLineFromStream(socket.getInputStream())
                            uploaded = ackLine?.startsWith("OK") == true
                            if (uploaded) {
                                val localIpNow = _state.value.localIp
                                recordPeerTrackReadyState(
                                    trackId = track.id,
                                    peerIp = localIpNow,
                                    fileSizeBytes = byteLength,
                                    isValid = true,
                                    isReady = true
                                )
                                recordPeerTrackReadyState(
                                    trackId = track.id,
                                    peerIp = peerIp,
                                    fileSizeBytes = byteLength,
                                    isValid = true,
                                    isReady = true
                                )
                                if (_state.value.mode == LanSessionMode.HOSTING) {
                                    evaluateHostTrackReadinessBarrier()
                                }
                            }
                        }
                    }
                } finally {
                    _state.update { it.copy(isTransferringTrack = false) }
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
            }
            uploaded
        }

    fun resolveHostIp(): String? = hostIpAddress

    fun respondToDownloadRequest(requestId: String, approved: Boolean) {
        val deferred = pendingDownloadDecisions.remove(requestId)
        _incomingDownloadRequests.update { list ->
            list.filterNot { it.requestId == requestId }
        }
        deferred?.complete(approved)
    }

    private suspend fun forwardAlbumQueryToOwner(
        ownerIp: String,
        rawReq: JSONObject
    ): JSONObject = withContext(Dispatchers.IO) {
        sendAlbumQueryToSocket(ownerIp, rawReq)
            ?: JSONObject().apply { put("status", "failed") }
    }

    private suspend fun sendAlbumQueryToSocket(
        targetIp: String,
        payload: JSONObject
    ): JSONObject? = withContext(Dispatchers.IO) {
        try {
            Socket().use { socket ->
                socket.reuseAddress = true
                socket.connect(InetSocketAddress(targetIp, DEFAULT_PORT), 3000)
                socket.soTimeout = 10_000
                val out = socket.getOutputStream()
                out.write("QUERY_ALBUM_TRACKS $payload\n".toByteArray(Charsets.UTF_8))
                out.flush()
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                val respLine = reader.readLine()?.trim() ?: return@withContext null
                if (respLine.isBlank()) return@withContext null
                JSONObject(respLine)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    suspend fun queryOwnerAlbumTracks(
        track: AudioTrack,
        ownerIp: String
    ): List<AudioTrack> = withContext(Dispatchers.IO) {
        val st = _state.value
        val resolvedOwnerIp = ownerIp.ifBlank { hostIpAddress.orEmpty() }
        if (resolvedOwnerIp.isBlank()) return@withContext emptyList()

        val reqPayload = JSONObject().apply {
            put("trackId", track.id)
            put("albumId", track.albumId)
            put("album", track.album)
            put("artist", track.artist)
            put("ownerIp", resolvedOwnerIp)
        }
        var respJson = sendAlbumQueryToSocket(resolvedOwnerIp, reqPayload)
        if (respJson == null && st.mode == LanSessionMode.JOINED) {
            val hostIp = hostIpAddress
            if (!hostIp.isNullOrBlank() && hostIp != resolvedOwnerIp) {
                respJson = sendAlbumQueryToSocket(hostIp, reqPayload)
            }
        }
        if (respJson == null || respJson.optString("status") != "ok") {
            return@withContext emptyList()
        }
        val arr = respJson.optJSONArray("tracks") ?: return@withContext emptyList()
        val parsed = ArrayList<AudioTrack>(arr.length())
        for (i in 0 until arr.length()) {
            val itemObj = arr.optJSONObject(i) ?: continue
            parsed.add(parseQueueEntryJson(itemObj).track)
        }
        parsed
    }

    private suspend fun forwardDownloadRequestToOwner(
        ownerIp: String,
        rawReq: JSONObject
    ): JSONObject = withContext(Dispatchers.IO) {
        sendDownloadRequestToSocket(ownerIp, rawReq)
            ?: JSONObject().apply { put("status", "failed") }
    }

    private suspend fun sendDownloadRequestToSocket(
        targetIp: String,
        payload: JSONObject
    ): JSONObject? = withContext(Dispatchers.IO) {
        try {
            Socket().use { socket ->
                socket.reuseAddress = true
                socket.connect(InetSocketAddress(targetIp, DEFAULT_PORT), 3500)
                socket.soTimeout = 50_000
                val out = socket.getOutputStream()
                out.write("DOWNLOAD_REQUEST $payload\n".toByteArray(Charsets.UTF_8))
                out.flush()
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                val respLine = reader.readLine()?.trim() ?: return@withContext null
                if (respLine.isBlank()) return@withContext null
                JSONObject(respLine)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    suspend fun requestTrackDownloadFromOwner(
        track: AudioTrack,
        ownerIp: String,
        requesterName: String,
        isAlbumRequest: Boolean = false,
        albumTitle: String = "",
        albumTrackIds: List<Long> = emptyList()
    ): LanDownloadApprovalResult = withContext(Dispatchers.IO) {
        val st = _state.value
        val resolvedOwnerIp = ownerIp.ifBlank { hostIpAddress.orEmpty() }
        if (resolvedOwnerIp.isBlank()) {
            return@withContext LanDownloadApprovalResult(LanDownloadApprovalStatus.FAILED)
        }
        val reqPayload = JSONObject().apply {
            put("requestId", UUID.randomUUID().toString())
            put("trackId", track.id)
            put("trackTitle", track.displayTitle)
            put("trackArtist", track.displayArtist)
            put("albumId", track.albumId)
            put("isAlbum", isAlbumRequest && albumTrackIds.size > 1)
            put("albumTitle", albumTitle.ifBlank { track.displayAlbum })
            if (albumTrackIds.isNotEmpty()) {
                val idsArr = JSONArray()
                albumTrackIds.forEach { idsArr.put(it) }
                put("trackIds", idsArr)
            }
            put("requesterName", requesterName.ifBlank { st.deviceName })
            put("requesterIp", st.localIp)
            put("ownerIp", resolvedOwnerIp)
        }
        var respJson = sendDownloadRequestToSocket(resolvedOwnerIp, reqPayload)
        if (respJson == null && st.mode == LanSessionMode.JOINED) {
            val hostIp = hostIpAddress
            if (!hostIp.isNullOrBlank() && hostIp != resolvedOwnerIp) {
                respJson = sendDownloadRequestToSocket(hostIp, reqPayload)
            }
        }
        if (respJson == null) {
            return@withContext LanDownloadApprovalResult(LanDownloadApprovalStatus.FAILED)
        }
        return@withContext when (respJson.optString("status")) {
            "approved" -> LanDownloadApprovalResult(
                status = LanDownloadApprovalStatus.APPROVED,
                ownerIp = respJson.optString("ownerIp", resolvedOwnerIp).ifBlank { resolvedOwnerIp },
                fileExt = respJson.optString("ext", "mp3").ifBlank { "mp3" }
            )
            "denied" -> LanDownloadApprovalResult(LanDownloadApprovalStatus.DENIED)
            "timeout" -> LanDownloadApprovalResult(LanDownloadApprovalStatus.TIMEOUT)
            else -> LanDownloadApprovalResult(LanDownloadApprovalStatus.FAILED)
        }
    }

    fun hasValidPersistedSafTreePermission(treeUriString: String?): Boolean {
        if (treeUriString.isNullOrBlank()) return false
        val parsed = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false
        return runCatching {
            val persisted = context.contentResolver.persistedUriPermissions
            val hasPerm = persisted.any { it.uri == parsed && it.isWritePermission }
            if (!hasPerm) return@runCatching false
            val docId = DocumentsContract.getTreeDocumentId(parsed)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(parsed, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null,
                null,
                null
            )?.use { cursor ->
                cursor.moveToFirst()
            } ?: false
        }.getOrDefault(false)
    }

    suspend fun downloadApprovedTrackAudioOnlyToSafTree(
        ownerIp: String,
        track: AudioTrack,
        extHint: String,
        treeUriString: String,
        preferredArtistFolder: String? = null,
        preferredAlbumTitle: String? = null
    ): LanSavedAudioResult? = withContext(Dispatchers.IO) {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return@withContext null
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext null

        val unknownArtistLabel = currentStrings().unknownArtistName.ifBlank { "Unknown Artist" }
        val existingArtistFolders = queryChildFolders(treeUri, rootDocId)
        val existingArtistToAlbums = LinkedHashMap<String, List<String>>()
        for ((artistName, artistFolderDocId) in existingArtistFolders) {
            val childAlbumFolders = queryChildFolders(treeUri, artistFolderDocId)
            existingArtistToAlbums[artistName] = childAlbumFolders.keys.toList()
        }

        val (desiredArtistFolder, desiredAlbumFolder) = resolveUnifiedAlbumFolderSegments(
            existingArtistToAlbums = existingArtistToAlbums,
            track = track,
            preferredArtistFolder = preferredArtistFolder,
            preferredAlbumTitle = preferredAlbumTitle,
            unknownArtistFallback = unknownArtistLabel
        )

        val (artistDocId, actualArtistName) = findOrCreateSafSubdirectory(
            treeUri = treeUri,
            parentDocId = rootDocId,
            desiredFolderName = desiredArtistFolder
        ) ?: (rootDocId to "")

        val (targetAlbumDocId, actualAlbumName) = if (artistDocId != rootDocId) {
            findOrCreateSafSubdirectory(
                treeUri = treeUri,
                parentDocId = artistDocId,
                desiredFolderName = desiredAlbumFolder
            ) ?: (artistDocId to "")
        } else {
            rootDocId to ""
        }

        val targetAlbumDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, targetAlbumDocId)

        val candidateIps = buildList {
            if (ownerIp.isNotBlank()) add(ownerIp)
            val hostIp = hostIpAddress
            if (!hostIp.isNullOrBlank() && hostIp != ownerIp) add(hostIp)
        }

        for (peerIp in candidateIps) {
            var connection: HttpURLConnection? = null
            var createdDocUri: Uri? = null
            try {
                val url = URL("http://$peerIp:$DEFAULT_PORT/download/${track.id}")
                connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 30_000
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                }
                if (connection.responseCode !in 200..299) {
                    continue
                }
                val headerExt = connection.getHeaderField("X-Audio-Ext")?.trim()?.lowercase(java.util.Locale.ROOT)
                val safeExt = when {
                    !headerExt.isNullOrBlank() && headerExt.length in 2..5 && headerExt.all { it.isLetterOrDigit() } -> headerExt
                    extHint.isNotBlank() && extHint.length in 2..5 && extHint.all { it.isLetterOrDigit() } -> extHint.lowercase(java.util.Locale.ROOT)
                    else -> "mp3"
                }
                val mimeType = resolveMimeType(safeExt)
                val baseTitle = buildSanitizedAudioBaseName(track)
                val desiredFileName = "$baseTitle.$safeExt"

                val existingTrackDoc = findExistingAudioChildDocument(
                    treeUri = treeUri,
                    parentDocId = targetAlbumDocId,
                    desiredFileName = desiredFileName
                )
                if (existingTrackDoc != null) {
                    val (existingDocId, existingDisplayName) = existingTrackDoc
                    val existingDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, existingDocId)
                    val localPath = resolveLocalFilePathFromSafTree(
                        parentDocId = targetAlbumDocId,
                        fileName = existingDisplayName,
                        rootDocId = rootDocId,
                        relativeSubPath = listOf(actualArtistName, actualAlbumName)
                            .filter { it.isNotBlank() }
                            .joinToString(File.separator)
                    )
                    return@withContext LanSavedAudioResult(
                        documentUri = existingDocUri.toString(),
                        displayName = existingDisplayName,
                        mimeType = mimeType,
                        localFilePath = localPath
                    )
                }

                val existingNames = queryChildDocumentNames(treeUri, targetAlbumDocId)
                val uniqueDisplayName = chooseUniqueAudioFileName(
                    baseName = baseTitle,
                    ext = safeExt,
                    existingNamesLower = existingNames
                )

                createdDocUri = DocumentsContract.createDocument(
                    context.contentResolver,
                    targetAlbumDocUri,
                    mimeType,
                    uniqueDisplayName
                ) ?: continue

                var totalWritten = 0L
                val output = context.contentResolver.openOutputStream(createdDocUri, "w")
                if (output == null) {
                    runCatching { DocumentsContract.deleteDocument(context.contentResolver, createdDocUri) }
                    createdDocUri = null
                    continue
                }
                output.use { fos ->
                    connection.inputStream.use { input ->
                        val buffer = ByteArray(STREAM_BUFFER_SIZE)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (read > 0) {
                                fos.write(buffer, 0, read)
                                totalWritten += read
                            }
                        }
                        fos.flush()
                    }
                }

                if (totalWritten <= 0L) {
                    runCatching { DocumentsContract.deleteDocument(context.contentResolver, createdDocUri) }
                    createdDocUri = null
                    continue
                }

                val actualDisplayName = queryDocumentDisplayName(createdDocUri) ?: uniqueDisplayName
                val localPath = resolveLocalFilePathFromSafTree(
                    parentDocId = targetAlbumDocId,
                    fileName = actualDisplayName,
                    rootDocId = rootDocId,
                    relativeSubPath = listOf(actualArtistName, actualAlbumName)
                        .filter { it.isNotBlank() }
                        .joinToString(File.separator)
                )
                return@withContext LanSavedAudioResult(
                    documentUri = createdDocUri.toString(),
                    displayName = actualDisplayName,
                    mimeType = mimeType,
                    localFilePath = localPath
                )
            } catch (ce: CancellationException) {
                createdDocUri?.let { doc ->
                    runCatching { DocumentsContract.deleteDocument(context.contentResolver, doc) }
                }
                throw ce
            } catch (_: Exception) {
                createdDocUri?.let { doc ->
                    runCatching { DocumentsContract.deleteDocument(context.contentResolver, doc) }
                }
            } finally {
                runCatching { connection?.disconnect() }
            }
        }
        null
    }

    private fun findOrCreateSafSubdirectory(
        treeUri: Uri,
        parentDocId: String,
        desiredFolderName: String
    ): Pair<String, String>? {
        val existingFolders = queryChildFolders(treeUri, parentDocId)
        val matchedName = findExistingChildNameCaseInsensitive(existingFolders.keys, desiredFolderName)
        if (matchedName != null) {
            val existingDocId = existingFolders[matchedName]
            if (!existingDocId.isNullOrBlank()) {
                return existingDocId to matchedName
            }
        }
        return runCatching {
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                desiredFolderName
            ) ?: return@runCatching null
            val createdDocId = DocumentsContract.getDocumentId(createdUri)
            val actualName = queryDocumentDisplayName(createdUri) ?: desiredFolderName
            createdDocId to actualName
        }.getOrNull()
    }

    private fun queryChildFolders(treeUri: Uri, parentDocId: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        runCatching {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    if (idIdx < 0 || nameIdx < 0 || cursor.isNull(idIdx) || cursor.isNull(nameIdx)) continue
                    val mime = if (mimeIdx >= 0 && !cursor.isNull(mimeIdx)) cursor.getString(mimeIdx) else ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        val docId = cursor.getString(idIdx)
                        val displayName = cursor.getString(nameIdx)
                        if (!docId.isNullOrBlank() && !displayName.isNullOrBlank()) {
                            result[displayName] = docId
                        }
                    }
                }
            }
        }
        return result
    }

    private fun findExistingAudioChildDocument(
        treeUri: Uri,
        parentDocId: String,
        desiredFileName: String
    ): Pair<String, String>? {
        return runCatching {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                while (cursor.moveToNext()) {
                    if (idIdx < 0 || nameIdx < 0 || cursor.isNull(idIdx) || cursor.isNull(nameIdx)) continue
                    val mime = if (mimeIdx >= 0 && !cursor.isNull(mimeIdx)) cursor.getString(mimeIdx) else ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    val displayName = cursor.getString(nameIdx) ?: continue
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 1L
                    if (size > 0L && displayName.equals(desiredFileName, ignoreCase = true)) {
                        return@use cursor.getString(idIdx) to displayName
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun buildSanitizedAudioBaseName(track: AudioTrack): String {
        val raw = listOf(track.displayArtist.trim(), track.displayTitle.trim())
            .filter { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
            .joinToString(" - ")
            .ifBlank { "track_${track.id}" }
        val sanitized = raw
            .replace(INVALID_FILENAME_CHARS_REGEX, "_")
            .replace(MULTI_WHITESPACE_REGEX, " ")
            .trim()
            .trim('.')
            .take(120)
        return sanitized.ifBlank { "track_${track.id}" }
    }

    private fun queryChildDocumentNames(treeUri: Uri, parentDocId: String): Set<String> {
        val names = HashSet<String>()
        runCatching {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            context.contentResolver.query(
                childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        names.add(cursor.getString(idx).lowercase(java.util.Locale.ROOT))
                    }
                }
            }
        }
        return names
    }

    private fun chooseUniqueAudioFileName(
        baseName: String,
        ext: String,
        existingNamesLower: Set<String>
    ): String {
        val primary = "$baseName.$ext"
        if (!existingNamesLower.contains(primary.lowercase(java.util.Locale.ROOT))) {
            return primary
        }
        var counter = 1
        while (counter < 1000) {
            val candidate = "$baseName ($counter).$ext"
            if (!existingNamesLower.contains(candidate.lowercase(java.util.Locale.ROOT))) {
                return candidate
            }
            counter++
        }
        return "${baseName}_${System.currentTimeMillis()}.$ext"
    }

    private fun queryDocumentDisplayName(docUri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun resolveLocalFilePathFromSafTree(
        parentDocId: String,
        fileName: String,
        rootDocId: String = parentDocId,
        relativeSubPath: String = ""
    ): String? {
        val direct = resolveSingleDocIdFilePath(parentDocId, fileName)
        if (direct != null) return direct
        if (rootDocId != parentDocId && relativeSubPath.isNotBlank()) {
            return resolveSingleDocIdFilePath(rootDocId, "$relativeSubPath${File.separator}$fileName")
        }
        return null
    }

    private fun resolveSingleDocIdFilePath(docId: String, childRelativePath: String): String? {
        val colonIdx = docId.indexOf(':')
        if (colonIdx <= 0) return null
        val volumeId = docId.substring(0, colonIdx)
        val relativePath = docId.substring(colonIdx + 1).trimStart('/')

        val baseDir: File? = if (volumeId.equals("primary", ignoreCase = true)) {
            @Suppress("DEPRECATION")
            Environment.getExternalStorageDirectory()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
                storageManager?.storageVolumes?.firstOrNull { vol ->
                    vol.uuid?.equals(volumeId, ignoreCase = true) == true
                }?.directory
            }.getOrNull()
        } else {
            null
        }
        if (baseDir == null) return null
        val folder = if (relativePath.isBlank()) baseDir else File(baseDir, relativePath)
        return File(folder, childRelativePath).absolutePath
    }

    private fun resolveLocalAvatarFile(): File? {
        val f = File(File(context.filesDir, "profile"), "user_avatar_thumb.jpg")
        return f.takeIf { it.exists() && it.length() > 0L }
    }

    fun updateLocalProfile(profile: UserProfile) {
        localUserProfile = profile
        val resolvedName = profile.displayName.trim().ifBlank { _state.value.deviceName }
        val localAvatarUrl = resolveLocalAvatarFile()?.let { Uri.fromFile(it).toString() }
        _state.update { st ->
            val updatedMembers = if (st.isActive) {
                st.members.map { m ->
                    if (m.ipAddress == st.localIp || m.id == "host_${st.localIp}" || m.id == "peer_${st.localIp}") {
                        val nextName = if (m.isHost) "$resolvedName ${currentStrings().lanHostSuffix}" else resolvedName
                        m.copy(
                            name = nextName,
                            deviceId = profile.deviceId,
                            avatarUrl = localAvatarUrl
                        )
                    } else {
                        m
                    }
                }
            } else {
                st.members
            }
            st.copy(
                deviceName = resolvedName,
                members = updatedMembers
            )
        }
    }

    fun setDiscoveryActive(active: Boolean) {
        isDiscoveryRequested = active
        if (active) {
            ensureLanSocketServerRunning()
            startDiscoveryJobs()
        } else {
            udpBroadcastJob?.cancel()
            udpBroadcastJob = null
            udpListenerJob?.cancel()
            udpListenerJob = null
            httpFallbackScanJob?.cancel()
            httpFallbackScanJob = null
            if (!_state.value.isActive) {
                serverJob?.cancel()
                serverJob = null
                val oldServer = serverSocket
                serverSocket = null
                if (oldServer != null) {
                    scope.launch(Dispatchers.IO) {
                        runCatching { oldServer.close() }
                    }
                }
            }
        }
    }

    fun setLanSheetOpen(open: Boolean) {
        isLanSheetCurrentlyOpen = open
        if (open && isDiscoveryRequested) {
            startHttpFallbackScanLoop()
        } else if (!open) {
            httpFallbackScanJob?.cancel()
            httpFallbackScanJob = null
        }
    }

    fun stopAllDiscovery() {
        isLanSheetCurrentlyOpen = false
        setDiscoveryActive(false)
    }

    fun buildBeaconPayloadJson(stateSnapshot: LanSessionState = _state.value): JSONObject {
        val profile = localUserProfile
        val isHosting = stateSnapshot.mode == LanSessionMode.HOSTING
        val effectiveRoomCode = if (isHosting && stateSnapshot.roomVisibility == LanRoomVisibility.OPEN) {
            stateSnapshot.roomCode
        } else {
            ""
        }
        val activeTrack = if (isHosting) {
            stateSnapshot.sharedQueueEntries.getOrNull(stateSnapshot.currentIndex)?.track
        } else {
            null
        }
        return JSONObject().apply {
            put("magic", "DENTARUNE_BEACON_V1")
            put("deviceId", profile.deviceId)
            put("displayName", profile.displayName.ifBlank { stateSnapshot.deviceName })
            put("ipAddress", stateSnapshot.localIp)
            put("httpPort", DEFAULT_PORT)
            put("hasAvatar", resolveLocalAvatarFile() != null)
            put("isHostingRoom", isHosting)
            put("roomVisibility", stateSnapshot.roomVisibility.name)
            put("roomCode", effectiveRoomCode)
            put("memberCount", if (isHosting) stateSnapshot.members.size.coerceAtLeast(1) else 0)
            put("currentTrackTitle", activeTrack?.displayTitle ?: "")
            put("currentTrackArtist", activeTrack?.displayArtist ?: "")
        }
    }

    fun parseBeaconJsonToPeer(
        obj: JSONObject,
        sourceIp: String,
        nowMs: Long = System.currentTimeMillis()
    ): LanDiscoveredPeerOrRoom? {
        if (obj.optString("magic", "") != "DENTARUNE_BEACON_V1") return null
        val deviceId = obj.optString("deviceId", "").trim()
        if (deviceId.isBlank()) return null
        val selfDeviceId = localUserProfile.deviceId
        if (selfDeviceId.isNotBlank() && deviceId.equals(selfDeviceId, ignoreCase = true)) {
            return null
        }
        val ip = sourceIp.takeIf { it.isNotBlank() && it != "0.0.0.0" }
            ?: obj.optString("ipAddress", "").trim()
        if (ip.isBlank()) return null
        val isHosting = obj.optBoolean("isHostingRoom", false)
        val visibility = runCatching {
            LanRoomVisibility.valueOf(obj.optString("roomVisibility", LanRoomVisibility.OPEN.name))
        }.getOrDefault(LanRoomVisibility.OPEN)
        val rawRoomCode = obj.optString("roomCode", "").trim()
        val roomCode = if (isHosting && visibility == LanRoomVisibility.OPEN) rawRoomCode else ""
        return LanDiscoveredPeerOrRoom(
            deviceId = deviceId,
            displayName = obj.optString("displayName", "").ifBlank { ip },
            ipAddress = ip,
            httpPort = obj.optInt("httpPort", DEFAULT_PORT),
            hasAvatar = obj.optBoolean("hasAvatar", false),
            isHostingRoom = isHosting,
            roomVisibility = visibility,
            roomCode = roomCode,
            memberCount = obj.optInt("memberCount", if (isHosting) 1 else 0),
            currentTrackTitle = obj.optString("currentTrackTitle", ""),
            currentTrackArtist = obj.optString("currentTrackArtist", ""),
            lastSeenMs = nowMs
        )
    }

    private fun recordDiscoveredPeer(peer: LanDiscoveredPeerOrRoom) {
        discoveredPeersMap[peer.deviceId] = peer
        publishDiscoveredPeers(System.currentTimeMillis())
    }

    private fun publishDiscoveredPeers(nowMs: Long) {
        discoveredPeersMap.entries.removeIf { (_, value) ->
            nowMs - value.lastSeenMs > PEER_STALE_TIMEOUT_MS
        }
        val sorted = discoveredPeersMap.values
            .sortedWith(
                compareByDescending<LanDiscoveredPeerOrRoom> { it.isHostingRoom }
                    .thenBy { it.displayName.lowercase(java.util.Locale.ROOT) }
            )
        _discoveredPeers.value = sorted
    }

    private fun resolveBroadcastAddresses(): List<InetAddress> {
        val out = LinkedHashSet<InetAddress>()
        runCatching { out.add(InetAddress.getByName("255.255.255.255")) }
        runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces != null && ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (iface.isLoopback || !iface.isUp) continue
                iface.interfaceAddresses.forEach { ifAddr ->
                    val bcast = ifAddr.broadcast
                    if (bcast is Inet4Address) {
                        out.add(bcast)
                    }
                }
            }
        }
        return out.toList()
    }

    private fun startDiscoveryJobs() {
        if (udpBroadcastJob?.isActive != true) {
            udpBroadcastJob = scope.launch(Dispatchers.IO) {
                var socket: DatagramSocket? = null
                try {
                    socket = DatagramSocket().apply {
                        broadcast = true
                        reuseAddress = true
                    }
                    while (isActive && isDiscoveryRequested) {
                        runCatching {
                            val bytes = buildBeaconPayloadJson().toString().toByteArray(Charsets.UTF_8)
                            resolveBroadcastAddresses().forEach { addr ->
                                runCatching {
                                    val packet = DatagramPacket(bytes, bytes.size, addr, DISCOVERY_UDP_PORT)
                                    socket.send(packet)
                                }
                            }
                            publishDiscoveredPeers(System.currentTimeMillis())
                        }.onFailure { err ->
                            if (err is CancellationException) throw err
                        }
                        delay(BEACON_INTERVAL_MS)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                } finally {
                    runCatching { socket?.close() }
                }
            }
        }

        if (udpListenerJob?.isActive != true) {
            udpListenerJob = scope.launch(Dispatchers.IO) {
                var socket: DatagramSocket? = null
                try {
                    socket = DatagramSocket(null).apply {
                        reuseAddress = true
                        soTimeout = 3000
                        bind(InetSocketAddress(DISCOVERY_UDP_PORT))
                    }
                    val buf = ByteArray(4096)
                    val packet = DatagramPacket(buf, buf.size)
                    while (isActive && isDiscoveryRequested) {
                        runCatching {
                            packet.length = buf.size
                            socket.receive(packet)
                            val raw = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                            val senderIp = packet.address?.hostAddress ?: ""
                            val json = JSONObject(raw)
                            val parsed = parseBeaconJsonToPeer(json, senderIp)
                            if (parsed != null) {
                                recordDiscoveredPeer(parsed)
                            }
                        }.onFailure { err ->
                            if (err is CancellationException) throw err
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                } finally {
                    runCatching { socket?.close() }
                }
            }
        }

        if (isLanSheetCurrentlyOpen) {
            startHttpFallbackScanLoop()
        }
    }

    private fun startHttpFallbackScanLoop() {
        if (httpFallbackScanJob?.isActive == true) return
        httpFallbackScanJob = scope.launch(Dispatchers.IO) {
            while (isActive && isDiscoveryRequested && isLanSheetCurrentlyOpen) {
                runCatching {
                    val myIp = _state.value.localIp
                    val parts = myIp.split('.')
                    if (parts.size == 4 && myIp != "127.0.0.1") {
                        val prefix = "${parts[0]}.${parts[1]}.${parts[2]}"
                        val selfLastOctet = parts[3].toIntOrNull() ?: -1
                        val semaphore = kotlinx.coroutines.sync.Semaphore(16)
                        kotlinx.coroutines.coroutineScope {
                            for (hostOctet in 1..254) {
                                if (hostOctet == selfLastOctet) continue
                                if (!isActive || !isDiscoveryRequested || !isLanSheetCurrentlyOpen) break
                                launch(Dispatchers.IO) {
                                    semaphore.acquire()
                                    try {
                                        if (!isActive || !isDiscoveryRequested || !isLanSheetCurrentlyOpen) return@launch
                                        val candidateIp = "$prefix.$hostOctet"
                                        probeHttpBeacon(candidateIp, DEFAULT_PORT)
                                    } finally {
                                        semaphore.release()
                                    }
                                }
                            }
                        }
                    }
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                }
                delay(8_000L)
            }
        }
    }

    private fun probeHttpBeacon(candidateIp: String, port: Int) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL("http://$candidateIp:$port/lan-beacon")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 280
                readTimeout = 450
            }
            if (conn.responseCode == 200) {
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(body)
                val parsed = parseBeaconJsonToPeer(json, candidateIp)
                if (parsed != null) {
                    recordDiscoveredPeer(parsed)
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    suspend fun requestFriendJoinRoom(peer: LanDiscoveredPeerOrRoom): LanFriendJoinResult =
        withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                val url = URL("http://${peer.ipAddress}:${peer.httpPort}/lan-friend-join")
                val profile = localUserProfile
                val bodyBytes = JSONObject().apply {
                    put("deviceId", profile.deviceId)
                    put("displayName", profile.displayName)
                }.toString().toByteArray(Charsets.UTF_8)

                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 3000
                    readTimeout = 4000
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setFixedLengthStreamingMode(bodyBytes.size)
                }
                conn.outputStream.use { os ->
                    os.write(bodyBytes)
                    os.flush()
                }
                val code = conn.responseCode
                val respText = runCatching {
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
                if (code == 200) {
                    val json = JSONObject(respText)
                    val roomCode = json.optString("roomCode", "")
                    val hostIp = json.optString("hostIp", "").ifBlank { peer.ipAddress }
                    if (roomCode.isNotBlank()) {
                        LanFriendJoinResult.Approved(roomCode = roomCode, hostIp = hostIp)
                    } else {
                        LanFriendJoinResult.Failed("empty_room_code")
                    }
                } else if (code == 403) {
                    LanFriendJoinResult.Denied("private_room")
                } else {
                    LanFriendJoinResult.Failed("http_$code")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                LanFriendJoinResult.Failed(e.message ?: "error")
            } finally {
                runCatching { conn?.disconnect() }
            }
        }

    suspend fun sendLanInviteToPeer(
        peer: LanDiscoveredPeerOrRoom,
        roomCode: String
    ): Boolean = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val profile = localUserProfile
            val st = _state.value
            val bodyBytes = JSONObject().apply {
                put("senderName", profile.displayName.ifBlank { st.deviceName })
                put("senderDeviceId", profile.deviceId)
                put("senderIp", st.localIp)
                put("roomCode", roomCode)
                put("hostIp", st.localIp)
                put("roomVisibility", st.roomVisibility.name)
                put("senderHasAvatar", resolveLocalAvatarFile() != null)
            }.toString().toByteArray(Charsets.UTF_8)

            val url = URL("http://${peer.ipAddress}:${peer.httpPort}/lan-invite")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 3000
                readTimeout = 4000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setFixedLengthStreamingMode(bodyBytes.size)
            }
            conn.outputStream.use { os ->
                os.write(bodyBytes)
                os.flush()
            }
            conn.responseCode == 200
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            false
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun drainHttpHeaders(input: InputStream) {
        while (true) {
            val headerLine = readAsciiLineFromStream(input) ?: break
            if (headerLine.isEmpty()) break
        }
    }

    private fun readHttpRequestBody(input: InputStream): String {
        var contentLength = 0
        while (true) {
            val headerLine = readAsciiLineFromStream(input) ?: break
            if (headerLine.isEmpty()) break
            if (headerLine.startsWith("Content-Length:", ignoreCase = true)) {
                contentLength = headerLine.substringAfter(":").trim().toIntOrNull()?.coerceIn(0, 65536) ?: 0
            }
        }
        if (contentLength <= 0) return ""
        val buf = ByteArray(contentLength)
        var offset = 0
        while (offset < contentLength) {
            val read = input.read(buf, offset, contentLength - offset)
            if (read <= 0) break
            offset += read
        }
        return String(buf, 0, offset, Charsets.UTF_8)
    }

    private fun writeJsonHttpResponse(out: OutputStream, statusCode: Int, statusText: String, bodyBytes: ByteArray) {
        val headers = buildString {
            append("HTTP/1.1 $statusCode $statusText\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(headers.toByteArray(Charsets.UTF_8))
        if (bodyBytes.isNotEmpty()) {
            out.write(bodyBytes)
        }
        out.flush()
    }
}
