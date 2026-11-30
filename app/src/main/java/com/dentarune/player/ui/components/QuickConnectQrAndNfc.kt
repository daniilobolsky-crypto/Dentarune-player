package com.dentarune.player.ui.components

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.cardemulation.CardEmulation
import android.nfc.cardemulation.HostApduService
import android.nfc.tech.IsoDep
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Bundle
import android.widget.Toast
import com.dentarune.player.data.repository.AudioRepository
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.media.ExifInterface
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.theme.calculateWcagContrast
import java.net.Inet4Address
import java.net.NetworkInterface
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class QuickConnectMode(val wireValue: String) {
    FRIEND("friend"),
    LAN_ROOM("lan_room"),
    CAST("cast");

    companion object {
        fun fromWire(value: String?): QuickConnectMode? {
            return entries.firstOrNull { it.wireValue.equals(value?.trim(), ignoreCase = true) }
        }
    }
}

data class QuickConnectPayload(
    val mode: QuickConnectMode,
    val deviceOrReceiverId: String = "",
    val displayName: String = "",
    val ipAddress: String = "",
    val port: Int = 0,
    val code: String = "",
    val rawUri: String = ""
)

object QuickConnectUriCodec {
    const val SCHEME_PRIMARY = "dentarune"
    const val SCHEME_APP = "com.dentarune.player"
    const val SCHEME_INTENT = "intent"
    const val HOST_CONNECT = "connect"
    const val HTTP_QR_CONNECT_PATH = "/qr-connect"
    const val DEFAULT_HTTP_QR_PORT = 43990

    fun resolveLocalLanIpv4(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching ""
            val candidates = mutableListOf<String>()
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        if (ip.isNotBlank()) candidates.add(ip)
                    }
                }
            }
            candidates.firstOrNull {
                it.startsWith("192.168.") || it.startsWith("10.") || it.startsWith("172.")
            } ?: candidates.firstOrNull().orEmpty()
        }.getOrDefault("")
    }

    fun buildFriendUri(
        deviceId: String,
        displayName: String,
        localIp: String = resolveLocalLanIpv4(),
        port: Int = 43990,
        roomCode: String = ""
    ): String {
        val builder = Uri.Builder()
            .scheme(SCHEME_PRIMARY)
            .authority(HOST_CONNECT)
            .appendQueryParameter("mode", QuickConnectMode.FRIEND.wireValue)
            .appendQueryParameter("id", deviceId.trim().uppercase(Locale.ROOT))
            .appendQueryParameter("name", displayName.trim())
        if (localIp.isNotBlank()) {
            builder.appendQueryParameter("ip", localIp.trim())
            builder.appendQueryParameter("port", port.toString())
        }
        if (roomCode.isNotBlank()) {
            builder.appendQueryParameter("room", roomCode.trim().uppercase(Locale.ROOT))
        }
        return builder.build().toString()
    }

    fun buildLanRoomUri(
        roomCode: String,
        hostName: String,
        hostIp: String = resolveLocalLanIpv4(),
        port: Int = 43990
    ): String {
        val builder = Uri.Builder()
            .scheme(SCHEME_PRIMARY)
            .authority(HOST_CONNECT)
            .appendQueryParameter("mode", QuickConnectMode.LAN_ROOM.wireValue)
            .appendQueryParameter("code", roomCode.trim().uppercase(Locale.ROOT))
            .appendQueryParameter("name", hostName.trim())
        if (hostIp.isNotBlank()) {
            builder.appendQueryParameter("ip", hostIp.trim())
            builder.appendQueryParameter("port", port.toString())
        }
        return builder.build().toString()
    }

    fun buildCastUri(
        receiverId: String,
        receiverName: String,
        receiverIp: String = resolveLocalLanIpv4(),
        port: Int = 43993,
        pairCode: String = ""
    ): String {
        val builder = Uri.Builder()
            .scheme(SCHEME_PRIMARY)
            .authority(HOST_CONNECT)
            .appendQueryParameter("mode", QuickConnectMode.CAST.wireValue)
            .appendQueryParameter("id", receiverId.trim())
            .appendQueryParameter("name", receiverName.trim())
        if (receiverIp.isNotBlank()) {
            builder.appendQueryParameter("ip", receiverIp.trim())
            builder.appendQueryParameter("port", port.toString())
        }
        if (pairCode.isNotBlank()) {
            builder.appendQueryParameter("code", pairCode.trim().uppercase(Locale.ROOT))
        }
        return builder.build().toString()
    }

    fun buildCameraScannableQrUrl(
        deepLinkUri: String,
        localIp: String = resolveLocalLanIpv4(),
        httpPort: Int = DEFAULT_HTTP_QR_PORT
    ): String {
        val cleanIp = localIp.trim()
        val query = deepLinkUri.trim().substringAfter('?', "")
        if (cleanIp.isNotEmpty() && cleanIp != "127.0.0.1" && query.isNotEmpty()) {
            val safePort = httpPort.takeIf { it in 1..65535 } ?: DEFAULT_HTTP_QR_PORT
            return "http://$cleanIp:$safePort$HTTP_QR_CONNECT_PATH?$query"
        }
        return deepLinkUri
    }

    fun parseUriOrCode(
        rawInput: String,
        fallbackMode: QuickConnectMode = QuickConnectMode.FRIEND
    ): QuickConnectPayload? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return null

        if (trimmed.contains("://")) {
            val sanitizedForParse = if (trimmed.startsWith("$SCHEME_INTENT://", ignoreCase = true)) {
                trimmed.substringBefore('#')
            } else {
                trimmed
            }
            val uri = runCatching { Uri.parse(sanitizedForParse) }.getOrNull() ?: return null
            val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
            val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
            val path = uri.path.orEmpty().lowercase(Locale.ROOT)
            val isDirectConnect = (scheme == SCHEME_PRIMARY || scheme == SCHEME_APP || scheme == SCHEME_INTENT) &&
                host == HOST_CONNECT
            val isHttpQrConnect = (scheme == "http" || scheme == "https") &&
                (path == HTTP_QR_CONNECT_PATH || path.startsWith("$HTTP_QR_CONNECT_PATH/") || path == "/connect" || path.startsWith("/connect/") || host == HOST_CONNECT)
            if (isDirectConnect || isHttpQrConnect) {
                val mode = QuickConnectMode.fromWire(uri.getQueryParameter("mode")) ?: fallbackMode
                val id = uri.getQueryParameter("id")?.trim().orEmpty()
                val name = uri.getQueryParameter("name")?.trim().orEmpty()
                val ip = uri.getQueryParameter("ip")?.trim().orEmpty()
                    .ifBlank { if (isHttpQrConnect) host else "" }
                val port = uri.getQueryParameter("port")?.toIntOrNull()?.takeIf { it in 1..65535 } ?: when (mode) {
                    QuickConnectMode.CAST -> 43993
                    else -> 43990
                }
                val code = (uri.getQueryParameter("code") ?: uri.getQueryParameter("room"))
                    ?.trim()?.uppercase(Locale.ROOT).orEmpty()
                if (id.isBlank() && code.isBlank() && ip.isBlank()) return null
                return QuickConnectPayload(
                    mode = mode,
                    deviceOrReceiverId = id,
                    displayName = name,
                    ipAddress = ip,
                    port = port,
                    code = code,
                    rawUri = trimmed
                )
            }
        }

        val upper = trimmed.uppercase(Locale.ROOT)
        if (upper.startsWith("DR-") && upper.length >= 5) {
            return QuickConnectPayload(
                mode = QuickConnectMode.FRIEND,
                deviceOrReceiverId = upper,
                displayName = upper,
                rawUri = trimmed
            )
        }

        if (trimmed.length >= 4 && trimmed.length <= 64 && !trimmed.contains(" ")) {
            return when (fallbackMode) {
                QuickConnectMode.FRIEND -> QuickConnectPayload(
                    mode = QuickConnectMode.FRIEND,
                    deviceOrReceiverId = upper,
                    displayName = upper,
                    rawUri = trimmed
                )
                QuickConnectMode.LAN_ROOM -> QuickConnectPayload(
                    mode = QuickConnectMode.LAN_ROOM,
                    code = trimmed,
                    rawUri = trimmed
                )
                QuickConnectMode.CAST -> QuickConnectPayload(
                    mode = QuickConnectMode.CAST,
                    code = trimmed,
                    rawUri = trimmed
                )
            }
        }
        return null
    }
}

