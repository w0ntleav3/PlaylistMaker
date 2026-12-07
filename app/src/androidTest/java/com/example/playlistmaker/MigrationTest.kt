package com.example.playlistmaker

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.playlistmaker.db.AppDatabase
import com.google.gson.Gson
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @Test
    fun versionThreeKeepsFavoritesAndRecoversLegacyPlaylistSnapshots() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-test.db"
        context.deleteDatabase(name)
        val helper =
            FrameworkSQLiteOpenHelperFactory()
                .create(
                    SupportSQLiteOpenHelper.Configuration.builder(context)
                        .name(name)
                        .callback(
                            object : SupportSQLiteOpenHelper.Callback(3) {
                                override fun onCreate(db: SupportSQLiteDatabase) {
                                    db.execSQL(
                                        "CREATE TABLE favorite_tracks_table (trackId INTEGER NOT NULL PRIMARY KEY, trackName TEXT NOT NULL, artistName TEXT NOT NULL, trackTimeMillis INTEGER, artworkUrl100 TEXT NOT NULL, collectionName TEXT, releaseDate TEXT, primaryGenreName TEXT, country TEXT, previewUrl TEXT, addTime INTEGER NOT NULL)"
                                    )
                                    db.execSQL(
                                        "CREATE TABLE playlist_table (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, description TEXT, imagePath TEXT, tracksCount INTEGER NOT NULL)"
                                    )
                                    db.execSQL(
                                        "CREATE TABLE playlist_track_table (playlistId INTEGER NOT NULL, trackId INTEGER NOT NULL, PRIMARY KEY(playlistId, trackId))"
                                    )
                                    db.execSQL(
                                        "INSERT INTO favorite_tracks_table VALUES (5000000000, 'Recovered', 'Artist', 30000, '', NULL, NULL, NULL, NULL, NULL, 1)"
                                    )
                                    db.execSQL(
                                        "INSERT INTO playlist_table VALUES (1, 'Legacy', 'Keep me', NULL, 2)"
                                    )
                                    db.execSQL(
                                        "INSERT INTO playlist_track_table VALUES (1, ?)",
                                        arrayOf(5_000_000_000L.toInt()),
                                    )
                                    db.execSQL("INSERT INTO playlist_track_table VALUES (1, 123)")
                                }

                                override fun onUpgrade(
                                    db: SupportSQLiteDatabase,
                                    oldVersion: Int,
                                    newVersion: Int,
                                ) = Unit
                            }
                        )
                        .build()
                )
        helper.writableDatabase
        helper.close()
        val db =
            Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(AppDatabase.MIGRATION_3_4)
                .build()
        try {
            assertEquals(5_000_000_000, db.favoriteTracksDao().getFavoriteTracks().single().trackId)
            val playlist = db.playlistDao().getAllPlaylists().first().single()
            assertEquals("Keep me", playlist.description)
            assertEquals(1, playlist.tracksCount)
            val entry = db.libraryDao().entries(1).first().single()
            assertEquals("Recovered", Gson().fromJson(entry.payload, Track::class.java).trackName)
            db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM playlist_track_table").use {
                cursor ->
                cursor.moveToFirst()
                assertEquals(2, cursor.getInt(0))
            }
            db.libraryDao().deletePlaylist(1)
            db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM playlist_track_table").use {
                cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}
