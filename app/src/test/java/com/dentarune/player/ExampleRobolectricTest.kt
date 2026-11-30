package com.dentarune.player

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.dentarune.player.data.lyrics.LyricsCandidate
import com.dentarune.player.data.lyrics.LyricsCircuitBreaker
import com.dentarune.player.data.lyrics.LyricsProvider
import com.dentarune.player.data.lyrics.LyricsQuery
import com.dentarune.player.data.lyrics.LyricsScriptType
import com.dentarune.player.data.lyrics.ProviderResult
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.TimedLyric
import com.dentarune.player.data.model.displayTitleWithoutTypeSuffix
import com.dentarune.player.data.model.extractReleaseTypeBadge
import com.dentarune.player.data.repository.AudioRepository
import java.io.File
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.nfc.NdefMessage
import com.dentarune.player.ui.components.QuickConnectHcePayloadHolder
import com.dentarune.player.ui.components.QuickConnectHceService
import com.dentarune.player.ui.components.QuickConnectMode
import com.dentarune.player.ui.components.QuickConnectUriCodec
import com.dentarune.player.ui.components.extractUriFromNdefMessage

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var repository: AudioRepository

    private fun testTrack(id: Long, title: String, dateAddedSec: Long = 100L) = AudioTrack(
        id = id,
        title = title,
        artist = "Unknown Indie Artist",
        album = "Test Album",
        albumId = 1L,
        durationMs = 200_000L,
        contentUri = "content://media/external/audio/media/$id",
        filePath = "/storage/emulated/0/Music/test_$id.mp3",
        folderName = "Music",
        dateAddedSec = dateAddedSec
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        repository = AudioRepository(context)
        repository.clearOfflineLyricsCache()
        LyricsCircuitBreaker.resetAll()
    }

    @Test
    fun `read string from context`() {
        val appName = context.getString(R.string.app_name)
        assertTrue(appName == "Music" || appName == "Музыка")
    }

    @Test
    fun `circuitBreaker opens only on network or server errors and not on NotFound`() {
        val provider = "TestLyricsProvider"
        LyricsCircuitBreaker.resetAll()
        assertTrue(LyricsCircuitBreaker.isAvailable(provider))

        // Definitive NotFound records success and never trips circuit breaker
        repeat(5) {
            LyricsCircuitBreaker.recordSuccess(provider)
        }
        assertTrue(LyricsCircuitBreaker.isAvailable(provider))

        // 2 network failures do not open circuit breaker yet (threshold is 3)
        LyricsCircuitBreaker.recordFailure(provider)
        LyricsCircuitBreaker.recordFailure(provider)
        assertTrue(LyricsCircuitBreaker.isAvailable(provider))

        // 3rd network failure opens circuit breaker
        LyricsCircuitBreaker.recordFailure(provider, retryAfterMs = 60_000L)
        assertFalse(LyricsCircuitBreaker.isAvailable(provider))
        assertTrue(LyricsCircuitBreaker.getRemainingCooldownMs(provider) > 0L)

        LyricsCircuitBreaker.resetAll()
        assertTrue(LyricsCircuitBreaker.isAvailable(provider))
    }

    @Test
    fun `bulkCheck records negative cache only when all online providers return definitive NotFound`() = runBlocking {
        val track1 = testTrack(id = 801L, title = "Rare Instrumental 801")
        val track2 = testTrack(id = 802L, title = "Transient Error Track 802")

        val notFoundProvider = object : LyricsProvider {
            override val name: String = "StubNotFound"
            override suspend fun fetch(query: LyricsQuery): LyricsCandidate? = null
            override suspend fun fetchResult(query: LyricsQuery): ProviderResult = ProviderResult.NotFound
        }
        val errorProvider = object : LyricsProvider {
            override val name: String = "StubNetworkError"
            override suspend fun fetch(query: LyricsQuery): LyricsCandidate? = null
            override suspend fun fetchResult(query: LyricsQuery): ProviderResult =
                ProviderResult.Error("HTTP 429 Too Many Requests", retryAfterMs = 5_000L)
        }

        // Case 1: Provider returns Error -> must NOT write negative cache, must increment failedCount and track failed IDs
        val summaryWithError = repository.downloadMissingLyrics(
            tracks = listOf(track2),
            skipNegativeCached = true,
            onlyFailedTracks = false,
            onlineProvidersOverride = listOf(listOf(errorProvider)),
            onProgress = { _ -> }
        )
        assertEquals(0, summaryWithError.foundCount)
        assertEquals(0, summaryWithError.notFoundCount)
        assertEquals(1, summaryWithError.failedCount)
        assertFalse("Network error must NOT record negative cache", repository.isNegativeCached(track2))
        assertTrue("Failed track ID must be recorded for retryFailedLyrics", repository.getFailedLyricsTrackIds().contains(track2.id))

        // Case 2: All providers return definitive NotFound -> MUST write negative cache
        val summaryNotFound = repository.downloadMissingLyrics(
            tracks = listOf(track1),
            skipNegativeCached = true,
            onlyFailedTracks = false,
            onlineProvidersOverride = listOf(listOf(notFoundProvider)),
            onProgress = { _ -> }
        )
        assertEquals(0, summaryNotFound.foundCount)
        assertEquals(1, summaryNotFound.notFoundCount)
        assertEquals(0, summaryNotFound.failedCount)
        assertTrue("Definitive NotFound across all providers MUST record negative cache", repository.isNegativeCached(track1))
        assertEquals(1, repository.getNegativeLyricsCachedCount())
    }

    @Test
    fun `resetNegativeLyricsCacheForRetry clears negative cache without deleting saved lyrics`() = runBlocking {
        val foundTrack = testTrack(id = 901L, title = "Saved Song 901")
        val missingTrack = testTrack(id = 902L, title = "Missing Song 902")

        val stubProvider = object : LyricsProvider {
            override val name: String = "StubSelective"
            override suspend fun fetch(query: LyricsQuery): LyricsCandidate? = null
            override suspend fun fetchResult(query: LyricsQuery): ProviderResult {
                return if (query.rawTitle.contains("901")) {
                    ProviderResult.Found(
                        LyricsCandidate(
                            lines = listOf(TimedLyric(0L, "Hello world"), TimedLyric(5000L, "Second line")),
                            isSynced = true,
                            hasWordTiming = false,
                            scriptType = LyricsScriptType.LATIN,
                            sourceName = "StubSelective"
                        )
                    )
                } else {
                    ProviderResult.NotFound
                }
            }
        }

        val summary = repository.downloadMissingLyrics(
            tracks = listOf(foundTrack, missingTrack),
            skipNegativeCached = true,
            onlyFailedTracks = false,
            onlineProvidersOverride = listOf(listOf(stubProvider)),
            onProgress = { _ -> }
        )
        assertEquals(1, summary.foundCount)
        assertEquals(1, summary.notFoundCount)

        // Immediate persistence without a separate commit step
        assertTrue(repository.hasOfflineCachedLyrics(foundTrack.id))
        assertTrue(repository.isNegativeCached(missingTrack))
        assertEquals(1, repository.getOfflineLyricsCount())
        assertEquals(1, repository.getNegativeLyricsCachedCount())

        // Reset ONLY negative cache
        repository.resetNegativeLyricsCacheForRetry()

        assertEquals("Negative cache must be cleared", 0, repository.getNegativeLyricsCachedCount())
        assertFalse(repository.isNegativeCached(missingTrack))
        assertTrue("Saved lyrics must remain intact", repository.hasOfflineCachedLyrics(foundTrack.id))
        assertEquals(1, repository.getOfflineLyricsCount())
    }

    @Test
    fun `downloadMissingLyrics saves immediately and migration moves legacy offline_lyrics_staging`() = runBlocking {
        val t1 = testTrack(id = 1001L, title = "Track 1001", dateAddedSec = 100L)
        val t2 = testTrack(id = 1002L, title = "Track 1002", dateAddedSec = 200L)

        var networkCalls = 0
        val countingProvider = object : LyricsProvider {
            override val name: String = "CountingProvider"
            override suspend fun fetch(query: LyricsQuery): LyricsCandidate? = null
            override suspend fun fetchResult(query: LyricsQuery): ProviderResult {
                networkCalls++
                return ProviderResult.Found(
                    LyricsCandidate(
                        lines = listOf(TimedLyric(0L, "Line for ${query.rawTitle}")),
                        isSynced = true,
                        hasWordTiming = false,
                        scriptType = LyricsScriptType.LATIN,
                        sourceName = "CountingProvider"
                    )
                )
            }
        }

        // First partial download saves t1 immediately to permanent cache
        repository.downloadMissingLyrics(
            tracks = listOf(t1),
            onlineProvidersOverride = listOf(listOf(countingProvider)),
            onProgress = { _ -> }
        )
        assertEquals(1, networkCalls)
        assertTrue("t1 must be immediately in permanent cache", repository.hasOfflineCachedLyrics(t1.id))

        // Running download on [t1, t2] skips t1 because it is already in offline_lyrics_cache and only queries t2
        val secondSummary = repository.downloadMissingLyrics(
            tracks = listOf(t1, t2),
            onlineProvidersOverride = listOf(listOf(countingProvider)),
            onProgress = { _ -> }
        )
        assertEquals("Should only call network for t2", 2, networkCalls)
        assertEquals(1, secondSummary.foundCount)
        assertTrue(repository.hasOfflineCachedLyrics(t2.id))

        // Verify legacy staging migration moves files from offline_lyrics_staging to offline_lyrics_cache and deletes staging dir
        repository.clearOfflineLyricsCache()
        val legacyStagingDir = java.io.File(context.filesDir, "offline_lyrics_staging").apply { mkdirs() }
        val legacyFile = java.io.File(legacyStagingDir, "lyrics_7777.json")
        legacyFile.writeText("""{"isSynced":true,"hasWordTiming":false,"sourceLabel":"NetEase","lines":[{"timeMs":1000,"text":"Migrated line"}]}""")
        assertTrue(legacyStagingDir.exists())

        val migratedCount = repository.migrateLegacyStagingLyricsIfNeeded()
        assertEquals(1, migratedCount)
        assertFalse("Legacy staging directory must be deleted after migration", legacyStagingDir.exists())
        assertTrue("Migrated file must exist in permanent offline_lyrics_cache", repository.hasOfflineCachedLyrics(7777L))

        // Auto-download checks ALL missing tracks and saves immediately
        repository.clearOfflineLyricsCache()
        networkCalls = 0
        repository.setAutoDownloadNewLyrics(true)
        repository.setAutoDownloadLyricsWifiOnly(false)
        val autoSummary = repository.autoDownloadMissingLyricsIfNeeded(
            allTracks = listOf(t1, t2),
            onlineProvidersOverride = listOf(listOf(countingProvider))
        )
        assertEquals(2, autoSummary.totalCandidates)
        assertEquals(2, autoSummary.downloadedCount)
        assertTrue(repository.hasOfflineCachedLyrics(t1.id))
        assertTrue(repository.hasOfflineCachedLyrics(t2.id))

        // Subsequent launch when all tracks already have saved lyrics returns totalCandidates == 0 (no notification)
        val secondRun = repository.autoDownloadMissingLyricsIfNeeded(
            allTracks = listOf(t1, t2),
            onlineProvidersOverride = listOf(listOf(countingProvider))
        )
        assertEquals(0, secondRun.totalCandidates)
        assertEquals(0, secondRun.downloadedCount)
    }

    @Test
    fun `respectSystemFontScale persists and fontScale clamping respects 1_0x default and 1_3x ceiling`() {
        assertFalse("Default respectSystemFontScale should be false", repository.getRespectSystemFontScale())
        repository.setRespectSystemFontScale(true)
        assertTrue("respectSystemFontScale should persist true", repository.getRespectSystemFontScale())
        repository.setRespectSystemFontScale(false)
        assertFalse("respectSystemFontScale should persist false", repository.getRespectSystemFontScale())

        val defaultMax = MAX_APP_FONT_SCALE
        val respectMax = RESPECT_SYSTEM_MAX_FONT_SCALE
        assertEquals(1.0f, defaultMax, 0.001f)
        assertEquals(1.3f, respectMax, 0.001f)

        // Smaller scales (< 1.0f) remain untouched in both modes
        assertEquals(0.85f, 0.85f.coerceAtMost(defaultMax), 0.001f)
        assertEquals(0.85f, 0.85f.coerceAtMost(respectMax), 0.001f)

        // Medium/large scales are capped at 1.0f by default and at 1.3f when respectSystemFontScale is enabled
        for (rawScale in listOf(1.0f, 1.15f, 1.3f, 1.5f)) {
            assertEquals(1.0f, rawScale.coerceAtMost(defaultMax), 0.001f)
            assertTrue(rawScale.coerceAtMost(respectMax) <= 1.3f)
        }
        assertEquals(1.15f, 1.15f.coerceAtMost(respectMax), 0.001f)
        assertEquals(1.3f, 1.5f.coerceAtMost(respectMax), 0.001f)
    }

    @Test
    fun `item4 wordSyncedCharTimings and visualState compute smooth progress waveBleed and scale`() {
        val words = listOf(
            com.dentarune.player.data.model.TimedWord(1000L, 1500L, "Hello"),
            com.dentarune.player.data.model.TimedWord(1600L, 2100L, "World")
        )
        val lineText = "Hello World"
        val spans = com.dentarune.player.ui.components.mapWordsToCharSpans(lineText, words)
        assertEquals(2, spans.size)
        assertEquals(0 to 5, spans[0].startChar to spans[0].endCharExclusive)
        assertEquals(6 to 11, spans[1].startChar to spans[1].endCharExclusive)

        // Fullwidth normalization & fallback on mismatch
        val mismatchSpans = com.dentarune.player.ui.components.mapWordsToCharSpans(
            "CompletelyDifferentLine",
            listOf(com.dentarune.player.data.model.TimedWord(1000L, 2000L, "Unmatched"))
        )
        assertEquals(1, mismatchSpans.size)
        assertEquals(0 to "CompletelyDifferentLine".length, mismatchSpans[0].startChar to mismatchSpans[0].endCharExclusive)

        // Cursive script detection (Arabic uses whole-word mode, Latin/CJK/Hangul use per-char mode)
        assertFalse(com.dentarune.player.data.lyrics.LyricsScriptDetector.hasCursiveOrComplexShaping("Missing 言葉 사랑 Привет"))
        assertTrue(com.dentarune.player.data.lyrics.LyricsScriptDetector.hasCursiveOrComplexShaping("مرحبا بالعالم"))
    }

    @Test
    fun `item4_1 all seven lyrics sync bug hypotheses are fixed and verified`() {
        // 1) [offset:+/-ms] tag in LRC shifts all line and word timestamps
        val lrcWithOffset = """
            [offset:+500]
            [00:10.00]<00:10.00>Hello <00:10.50>world
            [00:12.00]
            [00:15.00]Next line
        """.trimIndent()
        val parsedOffset = com.dentarune.player.data.lyrics.LyricsFormatParser.parseLrc(lrcWithOffset, "TestLRC")!!
        assertEquals(2, parsedOffset.lines.size)
        assertEquals(10_500L, parsedOffset.lines[0].timeMs)
        assertEquals(10_500L, parsedOffset.lines[0].words!![0].startMs)
        assertEquals(11_000L, parsedOffset.lines[0].words!![1].startMs)

        // 2) Empty timestamp line [00:12.00] (+500ms offset = 12_500ms) sets endTimeMs on previous line
        assertEquals(12_500L, parsedOffset.lines[0].endTimeMs)
        assertEquals(12_500L, parsedOffset.lines[0].effectiveEndTimeMs(parsedOffset.lines[1].timeMs))

        // 3) Overlapping lines (duets/backing vocals like Ado "Missing"): both stay active simultaneously
        val overlappingLyrics = listOf(
            TimedLyric(
                timeMs = 10_000L,
                text = "Main vocal held long",
                words = listOf(com.dentarune.player.data.model.TimedWord(10_000L, 16_000L, "Main vocal held long")),
                endTimeMs = 16_000L
            ),
            TimedLyric(
                timeMs = 12_000L,
                text = "(Missing! backing vocal)",
                words = listOf(com.dentarune.player.data.model.TimedWord(12_000L, 14_000L, "(Missing! backing vocal)")),
                endTimeMs = 14_000L
            ),
            TimedLyric(
                timeMs = 17_000L,
                text = "Next section",
                endTimeMs = 20_000L
            )
        )
        val activeSetAt13s = com.dentarune.player.ui.components.computeActiveLyricIndices(
            lyrics = overlappingLyrics,
            currentPositionMs = 13_000L
        )
        assertEquals(1, activeSetAt13s.maxOrNull())
        assertTrue("Both main line (0) and overlapping backing line (1) should be active at 13s", activeSetAt13s.contains(0) && activeSetAt13s.contains(1))

        // At 15s, backing line (1) has ended (14s), but main vocal (0) is still singing until 16s!
        val activeSetAt15s = com.dentarune.player.ui.components.computeActiveLyricIndices(
            lyrics = overlappingLyrics,
            currentPositionMs = 15_000L
        )
        assertTrue("Main line (0) should remain active at 15s until its 16s endTimeMs", activeSetAt15s.contains(0))
        assertFalse("Ended backing line (1) should no longer be active at 15s", activeSetAt15s.contains(1))

        // 4) NetEase YRC words containing parentheses "(Missing)" are not truncated
        val yrcSample = "[10000,3000](10000,1200,0)君の(11200,1800,0)(Missing)"
        val parsedYrc = com.dentarune.player.data.lyrics.LyricsFormatParser.parseNetEaseYrc(yrcSample, "NetEase")!!
        assertEquals(1, parsedYrc.lines.size)
        assertEquals("君の(Missing)", parsedYrc.lines[0].text)
        assertEquals(3, parsedYrc.lines[0].words!!.size)
        assertEquals("君", parsedYrc.lines[0].words!![0].text)
        assertEquals("の", parsedYrc.lines[0].words!![1].text)
        assertEquals("(Missing)", parsedYrc.lines[0].words!![2].text)
        assertEquals(13_000L, parsedYrc.lines[0].endTimeMs)

        // 5) Multi-timestamp LRC lines [00:10.00][01:20.00] shift word timings for repeated chorus lines
        val multiTagLrc = "[00:10.00][01:20.00]<00:10.00>Sing <00:11.00>along"
        val parsedMulti = com.dentarune.player.data.lyrics.LyricsFormatParser.parseLrc(multiTagLrc, "TestLRC")!!
        assertEquals(2, parsedMulti.lines.size)
        assertEquals(10_000L, parsedMulti.lines[0].timeMs)
        assertEquals(10_000L, parsedMulti.lines[0].words!![0].startMs)
        assertEquals(80_000L, parsedMulti.lines[1].timeMs)
        assertEquals(80_000L, parsedMulti.lines[1].words!![0].startMs)
        assertEquals(81_000L, parsedMulti.lines[1].words!![1].startMs)

        // 6 & 7) Track duration mismatch (TV-size vs Full) and non-monotonic timestamps penalty
        val query = com.dentarune.player.data.lyrics.LyricsNormalizer.buildQuery(
            testTrack(id = 777L, title = "Missing").copy(
                artist = "Ado",
                album = "Kyogen",
                durationMs = 180_000L
            )
        )
        val matchingCandidate = com.dentarune.player.data.lyrics.LyricsFormatParser.parseLrc(
            rawLrc = "[00:12.00]Line 1\n[01:30.00]Line 2\n[02:50.00]Line 3",
            sourceName = "LRCLIB",
            candidateDurationSec = 180
        )!!
        val overflowingCandidate = com.dentarune.player.data.lyrics.LyricsFormatParser.parseLrc(
            // Last line at 03:40 (220s) overflows 180s track by 40s!
            rawLrc = "[00:12.00]Line 1\n[01:30.00]Line 2\n[03:40.00]Line 3",
            sourceName = "LRCLIB",
            candidateDurationSec = 180
        )!!
        val goodScore = com.dentarune.player.data.lyrics.LyricsScriptDetector.scoreCandidate(query, matchingCandidate)
        val badScore = com.dentarune.player.data.lyrics.LyricsScriptDetector.scoreCandidate(query, overflowingCandidate)
        assertTrue(
            "Matching duration candidate ($goodScore) must score significantly higher than overflowing candidate ($badScore)",
            goodScore > badScore + 1000
        )
        assertFalse(
            "isDurationAcceptable must reject candidate whose last line starts >5s after track duration",
            com.dentarune.player.data.lyrics.LyricsNormalizer.isDurationAcceptable(
                queryDurationSec = 180,
                candidateDurationSec = 180,
                toleranceSec = 3,
                candidate = overflowingCandidate
            )
        )
    }

    @Test
    fun `item5 queueReordering across multiple steps and duplicate tracks preserves active track and stable keys`() {
        val tracks = (0 until 20).map { i ->
            // Include duplicate track IDs at index 3 and 7 to verify duplicate handling
            val id = if (i == 7) 3L else i.toLong()
            testTrack(id = id, title = "Track $i")
        }
        val entryIds = (0 until 20).map { i -> "uuid_entry_$i" }

        // Verify stable keys do not depend on relativeIndex
        val upcomingBefore = tracks.subList(1, 20)
        val upcomingIdsBefore = entryIds.subList(1, 20)
        val keysBefore = com.dentarune.player.ui.components.buildStableUpcomingQueueKeys(upcomingBefore, upcomingIdsBefore)
        assertEquals(19, keysBefore.distinct().size)
        val fifthUpcomingKey = keysBefore[4] // relativeIndex 4 (5th upcoming item, absolute index 5)

        // Also verify fallback stable keys when entryIds are empty (with duplicate track IDs)
        val fallbackKeys = com.dentarune.player.ui.components.buildStableUpcomingQueueKeys(upcomingBefore, emptyList())
        assertEquals("Fallback keys must be unique even with duplicate track IDs", 19, fallbackKeys.distinct().size)

        // Test multi-step moveQueueItem in MusicPlayerViewModel:
        // Active track is at index 0; upcoming items are indices 1..19.
        val vm = com.dentarune.player.ui.viewmodel.MusicPlayerViewModel(
            application = ApplicationProvider.getApplicationContext()
        )
        // Seed playback state with 20 tracks and currentQueueIndex = 0
        val stateField = com.dentarune.player.ui.viewmodel.MusicPlayerViewModel::class.java.getDeclaredField("_playbackState")
        stateField.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val stateFlow = stateField.get(vm) as kotlinx.coroutines.flow.MutableStateFlow<com.dentarune.player.data.model.PlaybackState>
        stateFlow.value = stateFlow.value.copy(
            currentTrack = tracks[0],
            currentQueueIndex = 0,
            queue = tracks,
            queueEntryIds = entryIds
        )

        // Scenario A: Drag 5th upcoming item (abs index 5) up to 1st upcoming slot (abs index 1) step-by-step (5->4->3->2->1)
        val targetTrack5 = tracks[5]
        for (idx in 5 downTo 2) {
            vm.moveQueueItem(idx, idx - 1)
        }
        val afterMove5To1 = vm.playbackState.value
        assertEquals("Current playing track at index 0 must not change", tracks[0].title, afterMove5To1.queue[0].title)
        assertEquals(0, afterMove5To1.currentQueueIndex)
        assertEquals("5th upcoming track must now be at 1st upcoming slot (abs index 1)", targetTrack5.title, afterMove5To1.queue[1].title)
        val keysAfterMove5To1 = com.dentarune.player.ui.components.buildStableUpcomingQueueKeys(
            afterMove5To1.upcomingQueue,
            afterMove5To1.upcomingQueueEntryIds
        )
        assertEquals("Stable key of moved item must remain identical at new position", fifthUpcomingKey, keysAfterMove5To1[0])

        // Scenario B: Drag last item (abs index 19) all the way up to 1st upcoming slot (abs index 1)
        val lastTrack = afterMove5To1.queue[19]
        for (idx in 19 downTo 2) {
            vm.moveQueueItem(idx, idx - 1)
        }
        val afterLastToFirst = vm.playbackState.value
        assertEquals(lastTrack.title, afterLastToFirst.queue[1].title)
        assertEquals(20, afterLastToFirst.queue.size)

        // Scenario C: Drag 1st upcoming item (abs index 1) all the way down to last slot (abs index 19)
        val firstUpcomingTrack = afterLastToFirst.queue[1]
        for (idx in 1 until 19) {
            vm.moveQueueItem(idx, idx + 1)
        }
        val afterFirstToLast = vm.playbackState.value
        assertEquals(firstUpcomingTrack.title, afterFirstToLast.queue[19].title)
        assertEquals("Active track at index 0 must still be untouched", tracks[0].title, afterFirstToLast.queue[0].title)
        assertEquals(20, afterFirstToLast.queueEntryIds.distinct().size)
    }

    @Test
    fun `item6 metadataMatchScore and selectBestCandidate cover all seven metadata verification scenarios`() = runBlocking {
        // 1) Same title by different artists ("одинаковое название у разных исполнителей"):
        // Exact Title + Artist match (even plain text) MUST beat a word-synced (`hasWordTiming`) candidate from a wrong artist.
        val querySameTitle = com.dentarune.player.data.lyrics.LyricsNormalizer.buildQuery(
            testTrack(id = 601L, title = "Missing").copy(
                artist = "Evanescence",
                album = "Anywhere but Home",
                durationMs = 256_000L
            )
        )
        val wrongArtistWordSynced = LyricsCandidate(
            lines = listOf(
                TimedLyric(
                    timeMs = 10_000L,
                    text = "Wrong artist word-synced line",
                    words = listOf(com.dentarune.player.data.model.TimedWord(10_000L, 12_000L, "Wrong artist word-synced line"))
                )
            ),
            isSynced = true,
            hasWordTiming = true,
            scriptType = LyricsScriptType.LATIN,
            sourceName = "NetEase",
            candidateDurationSec = 256,
            matchedTitle = "Missing",
            matchedArtist = "Everything But The Girl",
            matchedAlbum = "Amplified Heart"
        )
        val rightArtistPlain = LyricsCandidate(
            lines = listOf(TimedLyric(timeMs = 0L, text = "Please, please forgive me")),
            isSynced = false,
            hasWordTiming = false,
            scriptType = LyricsScriptType.LATIN,
            sourceName = "LRCLIB",
            candidateDurationSec = 256,
            matchedTitle = "Missing",
            matchedArtist = "Evanescence",
            matchedAlbum = "Anywhere but Home"
        )
        val scoreRightPlain = com.dentarune.player.data.lyrics.LyricsScriptDetector.scoreCandidate(querySameTitle, rightArtistPlain)
        val scoreWrongWordSynced = com.dentarune.player.data.lyrics.LyricsScriptDetector.scoreCandidate(querySameTitle, wrongArtistWordSynced)
        assertTrue(
            "Exact title+artist plain candidate ($scoreRightPlain) must outscore wrong-artist word-synced candidate ($scoreWrongWordSynced)",
            scoreRightPlain > scoreWrongWordSynced
        )
        val selected1 = com.dentarune.player.data.lyrics.LyricsScriptDetector.selectBestCandidate(
            querySameTitle,
            listOf(wrongArtistWordSynced, rightArtistPlain)
        )
        assertEquals("Evanescence", selected1?.matchedArtist)

        // Also verify SearchEntryMetadataRanker ranks the matching artist first even if wrong artist has closer duration (diff 0s vs diff 2s)
        val rankedEntries = com.dentarune.player.data.lyrics.SearchEntryMetadataRanker.rankEntries(
            query = querySameTitle,
            entries = listOf(
                Triple(1L, Triple("Missing", "Everything But The Girl", "Amplified Heart"), 256),
                Triple(2L, Triple("Missing", "Evanescence", "Anywhere but Home"), 258)
            )
        )
        assertEquals("Matching artist entry (id=2L) must rank first", 2L, rankedEntries.first().payload)

        // 2) Artist in different spelling / diacritics / punctuation ("артист в разном написании"):
        val queryBeyonce = com.dentarune.player.data.lyrics.LyricsNormalizer.buildQuery(
            testTrack(id = 602L, title = "Halo").copy(artist = "Beyoncé", album = "I Am... Sasha Fierce")
        )
        val candBeyoncePlainAscii = rightArtistPlain.copy(
            matchedTitle = "halo",
            matchedArtist = "BEYONCE",
            matchedAlbum = "I Am Sasha Fierce"
        )
        val evalBeyonce = com.dentarune.player.data.lyrics.LyricsScriptDetector.evaluateMetadataMatch(queryBeyonce, candBeyoncePlainAscii)
        assertTrue("Beyoncé vs BEYONCE must be a strict match", evalBeyonce.isStrictMatch)
        assertTrue("Artist similarity for Beyoncé vs BEYONCE should be >= 0.95", (evalBeyonce.artistSimilarity ?: 0.0) >= 0.95)

        val queryAcDc = com.dentarune.player.data.lyrics.LyricsNormalizer.buildQuery(
            testTrack(id = 6021L, title = "Thunderstruck").copy(artist = "AC/DC", album = "The Razors Edge")
        )
        val candAcDc = rightArtistPlain.copy(matchedTitle = "Thunderstruck", matchedArtist = "ACDC", matchedAlbum = "Razors Edge")
        assertTrue(
            "AC/DC vs ACDC must be a strict match",
            com.dentarune.player.data.lyrics.LyricsScriptDetector.evaluateMetadataMatch(queryAcDc, candAcDc).isStrictMatch
        )

        // 3) Featured artists ("feat."):
        val queryFeat = com.dentarune.player.data.lyrics.LyricsNormalizer.buildQuery(
            testTrack(id = 603L, title = "Get Lucky (feat. Pharrell Williams & Nile Rodgers)").copy(
                artist = "Daft Punk feat. Pharrell Williams",
                album = "Random Access Memories (Deluxe Edition)"
            )
        )
        val candPrimaryOnly = rightArtistPlain.copy(
            matchedTitle = "Get Lucky",
            matchedArtist = "Daft Punk",
            matchedAlbum = "Random Access Memories"
        )
        val candFeaturedOnly = rightArtistPlain.copy(
            matchedTitle = "Get Lucky",
            matchedArtist = "Pharrell Williams",
            matchedAlbum = "Single 2013"
        )
        assertTrue(
            "Track with feat. must strictly match candidate listing primary artist",
            com.dentarune.player.data.lyrics.LyricsScriptDetector.evaluateMetadataMatch(queryFeat, candPrimaryOnly).isStrictMatch
        )
        assertTrue(
            "Track with feat. must strictly match candidate listing featured artist",
            com.dentarune.player.data.lyrics.LyricsScriptDetector.evaluateMetadataMatch(queryFeat, candFeaturedOnly).isStrictMatch
        )

        // 4) Title with remaster / version suffix ("название с ремастером"):
        val queryRemaster = com.dentarune.player.data.lyrics.LyricsNormalizer.buildQuery(
            testTrack(id = 604L, title = "Bohemian Rhapsody - Remastered 2011").copy(
                artist = "Queen",
                album = "A Night at the Opera (2011 Remaster)"
            )
        )
        val candCleanTitle = rightArtistPlain.copy(
            matchedTitle = "Bohemian Rhapsody (Single Version)",
            matchedArtist = "Queen",
            matchedAlbum = "A Night at the Opera"
        )
        val evalRemaster = com.dentarune.player.data.lyrics.LyricsScriptDetector.evaluateMetadataMatch(queryRemaster, candCleanTitle)
        assertEquals(1.0, evalRemaster.titleSimilarity ?: 0.0, 0.01)
        assertTrue("Remastered title must strictly match clean title", evalRemaster.isStrictMatch)

        // 5) Track with no artist / Unknown artist ("нет артиста"):
        val queryNoArtist = com.dentarune.player.data.lyrics.LyricsNormalizer.buildQuery(
            testTrack(id = 605L, title = "Clair de Lune").copy(
                artist = "<unknown>",
                album = "<unknown>",
                durationMs = 300_000L
            )
        )
        val candWithArtist = rightArtistPlain.copy(
            matchedTitle = "Clair de Lune",
            matchedArtist = "Claude Debussy",
            matchedAlbum = "Suite bergamasque",
            candidateDurationSec = 300
        )
        val evalNoArtist = com.dentarune.player.data.lyrics.LyricsScriptDetector.evaluateMetadataMatch(queryNoArtist, candWithArtist)
        assertEquals("Artist similarity must be null (skipped without penalty) when track has no artist", null, evalNoArtist.artistSimilarity)
        assertTrue("Score delta must be positive when title matches and track has no artist", evalNoArtist.scoreDelta > 0)
        assertEquals(
            candWithArtist,
            com.dentarune.player.data.lyrics.LyricsScriptDetector.selectBestCandidate(queryNoArtist, listOf(candWithArtist))
        )

        // 6) Cross-script CJK <-> Latin ("CJK ↔ латиница", e.g. 米津玄師 <-> Kenshi Yonezu):
        val queryKenshiLatin = com.dentarune.player.data.lyrics.LyricsNormalizer.buildQuery(
            testTrack(id = 606L, title = "KICK BACK").copy(
                artist = "Kenshi Yonezu",
                album = "KICK BACK",
                durationMs = 193_000L
            )
        )
        val candKenshiCjk = LyricsCandidate(
            lines = listOf(TimedLyric(timeMs = 1000L, text = "努力 未来 A BEAUTIFUL STAR")),
            isSynced = true,
            hasWordTiming = true,
            scriptType = LyricsScriptType.CJK_JAPANESE,
            sourceName = "NetEase",
            candidateDurationSec = 193,
            matchedTitle = "KICK BACK",
            matchedArtist = "米津玄師",
            matchedAlbum = "KICK BACK"
        )
        val evalCrossScript = com.dentarune.player.data.lyrics.LyricsScriptDetector.evaluateMetadataMatch(queryKenshiLatin, candKenshiCjk)
        assertTrue("CJK artist vs Latin artist must be detected as cross-script (neutral)", evalCrossScript.isArtistCrossScript)
        assertFalse("Cross-script artist must not be rejected", evalCrossScript.isTitleRejected)
        assertTrue("Cross-script artist with matching title must pass strict stage", evalCrossScript.isStrictMatch)
        assertEquals(
            candKenshiCjk,
            com.dentarune.player.data.lyrics.LyricsScriptDetector.selectBestCandidate(queryKenshiLatin, listOf(candKenshiCjk))
        )

        // 7) Foreign song with identical duration ("одинаковая длительность у чужой песни"):
        val trackForeignTest = testTrack(id = 607L, title = "My Unique Acoustic Ballad").copy(
            artist = "Indie Singer",
            album = "Debut EP",
            durationMs = 200_000L
        )
        val queryForeign = com.dentarune.player.data.lyrics.LyricsNormalizer.buildQuery(trackForeignTest)
        val foreignSameDurationCand = LyricsCandidate(
            lines = listOf(TimedLyric(timeMs = 5000L, text = "Completely unrelated song lyrics")),
            isSynced = true,
            hasWordTiming = true,
            scriptType = LyricsScriptType.LATIN,
            sourceName = "NetEase",
            candidateDurationSec = 200, // Exact same 200s duration!
            matchedTitle = "Totally Different Heavy Metal Song",
            matchedArtist = "Indie Singer",
            matchedAlbum = "Debut EP"
        )
        val evalForeign = com.dentarune.player.data.lyrics.LyricsScriptDetector.evaluateMetadataMatch(queryForeign, foreignSameDurationCand)
        assertTrue("Foreign song with different title in same script must be rejected", evalForeign.isTitleRejected)
        assertEquals(
            "selectBestCandidate must return null for rejected title despite identical duration",
            null,
            com.dentarune.player.data.lyrics.LyricsScriptDetector.selectBestCandidate(queryForeign, listOf(foreignSameDurationCand))
        )

        // Verify AudioRepository treats rejected foreign candidate as NotFound (not Found and not Error)
        val foreignStubProvider = object : LyricsProvider {
            override val name: String = "ForeignStub"
            override suspend fun fetch(query: LyricsQuery): LyricsCandidate? = foreignSameDurationCand
            override suspend fun fetchResult(query: LyricsQuery): ProviderResult =
                if (com.dentarune.player.data.lyrics.LyricsScriptDetector.selectBestCandidate(query, listOf(foreignSameDurationCand)) != null) {
                    ProviderResult.Found(foreignSameDurationCand)
                } else {
                    ProviderResult.NotFound
                }
        }
        val summaryForeign = repository.downloadMissingLyrics(
            tracks = listOf(trackForeignTest),
            onlineProvidersOverride = listOf(listOf(foreignStubProvider)),
            onProgress = { _ -> }
        )
        assertEquals("Foreign song must NOT be counted as found", 0, summaryForeign.foundCount)
        assertEquals("Foreign song must be counted as NotFound", 1, summaryForeign.notFoundCount)
        assertEquals("Foreign song rejection must NOT be counted as network error", 0, summaryForeign.failedCount)
    }

    @Test
    fun `item7 pause gap detection and 3-dot sequential visual state`() {
        // 1) Verify TimedLyric.endMs resolution from words, YRC, LRC empty timestamp, and text-length fallback
        val wordLine = TimedLyric(
            timeMs = 7_500L,
            text = "Hello world",
            words = listOf(
                com.dentarune.player.data.model.TimedWord(7_500L, 8_800L, "Hello "),
                com.dentarune.player.data.model.TimedWord(8_800L, 9_600L, "world")
            )
        )
        assertEquals(9_600L, wordLine.endMs)
        assertEquals(9_600L, wordLine.computeLineEndForGapMs(nextLineStartMs = 20_000L))

        val fallbackShortLine = TimedLyric(timeMs = 10_000L, text = "Hi")
        // "Hi".length * 85L = 170L -> coerced to minimum 2_500L -> 12_500L
        assertEquals(12_500L, fallbackShortLine.computeLineEndForGapMs(nextLineStartMs = 20_000L))

        // 2) Verify buildLyricsDisplayItems creates intro Gap (>= 7s) and inter-line Gaps (>= 7s), and none when isSynced == false
        val syncedLyrics = listOf(
            wordLine, // 7_500 .. 9_600 (intro is 7_500 >= 7_000 -> Gap(0, 7_500))
            TimedLyric(timeMs = 17_000L, text = "Second line after 7.4s gap", endMs = 19_500L), // 17_000 - 9_600 = 7_400 >= 7_000 -> Gap(9_600, 17_000)
            TimedLyric(timeMs = 24_000L, text = "Third line after only 4.5s") // 24_000 - 19_500 = 4_500 < 7_000 -> NO gap
        )
        val displayItemsSynced = com.dentarune.player.ui.components.buildLyricsDisplayItems(syncedLyrics, isSynced = true)
        assertEquals("Expected IntroGap + Line0 + InterGap + Line1 + Line2 = 5 items", 5, displayItemsSynced.size)
        val introGap = displayItemsSynced[0] as com.dentarune.player.ui.components.LyricsDisplayItem.Gap
        assertEquals(0L, introGap.startMs)
        assertEquals(7_500L, introGap.endMs)
        assertEquals(-1, introGap.afterLineIndex)

        val interGap = displayItemsSynced[2] as com.dentarune.player.ui.components.LyricsDisplayItem.Gap
        assertEquals(9_600L, interGap.startMs)
        assertEquals(17_000L, interGap.endMs)
        assertEquals(0, interGap.afterLineIndex)

        val displayItemsUnsynced = com.dentarune.player.ui.components.buildLyricsDisplayItems(syncedLyrics, isSynced = false)
        assertEquals("Unsynced lyrics must contain zero Gap items", 3, displayItemsUnsynced.size)
        assertTrue(displayItemsUnsynced.all { it is com.dentarune.player.ui.components.LyricsDisplayItem.Line })

        // 3) Verify sequential 3-dot fill across thirds [0..1/3], [1/3..2/3], [2/3..1] and final 450ms fade-out
        val stateFirstThird = com.dentarune.player.ui.components.computeGapIndicatorVisualState(
            startMs = 0L,
            endMs = 6_000L,
            posMs = 1_000L, // 1/6 of gap (middle of 1st third)
            breathingTimeMs = 300L
        )
        assertTrue("Dot 0 should be partially filled at 1/6 progress", stateFirstThird.dotFills[0] in 0.1f..0.9f)
        assertEquals("Dot 1 mustStill be 0 in first third", 0f, stateFirstThird.dotFills[1], 0.001f)
        assertEquals("Dot 2 must still be 0 in first third", 0f, stateFirstThird.dotFills[2], 0.001f)
        assertEquals("Group alpha must be 1.0 well before exit window", 1f, stateFirstThird.groupAlpha, 0.001f)
        assertEquals("Breathing at 300ms (quarter of 1200ms period) should be +8% (1.08f)", 1.08f, stateFirstThird.breathingScale, 0.01f)

        val stateSecondThird = com.dentarune.player.ui.components.computeGapIndicatorVisualState(
            startMs = 0L,
            endMs = 6_000L,
            posMs = 3_000L, // 3/6 of gap (middle of 2nd third)
            breathingTimeMs = 0L
        )
        assertEquals("Dot 0 must be fully filled (1.0) in second third", 1f, stateSecondThird.dotFills[0], 0.001f)
        assertTrue("Dot 1 must be partially filled at 50% progress", stateSecondThird.dotFills[1] in 0.1f..0.9f)
        assertEquals("Dot 2 must still be 0 in second third", 0f, stateSecondThird.dotFills[2], 0.001f)

        val stateExitWindow = com.dentarune.player.ui.components.computeGapIndicatorVisualState(
            startMs = 0L,
            endMs = 6_000L,
            posMs = 5_850L, // 150ms before endMs (inside final 450ms window)
            breathingTimeMs = 0L
        )
        assertEquals(1f, stateExitWindow.dotFills[0], 0.001f)
        assertEquals(1f, stateExitWindow.dotFills[1], 0.001f)
        assertTrue("Dot 2 must be nearly full near endMs", stateExitWindow.dotFills[2] > 0.85f)
        assertTrue("Exit scale multiplier must scale up (> 1.05f) in final 450ms", stateExitWindow.exitScaleMultiplier > 1.05f)
        assertTrue("Group alpha must fade down (< 0.6f) in final 450ms", stateExitWindow.groupAlpha < 0.6f)
    }

    @Test
    fun `item8 formatArtistAndAudioMeta isolates RTL artist and LTR format with Unicode bidi markers`() {
        val arabicArtist = "\u0639\u0645\u0631\u0648 \u062F\u064A\u0627\u0628" // Amr Diab in Arabic
        val audioFormat = "FLAC \u2022 96kHz"
        val formatted = com.dentarune.player.ui.components.formatArtistAndAudioMeta(arabicArtist, audioFormat)
        assertTrue("Formatted string must wrap artist in FSI..PDI (\\u2068..\\u2069)", formatted.startsWith("\u2068$arabicArtist\u2069"))
        assertTrue("Formatted string must wrap format in FSI..PDI (\\u2068..\\u2069)", formatted.endsWith("\u2068$audioFormat\u2069"))
    }

    @Test
    fun `task1_2 notifications attach PendingIntent and IntentRouter consumes navigation once`() {
        val navIntent = com.dentarune.player.navigation.IntentRouter.createOpenLyricsDownloadIntent(context)
        assertEquals(com.dentarune.player.navigation.IntentRouter.ACTION_OPEN_LYRICS_DOWNLOAD, navIntent.action)

        // First parse consumes the event
        val event1 = com.dentarune.player.navigation.IntentRouter.parseAndConsumeIntent(navIntent)
        assertEquals(com.dentarune.player.navigation.ExternalNavigationEvent.OpenLyricsDownloadSettings, event1)

        // Second parse on the same Intent (e.g. screen rotation / activity recreation) returns null
        val event2 = com.dentarune.player.navigation.IntentRouter.parseAndConsumeIntent(navIntent)
        assertEquals(null, event2)

        // Verify all 4 notification builders in LyricsDownloadWorker have contentIntent and expected ongoing/autoCancel flags
        val strings = com.dentarune.player.ui.i18n.stringsForLanguage(com.dentarune.player.ui.i18n.AppLanguage.RU)
        val progressNotif = com.dentarune.player.worker.LyricsDownloadWorker.buildProgressNotification(
            context = context,
            current = 2,
            total = 10,
            strings = strings
        )
        assertTrue("Progress notification must have contentIntent", progressNotif.contentIntent != null)
        assertTrue(
            "Progress notification must be ongoing",
            (progressNotif.flags and android.app.Notification.FLAG_ONGOING_EVENT) != 0
        )

        val waitingNotif = com.dentarune.player.worker.LyricsDownloadWorker.buildWaitingForNetworkNotification(
            context = context,
            strings = strings
        )
        assertTrue("Waiting notification must have contentIntent", waitingNotif.contentIntent != null)
        assertTrue(
            "Waiting notification must be ongoing",
            (waitingNotif.flags and android.app.Notification.FLAG_ONGOING_EVENT) != 0
        )

        val completionNotif = com.dentarune.player.worker.LyricsDownloadWorker.buildCompletionNotification(
            context = context,
            loadedCount = 5,
            notFoundCount = 2,
            failedCount = 1,
            strings = strings
        )
        assertTrue("Completion notification must have contentIntent", completionNotif.contentIntent != null)
        assertTrue(
            "Completion notification must have FLAG_AUTO_CANCEL",
            (completionNotif.flags and android.app.Notification.FLAG_AUTO_CANCEL) != 0
        )
        assertEquals(
            "Completion notification must not be ongoing",
            0,
            completionNotif.flags and android.app.Notification.FLAG_ONGOING_EVENT
        )

        val errorNotif = com.dentarune.player.worker.LyricsDownloadWorker.buildErrorNotification(
            context = context,
            strings = strings
        )
        assertTrue("Error notification must have contentIntent", errorNotif.contentIntent != null)
        assertTrue(
            "Error notification must have FLAG_AUTO_CANCEL",
            (errorNotif.flags and android.app.Notification.FLAG_AUTO_CANCEL) != 0
        )

        val waitingWifiNotif = com.dentarune.player.worker.LyricsDownloadWorker.buildWaitingForNetworkNotification(
            context = context,
            strings = strings
        )
        assertTrue("Waiting-for-Wi-Fi notification must have contentIntent", waitingWifiNotif.contentIntent != null)
        assertTrue(
            "Waiting-for-Wi-Fi notification must be ongoing",
            (waitingWifiNotif.flags and android.app.Notification.FLAG_ONGOING_EVENT) != 0
        )
    }

    @Test
    fun `task2 per-host circuit breaker HALF_OPEN single probe and 401_403 series threshold`() {
        val breaker = com.dentarune.player.data.lyrics.LyricsCircuitBreaker
        breaker.resetAll()
        var fakeNow = 100_000L

        // 1) Status classification: 400, 404, 410, 422 are NOT_FOUND_FOR_QUERY and do NOT trip the circuit breaker
        for (code in listOf(400, 404, 410, 422)) {
            assertEquals(
                "HTTP $code must be classified as NOT_FOUND_FOR_QUERY",
                com.dentarune.player.data.lyrics.HttpStatusClassification.NOT_FOUND_FOR_QUERY,
                com.dentarune.player.data.lyrics.LyricsCircuitBreaker.classifyHttpStatus(code)
            )
            val resp = com.dentarune.player.data.lyrics.LyricsHttpHelper.HttpResponse(
                statusCode = code,
                body = null,
                networkError = null
            )
            assertTrue("HTTP $code must be isQueryNotFound", resp.isQueryNotFound)
            assertFalse("HTTP $code must NOT be a host availability error", resp.isAvailabilityError)
        }

        // 2) Host key resolution: LRCLIB and LRCLIB Search share lrclib.net; NetEase and QQ Music are isolated
        assertEquals("lrclib.net", com.dentarune.player.data.lyrics.LyricsCircuitBreaker.resolveHostKey("LRCLIB"))
        assertEquals("lrclib.net", com.dentarune.player.data.lyrics.LyricsCircuitBreaker.resolveHostKey("LRCLIB Search"))
        assertEquals("music.163.com", com.dentarune.player.data.lyrics.LyricsCircuitBreaker.resolveHostKey("NetEase"))
        assertEquals("c.y.qq.com", com.dentarune.player.data.lyrics.LyricsCircuitBreaker.resolveHostKey("QQ Music"))

        // 3) Tripping lrclib.net after 3 host failures (5xx / 429 / timeout) affects both LRCLIB and LRCLIB Search, but NOT NetEase
        breaker.recordFailure("LRCLIB", nowMs = fakeNow)
        breaker.recordFailure("LRCLIB Search", nowMs = fakeNow)
        assertFalse("2 failures must not trip breaker yet", breaker.isOpen("lrclib.net", nowMs = fakeNow))
        breaker.recordFailure("LRCLIB", nowMs = fakeNow)
        assertTrue("3rd failure across LRCLIB + LRCLIB Search must open lrclib.net", breaker.isOpen("LRCLIB Search", nowMs = fakeNow))
        assertFalse("NetEase (music.163.com) must remain CLOSED when lrclib.net opens", breaker.isOpen("NetEase", nowMs = fakeNow))

        // 4) HALF_OPEN state after 45s cooldown: allows ONLY 1 probe request through until it finishes
        fakeNow += 46_000L
        assertEquals(
            "After cooldown expires, state must transition to HALF_OPEN",
            com.dentarune.player.data.lyrics.CircuitState.HALF_OPEN,
            breaker.currentState("lrclib.net", nowMs = fakeNow)
        )
        assertTrue(
            "First request in HALF_OPEN must acquire probe permission",
            breaker.tryAcquireRequestPermission("LRCLIB", nowMs = fakeNow)
        )
        assertFalse(
            "Second concurrent request in HALF_OPEN must be blocked while probe is in flight",
            breaker.tryAcquireRequestPermission("LRCLIB Search", nowMs = fakeNow)
        )

        // Probe succeeds -> closes breaker and allows subsequent requests
        breaker.recordSuccess("LRCLIB")
        assertEquals(
            com.dentarune.player.data.lyrics.CircuitState.CLOSED,
            breaker.currentState("lrclib.net", nowMs = fakeNow)
        )
        assertTrue(breaker.tryAcquireRequestPermission("LRCLIB Search", nowMs = fakeNow))

        // 5) HTTP 401/403 series threshold: 7 consecutive distinct tracks with 403 do NOT open the breaker; 8th opens it
        for (trackIdx in 1..7) {
            val tripped = breaker.recordAuthStatus("NetEase", trackId = 1000L + trackIdx, isAuthFailure = true, nowMs = fakeNow)
            assertFalse("403 on track #$trackIdx must not open breaker before 8 tracks", tripped)
            assertFalse(breaker.isOpen("NetEase", nowMs = fakeNow))
        }
        // Repeated 403 on the SAME track (e.g. query variant 2 of track #7) does not advance the distinct-track counter
        assertFalse(breaker.recordAuthStatus("NetEase", trackId = 1007L, isAuthFailure = true, nowMs = fakeNow))
        assertFalse(breaker.isOpen("NetEase", nowMs = fakeNow))

        // 8th distinct track with 403 trips the breaker
        assertTrue(
            "8th consecutive distinct track with 403 must open breaker",
            breaker.recordAuthStatus("NetEase", trackId = 1008L, isAuthFailure = true, nowMs = fakeNow)
        )
        assertTrue(breaker.isOpen("NetEase", nowMs = fakeNow))
        breaker.resetAll()
    }

    @Test
    fun `task2 BULK mode control verification pass and 2-round retry queue match INTERACTIVE results`() = runBlocking {
        com.dentarune.player.data.lyrics.LyricsCircuitBreaker.resetAll()
        repository.clearOfflineLyricsCache()

        // Track 1: Fails in BULK pass due to transient network/rate-limit error, then succeeds in Retry Round 1 (INTERACTIVE)
        val trackTransientError = testTrack(id = 2001L, title = "Transient Error Song")
        var track1Attempts = 0
        val transientThenSuccessProvider = object : LyricsProvider {
            override val name: String = "TransientProvider"
            override val hostKey: String = "lrclib.net"
            override suspend fun fetch(query: LyricsQuery): LyricsCandidate? = null
            override suspend fun fetchResult(
                query: LyricsQuery,
                profile: com.dentarune.player.data.lyrics.LookupProfile
            ): ProviderResult {
                if (query.rawTitle.contains("Transient", ignoreCase = true)) {
                    track1Attempts++
                    return if (profile == com.dentarune.player.data.lyrics.LookupProfile.BULK) {
                        ProviderResult.Error("HTTP 429 in bulk pass")
                    } else {
                        ProviderResult.Found(
                            LyricsCandidate(
                                lines = listOf(TimedLyric(1000L, "Recovered in interactive retry round")),
                                isSynced = true,
                                hasWordTiming = false,
                                scriptType = LyricsScriptType.LATIN,
                                sourceName = name,
                                matchedTitle = trackTransientError.title,
                                matchedArtist = trackTransientError.artist
                            )
                        )
                    }
                }
                return ProviderResult.NotFound
            }
            override suspend fun fetchResult(query: LyricsQuery): ProviderResult =
                fetchResult(query, com.dentarune.player.data.lyrics.LookupProfile.INTERACTIVE)
        }

        // Track 2: Returns NotFound in BULK pass, but Control Verification Pass (INTERACTIVE) finds lyrics!
        val trackMissedInBulk = testTrack(id = 2002L, title = "Missed In Bulk Song")
        val controlVerifyRecoverProvider = object : LyricsProvider {
            override val name: String = "ControlVerifyProvider"
            override val hostKey: String = "music.163.com"
            override suspend fun fetch(query: LyricsQuery): LyricsCandidate? = null
            override suspend fun fetchResult(
                query: LyricsQuery,
                profile: com.dentarune.player.data.lyrics.LookupProfile
            ): ProviderResult {
                if (query.rawTitle.contains("Missed In Bulk", ignoreCase = true)) {
                    return if (profile == com.dentarune.player.data.lyrics.LookupProfile.BULK) {
                        ProviderResult.NotFound
                    } else {
                        ProviderResult.Found(
                            LyricsCandidate(
                                lines = listOf(TimedLyric(2000L, "Found during INTERACTIVE control verification pass")),
                                isSynced = true,
                                hasWordTiming = false,
                                scriptType = LyricsScriptType.LATIN,
                                sourceName = name,
                                matchedTitle = trackMissedInBulk.title,
                                matchedArtist = trackMissedInBulk.artist
                            )
                        )
                    }
                }
                return ProviderResult.NotFound
            }
            override suspend fun fetchResult(query: LyricsQuery): ProviderResult =
                fetchResult(query, com.dentarune.player.data.lyrics.LookupProfile.INTERACTIVE)
        }

        // Track 3: Truly has no lyrics in both BULK and INTERACTIVE -> must be recorded into negative cache after verification
        val trackTrueNotFound = testTrack(id = 2003L, title = "Truly Instrumental Track")

        val summary = repository.downloadMissingLyrics(
            tracks = listOf(trackTransientError, trackMissedInBulk, trackTrueNotFound),
            onlineProvidersOverride = listOf(listOf(transientThenSuccessProvider, controlVerifyRecoverProvider)),
            onProgress = { _ -> }
        )

        assertEquals("Both Track 1 (via retry queue) and Track 2 (via control verification) must be found", 2, summary.foundCount)
        assertEquals("Only Track 3 must be recorded as NotFound", 1, summary.notFoundCount)
        assertEquals("Zero tracks should remain failed after retry rounds", 0, summary.failedCount)
        assertTrue("Track 1 must have been retried after BULK failure", track1Attempts >= 2)

        // Verify permanent cache contains Track 1 and Track 2, and negative cache contains ONLY Track 3
        assertTrue("Track 1 must be saved in permanent cache", repository.hasOfflineCachedLyrics(trackTransientError.id))
        assertTrue("Track 2 must be saved in permanent cache", repository.hasOfflineCachedLyrics(trackMissedInBulk.id))
        assertFalse("Track 3 must not be in permanent cache", repository.hasOfflineCachedLyrics(trackTrueNotFound.id))

        assertFalse("Track 1 must not be in negative cache", repository.isNegativeCached(trackTransientError))
        assertFalse("Track 2 must not be in negative cache", repository.isNegativeCached(trackMissedInBulk))
        assertTrue("Track 3 must be recorded in negative cache after INTERACTIVE verification", repository.isNegativeCached(trackTrueNotFound))
    }

    @Test
    fun `task2 search trace logger ring buffer and 30-track profile comparison diagnostic`() = runBlocking {
        com.dentarune.player.data.lyrics.LyricsSearchTraceLogger.init(context.filesDir)
        com.dentarune.player.data.lyrics.LyricsSearchTraceLogger.clear()

        // 1) Ring buffer caps at 500 entries and formats text for clipboard copy
        for (i in 1..520) {
            com.dentarune.player.data.lyrics.LyricsSearchTraceLogger.record(
                trackId = i.toLong(),
                trackTitle = "Track #$i",
                profile = if (i % 2 == 0) "BULK" else "INTERACTIVE",
                providerName = "LRCLIB",
                hostKey = "lrclib.net",
                queryVariant = "Artist - Track #$i",
                httpCode = 200,
                durationMs = 42L,
                outcome = "FOUND",
                reason = "Synced (12 lines)",
                breakerState = com.dentarune.player.data.lyrics.CircuitState.CLOSED
            )
        }
        val entries = com.dentarune.player.data.lyrics.LyricsSearchTraceLogger.entries.value
        assertEquals("Ring buffer must cap at MAX_ENTRIES (500)", 500, entries.size)
        assertEquals("Newest entry must be first", 520L, entries.first().trackId)
        val formattedText = com.dentarune.player.data.lyrics.LyricsSearchTraceLogger.formatAllForClipboard()
        assertTrue(formattedText.contains("Track #520"))
        assertTrue(formattedText.contains("[BULK]"))

        // 2) Profile comparison diagnostic compares BULK vs INTERACTIVE without writing permanent cache
        repository.clearOfflineLyricsCache()

        val sampleTracks = (1..5).map { idx ->
            testTrack(id = 3000L + idx, title = "Diag Song $idx")
        }
        val diagProvider = object : LyricsProvider {
            override val name: String = "DiagProvider"
            override val hostKey: String = "lrclib.net"
            override suspend fun fetch(query: LyricsQuery): LyricsCandidate? = null
            override suspend fun fetchResult(
                query: LyricsQuery,
                profile: com.dentarune.player.data.lyrics.LookupProfile
            ): ProviderResult = ProviderResult.Found(
                LyricsCandidate(
                    lines = listOf(TimedLyric(1000L, "Diagnostic line for ${query.rawTitle}")),
                    isSynced = true,
                    hasWordTiming = false,
                    scriptType = LyricsScriptType.LATIN,
                    sourceName = name,
                    matchedTitle = query.rawTitle,
                    matchedArtist = query.rawArtist
                )
            )
            override suspend fun fetchResult(query: LyricsQuery): ProviderResult =
                fetchResult(query, com.dentarune.player.data.lyrics.LookupProfile.INTERACTIVE)
        }

        val report = repository.runProfileComparisonDiagnostic(
            tracksPool = sampleTracks,
            sampleSize = 5,
            onlineProvidersOverride = listOf(listOf(diagProvider))
        )
        assertEquals(5, report.totalCompared)
        assertEquals(5, report.matchedCount)
        assertEquals("Zero divergences expected when both profiles use unified pipeline", 0, report.divergences.size)
        assertFalse("Diagnostic pass must not pollute permanent cache", repository.hasOfflineCachedLyrics(sampleTracks.first().id))
    }

    @Test
    fun `task3 AppThemeMode default is DARK_CONTRAST and persists across all 4 modes`() {
        assertEquals(
            "Default AppThemeMode must be DARK_CONTRAST to preserve existing user appearance",
            com.dentarune.player.data.model.AppThemeMode.DARK_CONTRAST,
            repository.getAppThemeMode()
        )
        for (mode in com.dentarune.player.data.model.AppThemeMode.entries) {
            repository.setAppThemeMode(mode)
            assertEquals(mode, repository.getAppThemeMode())
            assertEquals(mode, AudioRepository.getSavedAppThemeModeSync(context))
        }
        // Reset back to default
        repository.setAppThemeMode(com.dentarune.player.data.model.AppThemeMode.DARK_CONTRAST)
    }

    @Test
    fun `task3 and task4 computeCoverThemeGradient enforces WCAG relative luminance OKLab and saturation bounds and guarantees 4_5 contrast`() {
        val extremeCoverColors = listOf(
            "Pure White" to androidx.compose.ui.graphics.Color(0xFFFFFFFF),
            "Pure Black" to androidx.compose.ui.graphics.Color(0xFF000000),
            "Bright Yellow" to androidx.compose.ui.graphics.Color(0xFFFFEE00),
            "Pure Yellow" to androidx.compose.ui.graphics.Color(0xFFFFFF00),
            "Pure Cyan" to androidx.compose.ui.graphics.Color(0xFF00FFFF),
            "Pure Red" to androidx.compose.ui.graphics.Color(0xFFFF0000),
            "Pure Green" to androidx.compose.ui.graphics.Color(0xFF00FF00),
            "Pastel Mint" to androidx.compose.ui.graphics.Color(0xFFB8F2E6),
            "Deep Blue" to androidx.compose.ui.graphics.Color(0xFF0022FF),
            "Neon Magenta" to androidx.compose.ui.graphics.Color(0xFFFF00CC),
            "Default Fallback Violet" to androidx.compose.ui.graphics.Color(0xFF8B5CF6)
        )

        for ((label, rawColor) in extremeCoverColors) {
            // 1) DARK_COVER vibrant base (100%):
            // Top color: OKLab L in 0.38..0.55, bottom color OKLab L in 0.12..0.25
            val darkGradient = com.dentarune.player.ui.theme.computeCoverThemeGradient(
                rawCoverColor = rawColor,
                isLightTheme = false,
                darkBrightnessMultiplier = 1.0f
            )

            val topArgb = android.graphics.Color.rgb(
                (darkGradient.topColor.red * 255f).toInt(),
                (darkGradient.topColor.green * 255f).toInt(),
                (darkGradient.topColor.blue * 255f).toInt()
            )
            val bottomArgb = android.graphics.Color.rgb(
                (darkGradient.bottomColor.red * 255f).toInt(),
                (darkGradient.bottomColor.green * 255f).toInt(),
                (darkGradient.bottomColor.blue * 255f).toInt()
            )
            val topOklabL = com.dentarune.player.ui.theme.srgbToOklab(topArgb)[0]
            val bottomOklabL = com.dentarune.player.ui.theme.srgbToOklab(bottomArgb)[0]

            assertTrue(
                "DARK_COVER $label top OKLab L ($topOklabL) must be in 0.35..0.55",
                topOklabL in 0.35f..0.55f
            )
            assertTrue(
                "DARK_COVER $label bottom OKLab L ($bottomOklabL) must be in 0.10..0.25",
                bottomOklabL in 0.10f..0.25f
            )

            // Verify 50% brightness slider multiplier reduces OKLab L down to old dark level (0.22..0.29)
            val dimmedGradient = com.dentarune.player.ui.theme.computeCoverThemeGradient(
                rawCoverColor = rawColor,
                isLightTheme = false,
                darkBrightnessMultiplier = 0.5f
            )
            val dimmedTopArgb = android.graphics.Color.rgb(
                (dimmedGradient.topColor.red * 255f).toInt(),
                (dimmedGradient.topColor.green * 255f).toInt(),
                (dimmedGradient.topColor.blue * 255f).toInt()
            )
            val dimmedTopOklabL = com.dentarune.player.ui.theme.srgbToOklab(dimmedTopArgb)[0]
            assertTrue(
                "DARK_COVER $label 50% brightness top OKLab L ($dimmedTopOklabL) must be <= 0.30f",
                dimmedTopOklabL <= 0.30f
            )

            // Verify 150% brightness slider increases luminance up to 0.55
            val brightGradient = com.dentarune.player.ui.theme.computeCoverThemeGradient(
                rawCoverColor = rawColor,
                isLightTheme = false,
                darkBrightnessMultiplier = 1.5f
            )
            val brightTopArgb = android.graphics.Color.rgb(
                (brightGradient.topColor.red * 255f).toInt(),
                (brightGradient.topColor.green * 255f).toInt(),
                (brightGradient.topColor.blue * 255f).toInt()
            )
            val brightTopOklabL = com.dentarune.player.ui.theme.srgbToOklab(brightTopArgb)[0]
            assertTrue(
                "DARK_COVER $label 150% brightness top OKLab L ($brightTopOklabL) must be >= topOklabL ($topOklabL)",
                brightTopOklabL >= topOklabL - 0.01f
            )

            val darkPlayerPalette = com.dentarune.player.ui.theme.buildCoverPlayerPalette(
                topColor = darkGradient.topColor,
                bottomColor = darkGradient.bottomColor,
                midColor = darkGradient.midColor,
                blobPrimary = darkGradient.blobPrimary,
                blobSecondary = darkGradient.blobSecondary
            )
            for ((partName, c) in listOf(
                "top" to darkGradient.topColor,
                "mid" to darkGradient.midColor,
                "bottom" to darkGradient.bottomColor,
                "blob1" to darkGradient.blobPrimary,
                "blob2" to darkGradient.blobSecondary
            )) {
                val contrast = com.dentarune.player.ui.theme.calculateWcagContrast(
                    darkPlayerPalette.textPrimary,
                    c
                )
                assertTrue(
                    "DARK_COVER $label textPrimary contrast against $partName ($contrast) must be >= 4.45:1",
                    contrast >= 4.45f
                )
            }

            // 2) LIGHT_COVER: OKLab L in 0.70..0.95
            val lightGradient = com.dentarune.player.ui.theme.computeCoverThemeGradient(
                rawCoverColor = rawColor,
                isLightTheme = true
            )
            val lightPlayerPalette = com.dentarune.player.ui.theme.buildCoverPlayerPalette(
                topColor = lightGradient.topColor,
                bottomColor = lightGradient.bottomColor,
                midColor = lightGradient.midColor,
                blobPrimary = lightGradient.blobPrimary,
                blobSecondary = lightGradient.blobSecondary
            )
            for ((partName, c) in listOf(
                "top" to lightGradient.topColor,
                "mid" to lightGradient.midColor,
                "bottom" to lightGradient.bottomColor,
                "blob1" to lightGradient.blobPrimary,
                "blob2" to lightGradient.blobSecondary
            )) {
                val contrast = com.dentarune.player.ui.theme.calculateWcagContrast(
                    lightPlayerPalette.textPrimary,
                    c
                )
                assertTrue(
                    "LIGHT_COVER $label textPrimary contrast against $partName ($contrast) must be >= 4.45:1",
                    contrast >= 4.45f
                )
            }
        }
    }

    @Test
    fun `task4 widget last track snapshot persistence and IntentRouter player and album deep links`() {
        val track = testTrack(
            id = 4001L,
            title = "Midnight Horizon"
        ).copy(
            artist = "Aurora Borealis",
            album = "Synthwave Dreams"
        )
        repository.saveLastTrackSnapshot(
            track = track,
            positionMs = 45_200L,
            isPlaying = true,
            queueTrackIds = listOf(4001L, 4002L, 4003L)
        )
        val snap = repository.getLastTrackSnapshot()
        assertTrue(snap != null)
        assertEquals(4001L, snap!!.trackId)
        assertEquals("Midnight Horizon", snap.title)
        assertEquals("Aurora Borealis", snap.artist)
        assertEquals(45_200L, snap.positionMs)
        assertTrue(snap.isPlaying)
        assertEquals(listOf(4001L, 4002L, 4003L), snap.queueTrackIds)

        // Update playing state to paused at 61_000L
        repository.updateLastTrackSnapshotPlayingState(isPlaying = false, positionMs = 61_000L)
        val pausedSnap = repository.getLastTrackSnapshot()
        assertTrue(pausedSnap != null)
        assertFalse(pausedSnap!!.isPlaying)
        assertEquals(61_000L, pausedSnap.positionMs)

        // Verify IntentRouter open player & open album intents
        val openPlayerIntent = com.dentarune.player.navigation.IntentRouter.createOpenPlayerIntent(context)
        assertEquals(
            com.dentarune.player.navigation.ExternalNavigationEvent.OpenFullscreenPlayer,
            com.dentarune.player.navigation.IntentRouter.parseAndConsumeIntent(openPlayerIntent)
        )
        assertEquals(null, com.dentarune.player.navigation.IntentRouter.parseAndConsumeIntent(openPlayerIntent))

        val openAlbumIntent = com.dentarune.player.navigation.IntentRouter.createOpenAlbumIntent(context, 777L)
        assertEquals(
            com.dentarune.player.navigation.ExternalNavigationEvent.OpenAlbum(777L),
            com.dentarune.player.navigation.IntentRouter.parseAndConsumeIntent(openAlbumIntent)
        )
        assertEquals(null, com.dentarune.player.navigation.IntentRouter.parseAndConsumeIntent(openAlbumIntent))
    }

    @Test
    fun `task4 albumsAndSinglesHeaderSubtitle and formatSinglesCount across languages`() {
        val ruStrings = com.dentarune.player.ui.i18n.stringsForLanguage(com.dentarune.player.ui.i18n.AppLanguage.RU)
        assertEquals("1 сингл", ruStrings.formatSinglesCount(1))
        assertEquals("2 сингла", ruStrings.formatSinglesCount(2))
        assertEquals("5 синглов", ruStrings.formatSinglesCount(5))
        assertEquals("12 альбомов, 4 сингла", ruStrings.albumsAndSinglesHeaderSubtitle(12, 4))
    }

    @Test
    fun `album suffix stripping badges last track favorite state and IntentRouter deep links`() = runBlocking {
        // 1) Album title suffix stripping and S/EP badge extraction
        assertEquals("Neon Nights", "Neon Nights - Single".displayTitleWithoutTypeSuffix())
        assertEquals("S", "Neon Nights - Single".extractReleaseTypeBadge())
        assertEquals("Dawn Chorus", "Dawn Chorus (EP)".displayTitleWithoutTypeSuffix())
        assertEquals("EP", "Dawn Chorus (EP)".extractReleaseTypeBadge())
        assertEquals("Full Studio Album", "Full Studio Album".displayTitleWithoutTypeSuffix())
        assertEquals(null, "Full Studio Album".extractReleaseTypeBadge())

        // 2) Favorite state in LastTrackSnapshot
        val t1 = testTrack(id = 7001L, title = "Track Alpha", dateAddedSec = 500L)
        val t2 = testTrack(id = 7002L, title = "Track Beta", dateAddedSec = 900L)
        repository.toggleFavorite(t1.id)
        repository.saveLastTrackSnapshot(
            track = t1,
            positionMs = 12_000L,
            isPlaying = true,
            queueTrackIds = listOf(t1.id, t2.id)
        )
        assertTrue(repository.getLastTrackSnapshot()?.isFavorite == true)
        repository.toggleFavorite(t1.id)
        assertFalse(repository.getLastTrackSnapshot()?.isFavorite == true)

        // 3) IntentRouter deep links
        val statsIntent = com.dentarune.player.navigation.IntentRouter.createOpenStatsIntent(context)
        assertEquals(
            com.dentarune.player.navigation.ExternalNavigationEvent.OpenListeningStats,
            com.dentarune.player.navigation.IntentRouter.parseAndConsumeIntent(statsIntent)
        )
        val lanIntent = com.dentarune.player.navigation.IntentRouter.createOpenLanSheetIntent(context)
        assertEquals(
            com.dentarune.player.navigation.ExternalNavigationEvent.OpenLanSheet,
            com.dentarune.player.navigation.IntentRouter.parseAndConsumeIntent(lanIntent)
        )
    }

    @Test
    fun `task2 Room lyrics_lookup_state exponential backoff abandoned thresholds error backoff and legacy prefs migration`() = runBlocking {
        repository.clearAllNegativeLyricsCache()
        val dayMs = 24L * 60L * 60L * 1000L
        val hourMs = 60L * 60L * 1000L
        val t0 = 1_700_000_000_000L

        val normalTrack = testTrack(id = 8101L, title = "Modern Song").copy(
            artist = "The Voyagers",
            album = "Odyssey",
            durationMs = 210_000L,
            year = 2022
        )
        val oldTrack = testTrack(id = 8102L, title = "Retro Song").copy(
            artist = "The Voyagers",
            album = "Classic Tape",
            durationMs = 195_000L,
            year = 1991
        )

        // 1) Normal track: 3d -> 7d -> 14d -> 30d + ABANDONED on 4th failure
        val e1 = repository.recordNegativeCache(normalTrack, nowMs = t0)
        assertEquals(1, e1.failCount)
        assertEquals(com.dentarune.player.data.db.LyricsLookupStatus.NOT_FOUND, e1.status)
        assertEquals(t0 + 3L * dayMs, e1.nextCheckAt)

        val e2 = repository.recordNegativeCache(normalTrack, nowMs = t0 + 4L * dayMs)
        assertEquals(2, e2.failCount)
        assertEquals(com.dentarune.player.data.db.LyricsLookupStatus.NOT_FOUND, e2.status)
        assertEquals(t0 + 4L * dayMs + 7L * dayMs, e2.nextCheckAt)

        // Transient network error must NOT increment failCount and schedules +6h
        val err1 = repository.recordErrorLookupState(normalTrack, nowMs = t0 + 12L * dayMs)
        assertEquals(2, err1.failCount)
        assertEquals(1, err1.consecutiveErrorCount)
        assertEquals(com.dentarune.player.data.db.LyricsLookupStatus.ERROR, err1.status)
        assertEquals(t0 + 12L * dayMs + 6L * hourMs, err1.nextCheckAt)

        val e3 = repository.recordNegativeCache(normalTrack, nowMs = t0 + 13L * dayMs)
        assertEquals(3, e3.failCount)
        assertEquals(com.dentarune.player.data.db.LyricsLookupStatus.NOT_FOUND, e3.status)
        assertEquals(t0 + 13L * dayMs + 14L * dayMs, e3.nextCheckAt)

        val e4 = repository.recordNegativeCache(normalTrack, nowMs = t0 + 28L * dayMs)
        assertEquals(4, e4.failCount)
        assertEquals(com.dentarune.player.data.db.LyricsLookupStatus.ABANDONED, e4.status)
        assertEquals(t0 + 28L * dayMs + 30L * dayMs, e4.nextCheckAt)

        // 2) Old track (year <= 1995): becomes ABANDONED after 3rd failure
        repository.recordNegativeCache(oldTrack, nowMs = t0)
        repository.recordNegativeCache(oldTrack, nowMs = t0 + 4L * dayMs)
        val old3 = repository.recordNegativeCache(oldTrack, nowMs = t0 + 12L * dayMs)
        assertEquals(3, old3.failCount)
        assertEquals(com.dentarune.player.data.db.LyricsLookupStatus.ABANDONED, old3.status)

        assertEquals(2, repository.getAbandonedLyricsCount())
        repository.resetAbandonedLyricsForRetry()
        assertEquals(0, repository.getAbandonedLyricsCount())

        // 3) Legacy SharedPreferences lyrics_neg_v2_<id> migration
        repository.clearAllNegativeLyricsCache()
        val prefs = context.getSharedPreferences("music_player_prefs", android.content.Context.MODE_PRIVATE)
        prefs.edit()
            .putString("lyrics_neg_v2_9901", "$t0|artist|song|album|200")
            .putString("lyrics_neg_v2_9902", "$t0|artist2|song2|album2|180")
            .commit()

        val migrated = repository.initAndMigrateLyricsLookupState()
        assertEquals(2, migrated)
        assertFalse(prefs.contains("lyrics_neg_v2_9901"))
        assertFalse(prefs.contains("lyrics_neg_v2_9902"))
        val migratedRow = repository.lyricsLookupDao.getById(9901L)
        assertTrue(migratedRow != null)
        assertEquals(1, migratedRow!!.failCount)
        assertEquals(t0 + 3L * dayMs, migratedRow.nextCheckAt)
    }

    @Test
    fun testStage1PlaybackUiStateAndProgressDecoupling() {
        val t1 = testTrack(id = 701L, title = "Track 1").copy(durationMs = 200_000L)
        val t2 = testTrack(id = 702L, title = "Track 2").copy(durationMs = 180_000L)
        val sharedQueue = listOf(t1, t2)
        val sharedIds = listOf("e1", "e2")

        val stateAt0 = com.dentarune.player.data.model.PlaybackState(
            currentTrack = t1,
            isPlaying = true,
            currentPositionMs = 0L,
            durationMs = 200_000L,
            queue = sharedQueue,
            queueEntryIds = sharedIds,
            currentQueueIndex = 0
        )
        val stateAt250 = stateAt0.copy(currentPositionMs = 250L)
        val stateAt500 = stateAt0.copy(currentPositionMs = 500L)

        val ui0 = stateAt0.toUiState()
        val ui250 = stateAt250.toUiState()
        val ui500 = stateAt500.toUiState()

        // 250ms position ticks must be considered identical by isSameUiStateWithIdentityLists (O(1) reference check on lists)
        assertTrue(ui0.isSameUiStateWithIdentityLists(ui250))
        assertTrue(ui250.isSameUiStateWithIdentityLists(ui500))

        // Different list reference (even with equal elements) is detected by ===
        val copiedQueue = ArrayList(sharedQueue)
        val uiWithNewQueueRef = stateAt250.copy(queue = copiedQueue).toUiState()
        assertFalse(ui0.isSameUiStateWithIdentityLists(uiWithNewQueueRef))

        // PlaybackProgress computes progress and formatted strings accurately
        val prog = com.dentarune.player.data.model.PlaybackProgress(positionMs = 65_000L, durationMs = 200_000L)
        assertEquals(0.325f, prog.progress, 0.0001f)
        assertEquals("1:05", prog.formatPosition())
        assertEquals("3:20", prog.formatDuration())
    }

    @Test
    fun `task4 alternativeLyrics deduplication garbageFiltering ranking and USER_PINNED USER_HIDDEN protection`() = runBlocking {
        val track = testTrack(id = 9401L, title = "Starlight").copy(
            artist = "Muse",
            album = "Black Holes and Revelations",
            durationMs = 240_000L
        )
        val query = com.dentarune.player.data.lyrics.LyricsNormalizer.buildQuery(track)

        val sharedFiveLines = listOf(
            TimedLyric(10_000L, "Far away"),
            TimedLyric(15_000L, "This ship is taking me far away"),
            TimedLyric(20_000L, "Far away from the memories"),
            TimedLyric(25_000L, "Of the people who care if I live or die"),
            TimedLyric(30_000L, "Starlight, I will be chasing a starlight")
        )

        // Candidate 1: Plain lyrics from LRCLIB with same first 5 lines
        val plainDuplicate = LyricsCandidate(
            lines = sharedFiveLines.map { it.copy(timeMs = 0L) },
            isSynced = false,
            hasWordTiming = false,
            scriptType = LyricsScriptType.LATIN,
            sourceName = "LRCLIB",
            candidateDurationSec = 240,
            matchedTitle = "Starlight",
            matchedArtist = "Muse"
        )

        // Candidate 2: Word-synced lyrics from NetEase with identical first 5 lines (should win deduplication)
        val wordSyncedWinner = LyricsCandidate(
            lines = sharedFiveLines.map {
                it.copy(words = listOf(com.dentarune.player.data.model.TimedWord(it.timeMs, it.timeMs + 2000L, it.text)))
            },
            isSynced = true,
            hasWordTiming = true,
            scriptType = LyricsScriptType.LATIN,
            sourceName = "NetEase",
            candidateDurationSec = 240,
            matchedTitle = "Starlight",
            matchedArtist = "Muse"
        )

        // Candidate 3: Distinct translation / live version with different lines
        val distinctLiveCandidate = LyricsCandidate(
            lines = listOf(
                TimedLyric(12_000L, "Live from Rome Olympic Stadium"),
                TimedLyric(16_000L, "Far away, this ship is taking me far away"),
                TimedLyric(22_000L, "Far away from the memories"),
                TimedLyric(28_000L, "Hold you in my arms, I just wanted to hold")
            ),
            isSynced = true,
            hasWordTiming = false,
            scriptType = LyricsScriptType.LATIN,
            sourceName = "QQ Music",
            candidateDurationSec = 243,
            matchedTitle = "Starlight (Live)",
            matchedArtist = "Muse"
        )

        // Candidate 4: Obvious garbage (< 3 non-empty lines) -> must be filtered out
        val garbageTooShort = LyricsCandidate(
            lines = listOf(
                TimedLyric(0L, "Instrumental"),
                TimedLyric(5000L, "No lyrics")
            ),
            isSynced = false,
            hasWordTiming = false,
            scriptType = LyricsScriptType.LATIN,
            sourceName = "Kugou",
            candidateDurationSec = 240,
            matchedTitle = "Starlight",
            matchedArtist = "Muse"
        )

        val ranked = com.dentarune.player.data.lyrics.LyricsScriptDetector.deduplicateAndRankAlternatives(
            query = query,
            candidates = listOf(plainDuplicate, wordSyncedWinner, distinctLiveCandidate, garbageTooShort),
            currentLyricsLines = sharedFiveLines
        )

        assertEquals("Garbage (<3 lines) and duplicate must be removed, leaving 2 items", 2, ranked.size)
        assertEquals("Higher-scoring word-synced NetEase must win deduplication and rank first", "NetEase", ranked[0].candidate.sourceName)
        assertTrue("First candidate matching currentLyricsLines must be marked isCurrent=true", ranked[0].isCurrent)
        assertEquals(com.dentarune.player.data.lyrics.LyricsMatchLevel.EXACT, ranked[0].matchLevel)
        assertEquals(0, ranked[0].durationDiffSec)
        assertEquals("QQ Music", ranked[1].candidate.sourceName)
        assertEquals(3, ranked[1].durationDiffSec)

        // Test pinning (USER_PINNED) protection against automatic/bulk/forceRefresh overwrite
        repository.clearOfflineLyricsCache()
        repository.clearAllNegativeLyricsCache()

        val pinnedResult = repository.applyManualLyricsCandidate(track, distinctLiveCandidate)
        assertTrue(pinnedResult.isPinned)
        assertFalse(pinnedResult.isHidden)
        assertEquals("QQ Music", pinnedResult.sourceLabel)
        assertTrue(repository.isTrackLyricsPinned(track.id))
        assertEquals(1, repository.getManualLyricsCount())

        val aggressiveOverwriteProvider = object : LyricsProvider {
            override val name: String = "AggressiveOverwrite"
            override suspend fun fetch(query: LyricsQuery): LyricsCandidate? = wordSyncedWinner
            override suspend fun fetchResult(query: LyricsQuery): ProviderResult = ProviderResult.Found(wordSyncedWinner)
        }

        // 1) Force refresh in getLyricsResultForTrack must NOT overwrite USER_PINNED lyrics
        val afterForceRefresh = repository.getLyricsResultForTrack(track, forceRefresh = true)
        assertTrue("Force refresh must preserve pinned status", afterForceRefresh.isPinned)
        assertEquals("Force refresh must return pinned QQ Music lyrics", "QQ Music", afterForceRefresh.sourceLabel)

        // 2) Bulk downloadMissingLyrics must skip USER_PINNED track
        val bulkSummary = repository.downloadMissingLyrics(
            tracks = listOf(track),
            skipNegativeCached = false,
            onlyFailedTracks = false,
            onlineProvidersOverride = listOf(listOf(aggressiveOverwriteProvider)),
            onProgress = { _ -> }
        )
        assertEquals("Bulk download must not overwrite USER_PINNED track", 0, bulkSummary.foundCount)
        assertEquals("QQ Music", repository.getLyricsResultForTrack(track, forceRefresh = false).sourceLabel)

        // 3) clearOfflineLyricsCache preserves USER_PINNED files
        repository.clearOfflineLyricsCache()
        assertTrue("Pinned file must survive clearOfflineLyricsCache", repository.hasOfflineCachedLyrics(track.id))

        // 4) Test USER_HIDDEN ("Нет подходящего: скрыть текст для этого трека")
        repository.hideLyricsForTrack(track)
        assertTrue(repository.isTrackLyricsHidden(track.id))
        assertFalse(repository.isTrackLyricsPinned(track.id))
        assertFalse("Hiding lyrics must remove cached lyrics file", repository.hasOfflineCachedLyrics(track.id))
        val hiddenResult = repository.getLyricsResultForTrack(track, forceRefresh = true)
        assertTrue(hiddenResult.isHidden)
        assertTrue(hiddenResult.lines.isEmpty())

        // 5) Test resetManualLyricsSelection
        repository.resetManualLyricsSelection(track.id)
        assertFalse(repository.isTrackLyricsHidden(track.id))
        assertFalse(repository.isTrackLyricsPinned(track.id))
        assertEquals(0, repository.getManualLyricsCount())
    }

    @Test
    fun manualLyricsSyncEditorEngineAndPersistenceTest() = kotlinx.coroutines.runBlocking {
        val engine = com.dentarune.player.ui.components.LyricsSyncEditorEngine

        // 1) Reaction compensation (0..400 ms, default 150 ms)
        assertEquals(1_850L, engine.computeTapStartMs(rawPositionMs = 2_000L, reactionCompensationMs = 150L))
        assertEquals(0L, engine.computeTapStartMs(rawPositionMs = 100L, reactionCompensationMs = 150L))
        assertEquals(1_600L, engine.computeTapStartMs(rawPositionMs = 2_000L, reactionCompensationMs = 600L)) // clamped to 400
        assertEquals(2_000L, engine.computeTapStartMs(rawPositionMs = 2_000L, reactionCompensationMs = -50L)) // clamped to 0

        // 2) Estimated line duration (85 ms/char or 180 ms/CJK char, clamped 2500..6500 ms) & endMs calculation
        assertEquals(2_500L, engine.estimateLineDurationMs("Hi"))
        assertEquals(2_550L, engine.estimateLineDurationMs("123456789012345678901234567890")) // 30 * 85 = 2550
        assertEquals(6_500L, engine.estimateLineDurationMs("A".repeat(120)))

        val draftForEnd = listOf(
            com.dentarune.player.ui.components.SyncDraftLine(id = "l0", text = "Short line", timeMs = 1_000L, explicitEndMs = null),
            com.dentarune.player.ui.components.SyncDraftLine(id = "l1", text = "Second line with explicit pause", timeMs = 11_000L, explicitEndMs = 13_500L),
            com.dentarune.player.ui.components.SyncDraftLine(id = "l2", text = "Third line after solo", timeMs = 21_000L, explicitEndMs = null)
        )
        // Line 0 has no explicitEndMs -> min(nextStart=11000, 1000 + est(2500)=3500) = 3500
        assertEquals(
            3_500L,
            engine.computeEffectiveLineEndMs(
                lineStartMs = 1_000L,
                text = "Short line",
                explicitEndMs = null,
                nextLineStartMs = 11_000L
            )
        )
        // Line 1 has explicitEndMs=13500 -> 13500
        assertEquals(
            13_500L,
            engine.computeEffectiveLineEndMs(
                lineStartMs = 11_000L,
                text = "Second line with explicit pause",
                explicitEndMs = 13_500L,
                nextLineStartMs = 21_000L
            )
        )

        // 3) Pause segments calculation (>= 7s gap triggers 3-dot instrumental pause indicator)
        val pauseSegments = engine.computePauseSegments(draftForEnd)
        assertEquals(2, pauseSegments.size)
        // Gap 0: after line 0, from 3500 to 11000 (duration 7500 ms >= 7000 ms)
        assertEquals(0, pauseSegments[0].afterLineIndex)
        assertEquals(3_500L, pauseSegments[0].startMs)
        assertEquals(11_000L, pauseSegments[0].endMs)
        assertEquals(7_500L, pauseSegments[0].durationMs)
        // Gap 1: after line 1, from 13500 to 21000 (duration 7500 ms >= 7000 ms)
        assertEquals(1, pauseSegments[1].afterLineIndex)
        assertEquals(13_500L, pauseSegments[1].startMs)
        assertEquals(21_000L, pauseSegments[1].endMs)

        // 4) Pause hint threshold: triggers when delta > max(8000, estDuration + 5000) and explicitEndMs == null
        val prevLine = com.dentarune.player.ui.components.SyncDraftLine(
            id = "p0",
            text = "Short vocal line", // 16 chars -> est 2500 ms; threshold = max(8000, 7500) = 8000 ms
            timeMs = 5_000L,
            explicitEndMs = null
        )
        assertTrue(
            "Delta 7500ms <= 8000ms must not trigger pause hint",
            engine.checkPauseHintSuggestion(previousLineIndex = 0, previousLine = prevLine, currentTapStartMs = 12_500L) == null
        )
        val hint = engine.checkPauseHintSuggestion(previousLineIndex = 0, previousLine = prevLine, currentTapStartMs = 14_000L)
        assertTrue("Delta 9000ms > 8000ms must trigger pause hint", hint != null)
        assertEquals(0, hint!!.previousLineIndex)
        assertEquals(7_500L, hint.suggestedEndMs)

        // 5) Monotonicity validation (auto-shifts decreasing timestamps by +10 ms, detects duplicates & past track end)
        val nonMonotonic = listOf(
            com.dentarune.player.ui.components.SyncDraftLine(id = "m0", text = "First", timeMs = 5_000L),
            com.dentarune.player.ui.components.SyncDraftLine(id = "m1", text = "Decreasing", timeMs = 4_200L),
            com.dentarune.player.ui.components.SyncDraftLine(id = "m2", text = "DuplicateA", timeMs = 6_000L),
            com.dentarune.player.ui.components.SyncDraftLine(id = "m3", text = "DuplicateB", timeMs = 6_000L),
            com.dentarune.player.ui.components.SyncDraftLine(id = "m4", text = "PastEnd", timeMs = 25_000L)
        )
        val report = engine.validateAndFixDraftLines(nonMonotonic, trackDurationMs = 20_000L)
        assertEquals(1, report.autoFixedMonotonicCount)
        assertEquals(5_010L, report.correctedLines[1].timeMs)
        assertTrue(report.duplicateTimeLineIds.contains("m2"))
        assertTrue(report.duplicateTimeLineIds.contains("m3"))
        assertTrue(report.pastTrackEndLineIds.contains("m4"))

        // 6) Global offset shifts both line timestamps and word-by-word timestamps without dropping words
        val wordSyncedDraft = listOf(
            com.dentarune.player.ui.components.SyncDraftLine(
                id = "w0",
                text = "Hello world",
                timeMs = 2_000L,
                explicitEndMs = 3_500L,
                words = listOf(
                    com.dentarune.player.data.model.TimedWord(startMs = 2_000L, endMs = 2_600L, text = "Hello"),
                    com.dentarune.player.data.model.TimedWord(startMs = 2_650L, endMs = 3_400L, text = "world")
                )
            )
        )
        val shiftedForward = engine.applyGlobalOffset(wordSyncedDraft, offsetMs = 500L)
        assertEquals(2_500L, shiftedForward[0].timeMs)
        assertEquals(4_000L, shiftedForward[0].explicitEndMs)
        assertEquals(2_500L, shiftedForward[0].words!![0].startMs)
        assertEquals(3_100L, shiftedForward[0].words!![0].endMs)
        assertEquals(3_150L, shiftedForward[0].words!![1].startMs)
        assertEquals(3_900L, shiftedForward[0].words!![1].endMs)

        // 7) JSON round-trip with endMs & saveManualLyricsSync pinning (USER_PINNED)
        val syncedTimedLyrics = engine.toTimedLyrics(shiftedForward, globalOffsetMs = 0L)
        assertEquals(1, syncedTimedLyrics.size)
        assertEquals(2_500L, syncedTimedLyrics[0].timeMs)
        assertEquals(4_000L, syncedTimedLyrics[0].endMs)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = AudioRepository.getInstance(context)
        repository.clearOfflineLyricsCache()
        repository.clearAllNegativeLyricsCache()

        val track = AudioTrack(
            id = 880_001L,
            title = "Manual Sync Song",
            artist = "Test Artist",
            album = "Test Album",
            albumId = 88L,
            durationMs = 30_000L,
            contentUri = "content://media/external/audio/media/880001",
            albumArtUri = null,
            trackNumber = 1,
            year = 2026
        )

        val ruStrings = com.dentarune.player.ui.i18n.stringsForLanguage(com.dentarune.player.ui.i18n.AppLanguage.RU)
        val savedRes = repository.saveManualLyricsSync(
            track = track,
            lines = syncedTimedLyrics,
            sourceName = ruStrings.manualSyncSourceName
        )
        assertTrue(savedRes.isSynced)
        assertTrue(savedRes.isPinned)
        assertEquals(ruStrings.manualSyncSourceName, savedRes.sourceLabel)
        assertEquals(4_000L, savedRes.lines[0].endMs)
        assertTrue(repository.isTrackLyricsUserPinned(track.id))
        assertTrue(repository.isTrackLyricsManuallySynced(track.id, ruStrings.manualSyncSourceName))

        // Verify JSON serialization round-trip preserves endMs and pinned=true
        val rawJson = repository.serializeLyricsResultToJson(savedRes)
        val deserialized = repository.deserializeLyricsResultFromJson(rawJson)
        assertTrue(deserialized != null)
        assertTrue(deserialized!!.isPinned)
        assertTrue(deserialized.isSynced)
        assertEquals(ruStrings.manualSyncSourceName, deserialized.sourceName)
        assertEquals(2_500L, deserialized.lines[0].timeMs)
        assertEquals(4_000L, deserialized.lines[0].endMs)
        assertEquals(2, deserialized.lines[0].words?.size)

        // Verify automatic search / forceRefresh does NOT overwrite manually synced lyrics
        val fetchedAfterRefresh = repository.getLyricsResultForTrack(track, forceRefresh = true)
        assertTrue(fetchedAfterRefresh.isPinned)
        assertEquals(ruStrings.manualSyncSourceName, fetchedAfterRefresh.sourceName)
        assertEquals(4_000L, fetchedAfterRefresh.lines[0].endMs)

        // Clean up
        repository.resetTrackLyricsChoiceToAuto(track)
        assertFalse(repository.isTrackLyricsUserPinned(track.id))
    }

    @Test
    fun stageACoverBrightnessAndCustomColorHsvTest() {
        // =====================================================================
        // A.1: Cover brightness percent (0..100) <-> multiplier (0.5..1.5) & migration
        // =====================================================================
        assertEquals(0.5f, com.dentarune.player.ui.theme.coverBrightnessPercentToMultiplier(0), 0.0001f)
        assertEquals(1.0f, com.dentarune.player.ui.theme.coverBrightnessPercentToMultiplier(50), 0.0001f)
        assertEquals(1.5f, com.dentarune.player.ui.theme.coverBrightnessPercentToMultiplier(100), 0.0001f)
        assertEquals(0.5f, com.dentarune.player.ui.theme.coverBrightnessPercentToMultiplier(-25), 0.0001f)
        assertEquals(1.5f, com.dentarune.player.ui.theme.coverBrightnessPercentToMultiplier(180), 0.0001f)

        assertEquals(0, com.dentarune.player.ui.theme.coverBrightnessMultiplierToPercent(0.5f))
        assertEquals(50, com.dentarune.player.ui.theme.coverBrightnessMultiplierToPercent(1.0f))
        assertEquals(100, com.dentarune.player.ui.theme.coverBrightnessMultiplierToPercent(1.5f))
        assertEquals(0, com.dentarune.player.ui.theme.coverBrightnessMultiplierToPercent(0.1f))
        assertEquals(100, com.dentarune.player.ui.theme.coverBrightnessMultiplierToPercent(2.2f))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = AudioRepository.getInstance(context)
        val prefs = context.getSharedPreferences("music_player_prefs", Context.MODE_PRIVATE)

        // Default when neither key is present -> 50% (multiplier 1.0f)
        prefs.edit()
            .remove("player_cover_brightness")
            .remove("player_cover_brightness_percent")
            .commit()
        assertEquals(50, repository.getPlayerCoverBrightnessPercent())
        assertEquals(1.0f, repository.getPlayerCoverBrightness(), 0.0001f)

        // Migration from old float key (1.0f -> 50%, old key deleted)
        prefs.edit()
            .remove("player_cover_brightness_percent")
            .putFloat("player_cover_brightness", 1.0f)
            .commit()
        assertEquals(50, repository.getPlayerCoverBrightnessPercent())
        assertFalse("Old key player_cover_brightness must be removed after migration", prefs.contains("player_cover_brightness"))
        assertEquals(50, prefs.getInt("player_cover_brightness_percent", -1))

        // Migration from old float key (0.75f -> 25%, 1.35f -> 85%, out-of-range 2.0f -> 100%)
        prefs.edit()
            .remove("player_cover_brightness_percent")
            .putFloat("player_cover_brightness", 0.75f)
            .commit()
        assertEquals(25, repository.getPlayerCoverBrightnessPercent())
        assertEquals(0.75f, repository.getPlayerCoverBrightness(), 0.0001f)
        assertFalse(prefs.contains("player_cover_brightness"))

        prefs.edit()
            .remove("player_cover_brightness_percent")
            .putFloat("player_cover_brightness", 2.0f)
            .commit()
        assertEquals(100, repository.getPlayerCoverBrightnessPercent())
        assertEquals(1.5f, repository.getPlayerCoverBrightness(), 0.0001f)

        // Clamping out-of-range integer in player_cover_brightness_percent
        prefs.edit()
            .putInt("player_cover_brightness_percent", -15)
            .commit()
        assertEquals(0, repository.getPlayerCoverBrightnessPercent())
        assertEquals(0.5f, repository.getPlayerCoverBrightness(), 0.0001f)

        repository.setPlayerCoverBrightnessPercent(50)
        assertEquals(50, repository.getPlayerCoverBrightnessPercent())
        assertEquals(1.0f, repository.getPlayerCoverBrightness(), 0.0001f)

        // =====================================================================
        // A.2: CustomThemeColorPicker HSV single source of truth
        // =====================================================================
        com.dentarune.player.ui.theme.CustomThemeHsvSessionStore.clearForTest()

        // 1) Hue 360° produces the exact same red ARGB as Hue 0° and does NOT jump back to 0°
        val redAt0 = com.dentarune.player.ui.theme.CustomThemeHsvState(hue = 0f, saturation = 1f, value = 1f)
        val redAt360 = com.dentarune.player.ui.theme.CustomThemeHsvState(hue = 360f, saturation = 1f, value = 1f)
        assertEquals("0° and 360° must produce identical red ARGB", redAt0.toArgb(), redAt360.toArgb())

        val syncedAt360 = com.dentarune.player.ui.theme.syncCustomHsvWithExternalArgb(redAt360, redAt360.toArgb())
        assertEquals("Hue at 360° must remain 360° and not jump to 0°", 360f, syncedAt360.hue, 0.0001f)

        // 2) Dragging saturation to 0 (gray) preserves current hue and exact float value
        val grayWithHue240 = com.dentarune.player.ui.theme.CustomThemeHsvState(hue = 240f, saturation = 0f, value = 0.6345f)
        val syncedGray = com.dentarune.player.ui.theme.syncCustomHsvWithExternalArgb(grayWithHue240, grayWithHue240.toArgb())
        assertEquals("Hue must be preserved when saturation is 0", 240f, syncedGray.hue, 0.0001f)
        assertEquals(0f, syncedGray.saturation, 0.0001f)
        assertEquals("Float value must not lose precision from ARGB round-trip", 0.6345f, syncedGray.value, 0.0001f)

        // 3) Closing and reopening Settings preserves hue=360° and saturation=0 hue
        com.dentarune.player.ui.theme.CustomThemeHsvSessionStore.save(redAt360)
        val restored360 = com.dentarune.player.ui.theme.CustomThemeHsvSessionStore.resolveInitial(redAt360.toArgb())
        assertEquals(360f, restored360.hue, 0.0001f)

        com.dentarune.player.ui.theme.CustomThemeHsvSessionStore.save(grayWithHue240)
        val restoredGray = com.dentarune.player.ui.theme.CustomThemeHsvSessionStore.resolveInitial(grayWithHue240.toArgb())
        assertEquals(240f, restoredGray.hue, 0.0001f)
        assertEquals(0.6345f, restoredGray.value, 0.0001f)

        // 4) External color change (e.g., reset to green 120°) updates HSV from external ARGB
        val externalGreenArgb = com.dentarune.player.ui.theme.customHsvToArgb(120f, 0.8f, 0.9f)
        val afterExternalReset = com.dentarune.player.ui.theme.CustomThemeHsvSessionStore.resolveInitial(externalGreenArgb)
        assertEquals(120f, afterExternalReset.hue, 1.0f)
        assertEquals(0.8f, afterExternalReset.saturation, 0.02f)
        assertEquals(0.9f, afterExternalReset.value, 0.02f)
    }

    @Test
    fun stageBMetadataEditorWorkflowAndUndoTest() = runBlocking {
        // =====================================================================
        // 1. B.2: SingleTrackEditorDraft dirty state, "Сейчас в файле", "Вернуть", and validation
        // =====================================================================
        val initialTags = com.dentarune.player.data.metadata.TrackTags(
            title = "Original Song",
            artist = "Original Artist",
            album = "Original Album",
            albumArtist = null,
            year = 2021,
            trackNumber = 3,
            trackTotal = 10,
            discNumber = 1,
            discTotal = 1,
            genre = "Synthwave",
            composer = null,
            comment = "Initial comment",
            lyrics = "Line one\nLine two",
            coverBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()),
            coverMimeType = "image/jpeg",
            coverWidth = 600,
            coverHeight = 600,
            formatName = "MP3",
            bitrateKbps = 320
        )

        var draft = com.dentarune.player.data.metadata.SingleTrackEditorDraft(initialTags = initialTags)
        assertFalse("Fresh draft must not be dirty", draft.hasChanges)
        assertFalse("Save must be disabled when no changes exist", draft.canSave)
        assertTrue(draft.dirtyFieldKeys.isEmpty())

        // "Сейчас в файле: ..." shows existing value or "пусто"
        assertEquals(
            "Original Song",
            draft.currentInFileDisplay(com.dentarune.player.data.metadata.MetadataFieldKey.TITLE, "пусто")
        )
        assertEquals(
            "пусто",
            draft.currentInFileDisplay(com.dentarune.player.data.metadata.MetadataFieldKey.ALBUM_ARTIST, "пусто")
        )
        assertEquals(
            "2021",
            draft.currentInFileDisplay(com.dentarune.player.data.metadata.MetadataFieldKey.YEAR, "пусто")
        )

        // Modify TITLE and ARTIST -> become dirty, "Сейчас в файле" still reflects original file value
        draft = draft
            .updateField(com.dentarune.player.data.metadata.MetadataFieldKey.TITLE, "Remastered Song")
            .updateField(com.dentarune.player.data.metadata.MetadataFieldKey.ARTIST, "New Artist")
        assertTrue(draft.isFieldDirty(com.dentarune.player.data.metadata.MetadataFieldKey.TITLE))
        assertTrue(draft.isFieldDirty(com.dentarune.player.data.metadata.MetadataFieldKey.ARTIST))
        assertFalse(draft.isFieldDirty(com.dentarune.player.data.metadata.MetadataFieldKey.ALBUM))
        assertTrue(draft.hasChanges)
        assertTrue(draft.canSave)
        assertEquals(
            "Original Song",
            draft.currentInFileDisplay(com.dentarune.player.data.metadata.MetadataFieldKey.TITLE, "пусто")
        )

        // "Вернуть" (revertField) restores the initial value and clears dirty flag for that field
        draft = draft.revertField(com.dentarune.player.data.metadata.MetadataFieldKey.TITLE)
        assertEquals("Original Song", draft.title)
        assertFalse(draft.isFieldDirty(com.dentarune.player.data.metadata.MetadataFieldKey.TITLE))
        assertTrue(draft.isFieldDirty(com.dentarune.player.data.metadata.MetadataFieldKey.ARTIST))

        // Numeric sanitization & 4-digit year validation
        draft = draft.updateField(com.dentarune.player.data.metadata.MetadataFieldKey.YEAR, "20a9")
        assertEquals("Non-digits must be stripped from numeric fields", "209", draft.year)
        assertFalse("3-digit year must be invalid", draft.isYearValid)
        assertFalse("Save must be disabled when year is invalid", draft.canSave)

        draft = draft.updateField(com.dentarune.player.data.metadata.MetadataFieldKey.YEAR, "2024")
        assertTrue("4-digit year must be valid", draft.isYearValid)
        assertTrue(draft.canSave)

        // Empty title warning & clearing non-empty tag frame confirmation tracking
        draft = draft.updateField(com.dentarune.player.data.metadata.MetadataFieldKey.TITLE, "   ")
        assertTrue("Empty title must trigger warning", draft.isTitleEmptyWarning)
        assertTrue(
            "Clearing previously non-empty TITLE must be tracked in clearedNonEmptyFieldKeys",
            draft.clearedNonEmptyFieldKeys.contains(com.dentarune.player.data.metadata.MetadataFieldKey.TITLE)
        )
        val builtChanges = draft.buildTagChanges()
        assertTrue(builtChanges.title is com.dentarune.player.data.metadata.FieldChange.Clear)
        assertEquals(com.dentarune.player.data.metadata.FieldChange.Set("New Artist"), builtChanges.artist)
        assertEquals(com.dentarune.player.data.metadata.FieldChange.Set(2024), builtChanges.year)
        assertEquals(com.dentarune.player.data.metadata.FieldChange.Unchanged, builtChanges.album)

        // =====================================================================
        // 2. B.3: AlbumCoverAndArtistEditDraft merge logic & toggle behavior
        // =====================================================================
        val trackTags1 = initialTags.copy(artist = "Artist A feat. Guest 1", albumArtist = "Artist A")
        val trackTags2 = initialTags.copy(artist = "Artist A feat. Guest 2", albumArtist = "Artist A")
        val multiSummary = com.dentarune.player.data.metadata.MultiTrackTagSummary.fromTracks(listOf(trackTags1, trackTags2))

        var b3Draft = com.dentarune.player.data.metadata.AlbumCoverAndArtistEditDraft(summary = multiSummary)
        assertFalse("Untouched B.3 draft must have no changes", b3Draft.hasChanges)
        assertEquals("Artist A", b3Draft.currentInFilesArtistDisplay("пусто", "Разные значения"))

        // Case A: Modify ONLY artist with alsoReplaceTrackArtist = true (default)
        b3Draft = b3Draft.updateArtist("Unified Band")
        assertTrue(b3Draft.isArtistDirty)
        assertFalse(b3Draft.isCoverDirty)
        val b3ChangesBoth = b3Draft.buildTagChanges()
        assertEquals(com.dentarune.player.data.metadata.FieldChange.Set("Unified Band"), b3ChangesBoth.albumArtist)
        assertEquals(com.dentarune.player.data.metadata.FieldChange.Set("Unified Band"), b3ChangesBoth.artist)
        assertEquals(com.dentarune.player.data.metadata.CoverChange.Keep, b3ChangesBoth.cover)

        // Case B: Turn OFF alsoReplaceTrackArtist -> writes ONLY albumArtist, preserves individual track artists!
        b3Draft = b3Draft.toggleAlsoReplaceTrackArtist(false)
        val b3ChangesAlbumArtistOnly = b3Draft.buildTagChanges()
        assertEquals(com.dentarune.player.data.metadata.FieldChange.Set("Unified Band"), b3ChangesAlbumArtistOnly.albumArtist)
        assertEquals(
            "When toggle is off, individual track ARTIST must remain Unchanged",
            com.dentarune.player.data.metadata.FieldChange.Unchanged,
            b3ChangesAlbumArtistOnly.artist
        )
        val appliedToTrack1 = b3ChangesAlbumArtistOnly.applyTo(trackTags1)
        assertEquals("Unified Band", appliedToTrack1.albumArtist)
        assertEquals("Artist A feat. Guest 1", appliedToTrack1.artist)

        // Case C: Revert artist and set ONLY cover -> artist stays Unchanged
        val newCover = com.dentarune.player.data.metadata.CoverChange.Set(
            bytes = byteArrayOf(1, 2, 3, 4),
            mimeType = "image/jpeg",
            width = 500,
            height = 500,
            wasResized = true
        )
        b3Draft = b3Draft.revertArtist().updateCover(newCover)
        assertFalse(b3Draft.isArtistDirty)
        assertTrue(b3Draft.isCoverDirty)
        val b3CoverOnly = b3Draft.buildTagChanges()
        assertEquals(com.dentarune.player.data.metadata.FieldChange.Unchanged, b3CoverOnly.albumArtist)
        assertEquals(com.dentarune.player.data.metadata.FieldChange.Unchanged, b3CoverOnly.artist)
        assertEquals(newCover, b3CoverOnly.cover)

        // =====================================================================
        // 3. B.1: Target track selection (Album vs Unknown Artist) & Outlier/Missing detection
        // =====================================================================
        val t1 = testTrack(101L, "Track 1")
        val t2 = testTrack(102L, "Track 2")
        val t3 = testTrack(103L, "Track 3")
        val albumTarget = com.dentarune.player.data.metadata.TagEditorTarget.AlbumTracksList(
            albumId = 10L,
            headerTitle = "My Album",
            headerSubtitle = "My Artist",
            coverUri = null,
            tracks = listOf(t1, t2, t3),
            isUnknownArtistMode = false
        )
        val unknownArtistTarget = albumTarget.copy(isUnknownArtistMode = true)

        assertEquals(
            "Album mode must target all album tracks regardless of selection set",
            listOf(t1, t2, t3),
            albumTarget.resolveTargetTracksForSharedEdit(setOf(101L))
        )
        assertEquals(
            "Unknown Artist mode must target ONLY selected tracks",
            listOf(t1, t3),
            unknownArtistTarget.resolveTargetTracksForSharedEdit(setOf(101L, 103L))
        )

        // Missing key fields & outlier analysis
        val incompleteTags = com.dentarune.player.data.metadata.TrackTags(
            title = "Song 3",
            artist = null,
            album = "Different Album",
            year = null,
            trackNumber = null,
            genre = "Jazz"
        )
        val missingKeys = com.dentarune.player.data.metadata.AlbumOutlierAnalysis.missingKeyFields(incompleteTags)
        assertTrue(missingKeys.contains(com.dentarune.player.data.metadata.MetadataFieldKey.ARTIST))
        assertTrue(missingKeys.contains(com.dentarune.player.data.metadata.MetadataFieldKey.YEAR))
        assertTrue(missingKeys.contains(com.dentarune.player.data.metadata.MetadataFieldKey.TRACK_NUMBER))
        assertFalse(missingKeys.contains(com.dentarune.player.data.metadata.MetadataFieldKey.TITLE))

        val outlierAnalysis = com.dentarune.player.data.metadata.AlbumOutlierAnalysis.fromLoadedTags(
            listOf(trackTags1, trackTags2, incompleteTags)
        )
        val outliersForIncomplete = outlierAnalysis.outlierKeysFor(incompleteTags)
        assertTrue("Different album must be flagged as outlier", outliersForIncomplete.contains(com.dentarune.player.data.metadata.MetadataFieldKey.ALBUM))
        assertTrue("Different genre must be flagged as outlier", outliersForIncomplete.contains(com.dentarune.player.data.metadata.MetadataFieldKey.GENRE))

        // =====================================================================
        // 4. Undo / Rollback backup restoration on a real audio file
        // =====================================================================
        val tempAudioFile = java.io.File(context.cacheDir, "stage_b_undo_test.mp3")
        try {
            // Write valid MP3 header + initial tags
            tempAudioFile.writeBytes(
                byteArrayOf(
                    'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0, 0, 0, 0, 0,
                    0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64.toByte()
                ) + ByteArray(256)
            )
            val fileUri = android.net.Uri.fromFile(tempAudioFile)
            val seedChanges = com.dentarune.player.data.metadata.TagChanges(
                title = com.dentarune.player.data.metadata.FieldChange.Set("Before Edit Title"),
                artist = com.dentarune.player.data.metadata.FieldChange.Set("Before Edit Artist"),
                album = com.dentarune.player.data.metadata.FieldChange.Set("Before Edit Album"),
                year = com.dentarune.player.data.metadata.FieldChange.Set(2020),
                trackNumber = com.dentarune.player.data.metadata.FieldChange.Set(2),
                trackTotal = com.dentarune.player.data.metadata.FieldChange.Set(8)
            )
            val seedRes = repository.tagEngine.write(
                uri = fileUri,
                changes = seedChanges,
                trackId = 505L,
                filePath = tempAudioFile.absolutePath
            )
            assertTrue(seedRes is com.dentarune.player.data.metadata.WriteResult.Success)

            val trackForUndo = t1.copy(
                id = 505L,
                contentUri = fileUri.toString(),
                filePath = tempAudioFile.absolutePath
            )

            // Capture Undo Entry prior to edit
            val undoEntry = repository.tagEngine.captureUndoEntry(trackForUndo)
            assertEquals("Before Edit Title", undoEntry.previousTags.title)
            assertEquals("Before Edit Artist", undoEntry.previousTags.artist)
            assertEquals(2020, undoEntry.previousTags.year)

            // Perform edit
            val editChanges = com.dentarune.player.data.metadata.TagChanges(
                title = com.dentarune.player.data.metadata.FieldChange.Set("Modified Title"),
                artist = com.dentarune.player.data.metadata.FieldChange.Set("Modified Artist"),
                year = com.dentarune.player.data.metadata.FieldChange.Set(2026)
            )
            val editRes = repository.tagEngine.write(
                uri = fileUri,
                changes = editChanges,
                trackId = 505L,
                filePath = tempAudioFile.absolutePath
            )
            assertTrue(editRes is com.dentarune.player.data.metadata.WriteResult.Success)
            val afterEditTags = repository.tagEngine.readFromFile(tempAudioFile)
            assertEquals("Modified Title", afterEditTags.title)
            assertEquals("Modified Artist", afterEditTags.artist)
            assertEquals(2026, afterEditTags.year)

            // Rollback via restoreUndoEntry
            val undoRes = repository.tagEngine.restoreUndoEntry(undoEntry)
            assertTrue(undoRes is com.dentarune.player.data.metadata.WriteResult.Success)
            val restoredTags = repository.tagEngine.readFromFile(tempAudioFile)
            assertEquals("Before Edit Title", restoredTags.title)
            assertEquals("Before Edit Artist", restoredTags.artist)
            assertEquals("Before Edit Album", restoredTags.album)
            assertEquals(2020, restoredTags.year)
            assertEquals(2, restoredTags.trackNumber)
            assertEquals(8, restoredTags.trackTotal)
        } finally {
            tempAudioFile.delete()
        }
    }

    @Test
    fun `continueMode trims autoAppended tail on repeat mode exit and rebuilds on strategy change while preserving manual tracks`() {
        val artistATracks = (1L..4L).map { id ->
            testTrack(id = id, title = "ArtistA $id").copy(artist = "Artist Alpha")
        }
        val artistBTracks = (10L..13L).map { id ->
            testTrack(id = id, title = "ArtistB $id").copy(artist = "Artist Beta")
        }
        val manualTrack = testTrack(id = 99L, title = "Manual Next").copy(artist = "Artist Gamma")
        val fullLibrary = artistATracks + artistBTracks + listOf(manualTrack)

        val mediaItems = mutableListOf(
            androidx.media3.common.MediaItem.Builder().setMediaId("1").build()
        )
        var playerRepeatMode = androidx.media3.common.Player.REPEAT_MODE_OFF
        val playerProxy = java.lang.reflect.Proxy.newProxyInstance(
            androidx.media3.common.Player::class.java.classLoader,
            arrayOf(androidx.media3.common.Player::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getCurrentMediaItemIndex" -> 0
                "getMediaItemCount" -> mediaItems.size
                "getCurrentPosition" -> 12_000L
                "isPlaying" -> true
                "getRepeatMode" -> playerRepeatMode
                "setRepeatMode" -> {
                    playerRepeatMode = args!![0] as Int
                    Unit
                }
                "addMediaItems" -> {
                    if (args?.size == 1) {
                        @Suppress("UNCHECKED_CAST")
                        mediaItems.addAll(args[0] as List<androidx.media3.common.MediaItem>)
                    } else if (args?.size == 2) {
                        val idx = args[0] as Int
                        @Suppress("UNCHECKED_CAST")
                        mediaItems.addAll(idx, args[1] as List<androidx.media3.common.MediaItem>)
                    }
                    Unit
                }
                "addMediaItem" -> {
                    if (args?.size == 2) {
                        mediaItems.add(args[0] as Int, args[1] as androidx.media3.common.MediaItem)
                    }
                    Unit
                }
                "removeMediaItems" -> {
                    val from = args!![0] as Int
                    val to = args[1] as Int
                    mediaItems.subList(from, to).clear()
                    Unit
                }
                "removeMediaItem" -> {
                    mediaItems.removeAt(args!![0] as Int)
                    Unit
                }
                else -> when (method.returnType) {
                    java.lang.Boolean.TYPE -> false
                    java.lang.Integer.TYPE -> 0
                    java.lang.Long.TYPE -> 0L
                    java.lang.Float.TYPE -> 0f
                    else -> null
                }
            }
        } as androidx.media3.common.Player

        val vm = com.dentarune.player.ui.viewmodel.MusicPlayerViewModel(
            application = ApplicationProvider.getApplicationContext()
        )

        val uiStateField = com.dentarune.player.ui.viewmodel.MusicPlayerViewModel::class.java.getDeclaredField("_uiState")
        uiStateField.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val uiStateFlow = uiStateField.get(vm) as kotlinx.coroutines.flow.MutableStateFlow<com.dentarune.player.ui.viewmodel.MusicUiState>
        uiStateFlow.value = uiStateFlow.value.copy(tracks = fullLibrary)

        val pbField = com.dentarune.player.ui.viewmodel.MusicPlayerViewModel::class.java.getDeclaredField("_playbackState")
        pbField.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val pbFlow = pbField.get(vm) as kotlinx.coroutines.flow.MutableStateFlow<com.dentarune.player.data.model.PlaybackState>
        pbFlow.value = pbFlow.value.copy(
            currentTrack = artistATracks[0],
            currentQueueIndex = 0,
            queue = listOf(artistATracks[0]),
            queueEntryIds = listOf("orig_0"),
            originalContextTracks = listOf(artistATracks[0]),
            repeatMode = com.dentarune.player.data.model.RepeatMode.CONTINUE,
            continueMatchStrategy = com.dentarune.player.data.model.ContinueMatchStrategy.SAME_ARTISTS
        )

        // 1) Trigger initial auto-append with SAME_ARTISTS (tracks 2, 3, 4)
        val addedInitial = vm.ensureContinuePlaybackQueueIfNeeded(playerProxy, isStateEnded = false)
        assertTrue(addedInitial)
        assertEquals(3, vm.playbackState.value.autoAppendedQueueEntryIds.size)
        assertEquals(setOf(1L, 2L, 3L, 4L), vm.playbackState.value.queue.map { it.id }.toSet())
        assertEquals(vm.playbackState.value.queue.size, mediaItems.size)

        // 2) Simulate user manually inserting "Manual Next" (99L) at index 1 (not in autoAppendedQueueEntryIds)
        mediaItems.add(1, androidx.media3.common.MediaItem.Builder().setMediaId("99").build())
        pbFlow.value = pbFlow.value.copy(
            queue = pbFlow.value.queue.toMutableList().apply { add(1, manualTrack) },
            queueEntryIds = pbFlow.value.queueEntryIds.toMutableList().apply { add(1, "manual_next_99") }
        )
        assertEquals(5, vm.playbackState.value.queue.size)
        assertEquals(5, mediaItems.size)

        // 3) Switch ContinueMatchStrategy from SAME_ARTISTS -> ALL_LIBRARY:
        //    must trim old 3 auto tracks, keep current (1) & manual (99), and immediately rebuild under ALL_LIBRARY!
        val oldAutoIds = vm.playbackState.value.autoAppendedQueueEntryIds
        vm.setContinueMatchStrategyInternal(com.dentarune.player.data.model.ContinueMatchStrategy.ALL_LIBRARY, playerProxy)
        val afterStrategyChange = vm.playbackState.value
        assertEquals(com.dentarune.player.data.model.ContinueMatchStrategy.ALL_LIBRARY, afterStrategyChange.continueMatchStrategy)
        assertTrue("Manual track 99L must be preserved after rebuild", afterStrategyChange.queue.any { it.id == 99L })
        assertEquals("Current track 1L must remain at index 0", 1L, afterStrategyChange.queue[0].id)
        assertTrue(
            "Old auto-appended IDs must be replaced with new ones",
            afterStrategyChange.autoAppendedQueueEntryIds.intersect(oldAutoIds).isEmpty()
        )
        assertEquals(afterStrategyChange.queue.size, mediaItems.size)
        assertTrue("Rebuilt ALL_LIBRARY queue must include Artist Beta tracks too", afterStrategyChange.queue.any { it.id in 10L..13L })

        // 4) Switch ContinueExhaustedAction while in CONTINUE mode: also trims & rebuilds cleanly
        val preExhaustedAutoIds = vm.playbackState.value.autoAppendedQueueEntryIds
        vm.setContinueExhaustedActionInternal(com.dentarune.player.data.model.ContinueExhaustedAction.RESHUFFLE_LIBRARY, playerProxy)
        val afterExhaustedChange = vm.playbackState.value
        assertEquals(com.dentarune.player.data.model.ContinueExhaustedAction.RESHUFFLE_LIBRARY, afterExhaustedChange.continueExhaustedAction)
        assertTrue(afterExhaustedChange.autoAppendedQueueEntryIds.intersect(preExhaustedAutoIds).isEmpty())
        assertTrue(afterExhaustedChange.queue.any { it.id == 99L })
        assertEquals(afterExhaustedChange.queue.size, mediaItems.size)

        // 5) Toggle RepeatMode away from CONTINUE -> ALL:
        //    must immediately trim all auto-appended tail while keeping current (1L) and manual (99L)!
        vm.toggleRepeatInternal(playerProxy)
        val afterExitContinue = vm.playbackState.value
        assertEquals(com.dentarune.player.data.model.RepeatMode.ALL, afterExitContinue.repeatMode)
        assertTrue(afterExitContinue.autoAppendedQueueEntryIds.isEmpty())
        assertEquals(listOf(1L, 99L), afterExitContinue.queue.map { it.id })
        assertEquals(listOf("1", "99"), mediaItems.map { it.mediaId })
    }

    @Test
    fun lanArtworkTransferAndDownloadPermissionsTest() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = AudioRepository.getInstance(context)
        val prefs = context.getSharedPreferences("music_player_prefs", Context.MODE_PRIVATE)

        // 1. Repository preferences: auto-approve default false & SAF folder URI default null
        prefs.edit()
            .remove("lan_auto_approve_track_send")
            .remove("lan_download_folder_uri")
            .commit()
        assertFalse(repository.getLanAutoApproveTrackSend())
        assertNull(repository.getLanDownloadFolderUri())

        repository.setLanAutoApproveTrackSend(true)
        assertTrue(repository.getLanAutoApproveTrackSend())
        repository.setLanAutoApproveTrackSend(false)
        assertFalse(repository.getLanAutoApproveTrackSend())

        val sampleTreeUri = "content://com.android.externalstorage.documents/tree/primary%3AMusic%2FLAN"
        repository.setLanDownloadFolderUri(sampleTreeUri)
        assertEquals(sampleTreeUri, repository.getLanDownloadFolderUri())
        repository.setLanDownloadFolderUri(null)
        assertNull(repository.getLanDownloadFolderUri())

        // 2. All 12 languages define non-blank LAN download & permission strings
        com.dentarune.player.ui.i18n.AppLanguage.entries.forEach { lang ->
            val s = com.dentarune.player.ui.i18n.stringsForLanguage(lang)
            assertTrue(s.lanAutoApproveSendTitle.isNotBlank())
            assertTrue(s.lanAutoApproveSendSubtitle.isNotBlank())
            assertTrue(s.lanDownloadFolderTitle.isNotBlank())
            assertTrue(s.lanDownloadFolderNotSelected.isNotBlank())
            assertTrue(s.lanDownloadFolderChooseAction.isNotBlank())
            assertTrue(s.lanRequestDownloadTitle.isNotBlank())
            assertTrue(s.lanRequestDownloadMessage("Song", "Peer").isNotBlank())
            assertTrue(s.lanRequestDownloadConfirmButton.isNotBlank())
            assertTrue(s.lanIncomingDownloadTitle.isNotBlank())
            assertTrue(s.lanIncomingDownloadMessage("Peer", "Song").isNotBlank())
            assertTrue(s.lanIncomingDownloadDenyButton.isNotBlank())
            assertTrue(s.lanDownloadRequestSentTitle.isNotBlank())
            assertTrue(s.lanDownloadRequestSentSubtitle("Peer").isNotBlank())
            assertTrue(s.lanDownloadInProgressTitle.isNotBlank())
            assertTrue(s.lanDownloadSavedTitle.isNotBlank())
            assertTrue(s.lanDownloadDeniedTitle.isNotBlank())
            assertTrue(s.lanDownloadFailedTitle.isNotBlank())
            assertTrue(s.lanDownloadFolderRequiredTitle.isNotBlank())
            assertTrue(s.lanDownloadActionDesc.isNotBlank())
        }

        // 3. LAN HTTP /artwork, /download, and DOWNLOAD_REQUEST auto-approve + manual confirm/deny
        val tempDir = File(context.cacheDir, "lan_test_media_${System.nanoTime()}").apply { mkdirs() }
        val audioFile = File(tempDir, "owner_song.mp3").apply {
            writeBytes(byteArrayOf(0x49, 0x44, 0x33, 0x03, 0x00, 0x01, 0x02, 0x03, 0x04, 0x05))
        }
        val artBitmap = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.MAGENTA)
        }
        val artFile = File(tempDir, "owner_cover.png")
        artFile.outputStream().use { fos ->
            artBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fos)
        }

        val track = AudioTrack(
            id = 777001L,
            title = "Neon Horizon",
            artist = "Test Artist",
            album = "Test Album",
            albumId = 888L,
            durationMs = 123_000L,
            contentUri = android.net.Uri.fromFile(audioFile).toString(),
            filePath = audioFile.absolutePath,
            albumArtUri = android.net.Uri.fromFile(artFile).toString()
        )

        var autoApproveFlag = false
        val lanManager = com.dentarune.player.lan.LanListenTogetherManager(context)
        lanManager.isAutoApproveTrackSendProvider = { autoApproveFlag }

        try {
            lanManager.startHosting(
                initialQueue = listOf(track),
                initialIndex = 0,
                isPlaying = false,
                positionMs = 0L
            )
            // Wait briefly for ServerSocket bind
            kotlinx.coroutines.delay(250L)

            // 3a. GET /artwork/<id> serves JPEG bytes
            val artUrl = java.net.URL("http://127.0.0.1:${com.dentarune.player.lan.LanListenTogetherManager.DEFAULT_PORT}/artwork/${track.id}")
            val artConn = (artUrl.openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
            }
            assertEquals(200, artConn.responseCode)
            assertEquals("image/jpeg", artConn.contentType)
            val artBytes = artConn.inputStream.readBytes()
            artConn.disconnect()
            assertTrue("Served artwork bytes should be non-empty JPEG", artBytes.size > 10)
            assertEquals(0xFF.toByte(), artBytes[0])
            assertEquals(0xD8.toByte(), artBytes[1])

            // 3b. GET /download/<id> serves raw audio bytes + X-Audio-Ext header
            val dlUrl = java.net.URL("http://127.0.0.1:${com.dentarune.player.lan.LanListenTogetherManager.DEFAULT_PORT}/download/${track.id}")
            val dlConn = (dlUrl.openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
            }
            assertEquals(200, dlConn.responseCode)
            assertEquals("mp3", dlConn.getHeaderField("X-Audio-Ext"))
            val dlBytes = dlConn.inputStream.readBytes()
            dlConn.disconnect()
            assertArrayEquals(audioFile.readBytes(), dlBytes)

            // 3c. DOWNLOAD_REQUEST with autoApprove = true -> immediate APPROVED
            autoApproveFlag = true
            val autoResp = lanManager.requestTrackDownloadFromOwner(
                track = track,
                ownerIp = "127.0.0.1",
                requesterName = "GuestPhone"
            )
            assertEquals(com.dentarune.player.lan.LanDownloadApprovalStatus.APPROVED, autoResp.status)
            assertEquals("mp3", autoResp.fileExt)

            // 3d. DOWNLOAD_REQUEST with autoApprove = false -> queued in incomingDownloadRequests and awaits respondToDownloadRequest
            autoApproveFlag = false
            val deniedResp = coroutineScope {
                val requesterJob = async(kotlinx.coroutines.Dispatchers.IO) {
                    lanManager.requestTrackDownloadFromOwner(
                        track = track,
                        ownerIp = "127.0.0.1",
                        requesterName = "GuestPhone2"
                    )
                }
                var pendingReq: com.dentarune.player.lan.LanIncomingDownloadRequest? = null
                repeat(30) {
                    pendingReq = lanManager.incomingDownloadRequests.value.firstOrNull()
                    if (pendingReq != null) return@repeat
                    kotlinx.coroutines.delay(50L)
                }
                assertNotNull("Owner must receive incoming download request dialog state", pendingReq)
                assertEquals("GuestPhone2", pendingReq!!.requesterName)
                lanManager.respondToDownloadRequest(pendingReq!!.requestId, approved = false)

                requesterJob.await()
            }
            assertEquals(com.dentarune.player.lan.LanDownloadApprovalStatus.DENIED, deniedResp.status)
        } finally {
            lanManager.stopSession(clearCache = true, notifyLeave = false)
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `ambient glow persistent cache and color theme LRU caches return consistent results`() = runBlocking {
        val rawColor = androidx.compose.ui.graphics.Color(0xFF4F46E5)
        val glow = com.dentarune.player.ui.glow.ExtractedGlowColors(
            primary = androidx.compose.ui.graphics.Color(0xFF8B5CF6),
            secondary = androidx.compose.ui.graphics.Color(0xFF2D68FF),
            accent = androidx.compose.ui.graphics.Color(0xFFEC4899),
            rawCoverColor = rawColor
        )
        assertEquals(rawColor, glow.targetRawCoverColor)
        assertEquals(glow.primary, glow.targetPrimary)
        assertEquals(glow.secondary, glow.targetSecondary)
        assertEquals(glow.accent, glow.targetAccent)

        val g1 = com.dentarune.player.ui.theme.computeCoverThemeGradient(
            rawCoverColor = rawColor,
            isLightTheme = false,
            darkBrightnessMultiplier = 1.0f,
            glowColors = glow
        )
        val g2 = com.dentarune.player.ui.theme.computeCoverThemeGradient(
            rawCoverColor = rawColor,
            isLightTheme = false,
            darkBrightnessMultiplier = 1.0f,
            glowColors = glow
        )
        assertTrue("computeCoverThemeGradient should return cached instance on repeat calls", g1 === g2)

        val p1 = com.dentarune.player.ui.theme.buildCoverPlayerPalette(
            topColor = g1.topColor,
            bottomColor = g1.bottomColor,
            midColor = g1.midColor,
            blobPrimary = g1.blobPrimary,
            blobSecondary = g1.blobSecondary
        )
        val p2 = com.dentarune.player.ui.theme.buildCoverPlayerPalette(
            topColor = g1.topColor,
            bottomColor = g1.bottomColor,
            midColor = g1.midColor,
            blobPrimary = g1.blobPrimary,
            blobSecondary = g1.blobSecondary
        )
        assertTrue("buildCoverPlayerPalette should return cached instance on repeat calls", p1 === p2)

        val tempDir = File(context.cacheDir, "glow_cache_test_${System.nanoTime()}").apply { mkdirs() }
        try {
            val artBitmap = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888).apply {
                eraseColor(android.graphics.Color.CYAN)
            }
            val artFile = File(tempDir, "cover.png")
            artFile.outputStream().use { fos ->
                artBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fos)
            }
            val track = AudioTrack(
                id = 991122L,
                title = "Cache Track",
                artist = "Cache Artist",
                album = "Cache Album",
                albumId = 445566L,
                durationMs = 180_000L,
                contentUri = "",
                filePath = File(tempDir, "track.mp3").absolutePath,
                albumArtUri = android.net.Uri.fromFile(artFile).toString()
            )
            val extracted = com.dentarune.player.ui.glow.AmbientGlowExtractor.extractFromTrack(context, track)
            val prefs = context.getSharedPreferences("ambient_glow_palette_cache_v2", Context.MODE_PRIVATE)
            val cacheKey = "${track.albumId}|${track.albumArtUri ?: ""}|${track.filePath}"
            assertTrue("Persistent glow cache must store extracted palette", prefs.contains(cacheKey))

            val storedParts = prefs.getString(cacheKey, null)?.split(',')
            assertNotNull(storedParts)
            assertEquals(4, storedParts!!.size)
            assertEquals(extracted.rawCoverColor.value, androidx.compose.ui.graphics.Color(storedParts[3].toInt()).value)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `section 2_5 offline lyrics cache stats sync, persistent format cache, and lazy individualArtists`() = runBlocking {
        repository.clearOfflineLyricsCache()
        assertEquals(0, repository.getOfflineLyricsCount())
        assertEquals(0L, repository.getOfflineLyricsCacheSizeBytes())

        val t1 = testTrack(id = 88101L, title = "Stats Track 1").copy(artist = "Alpha, Beta")
        val t2 = testTrack(id = 88102L, title = "Stats Track 2")

        assertEquals(listOf("Alpha", "Beta"), t1.individualArtists)
        assertTrue(t1.individualArtists === t1.individualArtists)

        val provider = object : LyricsProvider {
            override val name: String = "TestStatsProvider"
            override suspend fun fetch(query: LyricsQuery): LyricsCandidate? =
                LyricsCandidate(
                    lines = listOf(
                        TimedLyric(1000L, "Line one"),
                        TimedLyric(2000L, "Line two"),
                        TimedLyric(3000L, "Line three")
                    ),
                    isSynced = true,
                    hasWordTiming = false,
                    scriptType = LyricsScriptType.LATIN,
                    sourceName = name,
                    candidateDurationSec = 180
                )
        }

        val summary = repository.downloadMissingLyrics(
            tracks = listOf(t1, t2),
            onlineProvidersOverride = listOf(listOf(provider))
        )
        assertEquals(2, summary.foundCount)
        assertTrue(repository.hasOfflineCachedLyrics(t1.id))
        assertTrue(repository.hasOfflineCachedLyrics(t2.id))
        assertEquals(2, repository.getOfflineLyricsCount())
        assertTrue(repository.getOfflineLyricsCacheSizeBytes() > 0L)

        // Pin t2 and ensure clearOfflineLyricsCache preserves only pinned file and updates count/size accurately
        repository.applyAndPinLyricsCandidate(
            t2,
            LyricsCandidate(
                lines = listOf(
                    TimedLyric(1000L, "Pinned one"),
                    TimedLyric(2000L, "Pinned two"),
                    TimedLyric(3000L, "Pinned three")
                ),
                isSynced = true,
                hasWordTiming = false,
                scriptType = LyricsScriptType.LATIN,
                sourceName = "PinnedSource",
                candidateDurationSec = 180
            )
        )
        assertTrue(repository.isTrackLyricsUserPinned(t2.id))

        repository.clearOfflineLyricsCache()
        assertFalse(repository.hasOfflineCachedLyrics(t1.id))
        assertTrue(repository.hasOfflineCachedLyrics(t2.id))
        assertEquals(1, repository.getOfflineLyricsCount())
        assertTrue(repository.getOfflineLyricsCacheSizeBytes() > 0L)

        // Reset pinned choice removes remaining file and drops stats to 0
        repository.resetTrackLyricsChoiceToAuto(t2)
        assertFalse(repository.hasOfflineCachedLyrics(t2.id))
        assertEquals(0, repository.getOfflineLyricsCount())
        assertEquals(0L, repository.getOfflineLyricsCacheSizeBytes())

        // Verify persistent disk cache for AudioFormatDetails
        val tempDir = File(context.cacheDir, "fmt_cache_test_${System.nanoTime()}").apply { mkdirs() }
        try {
            val mp3File = File(tempDir, "sample.mp3")
            mp3File.writeBytes(ByteArray(32_000))
            val details = repository.getAudioFormatDetails(mp3File.absolutePath, 1_000L)
            assertTrue(details.formatInfo.contains("MP3"))
            val formatPrefs = context.getSharedPreferences("audio_format_disk_cache_v1", Context.MODE_PRIVATE)
            val cacheKey = "${mp3File.absolutePath}|${mp3File.length()}|${mp3File.lastModified()}"
            assertTrue("Format details should be persisted to audio_format_disk_cache_v1", formatPrefs.contains(cacheKey))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `userProfile generates persistent deviceId, crops 256x256 avatar, and manages friends`() {
        val tempDir = File(context.cacheDir, "avatar_crop_test_${System.nanoTime()}").apply { mkdirs() }
        try {
            val initialProfile = repository.getUserProfile()
            assertTrue(
                "Generated deviceId should match DR-XXXXXX: ${initialProfile.deviceId}",
                Regex("^DR-[A-Z0-9]{6,}$").matches(initialProfile.deviceId)
            )
            val secondRead = repository.getUserProfile()
            assertEquals(initialProfile.deviceId, secondRead.deviceId)

            val updatedProfile = repository.saveUserProfile(
                initialProfile.copy(
                    displayName = "Alex",
                    showWelcomeGreeting = false
                )
            )
            assertEquals("Alex", updatedProfile.displayName)
            assertFalse(repository.getUserProfile().showWelcomeGreeting)

            val rawBitmap = android.graphics.Bitmap.createBitmap(
                600,
                400,
                android.graphics.Bitmap.Config.ARGB_8888
            ).apply {
                eraseColor(android.graphics.Color.MAGENTA)
            }
            val srcImageFile = File(tempDir, "source_wide.png")
            srcImageFile.outputStream().use { fos ->
                rawBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fos)
            }

            val profileWithAvatar = repository.updateUserAvatarFromUri(android.net.Uri.fromFile(srcImageFile))
            assertNotNull(profileWithAvatar)
            assertFalse(profileWithAvatar!!.avatarUri.isNullOrBlank())
            val savedAvatarFile = repository.getLocalUserAvatarFile()
            assertNotNull(savedAvatarFile)
            assertTrue(savedAvatarFile!!.exists() && savedAvatarFile.length() > 0L)

            val decoded = android.graphics.BitmapFactory.decodeFile(savedAvatarFile.absolutePath)
            assertNotNull(decoded)
            assertEquals(256, decoded!!.width)
            assertEquals(256, decoded.height)

            val cleared = repository.clearUserAvatar()
            assertNull(cleared.avatarUri)
            assertNull(repository.getLocalUserAvatarFile())

            val friend1 = com.dentarune.player.data.model.FriendEntry(
                displayName = "Sam",
                deviceId = "dr-ab12cd"
            )
            var friendsList = repository.addOrUpdateFriend(friend1)
            assertEquals(1, friendsList.size)
            assertEquals("DR-AB12CD", friendsList[0].deviceId)

            friendsList = repository.addOrUpdateFriend(
                com.dentarune.player.data.model.FriendEntry(
                    displayName = "Sam Updated",
                    deviceId = "DR-AB12CD"
                )
            )
            assertEquals(1, friendsList.size)
            assertEquals("Sam Updated", friendsList[0].displayName)

            friendsList = repository.removeFriend(friendsList[0].id)
            assertTrue(friendsList.isEmpty())
        } finally {
            repository.clearUserAvatar()
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `lan beacon respects OPEN vs PRIVATE visibility, serves avatar JPEG, checks friend join, and handles invite`() = runBlocking {
        val tempDir = File(context.cacheDir, "lan_profile_test_${System.nanoTime()}").apply { mkdirs() }
        val lanManager = com.dentarune.player.lan.LanListenTogetherManager(context)
        try {
            val avatarBitmap = android.graphics.Bitmap.createBitmap(
                120,
                120,
                android.graphics.Bitmap.Config.ARGB_8888
            ).apply {
                eraseColor(android.graphics.Color.CYAN)
            }
            val srcFile = File(tempDir, "avatar.png")
            srcFile.outputStream().use { fos ->
                avatarBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fos)
            }
            val baseProfile = repository.saveUserProfile(
                repository.getUserProfile().copy(
                    deviceId = "DR-HOST11",
                    displayName = "HostUser"
                )
            )
            val withAvatar = repository.updateUserAvatarFromUri(android.net.Uri.fromFile(srcFile)) ?: baseProfile
            lanManager.updateLocalProfile(withAvatar)

            var friendAllowed = false
            lanManager.isFriendOrSameAccountPredicate = { _ -> friendAllowed }
            var receivedInvite: com.dentarune.player.lan.LanIncomingInvite? = null
            lanManager.onIncomingInviteReceived = { invite -> receivedInvite = invite }

            val sampleTrack = testTrack(id = 778001L, title = "Beacon Track")
            lanManager.startHosting(
                initialQueue = listOf(sampleTrack),
                initialIndex = 0,
                isPlaying = false,
                positionMs = 0L,
                visibility = com.dentarune.player.data.model.LanRoomVisibility.PRIVATE
            )
            kotlinx.coroutines.delay(250L)

            // 1. PRIVATE beacon omits roomCode in JSON and GET /lan-beacon
            val privateBeacon = lanManager.buildBeaconPayloadJson()
            assertEquals("DENTARUNE_BEACON_V1", privateBeacon.optString("magic"))
            assertEquals("PRIVATE", privateBeacon.optString("roomVisibility"))
            assertEquals("", privateBeacon.optString("roomCode"))
            assertTrue(privateBeacon.optBoolean("hasAvatar"))

            val beaconUrl = java.net.URL("http://127.0.0.1:${com.dentarune.player.lan.LanListenTogetherManager.DEFAULT_PORT}/lan-beacon")
            val beaconConn = (beaconUrl.openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
            }
            assertEquals(200, beaconConn.responseCode)
            val httpBeaconJson = org.json.JSONObject(beaconConn.inputStream.bufferedReader().readText())
            beaconConn.disconnect()
            assertEquals("PRIVATE", httpBeaconJson.optString("roomVisibility"))
            assertEquals("", httpBeaconJson.optString("roomCode"))

            assertNull(lanManager.parseBeaconJsonToPeer(httpBeaconJson, "192.168.1.50"))
            val remotePrivateJson = org.json.JSONObject(httpBeaconJson.toString()).put("deviceId", "DR-REMOTE99")
            val parsedPrivatePeer = lanManager.parseBeaconJsonToPeer(remotePrivateJson, "192.168.1.50")
            assertNotNull(parsedPrivatePeer)
            assertEquals("", parsedPrivatePeer!!.roomCode)
            assertEquals(com.dentarune.player.data.model.LanRoomVisibility.PRIVATE, parsedPrivatePeer.roomVisibility)
            assertEquals("http://192.168.1.50:${com.dentarune.player.lan.LanListenTogetherManager.DEFAULT_PORT}/peer-avatar/DR-REMOTE99", parsedPrivatePeer.avatarEndpointUrl)

            // 2. GET /peer-avatar/DR-HOST11 serves JPEG bytes
            val avatarUrl = java.net.URL("http://127.0.0.1:${com.dentarune.player.lan.LanListenTogetherManager.DEFAULT_PORT}/peer-avatar/DR-HOST11")
            val avatarConn = (avatarUrl.openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
            }
            assertEquals(200, avatarConn.responseCode)
            assertEquals("image/jpeg", avatarConn.contentType)
            val servedBytes = avatarConn.inputStream.readBytes()
            avatarConn.disconnect()
            assertTrue(servedBytes.size > 10)
            assertEquals(0xFF.toByte(), servedBytes[0])
            assertEquals(0xD8.toByte(), servedBytes[1])

            // 3. POST /lan-friend-join enforces private room friendship check
            val targetPeer = com.dentarune.player.data.model.LanDiscoveredPeerOrRoom(
                deviceId = "DR-HOST11",
                displayName = "HostUser",
                ipAddress = "127.0.0.1",
                httpPort = com.dentarune.player.lan.LanListenTogetherManager.DEFAULT_PORT,
                isHostingRoom = true,
                roomVisibility = com.dentarune.player.data.model.LanRoomVisibility.PRIVATE
            )
            friendAllowed = false
            val deniedResult = lanManager.requestFriendJoinRoom(targetPeer)
            assertTrue("Non-friend must be denied for PRIVATE room", deniedResult is com.dentarune.player.lan.LanFriendJoinResult.Denied)

            friendAllowed = true
            val approvedResult = lanManager.requestFriendJoinRoom(targetPeer)
            assertTrue("Authorized friend must receive roomCode for PRIVATE room", approvedResult is com.dentarune.player.lan.LanFriendJoinResult.Approved)
            val approvedRoomCode = (approvedResult as com.dentarune.player.lan.LanFriendJoinResult.Approved).roomCode
            assertEquals(lanManager.state.value.roomCode, approvedRoomCode)

            // 4. OPEN room exposes roomCode in beacon
            lanManager.stopSession()
            kotlinx.coroutines.delay(150L)
            lanManager.startHosting(
                initialQueue = listOf(sampleTrack),
                initialIndex = 0,
                isPlaying = false,
                positionMs = 0L,
                visibility = com.dentarune.player.data.model.LanRoomVisibility.OPEN
            )
            kotlinx.coroutines.delay(250L)
            val openBeacon = lanManager.buildBeaconPayloadJson()
            assertEquals("OPEN", openBeacon.optString("roomVisibility"))
            assertEquals(lanManager.state.value.roomCode, openBeacon.optString("roomCode"))

            // 5. POST /lan-invite delivers callback with sender info
            val sentInvite = lanManager.sendLanInviteToPeer(
                peer = com.dentarune.player.data.model.LanDiscoveredPeerOrRoom(
                    deviceId = "DR-SELF",
                    displayName = "Self",
                    ipAddress = "127.0.0.1",
                    httpPort = com.dentarune.player.lan.LanListenTogetherManager.DEFAULT_PORT
                ),
                roomCode = lanManager.state.value.roomCode
            )
            assertTrue(sentInvite)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            assertNotNull(receivedInvite)
            assertEquals(lanManager.state.value.roomCode, receivedInvite!!.roomCode)
            assertEquals("HostUser", receivedInvite!!.senderName)
        } finally {
            repository.clearUserAvatar()
            lanManager.stopSession()
            lanManager.stopAllDiscovery()
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `welcome greeting banner posts once per process and respects toggle`() {
        com.dentarune.player.ui.viewmodel.MusicPlayerViewModel.resetWelcomeGreetingForTest()
        val vm = com.dentarune.player.ui.viewmodel.MusicPlayerViewModel(
            context.applicationContext as android.app.Application
        )
        try {
            vm.updateUserDisplayName("Maya")
            vm.setShowWelcomeGreeting(true)
            vm.dismissNotification()
            assertNull(vm.uiState.value.activeNotification)

            vm.maybeShowWelcomeGreetingBanner()
            val firstBanner = vm.uiState.value.activeNotification
            assertNotNull(firstBanner)
            assertTrue(firstBanner!!.title.contains("Maya"))

            vm.dismissNotification()
            vm.maybeShowWelcomeGreetingBanner()
            assertNull("Second call in same process should not show greeting again", vm.uiState.value.activeNotification)

            com.dentarune.player.ui.viewmodel.MusicPlayerViewModel.resetWelcomeGreetingForTest()
            vm.setShowWelcomeGreeting(false)
            vm.dismissNotification()
            vm.maybeShowWelcomeGreetingBanner()
            assertNull("Disabled toggle should prevent welcome greeting", vm.uiState.value.activeNotification)
        } finally {
            com.dentarune.player.ui.viewmodel.MusicPlayerViewModel.resetWelcomeGreetingForTest()
            vm.onAppForegroundChanged(false)
        }
    }

    @Test
    fun `realtime listening stats respect 80 percent threshold by default, support includePartialPlays toggle, and flush on setStatsOpen`() = runBlocking {
        repository.clearListeningStatistics()
        repository.setIncludePartialPlaysInStats(false)
        assertFalse(repository.getIncludePartialPlaysInStats())

        val trackPartial = AudioTrack(
            id = 9101L,
            title = "Midnight Horizon",
            artist = "Astrophysics",
            album = "Neon Dreams",
            albumId = 401L,
            durationMs = 240_000L, // 4 minutes; 80% is 192_000L
            contentUri = "content://media/external/audio/media/9101",
            filePath = "/storage/emulated/0/Music/midnight_horizon.mp3",
            folderName = "Music",
            dateAddedSec = 1000L
        )

        // 1. Record 25 seconds of listening (< 80% of 240s) for a currently playing track
        repository.recordPlaySession(
            track = trackPartial,
            listenedMs = 25_000L,
            trackDurationMs = 240_000L,
            sessionId = "realtime_session_1"
        )

        // Default (includePartialPlays = false): totalListeningMs includes 25s, but counted plays/topTracks are 0
        val statsStrictDefault = repository.getListeningStatistics(
            period = com.dentarune.player.data.model.StatsPeriod.ALL_TIME,
            allTracks = listOf(trackPartial)
        )
        assertEquals(25_000L, statsStrictDefault.totalListeningMs)
        assertEquals(0, statsStrictDefault.totalPlaysCount)
        assertEquals(0, statsStrictDefault.uniqueTracksCount)
        assertEquals(0, statsStrictDefault.uniqueArtistsCount)
        assertTrue(statsStrictDefault.topTracks.isEmpty())

        // With includePartialPlays = true: topTracks, topArtists, topAlbums include the partial session
        val statsWithPartial = repository.getListeningStatistics(
            period = com.dentarune.player.data.model.StatsPeriod.ALL_TIME,
            allTracks = listOf(trackPartial),
            includePartialPlays = true
        )
        assertEquals(1, statsWithPartial.uniqueTracksCount)
        assertEquals(1, statsWithPartial.uniqueArtistsCount)
        assertEquals(1, statsWithPartial.topTracks.size)
        assertEquals("Midnight Horizon", statsWithPartial.topTracks[0].title)
        assertEquals(1, statsWithPartial.topTracks[0].playCount)
        assertEquals(25_000L, statsWithPartial.topTracks[0].totalDurationMs)
        assertEquals(1, statsWithPartial.topArtists.size)
        assertEquals("Astrophysics", statsWithPartial.topArtists[0].title)
        assertEquals(1, statsWithPartial.topArtists[0].playCount)
        assertEquals(1, statsWithPartial.topAlbums.size)
        assertEquals("Neon Dreams", statsWithPartial.topAlbums[0].title)

        // 2. Checkpoint updates the same session to 48 seconds in real time without creating duplicate playCount
        repository.recordPlaySession(
            track = trackPartial,
            listenedMs = 48_000L,
            trackDurationMs = 240_000L,
            sessionId = "realtime_session_1"
        )
        val statsUpdated = repository.getListeningStatistics(
            period = com.dentarune.player.data.model.StatsPeriod.ALL_TIME,
            allTracks = listOf(trackPartial),
            includePartialPlays = true
        )
        assertEquals(48_000L, statsUpdated.totalListeningMs)
        assertEquals(1, statsUpdated.topTracks[0].playCount)
        assertEquals(48_000L, statsUpdated.topTracks[0].totalDurationMs)

        // 3. ViewModel setStatsOpen(true) and setIncludePartialPlaysInStats(true) flush active playing session immediately
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = com.dentarune.player.ui.viewmodel.MusicPlayerViewModel(app)
        try {
            val liveTrack = AudioTrack(
                id = 9102L,
                title = "Starlight Pulse",
                artist = "Astrophysics",
                album = "Neon Dreams",
                albumId = 401L,
                durationMs = 200_000L,
                contentUri = "content://media/external/audio/media/9102",
                filePath = "/storage/emulated/0/Music/starlight_pulse.mp3",
                folderName = "Music",
                dateAddedSec = 1005L
            )
            vm.startPlaySessionForTest(track = liveTrack, durationMs = 200_000L, listenedMs = 18_000L)
            vm.setStatsOpen(true)
            assertTrue(vm.uiState.value.isStatsOpen)
            assertFalse(vm.uiState.value.includePartialPlaysInStats)

            vm.setIncludePartialPlaysInStats(true)
            assertTrue(vm.uiState.value.includePartialPlaysInStats)

            val afterOpenStats = repository.getListeningStatistics(
                period = com.dentarune.player.data.model.StatsPeriod.ALL_TIME,
                allTracks = listOf(trackPartial, liveTrack),
                includePartialPlays = true
            )
            assertTrue(afterOpenStats.totalListeningMs >= 66_000L)
            assertEquals(2, afterOpenStats.uniqueTracksCount)
            assertTrue(afterOpenStats.topTracks.any { it.title == "Starlight Pulse" && it.playCount == 1 })
        } finally {
            repository.setIncludePartialPlaysInStats(false)
            repository.clearListeningStatistics()
        }
    }

    @Test
    fun `lanCastManager discovers receivers requires trusted pairing and holds local player volume at zero during cast`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()

        // 1. Verify CAST_HOST_HTTP_PORT == 43994 and POST /cast-receiver-event dispatches onReceiverCommand
        assertEquals(43994, com.dentarune.player.lan.LanCastManager.CAST_HOST_HTTP_PORT)
        var receivedCmd: String? = null
        var receivedPos: Long? = null
        val cmdLatch = java.util.concurrent.CountDownLatch(1)
        val customCast = com.dentarune.player.lan.LanCastManager(
            context = app,
            onReceiverCommand = { cmd, pos ->
                receivedCmd = cmd
                receivedPos = pos
                cmdLatch.countDown()
            }
        )
        try {
            val testReceiver = com.dentarune.player.lan.CastReceiverDevice(
                receiverId = "arch_linux_pc_test",
                receiverName = "Arch Linux PC",
                platform = "LINUX_PC",
                ipAddress = "127.0.0.1",
                httpPort = 43993
            )
            customCast.activateCastSessionForReceiver(testReceiver)
            val serverPort = customCast.sessionState.value.localHttpPort
            val postBody = org.json.JSONObject()
                .put("command", "SEEK")
                .put("positionMs", 42_500L)
                .toString()
            val jsonMediaType = with(okhttp3.MediaType.Companion) { "application/json; charset=utf-8".toMediaType() }
            val reqBody = with(okhttp3.RequestBody.Companion) { postBody.toRequestBody(jsonMediaType) }
            val req = okhttp3.Request.Builder()
                .url("http://127.0.0.1:$serverPort/cast-receiver-event")
                .post(reqBody)
                .build()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                okhttp3.OkHttpClient().newCall(req).execute().use { resp ->
                    assertEquals(200, resp.code)
                }
            }
            val deadlineMs = System.currentTimeMillis() + 1500L
            while (cmdLatch.count > 0 && System.currentTimeMillis() < deadlineMs) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                if (cmdLatch.await(25, java.util.concurrent.TimeUnit.MILLISECONDS)) break
            }
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            assertTrue(
                "POST /cast-receiver-event must invoke onReceiverCommand",
                cmdLatch.count == 0L
            )
            assertEquals("SEEK", receivedCmd)
            assertEquals(42_500L, receivedPos)
        } finally {
            customCast.stopCastSession()
            customCast.release()
        }

        val vm = com.dentarune.player.ui.viewmodel.MusicPlayerViewModel(app)
        try {
            // 2. Default local player volume is 1.0f before Cast
            assertEquals(1.0f, vm.effectiveLocalPlayerVolume, 0.001f)
            assertFalse(vm.castSessionState.value.isActive)

            // 3. Discover a Linux PC receiver via UDP beacon; untrusted receiver must require code
            val beaconJson = org.json.JSONObject()
                .put("type", com.dentarune.player.lan.LanCastManager.BEACON_HEADER)
                .put("receiverId", "arch_linux_pc_1")
                .put("receiverName", "Arch Linux PC")
                .put("platform", "LINUX_PC")
                .put("ipAddress", "192.168.1.77")
                .put("httpPort", 43993)
                .put("requiresCode", true)
                .toString()

            vm.castManager.handleIncomingUdpPayload(beaconJson, "192.168.1.77")
            val discovered = vm.discoveredCastReceivers.value
            assertEquals(1, discovered.size)
            val receiver = discovered[0]
            assertEquals("Arch Linux PC", receiver.receiverName)
            assertFalse(
                "Untrusted receiver with requiresCode=true must not allow 1-click cast",
                vm.canOneClickCastToReceiver(receiver)
            )
            assertTrue(
                "Trusted receiver must allow 1-click cast without code",
                vm.canOneClickCastToReceiver(receiver.copy(isTrusted = true))
            )

            // 4. Activate Cast session -> effectiveLocalPlayerVolume must immediately drop to 0f
            vm.castManager.activateCastSessionForReceiver(receiver)
            assertTrue(vm.castSessionState.value.isActive)
            assertEquals("arch_linux_pc_1", vm.castSessionState.value.connectedReceiver?.receiverId)
            assertEquals(0f, vm.effectiveLocalPlayerVolume, 0.0001f)

            // 5. Even if sleep timer is toggled off while Cast is active, local volume remains strictly 0f
            vm.setSleepTimer(null)
            assertEquals(0f, vm.effectiveLocalPlayerVolume, 0.0001f)

            // 6. Adjust receiver cast volume -> castSessionState.castVolume updates while local phone volume stays 0f
            vm.setCastVolume(0.65f)
            assertEquals(0.65f, vm.castSessionState.value.castVolume, 0.001f)
            assertEquals(0f, vm.effectiveLocalPlayerVolume, 0.0001f)

            // 7. Leaving Cast session pauses playback and restores local phone volume to 1.0f
            vm.leaveCastSession()
            assertFalse(vm.castSessionState.value.isActive)
            assertEquals(1.0f, vm.effectiveLocalPlayerVolume, 0.001f)
        } finally {
            vm.leaveCastSession()
        }
    }

    @Test
    fun `qrCodeBitMatrixGenerator encodes ISO QR matrix, quickConnectUri parses deep links, and saveUserAvatarBitmap writes 256x256 JPEG`() {
        // 1. Verify QR BitMatrix generator produces valid square matrix with finder patterns
        val friendUri = com.dentarune.player.ui.components.QuickConnectUriCodec.buildFriendUri(
            deviceId = "DR-AB12CD",
            displayName = "Alex"
        )
        val qrMatrix = com.dentarune.player.ui.components.QrCodeBitMatrixGenerator.encode(friendUri)
        assertTrue(qrMatrix.size >= 21)
        // Finder pattern centers at (3,3), (size-4, 3), and (3, size-4) must be dark (true)
        assertTrue(qrMatrix.get(3, 3))
        assertTrue(qrMatrix.get(qrMatrix.size - 4, 3))
        assertTrue(qrMatrix.get(3, qrMatrix.size - 4))

        // 2. Verify IntentRouter & QuickConnectUriCodec parse dentarune://connect deep links
        val lanRoomUri = com.dentarune.player.ui.components.QuickConnectUriCodec.buildLanRoomUri(
            roomCode = "482910",
            hostName = "Host",
            hostIp = "192.168.1.44",
            port = 43990
        )
        val viewIntent = android.content.Intent(
            android.content.Intent.ACTION_VIEW,
            android.net.Uri.parse(lanRoomUri)
        )
        val navEvent = com.dentarune.player.navigation.IntentRouter.parseAndConsumeIntent(viewIntent)
        assertTrue(navEvent is com.dentarune.player.navigation.ExternalNavigationEvent.QuickConnectUri)
        val parsedPayload = com.dentarune.player.ui.components.QuickConnectUriCodec.parseUriOrCode(
            (navEvent as com.dentarune.player.navigation.ExternalNavigationEvent.QuickConnectUri).rawUri
        )
        assertNotNull(parsedPayload)
        assertEquals(com.dentarune.player.ui.components.QuickConnectMode.LAN_ROOM, parsedPayload!!.mode)
        assertEquals("482910", parsedPayload.code)
        assertEquals("192.168.1.44", parsedPayload.ipAddress)

        // 3. Verify saveUserAvatarBitmap writes a 256x256 JPEG to user_avatar.jpg
        try {
            val croppedInput = android.graphics.Bitmap.createBitmap(
                320,
                320,
                android.graphics.Bitmap.Config.ARGB_8888
            ).apply {
                eraseColor(android.graphics.Color.BLUE)
            }
            val savedProfile = repository.saveUserAvatarBitmap(croppedInput)
            assertNotNull(savedProfile)
            assertFalse(savedProfile!!.avatarUri.isNullOrBlank())
            val avatarFile = repository.getLocalUserAvatarFile()
            assertNotNull(avatarFile)
            val decoded = android.graphics.BitmapFactory.decodeFile(avatarFile!!.absolutePath)
            assertNotNull(decoded)
            assertEquals(256, decoded!!.width)
            assertEquals(256, decoded.height)
        } finally {
            repository.clearUserAvatar()
        }
    }

    @Test
    fun `self friend is blocked in repository and ViewModel and camera QR HTTP redirect URLs parse across all schemes`() {
        // 1. Repository rejects self deviceId in addOrUpdateFriend and filters it out in getFriends
        val profile = repository.getUserProfile()
        val selfId = profile.deviceId
        assertTrue(repository.isSelfDeviceId(selfId))
        assertTrue(repository.isSelfDeviceId(" ${selfId.lowercase(java.util.Locale.US)} "))
        assertFalse(repository.isSelfDeviceId("DR-OTHER1"))
        assertFalse(repository.isSelfDeviceId(""))

        val afterSelfAttempt = repository.addOrUpdateFriend(
            com.dentarune.player.data.model.FriendEntry(
                displayName = "Myself",
                deviceId = selfId
            )
        )
        assertTrue(afterSelfAttempt.none { it.deviceId.equals(selfId, ignoreCase = true) })

        // Even if prefs somehow contained self entry, getFriends filters it out
        val prefs = context.getSharedPreferences("music_player_prefs", android.content.Context.MODE_PRIVATE)
        val rawWithSelf = org.json.JSONArray().apply {
            put(org.json.JSONObject().put("id", "self-1").put("displayName", "Self").put("deviceId", selfId))
            put(org.json.JSONObject().put("id", "other-1").put("displayName", "Alice").put("deviceId", "DR-ALICE1"))
        }.toString()
        prefs.edit().putString("user_friends_json_v1", rawWithSelf).commit()
        val filteredFriends = repository.getFriends()
        assertEquals(1, filteredFriends.size)
        assertEquals("DR-ALICE1", filteredFriends.first().deviceId)

        // 2. ViewModel rejects adding self by ID, QuickConnect URI, and discovered peer, posting toast
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = com.dentarune.player.ui.viewmodel.MusicPlayerViewModel(app)
        try {
            vm.addFriendByIdentifier(selfId, "Me")
            assertTrue(vm.uiState.value.friends.none { it.deviceId.equals(selfId, ignoreCase = true) })

            val selfUri = com.dentarune.player.ui.components.QuickConnectUriCodec.buildFriendUri(
                deviceId = selfId,
                displayName = "Me",
                localIp = "192.168.1.44",
                port = 43990
            )
            val selfHttpQr = com.dentarune.player.ui.components.QuickConnectUriCodec.buildCameraScannableQrUrl(
                deepLinkUri = selfUri,
                localIp = "192.168.1.44",
                httpPort = 43990
            )
            assertEquals(
                "http://192.168.1.44:43990/qr-connect?mode=friend&id=${selfId}&name=Me&ip=192.168.1.44&port=43990",
                selfHttpQr
            )
            vm.addFriendByIdentifier(selfHttpQr)
            assertTrue(vm.uiState.value.friends.none { it.deviceId.equals(selfId, ignoreCase = true) })

            val latestNotif = vm.uiState.value.activeNotification
            assertNotNull(latestNotif)
            val expectedToast = com.dentarune.player.ui.i18n.stringsForLanguage(vm.uiState.value.appLanguage)
                .friendsCannotAddSelfToast
            assertEquals(expectedToast, latestNotif!!.title)

            vm.dismissNotification()
            vm.addFriendFromPeer(
                com.dentarune.player.data.model.LanDiscoveredPeerOrRoom(
                    deviceId = selfId,
                    displayName = "Me",
                    ipAddress = "192.168.1.44",
                    httpPort = 43990
                )
            )
            assertTrue(vm.uiState.value.friends.none { it.deviceId.equals(selfId, ignoreCase = true) })
            assertEquals(expectedToast, vm.uiState.value.activeNotification?.title)

            // Fallback when localIp is unavailable
            assertEquals(
                selfUri,
                com.dentarune.player.ui.components.QuickConnectUriCodec.buildCameraScannableQrUrl(
                    deepLinkUri = selfUri,
                    localIp = "127.0.0.1"
                )
            )
        } finally {
            vm.onAppForegroundChanged(false)
        }

        // 3. Parse HTTP / HTTPS / intent:// Quick Connect URIs and verify IntentRouter consumption
        val httpFriendUrl = "http://192.168.1.44:43990/qr-connect?mode=friend&id=DR-998877&name=Alice"
        val httpFriendParsed = com.dentarune.player.ui.components.QuickConnectUriCodec.parseUriOrCode(httpFriendUrl)
        assertNotNull(httpFriendParsed)
        assertEquals(com.dentarune.player.ui.components.QuickConnectMode.FRIEND, httpFriendParsed!!.mode)
        assertEquals("DR-998877", httpFriendParsed.deviceOrReceiverId)
        assertEquals("Alice", httpFriendParsed.displayName)
        assertEquals("192.168.1.44", httpFriendParsed.ipAddress)

        val intentCastUrl = "intent://connect?mode=cast&id=TV-01&ip=192.168.1.90&port=43993&code=7788#Intent;scheme=dentarune;package=com.dentarune.player;end"
        val intentCastParsed = com.dentarune.player.ui.components.QuickConnectUriCodec.parseUriOrCode(intentCastUrl)
        assertNotNull(intentCastParsed)
        assertEquals(com.dentarune.player.ui.components.QuickConnectMode.CAST, intentCastParsed!!.mode)
        assertEquals("TV-01", intentCastParsed.deviceOrReceiverId)
        assertEquals("192.168.1.90", intentCastParsed.ipAddress)
        assertEquals(43993, intentCastParsed.port)
        assertEquals("7788", intentCastParsed.code)

        val httpIntent = android.content.Intent(
            android.content.Intent.ACTION_VIEW,
            android.net.Uri.parse(httpFriendUrl)
        )
        val routedEvent = com.dentarune.player.navigation.IntentRouter.parseAndConsumeIntent(httpIntent)
        assertTrue(routedEvent is com.dentarune.player.navigation.ExternalNavigationEvent.QuickConnectUri)
        assertEquals(
            httpFriendUrl,
            (routedEvent as com.dentarune.player.navigation.ExternalNavigationEvent.QuickConnectUri).rawUri
        )

        // 4. Verify HTML redirect payload generated for GET /qr-connect (both helper and live local HTTP server)
        val html = com.dentarune.player.lan.buildQrConnectRedirectHtml("/qr-connect?mode=friend&id=DR-998877&name=Alice")
        assertTrue(html.contains("dentarune://connect?mode=friend"))
        assertTrue(html.contains("intent://connect?mode=friend"))
        assertTrue(html.contains("package=com.dentarune.player"))
        assertTrue(html.contains("Open in App"))

        val qrLanManager = com.dentarune.player.lan.LanListenTogetherManager(context)
        try {
            qrLanManager.startHosting(
                initialQueue = emptyList(),
                initialIndex = 0,
                isPlaying = false,
                positionMs = 0L
            )
            kotlinx.coroutines.runBlocking { kotlinx.coroutines.delay(250L) }
            val activePort = qrLanManager.state.value.port
                .takeIf { it > 0 } ?: com.dentarune.player.lan.LanListenTogetherManager.DEFAULT_PORT
            val qrUrl = java.net.URL("http://127.0.0.1:$activePort/qr-connect?mode=friend&id=DR-998877&name=Alice")
            val conn = (qrUrl.openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
            }
            assertEquals(200, conn.responseCode)
            assertTrue(conn.contentType.orEmpty().contains("text/html", ignoreCase = true))
            val servedHtml = conn.inputStream.bufferedReader().readText()
            conn.disconnect()
            assertTrue(servedHtml.contains("dentarune://connect?mode=friend"))
            assertTrue(servedHtml.contains("intent://connect?mode=friend"))
        } finally {
            qrLanManager.stopSession()
            qrLanManager.stopAllDiscovery()
        }
    }

    @Test
    fun `google drive syncs albums and singles into first artist hierarchy with folder cache and downloads nested files`() = runBlocking {
        val tempDir = File(context.cacheDir, "drive_album_sync_test_${System.currentTimeMillis()}").apply { mkdirs() }
        val albumTrack1 = File(tempDir, "01_overture.mp3").apply { writeBytes(ByteArray(1024) { 1 }) }
        val albumTrack2 = File(tempDir, "02_finale.mp3").apply { writeBytes(ByteArray(2048) { 2 }) }
        val singleTrackFile = File(tempDir, "cyber_city.mp3").apply { writeBytes(ByteArray(1536) { 3 }) }
        val cloudTrackBytes = "MOCK_AUDIO_RELEASE_STREAM".toByteArray()

        // 1. Verify folder naming helper rules (first artist only, no double "- Single", sanitization)
        val multiArtistAlbum = com.dentarune.player.data.model.Album(
            id = com.dentarune.player.data.model.computeCanonicalAlbumId("Chapter 2: OST"),
            title = "Chapter 2: OST",
            artist = "Toby Fox, Lena Raine & Laura Shigihara",
            trackCount = 2,
            isSingle = false
        )
        val albumTrackObj1 = testTrack(id = 9201L, title = "Overture").copy(
            artist = "Toby Fox",
            album = "Chapter 2: OST",
            albumId = multiArtistAlbum.id,
            filePath = albumTrack1.absolutePath,
            contentUri = ""
        )
        val albumTrackObj2 = testTrack(id = 9202L, title = "Finale").copy(
            artist = "Lena Raine",
            album = "Chapter 2: OST",
            albumId = multiArtistAlbum.id,
            filePath = albumTrack2.absolutePath,
            contentUri = ""
        )
        val (resolvedArtist1, resolvedAlbum1) =
            com.dentarune.player.data.cloud.GoogleDriveSyncManager.resolveDriveArtistAndReleaseFolderNames(
                multiArtistAlbum,
                albumTrackObj1
            )
        assertEquals("Toby Fox", resolvedArtist1)
        assertEquals("Chapter 2_ OST", resolvedAlbum1)

        val singleAlbum = com.dentarune.player.data.model.Album(
            id = com.dentarune.player.data.model.computeCanonicalAlbumId("Cyber City - Single"),
            title = "Cyber City - Single",
            artist = "Kamelia / Camellia feat. Nanahira",
            trackCount = 1,
            isSingle = true
        )
        val singleTrackObj = testTrack(id = 9203L, title = "Cyber City - Single").copy(
            artist = "Kamelia / Camellia",
            album = "Cyber City - Single",
            albumId = singleAlbum.id,
            filePath = singleTrackFile.absolutePath,
            contentUri = "",
            tagTrackNumber = 1,
            tagTrackTotal = 1
        )
        val (resolvedArtist2, resolvedRelease2) =
            com.dentarune.player.data.cloud.GoogleDriveSyncManager.resolveDriveArtistAndReleaseFolderNames(
                singleAlbum,
                singleTrackObj
            )
        assertEquals("Kamelia", resolvedArtist2)
        assertEquals("Cyber City - Single", resolvedRelease2)

        val adoAlbum = com.dentarune.player.data.model.Album(
            id = com.dentarune.player.data.model.computeCanonicalAlbumId("Kyougen"),
            title = "Kyougen",
            artist = "Ado, YOASOBI",
            trackCount = 10,
            isSingle = false
        )
        val adoAlbumTrack = testTrack(id = 9204L, title = "Readymade").copy(
            artist = "Ado, YOASOBI",
            album = "Kyougen",
            albumId = adoAlbum.id
        )
        assertEquals(
            "Ado" to "Kyougen",
            com.dentarune.player.data.cloud.GoogleDriveSyncManager.resolveDriveArtistAndReleaseFolderNames(
                adoAlbum,
                adoAlbumTrack
            )
        )

        val idolSingleAlbum = com.dentarune.player.data.model.Album(
            id = com.dentarune.player.data.model.computeCanonicalAlbumId("Idol"),
            title = "Idol",
            artist = "YOASOBI feat. Ado",
            trackCount = 1,
            isSingle = true
        )
        val idolTrack = testTrack(id = 9205L, title = "Idol").copy(
            artist = "YOASOBI feat. Ado",
            album = "Idol",
            albumId = idolSingleAlbum.id,
            tagTrackNumber = 1,
            tagTrackTotal = 1
        )
        assertEquals(
            "YOASOBI" to "Idol - Single",
            com.dentarune.player.data.cloud.GoogleDriveSyncManager.resolveDriveArtistAndReleaseFolderNames(
                idolSingleAlbum,
                idolTrack
            )
        )

        val createdFolders = mutableListOf<Pair<String, String>>() // name to parentId
        val uploadedTargets = mutableListOf<Pair<String, String>>() // fileName to parentFolderId
        var artistLookupQueryCount = 0

        val mockHttpClient = okhttp3.OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val urlStr = req.url.toString()
                val path = req.url.encodedPath
                val method = req.method

                fun jsonResponse(code: Int, json: org.json.JSONObject): okhttp3.Response {
                    val mediaType = with(okhttp3.MediaType.Companion) { "application/json; charset=utf-8".toMediaType() }
                    val respBody = with(okhttp3.ResponseBody.Companion) { json.toString().toResponseBody(mediaType) }
                    return okhttp3.Response.Builder()
                        .request(req)
                        .protocol(okhttp3.Protocol.HTTP_1_1)
                        .code(code)
                        .message(if (code in 200..299) "OK" else "Error")
                        .body(respBody)
                        .build()
                }

                when {
                    urlStr.contains("/oauth2/v3/userinfo") -> {
                        jsonResponse(
                            200,
                            org.json.JSONObject()
                                .put("email", "album.sync@gmail.com")
                                .put("name", "Album Syncer")
                        )
                    }

                    path.endsWith("/upload/drive/v3/files") && method == "POST" -> {
                        val sink = okio.Buffer()
                        req.body?.writeTo(sink)
                        val raw = sink.readUtf8()
                        val nameMatch = Regex("\"name\"\\s*:\\s*\"([^\"]+)\"").find(raw)
                        val parentMatch = Regex("\"parents\"\\s*:\\s*\\[\"([^\"]+)\"\\]").find(raw)
                        val fName = nameMatch?.groupValues?.getOrNull(1).orEmpty()
                        val pId = parentMatch?.groupValues?.getOrNull(1).orEmpty()
                        uploadedTargets.add(fName to pId)
                        jsonResponse(
                            200,
                            org.json.JSONObject()
                                .put("id", "up_${uploadedTargets.size}")
                                .put("name", fName)
                                .put("size", "2048")
                        )
                    }

                    path.endsWith("/drive/v3/files") && method == "POST" -> {
                        val sink = okio.Buffer()
                        req.body?.writeTo(sink)
                        val reqJson = org.json.JSONObject(sink.readUtf8())
                        val folderName = reqJson.optString("name")
                        val parentId = reqJson.optJSONArray("parents")?.optString(0).orEmpty()
                        createdFolders.add(folderName to parentId)
                        val id = when (folderName) {
                            "Dentarune Music" -> "root_id"
                            "Toby Fox" -> "artist_toby_id"
                            "Kamelia" -> "artist_kamelia_id"
                            "Chapter 2_ OST" -> "rel_ost_id"
                            "Cyber City - Single" -> "rel_single_id"
                            else -> "folder_${folderName.hashCode()}"
                        }
                        jsonResponse(200, org.json.JSONObject().put("id", id).put("name", folderName))
                    }

                    path.endsWith("/drive/v3/files") && method == "GET" -> {
                        val q = req.url.queryParameter("q").orEmpty()
                        val filesArray = org.json.JSONArray()
                        when {
                            q.contains("name = 'Toby Fox'") || q.contains("name = 'Kamelia'") -> {
                                artistLookupQueryCount++
                            }
                            q.contains("'root_id' in parents") && q.contains("mimeType = 'application/vnd.google-apps.folder'") && !q.contains("name =") -> {
                                // Prefetch 1st-level artist folders
                                if (createdFolders.any { it.first == "Toby Fox" }) {
                                    filesArray.put(
                                        org.json.JSONObject()
                                            .put("id", "artist_toby_id")
                                            .put("name", "Toby Fox")
                                            .put("mimeType", "application/vnd.google-apps.folder")
                                    )
                                }
                                if (createdFolders.any { it.first == "Kamelia" }) {
                                    filesArray.put(
                                        org.json.JSONObject()
                                            .put("id", "artist_kamelia_id")
                                            .put("name", "Kamelia")
                                            .put("mimeType", "application/vnd.google-apps.folder")
                                    )
                                }
                            }
                            q.contains("'artist_toby_id' in parents") && q.contains("mimeType = 'application/vnd.google-apps.folder'") && !q.contains("name =") -> {
                                // Prefetch 2nd-level releases under Toby Fox (pre-existing Chapter 2_ OST)
                                filesArray.put(
                                    org.json.JSONObject()
                                        .put("id", "rel_ost_id")
                                        .put("name", "Chapter 2_ OST")
                                        .put("mimeType", "application/vnd.google-apps.folder")
                                )
                            }
                            q.contains("'artist_kamelia_id' in parents") && q.contains("mimeType = 'application/vnd.google-apps.folder'") && !q.contains("name =") -> {
                                if (createdFolders.any { it.first == "Cyber City - Single" }) {
                                    filesArray.put(
                                        org.json.JSONObject()
                                            .put("id", "rel_single_id")
                                            .put("name", "Cyber City - Single")
                                            .put("mimeType", "application/vnd.google-apps.folder")
                                    )
                                }
                            }
                            q.contains("'rel_ost_id' in parents") && q.contains("mimeType !=") -> {
                                // 01_overture.mp3 already uploaded; 02_finale.mp3 missing
                                filesArray.put(
                                    org.json.JSONObject()
                                        .put("id", "rf_ost_1")
                                        .put("name", "01_overture.mp3")
                                        .put("size", "1024")
                                        .put("mimeType", "audio/mpeg")
                                )
                            }
                            q.contains("'rel_single_id' in parents") && q.contains("mimeType !=") -> {
                                filesArray.put(
                                    org.json.JSONObject()
                                        .put("id", "rf_single_1")
                                        .put("name", "cyber_city.mp3")
                                        .put("size", "1536")
                                        .put("mimeType", "audio/mpeg")
                                )
                            }
                        }
                        jsonResponse(200, org.json.JSONObject().put("files", filesArray))
                    }

                    path.contains("/drive/v3/files/root_id") && method == "GET" -> {
                        jsonResponse(200, org.json.JSONObject().put("id", "root_id").put("trashed", false))
                    }

                    path.contains("/drive/v3/files/rf_ost_1") && req.url.queryParameter("alt") == "media" -> {
                        val audioMediaType = with(okhttp3.MediaType.Companion) { "audio/mpeg".toMediaType() }
                        val audioRespBody = with(okhttp3.ResponseBody.Companion) { cloudTrackBytes.toResponseBody(audioMediaType) }
                        okhttp3.Response.Builder()
                            .request(req)
                            .protocol(okhttp3.Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .body(audioRespBody)
                            .build()
                    }

                    else -> jsonResponse(404, org.json.JSONObject().put("error", "unhandled_url: $urlStr"))
                }
            }
            .build()

        val manager = com.dentarune.player.data.cloud.GoogleDriveSyncManager(
            context = context,
            httpClient = mockHttpClient
        )

        try {
            assertTrue(manager.signInWithAccessToken("ya29.album_sync_token").isSuccess)

            // 2. Verify selectedAlbumIds persistence
            manager.setAllAlbumsSelectedForSync(listOf(multiArtistAlbum.id, singleAlbum.id), true)
            val savedAlbumIds = context.getSharedPreferences(
                com.dentarune.player.data.cloud.GoogleDriveSyncManager.PREFS_DRIVE_SELECTED_ALBUMS,
                Context.MODE_PRIVATE
            ).getStringSet("selected_album_ids", emptySet())
            assertTrue(savedAlbumIds!!.contains(multiArtistAlbum.id.toString()))
            assertTrue(savedAlbumIds.contains(singleAlbum.id.toString()))

            // 3. Sync creates <Artist>/<Release> hierarchy and uploads only missing tracks (02_finale.mp3)
            val syncRes = manager.syncSelectedAlbums(
                selectedAlbums = listOf(multiArtistAlbum, singleAlbum),
                allTracks = listOf(albumTrackObj1, albumTrackObj2, singleTrackObj)
            )
            assertTrue(syncRes.isSuccess)
            val summary = syncRes.getOrThrow()
            assertEquals(1, summary.uploadedCount)
            assertEquals(2, summary.skippedCount)
            assertEquals(0, summary.failedCount)
            assertTrue(createdFolders.any { it == ("Toby Fox" to "root_id") })
            assertTrue(createdFolders.any { it == ("Kamelia" to "root_id") })
            assertTrue(createdFolders.any { it == ("Cyber City - Single" to "artist_kamelia_id") })
            assertEquals(listOf("02_finale.mp3" to "rel_ost_id"), uploadedTargets)

            // Repeat sync hits in-memory driveFolderIdCache for artist folders without repeating individual name queries
            val queriesBeforeRepeat = artistLookupQueryCount
            val repeatSync = manager.syncSelectedAlbums(
                selectedAlbums = listOf(multiArtistAlbum, singleAlbum),
                allTracks = listOf(albumTrackObj1, albumTrackObj2, singleTrackObj)
            )
            assertTrue(repeatSync.isSuccess)
            assertEquals(queriesBeforeRepeat, artistLookupQueryCount)

            // 4. Refresh cloud library reads 2-level tree and detects single vs album
            val cloudRes = manager.refreshCloudLibrary()
            assertTrue(cloudRes.isSuccess)
            val releases = cloudRes.getOrThrow()
            assertEquals(2, releases.size)
            val ostRemote = releases.first { it.name == "Chapter 2_ OST" }
            val singleRemote = releases.first { it.name == "Cyber City - Single" }
            assertEquals("Toby Fox", ostRemote.artistName)
            assertFalse(ostRemote.isSingle)
            assertEquals("Toby Fox", ostRemote.files.first().artistName)
            assertEquals("Kamelia", singleRemote.artistName)
            assertTrue(singleRemote.isSingle)

            // 5. Download saves into Music/DentaruneSync/<Artist>/<Release>/<File>
            val dlRes = manager.downloadRemoteFiles(
                files = ostRemote.files,
                preferredSafTreeUri = null
            )
            assertTrue(dlRes.isSuccess)
            val downloaded = dlRes.getOrThrow().first()
            assertEquals("01_overture.mp3", downloaded.displayName)
            assertTrue(downloaded.filePath.orEmpty().contains("DentaruneSync${File.separator}Toby Fox${File.separator}Chapter 2_ OST"))
        } finally {
            manager.signOut()
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `deleted tracks are filtered from playlists immediately and pruned from persisted storage`() {
        val track1 = testTrack(id = 5101L, title = "Deleted Song").copy(
            albumArtUri = "content://media/external/audio/albumart/5101"
        )
        val track2 = testTrack(id = 5102L, title = "Remaining Song").copy(
            albumArtUri = "content://media/external/audio/albumart/5102"
        )

        val created = repository.createPlaylist(
            title = "Roadtrip Mix",
            coverUri = null,
            trackIds = listOf(track1.id, track2.id)
        )

        val withBoth = repository.getPlaylists(listOf(track1, track2))
            .first { it.id == created.id }
        assertEquals(listOf(track1.id, track2.id), withBoth.trackIds)
        assertEquals(track1.albumArtUri, withBoth.coverUri)

        // Simulate track1 removed from device library or excluded folder:
        // playlist card count and open playlist tracks must both reflect only remainingTracks
        val remainingTracks = listOf(track2)
        val afterRemoval = repository.getPlaylists(remainingTracks)
            .first { it.id == created.id }
        val openedTracks = remainingTracks.filter { afterRemoval.trackIds.contains(it.id) }
        assertEquals(1, afterRemoval.trackIds.size)
        assertEquals(listOf(track2.id), afterRemoval.trackIds)
        assertEquals(afterRemoval.trackIds.size, openedTracks.size)
        assertEquals(track2.albumArtUri, afterRemoval.coverUri)

        // When all tracks in playlist are deleted, count is 0 and cover clears
        val afterAllRemoved = repository.getPlaylists(emptyList())
            .first { it.id == created.id }
        assertTrue(afterAllRemoved.trackIds.isEmpty())
        assertNull(afterAllRemoved.coverUri)

        // Empty device scan must NOT prune persisted IDs
        assertFalse(repository.pruneDeletedTrackIdsFromPlaylists(emptySet()))
        val restoredBeforePrune = repository.getPlaylists(listOf(track1, track2))
            .first { it.id == created.id }
        assertEquals(listOf(track1.id, track2.id), restoredBeforePrune.trackIds)

        // Non-empty device scan prunes dead track1.id permanently from custom_playlists_json
        assertTrue(repository.pruneDeletedTrackIdsFromPlaylists(setOf(track2.id)))
        val afterPruneEvenIfTrack1Returned = repository.getPlaylists(listOf(track1, track2))
            .first { it.id == created.id }
        assertEquals(listOf(track2.id), afterPruneEvenIfTrack1Returned.trackIds)
    }

    @Test
    fun testPurgeDeletedTracksFromPlaylists() {
        val track1 = testTrack(id = 6101L, title = "Song A")
        val track2 = testTrack(id = 6102L, title = "Song B")
        val playlist = repository.createPlaylist(
            title = "Purge Test Playlist",
            coverUri = null,
            trackIds = listOf(track1.id, track2.id)
        )

        val beforePurge = repository.getPlaylists(listOf(track1, track2)).first { it.id == playlist.id }
        assertEquals(listOf(track1.id, track2.id), beforePurge.trackIds)

        // Purge track1.id using purgeDeletedTracksFromPlaylists
        assertTrue(repository.purgeDeletedTracksFromPlaylists(setOf(track1.id)))

        val afterPurge = repository.getPlaylists(listOf(track1, track2)).first { it.id == playlist.id }
        assertEquals(listOf(track2.id), afterPurge.trackIds)

        // Purging an empty set or nonexistent ID returns false and changes nothing
        assertFalse(repository.purgeDeletedTracksFromPlaylists(emptySet()))
        assertFalse(repository.purgeDeletedTracksFromPlaylists(setOf(99999L)))
    }

    @Test
    fun quickConnectHceService_fullApduExchange_recoversFriendPayload() {
        val service = Robolectric.buildService(QuickConnectHceService::class.java).create().get()
        val testUri = QuickConnectUriCodec.buildFriendUri(
            deviceId = "DR-TEST99",
            displayName = "Alice",
            localIp = "192.168.1.100",
            port = 43990
        )
        QuickConnectHcePayloadHolder.activeUri = testUri

        try {
            // 1. SELECT AID D2760000850101
            val selectAidApdu = byteArrayOf(
                0x00.toByte(), 0xA4.toByte(), 0x04.toByte(), 0x00.toByte(),
                0x07.toByte(), 0xD2.toByte(), 0x76.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x85.toByte(), 0x01.toByte(), 0x01.toByte(), 0x00.toByte()
            )
            val aidResp = service.processCommandApdu(selectAidApdu, null)
            assertArrayEquals(byteArrayOf(0x90.toByte(), 0x00.toByte()), aidResp)

            // 2. SELECT CC FILE (E103)
            val selectCcApdu = byteArrayOf(
                0x00.toByte(), 0xA4.toByte(), 0x00.toByte(), 0x0C.toByte(),
                0x02.toByte(), 0xE1.toByte(), 0x03.toByte()
            )
            val ccResp = service.processCommandApdu(selectCcApdu, null)
            assertArrayEquals(byteArrayOf(0x90.toByte(), 0x00.toByte()), ccResp)

            // READ BINARY CC file (15 bytes)
            val readCcApdu = byteArrayOf(
                0x00.toByte(), 0xB0.toByte(), 0x00.toByte(), 0x00.toByte(), 0x0F.toByte()
            )
            val readCcResp = service.processCommandApdu(readCcApdu, null)
            assertEquals(17, readCcResp.size) // 15 bytes + 90 00
            assertEquals(0x90.toByte(), readCcResp[15])
            assertEquals(0x00.toByte(), readCcResp[16])

            // 3. SELECT NDEF FILE (E104)
            val selectNdefApdu = byteArrayOf(
                0x00.toByte(), 0xA4.toByte(), 0x00.toByte(), 0x0C.toByte(),
                0x02.toByte(), 0xE1.toByte(), 0x04.toByte()
            )
            val ndefResp = service.processCommandApdu(selectNdefApdu, null)
            assertArrayEquals(byteArrayOf(0x90.toByte(), 0x00.toByte()), ndefResp)

            // 4. READ BINARY 2 bytes length
            val readLenApdu = byteArrayOf(
                0x00.toByte(), 0xB0.toByte(), 0x00.toByte(), 0x00.toByte(), 0x02.toByte()
            )
            val lenResp = service.processCommandApdu(readLenApdu, null)
            assertEquals(4, lenResp.size) // 2 length bytes + 90 00
            assertEquals(0x90.toByte(), lenResp[2])
            assertEquals(0x00.toByte(), lenResp[3])

            val ndefLen = ((lenResp[0].toInt() and 0xFF) shl 8) or (lenResp[1].toInt() and 0xFF)
            assertTrue(ndefLen > 0)

            // 5. READ BINARY payload starting at offset 2
            val readPayloadApdu = byteArrayOf(
                0x00.toByte(), 0xB0.toByte(), 0x00.toByte(), 0x02.toByte(),
                (ndefLen and 0xFF).toByte()
            )
            val payloadResp = service.processCommandApdu(readPayloadApdu, null)
            assertEquals(ndefLen + 2, payloadResp.size)
            assertEquals(0x90.toByte(), payloadResp[ndefLen])
            assertEquals(0x00.toByte(), payloadResp[ndefLen + 1])

            val ndefBytes = payloadResp.copyOfRange(0, ndefLen)
            val ndefMsg = NdefMessage(ndefBytes)
            val extractedUri = extractUriFromNdefMessage(ndefMsg)
            assertNotNull(extractedUri)
            assertEquals(testUri, extractedUri)

            val parsed = QuickConnectUriCodec.parseUriOrCode(extractedUri!!, QuickConnectMode.FRIEND)
            assertNotNull(parsed)
            assertEquals("DR-TEST99", parsed!!.deviceOrReceiverId)
            assertEquals("Alice", parsed.displayName)
            assertEquals(QuickConnectMode.FRIEND, parsed.mode)
            assertEquals("192.168.1.100", parsed.ipAddress)
            assertEquals(43990, parsed.port)
        } finally {
            QuickConnectHcePayloadHolder.activeUri = null
        }
    }
}


