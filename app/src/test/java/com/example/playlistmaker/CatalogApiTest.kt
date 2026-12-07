package com.example.playlistmaker

import com.example.playlistmaker.network.ITunesApi
import com.example.playlistmaker.network.TrackDto
import com.example.playlistmaker.utils.formatTrackTime
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class CatalogApiTest {
    @Test
    fun `search encodes text and requests songs with bounded results`() = runTest {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse()
                    .setBody("""{"results":[{"trackId":5000000000,"trackName":"Test"}]}""")
            )
            server.start()
            val api =
                Retrofit.Builder()
                    .baseUrl(server.url("/"))
                    .addConverterFactory(GsonConverterFactory.create())
                    .build()
                    .create(ITunesApi::class.java)
            val response = api.searchTracks("AC/DC & friends")
            assertEquals(5_000_000_000, response.body()!!.results!!.single().toTrack()!!.trackId)
            val url = server.takeRequest().requestUrl!!
            assertEquals("AC/DC & friends", url.queryParameter("term"))
            assertEquals("song", url.queryParameter("entity"))
            assertEquals("50", url.queryParameter("limit"))
        }
    }

    @Test
    fun `invalid catalog records are skipped and missing metadata is safe`() {
        assertNull(TrackDto(trackName = "Missing id").toTrack())
        assertNull(TrackDto(trackId = 1, trackName = " ").toTrack())
        assertEquals("", TrackDto(trackId = 1, trackName = "Valid").toTrack()!!.artworkUrl100)
    }

    @Test
    fun `duration formatting handles missing negative and hour long tracks`() {
        assertEquals("0:00", formatTrackTime(null))
        assertEquals("0:00", formatTrackTime(-1))
        assertEquals("3:05", formatTrackTime(185_000))
        assertEquals("61:01", formatTrackTime(3_661_000))
    }

    @Test
    fun `missing artwork stays empty and valid artwork requests larger cover`() {
        assertEquals("", MusicViewModelTest.track(1).getCoverArtwork())
        val track =
            MusicViewModelTest.track(1)
                .copy(artworkUrl100 = "https://example.com/cover/100x100bb.jpg")
        assertEquals("https://example.com/cover/512x512bb.jpg", track.getCoverArtwork())
    }
}
