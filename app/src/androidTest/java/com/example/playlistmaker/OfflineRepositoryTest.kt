package com.example.playlistmaker

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.playlistmaker.data.OfflineMusicRepository
import com.example.playlistmaker.data.SearchCacheEntity
import com.example.playlistmaker.db.AppDatabase
import com.example.playlistmaker.domain.SearchResult
import com.example.playlistmaker.network.ITunesApi
import com.example.playlistmaker.network.SearchResponse
import com.example.playlistmaker.network.TrackDto
import com.google.gson.Gson
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response

@RunWith(AndroidJUnit4::class)
class OfflineRepositoryTest {
    @Test
    fun successfulSearchIsCachedAndAvailableOfflineWithNormalizedQuery() = runTest {
        val db =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext(),
                    AppDatabase::class.java,
                )
                .build()
        val api = FakeApi()
        val repository = OfflineMusicRepository(api, db, Gson())
        try {
            val online = repository.search("  Muse  ") as SearchResult.Success
            assertFalse(online.offline)
            assertEquals(1, online.tracks.size)
            api.offline = true
            val cached = repository.search("mUsE") as SearchResult.Success
            assertTrue(cached.offline)
            assertEquals(online.tracks, cached.tracks)
            assertEquals(SearchResult.NetworkError, repository.search("not cached"))
            for (index in 1..35) db.libraryDao()
                .saveCache(SearchCacheEntity("query-$index", "[]", index.toLong()))
            db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM search_cache").use { cursor
                ->
                cursor.moveToFirst()
                assertEquals(30, cursor.getInt(0))
            }
        } finally {
            db.close()
        }
    }

    private class FakeApi : ITunesApi {
        var offline = false

        override suspend fun searchTracks(text: String, limit: Int): Response<SearchResponse> {
            if (offline) throw IOException("Offline")
            val dto = TrackDto(trackId = 5_000_000_000, trackName = "Uprising")
            return Response.success(SearchResponse(listOf(dto, dto, TrackDto())))
        }
    }
}
