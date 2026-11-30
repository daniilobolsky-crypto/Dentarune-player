package com.dentarune.player.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object LyricsLookupStatus {
    const val FOUND = "FOUND"
    const val NOT_FOUND = "NOT_FOUND"
    const val ABANDONED = "ABANDONED"
    const val ERROR = "ERROR"
    const val USER_PINNED = "USER_PINNED"
    const val USER_HIDDEN = "USER_HIDDEN"
}

@Entity(tableName = "lyrics_lookup_state")
data class LyricsLookupStateEntity(
    @PrimaryKey val trackId: Long,
    val signature: String,
    val status: String,
    val failCount: Int,
    val lastCheckedAt: Long,
    val nextCheckAt: Long,
    val lastSource: String = "",
    val lastReason: String = "",
    val consecutiveErrorCount: Int = 0,
    val localCheckedModifiedSec: Long = -1L
)

@Dao
interface LyricsLookupDao {

    @Query("SELECT * FROM lyrics_lookup_state")
    suspend fun getAll(): List<LyricsLookupStateEntity>

    @Query("SELECT * FROM lyrics_lookup_state WHERE trackId = :trackId LIMIT 1")
    suspend fun getById(trackId: Long): LyricsLookupStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LyricsLookupStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<LyricsLookupStateEntity>)

    @Query("DELETE FROM lyrics_lookup_state WHERE trackId = :trackId")
    suspend fun deleteById(trackId: Long)

    @Query("DELETE FROM lyrics_lookup_state")
    suspend fun deleteAll()

    @Query(
        "UPDATE lyrics_lookup_state " +
            "SET status = 'NOT_FOUND', nextCheckAt = :nowMs, consecutiveErrorCount = 0 " +
            "WHERE status IN ('NOT_FOUND', 'ERROR')"
    )
    suspend fun resetNotFoundAndErrorForRetry(nowMs: Long): Int

    @Query(
        "UPDATE lyrics_lookup_state " +
            "SET status = 'NOT_FOUND', failCount = 0, consecutiveErrorCount = 0, nextCheckAt = :nowMs " +
            "WHERE status = 'ABANDONED'"
    )
    suspend fun resetAbandonedForRetry(nowMs: Long): Int
}

@Entity(tableName = "cached_tracks")
data class CachedTrackEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: String,
    val filePath: String = "",
    val folderName: String = "",
    val year: Int = 0,
    val discNumber: Int = 1,
    val trackNumber: Int = 0,
    val trackIndexInAlbum: Int = 0,
    val isFavorite: Boolean = false,
    val albumArtUri: String? = null,
    val audioFormatInfo: String = "MP3 • 320 kbps",
    val isHiRes: Boolean = false,
    val dateAddedSec: Long = 0L,
    val tagTrackNumber: Int = 0,
    val tagTrackTotal: Int = 0,
    val dateModifiedSec: Long = 0L,
    val fileSizeBytes: Long = 0L
)

@Dao
interface TrackCacheDao {

    @Query("SELECT * FROM cached_tracks")
    suspend fun getAll(): List<CachedTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedTrackEntity>)

    @Query("DELETE FROM cached_tracks WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM cached_tracks")
    suspend fun deleteAll()
}

@Database(
    entities = [LyricsLookupStateEntity::class, CachedTrackEntity::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun lyricsLookupDao(): LyricsLookupDao
    abstract fun trackCacheDao(): TrackCacheDao

    companion object {
        private const val DB_NAME = "music_player_room.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `lyrics_lookup_state` (" +
                        "`trackId` INTEGER NOT NULL, " +
                        "`signature` TEXT NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`failCount` INTEGER NOT NULL, " +
                        "`lastCheckedAt` INTEGER NOT NULL, " +
                        "`nextCheckAt` INTEGER NOT NULL, " +
                        "`lastSource` TEXT NOT NULL DEFAULT '', " +
                        "`lastReason` TEXT NOT NULL DEFAULT '', " +
                        "`consecutiveErrorCount` INTEGER NOT NULL DEFAULT 0, " +
                        "`localCheckedModifiedSec` INTEGER NOT NULL DEFAULT -1, " +
                        "PRIMARY KEY(`trackId`))"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cached_tracks` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`artist` TEXT NOT NULL, " +
                        "`album` TEXT NOT NULL, " +
                        "`albumId` INTEGER NOT NULL, " +
                        "`durationMs` INTEGER NOT NULL, " +
                        "`contentUri` TEXT NOT NULL, " +
                        "`filePath` TEXT NOT NULL DEFAULT '', " +
                        "`folderName` TEXT NOT NULL DEFAULT '', " +
                        "`year` INTEGER NOT NULL DEFAULT 0, " +
                        "`discNumber` INTEGER NOT NULL DEFAULT 1, " +
                        "`trackNumber` INTEGER NOT NULL DEFAULT 0, " +
                        "`trackIndexInAlbum` INTEGER NOT NULL DEFAULT 0, " +
                        "`isFavorite` INTEGER NOT NULL DEFAULT 0, " +
                        "`albumArtUri` TEXT, " +
                        "`audioFormatInfo` TEXT NOT NULL DEFAULT 'MP3 • 320 kbps', " +
                        "`isHiRes` INTEGER NOT NULL DEFAULT 0, " +
                        "`dateAddedSec` INTEGER NOT NULL DEFAULT 0, " +
                        "`tagTrackNumber` INTEGER NOT NULL DEFAULT 0, " +
                        "`tagTrackTotal` INTEGER NOT NULL DEFAULT 0, " +
                        "`dateModifiedSec` INTEGER NOT NULL DEFAULT 0, " +
                        "`fileSizeBytes` INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            val appCtx = context.applicationContext ?: context
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    appCtx,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