class QrBitMatrix(
    val size: Int,
    private val modules: Array<BooleanArray>
) {
    fun get(x: Int, y: Int): Boolean {
        if (x !in 0 until size || y !in 0 until size) return false
        return modules[y][x]
    }
}

object QrCodeBitMatrixGenerator {

    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val numBlocksGroup1: Int,
        val dataCodewordsGroup1: Int,
        val numBlocksGroup2: Int = 0,
        val dataCodewordsGroup2: Int = 0,
        val alignmentCenters: IntArray = intArrayOf()
    ) {
        val totalDataCodewords: Int
            get() = numBlocksGroup1 * dataCodewordsGroup1 + numBlocksGroup2 * dataCodewordsGroup2
    }

    private val VERSION_SPECS = arrayOf(
        VersionSpec(1, 26, 7, 1, 19),
        VersionSpec(2, 44, 10, 1, 34, alignmentCenters = intArrayOf(6, 18)),
        VersionSpec(3, 70, 15, 1, 55, alignmentCenters = intArrayOf(6, 22)),
        VersionSpec(4, 100, 20, 1, 80, alignmentCenters = intArrayOf(6, 26)),
        VersionSpec(5, 134, 26, 1, 108, alignmentCenters = intArrayOf(6, 30)),
        VersionSpec(6, 172, 18, 2, 68, alignmentCenters = intArrayOf(6, 34)),
        VersionSpec(7, 196, 20, 2, 78, alignmentCenters = intArrayOf(6, 22, 38)),
        VersionSpec(8, 242, 24, 2, 97, alignmentCenters = intArrayOf(6, 24, 42)),
        VersionSpec(9, 292, 30, 2, 116, alignmentCenters = intArrayOf(6, 26, 46)),
        VersionSpec(10, 346, 18, 2, 68, 2, 69, alignmentCenters = intArrayOf(6, 28, 50))
    )

    fun encode(content: String): QrBitMatrix {
        val payloadBytes = content.toByteArray(StandardCharsets.UTF_8)
        val spec = selectVersion(payloadBytes.size)
        val dataCodewords = buildDataCodewords(payloadBytes, spec)
        val finalMessage = interleaveWithEcc(dataCodewords, spec)

        val size = 17 + 4 * spec.version
        val modules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        placeFinderPattern(modules, isFunction, 0, 0)
        placeFinderPattern(modules, isFunction, size - 7, 0)
        placeFinderPattern(modules, isFunction, 0, size - 7)
        placeTimingPatterns(modules, isFunction, size)
        placeAlignmentPatterns(modules, isFunction, spec)
        reserveFormatAndVersionAreas(modules, isFunction, spec.version, size)
        placeDataBits(modules, isFunction, finalMessage, size)

        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestGrid: Array<BooleanArray>? = null

        for (mask in 0..7) {
            val candidate = Array(size) { r -> modules[r].clone() }
            applyMask(candidate, isFunction, mask, size)
            drawFormatBits(candidate, mask, size)
            if (spec.version >= 7) {
                drawVersionBits(candidate, spec.version, size)
            }
            val penalty = calculatePenalty(candidate, size)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestGrid = candidate
            }
        }

        val chosen = bestGrid ?: modules.also {
            applyMask(it, isFunction, bestMask, size)
            drawFormatBits(it, bestMask, size)
        }
        return QrBitMatrix(size, chosen)
    }

    private fun selectVersion(byteLength: Int): VersionSpec {
        for (spec in VERSION_SPECS) {
            val lengthBits = if (spec.version <= 9) 8 else 16
            val availableBits = spec.totalDataCodewords * 8
            val requiredBits = 4 + lengthBits + byteLength * 8
            if (requiredBits <= availableBits) return spec
        }
        return VERSION_SPECS.last()
    }

    private fun buildDataCodewords(bytes: ByteArray, spec: VersionSpec): IntArray {
        val capacityBits = spec.totalDataCodewords * 8
        val lengthBits = if (spec.version <= 9) 8 else 16
        val maxBytes = ((capacityBits - 4 - lengthBits) / 8).coerceAtLeast(0)
        val actualBytes = if (bytes.size > maxBytes) bytes.copyOf(maxBytes) else bytes

        val bitBuffer = ArrayList<Int>(capacityBits)
        fun appendBits(value: Int, numBits: Int) {
            for (i in numBits - 1 downTo 0) {
                bitBuffer.add((value ushr i) and 1)
            }
        }

        appendBits(0b0100, 4)
        appendBits(actualBytes.size, lengthBits)
        for (b in actualBytes) {
            appendBits(b.toInt() and 0xFF, 8)
        }

        val terminator = min(4, capacityBits - bitBuffer.size)
        appendBits(0, terminator)

        while (bitBuffer.size % 8 != 0) {
            bitBuffer.add(0)
        }

        var padToggle = true
        while (bitBuffer.size < capacityBits) {
            appendBits(if (padToggle) 0xEC else 0x11, 8)
            padToggle = !padToggle
        }

        val result = IntArray(spec.totalDataCodewords)
        for (i in result.indices) {
            var byteVal = 0
            for (b in 0 until 8) {
                byteVal = (byteVal shl 1) or bitBuffer[i * 8 + b]
            }
            result[i] = byteVal
        }
        return result
    }

    private fun interleaveWithEcc(dataCodewords: IntArray, spec: VersionSpec): IntArray {
        val dataBlocks = ArrayList<IntArray>()
        val eccBlocks = ArrayList<IntArray>()
        val generator = reedSolomonGenerator(spec.ecCodewordsPerBlock)

        var offset = 0
        repeat(spec.numBlocksGroup1) {
            val block = dataCodewords.copyOfRange(offset, offset + spec.dataCodewordsGroup1)
            offset += spec.dataCodewordsGroup1
            dataBlocks.add(block)
            eccBlocks.add(reedSolomonRemainder(block, generator))
        }
        repeat(spec.numBlocksGroup2) {
            val block = dataCodewords.copyOfRange(offset, offset + spec.dataCodewordsGroup2)
            offset += spec.dataCodewordsGroup2
            dataBlocks.add(block)
            eccBlocks.add(reedSolomonRemainder(block, generator))
        }

        val out = IntArray(spec.totalCodewords)
        var outIdx = 0
        val maxDataBlockLen = max(spec.dataCodewordsGroup1, spec.dataCodewordsGroup2)
        for (i in 0 until maxDataBlockLen) {
            for (block in dataBlocks) {
                if (i < block.size) {
                    out[outIdx++] = block[i]
                }
            }
        }
        for (i in 0 until spec.ecCodewordsPerBlock) {
            for (ecc in eccBlocks) {
                if (i < ecc.size) {
                    out[outIdx++] = ecc[i]
                }
            }
        }
        return out
    }

    private fun gfMultiply(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z
    }

    private fun reedSolomonGenerator(degree: Int): IntArray {
        val result = IntArray(degree)
        result[degree - 1] = 1
        var root = 1
        repeat(degree) {
            for (j in 0 until degree) {
                result[j] = gfMultiply(result[j], root)
                if (j + 1 < degree) {
                    result[j] = result[j] xor result[j + 1]
                }
            }
            root = gfMultiply(root, 0x02)
        }
        return result
    }

    private fun reedSolomonRemainder(data: IntArray, divisor: IntArray): IntArray {
        val result = IntArray(divisor.size)
        for (b in data) {
            val factor = b xor result[0]
            System.arraycopy(result, 1, result, 0, result.size - 1)
            result[result.size - 1] = 0
            for (i in divisor.indices) {
                result[i] = result[i] xor gfMultiply(divisor[i], factor)
            }
        }
        return result
    }

    private fun setFunctionModule(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        x: Int,
        y: Int,
        isDark: Boolean
    ) {
        if (y in modules.indices && x in modules[y].indices) {
            modules[y][x] = isDark
            isFunction[y][x] = true
        }
    }

    private fun placeFinderPattern(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        left: Int,
        top: Int
    ) {
        for (dy in -1..7) {
            for (dx in -1..7) {
                val x = left + dx
                val y = top + dy
                if (x !in modules.indices || y !in modules.indices) continue
                val inOuter = dx in 0..6 && dy in 0..6
                val isBorder = dx == 0 || dx == 6 || dy == 0 || dy == 6
                val isInner = dx in 2..4 && dy in 2..4
                val dark = inOuter && (isBorder || isInner)
                setFunctionModule(modules, isFunction, x, y, dark)
            }
        }
    }

    private fun placeTimingPatterns(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        size: Int
    ) {
        for (i in 8 until size - 8) {
            val dark = (i % 2 == 0)
            if (!isFunction[6][i]) setFunctionModule(modules, isFunction, i, 6, dark)
            if (!isFunction[i][6]) setFunctionModule(modules, isFunction, 6, i, dark)
        }
    }

    private fun placeAlignmentPatterns(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        spec: VersionSpec
    ) {
        val centers = spec.alignmentCenters
        for (cy in centers) {
            for (cx in centers) {

                if ((cx == 6 && cy == 6) ||
                    (cx == 6 && cy == centers.last()) ||
                    (cx == centers.last() && cy == 6)
                ) {
                    continue
                }
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dist = max(abs(dx), abs(dy))
                        setFunctionModule(modules, isFunction, cx + dx, cy + dy, dist != 1)
                    }
                }
            }
        }
    }

    private fun reserveFormatAndVersionAreas(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        version: Int,
        size: Int
    ) {
        for (i in 0..8) {
            if (i != 6) {
                setFunctionModule(modules, isFunction, 8, i, false)
                setFunctionModule(modules, isFunction, i, 8, false)
            }
        }
        for (i in 0..7) {
            setFunctionModule(modules, isFunction, size - 1 - i, 8, false)
            setFunctionModule(modules, isFunction, 8, size - 1 - i, false)
        }

        setFunctionModule(modules, isFunction, 8, size - 8, true)

        if (version >= 7) {
            for (i in 0 until 6) {
                for (j in 0 until 3) {
                    setFunctionModule(modules, isFunction, size - 11 + j, i, false)
                    setFunctionModule(modules, isFunction, i, size - 11 + j, false)
                }
            }
        }
    }

    private fun placeDataBits(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        codewords: IntArray,
        size: Int
    ) {
        var bitIdx = 0
        val totalBits = codewords.size * 8
        var right = size - 1
        var upward = true
        while (right >= 1) {
            if (right == 6) right = 5
            val rows = if (upward) (size - 1 downTo 0) else (0 until size)
            for (vert in rows) {
                for (j in 0..1) {
                    val x = right - j
                    if (!isFunction[vert][x]) {
                        val dark = if (bitIdx < totalBits) {
                            ((codewords[bitIdx ushr 3] ushr (7 - (bitIdx and 7))) and 1) != 0
                        } else {
                            false
                        }
                        modules[vert][x] = dark
                        bitIdx++
                    }
                }
            }
            upward = !upward
            right -= 2
        }
    }

    private fun applyMask(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        mask: Int,
        size: Int
    ) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (isFunction[y][x]) continue
                val invert = when (mask) {
                    0 -> (x + y) % 2 == 0
                    1 -> y % 2 == 0
                    2 -> x % 3 == 0
                    3 -> (x + y) % 3 == 0
                    4 -> (y / 2 + x / 3) % 2 == 0
                    5 -> (x * y) % 2 + (x * y) % 3 == 0
                    6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0
                    else -> ((x + y) % 2 + (x * y) % 3) % 2 == 0
                }
                if (invert) {
                    modules[y][x] = !modules[y][x]
                }
            }
        }
    }

    private fun drawFormatBits(modules: Array<BooleanArray>, mask: Int, size: Int) {

        val data = (0b01 shl 3) or mask
        var rem = data
        repeat(10) {
            rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        for (i in 0..5) modules[i][8] = ((bits ushr i) and 1) != 0
        modules[7][8] = ((bits ushr 6) and 1) != 0
        modules[8][8] = ((bits ushr 7) and 1) != 0
        modules[8][7] = ((bits ushr 8) and 1) != 0
        for (i in 9..14) modules[8][14 - i] = ((bits ushr i) and 1) != 0

        for (i in 0..7) modules[8][size - 1 - i] = ((bits ushr i) and 1) != 0
        for (i in 8..14) modules[size - 15 + i][8] = ((bits ushr i) and 1) != 0
        modules[size - 8][8] = true
    }

    private fun drawVersionBits(modules: Array<BooleanArray>, version: Int, size: Int) {
        var rem = version
        repeat(12) {
            rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
        }
        val bits = (version shl 12) or rem
        for (i in 0 until 18) {
            val bit = ((bits ushr i) and 1) != 0
            val a = size - 11 + (i % 3)
            val b = i / 3
            modules[b][a] = bit
            modules[a][b] = bit
        }
    }

    private fun calculatePenalty(modules: Array<BooleanArray>, size: Int): Int {
        var penalty = 0
        for (y in 0 until size) {
            var runColor = modules[y][0]
            var runLen = 1
            for (x in 1 until size) {
                if (modules[y][x] == runColor) {
                    runLen++
                    if (runLen == 5) penalty += 3
                    else if (runLen > 5) penalty += 1
                } else {
                    runColor = modules[y][x]
                    runLen = 1
                }
            }
        }
        for (x in 0 until size) {
            var runColor = modules[0][x]
            var runLen = 1
            for (y in 1 until size) {
                if (modules[y][x] == runColor) {
                    runLen++
                    if (runLen == 5) penalty += 3
                    else if (runLen > 5) penalty += 1
                } else {
                    runColor = modules[y][x]
                    runLen = 1
                }
            }
        }
        return penalty
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun QuickConnectQrNfcDialog(
    title: String,
    displayCode: String,
    connectionUri: String,
    fallbackMode: QuickConnectMode,
    glowColor: Color,
    onPayloadScanned: (QuickConnectPayload) -> Unit,
    onDismiss: () -> Unit,
    onDialogOpened: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val qrPayloadUrl = remember(connectionUri) {
        QuickConnectUriCodec.buildCameraScannableQrUrl(connectionUri)
    }
    val qrMatrix = remember(qrPayloadUrl) {
        QrCodeBitMatrixGenerator.encode(qrPayloadUrl)
    }
    val onGlowContentColor = remember(glowColor) {
        if (calculateWcagContrast(Color(0xFF0E1015), glowColor) >= 4.5f) {
            Color(0xFF0E1015)
        } else {
            Color.White
        }
    }

    LaunchedEffect(Unit) {
        onDialogOpened()
    }

    var nfcReceiveOrWriteMode by remember { mutableStateOf(false) }
    val nfcAdapter = remember(context) {
        runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull()
    }
    val isNfcAvailableAndEnabled = remember(nfcAdapter) {
        runCatching { nfcAdapter != null && nfcAdapter.isEnabled }.getOrDefault(false)
    }

    DisposableEffect(connectionUri) {
        QuickConnectHcePayloadHolder.activeUri = connectionUri
        onDispose {
            QuickConnectHcePayloadHolder.activeUri = null
        }
    }

    val latestOnPayloadScanned by rememberUpdatedState(onPayloadScanned)
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestFallbackMode by rememberUpdatedState(fallbackMode)
    val latestWriteSuccessToast by rememberUpdatedState(strings.qrNfcWriteSuccessToast)

    DisposableEffect(activity, nfcAdapter, isNfcAvailableAndEnabled, connectionUri, nfcReceiveOrWriteMode) {
        if (activity != null && nfcAdapter != null && isNfcAvailableAndEnabled) {
            val cardEmulation = runCatching { CardEmulation.getInstance(nfcAdapter) }.getOrNull()
            val hceComponent = ComponentName(activity, QuickConnectHceService::class.java)

            if (!nfcReceiveOrWriteMode) {

                runCatching { nfcAdapter.disableReaderMode(activity) }
                runCatching { cardEmulation?.setPreferredService(activity, hceComponent) }
            } else {

                runCatching { cardEmulation?.unsetPreferredService(activity) }
                val flags = NfcAdapter.FLAG_READER_NFC_A or
                    NfcAdapter.FLAG_READER_NFC_B or
                    NfcAdapter.FLAG_READER_NFC_F or
                    NfcAdapter.FLAG_READER_NFC_V
                val callback = NfcAdapter.ReaderCallback { tag: Tag? ->
                    if (tag == null) return@ReaderCallback
                    val readUri = readUriFromNfcTag(tag)
                    if (!readUri.isNullOrBlank()) {
                        val parsed = QuickConnectUriCodec.parseUriOrCode(readUri, latestFallbackMode)
                        if (parsed != null) {
                            activity.runOnUiThread {
                                latestOnPayloadScanned(parsed)
                                latestOnDismiss()
                            }
                            return@ReaderCallback
                        }
                    }
                    val written = writeUriToNfcTag(tag, connectionUri)
                    if (written) {
                        activity.runOnUiThread {
                            Toast.makeText(context, latestWriteSuccessToast, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                runCatching {
                    nfcAdapter.enableReaderMode(activity, callback, flags, Bundle())
                }
            }
        }
        onDispose {
            if (activity != null && nfcAdapter != null) {
                runCatching { nfcAdapter.disableReaderMode(activity) }
                val cardEmulation = runCatching { CardEmulation.getInstance(nfcAdapter) }.getOrNull()
                runCatching { cardEmulation?.unsetPreferredService(activity) }
            }
        }
    }

    val pasteAndConnectFromClipboard = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val rawClip = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
        val parsed = QuickConnectUriCodec.parseUriOrCode(rawClip, fallbackMode)
        if (parsed != null) {
            onPayloadScanned(parsed)
            onDismiss()
        } else {
            Toast.makeText(context, strings.qrNfcInvalidClipboardToast, Toast.LENGTH_SHORT).show()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 420.dp)
                .testTag("quick_connect_qr_nfc_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF14151C),
            tonalElevation = 10.dp,
            border = BorderStroke(1.dp, glowColor.copy(alpha = 0.42f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCode2,
                            contentDescription = null,
                            tint = glowColor,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.cancelAction,
                            tint = Color.White.copy(alpha = 0.75f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.qrNfcDialogSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.68f),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    modifier = Modifier
                        .size(224.dp)
                        .testTag("qr_nfc_code_canvas"),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    border = BorderStroke(2.5.dp, glowColor.copy(alpha = 0.85f))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp)
                    ) {
                        val matrixSize = qrMatrix.size.coerceAtLeast(1)
                        val cellSize = min(size.width, size.height) / matrixSize.toFloat()
                        val startX = (size.width - cellSize * matrixSize) / 2f
                        val startY = (size.height - cellSize * matrixSize) / 2f
                        for (row in 0 until matrixSize) {
                            for (col in 0 until matrixSize) {
                                if (qrMatrix.get(col, row)) {
                                    drawRect(
                                        color = Color(0xFF101218),
                                        topLeft = Offset(startX + col * cellSize, startY + row * cellSize),
                                        size = Size(cellSize + 0.4f, cellSize + 0.4f)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = strings.quickConnectStandardCameraHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_connect_camera_qr_hint")
                        .testTag("qr_nfc_camera_scan_hint")
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(1.dp, glowColor.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = displayCode.ifBlank { connectionUri },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.6.sp
                            ),
                            color = glowColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("DentaruneConnect", connectionUri))
                                Toast.makeText(context, strings.profileDeviceIdCopiedToast, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("qr_nfc_copy_code_button"),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = glowColor.copy(alpha = 0.2f),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "URI / ID",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isNfcAvailableAndEnabled) {
                        glowColor.copy(alpha = 0.14f)
                    } else {
                        Color.White.copy(alpha = 0.05f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isNfcAvailableAndEnabled) glowColor.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("qr_nfc_status_badge")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Nfc,
                                contentDescription = null,
                                tint = if (isNfcAvailableAndEnabled) glowColor else Color.White.copy(alpha = 0.5f),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isNfcAvailableAndEnabled) {
                                    if (!nfcReceiveOrWriteMode) strings.qrNfcActiveStatus else strings.qrNfcReaderModeStatus
                                } else {
                                    strings.qrNfcUnavailableStatus
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }

                        if (isNfcAvailableAndEnabled) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = strings.qrNfcReceiveOrReadToggle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = nfcReceiveOrWriteMode,
                                    onCheckedChange = { nfcReceiveOrWriteMode = it },
                                    modifier = Modifier
                                        .testTag("qr_nfc_write_tag_switch")
                                        .testTag("qr_nfc_receive_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = glowColor
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = pasteAndConnectFromClipboard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("quick_connect_paste_uri_button")
                        .testTag("qr_nfc_paste_clipboard_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = glowColor,
                        contentColor = onGlowContentColor
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.qrNfcPasteFromClipboardButton,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

object QuickConnectHcePayloadHolder {
    @Volatile
    var activeUri: String? = null

    fun resolveDefaultFriendUri(context: Context): String {
        return runCatching {
            val repo = AudioRepository.getInstance(context.applicationContext)
            val profile = repo.getUserProfile()
            QuickConnectUriCodec.buildFriendUri(
                deviceId = profile.deviceId,
                displayName = profile.displayName
            )
        }.getOrDefault("dentarune://connect?mode=friend&id=DR-000000&name=Listener")
    }

    fun getCurrentNdefFileBytes(context: Context?): ByteArray {
        val uri = activeUri?.takeIf { it.isNotBlank() }
            ?: (if (context != null) resolveDefaultFriendUri(context) else null)
            ?: "dentarune://connect?mode=friend&id=DR-000000&name=Listener"
        return buildNdefFileBytes(uri)
    }

    fun buildNdefFileBytes(uriString: String): ByteArray {
        val record = NdefRecord.createUri(Uri.parse(uriString))
        val msg = NdefMessage(arrayOf(record))
        val msgBytes = msg.toByteArray()
        val len = msgBytes.size
        val fileBytes = ByteArray(len + 2)
        fileBytes[0] = ((len ushr 8) and 0xFF).toByte()
        fileBytes[1] = (len and 0xFF).toByte()
        System.arraycopy(msgBytes, 0, fileBytes, 2, len)
        return fileBytes
    }
}

class QuickConnectHceService : HostApduService() {

    enum class SelectedFile {
        NONE,
        CC,
        NDEF
    }

    private var selectedFile: SelectedFile = SelectedFile.NONE
    private var activeNdefBytes: ByteArray? = null

    companion object {
        val NDEF_AID = byteArrayOf(
            0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x01
        )
        val CC_FILE = byteArrayOf(
            0x00, 0x0F,
            0x20,
            0x00, 0xFF.toByte(),
            0x00, 0xFF.toByte(),
            0x04,
            0x06,
            0xE1.toByte(), 0x04,
            0x04, 0x00,
            0x00,
            0xFF.toByte()
        )

        val STATUS_OK = byteArrayOf(0x90.toByte(), 0x00)
        val STATUS_FILE_NOT_FOUND = byteArrayOf(0x6A.toByte(), 0x82.toByte())

        private fun matchSubarray(source: ByteArray, offset: Int, pattern: ByteArray): Boolean {
            if (offset + pattern.size > source.size) return false
            for (i in pattern.indices) {
                if (source[offset + i] != pattern[i]) return false
            }
            return true
        }
    }

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        if (commandApdu == null || commandApdu.size < 4) {
            return STATUS_FILE_NOT_FOUND
        }

        val cla = commandApdu[0]
        val ins = commandApdu[1]
        val p1 = commandApdu[2]
        val p2 = commandApdu[3]

        if (cla == 0x00.toByte() && ins == 0xA4.toByte() && p1 == 0x04.toByte() && p2 == 0x00.toByte()) {
            val lc = if (commandApdu.size > 4) (commandApdu[4].toInt() and 0xFF) else 0
            if (lc >= 7 && commandApdu.size >= 5 + 7 && matchSubarray(commandApdu, 5, NDEF_AID)) {
                selectedFile = SelectedFile.NONE
                return STATUS_OK
            }
            return STATUS_FILE_NOT_FOUND
        }

        if (cla == 0x00.toByte() && ins == 0xA4.toByte() && p1 == 0x00.toByte() && (p2 == 0x0C.toByte() || p2 == 0x00.toByte())) {
            if (commandApdu.size >= 7 && (commandApdu[4].toInt() and 0xFF) == 2) {
                val fileIdHi = commandApdu[5]
                val fileIdLo = commandApdu[6]

                if (fileIdHi == 0xE1.toByte() && fileIdLo == 0x03.toByte()) {
                    selectedFile = SelectedFile.CC
                    return STATUS_OK
                }
                if (fileIdHi == 0xE1.toByte() && fileIdLo == 0x04.toByte()) {
                    selectedFile = SelectedFile.NDEF
                    val ctx = runCatching { applicationContext }.getOrNull()
                    activeNdefBytes = QuickConnectHcePayloadHolder.getCurrentNdefFileBytes(ctx)
                    return STATUS_OK
                }
            }
            return STATUS_FILE_NOT_FOUND
        }

        if (cla == 0x00.toByte() && ins == 0xB0.toByte()) {
            val target = when (selectedFile) {
                SelectedFile.CC -> CC_FILE
                SelectedFile.NDEF -> activeNdefBytes ?: run {
                    val ctx = runCatching { applicationContext }.getOrNull()
                    QuickConnectHcePayloadHolder.getCurrentNdefFileBytes(ctx).also { activeNdefBytes = it }
                }
                SelectedFile.NONE -> null
            } ?: return STATUS_FILE_NOT_FOUND

            val offsetHi = p1.toInt() and 0xFF
            val offsetLo = p2.toInt() and 0xFF
            val offset = (offsetHi shl 8) or offsetLo

            if (offset < 0 || offset >= target.size) {
                return STATUS_FILE_NOT_FOUND
            }

            val leRaw = if (commandApdu.size >= 5) (commandApdu[4].toInt() and 0xFF) else 0
            val le = if (leRaw == 0) 256 else leRaw

            val available = target.size - offset
            val sliceLen = minOf(le, available)

            val result = ByteArray(sliceLen + 2)
            System.arraycopy(target, offset, result, 0, sliceLen)
            result[sliceLen] = 0x90.toByte()
            result[sliceLen + 1] = 0x00.toByte()
            return result
        }

        return STATUS_FILE_NOT_FOUND
    }

    override fun onDeactivated(reason: Int) {
        selectedFile = SelectedFile.NONE
        activeNdefBytes = null
    }
}

fun readNdefOverIsoDep(isoDep: IsoDep): String? {

    val selectAidWithLe = byteArrayOf(
        0x00.toByte(), 0xA4.toByte(), 0x04.toByte(), 0x00.toByte(),
        0x07.toByte(), 0xD2.toByte(), 0x76.toByte(), 0x00.toByte(), 0x00.toByte(),
        0x85.toByte(), 0x01.toByte(), 0x01.toByte(), 0x00.toByte()
    )
    var resp = runCatching { isoDep.transceive(selectAidWithLe) }.getOrNull()
    if (resp == null || resp.size < 2 || resp[resp.size - 2] != 0x90.toByte() || resp[resp.size - 1] != 0x00.toByte()) {
        val selectAidNoLe = byteArrayOf(
            0x00.toByte(), 0xA4.toByte(), 0x04.toByte(), 0x00.toByte(),
            0x07.toByte(), 0xD2.toByte(), 0x76.toByte(), 0x00.toByte(), 0x00.toByte(),
            0x85.toByte(), 0x01.toByte(), 0x01.toByte()
        )
        resp = runCatching { isoDep.transceive(selectAidNoLe) }.getOrNull()
        if (resp == null || resp.size < 2 || resp[resp.size - 2] != 0x90.toByte() || resp[resp.size - 1] != 0x00.toByte()) {
            return null
        }
    }

    val selectNdefP20C = byteArrayOf(
        0x00.toByte(), 0xA4.toByte(), 0x00.toByte(), 0x0C.toByte(),
        0x02.toByte(), 0xE1.toByte(), 0x04.toByte()
    )
    resp = runCatching { isoDep.transceive(selectNdefP20C) }.getOrNull()
    if (resp == null || resp.size < 2 || resp[resp.size - 2] != 0x90.toByte() || resp[resp.size - 1] != 0x00.toByte()) {
        val selectNdefP2Zero = byteArrayOf(
            0x00.toByte(), 0xA4.toByte(), 0x00.toByte(), 0x00.toByte(),
            0x02.toByte(), 0xE1.toByte(), 0x04.toByte()
        )
        resp = runCatching { isoDep.transceive(selectNdefP2Zero) }.getOrNull()
        if (resp == null || resp.size < 2 || resp[resp.size - 2] != 0x90.toByte() || resp[resp.size - 1] != 0x00.toByte()) {
            return null
        }
    }

    val readLenApdu = byteArrayOf(0x00.toByte(), 0xB0.toByte(), 0x00.toByte(), 0x00.toByte(), 0x02.toByte())
    resp = runCatching { isoDep.transceive(readLenApdu) }.getOrNull()
    if (resp == null || resp.size < 4 || resp[resp.size - 2] != 0x90.toByte() || resp[resp.size - 1] != 0x00.toByte()) {
        return null
    }

    val ndefLen = ((resp[0].toInt() and 0xFF) shl 8) or (resp[1].toInt() and 0xFF)
    if (ndefLen <= 0 || ndefLen > 32768) {
        return null
    }

    val ndefBytes = ByteArray(ndefLen)
    var bytesRead = 0
    while (bytesRead < ndefLen) {
        val fileOffset = 2 + bytesRead
        val chunkToRead = minOf(240, ndefLen - bytesRead)
        val offsetHi = (fileOffset ushr 8) and 0xFF
        val offsetLo = fileOffset and 0xFF
        val readApdu = byteArrayOf(
            0x00.toByte(),
            0xB0.toByte(),
            offsetHi.toByte(),
            offsetLo.toByte(),
            chunkToRead.toByte()
        )
        val chunkResp = runCatching { isoDep.transceive(readApdu) }.getOrNull()
        if (chunkResp == null || chunkResp.size < chunkToRead + 2 ||
            chunkResp[chunkResp.size - 2] != 0x90.toByte() ||
            chunkResp[chunkResp.size - 1] != 0x00.toByte()
        ) {
            return null
        }
        System.arraycopy(chunkResp, 0, ndefBytes, bytesRead, chunkToRead)
        bytesRead += chunkToRead
    }

    val msg = runCatching { NdefMessage(ndefBytes) }.getOrNull() ?: return null
    return extractUriFromNdefMessage(msg)
}

fun readUriFromNfcTag(tag: Tag): String? {
    val ndef = Ndef.get(tag)
    if (ndef != null) {
        val uri = runCatching {
            ndef.connect()
            try {
                val msg = ndef.cachedNdefMessage ?: ndef.ndefMessage
                if (msg != null) extractUriFromNdefMessage(msg) else null
            } finally {
                runCatching { ndef.close() }
            }
        }.getOrNull()
        if (!uri.isNullOrBlank()) {
            return uri
        }
    }

    val isoDep = IsoDep.get(tag)
    if (isoDep != null) {
        val uri = runCatching {
            isoDep.connect()
            isoDep.timeout = 2500
            try {
                readNdefOverIsoDep(isoDep)
            } finally {
                runCatching { isoDep.close() }
            }
        }.getOrNull()
        if (!uri.isNullOrBlank()) {
            return uri
        }
    }

    return null
}

fun extractUriFromNdefMessage(msg: NdefMessage): String? {
    for (record in msg.records) {
        val uri = runCatching { record.toUri()?.toString() }.getOrNull()
        if (!uri.isNullOrBlank()) {
            if (uri.startsWith("dentarune://") ||
                uri.startsWith("com.dentarune.player://") ||
                ((uri.startsWith("http://") || uri.startsWith("https://")) &&
                 (uri.contains("/qr-connect") || uri.contains("/connect")))
            ) {
                return uri
            }
        }
        val payload = record.payload ?: continue
        if (payload.isNotEmpty()) {
            val rawText = String(payload, StandardCharsets.UTF_8).trim()
            val dentaruneIdx = rawText.indexOf("dentarune://connect")
            if (dentaruneIdx >= 0) return rawText.substring(dentaruneIdx)
            val appSchemeIdx = rawText.indexOf("com.dentarune.player://connect")
            if (appSchemeIdx >= 0) return rawText.substring(appSchemeIdx)
            val httpIdx = rawText.indexOf("http://")
            if (httpIdx >= 0 && rawText.contains("/qr-connect")) {
                return rawText.substring(httpIdx)
            }
            val httpsIdx = rawText.indexOf("https://")
            if (httpsIdx >= 0 && rawText.contains("/qr-connect")) {
                return rawText.substring(httpsIdx)
            }
            if (QuickConnectUriCodec.parseUriOrCode(rawText) != null) {
                return rawText
            }
        }
    }
    return null
}

fun writeUriToNfcTag(tag: Tag, uriString: String): Boolean {
    return runCatching {
        val record = NdefRecord.createUri(Uri.parse(uriString))
        val message = NdefMessage(arrayOf(record))
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            ndef.connect()
            try {
                if (!ndef.isWritable) return false
                ndef.writeNdefMessage(message)
                return true
            } finally {
                runCatching { ndef.close() }
            }
        }
        val formatable = NdefFormatable.get(tag) ?: return false
        formatable.connect()
        try {
            formatable.format(message)
            true
        } finally {
            runCatching { formatable.close() }
        }
    }.getOrDefault(false)
}

@Composable
fun AvatarCropDialog(
    sourceUri: Uri,
    glowColor: Color,
    onConfirmCrop: (Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val density = LocalDensity.current

    var decodedBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(sourceUri) { mutableStateOf(true) }

    var scale by remember(sourceUri) { mutableFloatStateOf(1f) }
    var offsetX by remember(sourceUri) { mutableFloatStateOf(0f) }
    var offsetY by remember(sourceUri) { mutableFloatStateOf(0f) }
    var rotationQuarterTurns by remember(sourceUri) { mutableIntStateOf(0) }
    var viewportPx by remember { mutableFloatStateOf(with(density) { 280.dp.toPx() }) }

    LaunchedEffect(sourceUri) {
        isLoading = true
        val bmp = withContext(Dispatchers.IO) {
            decodeOrientedBitmapFromUri(context, sourceUri, maxDimLimit = 1280)
        }
        decodedBitmap = bmp
        isLoading = false
        if (bmp == null) {
            onDismiss()
        }
    }

    DisposableEffect(decodedBitmap) {
        val bmpToRecycle = decodedBitmap
        onDispose {
            if (bmpToRecycle != null && !bmpToRecycle.isRecycled) {
                bmpToRecycle.recycle()
            }
        }
    }

    val activeRotatedBitmap = remember(decodedBitmap, rotationQuarterTurns) {
        val src = decodedBitmap ?: return@remember null
        val degrees = ((rotationQuarterTurns % 4) + 4) % 4 * 90
        if (degrees == 0) {
            src
        } else {
            val m = Matrix().apply { postRotate(degrees.toFloat()) }
            runCatching { Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true) }.getOrDefault(src)
        }
    }

    DisposableEffect(activeRotatedBitmap, decodedBitmap) {
        val rotated = activeRotatedBitmap
        val original = decodedBitmap
        onDispose {
            if (rotated != null && rotated !== original && !rotated.isRecycled) {
                rotated.recycle()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 420.dp)
                .testTag("avatar_crop_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF14151C),
            tonalElevation = 10.dp,
            border = BorderStroke(1.dp, glowColor.copy(alpha = 0.42f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = strings.avatarCropDialogTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.avatarCropDialogSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.68f),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .size(280.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF0A0B0F))
                        .onSizeChanged { sz ->
                            if (sz.width > 0) {
                                viewportPx = sz.width.toFloat()
                            }
                        }
                        .pointerInput(activeRotatedBitmap) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                val bmp = activeRotatedBitmap
                                val maxPanX: Float
                                val maxPanY: Float
                                if (bmp != null && viewportPx > 0f) {
                                    val baseScale = max(
                                        viewportPx / bmp.width.coerceAtLeast(1).toFloat(),
                                        viewportPx / bmp.height.coerceAtLeast(1).toFloat()
                                    )
                                    val drawW = bmp.width * baseScale * nextScale
                                    val drawH = bmp.height * baseScale * nextScale
                                    maxPanX = ((drawW - viewportPx) / 2f).coerceAtLeast(0f)
                                    maxPanY = ((drawH - viewportPx) / 2f).coerceAtLeast(0f)
                                } else {
                                    maxPanX = viewportPx * (nextScale - 1f) / 2f
                                    maxPanY = viewportPx * (nextScale - 1f) / 2f
                                }
                                scale = nextScale
                                offsetX = (offsetX + pan.x).coerceIn(-maxPanX, maxPanX)
                                offsetY = (offsetY + pan.y).coerceIn(-maxPanY, maxPanY)
                            }
                        }
                        .testTag("avatar_crop_viewport"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(color = glowColor)
                    } else if (activeRotatedBitmap != null) {
                        val bmp = activeRotatedBitmap
                        val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val vp = min(size.width, size.height)
                            val baseScale = max(
                                vp / bmp.width.coerceAtLeast(1).toFloat(),
                                vp / bmp.height.coerceAtLeast(1).toFloat()
                            )
                            val drawW = bmp.width * baseScale * scale
                            val drawH = bmp.height * baseScale * scale
                            val left = (size.width - drawW) / 2f + offsetX
                            val top = (size.height - drawH) / 2f + offsetY

                            drawImage(
                                image = imageBitmap,
                                dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1))
                            )

                            val cropInset = 16.dp.toPx()
                            val cropRect = Rect(
                                left = cropInset,
                                top = cropInset,
                                right = size.width - cropInset,
                                bottom = size.height - cropInset
                            )
                            val holePath = Path().apply {
                                addOval(cropRect)
                            }
                            clipPath(holePath, clipOp = ClipOp.Difference) {
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.62f),
                                    size = size
                                )
                            }

                            val gridColor = Color.White.copy(alpha = 0.32f)
                            val thirdW = cropRect.width / 3f
                            val thirdH = cropRect.height / 3f
                            for (i in 1..2) {
                                drawLine(
                                    color = gridColor,
                                    start = Offset(cropRect.left + thirdW * i, cropRect.top),
                                    end = Offset(cropRect.left + thirdW * i, cropRect.bottom),
                                    strokeWidth = 1.dp.toPx()
                                )
                                drawLine(
                                    color = gridColor,
                                    start = Offset(cropRect.left, cropRect.top + thirdH * i),
                                    end = Offset(cropRect.right, cropRect.top + thirdH * i),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }

                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.45f),
                                topLeft = cropRect.topLeft,
                                size = cropRect.size,
                                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                            drawCircle(
                                color = glowColor,
                                radius = cropRect.width / 2f,
                                center = cropRect.center,
                                style = Stroke(width = 2.2.dp.toPx())
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.avatarCropZoomLabel}: ${String.format(Locale.ROOT, "%.1fx", scale)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.width(96.dp)
                    )
                    Slider(
                        value = scale,
                        onValueChange = { next ->
                            scale = next.coerceIn(1f, 4f)
                            val bmp = activeRotatedBitmap
                            if (bmp != null && viewportPx > 0f) {
                                val baseScale = max(
                                    viewportPx / bmp.width.coerceAtLeast(1).toFloat(),
                                    viewportPx / bmp.height.coerceAtLeast(1).toFloat()
                                )
                                val drawW = bmp.width * baseScale * scale
                                val drawH = bmp.height * baseScale * scale
                                val maxPanX = ((drawW - viewportPx) / 2f).coerceAtLeast(0f)
                                val maxPanY = ((drawH - viewportPx) / 2f).coerceAtLeast(0f)
                                offsetX = offsetX.coerceIn(-maxPanX, maxPanX)
                                offsetY = offsetY.coerceIn(-maxPanY, maxPanY)
                            }
                        },
                        valueRange = 1f..4f,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("avatar_crop_zoom_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = glowColor,
                            activeTrackColor = glowColor
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            rotationQuarterTurns = (rotationQuarterTurns + 1) % 4
                            offsetX = 0f
                            offsetY = 0f
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("avatar_crop_rotate_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, glowColor.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RotateRight,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.avatarCropRotateButton,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                            rotationQuarterTurns = 0
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("avatar_crop_reset_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.85f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.avatarCropResetButton,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text(
                            text = strings.cancelAction,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Button(
                        onClick = {
                            val bmp = activeRotatedBitmap
                            if (bmp != null) {
                                val cropInsetPx = with(density) { 16.dp.toPx() }
                                val cropped = createCroppedAvatarBitmap(
                                    source = bmp,
                                    viewportPx = viewportPx.coerceAtLeast(1f),
                                    cropInsetPx = cropInsetPx,
                                    scale = scale,
                                    offsetX = offsetX,
                                    offsetY = offsetY,
                                    outputSize = 256
                                )
                                onConfirmCrop(cropped)
                            }
                            onDismiss()
                        },
                        enabled = activeRotatedBitmap != null && !isLoading,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("avatar_crop_confirm_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glowColor,
                            contentColor = if (calculateWcagContrast(Color(0xFF0E1015), glowColor) >= 4.5f) {
                                Color(0xFF0E1015)
                            } else {
                                Color.White
                            }
                        )
                    ) {
                        Text(
                            text = strings.avatarCropConfirmButton,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

fun createCroppedAvatarBitmap(
    source: Bitmap,
    viewportPx: Float,
    cropInsetPx: Float,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    outputSize: Int = 256
): Bitmap {
    val vp = viewportPx.coerceAtLeast(64f)
    val cropBoxSize = (vp - cropInsetPx * 2f).coerceAtLeast(32f)
    val baseScale = max(
        vp / source.width.coerceAtLeast(1).toFloat(),
        vp / source.height.coerceAtLeast(1).toFloat()
    )
    val totalScale = baseScale * scale.coerceIn(1f, 4f)
    val drawW = source.width * totalScale
    val drawH = source.height * totalScale
    val imageLeft = (vp - drawW) / 2f + offsetX
    val imageTop = (vp - drawH) / 2f + offsetY

    val outBitmap = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(outBitmap)
    val outToCropRatio = outputSize.toFloat() / cropBoxSize

    val matrix = Matrix().apply {
        postScale(totalScale, totalScale)
        postTranslate(imageLeft - cropInsetPx, imageTop - cropInsetPx)
        postScale(outToCropRatio, outToCropRatio)
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(source, matrix, paint)
    return outBitmap
}

private fun decodeOrientedBitmapFromUri(
    context: Context,
    sourceUri: Uri,
    maxDimLimit: Int = 1280
): Bitmap? {
    return runCatching {
        var orientation = ExifInterface.ORIENTATION_NORMAL
        context.contentResolver.openInputStream(sourceUri)?.use { exifIn ->
            orientation = runCatching {
                ExifInterface(exifIn).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        }

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        var inSample = 1
        val maxDim = max(boundsOpts.outWidth, boundsOpts.outHeight)
        if (maxDim > maxDimLimit) {
            while (maxDim / inSample > maxDimLimit) {
                inSample *= 2
            }
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = inSample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return raw
        }
        val oriented = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (oriented !== raw && !raw.isRecycled) {
            raw.recycle()
        }
        oriented
    }.getOrNull()
}
