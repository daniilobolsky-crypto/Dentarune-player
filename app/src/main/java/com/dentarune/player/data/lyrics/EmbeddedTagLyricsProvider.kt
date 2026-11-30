package com.dentarune.player.data.lyrics

import com.dentarune.player.data.model.TimedLyric
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.Charset

class EmbeddedTagLyricsProvider : LyricsProvider {
    override val name: String = "Embedded Tag"

    override suspend fun fetch(query: LyricsQuery): LyricsCandidate? = withContext(Dispatchers.IO) {
        try {
            if (query.filePath.isBlank()) return@withContext null
            val audioFile = File(query.filePath)
            if (!audioFile.exists() || !audioFile.isFile || !audioFile.canRead()) return@withContext null

            RandomAccessFile(audioFile, "r").use { raf ->
                if (raf.length() < 16L) return@withContext null
                val magic = ByteArray(4)
                raf.readFully(magic)

                if (magic[0] == 'I'.code.toByte() && magic[1] == 'D'.code.toByte() && magic[2] == '3'.code.toByte()) {
                    parseId3v2(raf, query.durationMs)?.let {
                        return@withContext it.withMetadata(
                            title = query.rawTitle,
                            artist = query.rawArtist,
                            album = query.rawAlbum,
                            durationSec = query.durationSec,
                            isTrustedLocalSource = true
                        )
                    }
                }

                if (magic[0] == 'f'.code.toByte() && magic[1] == 'L'.code.toByte() &&
                    magic[2] == 'a'.code.toByte() && magic[3] == 'C'.code.toByte()
                ) {
                    parseFlacVorbisComments(raf, query.durationMs)?.let {
                        return@withContext it.withMetadata(
                            title = query.rawTitle,
                            artist = query.rawArtist,
                            album = query.rawAlbum,
                            durationSec = query.durationSec,
                            isTrustedLocalSource = true
                        )
                    }
                }

                if (magic[0] == 'O'.code.toByte() && magic[1] == 'g'.code.toByte() &&
                    magic[2] == 'g'.code.toByte() && magic[3] == 'S'.code.toByte()
                ) {
                    parseOggVorbisComments(raf, query.durationMs)?.let {
                        return@withContext it.withMetadata(
                            title = query.rawTitle,
                            artist = query.rawArtist,
                            album = query.rawAlbum,
                            durationSec = query.durationSec,
                            isTrustedLocalSource = true
                        )
                    }
                }

                if (raf.length() >= 12L) {
                    raf.seek(4L)
                    val ftyp = ByteArray(4)
                    raf.readFully(ftyp)
                    if (ftyp[0] == 'f'.code.toByte() && ftyp[1] == 't'.code.toByte() &&
                        ftyp[2] == 'y'.code.toByte() && ftyp[3] == 'p'.code.toByte()
                    ) {
                        parseMp4LyricsAtom(raf, query.durationMs)?.let {
                            return@withContext it.withMetadata(
                                title = query.rawTitle,
                                artist = query.rawArtist,
                                album = query.rawAlbum,
                                durationSec = query.durationSec,
                                isTrustedLocalSource = true
                            )
                        }
                    }
                }
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseId3v2(raf: RandomAccessFile, durationMs: Long): LyricsCandidate? {
        raf.seek(3L)
        val versionMajor = raf.readUnsignedByte()
        raf.readUnsignedByte()
        val flags = raf.readUnsignedByte()
        val tagSize = readSyncSafeInt(raf)
        val maxRead = tagSize.toLong().coerceAtMost(raf.length() - 10L).coerceAtMost(16 * 1024 * 1024L)
        if (maxRead <= 10L) return null

        var pos = 10L
        if ((flags and 0x40) != 0 && pos + 4 <= 10L + maxRead) {

            raf.seek(pos)
            val extSize = if (versionMajor == 4) readSyncSafeInt(raf) else raf.readInt()
            pos += if (versionMajor == 4) extSize else (extSize + 4)
        }

        var usltText: String? = null
        var syltLines: List<TimedLyric>? = null

        while (pos + 10L <= 10L + maxRead) {
            raf.seek(pos)
            val frameIdBytes = ByteArray(4)
            raf.readFully(frameIdBytes)
            if (frameIdBytes[0].toInt() == 0) break
            val frameId = String(frameIdBytes, Charsets.ISO_8859_1)
            val frameSize = if (versionMajor == 4) readSyncSafeInt(raf) else raf.readInt()
            raf.readUnsignedShort()
            if (frameSize <= 0 || pos + 10L + frameSize > 10L + maxRead) break

            if (frameId == "USLT" && frameSize <= 256_000) {
                val payload = ByteArray(frameSize)
                raf.readFully(payload)
                decodeUsltPayload(payload)?.let { decoded ->
                    if (decoded.isNotBlank()) usltText = decoded
                }
            } else if (frameId == "SYLT" && frameSize <= 256_000) {
                val payload = ByteArray(frameSize)
                raf.readFully(payload)
                decodeSyltPayload(payload)?.let { lines ->
                    if (lines.isNotEmpty()) syltLines = lines
                }
            }
            pos += 10L + frameSize
        }

        syltLines?.takeIf { it.isNotEmpty() }?.let { lines ->
            val script = LyricsScriptDetector.detectTextScript(lines.joinToString(" ") { it.text })
            return LyricsCandidate(
                lines = lines,
                isSynced = true,
                hasWordTiming = false,
                scriptType = script,
                sourceName = "ID3 SYLT"
            )
        }

        usltText?.takeIf { it.isNotBlank() }?.let { text ->
            return LyricsFormatParser.parseSmart(text, durationMs, "ID3 USLT")
        }
        return null
    }

    private fun decodeUsltPayload(payload: ByteArray): String? {
        if (payload.size < 5) return null
        val encoding = payload[0].toInt() and 0xFF

        var idx = 4
        idx = skipNullTerminatedString(payload, idx, encoding)
        if (idx >= payload.size) return null
        val charset = charsetForId3Encoding(encoding)
        return String(payload, idx, payload.size - idx, charset).trim('\u0000', '\uFEFF', ' ', '\r', '\n')
    }

    private fun decodeSyltPayload(payload: ByteArray): List<TimedLyric>? {
        if (payload.size < 7) return null
        val encoding = payload[0].toInt() and 0xFF

        val timestampFormat = payload[4].toInt() and 0xFF
        if (timestampFormat != 2) return null
        var idx = 6
        idx = skipNullTerminatedString(payload, idx, encoding)
        val charset = charsetForId3Encoding(encoding)
        val lines = mutableListOf<TimedLyric>()

        while (idx < payload.size) {
            val textStart = idx
            val textEnd = findNullTerminator(payload, textStart, encoding)
            val step = if (encoding == 1 || encoding == 2) 2 else 1
            val afterNull = textEnd + step
            if (afterNull + 4 > payload.size) break
            val text = String(payload, textStart, (textEnd - textStart).coerceAtLeast(0), charset)
                .trim('\u0000', '\uFEFF', '\r', '\n', ' ')
            val timeMs = (((payload[afterNull].toInt() and 0xFF) shl 24) or
                ((payload[afterNull + 1].toInt() and 0xFF) shl 16) or
                ((payload[afterNull + 2].toInt() and 0xFF) shl 8) or
                (payload[afterNull + 3].toInt() and 0xFF)).toLong()
            if (text.isNotEmpty() && timeMs >= 0L) {
                lines.add(TimedLyric(timeMs = timeMs, text = text))
            }
            idx = afterNull + 4
        }
        return lines.sortedBy { it.timeMs }.takeIf { it.isNotEmpty() }
    }

    private fun parseFlacVorbisComments(raf: RandomAccessFile, durationMs: Long): LyricsCandidate? {
        var pos = 4L
        val fileLen = raf.length()
        while (pos + 4L <= fileLen) {
            raf.seek(pos)
            val header = raf.readUnsignedByte()
            val isLast = (header and 0x80) != 0
            val blockType = header and 0x7F
            val length = (raf.readUnsignedByte() shl 16) or (raf.readUnsignedByte() shl 8) or raf.readUnsignedByte()
            pos += 4L
            if (length < 0 || pos + length > fileLen) break
            if (blockType == 4 && length <= 512_000) {
                val block = ByteArray(length)
                raf.readFully(block)
                parseVorbisCommentBlock(block, 0, durationMs, "FLAC Tag")?.let { return it }
            }
            if (isLast) break
            pos += length
        }
        return null
    }

    private fun parseOggVorbisComments(raf: RandomAccessFile, durationMs: Long): LyricsCandidate? {
        val inspectSize = raf.length().coerceAtMost(128_000L).toInt()
        raf.seek(0L)
        val buf = ByteArray(inspectSize)
        raf.readFully(buf)

        for (i in 0 until buf.size - 16) {
            if (buf[i].toInt() == 3 &&
                buf[i + 1] == 'v'.code.toByte() &&
                buf[i + 2] == 'o'.code.toByte() &&
                buf[i + 3] == 'r'.code.toByte() &&
                buf[i + 4] == 'b'.code.toByte() &&
                buf[i + 5] == 'i'.code.toByte() &&
                buf[i + 6] == 's'.code.toByte()
            ) {
                parseVorbisCommentBlock(buf, i + 7, durationMs, "Vorbis Tag")?.let { return it }
            } else if (
                buf[i] == 'O'.code.toByte() &&
                buf[i + 1] == 'p'.code.toByte() &&
                buf[i + 2] == 'u'.code.toByte() &&
                buf[i + 3] == 's'.code.toByte() &&
                buf[i + 4] == 'T'.code.toByte() &&
                buf[i + 5] == 'a'.code.toByte() &&
                buf[i + 6] == 'g'.code.toByte() &&
                buf[i + 7] == 's'.code.toByte()
            ) {
                parseVorbisCommentBlock(buf, i + 8, durationMs, "Opus Tag")?.let { return it }
            }
        }
        return null
    }

    private fun parseVorbisCommentBlock(
        bytes: ByteArray,
        startOffset: Int,
        durationMs: Long,
        sourceName: String
    ): LyricsCandidate? {
        var idx = startOffset
        if (idx + 8 > bytes.size) return null
        val vendorLen = readLittleEndianInt(bytes, idx)
        idx += 4 + vendorLen.coerceAtLeast(0)
        if (idx + 4 > bytes.size) return null
        val commentCount = readLittleEndianInt(bytes, idx).coerceIn(0, 500)
        idx += 4

        var syncedText: String? = null
        var unsyncedText: String? = null

        for (c in 0 until commentCount) {
            if (idx + 4 > bytes.size) break
            val len = readLittleEndianInt(bytes, idx)
            idx += 4
            if (len <= 0 || idx + len > bytes.size) break
            val entry = String(bytes, idx, len, Charsets.UTF_8)
            idx += len
            val eq = entry.indexOf('=')
            if (eq > 0) {
                val key = entry.substring(0, eq).trim().uppercase(java.util.Locale.ROOT)
                val value = entry.substring(eq + 1).trim()
                if (value.isNotEmpty()) {
                    when (key) {
                        "LYRICS", "SYNCEDLYRICS" -> syncedText = value
                        "UNSYNCEDLYRICS" -> if (unsyncedText == null) unsyncedText = value
                    }
                }
            }
        }

        val chosen = syncedText ?: unsyncedText ?: return null
        return LyricsFormatParser.parseSmart(chosen, durationMs, sourceName)
    }

    private fun parseMp4LyricsAtom(raf: RandomAccessFile, durationMs: Long): LyricsCandidate? {

        val fileLen = raf.length()
        val regions = mutableListOf(0L to fileLen.coerceAtMost(512_000L).toInt())
        if (fileLen > 512_000L) {
            val tailStart = (fileLen - 512_000L).coerceAtLeast(0L)
            regions.add(tailStart to (fileLen - tailStart).toInt())
        }

        for ((offset, length) in regions) {
            raf.seek(offset)
            val buf = ByteArray(length)
            raf.readFully(buf)

            for (i in 4 until buf.size - 20) {
                if ((buf[i].toInt() and 0xFF) == 0xA9 &&
                    buf[i + 1] == 'l'.code.toByte() &&
                    buf[i + 2] == 'y'.code.toByte() &&
                    buf[i + 3] == 'r'.code.toByte()
                ) {
                    val atomSize = readBigEndianInt(buf, i - 4)
                    if (atomSize in 16..256_000 && (i - 4 + atomSize) <= buf.size) {

                        val dataStart = i + 4
                        if (dataStart + 16 <= i - 4 + atomSize &&
                            buf[dataStart + 4] == 'd'.code.toByte() &&
                            buf[dataStart + 5] == 'a'.code.toByte() &&
                            buf[dataStart + 6] == 't'.code.toByte() &&
                            buf[dataStart + 7] == 'a'.code.toByte()
                        ) {
                            val dataAtomSize = readBigEndianInt(buf, dataStart)
                            val textOffset = dataStart + 16
                            val textLen = (dataAtomSize - 16).coerceAtMost(buf.size - textOffset)
                            if (textLen > 0) {
                                val text = String(buf, textOffset, textLen, Charsets.UTF_8).trim('\u0000', ' ', '\r', '\n')
                                LyricsFormatParser.parseSmart(text, durationMs, "MP4 ©lyr")?.let { return it }
                            }
                        }
                    }
                }
            }
        }
        return null
    }

    private fun readSyncSafeInt(raf: RandomAccessFile): Int {
        val b0 = raf.readUnsignedByte() and 0x7F
        val b1 = raf.readUnsignedByte() and 0x7F
        val b2 = raf.readUnsignedByte() and 0x7F
        val b3 = raf.readUnsignedByte() and 0x7F
        return (b0 shl 21) or (b1 shl 14) or (b2 shl 7) or b3
    }

    private fun readLittleEndianInt(b: ByteArray, offset: Int): Int {
        return (b[offset].toInt() and 0xFF) or
            ((b[offset + 1].toInt() and 0xFF) shl 8) or
            ((b[offset + 2].toInt() and 0xFF) shl 16) or
            ((b[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun readBigEndianInt(b: ByteArray, offset: Int): Int {
        return ((b[offset].toInt() and 0xFF) shl 24) or
            ((b[offset + 1].toInt() and 0xFF) shl 16) or
            ((b[offset + 2].toInt() and 0xFF) shl 8) or
            (b[offset + 3].toInt() and 0xFF)
    }

    private fun charsetForId3Encoding(encoding: Int): Charset = when (encoding) {
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> Charsets.ISO_8859_1
    }

    private fun findNullTerminator(bytes: ByteArray, start: Int, encoding: Int): Int {
        var i = start
        if (encoding == 1 || encoding == 2) {
            while (i + 1 < bytes.size) {
                if (bytes[i].toInt() == 0 && bytes[i + 1].toInt() == 0) return i
                i += 2
            }
            return bytes.size
        } else {
            while (i < bytes.size) {
                if (bytes[i].toInt() == 0) return i
                i++
            }
            return bytes.size
        }
    }

    private fun skipNullTerminatedString(bytes: ByteArray, start: Int, encoding: Int): Int {
        val term = findNullTerminator(bytes, start, encoding)
        val step = if (encoding == 1 || encoding == 2) 2 else 1
        return (term + step).coerceAtMost(bytes.size)
    }
}
