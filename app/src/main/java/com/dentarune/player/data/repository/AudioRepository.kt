package com.dentarune.player.data.repository

import android.content.ContentUris
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.dentarune.player.data.model.Album
import com.dentarune.player.data.model.computeCanonicalAlbumId
import com.dentarune.player.data.model.formatCombinedAlbumArtists
import com.dentarune.player.data.model.normalizeForSingleComparison
import com.dentarune.player.data.model.parseCdTrackNumber
import com.dentarune.player.data.model.resolveDownloadedLanTrackAlbumTitle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import com.dentarune.player.data.model.AlbumSortField
import com.dentarune.player.data.model.AppThemeMode
import com.dentarune.player.data.model.Artist
import com.dentarune.player.data.model.ArtistSortField
import com.dentarune.player.data.model.AudioFolder
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.GlowThemeMode
import com.dentarune.player.data.model.LastTrackSnapshot
import com.dentarune.player.data.model.ListeningStatisticsSummary
import com.dentarune.player.data.model.PlaySessionRecord
import com.dentarune.player.data.model.Playlist
import com.dentarune.player.data.model.PlaylistSortField
import com.dentarune.player.data.model.SortOrder
import com.dentarune.player.data.model.SortScheme
import com.dentarune.player.data.model.FriendEntry
import com.dentarune.player.data.model.UserProfile
import java.util.Locale
import java.util.UUID
import com.dentarune.player.data.lyrics.ChartLyricsProvider
import com.dentarune.player.data.lyrics.EmbeddedTagLyricsProvider
import com.dentarune.player.data.lyrics.KugouLyricsProvider
import com.dentarune.player.data.lyrics.LocalFileLyricsProvider
import com.dentarune.player.data.lyrics.LookupProfile
import com.dentarune.player.data.lyrics.LrcLibGetProvider
import com.dentarune.player.data.lyrics.LrcLibSearchProvider
import com.dentarune.player.data.lyrics.LyricsCandidate
import com.dentarune.player.data.lyrics.LyricsCircuitBreaker
import com.dentarune.player.data.lyrics.LyricsHostRateLimiter
import com.dentarune.player.data.lyrics.LyricsLookupContextHolder
import com.dentarune.player.data.lyrics.LyricsNormalizer
import com.dentarune.player.data.lyrics.LyricsOvhProvider
import com.dentarune.player.data.lyrics.LyricsProfileComparisonReport
import com.dentarune.player.data.lyrics.LyricsProfileDivergenceItem
import com.dentarune.player.data.lyrics.LyricsProvider
import com.dentarune.player.data.lyrics.LyricsScriptDetector
import com.dentarune.player.data.lyrics.LyricsSearchTraceLogger
import com.dentarune.player.data.lyrics.NetEaseLyricsProvider
import com.dentarune.player.data.lyrics.ProviderResult
import com.dentarune.player.data.lyrics.QqMusicLyricsProvider
import com.dentarune.player.data.lyrics.RankedLyricsAlternative
import com.dentarune.player.data.model.LyricsDownloadSummary
import com.dentarune.player.data.model.LyricsFetchStatus
import com.dentarune.player.data.model.StatRankItem
import com.dentarune.player.data.model.StatsPeriod
import com.dentarune.player.data.model.TimedLyric
import com.dentarune.player.data.model.TimedWord
import com.dentarune.player.data.model.TrackLyricsResult
import com.dentarune.player.data.model.TrackSortField
import com.dentarune.player.data.model.sortedForAlbum
import com.dentarune.player.ui.i18n.AppLanguage
import com.dentarune.player.ui.i18n.SystemLocaleBridge
import com.dentarune.player.ui.i18n.stringsForLanguage
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import com.dentarune.player.data.db.AppDatabase
import com.dentarune.player.data.db.LyricsLookupDao
import com.dentarune.player.data.db.LyricsLookupStateEntity
import com.dentarune.player.data.db.LyricsLookupStatus
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlin.math.abs

data class ArtistImageCandidate(
    val imageUrl: String,
    val sourceName: String,
    val title: String
)

data class LanFolderScanResult(
    val primaryTrack: AudioTrack?,
    val folderTracks: List<AudioTrack>,
    val folderPath: String?
)

