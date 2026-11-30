package com.dentarune.player.data.metadata

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.abs

class SafeFileWriter(
    private val context: Context,
    private val availableSpaceProvider: (File) -> Long = { dir -> dir.usableSpace }
) {
    enum class JournalStage {
        STAGE_PREPARED,
        STAGE_REPLACING_ORIGINAL,
        STAGE_COMPLETED
    }

    data class JournalEntry(
        val transactionId: String,
        val trackId: Long,
        val targetUri: String,
        val targetFilePath: String?,
        val backupFilePath: String,
        val workingFilePath: String,
        val originalLength: Long,
        val stage: JournalStage,
        val timestampMs: Long
    )

    data class RecoveryReport(
        val inspectedEntries: Int,
        val restoredFilesCount: Int,
        val cleanedTempFilesCount: Int
    )

    companion object {
        private const val TAG = "SafeFileWriter"
        const val JOURNAL_FILE_NAME = "metadata_journal.json"
        private const val MIN_EXTRA_HEADROOM_BYTES = 512 * 1024L
        private val journalMutex = Mutex()
    }

    private val journalFile: File
        get() = File(context.filesDir, JOURNAL_FILE_NAME)

    private val backupDir: File
        get() = File(context.cacheDir, "metadata_backups").apply { mkdirs() }

    private val workDir: File
        get() = File(context.cacheDir, "metadata_work").apply { mkdirs() }

    suspend fun writeAtomically(
        uri: Uri,
        filePath: String?,
        trackId: Long,
        changes: TagChanges,
        tagReader: (File) -> TrackTags,
        tagWriter: (File, TrackTags) -> Boolean,
        failureInjector: ((JournalStage) -> Unit)? = null
    ): WriteResult = withContext(Dispatchers.IO) {
        val directFile = resolveDirectFile(uri, filePath)
        if (directFile != null) {
            if (!directFile.exists() || !directFile.isFile) {
                return@withContext WriteResult.Failure(uri, trackId, WriteErrorReason.FILE_NOT_FOUND, "Target file does not exist")
            }
            if (!directFile.canRead()) {
                return@withContext WriteResult.Failure(uri, trackId, WriteErrorReason.NO_PERMISSION, "Cannot read target file")
            }

            if (uri.scheme != "content" && !directFile.canWrite()) {
                val reason = if (isRemovableSdCardPath(directFile.absolutePath)) {
                    WriteErrorReason.SD_CARD_RESTRICTED
                } else {
                    WriteErrorReason.READ_ONLY
                }
                return@withContext WriteResult.Failure(uri, trackId, reason, "Target file is read-only")
            }
        }

        val txId = "${trackId}_${System.nanoTime()}"
        val ext = directFile?.extension?.takeIf { it.isNotBlank() } ?: "tmp"
        val backupFile = File(backupDir, "backup_$txId.bak")
        val workingFile = File(workDir, "work_$txId.$ext")

        try {

            val sourceLength = directFile?.length() ?: queryUriSize(uri)
            if (sourceLength <= 0L) {
                return@withContext WriteResult.Failure(uri, trackId, WriteErrorReason.FILE_NOT_FOUND, "Empty or missing audio file")
            }
            val requiredBytes = sourceLength * 2L + MIN_EXTRA_HEADROOM_BYTES
            val availableBytes = availableSpaceProvider(context.cacheDir)
            if (availableBytes < requiredBytes) {
                return@withContext WriteResult.Failure(
                    uri,
                    trackId,
                    WriteErrorReason.INSUFFICIENT_STORAGE,
                    "Insufficient cache space: required $requiredBytes bytes, available $availableBytes bytes"
                )
            }

            if (!copySourceToFile(uri, directFile, backupFile) || backupFile.length() != sourceLength) {
                return@withContext WriteResult.Failure(uri, trackId, WriteErrorReason.IO_ERROR, "Failed to create safety backup copy")
            }
            copyFileWithSync(backupFile, workingFile)

            val container = BinaryContainerTagCodec.detectContainer(workingFile)
            if (!container.isSupported) {
                return@withContext WriteResult.Failure(
                    uri,
                    trackId,
                    WriteErrorReason.UNSUPPORTED_FORMAT,
                    "Unsupported audio format: ${container.formatLabel}"
                )
            }

            val originalTags = tagReader(workingFile)
            val expectedTags = changes.applyTo(originalTags, changes.cover)

            val entry = JournalEntry(
                transactionId = txId,
                trackId = trackId,
                targetUri = uri.toString(),
                targetFilePath = directFile?.absolutePath ?: filePath,
                backupFilePath = backupFile.absolutePath,
                workingFilePath = workingFile.absolutePath,
                originalLength = sourceLength,
                stage = JournalStage.STAGE_PREPARED,
                timestampMs = System.currentTimeMillis()
            )
            upsertJournalEntry(entry)
            failureInjector?.invoke(JournalStage.STAGE_PREPARED)

            val writeOk = tagWriter(workingFile, originalTags)
            if (!writeOk || !workingFile.exists() || workingFile.length() <= 16L) {
                removeJournalEntry(txId)
                return@withContext WriteResult.Failure(
                    uri,
                    trackId,
                    WriteErrorReason.VERIFICATION_FAILED,
                    "Tag writer failed on temporary working copy"
                )
            }

            val verifiedWorkingTags = tagReader(workingFile)
            val verificationError = verifyReadBack(originalTags, expectedTags, verifiedWorkingTags, changes)
            if (verificationError != null) {
                removeJournalEntry(txId)
                return@withContext WriteResult.Failure(
                    uri,
                    trackId,
                    WriteErrorReason.VERIFICATION_FAILED,
                    verificationError
                )
            }

            upsertJournalEntry(entry.copy(stage = JournalStage.STAGE_REPLACING_ORIGINAL))

            val replaceResult = try {
                replaceOriginalFromWorkingCopy(uri, directFile, workingFile) {
                    failureInjector?.invoke(JournalStage.STAGE_REPLACING_ORIGINAL)
                }
            } catch (t: Throwable) {

                if (restoreFromBackupSync(uri, directFile, backupFile)) {
                    removeJournalEntry(txId)
                }
                return@withContext WriteResult.Failure(
                    uri,
                    trackId,
                    classifyException(t, directFile?.absolutePath ?: filePath),
                    t.message ?: "Interrupted during file replacement; original restored from backup"
                )
            }

            if (!replaceResult) {
                if (restoreFromBackupSync(uri, directFile, backupFile)) {
                    removeJournalEntry(txId)
                }
                return@withContext WriteResult.Failure(
                    uri,
                    trackId,
                    WriteErrorReason.IO_ERROR,
                    "Could not write verified copy to target; original restored from backup"
                )
            }

            if (directFile != null) {
                val finalTags = tagReader(directFile)
                val finalErr = verifyReadBack(originalTags, expectedTags, finalTags, changes)
                if (finalErr != null) {
                    if (restoreFromBackupSync(uri, directFile, backupFile)) {
                        removeJournalEntry(txId)
                    }
                    return@withContext WriteResult.Failure(
                        uri,
                        trackId,
                        WriteErrorReason.VERIFICATION_FAILED,
                        "Final verification failed ($finalErr); original restored from backup"
                    )
                }
            }

            removeJournalEntry(txId)
            WriteResult.Success(uri = uri, trackId = trackId, updatedTags = verifiedWorkingTags)
        } catch (se: SecurityException) {
            WriteResult.Failure(uri, trackId, WriteErrorReason.NO_PERMISSION, se.message ?: "SecurityException")
        } catch (t: Throwable) {
            WriteResult.Failure(
                uri,
                trackId,
                classifyException(t, directFile?.absolutePath ?: filePath),
                t.message ?: "Unexpected write error"
            )
        } finally {

            val stillInJournal = readAllJournalEntriesSync().any { it.transactionId == txId }
            if (!stillInJournal) {
                backupFile.delete()
                workingFile.delete()
            }
        }
    }

    suspend fun recoverPendingTransactions(): RecoveryReport = withContext(Dispatchers.IO) {
        journalMutex.withLock {
            val entries = readAllJournalEntriesSync()
            if (entries.isEmpty()) {
                return@withLock RecoveryReport(0, 0, 0)
            }
            var restored = 0
            var cleaned = 0
            for (entry in entries) {
                val backup = File(entry.backupFilePath)
                val work = File(entry.workingFilePath)
                val targetFile = entry.targetFilePath?.let { File(it) }
                val targetUri = try { Uri.parse(entry.targetUri) } catch (_: Throwable) { Uri.EMPTY }

                if (backup.exists() && backup.length() > 0L) {
                    val needsRestore = entry.stage == JournalStage.STAGE_REPLACING_ORIGINAL ||
                        (targetFile != null && (!targetFile.exists() || targetFile.length() == 0L ||
                            !BinaryContainerTagCodec.detectContainer(targetFile).isSupported))
                    if (needsRestore) {
                        val ok = restoreFromBackupSync(targetUri, targetFile, backup)
                        if (ok) {
                            restored++
                            Log.i(TAG, "Recovered interrupted metadata write for trackId=${entry.trackId}")
                        }
                    }
                }
                if (backup.exists() && backup.delete()) cleaned++
                if (work.exists() && work.delete()) cleaned++
            }
            writeAllJournalEntriesSync(emptyList())
            RecoveryReport(entries.size, restored, cleaned)
        }
    }

    internal fun readAllJournalEntriesSync(): List<JournalEntry> {
        val f = journalFile
        if (!f.exists() || f.length() == 0L) return emptyList()
        return try {
            val raw = f.readText(Charsets.UTF_8)
            val arr = JSONArray(raw)
            val list = ArrayList<JournalEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    JournalEntry(
                        transactionId = o.getString("transactionId"),
                        trackId = o.optLong("trackId", 0L),
                        targetUri = o.optString("targetUri", ""),
                        targetFilePath = o.optString("targetFilePath").takeIf { it.isNotBlank() },
                        backupFilePath = o.getString("backupFilePath"),
                        workingFilePath = o.getString("workingFilePath"),
                        originalLength = o.optLong("originalLength", 0L),
                        stage = runCatching { JournalStage.valueOf(o.getString("stage")) }
                            .getOrDefault(JournalStage.STAGE_PREPARED),
                        timestampMs = o.optLong("timestampMs", 0L)
                    )
                )
            }
            list
        } catch (_: Throwable) {
            emptyList()
        }
    }

    internal suspend fun upsertJournalEntry(entry: JournalEntry) {
        journalMutex.withLock {
            val current = readAllJournalEntriesSync().filterNot { it.transactionId == entry.transactionId }
            writeAllJournalEntriesSync(current + entry)
        }
    }

    private suspend fun removeJournalEntry(transactionId: String) {
        journalMutex.withLock {
            val current = readAllJournalEntriesSync().filterNot { it.transactionId == transactionId }
            writeAllJournalEntriesSync(current)
        }
    }

    private fun writeAllJournalEntriesSync(entries: List<JournalEntry>) {
        if (entries.isEmpty()) {
            if (journalFile.exists()) journalFile.delete()
            return
        }
        val arr = JSONArray()
        for (e in entries) {
            arr.put(
                JSONObject().apply {
                    put("transactionId", e.transactionId)
                    put("trackId", e.trackId)
                    put("targetUri", e.targetUri)
                    if (!e.targetFilePath.isNullOrBlank()) put("targetFilePath", e.targetFilePath)
                    put("backupFilePath", e.backupFilePath)
                    put("workingFilePath", e.workingFilePath)
                    put("originalLength", e.originalLength)
                    put("stage", e.stage.name)
                    put("timestampMs", e.timestampMs)
                }
            )
        }
        FileOutputStream(journalFile).use { fos ->
            fos.write(arr.toString().toByteArray(Charsets.UTF_8))
            fos.fd.sync()
        }
    }

    private fun verifyReadBack(
        original: TrackTags,
        expected: TrackTags,
        actual: TrackTags,
        changes: TagChanges
    ): String? {
        if (actual.formatName.isBlank() || actual.formatName == "UNSUPPORTED") {
            return "Read-back format is invalid: ${actual.formatName}"
        }
        if (original.formatName.isNotBlank() && actual.formatName != original.formatName) {
            return "Format changed unexpectedly from ${original.formatName} to ${actual.formatName}"
        }
        if (original.durationMs > 0L && actual.durationMs > 0L && abs(original.durationMs - actual.durationMs) > 2000L) {
            return "Duration mismatch: original=${original.durationMs}ms vs actual=${actual.durationMs}ms"
        }
        if (changes.title.isModified && actual.title != expected.title) {
            return "Title verification failed: expected '${expected.title}', got '${actual.title}'"
        }
        if (changes.artist.isModified && actual.artist != expected.artist) {
            return "Artist verification failed: expected '${expected.artist}', got '${actual.artist}'"
        }
        if (changes.album.isModified && actual.album != expected.album) {
            return "Album verification failed: expected '${expected.album}', got '${actual.album}'"
        }
        if (changes.albumArtist.isModified && actual.albumArtist != expected.albumArtist) {
            return "AlbumArtist verification failed: expected '${expected.albumArtist}', got '${actual.albumArtist}'"
        }
        if (changes.year.isModified && actual.year != expected.year) {
            return "Year verification failed: expected '${expected.year}', got '${actual.year}'"
        }
        if (changes.trackNumber.isModified && actual.trackNumber != expected.trackNumber) {
            return "TrackNumber verification failed: expected '${expected.trackNumber}', got '${actual.trackNumber}'"
        }
        if (changes.trackTotal.isModified && actual.trackTotal != expected.trackTotal) {
            return "TrackTotal verification failed: expected '${expected.trackTotal}', got '${actual.trackTotal}'"
        }
        if (changes.discNumber.isModified && actual.discNumber != expected.discNumber) {
            return "DiscNumber verification failed: expected '${expected.discNumber}', got '${actual.discNumber}'"
        }
        if (changes.discTotal.isModified && actual.discTotal != expected.discTotal) {
            return "DiscTotal verification failed: expected '${expected.discTotal}', got '${actual.discTotal}'"
        }
        if (changes.genre.isModified && actual.genre != expected.genre) {
            return "Genre verification failed: expected '${expected.genre}', got '${actual.genre}'"
        }
        if (changes.composer.isModified && actual.composer != expected.composer) {
            return "Composer verification failed: expected '${expected.composer}', got '${actual.composer}'"
        }
        if (changes.comment.isModified && actual.comment != expected.comment) {
            return "Comment verification failed: expected '${expected.comment}', got '${actual.comment}'"
        }
        if (changes.lyrics.isModified && actual.lyrics != expected.lyrics) {
            return "Lyrics verification failed: expected '${expected.lyrics}', got '${actual.lyrics}'"
        }
        when (val cov = changes.cover) {
            is CoverChange.Keep -> {
                if (original.hasFrontCover && !actual.hasFrontCover) {
                    return "Existing front cover was lost during tag write"
                }
            }
            is CoverChange.Remove -> {
                if (actual.hasFrontCover && actual.otherPicturesCount == 0) {
                    return "Front cover was not removed"
                }
            }
            is CoverChange.Set -> {
                if (!actual.hasFrontCover || actual.coverBytes == null || !actual.coverBytes.contentEquals(cov.bytes)) {
                    return "Embedded front cover bytes do not match expected cover"
                }
            }
        }
        return null
    }

    private fun resolveDirectFile(uri: Uri, filePath: String?): File? {
        val uriPath = uri.path
        if (uri.scheme == "file" && !uriPath.isNullOrBlank()) {
            return File(uriPath)
        }
        if (!filePath.isNullOrBlank()) {
            val f = File(filePath)
            if (f.exists()) return f
        }
        return null
    }

    private fun queryUriSize(uri: Uri): Long {
        return try {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.length.takeIf { it > 0L }
            } ?: context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx).takeIf { it > 0L } else null
                } else null
            } ?: context.contentResolver.openInputStream(uri)?.use { it.available().toLong() } ?: 0L
        } catch (_: Throwable) {
            0L
        }
    }

    private fun copySourceToFile(uri: Uri, directFile: File?, dest: File): Boolean {
        return try {
            if (directFile != null && directFile.exists() && directFile.canRead()) {
                copyFileWithSync(directFile, dest)
                true
            } else {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output ->
                        input.copyTo(output)
                        output.fd.sync()
                    }
                    true
                } ?: false
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun replaceOriginalFromWorkingCopy(
        uri: Uri,
        directFile: File?,
        workingFile: File,
        midWriteHook: () -> Unit
    ): Boolean {
        if (directFile != null && directFile.canWrite() && (uri.scheme == "file" || uri.scheme == null)) {
            FileInputStream(workingFile).use { input ->
                FileOutputStream(directFile, false).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    val firstRead = input.read(buffer)
                    if (firstRead > 0) {
                        output.write(buffer, 0, firstRead)
                    }
                    midWriteHook()
                    var n = input.read(buffer)
                    while (n >= 0) {
                        if (n > 0) output.write(buffer, 0, n)
                        n = input.read(buffer)
                    }
                    output.flush()
                    output.fd.sync()
                }
            }
            return true
        }

        val pfd = context.contentResolver.openFileDescriptor(uri, "rwt")
            ?: context.contentResolver.openFileDescriptor(uri, "rw")
            ?: return false
        pfd.use { descriptor ->
            FileInputStream(workingFile).use { input ->
                FileOutputStream(descriptor.fileDescriptor).use { output ->
                    output.channel.truncate(0L)
                    output.channel.position(0L)
                    val buffer = ByteArray(16 * 1024)
                    val firstRead = input.read(buffer)
                    if (firstRead > 0) {
                        output.write(buffer, 0, firstRead)
                    }
                    midWriteHook()
                    var n = input.read(buffer)
                    while (n >= 0) {
                        if (n > 0) output.write(buffer, 0, n)
                        n = input.read(buffer)
                    }
                    output.flush()
                    descriptor.fileDescriptor.sync()
                }
            }
        }
        return true
    }

    private fun restoreFromBackupSync(uri: Uri, directFile: File?, backupFile: File): Boolean {
        if (!backupFile.exists() || backupFile.length() == 0L) return false
        return try {
            if (directFile != null && directFile.canWrite() && (uri.scheme == "file" || uri.scheme == null)) {
                copyFileWithSync(backupFile, directFile)
                true
            } else {
                val pfd = context.contentResolver.openFileDescriptor(uri, "rwt")
                    ?: context.contentResolver.openFileDescriptor(uri, "rw")
                    ?: return false
                pfd.use { descriptor ->
                    FileInputStream(backupFile).use { input ->
                        FileOutputStream(descriptor.fileDescriptor).use { output ->
                            output.channel.truncate(0L)
                            output.channel.position(0L)
                            input.copyTo(output)
                            output.flush()
                            descriptor.fileDescriptor.sync()
                        }
                    }
                }
                true
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun copyFileWithSync(src: File, dst: File) {
        FileInputStream(src).use { input ->
            FileOutputStream(dst, false).use { output ->
                input.copyTo(output)
                output.flush()
                output.fd.sync()
            }
        }
    }

    private fun isRemovableSdCardPath(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val normalized = path.lowercase(java.util.Locale.ROOT)
        return normalized.startsWith("/storage/") &&
            !normalized.startsWith("/storage/emulated/") &&
            !normalized.startsWith("/storage/self/")
    }

    private fun classifyException(t: Throwable, path: String?): WriteErrorReason {
        val msg = (t.message ?: "").lowercase(java.util.Locale.ROOT)
        return when {
            t is SecurityException || t is android.app.RecoverableSecurityException -> WriteErrorReason.NO_PERMISSION
            msg.contains("permission") || msg.contains("eacces") || msg.contains("eperm") -> WriteErrorReason.NO_PERMISSION
            msg.contains("enospc") || msg.contains("no space") -> WriteErrorReason.INSUFFICIENT_STORAGE
            msg.contains("erofs") || msg.contains("read-only") -> WriteErrorReason.READ_ONLY
            isRemovableSdCardPath(path) -> WriteErrorReason.SD_CARD_RESTRICTED
            else -> WriteErrorReason.IO_ERROR
        }
    }
}
