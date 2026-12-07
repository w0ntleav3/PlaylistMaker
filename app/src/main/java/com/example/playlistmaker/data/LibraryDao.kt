package com.example.playlistmaker.data

import androidx.room.*
import com.example.playlistmaker.Track
import com.example.playlistmaker.db.PlaylistEntity
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "search_cache")
data class SearchCacheEntity(@PrimaryKey val query: String, val payload: String, val savedAt: Long)

@Entity(
    tableName = "playlist_entries",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys =
        [
            ForeignKey(
                entity = PlaylistEntity::class,
                parentColumns = ["id"],
                childColumns = ["playlistId"],
                onDelete = ForeignKey.CASCADE,
            )
        ],
    indices = [Index("playlistId")],
)
data class PlaylistEntryEntity(
    val playlistId: Int,
    val trackId: Long,
    val payload: String,
    val addedAt: Long,
)

@Dao
interface LibraryDao {
    @Query("SELECT * FROM favorite_tracks_table ORDER BY addTime DESC")
    fun favorites(): Flow<List<Track>>

    @Query("SELECT * FROM playlist_entries WHERE playlistId = :id ORDER BY addedAt DESC")
    fun entries(id: Int): Flow<List<PlaylistEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEntry(entry: PlaylistEntryEntity): Long

    @Query("DELETE FROM playlist_entries WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeEntry(playlistId: Int, trackId: Long)

    @Query(
        "UPDATE playlist_table SET tracksCount = (SELECT COUNT(*) FROM playlist_entries WHERE playlistId = :id) WHERE id = :id"
    )
    suspend fun updateCount(id: Int)

    @Transaction
    suspend fun addTrack(entry: PlaylistEntryEntity): Boolean {
        val inserted = insertEntry(entry) != -1L
        updateCount(entry.playlistId)
        return inserted
    }

    @Transaction
    suspend fun removeTrack(playlistId: Int, trackId: Long) {
        removeEntry(playlistId, trackId)
        updateCount(playlistId)
    }

    @Query("DELETE FROM playlist_table WHERE id = :id") suspend fun deletePlaylistRow(id: Int)

    @Query("DELETE FROM playlist_track_table WHERE playlistId = :id")
    suspend fun deleteLegacyLinks(id: Int)

    @Transaction
    suspend fun deletePlaylist(id: Int) {
        deleteLegacyLinks(id)
        deletePlaylistRow(id)
    }

    @Query("SELECT * FROM search_cache WHERE query = :query")
    suspend fun cached(query: String): SearchCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun cache(entry: SearchCacheEntity)

    @Query(
        "DELETE FROM search_cache WHERE query NOT IN (SELECT query FROM search_cache ORDER BY savedAt DESC LIMIT 30)"
    )
    suspend fun trimCache()

    @Transaction
    suspend fun saveCache(entry: SearchCacheEntity) {
        cache(entry)
        trimCache()
    }
}
