package com.dentarune.player

import com.dentarune.player.data.model.GlowThemeMode
import com.dentarune.player.ui.i18n.AppLanguage
import com.dentarune.player.ui.i18n.AppPlurals
import com.dentarune.player.ui.i18n.PluralCategory
import com.dentarune.player.ui.i18n.stringsForLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PluralRulesAndLocalizationTest {

    @Test
    fun russianTrackDeclensions_coverAllRequiredQuantities() {
        val ru = stringsForLanguage(AppLanguage.RU)

        val expected = mapOf(
            0 to "0 треков",
            1 to "1 трек",
            2 to "2 трека",
            4 to "4 трека",
            5 to "5 треков",
            11 to "11 треков",
            12 to "12 треков",
            21 to "21 трек",
            22 to "22 трека",
            25 to "25 треков",
            101 to "101 трек",
            111 to "111 треков"
        )

        for ((quantity, expectedText) in expected) {
            assertEquals(
                "Mismatch for quantity=$quantity in Russian",
                expectedText,
                ru.formatTracksCount(quantity)
            )
        }

        // Проверка дробного числа (1,5 -> OTHER -> родительный падеж единственного числа)
        assertEquals(
            PluralCategory.OTHER,
            AppPlurals.categoryForDecimal(AppLanguage.RU, 1.5)
        )
    }

    @Test
    fun polishDeclensions_matchCldrRules() {
        val pl = stringsForLanguage(AppLanguage.PL)
        assertEquals("1 utwór", pl.formatTracksCount(1))
        assertEquals("2 utwory", pl.formatTracksCount(2))
        assertEquals("5 utworów", pl.formatTracksCount(5))
        assertEquals("22 utwory", pl.formatTracksCount(22))
        assertEquals("12 utworów", pl.formatTracksCount(12))
    }

    @Test
    fun all12Languages_haveCompleteKeysAndMatchingPlaceholders() {
        val placeholderRegex = Regex("""%\d+\$[ds]""")
        val baseStrings = stringsForLanguage(AppLanguage.RU)

        for (lang in AppLanguage.entries) {
            val s = stringsForLanguage(lang)
            assertTrue("appTitle blank for $lang", s.appTitle.isNotBlank())
            assertTrue("settingsTitle blank for $lang", s.settingsTitle.isNotBlank())
            assertTrue("chooseLanguageDialogTitle blank for $lang", s.chooseLanguageDialogTitle.isNotBlank())

            // Проверка совпадения плейсхолдеров в плюралах
            val samplePlurals = listOf(
                baseStrings.tracksPlurals.other to s.tracksPlurals.other,
                baseStrings.albumsPlurals.other to s.albumsPlurals.other,
                baseStrings.artistsPlurals.other to s.artistsPlurals.other,
                baseStrings.playlistsPlurals.other to s.playlistsPlurals.other,
                baseStrings.peersPlurals.other to s.peersPlurals.other
            )
            for ((basePattern, localizedPattern) in samplePlurals) {
                val basePlaceholders = placeholderRegex.findAll(basePattern).map { it.value }.toSet()
                val locPlaceholders = placeholderRegex.findAll(localizedPattern).map { it.value }.toSet()
                assertEquals(
                    "Placeholder mismatch in $lang for pattern '$localizedPattern'",
                    basePlaceholders,
                    locPlaceholders
                )
            }

            // Verify theme mode labels are clean and consistent
            for (mode in GlowThemeMode.entries) {
                val label = s.glowThemeModeLabel(mode)
                assertFalse("Banned phrase in $lang: $label", label.contains("Pure AMOLED", ignoreCase = true))
                assertFalse("Banned phrase in $lang: $label", label.contains("Кибер-неон", ignoreCase = true))
                assertFalse("Banned phrase in $lang: $label", label.contains("Cyber Neon", ignoreCase = true))
            }
        }
    }

    @Test
    fun sourceCodeOutsideI18n_containsZeroCyrillicLiterals() {
        val cyrillicRegex = Regex("""[А-Яа-яЁё]""")
        val srcRoot = File("src/main/java")
        if (!srcRoot.exists()) return

        val violations = mutableListOf<String>()
        srcRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filterNot { it.invariantSeparatorsPath.contains("/ui/i18n/") }
            .forEach { file ->
                file.readLines().forEachIndexed { index, line ->
                    if (cyrillicRegex.containsMatchIn(line)) {
                        violations.add("${file.name}:${index + 1}: ${line.trim()}")
                    }
                }
            }

        assertTrue(
            "Found Cyrillic characters outside i18n package:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }

    @Test
    fun section8_lyricsStringsUseSavedDataTerminologyAndCoverAll12Languages() {
        val ru = stringsForLanguage(AppLanguage.RU)
        assertEquals("Автоматически загружать недостающие тексты", ru.autoDownloadNewLyricsTitle)
        assertFalse(ru.autoDownloadNewLyricsSubtitle.contains("новые треки", ignoreCase = true))
        assertEquals("Удалить тексты", ru.lyricsClearCacheButton)
        assertEquals("Удалить", ru.deleteLyricsShortButton)
        assertEquals("Удалить сохранённые тексты?", ru.clearLyricsConfirmTitle)
        assertEquals("Повторить поиск для ненайденных", ru.retryNotFoundLyricsButton)

        assertEquals("Найти и загрузить тексты", ru.lyricsFindAndDownloadButton)
        assertEquals("Остановить", ru.stopAction)
        assertEquals("Повторить для не найденных", ru.retryNotFoundLyricsShortButton)
        assertEquals("Повторить для ошибок", ru.retryFailedLyricsButton)
        assertEquals(
            "Проверено 3 из 10, загружено 2, не найдено 1, ошибок 0",
            ru.lyricsLiveDownloadStatus(checked = 3, total = 10, loaded = 2, notFound = 1, failed = 0)
        )
        assertEquals(
            "Загружено 5, не найдено 2, не удалось проверить 1",
            ru.lyricsDownloadCompleteSummary(loaded = 5, notFound = 2, failed = 1)
        )

        for (lang in AppLanguage.entries) {
            val s = stringsForLanguage(lang)
            assertTrue("lyricsDataStorageHint blank for $lang", s.lyricsDataStorageHint.isNotBlank())
            assertTrue("lyricsFindAndDownloadButton blank for $lang", s.lyricsFindAndDownloadButton.isNotBlank())
            assertTrue("stopAction blank for $lang", s.stopAction.isNotBlank())
            assertTrue("retryNotFoundLyricsButton blank for $lang", s.retryNotFoundLyricsButton.isNotBlank())
            assertTrue("retryNotFoundLyricsShortButton blank for $lang", s.retryNotFoundLyricsShortButton.isNotBlank())
            assertTrue("retryFailedLyricsButton blank for $lang", s.retryFailedLyricsButton.isNotBlank())
            assertTrue("deleteLyricsShortButton blank for $lang", s.deleteLyricsShortButton.isNotBlank())
            assertTrue("lyricsPreloadWaitingNetwork blank for $lang", s.lyricsPreloadWaitingNetwork.isNotBlank())
            assertTrue("notifLyricsAllAlreadyLoaded blank for $lang", s.notifLyricsAllAlreadyLoaded.isNotBlank())
            assertTrue("notifLyricsNoTracksAccess blank for $lang", s.notifLyricsNoTracksAccess.isNotBlank())
            assertTrue("notifLyricsNoNetwork blank for $lang", s.notifLyricsNoNetwork.isNotBlank())

            // Ensure "cache" / "кэш" is not used in lyrics data strings
            assertFalse("lyricsPreloadTitle contains cache in $lang: ${s.lyricsPreloadTitle}", s.lyricsPreloadTitle.contains("кэш", ignoreCase = true) || s.lyricsPreloadTitle.contains("cache", ignoreCase = true))
            assertFalse("lyricsClearCacheButton contains cache in $lang: ${s.lyricsClearCacheButton}", s.lyricsClearCacheButton.contains("кэш", ignoreCase = true) || s.lyricsClearCacheButton.contains("cache", ignoreCase = true))
            assertFalse("clearLyricsConfirmTitle contains cache in $lang: ${s.clearLyricsConfirmTitle}", s.clearLyricsConfirmTitle.contains("кэш", ignoreCase = true) || s.clearLyricsConfirmTitle.contains("cache", ignoreCase = true))

            val liveStatus = s.lyricsLiveDownloadStatus(
                checked = 7,
                total = 12,
                loaded = 4,
                notFound = 2,
                failed = 1
            )
            assertTrue("liveStatus should contain numbers in $lang: $liveStatus", liveStatus.contains("7") && liveStatus.contains("12") && liveStatus.contains("4") && liveStatus.contains("2") && liveStatus.contains("1"))

            val completeSummary = s.lyricsDownloadCompleteSummary(
                loaded = 6,
                notFound = 3,
                failed = 2
            )
            assertTrue("completeSummary should contain numbers in $lang: $completeSummary", completeSummary.contains("6") && completeSummary.contains("3") && completeSummary.contains("2"))
            assertFalse("completeSummary contains cache in $lang: $completeSummary", completeSummary.contains("кэш", ignoreCase = true) || completeSummary.contains("cache", ignoreCase = true))

            assertTrue("fontScaleLimitNotice blank for $lang", s.fontScaleLimitNotice.isNotBlank())
            assertTrue("respectSystemFontScaleTitle blank for $lang", s.respectSystemFontScaleTitle.isNotBlank())
            assertTrue("respectSystemFontScaleSubtitle blank for $lang", s.respectSystemFontScaleSubtitle.isNotBlank())

            assertTrue("lyricsPreloadWaitingWifi blank for $lang", s.lyricsPreloadWaitingWifi.isNotBlank())
            assertTrue("lyricsSearchLogTitle blank for $lang", s.lyricsSearchLogTitle.isNotBlank())
            assertTrue("lyricsSearchLogSubtitle blank for $lang", s.lyricsSearchLogSubtitle.isNotBlank())
            assertTrue("copyAction blank for $lang", s.copyAction.isNotBlank())
            assertTrue("lyricsLogCopiedToast blank for $lang", s.lyricsLogCopiedToast.isNotBlank())
            assertTrue("lyricsLogEmptyText blank for $lang", s.lyricsLogEmptyText.isNotBlank())
            assertTrue("lyricsCompareProfilesAction blank for $lang", s.lyricsCompareProfilesAction.isNotBlank())
            assertTrue("lyricsCompareRunningText blank for $lang", s.lyricsCompareRunningText.isNotBlank())
            val cmpSummary = s.lyricsCompareResultSummary(total = 30, matched = 29, diffs = 1)
            assertTrue(
                "lyricsCompareResultSummary should contain numbers in $lang: $cmpSummary",
                cmpSummary.contains("30") && cmpSummary.contains("29") && cmpSummary.contains("1")
            )

            assertTrue("glowColorSubheader blank for $lang", s.glowColorSubheader.isNotBlank())
            for (themeMode in com.dentarune.player.data.model.AppThemeMode.entries) {
                val title = s.appThemeModeTitle(themeMode)
                val subtitle = s.appThemeModeSubtitle(themeMode)
                assertTrue("appThemeModeTitle blank for $lang/$themeMode", title.isNotBlank())
                assertTrue("appThemeModeSubtitle blank for $lang/$themeMode", subtitle.isNotBlank())
            }

            // Background lyrics download & brightness localization keys across all 12 languages
            assertTrue("autoDownloadChargingIdleOnlyTitle blank for $lang", s.autoDownloadChargingIdleOnlyTitle.isNotBlank())
            assertTrue("retryAbandonedLyricsButton blank for $lang", s.retryAbandonedLyricsButton.isNotBlank())
            val lookupSum = s.lyricsLookupStateSummary(found = 12, awaitingRetry = 4, abandoned = 2)
            assertTrue(
                "lyricsLookupStateSummary should contain numbers in $lang: $lookupSum",
                lookupSum.contains("12") && lookupSum.contains("4") && lookupSum.contains("2")
            )
            val runSummaryLine = s.lyricsRunLogSummaryLine(
                mode = "AUTO",
                tracksChecked = 25,
                requestsCount = 40,
                durationSec = 18,
                stopReasonCode = "TRACK_LIMIT"
            )
            assertTrue(
                "lyricsRunLogSummaryLine should contain numbers in $lang: $runSummaryLine",
                runSummaryLine.contains("25") && runSummaryLine.contains("40") && runSummaryLine.contains("18")
            )
            assertTrue("playerCoverBrightnessLabel blank for $lang", s.playerCoverBrightnessLabel.isNotBlank())

            // Profile, Welcome Greeting, Friends & LAN Discovery/Visibility strings
            assertTrue("catProfileAndFriends blank for $lang", s.catProfileAndFriends.isNotBlank())
            assertTrue("profileSectionTitle blank for $lang", s.profileSectionTitle.isNotBlank())
            assertTrue("profileSectionSubtitle blank for $lang", s.profileSectionSubtitle.isNotBlank())
            assertTrue("profileDisplayNameLabel blank for $lang", s.profileDisplayNameLabel.isNotBlank())
            assertTrue("profileDisplayNamePlaceholder blank for $lang", s.profileDisplayNamePlaceholder.isNotBlank())
            assertTrue("profileAvatarChangeButton blank for $lang", s.profileAvatarChangeButton.isNotBlank())
            assertTrue("profileAvatarResetButton blank for $lang", s.profileAvatarResetButton.isNotBlank())
            assertTrue("profileGoogleEmailLabel blank for $lang", s.profileGoogleEmailLabel.isNotBlank())
            assertTrue("profileGoogleEmailPlaceholder blank for $lang", s.profileGoogleEmailPlaceholder.isNotBlank())
            assertTrue("profileDeviceIdLabel blank for $lang", s.profileDeviceIdLabel.isNotBlank())
            assertTrue("profileDeviceIdCopiedToast blank for $lang", s.profileDeviceIdCopiedToast.isNotBlank())
            assertTrue("profileWelcomeGreetingTitle blank for $lang", s.profileWelcomeGreetingTitle.isNotBlank())
            assertTrue("profileWelcomeGreetingSubtitle blank for $lang", s.profileWelcomeGreetingSubtitle.isNotBlank())
            assertTrue("welcomeGreetingTitle missing name for $lang", s.welcomeGreetingTitle("Alex").contains("Alex"))
            assertTrue("welcomeGreetingSubtitle blank for $lang", s.welcomeGreetingSubtitle.isNotBlank())
            assertTrue("profileSavedNotificationTitle blank for $lang", s.profileSavedNotificationTitle.isNotBlank())
            assertTrue("friendsSectionTitle blank for $lang", s.friendsSectionTitle.isNotBlank())
            assertTrue("friendsAddPlaceholder blank for $lang", s.friendsAddPlaceholder.isNotBlank())
            assertTrue("friendsAddNamePlaceholder blank for $lang", s.friendsAddNamePlaceholder.isNotBlank())
            assertTrue("friendsAddButton blank for $lang", s.friendsAddButton.isNotBlank())
            assertTrue("friendsEmptyHint blank for $lang", s.friendsEmptyHint.isNotBlank())
            assertTrue("friendsAddedToast blank for $lang", s.friendsAddedToast.isNotBlank())
            assertTrue("friendsAddActionShort blank for $lang", s.friendsAddActionShort.isNotBlank())
            assertTrue("friendsAlreadyAddedBadge blank for $lang", s.friendsAlreadyAddedBadge.isNotBlank())
            assertTrue("lanFriendsOnlineTitle blank for $lang", s.lanFriendsOnlineTitle.isNotBlank())
            assertTrue("lanFriendsOnlineEmpty blank for $lang", s.lanFriendsOnlineEmpty.isNotBlank())
            assertTrue("lanListenTogetherWithFriendButton blank for $lang", s.lanListenTogetherWithFriendButton.isNotBlank())
            assertTrue("lanOpenRoomsTitle blank for $lang", s.lanOpenRoomsTitle.isNotBlank())
            assertTrue("lanOpenRoomsEmpty blank for $lang", s.lanOpenRoomsEmpty.isNotBlank())
            assertTrue("lanRoomVisibilityLabel blank for $lang", s.lanRoomVisibilityLabel.isNotBlank())
            assertTrue("lanRoomVisibilityOpenTitle blank for $lang", s.lanRoomVisibilityOpenTitle.isNotBlank())
            assertTrue("lanRoomVisibilityOpenDesc blank for $lang", s.lanRoomVisibilityOpenDesc.isNotBlank())
            assertTrue("lanRoomVisibilityPrivateTitle blank for $lang", s.lanRoomVisibilityPrivateTitle.isNotBlank())
            assertTrue("lanRoomVisibilityPrivateDesc blank for $lang", s.lanRoomVisibilityPrivateDesc.isNotBlank())
            assertTrue("lanPrivateRoomEnterCodeHint blank for $lang", s.lanPrivateRoomEnterCodeHint.isNotBlank())
            assertTrue("lanFriendJoinDeniedTitle blank for $lang", s.lanFriendJoinDeniedTitle.isNotBlank())
            assertTrue("lanFriendJoinDeniedSubtitle blank for $lang", s.lanFriendJoinDeniedSubtitle.isNotBlank())
            assertTrue("lanInviteSentTitle blank for $lang", s.lanInviteSentTitle.isNotBlank())
            assertTrue("lanIncomingInviteTitle missing name for $lang", s.lanIncomingInviteTitle("Alex").contains("Alex"))
            assertTrue("lanIncomingInviteSubtitle blank for $lang", s.lanIncomingInviteSubtitle.isNotBlank())

            // Google Drive & Cloud strings across all 12 languages
            assertTrue("catGoogleDrive blank for $lang", s.catGoogleDrive.isNotBlank())
            assertTrue("driveSectionSubtitle blank for $lang", s.driveSectionSubtitle.isNotBlank())
            assertTrue("driveTokenSignInToggle blank for $lang", s.driveTokenSignInToggle.isNotBlank())
            assertTrue("driveTokenInputPlaceholder blank for $lang", s.driveTokenInputPlaceholder.isNotBlank())
            assertTrue("driveTokenConnectButton blank for $lang", s.driveTokenConnectButton.isNotBlank())
            assertTrue("driveSignOutButton blank for $lang", s.driveSignOutButton.isNotBlank())
            assertTrue("driveConnectedStatusTitle blank for $lang", s.driveConnectedStatusTitle.isNotBlank())
            assertTrue("driveSignedOutTitle blank for $lang", s.driveSignedOutTitle.isNotBlank())
            assertTrue("driveAuthFailedTitle blank for $lang", s.driveAuthFailedTitle.isNotBlank())
            assertTrue("driveSyncNowButton blank for $lang", s.driveSyncNowButton.isNotBlank())
            val syncProg = s.driveSyncProgressLabel(3, 10)
            assertTrue("driveSyncProgressLabel missing numbers for $lang: $syncProg", syncProg.contains("3") && syncProg.contains("10"))
            val syncSum = s.driveSyncCompletedSummary(5, 2, 1)
            assertTrue("driveSyncCompletedSummary missing numbers for $lang: $syncSum", syncSum.contains("5") && syncSum.contains("2") && syncSum.contains("1"))
            assertTrue("driveOpenCloudLibraryButton blank for $lang", s.driveOpenCloudLibraryButton.isNotBlank())
            assertTrue("driveCloudLibrarySubtitle blank for $lang", s.driveCloudLibrarySubtitle.isNotBlank())
            assertTrue("driveCloudRefreshButton blank for $lang", s.driveCloudRefreshButton.isNotBlank())
            assertTrue("driveCloudEmptyHint blank for $lang", s.driveCloudEmptyHint.isNotBlank())
            assertTrue("driveDownloadTrackButton blank for $lang", s.driveDownloadTrackButton.isNotBlank())
            val dlProg = s.driveDownloadingProgressLabel(2, 6)
            assertTrue("driveDownloadingProgressLabel missing numbers for $lang: $dlProg", dlProg.contains("2") && dlProg.contains("6"))
            assertTrue("driveDownloadCompletedTitle blank for $lang", s.driveDownloadCompletedTitle.isNotBlank())
            assertTrue("driveDownloadFailedTitle blank for $lang", s.driveDownloadFailedTitle.isNotBlank())
            assertTrue("driveSyncFailedTitle blank for $lang", s.driveSyncFailedTitle.isNotBlank())
            assertTrue("driveReleasesSectionTitle blank for $lang", s.driveReleasesSectionTitle.isNotBlank())
            assertTrue("driveNoIncludedReleasesHint blank for $lang", s.driveNoIncludedReleasesHint.isNotBlank())
            assertTrue("driveNoMatchingFilterHint blank for $lang", s.driveNoMatchingFilterHint.isNotBlank())
            assertTrue("driveDownloadWholeReleaseButton blank for $lang", s.driveDownloadWholeReleaseButton.isNotBlank())

            // Stats refresh, Cast / Listen Together mode chooser & Dentarune Cast strings
            assertTrue("statsRefreshAction blank for $lang", s.statsRefreshAction.isNotBlank())
            assertTrue("networkModesDialogTitle blank for $lang", s.networkModesDialogTitle.isNotBlank())
            assertTrue("networkModesDialogSubtitle blank for $lang", s.networkModesDialogSubtitle.isNotBlank())
            assertTrue("castModeTitle blank for $lang", s.castModeTitle.isNotBlank())
            assertTrue("castModeSubtitle blank for $lang", s.castModeSubtitle.isNotBlank())
            assertTrue("listenTogetherModeTitle blank for $lang", s.listenTogetherModeTitle.isNotBlank())
            assertTrue("listenTogetherModeSubtitle blank for $lang", s.listenTogetherModeSubtitle.isNotBlank())
            assertTrue("modeActiveBadge blank for $lang", s.modeActiveBadge.isNotBlank())
            assertTrue("castSheetTitle blank for $lang", s.castSheetTitle.isNotBlank())
            assertTrue("castSheetSubtitle blank for $lang", s.castSheetSubtitle.isNotBlank())
            assertTrue("castActiveBannerTitle blank for $lang", s.castActiveBannerTitle.isNotBlank())
            assertTrue("castConnectedToLabel missing name for $lang", s.castConnectedToLabel("Arch PC", "Linux").contains("Arch PC"))
            assertTrue("castVolumeLabel blank for $lang", s.castVolumeLabel.isNotBlank())
            assertTrue("castDisconnectButton blank for $lang", s.castDisconnectButton.isNotBlank())
            assertTrue("castDiscoveredReceiversTitle blank for $lang", s.castDiscoveredReceiversTitle.isNotBlank())
            assertTrue("castSearchingReceiversHint blank for $lang", s.castSearchingReceiversHint.isNotBlank())
            assertTrue("castOneClickButton blank for $lang", s.castOneClickButton.isNotBlank())
            assertTrue("castTrustedOrGoogleBadge blank for $lang", s.castTrustedOrGoogleBadge.isNotBlank())
            assertTrue("castCodeInputSectionTitle blank for $lang", s.castCodeInputSectionTitle.isNotBlank())
            assertTrue("castCodeInputPlaceholder blank for $lang", s.castCodeInputPlaceholder.isNotBlank())
            assertTrue("castConnectByCodeButton blank for $lang", s.castConnectByCodeButton.isNotBlank())
            assertTrue("castRefreshDiscoveryButton blank for $lang", s.castRefreshDiscoveryButton.isNotBlank())
            assertTrue("castPlatformLinuxPc blank for $lang", s.castPlatformLinuxPc.isNotBlank())
            assertTrue("castPlatformWindowsPc blank for $lang", s.castPlatformWindowsPc.isNotBlank())
            assertTrue("castPlatformAndroidTv blank for $lang", s.castPlatformAndroidTv.isNotBlank())
            assertTrue("notifCastStartedTitle missing name for $lang", s.notifCastStartedTitle("TV").contains("TV"))
            assertTrue("notifCastStoppedTitle blank for $lang", s.notifCastStoppedTitle.isNotBlank())
            assertTrue("notifCastFailedTitle missing reason for $lang", s.notifCastFailedTitle("Timeout").contains("Timeout"))
        }

        // Verify Russian theme and lyrics status titles and labels
        assertEquals("Тёмная", ru.appThemeModeTitle(com.dentarune.player.data.model.AppThemeMode.DARK_COVER))
        assertEquals("Фон плеера цвета обложки", ru.appThemeModeSubtitle(com.dentarune.player.data.model.AppThemeMode.DARK_COVER))
        assertEquals("Тёмная, высокая контрастность", ru.appThemeModeTitle(com.dentarune.player.data.model.AppThemeMode.DARK_CONTRAST))
        assertEquals("Чёрный фон и подсветка по бокам", ru.appThemeModeSubtitle(com.dentarune.player.data.model.AppThemeMode.DARK_CONTRAST))
        assertEquals("Светлая", ru.appThemeModeTitle(com.dentarune.player.data.model.AppThemeMode.LIGHT_COVER))
        assertEquals("Фон плеера цвета обложки", ru.appThemeModeSubtitle(com.dentarune.player.data.model.AppThemeMode.LIGHT_COVER))
        assertEquals("Светлая, высокая контрастность", ru.appThemeModeTitle(com.dentarune.player.data.model.AppThemeMode.LIGHT_CONTRAST))
        assertEquals("Белый фон и подсветка по бокам", ru.appThemeModeSubtitle(com.dentarune.player.data.model.AppThemeMode.LIGHT_CONTRAST))
        assertEquals("Яркость фона плеера", ru.playerCoverBrightnessLabel)
        assertEquals("Проверить и заброшенные", ru.retryAbandonedLyricsButton)
        assertEquals(
            "Найдено 10, ожидают повторной проверки 3, заброшено 1",
            ru.lyricsLookupStateSummary(found = 10, awaitingRetry = 3, abandoned = 1)
        )
    }

    @Test
    fun task3_formatTracksCount41_andPluralFormsAcrossAll12Languages_neverFallbackToRussian() {
        val cyrillicRegex = Regex("""[А-Яа-яЁё]""")
        val testQuantities = listOf(1, 2, 5, 11, 21, 41)

        val unknownArtistAlbum = com.dentarune.player.data.model.Album(
            id = 1L,
            title = "<unknown>",
            artist = "Неизвестный исполнитель",
            trackCount = 41,
            albumArtUri = null
        )
        val systemFavPlaylist = com.dentarune.player.data.model.Playlist(
            id = -1L,
            title = "Избранное",
            coverUri = null,
            trackIds = listOf(1L, 2L),
            isSystemFavorites = true
        )

        for (lang in AppLanguage.entries) {
            val s = stringsForLanguage(lang)
            for (q in testQuantities) {
                val formatted = s.formatTracksCount(q)
                assertTrue("formatTracksCount($q) blank for $lang", formatted.isNotBlank())
                assertTrue("formatTracksCount($q) missing number $q for $lang: $formatted", formatted.contains(q.toString()))
                if (lang != AppLanguage.RU) {
                    assertFalse(
                        "formatTracksCount($q) for $lang must not contain Cyrillic: $formatted",
                        cyrillicRegex.containsMatchIn(formatted)
                    )
                }
            }

            // Verify Album.localizedTitle / localizedArtist and Playlist.localizedTitle
            val locAlbumTitle = unknownArtistAlbum.localizedTitle(s)
            val locAlbumArtist = unknownArtistAlbum.localizedArtist(s)
            val locFavTitle = systemFavPlaylist.localizedTitle(s)
            if (lang != AppLanguage.RU) {
                assertFalse("localizedTitle for $lang has Cyrillic: $locAlbumTitle", cyrillicRegex.containsMatchIn(locAlbumTitle))
                assertFalse("localizedArtist for $lang has Cyrillic: $locAlbumArtist", cyrillicRegex.containsMatchIn(locAlbumArtist))
                assertFalse("Playlist.localizedTitle for $lang has Cyrillic: $locFavTitle", cyrillicRegex.containsMatchIn(locFavTitle))
            }
        }

        // Specific checks for 41 across key languages
        assertEquals("41 трек", stringsForLanguage(AppLanguage.RU).formatTracksCount(41))
        assertEquals("41 tracks", stringsForLanguage(AppLanguage.EN).formatTracksCount(41))
        assertEquals("41 Titel", stringsForLanguage(AppLanguage.DE).formatTracksCount(41))
        assertEquals("41 utworów", stringsForLanguage(AppLanguage.PL).formatTracksCount(41))
    }
}