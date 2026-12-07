package com.example.playlistmaker

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_tracks_table")
data class Track(
    @PrimaryKey val trackId: Long,
    val trackName: String,
    val artistName: String,
    val trackTimeMillis: Long?,
    val artworkUrl100: String,
    val collectionName: String?,
    val releaseDate: String?,
    val primaryGenreName: String?,
    val country: String?,
    val previewUrl: String?,
    val addTime: Long = System.currentTimeMillis(),
) {
    fun getCoverArtwork(): String =
        if (artworkUrl100.isBlank()) "" else artworkUrl100.replaceAfterLast('/', "512x512bb.jpg")
}
