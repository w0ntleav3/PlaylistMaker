package com.example.playlistmaker.domain

import com.example.playlistmaker.Track
import com.example.playlistmaker.db.PlaylistEntity
import kotlinx.coroutines.flow.Flow

sealed interface SearchResult {
    data class Success(val tracks: List<Track>, val offline: Boolean = false) : SearchResult

    data object NetworkError : SearchResult

    data object ServiceError : SearchResult
}

interface MusicRepository {
    val favorites: Flow<List<Track>>
    val playlists: Flow<List<PlaylistEntity>>

    suspend fun search(query: String): SearchResult

    suspend fun toggleFavorite(track: Track)

    fun playlistTracks(id: Int): Flow<List<Track>>

    suspend fun savePlaylist(id: Int?, name: String, description: String, imagePath: String?): Long

    suspend fun addToPlaylist(id: Int, track: Track): Boolean

    suspend fun removeFromPlaylist(id: Int, trackId: Long)

    suspend fun deletePlaylist(id: Int)
}
