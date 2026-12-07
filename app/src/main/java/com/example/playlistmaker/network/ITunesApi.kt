package com.example.playlistmaker.network

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface ITunesApi {
    @GET("/search?entity=song")
    suspend fun searchTracks(
        @Query("term") text: String,
        @Query("limit") limit: Int = 50,
    ): Response<SearchResponse>
}
