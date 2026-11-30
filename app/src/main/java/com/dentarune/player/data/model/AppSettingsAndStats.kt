package com.dentarune.player.data.model

import androidx.compose.runtime.Immutable

enum class TrackSortField {
    TITLE,
    ARTIST,
    DURATION,
    YEAR,
    TRACK_NUMBER,
    DATE_ADDED
}

enum class AlbumSortField {
    TITLE,
    ARTIST,
    TRACK_COUNT,
    DATE_ADDED
}

enum class ArtistSortField {
    NAME,
    TRACK_COUNT,
    ALBUM_COUNT
}

enum class PlaylistSortField {
    CUSTOM,
    TITLE,
    TRACK_COUNT,
    CREATED_AT
}

enum class SortOrder {
    ASC,
    DESC
}

@Immutable
data class SortScheme(
    val trackSortField: TrackSortField = TrackSortField.TITLE,
    val trackSortOrder: SortOrder = SortOrder.ASC,
    val albumSortField: AlbumSortField = AlbumSortField.TITLE,
    val albumSortOrder: SortOrder = SortOrder.ASC,
    val artistSortField: ArtistSortField = ArtistSortField.NAME,
    val artistSortOrder: SortOrder = SortOrder.ASC,
    val playlistSortField: PlaylistSortField = PlaylistSortField.CUSTOM,
    val playlistSortOrder: SortOrder = SortOrder.ASC
)

@JvmName("sortTracksWithScheme")
fun List<AudioTrack>.sortedWithScheme(scheme: SortScheme): List<AudioTrack> {
    val comparator: Comparator<AudioTrack> = when (scheme.trackSortField) {
        TrackSortField.TITLE -> compareBy { it.displayTitle.lowercase(java.util.Locale.ROOT) }
        TrackSortField.ARTIST -> compareBy<AudioTrack> { it.displayArtist.lowercase(java.util.Locale.ROOT) }.thenBy { it.displayTitle.lowercase(java.util.Locale.ROOT) }
        TrackSortField.DURATION -> compareBy { it.durationMs }
        TrackSortField.YEAR -> compareBy<AudioTrack> { it.year }.thenBy { it.displayTitle.lowercase(java.util.Locale.ROOT) }
        TrackSortField.TRACK_NUMBER -> compareBy<AudioTrack> { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }.thenBy { it.displayTitle.lowercase(java.util.Locale.ROOT) }
        TrackSortField.DATE_ADDED -> compareBy<AudioTrack> { it.dateAddedSec }.thenBy { it.displayTitle.lowercase(java.util.Locale.ROOT) }
    }
    return if (scheme.trackSortOrder == SortOrder.ASC) {
        this.sortedWith(comparator)
    } else {
        this.sortedWith(comparator.reversed())
    }
}

@JvmName("sortAlbumsWithScheme")
fun List<Album>.sortedWithScheme(
    scheme: SortScheme,
    allTracks: List<AudioTrack> = emptyList()
): List<Album> {
    val albumMaxDateAdded = if (scheme.albumSortField == AlbumSortField.DATE_ADDED) {
        allTracks.groupBy { it.albumId }
            .mapValues { (_, list) -> list.maxOfOrNull { t -> t.dateAddedSec } ?: 0L }
    } else {
        emptyMap()
    }
    val comparator: Comparator<Album> = when (scheme.albumSortField) {
        AlbumSortField.TITLE -> compareBy { it.displayTitle.lowercase(java.util.Locale.ROOT) }
        AlbumSortField.ARTIST -> compareBy<Album> { it.displayArtist.lowercase(java.util.Locale.ROOT) }.thenBy { it.displayTitle.lowercase(java.util.Locale.ROOT) }
        AlbumSortField.TRACK_COUNT -> compareBy<Album> { it.trackCount }.thenBy { it.displayTitle.lowercase(java.util.Locale.ROOT) }
        AlbumSortField.DATE_ADDED -> compareBy<Album> { albumMaxDateAdded[it.id] ?: 0L }.thenBy { it.displayTitle.lowercase(java.util.Locale.ROOT) }
    }
    return if (scheme.albumSortOrder == SortOrder.ASC) {
        this.sortedWith(comparator)
    } else {
        this.sortedWith(comparator.reversed())
    }
}

@JvmName("sortArtistsWithScheme")
fun List<Artist>.sortedWithScheme(scheme: SortScheme): List<Artist> {
    val comparator: Comparator<Artist> = when (scheme.artistSortField) {
        ArtistSortField.NAME -> compareBy { it.displayName.lowercase(java.util.Locale.ROOT) }
        ArtistSortField.TRACK_COUNT -> compareBy<Artist> { it.trackCount }.thenBy { it.displayName.lowercase(java.util.Locale.ROOT) }
        ArtistSortField.ALBUM_COUNT -> compareBy<Artist> { it.albumCount }.thenBy { it.displayName.lowercase(java.util.Locale.ROOT) }
    }
    return if (scheme.artistSortOrder == SortOrder.ASC) {
        this.sortedWith(comparator)
    } else {
        this.sortedWith(comparator.reversed())
    }
}

