package com.dentarune.player.data.metadata

import android.content.Context
import android.net.Uri
import android.util.Log
import com.dentarune.player.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object MetadataDebugDiagnostics {
    private const val TAG = "MetadataDebug"

    data class SelfTestReport(
        val success: Boolean,
        val formatName: String,
        val initialTags: TrackTags,
        val modifiedTags: TrackTags?,
        val restoredTags: TrackTags?,
        val logLines: List<String>
    )

    suspend fun runTrackRoundTripSelfTest(
        context: Context,
        targetFile: File,
        trackId: Long = 999_001L
    ): SelfTestReport = withContext(Dispatchers.IO) {
        val logs = ArrayList<String>()
        fun log(msg: String) {
            logs.add(msg)
            if (BuildConfig.DEBUG) {
                Log.d(TAG, msg)
            }
        }

        val engine = TagEngine(context)
        log("=== Starting Metadata Round-Trip Self-Test on ${targetFile.name} (${targetFile.length()} bytes) ===")

        val initial = engine.readFromFile(targetFile)
        log("1. Initial read: format=${initial.formatName}, title='${initial.title}', artist='${initial.artist}', album='${initial.album}', track=${initial.formattedTrackNumber}, year=${initial.year}, hasCover=${initial.hasFrontCover}")

        if (initial.formatName.isBlank() || initial.formatName == "UNSUPPORTED") {
            log("ABORT: Format is unsupported (${initial.formatName})")
            return@withContext SelfTestReport(false, initial.formatName, initial, null, null, logs)
        }

        val testTitle = "${initial.title ?: "Untitled"} [DiagnosticTest]"
        val testComment = "Dentarune SelfTest OK"
        val testChanges = TagChanges(
            title = FieldChange.Set(testTitle),
            comment = FieldChange.Set(testComment)
        )

        val writeTestRes = engine.write(
            uri = Uri.fromFile(targetFile),
            changes = testChanges,
            trackId = trackId,
            filePath = targetFile.absolutePath
        )

        if (writeTestRes !is WriteResult.Success) {
            val err = (writeTestRes as? WriteResult.Failure)?.let { "${it.reason}: ${it.details}" } ?: "Unknown"
            log("2. Test write FAILED: $err")
            return@withContext SelfTestReport(false, initial.formatName, initial, null, null, logs)
        }

        val afterTestWrite = engine.readFromFile(targetFile)
        log("2. Test write verified: title='${afterTestWrite.title}', comment='${afterTestWrite.comment}'")

        val restoreChanges = TagChanges(
            title = if (initial.title == null) FieldChange.Clear else FieldChange.Set(initial.title),
            comment = if (initial.comment == null) FieldChange.Clear else FieldChange.Set(initial.comment)
        )

        val restoreRes = engine.write(
            uri = Uri.fromFile(targetFile),
            changes = restoreChanges,
            trackId = trackId,
            filePath = targetFile.absolutePath
        )

        if (restoreRes !is WriteResult.Success) {
            val err = (restoreRes as? WriteResult.Failure)?.let { "${it.reason}: ${it.details}" } ?: "Unknown"
            log("3. Restore write FAILED: $err")
            return@withContext SelfTestReport(false, initial.formatName, initial, afterTestWrite, null, logs)
        }

        val restored = engine.readFromFile(targetFile)
        val ok = restored.title == initial.title &&
            restored.artist == initial.artist &&
            restored.album == initial.album &&
            restored.comment == initial.comment &&
            restored.hasFrontCover == initial.hasFrontCover
        log("3. Restore verified (ok=$ok): title='${restored.title}', comment='${restored.comment}', hasCover=${restored.hasFrontCover}")
        log("=== Completed Metadata Round-Trip Self-Test: ${if (ok) "PASSED" else "FAILED"} ===")

        SelfTestReport(
            success = ok,
            formatName = initial.formatName,
            initialTags = initial,
            modifiedTags = afterTestWrite,
            restoredTags = restored,
            logLines = logs
        )
    }
}
