package com.dentarune.player.lan

import android.content.Context
import android.net.Uri
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.TimedLyric
import com.dentarune.player.ui.glow.ExtractedGlowColors
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class CastReceiverDevice(
    val receiverId: String,
    val receiverName: String,
    val platform: String,
    val ipAddress: String,
    val httpPort: Int = LanCastManager.CAST_RECEIVER_HTTP_PORT,
    val requiresCode: Boolean = true,
    val isTrusted: Boolean = false,
    val lastSeenMs: Long = System.currentTimeMillis()
)

data class CastPlaybackSnapshot(
    val sessionId: String,
    val trackId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val positionMs: Long,
    val isPlaying: Boolean,
    val castVolume: Float,
    val trackStreamUrl: String,
    val artworkUrl: String,
    val lyricsUrl: String,
    val nextTrackId: Long? = null,
    val nextTrackStreamUrl: String? = null,
    val queueVersion: Long = 0L,
    val timestampMs: Long = System.currentTimeMillis()
)

data class CastSessionState(
    val isActive: Boolean = false,
    val sessionId: String = "",
    val connectedReceiver: CastReceiverDevice? = null,
    val isConnecting: Boolean = false,
    val castVolume: Float = 1.0f,
    val receiverPositionMs: Long = 0L,
    val receiverIsBuffering: Boolean = false,
    val localHttpPort: Int = LanCastManager.CAST_HOST_HTTP_PORT,
    val errorMessage: String? = null
)

