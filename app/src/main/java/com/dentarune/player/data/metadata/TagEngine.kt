package com.dentarune.player.data.metadata

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.Immutable
import com.dentarune.player.data.model.AudioTrack
import com.kyant.taglib.AudioPropertiesReadStyle
import com.kyant.taglib.Picture
import com.kyant.taglib.TagLib
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

enum class WriteErrorReason {
    NO_PERMISSION,
    READ_ONLY,
    UNSUPPORTED_FORMAT,
    INSUFFICIENT_STORAGE,
    DRM_PROTECTED,
    SD_CARD_RESTRICTED,
    VERIFICATION_FAILED,
    FILE_NOT_FOUND,
    IO_ERROR
}

sealed class WriteResult {
    data class Success(
        val uri: Uri,
        val trackId: Long,
        val updatedTags: TrackTags
    ) : WriteResult()

    data class Failure(
        val uri: Uri,
        val trackId: Long,
        val reason: WriteErrorReason,
        val details: String
    ) : WriteResult()
}

@Immutable
data class BatchWriteRequest(
    val trackId: Long,
    val uri: Uri,
    val filePath: String? = null,
    val changes: TagChanges,
    val coverOverride: CoverChange? = null
)

@Immutable
data class BatchWriteSummary(
    val totalRequested: Int,
    val succeeded: List<WriteResult.Success>,
    val failed: List<WriteResult.Failure>,
    val wasCancelled: Boolean = false
) {
    val succeededCount: Int get() = succeeded.size
    val failedCount: Int get() = failed.size
}

