@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.playlistmaker

import androidx.lifecycle.SavedStateHandle
import com.example.playlistmaker.data.ThemeMode
import com.example.playlistmaker.data.UserSettings
import com.example.playlistmaker.db.PlaylistEntity
import com.example.playlistmaker.domain.MusicRepository
import com.example.playlistmaker.domain.SearchResult
import com.example.playlistmaker.ui.MusicViewModel
import com.example.playlistmaker.ui.SearchUiState
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class MusicViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: FakeRepository
    private lateinit var model: MusicViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = FakeRepository()
        model = MusicViewModel(repository, FakeSettings(), SavedStateHandle())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `typing debounces and searches only latest text`() =
        runTest(dispatcher) {
            model.setQuery("Da")
            advanceTimeBy(250)
            model.setQuery("Daft Punk")
            advanceTimeBy(399)
            runCurrent()
            assertTrue(repository.queries.isEmpty())
            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf("Daft Punk"), repository.queries)
            assertTrue(model.search.value is SearchUiState.Content)
        }

    @Test
    fun `new query cancels running request and stale result never replaces newer`() =
        runTest(dispatcher) {
            repository.searchDelay = 1_000
            model.setQuery("old")
            advanceTimeBy(401)
            runCurrent()
            model.setQuery("new")
            advanceUntilIdle()
            assertEquals(listOf("old"), repository.cancelled)
            assertEquals(
                "new",
                (model.search.value as SearchUiState.Content).tracks.single().trackName,
            )
        }

    @Test
    fun `clearing query cancels request and returns idle`() =
        runTest(dispatcher) {
            repository.searchDelay = 1_000
            model.setQuery("Muse")
            advanceTimeBy(401)
            runCurrent()
            model.setQuery("   ")
            advanceUntilIdle()
            assertEquals(SearchUiState.Idle, model.search.value)
            assertEquals(listOf("Muse"), repository.cancelled)
        }

    @Test
    fun `retry repeats auto search query without another debounce`() =
        runTest(dispatcher) {
            repository.result = SearchResult.NetworkError
            model.setQuery("Muse")
            advanceUntilIdle()
            assertTrue(model.search.value is SearchUiState.Error)
            repository.result = SearchResult.Success(emptyList(), offline = true)
            model.searchNow()
            runCurrent()
            assertEquals(listOf("Muse", "Muse"), repository.queries)
            assertEquals(SearchUiState.Content(emptyList(), true), model.search.value)
        }

    @Test
    fun `saved query is restored and searched immediately`() =
        runTest(dispatcher) {
            val restored =
                MusicViewModel(
                    repository,
                    FakeSettings(),
                    SavedStateHandle(mapOf("query" to "Bowie")),
                )
            runCurrent()
            assertEquals("Bowie", restored.query.value)
            assertEquals(listOf("Bowie"), repository.queries)
        }

    @Test
    fun `unexpected repository failure becomes recoverable ui error`() =
        runTest(dispatcher) {
            repository.failure = IllegalStateException("storage unavailable")
            model.setQuery("Muse")
            advanceUntilIdle()
            assertTrue(model.search.value is SearchUiState.Error)
        }

    private class FakeRepository : MusicRepository {
        override val favorites = MutableStateFlow(emptyList<Track>())
        override val playlists = MutableStateFlow(emptyList<PlaylistEntity>())
        val queries = mutableListOf<String>()
        val cancelled = mutableListOf<String>()
        var result: SearchResult? = null
        var failure: Exception? = null
        var searchDelay = 0L

        override suspend fun search(query: String): SearchResult {
            queries += query
            try {
                delay(searchDelay)
            } catch (e: CancellationException) {
                cancelled += query
                throw e
            }
            failure?.let { throw it }
            return result ?: SearchResult.Success(listOf(track(1, query)))
        }

        override suspend fun toggleFavorite(track: Track) {}

        override fun playlistTracks(id: Int) = flowOf(emptyList<Track>())

        override suspend fun savePlaylist(
            id: Int?,
            name: String,
            description: String,
            imagePath: String?,
        ) = 1L

        override suspend fun addToPlaylist(id: Int, track: Track) = true

        override suspend fun removeFromPlaylist(id: Int, trackId: Long) {}

        override suspend fun deletePlaylist(id: Int) {}
    }

    private class FakeSettings : UserSettings {
        override val theme = flowOf(ThemeMode.SYSTEM)
        override val history = flowOf(emptyList<Track>())

        override suspend fun setTheme(mode: ThemeMode) {}

        override suspend fun remember(track: Track) {}

        override suspend fun clearHistory() {}
    }

    companion object {
        fun track(id: Long, name: String = "Track") =
            Track(id, name, "Artist", 185_000, "", null, null, null, null, null)
    }
}