class LanCastManager(
    private val context: Context,
    private val httpClient: OkHttpClient = defaultCastHttpClient(),
    private val trackProvider: (Long) -> AudioTrack? = { null },
    private val nextTrackProvider: () -> AudioTrack? = { null },
    private val lyricsProvider: (Long) -> List<TimedLyric> = { emptyList() },
    private val glowColorsProvider: () -> ExtractedGlowColors = { ExtractedGlowColors() },
    private val onSessionActivated: (CastReceiverDevice) -> Unit = {},
    private val onSessionTerminated: () -> Unit = {},
    private val onReceiverCommand: (command: String, positionMs: Long?) -> Unit = { _, _ -> }
) {
    companion object {
        const val CAST_UDP_DISCOVERY_PORT = 43992
        const val CAST_RECEIVER_HTTP_PORT = 43993
        const val CAST_HOST_HTTP_PORT = 43994
        const val BEACON_HEADER = "DENTARUNE_CAST_RECEIVER"
        const val DISCOVER_PROBE_HEADER = "DENTARUNE_CAST_DISCOVER"
        private const val PREFS_NAME = "dentarune_cast_prefs_v1"
        private const val KEY_TRUSTED_RECEIVERS = "trusted_cast_receivers_json"
        private const val KEY_HOST_AUTH_TOKEN = "host_cast_auth_token"

        private fun defaultCastHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .writeTimeout(6, TimeUnit.SECONDS)
                .build()
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val _sessionState = MutableStateFlow(CastSessionState())
    val sessionState: StateFlow<CastSessionState> = _sessionState.asStateFlow()

    private val _discoveredReceivers = MutableStateFlow<List<CastReceiverDevice>>(emptyList())
    val discoveredReceivers: StateFlow<List<CastReceiverDevice>> = _discoveredReceivers.asStateFlow()

    private val receiverMap = ConcurrentHashMap<String, CastReceiverDevice>()
    private val trustedReceiverIds = ConcurrentHashMap.newKeySet<String>()

    private var udpListenerJob: Job? = null
    private var udpProbeJob: Job? = null
    private var stateSyncLoopJob: Job? = null
    private var httpServerJob: Job? = null
    private var httpServerSocket: ServerSocket? = null
    @Volatile
    private var udpDiscoverySocket: DatagramSocket? = null
    @Volatile
    private var activeAuthToken: String = loadOrCreateHostAuthToken()
    @Volatile
    private var latestSnapshot: CastPlaybackSnapshot? = null
    private val queueVersionCounter = AtomicLong(1L)

    init {
        loadTrustedReceivers()
    }

    private fun loadOrCreateHostAuthToken(): String {
        val existing = prefs.getString(KEY_HOST_AUTH_TOKEN, null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_HOST_AUTH_TOKEN, created).apply()
        return created
    }

    private fun loadTrustedReceivers() {
        val raw = prefs.getString(KEY_TRUSTED_RECEIVERS, null) ?: return
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val id = arr.optString(i).trim()
                if (id.isNotEmpty()) {
                    trustedReceiverIds.add(id)
                }
            }
        }
    }

    private fun saveTrustedReceivers() {
        val arr = JSONArray()
        trustedReceiverIds.forEach { arr.put(it) }
        prefs.edit().putString(KEY_TRUSTED_RECEIVERS, arr.toString()).apply()
    }

    fun markReceiverTrusted(receiverId: String) {
        if (receiverId.isBlank()) return
        trustedReceiverIds.add(receiverId)
        saveTrustedReceivers()
        receiverMap[receiverId]?.let { existing ->
            receiverMap[receiverId] = existing.copy(isTrusted = true)
            publishDiscoveredReceivers()
        }
    }

    fun isReceiverTrusted(receiverId: String): Boolean {
        return receiverId.isNotBlank() && trustedReceiverIds.contains(receiverId)
    }

    fun canOneClickCast(receiver: CastReceiverDevice): Boolean {
        return receiver.isTrusted || isReceiverTrusted(receiver.receiverId) || !receiver.requiresCode
    }

    fun startDiscovery() {
        if (udpListenerJob?.isActive == true) {
            sendUdpDiscoveryProbe()
            return
        }
        udpListenerJob = scope.launch {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 2_500
                    bind(InetSocketAddress(CAST_UDP_DISCOVERY_PORT))
                }
                udpDiscoverySocket = socket
                val buffer = ByteArray(4096)
                while (isActive) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(packet)
                        val payload = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                        val senderIp = packet.address?.hostAddress.orEmpty()
                        handleIncomingUdpPayload(payload, senderIp)
                    } catch (ce: kotlinx.coroutines.CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                    }
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Exception) {
            } finally {
                udpDiscoverySocket = null
                runCatching { socket?.close() }
            }
        }
        udpProbeJob?.cancel()
        udpProbeJob = scope.launch {
            while (isActive) {
                sendUdpDiscoveryProbe()
                pruneStaleReceivers()
                delay(4_000L)
            }
        }
    }

    fun refreshDiscovery() {
        startDiscovery()
        sendUdpDiscoveryProbe()
    }

    private fun sendUdpDiscoveryProbe() {
        scope.launch {
            runCatching {
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    val probeJson = JSONObject()
                        .put("type", DISCOVER_PROBE_HEADER)
                        .put("timestampMs", System.currentTimeMillis())
                        .toString()
                    val bytes = probeJson.toByteArray(Charsets.UTF_8)
                    val packet = DatagramPacket(
                        bytes,
                        bytes.size,
                        InetAddress.getByName("255.255.255.255"),
                        CAST_UDP_DISCOVERY_PORT
                    )
                    socket.send(packet)
                }
            }
        }
    }

    internal fun handleIncomingUdpPayload(payload: String, fallbackIp: String) {
        if (!payload.contains(BEACON_HEADER)) return
        runCatching {
            val jsonStart = payload.indexOf('{')
            if (jsonStart < 0) return
            val obj = JSONObject(payload.substring(jsonStart))
            val receiver = parseReceiverFromJson(obj, fallbackIp) ?: return
            registerDiscoveredReceiver(receiver)
        }
    }

    fun registerDiscoveredReceiver(receiver: CastReceiverDevice) {
        val enriched = receiver.copy(
            isTrusted = receiver.isTrusted || isReceiverTrusted(receiver.receiverId),
            lastSeenMs = System.currentTimeMillis()
        )
        receiverMap[enriched.receiverId] = enriched
        publishDiscoveredReceivers()
    }

    private fun pruneStaleReceivers() {
        val now = System.currentTimeMillis()
        val activeId = _sessionState.value.connectedReceiver?.receiverId
        val removed = receiverMap.entries.removeIf { (id, dev) ->
            id != activeId && (now - dev.lastSeenMs) > 30_000L
        }
        if (removed) {
            publishDiscoveredReceivers()
        }
    }

    private fun publishDiscoveredReceivers() {
        val sorted = receiverMap.values.sortedWith(
            compareByDescending<CastReceiverDevice> { it.isTrusted }
                .thenBy { it.receiverName.lowercase(java.util.Locale.ROOT) }
        )
        _discoveredReceivers.value = sorted
    }

    private fun parseReceiverFromJson(obj: JSONObject, fallbackIp: String): CastReceiverDevice? {
        val ip = obj.optString("ipAddress").trim().ifEmpty { fallbackIp }
        if (ip.isEmpty()) return null
        val receiverId = obj.optString("receiverId").trim().ifEmpty { "receiver_$ip" }
        val receiverName = obj.optString("receiverName").trim().ifEmpty { "Dentarune Cast ($ip)" }
        val platform = obj.optString("platform", "LINUX_PC").trim().ifEmpty { "LINUX_PC" }
        val httpPort = obj.optInt("httpPort", CAST_RECEIVER_HTTP_PORT).takeIf { it in 1..65535 } ?: CAST_RECEIVER_HTTP_PORT
        val requiresCode = obj.optBoolean("requiresCode", true)
        return CastReceiverDevice(
            receiverId = receiverId,
            receiverName = receiverName,
            platform = platform,
            ipAddress = ip,
            httpPort = httpPort,
            requiresCode = requiresCode,
            isTrusted = isReceiverTrusted(receiverId),
            lastSeenMs = System.currentTimeMillis()
        )
    }

    fun connectOneClick(
        receiver: CastReceiverDevice,
        hostDeviceId: String,
        hostName: String,
        onConnected: (CastReceiverDevice) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        scope.launch {
            _sessionState.update { it.copy(isConnecting = true, errorMessage = null) }
            val result = performPairRequest(
                receiver = receiver,
                hostDeviceId = hostDeviceId,
                hostName = hostName,
                pairCode = null
            )
            withContext(Dispatchers.Main) {
                result.onSuccess { pairedReceiver ->
                    onConnected(pairedReceiver)
                }.onFailure { err ->
                    val msg = err.message ?: "Connection failed"
                    _sessionState.update { it.copy(isConnecting = false, errorMessage = msg) }
                    onError(msg)
                }
            }
        }
    }

    fun connectByCode(
        rawCodeInput: String,
        hostDeviceId: String,
        hostName: String,
        onConnected: (CastReceiverDevice) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val cleaned = rawCodeInput.trim()
        if (cleaned.length < 4) {
            onError("Invalid code")
            return
        }
        scope.launch {
            _sessionState.update { it.copy(isConnecting = true, errorMessage = null) }
            val candidates = resolveCandidatesForCodeInput(cleaned)
            val pairPin = extractPinFromCodeInput(cleaned)
            var lastError: Throwable? = null
            var connectedDevice: CastReceiverDevice? = null

            for (candidate in candidates) {
                val res = performPairRequest(
                    receiver = candidate,
                    hostDeviceId = hostDeviceId,
                    hostName = hostName,
                    pairCode = pairPin
                )
                if (res.isSuccess) {
                    connectedDevice = res.getOrNull()
                    break
                } else {
                    lastError = res.exceptionOrNull()
                }
            }

            withContext(Dispatchers.Main) {
                if (connectedDevice != null) {
                    onConnected(connectedDevice)
                } else {
                    val msg = lastError?.message ?: "No matching TV or PC found for code"
                    _sessionState.update { it.copy(isConnecting = false, errorMessage = msg) }
                    onError(msg)
                }
            }
        }
    }

    private fun extractPinFromCodeInput(cleaned: String): String {
        if (cleaned.contains(':')) {
            return cleaned.substringAfterLast(':').trim()
        }
        if (cleaned.contains('-') && cleaned.length > 8) {
            return cleaned.substringAfterLast('-').trim()
        }
        return cleaned
    }

    private fun resolveCandidatesForCodeInput(cleaned: String): List<CastReceiverDevice> {

        if (cleaned.contains(':')) {
            val parts = cleaned.split(':').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size >= 2 && parts[0].count { it == '.' } == 3) {
                val ip = parts[0]
                val port = if (parts.size >= 3) parts[1].toIntOrNull() ?: CAST_RECEIVER_HTTP_PORT else CAST_RECEIVER_HTTP_PORT
                val infoReceiver = fetchCastInfoFromIp(ip, port) ?: CastReceiverDevice(
                    receiverId = "receiver_$ip",
                    receiverName = "Dentarune Receiver ($ip)",
                    platform = "LINUX_PC",
                    ipAddress = ip,
                    httpPort = port
                )
                return listOf(infoReceiver)
            }
        }

        val currentDiscovered = _discoveredReceivers.value
        if (currentDiscovered.isNotEmpty()) {
            return currentDiscovered
        }
        return emptyList()
    }

    private fun fetchCastInfoFromIp(ip: String, port: Int): CastReceiverDevice? {
        return runCatching {
            val req = Request.Builder()
                .url("http://$ip:$port/cast-info")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                parseReceiverFromJson(JSONObject(body), ip)
            }
        }.getOrNull()
    }

    private suspend fun performPairRequest(
        receiver: CastReceiverDevice,
        hostDeviceId: String,
        hostName: String,
        pairCode: String?
    ): Result<CastReceiverDevice> = withContext(Dispatchers.IO) {
        runCatching {
            ensureLocalHttpServerStarted()
            val localPort = _sessionState.value.localHttpPort
            val localIp = resolveLocalLanIpAddress()
            val payload = JSONObject().apply {
                put("hostDeviceId", hostDeviceId)
                put("hostName", hostName)
                put("hostIp", localIp)
                put("hostHttpPort", localPort)
                put("authToken", activeAuthToken)
                if (!pairCode.isNullOrBlank()) {
                    put("pairCode", pairCode)
                }
            }
            val url = "http://${receiver.ipAddress}:${receiver.httpPort}/cast-pair"
            val req = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errDetail = runCatching { JSONObject(bodyStr).optString("error") }.getOrNull()
                    throw IllegalStateException(errDetail?.takeIf { it.isNotBlank() } ?: "HTTP ${resp.code}")
                }
                val respJson = runCatching { JSONObject(bodyStr) }.getOrNull() ?: JSONObject()
                val updatedReceiver = parseReceiverFromJson(respJson, receiver.ipAddress)?.copy(
                    isTrusted = true
                ) ?: receiver.copy(isTrusted = true)
                markReceiverTrusted(updatedReceiver.receiverId)
                activateCastSessionInternal(updatedReceiver)
                updatedReceiver
            }
        }
    }

    fun activateCastSessionForReceiver(receiver: CastReceiverDevice) {
        activateCastSessionInternal(receiver)
    }

    private fun activateCastSessionInternal(receiver: CastReceiverDevice) {
        val newSessionId = UUID.randomUUID().toString()
        ensureLocalHttpServerStarted()
        _sessionState.update {
            it.copy(
                isActive = true,
                sessionId = newSessionId,
                connectedReceiver = receiver,
                isConnecting = false,
                errorMessage = null
            )
        }
        onSessionActivated(receiver)
        startPeriodicReceiverSync()
    }

    fun setCastVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _sessionState.update { it.copy(castVolume = clamped) }
        latestSnapshot?.let { snap ->
            pushPlaybackStateToReceiver(
                track = trackProvider(snap.trackId),
                positionMs = snap.positionMs,
                isPlaying = snap.isPlaying,
                incrementQueueVersion = false
            )
        }
    }

    fun pushPlaybackStateToReceiver(
        track: AudioTrack?,
        positionMs: Long,
        isPlaying: Boolean,
        incrementQueueVersion: Boolean = false
    ) {
        val state = _sessionState.value
        val receiver = state.connectedReceiver ?: return
        if (!state.isActive || track == null) return

        val queueVersion = if (incrementQueueVersion) {
            queueVersionCounter.incrementAndGet()
        } else {
            queueVersionCounter.get()
        }
        val localIp = resolveLocalLanIpAddress()
        val port = state.localHttpPort
        val baseUrl = "http://$localIp:$port"
        val nextTrack = nextTrackProvider()

        val snapshot = CastPlaybackSnapshot(
            sessionId = state.sessionId,
            trackId = track.id,
            title = track.displayTitle,
            artist = track.displayArtist,
            album = track.displayAlbum,
            durationMs = track.durationMs,
            positionMs = positionMs.coerceAtLeast(0L),
            isPlaying = isPlaying,
            castVolume = state.castVolume,
            trackStreamUrl = "$baseUrl/track/${track.id}",
            artworkUrl = "$baseUrl/artwork/${track.id}",
            lyricsUrl = "$baseUrl/lyrics/${track.id}",
            nextTrackId = nextTrack?.id,
            nextTrackStreamUrl = nextTrack?.let { "$baseUrl/track/${it.id}" },
            queueVersion = queueVersion,
            timestampMs = System.currentTimeMillis()
        )
        latestSnapshot = snapshot

        scope.launch {
            sendCastStateHttp(receiver, snapshot)
        }
    }

    private fun startPeriodicReceiverSync() {
        stateSyncLoopJob?.cancel()
        stateSyncLoopJob = scope.launch {
            while (isActive && _sessionState.value.isActive) {
                val receiver = _sessionState.value.connectedReceiver ?: break
                val snap = latestSnapshot
                if (snap != null) {
                    sendCastStateHttp(receiver, snap)
                }
                delay(1_000L)
            }
        }
    }

    private fun sendCastStateHttp(receiver: CastReceiverDevice, snapshot: CastPlaybackSnapshot) {
        runCatching {
            val payload = JSONObject().apply {
                put("sessionId", snapshot.sessionId)
                put("authToken", activeAuthToken)
                put("trackId", snapshot.trackId)
                put("title", snapshot.title)
                put("artist", snapshot.artist)
                put("album", snapshot.album)
                put("durationMs", snapshot.durationMs)
                put("positionMs", snapshot.positionMs)
                put("isPlaying", snapshot.isPlaying)
                put("castVolume", snapshot.castVolume.toDouble())
                put("trackStreamUrl", snapshot.trackStreamUrl)
                put("artworkUrl", snapshot.artworkUrl)
                put("lyricsUrl", snapshot.lyricsUrl)
                if (snapshot.nextTrackId != null) {
                    put("nextTrackId", snapshot.nextTrackId)
                    put("nextTrackStreamUrl", snapshot.nextTrackStreamUrl)
                }
                put("queueVersion", snapshot.queueVersion)
                put("timestampMs", snapshot.timestampMs)
            }
            val url = "http://${receiver.ipAddress}:${receiver.httpPort}/cast-state"
            val req = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val bodyStr = resp.body?.string().orEmpty()
                    if (bodyStr.isNotBlank()) {
                        val json = JSONObject(bodyStr)
                        val recPos = json.optLong("positionMs", snapshot.positionMs)
                        val buffering = json.optBoolean("isBuffering", false)
                        _sessionState.update {
                            it.copy(
                                receiverPositionMs = recPos.coerceAtLeast(0L),
                                receiverIsBuffering = buffering
                            )
                        }
                    }
                }
            }
        }
    }

    fun stopCastSession() {
        val prevReceiver = _sessionState.value.connectedReceiver
        val prevSessionId = _sessionState.value.sessionId
        stateSyncLoopJob?.cancel()
        stateSyncLoopJob = null
        latestSnapshot = null

        val wasActive = _sessionState.value.isActive
        _sessionState.update {
            it.copy(
                isActive = false,
                sessionId = "",
                connectedReceiver = null,
                isConnecting = false,
                receiverPositionMs = 0L,
                receiverIsBuffering = false,
                errorMessage = null
            )
        }

        if (prevReceiver != null && prevSessionId.isNotBlank()) {
            scope.launch {
                runCatching {
                    val payload = JSONObject()
                        .put("sessionId", prevSessionId)
                        .put("command", "DISCONNECT")
                        .put("authToken", activeAuthToken)
                    val req = Request.Builder()
                        .url("http://${prevReceiver.ipAddress}:${prevReceiver.httpPort}/cast-command")
                        .post(payload.toString().toRequestBody(jsonMediaType))
                        .build()
                    httpClient.newCall(req).execute().close()
                }
            }
        }

        httpServerJob?.cancel()
        httpServerJob = null
        runCatching { httpServerSocket?.close() }
        httpServerSocket = null

        if (wasActive) {
            onSessionTerminated()
        }
    }

    @Synchronized
    private fun ensureLocalHttpServerStarted() {
        if (httpServerJob?.isActive == true && httpServerSocket?.isClosed == false) return
        httpServerJob?.cancel()
        runCatching { httpServerSocket?.close() }
        val socket = runCatching {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(CAST_HOST_HTTP_PORT))
            }
        }.getOrElse {
            ServerSocket(0).apply { reuseAddress = true }
        }
        httpServerSocket = socket
        _sessionState.update { it.copy(localHttpPort = socket.localPort) }
        httpServerJob = scope.launch {
            runCatching {
                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch {
                        handleHttpClientSocket(client)
                    }
                }
            }
        }
    }

    private fun readHttpLine(input: java.io.InputStream, maxBytes: Int = 16384): String? {
        val baos = java.io.ByteArrayOutputStream(256)
        var any = false
        while (baos.size() < maxBytes) {
            val b = input.read()
            if (b == -1) return if (any) baos.toString(Charsets.UTF_8.name()).trimEnd('\r') else null
            any = true
            if (b == '\n'.code) break
            baos.write(b)
        }
        return baos.toString(Charsets.UTF_8.name()).trimEnd('\r')
    }

    private fun handleHttpClientSocket(socket: Socket) {
        socket.use { client ->
            client.soTimeout = 10_000
            val rawInput = client.getInputStream()
            val requestLine = readHttpLine(rawInput) ?: return
            val parts = requestLine.split(' ')
            if (parts.size < 2) return
            val method = parts[0].uppercase(java.util.Locale.ROOT)
            val rawTarget = parts[1]
            val path = rawTarget.substringBefore('?')

            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readHttpLine(rawInput) ?: break
                if (line.isBlank()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase(java.util.Locale.ROOT)] = line.substring(colon + 1).trim()
                }
            }

            val out = BufferedOutputStream(client.getOutputStream())
            when {
                path == "/qr-connect" || path == "/qr-connect/" || path == "/connect" || path == "/connect/" -> {
                    val htmlBytes = buildQrConnectRedirectHtml(rawTarget).toByteArray(Charsets.UTF_8)
                    writeSimpleResponse(
                        out = out,
                        code = 200,
                        status = "OK",
                        contentType = "text/html; charset=utf-8",
                        body = if (method == "HEAD") ByteArray(0) else htmlBytes
                    )
                }
                path == "/cast-receiver-event" -> {
                    val contentLen = if (method == "POST") {
                        headers["content-length"]?.toIntOrNull()?.coerceIn(0, 65536) ?: 0
                    } else {
                        0
                    }
                    val bodyBytes = ByteArray(contentLen)
                    var readTotal = 0
                    while (readTotal < contentLen) {
                        val r = rawInput.read(bodyBytes, readTotal, contentLen - readTotal)
                        if (r <= 0) break
                        readTotal += r
                    }
                    val bodyStr = String(bodyBytes, 0, readTotal, Charsets.UTF_8)
                    val reqJson = runCatching { JSONObject(bodyStr) }.getOrNull() ?: JSONObject()
                    val command = reqJson.optString("command", "").trim().uppercase(java.util.Locale.ROOT)
                    val posMs = if (reqJson.has("positionMs")) reqJson.optLong("positionMs", 0L).coerceAtLeast(0L) else null
                    if (command.isNotEmpty()) {
                        scope.launch(Dispatchers.Main) {
                            onReceiverCommand(command, posMs)
                        }
                    }
                    val okBytes = JSONObject().put("status", "ok").toString().toByteArray(Charsets.UTF_8)
                    writeSimpleResponse(out, 200, "OK", "application/json; charset=utf-8", okBytes)
                }
                path.startsWith("/track/") -> {
                    val trackId = path.removePrefix("/track/").toLongOrNull()
                    if (trackId != null) {
                        serveTrackAudio(trackId, headers["range"], out)
                    } else {
                        writeSimpleResponse(out, 404, "Not Found", "text/plain", "Track not found".toByteArray())
                    }
                }
                path.startsWith("/artwork/") -> {
                    val trackId = path.removePrefix("/artwork/").toLongOrNull()
                    if (trackId != null) {
                        serveTrackArtwork(trackId, out)
                    } else {
                        writeSimpleResponse(out, 404, "Not Found", "text/plain", ByteArray(0))
                    }
                }
                path.startsWith("/lyrics/") -> {
                    val trackId = path.removePrefix("/lyrics/").toLongOrNull()
                    if (trackId != null) {
                        val jsonBytes = buildLyricsAndGlowPayloadJson(trackId).toString().toByteArray(Charsets.UTF_8)
                        writeSimpleResponse(out, 200, "OK", "application/json; charset=utf-8", jsonBytes)
                    } else {
                        writeSimpleResponse(out, 404, "Not Found", "application/json", "{}".toByteArray())
                    }
                }
                else -> {
                    writeSimpleResponse(out, 404, "Not Found", "text/plain", "Unknown endpoint".toByteArray())
                }
            }
        }
    }

    internal fun buildLyricsAndGlowPayloadJson(trackId: Long): JSONObject {
        val lyrics = lyricsProvider(trackId)
        val glow = glowColorsProvider()
        val linesArray = JSONArray()
        lyrics.forEach { line ->
            val wordsArray = JSONArray()
            line.words.orEmpty().forEach { w ->
                wordsArray.put(
                    JSONObject()
                        .put("text", w.text)
                        .put("startTimeMs", w.startMs)
                        .put("endTimeMs", w.endMs)
                )
            }
            linesArray.put(
                JSONObject()
                    .put("timestampMs", line.timeMs)
                    .put("endTimestampMs", line.endMs ?: line.endTimeMs ?: 0L)
                    .put("text", line.text)
                    .put("words", wordsArray)
            )
        }
        val glowObj = JSONObject()
            .put("primaryArgb", glow.primary.value.toLong())
            .put("secondaryArgb", glow.secondary.value.toLong())
            .put("accentArgb", glow.accent.value.toLong())
            .put("rawCoverArgb", glow.rawCoverColor.value.toLong())

        return JSONObject()
            .put("trackId", trackId)
            .put("hasWordTiming", lyrics.any { !it.words.isNullOrEmpty() })
            .put("lyrics", linesArray)
            .put("glowColors", glowObj)
    }

    private fun serveTrackAudio(trackId: Long, rangeHeader: String?, out: BufferedOutputStream) {
        val track = trackProvider(trackId)
        val file = track?.filePath?.takeIf { it.isNotBlank() }?.let { File(it) }
        val nextTrackId = nextTrackProvider()?.id
        if (file != null && file.exists() && file.isFile && file.length() > 0L) {
            val totalLen = file.length()
            val mimeType = resolveAudioMimeType(file.name)
            var startByte = 0L
            var endByte = (totalLen - 1L).coerceAtLeast(0L)
            var isPartial = false

            if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=")) {
                val spec = rangeHeader.removePrefix("bytes=").substringBefore(',')
                val startStr = spec.substringBefore('-').trim()
                val endStr = spec.substringAfter('-', "").trim()
                startByte = startStr.toLongOrNull()?.coerceIn(0L, endByte) ?: 0L
                if (endStr.isNotEmpty()) {
                    endByte = endStr.toLongOrNull()?.coerceIn(startByte, totalLen - 1L) ?: endByte
                }
                isPartial = true
            }

            val contentLen = (endByte - startByte + 1L).coerceAtLeast(0L)
            val statusLine = if (isPartial) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n"
            val headers = buildString {
                append(statusLine)
                append("Content-Type: $mimeType\r\n")
                append("Accept-Ranges: bytes\r\n")
                append("Content-Length: $contentLen\r\n")
                if (isPartial) {
                    append("Content-Range: bytes $startByte-$endByte/$totalLen\r\n")
                }
                if (nextTrackId != null) {
                    append("X-Next-Track-Id: $nextTrackId\r\n")
                }
                append("Connection: close\r\n\r\n")
            }
            out.write(headers.toByteArray(Charsets.UTF_8))
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(startByte)
                val buf = ByteArray(16 * 1024)
                var remaining = contentLen
                while (remaining > 0L) {
                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                    val read = raf.read(buf, 0, toRead)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                    remaining -= read
                }
            }
            out.flush()
            return
        }

        val uriStr = track?.contentUri
        if (!uriStr.isNullOrBlank()) {
            val uri = Uri.parse(uriStr)
            val afd = runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r") }.getOrNull()
            if (afd != null) {
                afd.use { descriptor ->
                    val totalLen = descriptor.length
                    if (totalLen > 0L) {
                        val mimeType = context.contentResolver.getType(uri) ?: "audio/mpeg"
                        val headers = buildString {
                            append("HTTP/1.1 200 OK\r\n")
                            append("Content-Type: $mimeType\r\n")
                            append("Content-Length: $totalLen\r\n")
                            if (nextTrackId != null) {
                                append("X-Next-Track-Id: $nextTrackId\r\n")
                            }
                            append("Connection: close\r\n\r\n")
                        }
                        out.write(headers.toByteArray(Charsets.UTF_8))
                        descriptor.createInputStream().use { input ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val r = input.read(buf)
                                if (r <= 0) break
                                out.write(buf, 0, r)
                            }
                        }
                        out.flush()
                        return
                    }
                }
            }
        }
        writeSimpleResponse(out, 404, "Not Found", "text/plain", ByteArray(0))
    }

    private fun serveTrackArtwork(trackId: Long, out: BufferedOutputStream) {
        val track = trackProvider(trackId)
        val artUri = track?.albumArtUri
        if (!artUri.isNullOrBlank()) {
            val bytes = runCatching {
                when {
                    artUri.startsWith("content://") || artUri.startsWith("file://") -> {
                        context.contentResolver.openInputStream(Uri.parse(artUri))?.use { it.readBytes() }
                    }
                    else -> {
                        val f = File(artUri)
                        if (f.exists()) FileInputStream(f).use { it.readBytes() } else null
                    }
                }
            }.getOrNull()
            if (bytes != null && bytes.isNotEmpty()) {
                writeSimpleResponse(out, 200, "OK", "image/jpeg", bytes)
                return
            }
        }
        writeSimpleResponse(out, 404, "Not Found", "text/plain", ByteArray(0))
    }

    private fun writeSimpleResponse(
        out: BufferedOutputStream,
        code: Int,
        status: String,
        contentType: String,
        body: ByteArray
    ) {
        val header = buildString {
            append("HTTP/1.1 $code $status\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(Charsets.UTF_8))
        if (body.isNotEmpty()) {
            out.write(body)
        }
        out.flush()
    }

    private fun resolveAudioMimeType(fileName: String): String {
        val lower = fileName.lowercase(java.util.Locale.ROOT)
        return when {
            lower.endsWith(".flac") -> "audio/flac"
            lower.endsWith(".wav") -> "audio/wav"
            lower.endsWith(".ogg") || lower.endsWith(".oga") -> "audio/ogg"
            lower.endsWith(".m4a") || lower.endsWith(".aac") -> "audio/mp4"
            lower.endsWith(".opus") -> "audio/opus"
            else -> "audio/mpeg"
        }
    }

    private fun resolveLocalLanIpAddress(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
            "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }

    fun release() {
        stopCastSession()
        udpListenerJob?.cancel()
        udpProbeJob?.cancel()
        httpServerJob?.cancel()
        runCatching { udpDiscoverySocket?.close() }
        udpDiscoverySocket = null
        runCatching { httpServerSocket?.close() }
        scope.cancel()
    }
}

internal fun buildQrConnectRedirectHtml(rawRequestTarget: String): String {
    val rawQuery = rawRequestTarget.substringAfter('?', "").substringBefore('#')
    val safeQuery = rawQuery
        .replace("\\", "%5C")
        .replace("\"", "%22")
        .replace("'", "%27")
        .replace("<", "%3C")
        .replace(">", "%3E")
    val deepLink = if (safeQuery.isNotEmpty()) {
        "dentarune://connect?$safeQuery"
    } else {
        "dentarune://connect"
    }
    val fallbackEncoded = runCatching {
        URLEncoder.encode(deepLink, "UTF-8")
    }.getOrDefault("dentarune%3A%2F%2Fconnect")
    val intentLink = if (safeQuery.isNotEmpty()) {
        "intent://connect?$safeQuery#Intent;scheme=dentarune;package=com.dentarune.player;S.browser_fallback_url=$fallbackEncoded;end"
    } else {
        "intent://connect#Intent;scheme=dentarune;package=com.dentarune.player;S.browser_fallback_url=$fallbackEncoded;end"
    }
    val htmlIntentHref = intentLink.replace("&", "&amp;")
    val htmlDeepHref = deepLink.replace("&", "&amp;")
    val jsIntentLiteral = JSONObject.quote(intentLink)
    val jsDeepLiteral = JSONObject.quote(deepLink)
    return buildString {
        append("<!DOCTYPE html><html><head><meta charset=\"utf-8\">")
        append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
        append("<title>Dentarune Connect</title>")
        append("<style>")
        append("body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;")
        append("background:#0A0B0F;color:#F5F7FA;font-family:-apple-system,BlinkMacSystemFont,Roboto,sans-serif;padding:24px;}")
        append(".card{max-width:360px;width:100%;background:#14151C;border:1px solid #2A2D3D;")
        append("border-radius:24px;padding:28px 22px;text-align:center;box-shadow:0 16px 40px rgba(0,0,0,0.45);}")
        append("h1{margin:0 0 10px;font-size:20px;font-weight:700;}")
        append("p{margin:0 0 22px;font-size:14px;line-height:1.45;color:#A7B0C0;}")
        append(".btn{display:block;width:100%;box-sizing:border-box;padding:14px 18px;border-radius:14px;")
        append("background:#7C4DFF;color:#FFFFFF;font-size:15px;font-weight:700;text-decoration:none;margin-bottom:10px;}")
        append(".btn.secondary{background:#1F2230;color:#DCE2EC;font-size:13px;font-weight:600;}")
        append("</style>")
        append("<script>")
        append("(function(){var i=").append(jsIntentLiteral).append(";var d=").append(jsDeepLiteral).append(";")
        append("try{window.location.replace(i);}catch(e){}")
        append("setTimeout(function(){try{window.location.href=d;}catch(e){}},350);")
        append("})();")
        append("</script></head><body>")
        append("<div class=\"card\">")
        append("<h1>Dentarune</h1>")
        append("<p>Opening the app to complete Quick Connect...</p>")
        append("<a class=\"btn\" href=\"").append(htmlIntentHref).append("\">Open in App</a>")
        append("<a class=\"btn secondary\" href=\"").append(htmlDeepHref).append("\">Direct Link</a>")
        append("</div></body></html>")
    }
}
