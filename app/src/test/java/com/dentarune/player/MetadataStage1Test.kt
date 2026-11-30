package com.dentarune.player

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.dentarune.player.data.metadata.AlbumCoverAndArtistEditDraft
import com.dentarune.player.data.metadata.AlbumOutlierAnalysis
import com.dentarune.player.data.metadata.AutoNumberSequentialBuilder
import com.dentarune.player.data.metadata.BatchWriteRequest
import com.dentarune.player.data.metadata.BinaryContainerTagCodec
import com.dentarune.player.data.metadata.CoverArtProcessor
import com.dentarune.player.data.metadata.CoverChange
import com.dentarune.player.data.metadata.FieldChange
import com.dentarune.player.data.metadata.MetadataDebugDiagnostics
import com.dentarune.player.data.metadata.MetadataFieldKey
import com.dentarune.player.data.metadata.MultiTrackDirtyTracker
import com.dentarune.player.data.metadata.MultiTrackFieldValue
import com.dentarune.player.data.metadata.MultiTrackTagSummary
import com.dentarune.player.data.metadata.SafeFileWriter
import com.dentarune.player.data.metadata.SingleTrackEditorDraft
import com.dentarune.player.data.metadata.TagChanges
import com.dentarune.player.data.metadata.TagEditorTarget
import com.dentarune.player.data.metadata.TagEngine
import com.dentarune.player.data.metadata.TrackTags
import com.dentarune.player.data.metadata.WriteAccessCoordinator
import com.dentarune.player.data.metadata.WriteAccessResolution
import com.dentarune.player.data.metadata.WriteErrorReason
import com.dentarune.player.data.metadata.WriteResult
import com.dentarune.player.data.match.MetadataMatcher
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.online.AlbumQuery
import com.dentarune.player.data.online.CoverCandidate
import com.dentarune.player.data.online.CoverCandidateVerifier
import com.dentarune.player.data.online.MetadataSourceType
import com.dentarune.player.data.online.MetadataSuggestion
import com.dentarune.player.data.online.MusicBrainzRateLimiter
import com.dentarune.player.data.online.OnlineMetadataCache
import com.dentarune.player.data.online.OnlineMetadataOrchestrator
import com.dentarune.player.data.online.OnlineMetadataParsers
import com.dentarune.player.data.online.TrackQuery
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MetadataStage1Test {

    private lateinit var context: Context
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = File(context.cacheDir, "stage1_metadata_tests_${System.nanoTime()}").apply { mkdirs() }
    }

    @Test
    fun `parseNumberAndTotal and formatNumberAndTotal handle all n over total variants`() {
        assertEquals(3 to 12, TrackTags.parseNumberAndTotal("3/12"))
        assertEquals(3 to 12, TrackTags.parseNumberAndTotal("03 / 12"))
        assertEquals(7 to null, TrackTags.parseNumberAndTotal("7"))
        assertEquals(null to 10, TrackTags.parseNumberAndTotal("/10"))
        assertEquals(4 to 15, TrackTags.parseNumberAndTotal("4", explicitTotal = "15"))
        assertEquals(null to null, TrackTags.parseNumberAndTotal(null, null))
        assertEquals(null to null, TrackTags.parseNumberAndTotal("invalid"))

        assertEquals("3/12", TrackTags.formatNumberAndTotal(3, 12))
        assertEquals("7", TrackTags.formatNumberAndTotal(7, null))
        assertEquals("0/10", TrackTags.formatNumberAndTotal(null, 10))
        assertNull(TrackTags.formatNumberAndTotal(null, null))
        assertNull(TrackTags.formatNumberAndTotal(0, 0))
    }

    @Test
    fun `normalizeArtists and AudioTrack individualArtists split all supported delimiters`() {
        val raw = "Daft Punk, Pharrell Williams & Nile Rodgers; Giorgio Moroder × Кino 、初音ミク feat. Ado ft. Yoasobi"
        val normalized = TrackTags.normalizeArtists(raw)
        assertEquals(
            listOf(
                "Daft Punk",
                "Pharrell Williams",
                "Nile Rodgers",
                "Giorgio Moroder",
                "Кino",
                "初音ミク",
                "Ado",
                "Yoasobi"
            ),
            normalized
        )

        val audioTrack = AudioTrack(
            id = 1L,
            title = "Get Lucky",
            artist = raw,
            album = "Random Access Memories",
            albumId = 10L,
            durationMs = 240_000L,
            contentUri = "file:///tmp/test.mp3"
        )
        assertEquals(normalized, audioTrack.individualArtists)
    }

    @Test
    fun `multiTrackDirtyTracker preserves Mixed fields when untouched and applies only dirty edits`() {
        val t1 = TrackTags(
            title = "Track One",
            artist = "Artist A",
            album = "Shared Album",
            albumArtist = "Shared Album Artist",
            year = 2022,
            trackNumber = 1,
            trackTotal = 10,
            genre = "Synthwave",
            comment = "Comment 1"
        )
        val t2 = TrackTags(
            title = "Track Two",
            artist = "Artist B", // Different artist -> Mixed!
            album = "Shared Album",
            albumArtist = "Shared Album Artist",
            year = 2022,
            trackNumber = 2,
            trackTotal = 10,
            genre = "Darksynth", // Different genre -> Mixed!
            comment = "Comment 2"
        )

        val summary = MultiTrackTagSummary.fromTracks(listOf(t1, t2))
        assertEquals(MultiTrackFieldValue.Uniform("Shared Album"), summary.album)
        assertEquals(MultiTrackFieldValue.Mixed, summary.artist)
        assertEquals(MultiTrackFieldValue.Mixed, summary.genre)
        assertEquals(MultiTrackFieldValue.Uniform(2022), summary.year)

        val tracker = MultiTrackDirtyTracker(summary)
        // User edits only year (2024) and clears albumArtist, leaving Mixed artist & genre untouched
        tracker.editIntField(MetadataFieldKey.YEAR, 2024)
        tracker.editStringField(MetadataFieldKey.ALBUM_ARTIST, "")

        val changes = tracker.buildTagChanges()
        assertTrue(changes.hasAnyChange())
        assertEquals(setOf(MetadataFieldKey.YEAR, MetadataFieldKey.ALBUM_ARTIST), changes.changedFieldKeys())
        assertEquals(setOf(MetadataFieldKey.ALBUM_ARTIST), changes.clearedFieldKeys())
        assertEquals(FieldChange.Unchanged, changes.artist)
        assertEquals(FieldChange.Unchanged, changes.genre)

        val updatedT1 = changes.applyTo(t1)
        val updatedT2 = changes.applyTo(t2)
        // Untouched Mixed artists and genres remain intact per track!
        assertEquals("Artist A", updatedT1.artist)
        assertEquals("Artist B", updatedT2.artist)
        assertEquals("Synthwave", updatedT1.genre)
        assertEquals("Darksynth", updatedT2.genre)
        // Edited year and cleared albumArtist are applied to both
        assertEquals(2024, updatedT1.year)
        assertEquals(2024, updatedT2.year)
        assertNull(updatedT1.albumArtist)
        assertNull(updatedT2.albumArtist)
    }

    @Test
    fun `mp3 read and write roundTrip preserves Unicode, cover, SYLT, ReplayGain, and syncs ID3v1`() = runBlocking {
        val mp3File = createSyntheticMp3File(
            File(tempDir, "unicode_test.mp3"),
            includeId3v1 = true,
            includeSyltAndReplayGain = true,
            includeBackCover = true
        )
        val engine = TagEngine(context)

        val initial = engine.readFromFile(mp3File)
        assertEquals("MP3", initial.formatName)
        assertTrue(initial.hasSyncedLyricsFrame)
        assertEquals(1, initial.otherPicturesCount)
        assertEquals(listOf("-6.42 dB"), initial.preservedProperties["REPLAYGAIN_TRACK_GAIN"])

        val frontCoverBytes = createMinimalPngBytes(width = 64, height = 64)
        val changes = TagChanges(
            title = FieldChange.Set("Группа крови • 夜に駆ける • 봄날 🎵"),
            artist = FieldChange.Set("Кино, YOASOBI & BTS"),
            album = FieldChange.Set("Легенды Азии и Рока 繁體"),
            albumArtist = FieldChange.Set("Various Artists"),
            year = FieldChange.Set(2025),
            trackNumber = FieldChange.Set(5),
            trackTotal = FieldChange.Set(12),
            discNumber = FieldChange.Set(1),
            discTotal = FieldChange.Set(2),
            genre = FieldChange.Set("Post-Punk / J-Pop"),
            composer = FieldChange.Set("Виктор Цой & Ayase"),
            comment = FieldChange.Set("Mastered 24-bit 🔥"),
            lyrics = FieldChange.Set("Теплое место, но улицы ждут\n沈むように溶けてゆくように"),
            cover = CoverChange.Set(frontCoverBytes, "image/png", 64, 64)
        )

        val result = engine.write(
            uri = Uri.fromFile(mp3File),
            changes = changes,
            trackId = 101L,
            filePath = mp3File.absolutePath
        )
        assertTrue("Expected success but got $result", result is WriteResult.Success)

        val readBack = engine.readFromFile(mp3File)
        assertEquals("Группа крови • 夜に駆ける • 봄날 🎵", readBack.title)
        assertEquals("Кино, YOASOBI & BTS", readBack.artist)
        assertEquals("Легенды Азии и Рока 繁體", readBack.album)
        assertEquals("Various Artists", readBack.albumArtist)
        assertEquals(2025, readBack.year)
        assertEquals(5, readBack.trackNumber)
        assertEquals(12, readBack.trackTotal)
        assertEquals("5/12", readBack.formattedTrackNumber)
        assertEquals(1, readBack.discNumber)
        assertEquals(2, readBack.discTotal)
        assertEquals("Post-Punk / J-Pop", readBack.genre)
        assertEquals("Виктор Цой & Ayase", readBack.composer)
        assertEquals("Mastered 24-bit 🔥", readBack.comment)
        assertEquals("Теплое место, но улицы ждут\n沈むように溶けてゆくように", readBack.lyrics)
        assertTrue(readBack.hasFrontCover)
        assertArrayEquals(frontCoverBytes, readBack.coverBytes)
        // Non-front cover (Back Cover), SYLT, and ReplayGain TXXX must still be preserved!
        assertTrue(readBack.hasSyncedLyricsFrame)
        assertEquals(1, readBack.otherPicturesCount)
        assertEquals(listOf("-6.42 dB"), readBack.preservedProperties["REPLAYGAIN_TRACK_GAIN"])

        // Test clearing a field removes the tag rather than writing empty string
        val clearChanges = TagChanges(
            comment = FieldChange.Clear,
            composer = FieldChange.Clear
        )
        val clearResult = engine.write(Uri.fromFile(mp3File), clearChanges, trackId = 101L, filePath = mp3File.absolutePath)
        assertTrue(clearResult is WriteResult.Success)
        val afterClear = engine.readFromFile(mp3File)
        assertNull(afterClear.comment)
        assertNull(afterClear.composer)
        assertEquals("Группа крови • 夜に駆ける • 봄날 🎵", afterClear.title)
    }

    @Test
    fun `flac ogg opus m4a and wav containers support full tag and cover roundTrip`() = runBlocking {
        val engine = TagEngine(context)
        val coverBytes = createMinimalPngBytes(width = 32, height = 32)
        val containers = listOf(
            createSyntheticFlacFile(File(tempDir, "sample.flac")),
            createSyntheticOggFile(File(tempDir, "sample.ogg"), isOpus = false),
            createSyntheticOggFile(File(tempDir, "sample.opus"), isOpus = true),
            createSyntheticM4aFile(File(tempDir, "sample.m4a")),
            createSyntheticWavFile(File(tempDir, "sample.wav"))
        )

        for ((idx, file) in containers.withIndex()) {
            val changes = TagChanges(
                title = FieldChange.Set("Трек ${idx + 1} • 曲 ${idx + 1} • 노래"),
                artist = FieldChange.Set("Исполнитель & アーティスト"),
                album = FieldChange.Set("Альбом 2025"),
                albumArtist = FieldChange.Set("Album Artist ${idx + 1}"),
                year = FieldChange.Set(2025),
                trackNumber = FieldChange.Set(idx + 1),
                trackTotal = FieldChange.Set(8),
                discNumber = FieldChange.Set(1),
                discTotal = FieldChange.Set(1),
                genre = FieldChange.Set("Electronic"),
                composer = FieldChange.Set("Composer Name"),
                comment = FieldChange.Set("Comment ${idx + 1}"),
                lyrics = FieldChange.Set("[00:01.00] Строка лирики ${idx + 1}"),
                cover = CoverChange.Set(coverBytes, "image/png", 32, 32)
            )
            val writeRes = engine.write(
                uri = Uri.fromFile(file),
                changes = changes,
                trackId = 200L + idx,
                filePath = file.absolutePath
            )
            assertTrue("Failed writing to ${file.name}: $writeRes", writeRes is WriteResult.Success)

            val readBack = engine.readFromFile(file)
            assertEquals("Failed title on ${file.name}", "Трек ${idx + 1} • 曲 ${idx + 1} • 노래", readBack.title)
            assertEquals("Failed artist on ${file.name}", "Исполнитель & アーティスト", readBack.artist)
            assertEquals("Failed album on ${file.name}", "Альбом 2025", readBack.album)
            assertEquals("Failed year on ${file.name}", 2025, readBack.year)
            assertEquals("Failed trackNumber on ${file.name}", idx + 1, readBack.trackNumber)
            assertEquals("Failed trackTotal on ${file.name}", 8, readBack.trackTotal)
            assertEquals("Failed lyrics on ${file.name}", "[00:01.00] Строка лирики ${idx + 1}", readBack.lyrics)
            assertTrue("Missing cover on ${file.name}", readBack.hasFrontCover)
            assertArrayEquals("Cover mismatch on ${file.name}", coverBytes, readBack.coverBytes)
        }
    }

    @Test
    fun `unsupported format is rejected and iTunes M4A with drms atom and stco table edits cleanly`() = runBlocking {
        val engine = TagEngine(context)

        // 1. Unsupported format (.wma) is rejected without modifying a single byte
        val wmaFile = File(tempDir, "legacy.wma")
        val originalWmaBytes = ByteArray(256) { (it * 7 + 3).toByte() }
        wmaFile.writeBytes(originalWmaBytes)

        val resWma = engine.write(
            uri = Uri.fromFile(wmaFile),
            changes = TagChanges(title = FieldChange.Set("New Title")),
            trackId = 301L,
            filePath = wmaFile.absolutePath
        )
        assertTrue(resWma is WriteResult.Failure)
        assertEquals(WriteErrorReason.UNSUPPORTED_FORMAT, (resWma as WriteResult.Failure).reason)
        assertArrayEquals(originalWmaBytes, wmaFile.readBytes())

        // 2. iTunes / Apple Music M4A containing "drms"/"sinf" atoms and fast-start moov before mdat with stco chunk offsets
        fun atom(type: String, payload: ByteArray): ByteArray {
            val res = ByteArray(8 + payload.size)
            ByteBuffer.wrap(res, 0, 4).order(ByteOrder.BIG_ENDIAN).putInt(res.size)
            System.arraycopy(type.toByteArray(Charsets.ISO_8859_1), 0, res, 4, 4)
            System.arraycopy(payload, 0, res, 8, payload.size)
            return res
        }
        val ftyp = atom("ftyp", "M4A \u0000\u0000\u0000\u0000M4A mp42isom".toByteArray(Charsets.ISO_8859_1))
        val mvhdPayload = ByteBuffer.allocate(32).order(ByteOrder.BIG_ENDIAN).apply {
            putInt(0) // version 0 & flags
            putInt(0) // creation_time
            putInt(0) // modification_time
            putInt(44100) // timescale = 44100 Hz
            putInt(44100 * 125) // duration = 125 sec
        }.array()
        val mvhd = atom("mvhd", mvhdPayload)
        val initialChunkOffset = 500
        val stcoPayload = ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN).apply {
            putInt(0) // version & flags
            putInt(1) // 1 chunk offset entry
            putInt(initialChunkOffset)
        }.array()
        val stco = atom("stco", stcoPayload)
        val sinf = atom("sinf", "drms_schi_itunes_payload".toByteArray(Charsets.ISO_8859_1))
        val stbl = atom("stbl", stco + sinf)
        val minf = atom("minf", stbl)
        val mdia = atom("mdia", minf)
        val trak = atom("trak", mdia)
        val moov = atom("moov", mvhd + trak)
        val mdat = atom("mdat", ByteArray(1024) { 0x22 })
        val oldMoovSize = moov.size

        val itunesM4a = File(tempDir, "itunes_track.m4a")
        itunesM4a.writeBytes(ftyp + moov + mdat)

        val resM4a = engine.write(
            uri = Uri.fromFile(itunesM4a),
            changes = TagChanges(
                title = FieldChange.Set("iTunes Edited Title"),
                artist = FieldChange.Set("iTunes Artist"),
                album = FieldChange.Set("iTunes Album"),
                year = FieldChange.Set(2025)
            ),
            trackId = 302L,
            filePath = itunesM4a.absolutePath
        )
        assertTrue("Expected iTunes M4A edit to succeed, got $resM4a", resM4a is WriteResult.Success)
        val readBack = engine.readFromFile(itunesM4a)
        assertEquals("iTunes Edited Title", readBack.title)
        assertEquals("iTunes Artist", readBack.artist)
        assertEquals("iTunes Album", readBack.album)
        assertEquals(2025, readBack.year)
        assertEquals(125_000L, readBack.durationMs)

        // Verify hdlr atom was written inside meta and stco chunk offset was shifted by delta = newMoovSize - oldMoovSize
        val updatedBytes = itunesM4a.readBytes()
        val updatedStr = String(updatedBytes, Charsets.ISO_8859_1)
        assertTrue("Expected Apple mdir/appl hdlr atom inside meta", updatedStr.contains("hdlr") && updatedStr.contains("mdir") && updatedStr.contains("appl"))
        val newMoovSize = ByteBuffer.wrap(updatedBytes, ftyp.size, 4).order(ByteOrder.BIG_ENDIAN).int
        val expectedDelta = newMoovSize - oldMoovSize
        val stcoIdx = updatedStr.indexOf("stco")
        assertTrue("Expected stco atom in updated M4A", stcoIdx >= 4)
        val updatedChunkOffset = ByteBuffer.wrap(updatedBytes, stcoIdx + 4 + 8, 4).order(ByteOrder.BIG_ENDIAN).int
        assertEquals("stco chunk offset must be shifted by moov size delta", initialChunkOffset + expectedDelta, updatedChunkOffset)
    }

    @Test
    fun `simulated midWrite crash restores original file byte for byte and startup recovery cleans journal`() = runBlocking {
        val mp3File = createSyntheticMp3File(File(tempDir, "crash_safety.mp3"), includeId3v1 = true, includeSyltAndReplayGain = true, includeBackCover = false)
        val originalBytes = mp3File.readBytes()
        val engine = TagEngine(context)

        // 1. Simulate a failure right during STAGE_REPLACING_ORIGINAL (after first chunk was written)
        val crashRes = engine.write(
            uri = Uri.fromFile(mp3File),
            changes = TagChanges(title = FieldChange.Set("Should Rollback On Crash")),
            trackId = 401L,
            filePath = mp3File.absolutePath,
            failureInjector = { stage ->
                if (stage == SafeFileWriter.JournalStage.STAGE_REPLACING_ORIGINAL) {
                    throw RuntimeException("Simulated mid-write power loss / IO crash")
                }
            }
        )
        assertTrue(crashRes is WriteResult.Failure)
        // Original file MUST be restored byte-for-byte from backup!
        assertArrayEquals("Original file must be restored byte-for-byte after mid-write failure", originalBytes, mp3File.readBytes())

        // 2. Simulate an uncompleted journal entry left behind when process was killed (SIGKILL)
        val killedTarget = File(tempDir, "killed_in_middle.mp3")
        val backupCopy = File(context.cacheDir, "metadata_backups/backup_killed_402.bak").apply {
            parentFile?.mkdirs()
            writeBytes(originalBytes)
        }
        val workCopy = File(context.cacheDir, "metadata_work/work_killed_402.mp3").apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(12) { 0 })
        }
        // Corrupt the target as if SIGKILL happened mid-truncation
        killedTarget.writeBytes(ByteArray(5) { 0xFF.toByte() })

        val writer = SafeFileWriter(context)
        writer.upsertJournalEntry(
            SafeFileWriter.JournalEntry(
                transactionId = "killed_402",
                trackId = 402L,
                targetUri = Uri.fromFile(killedTarget).toString(),
                targetFilePath = killedTarget.absolutePath,
                backupFilePath = backupCopy.absolutePath,
                workingFilePath = workCopy.absolutePath,
                originalLength = originalBytes.size.toLong(),
                stage = SafeFileWriter.JournalStage.STAGE_REPLACING_ORIGINAL,
                timestampMs = System.currentTimeMillis()
            )
        )

        val recoveryReport = writer.recoverPendingTransactions()
        assertEquals(1, recoveryReport.inspectedEntries)
        assertEquals(1, recoveryReport.restoredFilesCount)
        assertArrayEquals("Startup journal recovery must restore exact original file bytes", originalBytes, killedTarget.readBytes())
        assertTrue(writer.readAllJournalEntriesSync().isEmpty())
    }

    @Test
    fun `insufficient storage aborts before touching file and batch write isolates individual failures`() = runBlocking {
        val validMp3 = createSyntheticMp3File(File(tempDir, "batch_valid.mp3"), includeId3v1 = false, includeSyltAndReplayGain = false, includeBackCover = false)
        val invalidWma = File(tempDir, "batch_unsupported.wma").apply { writeBytes(ByteArray(128) { 1 }) }

        // 1. Low disk space writer
        val lowSpaceWriter = SafeFileWriter(context, availableSpaceProvider = { 100L })
        val lowSpaceEngine = TagEngine(context, lowSpaceWriter)
        val lowSpaceRes = lowSpaceEngine.write(
            uri = Uri.fromFile(validMp3),
            changes = TagChanges(title = FieldChange.Set("Low Space Test")),
            trackId = 501L,
            filePath = validMp3.absolutePath
        )
        assertTrue(lowSpaceRes is WriteResult.Failure)
        assertEquals(WriteErrorReason.INSUFFICIENT_STORAGE, (lowSpaceRes as WriteResult.Failure).reason)

        // 2. Batch write with 1 valid MP3 and 1 unsupported WMA
        val engine = TagEngine(context)
        val batchSummary = engine.writeBatch(
            listOf(
                BatchWriteRequest(
                    trackId = 502L,
                    uri = Uri.fromFile(validMp3),
                    filePath = validMp3.absolutePath,
                    changes = TagChanges(title = FieldChange.Set("Batch Success Title"))
                ),
                BatchWriteRequest(
                    trackId = 503L,
                    uri = Uri.fromFile(invalidWma),
                    filePath = invalidWma.absolutePath,
                    changes = TagChanges(title = FieldChange.Set("Batch Fail Title"))
                )
            )
        )
        assertEquals(2, batchSummary.totalRequested)
        assertEquals(1, batchSummary.succeededCount)
        assertEquals(1, batchSummary.failedCount)
        assertEquals(WriteErrorReason.UNSUPPORTED_FORMAT, batchSummary.failed.first().reason)
        assertEquals("Batch Success Title", engine.readFromFile(validMp3).title)
    }

    @Test
    fun `debugDiagnostics roundTrip selfTest succeeds and writeAccessCoordinator handles SDK levels`() = runBlocking {
        val mp3File = createSyntheticMp3File(File(tempDir, "diag.mp3"), includeId3v1 = true, includeSyltAndReplayGain = false, includeBackCover = false)
        val report = MetadataDebugDiagnostics.runTrackRoundTripSelfTest(context, mp3File)
        assertTrue("Expected diagnostic self-test to pass: ${report.logLines}", report.success)
        assertEquals(report.initialTags.title, report.restoredTags?.title)

        // Verify WriteAccessCoordinator on API 28 for content:// URIs
        val coordApi28 = WriteAccessCoordinator(context, sdkIntProvider = { 28 })
        val contentUri = Uri.parse("content://media/external/audio/media/777")
        val res28 = coordApi28.prepareWriteAccess(
            listOf(BatchWriteRequest(777L, contentUri, null, TagChanges(title = FieldChange.Set("Test"))))
        )
        assertTrue(res28 is WriteAccessResolution.NeedsRuntimePermission || res28 is WriteAccessResolution.Granted)
        val denied = coordApi28.onPermissionResult(false)
        assertTrue(denied is WriteAccessResolution.Denied)
    }

    @Test
    fun `stageB singleTrackEditorDraft tracks dirty fields, currentInFileDisplay, validation, and perField revert`() {
        val initialCover = createMinimalPngBytes(16, 16)
        val initial = TrackTags(
            title = "Midnight City",
            artist = "M83",
            album = "Hurry Up, We're Dreaming",
            albumArtist = "M83",
            year = 2011,
            trackNumber = 1,
            trackTotal = 22,
            discNumber = 1,
            discTotal = 2,
            genre = "Synthpop",
            composer = null,
            comment = "Original Mix",
            lyrics = "Waiting in a car",
            coverBytes = initialCover,
            coverMimeType = "image/png"
        )

        var draft = SingleTrackEditorDraft(initialTags = initial)
        assertFalse(draft.hasChanges)
        assertFalse(draft.canSave)
        assertTrue(draft.dirtyFieldKeys.isEmpty())
        assertEquals("Midnight City", draft.currentInFileDisplay(MetadataFieldKey.TITLE, "empty"))
        assertEquals("empty", draft.currentInFileDisplay(MetadataFieldKey.COMPOSER, "empty"))

        // Edit Title, Year (with non-digit characters stripped), and clear Comment
        draft = draft
            .updateField(MetadataFieldKey.TITLE, "Midnight City (Live)")
            .updateField(MetadataFieldKey.YEAR, "20a24")
            .updateField(MetadataFieldKey.COMMENT, "")

        assertEquals("2024", draft.year)
        assertTrue(draft.isFieldDirty(MetadataFieldKey.TITLE))
        assertTrue(draft.isFieldDirty(MetadataFieldKey.YEAR))
        assertTrue(draft.isFieldDirty(MetadataFieldKey.COMMENT))
        assertFalse(draft.isFieldDirty(MetadataFieldKey.ARTIST))
        assertTrue(draft.canSave)
        assertEquals(setOf(MetadataFieldKey.COMMENT), draft.clearedNonEmptyFieldKeys)

        // Invalid 3-digit year blocks saving
        val invalidYearDraft = draft.updateField(MetadataFieldKey.YEAR, "202")
        assertFalse(invalidYearDraft.isYearValid)
        assertFalse(invalidYearDraft.canSave)

        // Revert individual fields back to initial file values
        draft = draft.revertField(MetadataFieldKey.TITLE)
        assertFalse(draft.isFieldDirty(MetadataFieldKey.TITLE))
        assertEquals("Midnight City", draft.title)

        draft = draft.revertField(MetadataFieldKey.YEAR)
        assertFalse(draft.isFieldDirty(MetadataFieldKey.YEAR))
        assertEquals("2011", draft.year)

        draft = draft.revertField(MetadataFieldKey.COMMENT)
        assertFalse(draft.hasChanges)
        assertFalse(draft.canSave)
    }

    @Test
    fun `stageB albumCoverAndArtistEditDraft merges only modified fields and respects alsoReplaceTrackArtist toggle`() {
        val t1 = TrackTags(title = "Intro", artist = "Daft Punk feat. Pharrell", album = "RAM", albumArtist = "Daft Punk")
        val t2 = TrackTags(title = "Giorgio", artist = "Daft Punk feat. Moroder", album = "RAM", albumArtist = "Daft Punk")
        val summary = MultiTrackTagSummary.fromTracks(listOf(t1, t2))

        // Initially untouched -> no changes
        val untouched = AlbumCoverAndArtistEditDraft(summary = summary)
        assertFalse(untouched.hasChanges)
        assertEquals("Daft Punk", untouched.currentInFilesArtistDisplay("empty", "mixed"))

        // 1. Toggle alsoReplaceTrackArtist ON (default): writes both albumArtist and artist
        val withTrackArtist = untouched.updateArtist("Justice")
        assertTrue(withTrackArtist.isArtistDirty)
        assertFalse(withTrackArtist.isCoverDirty)
        val changesBoth = withTrackArtist.buildTagChanges()
        assertEquals(FieldChange.Set("Justice"), changesBoth.albumArtist)
        assertEquals(FieldChange.Set("Justice"), changesBoth.artist)
        assertEquals(CoverChange.Keep, changesBoth.cover)
        assertEquals("Justice", changesBoth.applyTo(t1).artist)
        assertEquals("Justice", changesBoth.applyTo(t1).albumArtist)

        // 2. Toggle alsoReplaceTrackArtist OFF: writes albumArtist ONLY, preserving feat. track artists!
        val onlyAlbumArtist = withTrackArtist.toggleAlsoReplaceTrackArtist(false)
        val changesAlbumOnly = onlyAlbumArtist.buildTagChanges()
        assertEquals(FieldChange.Set("Justice"), changesAlbumOnly.albumArtist)
        assertEquals(FieldChange.Unchanged, changesAlbumOnly.artist)
        assertEquals("Daft Punk feat. Pharrell", changesAlbumOnly.applyTo(t1).artist)
        assertEquals("Daft Punk feat. Moroder", changesAlbumOnly.applyTo(t2).artist)
        assertEquals("Justice", changesAlbumOnly.applyTo(t1).albumArtist)
        assertEquals("Justice", changesAlbumOnly.applyTo(t2).albumArtist)

        // 3. Revert artist restores original state
        val reverted = onlyAlbumArtist.revertArtist()
        assertFalse(reverted.isArtistDirty)
        assertFalse(reverted.hasChanges)
    }

    @Test
    fun `stageB target track selection and outlier analysis work for Album vs Unknown Artist`() {
        val tr1 = AudioTrack(id = 1L, title = "Song 1", artist = "<unknown>", album = "Album", albumId = 10L, durationMs = 1000L, contentUri = "file:///1.mp3")
        val tr2 = AudioTrack(id = 2L, title = "Song 2", artist = "<unknown>", album = "Album", albumId = 10L, durationMs = 1000L, contentUri = "file:///2.mp3")
        val tr3 = AudioTrack(id = 3L, title = "Song 3", artist = "<unknown>", album = "Album", albumId = 10L, durationMs = 1000L, contentUri = "file:///3.mp3")

        val albumTarget = TagEditorTarget.AlbumTracksList(
            albumId = 10L,
            headerTitle = "Album",
            headerSubtitle = "Artist",
            coverUri = null,
            tracks = listOf(tr1, tr2, tr3),
            isUnknownArtistMode = false
        )
        // Album mode always targets all album tracks regardless of selection set
        assertEquals(listOf(tr1, tr2, tr3), albumTarget.resolveTargetTracksForSharedEdit(setOf(1L)))

        val unknownArtistTarget = albumTarget.copy(isUnknownArtistMode = true)
        // Unknown Artist mode targets only selected tracks
        assertEquals(listOf(tr1, tr3), unknownArtistTarget.resolveTargetTracksForSharedEdit(setOf(1L, 3L)))

        // Outlier detection & sequential auto-numbering 1..N
        val tagsMap = mapOf(
            1L to TrackTags(title = "Song 1", artist = "Common", album = "Album", year = 2024, trackNumber = 5, trackTotal = 10),
            2L to TrackTags(title = "Song 2", artist = "Common", album = "Album", year = 2024, trackNumber = 2, trackTotal = 3),
            3L to TrackTags(title = "", artist = "Outlier Artist", album = "Album", year = 1999, trackNumber = null, trackTotal = 3)
        )
        val analysis = AlbumOutlierAnalysis.fromLoadedTags(tagsMap.values)
        assertEquals("Common", analysis.majorityArtist)
        assertEquals(2024, analysis.majorityYear)
        assertEquals(3, analysis.majorityTrackTotal)
        assertTrue(MetadataFieldKey.ARTIST in analysis.outlierKeysFor(tagsMap.getValue(3L)))
        assertTrue(MetadataFieldKey.YEAR in analysis.outlierKeysFor(tagsMap.getValue(3L)))
        assertEquals(setOf(MetadataFieldKey.TITLE, MetadataFieldKey.TRACK_NUMBER), AlbumOutlierAnalysis.missingKeyFields(tagsMap.getValue(3L)))

        val autoPreview = AutoNumberSequentialBuilder.buildPreview(listOf(tr1, tr2, tr3), tagsMap)
        assertEquals(3, autoPreview.size)
        assertEquals("5/10", autoPreview[0].previousFormatted)
        assertEquals("1/3", autoPreview[0].newFormatted)
        assertTrue(autoPreview[0].hasChange)
        assertFalse(autoPreview[1].hasChange) // already 2/3
        assertEquals("—", autoPreview[2].previousFormatted)
        assertEquals("3/3", autoPreview[2].newFormatted)
    }

    @Test
    fun `stageC parses MusicBrainz, CoverArtArchive, iTunes, and Deezer JSON and transforms artwork URLs`() {
        val mbRecordingJson = """
            {
              "recordings": [
                {
                  "id": "rec-101",
                  "title": "Harder, Better, Faster, Stronger",
                  "length": 224000,
                  "first-release-date": "2001-03-07",
                  "artist-credit": [
                    { "name": "Daft Punk", "joinphrase": "" }
                  ],
                  "tags": [
                    { "name": "french house", "count": 12 },
                    { "name": "electronic", "count": 5 }
                  ],
                  "releases": [
                    {
                      "id": "rel-202",
                      "title": "Discovery",
                      "date": "2001-03-12",
                      "artist-credit": [{ "name": "Daft Punk", "joinphrase": "" }],
                      "media": [
                        {
                          "position": 1,
                          "track-count": 14,
                          "track": [{ "number": "4" }]
                        }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val mbSuggestions = OnlineMetadataParsers.parseMusicBrainzRecordingsJson(mbRecordingJson)
        assertEquals(1, mbSuggestions.size)
        val mb = mbSuggestions.first()
        assertEquals("Harder, Better, Faster, Stronger", mb.title)
        assertEquals("Daft Punk", mb.artist)
        assertEquals("Discovery", mb.album)
        assertEquals(2001, mb.year)
        assertEquals(4, mb.trackNumber)
        assertEquals(14, mb.trackTotal)
        assertEquals(1, mb.discNumber)
        assertEquals(1, mb.discTotal)
        assertEquals("French house", mb.genre)
        assertEquals(224000L, mb.durationMs)
        assertEquals("rel-202", mb.releaseId)
        assertTrue(mb.coverCandidates.first().url.contains("rel-202/front-1200"))

        val caaJson = """
            {
              "images": [
                {
                  "front": true,
                  "image": "http://coverartarchive.org/release/rel-202/original.jpg",
                  "thumbnails": {
                    "500": "http://coverartarchive.org/release/rel-202/thumb-500.jpg",
                    "1200": "http://coverartarchive.org/release/rel-202/thumb-1200.jpg"
                  }
                }
              ]
            }
        """.trimIndent()
        val caaCovers = OnlineMetadataParsers.parseCoverArtArchiveJson(caaJson, "Discovery")
        assertEquals(1, caaCovers.size)
        assertEquals("https://coverartarchive.org/release/rel-202/thumb-1200.jpg", caaCovers.first().url)
        assertEquals("https://coverartarchive.org/release/rel-202/thumb-500.jpg", caaCovers.first().thumbnailUrl)

        val itunesJson = """
            {
              "resultCount": 1,
              "results": [
                {
                  "trackId": 999,
                  "collectionId": 888,
                  "trackName": "Nightcall",
                  "artistName": "Kavinsky",
                  "collectionName": "OutRun",
                  "collectionArtistName": "Kavinsky",
                  "releaseDate": "2013-02-22T08:00:00Z",
                  "trackNumber": 2,
                  "trackCount": 13,
                  "discNumber": 1,
                  "discCount": 1,
                  "primaryGenreName": "Electronic",
                  "trackTimeMillis": 258000,
                  "artworkUrl100": "https://is1-ssl.mzstatic.com/image/thumb/Music/v4/ab/cd/100x100bb.jpg"
                }
              ]
            }
        """.trimIndent()
        val itunesList = OnlineMetadataParsers.parseItunesTracksJson(itunesJson)
        assertEquals(1, itunesList.size)
        val itunes = itunesList.first()
        assertEquals("Nightcall", itunes.title)
        assertEquals("Kavinsky", itunes.artist)
        assertEquals("OutRun", itunes.album)
        assertEquals(2013, itunes.year)
        assertEquals(2, itunes.trackNumber)
        assertEquals(13, itunes.trackTotal)
        assertEquals("https://is1-ssl.mzstatic.com/image/thumb/Music/v4/ab/cd/1200x1200bb.jpg", itunes.coverCandidates.first().url)
        assertEquals("https://is1-ssl.mzstatic.com/image/thumb/Music/v4/ab/cd/600x600bb.jpg", itunes.coverCandidates.first().fallbackUrl)

        val deezerJson = """
            {
              "data": [
                {
                  "id": 555,
                  "title": "Veridis Quo",
                  "duration": 345,
                  "artist": { "name": "Daft Punk" },
                  "album": {
                    "id": 777,
                    "title": "Discovery",
                    "cover_big": "https://e-cdns-images.dzcdn.net/images/cover/500x500.jpg",
                    "cover_xl": "https://e-cdns-images.dzcdn.net/images/cover/1000x1000.jpg"
                  }
                }
              ]
            }
        """.trimIndent()
        val deezerList = OnlineMetadataParsers.parseDeezerTracksJson(deezerJson)
        assertEquals(1, deezerList.size)
        assertEquals("Veridis Quo", deezerList.first().title)
        assertEquals(345000L, deezerList.first().durationMs)
        assertEquals("https://e-cdns-images.dzcdn.net/images/cover/1000x1000.jpg", deezerList.first().coverCandidates.first().url)
    }

    @Test
    fun `stageC MetadataMatcher scores, deduplicates across sources, and handles feat, remaster, CJK and Latin`() {
        // 1. Same title with different artists -> matching artist gets much higher score
        val query = TrackQuery(
            title = "Get Lucky (feat. Pharrell Williams) [2013 Remaster]",
            artist = "Daft Punk",
            album = "Random Access Memories",
            durationMs = 248000L,
            year = 2013
        )
        val candCorrect = MetadataSuggestion(
            id = "mb:1",
            source = MetadataSourceType.MUSICBRAINZ,
            title = "Get Lucky",
            artist = "Daft Punk feat. Pharrell Williams & Nile Rodgers",
            allArtists = listOf("Daft Punk", "Pharrell Williams", "Nile Rodgers"),
            album = "Random Access Memories",
            year = 2013,
            durationMs = 249500L // within +-3s
        )
        val candDuplicateItunes = MetadataSuggestion(
            id = "itunes:1",
            source = MetadataSourceType.ITUNES,
            title = "Get Lucky",
            artist = "Daft Punk feat. Pharrell Williams & Nile Rodgers",
            allArtists = listOf("Daft Punk"),
            album = "Random Access Memories",
            year = 2013,
            trackNumber = 8,
            trackTotal = 13,
            genre = "Disco",
            durationMs = 248400L
        )
        val candWrongArtist = MetadataSuggestion(
            id = "deezer:2",
            source = MetadataSourceType.DEEZER,
            title = "Get Lucky",
            artist = "Some Tribute Band",
            allArtists = listOf("Some Tribute Band"),
            album = "Hits Cover 2020",
            year = 2020,
            durationMs = 190000L
        )

        val ranked = OnlineMetadataOrchestrator.rankAndDeduplicateTrackSuggestions(
            query = query,
            raw = listOf(candWrongArtist, candCorrect, candDuplicateItunes),
            maxSuggestions = 8
        )
        // candCorrect and candDuplicateItunes share deduplicationKey -> merged into 1 entry with trackNumber/genre enriched
        assertEquals(2, ranked.size)
        val top = ranked.first()
        assertTrue("Expected top match score >= 0.85 but was ${top.matchScore}", top.matchScore >= 0.85)
        assertEquals(8, top.trackNumber)
        assertEquals("Disco", top.genre)
        assertTrue("Wrong artist should score much lower than correct artist", ranked.last().matchScore < top.matchScore - 0.25)

        // 2. CJK title & artist matching
        val cjkScore = MetadataMatcher.evaluateGenericTrackMatch(
            queryTitle = "夜に駆ける",
            queryArtist = "YOASOBI",
            queryAlbum = "THE BOOK",
            queryDurationMs = 261000L,
            queryYear = 2021,
            candidateTitle = "夜に駆ける",
            candidateArtists = listOf("YOASOBI"),
            candidateAlbum = "THE BOOK",
            candidateDurationMs = 261000L,
            candidateYear = 2021
        )
        assertTrue("Expected high CJK match score >= 0.90, got $cjkScore", cjkScore >= 0.90)
    }

    @Test
    fun `stageC cover minimum 300x300 filter, dHash deduplication, rate limiter 1 req per sec, and 7 day TTL cache`() = runBlocking {
        // 1. Real header dimension verification >= 300x300
        val smallPng200 = createMinimalPngBytes(200, 200)
        val validPng600 = createMinimalPngBytes(600, 600)
        assertFalse("200x200 cover must be rejected", CoverCandidateVerifier.verifyMinimumDimensions(smallPng200))
        assertTrue("600x600 cover must be accepted", CoverCandidateVerifier.verifyMinimumDimensions(validPng600))

        // 2. Filter < 300x300, deduplicate identical dHash keeping largest, and mark largest with isBest = true
        val cSmall = CoverCandidate(
            url = "https://example.com/250.jpg",
            thumbnailUrl = "https://example.com/250.jpg",
            widthPx = 250,
            heightPx = 250,
            source = MetadataSourceType.COVER_ART_ARCHIVE,
            dHash = 0x1122334455667788L
        )
        val cMed = CoverCandidate(
            url = "https://example.com/600.jpg",
            thumbnailUrl = "https://example.com/600.jpg",
            widthPx = 600,
            heightPx = 600,
            source = MetadataSourceType.DEEZER,
            dHash = 0x1122334455667788L // same dHash as 1200x1200
        )
        val cLarge = CoverCandidate(
            url = "https://example.com/1200.jpg",
            thumbnailUrl = "https://example.com/600.jpg",
            widthPx = 1200,
            heightPx = 1200,
            source = MetadataSourceType.ITUNES,
            dHash = 0x1122334455667788L
        )
        val cDistinct = CoverCandidate(
            url = "https://example.com/other1000.jpg",
            thumbnailUrl = "https://example.com/other500.jpg",
            widthPx = 1000,
            heightPx = 1000,
            source = MetadataSourceType.COVER_ART_ARCHIVE,
            dHash = -0x1122334455667789L
        )
        val filteredCovers = CoverCandidateVerifier.filterDeduplicateAndMarkBest(
            listOf(cSmall, cMed, cLarge, cDistinct)
        )
        assertEquals(2, filteredCovers.size)
        assertEquals(1200, filteredCovers.first().widthPx)
        assertTrue(filteredCovers.first().isBest)
        assertFalse(filteredCovers.last().isBest)

        // 3. MusicBrainz 1 req/sec rate limiter verification
        var fakeClockMs = 10_000L
        val recordedDelays = mutableListOf<Long>()
        val limiter = MusicBrainzRateLimiter(
            minIntervalMs = 1000L,
            clockMs = { fakeClockMs },
            delayFn = { waitMs ->
                recordedDelays += waitMs
                fakeClockMs += waitMs
            }
        )
        val timestamps = mutableListOf<Long>()
        limiter.withRateLimit { timestamps += fakeClockMs }
        fakeClockMs += 200L // only 200ms elapsed before next call
        limiter.withRateLimit { timestamps += fakeClockMs }
        fakeClockMs += 400L // 400ms elapsed before third call
        limiter.withRateLimit { timestamps += fakeClockMs }

        assertEquals(listOf(800L, 600L), recordedDelays)
        assertTrue(timestamps[1] - timestamps[0] >= 1000L)
        assertTrue(timestamps[2] - timestamps[1] >= 1000L)

        // 4. OnlineMetadataCache with 7-day TTL
        var cacheClockMs = 1_000_000L
        val cacheDir = File(tempDir, "online_cache_test").apply { mkdirs() }
        val cache = OnlineMetadataCache(
            cacheDir = cacheDir,
            ttlMs = OnlineMetadataCache.SEVEN_DAYS_MS,
            clockMs = { cacheClockMs }
        )
        val q = TrackQuery(title = "Instant Crush", artist = "Daft Punk", album = "RAM", durationMs = 337000L)
        val sampleItem = MetadataSuggestion(
            id = "itunes:99",
            source = MetadataSourceType.ITUNES,
            title = "Instant Crush",
            artist = "Daft Punk",
            album = "Random Access Memories",
            year = 2013,
            matchScore = 0.96
        )
        cache.putTracks(q, listOf(sampleItem))
        assertNotNull(cache.getTracks(q))
        assertEquals("Instant Crush", cache.getTracks(q)?.first()?.title)

        // Advance clock by 6 days -> still valid
        cacheClockMs += 6L * 24L * 60L * 60L * 1000L
        assertNotNull(cache.getTracks(q))

        // Advance clock past 7 days -> expired
        cacheClockMs += 2L * 24L * 60L * 60L * 1000L
        assertNull(cache.getTracks(q))
    }

    // =========================================================================
    // Synthetic Audio File Builders for Deterministic Unit Tests
    // =========================================================================

    private fun createSyntheticMp3File(
        target: File,
        includeId3v1: Boolean,
        includeSyltAndReplayGain: Boolean,
        includeBackCover: Boolean
    ): File {
        val frames = ByteArrayOutputStream()
        fun writeFrame(id: String, payload: ByteArray) {
            frames.write(id.toByteArray(Charsets.ISO_8859_1))
            val s = payload.size
            frames.write(byteArrayOf(((s ushr 24) and 0xFF).toByte(), ((s ushr 16) and 0xFF).toByte(), ((s ushr 8) and 0xFF).toByte(), (s and 0xFF).toByte()))
            frames.write(byteArrayOf(0, 0))
            frames.write(payload)
        }
        val titlePayload = ByteArrayOutputStream().apply {
            write(3)
            write("Initial Title".toByteArray(Charsets.UTF_8))
        }.toByteArray()
        writeFrame("TIT2", titlePayload)

        if (includeSyltAndReplayGain) {
            val syltPayload = ByteArrayOutputStream().apply {
                write(3)
                write("eng".toByteArray(Charsets.ISO_8859_1))
                write(2) // ms
                write(1) // lyrics
                write(0) // empty descriptor
                write("Synced Line 1".toByteArray(Charsets.UTF_8))
                write(0)
                write(byteArrayOf(0, 0, 0x03, 0xE8.toByte())) // 1000ms
            }.toByteArray()
            writeFrame("SYLT", syltPayload)

            val txxxPayload = ByteArrayOutputStream().apply {
                write(3)
                write("REPLAYGAIN_TRACK_GAIN".toByteArray(Charsets.UTF_8))
                write(0)
                write("-6.42 dB".toByteArray(Charsets.UTF_8))
            }.toByteArray()
            writeFrame("TXXX", txxxPayload)
        }

        if (includeBackCover) {
            val apicBack = ByteArrayOutputStream().apply {
                write(3)
                write("image/png".toByteArray(Charsets.ISO_8859_1))
                write(0)
                write(4) // 4 = Back Cover
                write("Back".toByteArray(Charsets.UTF_8))
                write(0)
                write(createMinimalPngBytes(16, 16))
            }.toByteArray()
            writeFrame("APIC", apicBack)
        }

        val frameBytes = frames.toByteArray()
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0))
        val sz = frameBytes.size
        out.write(byteArrayOf(((sz ushr 21) and 0x7F).toByte(), ((sz ushr 14) and 0x7F).toByte(), ((sz ushr 7) and 0x7F).toByte(), (sz and 0x7F).toByte()))
        out.write(frameBytes)
        // Fake MPEG audio frames (4 KB)
        val audio = ByteArray(4096) { if (it % 4 == 0) 0xFF.toByte() else 0xFB.toByte() }
        out.write(audio)
        if (includeId3v1) {
            val v1 = ByteArray(128)
            v1[0] = 'T'.code.toByte()
            v1[1] = 'A'.code.toByte()
            v1[2] = 'G'.code.toByte()
            out.write(v1)
        }
        target.writeBytes(out.toByteArray())
        return target
    }

    private fun createSyntheticFlacFile(target: File): File {
        val out = ByteArrayOutputStream()
        out.write("fLaC".toByteArray(Charsets.ISO_8859_1))
        // Last block = 1, type = 0 (STREAMINFO), length = 34
        out.write(byteArrayOf(0x80.toByte(), 0, 0, 34))
        val streamInfo = ByteArray(34)
        // 44100 Hz, 2 channels, 16-bit, 441000 samples (10 sec)
        streamInfo[10] = 0x0A
        streamInfo[11] = 0xC4.toByte()
        streamInfo[12] = 0x42
        streamInfo[15] = 0x06
        streamInfo[16] = 0xBA.toByte()
        streamInfo[17] = 0x80.toByte()
        out.write(streamInfo)
        out.write(ByteArray(1024) { 0x55 })
        target.writeBytes(out.toByteArray())
        return target
    }

    private fun createSyntheticOggFile(target: File, isOpus: Boolean): File {
        val out = ByteArrayOutputStream()
        val idBody = if (isOpus) "OpusHead\u0001\u0002\u0000\u0000\u0080\u00BB\u0000\u0000\u0000\u0000\u0000".toByteArray(Charsets.ISO_8859_1)
        else "\u0001vorbis........................".toByteArray(Charsets.ISO_8859_1)
        out.write(makeSimpleOggPage(2, 0L, 100, 0, idBody))

        val marker = if (isOpus) "OpusTags".toByteArray(Charsets.ISO_8859_1)
        else byteArrayOf(3, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte())
        val commentBody = ByteArrayOutputStream().apply {
            write(marker)
            write(byteArrayOf(4, 0, 0, 0))
            write("Test".toByteArray(Charsets.UTF_8))
            write(byteArrayOf(0, 0, 0, 0))
            if (!isOpus) write(1)
        }.toByteArray()
        out.write(makeSimpleOggPage(0, 0L, 100, 1, commentBody))
        out.write(makeSimpleOggPage(4, 480000L, 100, 2, ByteArray(512) { 0x33 }))
        target.writeBytes(out.toByteArray())
        return target
    }

    private fun makeSimpleOggPage(headerType: Int, granule: Long, serial: Int, seq: Int, body: ByteArray): ByteArray {
        val page = ByteArray(28 + body.size)
        page[0] = 'O'.code.toByte()
        page[1] = 'g'.code.toByte()
        page[2] = 'g'.code.toByte()
        page[3] = 'S'.code.toByte()
        page[5] = headerType.toByte()
        ByteBuffer.wrap(page, 6, 8).order(ByteOrder.LITTLE_ENDIAN).putLong(granule)
        ByteBuffer.wrap(page, 14, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(serial)
        ByteBuffer.wrap(page, 18, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(seq)
        page[26] = 1
        page[27] = body.size.toByte()
        System.arraycopy(body, 0, page, 28, body.size)
        return page
    }

    private fun createSyntheticM4aFile(target: File): File {
        fun atom(type: String, payload: ByteArray): ByteArray {
            val res = ByteArray(8 + payload.size)
            ByteBuffer.wrap(res, 0, 4).order(ByteOrder.BIG_ENDIAN).putInt(res.size)
            System.arraycopy(type.toByteArray(Charsets.ISO_8859_1), 0, res, 4, 4)
            System.arraycopy(payload, 0, res, 8, payload.size)
            return res
        }
        val ftyp = atom("ftyp", "M4A \u0000\u0000\u0000\u0000M4A mp42isom".toByteArray(Charsets.ISO_8859_1))
        val mvhd = atom("mvhd", ByteArray(100))
        val moov = atom("moov", mvhd)
        val mdat = atom("mdat", ByteArray(1024) { 0x11 })
        val out = ByteArrayOutputStream()
        out.write(ftyp)
        out.write(moov)
        out.write(mdat)
        target.writeBytes(out.toByteArray())
        return target
    }

    private fun createSyntheticWavFile(target: File): File {
        val fmtChunk = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("fmt ".toByteArray(Charsets.ISO_8859_1))
            putInt(16)
            putShort(1) // PCM
            putShort(2) // 2 channels
            putInt(44100)
            putInt(176400)
            putShort(4)
            putShort(16)
        }.array()
        val dataPayload = ByteArray(2048)
        val dataChunk = ByteBuffer.allocate(8 + dataPayload.size).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("data".toByteArray(Charsets.ISO_8859_1))
            putInt(dataPayload.size)
            put(dataPayload)
        }.array()
        val totalRiffLen = 4 + fmtChunk.size + dataChunk.size
        val wav = ByteBuffer.allocate(8 + totalRiffLen).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.ISO_8859_1))
            putInt(totalRiffLen)
            put("WAVE".toByteArray(Charsets.ISO_8859_1))
            put(fmtChunk)
            put(dataChunk)
        }.array()
        target.writeBytes(wav)
        return target
    }

    private fun createMinimalPngBytes(width: Int, height: Int): ByteArray {
        val bmp = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        bmp.setPixel(0, 0, 0x80FF3366.toInt()) // semi-transparent pixel so alpha channel is active
        if (width > 1 && height > 1) {
            bmp.setPixel(1, 1, 0xFF1188EE.toInt())
        }
        val out = ByteArrayOutputStream()
        bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        return out.toByteArray()
    }
}
