package com.dentarune.player

import com.dentarune.player.data.model.ContinueExhaustedAction
import com.dentarune.player.data.model.ContinueMatchStrategy
import com.dentarune.player.data.model.PlaybackState
import com.dentarune.player.data.model.RepeatMode
import com.dentarune.player.ui.i18n.AppLanguage
import com.dentarune.player.ui.i18n.stringsForLanguage
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun repeatMode_hasFourStatesInStrictCycleOrder_andDefaultsToContinue() {
        val state = PlaybackState()
        assertEquals(RepeatMode.CONTINUE, state.repeatMode)
        assertEquals(ContinueMatchStrategy.SAME_ARTISTS, state.continueMatchStrategy)
        assertEquals(ContinueExhaustedAction.REPEAT_COMBINED_QUEUE, state.continueExhaustedAction)
        assertTrue(state.removedQueueTrackIds.isEmpty())

        assertEquals(
            listOf(RepeatMode.CONTINUE, RepeatMode.ALL, RepeatMode.ONE, RepeatMode.OFF),
            RepeatMode.entries
        )
        assertEquals(
            listOf(ContinueMatchStrategy.SAME_ARTISTS, ContinueMatchStrategy.ALL_LIBRARY, ContinueMatchStrategy.SAME_GENRES),
            ContinueMatchStrategy.entries
        )
    }

    @Test
    fun allTwelveLanguages_provideNonBlankStringsForNewFeatures() {
        for (lang in AppLanguage.entries) {
            val s = stringsForLanguage(lang)
            assertTrue("repeatContinueLabel blank for $lang", s.repeatContinueLabel.isNotBlank())
            assertTrue("sleepTimerCustomLabel blank for $lang", s.sleepTimerCustomLabel.isNotBlank())
            assertTrue("gridColumnsOptionLabel blank for $lang", s.gridColumnsOptionLabel(3).isNotBlank())
            assertTrue("infiniteCoverEffectTitle blank for $lang", s.infiniteCoverEffectTitle.isNotBlank())
            assertTrue("infiniteCoverEffectSubtitle blank for $lang", s.infiniteCoverEffectSubtitle.isNotBlank())
            assertTrue("coverGlowIntensityLabel blank for $lang", s.coverGlowIntensityLabel.isNotBlank())
            assertTrue("singlesPluralTabLabel blank for $lang", s.singlesPluralTabLabel.isNotBlank())
            assertTrue("singlesFilterChip blank for $lang", s.singlesFilterChip(4).contains("4"))
            assertTrue("selectedCountTitle blank for $lang", s.selectedCountTitle(5).contains("5"))

            for (strategy in ContinueMatchStrategy.entries) {
                assertTrue(
                    "continueStrategyLabel($strategy) blank for $lang",
                    s.continueStrategyLabel(strategy).isNotBlank()
                )
            }
            for (action in ContinueExhaustedAction.entries) {
                assertTrue(
                    "continueExhaustedLabel($action) blank for $lang",
                    s.continueExhaustedLabel(action).isNotBlank()
                )
            }
            assertTrue("catListenTogether blank for $lang", s.catListenTogether.isNotBlank())
            assertTrue("lanSettingsSectionSubtitle blank for $lang", s.lanSettingsSectionSubtitle.isNotBlank())
            assertTrue("lanDownloadSavedAddedToFavoritesTitle blank for $lang", s.lanDownloadSavedAddedToFavoritesTitle.isNotBlank())
            assertTrue(
                "lanDownloadSavedAddedToPlaylistTitle blank or missing playlist title for $lang",
                s.lanDownloadSavedAddedToPlaylistTitle("Mix").contains("Mix")
            )
            assertTrue("lanSelectPlaylistToDownloadHint blank for $lang", s.lanSelectPlaylistToDownloadHint.isNotBlank())
            assertTrue("qrNfcReaderModeStatus blank for $lang", s.qrNfcReaderModeStatus.isNotBlank())
            assertTrue("qrNfcReceiveOrReadToggle blank for $lang", s.qrNfcReceiveOrReadToggle.isNotBlank())
        }
    }

    @Test
    fun buildNormalizedHistory_enforcesNoDuplicates_excludesCurrentTrack_andCapsAt50() {
        fun dummyTrack(id: Long) = com.dentarune.player.data.model.AudioTrack(
            id = id,
            title = "Track $id",
            artist = "Artist",
            album = "Album",
            albumId = 1L,
            durationMs = 180_000L,
            contentUri = "content://media/$id"
        )

        val rawHistory = (1L..60L).map(::dummyTrack) + listOf(dummyTrack(5L), dummyTrack(10L))
        val currentTrack = dummyTrack(15L)
        val previousTrack = dummyTrack(20L)

        val normalized = com.dentarune.player.data.model.buildNormalizedHistory(
            history = rawHistory,
            appendTrack = previousTrack,
            excludeTrackId = currentTrack.id
        )

        assertEquals(com.dentarune.player.data.model.MAX_HISTORY_SIZE, normalized.size)
        assertFalse("Active currentTrack must never appear in playHistory", normalized.any { it.id == currentTrack.id })
        assertEquals("No duplicate track IDs allowed in playHistory", normalized.size, normalized.map { it.id }.toSet().size)
        assertEquals("Appended previousTrack must be at the newest position (last)", previousTrack.id, normalized.last().id)
        assertEquals(
            "Re-played tracks 5 and 10 must appear at the end before 20",
            listOf(5L, 10L, 20L),
            normalized.takeLast(3).map { it.id }
        )
    }

    @Test
    fun lyricsUserScrollIdleReturnDelay_isSevenSeconds() {
        assertEquals(7_000L, com.dentarune.player.ui.components.LYRICS_USER_SCROLL_IDLE_RETURN_MS)
    }

    @Test
    fun trimUpcomingAutoAppendedEntries_removesOnlyUpcomingAutoItems_preservingHistoryCurrentAndManualTracks() {
        fun track(id: Long) = com.dentarune.player.data.model.AudioTrack(
            id = id,
            title = "Track $id",
            artist = "Artist",
            album = "Album",
            albumId = 1L,
            durationMs = 120_000L,
            contentUri = "content://media/$id"
        )

        // Queue: [H0(auto), C1(current), Orig2, Auto3, ManualNext4, Auto5, Auto6, ManualEnd7]
        val queue = listOf(
            track(0L), track(1L), track(2L), track(3L),
            track(4L), track(5L), track(6L), track(7L)
        )
        val entryIds = listOf(
            "e_hist_auto_0", "e_curr_1", "e_orig_2", "e_auto_3",
            "e_manual_4", "e_auto_5", "e_auto_6", "e_manual_7"
        )
        val autoIds = setOf("e_hist_auto_0", "e_auto_3", "e_auto_5", "e_auto_6", "e_stale_99")

        val result = com.dentarune.player.data.model.trimUpcomingAutoAppendedEntries(
            queue = queue,
            queueEntryIds = entryIds,
            autoAppendedQueueEntryIds = autoIds,
            currentQueueIndex = 1
        )

        assertEquals(3, result.removedCount)
        assertEquals(listOf(6, 5, 3), result.removedIndicesDescending)
        assertEquals(listOf(0L, 1L, 2L, 4L, 7L), result.queue.map { it.id })
        assertEquals(
            listOf("e_hist_auto_0", "e_curr_1", "e_orig_2", "e_manual_4", "e_manual_7"),
            result.queueEntryIds
        )
        assertEquals(setOf("e_hist_auto_0"), result.autoAppendedQueueEntryIds)

        // PlaybackUiState identity check detects autoAppendedQueueEntryIds changes
        val state1 = PlaybackState(queue = result.queue, queueEntryIds = result.queueEntryIds, autoAppendedQueueEntryIds = setOf("a"))
        val state2 = state1.copy(autoAppendedQueueEntryIds = setOf("b"))
        assertFalse(state1.toUiState().isSameUiStateWithIdentityLists(state2.toUiState()))
        assertTrue(state1.toUiState().isSameUiStateWithIdentityLists(state1.toUiState()))
    }

    @Test
    fun calculateLayoutProfile_classifiesNarrowPortraitShortLandscapeSplitScreenAndTablets() {
        val narrowPhone = com.dentarune.player.ui.layout.calculateLayoutProfile(
            maxWidth = androidx.compose.ui.unit.Dp(360f),
            maxHeight = androidx.compose.ui.unit.Dp(820f)
        )
        assertEquals(com.dentarune.player.ui.layout.WindowWidthClass.COMPACT, narrowPhone.widthClass)
        assertEquals(com.dentarune.player.ui.layout.WindowHeightClass.REGULAR, narrowPhone.heightClass)
        assertFalse(narrowPhone.isLandscape)
        assertFalse(narrowPhone.isShortLandscape)
        assertFalse(narrowPhone.isTabletLandscape)

        val shortLandscapePhone = com.dentarune.player.ui.layout.calculateLayoutProfile(
            maxWidth = androidx.compose.ui.unit.Dp(640f),
            maxHeight = androidx.compose.ui.unit.Dp(360f)
        )
        assertEquals(com.dentarune.player.ui.layout.WindowWidthClass.MEDIUM, shortLandscapePhone.widthClass)
        assertEquals(com.dentarune.player.ui.layout.WindowHeightClass.SHORT, shortLandscapePhone.heightClass)
        assertTrue(shortLandscapePhone.isLandscape)
        assertTrue(shortLandscapePhone.isShortLandscape)
        assertFalse(shortLandscapePhone.isTabletLandscape)

        val splitScreenMedium = com.dentarune.player.ui.layout.calculateLayoutProfile(
            maxWidth = androidx.compose.ui.unit.Dp(680f),
            maxHeight = androidx.compose.ui.unit.Dp(720f)
        )
        assertEquals(com.dentarune.player.ui.layout.WindowWidthClass.MEDIUM, splitScreenMedium.widthClass)
        assertEquals(com.dentarune.player.ui.layout.WindowHeightClass.REGULAR, splitScreenMedium.heightClass)
        assertFalse(splitScreenMedium.isLandscape)
        assertFalse(splitScreenMedium.isTabletLandscape)

        val tabletLandscape = com.dentarune.player.ui.layout.calculateLayoutProfile(
            maxWidth = androidx.compose.ui.unit.Dp(1280f),
            maxHeight = androidx.compose.ui.unit.Dp(800f)
        )
        assertEquals(com.dentarune.player.ui.layout.WindowWidthClass.EXPANDED, tabletLandscape.widthClass)
        assertEquals(com.dentarune.player.ui.layout.WindowHeightClass.REGULAR, tabletLandscape.heightClass)
        assertTrue(tabletLandscape.isLandscape)
        assertFalse(tabletLandscape.isShortLandscape)
        assertTrue(tabletLandscape.isTabletLandscape)
    }

    @Test
    fun calculateLandscapeSidebarAndMiniPillWidth_alignAcrossPhoneAndTabletWidths() {
        val widths = listOf(640f, 720f, 840f, 1000f, 1280f)
        for (w in widths) {
            val totalWidth = androidx.compose.ui.unit.Dp(w)
            val outer = com.dentarune.player.ui.layout.calculateLandscapeSidebarOuterWidth(totalWidth)
            val inner = com.dentarune.player.ui.layout.calculateLandscapeMiniPillWidth(totalWidth)
            val expectedInner = outer -
                com.dentarune.player.ui.layout.LANDSCAPE_SIDEBAR_START_PADDING -
                com.dentarune.player.ui.layout.LANDSCAPE_SIDEBAR_END_PADDING
            assertEquals(expectedInner.value, inner.value, 0.01f)
            assertTrue("Mini pill must stay >= 218.dp for $w", inner.value >= 218f)
            assertTrue("Right pane must keep >= 280.dp for $w", w - outer.value >= 280f)
        }
    }

    @Test
    fun findMatchingLocalTrackByMetadata_matchesNormalizedMetadataAndExcludesLanCacheOrStreams() {
        val remoteTrack = com.dentarune.player.data.model.AudioTrack(
            id = 999L,
            title = "Midnight   City (feat. Guest)",
            artist = "M83, Guest Artist",
            album = "Hurry Up",
            albumId = 10L,
            durationMs = 243_000L,
            contentUri = "http://192.168.1.50:8765/stream/999",
            filePath = "/data/user/0/com.dentarune.player/cache/lan_audio_cache/999.mp3"
        )
        val lanCacheDuplicate = com.dentarune.player.data.model.AudioTrack(
            id = 888L,
            title = "Midnight City",
            artist = "M83",
            album = "Hurry Up",
            albumId = 10L,
            durationMs = 243_000L,
            contentUri = "file:///data/user/0/com.dentarune.player/cache/lan_audio_cache/888.mp3",
            filePath = "/data/user/0/com.dentarune.player/cache/lan_audio_cache/888.mp3"
        )
        val httpStreamTrack = com.dentarune.player.data.model.AudioTrack(
            id = 777L,
            title = "Midnight City",
            artist = "M83",
            album = "Hurry Up",
            albumId = 10L,
            durationMs = 243_000L,
            contentUri = "https://192.168.1.50:8765/stream/777",
            filePath = ""
        )
        val wrongDurationLocal = com.dentarune.player.data.model.AudioTrack(
            id = 101L,
            title = "midnight city",
            artist = "M83",
            album = "Remix",
            albumId = 11L,
            durationMs = 310_000L,
            contentUri = "content://media/external/audio/media/101",
            filePath = "/storage/emulated/0/Music/midnight_remix.mp3"
        )
        val realLocalMatch = com.dentarune.player.data.model.AudioTrack(
            id = 202L,
            title = "  midnight city ",
            artist = "M83",
            album = "Hurry Up, We're Dreaming",
            albumId = 12L,
            durationMs = 244_500L,
            contentUri = "content://media/external/audio/media/202",
            filePath = "/storage/emulated/0/Music/M83 - Midnight City.mp3",
            isFavorite = true
        )

        assertEquals("midnight city", com.dentarune.player.data.model.normalizeTrackTitleForLanMatch(remoteTrack.title))

        val matched = com.dentarune.player.data.model.findMatchingLocalTrackByMetadata(
            remoteTrack = remoteTrack,
            localTracks = listOf(lanCacheDuplicate, httpStreamTrack, wrongDurationLocal, realLocalMatch)
        )
        assertNotNull(matched)
        assertEquals(202L, matched?.id)

        val unmatched = com.dentarune.player.data.model.findMatchingLocalTrackByMetadata(
            remoteTrack = remoteTrack,
            localTracks = listOf(lanCacheDuplicate, httpStreamTrack, wrongDurationLocal)
        )
        assertNull(unmatched)
    }

    @Test
    fun settingsScrollTarget_includesLyricsDownloadAndListenTogether() {
        val entries = com.dentarune.player.navigation.SettingsScrollTarget.entries
        assertTrue(entries.contains(com.dentarune.player.navigation.SettingsScrollTarget.LYRICS_DOWNLOAD))
        assertTrue(entries.contains(com.dentarune.player.navigation.SettingsScrollTarget.LISTEN_TOGETHER))
    }

    @Test
    fun lanClockSyncAndExpectedPosition_compensatesOffsetAndSentAtTimestamp() {
        // Host clock is +5000ms ahead of guest clock; network one-way delay is 12ms (RTT=24ms), server work = 4ms
        val sample = com.dentarune.player.lan.LanListenTogetherManager.computeClockSyncSample(
            clientSendMs = 1_000L,
            hostReceiveMs = 6_012L,
            hostSendMs = 6_016L,
            clientReceiveMs = 1_028L
        )
        assertEquals(24L, sample.rttMs)
        assertEquals(5_000L, sample.clockOffsetMs)

        val playingSnapshot = com.dentarune.player.lan.LanPlaybackSnapshot(
            queueVersion = 2L,
            queueChecksum = 100L,
            permissionMode = com.dentarune.player.lan.LanPermissionMode.HOST_ONLY,
            entries = emptyList(),
            currentIndex = 0,
            isPlaying = true,
            positionMs = 40_000L,
            hostElapsedRealtimeMs = 6_016L,
            estimatedRttMs = sample.rttMs,
            hostClockOffsetMs = sample.clockOffsetMs,
            sentAtHostTimeMs = 6_016L,
            receivedAtGuestElapsedMs = 1_028L,
            isClockCalibrated = true
        )
        // At guestNow = 1_116L, estimatedHostNow = 6_116L -> +100ms elapsed since host sent snapshot
        val expectedPlayingPos = com.dentarune.player.lan.LanListenTogetherManager.computeExpectedPlaybackPositionMs(
            snapshot = playingSnapshot,
            guestNowElapsedMs = 1_116L
        )
        assertEquals(40_100L, expectedPlayingPos)

        // When paused, expected position must stay frozen at snapshot.positionMs
        val pausedPos = com.dentarune.player.lan.LanListenTogetherManager.computeExpectedPlaybackPositionMs(
            snapshot = playingSnapshot.copy(isPlaying = false),
            guestNowElapsedMs = 5_000L
        )
        assertEquals(40_000L, pausedPos)
    }

    @Test
    fun lanEvaluateGuestDriftCorrection_enforcesHardSeekAndSoftSpeedHysteresis() {
        val hardSeek = com.dentarune.player.lan.LanListenTogetherManager.evaluateGuestDriftCorrection(
            expectedPosMs = 50_200L,
            localPosMs = 50_000L,
            currentSpeed = 1.0f,
            trackDurationMs = 180_000L
        )
        assertEquals(com.dentarune.player.lan.LanDriftAction.HARD_SEEK, hardSeek.action)
        assertEquals(1.0f, hardSeek.targetSpeed, 0.0001f)
        assertEquals(50_200L + com.dentarune.player.lan.LanListenTogetherManager.SEEK_LATENCY_COMPENSATION_MS, hardSeek.targetPositionMs)

        val softSpeedUp = com.dentarune.player.lan.LanListenTogetherManager.evaluateGuestDriftCorrection(
            expectedPosMs = 50_080L,
            localPosMs = 50_000L,
            currentSpeed = 1.0f
        )
        assertEquals(com.dentarune.player.lan.LanDriftAction.SOFT_SPEED_ADJUST, softSpeedUp.action)
        assertEquals(com.dentarune.player.lan.LanListenTogetherManager.SOFT_SYNC_SPEED_UP, softSpeedUp.targetSpeed, 0.0001f)

        val softSlowDown = com.dentarune.player.lan.LanListenTogetherManager.evaluateGuestDriftCorrection(
            expectedPosMs = 50_000L,
            localPosMs = 50_090L,
            currentSpeed = 1.0f
        )
        assertEquals(com.dentarune.player.lan.LanDriftAction.SOFT_SPEED_ADJUST, softSlowDown.action)
        assertEquals(com.dentarune.player.lan.LanListenTogetherManager.SOFT_SYNC_SLOW_DOWN, softSlowDown.targetSpeed, 0.0001f)

        // Hysteresis keeps speed adjustment active down to 28ms, then resets to 1.0f below 28ms
        val hysteresisHold = com.dentarune.player.lan.LanListenTogetherManager.evaluateGuestDriftCorrection(
            expectedPosMs = 50_030L,
            localPosMs = 50_000L,
            currentSpeed = com.dentarune.player.lan.LanListenTogetherManager.SOFT_SYNC_SPEED_UP
        )
        assertEquals(com.dentarune.player.lan.LanDriftAction.SOFT_SPEED_ADJUST, hysteresisHold.action)

        val settledReset = com.dentarune.player.lan.LanListenTogetherManager.evaluateGuestDriftCorrection(
            expectedPosMs = 50_020L,
            localPosMs = 50_000L,
            currentSpeed = com.dentarune.player.lan.LanListenTogetherManager.SOFT_SYNC_SPEED_UP
        )
        assertEquals(com.dentarune.player.lan.LanDriftAction.RESET_NORMAL_SPEED, settledReset.action)
        assertEquals(1.0f, settledReset.targetSpeed, 0.0001f)
    }

    @Test
    fun selectNextHostMember_transfersRandomlyInHostOnlyAndPreservesFirstInEveryone() {
        val host = com.dentarune.player.lan.LanPeerMember(id = "h", name = "Creator", ipAddress = "192.168.1.10", isHost = true, isAdmin = true)
        val guestA = com.dentarune.player.lan.LanPeerMember(id = "a", name = "Guest A", ipAddress = "192.168.1.21", isHost = false, isAdmin = false)
        val guestB = com.dentarune.player.lan.LanPeerMember(id = "b", name = "Guest B", ipAddress = "192.168.1.22", isHost = false, isAdmin = false)
        val guestC = com.dentarune.player.lan.LanPeerMember(id = "c", name = "Guest C", ipAddress = "192.168.1.23", isHost = false, isAdmin = false)
        val members = listOf(host, guestA, guestB, guestC)

        // EVERYONE mode keeps first remaining peer deterministically
        val everyoneNext = com.dentarune.player.lan.LanListenTogetherManager.selectNextHostMember(
            members = members,
            leavingHostIp = host.ipAddress,
            permissionMode = com.dentarune.player.lan.LanPermissionMode.EVERYONE
        )
        assertEquals(guestA.ipAddress, everyoneNext?.ipAddress)

        // HOST_ONLY mode picks a remaining non-leaving peer using random/seed and agrees across devices for same failover seed
        val sharedSeed = com.dentarune.player.lan.LanListenTogetherManager.computeFailoverSeed("ABC123", 4L, host.ipAddress)
        val pickGuestSide1 = com.dentarune.player.lan.LanListenTogetherManager.selectNextHostMember(
            members = members,
            leavingHostIp = host.ipAddress,
            permissionMode = com.dentarune.player.lan.LanPermissionMode.HOST_ONLY,
            seed = sharedSeed
        )
        val pickGuestSide2 = com.dentarune.player.lan.LanListenTogetherManager.selectNextHostMember(
            members = members.reversed(),
            leavingHostIp = host.ipAddress,
            permissionMode = com.dentarune.player.lan.LanPermissionMode.HOST_ONLY,
            seed = sharedSeed
        )
        assertNotNull(pickGuestSide1)
        assertNotEquals(host.ipAddress, pickGuestSide1?.ipAddress)
        assertEquals("Deterministic failover seed must agree regardless of list order", pickGuestSide1?.ipAddress, pickGuestSide2?.ipAddress)

        // Across varied seeds, HOST_ONLY selects more than one distinct peer (true random distribution)
        val distinctPicked = (0L..25L).mapNotNull { s ->
            com.dentarune.player.lan.LanListenTogetherManager.selectNextHostMember(
                members = members,
                leavingHostIp = host.ipAddress,
                permissionMode = com.dentarune.player.lan.LanPermissionMode.HOST_ONLY,
                seed = s
            )?.ipAddress
        }.toSet()
        assertTrue("Expected random selection across multiple guests, got $distinctPicked", distinctPicked.size > 1)

        // Empty when only the host is in the room
        assertNull(
            com.dentarune.player.lan.LanListenTogetherManager.selectNextHostMember(
                members = listOf(host),
                leavingHostIp = host.ipAddress,
                permissionMode = com.dentarune.player.lan.LanPermissionMode.HOST_ONLY
            )
        )
    }

    @Test
    fun lanDownloadFolderHierarchy_resolvesArtistAndAlbumAndReusesExistingCaseInsensitive() {
        val albumTrack = com.dentarune.player.data.model.AudioTrack(
            id = 101L,
            title = "Starlight",
            artist = "Muse / Band",
            album = "Black Holes: Revelations",
            albumId = 55L,
            durationMs = 240_000L,
            contentUri = "content://media/external/audio/media/101"
        )
        val (artistDir, albumDir) = com.dentarune.player.lan.LanListenTogetherManager.resolveTrackArtistAndAlbumFolderNames(albumTrack)
        assertEquals("Muse _ Band", artistDir)
        assertEquals("Black Holes_ Revelations", albumDir)

        val singleTrackUnknownAlbum = com.dentarune.player.data.model.AudioTrack(
            id = 102L,
            title = "Midnight Echo",
            artist = "Synthwave Kid",
            album = "<unknown>",
            albumId = 0L,
            durationMs = 195_000L,
            contentUri = "content://media/external/audio/media/102"
        )
        val (singleArtistDir, singleAlbumDir) = com.dentarune.player.lan.LanListenTogetherManager.resolveTrackArtistAndAlbumFolderNames(singleTrackUnknownAlbum)
        assertEquals("Synthwave Kid", singleArtistDir)
        assertEquals("Midnight Echo", singleAlbumDir)

        val existingFolders = listOf("Muse _ Band", "Other Artist")
        val matchedArtist = com.dentarune.player.lan.LanListenTogetherManager.findExistingChildNameCaseInsensitive(
            existingNames = existingFolders,
            targetName = "muse _ band"
        )
        assertEquals("Muse _ Band", matchedArtist)
        assertNull(
            com.dentarune.player.lan.LanListenTogetherManager.findExistingChildNameCaseInsensitive(
                existingNames = existingFolders,
                targetName = "NonExistent"
            )
        )
    }

    @Test
    fun allTwelveLanguages_haveLanAlbumDownloadAndAddToLibraryStrings() {
        for (lang in AppLanguage.entries) {
            val s = stringsForLanguage(lang)
            assertTrue("Missing addToLibraryOnlyAction for $lang", s.addToLibraryOnlyAction.isNotBlank())
            assertTrue("Missing lanAddToLibrarySubtitle for $lang", s.lanAddToLibrarySubtitle.isNotBlank())
            assertTrue("Missing lanAlbumDownloadChoiceTitle for $lang", s.lanAlbumDownloadChoiceTitle.isNotBlank())
            assertTrue(
                "Missing lanAlbumDownloadChoiceMessage for $lang",
                s.lanAlbumDownloadChoiceMessage("Track 1", "Album X", 8).isNotBlank()
            )
            assertTrue(
                "Missing lanDownloadEntireAlbumOption for $lang",
                s.lanDownloadEntireAlbumOption(8).contains("8")
            )
            assertTrue(
                "Missing lanDownloadSingleTrackOnlyOption for $lang",
                s.lanDownloadSingleTrackOnlyOption.isNotBlank()
            )
            assertTrue(
                "Missing lanIncomingAlbumDownloadMessage for $lang",
                s.lanIncomingAlbumDownloadMessage("Alice", "Album X", 8).isNotBlank()
            )
            assertTrue(
                "Missing lanAlbumDownloadSavedTitle for $lang",
                s.lanAlbumDownloadSavedTitle("Album X", 8).contains("8")
            )
            assertTrue(
                "Missing lanWaitingForPeersTrackLoad for $lang",
                s.lanWaitingForPeersTrackLoad.isNotBlank()
            )
        }
    }

    @Test
    fun canonicalAlbumId_and_unifiedAlbumFolder_groupMultiArtistAlbumTogether() {
        val albumId1 = com.dentarune.player.data.model.computeCanonicalAlbumId("  Cyberpunk 2077 OST  ")
        val albumId2 = com.dentarune.player.data.model.computeCanonicalAlbumId("cyberpunk 2077 ost")
        assertEquals(albumId1, albumId2)

        val t1 = com.dentarune.player.data.model.AudioTrack(
            id = 201L,
            title = "Track One",
            artist = "Artist Alpha",
            album = "Cyberpunk 2077 OST",
            albumId = albumId1,
            durationMs = 180_000L,
            contentUri = "file:///music/t1.mp3"
        )
        val t2 = com.dentarune.player.data.model.AudioTrack(
            id = 202L,
            title = "Track Two",
            artist = "Artist Beta",
            album = "Cyberpunk 2077 OST",
            albumId = albumId2,
            durationMs = 200_000L,
            contentUri = "file:///music/t2.mp3"
        )
        val combinedArtists = com.dentarune.player.data.model.formatCombinedAlbumArtists(listOf(t1, t2))
        assertEquals("Artist Alpha, Artist Beta", combinedArtists)

        // Case 1: Album folder already exists under "Artist Alpha" -> Track Two by "Artist Beta" must reuse "Artist Alpha/Cyberpunk 2077 OST"
        val existingTree = mapOf(
            "Artist Alpha" to listOf("Cyberpunk 2077 OST", "Other Album")
        )
        val (reusedArtist, reusedAlbum) = com.dentarune.player.lan.LanListenTogetherManager.resolveUnifiedAlbumFolderSegments(
            existingArtistToAlbums = existingTree,
            track = t2
        )
        assertEquals("Artist Alpha", reusedArtist)
        assertEquals("Cyberpunk 2077 OST", reusedAlbum)

        // Case 2: Downloading an entire multi-artist album into a fresh tree -> uses single primary artist folder (no comma concatenation!)
        val primaryFolderArtist = com.dentarune.player.data.model.resolvePrimaryAlbumFolderArtist(listOf(t1, t2), t1.displayArtist)
        assertEquals("Artist Alpha", primaryFolderArtist)
        assertFalse(primaryFolderArtist.contains(","))

        val emptyTree = emptyMap<String, List<String>>()
        val (dirArtist1, dirAlbum1) = com.dentarune.player.lan.LanListenTogetherManager.resolveUnifiedAlbumFolderSegments(
            existingArtistToAlbums = emptyTree,
            track = t1,
            preferredArtistFolder = primaryFolderArtist,
            preferredAlbumTitle = "Cyberpunk 2077 OST"
        )
        val (dirArtist2, dirAlbum2) = com.dentarune.player.lan.LanListenTogetherManager.resolveUnifiedAlbumFolderSegments(
            existingArtistToAlbums = emptyTree,
            track = t2,
            preferredArtistFolder = primaryFolderArtist,
            preferredAlbumTitle = "Cyberpunk 2077 OST"
        )
        assertEquals("Artist Alpha", dirArtist1)
        assertEquals(dirArtist1, dirArtist2)
        assertEquals(dirAlbum1, dirAlbum2)
    }

    @Test
    fun resolveDownloadedLanTrackAlbumTitle_preservesValidAlbumWhenRawIsUnknownOrFolderName() {
        val validAlbum = "Dark Side of the Moon"
        assertEquals(
            validAlbum,
            com.dentarune.player.data.model.resolveDownloadedLanTrackAlbumTitle(
                rawScannedAlbum = "<unknown>",
                fallbackAlbum = validAlbum,
                preferredAlbumTitle = validAlbum,
                folderName = "Dark_Side_of_the_Moon"
            )
        )
        assertEquals(
            validAlbum,
            com.dentarune.player.data.model.resolveDownloadedLanTrackAlbumTitle(
                rawScannedAlbum = "Unknown Album",
                fallbackAlbum = validAlbum,
                preferredAlbumTitle = null,
                folderName = "Music"
            )
        )
        assertEquals(
            validAlbum,
            com.dentarune.player.data.model.resolveDownloadedLanTrackAlbumTitle(
                rawScannedAlbum = "Dark_Side_of_the_Moon",
                fallbackAlbum = validAlbum,
                preferredAlbumTitle = validAlbum,
                folderName = "Dark_Side_of_the_Moon"
            )
        )
    }

    @Test
    fun lanTrackReadinessBarrier_requiresAllRoomPeersCachedAndReadyBeforeStart() {
        val trackId = 777L
        val members = listOf("192.168.1.10", "192.168.1.11", "192.168.1.12")

        val partialTable = mapOf(
            trackId to mapOf(
                "192.168.1.10" to com.dentarune.player.lan.TrackReadyState(trackId, "192.168.1.10", 4_000_000L, isValid = true, isReady = true),
                "192.168.1.11" to com.dentarune.player.lan.TrackReadyState(trackId, "192.168.1.11", 4_000_000L, isValid = true, isReady = true)
            )
        )
        assertFalse(
            com.dentarune.player.lan.LanListenTogetherManager.areAllRoomPeersReadyForTrack(
                trackId = trackId,
                memberPeerIds = members,
                readyTable = partialTable
            )
        )

        val fullTable = mapOf(
            trackId to mapOf(
                "192.168.1.10" to com.dentarune.player.lan.TrackReadyState(trackId, "192.168.1.10", 4_000_000L, isValid = true, isReady = true),
                "192.168.1.11" to com.dentarune.player.lan.TrackReadyState(trackId, "192.168.1.11", 4_000_000L, isValid = true, isReady = true),
                "192.168.1.12" to com.dentarune.player.lan.TrackReadyState(trackId, "192.168.1.12", 4_000_000L, isValid = true, isReady = true)
            )
        )
        assertTrue(
            com.dentarune.player.lan.LanListenTogetherManager.areAllRoomPeersReadyForTrack(
                trackId = trackId,
                memberPeerIds = members,
                readyTable = fullTable
            )
        )
    }

    @Test
    fun allTwelveLanguages_haveAlbumDownloadNotificationStrings() {
        for (lang in AppLanguage.entries) {
            val s = stringsForLanguage(lang)
            assertTrue("Missing lanAlbumDownloadRequestSentTitle for $lang", s.lanAlbumDownloadRequestSentTitle.isNotBlank())
            assertTrue(
                "Missing or missing count in lanAlbumDownloadInProgressTitle for $lang",
                s.lanAlbumDownloadInProgressTitle(7).contains("7")
            )
            assertTrue("Missing lanAlbumDownloadDeniedTitle for $lang", s.lanAlbumDownloadDeniedTitle.isNotBlank())
            assertTrue("Missing lanAlbumDownloadFailedTitle for $lang", s.lanAlbumDownloadFailedTitle.isNotBlank())
            assertTrue(
                "Missing lanAlbumDownloadSavedAddedToFavoritesTitle for $lang",
                s.lanAlbumDownloadSavedAddedToFavoritesTitle.isNotBlank()
            )
            assertTrue(
                "Missing playlist title in lanAlbumDownloadSavedAddedToPlaylistTitle for $lang",
                s.lanAlbumDownloadSavedAddedToPlaylistTitle("Roadtrip").contains("Roadtrip")
            )
        }
    }

    @Test
    fun computePackedGridLayout_fillsRowsWithoutHolesAcrossTwoToFiveColumns() {
        val sampleItems = (0 until 13).toList()

        for (cols in 2..5) {
            for (expandedIdx in sampleItems.indices) {
                val packed = com.dentarune.player.ui.components.computePackedGridLayout(
                    items = sampleItems,
                    expandedIndex = expandedIdx,
                    columns = cols
                )
                assertEquals(sampleItems[expandedIdx], packed.expandedItem)
                assertEquals(
                    "Before items must end on a full row boundary for cols=$cols, idx=$expandedIdx",
                    0,
                    packed.beforeItems.size % cols
                )
                assertTrue(
                    "blockStartCol must fit 2-col span inside $cols cols",
                    packed.blockStartCol in 0..(cols - 2)
                )

                val reconstructed = packed.beforeItems +
                    listOfNotNull(packed.expandedItem) +
                    packed.sideItems +
                    packed.afterItems
                assertEquals(
                    "Item count mismatch for cols=$cols, idx=$expandedIdx",
                    sampleItems.size,
                    reconstructed.size
                )
                assertEquals(
                    "All original items must be preserved uniquely for cols=$cols, idx=$expandedIdx",
                    sampleItems.toSet(),
                    reconstructed.toSet()
                )

                if (cols == 2) {
                    assertTrue(packed.sideItems.isEmpty())
                } else {
                    val remainingAvailable = sampleItems.size - packed.beforeItems.size - 1
                    val expectedSideCount = minOf(2 * (cols - 2), remainingAvailable)
                    assertEquals(
                        "Side slots must be tightly packed for cols=$cols, idx=$expandedIdx",
                        expectedSideCount,
                        packed.sideItems.size
                    )
                }
            }
        }
    }

    @Test
    fun lanLateJoinCatchUp_doesNotPauseExistingRoomAndComputesLiveSeekAfterDownload() {
        val activeTrackId = 9001L
        val hostIp = "192.168.1.10"
        val existingGuestIp = "192.168.1.11"
        val lateJoinerIp = "192.168.1.12"

        // Joining while room is actively playing marks peer as late catch-up; paused/waiting does not
        assertTrue(
            com.dentarune.player.lan.LanListenTogetherManager.shouldMarkJoinerAsLateCatchUp(
                isRoomPlaying = true,
                isWaitingForPeersToLoad = false,
                activeTrackId = activeTrackId
            )
        )
        assertFalse(
            com.dentarune.player.lan.LanListenTogetherManager.shouldMarkJoinerAsLateCatchUp(
                isRoomPlaying = false,
                isWaitingForPeersToLoad = false,
                activeTrackId = activeTrackId
            )
        )
        assertFalse(
            com.dentarune.player.lan.LanListenTogetherManager.shouldMarkJoinerAsLateCatchUp(
                isRoomPlaying = true,
                isWaitingForPeersToLoad = true,
                activeTrackId = activeTrackId
            )
        )

        // Existing room keeps playing (barrier stays green) even though late joiner hasn't cached yet
        val readyTable = mapOf(
            activeTrackId to mapOf(
                hostIp to com.dentarune.player.lan.TrackReadyState(activeTrackId, hostIp, 5_000_000L, isValid = true, isReady = true),
                existingGuestIp to com.dentarune.player.lan.TrackReadyState(activeTrackId, existingGuestIp, 5_000_000L, isValid = true, isReady = true)
            )
        )
        assertFalse(
            com.dentarune.player.lan.LanListenTogetherManager.areAllRoomPeersReadyForTrack(
                trackId = activeTrackId,
                memberPeerIds = listOf(hostIp, existingGuestIp, lateJoinerIp),
                readyTable = readyTable,
                deferredCatchUpPeerIds = emptySet()
            )
        )
        assertTrue(
            com.dentarune.player.lan.LanListenTogetherManager.areAllRoomPeersReadyForTrack(
                trackId = activeTrackId,
                memberPeerIds = listOf(hostIp, existingGuestIp, lateJoinerIp),
                readyTable = readyTable,
                deferredCatchUpPeerIds = setOf(lateJoinerIp)
            )
        )

        // Suppose host was at 45_000 ms when snapshot was sent at hostTime = 1_000_000L;
        // guest clock is 5_000 ms behind host (hostClockOffsetMs = +5_000L);
        // track download takes 22_000 ms so guest finishes at guestNow = 1_017_000L -> hostNow = 1_022_000L.
        val snapshot = com.dentarune.player.lan.LanPlaybackSnapshot(
            queueVersion = 4L,
            queueChecksum = 12345L,
            permissionMode = com.dentarune.player.lan.LanPermissionMode.HOST_ONLY,
            entries = emptyList(),
            currentIndex = 0,
            isPlaying = true,
            positionMs = 45_000L,
            hostElapsedRealtimeMs = 1_000_000L,
            estimatedRttMs = 16L,
            hostClockOffsetMs = 5_000L,
            sentAtHostTimeMs = 1_000_000L,
            receivedAtGuestElapsedMs = 995_008L,
            isClockCalibrated = true,
            isWaitingForPeersToLoad = true,
            hostWaitingForPeers = false,
            isLocalTrackCached = false
        )
        val expectedSeekMs = com.dentarune.player.lan.LanListenTogetherManager.computeExpectedPlaybackPositionMs(
            snapshot = snapshot,
            guestNowElapsedMs = 1_017_000L
        )
        // 45_000 + (1_017_000 + 5_000 - 1_000_000) = 67_000 ms (over old 15_000 ms cap!)
        assertEquals(67_000L, expectedSeekMs)

        // Uncalibrated fallback still compensates RTT/2 + local elapsed delta during download
        val uncalibratedSnapshot = snapshot.copy(
            isClockCalibrated = false,
            hostClockOffsetMs = 0L,
            estimatedRttMs = 40L,
            receivedAtGuestElapsedMs = 995_000L
        )
        val fallbackSeekMs = com.dentarune.player.lan.LanListenTogetherManager.computeExpectedPlaybackPositionMs(
            snapshot = uncalibratedSnapshot,
            guestNowElapsedMs = 1_003_000L
        )
        // 45_000 + 20 (RTT/2) + 8_000 (download delta) = 53_020 ms
        assertEquals(53_020L, fallbackSeekMs)
    }

    @Test
    fun sequentialQueueCache_preloadsStrictlyWithoutHolesAndReprioritizesOnJump() {
        val queue = (101L..110L).toList() // 10 tracks: indices 0..9

        // Simulate downloading all tracks strictly sequentially beyond the old 2-track cap
        val cached = mutableSetOf<Long>()
        val downloadedOrder = mutableListOf<Pair<Int, Long>>()
        while (true) {
            val next = com.dentarune.player.lan.SequentialQueueCacheManager.findNextMissingQueueItem(
                queueTrackIds = queue,
                currentIndex = 0,
                cachedTrackIds = cached
            ) ?: break
            downloadedOrder.add(next)
            cached.add(next.second)
        }
        assertEquals(10, downloadedOrder.size)
        assertEquals((0..9).map { idx -> idx to queue[idx] }, downloadedOrder)

        // Rule 4: Jump to index 7 when only 0..2 were cached -> index 7 becomes Priority #1 immediately, then 8, 9
        val cachedBeforeJump = setOf(101L, 102L, 103L)
        val firstAfterJump = com.dentarune.player.lan.SequentialQueueCacheManager.findNextMissingQueueItem(
            queueTrackIds = queue,
            currentIndex = 7,
            cachedTrackIds = cachedBeforeJump
        )
        assertEquals(7 to 108L, firstAfterJump)

        val secondAfterJump = com.dentarune.player.lan.SequentialQueueCacheManager.findNextMissingQueueItem(
            queueTrackIds = queue,
            currentIndex = 7,
            cachedTrackIds = cachedBeforeJump + 108L
        )
        assertEquals(8 to 109L, secondAfterJump)
    }

    @Test
    fun sequentialQueueCache_twoStepEvictionDefragmentsHolesAndStopsCleanlyWhenContiguous() {
        val queue = listOf(1L, 2L, 3L, 4L, 5L, 6L)

        // Step A: Evict extraneous played history tracks first (90L, 91L), keeping all upcoming queue tracks
        val stepAPlan = com.dentarune.player.lan.SequentialQueueCacheManager.planCacheEvictionForTarget(
            queueTrackIds = queue,
            currentIndex = 0,
            targetQueueIndex = 2,
            targetTrackId = 3L,
            requiredBytes = 10_000_000L,
            cachedTrackSizes = mapOf(
                90L to 6_000_000L,
                91L to 6_000_000L,
                1L to 8_000_000L,
                2L to 8_000_000L
            ),
            cacheLimitBytes = 30_000_000L,
            usableDiskBytes = 500_000_000L,
            minFreeSpaceBytes = 100_000_000L,
            playHistoryOldestFirst = listOf(90L, 91L)
        )
        assertTrue(stepAPlan.hasRoomAfterEviction)
        assertEquals(listOf(90L, 91L), stepAPlan.trackIdsToEvict)

        // Step B: Hole filling after shuffle/reorder.
        // Cached = {0: 1L, 1: 2L, 4: 5L, 5: 6L} (28 MB used of 30 MB limit), trying to download missing index 2 (3L, 10 MB).
        // Must evict farthest end tracks from the back (6L, then 5L) to make room for closer track 3L.
        val stepBHolePlan = com.dentarune.player.lan.SequentialQueueCacheManager.planCacheEvictionForTarget(
            queueTrackIds = queue,
            currentIndex = 0,
            targetQueueIndex = 2,
            targetTrackId = 3L,
            requiredBytes = 10_000_000L,
            cachedTrackSizes = mapOf(
                1L to 7_000_000L,
                2L to 7_000_000L,
                5L to 7_000_000L,
                6L to 7_000_000L
            ),
            cacheLimitBytes = 30_000_000L,
            usableDiskBytes = 500_000_000L,
            minFreeSpaceBytes = 100_000_000L
        )
        assertTrue(stepBHolePlan.hasRoomAfterEviction)
        assertEquals(listOf(6L, 5L), stepBHolePlan.trackIdsToEvict)

        // Contiguous prefix full: {0: 1L, 1: 2L, 2: 3L} = 27 MB of 30 MB limit, trying to preload index 3 (4L, 10 MB).
        // Zero holes exist ahead of index 3 -> MUST stop cleanly without evicting closer tracks [1L, 2L, 3L].
        val contiguousFullPlan = com.dentarune.player.lan.SequentialQueueCacheManager.planCacheEvictionForTarget(
            queueTrackIds = queue,
            currentIndex = 0,
            targetQueueIndex = 3,
            targetTrackId = 4L,
            requiredBytes = 10_000_000L,
            cachedTrackSizes = mapOf(
                1L to 9_000_000L,
                2L to 9_000_000L,
                3L to 9_000_000L
            ),
            cacheLimitBytes = 30_000_000L,
            usableDiskBytes = 500_000_000L,
            minFreeSpaceBytes = 100_000_000L
        )
        assertFalse(contiguousFullPlan.hasRoomAfterEviction)
        assertTrue(contiguousFullPlan.trackIdsToEvict.isEmpty())

        // Even if farther tracks exist, if deleting all of them STILL wouldn't fit targetTrackId, do not thrash them.
        val impossibleFitPlan = com.dentarune.player.lan.SequentialQueueCacheManager.planCacheEvictionForTarget(
            queueTrackIds = queue,
            currentIndex = 0,
            targetQueueIndex = 2,
            targetTrackId = 3L,
            requiredBytes = 25_000_000L,
            cachedTrackSizes = mapOf(
                1L to 8_000_000L,
                2L to 8_000_000L,
                6L to 8_000_000L
            ),
            cacheLimitBytes = 30_000_000L,
            usableDiskBytes = 500_000_000L,
            minFreeSpaceBytes = 100_000_000L
        )
        assertFalse(impossibleFitPlan.hasRoomAfterEviction)
        assertTrue(impossibleFitPlan.trackIdsToEvict.isEmpty())
    }

    @Test
    fun continueQueueExpansion_hostExpandsAtThreeRemainingAndGuestIsBlocked() {
        // Guest (JOINED) MUST NEVER locally expand RepeatMode.CONTINUE queue
        assertFalse(
            com.dentarune.player.lan.SequentialQueueCacheManager.shouldExtendContinueQueue(
                isLanJoined = true,
                isLanHosting = false,
                isRepeatContinue = true,
                queueSize = 4,
                currentIndex = 3,
                isStateEnded = true
            )
        )

        // Host (HOSTING) does NOT expand when 4 tracks remain (queueSize=10, currentIndex=5 -> remaining=4)
        assertFalse(
            com.dentarune.player.lan.SequentialQueueCacheManager.shouldExtendContinueQueue(
                isLanJoined = false,
                isLanHosting = true,
                isRepeatContinue = true,
                queueSize = 10,
                currentIndex = 5,
                isStateEnded = false
            )
        )

        // Host (HOSTING) expands cleanly as soon as <= 3 upcoming tracks remain (queueSize=10, currentIndex=6 -> remaining=3)
        assertTrue(
            com.dentarune.player.lan.SequentialQueueCacheManager.shouldExtendContinueQueue(
                isLanJoined = false,
                isLanHosting = true,
                isRepeatContinue = true,
                queueSize = 10,
                currentIndex = 6,
                isStateEnded = false
            )
        )

        // Non-LAN local playback uses threshold <= 1
        assertFalse(
            com.dentarune.player.lan.SequentialQueueCacheManager.shouldExtendContinueQueue(
                isLanJoined = false,
                isLanHosting = false,
                isRepeatContinue = true,
                queueSize = 10,
                currentIndex = 7, // remaining = 2
                isStateEnded = false
            )
        )
        assertTrue(
            com.dentarune.player.lan.SequentialQueueCacheManager.shouldExtendContinueQueue(
                isLanJoined = false,
                isLanHosting = false,
                isRepeatContinue = true,
                queueSize = 10,
                currentIndex = 8, // remaining = 1
                isStateEnded = false
            )
        )
    }

    @Test
    fun volumeNormalizationController_parsesReplayGainAndNormalizesUrl() {
        assertEquals(
            -6.45f,
            com.dentarune.player.service.VolumeNormalizationController.parseReplayGainDbFromRawText("-6.45 dB")!!,
            0.01f
        )
        assertEquals(
            2.1f,
            com.dentarune.player.service.VolumeNormalizationController.parseReplayGainDbFromRawText("+2,10 dB")!!,
            0.01f
        )
        assertNull(com.dentarune.player.service.VolumeNormalizationController.parseReplayGainDbFromRawText("no gain"))
    }

    @Test
    fun roomCodeCodec_generatesSixCharCodeWithoutOAndRoundTripsIp() {
        repeat(50) {
            val lanCode = com.dentarune.player.lan.RoomCodeCodec.encodeLanRoomCode("192.168.12.245")
            assertEquals(6, lanCode.length)
            assertFalse(lanCode.contains('O'))
            assertFalse(lanCode.contains('0'))
            assertFalse(lanCode.contains('I'))
            val decoded = com.dentarune.player.lan.RoomCodeCodec.decodeLanIpFromRoomCode("192.168.1.5", lanCode)
            assertEquals("192.168.12.245", decoded)
        }
        assertNull(com.dentarune.player.lan.RoomCodeCodec.decodeLanIpFromRoomCode("192.168.1.5", "not.an.ip"))
    }
}
