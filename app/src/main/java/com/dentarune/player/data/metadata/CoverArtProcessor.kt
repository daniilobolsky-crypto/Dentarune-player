package com.dentarune.player.data.metadata

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object CoverArtProcessor {
    const val MAX_COVER_DIMENSION_PX = 1200
    const val LARGE_DIMENSION_WARNING_PX = 2400
    const val LARGE_BYTES_WARNING_THRESHOLD = 4 * 1024 * 1024
    const val JPEG_QUALITY = 90

    private const val MAX_INPUT_STREAM_BYTES = 25 * 1024 * 1024

    suspend fun processFromUri(context: Context, uri: Uri): CoverChange.Set? = withContext(Dispatchers.IO) {
        val rawBytes = try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_INPUT_STREAM_BYTES) return@use null
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
        } catch (_: Exception) {
            null
        } ?: return@withContext null
        processBytes(rawBytes)
    }

    fun processBytes(
        rawBytes: ByteArray,
        maxDimensionPx: Int = MAX_COVER_DIMENSION_PX,
        jpegQuality: Int = JPEG_QUALITY
    ): CoverChange.Set? {
        if (rawBytes.size < 8) return null
        val detectedMime = detectMimeType(rawBytes)
        val headerDims = parseImageDimensionsFromHeader(rawBytes)

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        } catch (_: Throwable) {

        }
        val origWidth = if (boundsOpts.outWidth > 0) boundsOpts.outWidth else (headerDims?.first ?: 0)
        val origHeight = if (boundsOpts.outHeight > 0) boundsOpts.outHeight else (headerDims?.second ?: 0)

        val isLargeWarning = rawBytes.size > LARGE_BYTES_WARNING_THRESHOLD ||
            origWidth > LARGE_DIMENSION_WARNING_PX ||
            origHeight > LARGE_DIMENSION_WARNING_PX

        val safeMaxDim = maxDimensionPx.coerceAtLeast(64)
        var sampleSize = 1
        if (origWidth > safeMaxDim * 2 || origHeight > safeMaxDim * 2) {
            val halfW = origWidth / 2
            val halfH = origHeight / 2
            while ((halfW / sampleSize) >= safeMaxDim && (halfH / sampleSize) >= safeMaxDim) {
                sampleSize *= 2
            }
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded: Bitmap? = try {
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
        } catch (_: Throwable) {
            null
        }

        if (decoded == null || decoded.width <= 0 || decoded.height <= 0) {
            if (detectedMime == null) return null
            return CoverChange.Set(
                bytes = rawBytes,
                mimeType = detectedMime,
                width = origWidth,
                height = origHeight,
                wasResized = false,
                originalByteSize = rawBytes.size,
                isLargeSourceWarning = isLargeWarning
            )
        }

        var targetBitmap: Bitmap = decoded
        val wasResized: Boolean
        val outputMime: String
        val compressedOk: Boolean
        val outBytes: ByteArray
        val finalW: Int
        val finalH: Int
        try {
            val currentMax = max(decoded.width, decoded.height)
            wasResized = currentMax > safeMaxDim || sampleSize > 1
            if (currentMax > safeMaxDim) {
                val ratio = safeMaxDim.toFloat() / currentMax.toFloat()
                val targetW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
                val targetH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
                targetBitmap = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            }

            val isPngWithAlpha = detectedMime == "image/png" && hasNonOpaquePixelOrFlag(rawBytes, targetBitmap)
            if (isPngWithAlpha && !wasResized) {
                return CoverChange.Set(
                    bytes = rawBytes,
                    mimeType = "image/png",
                    width = targetBitmap.width,
                    height = targetBitmap.height,
                    wasResized = false,
                    originalByteSize = rawBytes.size,
                    isLargeSourceWarning = isLargeWarning
                )
            }

            val outStream = ByteArrayOutputStream()
            val format = if (isPngWithAlpha) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            outputMime = if (isPngWithAlpha) "image/png" else "image/jpeg"
            val quality = if (isPngWithAlpha) 100 else jpegQuality.coerceIn(70, 100)

            compressedOk = try {
                targetBitmap.compress(format, quality, outStream)
            } catch (_: Throwable) {
                false
            }
            outBytes = outStream.toByteArray()
            finalW = targetBitmap.width
            finalH = targetBitmap.height
        } finally {
            if (targetBitmap !== decoded) {
                targetBitmap.recycle()
            }
            decoded.recycle()
        }

        if (!compressedOk || outBytes.isEmpty()) {
            return CoverChange.Set(
                bytes = rawBytes,
                mimeType = detectedMime ?: "image/jpeg",
                width = origWidth,
                height = origHeight,
                wasResized = false,
                originalByteSize = rawBytes.size,
                isLargeSourceWarning = isLargeWarning
            )
        }

        return CoverChange.Set(
            bytes = outBytes,
            mimeType = outputMime,
            width = finalW,
            height = finalH,
            wasResized = wasResized,
            originalByteSize = rawBytes.size,
            isLargeSourceWarning = isLargeWarning
        )
    }

    fun detectMimeType(bytes: ByteArray): String? {
        if (bytes.size < 4) return null

        if ((bytes[0].toInt() and 0xFF) == 0x89 &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'N'.code.toByte() &&
            bytes[3] == 'G'.code.toByte()
        ) {
            return "image/png"
        }

        if ((bytes[0].toInt() and 0xFF) == 0xFF &&
            (bytes[1].toInt() and 0xFF) == 0xD8 &&
            (bytes[2].toInt() and 0xFF) == 0xFF
        ) {
            return "image/jpeg"
        }

        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) {
            return "image/webp"
        }
        return null
    }

    fun parseImageDimensionsFromHeader(bytes: ByteArray): Pair<Int, Int>? {
        if (bytes.size < 24) return null

        if ((bytes[0].toInt() and 0xFF) == 0x89 &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'N'.code.toByte() &&
            bytes[3] == 'G'.code.toByte()
        ) {
            val w = readBigEndianInt(bytes, 16)
            val h = readBigEndianInt(bytes, 20)
            if (w > 0 && h > 0) return w to h
        }

        if ((bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xFF) == 0xD8) {
            var pos = 2
            while (pos + 9 < bytes.size) {
                if ((bytes[pos].toInt() and 0xFF) != 0xFF) {
                    pos++
                    continue
                }
                val marker = bytes[pos + 1].toInt() and 0xFF
                if (marker == 0xD8 || marker == 0xD9 || marker in 0xD0..0xD7 || marker == 0x01) {
                    pos += 2
                    continue
                }
                val segLen = ((bytes[pos + 2].toInt() and 0xFF) shl 8) or (bytes[pos + 3].toInt() and 0xFF)
                if (segLen < 2 || pos + 2 + segLen > bytes.size) break
                if (marker in listOf(0xC0, 0xC1, 0xC2, 0xC3)) {
                    val h = ((bytes[pos + 5].toInt() and 0xFF) shl 8) or (bytes[pos + 6].toInt() and 0xFF)
                    val w = ((bytes[pos + 7].toInt() and 0xFF) shl 8) or (bytes[pos + 8].toInt() and 0xFF)
                    if (w > 0 && h > 0) return w to h
                }
                pos += 2 + segLen
            }
        }
        return null
    }

    private fun hasNonOpaquePixelOrFlag(rawPngBytes: ByteArray, bitmap: Bitmap): Boolean {

        if (rawPngBytes.size >= 26) {
            val colorType = rawPngBytes[25].toInt() and 0xFF
            if (colorType == 4 || colorType == 6) return true
        }
        return bitmap.hasAlpha()
    }

    private fun readBigEndianInt(b: ByteArray, offset: Int): Int {
        return ((b[offset].toInt() and 0xFF) shl 24) or
            ((b[offset + 1].toInt() and 0xFF) shl 16) or
            ((b[offset + 2].toInt() and 0xFF) shl 8) or
            (b[offset + 3].toInt() and 0xFF)
    }
}
