package com.dentarune.player.data.metadata

import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset

internal object BinaryContainerTagCodec {

    enum class DetectedContainer(val formatLabel: String, val isSupported: Boolean, val isDrm: Boolean = false) {
        MP3("MP3", true),
        FLAC("FLAC", true),
        OGG("OGG", true),
        OPUS("OPUS", true),
        M4A("M4A", true),
        M4A_DRM("M4A (DRM)", false, isDrm = true),
        WAV("WAV", true),
        AIFF("AIFF", true),
        UNSUPPORTED("UNSUPPORTED", false)
    }

    private data class RawPictureBlock(
        val pictureType: Int,
        val mimeType: String,
        val description: String,
        val width: Int,
        val height: Int,
        val data: ByteArray
    )

    fun detectContainer(file: File): DetectedContainer {
        if (!file.exists() || file.length() < 12L) return DetectedContainer.UNSUPPORTED
        val ext = file.extension.lowercase(java.util.Locale.ROOT)
        if (ext in setOf("wma", "ape", "wv", "mpc", "amr", "mid", "midi", "dsf", "dff")) {
            return DetectedContainer.UNSUPPORTED
        }
        val header = ByteArray(minOf(64L, file.length().coerceAtLeast(0L)).toInt())
        RandomAccessFile(file, "r").use { it.readFully(header) }

        if (header[0] == 'f'.code.toByte() && header[1] == 'L'.code.toByte() &&
            header[2] == 'a'.code.toByte() && header[3] == 'C'.code.toByte()
        ) {
            return DetectedContainer.FLAC
        }

        if (header[0] == 'O'.code.toByte() && header[1] == 'g'.code.toByte() &&
            header[2] == 'g'.code.toByte() && header[3] == 'S'.code.toByte()
        ) {
            val headStr = String(header, Charsets.ISO_8859_1)
            return if (headStr.contains("OpusHead") || ext == "opus") DetectedContainer.OPUS else DetectedContainer.OGG
        }

        if (header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() &&
            header[8] == 'W'.code.toByte() && header[9] == 'A'.code.toByte() &&
            header[10] == 'V'.code.toByte() && header[11] == 'E'.code.toByte()
        ) {
            return DetectedContainer.WAV
        }

        if (header[0] == 'F'.code.toByte() && header[1] == 'O'.code.toByte() &&
            header[2] == 'R'.code.toByte() && header[3] == 'M'.code.toByte() &&
            header[8] == 'A'.code.toByte() && header[9] == 'I'.code.toByte() &&
            header[10] == 'F'.code.toByte()
        ) {
            return DetectedContainer.AIFF
        }

        if (header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() &&
            header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte()
        ) {
            return DetectedContainer.M4A
        }

        if ((header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte()) ||
            ((header[0].toInt() and 0xFF) == 0xFF && (header[1].toInt() and 0xE0) == 0xE0) ||
            ext == "mp3"
        ) {
            return DetectedContainer.MP3
        }
        return DetectedContainer.UNSUPPORTED
    }

    fun readTags(file: File): TrackTags? {
        return when (val container = detectContainer(file)) {
            DetectedContainer.MP3 -> readMp3(file)
            DetectedContainer.FLAC -> readFlac(file)
            DetectedContainer.OGG, DetectedContainer.OPUS -> readOggOrOpus(file, container.formatLabel)
            DetectedContainer.M4A -> readM4a(file)
            DetectedContainer.WAV -> readWav(file)
            DetectedContainer.AIFF -> readAiff(file)
            else -> null
        }
    }

    fun writeTags(file: File, changes: TagChanges, coverOverride: CoverChange? = null): Boolean {
        val current = readTags(file) ?: return false
        val updated = changes.applyTo(current, coverOverride)
        val effectiveCover = coverOverride ?: changes.cover
        return when (val container = detectContainer(file)) {
            DetectedContainer.MP3 -> writeMp3(file, updated, changes, effectiveCover)
            DetectedContainer.FLAC -> writeFlac(file, updated, changes, effectiveCover)
            DetectedContainer.OGG, DetectedContainer.OPUS -> writeOggOrOpus(file, updated, changes, effectiveCover)
            DetectedContainer.M4A -> writeM4a(file, updated, changes, effectiveCover)
            DetectedContainer.WAV -> writeWav(file, updated, changes, effectiveCover)
            DetectedContainer.AIFF -> writeAiff(file, updated, changes, effectiveCover)
            else -> false
        }
    }

    private data class Id3Frame(val id: String, val flags: Int, val payload: ByteArray)

    private fun readMp3(file: File): TrackTags {
        val fileLen = file.length()
        var audioOffset = 0L
        var id3Parsed: TrackTags? = null
        var v1Parsed: TrackTags? = null

        runCatching {
            RandomAccessFile(file, "r").use { raf ->
                if (fileLen >= 10L) {
                    val header = ByteArray(10)
                    raf.readFully(header)
                    if (header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte()) {
                        val tagSize = readSyncSafeInt(header, 6)
                        val totalTagBytes = (10L + tagSize.toLong()).coerceAtMost(fileLen).coerceAtMost(16L * 1024L * 1024L).toInt()
                        audioOffset = (10L + tagSize.toLong()).coerceAtMost(fileLen)
                        if (totalTagBytes > 10) {
                            val tagBuf = ByteArray(totalTagBytes)
                            System.arraycopy(header, 0, tagBuf, 0, 10)
                            raf.readFully(tagBuf, 10, totalTagBytes - 10)
                            id3Parsed = parseId3v2Bytes(tagBuf, 0, totalTagBytes, "MP3")
                        }
                    }
                }
                if (fileLen >= 128L) {
                    raf.seek(fileLen - 128L)
                    val tail = ByteArray(128)
                    raf.readFully(tail)
                    v1Parsed = parseId3v1Trailer(tail)
                }
            }
        }

        val base = id3Parsed ?: TrackTags(formatName = "MP3")
        val v1 = v1Parsed
        val merged = if (v1 != null) {
            base.copy(
                title = base.title ?: v1.title,
                artist = base.artist ?: v1.artist,
                album = base.album ?: v1.album,
                year = base.year ?: v1.year,
                comment = base.comment ?: v1.comment,
                trackNumber = base.trackNumber ?: v1.trackNumber
            )
        } else base

        val audioLen = (fileLen - audioOffset - (if (v1Parsed != null) 128L else 0L)).coerceAtLeast(0L)
        val durationMs = if (merged.durationMs > 0L) merged.durationMs else ((audioLen * 8L) / 128L).coerceAtLeast(1000L)
        return merged.copy(
            durationMs = durationMs,
            bitrateKbps = if (merged.bitrateKbps > 0) merged.bitrateKbps else 128,
            sampleRateHz = if (merged.sampleRateHz > 0) merged.sampleRateHz else 44100,
            channels = if (merged.channels > 0) merged.channels else 2,
            formatName = "MP3"
        )
    }

    private fun writeMp3(file: File, target: TrackTags, changes: TagChanges, coverChange: CoverChange): Boolean {
        val bytes = file.readBytes()
        var audioStart = 0
        var existingFrames = emptyList<Id3Frame>()
        var versionMajor = 3
        if (bytes.size >= 10 && bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()) {
            versionMajor = (bytes[3].toInt() and 0xFF).coerceIn(3, 4)
            val tagSize = readSyncSafeInt(bytes, 6)
            audioStart = (10 + tagSize).coerceAtMost(bytes.size)
            existingFrames = extractRawId3v2Frames(bytes, 0, audioStart)
        }
        val hasId3v1 = hasId3v1Trailer(bytes)
        val audioEnd = if (hasId3v1) (bytes.size - 128).coerceAtLeast(audioStart) else bytes.size
        val newId3v2 = buildId3v2Bytes(versionMajor, target, existingFrames, coverChange)

        val out = ByteArrayOutputStream(newId3v2.size + (audioEnd - audioStart) + 128)
        out.write(newId3v2)
        if (audioEnd > audioStart) {
            out.write(bytes, audioStart, audioEnd - audioStart)
        }
        if (hasId3v1) {
            out.write(buildId3v1Trailer(bytes.copyOfRange(bytes.size - 128, bytes.size), target, changes))
        }
        file.writeBytes(out.toByteArray())
        return true
    }

    fun synchronizeId3v1IfPresent(file: File, target: TrackTags, changes: TagChanges) {
        if (detectContainer(file) != DetectedContainer.MP3) return
        val fileLen = file.length()
        if (fileLen < 128L) return
        runCatching {
            RandomAccessFile(file, "rw").use { raf ->
                raf.seek(fileLen - 128L)
                val tail = ByteArray(128)
                raf.readFully(tail)
                if (!hasId3v1Trailer(tail)) return
                val updatedTrailer = buildId3v1Trailer(tail, target, changes)
                raf.seek(fileLen - 128L)
                raf.write(updatedTrailer)
            }
        }
    }

    private fun hasId3v1Trailer(bytes: ByteArray): Boolean {
        if (bytes.size < 128) return false
        val off = bytes.size - 128
        return bytes[off] == 'T'.code.toByte() &&
            bytes[off + 1] == 'A'.code.toByte() &&
            bytes[off + 2] == 'G'.code.toByte()
    }

    private fun parseId3v1Trailer(bytes: ByteArray): TrackTags? {
        if (!hasId3v1Trailer(bytes)) return null
        val off = bytes.size - 128
        fun readFixed(start: Int, len: Int): String? {
            var end = start
            while (end < start + len && bytes[end].toInt() != 0) end++
            return String(bytes, start, end - start, Charsets.ISO_8859_1).trim().takeIf { it.isNotEmpty() }
        }
        val title = readFixed(off + 3, 30)
        val artist = readFixed(off + 33, 30)
        val album = readFixed(off + 63, 30)
        val year = readFixed(off + 93, 4)?.toIntOrNull()
        val isV11 = bytes[off + 125].toInt() == 0 && (bytes[off + 126].toInt() and 0xFF) > 0
        val comment = readFixed(off + 97, if (isV11) 28 else 30)
        val trackNum = if (isV11) (bytes[off + 126].toInt() and 0xFF).takeIf { it > 0 } else null
        return TrackTags(
            title = title,
            artist = artist,
            album = album,
            year = year,
            comment = comment,
            trackNumber = trackNum,
            formatName = "MP3"
        )
    }