class TagEngine(
    private val context: Context,
    private val safeFileWriter: SafeFileWriter = SafeFileWriter(context)
) {

    private data class CachedTagEntry(
        val lastModifiedStamp: Long,
        val tags: TrackTags
    )

    private val tagCache = ConcurrentHashMap<Long, CachedTagEntry>()
    private val undoBackupDir: File by lazy {
        File(context.cacheDir, "metadata_undo_backups").apply { mkdirs() }
    }

    companion object {
        @Volatile
        private var nativeTagLibChecked = false

        @Volatile
        private var nativeTagLibAvailable = false

        internal fun isNativeTagLibAvailable(): Boolean {
            if (!nativeTagLibChecked) {
                synchronized(this) {
                    if (!nativeTagLibChecked) {
                        nativeTagLibAvailable = try {

                            TagLib.hashCode()
                            true
                        } catch (_: UnsatisfiedLinkError) {
                            false
                        } catch (_: Throwable) {
                            false
                        }
                        nativeTagLibChecked = true
                    }
                }
            }
            return nativeTagLibAvailable
        }
    }

    private fun resolveLastModifiedStamp(filePath: String?, fallbackSec: Long = 0L): Long {
        if (!filePath.isNullOrBlank()) {
            val f = File(filePath)
            if (f.exists()) return f.lastModified()
        }
        return fallbackSec
    }

    fun getCachedTagsIfFresh(track: AudioTrack): TrackTags? {
        val entry = tagCache[track.id] ?: return null
        val currentStamp = resolveLastModifiedStamp(track.filePath, track.dateAddedSec)
        return if (entry.lastModifiedStamp == currentStamp) entry.tags else null
    }

    fun putCachedTags(trackId: Long, filePath: String?, fallbackSec: Long = 0L, tags: TrackTags) {
        if (trackId == 0L) return
        val stamp = resolveLastModifiedStamp(filePath, fallbackSec)
        tagCache[trackId] = CachedTagEntry(stamp, tags)
    }

    suspend fun readTrackTagsCached(
        track: AudioTrack,
        forceRefresh: Boolean = false
    ): Result<TrackTags> = withContext(Dispatchers.IO) {
        try {
            if (!forceRefresh) {
                getCachedTagsIfFresh(track)?.let { return@withContext Result.success(it) }
            }

            val directFile = track.filePath.takeIf { it.isNotBlank() }?.let { File(it) }
            val tags: TrackTags = if (directFile != null && directFile.exists()) {
                if (!directFile.canRead()) {
                    return@withContext Result.failure(IllegalStateException("Read-only / access denied"))
                }
                val container = BinaryContainerTagCodec.detectContainer(directFile)
                if (!container.isSupported) {
                    return@withContext Result.failure(IllegalStateException("Unsupported format (${container.formatLabel})"))
                }
                readFromFileSync(directFile)
            } else if (track.contentUri.isNotBlank()) {
                val uri = Uri.parse(track.contentUri)
                val readViaUri = read(uri)
                if (readViaUri.formatName.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("File not found"))
                }
                readViaUri
            } else {
                return@withContext Result.failure(IllegalStateException("File path is empty"))
            }

            putCachedTags(track.id, track.filePath, track.dateAddedSec, tags)
            Result.success(tags)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun read(uri: Uri): TrackTags = withContext(Dispatchers.IO) {
        if (uri.scheme == "file") {
            val file = File(uri.path ?: "")
            if (file.exists() && file.canRead()) {
                return@withContext readFromFile(file)
            }
        }

        val tempFile = File(context.cacheDir, "tag_read_${System.nanoTime()}.${guessExtension(uri)}")
        try {
            val copied = copyUriToFile(uri, tempFile)
            if (!copied || !tempFile.exists() || tempFile.length() == 0L) {
                return@withContext TrackTags()
            }
            readFromFile(tempFile)
        } finally {
            tempFile.delete()
        }
    }

    suspend fun readFromFile(file: File): TrackTags = withContext(Dispatchers.IO) {
        readFromFileSync(file)
    }

    internal fun readFromFileSync(file: File): TrackTags {
        if (!file.exists() || !file.isFile || !file.canRead()) return TrackTags()
        val container = BinaryContainerTagCodec.detectContainer(file)
        if (!container.isSupported) {
            return TrackTags(formatName = container.formatLabel)
        }

        val binaryTags = BinaryContainerTagCodec.readTags(file)
        if (!isNativeTagLibAvailable()) {
            return binaryTags ?: TrackTags(formatName = container.formatLabel)
        }

        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                val meta = TagLib.getMetadata(pfd.dup().detachFd(), true)
                val audioProps = TagLib.getAudioProperties(pfd.dup().detachFd(), AudioPropertiesReadStyle.Average)
                if (meta != null) {
                    val nativeMapped = mapNativeMetadataToTrackTags(meta, audioProps, container.formatLabel, binaryTags)
                    nativeMapped
                } else {
                    binaryTags ?: TrackTags(formatName = container.formatLabel)
                }
            }
        } catch (_: Throwable) {
            binaryTags ?: TrackTags(formatName = container.formatLabel)
        }
    }

    suspend fun captureUndoEntry(track: AudioTrack): MetadataUndoTrackEntry = withContext(Dispatchers.IO) {
        val directFile = track.filePath.takeIf { it.isNotBlank() }?.let { File(it) }
        val previousTags = if (directFile != null && directFile.exists()) {
            readFromFileSync(directFile)
        } else {
            read(Uri.parse(track.contentUri))
        }
        var backupPath: String? = null
        try {
            val ext = directFile?.extension?.takeIf { it.isNotBlank() } ?: guessExtension(Uri.parse(track.contentUri))
            val backupFile = File(undoBackupDir, "undo_${track.id}.$ext")
            val copied = if (directFile != null && directFile.exists() && directFile.canRead()) {
                FileInputStream(directFile).use { input ->
                    FileOutputStream(backupFile).use { output ->
                        input.copyTo(output)
                        output.fd.sync()
                    }
                }
                true
            } else {
                copyUriToFile(Uri.parse(track.contentUri), backupFile)
            }
            if (copied && backupFile.exists() && backupFile.length() > 0L) {
                backupPath = backupFile.absolutePath
            }
        } catch (_: Throwable) {
            backupPath = null
        }
        MetadataUndoTrackEntry(
            track = track,
            previousTags = previousTags,
            backupFilePath = backupPath
        )
    }

    suspend fun restoreUndoEntry(entry: MetadataUndoTrackEntry): WriteResult = withContext(Dispatchers.IO) {
        val track = entry.track
        val uri = Uri.parse(track.contentUri)
        val directFile = track.filePath.takeIf { it.isNotBlank() }?.let { File(it) }
        val backupFile = entry.backupFilePath?.let { File(it) }

        if (backupFile != null && backupFile.exists() && backupFile.length() > 0L) {
            try {
                if (directFile != null && directFile.exists() && directFile.canWrite()) {
                    FileInputStream(backupFile).use { input ->
                        FileOutputStream(directFile).use { output ->
                            input.copyTo(output)
                            output.fd.sync()
                        }
                    }
                    val restoredTags = readFromFileSync(directFile)
                    putCachedTags(track.id, track.filePath, track.dateAddedSec, restoredTags)
                    backupFile.delete()
                    return@withContext WriteResult.Success(uri, track.id, restoredTags)
                }
            } catch (_: Throwable) {

            }
        }

        val currentTags = if (directFile != null && directFile.exists()) {
            readFromFileSync(directFile)
        } else {
            read(uri)
        }
        val restoreChanges = TagChanges.buildRestoreChanges(currentTags, entry.previousTags)
        if (!restoreChanges.hasAnyChange()) {
            putCachedTags(track.id, track.filePath, track.dateAddedSec, entry.previousTags)
            backupFile?.delete()
            return@withContext WriteResult.Success(uri, track.id, entry.previousTags)
        }
        val res = write(
            uri = uri,
            changes = restoreChanges,
            cover = restoreChanges.cover,
            trackId = track.id,
            filePath = track.filePath
        )
        backupFile?.delete()
        res
    }

    suspend fun write(
        uri: Uri,
        changes: TagChanges,
        cover: CoverChange? = null,
        trackId: Long = 0L,
        filePath: String? = null,
        failureInjector: ((SafeFileWriter.JournalStage) -> Unit)? = null
    ): WriteResult = withContext(Dispatchers.IO) {
        val effectiveCover = cover ?: changes.cover
        val normalizedCover = if (effectiveCover is CoverChange.Set && !effectiveCover.wasResized) {
            CoverArtProcessor.processBytes(effectiveCover.bytes) ?: effectiveCover
        } else {
            effectiveCover
        }
        val normalizedChanges = changes.copy(cover = normalizedCover)

        val result = safeFileWriter.writeAtomically(
            uri = uri,
            filePath = filePath,
            trackId = trackId,
            changes = normalizedChanges,
            tagReader = { targetFile -> readFromFileSync(targetFile) },
            tagWriter = { workingFile, currentTags ->
                writeToWorkingFileSync(workingFile, currentTags, normalizedChanges, normalizedCover)
            },
            failureInjector = failureInjector
        )
        if (result is WriteResult.Success && trackId != 0L) {
            putCachedTags(trackId, filePath, 0L, result.updatedTags)
        }
        result
    }

    suspend fun writeBatch(
        requests: List<BatchWriteRequest>,
        onProgress: (completed: Int, total: Int, currentUri: Uri) -> Boolean = { _, _, _ -> true }
    ): BatchWriteSummary = withContext(Dispatchers.IO) {
        val succeeded = ArrayList<WriteResult.Success>()
        val failed = ArrayList<WriteResult.Failure>()
        var cancelled = false

        for ((index, req) in requests.withIndex()) {
            val shouldContinue = onProgress(index, requests.size, req.uri)
            if (!shouldContinue) {
                cancelled = true
                break
            }
            val res = write(
                uri = req.uri,
                changes = req.changes,
                cover = req.coverOverride,
                trackId = req.trackId,
                filePath = req.filePath
            )
            when (res) {
                is WriteResult.Success -> succeeded.add(res)
                is WriteResult.Failure -> failed.add(res)
            }
        }
        onProgress(requests.size, requests.size, requests.lastOrNull()?.uri ?: Uri.EMPTY)
        BatchWriteSummary(
            totalRequested = requests.size,
            succeeded = succeeded,
            failed = failed,
            wasCancelled = cancelled
        )
    }

    internal fun writeToWorkingFileSync(
        workingFile: File,
        currentTags: TrackTags,
        changes: TagChanges,
        effectiveCover: CoverChange
    ): Boolean {
        val container = BinaryContainerTagCodec.detectContainer(workingFile)
        if (!container.isSupported) return false

        if (isNativeTagLibAvailable()) {
            val preNativeCopy = File(workingFile.parentFile, "${workingFile.name}.prenative")
            try {
                runCatching { workingFile.copyTo(preNativeCopy, overwrite = true) }
                val nativeOk = try {
                    writeViaNativeTagLib(workingFile, currentTags, changes, effectiveCover)
                } catch (_: Throwable) {
                    false
                }
                if (nativeOk) {
                    val expected = changes.applyTo(currentTags, effectiveCover)
                    BinaryContainerTagCodec.synchronizeId3v1IfPresent(workingFile, expected, changes)
                    if (container == BinaryContainerTagCodec.DetectedContainer.M4A) {
                        val readBack = readFromFileSync(workingFile)
                        val coverMatched = when (effectiveCover) {
                            is CoverChange.Keep -> true
                            is CoverChange.Remove -> !readBack.hasFrontCover && readBack.coverBytes == null
                            is CoverChange.Set -> readBack.hasFrontCover && readBack.coverBytes.contentEquals(effectiveCover.bytes)
                        }
                        val m4aMatches = (!changes.title.isModified || readBack.title == expected.title) &&
                            (!changes.artist.isModified || readBack.artist == expected.artist) &&
                            (!changes.album.isModified || readBack.album == expected.album) &&
                            (!changes.albumArtist.isModified || readBack.albumArtist == expected.albumArtist) &&
                            (!changes.year.isModified || readBack.year == expected.year) &&
                            (!changes.trackNumber.isModified || readBack.trackNumber == expected.trackNumber) &&
                            (!changes.trackTotal.isModified || readBack.trackTotal == expected.trackTotal) &&
                            (!changes.discNumber.isModified || readBack.discNumber == expected.discNumber) &&
                            (!changes.discTotal.isModified || readBack.discTotal == expected.discTotal) &&
                            (!changes.genre.isModified || readBack.genre == expected.genre) &&
                            (!changes.composer.isModified || readBack.composer == expected.composer) &&
                            (!changes.comment.isModified || readBack.comment == expected.comment) &&
                            (!changes.lyrics.isModified || readBack.lyrics == expected.lyrics) &&
                            coverMatched
                        if (m4aMatches) return true
                    } else {
                        return true
                    }
                }
                if (preNativeCopy.exists()) {
                    runCatching { preNativeCopy.copyTo(workingFile, overwrite = true) }
                }
            } finally {
                if (preNativeCopy.exists()) {
                    runCatching { preNativeCopy.delete() }
                }
            }
        }

        return BinaryContainerTagCodec.writeTags(workingFile, changes, effectiveCover)
    }

    private fun writeViaNativeTagLib(
        workingFile: File,
        currentTags: TrackTags,
        changes: TagChanges,
        effectiveCover: CoverChange
    ): Boolean {
        return ParcelFileDescriptor.open(workingFile, ParcelFileDescriptor.MODE_READ_WRITE).use { pfd ->
            val existingMeta = TagLib.getMetadata(pfd.dup().detachFd(), true)
            val propMap = HashMap<String, Array<String>>()
            if (existingMeta != null) {
                propMap.putAll(existingMeta.propertyMap)
            }

            fun applyStringProp(key: String, change: FieldChange<String>, vararg aliasKeys: String) {
                when (change) {
                    is FieldChange.Unchanged -> Unit
                    is FieldChange.Clear -> {
                        propMap.remove(key)
                        aliasKeys.forEach { propMap.remove(it) }
                    }
                    is FieldChange.Set -> {
                        aliasKeys.forEach { propMap.remove(it) }
                        propMap[key] = arrayOf(change.value)
                    }
                }
            }

            applyStringProp("TITLE", changes.title)
            applyStringProp("ARTIST", changes.artist)
            applyStringProp("ALBUM", changes.album)
            applyStringProp("ALBUMARTIST", changes.albumArtist, "ALBUM ARTIST")
            when (val y = changes.year) {
                is FieldChange.Unchanged -> Unit
                is FieldChange.Clear -> {
                    propMap.remove("DATE")
                    propMap.remove("YEAR")
                }
                is FieldChange.Set -> {
                    propMap.remove("YEAR")
                    propMap["DATE"] = arrayOf(y.value.toString())
                }
            }

            if (changes.trackNumber.isModified || changes.trackTotal.isModified) {
                val targetTags = changes.applyTo(currentTags, effectiveCover)
                val formatted = TrackTags.formatNumberAndTotal(targetTags.trackNumber, targetTags.trackTotal)
                propMap.remove("TRACKTOTAL")
                propMap.remove("TOTALTRACKS")
                if (formatted == null) {
                    propMap.remove("TRACKNUMBER")
                } else {
                    propMap["TRACKNUMBER"] = arrayOf(formatted)
                }
            }

            if (changes.discNumber.isModified || changes.discTotal.isModified) {
                val targetTags = changes.applyTo(currentTags, effectiveCover)
                val formatted = TrackTags.formatNumberAndTotal(targetTags.discNumber, targetTags.discTotal)
                propMap.remove("DISCTOTAL")
                propMap.remove("TOTALDISCS")
                if (formatted == null) {
                    propMap.remove("DISCNUMBER")
                } else {
                    propMap["DISCNUMBER"] = arrayOf(formatted)
                }
            }

            applyStringProp("GENRE", changes.genre)
            applyStringProp("COMPOSER", changes.composer)
            applyStringProp("COMMENT", changes.comment, "DESCRIPTION")
            applyStringProp("LYRICS", changes.lyrics, "UNSYNCEDLYRICS")

            val propsSaved = TagLib.savePropertyMap(pfd.dup().detachFd(), propMap)
            if (!propsSaved) return@use false

            when (effectiveCover) {
                is CoverChange.Keep -> true
                is CoverChange.Remove -> {
                    val existingPics = existingMeta?.pictures ?: emptyArray()
                    val nonFront = existingPics.filter { !it.pictureType.equals("Front Cover", ignoreCase = true) }.toTypedArray()
                    TagLib.savePictures(pfd.dup().detachFd(), nonFront)
                }
                is CoverChange.Set -> {
                    val existingPics = existingMeta?.pictures ?: emptyArray()
                    val nonFront = existingPics.filter { !it.pictureType.equals("Front Cover", ignoreCase = true) }
                    val frontPic = Picture(
                        effectiveCover.bytes,
                        "Front Cover",
                        "Front Cover",
                        effectiveCover.mimeType
                    )
                    val updatedPics = (listOf(frontPic) + nonFront).toTypedArray()
                    TagLib.savePictures(pfd.dup().detachFd(), updatedPics)
                }
            }
        }
    }

    private fun mapNativeMetadataToTrackTags(
        meta: com.kyant.taglib.Metadata,
        audioProps: com.kyant.taglib.AudioProperties?,
        formatLabel: String,
        binaryFallback: TrackTags?
    ): TrackTags {
        val map = meta.propertyMap
        fun firstVal(vararg keys: String): String? {
            for (k in keys) {
                val arr = map[k] ?: map.entries.firstOrNull { it.key.equals(k, ignoreCase = true) }?.value
                val v = arr?.firstOrNull()?.trim()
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

        val frontPic = meta.pictures.firstOrNull { it.pictureType.equals("Front Cover", ignoreCase = true) }
            ?: meta.pictures.firstOrNull()
        val coverData = frontPic?.data ?: binaryFallback?.coverBytes
        val coverMime = frontPic?.mimeType?.takeIf { it.isNotBlank() } ?: binaryFallback?.coverMimeType
        val dims = coverData?.let { CoverArtProcessor.parseImageDimensionsFromHeader(it) }

        val managedKeys = setOf(
            "TITLE", "ARTIST", "ALBUM", "ALBUMARTIST", "ALBUM ARTIST", "DATE", "YEAR",
            "TRACKNUMBER", "TRACKTOTAL", "TOTALTRACKS", "DISCNUMBER", "DISCTOTAL", "TOTALDISCS",
            "GENRE", "COMPOSER", "COMMENT", "DESCRIPTION", "LYRICS", "UNSYNCEDLYRICS"
        )
        val preserved = LinkedHashMap<String, List<String>>()
        binaryFallback?.preservedProperties?.forEach { (k, v) -> preserved[k] = v }
        for ((k, arr) in map) {
            if (k.uppercase(java.util.Locale.ROOT) !in managedKeys && arr.isNotEmpty()) {
                preserved[k.uppercase(java.util.Locale.ROOT)] = arr.toList()
            }
        }

        return TrackTags(
            title = firstVal("TITLE") ?: binaryFallback?.title,
            artist = firstVal("ARTIST") ?: binaryFallback?.artist,
            album = firstVal("ALBUM") ?: binaryFallback?.album,
            albumArtist = firstVal("ALBUMARTIST", "ALBUM ARTIST") ?: binaryFallback?.albumArtist,
            year = TrackTags.parseYear(firstVal("DATE", "YEAR")) ?: binaryFallback?.year,
            trackNumber = trkNum ?: binaryFallback?.trackNumber,
            trackTotal = trkTot ?: binaryFallback?.trackTotal,
            discNumber = dscNum ?: binaryFallback?.discNumber,
            discTotal = dscTot ?: binaryFallback?.discTotal,
            genre = firstVal("GENRE") ?: binaryFallback?.genre,
            composer = firstVal("COMPOSER") ?: binaryFallback?.composer,
            comment = firstVal("COMMENT", "DESCRIPTION") ?: binaryFallback?.comment,
            lyrics = firstVal("LYRICS", "UNSYNCEDLYRICS") ?: binaryFallback?.lyrics,
            coverBytes = coverData,
            coverMimeType = coverMime,
            coverWidth = dims?.first,
            coverHeight = dims?.second,
            durationMs = audioProps?.length?.takeIf { it > 0 }?.let { it * 1000L } ?: (binaryFallback?.durationMs ?: 0L),
            bitrateKbps = audioProps?.bitrate ?: (binaryFallback?.bitrateKbps ?: 0),
            sampleRateHz = audioProps?.sampleRate ?: (binaryFallback?.sampleRateHz ?: 0),
            channels = audioProps?.channels ?: (binaryFallback?.channels ?: 0),
            formatName = formatLabel,
            otherPicturesCount = meta.pictures.count { !it.pictureType.equals("Front Cover", ignoreCase = true) }
                .coerceAtLeast(binaryFallback?.otherPicturesCount ?: 0),
            hasSyncedLyricsFrame = binaryFallback?.hasSyncedLyricsFrame ?: false,
            preservedProperties = preserved
        )
    }

    private fun copyUriToFile(uri: Uri, dest: File): Boolean {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                    output.fd.sync()
                }
                true
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    private fun guessExtension(uri: Uri): String {
        val last = uri.lastPathSegment ?: return "tmp"
        val fileName = last.substringAfterLast('/').substringAfterLast(':')
        val dot = fileName.lastIndexOf('.')
        if (dot < 0 || dot + 1 >= fileName.length) return "tmp"
        val ext = fileName.substring(dot + 1).lowercase(java.util.Locale.ROOT).filter { it.isLetterOrDigit() }.take(8)
        return ext.ifEmpty { "tmp" }
    }
}
