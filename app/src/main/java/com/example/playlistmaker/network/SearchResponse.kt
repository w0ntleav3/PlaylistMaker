package com.example.playlistmaker.network

import com.example.playlistmaker.Track

// у некоторых треков в ответе нет части полей
data class SearchResponse(val results: List<TrackDto>? = null)

data class TrackDto(
    val trackId: Long? = null,
    val trackName: String? = null,
    val artistName: String? = null,
    val trackTimeMillis: Long? = null,
    val artworkUrl100: String? = null,
    val collectionName: String? = null,
    val releaseDate: String? = null,
    val primaryGenreName: String? = null,
    val country: String? = null,
    val previewUrl: String? = null,
) {
    fun toTrack(): Track? {
        val id = trackId?.takeIf { it > 0 } ?: return null
        val title = trackName?.takeIf { it.isNotBlank() } ?: return null
        return Track(
            id,
            title,
            artistName.orEmpty(),
            trackTimeMillis,
            artworkUrl100.orEmpty(),
            collectionName,
            releaseDate,
            primaryGenreName,
            country,
            previewUrl,
        )
    }
}