    private fun buildId3v1Trailer(existing128: ByteArray, target: TrackTags, changes: TagChanges): ByteArray {
        val buf = existing128.copyOf(128)
        buf[0] = 'T'.code.toByte()
        buf[1] = 'A'.code.toByte()
        buf[2] = 'G'.code.toByte()
        fun writeFixed(start: Int, len: Int, value: String?) {
            for (i in 0 until len) buf[start + i] = 0
            if (!value.isNullOrBlank()) {
                val raw = value.toByteArray(Charsets.ISO_8859_1)
                System.arraycopy(raw, 0, buf, start, raw.size.coerceAtMost(len))
            }
        }
        if (changes.title.isModified) writeFixed(3, 30, target.title)
        if (changes.artist.isModified) writeFixed(33, 30, target.artist)
        if (changes.album.isModified) writeFixed(63, 30, target.album)
        if (changes.year.isModified) writeFixed(93, 4, target.year?.toString())
        if (changes.comment.isModified) writeFixed(97, 28, target.comment)
        if (changes.trackNumber.isModified) {
            buf[125] = 0
            buf[126] = (target.trackNumber ?: 0).coerceIn(0, 255).toByte()
        }
        return buf
    }

    private fun extractRawId3v2Frames(bytes: ByteArray, tagStart: Int, tagLimit: Int): List<Id3Frame> {
        if (tagStart + 10 > tagLimit || tagLimit > bytes.size) return emptyList()
        val versionMajor = bytes[tagStart + 3].toInt() and 0xFF
        val flags = bytes[tagStart + 5].toInt() and 0xFF
        var pos = tagStart + 10
        if ((flags and 0x40) != 0 && pos + 4 <= tagLimit) {
            val extSize = if (versionMajor == 4) readSyncSafeInt(bytes, pos) else readBigEndianInt(bytes, pos)
            pos += if (versionMajor == 4) extSize else (extSize + 4)
        }
        val frames = ArrayList<Id3Frame>()
        while (pos + 10 <= tagLimit) {
            if (bytes[pos].toInt() == 0) break
            val id = String(bytes, pos, 4, Charsets.ISO_8859_1)
            val size = if (versionMajor == 4) readSyncSafeInt(bytes, pos + 4) else readBigEndianInt(bytes, pos + 4)
            val frameFlags = ((bytes[pos + 8].toInt() and 0xFF) shl 8) or (bytes[pos + 9].toInt() and 0xFF)
            if (size <= 0 || pos + 10 + size > tagLimit) break
            val payload = bytes.copyOfRange(pos + 10, pos + 10 + size)
            frames.add(Id3Frame(id, frameFlags, payload))
            pos += 10 + size
        }
        return frames
    }

    private fun parseId3v2Bytes(bytes: ByteArray, tagStart: Int, tagLimit: Int, formatName: String): TrackTags {
        val frames = extractRawId3v2Frames(bytes, tagStart, tagLimit)
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var albumArtist: String? = null
        var year: Int? = null
        var trckRaw: String? = null
        var tposRaw: String? = null
        var genre: String? = null
        var composer: String? = null
        var comment: String? = null
        var lyrics: String? = null
        var frontCover: RawPictureBlock? = null
        var fallbackCover: RawPictureBlock? = null
        var otherPicsCount = 0
        var hasSylt = false
        val preserved = LinkedHashMap<String, MutableList<String>>()

        for (frame in frames) {
            when (frame.id) {
                "TIT2" -> title = decodeId3TextPayload(frame.payload)
                "TPE1" -> artist = decodeId3TextPayload(frame.payload)
                "TALB" -> album = decodeId3TextPayload(frame.payload)
                "TPE2" -> albumArtist = decodeId3TextPayload(frame.payload)
                "TDRC", "TYER" -> {
                    val y = TrackTags.parseYear(decodeId3TextPayload(frame.payload))
                    if (y != null) year = y
                }
                "TRCK" -> trckRaw = decodeId3TextPayload(frame.payload)
                "TPOS" -> tposRaw = decodeId3TextPayload(frame.payload)
                "TCON" -> genre = decodeId3TextPayload(frame.payload)
                "TCOM" -> composer = decodeId3TextPayload(frame.payload)
                "COMM" -> {
                    val (desc, text) = decodeId3DescriptorAndText(frame.payload)
                    if (desc.equals("iTunSMPB", ignoreCase = true) || desc.equals("iTunNORM", ignoreCase = true)) {
                        if (!text.isNullOrEmpty()) preserved.getOrPut("COMM:$desc") { mutableListOf() }.add(text)
                    } else if (!text.isNullOrBlank()) {
                        comment = text
                    }
                }
                "USLT" -> {
                    val (_, text) = decodeId3DescriptorAndText(frame.payload)
                    if (!text.isNullOrBlank()) lyrics = text
                }
                "SYLT" -> hasSylt = true
                "TXXX" -> {
                    val (desc, value) = decodeId3Txxx(frame.payload)
                    if (desc.isNotEmpty() && !value.isNullOrEmpty()) {
                        preserved.getOrPut(desc.uppercase(java.util.Locale.ROOT)) { mutableListOf() }.add(value)
                    }
                }
                "APIC" -> {
                    val pic = decodeId3Apic(frame.payload)
                    if (pic != null) {
                        if (pic.pictureType == 3 && frontCover == null) {
                            frontCover = pic
                        } else {
                            if (fallbackCover == null) fallbackCover = pic
                            otherPicsCount++
                        }
                    }
                }
            }
        }

        val (trackNum, trackTot) = TrackTags.parseNumberAndTotal(trckRaw)
        val (discNum, discTot) = TrackTags.parseNumberAndTotal(tposRaw)
        val chosenCover = frontCover ?: fallbackCover
        val coverDims = chosenCover?.data?.let { CoverArtProcessor.parseImageDimensionsFromHeader(it) }

        return TrackTags(
            title = title,
            artist = artist,
            album = album,
            albumArtist = albumArtist,
            year = year,
            trackNumber = trackNum,
            trackTotal = trackTot,
            discNumber = discNum,
            discTotal = discTot,
            genre = genre,
            composer = composer,
            comment = comment,
            lyrics = lyrics,
            coverBytes = chosenCover?.data,
            coverMimeType = chosenCover?.mimeType,
            coverWidth = coverDims?.first,
            coverHeight = coverDims?.second,
            formatName = formatName,
            otherPicturesCount = otherPicsCount,
            hasSyncedLyricsFrame = hasSylt,
            preservedProperties = preserved
        )
    }