class AudioRepository(internal val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("music_player_prefs", Context.MODE_PRIVATE)

    val lyricsLookupDao: LyricsLookupDao =
        AppDatabase.getInstance(context).lyricsLookupDao()

    private val lookupStateCache = java.util.concurrent.ConcurrentHashMap<Long, LyricsLookupStateEntity>()

    private val favoriteIds: MutableSet<Long> =
        java.util.concurrent.ConcurrentHashMap.newKeySet<Long>().apply {
            prefs.getStringSet("favorites", emptySet())
                ?.mapNotNull { it.toLongOrNull() }
                ?.let { addAll(it) }
        }

    @Volatile
    private var favoritesCacheInitialized: Boolean = true

    @Volatile
    private var cachedLastSnapshot: LastTrackSnapshot? = null

    val safeFileWriter: com.dentarune.player.data.metadata.SafeFileWriter by lazy {
        com.dentarune.player.data.metadata.SafeFileWriter(context)
    }

    val tagEngine: com.dentarune.player.data.metadata.TagEngine by lazy {
        com.dentarune.player.data.metadata.TagEngine(context, safeFileWriter)
    }

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val cachedOfflineLyricsCount = java.util.concurrent.atomic.AtomicInteger(0)
    private val cachedOfflineLyricsSize = java.util.concurrent.atomic.AtomicLong(0L)
    @Volatile
    private var offlineLyricsStatsInitialized = false
    private val offlineLyricsIndexLock = Any()
    private val offlineLyricsTrackIds: MutableSet<Long> =
        java.util.concurrent.ConcurrentHashMap.newKeySet()
    private val pinnedLyricsTrackIds: MutableSet<Long> =
        java.util.concurrent.ConcurrentHashMap.newKeySet()

    @Volatile
    private var lyricsStateLoaded = false

    @Volatile
    private var legacyLyricsPrefsMigrationDone = false

    private val audioFormatDiskPrefs: SharedPreferences =
        context.getSharedPreferences("audio_format_disk_cache_v1", Context.MODE_PRIVATE)

    init {
        syncFavoriteIdsFromPrefs()
        LyricsSearchTraceLogger.init(context.filesDir)
        migrateLegacyStagingLyricsIfNeeded()
        repoScope.launch {
            initAndMigrateLyricsLookupStateInternal()
            initOfflineLyricsStats()
            preloadAudioFormatDiskCache()
            runCatching { safeFileWriter.recoverPendingTransactions() }
        }
    }

    private fun ensureOfflineLyricsIndexLoaded() {
        if (!offlineLyricsStatsInitialized) {
            initOfflineLyricsStats()
        }
    }

    private fun initOfflineLyricsStats() {
        synchronized(offlineLyricsIndexLock) {
            try {
                val files = offlineLyricsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
                var count = 0
                var size = 0L
                val foundTrackIds = HashSet<Long>()
                val foundPinnedIds = HashSet<Long>()
                files?.forEach { file ->
                    val len = file.length()
                    if (len > 0L) {
                        count++
                        size += len
                        val trackId = file.name.removePrefix("lyrics_").removeSuffix(".json").toLongOrNull()
                        if (trackId != null) {
                            foundTrackIds.add(trackId)
                            val isPinned = lookupStateCache[trackId]?.status == LyricsLookupStatus.USER_PINNED ||
                                lyricsResultCache[trackId]?.isPinned == true ||
                                loadLyricsFromFile(file)?.isPinned == true
                            if (isPinned) {
                                foundPinnedIds.add(trackId)
                            }
                        }
                    }
                }
                offlineLyricsTrackIds.clear()
                offlineLyricsTrackIds.addAll(foundTrackIds)
                pinnedLyricsTrackIds.clear()
                pinnedLyricsTrackIds.addAll(foundPinnedIds)
                cachedOfflineLyricsCount.set(count)
                cachedOfflineLyricsSize.set(size)
                offlineLyricsStatsInitialized = true
            } catch (_: Exception) {}
        }
    }

    fun getMinTrackDurationSec(): Int = prefs.getInt("min_track_duration_sec", 15).coerceIn(5, 60)

    fun setMinTrackDurationSec(sec: Int) {
        prefs.edit().putInt("min_track_duration_sec", sec.coerceIn(5, 60)).apply()
    }

    fun getDetailOpenModeName(): String =
        prefs.getString("detail_open_mode", "FULL_SCREEN") ?: "FULL_SCREEN"

    fun setDetailOpenModeName(modeName: String) {
        prefs.edit().putString("detail_open_mode", modeName).apply()
    }

    fun getIncludedFolderPaths(allFolderPaths: Set<String>): Set<String> {
        if (!prefs.contains("included_folder_paths")) {
            return allFolderPaths
        }
        val saved = prefs.getStringSet("included_folder_paths", null) ?: return allFolderPaths
        return HashSet(saved)
    }

    fun setIncludedFolderPaths(paths: Set<String>) {
        prefs.edit().putStringSet("included_folder_paths", HashSet(paths)).apply()
    }

    fun hasUserConfirmedLanguage(): Boolean =
        prefs.getBoolean("app_language_confirmed", false)

    fun getAppLanguage(): AppLanguage {
        val saved = prefs.getString("app_language", null)
        return if (saved != null) {
            val resolved = AppLanguage.fromCode(saved)
            if (!saved.equals(resolved.code, ignoreCase = true)) {
                prefs.edit().putString("app_language", resolved.code).apply()
            }
            resolved
        } else {
            SystemLocaleBridge.detectSystemLanguage()
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        prefs.edit()
            .putString("app_language", language.code)
            .putBoolean("app_language_confirmed", true)
            .apply()
    }

    private fun currentStrings() = stringsForLanguage(getAppLanguage())

    fun getGlowThemeMode(): GlowThemeMode {
        val raw = prefs.getString("glow_theme_mode", GlowThemeMode.DYNAMIC_COVER.name)
            ?: GlowThemeMode.DYNAMIC_COVER.name
        val migratedColor: Int? = when (raw) {
            "CYBER_NEON" -> 0xFF9D4EDD.toInt()
            "SAPPHIRE_BLUE" -> 0xFF3B82F6.toInt()
            "EMERALD_MINT" -> 0xFF10B981.toInt()
            "RUBY_CRIMSON" -> 0xFFF43F5E.toInt()
            "MONOCHROME_WHITE" -> 0xFFE2E8F0.toInt()
            else -> null
        }
        if (migratedColor != null) {
            prefs.edit()
                .putString("glow_theme_mode", GlowThemeMode.CUSTOM_COLOR.name)
                .putInt("custom_theme_color_argb", migratedColor)
                .putFloat("custom_theme_brightness", 1.0f)
                .apply()
            return GlowThemeMode.CUSTOM_COLOR
        }
        return when (raw) {
            GlowThemeMode.CUSTOM_COLOR.name -> GlowThemeMode.CUSTOM_COLOR
            GlowThemeMode.DYNAMIC_COVER.name -> GlowThemeMode.DYNAMIC_COVER
            else -> GlowThemeMode.DYNAMIC_COVER
        }
    }

    fun setGlowThemeMode(mode: GlowThemeMode) {
        prefs.edit().putString("glow_theme_mode", mode.name).apply()
    }

    fun getAppThemeMode(): AppThemeMode {
        val raw = prefs.getString(APP_THEME_MODE_KEY, AppThemeMode.DARK_CONTRAST.name)
            ?: AppThemeMode.DARK_CONTRAST.name
        return runCatching { AppThemeMode.valueOf(raw) }.getOrDefault(AppThemeMode.DARK_CONTRAST)
    }

    fun setAppThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(APP_THEME_MODE_KEY, mode.name).apply()
    }

    fun getCustomThemeColorArgb(): Int =
        prefs.getInt("custom_theme_color_argb", 0xFF9D4EDD.toInt())

    fun setCustomThemeColorArgb(argb: Int) {
        prefs.edit().putInt("custom_theme_color_argb", argb).apply()
    }

    fun getCustomThemeBrightness(): Float =
        prefs.getFloat("custom_theme_brightness", 1.0f).coerceIn(0.2f, 1.0f)

    fun setCustomThemeBrightness(brightness: Float) {
        prefs.edit().putFloat("custom_theme_brightness", brightness.coerceIn(0.2f, 1.0f)).apply()
    }

    fun getPlayerCoverBrightnessPercent(): Int {
        if (prefs.contains("player_cover_brightness")) {
            val rawOldMultiplier = prefs.getFloat("player_cover_brightness", 1.0f)
            val migratedPercent = com.dentarune.player.ui.theme.coverBrightnessMultiplierToPercent(rawOldMultiplier)
            prefs.edit()
                .putInt("player_cover_brightness_percent", migratedPercent)
                .remove("player_cover_brightness")
                .remove("has_migrated_cover_brightness_150")
                .commit()
            return migratedPercent
        }
        val rawPercent = prefs.getInt("player_cover_brightness_percent", 50)
        val clampedPercent = rawPercent.coerceIn(0, 100)
        if (rawPercent != clampedPercent) {
            prefs.edit().putInt("player_cover_brightness_percent", clampedPercent).commit()
        }
        return clampedPercent
    }

    fun setPlayerCoverBrightnessPercent(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        prefs.edit()
            .putInt("player_cover_brightness_percent", clamped)
            .remove("player_cover_brightness")
            .remove("has_migrated_cover_brightness_150")
            .commit()
    }

    fun getPlayerCoverBrightness(): Float {
        return com.dentarune.player.ui.theme.coverBrightnessPercentToMultiplier(getPlayerCoverBrightnessPercent())
    }

    fun setPlayerCoverBrightness(brightness: Float) {
        setPlayerCoverBrightnessPercent(
            com.dentarune.player.ui.theme.coverBrightnessMultiplierToPercent(brightness)
        )
    }

    fun getCrossfadeSec(): Int = prefs.getInt("crossfade_sec", 0).coerceIn(0, 12)

    fun setCrossfadeSec(sec: Int) {
        prefs.edit().putInt("crossfade_sec", sec.coerceIn(0, 12)).apply()
    }

    fun isVolumeNormalizationEnabled(): Boolean =
        prefs.getBoolean("volume_normalization_enabled", false)

    fun setVolumeNormalizationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("volume_normalization_enabled", enabled).apply()
    }

    fun getVolumeNormalizationPreset(): com.dentarune.player.data.model.VolumeNormalizationPreset {
        val raw = prefs.getString("volume_normalization_preset", null)
        return com.dentarune.player.data.model.VolumeNormalizationPreset.entries.firstOrNull { it.name == raw }
            ?: com.dentarune.player.data.model.VolumeNormalizationPreset.NORMAL
    }

    fun setVolumeNormalizationPreset(preset: com.dentarune.player.data.model.VolumeNormalizationPreset) {
        prefs.edit().putString("volume_normalization_preset", preset.name).apply()
    }

    fun getRespectSystemFontScale(): Boolean =
        prefs.getBoolean("respect_system_font_scale", false)

    fun setRespectSystemFontScale(enabled: Boolean) {
        prefs.edit().putBoolean("respect_system_font_scale", enabled).apply()
    }

    fun getSavedRepeatMode(): com.dentarune.player.data.model.RepeatMode {
        val raw = prefs.getString("repeat_mode_v2", com.dentarune.player.data.model.RepeatMode.CONTINUE.name)
            ?: com.dentarune.player.data.model.RepeatMode.CONTINUE.name
        return runCatching { com.dentarune.player.data.model.RepeatMode.valueOf(raw) }
            .getOrDefault(com.dentarune.player.data.model.RepeatMode.CONTINUE)
    }

    fun setSavedRepeatMode(mode: com.dentarune.player.data.model.RepeatMode) {
        prefs.edit().putString("repeat_mode_v2", mode.name).apply()
    }

    fun getCoverGlowIntensity(): Float =
        prefs.getFloat("cover_glow_intensity", 0.80f).coerceIn(0.0f, 1.0f)

    fun setCoverGlowIntensity(value: Float) {
        prefs.edit().putFloat("cover_glow_intensity", value.coerceIn(0.0f, 1.0f)).apply()
    }

    fun getLanAutoApproveTrackSend(): Boolean =
        prefs.getBoolean("lan_auto_approve_track_send", false)

    fun setLanAutoApproveTrackSend(enabled: Boolean) {
        prefs.edit().putBoolean("lan_auto_approve_track_send", enabled).apply()
    }

    fun getLanDownloadFolderUri(): String? =
        prefs.getString("lan_download_folder_uri", null)?.takeIf { it.isNotBlank() }

    fun setLanDownloadFolderUri(uri: String?) {
        prefs.edit().apply {
            if (uri.isNullOrBlank()) {
                remove("lan_download_folder_uri")
            } else {
                putString("lan_download_folder_uri", uri)
            }
        }.apply()
    }

    fun getContinueMatchStrategy(): com.dentarune.player.data.model.ContinueMatchStrategy {
        val raw = prefs.getString("continue_match_strategy", com.dentarune.player.data.model.ContinueMatchStrategy.SAME_ARTISTS.name)
            ?: com.dentarune.player.data.model.ContinueMatchStrategy.SAME_ARTISTS.name
        return when (raw) {
            "SAME_ARTISTS" -> com.dentarune.player.data.model.ContinueMatchStrategy.SAME_ARTISTS
            "ALL_LIBRARY", "SMART_MIX", "RANDOM_LIBRARY", "FAVORITES_AND_TOP" -> com.dentarune.player.data.model.ContinueMatchStrategy.ALL_LIBRARY
            "SAME_GENRES", "SIMILAR_GENRE_ERA" -> com.dentarune.player.data.model.ContinueMatchStrategy.SAME_GENRES
            else -> runCatching { com.dentarune.player.data.model.ContinueMatchStrategy.valueOf(raw) }
                .getOrDefault(com.dentarune.player.data.model.ContinueMatchStrategy.SAME_ARTISTS)
        }
    }

    fun setContinueMatchStrategy(strategy: com.dentarune.player.data.model.ContinueMatchStrategy) {
        prefs.edit().putString("continue_match_strategy", strategy.name).apply()
    }

    fun getContinueExhaustedAction(): com.dentarune.player.data.model.ContinueExhaustedAction {
        val raw = prefs.getString("continue_exhausted_action", com.dentarune.player.data.model.ContinueExhaustedAction.REPEAT_COMBINED_QUEUE.name)
            ?: com.dentarune.player.data.model.ContinueExhaustedAction.REPEAT_COMBINED_QUEUE.name
        return runCatching { com.dentarune.player.data.model.ContinueExhaustedAction.valueOf(raw) }
            .getOrDefault(com.dentarune.player.data.model.ContinueExhaustedAction.REPEAT_COMBINED_QUEUE)
    }

    fun setContinueExhaustedAction(action: com.dentarune.player.data.model.ContinueExhaustedAction) {
        prefs.edit().putString("continue_exhausted_action", action.name).apply()
    }

    fun getSortScheme(): SortScheme {
        return SortScheme(
            trackSortField = runCatching { TrackSortField.valueOf(prefs.getString("sort_track_field", null) ?: TrackSortField.TITLE.name) }.getOrDefault(TrackSortField.TITLE),
            trackSortOrder = runCatching { SortOrder.valueOf(prefs.getString("sort_track_order", null) ?: SortOrder.ASC.name) }.getOrDefault(SortOrder.ASC),
            albumSortField = runCatching { AlbumSortField.valueOf(prefs.getString("sort_album_field", null) ?: AlbumSortField.TITLE.name) }.getOrDefault(AlbumSortField.TITLE),
            albumSortOrder = runCatching { SortOrder.valueOf(prefs.getString("sort_album_order", null) ?: SortOrder.ASC.name) }.getOrDefault(SortOrder.ASC),
            artistSortField = runCatching { ArtistSortField.valueOf(prefs.getString("sort_artist_field", null) ?: ArtistSortField.NAME.name) }.getOrDefault(ArtistSortField.NAME),
            artistSortOrder = runCatching { SortOrder.valueOf(prefs.getString("sort_artist_order", null) ?: SortOrder.ASC.name) }.getOrDefault(SortOrder.ASC),
            playlistSortField = runCatching { PlaylistSortField.valueOf(prefs.getString("sort_playlist_field", null) ?: PlaylistSortField.CUSTOM.name) }.getOrDefault(PlaylistSortField.CUSTOM),
            playlistSortOrder = runCatching { SortOrder.valueOf(prefs.getString("sort_playlist_order", null) ?: SortOrder.ASC.name) }.getOrDefault(SortOrder.ASC)
        )
    }

    fun setSortScheme(scheme: SortScheme) {
        prefs.edit()
            .putString("sort_track_field", scheme.trackSortField.name)
            .putString("sort_track_order", scheme.trackSortOrder.name)
            .putString("sort_album_field", scheme.albumSortField.name)
            .putString("sort_album_order", scheme.albumSortOrder.name)
            .putString("sort_artist_field", scheme.artistSortField.name)
            .putString("sort_artist_order", scheme.artistSortOrder.name)
            .putString("sort_playlist_field", scheme.playlistSortField.name)
            .putString("sort_playlist_order", scheme.playlistSortOrder.name)
            .apply()
    }

    fun getMainTabOrderNames(): List<String> {
        val defaultOrder = listOf("PLAYLISTS", "ALBUMS", "TRACKS", "ARTISTS")
        val raw = prefs.getString("main_tabs_order", null) ?: return defaultOrder
        val parsed = raw.split(",")
            .map { it.trim().uppercase(Locale.ROOT) }
            .filter { it in defaultOrder }
            .distinct()
        return if (parsed.size == defaultOrder.size) {
            parsed
        } else {
            (parsed + defaultOrder).distinct()
        }
    }

    fun setMainTabOrderNames(names: List<String>) {
        val defaultOrder = listOf("PLAYLISTS", "ALBUMS", "TRACKS", "ARTISTS")
        val normalized = (names.map { it.trim().uppercase(Locale.ROOT) }.filter { it in defaultOrder } + defaultOrder).distinct()
        prefs.edit().putString("main_tabs_order", normalized.joinToString(",")).apply()
    }

    fun getTrackFolderPath(track: AudioTrack): String {
        return try {
            val parent = File(track.filePath).parent
            if (!parent.isNullOrBlank()) parent else track.folderName
        } catch (_: Exception) {
            track.folderName
        }
    }

    private val leadingTrackPrefixRegex = Regex("^(\\d{1,3})(?:/\\d{1,3})?[\\s._-]+")

    private fun parseDiscAndTrackNumber(
        rawTrackInt: Int,
        rawTrackString: String?,
        filePath: String,
        title: String
    ): Pair<Int, Int> {
        var discNumber = 1
        var trackNumber = 0

        if (rawTrackInt >= 1000) {
            discNumber = (rawTrackInt / 1000).coerceAtLeast(1)
            trackNumber = (rawTrackInt % 1000).coerceAtLeast(0)
        } else if (rawTrackInt > 0) {
            trackNumber = rawTrackInt
        }

        if (trackNumber <= 0 && !rawTrackString.isNullOrBlank()) {
            val cleaned = rawTrackString.substringBefore('/').trim()
            val parsed = cleaned.toIntOrNull()
            if (parsed != null && parsed > 0) {
                if (parsed >= 1000) {
                    discNumber = (parsed / 1000).coerceAtLeast(1)
                    trackNumber = (parsed % 1000).coerceAtLeast(0)
                } else {
                    trackNumber = parsed
                }
            }
        }

        if (trackNumber <= 0) {
            val fileBaseName = try {
                File(filePath).nameWithoutExtension
            } catch (_: Exception) {
                ""
            }
            val match = leadingTrackPrefixRegex.find(fileBaseName.trim())
                ?: leadingTrackPrefixRegex.find(title.trim())
            val prefixNum = match?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (prefixNum != null && prefixNum > 0) {
                trackNumber = prefixNum
            }
        }

        return discNumber to trackNumber
    }

    private val cdTrackCachePrefs by lazy {
        context.getSharedPreferences("legacy_cd_track_cache", Context.MODE_PRIVATE)
    }

    fun getLegacyCdTrackCacheKey(trackId: Long, filePath: String): String {
        val file = File(filePath)
        val size = runCatching { file.length() }.getOrDefault(0L)
        val lastMod = runCatching { file.lastModified() }.getOrDefault(0L)
        return "cd_track_${trackId}_${size}_${lastMod}"
    }

    var onLibraryMetadataChanged: (() -> Unit)? = null

    private fun scheduleLegacyCdTrackExtraction(candidates: List<Triple<Long, String, String>>) {
        repoScope.launch {
            var anyFound = false
            val editor = cdTrackCachePrefs.edit()
            val mmr = MediaMetadataRetriever()
            try {
                for ((_, path, cacheKey) in candidates) {
                    try {
                        mmr.setDataSource(path)
                        val rawCd = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER).orEmpty()
                        editor.putString(cacheKey, rawCd)
                        if (rawCd.isNotBlank()) {
                            anyFound = true
                        }
                    } catch (_: Exception) {
                        editor.putString(cacheKey, "")
                    }
                }
            } finally {
                runCatching { mmr.release() }
            }
            editor.apply()

            if (anyFound) {
                onLibraryMetadataChanged?.invoke()
            }
        }
    }

    suspend fun getTracks(minDurationSec: Int = getMinTrackDurationSec()): List<AudioTrack> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<AudioTrack>()
        val candidatesToEnrich = mutableListOf<Triple<Long, String, String>>()

        val hasCdTrackCol = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val projection = if (hasCdTrackCol) {
            arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.YEAR,
                MediaStore.Audio.Media.TRACK,
                MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.Audio.AudioColumns.CD_TRACK_NUMBER
            )
        } else {
            arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.YEAR,
                MediaStore.Audio.Media.TRACK,
                MediaStore.Audio.Media.DATE_ADDED
            )
        }

        val minDurationMs = minDurationSec.coerceIn(5, 60) * 1000L
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= $minDurationMs"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            val cursor = context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )

            cursor?.use {
                val idCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val yearCol = it.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val trackCol = it.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val dateAddedCol = it.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val cdTrackCol = if (hasCdTrackCol) {
                    runCatching { it.getColumnIndex(MediaStore.Audio.AudioColumns.CD_TRACK_NUMBER) }.getOrDefault(-1)
                } else -1

                val strings = currentStrings()
                while (it.moveToNext()) {
                    val id = it.getLong(idCol)
                    val title = it.getString(titleCol) ?: ""
                    val artist = it.getString(artistCol) ?: ""
                    val album = it.getString(albumCol) ?: ""
                    val mediaStoreAlbumId = it.getLong(albumIdCol)
                    val canonicalAlbumId = computeCanonicalAlbumId(album)
                    val duration = it.getLong(durationCol)
                    val data = it.getString(dataCol) ?: ""
                    val year = if (yearCol != -1) it.getInt(yearCol) else 0
                    val rawTrackInt = if (trackCol != -1) runCatching { it.getInt(trackCol) }.getOrDefault(0) else 0
                    val rawTrackStr = if (trackCol != -1) runCatching { it.getString(trackCol) }.getOrNull() else null
                    val (discNum, trackNum) = parseDiscAndTrackNumber(rawTrackInt, rawTrackStr, data, title)

                    var tagTrackNum = 0
                    var tagTrackTotal = 0
                    if (cdTrackCol != -1) {
                        val rawCdTrack = runCatching { it.getString(cdTrackCol) }.getOrNull()
                        val parsed = parseCdTrackNumber(rawCdTrack)
                        tagTrackNum = parsed.first
                        tagTrackTotal = parsed.second
                    } else if (trackNum == 1 && data.isNotBlank()) {
                        val cacheKey = getLegacyCdTrackCacheKey(id, data)
                        val cached = cdTrackCachePrefs.getString(cacheKey, null)
                        if (cached != null) {
                            val parsed = parseCdTrackNumber(cached)
                            tagTrackNum = parsed.first
                            tagTrackTotal = parsed.second
                        } else {
                            candidatesToEnrich.add(Triple(id, data, cacheKey))
                        }
                    }

                    val rawDateAddedSec = if (dateAddedCol != -1) runCatching { it.getLong(dateAddedCol) }.getOrDefault(0L) else 0L
                    val dateAddedSec = if (rawDateAddedSec > 0L) {
                        rawDateAddedSec
                    } else {
                        runCatching { (File(data).lastModified() / 1000L).coerceAtLeast(0L) }.getOrDefault(0L)
                    }

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    ).toString()

                    val albumArtUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        mediaStoreAlbumId
                    ).toString()

                    val folderName = try {
                        val file = File(data)
                        file.parentFile?.name ?: strings.internalMemoryFolder
                    } catch (e: Exception) {
                        strings.internalMemoryFolder
                    }

                    val formatDetails = getAudioFormatDetails(data, duration)

                    tracks.add(
                        AudioTrack(
                            id = id,
                            title = title,
                            artist = artist,
                            album = album,
                            albumId = canonicalAlbumId,
                            durationMs = duration,
                            contentUri = contentUri,
                            filePath = data,
                            folderName = folderName,
                            year = year,
                            discNumber = discNum,
                            trackNumber = trackNum,
                            isFavorite = favoriteIds.contains(id),
                            albumArtUri = albumArtUri,
                            audioFormatInfo = formatDetails.formatInfo,
                            isHiRes = formatDetails.isHiRes,
                            dateAddedSec = dateAddedSec,
                            tagTrackNumber = tagTrackNum,
                            tagTrackTotal = tagTrackTotal
                        )
                    )
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("AudioRepository", "AudioRepository error", e)
        }

        if (candidatesToEnrich.isNotEmpty()) {
            scheduleLegacyCdTrackExtraction(candidatesToEnrich)
        }

        val albumPositionMap = mutableMapOf<Long, Int>()
        tracks.groupBy { it.albumId }.forEach { (_, albumTracks) ->
            albumTracks.sortedForAlbum().forEachIndexed { idx, track ->
                albumPositionMap[track.id] = if (track.trackNumber > 0) track.trackNumber else (idx + 1)
            }
        }

        tracks.map { track ->
            track.copy(trackIndexInAlbum = albumPositionMap[track.id] ?: track.trackNumber)
        }
    }

    val trackCacheDao: com.dentarune.player.data.db.TrackCacheDao by lazy {
        com.dentarune.player.data.db.AppDatabase.getInstance(context).trackCacheDao()
    }

    suspend fun getCachedTracks(minDurationSec: Int = getMinTrackDurationSec()): List<AudioTrack> = withContext(Dispatchers.IO) {
        val minDurationMs = minDurationSec.coerceIn(5, 60) * 1000L
        val entities = runCatching { trackCacheDao.getAll() }.getOrDefault(emptyList())
        if (entities.isEmpty()) return@withContext emptyList()
        entities.filter { it.durationMs >= minDurationMs }.map { e ->
            AudioTrack(
                id = e.id,
                title = e.title,
                artist = e.artist,
                album = e.album,
                albumId = computeCanonicalAlbumId(e.album),
                durationMs = e.durationMs,
                contentUri = e.contentUri,
                filePath = e.filePath,
                folderName = e.folderName,
                year = e.year,
                discNumber = e.discNumber,
                trackNumber = e.trackNumber,
                trackIndexInAlbum = e.trackIndexInAlbum,
                isFavorite = favoriteIds.contains(e.id),
                albumArtUri = e.albumArtUri,
                audioFormatInfo = e.audioFormatInfo,
                isHiRes = e.isHiRes,
                dateAddedSec = e.dateAddedSec,
                tagTrackNumber = e.tagTrackNumber,
                tagTrackTotal = e.tagTrackTotal
            )
        }
    }

    suspend fun saveTracksToCache(tracks: List<AudioTrack>) = withContext(Dispatchers.IO) {
        if (tracks.isEmpty()) return@withContext
        val existingMap = runCatching { trackCacheDao.getAll().associateBy { it.id } }.getOrDefault(emptyMap())
        val entities = tracks.map { track ->
            val existing = existingMap[track.id]
            val f = if (track.filePath.isNotBlank()) File(track.filePath) else null
            val diskModSec = try { if (f != null && f.exists()) f.lastModified() / 1000L else 0L } catch (_: Exception) { 0L }
            val diskSizeBytes = try { if (f != null && f.exists()) f.length() else 0L } catch (_: Exception) { 0L }
            val unchangedOnDisk = existing != null &&
                existing.filePath == track.filePath &&
                existing.dateModifiedSec > 0L &&
                (diskSizeBytes <= 0L || existing.fileSizeBytes == diskSizeBytes)
            val modSec = if (unchangedOnDisk) {
                existing!!.dateModifiedSec
            } else if (diskModSec > 0L) {
                diskModSec
            } else {
                existing?.dateModifiedSec ?: 0L
            }
            val sizeBytes = if (unchangedOnDisk) {
                existing!!.fileSizeBytes
            } else if (diskSizeBytes > 0L) {
                diskSizeBytes
            } else {
                existing?.fileSizeBytes ?: 0L
            }
            com.dentarune.player.data.db.CachedTrackEntity(
                id = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                albumId = computeCanonicalAlbumId(track.album),
                durationMs = track.durationMs,
                contentUri = track.contentUri,
                filePath = track.filePath,
                folderName = track.folderName,
                year = track.year,
                discNumber = track.discNumber,
                trackNumber = track.trackNumber,
                trackIndexInAlbum = track.trackIndexInAlbum,
                isFavorite = track.isFavorite,
                albumArtUri = track.albumArtUri,
                audioFormatInfo = track.audioFormatInfo,
                isHiRes = track.isHiRes,
                dateAddedSec = track.dateAddedSec,
                tagTrackNumber = track.tagTrackNumber,
                tagTrackTotal = track.tagTrackTotal,
                dateModifiedSec = modSec,
                fileSizeBytes = sizeBytes
            )
        }
        runCatching { trackCacheDao.upsertAll(entities) }
    }

    suspend fun reconcileTracksWithMediaStore(
        minDurationSec: Int = getMinTrackDurationSec(),
        cachedTracks: List<AudioTrack> = emptyList()
    ): Pair<List<AudioTrack>, Boolean> = withContext(Dispatchers.IO) {
        val cachedEntities = runCatching { trackCacheDao.getAll() }.getOrDefault(emptyList())
        val cachedEntityMap = cachedEntities.associateBy { it.id }
        val cachedTrackMap = cachedTracks.associateBy { it.id }

        val tracks = mutableListOf<AudioTrack>()
        val candidatesToEnrich = mutableListOf<Triple<Long, String, String>>()
        val mediaStoreStatMap = HashMap<Long, Pair<Long, Long>>()
        val changedTrackIds = HashSet<Long>()
        var hadChanges = false

        val hasCdTrackCol = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val projection = if (hasCdTrackCol) {
            arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.YEAR,
                MediaStore.Audio.Media.TRACK,
                MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.Audio.Media.DATE_MODIFIED,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.AudioColumns.CD_TRACK_NUMBER
            )
        } else {
            arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.YEAR,
                MediaStore.Audio.Media.TRACK,
                MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.Audio.Media.DATE_MODIFIED,
                MediaStore.Audio.Media.SIZE
            )
        }

        val minDurationMs = minDurationSec.coerceIn(5, 60) * 1000L
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= $minDurationMs"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            val cursor = context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )

            cursor?.use {
                val idCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val yearCol = it.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val trackCol = it.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val dateAddedCol = it.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val dateModCol = it.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                val sizeCol = it.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val cdTrackCol = if (hasCdTrackCol) {
                    runCatching { it.getColumnIndex(MediaStore.Audio.AudioColumns.CD_TRACK_NUMBER) }.getOrDefault(-1)
                } else -1

                val strings = currentStrings()
                while (it.moveToNext()) {
                    val id = it.getLong(idCol)
                    val title = it.getString(titleCol) ?: ""
                    val artist = it.getString(artistCol) ?: ""
                    val album = it.getString(albumCol) ?: ""
                    val mediaStoreAlbumId = it.getLong(albumIdCol)
                    val canonicalAlbumId = computeCanonicalAlbumId(album)
                    val duration = it.getLong(durationCol)
                    val data = it.getString(dataCol) ?: ""
                    val dateModifiedSec = if (dateModCol != -1) runCatching { it.getLong(dateModCol) }.getOrDefault(0L) else 0L
                    val fileSizeBytes = if (sizeCol != -1) runCatching { it.getLong(sizeCol) }.getOrDefault(0L) else 0L
                    mediaStoreStatMap[id] = dateModifiedSec to fileSizeBytes

                    val cachedEntity = cachedEntityMap[id]
                    val cachedTrack = cachedTrackMap[id]

                    val isMatch = cachedEntity != null &&
                        cachedEntity.dateModifiedSec == dateModifiedSec &&
                        cachedEntity.fileSizeBytes == fileSizeBytes &&
                        cachedEntity.filePath == data &&
                        cachedEntity.title == title &&
                        cachedEntity.artist == artist &&
                        cachedEntity.album == album &&
                        cachedEntity.durationMs == duration

                    if (isMatch) {
                        val reused = cachedTrack?.copy(
                            albumId = canonicalAlbumId,
                            isFavorite = favoriteIds.contains(id)
                        )
                            ?: AudioTrack(
                                id = cachedEntity!!.id,
                                title = cachedEntity.title,
                                artist = cachedEntity.artist,
                                album = cachedEntity.album,
                                albumId = canonicalAlbumId,
                                durationMs = cachedEntity.durationMs,
                                contentUri = cachedEntity.contentUri,
                                filePath = cachedEntity.filePath,
                                folderName = cachedEntity.folderName,
                                year = cachedEntity.year,
                                discNumber = cachedEntity.discNumber,
                                trackNumber = cachedEntity.trackNumber,
                                trackIndexInAlbum = cachedEntity.trackIndexInAlbum,
                                isFavorite = favoriteIds.contains(id),
                                albumArtUri = cachedEntity.albumArtUri,
                                audioFormatInfo = cachedEntity.audioFormatInfo,
                                isHiRes = cachedEntity.isHiRes,
                                dateAddedSec = cachedEntity.dateAddedSec,
                                tagTrackNumber = cachedEntity.tagTrackNumber,
                                tagTrackTotal = cachedEntity.tagTrackTotal
                            )
                        tracks.add(reused)
                        continue
                    }

                    hadChanges = true
                    changedTrackIds.add(id)
                    val year = if (yearCol != -1) it.getInt(yearCol) else 0
                    val rawTrackInt = if (trackCol != -1) runCatching { it.getInt(trackCol) }.getOrDefault(0) else 0
                    val rawTrackStr = if (trackCol != -1) runCatching { it.getString(trackCol) }.getOrNull() else null
                    val (discNum, trackNum) = parseDiscAndTrackNumber(rawTrackInt, rawTrackStr, data, title)

                    var tagTrackNum = 0
                    var tagTrackTotal = 0
                    if (cdTrackCol != -1) {
                        val rawCdTrack = runCatching { it.getString(cdTrackCol) }.getOrNull()
                        val parsed = parseCdTrackNumber(rawCdTrack)
                        tagTrackNum = parsed.first
                        tagTrackTotal = parsed.second
                    } else if (trackNum == 1 && data.isNotBlank()) {
                        val cacheKey = getLegacyCdTrackCacheKey(id, data)
                        val cached = cdTrackCachePrefs.getString(cacheKey, null)
                        if (cached != null) {
                            val parsed = parseCdTrackNumber(cached)
                            tagTrackNum = parsed.first
                            tagTrackTotal = parsed.second
                        } else {
                            candidatesToEnrich.add(Triple(id, data, cacheKey))
                        }
                    }

                    val rawDateAddedSec = if (dateAddedCol != -1) runCatching { it.getLong(dateAddedCol) }.getOrDefault(0L) else 0L
                    val dateAddedSec = if (rawDateAddedSec > 0L) {
                        rawDateAddedSec
                    } else {
                        runCatching { (File(data).lastModified() / 1000L).coerceAtLeast(0L) }.getOrDefault(0L)
                    }

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    ).toString()

                    val albumArtUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        mediaStoreAlbumId
                    ).toString()

                    val folderName = try {
                        val file = File(data)
                        file.parentFile?.name ?: strings.internalMemoryFolder
                    } catch (e: Exception) {
                        strings.internalMemoryFolder
                    }

                    val formatDetails = getAudioFormatDetails(data, duration)

                    val newTrack = AudioTrack(
                        id = id,
                        title = title,
                        artist = artist,
                        album = album,
                        albumId = canonicalAlbumId,
                        durationMs = duration,
                        contentUri = contentUri,
                        filePath = data,
                        folderName = folderName,
                        year = year,
                        discNumber = discNum,
                        trackNumber = trackNum,
                        isFavorite = favoriteIds.contains(id),
                        albumArtUri = albumArtUri,
                        audioFormatInfo = formatDetails.formatInfo,
                        isHiRes = formatDetails.isHiRes,
                        dateAddedSec = dateAddedSec,
                        tagTrackNumber = tagTrackNum,
                        tagTrackTotal = tagTrackTotal
                    )
                    tracks.add(newTrack)
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("AudioRepository", "AudioRepository error", e)
        }

        if (candidatesToEnrich.isNotEmpty()) {
            scheduleLegacyCdTrackExtraction(candidatesToEnrich)
        }

        val albumPositionMap = mutableMapOf<Long, Int>()
        tracks.groupBy { it.albumId }.forEach { (_, albumTracks) ->
            albumTracks.sortedForAlbum().forEachIndexed { idx, track ->
                albumPositionMap[track.id] = if (track.trackNumber > 0) track.trackNumber else (idx + 1)
            }
        }

        val finalTracks = tracks.map { track ->
            val resolvedIndex = albumPositionMap[track.id] ?: track.trackNumber
            track.copy(trackIndexInAlbum = resolvedIndex)
        }

        val activeIds = finalTracks.map { it.id }.toSet()
        val deletedIds = cachedEntityMap.keys.filter { it !in activeIds }
        if (deletedIds.isNotEmpty()) {
            hadChanges = true
            runCatching {
                deletedIds.chunked(500).forEach { chunk ->
                    trackCacheDao.deleteByIds(chunk)
                }
            }
        }

        val updatedEntitiesToPersist = mutableListOf<com.dentarune.player.data.db.CachedTrackEntity>()
        for (track in finalTracks) {
            val cachedEntity = cachedEntityMap[track.id]
            val needsPersist = track.id in changedTrackIds ||
                cachedEntity == null ||
                cachedEntity.albumId != track.albumId ||
                cachedEntity.trackIndexInAlbum != track.trackIndexInAlbum
            if (needsPersist) {
                val msStats = mediaStoreStatMap[track.id]
                val (modSec, sizeBytes) = if (msStats != null) {
                    msStats
                } else {
                    val f = if (track.filePath.isNotBlank()) File(track.filePath) else null
                    val dMod = try { if (f != null && f.exists()) f.lastModified() / 1000L else 0L } catch (_: Exception) { 0L }
                    val dSize = try { if (f != null && f.exists()) f.length() else 0L } catch (_: Exception) { 0L }
                    (if (dMod > 0L) dMod else (cachedEntity?.dateModifiedSec ?: 0L)) to
                        (if (dSize > 0L) dSize else (cachedEntity?.fileSizeBytes ?: 0L))
                }
                updatedEntitiesToPersist.add(
                    com.dentarune.player.data.db.CachedTrackEntity(
                        id = track.id,
                        title = track.title,
                        artist = track.artist,
                        album = track.album,
                        albumId = track.albumId,
                        durationMs = track.durationMs,
                        contentUri = track.contentUri,
                        filePath = track.filePath,
                        folderName = track.folderName,
                        year = track.year,
                        discNumber = track.discNumber,
                        trackNumber = track.trackNumber,
                        trackIndexInAlbum = track.trackIndexInAlbum,
                        isFavorite = track.isFavorite,
                        albumArtUri = track.albumArtUri,
                        audioFormatInfo = track.audioFormatInfo,
                        isHiRes = track.isHiRes,
                        dateAddedSec = track.dateAddedSec,
                        tagTrackNumber = track.tagTrackNumber,
                        tagTrackTotal = track.tagTrackTotal,
                        dateModifiedSec = modSec,
                        fileSizeBytes = sizeBytes
                    )
                )
            }
        }

        if (updatedEntitiesToPersist.isNotEmpty()) {
            hadChanges = true
            runCatching { trackCacheDao.upsertAll(updatedEntitiesToPersist) }
        }

        if (cachedTracks.isEmpty() && finalTracks.isNotEmpty()) {
            hadChanges = true
        }

        Pair(finalTracks, hadChanges)
    }

    suspend fun scanLanDownloadedTrack(
        localFilePath: String?,
        safDocumentUri: String?,
        treeUriString: String,
        displayName: String,
        mimeType: String,
        fallbackTrack: AudioTrack,
        minDurationSec: Int = getMinTrackDurationSec(),
        preferredAlbumTitle: String? = null
    ): LanFolderScanResult = withContext(Dispatchers.IO) {
        val resolvedFolderPath = resolveLanFolderPath(localFilePath, treeUriString)
        val strings = currentStrings()

        var scannedUri: Uri? = null
        if (!localFilePath.isNullOrBlank()) {
            val scanDeferred = CompletableDeferred<Uri?>()
            runCatching {
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(localFilePath),
                    arrayOf(mimeType)
                ) { _, uri ->
                    scanDeferred.complete(uri)
                }
            }.onFailure {
                scanDeferred.complete(null)
            }
            scannedUri = withTimeoutOrNull(3_500L) { scanDeferred.await() }
        }

        val hasCdTrackCol = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val projection = if (hasCdTrackCol) {
            arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.YEAR,
                MediaStore.Audio.Media.TRACK,
                MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.Audio.AudioColumns.CD_TRACK_NUMBER
            )
        } else {
            arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.YEAR,
                MediaStore.Audio.Media.TRACK,
                MediaStore.Audio.Media.DATE_ADDED
            )
        }

        fun readCursorRows(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<String>?,
            sortOrder: String?
        ): List<AudioTrack> {
            val rows = mutableListOf<AudioTrack>()
            runCatching {
                context.contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                    val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                    val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                    val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                    val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                    val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                    val trackCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
                    val dateAddedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                    val cdTrackCol = if (hasCdTrackCol) {
                        runCatching { cursor.getColumnIndex(MediaStore.Audio.AudioColumns.CD_TRACK_NUMBER) }.getOrDefault(-1)
                    } else -1

                    while (cursor.moveToNext()) {
                        if (idCol < 0 || dataCol < 0) continue
                        val id = cursor.getLong(idCol)
                        val data = cursor.getString(dataCol).orEmpty()
                        val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
                        val rawArtist = if (artistCol >= 0) cursor.getString(artistCol).orEmpty() else ""
                        val rawAlbum = if (albumCol >= 0) cursor.getString(albumCol).orEmpty() else ""
                        val mediaStoreAlbumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol) else 0L
                        val duration = if (durationCol >= 0) cursor.getLong(durationCol) else 0L
                        val year = if (yearCol >= 0) runCatching { cursor.getInt(yearCol) }.getOrDefault(0) else 0
                        val rawTrackInt = if (trackCol >= 0) runCatching { cursor.getInt(trackCol) }.getOrDefault(0) else 0
                        val rawTrackStr = if (trackCol >= 0) runCatching { cursor.getString(trackCol) }.getOrNull() else null
                        val (discNum, trackNum) = parseDiscAndTrackNumber(rawTrackInt, rawTrackStr, data, rawTitle)
                        var tagTrackNum = 0
                        var tagTrackTotal = 0
                        if (cdTrackCol >= 0) {
                            val rawCd = runCatching { cursor.getString(cdTrackCol) }.getOrNull()
                            val parsed = parseCdTrackNumber(rawCd)
                            tagTrackNum = parsed.first
                            tagTrackTotal = parsed.second
                        }
                        val rawDateAddedSec = if (dateAddedCol >= 0) runCatching { cursor.getLong(dateAddedCol) }.getOrDefault(0L) else 0L
                        val dateAddedSec = if (rawDateAddedSec > 0L) {
                            rawDateAddedSec
                        } else {
                            runCatching { (File(data).lastModified() / 1000L).coerceAtLeast(0L) }.getOrDefault(0L)
                        }
                        val folderName = runCatching {
                            File(data).parentFile?.name ?: strings.internalMemoryFolder
                        }.getOrDefault(strings.internalMemoryFolder)
                        val contentUri = ContentUris.withAppendedId(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            id
                        ).toString()
                        val albumArtUri = ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            mediaStoreAlbumId
                        ).toString()
                        val formatDetails = getAudioFormatDetails(data, duration)

                        val isTargetFile = !localFilePath.isNullOrBlank() && data.equals(localFilePath, ignoreCase = true)
                        val resolvedTitle = if (rawTitle.isNotBlank() && !rawTitle.equals("<unknown>", ignoreCase = true)) {
                            rawTitle
                        } else if (isTargetFile) {
                            fallbackTrack.title
                        } else rawTitle
                        val resolvedArtist = if (rawArtist.isNotBlank() && !rawArtist.equals("<unknown>", ignoreCase = true)) {
                            rawArtist
                        } else if (isTargetFile) {
                            fallbackTrack.artist
                        } else rawArtist
                        val resolvedAlbum = if (isTargetFile || !preferredAlbumTitle.isNullOrBlank()) {
                            resolveDownloadedLanTrackAlbumTitle(
                                rawScannedAlbum = rawAlbum,
                                fallbackAlbum = if (isTargetFile) fallbackTrack.album else preferredAlbumTitle,
                                preferredAlbumTitle = preferredAlbumTitle,
                                folderName = folderName
                            )
                        } else if (rawAlbum.isBlank() || rawAlbum.equals("<unknown>", ignoreCase = true) || rawAlbum.equals("Unknown Album", ignoreCase = true) || rawAlbum.equals("LAN Jam", ignoreCase = true)) {
                            resolveDownloadedLanTrackAlbumTitle(
                                rawScannedAlbum = rawAlbum,
                                fallbackAlbum = fallbackTrack.album,
                                preferredAlbumTitle = preferredAlbumTitle,
                                folderName = folderName
                            )
                        } else {
                            rawAlbum
                        }

                        rows.add(
                            AudioTrack(
                                id = id,
                                title = resolvedTitle,
                                artist = resolvedArtist,
                                album = resolvedAlbum,
                                albumId = computeCanonicalAlbumId(resolvedAlbum),
                                durationMs = if (duration > 0L) duration else if (isTargetFile) fallbackTrack.durationMs else 0L,
                                contentUri = contentUri,
                                filePath = data,
                                folderName = folderName,
                                year = year,
                                discNumber = discNum,
                                trackNumber = trackNum,
                                trackIndexInAlbum = trackNum,
                                isFavorite = favoriteIds.contains(id),
                                albumArtUri = albumArtUri,
                                audioFormatInfo = formatDetails.formatInfo,
                                isHiRes = formatDetails.isHiRes,
                                dateAddedSec = dateAddedSec,
                                tagTrackNumber = tagTrackNum,
                                tagTrackTotal = tagTrackTotal
                            )
                        )
                    }
                }
            }
            return rows
        }

        val folderTracks = mutableListOf<AudioTrack>()
        var primaryTrack: AudioTrack? = null

        if (scannedUri != null) {
            val directRows = readCursorRows(scannedUri, null, null, null)
            primaryTrack = directRows.firstOrNull()
            if (primaryTrack != null) {
                folderTracks.add(primaryTrack)
            }
        }

        if (primaryTrack == null && !localFilePath.isNullOrBlank()) {
            val byPath = readCursorRows(
                uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                selection = "${MediaStore.Audio.Media.DATA} = ?",
                selectionArgs = arrayOf(localFilePath),
                sortOrder = null
            )
            primaryTrack = byPath.firstOrNull()
            if (primaryTrack != null) {
                folderTracks.add(primaryTrack)
            }
        }

        val minDurationMs = minDurationSec.coerceIn(5, 60) * 1000L
        if (!resolvedFolderPath.isNullOrBlank()) {
            val normalizedFolder = resolvedFolderPath.trimEnd('/', '\\')
            val prefixArg = "$normalizedFolder${File.separator}%"
            val inFolderRows = readCursorRows(
                uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DATA} LIKE ?",
                selectionArgs = arrayOf(prefixArg),
                sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            ).filter { row ->
                val parentMatches = runCatching {
                    val parentPath = File(row.filePath).parent ?: return@runCatching false
                    parentPath.equals(normalizedFolder, ignoreCase = true) ||
                        parentPath.startsWith("$normalizedFolder${File.separator}", ignoreCase = true)
                }.getOrDefault(false)
                val isTargetFile = !localFilePath.isNullOrBlank() && row.filePath.equals(localFilePath, ignoreCase = true)
                parentMatches && (isTargetFile || row.durationMs >= minDurationMs)
            }
            for (row in inFolderRows) {
                if (folderTracks.none { it.id == row.id }) {
                    folderTracks.add(row)
                }
                if (primaryTrack == null && (
                        (!localFilePath.isNullOrBlank() && row.filePath.equals(localFilePath, ignoreCase = true)) ||
                            (displayName.isNotBlank() && row.filePath.endsWith(File.separator + displayName, ignoreCase = true))
                        )
                ) {
                    primaryTrack = row
                }
            }
        }

        if (primaryTrack == null) {
            val fallbackBuilt = buildLanTrackFromSafOrFileFallback(
                localFilePath = localFilePath,
                safDocumentUri = safDocumentUri,
                treeUriString = treeUriString,
                resolvedFolderPath = resolvedFolderPath,
                displayName = displayName,
                fallbackTrack = fallbackTrack,
                preferredAlbumTitle = preferredAlbumTitle
            )
            if (fallbackBuilt != null) {
                primaryTrack = fallbackBuilt
                if (folderTracks.none { it.id == fallbackBuilt.id }) {
                    folderTracks.add(fallbackBuilt)
                }
            }
        }

        if (folderTracks.isNotEmpty()) {
            saveTracksToCache(folderTracks)
        }

        val effectiveFolderPath = resolvedFolderPath
            ?: primaryTrack?.let { getTrackFolderPath(it) }
            ?: treeUriString
        LanFolderScanResult(
            primaryTrack = primaryTrack,
            folderTracks = folderTracks.distinctBy { it.id },
            folderPath = effectiveFolderPath
        )
    }

    private fun resolveLanFolderPath(localFilePath: String?, treeUriString: String): String? {
        if (!localFilePath.isNullOrBlank()) {
            runCatching { File(localFilePath).parent }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return null
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return null
        val colonIdx = docId.indexOf(':')
        if (colonIdx <= 0) return null
        val volumeId = docId.substring(0, colonIdx)
        val relativePath = docId.substring(colonIdx + 1).trimStart('/')
        val baseDir: File? = if (volumeId.equals("primary", ignoreCase = true)) {
            @Suppress("DEPRECATION")
            Environment.getExternalStorageDirectory()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
                storageManager?.storageVolumes?.firstOrNull { vol ->
                    vol.uuid?.equals(volumeId, ignoreCase = true) == true
                }?.directory
            }.getOrNull()
        } else {
            null
        }
        if (baseDir == null) return null
        return if (relativePath.isBlank()) baseDir.absolutePath else File(baseDir, relativePath).absolutePath
    }

    private fun buildLanTrackFromSafOrFileFallback(
        localFilePath: String?,
        safDocumentUri: String?,
        treeUriString: String,
        resolvedFolderPath: String?,
        displayName: String,
        fallbackTrack: AudioTrack,
        preferredAlbumTitle: String? = null
    ): AudioTrack? {
        val docUri = safDocumentUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val localFile = localFilePath?.let { File(it) }?.takeIf { it.exists() }
        if (docUri == null && localFile == null) return null

        var mmrTitle = ""
        var mmrArtist = ""
        var mmrAlbum = ""
        var mmrDuration = 0L
        var mmrYear = 0
        var mmrTrackRaw: String? = null

        val mmr = MediaMetadataRetriever()
        try {
            if (localFile != null) {
                mmr.setDataSource(localFile.absolutePath)
            } else if (docUri != null) {
                mmr.setDataSource(context, docUri)
            }
            mmrTitle = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().trim()
            mmrArtist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty().trim()
            mmrAlbum = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty().trim()
            mmrDuration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            mmrYear = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)?.take(4)?.toIntOrNull() ?: 0
            mmrTrackRaw = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
        } catch (_: Exception) {
        } finally {
            runCatching { mmr.release() }
        }

        val stableKey = localFilePath ?: safDocumentUri ?: displayName
        val hashAbs = abs(stableKey.hashCode().toLong()).coerceAtLeast(1L)
        val syntheticId = -(2_000_000L + hashAbs)
        val folderName = resolvedFolderPath?.let { File(it).name }
            ?: runCatching {
                val parsedTree = Uri.parse(treeUriString)
                DocumentsContract.getTreeDocumentId(parsedTree).substringAfter(':', "").trim('/').substringAfterLast('/')
            }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: currentStrings().internalMemoryFolder
        val resolvedTitle = mmrTitle.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
            ?: fallbackTrack.title
        val resolvedArtist = mmrArtist.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
            ?: fallbackTrack.artist
        val resolvedAlbum = resolveDownloadedLanTrackAlbumTitle(
            rawScannedAlbum = mmrAlbum,
            fallbackAlbum = fallbackTrack.album,
            preferredAlbumTitle = preferredAlbumTitle,
            folderName = folderName
        )
        val canonicalAlbumId = computeCanonicalAlbumId(resolvedAlbum)
        val (discNum, trackNum) = parseDiscAndTrackNumber(0, mmrTrackRaw, localFilePath ?: displayName, resolvedTitle)
        val parsedCd = parseCdTrackNumber(mmrTrackRaw)
        val finalDuration = if (mmrDuration > 0L) mmrDuration else fallbackTrack.durationMs
        val formatDetails = if (!localFilePath.isNullOrBlank()) {
            getAudioFormatDetails(localFilePath, finalDuration)
        } else {
            AudioFormatDetails(fallbackTrack.audioFormatInfo.ifBlank { "Audio" }, fallbackTrack.isHiRes)
        }

        return AudioTrack(
            id = syntheticId,
            title = resolvedTitle,
            artist = resolvedArtist,
            album = resolvedAlbum,
            albumId = canonicalAlbumId,
            durationMs = finalDuration,
            contentUri = docUri?.toString() ?: localFile?.let { Uri.fromFile(it).toString() }.orEmpty(),
            filePath = localFilePath.orEmpty(),
            folderName = folderName,
            year = if (mmrYear > 0) mmrYear else fallbackTrack.year,
            discNumber = discNum,
            trackNumber = trackNum,
            trackIndexInAlbum = trackNum,
            isFavorite = favoriteIds.contains(syntheticId),
            albumArtUri = fallbackTrack.albumArtUri,
            audioFormatInfo = formatDetails.formatInfo,
            isHiRes = formatDetails.isHiRes,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            tagTrackNumber = parsedCd.first,
            tagTrackTotal = parsedCd.second
        )
    }

    suspend fun getLibraryFilteredTracks(): List<AudioTrack> = withContext(Dispatchers.IO) {
        val minDuration = getMinTrackDurationSec()
        val rawTracks = getCachedTracks(minDuration).ifEmpty {
            val scanned = getTracks(minDuration)
            if (scanned.isNotEmpty()) saveTracksToCache(scanned)
            scanned
        }
        if (rawTracks.isEmpty()) return@withContext emptyList()
        val allFolders = groupFolders(rawTracks)
        val allFolderPaths = allFolders.map { it.path }.toSet()
        val includedPaths = getIncludedFolderPaths(allFolderPaths)
        rawTracks.filter { track -> includedPaths.contains(getTrackFolderPath(track)) }
    }

    suspend fun getLightweightTracksForLyricsWorker(
        minDurationSec: Int = getMinTrackDurationSec()
    ): List<AudioTrack> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<AudioTrack>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED
        )
        val minDurationMs = minDurationSec.coerceIn(5, 60) * 1000L
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= $minDurationMs"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        val strings = currentStrings()

        try {
            val cursor = context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )
            cursor?.use {
                val idCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val yearCol = it.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val dateAddedCol = it.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)

                while (it.moveToNext()) {
                    val id = it.getLong(idCol)
                    val title = it.getString(titleCol) ?: ""
                    val artist = it.getString(artistCol) ?: ""
                    val album = it.getString(albumCol) ?: ""
                    val duration = it.getLong(durationCol)
                    val data = it.getString(dataCol) ?: ""
                    val year = if (yearCol != -1) it.getInt(yearCol) else 0
                    val rawDateAddedSec = if (dateAddedCol != -1) runCatching { it.getLong(dateAddedCol) }.getOrDefault(0L) else 0L
                    val dateAddedSec = if (rawDateAddedSec > 0L) {
                        rawDateAddedSec
                    } else {
                        runCatching { (File(data).lastModified() / 1000L).coerceAtLeast(0L) }.getOrDefault(0L)
                    }
                    val folderName = try {
                        File(data).parentFile?.name ?: strings.internalMemoryFolder
                    } catch (_: Exception) {
                        strings.internalMemoryFolder
                    }
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    ).toString()

                    tracks.add(
                        AudioTrack(
                            id = id,
                            title = title,
                            artist = artist,
                            album = album,
                            albumId = computeCanonicalAlbumId(album),
                            durationMs = duration,
                            contentUri = contentUri,
                            filePath = data,
                            folderName = folderName,
                            year = year,
                            dateAddedSec = dateAddedSec
                        )
                    )
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("AudioRepository", "AudioRepository error", e)
        }

        if (tracks.isEmpty()) return@withContext emptyList()
        val allFolderPaths = tracks.map { getTrackFolderPath(it) }.toSet()
        val includedPaths = getIncludedFolderPaths(allFolderPaths)
        tracks.filter { track -> includedPaths.contains(getTrackFolderPath(track)) }
    }

    private fun syncFavoriteIdsFromPrefs() {
        val stored = prefs.getStringSet("favorites", emptySet())
            ?.mapNotNull { it.toLongOrNull() }
            ?.toSet() ?: emptySet()
        favoriteIds.clear()
        favoriteIds.addAll(stored)
        favoritesCacheInitialized = true
    }

    suspend fun toggleFavorite(trackId: Long): Boolean = withContext(Dispatchers.IO) {
        if (!favoritesCacheInitialized) {
            syncFavoriteIdsFromPrefs()
        }
        val isFav = if (favoriteIds.contains(trackId)) {
            favoriteIds.remove(trackId)
            false
        } else {
            favoriteIds.add(trackId)
            true
        }
        prefs.edit().putStringSet("favorites", favoriteIds.map { it.toString() }.toSet()).apply()
        val snapshot = getLastTrackSnapshot()
        if (snapshot != null && snapshot.trackId == trackId) {
            updateLastTrackSnapshotPlayingState(snapshot.isPlaying, snapshot.positionMs)
        }
        isFav
    }

    fun isFavorite(trackId: Long): Boolean {
        if (!favoritesCacheInitialized) {
            syncFavoriteIdsFromPrefs()
        }
        return favoriteIds.contains(trackId)
    }

    fun groupAlbums(tracks: List<AudioTrack>): List<Album> {

        return tracks.groupBy {
            if (it.album.isNotBlank() && !it.album.equals("<unknown>", ignoreCase = true)) {
                computeCanonicalAlbumId(it.album)
            } else if (it.albumId != 0L) {
                it.albumId
            } else {
                computeCanonicalAlbumId(it.album)
            }
        }
            .map { (albumId, albumTracks) ->
                val first = albumTracks.first()
                val albumTitle = albumTracks.firstNotNullOfOrNull { t ->
                    t.album.trim().takeIf { it.isNotEmpty() && !it.equals("<unknown>", ignoreCase = true) }
                } ?: first.displayAlbum
                val combinedArtist = formatCombinedAlbumArtists(albumTracks)
                val resolvedArtUri = albumTracks.firstNotNullOfOrNull { t ->
                    t.albumArtUri?.takeIf { it.isNotBlank() }
                }
                val isSingle = (albumTracks.isNotEmpty() && albumTracks.all { it.tagTrackNumber == 1 && it.tagTrackTotal == 1 })
                        || albumTracks.any { track ->
                            val expected = "${normalizeForSingleComparison(track.title)} - single"
                            normalizeForSingleComparison(albumTitle) == expected ||
                                normalizeForSingleComparison(track.album) == expected
                        }
                Album(
                    id = albumId,
                    title = albumTitle,
                    artist = combinedArtist,
                    trackCount = albumTracks.size,
                    albumArtUri = resolvedArtUri,
                    isSingle = isSingle
                )
            }.sortedBy { it.title }
    }

    fun groupArtists(tracks: List<AudioTrack>): List<Artist> {

        val canonicalNames = mutableMapOf<String, String>()
        val artistTracksMap = mutableMapOf<String, MutableList<AudioTrack>>()

        for (track in tracks) {
            for (rawName in track.individualArtists) {
                val key = rawName.lowercase(Locale.ROOT)
                val canonical = canonicalNames.getOrPut(key) { rawName }
                artistTracksMap.getOrPut(canonical) { mutableListOf() }.add(track)
            }
        }

        return artistTracksMap.map { (artistName, artistTracks) ->
            val distinctTracks = artistTracks.distinctBy { it.id }
            val distinctAlbums = distinctTracks.map { computeCanonicalAlbumId(it.album) }.distinct().size
            val customPhoto = prefs.getString("artist_photo_$artistName", null)
                ?: distinctTracks.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri
            Artist(
                name = artistName,
                trackCount = distinctTracks.size,
                albumCount = distinctAlbums,
                customPhotoUri = customPhoto
            )
        }.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    fun groupFolders(tracks: List<AudioTrack>): List<AudioFolder> {
        return tracks.groupBy { getTrackFolderPath(it) }
            .map { (folderPath, folderTracks) ->
                val folderName = folderTracks.firstOrNull()?.folderName ?: File(folderPath).name.ifBlank { folderPath }
                AudioFolder(
                    path = folderPath,
                    name = folderName,
                    trackCount = folderTracks.size
                )
            }.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    fun getPlaylists(tracks: List<AudioTrack>): List<Playlist> {
        val result = mutableListOf<Playlist>()

        val favTracks = tracks.filter { favoriteIds.contains(it.id) }
        val favoritesPlaylist = Playlist(
            id = -1L,
            title = currentStrings().favoriteLabel,
            coverUri = "file:///android_asset/cover_favorites_neon_heart.jpg",
            trackIds = favTracks.map { it.id },
            isSystemFavorites = true,
            createdAt = 0L
        )
        result.add(favoritesPlaylist)

        val availableTrackIds = HashSet<Long>(tracks.size)
        val tracksWithArtById = HashMap<Long, AudioTrack>(tracks.size)
        for (track in tracks) {
            availableTrackIds.add(track.id)
            if (!track.albumArtUri.isNullOrBlank()) {
                tracksWithArtById[track.id] = track
            }
        }
        val jsonStr = prefs.getString("custom_playlists_json", "[]") ?: "[]"
        try {
            val jsonArray = JSONArray(jsonStr)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val id = obj.getLong("id")
                val title = obj.getString("title")
                val coverUri = if (obj.has("coverUri") && !obj.isNull("coverUri")) obj.getString("coverUri") else null
                val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                val trackIdsArr = obj.optJSONArray("trackIds") ?: JSONArray()
                val trackIds = mutableListOf<Long>()
                for (j in 0 until trackIdsArr.length()) {
                    trackIds.add(trackIdsArr.getLong(j))
                }

                val validTrackIds = trackIds.filter { it in availableTrackIds }

                val effectiveCover = coverUri ?: validTrackIds.firstNotNullOfOrNull { tracksWithArtById[it]?.albumArtUri }

                result.add(
                    Playlist(
                        id = id,
                        title = title,
                        coverUri = effectiveCover,
                        trackIds = validTrackIds,
                        isSystemFavorites = false,
                        createdAt = createdAt
                    )
                )
            }
        } catch (e: Exception) {
            android.util.Log.w("AudioRepository", "AudioRepository error", e)
        }

        return result
    }

    fun purgeDeletedTracksFromPlaylists(deletedTrackIds: Set<Long>): Boolean {
        if (deletedTrackIds.isEmpty()) return false
        val current = loadCustomPlaylistsInternal()
        if (current.isEmpty()) return false
        var changed = false
        val pruned = current.map { playlist ->
            val validIds = playlist.trackIds.filter { it !in deletedTrackIds }
            if (validIds.size != playlist.trackIds.size) {
                changed = true
                playlist.copy(trackIds = validIds)
            } else {
                playlist
            }
        }
        if (changed) {
            saveCustomPlaylistsInternal(pruned)
        }
        return changed
    }

    fun pruneDeletedTrackIdsFromPlaylists(allDeviceTrackIds: Set<Long>): Boolean {
        if (allDeviceTrackIds.isEmpty()) return false
        val current = loadCustomPlaylistsInternal()
        if (current.isEmpty()) return false
        var changed = false
        val pruned = current.map { playlist ->
            val validIds = playlist.trackIds.filter { it in allDeviceTrackIds }
            if (validIds.size != playlist.trackIds.size) {
                changed = true
                playlist.copy(trackIds = validIds)
            } else {
                playlist
            }
        }
        if (changed) {
            saveCustomPlaylistsInternal(pruned)
        }
        return changed
    }

    fun createPlaylist(title: String, coverUri: String?, trackIds: List<Long>): Playlist {
        val current = loadCustomPlaylistsInternal().toMutableList()
        var newId = System.currentTimeMillis()
        while (current.any { it.id == newId }) {
            newId++
        }
        val newPlaylist = Playlist(
            id = newId,
            title = title.ifBlank { currentStrings().untitledPlaylistName },
            coverUri = coverUri,
            trackIds = trackIds.distinct(),
            isSystemFavorites = false,
            createdAt = System.currentTimeMillis()
        )
        current.add(newPlaylist)
        saveCustomPlaylistsInternal(current)
        return newPlaylist
    }

    fun deletePlaylist(playlistId: Long): Boolean {
        if (playlistId == -1L) return false
        val current = loadCustomPlaylistsInternal().toMutableList()
        val removed = current.removeAll { it.id == playlistId }
        if (removed) {
            saveCustomPlaylistsInternal(current)
        }
        return removed
    }

    fun addTracksToPlaylist(playlistId: Long, newTrackIds: List<Long>): Playlist? {
        if (playlistId == -1L) {

            newTrackIds.forEach { id ->
                favoriteIds.add(id)
            }
            prefs.edit().putStringSet("favorites", favoriteIds.map { it.toString() }.toSet()).apply()
            return Playlist(
                id = -1L,
                title = currentStrings().favoriteLabel,
                coverUri = "file:///android_asset/cover_favorites_neon_heart.jpg",
                trackIds = favoriteIds.toList(),
                isSystemFavorites = true
            )
        }

        val current = loadCustomPlaylistsInternal().toMutableList()
        val index = current.indexOfFirst { it.id == playlistId }
        if (index == -1) return null

        val pl = current[index]
        val updatedTrackIds = (pl.trackIds + newTrackIds).distinct()
        val updated = pl.copy(trackIds = updatedTrackIds)
        current[index] = updated
        saveCustomPlaylistsInternal(current)
        return updated
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long): Playlist? {
        return removeTracksFromPlaylist(playlistId, listOf(trackId))
    }

    fun removeTracksFromPlaylist(playlistId: Long, trackIdsToRemove: List<Long>): Playlist? {
        val removeSet = trackIdsToRemove.toSet()
        if (playlistId == -1L) {
            favoriteIds.removeAll(removeSet)
            prefs.edit().putStringSet("favorites", favoriteIds.map { it.toString() }.toSet()).apply()
            return Playlist(
                id = -1L,
                title = currentStrings().favoriteLabel,
                coverUri = "file:///android_asset/cover_favorites_neon_heart.jpg",
                trackIds = favoriteIds.toList(),
                isSystemFavorites = true
            )
        }

        val current = loadCustomPlaylistsInternal().toMutableList()
        val index = current.indexOfFirst { it.id == playlistId }
        if (index == -1) return null

        val pl = current[index]
        val updatedTrackIds = pl.trackIds.filter { !removeSet.contains(it) }
        val updated = pl.copy(trackIds = updatedTrackIds)
        current[index] = updated
        saveCustomPlaylistsInternal(current)
        return updated
    }

    fun updatePlaylistCover(playlistId: Long, coverUri: String?): Playlist? {
        if (playlistId == -1L) return null
        val current = loadCustomPlaylistsInternal().toMutableList()
        val index = current.indexOfFirst { it.id == playlistId }
        if (index == -1) return null

        val pl = current[index]
        val updated = pl.copy(coverUri = coverUri)
        current[index] = updated
        saveCustomPlaylistsInternal(current)
        return updated
    }

    fun saveArtistPhoto(artistName: String, photoUri: String) {
        prefs.edit().putString("artist_photo_$artistName", photoUri).apply()
    }

    suspend fun searchArtistImagesCandidates(artistName: String): List<ArtistImageCandidate> = withContext(Dispatchers.IO) {
        val clean = artistName.trim()
        if (clean.isBlank() || clean.equals(currentStrings().unknownArtistName, true) || clean.equals("<unknown>", true)) {
            return@withContext emptyList()
        }
        val encName = try {
            java.net.URLEncoder.encode(clean, "UTF-8")
        } catch (e: Exception) {
            return@withContext emptyList()
        }

        coroutineScope {
            val deezerDeferred = async {
                val list = mutableListOf<ArtistImageCandidate>()
                try {
                    val url = "https://api.deezer.com/search/artist?q=$encName&limit=4"
                    val req = okhttp3.Request.Builder()
                        .url(url)
                        .header("User-Agent", "DentarunePlayer/1.0 (Android)")
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body?.string()
                            if (!body.isNullOrBlank()) {
                                val data = JSONObject(body).optJSONArray("data")
                                if (data != null) {
                                    for (i in 0 until data.length()) {
                                        val item = data.getJSONObject(i)
                                        val img = item.optString("picture_xl").takeIf { it.isNotBlank() && !it.contains("/images/artist//") }
                                            ?: item.optString("picture_big").takeIf { it.isNotBlank() && !it.contains("/images/artist//") }
                                        val name = item.optString("name", clean)
                                        if (!img.isNullOrBlank()) {
                                            list.add(ArtistImageCandidate(img, "Deezer", name))
                                        }
                                    }
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}
                list
            }

            val itunesDeferred = async {
                val list = mutableListOf<ArtistImageCandidate>()
                for (country in listOf("JP", "US")) {
                    try {
                        val url = "https://itunes.apple.com/search?term=$encName&country=$country&entity=song&limit=4"
                        val req = okhttp3.Request.Builder()
                            .url(url)
                            .header("User-Agent", "DentarunePlayer/1.0 (Android)")
                            .build()
                        httpClient.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) {
                                val body = resp.body?.string()
                                if (!body.isNullOrBlank()) {
                                    val results = JSONObject(body).optJSONArray("results")
                                    if (results != null) {
                                        for (i in 0 until results.length()) {
                                            val item = results.getJSONObject(i)
                                            val art100 = item.optString("artworkUrl100")
                                            val aName = item.optString("artistName", clean)
                                            val colName = item.optString("collectionName", aName)
                                            if (art100.isNotBlank()) {
                                                val hiRes = art100.replace("100x100bb", "600x600bb")
                                                list.add(ArtistImageCandidate(hiRes, "Apple Music", "$aName • $colName"))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } catch (_: Exception) {}
                }
                list
            }

            val audioDbDeferred = async {
                val list = mutableListOf<ArtistImageCandidate>()
                try {
                    val url = "https://www.theaudiodb.com/api/v1/json/2/search.php?s=$encName"
                    val req = okhttp3.Request.Builder()
                        .url(url)
                        .header("User-Agent", "DentarunePlayer/1.0 (Android)")
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body?.string()
                            if (!body.isNullOrBlank()) {
                                val artistsArr = JSONObject(body).optJSONArray("artists")
                                if (artistsArr != null) {
                                    for (i in 0 until artistsArr.length()) {
                                        val item = artistsArr.getJSONObject(i)
                                        val name = item.optString("strArtist", clean)
                                        val thumb = item.optString("strArtistThumb").takeIf { it.isNotBlank() && it != "null" }
                                        val fanart = item.optString("strArtistFanart").takeIf { it.isNotBlank() && it != "null" }
                                        if (!thumb.isNullOrBlank()) {
                                            list.add(ArtistImageCandidate(thumb, "TheAudioDB", name))
                                        }
                                        if (!fanart.isNullOrBlank()) {
                                            list.add(ArtistImageCandidate(fanart, "TheAudioDB", "$name (Fanart)"))
                                        }
                                    }
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}
                list
            }

            val wikiDeferred = async {
                val list = mutableListOf<ArtistImageCandidate>()
                for (lang in listOf("ja", "en", "ru")) {
                    try {
                        val url = "https://$lang.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=$encName&gsrlimit=2&prop=pageimages&format=json&pithumbsize=800"
                        val req = okhttp3.Request.Builder()
                            .url(url)
                            .header("User-Agent", "DentarunePlayer/1.0 (Android)")
                            .build()
                        httpClient.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) {
                                val body = resp.body?.string()
                                if (!body.isNullOrBlank()) {
                                    val pages = JSONObject(body).optJSONObject("query")?.optJSONObject("pages")
                                    if (pages != null) {
                                        val keys = pages.keys()
                                        while (keys.hasNext()) {
                                            val page = pages.getJSONObject(keys.next())
                                            val source = page.optJSONObject("thumbnail")?.optString("source")
                                            val title = page.optString("title", clean)
                                            if (!source.isNullOrBlank()) {
                                                list.add(ArtistImageCandidate(source, "Wikipedia", title))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } catch (_: Exception) {}
                }
                list
            }

            awaitAll(deezerDeferred, audioDbDeferred, wikiDeferred, itunesDeferred)
                .flatten()
                .distinctBy { it.imageUrl }
        }
    }

    private fun loadCustomPlaylistsInternal(): List<Playlist> {
        val jsonStr = prefs.getString("custom_playlists_json", "[]") ?: "[]"
        val list = mutableListOf<Playlist>()
        try {
            val jsonArray = JSONArray(jsonStr)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val id = obj.getLong("id")
                val title = obj.getString("title")
                val coverUri = if (obj.has("coverUri") && !obj.isNull("coverUri")) obj.getString("coverUri") else null
                val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                val trackIdsArr = obj.optJSONArray("trackIds") ?: JSONArray()
                val trackIds = mutableListOf<Long>()
                for (j in 0 until trackIdsArr.length()) {
                    trackIds.add(trackIdsArr.getLong(j))
                }
                list.add(
                    Playlist(
                        id = id,
                        title = title,
                        coverUri = coverUri,
                        trackIds = trackIds,
                        isSystemFavorites = false,
                        createdAt = createdAt
                    )
                )
            }
        } catch (e: Exception) {
            android.util.Log.w("AudioRepository", "AudioRepository error", e)
        }
        return list
    }

    private fun saveCustomPlaylistsInternal(playlists: List<Playlist>) {
        val arr = JSONArray()
        playlists.forEach { pl ->
            val obj = JSONObject()
            obj.put("id", pl.id)
            obj.put("title", pl.title)
            obj.put("coverUri", pl.coverUri)
            obj.put("createdAt", pl.createdAt)
            val trackIdsArr = JSONArray()
            pl.trackIds.forEach { trackIdsArr.put(it) }
            obj.put("trackIds", trackIdsArr)
            arr.put(obj)
        }
        prefs.edit().putString("custom_playlists_json", arr.toString()).apply()
    }

    private val httpClient = okhttp3.OkHttpClient.Builder()
        .connectTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    private val offlineLyricsDir: File
        get() = File(context.filesDir, "offline_lyrics_cache").apply {
            if (!exists()) mkdirs()
        }

    companion object {
        const val APP_THEME_MODE_KEY = "app_theme_mode"

        fun getSavedAppThemeModeSync(context: Context): AppThemeMode {
            val prefs = context.getSharedPreferences("music_player_prefs", Context.MODE_PRIVATE)
            val raw = prefs.getString(APP_THEME_MODE_KEY, AppThemeMode.DARK_CONTRAST.name)
                ?: AppThemeMode.DARK_CONTRAST.name
            return runCatching { AppThemeMode.valueOf(raw) }.getOrDefault(AppThemeMode.DARK_CONTRAST)
        }

        private const val LYRICS_CACHE_SCHEMA_VERSION = 2
        private const val NEGATIVE_CACHE_TTL_MS = 7L * 24L * 60L * 60L * 1000L
        private const val NEGATIVE_CACHE_PREFIX = "lyrics_neg_v2_"
        private const val LEGACY_STAGED_NOT_FOUND_IDS_KEY = "staged_preload_not_found_ids"
        private const val LEGACY_PENDING_SUMMARY_KEY = "pending_lyrics_preload_summary_json"
        private const val LAST_DOWNLOAD_SUMMARY_KEY = "last_lyrics_download_summary_json"
        private const val FAILED_LYRICS_TRACK_IDS_KEY = "last_lyrics_failed_track_ids"

        val DEFAULT_PRODUCTION_RETRY_ROUND_DELAYS_MS: List<Long> = listOf(30_000L, 120_000L)

        internal val embeddedTagProvider = EmbeddedTagLyricsProvider()
        internal val localFileProvider = LocalFileLyricsProvider()
        internal val lrcLibGetProvider = LrcLibGetProvider()
        internal val lrcLibSearchProvider = LrcLibSearchProvider()
        internal val netEaseProvider = NetEaseLyricsProvider()
        internal val qqMusicProvider = QqMusicLyricsProvider()
        internal val kugouProvider = KugouLyricsProvider()
        internal val lyricsOvhProvider = LyricsOvhProvider()
        internal val chartLyricsProvider = ChartLyricsProvider()

        private val builtInOnlineProviderNames = setOf(
            lrcLibGetProvider.name,
            lrcLibSearchProvider.name,
            netEaseProvider.name,
            qqMusicProvider.name,
            kugouProvider.name,
            lyricsOvhProvider.name,
            chartLyricsProvider.name
        )

        internal val lyricsResultCache = java.util.concurrent.ConcurrentHashMap<Long, TrackLyricsResult>()

        @Volatile
        private var sharedInstance: AudioRepository? = null

        fun getInstance(context: Context): AudioRepository {
            val appCtx = context.applicationContext ?: context
            val current = sharedInstance
            if (current != null && current.context === appCtx) {
                return current
            }
            return synchronized(this) {
                val currentSync = sharedInstance
                if (currentSync != null && currentSync.context === appCtx) {
                    currentSync
                } else {
                    AudioRepository(appCtx).also { sharedInstance = it }
                }
            }
        }
    }

    fun migrateLegacyStagingLyricsIfNeeded(): Int {
        var migratedCount = 0
        val legacyStagingDir = File(context.filesDir, "offline_lyrics_staging")
        if (legacyStagingDir.exists() && legacyStagingDir.isDirectory) {
            val stagedFiles = legacyStagingDir.listFiles { f ->
                f.isFile && f.name.endsWith(".json") && f.length() > 0L
            }.orEmpty()
            for (staged in stagedFiles) {
                runCatching {
                    val target = File(offlineLyricsDir, staged.name)
                    if (!target.exists() || target.length() == 0L) {
                        val bytes = staged.readBytes()
                        writeBytesAtomically(target, bytes)
                        val idStr = staged.name.removePrefix("lyrics_").removeSuffix(".json")
                        val trackId = idStr.toLongOrNull()
                        if (trackId != null) {
                            offlineLyricsTrackIds.add(trackId)
                            loadLyricsFromFile(target)?.let { loaded ->
                                lyricsResultCache[trackId] = loaded
                                if (loaded.isPinned) {
                                    pinnedLyricsTrackIds.add(trackId)
                                }
                            }
                        }
                        migratedCount++
                    }
                    staged.delete()
                }
            }
            runCatching { legacyStagingDir.deleteRecursively() }
        }
        if (migratedCount > 0 && offlineLyricsStatsInitialized) {
            initOfflineLyricsStats()
        }
        if (prefs.contains(LEGACY_STAGED_NOT_FOUND_IDS_KEY) || prefs.contains(LEGACY_PENDING_SUMMARY_KEY)) {
            prefs.edit()
                .remove(LEGACY_STAGED_NOT_FOUND_IDS_KEY)
                .remove(LEGACY_PENDING_SUMMARY_KEY)
                .apply()
        }
        return migratedCount
    }

    suspend fun initAndMigrateLyricsLookupStateInternal(): Int = withContext(Dispatchers.IO) {
        try {
            val existingRows = lyricsLookupDao.getAll()
            lookupStateCache.clear()
            existingRows.forEach { lookupStateCache[it.trackId] = it }
            lyricsStateLoaded = true

            val negKeys = prefs.all.keys.filter { it.startsWith(NEGATIVE_CACHE_PREFIX) }
            if (negKeys.isEmpty()) {
                legacyLyricsPrefsMigrationDone = true
                return@withContext 0
            }

            val migratedEntities = mutableListOf<LyricsLookupStateEntity>()
            val dayMs = 24L * 60L * 60L * 1000L
            val nowMs = System.currentTimeMillis()
            for (key in negKeys) {
                val trackId = key.removePrefix(NEGATIVE_CACHE_PREFIX).toLongOrNull() ?: continue
                val raw = prefs.getString(key, null) ?: continue
                val sep = raw.indexOf('|')
                if (sep <= 0) continue
                val ts = raw.substring(0, sep).toLongOrNull() ?: nowMs
                val sig = raw.substring(sep + 1)
                val entity = LyricsLookupStateEntity(
                    trackId = trackId,
                    signature = sig,
                    status = LyricsLookupStatus.NOT_FOUND,
                    failCount = 1,
                    consecutiveErrorCount = 0,
                    lastCheckedAt = ts,
                    nextCheckAt = ts + 3L * dayMs,
                    lastSource = "",
                    lastReason = "MIGRATED_NEG_V2",
                    localCheckedModifiedSec = 0L
                )
                migratedEntities.add(entity)
                lookupStateCache[trackId] = entity
            }

            if (migratedEntities.isNotEmpty()) {
                lyricsLookupDao.upsertAll(migratedEntities)
            }

            val editor = prefs.edit()
            negKeys.forEach { editor.remove(it) }
            editor.apply()
            legacyLyricsPrefsMigrationDone = true

            migratedEntities.size
        } catch (_: Exception) {
            0
        }
    }

    fun initAndMigrateLyricsLookupState(): Int {
        return runBlocking(Dispatchers.IO) {
            initAndMigrateLyricsLookupStateInternal()
        }
    }

    fun getOfflineLyricsCount(): Int {
        ensureOfflineLyricsIndexLoaded()
        return cachedOfflineLyricsCount.get()
    }

    fun getOfflineLyricsCacheSizeBytes(): Long {
        ensureOfflineLyricsIndexLoaded()
        return cachedOfflineLyricsSize.get()
    }

    private fun onOfflineLyricsFileDeleted(file: File) {
        val len = file.length()
        val trackId = file.name.removePrefix("lyrics_").removeSuffix(".json").toLongOrNull()
        synchronized(offlineLyricsIndexLock) {
            if (trackId != null) {
                offlineLyricsTrackIds.remove(trackId)
                pinnedLyricsTrackIds.remove(trackId)
            }
            if (offlineLyricsStatsInitialized) {
                cachedOfflineLyricsCount.updateAndGet { (it - 1).coerceAtLeast(0) }
                cachedOfflineLyricsSize.updateAndGet { (it - len).coerceAtLeast(0L) }
            }
        }
    }

    fun getAutoDownloadNewLyrics(): Boolean =
        prefs.getBoolean("auto_download_new_lyrics", false)

    fun setAutoDownloadNewLyrics(enabled: Boolean, currentTracks: List<AudioTrack> = emptyList()) {
        prefs.edit()
            .putBoolean("auto_download_new_lyrics", enabled)
            .remove("auto_download_new_lyrics_baseline_sec")
            .remove("auto_download_known_track_ids")
            .apply()
    }

    fun getAutoDownloadLyricsWifiOnly(): Boolean =
        prefs.getBoolean("auto_download_lyrics_wifi_only", true)

    fun setAutoDownloadLyricsWifiOnly(wifiOnly: Boolean) {
        prefs.edit().putBoolean("auto_download_lyrics_wifi_only", wifiOnly).apply()
    }

    fun getAutoDownloadChargingIdleOnly(): Boolean =
        prefs.getBoolean("auto_download_charging_idle_only", true)

    fun setAutoDownloadChargingIdleOnly(enabled: Boolean) {
        prefs.edit().putBoolean("auto_download_charging_idle_only", enabled).apply()
    }

    @Suppress("DEPRECATION")
    fun isWifiConnected(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val network = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(network) ?: return false
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            } else {
                val info = cm.activeNetworkInfo
                info != null && info.isConnected && info.type == ConnectivityManager.TYPE_WIFI
            }
        } catch (_: Exception) {
            false
        }
    }

    @Suppress("DEPRECATION")
    fun isUnmeteredNetworkConnected(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val network = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(network) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            } else {
                isWifiConnected()
            }
        } catch (_: Exception) {
            false
        }
    }

    fun isBatteryLow(): Boolean {
        return try {
            val batteryStatus = context.registerReceiver(
                null,
                android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)
            ) ?: return false
            val level = batteryStatus.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
            val scale = batteryStatus.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1)
            level >= 0 && scale > 0 && (level.toFloat() / scale.toFloat()) < 0.15f
        } catch (_: Exception) {
            false
        }
    }

    @Suppress("DEPRECATION")
    fun isNetworkConnected(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val network = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(network) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            } else {
                val info = cm.activeNetworkInfo
                info != null && info.isConnected
            }
        } catch (_: Exception) {
            false
        }
    }

    fun hasAskedNotificationPermissionForLyrics(): Boolean =
        prefs.getBoolean("lyrics_notif_permission_asked", false)

    fun setAskedNotificationPermissionForLyrics(asked: Boolean) {
        prefs.edit().putBoolean("lyrics_notif_permission_asked", asked).apply()
    }

    fun saveLastLyricsDownloadSummary(summary: LyricsDownloadSummary?) {
        if (summary == null) {
            prefs.edit().remove(LAST_DOWNLOAD_SUMMARY_KEY).apply()
            return
        }
        val json = JSONObject().apply {
            put("totalTracksToSearch", summary.totalTracksToSearch)
            put("foundCount", summary.foundCount)
            put("notFoundCount", summary.notFoundCount)
            put("failedCount", summary.failedCount)
        }.toString()
        prefs.edit().putString(LAST_DOWNLOAD_SUMMARY_KEY, json).apply()
    }

    fun getLastLyricsDownloadSummary(): LyricsDownloadSummary? {
        val raw = prefs.getString(LAST_DOWNLOAD_SUMMARY_KEY, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            LyricsDownloadSummary(
                totalTracksToSearch = obj.optInt("totalTracksToSearch", 0),
                foundCount = obj.optInt("foundCount", 0),
                notFoundCount = obj.optInt("notFoundCount", 0),
                failedCount = obj.optInt("failedCount", 0)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun getFailedLyricsTrackIds(): Set<Long> {
        val fromRoom = lookupStateCache.values
            .filter { it.status == LyricsLookupStatus.ERROR }
            .map { it.trackId }
            .toSet()
        val fromPrefs = prefs.getStringSet(FAILED_LYRICS_TRACK_IDS_KEY, emptySet())
            ?.mapNotNull { it.toLongOrNull() }
            ?.toSet() ?: emptySet()
        return fromRoom + fromPrefs
    }

    fun saveFailedLyricsTrackIds(ids: Set<Long>) {
        if (ids.isEmpty()) {
            prefs.edit().remove(FAILED_LYRICS_TRACK_IDS_KEY).apply()
        } else {
            prefs.edit().putStringSet(FAILED_LYRICS_TRACK_IDS_KEY, ids.map { it.toString() }.toSet()).apply()
        }
    }

    data class LyricsDownloadProgress(
        val checkedCount: Int,
        val totalCount: Int,
        val savedCount: Int,
        val notFoundCount: Int,
        val failedCount: Int
    )

    data class AutoDownloadLyricsSummary(
        val downloadedCount: Int,
        val notFoundCount: Int,
        val failedCount: Int,
        val totalCandidates: Int,
        val interruptedByNetworkOrWifi: Boolean = false,
        val waitingForWifi: Boolean = false,
        val stopReason: String = "COMPLETED"
    )

    fun prioritizeTracksForLyricsLookup(tracks: List<AudioTrack>): List<AudioTrack> {
        if (tracks.size <= 1) return tracks
        val sessions = loadPlaySessionRecordsInternal()
        val playCountByTrackId = HashMap<Long, Int>()
        val lastPlayedByTrackId = HashMap<Long, Long>()
        for (s in sessions) {
            if (s.trackId > 0L) {
                playCountByTrackId[s.trackId] = (playCountByTrackId[s.trackId] ?: 0) + 1
                val prevTs = lastPlayedByTrackId[s.trackId] ?: 0L
                if (s.timestampMs > prevTs) {
                    lastPlayedByTrackId[s.trackId] = s.timestampMs
                }
            }
        }
        return tracks.sortedWith(
            compareByDescending<AudioTrack> { lastPlayedByTrackId[it.id] ?: 0L }
                .thenByDescending { playCountByTrackId[it.id] ?: 0 }
                .thenByDescending { it.dateAddedSec }
                .thenByDescending { it.id }
        )
    }

    suspend fun quickDownloadLyricsForNewTracksOnStartup(
        allTracks: List<AudioTrack>,
        maxNewTracks: Int = 20,
        onlineProvidersOverride: List<List<LyricsProvider>>? = null
    ): Int = withContext(Dispatchers.IO) {
        if (!getAutoDownloadNewLyrics() || allTracks.isEmpty()) return@withContext 0
        if (onlineProvidersOverride == null && (!isUnmeteredNetworkConnected() || isBatteryLow())) {
            return@withContext 0
        }
        val lastQuickCheckSec = prefs.getLong("lyrics_quick_new_tracks_last_sec", 0L)
        val maxTrackDateSec = allTracks.maxOfOrNull { it.dateAddedSec } ?: 0L
        if (lastQuickCheckSec <= 0L) {

            if (maxTrackDateSec > 0L) {
                prefs.edit().putLong("lyrics_quick_new_tracks_last_sec", maxTrackDateSec).apply()
            }
            return@withContext 0
        }
        val nowMs = System.currentTimeMillis()
        val newCandidates = allTracks
            .filter { track ->
                track.dateAddedSec > lastQuickCheckSec &&
                    !hasOfflineCachedLyrics(track.id) &&
                    !shouldSkipTrackInAutoPass(track, nowMs)
            }
            .sortedByDescending { it.dateAddedSec }
            .take(maxNewTracks.coerceIn(1, 20))

        if (maxTrackDateSec > lastQuickCheckSec) {
            prefs.edit().putLong("lyrics_quick_new_tracks_last_sec", maxTrackDateSec).apply()
        }
        if (newCandidates.isEmpty()) return@withContext 0

        val summary = downloadMissingLyrics(
            tracks = newCandidates,
            onlyFailedTracks = false,
            skipNegativeCached = true,
            onlineProvidersOverride = onlineProvidersOverride,
            retryRoundDelaysMs = emptyList(),
            maxTracksLimit = maxNewTracks.coerceIn(1, 20),
            maxDurationMs = 120_000L,
            abortCondition = {
                !getAutoDownloadNewLyrics() || (onlineProvidersOverride == null && (!isUnmeteredNetworkConnected() || isBatteryLow()))
            }
        )
        summary.foundCount
    }

    suspend fun autoDownloadMissingLyricsIfNeeded(
        allTracks: List<AudioTrack>,
        onProgress: (suspend (current: Int, total: Int) -> Unit)? = null,
        onDetailedProgress: (suspend (LyricsDownloadProgress) -> Unit)? = null,
        onlineProvidersOverride: List<List<LyricsProvider>>? = null,
        retryRoundDelaysMs: List<Long>? = null,
        maxTracksPerRun: Int = 150,
        maxRunDurationMs: Long = 8L * 60L * 1000L,
        isStoppedCheck: (() -> Boolean)? = null
    ): AutoDownloadLyricsSummary = withContext(Dispatchers.IO) {
        if (!getAutoDownloadNewLyrics() || allTracks.isEmpty()) {
            return@withContext AutoDownloadLyricsSummary(0, 0, 0, 0)
        }
        val nowMs = System.currentTimeMillis()
        val eligibleTracks = allTracks.filter { !hasOfflineCachedLyrics(it.id) && !shouldSkipTrackInAutoPass(it, nowMs) }
        val missingCandidatesCount = eligibleTracks.size
        if (missingCandidatesCount == 0) {
            return@withContext AutoDownloadLyricsSummary(0, 0, 0, 0)
        }
        if (getAutoDownloadLyricsWifiOnly() && !isWifiConnected()) {
            return@withContext AutoDownloadLyricsSummary(
                downloadedCount = 0,
                notFoundCount = 0,
                failedCount = 0,
                totalCandidates = missingCandidatesCount,
                interruptedByNetworkOrWifi = true,
                waitingForWifi = true,
                stopReason = "NETWORK"
            )
        }

        var stoppedBySystem = false
        val summary = downloadMissingLyrics(
            tracks = eligibleTracks,
            onlyFailedTracks = false,
            skipNegativeCached = true,
            onlineProvidersOverride = onlineProvidersOverride,
            retryRoundDelaysMs = retryRoundDelaysMs,
            maxTracksLimit = maxTracksPerRun,
            maxDurationMs = maxRunDurationMs,
            abortCondition = {
                val sysStopped = isStoppedCheck?.invoke() == true
                if (sysStopped) stoppedBySystem = true
                sysStopped || !getAutoDownloadNewLyrics() || (getAutoDownloadLyricsWifiOnly() && !isWifiConnected())
            },
            onProgress = { progress ->
                onProgress?.invoke(progress.checkedCount, progress.totalCount)
                onDetailedProgress?.invoke(progress)
            }
        )

        AutoDownloadLyricsSummary(
            downloadedCount = summary.foundCount,
            notFoundCount = summary.notFoundCount,
            failedCount = summary.failedCount,
            totalCandidates = summary.totalTracksToSearch,
            interruptedByNetworkOrWifi = summary.interruptedByNetworkOrWifi,
            waitingForWifi = summary.waitingForWifi,
            stopReason = if (stoppedBySystem) "STOPPED" else if (summary.interruptedByNetworkOrWifi) "NETWORK" else "COMPLETED"
        )
    }

    fun clearOfflineLyricsCache() {
        initAndMigrateLyricsLookupStateIfNeeded()
        ensureOfflineLyricsIndexLoaded()
        val pinnedIdsSnapshot = pinnedLyricsTrackIds.toSet()
        val pinnedEntries = lyricsResultCache.filter { it.value.isPinned || it.key in pinnedIdsSnapshot }
        lyricsResultCache.clear()
        lyricsResultCache.putAll(pinnedEntries)
        LyricsCircuitBreaker.resetAll()
        LyricsHostRateLimiter.resetAll()
        offlineLyricsDir.listFiles()?.forEach { file ->
            val trackId = file.name.removePrefix("lyrics_").removeSuffix(".json").toLongOrNull()
            if (trackId == null || !isTrackLyricsUserPinned(trackId)) {
                file.delete()
            }
        }
        val legacyStagingDir = File(context.filesDir, "offline_lyrics_staging")
        if (legacyStagingDir.exists()) {
            runCatching { legacyStagingDir.deleteRecursively() }
        }
        saveLastLyricsDownloadSummary(null)
        saveFailedLyricsTrackIds(emptySet())
        val preservedUserChoices = lookupStateCache.values.filter {
            it.status == LyricsLookupStatus.USER_PINNED || it.status == LyricsLookupStatus.USER_HIDDEN
        }
        clearAllNegativeLyricsCache()
        if (preservedUserChoices.isNotEmpty()) {
            preservedUserChoices.forEach { lookupStateCache[it.trackId] = it }
            runCatching {
                runBlocking(Dispatchers.IO) {
                    lyricsLookupDao.upsertAll(preservedUserChoices)
                }
            }
        }
        initOfflineLyricsStats()
    }

    fun resetNegativeLyricsCacheForRetry() {
        val nowMs = 0L
        for ((trackId, entity) in lookupStateCache.entries) {
            if (entity.status == LyricsLookupStatus.NOT_FOUND || entity.status == LyricsLookupStatus.ERROR) {
                lookupStateCache[trackId] = entity.copy(
                    status = LyricsLookupStatus.NOT_FOUND,
                    nextCheckAt = nowMs,
                    consecutiveErrorCount = 0
                )
            }
        }
        runCatching {
            runBlocking(Dispatchers.IO) {
                lyricsLookupDao.resetNotFoundAndErrorForRetry(nowMs = nowMs)
            }
        }
        clearLegacyPrefsNegativeCacheKeys()
        LyricsCircuitBreaker.resetAll()
        LyricsHostRateLimiter.resetAll()
        val emptyKeys = lyricsResultCache.entries.filter { it.value.lines.isEmpty() }.map { it.key }
        emptyKeys.forEach { lyricsResultCache.remove(it) }
    }

    fun resetAbandonedLyricsForRetry() {
        val nowMs = 0L
        for ((trackId, entity) in lookupStateCache.entries) {
            if (entity.status == LyricsLookupStatus.ABANDONED ||
                entity.status == LyricsLookupStatus.NOT_FOUND ||
                entity.status == LyricsLookupStatus.ERROR
            ) {
                lookupStateCache[trackId] = entity.copy(
                    status = LyricsLookupStatus.NOT_FOUND,
                    failCount = 0,
                    consecutiveErrorCount = 0,
                    nextCheckAt = nowMs
                )
            }
        }
        runCatching {
            runBlocking(Dispatchers.IO) {
                lyricsLookupDao.resetAbandonedForRetry(nowMs = nowMs)
                lyricsLookupDao.resetNotFoundAndErrorForRetry(nowMs = nowMs)
            }
        }
        LyricsCircuitBreaker.resetAll()
        LyricsHostRateLimiter.resetAll()
        val emptyKeys = lyricsResultCache.entries.filter { it.value.lines.isEmpty() }.map { it.key }
        emptyKeys.forEach { lyricsResultCache.remove(it) }
    }

    fun resetFailedLyricsForRetry() {
        val updatedEntities = mutableListOf<LyricsLookupStateEntity>()
        for ((trackId, entity) in lookupStateCache.entries) {
            if (entity.status == LyricsLookupStatus.ERROR) {
                val reset = entity.copy(
                    nextCheckAt = 0L,
                    consecutiveErrorCount = 0
                )
                lookupStateCache[trackId] = reset
                updatedEntities.add(reset)
            }
        }
        if (updatedEntities.isNotEmpty()) {
            runCatching {
                runBlocking(Dispatchers.IO) {
                    lyricsLookupDao.upsertAll(updatedEntities)
                }
            }
        }
        LyricsCircuitBreaker.resetAll()
        LyricsHostRateLimiter.resetAll()
        val emptyKeys = lyricsResultCache.entries.filter { it.value.lines.isEmpty() }.map { it.key }
        emptyKeys.forEach { lyricsResultCache.remove(it) }
    }

    fun getNegativeLyricsCachedCount(nowMs: Long = System.currentTimeMillis()): Int {
        initAndMigrateLyricsLookupStateIfNeeded()
        return lookupStateCache.values.count { entity ->
            entity.status == LyricsLookupStatus.NOT_FOUND && entity.nextCheckAt > nowMs
        }
    }

    fun getAwaitingRetryLyricsCount(nowMs: Long = System.currentTimeMillis()): Int {
        initAndMigrateLyricsLookupStateIfNeeded()
        return lookupStateCache.values.count { entity ->
            (entity.status == LyricsLookupStatus.NOT_FOUND || entity.status == LyricsLookupStatus.ERROR) &&
                entity.nextCheckAt > nowMs
        }
    }

    fun getAbandonedLyricsCount(): Int {
        initAndMigrateLyricsLookupStateIfNeeded()
        return lookupStateCache.values.count { it.status == LyricsLookupStatus.ABANDONED }
    }

    fun getUserPinnedLyricsCount(): Int {
        initAndMigrateLyricsLookupStateIfNeeded()
        return lookupStateCache.values.count {
            it.status == LyricsLookupStatus.USER_PINNED || it.status == LyricsLookupStatus.USER_HIDDEN
        }
    }

    fun isTrackLyricsUserPinned(trackId: Long): Boolean {
        initAndMigrateLyricsLookupStateIfNeeded()
        ensureOfflineLyricsIndexLoaded()
        if (lookupStateCache[trackId]?.status == LyricsLookupStatus.USER_PINNED) return true
        if (pinnedLyricsTrackIds.contains(trackId)) return true
        return lyricsResultCache[trackId]?.isPinned == true
    }

    fun isTrackLyricsUserHidden(trackId: Long): Boolean {
        initAndMigrateLyricsLookupStateIfNeeded()
        return lookupStateCache[trackId]?.status == LyricsLookupStatus.USER_HIDDEN
    }

    fun hasCustomLyricsChoice(trackId: Long): Boolean {
        return isTrackLyricsUserPinned(trackId) || isTrackLyricsUserHidden(trackId)
    }

    private fun initAndMigrateLyricsLookupStateIfNeeded() {
        if (lyricsStateLoaded && legacyLyricsPrefsMigrationDone) return
        initAndMigrateLyricsLookupState()
    }

    fun trackMetadataSignature(track: AudioTrack): String {
        return "${track.title.trim().lowercase(Locale.ROOT)}|${track.artist.trim().lowercase(Locale.ROOT)}|${track.album.trim().lowercase(Locale.ROOT)}|${track.durationMs / 1000L}"
    }

    internal fun isOldOrMissingMetadataForLyrics(track: AudioTrack): Boolean {
        val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val strings = currentStrings()
        val missingArtist = track.artist.isBlank() ||
            track.artist.equals("<unknown>", ignoreCase = true) ||
            track.artist.equals(strings.unknownArtistName, ignoreCase = true)
        val missingAlbum = track.album.isBlank() ||
            track.album.equals("<unknown>", ignoreCase = true) ||
            track.album.equals(strings.unknownAlbumTitle, ignoreCase = true)
        val isOldYear = track.year in 1..(currentYear - 5)
        return isOldYear || missingArtist || missingAlbum
    }

    fun isNegativeCached(track: AudioTrack, nowMs: Long = System.currentTimeMillis()): Boolean {
        initAndMigrateLyricsLookupStateIfNeeded()
        val entity = lookupStateCache[track.id] ?: return false
        if (entity.status == LyricsLookupStatus.USER_PINNED) return false
        if (entity.status == LyricsLookupStatus.USER_HIDDEN) return true
        val currentSig = trackMetadataSignature(track)
        if (entity.signature != currentSig) {
            clearNegativeCacheForTrack(track.id)
            return false
        }
        return when (entity.status) {
            LyricsLookupStatus.ABANDONED -> true
            LyricsLookupStatus.NOT_FOUND -> nowMs < entity.nextCheckAt
            else -> false
        }
    }

    fun shouldSkipTrackInAutoPass(track: AudioTrack, nowMs: Long = System.currentTimeMillis()): Boolean {
        initAndMigrateLyricsLookupStateIfNeeded()
        if (isTrackLyricsUserPinned(track.id) || isTrackLyricsUserHidden(track.id)) {
            return true
        }
        val entity = lookupStateCache[track.id] ?: return false
        val currentSig = trackMetadataSignature(track)
        if (entity.signature != currentSig) {
            clearNegativeCacheForTrack(track.id)
            return false
        }
        return when (entity.status) {
            LyricsLookupStatus.USER_PINNED, LyricsLookupStatus.USER_HIDDEN -> true
            LyricsLookupStatus.ABANDONED -> true
            LyricsLookupStatus.NOT_FOUND, LyricsLookupStatus.ERROR -> nowMs < entity.nextCheckAt
            LyricsLookupStatus.FOUND -> hasOfflineCachedLyrics(track.id)
            else -> false
        }
    }

    internal fun buildDefinitiveNotFoundEntity(
        track: AudioTrack,
        nowMs: Long = System.currentTimeMillis(),
        reason: String = "NOT_FOUND",
        localCheckedModifiedSec: Long = -1L
    ): LyricsLookupStateEntity {
        val currentSig = trackMetadataSignature(track)
        val existing = lookupStateCache[track.id]?.takeIf { it.signature == currentSig }
        val newFailCount = (existing?.failCount ?: 0) + 1
        val abandonedThreshold = if (isOldOrMissingMetadataForLyrics(track)) 3 else 4
        val dayMs = 24L * 60L * 60L * 1000L
        val backoffMs = when (newFailCount) {
            1 -> 3L * dayMs
            2 -> 7L * dayMs
            3 -> 14L * dayMs
            else -> 30L * dayMs
        }
        val newStatus = if (newFailCount >= abandonedThreshold) {
            LyricsLookupStatus.ABANDONED
        } else {
            LyricsLookupStatus.NOT_FOUND
        }
        val effectiveLocalMod = if (localCheckedModifiedSec >= 0L) {
            localCheckedModifiedSec
        } else {
            existing?.localCheckedModifiedSec ?: getAudioFileModifiedSec(track)
        }
        return LyricsLookupStateEntity(
            trackId = track.id,
            signature = currentSig,
            status = newStatus,
            failCount = newFailCount,
            consecutiveErrorCount = 0,
            lastCheckedAt = nowMs,
            nextCheckAt = nowMs + backoffMs,
            lastSource = "",
            lastReason = reason,
            localCheckedModifiedSec = effectiveLocalMod
        )
    }

    internal fun buildErrorLookupEntity(
        track: AudioTrack,
        nowMs: Long = System.currentTimeMillis(),
        reason: String = "NETWORK_ERROR",
        localCheckedModifiedSec: Long = -1L
    ): LyricsLookupStateEntity {
        val currentSig = trackMetadataSignature(track)
        val existing = lookupStateCache[track.id]?.takeIf { it.signature == currentSig }
        val preservedFailCount = existing?.failCount ?: 0
        val newConsecErrors = (existing?.consecutiveErrorCount ?: 0) + 1
        val hourMs = 60L * 60L * 1000L
        val backoffHours = when (newConsecErrors) {
            1 -> 6L
            2 -> 12L
            else -> 24L
        }
        val effectiveLocalMod = if (localCheckedModifiedSec >= 0L) {
            localCheckedModifiedSec
        } else {
            existing?.localCheckedModifiedSec ?: getAudioFileModifiedSec(track)
        }
        return LyricsLookupStateEntity(
            trackId = track.id,
            signature = currentSig,
            status = LyricsLookupStatus.ERROR,
            failCount = preservedFailCount,
            consecutiveErrorCount = newConsecErrors,
            lastCheckedAt = nowMs,
            nextCheckAt = nowMs + backoffHours * hourMs,
            lastSource = existing?.lastSource.orEmpty(),
            lastReason = reason,
            localCheckedModifiedSec = effectiveLocalMod
        )
    }

    internal fun buildFoundLookupEntity(
        track: AudioTrack,
        result: TrackLyricsResult,
        nowMs: Long = System.currentTimeMillis(),
        localCheckedModifiedSec: Long = -1L
    ): LyricsLookupStateEntity {
        val currentSig = trackMetadataSignature(track)
        val existing = lookupStateCache[track.id]?.takeIf { it.signature == currentSig }
        val effectiveLocalMod = if (localCheckedModifiedSec >= 0L) {
            localCheckedModifiedSec
        } else {
            existing?.localCheckedModifiedSec ?: getAudioFileModifiedSec(track)
        }
        return LyricsLookupStateEntity(
            trackId = track.id,
            signature = currentSig,
            status = LyricsLookupStatus.FOUND,
            failCount = 0,
            consecutiveErrorCount = 0,
            lastCheckedAt = nowMs,
            nextCheckAt = Long.MAX_VALUE,
            lastSource = result.sourceName,
            lastReason = if (result.isSynced) "SYNCED" else "PLAIN",
            localCheckedModifiedSec = effectiveLocalMod
        )
    }

    internal fun recordNegativeCache(
        track: AudioTrack,
        nowMs: Long = System.currentTimeMillis(),
        reason: String = "NOT_FOUND",
        batchBuffer: MutableList<LyricsLookupStateEntity>? = null
    ): LyricsLookupStateEntity {
        val entity = buildDefinitiveNotFoundEntity(track = track, nowMs = nowMs, reason = reason)
        lookupStateCache[track.id] = entity
        if (batchBuffer != null) {
            batchBuffer.removeAll { it.trackId == track.id }
            batchBuffer.add(entity)
        } else {
            runCatching {
                repoScope.launch {
                    lyricsLookupDao.upsert(entity)
                }
            }
        }
        return entity
    }

    internal fun recordErrorLookupState(
        track: AudioTrack,
        nowMs: Long = System.currentTimeMillis(),
        reason: String = "NETWORK_ERROR",
        batchBuffer: MutableList<LyricsLookupStateEntity>? = null
    ): LyricsLookupStateEntity {
        val entity = buildErrorLookupEntity(track = track, nowMs = nowMs, reason = reason)
        lookupStateCache[track.id] = entity
        if (batchBuffer != null) {
            batchBuffer.removeAll { it.trackId == track.id }
            batchBuffer.add(entity)
        } else {
            runCatching {
                repoScope.launch {
                    lyricsLookupDao.upsert(entity)
                }
            }
        }
        return entity
    }

    internal fun recordFoundLookupState(
        track: AudioTrack,
        result: TrackLyricsResult,
        nowMs: Long = System.currentTimeMillis(),
        batchBuffer: MutableList<LyricsLookupStateEntity>? = null
    ): LyricsLookupStateEntity {
        val entity = buildFoundLookupEntity(track = track, result = result, nowMs = nowMs)
        lookupStateCache[track.id] = entity
        if (batchBuffer != null) {
            batchBuffer.removeAll { it.trackId == track.id }
            batchBuffer.add(entity)
        } else {
            runCatching {
                repoScope.launch {
                    lyricsLookupDao.upsert(entity)
                }
            }
        }
        return entity
    }

    private fun clearNegativeCacheForTrack(trackId: Long) {
        lookupStateCache.remove(trackId)
        prefs.edit().remove("$NEGATIVE_CACHE_PREFIX$trackId").apply()
        runCatching {
            repoScope.launch {
                lyricsLookupDao.deleteById(trackId)
            }
        }
    }

    private fun clearLegacyPrefsNegativeCacheKeys() {
        val keys = prefs.all.keys.filter { it.startsWith(NEGATIVE_CACHE_PREFIX) }
        if (keys.isNotEmpty()) {
            val editor = prefs.edit()
            keys.forEach { editor.remove(it) }
            editor.apply()
        }
    }

    fun clearAllNegativeLyricsCache() {
        lookupStateCache.clear()
        clearLegacyPrefsNegativeCacheKeys()
        runCatching {
            runBlocking(Dispatchers.IO) {
                lyricsLookupDao.deleteAll()
            }
        }
    }

    private fun getAudioFileModifiedSec(track: AudioTrack): Long {
        if (track.filePath.isBlank()) return 0L
        return try {
            val f = File(track.filePath)
            if (f.exists()) (f.lastModified() / 1000L).coerceAtLeast(1L) else 0L
        } catch (_: Exception) {
            0L
        }
    }

    fun serializeLyricsResultToJson(result: TrackLyricsResult): String {
        val obj = JSONObject().apply {
            put("schemaVersion", LYRICS_CACHE_SCHEMA_VERSION)
            put("isSynced", result.isSynced)
            put("hasWordTiming", result.hasWordTiming)
            put("sourceName", result.sourceName)
            put("pinned", result.isPinned)
            val arr = JSONArray()
            result.lines.forEach { l ->
                arr.put(JSONObject().apply {
                    put("timeMs", l.timeMs)
                    put("text", l.text)
                    val explicitEnd = l.endMs ?: l.endTimeMs
                    if (explicitEnd != null) {
                        put("endTimeMs", explicitEnd)
                        put("endMs", explicitEnd)
                    }
                    val words = l.words
                    if (!words.isNullOrEmpty()) {
                        val wordsArr = JSONArray()
                        words.forEach { w ->
                            wordsArr.put(JSONObject().apply {
                                put("startMs", w.startMs)
                                put("endMs", w.endMs)
                                put("text", w.text)
                            })
                        }
                        put("words", wordsArr)
                    }
                })
            }
            put("lines", arr)
        }
        return obj.toString()
    }

    private fun writeBytesAtomically(targetFile: File, bytes: ByteArray) {
        val parentDir = targetFile.parentFile ?: return
        if (!parentDir.exists()) {
            parentDir.mkdirs()
        }
        val tmpFile = File(parentDir, "${targetFile.name}.${System.nanoTime()}.tmp")
        try {
            FileOutputStream(tmpFile).use { fos ->
                fos.write(bytes)
                fos.fd.sync()
            }
            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
        } catch (_: Exception) {
            runCatching { tmpFile.delete() }
        }
    }

    private fun saveLyricsToFile(file: File, result: TrackLyricsResult) {
        if (result.lines.isEmpty()) return
        try {
            val trackId = file.name.removePrefix("lyrics_").removeSuffix(".json").toLongOrNull()
            val hadOldFile = file.exists()
            val oldLen = if (hadOldFile) file.length() else 0L
            val bytes = serializeLyricsResultToJson(result).toByteArray(Charsets.UTF_8)
            writeBytesAtomically(file, bytes)
            val newLen = file.length().takeIf { it > 0L } ?: bytes.size.toLong()
            synchronized(offlineLyricsIndexLock) {
                if (trackId != null) {
                    offlineLyricsTrackIds.add(trackId)
                    if (result.isPinned) {
                        pinnedLyricsTrackIds.add(trackId)
                    } else {
                        pinnedLyricsTrackIds.remove(trackId)
                    }
                }
                if (offlineLyricsStatsInitialized) {
                    if (!hadOldFile) {
                        cachedOfflineLyricsCount.incrementAndGet()
                        cachedOfflineLyricsSize.addAndGet(newLen)
                    } else {
                        cachedOfflineLyricsSize.addAndGet(newLen - oldLen)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun saveLyricsToOfflineDisk(trackId: Long, result: TrackLyricsResult) {
        if (result.lines.isEmpty()) return
        val file = File(offlineLyricsDir, "lyrics_$trackId.json")
        saveLyricsToFile(file, result)
    }

    fun deserializeLyricsResultFromJson(jsonStr: String): TrackLyricsResult? {
        return try {
            val obj = JSONObject(jsonStr)
            val isSynced = obj.optBoolean("isSynced", true)
            val sourceName = obj.optString("sourceName", "Local")
            val isPinned = obj.optBoolean("pinned", false)
            val arr = obj.optJSONArray("lines") ?: return null
            val lines = mutableListOf<TimedLyric>()
            var anyWordTiming = obj.optBoolean("hasWordTiming", false)

            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val wordsJson = item.optJSONArray("words")
                val parsedWords = if (wordsJson != null && wordsJson.length() > 0) {
                    val list = mutableListOf<TimedWord>()
                    for (wIdx in 0 until wordsJson.length()) {
                        val wObj = wordsJson.optJSONObject(wIdx) ?: continue
                        val wText = wObj.optString("text", "")
                        if (wText.isNotEmpty()) {
                            list.add(
                                TimedWord(
                                    startMs = wObj.optLong("startMs", 0L),
                                    endMs = wObj.optLong("endMs", 0L),
                                    text = wText
                                )
                            )
                        }
                    }
                    if (list.isNotEmpty()) {
                        anyWordTiming = true
                        list
                    } else null
                } else null

                val text = item.optString("text", "")
                val parsedEndTimeMs = when {
                    item.has("endMs") -> item.optLong("endMs", -1L).takeIf { it > 0L }
                    item.has("endTimeMs") -> item.optLong("endTimeMs", -1L).takeIf { it > 0L }
                    else -> null
                }

                lines.add(
                    TimedLyric(
                        timeMs = item.optLong("timeMs", i * 3500L),
                        text = text,
                        words = parsedWords,
                        endTimeMs = parsedEndTimeMs,
                        endMs = parsedEndTimeMs
                    )
                )
            }
            if (lines.isNotEmpty()) {
                TrackLyricsResult(
                    lines = lines,
                    isSynced = isSynced,
                    sourceName = sourceName,
                    hasWordTiming = anyWordTiming,
                    fetchStatus = LyricsFetchStatus.FOUND,
                    isPinned = isPinned
                )
            } else null
        } catch (_: Exception) {
            null
        }
    }

    private fun loadLyricsFromFile(file: File): TrackLyricsResult? {
        return try {
            if (!file.exists() || file.length() == 0L) return null
            val res = deserializeLyricsResultFromJson(file.readText(Charsets.UTF_8))
            if (res == null) {
                onOfflineLyricsFileDeleted(file)
                file.delete()
            }
            res
        } catch (_: Exception) {
            null
        }
    }

    private fun loadLyricsFromOfflineDisk(trackId: Long): TrackLyricsResult? {
        if (!hasOfflineCachedLyrics(trackId)) return null
        val file = File(offlineLyricsDir, "lyrics_$trackId.json")
        return loadLyricsFromFile(file)
    }

    fun hasOfflineCachedLyrics(trackId: Long): Boolean {
        ensureOfflineLyricsIndexLoaded()
        return offlineLyricsTrackIds.contains(trackId)
    }

    suspend fun downloadMissingLyrics(
        tracks: List<AudioTrack>,
        onlyFailedTracks: Boolean = false,
        skipNegativeCached: Boolean = false,
        onlineProvidersOverride: List<List<LyricsProvider>>? = null,
        retryRoundDelaysMs: List<Long>? = null,
        maxTracksLimit: Int = Int.MAX_VALUE,
        maxDurationMs: Long = Long.MAX_VALUE,
        abortCondition: (() -> Boolean)? = null,
        onProgress: (suspend (LyricsDownloadProgress) -> Unit)? = null
    ): LyricsDownloadSummary = withContext(Dispatchers.IO) {

        offlineLyricsDir.listFiles { f -> f.name.endsWith(".tmp") }?.forEach { it.delete() }
        initAndMigrateLyricsLookupStateIfNeeded()

        val nowMs = System.currentTimeMillis()
        val recordedFailedIds = getFailedLyricsTrackIds()
        val filteredTracks = when {
            onlyFailedTracks && recordedFailedIds.isNotEmpty() -> {
                tracks.filter {
                    !hasOfflineCachedLyrics(it.id) &&
                        !isTrackLyricsUserPinned(it.id) &&
                        !isTrackLyricsUserHidden(it.id) &&
                        it.id in recordedFailedIds
                }
            }
            onlyFailedTracks -> {
                tracks.filter { !hasOfflineCachedLyrics(it.id) && !shouldSkipTrackInAutoPass(it, nowMs) }
            }
            skipNegativeCached -> {
                tracks.filter { !hasOfflineCachedLyrics(it.id) && !shouldSkipTrackInAutoPass(it, nowMs) }
            }
            else -> {
                tracks.filter {
                    !hasOfflineCachedLyrics(it.id) &&
                        !isTrackLyricsUserPinned(it.id) &&
                        !isTrackLyricsUserHidden(it.id) &&
                        lookupStateCache[it.id]?.status != LyricsLookupStatus.ABANDONED
                }
            }
        }

        val tracksToSearch = prioritizeTracksForLyricsLookup(filteredTracks)

        val total = tracksToSearch.size
        if (total == 0) {
            return@withContext LyricsDownloadSummary(
                totalTracksToSearch = 0,
                foundCount = 0,
                notFoundCount = 0,
                failedCount = 0
            )
        }

        val effectiveRetryDelays = retryRoundDelaysMs
            ?: if (onlineProvidersOverride != null) listOf(10L, 20L) else DEFAULT_PRODUCTION_RETRY_ROUND_DELAYS_MS

        val updatedFailedIds = recordedFailedIds.toMutableSet()
        val retryQueue = mutableListOf<AudioTrack>()
        val dbBatchBuffer = mutableListOf<LyricsLookupStateEntity>()
        var found = 0
        var notFound = 0
        var failed = 0
        var checked = 0
        var interruptedByAbort = false
        var stopReasonCode = "COMPLETED"
        val passStartMs = System.currentTimeMillis()
        val requestsBefore = LyricsSearchTraceLogger.getTotalRequestCount()

        suspend fun flushDbBatchIfNeeded(force: Boolean = false) {
            if (dbBatchBuffer.isNotEmpty() && (force || dbBatchBuffer.size >= 20)) {
                val toWrite = dbBatchBuffer.toList()
                dbBatchBuffer.clear()
                runCatching { lyricsLookupDao.upsertAll(toWrite) }
            }
        }

        try {
            for ((index, track) in tracksToSearch.withIndex()) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                if (abortCondition?.invoke() == true) {
                    interruptedByAbort = true
                    stopReasonCode = if (!isNetworkConnected() || (getAutoDownloadLyricsWifiOnly() && !isWifiConnected())) {
                        "NETWORK"
                    } else {
                        "STOPPED"
                    }
                    break
                }
                if (checked >= maxTracksLimit) {
                    stopReasonCode = "TRACK_LIMIT"
                    break
                }
                if (System.currentTimeMillis() - passStartMs >= maxDurationMs) {
                    stopReasonCode = "TIME_LIMIT"
                    break
                }

                val wasAlreadyNegativeCached = isNegativeCached(track)
                val bulkResult = fetchLyricsInternal(
                    track = track,
                    forceRefresh = false,
                    persistToPermanentCache = true,
                    onlineProvidersOverride = onlineProvidersOverride,
                    profile = LookupProfile.BULK,
                    profileLabel = "BULK",
                    recordNegativeOnDefinitiveNotFound = false,
                    batchBuffer = dbBatchBuffer
                )

                when {
                    bulkResult.lines.isNotEmpty() -> {
                        found++
                        updatedFailedIds.remove(track.id)
                    }
                    bulkResult.fetchStatus == LyricsFetchStatus.NETWORK_ERROR -> {
                        retryQueue.add(track)
                        updatedFailedIds.add(track.id)
                    }
                    else -> {

                        if (wasAlreadyNegativeCached) {
                            notFound++
                            updatedFailedIds.remove(track.id)
                        } else {
                            if (abortCondition?.invoke() == true) {
                                interruptedByAbort = true
                                stopReasonCode = if (!isNetworkConnected() || (getAutoDownloadLyricsWifiOnly() && !isWifiConnected())) {
                                    "NETWORK"
                                } else {
                                    "STOPPED"
                                }
                                break
                            }
                            val verifiedResult = fetchLyricsInternal(
                                track = track,
                                forceRefresh = false,
                                persistToPermanentCache = true,
                                onlineProvidersOverride = onlineProvidersOverride,
                                profile = LookupProfile.INTERACTIVE,
                                profileLabel = "BULK_VERIFY",
                                recordNegativeOnDefinitiveNotFound = true,
                                batchBuffer = dbBatchBuffer
                            )
                            when {
                                verifiedResult.lines.isNotEmpty() -> {
                                    found++
                                    updatedFailedIds.remove(track.id)
                                }
                                verifiedResult.fetchStatus == LyricsFetchStatus.NETWORK_ERROR -> {
                                    retryQueue.add(track)
                                    updatedFailedIds.add(track.id)
                                }
                                else -> {
                                    notFound++
                                    updatedFailedIds.remove(track.id)
                                }
                            }
                        }
                    }
                }

                checked = index + 1
                failed = retryQueue.size
                flushDbBatchIfNeeded(force = false)
                onProgress?.invoke(
                    LyricsDownloadProgress(
                        checkedCount = checked,
                        totalCount = total,
                        savedCount = found,
                        notFoundCount = notFound,
                        failedCount = failed
                    )
                )
            }

            if (!interruptedByAbort && stopReasonCode == "COMPLETED" && retryQueue.isNotEmpty() && effectiveRetryDelays.isNotEmpty()) {
                for ((roundIdx, roundDelayMs) in effectiveRetryDelays.take(2).withIndex()) {
                    if (retryQueue.isEmpty()) break
                    if (abortCondition?.invoke() == true) {
                        interruptedByAbort = true
                        stopReasonCode = "STOPPED"
                        break
                    }
                    if (System.currentTimeMillis() - passStartMs >= maxDurationMs) {
                        stopReasonCode = "TIME_LIMIT"
                        break
                    }

                    var remainingWait = roundDelayMs
                    while (remainingWait > 0L) {
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        if (abortCondition?.invoke() == true) {
                            interruptedByAbort = true
                            stopReasonCode = "STOPPED"
                            break
                        }
                        val step = minOf(remainingWait, 250L)
                        delay(step)
                        remainingWait -= step
                    }
                    if (interruptedByAbort) break

                    val roundCandidates = retryQueue.toList()
                    retryQueue.clear()

                    for (track in roundCandidates) {
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        if (abortCondition?.invoke() == true) {
                            interruptedByAbort = true
                            stopReasonCode = "STOPPED"
                            retryQueue.add(track)
                            continue
                        }

                        val retryResult = fetchLyricsInternal(
                            track = track,
                            forceRefresh = true,
                            persistToPermanentCache = true,
                            onlineProvidersOverride = onlineProvidersOverride,
                            profile = LookupProfile.INTERACTIVE,
                            profileLabel = "RETRY_${roundIdx + 1}",
                            recordNegativeOnDefinitiveNotFound = true,
                            batchBuffer = dbBatchBuffer
                        )

                        when {
                            retryResult.lines.isNotEmpty() -> {
                                found++
                                updatedFailedIds.remove(track.id)
                            }
                            retryResult.fetchStatus == LyricsFetchStatus.NOT_FOUND -> {
                                notFound++
                                updatedFailedIds.remove(track.id)
                            }
                            else -> {
                                retryQueue.add(track)
                                updatedFailedIds.add(track.id)
                            }
                        }
                        failed = retryQueue.size
                        flushDbBatchIfNeeded(force = false)
                        onProgress?.invoke(
                            LyricsDownloadProgress(
                                checkedCount = checked,
                                totalCount = total,
                                savedCount = found,
                                notFoundCount = notFound,
                                failedCount = failed
                            )
                        )
                    }
                    if (interruptedByAbort) break
                }
            }
        } finally {

            val endNowMs = System.currentTimeMillis()
            for (failedTrack in retryQueue) {
                recordErrorLookupState(
                    track = failedTrack,
                    nowMs = endNowMs,
                    reason = "NETWORK_ERROR",
                    batchBuffer = dbBatchBuffer
                )
            }
            flushDbBatchIfNeeded(force = true)

            failed = retryQueue.size
            if (checked > 0) {
                saveFailedLyricsTrackIds(updatedFailedIds)
                saveLastLyricsDownloadSummary(
                    LyricsDownloadSummary(
                        totalTracksToSearch = total,
                        foundCount = found,
                        notFoundCount = notFound,
                        failedCount = failed
                    )
                )
                val elapsedMs = (endNowMs - passStartMs).coerceAtLeast(0L)
                val requestsSent = (LyricsSearchTraceLogger.getTotalRequestCount() - requestsBefore).coerceAtLeast(0L).toInt()
                if (onlineProvidersOverride == null) {
                    val runMode = if (maxTracksLimit < Int.MAX_VALUE || skipNegativeCached) "AUTO" else "MANUAL"
                    LyricsSearchTraceLogger.recordRunSummary(
                        mode = runMode,
                        tracksChecked = checked,
                        requestsCount = requestsSent,
                        durationMs = elapsedMs,
                        stopReasonCode = stopReasonCode
                    )
                }
            }
        }

        val waitingForWifiNow = interruptedByAbort && getAutoDownloadLyricsWifiOnly() && !isWifiConnected()
        val interruptedByNetOrWifi = interruptedByAbort && (waitingForWifiNow || !isNetworkConnected())

        LyricsDownloadSummary(
            totalTracksToSearch = total,
            foundCount = found,
            notFoundCount = notFound,
            failedCount = failed,
            interruptedByNetworkOrWifi = interruptedByNetOrWifi,
            waitingForWifi = waitingForWifiNow
        )
    }

    suspend fun preloadAllLyricsOffline(
        tracks: List<AudioTrack>,
        onProgress: suspend (loaded: Int, total: Int) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val summary = downloadMissingLyrics(
            tracks = tracks,
            onProgress = { progress ->
                onProgress(progress.checkedCount, progress.totalCount)
            }
        )
        summary.foundCount
    }

    suspend fun getLyricsResultForTrack(
        track: AudioTrack?,
        forceRefresh: Boolean = false
    ): TrackLyricsResult = fetchLyricsInternal(
        track = track,
        forceRefresh = forceRefresh,
        persistToPermanentCache = true,
        profile = LookupProfile.INTERACTIVE,
        profileLabel = LookupProfile.INTERACTIVE.name,
        recordNegativeOnDefinitiveNotFound = true
    )

    internal suspend fun fetchLyricsInternal(
        track: AudioTrack?,
        forceRefresh: Boolean,
        persistToPermanentCache: Boolean,
        onlineProvidersOverride: List<List<LyricsProvider>>? = null,
        profile: LookupProfile = LookupProfile.INTERACTIVE,
        profileLabel: String = profile.name,
        recordNegativeOnDefinitiveNotFound: Boolean = (profile == LookupProfile.INTERACTIVE),
        bypassLocalAndDiskCache: Boolean = false,
        batchBuffer: MutableList<LyricsLookupStateEntity>? = null
    ): TrackLyricsResult = withContext(Dispatchers.IO) {
        if (track == null) {
            return@withContext TrackLyricsResult(
                lines = emptyList(),
                isSynced = false,
                sourceName = "",
                hasWordTiming = false,
                fetchStatus = LyricsFetchStatus.NOT_FOUND
            )
        }

        LyricsLookupContextHolder.set(
            trackId = track.id,
            trackTitle = track.displayTitle,
            trackArtist = track.displayArtist,
            profile = profile,
            profileLabel = profileLabel
        )

        try {
            if (!bypassLocalAndDiskCache) {

                if (isTrackLyricsUserHidden(track.id)) {
                    return@withContext TrackLyricsResult(
                        lines = emptyList(),
                        isSynced = false,
                        sourceName = "",
                        hasWordTiming = false,
                        fetchStatus = LyricsFetchStatus.NOT_FOUND,
                        isHidden = true
                    )
                }
                if (isTrackLyricsUserPinned(track.id)) {
                    val pinnedDisk = loadLyricsFromOfflineDisk(track.id)?.copy(isPinned = true)
                        ?: lyricsResultCache[track.id]?.takeIf { it.lines.isNotEmpty() }?.copy(isPinned = true)
                    if (pinnedDisk != null && pinnedDisk.lines.isNotEmpty()) {
                        lyricsResultCache[track.id] = pinnedDisk
                        return@withContext pinnedDisk
                    }
                }

                if (forceRefresh) {
                    lyricsResultCache.remove(track.id)

                    if (profileLabel == LookupProfile.INTERACTIVE.name) {
                        clearNegativeCacheForTrack(track.id)
                    }
                } else {
                    lyricsResultCache[track.id]?.let { cached ->
                        if (cached.lines.isNotEmpty()) return@withContext cached
                    }
                }
            }

            if (!bypassLocalAndDiskCache && !forceRefresh) {
                loadLyricsFromOfflineDisk(track.id)?.let { diskCached ->
                    lyricsResultCache[track.id] = diskCached
                    return@withContext diskCached
                }

                val isDirectPlayerOpen = (profile == LookupProfile.INTERACTIVE && profileLabel == LookupProfile.INTERACTIVE.name)
                val existingState = lookupStateCache[track.id]
                val currentSig = trackMetadataSignature(track)
                if (existingState != null && existingState.signature == currentSig) {
                    val nowMs = System.currentTimeMillis()
                    if (existingState.status == LyricsLookupStatus.ABANDONED && !isDirectPlayerOpen) {
                        return@withContext TrackLyricsResult(
                            lines = emptyList(),
                            isSynced = false,
                            sourceName = "",
                            hasWordTiming = false,
                            fetchStatus = LyricsFetchStatus.NOT_FOUND
                        )
                    }
                    if (existingState.status == LyricsLookupStatus.NOT_FOUND && nowMs < existingState.nextCheckAt) {
                        return@withContext TrackLyricsResult(
                            lines = emptyList(),
                            isSynced = false,
                            sourceName = "",
                            hasWordTiming = false,
                            fetchStatus = LyricsFetchStatus.NOT_FOUND
                        )
                    }
                } else if (isNegativeCached(track)) {
                    return@withContext TrackLyricsResult(
                        lines = emptyList(),
                        isSynced = false,
                        sourceName = "",
                        hasWordTiming = false,
                        fetchStatus = LyricsFetchStatus.NOT_FOUND
                    )
                }
            }

            val query = LyricsNormalizer.buildQuery(track)
            val currentFileModifiedSec = getAudioFileModifiedSec(track)

            if (!bypassLocalAndDiskCache) {

                val existingState = lookupStateCache[track.id]
                val skipLocalFileRead = !forceRefresh &&
                    existingState != null &&
                    existingState.signature == trackMetadataSignature(track) &&
                    currentFileModifiedSec > 0L &&
                    existingState.localCheckedModifiedSec == currentFileModifiedSec

                if (onlineProvidersOverride == null && !skipLocalFileRead) {

                    embeddedTagProvider.fetch(query)?.let { candidate ->
                        val res = candidate.toTrackLyricsResult()
                        if (persistToPermanentCache) {
                            lyricsResultCache[track.id] = res
                            saveLyricsToOfflineDisk(track.id, res)
                            recordFoundLookupState(track, res, batchBuffer = batchBuffer)
                        }
                        return@withContext res
                    }

                    localFileProvider.fetch(query)?.let { candidate ->
                        val res = candidate.toTrackLyricsResult()
                        if (persistToPermanentCache) {
                            lyricsResultCache[track.id] = res
                            saveLyricsToOfflineDisk(track.id, res)
                            recordFoundLookupState(track, res, batchBuffer = batchBuffer)
                        }
                        return@withContext res
                    }
                }
            }

            if (query.normalizedTitle.isBlank() || query.normalizedTitle.equals(currentStrings().unknownTrackTitle, ignoreCase = true)) {
                return@withContext TrackLyricsResult(
                    lines = emptyList(),
                    isSynced = false,
                    sourceName = "",
                    hasWordTiming = false,
                    fetchStatus = LyricsFetchStatus.NOT_FOUND
                )
            }

            val providerBatches: List<List<LyricsProvider>> = onlineProvidersOverride ?: if (query.trackScript.isCjkOrHangul) {
                listOf(
                    listOf(netEaseProvider, qqMusicProvider, lrcLibGetProvider),
                    listOf(kugouProvider, lrcLibSearchProvider),
                    listOf(lyricsOvhProvider, chartLyricsProvider)
                )
            } else {
                listOf(
                    listOf(lrcLibGetProvider, netEaseProvider, lrcLibSearchProvider),
                    listOf(qqMusicProvider, kugouProvider),
                    listOf(lyricsOvhProvider, chartLyricsProvider)
                )
            }

            val collectedCandidates = mutableListOf<LyricsCandidate>()
            var totalOnlineQueried = 0
            var definitiveNotFoundCount = 0
            var errorOrSkippedCount = 0
            val searchStartMs = System.currentTimeMillis()
            val trackBudgetMs = profile.trackBudgetMs

            for (batch in providerBatches) {
                val elapsedMs = System.currentTimeMillis() - searchStartMs
                if (collectedCandidates.isNotEmpty() && elapsedMs >= trackBudgetMs) break

                val subBatches = batch.chunked(profile.maxConcurrentProviders.coerceAtLeast(1))
                for (subBatch in subBatches) {
                    val subElapsedMs = System.currentTimeMillis() - searchStartMs
                    val remainingBudgetMs = if (collectedCandidates.isNotEmpty()) {
                        (trackBudgetMs - subElapsedMs).coerceIn(2_500L, profile.batchTimeoutMs)
                    } else {
                        profile.batchTimeoutMs
                    }

                    val subBatchResults: List<ProviderResult>? = withTimeoutOrNull(remainingBudgetMs) {
                        coroutineScope {
                            subBatch.map { provider ->
                                async {
                                    val pStartMs = System.currentTimeMillis()
                                    val result = runCatching { provider.fetchResult(query, profile) }
                                        .getOrElse { ProviderResult.Error(it.javaClass.simpleName ?: "Exception") }

                                    if (provider.name !in builtInOnlineProviderNames) {
                                        val pElapsed = (System.currentTimeMillis() - pStartMs).coerceAtLeast(0L)
                                        val cbState = LyricsCircuitBreaker.getState(provider.hostKey).name
                                        when (result) {
                                            is ProviderResult.Found -> LyricsSearchTraceLogger.logAttempt(
                                                providerName = provider.name,
                                                hostKey = provider.hostKey,
                                                queryVariant = "${query.normalizedArtist} - ${query.normalizedTitle}",
                                                httpCode = 200,
                                                elapsedMs = pElapsed,
                                                outcome = "FOUND",
                                                reason = if (result.candidate.isSynced) "SYNCED" else "PLAIN",
                                                circuitState = cbState
                                            )
                                            is ProviderResult.NotFound -> LyricsSearchTraceLogger.logAttempt(
                                                providerName = provider.name,
                                                hostKey = provider.hostKey,
                                                queryVariant = "${query.normalizedArtist} - ${query.normalizedTitle}",
                                                httpCode = 404,
                                                elapsedMs = pElapsed,
                                                outcome = "NOT_FOUND",
                                                reason = "NOT_FOUND",
                                                circuitState = cbState
                                            )
                                            is ProviderResult.Error -> LyricsSearchTraceLogger.logAttempt(
                                                providerName = provider.name,
                                                hostKey = provider.hostKey,
                                                queryVariant = "${query.normalizedArtist} - ${query.normalizedTitle}",
                                                httpCode = null,
                                                elapsedMs = pElapsed,
                                                outcome = "ERROR",
                                                reason = result.reason,
                                                circuitState = cbState
                                            )
                                        }
                                    }
                                    result
                                }
                            }.awaitAll()
                        }
                    }

                    if (subBatchResults == null) {
                        totalOnlineQueried += subBatch.size
                        errorOrSkippedCount += subBatch.size
                        for (provider in subBatch) {
                            LyricsSearchTraceLogger.logAttempt(
                                providerName = provider.name,
                                hostKey = provider.hostKey,
                                queryVariant = "${query.normalizedArtist} - ${query.normalizedTitle}",
                                httpCode = null,
                                elapsedMs = remainingBudgetMs,
                                outcome = "ERROR",
                                reason = "BATCH_TIMEOUT",
                                circuitState = LyricsCircuitBreaker.getState(provider.hostKey).name
                            )
                        }
                    } else {
                        for (res in subBatchResults) {
                            totalOnlineQueried++
                            when (res) {
                                is ProviderResult.Found -> collectedCandidates.add(res.candidate)
                                is ProviderResult.NotFound -> definitiveNotFoundCount++
                                is ProviderResult.Error -> errorOrSkippedCount++
                            }
                        }
                    }
                }

                val bestSoFar = LyricsScriptDetector.selectBestCandidate(query, collectedCandidates)
                if (bestSoFar != null && bestSoFar.isSynced &&
                    LyricsScriptDetector.evaluateMetadataMatch(query, bestSoFar).isStrictMatch
                ) {
                    val scriptMatches = !query.trackScript.isCjkOrHangul || bestSoFar.scriptType.isCjkOrHangul
                    if (bestSoFar.hasWordTiming && scriptMatches) {
                        break
                    }
                    if (scriptMatches && batch !== providerBatches.first()) {
                        break
                    }
                }
            }

            val bestCandidate = LyricsScriptDetector.selectBestCandidate(query, collectedCandidates)

            if (bestCandidate != null) {
                val result = bestCandidate.toTrackLyricsResult()
                if (persistToPermanentCache) {
                    lyricsResultCache[track.id] = result
                    saveLyricsToOfflineDisk(track.id, result)
                    recordFoundLookupState(track, result, batchBuffer = batchBuffer)
                }
                return@withContext result
            }

            val allDefinitiveNotFound = totalOnlineQueried > 0 &&
                errorOrSkippedCount == 0 &&
                (definitiveNotFoundCount + collectedCandidates.size) == totalOnlineQueried

            if (allDefinitiveNotFound) {
                val emptyResult = TrackLyricsResult(
                    lines = emptyList(),
                    isSynced = false,
                    sourceName = "",
                    hasWordTiming = false,
                    fetchStatus = LyricsFetchStatus.NOT_FOUND
                )
                if (persistToPermanentCache && recordNegativeOnDefinitiveNotFound) {
                    recordNegativeCache(track, reason = "ALL_NOT_FOUND", batchBuffer = batchBuffer)
                    lyricsResultCache[track.id] = emptyResult
                }
                emptyResult
            } else {

                if (persistToPermanentCache) {
                    lyricsResultCache.remove(track.id)
                    if (recordNegativeOnDefinitiveNotFound && batchBuffer == null) {
                        recordErrorLookupState(track, reason = "TRANSIENT_ERROR", batchBuffer = null)
                    }
                }
                TrackLyricsResult(
                    lines = emptyList(),
                    isSynced = false,
                    sourceName = "",
                    hasWordTiming = false,
                    fetchStatus = LyricsFetchStatus.NETWORK_ERROR
                )
            }
        } finally {
            LyricsLookupContextHolder.clear()
        }
    }

    suspend fun searchLyricsAlternatives(
        track: AudioTrack,
        customTitle: String? = null,
        customArtist: String? = null,
        activeLyrics: List<TimedLyric> = emptyList(),
        activeSourceName: String = "",
        activeIsSynced: Boolean = true,
        activeHasWordTiming: Boolean = false,
        providersOverride: List<LyricsProvider>? = null,
        onUpdate: suspend (alternatives: List<RankedLyricsAlternative>, isSearching: Boolean) -> Unit
    ): List<RankedLyricsAlternative> = withContext(Dispatchers.IO) {
        val effectiveTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() } ?: track.title
        val effectiveArtist = customArtist?.trim() ?: track.artist
        val queryTrack = track.copy(
            title = effectiveTitle,
            artist = effectiveArtist
        )
        val query = LyricsNormalizer.buildQuery(queryTrack)

        val activeCandidate = if (activeLyrics.isNotEmpty()) {
            LyricsCandidate(
                lines = activeLyrics,
                isSynced = activeIsSynced,
                hasWordTiming = activeHasWordTiming,
                scriptType = LyricsScriptDetector.detectTextScript(activeLyrics.joinToString(" ") { it.text }),
                sourceName = activeSourceName.ifBlank { "Current" },
                candidateDurationSec = (track.durationMs / 1000L).toInt().takeIf { it > 0 },
                matchedTitle = track.displayTitle,
                matchedArtist = track.displayArtist,
                matchedAlbum = track.displayAlbum,
                isTrustedLocalSource = true
            )
        } else {
            null
        }

        val rawCollected = mutableListOf<LyricsCandidate>()
        val mutex = Mutex()

        val initialRanked = LyricsScriptDetector.deduplicateAndRankAlternatives(
            query = query,
            candidates = rawCollected.toList(),
            activeCandidate = activeCandidate
        )
        onUpdate(initialRanked, true)

        val providerSpecs: List<Pair<LyricsProvider, Int>> = if (providersOverride != null) {
            providersOverride.map { it to 10 }
        } else {
            listOf(
                localFileProvider to 3,
                embeddedTagProvider to 2,
                lrcLibSearchProvider to 10,
                lrcLibGetProvider to 1,
                netEaseProvider to 5,
                qqMusicProvider to 5,
                kugouProvider to 5,
                lyricsOvhProvider to 1,
                chartLyricsProvider to 1
            )
        }

        val semaphore = Semaphore(LookupProfile.INTERACTIVE.maxConcurrentProviders.coerceAtMost(3))
        val requestsStart = LyricsSearchTraceLogger.getTotalRequestCount()
        val maxTotalRequestsBudget = 20L

        LyricsLookupContextHolder.set(
            trackId = track.id,
            trackTitle = effectiveTitle,
            trackArtist = effectiveArtist,
            profile = LookupProfile.INTERACTIVE,
            profileLabel = "ALT_SEARCH"
        )

        try {
            withTimeoutOrNull(LookupProfile.INTERACTIVE.trackBudgetMs) {
                coroutineScope {
                    providerSpecs.map { (provider, maxResults) ->
                        launch {
                            semaphore.withPermit {
                                ensureActive()
                                val requestsUsed = LyricsSearchTraceLogger.getTotalRequestCount() - requestsStart
                                if (providersOverride == null && requestsUsed >= maxTotalRequestsBudget) {
                                    return@withPermit
                                }
                                LyricsLookupContextHolder.set(
                                    trackId = track.id,
                                    trackTitle = effectiveTitle,
                                    trackArtist = effectiveArtist,
                                    profile = LookupProfile.INTERACTIVE,
                                    profileLabel = "ALT_SEARCH"
                                )
                                val fetched = runCatching {
                                    provider.fetchAlternatives(
                                        query = query,
                                        maxResults = maxResults,
                                        profile = LookupProfile.INTERACTIVE
                                    )
                                }.getOrDefault(emptyList())

                                if (fetched.isNotEmpty()) {
                                    val updatedRanked = mutex.withLock {
                                        rawCollected.addAll(fetched)
                                        LyricsScriptDetector.deduplicateAndRankAlternatives(
                                            query = query,
                                            candidates = rawCollected.toList(),
                                            activeCandidate = activeCandidate
                                        )
                                    }
                                    onUpdate(updatedRanked, true)
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            LyricsLookupContextHolder.clear()
        }

        val finalRanked = mutex.withLock {
            LyricsScriptDetector.deduplicateAndRankAlternatives(
                query = query,
                candidates = rawCollected.toList(),
                activeCandidate = activeCandidate
            )
        }
        onUpdate(finalRanked, false)
        finalRanked
    }

    fun applyAndPinLyricsCandidate(track: AudioTrack, candidate: LyricsCandidate): TrackLyricsResult {
        initAndMigrateLyricsLookupStateIfNeeded()
        val pinnedResult = candidate.toTrackLyricsResult().copy(isPinned = true)
        lyricsResultCache[track.id] = pinnedResult
        saveLyricsToOfflineDisk(track.id, pinnedResult)

        val nowMs = System.currentTimeMillis()
        val entity = LyricsLookupStateEntity(
            trackId = track.id,
            signature = trackMetadataSignature(track),
            status = LyricsLookupStatus.USER_PINNED,
            failCount = 0,
            consecutiveErrorCount = 0,
            lastCheckedAt = nowMs,
            nextCheckAt = Long.MAX_VALUE,
            lastSource = candidate.sourceName,
            lastReason = "USER_PINNED",
            localCheckedModifiedSec = getAudioFileModifiedSec(track)
        )
        lookupStateCache[track.id] = entity
        runCatching {
            repoScope.launch {
                lyricsLookupDao.upsert(entity)
            }
        }
        LyricsSearchTraceLogger.recordManualSelection(
            trackId = track.id,
            trackTitle = track.displayTitle,
            trackArtist = track.displayArtist,
            sourceName = candidate.sourceName,
            action = "USER_PINNED"
        )
        return pinnedResult
    }

    fun saveManualLyricsSync(
        track: AudioTrack,
        lines: List<TimedLyric>,
        sourceName: String
    ): TrackLyricsResult {
        initAndMigrateLyricsLookupStateIfNeeded()
        val hasWords = lines.any { !it.words.isNullOrEmpty() }
        val normalizedLines = lines.map { line ->
            val explicitEnd = line.endMs ?: line.endTimeMs
            line.copy(
                endTimeMs = explicitEnd,
                endMs = explicitEnd
            )
        }
        val manualResult = TrackLyricsResult(
            lines = normalizedLines,
            isSynced = true,
            sourceName = sourceName,
            hasWordTiming = hasWords,
            fetchStatus = LyricsFetchStatus.FOUND,
            isPinned = true,
            isHidden = false
        )
        lyricsResultCache[track.id] = manualResult
        saveLyricsToOfflineDisk(track.id, manualResult)
        prefs.edit().remove("$NEGATIVE_CACHE_PREFIX${track.id}").apply()

        val nowMs = System.currentTimeMillis()
        val entity = LyricsLookupStateEntity(
            trackId = track.id,
            signature = trackMetadataSignature(track),
            status = LyricsLookupStatus.USER_PINNED,
            failCount = 0,
            consecutiveErrorCount = 0,
            lastCheckedAt = nowMs,
            nextCheckAt = Long.MAX_VALUE,
            lastSource = sourceName,
            lastReason = "MANUAL_SYNC",
            localCheckedModifiedSec = getAudioFileModifiedSec(track)
        )
        lookupStateCache[track.id] = entity
        runCatching {
            repoScope.launch {
                lyricsLookupDao.upsert(entity)
            }
        }
        LyricsSearchTraceLogger.recordManualSelection(
            trackId = track.id,
            trackTitle = track.displayTitle,
            trackArtist = track.displayArtist,
            sourceName = sourceName,
            action = "MANUAL_SYNC"
        )
        return manualResult
    }

    fun isTrackLyricsManuallySynced(trackId: Long, manualSourceName: String? = null): Boolean {
        initAndMigrateLyricsLookupStateIfNeeded()
        val state = lookupStateCache[trackId]
        if (state?.status == LyricsLookupStatus.USER_PINNED && state.lastReason == "MANUAL_SYNC") {
            return true
        }
        val cached = lyricsResultCache[trackId] ?: loadLyricsFromOfflineDisk(trackId)
        if (cached != null && cached.isPinned) {
            if (!manualSourceName.isNullOrBlank() && cached.sourceName == manualSourceName) return true
            if (cached.sourceName.equals("Manual sync", ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun hideLyricsForTrack(track: AudioTrack) {
        initAndMigrateLyricsLookupStateIfNeeded()
        lyricsResultCache[track.id] = TrackLyricsResult(
            lines = emptyList(),
            isSynced = false,
            sourceName = "None",
            hasWordTiming = false,
            fetchStatus = LyricsFetchStatus.NOT_FOUND,
            isPinned = false,
            isHidden = true
        )
        runCatching {
            val f = File(offlineLyricsDir, "lyrics_${track.id}.json")
            if (f.exists()) {
                onOfflineLyricsFileDeleted(f)
                f.delete()
            } else {
                synchronized(offlineLyricsIndexLock) {
                    offlineLyricsTrackIds.remove(track.id)
                    pinnedLyricsTrackIds.remove(track.id)
                }
            }
        }
        val nowMs = System.currentTimeMillis()
        val entity = LyricsLookupStateEntity(
            trackId = track.id,
            signature = trackMetadataSignature(track),
            status = LyricsLookupStatus.USER_HIDDEN,
            failCount = 0,
            consecutiveErrorCount = 0,
            lastCheckedAt = nowMs,
            nextCheckAt = Long.MAX_VALUE,
            lastSource = "",
            lastReason = "USER_HIDDEN",
            localCheckedModifiedSec = getAudioFileModifiedSec(track)
        )
        lookupStateCache[track.id] = entity
        runCatching {
            repoScope.launch {
                lyricsLookupDao.upsert(entity)
            }
        }
        LyricsSearchTraceLogger.recordManualSelection(
            trackId = track.id,
            trackTitle = track.displayTitle,
            trackArtist = track.displayArtist,
            sourceName = "None",
            action = "USER_HIDDEN"
        )
    }

    fun resetTrackLyricsChoiceToAuto(trackId: Long, title: String = "", artist: String = "") {
        initAndMigrateLyricsLookupStateIfNeeded()
        lyricsResultCache.remove(trackId)
        runCatching {
            val f = File(offlineLyricsDir, "lyrics_${trackId}.json")
            if (f.exists()) {
                onOfflineLyricsFileDeleted(f)
                f.delete()
            } else {
                synchronized(offlineLyricsIndexLock) {
                    offlineLyricsTrackIds.remove(trackId)
                    pinnedLyricsTrackIds.remove(trackId)
                }
            }
        }
        clearNegativeCacheForTrack(trackId)
        lookupStateCache.remove(trackId)
        LyricsSearchTraceLogger.recordManualSelection(
            trackId = trackId,
            trackTitle = title,
            trackArtist = artist,
            sourceName = "Auto",
            action = "RESET_TO_AUTO"
        )
    }

    fun resetTrackLyricsChoiceToAuto(track: AudioTrack) {
        resetTrackLyricsChoiceToAuto(track.id, track.displayTitle, track.displayArtist)
    }

    fun applyManualLyricsCandidate(track: AudioTrack, candidate: LyricsCandidate): TrackLyricsResult =
        applyAndPinLyricsCandidate(track, candidate)

    fun isTrackLyricsPinned(trackId: Long): Boolean = isTrackLyricsUserPinned(trackId)

    fun isTrackLyricsHidden(trackId: Long): Boolean = isTrackLyricsUserHidden(trackId)

    fun getManualLyricsCount(): Int = getUserPinnedLyricsCount()

    fun resetManualLyricsSelection(trackId: Long) {
        resetTrackLyricsChoiceToAuto(trackId)
    }

    suspend fun runProfileComparisonDiagnostic(
        tracksPool: List<AudioTrack>,
        sampleSize: Int = 30,
        onlineProvidersOverride: List<List<LyricsProvider>>? = null
    ): LyricsProfileComparisonReport = withContext(Dispatchers.IO) {
        val basePool = tracksPool
        val sampled = basePool.shuffled().take(sampleSize.coerceAtLeast(1))

        var matchedCount = 0
        var interactiveOnlyCount = 0
        var bulkOnlyCount = 0
        val divergences = mutableListOf<LyricsProfileDivergenceItem>()

        for (track in sampled) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()

            val bulkResult = fetchLyricsInternal(
                track = track,
                forceRefresh = false,
                persistToPermanentCache = false,
                onlineProvidersOverride = onlineProvidersOverride,
                profile = LookupProfile.BULK,
                profileLabel = "DIAG_BULK",
                recordNegativeOnDefinitiveNotFound = false,
                bypassLocalAndDiskCache = true
            )

            val interactiveResult = fetchLyricsInternal(
                track = track,
                forceRefresh = false,
                persistToPermanentCache = false,
                onlineProvidersOverride = onlineProvidersOverride,
                profile = LookupProfile.INTERACTIVE,
                profileLabel = "DIAG_INTERACTIVE",
                recordNegativeOnDefinitiveNotFound = false,
                bypassLocalAndDiskCache = true
            )

            val bulkFound = bulkResult.lines.isNotEmpty()
            val interactiveFound = interactiveResult.lines.isNotEmpty()

            if (bulkFound == interactiveFound && bulkResult.fetchStatus == interactiveResult.fetchStatus) {
                matchedCount++
            } else {
                if (interactiveFound && !bulkFound) {
                    interactiveOnlyCount++
                } else if (bulkFound && !interactiveFound) {
                    bulkOnlyCount++
                }
                val recentReason = LyricsSearchTraceLogger.entries.value
                    .filter { it.trackId == track.id && it.profile == "DIAG_BULK" }
                    .takeLast(3)
                    .joinToString("; ") { "${it.providerName}: ${it.outcome}(${it.reason})" }
                    .ifBlank { bulkResult.fetchStatus.name }

                divergences.add(
                    LyricsProfileDivergenceItem(
                        trackId = track.id,
                        trackTitle = track.displayTitle,
                        trackArtist = track.displayArtist,
                        bulkOutcome = if (bulkFound) "FOUND (${bulkResult.sourceName})" else bulkResult.fetchStatus.name,
                        interactiveOutcome = if (interactiveFound) "FOUND (${interactiveResult.sourceName})" else interactiveResult.fetchStatus.name,
                        bulkReason = recentReason
                    )
                )
            }
        }

        LyricsProfileComparisonReport(
            totalCompared = sampled.size,
            matchedCount = matchedCount,
            interactiveOnlyCount = interactiveOnlyCount,
            bulkOnlyCount = bulkOnlyCount,
            divergences = divergences
        )
    }

    private fun LyricsCandidate.toTrackLyricsResult(): TrackLyricsResult =
        TrackLyricsResult(
            lines = lines,
            isSynced = isSynced,
            sourceName = sourceName,
            hasWordTiming = hasWordTiming,
            fetchStatus = LyricsFetchStatus.FOUND
        )

    private val playSessionStatsLock = Any()

    @Volatile
    private var cachedPlaySessionsRawJson: String? = null

    @Volatile
    private var cachedPlaySessions: List<PlaySessionRecord>? = null

    @Volatile
    private var cachedArchivedStatsRawJson: String? = null

    @Volatile
    private var cachedArchivedStats: ArchivedStatsAggregate? = null

    fun recordPlaySession(
        track: AudioTrack,
        listenedMs: Long,
        trackDurationMs: Long = track.durationMs,
        sessionId: String = ""
    ) {

        if (listenedMs < 1_000L) return

        val effectiveDurationMs = if (trackDurationMs > 0L) trackDurationMs else track.durationMs
        val counted = if (effectiveDurationMs > 0L) {
            listenedMs >= (effectiveDurationMs * 0.80).toLong()
        } else {
            listenedMs >= 30_000L
        }
        val now = System.currentTimeMillis()
        synchronized(playSessionStatsLock) {
            val records = loadPlaySessionRecordsInternal().toMutableList()

            val existingIndex = if (sessionId.isNotBlank()) {
                records.indexOfLast { it.sessionId == sessionId }
            } else {
                -1
            }

            if (existingIndex >= 0) {
                val existing = records[existingIndex]
                val mergedListenedMs = maxOf(existing.listenedMs, listenedMs)
                val mergedDurationMs = if (effectiveDurationMs > 0L) effectiveDurationMs else existing.trackDurationMs
                val mergedCounted = existing.counted || counted || (mergedDurationMs > 0L && mergedListenedMs >= (mergedDurationMs * 0.80).toLong())
                records[existingIndex] = existing.copy(
                    title = track.displayTitle,
                    artist = track.displayArtist,
                    album = track.displayAlbum,
                    albumId = track.albumId,
                    coverUri = track.albumArtUri ?: existing.coverUri,
                    listenedMs = mergedListenedMs,
                    trackDurationMs = mergedDurationMs,
                    counted = mergedCounted,
                    timestampMs = now
                )
            } else {
                records.add(
                    PlaySessionRecord(
                        trackId = track.id,
                        title = track.displayTitle,
                        artist = track.displayArtist,
                        album = track.displayAlbum,
                        albumId = track.albumId,
                        coverUri = track.albumArtUri,
                        listenedMs = listenedMs,
                        trackDurationMs = effectiveDurationMs,
                        counted = counted,
                        timestampMs = now,
                        sessionId = sessionId
                    )
                )
            }

            val maxRawRecords = 1500
            if (records.size > maxRawRecords) {
                val overflow = records.take(records.size - maxRawRecords)
                foldOverflowIntoArchivedAggregates(overflow)
            }
            savePlaySessionRecordsInternal(records.takeLast(maxRawRecords))
        }
    }

    fun clearListeningStatistics() {
        synchronized(playSessionStatsLock) {
            cachedPlaySessionsRawJson = null
            cachedPlaySessions = emptyList()
            cachedArchivedStatsRawJson = null
            cachedArchivedStats = ArchivedStatsAggregate()
            prefs.edit()
                .remove("listening_stats_records_json")
                .remove("listening_stats_archived_aggregates_json")
                .apply()
        }
    }

    fun getIncludePartialPlaysInStats(): Boolean =
        prefs.getBoolean("stats_include_partial_plays_v1", false)

    fun setIncludePartialPlaysInStats(include: Boolean) {
        prefs.edit().putBoolean("stats_include_partial_plays_v1", include).apply()
    }

    fun getListeningStatistics(
        period: StatsPeriod,
        allTracks: List<AudioTrack>,
        includePartialPlays: Boolean = getIncludePartialPlaysInStats()
    ): ListeningStatisticsSummary {
        val now = System.currentTimeMillis()
        val cutoffMs = period.days?.let { now - it * 24L * 3600L * 1000L } ?: 0L
        val (allRawRecords, archived) = synchronized(playSessionStatsLock) {
            val records = loadPlaySessionRecordsInternal()
            val arch = if (period == StatsPeriod.ALL_TIME) loadArchivedStatsInternal() else ArchivedStatsAggregate()
            records to arch
        }
        val rawRecords = allRawRecords.filter { it.timestampMs >= cutoffMs && it.listenedMs >= 1_000L }

        if (rawRecords.isEmpty() && archived.totalListeningMs == 0L && archived.totalPlaysCount == 0) {
            return ListeningStatisticsSummary(period = period)
        }
        val strings = currentStrings()

        val totalMs = rawRecords.sumOf { it.listenedMs } + archived.totalListeningMs
        val countedRecords = rawRecords.filter { it.counted }
        val eligibleRecords = if (includePartialPlays) rawRecords else countedRecords
        val countedTotalPlays = countedRecords.size + archived.totalPlaysCount
        val totalPlays = if (includePartialPlays) {
            if (countedTotalPlays > 0) maxOf(countedTotalPlays, rawRecords.size + archived.totalPlaysCount)
            else if (totalMs >= 1_000L) rawRecords.size.coerceAtLeast(1) else 0
        } else {
            countedTotalPlays
        }
        val eligibleArchivedTracks = if (includePartialPlays) {
            archived.tracks
        } else {
            archived.tracks.filterValues { it.playCount > 0 }
        }
        val eligibleArchivedArtists = if (includePartialPlays) {
            archived.artists
        } else {
            archived.artists.filterValues { it.playCount > 0 }
        }
        val eligibleArchivedAlbums = if (includePartialPlays) {
            archived.albums
        } else {
            archived.albums.filterValues { it.playCount > 0 }
        }
        val uniqueTracks = (eligibleRecords.map { it.trackId } + eligibleArchivedTracks.keys).distinct().size
        val uniqueArtists = (eligibleRecords.map { it.artist.trim().lowercase(Locale.ROOT) } + eligibleArchivedArtists.keys.map { it.lowercase(Locale.ROOT) }).distinct().size

        val trackGroups = eligibleRecords.groupBy { it.trackId }
        val allTrackIds = (trackGroups.keys + eligibleArchivedTracks.keys).distinct()
        val trackStatsList = allTrackIds.mapNotNull { trackId ->
            val list = trackGroups[trackId].orEmpty()
            val arch = eligibleArchivedTracks[trackId]
            val durationMs = list.sumOf { it.listenedMs } + (arch?.totalDurationMs ?: 0L)
            val countedPlays = list.count { it.counted } + (arch?.playCount ?: 0)
            val plays = if (includePartialPlays) {
                if (countedPlays > 0) countedPlays else if (durationMs >= 1_000L) 1 else 0
            } else {
                countedPlays
            }
            if (plays <= 0) return@mapNotNull null
            val sample = list.lastOrNull()
            val liveTrack = allTracks.find { it.id == trackId }
            StatRankItem(
                key = "track_$trackId",
                title = liveTrack?.displayTitle ?: sample?.title ?: arch?.title ?: strings.unknownTrackTitle,
                subtitle = liveTrack?.displayArtist ?: sample?.artist ?: arch?.subtitle ?: strings.unknownArtistName,
                coverUri = liveTrack?.albumArtUri ?: sample?.coverUri ?: arch?.coverUri,
                playCount = plays,
                totalDurationMs = durationMs,
                fractionOfMax = 1f
            )
        }.sortedWith(
            compareByDescending<StatRankItem> { it.playCount }
                .thenByDescending { it.totalDurationMs }
        ).take(15)
        val maxTrackPlays = trackStatsList.maxOfOrNull { it.playCount }?.coerceAtLeast(1) ?: 1
        val topTracks = trackStatsList.map {
            it.copy(fractionOfMax = (it.playCount.toFloat() / maxTrackPlays.toFloat()).coerceIn(0.08f, 1f))
        }

        val artistGroups = eligibleRecords.groupBy { it.artist.trim() }
        val allArtistNames = (artistGroups.keys + eligibleArchivedArtists.keys).distinct()
        val artistStatsList = allArtistNames.mapNotNull { artistName ->
            val list = artistGroups[artistName].orEmpty()
            val arch = eligibleArchivedArtists[artistName]
            val durationMs = list.sumOf { it.listenedMs } + (arch?.totalDurationMs ?: 0L)
            val countedPlays = list.count { it.counted } + (arch?.playCount ?: 0)
            val plays = if (includePartialPlays) {
                if (countedPlays > 0) countedPlays else if (durationMs >= 1_000L) 1 else 0
            } else {
                countedPlays
            }
            if (plays <= 0) return@mapNotNull null
            val sample = list.lastOrNull()
            val customPhoto = prefs.getString("artist_photo_$artistName", null)
            val uniqueCount = (list.map { it.trackId } + (arch?.trackIds ?: emptySet())).distinct().size.coerceAtLeast(1)
            StatRankItem(
                key = "artist_$artistName",
                title = artistName,
                subtitle = stringsForLanguage(getAppLanguage()).formatTracks(uniqueCount),
                coverUri = customPhoto ?: sample?.coverUri ?: arch?.coverUri,
                playCount = plays,
                totalDurationMs = durationMs,
                fractionOfMax = 1f
            )
        }.sortedWith(
            compareByDescending<StatRankItem> { it.playCount }
                .thenByDescending { it.totalDurationMs }
        ).take(15)
        val maxArtistPlays = artistStatsList.maxOfOrNull { it.playCount }?.coerceAtLeast(1) ?: 1
        val topArtists = artistStatsList.map {
            it.copy(fractionOfMax = (it.playCount.toFloat() / maxArtistPlays.toFloat()).coerceIn(0.08f, 1f))
        }

        val albumGroups = eligibleRecords.groupBy { it.album.trim() }
        val allAlbumTitles = (albumGroups.keys + eligibleArchivedAlbums.keys).distinct()
        val albumStatsList = allAlbumTitles.mapNotNull { albumTitle ->
            val list = albumGroups[albumTitle].orEmpty()
            val arch = eligibleArchivedAlbums[albumTitle]
            val durationMs = list.sumOf { it.listenedMs } + (arch?.totalDurationMs ?: 0L)
            val countedPlays = list.count { it.counted } + (arch?.playCount ?: 0)
            val plays = if (includePartialPlays) {
                if (countedPlays > 0) countedPlays else if (durationMs >= 1_000L) 1 else 0
            } else {
                countedPlays
            }
            if (plays <= 0) return@mapNotNull null
            val sample = list.lastOrNull()
            StatRankItem(
                key = "album_$albumTitle",
                title = albumTitle,
                subtitle = sample?.artist ?: arch?.subtitle ?: strings.unknownArtistName,
                coverUri = sample?.coverUri ?: arch?.coverUri,
                playCount = plays,
                totalDurationMs = durationMs,
                fractionOfMax = 1f
            )
        }.sortedWith(
            compareByDescending<StatRankItem> { it.playCount }
                .thenByDescending { it.totalDurationMs }
        ).take(15)
        val maxAlbumPlays = albumStatsList.maxOfOrNull { it.playCount }?.coerceAtLeast(1) ?: 1
        val topAlbums = albumStatsList.map {
            it.copy(fractionOfMax = (it.playCount.toFloat() / maxAlbumPlays.toFloat()).coerceIn(0.08f, 1f))
        }

        return ListeningStatisticsSummary(
            period = period,
            totalListeningMs = totalMs,
            totalListenTimeMs = totalMs,
            totalPlaysCount = totalPlays,
            uniqueTracksCount = uniqueTracks,
            uniqueArtistsCount = uniqueArtists,
            topTracks = topTracks,
            topArtists = topArtists,
            topAlbums = topAlbums
        )
    }

    private data class ArchivedEntryAggregate(
        val title: String,
        val subtitle: String,
        val coverUri: String?,
        val playCount: Int,
        val totalDurationMs: Long,
        val trackIds: Set<Long> = emptySet()
    )

    private data class ArchivedStatsAggregate(
        val totalListeningMs: Long = 0L,
        val totalPlaysCount: Int = 0,
        val tracks: Map<Long, ArchivedEntryAggregate> = emptyMap(),
        val artists: Map<String, ArchivedEntryAggregate> = emptyMap(),
        val albums: Map<String, ArchivedEntryAggregate> = emptyMap()
    )

    private fun foldOverflowIntoArchivedAggregates(overflow: List<PlaySessionRecord>) {
        if (overflow.isEmpty()) return
        val current = loadArchivedStatsInternal()
        var totalMs = current.totalListeningMs
        var totalPlays = current.totalPlaysCount
        val tracksMap = current.tracks.toMutableMap()
        val artistsMap = current.artists.toMutableMap()
        val albumsMap = current.albums.toMutableMap()

        overflow.forEach { rec ->
            totalMs += rec.listenedMs
            val playInc = if (rec.counted) 1 else 0
            totalPlays += playInc

            val prevTrack = tracksMap[rec.trackId]
            tracksMap[rec.trackId] = ArchivedEntryAggregate(
                title = rec.title,
                subtitle = rec.artist,
                coverUri = rec.coverUri ?: prevTrack?.coverUri,
                playCount = (prevTrack?.playCount ?: 0) + playInc,
                totalDurationMs = (prevTrack?.totalDurationMs ?: 0L) + rec.listenedMs
            )

            val artistKey = rec.artist.trim()
            val prevArtist = artistsMap[artistKey]
            artistsMap[artistKey] = ArchivedEntryAggregate(
                title = artistKey,
                subtitle = artistKey,
                coverUri = rec.coverUri ?: prevArtist?.coverUri,
                playCount = (prevArtist?.playCount ?: 0) + playInc,
                totalDurationMs = (prevArtist?.totalDurationMs ?: 0L) + rec.listenedMs,
                trackIds = (prevArtist?.trackIds ?: emptySet()) + rec.trackId
            )

            val albumKey = rec.album.trim()
            val prevAlbum = albumsMap[albumKey]
            albumsMap[albumKey] = ArchivedEntryAggregate(
                title = albumKey,
                subtitle = rec.artist,
                coverUri = rec.coverUri ?: prevAlbum?.coverUri,
                playCount = (prevAlbum?.playCount ?: 0) + playInc,
                totalDurationMs = (prevAlbum?.totalDurationMs ?: 0L) + rec.listenedMs
            )
        }

        saveArchivedStatsInternal(
            ArchivedStatsAggregate(
                totalListeningMs = totalMs,
                totalPlaysCount = totalPlays,
                tracks = tracksMap,
                artists = artistsMap,
                albums = albumsMap
            )
        )
    }

    private fun loadArchivedStatsInternal(): ArchivedStatsAggregate {
        synchronized(playSessionStatsLock) {
            val raw = prefs.getString("listening_stats_archived_aggregates_json", null)
            if (raw == null) {
                cachedArchivedStatsRawJson = null
                return ArchivedStatsAggregate().also { cachedArchivedStats = it }
            }
            val currentCached = cachedArchivedStats
            if (currentCached != null && raw == cachedArchivedStatsRawJson) {
                return currentCached
            }
            val parsed = try {
                val root = JSONObject(raw)
                val tracksMap = mutableMapOf<Long, ArchivedEntryAggregate>()
                root.optJSONArray("tracks")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val id = o.optLong("id")
                        tracksMap[id] = ArchivedEntryAggregate(
                            title = o.optString("title"),
                            subtitle = o.optString("subtitle"),
                            coverUri = o.optString("coverUri").takeIf { it.isNotBlank() },
                            playCount = o.optInt("playCount"),
                            totalDurationMs = o.optLong("totalDurationMs")
                        )
                    }
                }
                val artistsMap = mutableMapOf<String, ArchivedEntryAggregate>()
                root.optJSONArray("artists")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val key = o.optString("key")
                        val idsArr = o.optJSONArray("trackIds")
                        val ids = mutableSetOf<Long>()
                        if (idsArr != null) {
                            for (j in 0 until idsArr.length()) ids.add(idsArr.optLong(j))
                        }
                        artistsMap[key] = ArchivedEntryAggregate(
                            title = key,
                            subtitle = key,
                            coverUri = o.optString("coverUri").takeIf { it.isNotBlank() },
                            playCount = o.optInt("playCount"),
                            totalDurationMs = o.optLong("totalDurationMs"),
                            trackIds = ids
                        )
                    }
                }
                val albumsMap = mutableMapOf<String, ArchivedEntryAggregate>()
                root.optJSONArray("albums")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val key = o.optString("key")
                        albumsMap[key] = ArchivedEntryAggregate(
                            title = key,
                            subtitle = o.optString("subtitle"),
                            coverUri = o.optString("coverUri").takeIf { it.isNotBlank() },
                            playCount = o.optInt("playCount"),
                            totalDurationMs = o.optLong("totalDurationMs")
                        )
                    }
                }
                ArchivedStatsAggregate(
                    totalListeningMs = root.optLong("totalListeningMs", 0L),
                    totalPlaysCount = root.optInt("totalPlaysCount", 0),
                    tracks = tracksMap,
                    artists = artistsMap,
                    albums = albumsMap
                )
            } catch (_: Exception) {
                ArchivedStatsAggregate()
            }
            cachedArchivedStatsRawJson = raw
            cachedArchivedStats = parsed
            return parsed
        }
    }

    private fun saveArchivedStatsInternal(archived: ArchivedStatsAggregate) {
        synchronized(playSessionStatsLock) {
            cachedArchivedStats = archived
            try {
                val root = JSONObject().apply {
                    put("totalListeningMs", archived.totalListeningMs)
                    put("totalPlaysCount", archived.totalPlaysCount)
                    put("tracks", JSONArray().apply {
                        archived.tracks.forEach { (id, agg) ->
                            put(JSONObject().apply {
                                put("id", id)
                                put("title", agg.title)
                                put("subtitle", agg.subtitle)
                                if (!agg.coverUri.isNullOrBlank()) put("coverUri", agg.coverUri)
                                put("playCount", agg.playCount)
                                put("totalDurationMs", agg.totalDurationMs)
                            })
                        }
                    })
                    put("artists", JSONArray().apply {
                        archived.artists.forEach { (key, agg) ->
                            put(JSONObject().apply {
                                put("key", key)
                                if (!agg.coverUri.isNullOrBlank()) put("coverUri", agg.coverUri)
                                put("playCount", agg.playCount)
                                put("totalDurationMs", agg.totalDurationMs)
                                put("trackIds", JSONArray().apply { agg.trackIds.forEach { put(it) } })
                            })
                        }
                    })
                    put("albums", JSONArray().apply {
                        archived.albums.forEach { (key, agg) ->
                            put(JSONObject().apply {
                                put("key", key)
                                put("subtitle", agg.subtitle)
                                if (!agg.coverUri.isNullOrBlank()) put("coverUri", agg.coverUri)
                                put("playCount", agg.playCount)
                                put("totalDurationMs", agg.totalDurationMs)
                            })
                        }
                    })
                }
                val jsonStr = root.toString()
                cachedArchivedStatsRawJson = jsonStr
                prefs.edit().putString("listening_stats_archived_aggregates_json", jsonStr).apply()
            } catch (_: Exception) {
            }
        }
    }

    private fun loadPlaySessionRecordsInternal(): List<PlaySessionRecord> {
        synchronized(playSessionStatsLock) {
            val raw = prefs.getString("listening_stats_records_json", null)
            if (raw == null) {
                cachedPlaySessionsRawJson = null
                return emptyList<PlaySessionRecord>().also { cachedPlaySessions = it }
            }
            val currentCached = cachedPlaySessions
            if (currentCached != null && raw == cachedPlaySessionsRawJson) {
                return currentCached
            }
            val strings = currentStrings()
            val fallbackNow = System.currentTimeMillis()
            val parsed = try {
                val arr = JSONArray(raw)
                val list = ArrayList<PlaySessionRecord>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)

                    val counted = if (obj.has("counted")) obj.optBoolean("counted", true) else true
                    list.add(
                        PlaySessionRecord(
                            trackId = obj.optLong("trackId"),
                            title = obj.optString("title", strings.unknownTrackTitle),
                            artist = obj.optString("artist", strings.unknownArtistName),
                            album = obj.optString("album", strings.unknownAlbumTitle),
                            albumId = obj.optLong("albumId"),
                            coverUri = obj.optString("coverUri").takeIf { it.isNotBlank() },
                            listenedMs = obj.optLong("listenedMs", 15_000L),
                            trackDurationMs = obj.optLong("trackDurationMs", 0L),
                            counted = counted,
                            timestampMs = obj.optLong("timestampMs", fallbackNow),
                            sessionId = obj.optString("sessionId", "")
                        )
                    )
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
            cachedPlaySessionsRawJson = raw
            cachedPlaySessions = parsed
            return parsed
        }
    }

    private fun savePlaySessionRecordsInternal(records: List<PlaySessionRecord>) {
        val snapshot = records.toList()
        synchronized(playSessionStatsLock) {
            cachedPlaySessions = snapshot
            try {
                val arr = JSONArray()
                snapshot.forEach { rec ->
                    arr.put(JSONObject().apply {
                        put("trackId", rec.trackId)
                        put("title", rec.title)
                        put("artist", rec.artist)
                        put("album", rec.album)
                        put("albumId", rec.albumId)
                        if (!rec.coverUri.isNullOrBlank()) put("coverUri", rec.coverUri)
                        put("listenedMs", rec.listenedMs)
                        put("trackDurationMs", rec.trackDurationMs)
                        put("counted", rec.counted)
                        put("timestampMs", rec.timestampMs)
                        if (rec.sessionId.isNotBlank()) put("sessionId", rec.sessionId)
                    })
                }
                val jsonStr = arr.toString()
                cachedPlaySessionsRawJson = jsonStr
                prefs.edit().putString("listening_stats_records_json", jsonStr).apply()
            } catch (_: Exception) {
            }
        }
    }

    data class AudioFormatDetails(
        val formatInfo: String,
        val isHiRes: Boolean
    )

    private val audioFormatCache = java.util.concurrent.ConcurrentHashMap<String, AudioFormatDetails>()

    private fun preloadAudioFormatDiskCache() {
        try {
            audioFormatDiskPrefs.all.forEach { (key, value) ->
                val raw = value as? String ?: return@forEach
                val sep = raw.indexOf('|')
                if (sep > 0) {
                    val isHiRes = raw.substring(0, sep) == "1"
                    val info = raw.substring(sep + 1)
                    if (info.isNotBlank()) {
                        audioFormatCache.putIfAbsent(key, AudioFormatDetails(info, isHiRes))
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    fun getAudioFormatDetails(filePath: String, durationMs: Long): AudioFormatDetails {
        if (filePath.isBlank()) return AudioFormatDetails("Audio", false)
        val file = File(filePath)
        val exists = try { file.exists() && file.isFile } catch (_: Exception) { false }
        val sizeBytes = if (exists) try { file.length() } catch (_: Exception) { 0L } else 0L
        val lastMod = if (exists) try { file.lastModified() } catch (_: Exception) { 0L } else 0L
        val cacheKey = "$filePath|$sizeBytes|$lastMod"

        audioFormatCache[cacheKey]?.let { return it }

        if (sizeBytes > 0L) {
            val rawDisk = audioFormatDiskPrefs.getString(cacheKey, null)
            if (rawDisk != null) {
                val sep = rawDisk.indexOf('|')
                if (sep > 0) {
                    val parsed = AudioFormatDetails(
                        formatInfo = rawDisk.substring(sep + 1),
                        isHiRes = rawDisk.substring(0, sep) == "1"
                    )
                    if (parsed.formatInfo.isNotBlank()) {
                        audioFormatCache[cacheKey] = parsed
                        return parsed
                    }
                }
            }
        }

        val resolved = resolveAudioFormatDetails(filePath, durationMs, sizeBytes)
        audioFormatCache[cacheKey] = resolved
        if (sizeBytes > 0L && resolved.formatInfo.isNotBlank()) {
            val encoded = "${if (resolved.isHiRes) "1" else "0"}|${resolved.formatInfo}"
            audioFormatDiskPrefs.edit().putString(cacheKey, encoded).apply()
        }
        return resolved
    }

    private fun resolveAudioFormatDetails(
        filePath: String,
        durationMs: Long,
        precomputedSizeBytes: Long? = null
    ): AudioFormatDetails {
        val file = File(filePath)
        val ext = file.extension.uppercase(Locale.ROOT)
        val sizeBytes = precomputedSizeBytes ?: try { if (file.exists()) file.length() else 0L } catch (_: Exception) { 0L }
        val calculatedBitrateKbps = if (durationMs > 0 && sizeBytes > 0) {
            ((sizeBytes * 8) / durationMs).toInt()
        } else 0

        var bitDepth = 0
        var sampleRateHz = 0

        if (file.exists() && file.isFile && (ext == "FLAC" || ext == "WAV" || ext == "AIFF")) {
            try {
                java.io.RandomAccessFile(file, "r").use { raf ->
                    if (ext == "FLAC") {
                        val header = ByteArray(4)
                        raf.readFully(header)
                        if (header[0] == 'f'.code.toByte() && header[1] == 'L'.code.toByte() &&
                            header[2] == 'a'.code.toByte() && header[3] == 'C'.code.toByte()
                        ) {

                            raf.skipBytes(4)
                            val streamInfo = ByteArray(18)
                            raf.readFully(streamInfo)

                            val b10 = streamInfo[10].toInt() and 0xFF
                            val b11 = streamInfo[11].toInt() and 0xFF
                            val b12 = streamInfo[12].toInt() and 0xFF
                            sampleRateHz = (b10 shl 12) or (b11 shl 4) or (b12 ushr 4)

                            val b12Low = b12 and 0x01
                            val b13 = streamInfo[13].toInt() and 0xFF
                            bitDepth = ((b12Low shl 4) or (b13 ushr 4)) + 1
                        }
                    } else if (ext == "WAV") {
                        val riff = ByteArray(12)
                        raf.readFully(riff)
                        if (String(riff, 0, 4, Charsets.ISO_8859_1) == "RIFF" && String(riff, 8, 4, Charsets.ISO_8859_1) == "WAVE") {
                            val fileLen = raf.length()
                            while (raf.filePointer + 8L <= fileLen) {
                                val chunkIdBytes = ByteArray(4)
                                raf.readFully(chunkIdBytes)
                                val chunkId = String(chunkIdBytes, Charsets.ISO_8859_1)
                                val chunkSize = Integer.reverseBytes(raf.readInt()).toLong() and 0xFFFFFFFFL
                                if (chunkId == "fmt " && chunkSize >= 16L && raf.filePointer + 16L <= fileLen) {
                                    raf.skipBytes(4)
                                    sampleRateHz = Integer.reverseBytes(raf.readInt())
                                    raf.skipBytes(6)
                                    bitDepth = java.lang.Short.reverseBytes(raf.readShort()).toInt()
                                    break
                                } else {
                                    val skip = chunkSize + (chunkSize and 1L)
                                    val nextPos = raf.filePointer + skip
                                    if (nextPos <= raf.filePointer || nextPos > fileLen) break
                                    raf.seek(nextPos)
                                }
                            }
                        }
                    } else if (ext == "AIFF") {
                        val form = ByteArray(12)
                        raf.readFully(form)
                        if (String(form, 0, 4, Charsets.ISO_8859_1) == "FORM" &&
                            (String(form, 8, 4, Charsets.ISO_8859_1) == "AIFF" || String(form, 8, 4, Charsets.ISO_8859_1) == "AIFC")
                        ) {
                            val fileLen = raf.length()
                            while (raf.filePointer + 8L <= fileLen) {
                                val chunkIdBytes = ByteArray(4)
                                raf.readFully(chunkIdBytes)
                                val chunkId = String(chunkIdBytes, Charsets.ISO_8859_1)
                                val chunkSize = raf.readInt().toLong() and 0xFFFFFFFFL
                                if (chunkId == "COMM" && chunkSize >= 18L && raf.filePointer + 18L <= fileLen) {
                                    raf.skipBytes(4)
                                    bitDepth = raf.readShort().toInt()

                                    val exp = raf.readShort().toInt() and 0x7FFF
                                    val hi = raf.readInt().toLong() and 0xFFFFFFFFL
                                    val sRate = if (exp != 0) {
                                        (hi.toDouble() * Math.pow(2.0, (exp - 16383 - 31).toDouble())).toInt()
                                    } else 0
                                    sampleRateHz = sRate
                                    break
                                } else {
                                    val skip = chunkSize + (chunkSize and 1L)
                                    val nextPos = raf.filePointer + skip
                                    if (nextPos <= raf.filePointer || nextPos > fileLen) break
                                    raf.seek(nextPos)
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        val isLossless = ext == "FLAC" || ext == "WAV" || ext == "AIFF" || ext == "ALAC"
        val isHiRes = isLossless && (bitDepth >= 24 || sampleRateHz > 48000)

        val infoString = when (ext) {
            "FLAC" -> {
                val depthStr = if (bitDepth > 0) "$bitDepth-bit" else null
                val srStr = if (sampleRateHz > 0) "${sampleRateHz / 1000.0}kHz" else null
                val brStr = if (calculatedBitrateKbps > 0) "$calculatedBitrateKbps kbps" else "Lossless"
                if (depthStr != null && srStr != null) "FLAC • $depthStr / $srStr"
                else if (srStr != null) "FLAC • $srStr • $brStr"
                else "FLAC • $brStr"
            }
            "WAV" -> {
                val srStr = if (sampleRateHz > 0) "${sampleRateHz / 1000.0}kHz" else "PCM 44.1kHz"
                val depthStr = if (bitDepth > 0) "$bitDepth-bit" else null
                if (depthStr != null) "WAV • $depthStr / $srStr" else "WAV • $srStr"
            }
            "AIFF" -> {
                val srStr = if (sampleRateHz > 0) "${sampleRateHz / 1000.0}kHz" else "PCM"
                val depthStr = if (bitDepth > 0) "$bitDepth-bit" else null
                if (depthStr != null) "AIFF • $depthStr / $srStr" else "AIFF • $srStr"
            }
            "MP3" -> if (calculatedBitrateKbps in 64..320) "MP3 • $calculatedBitrateKbps kbps" else "MP3 • 320 kbps"
            "M4A", "AAC" -> if (calculatedBitrateKbps in 64..320) "M4A • $calculatedBitrateKbps kbps" else "M4A • AAC"
            "OGG" -> if (calculatedBitrateKbps > 0) "OGG • $calculatedBitrateKbps kbps" else "OGG • Vorbis"
            "OPUS" -> "Opus • Audio"
            else -> if (ext.isNotBlank()) "$ext • Audio" else "Audio"
        }

        return AudioFormatDetails(formatInfo = infoString, isHiRes = isHiRes)
    }

    fun saveLastTrackSnapshot(
        track: AudioTrack,
        positionMs: Long,
        isPlaying: Boolean,
        queueTrackIds: List<Long> = emptyList(),
        currentQueueIndex: Int = -1
    ) {
        val prev = cachedLastSnapshot ?: getLastTrackSnapshot()
        val prevQueue = if (queueTrackIds.isNotEmpty()) {
            queueTrackIds
        } else {
            prev?.queueTrackIds.orEmpty()
        }
        val cappedQueue = prevQueue.take(1000)
        val resolvedIndex = when {
            currentQueueIndex in cappedQueue.indices -> currentQueueIndex
            prev != null && prev.trackId == track.id && prev.currentQueueIndex in cappedQueue.indices &&
                cappedQueue.getOrNull(prev.currentQueueIndex) == track.id -> prev.currentQueueIndex
            else -> cappedQueue.indexOfFirst { it == track.id }.coerceAtLeast(0)
        }
        val clampedPos = positionMs.coerceAtLeast(0L)
        val isFav = isFavorite(track.id) || track.isFavorite
        if (prev != null &&
            prev.trackId == track.id &&
            prev.isPlaying == isPlaying &&
            prev.isFavorite == isFav &&
            prev.queueTrackIds == cappedQueue &&
            prev.currentQueueIndex == resolvedIndex &&
            kotlin.math.abs(prev.positionMs - clampedPos) < 1000L
        ) {
            return
        }
        val now = System.currentTimeMillis()
        val snapshot = LastTrackSnapshot(
            trackId = track.id,
            title = track.displayTitle,
            artist = track.displayArtist,
            album = track.displayAlbum,
            albumId = track.albumId,
            contentUri = track.contentUri,
            albumArtUri = track.albumArtUri?.takeIf { it.isNotBlank() },
            durationMs = track.durationMs,
            positionMs = clampedPos,
            isPlaying = isPlaying,
            isFavorite = isFav,
            queueTrackIds = cappedQueue,
            currentQueueIndex = resolvedIndex,
            updatedAtMs = now
        )
        cachedLastSnapshot = snapshot
        val obj = JSONObject().apply {
            put("trackId", snapshot.trackId)
            put("title", snapshot.title)
            put("artist", snapshot.artist)
            put("album", snapshot.album)
            put("albumId", snapshot.albumId)
            put("contentUri", snapshot.contentUri)
            if (!snapshot.albumArtUri.isNullOrBlank()) {
                put("albumArtUri", snapshot.albumArtUri)
            }
            put("durationMs", snapshot.durationMs)
            put("positionMs", snapshot.positionMs)
            put("isPlaying", snapshot.isPlaying)
            put("isFavorite", snapshot.isFavorite)
            put("currentQueueIndex", snapshot.currentQueueIndex)
            put("updatedAtMs", snapshot.updatedAtMs)
            val qArr = JSONArray()
            cappedQueue.forEach { qArr.put(it) }
            put("queueTrackIds", qArr)
        }
        prefs.edit().putString("widget_last_track_snapshot_json", obj.toString()).apply()
    }

    fun updateLastTrackSnapshotPlayingState(isPlaying: Boolean, positionMs: Long? = null) {
        val current = cachedLastSnapshot ?: getLastTrackSnapshot() ?: return
        val isFav = isFavorite(current.trackId)
        val targetPos = positionMs?.coerceAtLeast(0L) ?: current.positionMs
        if (current.isPlaying == isPlaying &&
            current.isFavorite == isFav &&
            kotlin.math.abs(current.positionMs - targetPos) < 1000L
        ) {
            return
        }
        val updated = current.copy(
            isPlaying = isPlaying,
            isFavorite = isFav,
            positionMs = targetPos,
            updatedAtMs = System.currentTimeMillis()
        )
        cachedLastSnapshot = updated
        val obj = JSONObject().apply {
            put("trackId", updated.trackId)
            put("title", updated.title)
            put("artist", updated.artist)
            put("album", updated.album)
            put("albumId", updated.albumId)
            put("contentUri", updated.contentUri)
            if (!updated.albumArtUri.isNullOrBlank()) {
                put("albumArtUri", updated.albumArtUri)
            }
            put("durationMs", updated.durationMs)
            put("positionMs", updated.positionMs)
            put("isPlaying", updated.isPlaying)
            put("isFavorite", updated.isFavorite)
            put("currentQueueIndex", updated.currentQueueIndex)
            put("updatedAtMs", updated.updatedAtMs)
            val qArr = JSONArray()
            updated.queueTrackIds.take(1000).forEach { qArr.put(it) }
            put("queueTrackIds", qArr)
        }
        prefs.edit().putString("widget_last_track_snapshot_json", obj.toString()).apply()
    }

    fun clearLastTrackSnapshot() {
        cachedLastSnapshot = null
        prefs.edit().remove("widget_last_track_snapshot_json").apply()
    }

    fun getLastTrackSnapshot(): LastTrackSnapshot? {
        cachedLastSnapshot?.let { cached ->
            val currentFav = isFavorite(cached.trackId)
            return if (cached.isFavorite != currentFav) {
                cached.copy(isFavorite = currentFav).also { cachedLastSnapshot = it }
            } else {
                cached
            }
        }
        val raw = prefs.getString("widget_last_track_snapshot_json", null)
        if (!raw.isNullOrBlank()) {
            try {
                val obj = JSONObject(raw)
                val qArr = obj.optJSONArray("queueTrackIds")
                val qIds = mutableListOf<Long>()
                if (qArr != null) {
                    for (i in 0 until qArr.length()) {
                        qIds.add(qArr.optLong(i))
                    }
                }
                val tId = obj.optLong("trackId")
                val parsed = LastTrackSnapshot(
                    trackId = tId,
                    title = obj.optString("title", currentStrings().unknownTrackTitle),
                    artist = obj.optString("artist", currentStrings().unknownArtistName),
                    album = obj.optString("album", currentStrings().unknownAlbumTitle),
                    albumId = obj.optLong("albumId"),
                    contentUri = obj.optString("contentUri", ""),
                    albumArtUri = obj.optString("albumArtUri").takeIf { it.isNotBlank() },
                    durationMs = obj.optLong("durationMs", 0L),
                    positionMs = obj.optLong("positionMs", 0L),
                    isPlaying = obj.optBoolean("isPlaying", false),
                    isFavorite = isFavorite(tId) || obj.optBoolean("isFavorite", false),
                    queueTrackIds = qIds,
                    currentQueueIndex = obj.optInt("currentQueueIndex", qIds.indexOfFirst { it == tId }.coerceAtLeast(0)),
                    updatedAtMs = obj.optLong("updatedAtMs", 0L)
                )
                cachedLastSnapshot = parsed
                return parsed
            } catch (_: Exception) {
            }
        }

        val lastSession = loadPlaySessionRecordsInternal().lastOrNull() ?: return null
        return LastTrackSnapshot(
            trackId = lastSession.trackId,
            title = lastSession.title,
            artist = lastSession.artist,
            album = lastSession.album,
            albumId = lastSession.albumId,
            contentUri = "",
            albumArtUri = lastSession.coverUri,
            durationMs = lastSession.trackDurationMs,
            positionMs = 0L,
            isPlaying = false,
            isFavorite = isFavorite(lastSession.trackId),
            queueTrackIds = emptyList(),
            updatedAtMs = lastSession.timestampMs
        )
    }

    val onlineMetadataOrchestrator: com.dentarune.player.data.online.OnlineMetadataOrchestrator by lazy {
        val dir = File(context.cacheDir, "online_metadata_cache").apply {
            if (!exists()) mkdirs()
        }
        com.dentarune.player.data.online.OnlineMetadataOrchestrator(
            httpClient = httpClient,
            cacheDir = dir
        )
    }

    fun isOnlineMetadataConsentGranted(): Boolean {
        return prefs.getBoolean("online_metadata_consent_granted", false)
    }

    fun setOnlineMetadataConsentGranted(granted: Boolean) {
        val editor = prefs.edit().putBoolean("online_metadata_consent_granted", granted)
        if (granted && !prefs.contains("online_metadata_lookup_enabled")) {
            editor.putBoolean("online_metadata_lookup_enabled", true)
        }
        editor.apply()
    }

    fun isOnlineMetadataLookupEnabled(): Boolean {
        return prefs.getBoolean("online_metadata_lookup_enabled", true)
    }

    fun setOnlineMetadataLookupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("online_metadata_lookup_enabled", enabled).apply()
    }

    private fun getOrCreateProfileDeviceId(): String {
        val existing = prefs.getString("user_profile_device_id_v1", null)?.trim().orEmpty()
        if (existing.isNotBlank()) return existing
        val rawHex = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        val generated = "DR-$rawHex"
        prefs.edit().putString("user_profile_device_id_v1", generated).apply()
        return generated
    }

    fun isSelfDeviceId(candidateId: String?): Boolean {
        val clean = candidateId?.trim().orEmpty()
        if (clean.isEmpty()) return false
        return clean.equals(getOrCreateProfileDeviceId(), ignoreCase = true)
    }

    fun getUserProfile(): UserProfile {
        val defaultDeviceId = getOrCreateProfileDeviceId()
        val defaultName = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Listener"
        val raw = prefs.getString("user_profile_v1", null)
        if (raw.isNullOrBlank()) {
            val initial = UserProfile(
                deviceId = defaultDeviceId,
                displayName = defaultName,
                avatarUri = null,
                showWelcomeGreeting = true
            )
            saveUserProfile(initial)
            return initial
        }
        return runCatching {
            val obj = JSONObject(raw)
            val storedId = obj.optString("deviceId", "").ifBlank { defaultDeviceId }
            val storedAvatar = obj.optString("avatarUri", "").ifBlank { null }
            val validAvatar = storedAvatar?.takeIf { uriStr ->
                if (uriStr.startsWith("file://")) {
                    val path = Uri.parse(uriStr).path
                    !path.isNullOrBlank() && File(path).exists()
                } else {
                    true
                }
            }
            UserProfile(
                deviceId = storedId,
                displayName = obj.optString("displayName", defaultName).ifBlank { defaultName },
                avatarUri = validAvatar,
                showWelcomeGreeting = obj.optBoolean("showWelcomeGreeting", true),
                googleDisplayName = obj.optString("googleDisplayName", "").ifBlank { null },
                googleAvatarUrl = obj.optString("googleAvatarUrl", "").ifBlank { null }
            )
        }.getOrElse {
            UserProfile(
                deviceId = defaultDeviceId,
                displayName = defaultName,
                avatarUri = null,
                showWelcomeGreeting = true
            )
        }
    }

    fun saveUserProfile(profile: UserProfile): UserProfile {
        val stableDeviceId = profile.deviceId.trim().ifBlank { getOrCreateProfileDeviceId() }
        val normalized = profile.copy(
            deviceId = stableDeviceId,
            displayName = profile.displayName.trim().ifBlank {
                Build.MODEL?.takeIf { it.isNotBlank() } ?: "Listener"
            }
        )
        val obj = JSONObject().apply {
            put("deviceId", normalized.deviceId)
            put("displayName", normalized.displayName)
            put("avatarUri", normalized.avatarUri ?: "")
            put("showWelcomeGreeting", normalized.showWelcomeGreeting)
            put("googleDisplayName", normalized.googleDisplayName ?: "")
            put("googleAvatarUrl", normalized.googleAvatarUrl ?: "")
        }
        prefs.edit()
            .putString("user_profile_device_id_v1", normalized.deviceId)
            .putString("user_profile_v1", obj.toString())
            .apply()
        return normalized
    }

    fun getLocalUserAvatarFile(): File? {
        val f = File(File(context.filesDir, "profile"), "user_avatar_thumb.jpg")
        return f.takeIf { it.exists() && it.length() > 0L }
    }

    fun updateUserAvatarFromUri(sourceUri: Uri): UserProfile? {
        return runCatching {
            val profileDir = File(context.filesDir, "profile").apply {
                if (!exists()) mkdirs()
            }
            val targetFile = File(profileDir, "user_avatar_thumb.jpg")
            val tempFile = File(profileDir, "user_avatar_thumb_${System.nanoTime()}.jpg.tmp")

            var orientation = ExifInterface.ORIENTATION_NORMAL
            context.contentResolver.openInputStream(sourceUri)?.use { exifIn ->
                orientation = runCatching {
                    ExifInterface(exifIn).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            }

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            var inSample = 1
            val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            if (maxDim > 512) {
                while (maxDim / inSample > 512) {
                    inSample *= 2
                }
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = inSample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBitmap = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            var currentBitmap: Bitmap = rawBitmap
            try {
                val orientedBitmap = applyExifOrientation(currentBitmap, orientation)
                if (orientedBitmap !== currentBitmap) {
                    currentBitmap.recycle()
                    currentBitmap = orientedBitmap
                }

                val size = minOf(currentBitmap.width, currentBitmap.height).coerceAtLeast(1)
                val cropX = ((currentBitmap.width - size) / 2).coerceAtLeast(0)
                val cropY = ((currentBitmap.height - size) / 2).coerceAtLeast(0)
                val cropped = Bitmap.createBitmap(currentBitmap, cropX, cropY, size, size)
                if (cropped !== currentBitmap) {
                    currentBitmap.recycle()
                    currentBitmap = cropped
                }
                if (size != 256) {
                    val scaled = Bitmap.createScaledBitmap(currentBitmap, 256, 256, true)
                    if (scaled !== currentBitmap) {
                        currentBitmap.recycle()
                        currentBitmap = scaled
                    }
                }

                FileOutputStream(tempFile).use { fos ->
                    currentBitmap.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                    fos.flush()
                }
            } finally {
                if (!currentBitmap.isRecycled) {
                    currentBitmap.recycle()
                }
            }

            if (!tempFile.exists() || tempFile.length() == 0L) {
                runCatching { tempFile.delete() }
                return null
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                runCatching { tempFile.delete() }
            }

            val cacheBustedUri = Uri.fromFile(targetFile)
                .buildUpon()
                .appendQueryParameter("v", System.currentTimeMillis().toString())
                .build()
                .toString()
            val updated = getUserProfile().copy(avatarUri = cacheBustedUri)
            saveUserProfile(updated)
        }.getOrNull()
    }

    fun saveUserAvatarBitmap(bitmap: Bitmap): UserProfile? {
        return runCatching {
            val profileDir = File(context.filesDir, "profile").apply {
                if (!exists()) mkdirs()
            }
            val targetFile = File(profileDir, "user_avatar_thumb.jpg")
            val tempFile = File(profileDir, "user_avatar_thumb_${System.nanoTime()}.jpg.tmp")
            val scaled = if (bitmap.width != 256 || bitmap.height != 256) {
                Bitmap.createScaledBitmap(bitmap, 256, 256, true)
            } else {
                bitmap
            }
            try {
                FileOutputStream(tempFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 90, fos)
                    fos.flush()
                }
            } finally {
                if (scaled !== bitmap) {
                    scaled.recycle()
                }
            }
            if (!tempFile.exists() || tempFile.length() == 0L) {
                runCatching { tempFile.delete() }
                return null
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                runCatching { tempFile.delete() }
            }
            val cacheBustedUri = Uri.fromFile(targetFile)
                .buildUpon()
                .appendQueryParameter("v", System.currentTimeMillis().toString())
                .build()
                .toString()
            val updated = getUserProfile().copy(avatarUri = cacheBustedUri)
            saveUserProfile(updated)
        }.getOrNull()
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    fun clearUserAvatar(): UserProfile {
        val targetFile = File(File(context.filesDir, "profile"), "user_avatar_thumb.jpg")
        runCatching { if (targetFile.exists()) targetFile.delete() }
        return saveUserProfile(getUserProfile().copy(avatarUri = null))
    }

    fun getFriends(): List<FriendEntry> {
        val raw = prefs.getString("user_friends_json_v1", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val entry = FriendEntry(
                        id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                        displayName = obj.optString("displayName", "").ifBlank { "Friend" },
                        deviceId = obj.optString("deviceId", ""),
                        avatarUri = obj.optString("avatarUri", "").ifBlank { null },
                        addedAtMs = obj.optLong("addedAtMs", System.currentTimeMillis())
                    )
                    if (!isSelfDeviceId(entry.deviceId)) {
                        add(entry)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistFriends(list: List<FriendEntry>) {
        val arr = JSONArray()
        list.forEach { friend ->
            arr.put(
                JSONObject().apply {
                    put("id", friend.id)
                    put("displayName", friend.displayName)
                    put("deviceId", friend.deviceId)
                    put("avatarUri", friend.avatarUri ?: "")
                    put("addedAtMs", friend.addedAtMs)
                }
            )
        }
        prefs.edit().putString("user_friends_json_v1", arr.toString()).apply()
    }

    fun addOrUpdateFriend(friend: FriendEntry): List<FriendEntry> {
        val cleanDeviceId = friend.deviceId.trim().uppercase(Locale.US)
        if (cleanDeviceId.isEmpty() || isSelfDeviceId(cleanDeviceId)) {
            return getFriends()
        }
        val cleanName = friend.displayName.trim().ifBlank {
            cleanDeviceId.ifBlank { "Friend" }
        }
        val current = getFriends().toMutableList()
        val matchIndex = current.indexOfFirst { existing ->
            (cleanDeviceId.isNotBlank() && existing.deviceId.equals(cleanDeviceId, ignoreCase = true)) ||
                existing.id == friend.id
        }
        val normalized = friend.copy(
            displayName = cleanName,
            deviceId = cleanDeviceId
        )
        if (matchIndex >= 0) {
            val prev = current[matchIndex]
            current[matchIndex] = prev.copy(
                displayName = cleanName.ifBlank { prev.displayName },
                deviceId = cleanDeviceId.ifBlank { prev.deviceId },
                avatarUri = normalized.avatarUri ?: prev.avatarUri
            )
        } else {
            current.add(0, normalized)
        }
        persistFriends(current)
        return current
    }

    fun removeFriend(friendId: String): List<FriendEntry> {
        val updated = getFriends().filterNot { it.id == friendId }
        persistFriends(updated)
        return updated
    }
}