@JvmName("sortPlaylistsWithScheme")
fun List<Playlist>.sortedWithScheme(scheme: SortScheme): List<Playlist> {
    val favorites = this.filter { it.isSystemFavorites }
    val custom = this.filter { !it.isSystemFavorites }
    if (scheme.playlistSortField == PlaylistSortField.CUSTOM) {
        return favorites + if (scheme.playlistSortOrder == SortOrder.ASC) custom else custom.reversed()
    }
    val comparator: Comparator<Playlist> = when (scheme.playlistSortField) {
        PlaylistSortField.TITLE -> compareBy { it.displayTitle.lowercase(java.util.Locale.ROOT) }
        PlaylistSortField.TRACK_COUNT -> compareBy { it.trackIds.size }
        PlaylistSortField.CREATED_AT -> compareBy { it.createdAt }
        PlaylistSortField.CUSTOM -> compareBy { it.createdAt }
    }
    val sortedCustom = if (scheme.playlistSortOrder == SortOrder.ASC) {
        custom.sortedWith(comparator)
    } else {
        custom.sortedWith(comparator.reversed())
    }
    return favorites + sortedCustom
}

enum class AppThemeMode {
    DARK_COVER,
    DARK_CONTRAST,
    LIGHT_COVER,
    LIGHT_CONTRAST;

    val isLight: Boolean
        get() = this == LIGHT_COVER || this == LIGHT_CONTRAST

    val isCoverPlayerBackground: Boolean
        get() = this == DARK_COVER || this == LIGHT_COVER
}

enum class GlowThemeMode {
    DYNAMIC_COVER,
    CUSTOM_COLOR
}

enum class StatsPeriod(val days: Int?) {
    TODAY(1),
    DAYS_7(7),
    DAYS_30(30),
    ALL_TIME(null)
}

@Immutable
data class PlaySessionRecord(
    val trackId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val coverUri: String?,
    val listenedMs: Long,
    val timestampMs: Long,
    val trackDurationMs: Long = 0L,
    val counted: Boolean = true,
    val sessionId: String = ""
)

@Immutable
data class StatRankItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val coverUri: String?,
    val playCount: Int,
    val totalDurationMs: Long,
    val fractionOfMax: Float
)

@Immutable
data class ListeningStatisticsSummary(
    val period: StatsPeriod = StatsPeriod.ALL_TIME,
    val totalListeningMs: Long = 0L,
    val totalListenTimeMs: Long = totalListeningMs,
    val totalPlaysCount: Int = 0,
    val uniqueTracksCount: Int = 0,
    val uniqueArtistsCount: Int = 0,
    val topTracks: List<StatRankItem> = emptyList(),
    val topArtists: List<StatRankItem> = emptyList(),
    val topAlbums: List<StatRankItem> = emptyList()
)

enum class NotificationCategory {
    PLAYLIST_ADD,
    PLAYLIST_REMOVE,
    DUPLICATE_SKIPPED,
    RANDOM_TRACK,
    QUEUE_UPDATED,
    LYRICS_CACHE,
    LAN,
    SLEEP_TIMER,
    INFO
}

@Immutable
data class OneUINotificationEvent(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val subtitle: String? = null,
    val category: NotificationCategory = NotificationCategory.INFO,
    val artworkUri: String? = null,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

@Immutable
data class LastTrackSnapshot(
    val trackId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val contentUri: String,
    val albumArtUri: String?,
    val durationMs: Long,
    val positionMs: Long,
    val isPlaying: Boolean,
    val isFavorite: Boolean = false,
    val queueTrackIds: List<Long> = emptyList(),
    val currentQueueIndex: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis()
)

enum class VolumeNormalizationPreset(val targetLufs: Float, val maxBoostDb: Float) {
    QUIET(targetLufs = -18.0f, maxBoostDb = 6.0f),
    NORMAL(targetLufs = -14.0f, maxBoostDb = 9.0f),
    LOUD(targetLufs = -11.0f, maxBoostDb = 12.0f)
}

enum class LanRoomVisibility {
    OPEN,
    PRIVATE
}

@Immutable
data class UserProfile(
    val deviceId: String = "",
    val displayName: String = "",
    val avatarUri: String? = null,
    val showWelcomeGreeting: Boolean = true,
    val googleDisplayName: String? = null,
    val googleAvatarUrl: String? = null
)

@Immutable
data class FriendEntry(
    val id: String = java.util.UUID.randomUUID().toString(),
    val displayName: String,
    val deviceId: String = "",
    val avatarUri: String? = null,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Immutable
data class LanDiscoveredPeerOrRoom(
    val deviceId: String,
    val displayName: String,
    val ipAddress: String,
    val httpPort: Int = 43990,
    val hasAvatar: Boolean = false,
    val isHostingRoom: Boolean = false,
    val roomVisibility: LanRoomVisibility = LanRoomVisibility.OPEN,
    val roomCode: String = "",
    val memberCount: Int = 1,
    val currentTrackTitle: String = "",
    val currentTrackArtist: String = "",
    val lastSeenMs: Long = 0L
) {
    val avatarEndpointUrl: String?
        get() = if (hasAvatar && ipAddress.isNotBlank() && deviceId.isNotBlank()) {
            "http://$ipAddress:$httpPort/peer-avatar/$deviceId"
        } else {
            null
        }
}
