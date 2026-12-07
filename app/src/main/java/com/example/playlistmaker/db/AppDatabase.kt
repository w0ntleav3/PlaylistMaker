package com.example.playlistmaker.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.playlistmaker.Track
import com.example.playlistmaker.data.LibraryDao
import com.example.playlistmaker.data.PlaylistEntryEntity
import com.example.playlistmaker.data.SearchCacheEntity

@Database(
    version = 4,
    exportSchema = true,
    entities =
        [
            Track::class,
            PlaylistEntity::class,
            PlaylistTrackEntity::class,
            SearchCacheEntity::class,
            PlaylistEntryEntity::class,
        ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteTracksDao(): FavoriteTracksDao

    abstract fun playlistDao(): PlaylistDao

    abstract fun libraryDao(): LibraryDao

    companion object {
        val MIGRATION_3_4 =
            object : Migration(3, 4) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS search_cache (query TEXT NOT NULL PRIMARY KEY, payload TEXT NOT NULL, savedAt INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS playlist_entries (playlistId INTEGER NOT NULL, trackId INTEGER NOT NULL, payload TEXT NOT NULL, addedAt INTEGER NOT NULL, PRIMARY KEY(playlistId, trackId), FOREIGN KEY(playlistId) REFERENCES playlist_table(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS index_playlist_entries_playlistId ON playlist_entries(playlistId)"
                    )
                    // пробуем восстановить старые плейлисты из избранного
                    // раньше id обрезался до Int, при переносе это тоже нужно учесть
                    val gson = com.google.gson.Gson()
                    db.query("SELECT * FROM favorite_tracks_table").use { cursor ->
                        fun text(column: String): String? =
                            cursor.getColumnIndexOrThrow(column).let {
                                if (cursor.isNull(it)) null else cursor.getString(it)
                            }
                        while (cursor.moveToNext()) {
                            val track =
                                Track(
                                    trackId =
                                        cursor.getLong(cursor.getColumnIndexOrThrow("trackId")),
                                    trackName = text("trackName").orEmpty(),
                                    artistName = text("artistName").orEmpty(),
                                    trackTimeMillis = text("trackTimeMillis")?.toLong(),
                                    artworkUrl100 = text("artworkUrl100").orEmpty(),
                                    collectionName = text("collectionName"),
                                    releaseDate = text("releaseDate"),
                                    primaryGenreName = text("primaryGenreName"),
                                    country = text("country"),
                                    previewUrl = text("previewUrl"),
                                    addTime =
                                        cursor.getLong(cursor.getColumnIndexOrThrow("addTime")),
                                )
                            db.execSQL(
                                "INSERT OR IGNORE INTO playlist_entries (playlistId, trackId, payload, addedAt) SELECT link.playlistId, ?, ?, ? FROM playlist_track_table AS link INNER JOIN playlist_table AS playlist ON playlist.id = link.playlistId WHERE link.trackId = ?",
                                arrayOf(
                                    track.trackId,
                                    gson.toJson(track),
                                    track.addTime,
                                    track.trackId.toInt(),
                                ),
                            )
                        }
                    }
                    // связи без метаданных пока оставляем в старой таблице
                    db.execSQL(
                        "UPDATE playlist_table SET tracksCount = (SELECT COUNT(*) FROM playlist_entries WHERE playlistId = playlist_table.id)"
                    )
                }
            }
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE
                ?: synchronized(this) {
                    INSTANCE
                        ?: Room.databaseBuilder(
                                context.applicationContext,
                                AppDatabase::class.java,
                                "database.db",
                            )
                            .addMigrations(MIGRATION_3_4)
                            .build()
                            .also { INSTANCE = it }
                }
        }
    }
}
