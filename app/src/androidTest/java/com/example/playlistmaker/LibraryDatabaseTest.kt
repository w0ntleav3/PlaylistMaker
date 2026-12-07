package com.example.playlistmaker

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.playlistmaker.data.PlaylistEntryEntity
import com.example.playlistmaker.db.AppDatabase
import com.example.playlistmaker.db.PlaylistEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryDatabaseTest {
    @Test
    fun longIdsDuplicateInsertCountsAndCascadeDelete() = runTest {
        val db =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext(),
                    AppDatabase::class.java,
                )
                .build()
        try {
            val id =
                db.playlistDao()
                    .insertPlaylist(
                        PlaylistEntity(name = "Road", description = null, imagePath = null)
                    )
                    .toInt()
            val entry = PlaylistEntryEntity(id, 5_000_000_000, "{}", 1)
            assertTrue(db.libraryDao().addTrack(entry))
            assertFalse(db.libraryDao().addTrack(entry))
            assertEquals(1, db.playlistDao().getAllPlaylists().first().single().tracksCount)
            assertEquals(5_000_000_000, db.libraryDao().entries(id).first().single().trackId)
            db.libraryDao().removeTrack(id, entry.trackId)
            assertEquals(0, db.playlistDao().getAllPlaylists().first().single().tracksCount)
            db.libraryDao().addTrack(entry)
            db.libraryDao().deletePlaylist(id)
            assertTrue(db.libraryDao().entries(id).first().isEmpty())
        } finally {
            db.close()
        }
    }
}