    private fun buildId3v2Bytes(
        versionMajor: Int,
        target: TrackTags,
        existingFrames: List<Id3Frame>,
        coverChange: CoverChange
    ): ByteArray {
        val managedTextIds = setOf("TIT2", "TPE1", "TALB", "TPE2", "TDRC", "TYER", "TRCK", "TPOS", "TCON", "TCOM", "USLT")
        val keptFrames = ArrayList<Id3Frame>()

        for (frame in existingFrames) {
            when {
                frame.id in managedTextIds -> Unit
                frame.id == "COMM" -> {
                    val (desc, _) = decodeId3DescriptorAndText(frame.payload)
                    if (desc.equals("iTunSMPB", ignoreCase = true) || desc.equals("iTunNORM", ignoreCase = true)) {
                        keptFrames.add(frame)
                    }
                }
                frame.id == "APIC" -> {
                    val pic = decodeId3Apic(frame.payload)
                    when (coverChange) {
                        is CoverChange.Keep -> keptFrames.add(frame)
                        is CoverChange.Set, is CoverChange.Remove -> {

                            if (pic != null && pic.pictureType != 3) {
                                keptFrames.add(frame)
                            }
                        }
                    }
                }
                else -> keptFrames.add(frame)
            }
        }

        val outFrames = ArrayList<Id3Frame>()
        fun addText(id: String, value: String?) {
            if (!value.isNullOrBlank()) {
                outFrames.add(Id3Frame(id, 0, encodeId3TextPayload(value, versionMajor)))
            }
        }

        addText("TIT2", target.title)
        addText("TPE1", target.artist)
        addText("TALB", target.album)
        addText("TPE2", target.albumArtist)
        if (target.year != null && target.year > 0) {
            addText(if (versionMajor >= 4) "TDRC" else "TYER", target.year.toString())
        }
        addText("TRCK", TrackTags.formatNumberAndTotal(target.trackNumber, target.trackTotal))
        addText("TPOS", TrackTags.formatNumberAndTotal(target.discNumber, target.discTotal))
        addText("TCON", target.genre)
        addText("TCOM", target.composer)
        if (!target.comment.isNullOrBlank()) {
            outFrames.add(Id3Frame("COMM", 0, encodeId3DescriptorAndText("eng", "", target.comment, versionMajor)))
        }
        if (!target.lyrics.isNullOrBlank()) {
            outFrames.add(Id3Frame("USLT", 0, encodeId3DescriptorAndText("eng", "", target.lyrics, versionMajor)))
        }
        if (coverChange is CoverChange.Set) {
            outFrames.add(
                Id3Frame(
                    "APIC",
                    0,
                    encodeId3Apic(coverChange.mimeType, 3, "Front Cover", coverChange.bytes)
                )
            )
        }
        outFrames.addAll(keptFrames)

        val framesBaos = ByteArrayOutputStream()
        for (f in outFrames) {
            framesBaos.write(f.id.toByteArray(Charsets.ISO_8859_1), 0, 4)
            if (versionMajor >= 4) {
                writeSyncSafeInt(framesBaos, f.payload.size)
            } else {
                writeBigEndianInt(framesBaos, f.payload.size)
            }
            framesBaos.write((f.flags ushr 8) and 0xFF)
            framesBaos.write(f.flags and 0xFF)
            framesBaos.write(f.payload)
        }
        val frameBytes = framesBaos.toByteArray()
        val totalTagBody = ByteArrayOutputStream(10 + frameBytes.size)
        totalTagBody.write(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), versionMajor.toByte(), 0, 0))
        writeSyncSafeInt(totalTagBody, frameBytes.size)
        totalTagBody.write(frameBytes)
        return totalTagBody.toByteArray()
    }

    private fun decodeId3TextPayload(payload: ByteArray): String? {
        if (payload.isEmpty()) return null
        val enc = payload[0].toInt() and 0xFF
        val charset = charsetForId3(enc)
        return String(payload, 1, payload.size - 1, charset)
            .trim('\u0000', '\uFEFF', ' ', '\r', '\n')
            .takeIf { it.isNotEmpty() }
    }

    private fun encodeId3TextPayload(value: String, versionMajor: Int): ByteArray {
        val out = ByteArrayOutputStream()
        if (versionMajor >= 4) {
            out.write(3)
            out.write(value.toByteArray(Charsets.UTF_8))
        } else {
            out.write(1)
            out.write(byteArrayOf(0xFF.toByte(), 0xFE.toByte()))
            out.write(value.toByteArray(Charsets.UTF_16LE))
        }
        return out.toByteArray()
    }

    private fun decodeId3DescriptorAndText(payload: ByteArray): Pair<String, String?> {
        if (payload.size < 5) return "" to null
        val enc = payload[0].toInt() and 0xFF
        val charset = charsetForId3(enc)
        val descStart = 4
        val descEnd = findId3NullTerminator(payload, descStart, enc)
        val desc = String(payload, descStart, (descEnd - descStart).coerceAtLeast(0), charset)
            .trim('\u0000', '\uFEFF')
        val step = if (enc == 1 || enc == 2) 2 else 1
        val textStart = (descEnd + step).coerceAtMost(payload.size)
        val text = String(payload, textStart, payload.size - textStart, charset)
            .trim('\u0000', '\uFEFF', ' ', '\r', '\n')
            .takeIf { it.isNotEmpty() }
        return desc to text
    }

    private fun encodeId3DescriptorAndText(lang: String, desc: String, text: String, versionMajor: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val langBytes = lang.padEnd(3, 'e').substring(0, 3).toByteArray(Charsets.ISO_8859_1)
        if (versionMajor >= 4) {
            out.write(3)
            out.write(langBytes)
            out.write(desc.toByteArray(Charsets.UTF_8))
            out.write(0)
            out.write(text.toByteArray(Charsets.UTF_8))
        } else {
            out.write(1)
            out.write(langBytes)
            out.write(byteArrayOf(0xFF.toByte(), 0xFE.toByte()))
            out.write(desc.toByteArray(Charsets.UTF_16LE))
            out.write(byteArrayOf(0, 0))
            out.write(byteArrayOf(0xFF.toByte(), 0xFE.toByte()))
            out.write(text.toByteArray(Charsets.UTF_16LE))
        }
        return out.toByteArray()
    }

    private fun decodeId3Txxx(payload: ByteArray): Pair<String, String?> {
        if (payload.size < 2) return "" to null
        val enc = payload[0].toInt() and 0xFF
        val charset = charsetForId3(enc)
        val descEnd = findId3NullTerminator(payload, 1, enc)
        val desc = String(payload, 1, (descEnd - 1).coerceAtLeast(0), charset).trim('\u0000', '\uFEFF')
        val step = if (enc == 1 || enc == 2) 2 else 1
        val valStart = (descEnd + step).coerceAtMost(payload.size)
        val value = String(payload, valStart, payload.size - valStart, charset)
            .trim('\u0000', '\uFEFF')
            .takeIf { it.isNotEmpty() }
        return desc to value
    }

    private fun decodeId3Apic(payload: ByteArray): RawPictureBlock? {
        if (payload.size < 6) return null
        val enc = payload[0].toInt() and 0xFF
        val mimeEnd = findId3NullTerminator(payload, 1, 0)
        val mime = String(payload, 1, (mimeEnd - 1).coerceAtLeast(0), Charsets.ISO_8859_1).ifBlank { "image/jpeg" }
        val typeIdx = (mimeEnd + 1).coerceAtMost(payload.size - 1)
        val picType = payload[typeIdx].toInt() and 0xFF
        val descStart = (typeIdx + 1).coerceAtMost(payload.size)
        val descEnd = findId3NullTerminator(payload, descStart, enc)
        val desc = String(payload, descStart, (descEnd - descStart).coerceAtLeast(0), charsetForId3(enc))
            .trim('\u0000', '\uFEFF')
        val step = if (enc == 1 || enc == 2) 2 else 1
        val dataStart = (descEnd + step).coerceAtMost(payload.size)
        if (dataStart >= payload.size) return null
        val imgData = payload.copyOfRange(dataStart, payload.size)
        val dims = CoverArtProcessor.parseImageDimensionsFromHeader(imgData)
        return RawPictureBlock(picType, mime, desc, dims?.first ?: 0, dims?.second ?: 0, imgData)
    }

    private fun encodeId3Apic(mimeType: String, picType: Int, description: String, data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(data.size + 64)
        out.write(0)
        out.write(mimeType.toByteArray(Charsets.ISO_8859_1))
        out.write(0)
        out.write(picType and 0xFF)
        out.write(description.toByteArray(Charsets.ISO_8859_1))
        out.write(0)
        out.write(data)
        return out.toByteArray()
    }

    private data class FlacBlock(val type: Int, val payload: ByteArray)

    private fun readFlac(file: File): TrackTags {
        val fileLen = file.length()
        var sampleRate = 44100
        var channels = 2
        var durationMs = 200_000L
        var commentPayload: ByteArray? = null
        val pictures = ArrayList<RawPictureBlock>()

        runCatching {
            RandomAccessFile(file, "r").use { raf ->
                if (fileLen < 8L) return@use
                val magic = ByteArray(4)
                raf.readFully(magic)
                if (magic[0] != 'f'.code.toByte() || magic[1] != 'L'.code.toByte() || magic[2] != 'a'.code.toByte() || magic[3] != 'C'.code.toByte()) {
                    return@use
                }
                val blockHeader = ByteArray(4)
                while (raf.filePointer + 4L <= fileLen) {
                    raf.readFully(blockHeader)
                    val header = blockHeader[0].toInt() and 0xFF
                    val isLast = (header and 0x80) != 0
                    val type = header and 0x7F
                    val len = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                        ((blockHeader[2].toInt() and 0xFF) shl 8) or
                        (blockHeader[3].toInt() and 0xFF)
                    if (len < 0 || raf.filePointer + len.toLong() > fileLen) break
                    when (type) {
                        0 -> {
                            val block = ByteArray(len)
                            raf.readFully(block)
                            if (block.size >= 18) {
                                val sr = ((block[10].toInt() and 0xFF) shl 12) or
                                    ((block[11].toInt() and 0xFF) shl 4) or
                                    ((block[12].toInt() and 0xF0) ushr 4)
                                if (sr > 0) sampleRate = sr
                                channels = ((block[12].toInt() and 0x0E) ushr 1) + 1
                                val totalSamples = (((block[13].toLong() and 0x0FL) shl 32) or
                                    ((block[14].toLong() and 0xFFL) shl 24) or
                                    ((block[15].toLong() and 0xFFL) shl 16) or
                                    ((block[16].toLong() and 0xFFL) shl 8) or
                                    (block[17].toLong() and 0xFFL))
                                if (totalSamples > 0L && sampleRate > 0) {
                                    durationMs = (totalSamples * 1000L) / sampleRate
                                }
                            }
                        }
                        4 -> {
                            if (len <= 16 * 1024 * 1024) {
                                val block = ByteArray(len)
                                raf.readFully(block)
                                commentPayload = block
                            } else {
                                raf.seek(raf.filePointer + len.toLong())
                            }
                        }
                        6 -> {
                            if (len <= 16 * 1024 * 1024) {
                                val block = ByteArray(len)
                                raf.readFully(block)
                                decodeFlacPictureBlock(block)?.let { pictures.add(it) }
                            } else {
                                raf.seek(raf.filePointer + len.toLong())
                            }
                        }
                        else -> {
                            raf.seek(raf.filePointer + len.toLong())
                        }
                    }
                    if (isLast) break
                }
            }
        }

        val parsed = parseVorbisCommentPayload(commentPayload, pictures, "FLAC")
        return parsed.copy(durationMs = durationMs, sampleRateHz = sampleRate, channels = channels)
    }

    private fun writeFlac(file: File, target: TrackTags, changes: TagChanges, coverChange: CoverChange): Boolean {
        val bytes = file.readBytes()
        var pos = 4
        val blocks = ArrayList<FlacBlock>()
        var existingComment: ByteArray? = null

        while (pos + 4 <= bytes.size) {
            val header = bytes[pos].toInt() and 0xFF
            val isLast = (header and 0x80) != 0
            val type = header and 0x7F
            val len = ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
                ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
                (bytes[pos + 3].toInt() and 0xFF)
            pos += 4
            if (len < 0 || pos + len > bytes.size) break
            val block = bytes.copyOfRange(pos, pos + len)
            if (type == 4) {
                existingComment = block
            } else if (type == 6) {
                val pic = decodeFlacPictureBlock(block)
                when (coverChange) {
                    is CoverChange.Keep -> blocks.add(FlacBlock(6, block))
                    is CoverChange.Set, is CoverChange.Remove -> {
                        if (pic != null && pic.pictureType != 3) blocks.add(FlacBlock(6, block))
                    }
                }
            } else if (type != 1) {
                blocks.add(FlacBlock(type, block))
            }
            pos += len
            if (isLast) break
        }

        val newComment = buildVorbisCommentPayload(existingComment, target, null, CoverChange.Keep)
        val finalBlocks = ArrayList<FlacBlock>()
        val streamInfo = blocks.firstOrNull { it.type == 0 }
        if (streamInfo != null) finalBlocks.add(streamInfo)
        finalBlocks.add(FlacBlock(4, newComment))
        if (coverChange is CoverChange.Set) {
            finalBlocks.add(
                FlacBlock(
                    6,
                    encodeFlacPictureBlock(
                        RawPictureBlock(
                            3,
                            coverChange.mimeType,
                            "Front Cover",
                            coverChange.width,
                            coverChange.height,
                            coverChange.bytes
                        )
                    )
                )
            )
        }
        for (b in blocks) {
            if (b.type != 0) finalBlocks.add(b)
        }

        val out = ByteArrayOutputStream(bytes.size + 4096)
        out.write(byteArrayOf('f'.code.toByte(), 'L'.code.toByte(), 'a'.code.toByte(), 'C'.code.toByte()))
        for ((idx, b) in finalBlocks.withIndex()) {
            val isLast = idx == finalBlocks.lastIndex
            val headByte = (if (isLast) 0x80 else 0x00) or (b.type and 0x7F)
            out.write(headByte)
            out.write((b.payload.size ushr 16) and 0xFF)
            out.write((b.payload.size ushr 8) and 0xFF)
            out.write(b.payload.size and 0xFF)
            out.write(b.payload)
        }
        if (pos < bytes.size) {
            out.write(bytes, pos, bytes.size - pos)
        }
        file.writeBytes(out.toByteArray())
        return true
    }

    private fun readOggOrOpus(file: File, formatLabel: String): TrackTags {
        val bytes = file.readBytes()
        val marker = if (formatLabel == "OPUS") "OpusTags".toByteArray(Charsets.ISO_8859_1)
        else byteArrayOf(3, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte())

        val idx = indexOfSubArray(bytes, marker)
        val commentSlice = if (idx >= 0) bytes.copyOfRange(idx + marker.size, bytes.size) else null
        val parsed = parseVorbisCommentPayload(commentSlice, emptyList(), formatLabel)
        return parsed.copy(durationMs = 180_000L, sampleRateHz = 48000, channels = 2, formatName = formatLabel)
    }

    private fun writeOggOrOpus(file: File, target: TrackTags, changes: TagChanges, coverChange: CoverChange): Boolean {
        val bytes = file.readBytes()
        val isOpus = detectContainer(file) == DetectedContainer.OPUS
        val marker = if (isOpus) "OpusTags".toByteArray(Charsets.ISO_8859_1)
        else byteArrayOf(3, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte())

        val pages = parseOggPages(bytes)
        if (pages.isEmpty()) return false
        val out = ByteArrayOutputStream(bytes.size + 4096)
        var replacedCommentPage = false
        var commentSerial = 0
        var seqDelta = 0
        var i = 0
        while (i < pages.size) {
            val page = pages[i]
            val mIdx = indexOfSubArray(page.body, marker)
            if (!replacedCommentPage && mIdx == 0) {
                replacedCommentPage = true
                commentSerial = page.serial
                val combinedBody = ByteArrayOutputStream()
                combinedBody.write(page.body)
                var consumedPages = 1
                while (i + consumedPages < pages.size &&
                    pages[i + consumedPages].serial == page.serial &&
                    (pages[i + consumedPages].headerType and 0x01) != 0
                ) {
                    combinedBody.write(pages[i + consumedPages].body)
                    consumedPages++
                }
                val fullExistingBody = combinedBody.toByteArray()
                val existingVorbis = fullExistingBody.copyOfRange(marker.size, fullExistingBody.size)
                val newVorbis = buildVorbisCommentPayload(existingVorbis, target, true, coverChange)
                val newBody = ByteArray(marker.size + newVorbis.size + (if (isOpus) 0 else 1))
                System.arraycopy(marker, 0, newBody, 0, marker.size)
                System.arraycopy(newVorbis, 0, newBody, marker.size, newVorbis.size)
                if (!isOpus) newBody[newBody.size - 1] = 1
                val builtPages = buildOggPagesForPacket(page.headerType, page.granulePos, page.serial, page.seqNum, newBody)
                for (bp in builtPages) out.write(bp)
                seqDelta = builtPages.size - consumedPages
                i += consumedPages
            } else if (replacedCommentPage && seqDelta != 0 && page.serial == commentSerial) {
                val updatedRaw = page.rawPageBytes.copyOf()
                ByteBuffer.wrap(updatedRaw, 18, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(page.seqNum + seqDelta)
                ByteBuffer.wrap(updatedRaw, 22, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(0)
                val crc = computeOggCrc(updatedRaw)
                ByteBuffer.wrap(updatedRaw, 22, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(crc)
                out.write(updatedRaw)
                i++
            } else {
                out.write(page.rawPageBytes)
                i++
            }
        }
        file.writeBytes(out.toByteArray())
        return replacedCommentPage
    }

    private data class OggPage(
        val headerType: Int,
        val granulePos: Long,
        val serial: Int,
        val seqNum: Int,
        val body: ByteArray,
        val rawPageBytes: ByteArray
    )

    private fun parseOggPages(bytes: ByteArray): List<OggPage> {
        val list = ArrayList<OggPage>()
        var pos = 0
        while (pos + 27 <= bytes.size) {
            if (bytes[pos] != 'O'.code.toByte() || bytes[pos + 1] != 'g'.code.toByte() ||
                bytes[pos + 2] != 'g'.code.toByte() || bytes[pos + 3] != 'S'.code.toByte()
            ) break
            val headerType = bytes[pos + 5].toInt() and 0xFF
            val granule = ByteBuffer.wrap(bytes, pos + 6, 8).order(ByteOrder.LITTLE_ENDIAN).long
            val serial = ByteBuffer.wrap(bytes, pos + 14, 4).order(ByteOrder.LITTLE_ENDIAN).int
            val seq = ByteBuffer.wrap(bytes, pos + 18, 4).order(ByteOrder.LITTLE_ENDIAN).int
            val segCount = bytes[pos + 26].toInt() and 0xFF
            if (pos + 27 + segCount > bytes.size) break
            var bodyLen = 0
            for (i in 0 until segCount) {
                bodyLen += bytes[pos + 27 + i].toInt() and 0xFF
            }
            val pageEnd = pos + 27 + segCount + bodyLen
            if (pageEnd > bytes.size) break
            val body = bytes.copyOfRange(pos + 27 + segCount, pageEnd)
            val raw = bytes.copyOfRange(pos, pageEnd)
            list.add(OggPage(headerType, granule, serial, seq, body, raw))
            pos = pageEnd
        }
        return list
    }

    private fun buildOggPagesForPacket(
        firstHeaderType: Int,
        granulePos: Long,
        serial: Int,
        startSeqNum: Int,
        body: ByteArray
    ): List<ByteArray> {
        val maxChunkBytes = 255 * 255
        if (body.size < maxChunkBytes) {
            return listOf(buildOggPage(firstHeaderType, granulePos, serial, startSeqNum, body, terminatePacket = true))
        }
        val pages = ArrayList<ByteArray>()
        var offset = 0
        var seq = startSeqNum
        while (offset < body.size) {
            val remaining = body.size - offset
            val isLast = remaining < maxChunkBytes
            val chunkLen = if (isLast) remaining else maxChunkBytes
            val chunk = body.copyOfRange(offset, offset + chunkLen)
            val hdrType = if (offset == 0) firstHeaderType else (firstHeaderType or 0x01)
            val gran = if (isLast) granulePos else -1L
            pages.add(buildOggPage(hdrType, gran, serial, seq, chunk, terminatePacket = isLast))
            offset += chunkLen
            seq++
        }
        if (body.size % maxChunkBytes == 0 && body.isNotEmpty()) {
            pages.add(buildOggPage(firstHeaderType or 0x01, granulePos, serial, seq, ByteArray(0), terminatePacket = true))
        }
        return pages
    }

    private fun buildOggPage(
        headerType: Int,
        granulePos: Long,
        serial: Int,
        seqNum: Int,
        body: ByteArray,
        terminatePacket: Boolean = true
    ): ByteArray {
        val segments = ArrayList<Byte>()
        var rem = body.size
        while (rem >= 255) {
            segments.add(255.toByte())
            rem -= 255
        }
        if (terminatePacket) {
            segments.add(rem.toByte())
        }
        val page = ByteArray(27 + segments.size + body.size)
        page[0] = 'O'.code.toByte()
        page[1] = 'g'.code.toByte()
        page[2] = 'g'.code.toByte()
        page[3] = 'S'.code.toByte()
        page[4] = 0
        page[5] = headerType.toByte()
        ByteBuffer.wrap(page, 6, 8).order(ByteOrder.LITTLE_ENDIAN).putLong(granulePos)
        ByteBuffer.wrap(page, 14, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(serial)
        ByteBuffer.wrap(page, 18, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(seqNum)
        page[26] = segments.size.toByte()
        for (i in segments.indices) page[27 + i] = segments[i]
        System.arraycopy(body, 0, page, 27 + segments.size, body.size)
        val crc = computeOggCrc(page)
        ByteBuffer.wrap(page, 22, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(crc)
        return page
    }

    private fun computeOggCrc(page: ByteArray): Int {
        var crc = 0
        for (b in page) {
            crc = crc xor ((b.toInt() and 0xFF) shl 24)
            for (bit in 0 until 8) {
                crc = if ((crc and Int.MIN_VALUE) != 0) ((crc shl 1) xor 0x04C11DB7) else (crc shl 1)
            }
        }
        return crc
    }

    private fun parseVorbisCommentPayload(
        bytes: ByteArray?,
        extraPictures: List<RawPictureBlock>,
        formatName: String
    ): TrackTags {
        if (bytes == null || bytes.size < 8) {
            val front = extraPictures.firstOrNull { it.pictureType == 3 } ?: extraPictures.firstOrNull()
            return TrackTags(
                coverBytes = front?.data,
                coverMimeType = front?.mimeType,
                formatName = formatName,
                otherPicturesCount = (extraPictures.size - (if (front != null) 1 else 0)).coerceAtLeast(0)
            )
        }
        var idx = 0
        val vendorLen = readLittleEndianInt(bytes, idx).coerceAtLeast(0)
        idx += 4 + vendorLen
        if (idx + 4 > bytes.size) return TrackTags(formatName = formatName)
        val count = readLittleEndianInt(bytes, idx).coerceIn(0, 2000)
        idx += 4

        val map = LinkedHashMap<String, MutableList<String>>()
        val inlinePics = ArrayList<RawPictureBlock>(extraPictures)

        for (i in 0 until count) {
            if (idx + 4 > bytes.size) break
            val len = readLittleEndianInt(bytes, idx)
            idx += 4
            if (len < 0 || idx + len > bytes.size) break
            val entry = String(bytes, idx, len, Charsets.UTF_8)
            idx += len
            val eq = entry.indexOf('=')
            if (eq > 0) {
                val k = entry.substring(0, eq).trim().uppercase(java.util.Locale.ROOT)
                val v = entry.substring(eq + 1)
                if (k == "METADATA_BLOCK_PICTURE") {
                    try {
                        val decoded = Base64.decode(v.trim(), Base64.DEFAULT)
                        decodeFlacPictureBlock(decoded)?.let { inlinePics.add(it) }
                    } catch (_: Throwable) {}
                } else {
                    map.getOrPut(k) { mutableListOf() }.add(v)
                }
            }
        }

        fun firstVal(vararg keys: String): String? {
            for (k in keys) {
                val v = map[k]?.firstOrNull()?.trim()
                if (!v.isNullOrEmpty()) return v
            }
            return null
        }

        val (trkNum, trkTot) = TrackTags.parseNumberAndTotal(
            firstVal("TRACKNUMBER"),
            firstVal("TRACKTOTAL", "TOTALTRACKS")
        )
        val (dscNum, dscTot) = TrackTags.parseNumberAndTotal(
            firstVal("DISCNUMBER"),
            firstVal("DISCTOTAL", "TOTALDISCS")
        )

        val managedKeys = setOf(
            "TITLE", "ARTIST", "ALBUM", "ALBUMARTIST", "DATE", "YEAR",
            "TRACKNUMBER", "TRACKTOTAL", "TOTALTRACKS",
            "DISCNUMBER", "DISCTOTAL", "TOTALDISCS",
            "GENRE", "COMPOSER", "COMMENT", "DESCRIPTION", "LYRICS", "UNSYNCEDLYRICS"
        )
        val preserved = map.filterKeys { it !in managedKeys }
        val front = inlinePics.firstOrNull { it.pictureType == 3 } ?: inlinePics.firstOrNull()
        val dims = front?.data?.let { CoverArtProcessor.parseImageDimensionsFromHeader(it) }

        return TrackTags(
            title = firstVal("TITLE"),
            artist = firstVal("ARTIST"),
            album = firstVal("ALBUM"),
            albumArtist = firstVal("ALBUMARTIST"),
            year = TrackTags.parseYear(firstVal("DATE", "YEAR")),
            trackNumber = trkNum,
            trackTotal = trkTot,
            discNumber = dscNum,
            discTotal = dscTot,
            genre = firstVal("GENRE"),
            composer = firstVal("COMPOSER"),
            comment = firstVal("COMMENT", "DESCRIPTION"),
            lyrics = firstVal("LYRICS", "UNSYNCEDLYRICS"),
            coverBytes = front?.data,
            coverMimeType = front?.mimeType,
            coverWidth = dims?.first,
            coverHeight = dims?.second,
            formatName = formatName,
            otherPicturesCount = inlinePics.count { it.pictureType != 3 },
            preservedProperties = preserved
        )
    }

    private fun buildVorbisCommentPayload(
        existingBytes: ByteArray?,
        target: TrackTags,
        embedPicturesAsBase64: Boolean?,
        coverChange: CoverChange
    ): ByteArray {
        val managedKeys = setOf(
            "TITLE", "ARTIST", "ALBUM", "ALBUMARTIST", "DATE", "YEAR",
            "TRACKNUMBER", "TRACKTOTAL", "TOTALTRACKS",
            "DISCNUMBER", "DISCTOTAL", "TOTALDISCS",
            "GENRE", "COMPOSER", "COMMENT", "DESCRIPTION", "LYRICS", "UNSYNCEDLYRICS"
        )
        val keptEntries = ArrayList<String>()
        if (existingBytes != null && existingBytes.size >= 8) {
            var idx = 0
            val vLen = readLittleEndianInt(existingBytes, idx).coerceAtLeast(0)
            idx += 4 + vLen
            if (idx + 4 <= existingBytes.size) {
                val c = readLittleEndianInt(existingBytes, idx).coerceIn(0, 2000)
                idx += 4
                for (i in 0 until c) {
                    if (idx + 4 > existingBytes.size) break
                    val len = readLittleEndianInt(existingBytes, idx)
                    idx += 4
                    if (len < 0 || idx + len > existingBytes.size) break
                    val entry = String(existingBytes, idx, len, Charsets.UTF_8)
                    idx += len
                    val eq = entry.indexOf('=')
                    if (eq > 0) {
                        val k = entry.substring(0, eq).trim().uppercase(java.util.Locale.ROOT)
                        if (k == "METADATA_BLOCK_PICTURE") {
                            if (embedPicturesAsBase64 == true) {
                                when (coverChange) {
                                    is CoverChange.Keep -> keptEntries.add(entry)
                                    is CoverChange.Set, is CoverChange.Remove -> {
                                        val pic = try {
                                            decodeFlacPictureBlock(Base64.decode(entry.substring(eq + 1).trim(), Base64.DEFAULT))
                                        } catch (_: Throwable) { null }
                                        if (pic != null && pic.pictureType != 3) keptEntries.add(entry)
                                    }
                                }
                            }
                        } else if (k !in managedKeys) {
                            keptEntries.add(entry)
                        }
                    }
                }
            }
        }

        val entries = ArrayList<String>()
        fun put(k: String, v: String?) {
            if (!v.isNullOrBlank()) entries.add("$k=$v")
        }
        put("TITLE", target.title)
        put("ARTIST", target.artist)
        put("ALBUM", target.album)
        put("ALBUMARTIST", target.albumArtist)
        if (target.year != null && target.year > 0) put("DATE", target.year.toString())
        if (target.trackNumber != null && target.trackNumber > 0) put("TRACKNUMBER", target.trackNumber.toString())
        if (target.trackTotal != null && target.trackTotal > 0) put("TRACKTOTAL", target.trackTotal.toString())
        if (target.discNumber != null && target.discNumber > 0) put("DISCNUMBER", target.discNumber.toString())
        if (target.discTotal != null && target.discTotal > 0) put("DISCTOTAL", target.discTotal.toString())
        put("GENRE", target.genre)
        put("COMPOSER", target.composer)
        put("COMMENT", target.comment)
        put("LYRICS", target.lyrics)
        if (embedPicturesAsBase64 == true && coverChange is CoverChange.Set) {
            val picBytes = encodeFlacPictureBlock(
                RawPictureBlock(3, coverChange.mimeType, "Front Cover", coverChange.width, coverChange.height, coverChange.bytes)
            )
            entries.add("METADATA_BLOCK_PICTURE=" + Base64.encodeToString(picBytes, Base64.NO_WRAP))
        }
        entries.addAll(keptEntries)

        val vendor = "DentaruneTagEngine".toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        writeLittleEndianInt(out, vendor.size)
        out.write(vendor)
        writeLittleEndianInt(out, entries.size)
        for (e in entries) {
            val b = e.toByteArray(Charsets.UTF_8)
            writeLittleEndianInt(out, b.size)
            out.write(b)
        }
        return out.toByteArray()
    }

    private fun decodeFlacPictureBlock(block: ByteArray): RawPictureBlock? {
        if (block.size < 32) return null
        val buf = ByteBuffer.wrap(block).order(ByteOrder.BIG_ENDIAN)
        val picType = buf.int
        val mimeLen = buf.int
        if (mimeLen < 0 || mimeLen.toLong() + 4L > buf.remaining().toLong()) return null
        val mimeBytes = ByteArray(mimeLen)
        buf.get(mimeBytes)
        val mime = String(mimeBytes, Charsets.ISO_8859_1).ifBlank { "image/jpeg" }
        val descLen = buf.int
        if (descLen < 0 || descLen.toLong() + 20L > buf.remaining().toLong()) return null
        val descBytes = ByteArray(descLen)
        buf.get(descBytes)
        val desc = String(descBytes, Charsets.UTF_8)
        val width = buf.int
        val height = buf.int
        buf.int
        buf.int
        val dataLen = buf.int
        if (dataLen <= 0 || buf.remaining() < dataLen) return null
        val img = ByteArray(dataLen)
        buf.get(img)
        return RawPictureBlock(picType, mime, desc, width, height, img)
    }

    private fun encodeFlacPictureBlock(pic: RawPictureBlock): ByteArray {
        val mimeBytes = pic.mimeType.toByteArray(Charsets.ISO_8859_1)
        val descBytes = pic.description.toByteArray(Charsets.UTF_8)
        val buf = ByteBuffer.allocate(32 + mimeBytes.size + descBytes.size + pic.data.size).order(ByteOrder.BIG_ENDIAN)
        buf.putInt(pic.pictureType)
        buf.putInt(mimeBytes.size)
        buf.put(mimeBytes)
        buf.putInt(descBytes.size)
        buf.put(descBytes)
        buf.putInt(pic.width)
        buf.putInt(pic.height)
        buf.putInt(24)
        buf.putInt(0)
        buf.putInt(pic.data.size)
        buf.put(pic.data)
        return buf.array()
    }

    private data class Mp4AtomBounds(
        val atomStart: Int,
        val payloadStart: Int,
        val atomEnd: Int,
        val type: String
    ) {
        val totalSize: Int get() = atomEnd - atomStart
        val payloadSize: Int get() = atomEnd - payloadStart
    }

    private fun readMp4AtomBounds(bytes: ByteArray, pos: Int, limitEnd: Int): Mp4AtomBounds? {
        if (pos + 8 > limitEnd) return null
        val rawSize32 = readBigEndianInt(bytes, pos).toLong() and 0xFFFFFFFFL
        val atomType = String(bytes, pos + 4, 4, Charsets.ISO_8859_1)
        val headerSize: Int
        val atomEnd: Int
        when (rawSize32) {
            1L -> {
                if (pos + 16 > limitEnd) return null
                val size64 = readBigEndianLong(bytes, pos + 8)
                if (size64 < 16L || pos.toLong() + size64 > limitEnd.toLong()) return null
                headerSize = 16
                atomEnd = (pos.toLong() + size64).toInt()
            }
            0L -> {
                headerSize = 8
                atomEnd = limitEnd
            }
            else -> {
                if (rawSize32 < 8L || pos.toLong() + rawSize32 > limitEnd.toLong()) return null
                headerSize = 8
                atomEnd = (pos.toLong() + rawSize32).toInt()
            }
        }
        return Mp4AtomBounds(
            atomStart = pos,
            payloadStart = pos + headerSize,
            atomEnd = atomEnd,
            type = atomType
        )
    }

    private fun extractM4aDurationAndSampleRate(bytes: ByteArray): Pair<Long, Int> {
        var durationMs = 0L
        var sampleRateHz = 44100

        val mvhdRange = findMp4AtomPayload(bytes, 0, bytes.size, listOf("moov", "mvhd"))
        if (mvhdRange != null) {
            val start = mvhdRange.first
            val len = mvhdRange.second - start
            if (len >= 20) {
                val version = bytes[start].toInt() and 0xFF
                if (version == 1 && len >= 28) {
                    val timescale = readBigEndianInt(bytes, start + 20).toLong() and 0xFFFFFFFFL
                    val units = readBigEndianLong(bytes, start + 24)
                    if (timescale > 0L && units > 0L) {
                        durationMs = ((units * 1000L) / timescale).coerceAtLeast(1L)
                    }
                } else {
                    val timescale = readBigEndianInt(bytes, start + 12).toLong() and 0xFFFFFFFFL
                    val units = readBigEndianInt(bytes, start + 16).toLong() and 0xFFFFFFFFL
                    if (timescale > 0L && units > 0L && units != 0xFFFFFFFFL) {
                        durationMs = ((units * 1000L) / timescale).coerceAtLeast(1L)
                    }
                }
            }
        }

        val mdhdRange = findMp4AtomPayload(bytes, 0, bytes.size, listOf("moov", "trak", "mdia", "mdhd"))
        if (mdhdRange != null) {
            val start = mdhdRange.first
            val len = mdhdRange.second - start
            if (len >= 20) {
                val version = bytes[start].toInt() and 0xFF
                val (timescale, units) = if (version == 1 && len >= 28) {
                    val ts = readBigEndianInt(bytes, start + 20).toLong() and 0xFFFFFFFFL
                    val du = readBigEndianLong(bytes, start + 24)
                    ts to du
                } else {
                    val ts = readBigEndianInt(bytes, start + 12).toLong() and 0xFFFFFFFFL
                    val du = readBigEndianInt(bytes, start + 16).toLong() and 0xFFFFFFFFL
                    ts to du
                }
                if (timescale in 8_000L..192_000L) {
                    sampleRateHz = timescale.toInt()
                }
                if (durationMs <= 0L && timescale > 0L && units > 0L && units != 0xFFFFFFFFL) {
                    durationMs = ((units * 1000L) / timescale).coerceAtLeast(1L)
                }
            }
        }

        if (durationMs <= 0L) durationMs = 180_000L
        return durationMs to sampleRateHz
    }

    private fun readM4aMoovAtomBytes(file: File): ByteArray {
        val fileLen = file.length()
        if (fileLen < 8L) return ByteArray(0)
        return try {
            RandomAccessFile(file, "r").use { raf ->
                val header = ByteArray(16)
                var pos = 0L
                while (pos + 8L <= fileLen) {
                    raf.seek(pos)
                    raf.readFully(header, 0, 8)
                    val rawSize32 = readBigEndianInt(header, 0).toLong() and 0xFFFFFFFFL
                    val atomType = String(header, 4, 4, Charsets.ISO_8859_1)
                    val atomSize: Long = when (rawSize32) {
                        1L -> {
                            if (pos + 16L > fileLen) break
                            raf.readFully(header, 8, 8)
                            val size64 = readBigEndianLong(header, 8)
                            if (size64 < 16L || pos + size64 > fileLen) break
                            size64
                        }
                        0L -> fileLen - pos
                        else -> {
                            if (rawSize32 < 8L || pos + rawSize32 > fileLen) break
                            rawSize32
                        }
                    }
                    if (atomType == "moov") {
                        if (atomSize in 8L..(64L * 1024L * 1024L)) {
                            raf.seek(pos)
                            val moovBytes = ByteArray(atomSize.toInt())
                            raf.readFully(moovBytes)
                            return@use moovBytes
                        }
                        break
                    }
                    pos += atomSize
                }
                if (fileLen <= 2L * 1024L * 1024L) {
                    raf.seek(0L)
                    val fallback = ByteArray(fileLen.toInt())
                    raf.readFully(fallback)
                    fallback
                } else {
                    ByteArray(0)
                }
            }
        } catch (_: Exception) {
            if (fileLen <= 2L * 1024L * 1024L) runCatching { file.readBytes() }.getOrDefault(ByteArray(0)) else ByteArray(0)
        }
    }

    private fun readM4a(file: File): TrackTags {
        val bytes = readM4aMoovAtomBytes(file)
        if (bytes.isEmpty()) {
            return TrackTags(formatName = "M4A", durationMs = 180_000L, sampleRateHz = 44100, channels = 2)
        }
        val (durationMs, sampleRateHz) = extractM4aDurationAndSampleRate(bytes)
        val ilstRange = findMp4AtomPayload(bytes, 0, bytes.size, listOf("moov", "udta", "meta", "ilst"))
            ?: return TrackTags(formatName = "M4A", durationMs = durationMs, sampleRateHz = sampleRateHz, channels = 2)

        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var albumArtist: String? = null
        var year: Int? = null
        var trkNum: Int? = null
        var trkTot: Int? = null
        var dscNum: Int? = null
        var dscTot: Int? = null
        var genre: String? = null
        var composer: String? = null
        var comment: String? = null
        var lyrics: String? = null
        var coverBytes: ByteArray? = null
        var coverMime: String? = null
        val preserved = LinkedHashMap<String, MutableList<String>>()

        var pos = ilstRange.first
        while (pos + 8 <= ilstRange.second) {
            val atom = readMp4AtomBounds(bytes, pos, ilstRange.second) ?: break
            val atomType = atom.type
            val dataRange = findDirectAtomPayload(bytes, atom.payloadStart, atom.atomEnd, "data")
            if (dataRange != null && dataRange.first + 8 <= dataRange.second) {
                val flagsType = readBigEndianInt(bytes, dataRange.first)
                val valStart = dataRange.first + 8
                val valLen = dataRange.second - valStart
                when (atomType) {
                    "\u00A9nam" -> title = String(bytes, valStart, valLen, Charsets.UTF_8).trim()
                    "\u00A9ART" -> artist = String(bytes, valStart, valLen, Charsets.UTF_8).trim()
                    "\u00A9alb" -> album = String(bytes, valStart, valLen, Charsets.UTF_8).trim()
                    "aART" -> albumArtist = String(bytes, valStart, valLen, Charsets.UTF_8).trim()
                    "\u00A9day" -> year = TrackTags.parseYear(String(bytes, valStart, valLen, Charsets.UTF_8))
                    "\u00A9gen" -> genre = String(bytes, valStart, valLen, Charsets.UTF_8).trim()
                    "\u00A9wrt" -> composer = String(bytes, valStart, valLen, Charsets.UTF_8).trim()
                    "\u00A9cmt" -> comment = String(bytes, valStart, valLen, Charsets.UTF_8).trim()
                    "\u00A9lyr" -> lyrics = String(bytes, valStart, valLen, Charsets.UTF_8).trim()
                    "trkn" -> if (valLen >= 6) {
                        trkNum = (((bytes[valStart + 2].toInt() and 0xFF) shl 8) or (bytes[valStart + 3].toInt() and 0xFF)).takeIf { it > 0 }
                        trkTot = (((bytes[valStart + 4].toInt() and 0xFF) shl 8) or (bytes[valStart + 5].toInt() and 0xFF)).takeIf { it > 0 }
                    }
                    "disk" -> if (valLen >= 6) {
                        dscNum = (((bytes[valStart + 2].toInt() and 0xFF) shl 8) or (bytes[valStart + 3].toInt() and 0xFF)).takeIf { it > 0 }
                        dscTot = (((bytes[valStart + 4].toInt() and 0xFF) shl 8) or (bytes[valStart + 5].toInt() and 0xFF)).takeIf { it > 0 }
                    }
                    "covr" -> if (valLen > 0) {
                        coverBytes = bytes.copyOfRange(valStart, dataRange.second)
                        coverMime = if (flagsType == 14) "image/png" else "image/jpeg"
                    }
                }
            } else if (atomType == "----") {
                val nameRange = findDirectAtomPayload(bytes, atom.payloadStart, atom.atomEnd, "name")
                val freeData = findDirectAtomPayload(bytes, atom.payloadStart, atom.atomEnd, "data")
                if (nameRange != null && freeData != null && nameRange.first + 4 <= nameRange.second && freeData.first + 8 <= freeData.second) {
                    val key = String(bytes, nameRange.first + 4, nameRange.second - (nameRange.first + 4), Charsets.UTF_8)
                    val value = String(bytes, freeData.first + 8, freeData.second - (freeData.first + 8), Charsets.UTF_8)
                    preserved.getOrPut(key) { mutableListOf() }.add(value)
                }
            }
            pos = atom.atomEnd
        }

        val dims = coverBytes?.let { CoverArtProcessor.parseImageDimensionsFromHeader(it) }
        return TrackTags(
            title = title,
            artist = artist,
            album = album,
            albumArtist = albumArtist,
            year = year,
            trackNumber = trkNum,
            trackTotal = trkTot,
            discNumber = dscNum,
            discTotal = dscTot,
            genre = genre,
            composer = composer,
            comment = comment,
            lyrics = lyrics,
            coverBytes = coverBytes,
            coverMimeType = coverMime,
            coverWidth = dims?.first,
            coverHeight = dims?.second,
            durationMs = durationMs,
            sampleRateHz = sampleRateHz,
            channels = 2,
            formatName = "M4A",
            preservedProperties = preserved
        )
    }

    private fun buildAppleMetaHdlrAtom(): ByteArray {

        val payload = ByteBuffer.allocate(25).order(ByteOrder.BIG_ENDIAN).apply {
            putInt(0)
            putInt(0)
            put("mdir".toByteArray(Charsets.ISO_8859_1))
            put("appl".toByteArray(Charsets.ISO_8859_1))
            putInt(0)
            putInt(0)
            put(0.toByte())
        }.array()
        return wrapMp4Atom("hdlr", payload)
    }

    private val mp4ChunkOffsetContainers = setOf("trak", "mdia", "minf", "stbl", "edts", "dinf")

    private fun shiftMp4ChunkOffsetsInPlace(
        buffer: ByteArray,
        start: Int,
        end: Int,
        delta: Long
    ) {
        if (delta == 0L) return
        var pos = start
        while (pos + 8 <= end) {
            val atom = readMp4AtomBounds(buffer, pos, end) ?: break
            when (atom.type) {
                in mp4ChunkOffsetContainers -> {
                    shiftMp4ChunkOffsetsInPlace(buffer, atom.payloadStart, atom.atomEnd, delta)
                }
                "stco" -> {
                    if (atom.payloadStart + 8 <= atom.atomEnd) {
                        val entryCount = readBigEndianInt(buffer, atom.payloadStart + 4)
                        var entryPos = atom.payloadStart + 8
                        var i = 0
                        while (i < entryCount && entryPos + 4 <= atom.atomEnd) {
                            val oldOffset = readBigEndianInt(buffer, entryPos).toLong() and 0xFFFFFFFFL
                            val newOffset = (oldOffset + delta).coerceAtLeast(0L)
                            writeBigEndianIntAt(buffer, entryPos, (newOffset and 0xFFFFFFFFL).toInt())
                            entryPos += 4
                            i++
                        }
                    }
                }
                "co64" -> {
                    if (atom.payloadStart + 8 <= atom.atomEnd) {
                        val entryCount = readBigEndianInt(buffer, atom.payloadStart + 4)
                        var entryPos = atom.payloadStart + 8
                        var i = 0
                        while (i < entryCount && entryPos + 8 <= atom.atomEnd) {
                            val oldOffset = readBigEndianLong(buffer, entryPos)
                            val newOffset = (oldOffset + delta).coerceAtLeast(0L)
                            writeBigEndianLongAt(buffer, entryPos, newOffset)
                            entryPos += 8
                            i++
                        }
                    }
                }
            }
            pos = atom.atomEnd
        }
    }

    private fun writeM4a(file: File, target: TrackTags, changes: TagChanges, coverChange: CoverChange): Boolean {
        val bytes = file.readBytes()
        val managedTypes = setOf("\u00A9nam", "\u00A9ART", "\u00A9alb", "aART", "\u00A9day", "\u00A9gen", "\u00A9wrt", "\u00A9cmt", "\u00A9lyr", "trkn", "disk", "covr")
        val existingIlstRange = findMp4AtomPayload(bytes, 0, bytes.size, listOf("moov", "udta", "meta", "ilst"))
        val keptIlstAtoms = ArrayList<ByteArray>()
        if (existingIlstRange != null) {
            var pos = existingIlstRange.first
            while (pos + 8 <= existingIlstRange.second) {
                val atom = readMp4AtomBounds(bytes, pos, existingIlstRange.second) ?: break
                val t = atom.type
                if (t !in managedTypes) {
                    keptIlstAtoms.add(bytes.copyOfRange(atom.atomStart, atom.atomEnd))
                } else if (t == "covr" && coverChange is CoverChange.Keep) {
                    keptIlstAtoms.add(bytes.copyOfRange(atom.atomStart, atom.atomEnd))
                }
                pos = atom.atomEnd
            }
        }

        val ilstBody = ByteArrayOutputStream()
        fun writeUtf8Atom(type: String, value: String?) {
            if (!value.isNullOrBlank()) {
                ilstBody.write(buildMp4DataAtom(type, 1, value.toByteArray(Charsets.UTF_8)))
            }
        }
        writeUtf8Atom("\u00A9nam", target.title)
        writeUtf8Atom("\u00A9ART", target.artist)
        writeUtf8Atom("\u00A9alb", target.album)
        writeUtf8Atom("aART", target.albumArtist)
        if (target.year != null && target.year > 0) writeUtf8Atom("\u00A9day", target.year.toString())
        writeUtf8Atom("\u00A9gen", target.genre)
        writeUtf8Atom("\u00A9wrt", target.composer)
        writeUtf8Atom("\u00A9cmt", target.comment)
        writeUtf8Atom("\u00A9lyr", target.lyrics)
        if ((target.trackNumber ?: 0) > 0 || (target.trackTotal ?: 0) > 0) {
            val b = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN)
            b.putShort(0).putShort((target.trackNumber ?: 0).toShort()).putShort((target.trackTotal ?: 0).toShort()).putShort(0)
            ilstBody.write(buildMp4DataAtom("trkn", 0, b.array()))
        }
        if ((target.discNumber ?: 0) > 0 || (target.discTotal ?: 0) > 0) {
            val b = ByteBuffer.allocate(6).order(ByteOrder.BIG_ENDIAN)
            b.putShort(0).putShort((target.discNumber ?: 0).toShort()).putShort((target.discTotal ?: 0).toShort())
            ilstBody.write(buildMp4DataAtom("disk", 0, b.array()))
        }
        if (coverChange is CoverChange.Set) {
            val dataType = if (coverChange.mimeType == "image/png") 14 else 13
            ilstBody.write(buildMp4DataAtom("covr", dataType, coverChange.bytes))
        }
        for (a in keptIlstAtoms) ilstBody.write(a)

        val ilstAtom = wrapMp4Atom("ilst", ilstBody.toByteArray())

        val existingMetaRange = findMp4AtomPayload(bytes, 0, bytes.size, listOf("moov", "udta", "meta"))
        var preservedHdlrAtom: ByteArray? = null
        val otherMetaChildren = ArrayList<ByteArray>()
        var metaVersionFlags = 0
        if (existingMetaRange != null && existingMetaRange.first + 4 <= existingMetaRange.second) {
            metaVersionFlags = readBigEndianInt(bytes, existingMetaRange.first)
            var mPos = existingMetaRange.first + 4
            while (mPos + 8 <= existingMetaRange.second) {
                val mAtom = readMp4AtomBounds(bytes, mPos, existingMetaRange.second) ?: break
                when (mAtom.type) {
                    "hdlr" -> if (preservedHdlrAtom == null) {
                        preservedHdlrAtom = bytes.copyOfRange(mAtom.atomStart, mAtom.atomEnd)
                    }
                    "ilst", "free" -> Unit
                    else -> otherMetaChildren.add(bytes.copyOfRange(mAtom.atomStart, mAtom.atomEnd))
                }
                mPos = mAtom.atomEnd
            }
        }
        val hdlrAtom = preservedHdlrAtom ?: buildAppleMetaHdlrAtom()
        val metaPayloadStream = ByteArrayOutputStream(4 + hdlrAtom.size + ilstAtom.size)
        writeBigEndianInt(metaPayloadStream, metaVersionFlags)
        metaPayloadStream.write(hdlrAtom)
        metaPayloadStream.write(ilstAtom)
        for (mc in otherMetaChildren) {
            metaPayloadStream.write(mc)
        }
        val metaAtom = wrapMp4Atom("meta", metaPayloadStream.toByteArray())

        val existingUdtaRange = findMp4AtomPayload(bytes, 0, bytes.size, listOf("moov", "udta"))
        val udtaPayloadStream = ByteArrayOutputStream(metaAtom.size + 64)
        var metaWrittenInUdta = false
        if (existingUdtaRange != null) {
            var uPos = existingUdtaRange.first
            while (uPos + 8 <= existingUdtaRange.second) {
                val uAtom = readMp4AtomBounds(bytes, uPos, existingUdtaRange.second) ?: break
                if (uAtom.type == "meta") {
                    if (!metaWrittenInUdta) {
                        udtaPayloadStream.write(metaAtom)
                        metaWrittenInUdta = true
                    }
                } else if (uAtom.type != "free") {
                    udtaPayloadStream.write(bytes, uAtom.atomStart, uAtom.totalSize)
                }
                uPos = uAtom.atomEnd
            }
        }
        if (!metaWrittenInUdta) {
            udtaPayloadStream.write(metaAtom)
        }
        val udtaAtom = wrapMp4Atom("udta", udtaPayloadStream.toByteArray())

        var topMoovBounds: Mp4AtomBounds? = null
        var firstMdatStart = Int.MAX_VALUE
        var scanPos = 0
        while (scanPos + 8 <= bytes.size) {
            val topAtom = readMp4AtomBounds(bytes, scanPos, bytes.size) ?: break
            if (topAtom.type == "moov" && topMoovBounds == null) {
                topMoovBounds = topAtom
            } else if (topAtom.type == "mdat" && firstMdatStart == Int.MAX_VALUE) {
                firstMdatStart = topAtom.atomStart
            }
            scanPos = topAtom.atomEnd
        }
        val moovBounds = topMoovBounds ?: return false

        val moovChildrenStream = ByteArrayOutputStream()
        var udtaWrittenInMoov = false
        var cPos = moovBounds.payloadStart
        while (cPos + 8 <= moovBounds.atomEnd) {
            val cAtom = readMp4AtomBounds(bytes, cPos, moovBounds.atomEnd) ?: break
            if (cAtom.type == "udta") {
                if (!udtaWrittenInMoov) {
                    moovChildrenStream.write(udtaAtom)
                    udtaWrittenInMoov = true
                }
            } else if (cAtom.type != "free") {
                moovChildrenStream.write(bytes, cAtom.atomStart, cAtom.totalSize)
            }
            cPos = cAtom.atomEnd
        }
        if (!udtaWrittenInMoov) {
            moovChildrenStream.write(udtaAtom)
        }
        val moovChildrenBytes = moovChildrenStream.toByteArray()
        val newMoovTotalSize = 8 + moovChildrenBytes.size

        val delta = (newMoovTotalSize - moovBounds.totalSize).toLong()
        if (moovBounds.atomStart < firstMdatStart && delta != 0L) {
            shiftMp4ChunkOffsetsInPlace(moovChildrenBytes, 0, moovChildrenBytes.size, delta)
        }
        val newMoovAtom = wrapMp4Atom("moov", moovChildrenBytes)

        val out = ByteArrayOutputStream(bytes.size + udtaAtom.size)
        var pos = 0
        while (pos + 8 <= bytes.size) {
            val topAtom = readMp4AtomBounds(bytes, pos, bytes.size) ?: break
            if (topAtom.type == "moov") {
                out.write(newMoovAtom)
            } else {
                out.write(bytes, topAtom.atomStart, topAtom.totalSize)
            }
            pos = topAtom.atomEnd
        }
        file.writeBytes(out.toByteArray())
        return true
    }

    private fun findMp4AtomPayload(bytes: ByteArray, start: Int, end: Int, path: List<String>): Pair<Int, Int>? {
        if (path.isEmpty()) return start to end
        val target = path.first()
        var pos = start
        while (pos + 8 <= end) {
            val atom = readMp4AtomBounds(bytes, pos, end) ?: break
            if (atom.type == target) {
                val childStart = if (target == "meta") (atom.payloadStart + 4).coerceAtMost(atom.atomEnd) else atom.payloadStart
                val found = findMp4AtomPayload(bytes, childStart, atom.atomEnd, path.drop(1))
                if (found != null) return found
            }
            pos = atom.atomEnd
        }
        return null
    }

    private fun findDirectAtomPayload(bytes: ByteArray, start: Int, end: Int, type: String): Pair<Int, Int>? {
        var pos = start
        while (pos + 8 <= end) {
            val atom = readMp4AtomBounds(bytes, pos, end) ?: break
            if (atom.type == type) return atom.payloadStart to atom.atomEnd
            pos = atom.atomEnd
        }
        return null
    }

    private fun buildMp4DataAtom(parentType: String, dataType: Int, valueBytes: ByteArray): ByteArray {
        val dataPayload = ByteBuffer.allocate(8 + valueBytes.size).order(ByteOrder.BIG_ENDIAN)
        dataPayload.putInt(dataType)
        dataPayload.putInt(0)
        dataPayload.put(valueBytes)
        val dataAtom = wrapMp4Atom("data", dataPayload.array())
        return wrapMp4Atom(parentType, dataAtom)
    }

    private fun wrapMp4Atom(type: String, payload: ByteArray): ByteArray {
        val out = ByteArray(8 + payload.size)
        ByteBuffer.wrap(out, 0, 4).order(ByteOrder.BIG_ENDIAN).putInt(out.size)
        System.arraycopy(type.toByteArray(Charsets.ISO_8859_1), 0, out, 4, 4)
        System.arraycopy(payload, 0, out, 8, payload.size)
        return out
    }

    private fun readWav(file: File): TrackTags {
        val bytes = file.readBytes()
        var pos = 12
        var sampleRate = 44100
        var channels = 2
        var byteRate = 176400
        var dataSize = 0
        var id3Tags: TrackTags? = null
        while (pos + 8 <= bytes.size) {
            val chunkId = String(bytes, pos, 4, Charsets.ISO_8859_1)
            val chunkSize = readLittleEndianInt(bytes, pos + 4).coerceAtLeast(0)
            val payloadStart = pos + 8
            val payloadEnd = (payloadStart + chunkSize).coerceAtMost(bytes.size)
            when (chunkId.uppercase(java.util.Locale.ROOT)) {
                "FMT " -> if (chunkSize >= 16) {
                    channels = ((bytes[payloadStart + 2].toInt() and 0xFF) or ((bytes[payloadStart + 3].toInt() and 0xFF) shl 8)).coerceAtLeast(1)
                    sampleRate = readLittleEndianInt(bytes, payloadStart + 4).coerceAtLeast(8000)
                    byteRate = readLittleEndianInt(bytes, payloadStart + 8).coerceAtLeast(1000)
                }
                "DATA" -> dataSize = chunkSize
                "ID3 " -> id3Tags = parseId3v2Bytes(bytes, payloadStart, payloadEnd, "WAV")
            }
            pos = payloadEnd + (chunkSize and 1)
        }
        val durationMs = if (byteRate > 0 && dataSize > 0) ((dataSize.toLong() * 1000L) / byteRate).coerceAtLeast(1000L) else 60_000L
        return (id3Tags ?: TrackTags(formatName = "WAV")).copy(
            durationMs = durationMs,
            sampleRateHz = sampleRate,
            channels = channels,
            formatName = "WAV"
        )
    }

    private fun writeWav(file: File, target: TrackTags, changes: TagChanges, coverChange: CoverChange): Boolean {
        val bytes = file.readBytes()
        var pos = 12
        var existingFrames = emptyList<Id3Frame>()
        val keptChunks = ByteArrayOutputStream()
        while (pos + 8 <= bytes.size) {
            val chunkId = String(bytes, pos, 4, Charsets.ISO_8859_1)
            val chunkSize = readLittleEndianInt(bytes, pos + 4).coerceAtLeast(0)
            val payloadStart = pos + 8
            val payloadEnd = (payloadStart + chunkSize).coerceAtMost(bytes.size)
            if (chunkId.equals("ID3 ", ignoreCase = true)) {
                existingFrames = extractRawId3v2Frames(bytes, payloadStart, payloadEnd)
            } else {
                val totalChunkLen = (8 + chunkSize + (chunkSize and 1)).coerceAtMost(bytes.size - pos)
                keptChunks.write(bytes, pos, totalChunkLen)
            }
            pos = payloadEnd + (chunkSize and 1)
        }
        val id3Bytes = buildId3v2Bytes(3, target, existingFrames, coverChange)
        val body = ByteArrayOutputStream()
        body.write("WAVE".toByteArray(Charsets.ISO_8859_1))
        body.write(keptChunks.toByteArray())
        body.write("ID3 ".toByteArray(Charsets.ISO_8859_1))
        writeLittleEndianInt(body, id3Bytes.size)
        body.write(id3Bytes)
        if ((id3Bytes.size and 1) != 0) body.write(0)

        val bodyBytes = body.toByteArray()
        val out = ByteArrayOutputStream(8 + bodyBytes.size)
        out.write("RIFF".toByteArray(Charsets.ISO_8859_1))
        writeLittleEndianInt(out, bodyBytes.size)
        out.write(bodyBytes)
        file.writeBytes(out.toByteArray())
        return true
    }

    private fun readAiff(file: File): TrackTags {
        val bytes = file.readBytes()
        var pos = 12
        var id3Tags: TrackTags? = null
        while (pos + 8 <= bytes.size) {
            val chunkId = String(bytes, pos, 4, Charsets.ISO_8859_1)
            val chunkSize = readBigEndianInt(bytes, pos + 4).coerceAtLeast(0)
            val payloadStart = pos + 8
            val payloadEnd = (payloadStart + chunkSize).coerceAtMost(bytes.size)
            if (chunkId.equals("ID3 ", ignoreCase = true)) {
                id3Tags = parseId3v2Bytes(bytes, payloadStart, payloadEnd, "AIFF")
            }
            pos = payloadEnd + (chunkSize and 1)
        }
        return (id3Tags ?: TrackTags(formatName = "AIFF")).copy(
            durationMs = 60_000L,
            sampleRateHz = 44100,
            channels = 2,
            formatName = "AIFF"
        )
    }

    private fun writeAiff(file: File, target: TrackTags, changes: TagChanges, coverChange: CoverChange): Boolean {
        val bytes = file.readBytes()
        var pos = 12
        var existingFrames = emptyList<Id3Frame>()
        val keptChunks = ByteArrayOutputStream()
        while (pos + 8 <= bytes.size) {
            val chunkId = String(bytes, pos, 4, Charsets.ISO_8859_1)
            val chunkSize = readBigEndianInt(bytes, pos + 4).coerceAtLeast(0)
            val payloadStart = pos + 8
            val payloadEnd = (payloadStart + chunkSize).coerceAtMost(bytes.size)
            if (chunkId.equals("ID3 ", ignoreCase = true)) {
                existingFrames = extractRawId3v2Frames(bytes, payloadStart, payloadEnd)
            } else {
                val totalChunkLen = (8 + chunkSize + (chunkSize and 1)).coerceAtMost(bytes.size - pos)
                keptChunks.write(bytes, pos, totalChunkLen)
            }
            pos = payloadEnd + (chunkSize and 1)
        }
        val id3Bytes = buildId3v2Bytes(3, target, existingFrames, coverChange)
        val body = ByteArrayOutputStream()
        body.write("AIFF".toByteArray(Charsets.ISO_8859_1))
        body.write(keptChunks.toByteArray())
        body.write("ID3 ".toByteArray(Charsets.ISO_8859_1))
        writeBigEndianInt(body, id3Bytes.size)
        body.write(id3Bytes)
        if ((id3Bytes.size and 1) != 0) body.write(0)
        val bodyBytes = body.toByteArray()
        val out = ByteArrayOutputStream(8 + bodyBytes.size)
        out.write("FORM".toByteArray(Charsets.ISO_8859_1))
        writeBigEndianInt(out, bodyBytes.size)
        out.write(bodyBytes)
        file.writeBytes(out.toByteArray())
        return true
    }

    private fun charsetForId3(enc: Int): Charset = when (enc) {
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> Charsets.ISO_8859_1
    }

    private fun findId3NullTerminator(bytes: ByteArray, start: Int, enc: Int): Int {
        var i = start
        if (enc == 1 || enc == 2) {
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

    private fun indexOfSubArray(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun readSyncSafeInt(b: ByteArray, offset: Int): Int {
        return ((b[offset].toInt() and 0x7F) shl 21) or
            ((b[offset + 1].toInt() and 0x7F) shl 14) or
            ((b[offset + 2].toInt() and 0x7F) shl 7) or
            (b[offset + 3].toInt() and 0x7F)
    }

    private fun writeSyncSafeInt(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 21) and 0x7F)
        out.write((value ushr 14) and 0x7F)
        out.write((value ushr 7) and 0x7F)
        out.write(value and 0x7F)
    }

    private fun readBigEndianInt(b: ByteArray, offset: Int): Int {
        return ((b[offset].toInt() and 0xFF) shl 24) or
            ((b[offset + 1].toInt() and 0xFF) shl 16) or
            ((b[offset + 2].toInt() and 0xFF) shl 8) or
            (b[offset + 3].toInt() and 0xFF)
    }

    private fun readBigEndianLong(b: ByteArray, offset: Int): Long {
        return ((b[offset].toLong() and 0xFFL) shl 56) or
            ((b[offset + 1].toLong() and 0xFFL) shl 48) or
            ((b[offset + 2].toLong() and 0xFFL) shl 40) or
            ((b[offset + 3].toLong() and 0xFFL) shl 32) or
            ((b[offset + 4].toLong() and 0xFFL) shl 24) or
            ((b[offset + 5].toLong() and 0xFFL) shl 16) or
            ((b[offset + 6].toLong() and 0xFFL) shl 8) or
            (b[offset + 7].toLong() and 0xFFL)
    }

    private fun writeBigEndianInt(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 24) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeBigEndianIntAt(b: ByteArray, offset: Int, value: Int) {
        b[offset] = ((value ushr 24) and 0xFF).toByte()
        b[offset + 1] = ((value ushr 16) and 0xFF).toByte()
        b[offset + 2] = ((value ushr 8) and 0xFF).toByte()
        b[offset + 3] = (value and 0xFF).toByte()
    }

    private fun writeBigEndianLongAt(b: ByteArray, offset: Int, value: Long) {
        b[offset] = ((value ushr 56) and 0xFFL).toByte()
        b[offset + 1] = ((value ushr 48) and 0xFFL).toByte()
        b[offset + 2] = ((value ushr 40) and 0xFFL).toByte()
        b[offset + 3] = ((value ushr 32) and 0xFFL).toByte()
        b[offset + 4] = ((value ushr 24) and 0xFFL).toByte()
        b[offset + 5] = ((value ushr 16) and 0xFFL).toByte()
        b[offset + 6] = ((value ushr 8) and 0xFFL).toByte()
        b[offset + 7] = (value and 0xFFL).toByte()
    }

    private fun readLittleEndianInt(b: ByteArray, offset: Int): Int {
        return (b[offset].toInt() and 0xFF) or
            ((b[offset + 1].toInt() and 0xFF) shl 8) or
            ((b[offset + 2].toInt() and 0xFF) shl 16) or
            ((b[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun writeLittleEndianInt(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }
}
