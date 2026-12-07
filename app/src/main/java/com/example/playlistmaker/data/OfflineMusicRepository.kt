package com.example.playlistmaker.data

import com.example.playlistmaker.Track
import com.example.playlistmaker.db.AppDatabase
import com.example.playlistmaker.db.PlaylistEntity
import com.example.playlistmaker.domain.MusicRepository
import com.example.playlistmaker.domain.SearchResult
import com.example.playlistmaker.network.ITunesApi
import com.google.gson.Gson
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class OfflineMusicRepository(
    private val api: ITunesApi,
    private val db: AppDatabase,
    private val gson: Gson,
) : MusicRepository {
    private val dao = db.libraryDao()
    private val favoriteMutex = Mutex()
    override val favorites = dao.favorites()
    override val playlists = db.playlistDao().getAllPlaylists()

    override suspend fun search(query: String): SearchResult =
        withContext(Dispatchers.IO) {
            val cacheKey = query.trim().lowercase(Locale.ROOT)
            if (cacheKey.isEmpty()) return@withContext SearchResult.Success(emptyList())

            val error =
                try {
                    val response = api.searchTracks(query.trim())
                    val body = response.body()
                    if (response.isSuccessful && body != null) {
                        val tracks =
                            body.results
                                .orEmpty()
                                .mapNotNull { it.toTrack() }
                                .distinctBy { it.trackId }
                        dao.saveCache(
                            SearchCacheEntity(
                                cacheKey,
                                gson.toJson(tracks),
                                System.currentTimeMillis(),
                            )
                        )
                        return@withContext SearchResult.Success(tracks)
                    }
                    SearchResult.ServiceError
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: IOException) {
                    SearchResult.NetworkError
                } catch (_: com.google.gson.JsonParseException) {
                    SearchResult.ServiceError
                }
            // если сеть подвела, покажем прошлые результаты этого запроса
            val cached = dao.cached(cacheKey)
            if (cached != null) {
                val tracks = gson.fromJson(cached.payload, Array<Track>::class.java).toList()
                return@withContext SearchResult.Success(tracks, offline = true)
            }
            error
        }

    override suspend fun toggleFavorite(track: Track) =
        favoriteMutex.withLock {
            val favorites = db.favoriteTracksDao()
            if (favorites.isFavorite(track.trackId)) favorites.deleteTrack(track)
            else favorites.insertTrack(track.copy(addTime = System.currentTimeMillis()))
        }

    override fun playlistTracks(id: Int) =
        dao.entries(id).map { entries ->
            entries.map { gson.fromJson(it.payload, Track::class.java) }
        }

    override suspend fun savePlaylist(
        id: Int?,
        name: String,
        description: String,
        imagePath: String?,
    ): Long {
        require(name.trim().isNotEmpty())
        if (id == null)
            return db.playlistDao()
                .insertPlaylist(
                    PlaylistEntity(
                        name = name.trim(),
                        description = description.trim(),
                        imagePath = imagePath,
                    )
                )
        db.playlistDao().renamePlaylist(id, name.trim(), description.trim(), imagePath)
        return id.toLong()
    }

    override suspend fun addToPlaylist(id: Int, track: Track) =
        dao.addTrack(
            PlaylistEntryEntity(id, track.trackId, gson.toJson(track), System.currentTimeMillis())
        )

    override suspend fun removeFromPlaylist(id: Int, trackId: Long) = dao.removeTrack(id, trackId)

    override suspend fun deletePlaylist(id: Int) = dao.deletePlaylist(id)
}
