package com.auralis.offlineplayer.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.auralis.offlineplayer.core.storage.SecurityGuards
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks WHERE isAvailable = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeAvailableTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeFavorites(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 ORDER BY dateAddedEpochSec DESC LIMIT :limit")
    fun observeRecentlyAdded(limit: Int = 20): Flow<List<TrackEntity>>

    @Query("SELECT id FROM tracks WHERE isAvailable = 1")
    suspend fun getAvailableIds(): List<String>

    @Query("SELECT id FROM tracks WHERE isFavorite = 1")
    suspend fun getFavoriteIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tracks: List<TrackEntity>)

    @Query("UPDATE tracks SET isAvailable = 0 WHERE id IN (:missingIds)")
    suspend fun markIdsUnavailable(missingIds: List<String>)

    @Query("UPDATE tracks SET isAvailable = 0")
    suspend fun markAllUnavailable()

    @Query("UPDATE tracks SET isFavorite = :favorite WHERE id = :trackId")
    suspend fun setFavorite(trackId: String, favorite: Boolean)

    @Query("DELETE FROM tracks WHERE id = :trackId AND isAvailable = 0")
    suspend fun removeUnavailableTrack(trackId: String)

    @Transaction
    suspend fun reconcileScannedTracks(entities: List<TrackEntity>) {
        if (entities.isEmpty()) {
            markAllUnavailable()
            return
        }
        for (batch in SecurityGuards.sqlChunks(entities, maxBindArgs = 100)) {
            upsertAll(batch)
        }
        val presentSet = entities.map { it.id }.toHashSet()
        val missing = getAvailableIds().filterNot { it in presentSet }
        for (batch in SecurityGuards.sqlChunks(missing, maxBindArgs = 500)) {
            markIdsUnavailable(batch)
        }
    }
}

data class PlaylistSummaryRow(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val trackCount: Int,
)

@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT p.id, p.name, p.createdAtMs, p.updatedAtMs, COUNT(pt.trackId) AS trackCount
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON pt.playlistId = p.id
        GROUP BY p.id
        ORDER BY p.updatedAtMs DESC
        """
    )
    fun observePlaylists(): Flow<List<PlaylistSummaryRow>>

    @Query("SELECT trackId FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY orderIndex ASC")
    suspend fun getPlaylistTrackIds(playlistId: Long): List<String>

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String, updatedAtMs: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTracks(items: List<PlaylistTrackEntity>)

    @Transaction
    suspend fun replacePlaylistTracks(playlistId: Long, trackIds: List<String>, nowMs: Long) {
        clearPlaylistTracks(playlistId)
        val rows = trackIds.mapIndexed { index, trackId ->
            PlaylistTrackEntity(playlistId = playlistId, trackId = trackId, orderIndex = index)
        }
        if (rows.isNotEmpty()) {
            insertPlaylistTracks(rows)
        }
        renamePlaylistTimestamp(playlistId, nowMs)
    }

    @Query("UPDATE playlists SET updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun renamePlaylistTimestamp(playlistId: Long, updatedAtMs: Long)
}

@Dao
interface PlaybackStateDao {
    @Query("SELECT * FROM playback_state WHERE singletonId = 1")
    suspend fun getState(): PlaybackStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveState(state: PlaybackStateEntity)
}

@Dao
interface PlayHistoryDao {
    @Query("SELECT * FROM play_history ORDER BY lastPlayedAtMs DESC LIMIT :limit")
    fun observeRecentlyPlayed(limit: Int = 20): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history ORDER BY playCount DESC LIMIT :limit")
    fun observeMostPlayed(limit: Int = 20): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history WHERE trackId = :trackId")
    suspend fun getByTrackId(trackId: String): PlayHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: PlayHistoryEntity)

    @Query("DELETE FROM play_history")
    suspend fun clearAll()
}

@Dao
interface FolderRuleDao {
    @Query("SELECT * FROM folder_rules ORDER BY displayName COLLATE NOCASE ASC")
    fun observeFolderRules(): Flow<List<FolderRuleEntity>>

    @Query("SELECT * FROM folder_rules")
    suspend fun getAll(): List<FolderRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: FolderRuleEntity)

    @Query("DELETE FROM folder_rules WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)
}
