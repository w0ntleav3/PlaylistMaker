package com.example.playlistmaker.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.playlistmaker.Track
import com.example.playlistmaker.data.ThemeMode
import com.example.playlistmaker.data.UserSettings
import com.example.playlistmaker.domain.MusicRepository
import com.example.playlistmaker.domain.SearchResult
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*

sealed interface SearchUiState {
    data object Idle : SearchUiState

    data object Loading : SearchUiState

    data class Content(val tracks: List<Track>, val offline: Boolean) : SearchUiState

    data class Error(val message: String) : SearchUiState
}

class MusicViewModel(
    private val repository: MusicRepository,
    private val preferences: UserSettings,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    val query = savedState.getStateFlow("query", "")
    private val _search = MutableStateFlow<SearchUiState>(SearchUiState.Idle)
    val search = _search.asStateFlow()
    val favorites =
        repository.favorites.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyList(),
        )
    val playlists =
        repository.playlists.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyList(),
        )
    val history =
        preferences.history.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyList(),
        )
    val theme =
        preferences.theme.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ThemeMode.SYSTEM,
        )
    private val _savingPlaylist = MutableStateFlow(false)
    val savingPlaylist = _savingPlaylist.asStateFlow()
    private val _selectedTrack = MutableStateFlow<Track?>(null)
    val selectedTrack = _selectedTrack.asStateFlow()
    private val events = Channel<String>(Channel.BUFFERED)
    val messages = events.receiveAsFlow()
    private var searchJob: Job? = null

    init {
        if (query.value.isNotBlank()) searchNow()
    }

    fun setQuery(value: String) {
        savedState["query"] = value
        requestSearch(true)
    }

    fun searchNow() = requestSearch(false)

    private fun requestSearch(debounce: Boolean) {
        // старый запрос уже не нужен, даже если ответ ещё не пришёл
        searchJob?.cancel()
        val term = query.value.trim()
        if (term.isEmpty()) {
            _search.value = SearchUiState.Idle
            return
        }
        _search.value = SearchUiState.Loading
        searchJob =
            viewModelScope.launch {
                if (debounce) delay(400)
                val result =
                    try {
                        repository.search(term)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        SearchResult.ServiceError
                    }
                _search.value =
                    when (result) {
                        is SearchResult.Success ->
                            SearchUiState.Content(result.tracks, result.offline)
                        SearchResult.NetworkError ->
                            SearchUiState.Error(
                                "Нет подключения. Проверьте интернет и повторите поиск."
                            )
                        SearchResult.ServiceError ->
                            SearchUiState.Error(
                                "Музыкальный каталог временно недоступен. Попробуйте ещё раз."
                            )
                    }
            }
    }

    fun selectTrack(track: Track) {
        _selectedTrack.value = track
        perform { preferences.remember(track) }
    }

    fun closePlayer() {
        _selectedTrack.value = null
    }

    fun toggleFavorite(track: Track) = perform { repository.toggleFavorite(track) }

    fun clearHistory() = perform { preferences.clearHistory() }

    fun setTheme(mode: ThemeMode) = perform { preferences.setTheme(mode) }

    fun tracks(id: Int) = repository.playlistTracks(id)

    fun savePlaylist(
        id: Int?,
        name: String,
        description: String,
        cover: String?,
        onSaved: (Long) -> Unit,
    ) {
        if (_savingPlaylist.value || name.isBlank()) return
        _savingPlaylist.value = true
        perform {
            try {
                val savedId = repository.savePlaylist(id, name, description, cover)
                events.send(if (id == null) "Плейлист создан" else "Изменения сохранены")
                onSaved(savedId)
            } finally {
                _savingPlaylist.value = false
            }
        }
    }

    fun deletePlaylist(id: Int, onDeleted: () -> Unit) = perform {
        repository.deletePlaylist(id)
        onDeleted()
    }

    fun removeTrack(id: Int, track: Track) = perform {
        repository.removeFromPlaylist(id, track.trackId)
    }

    fun addToPlaylist(id: Int, track: Track) = perform {
        events.send(
            if (repository.addToPlaylist(id, track)) "Добавлено в плейлист"
            else "Этот трек уже есть в плейлисте"
        )
    }

    private fun perform(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                events.send("Не удалось сохранить изменения. Попробуйте ещё раз.")
            }
        }
    }
}
