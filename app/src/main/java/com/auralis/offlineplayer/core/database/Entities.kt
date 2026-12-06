package com.auralis.offlineplayer.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.auralis.offlineplayer.core.model.SourceQuality
import com.auralis.offlineplayer.core.model.Track

@Entity(
    tableName = "tracks",
    indices = [
        Index(value = ["title"]),
        Index(value = ["artist"]),
        Index(value = ["album"]),
        Index(value = ["folderKey"]),
        Index(value = ["dateAddedEpochSec"]),
    ],
)
data class TrackEntity(
    @PrimaryKey val id: String,
    val contentUri: String,
    val title: String,
    val artist: String?,
    val album: String?,
    val albumArtist: String?,
    val trackNumber: Int?,
    val discNumber: Int?,
    val genre: String?,
    val composer: String?,
    val year: Int?,
    val durationMs: Long,
    val sizeBytes: Long,
    val mimeType: String?,
    val codec: String?,
    val bitrateKbps: Int?,
    val sampleRateHz: Int?,
    val bitDepth: Int?,
    val channelCount: Int?,
    val sourceQuality: String,
    val folderName: String,
    val folderKey: String,
    val fileName: String,
    val dateAddedEpochSec: Long,
    val isFavorite: Boolean,
    val isAvailable: Boolean,
) {
    fun toDomain(): Track = Track(
        id = id,
        contentUri = contentUri,
        title = title,
        artist = artist,
        album = album,
        albumArtist = albumArtist,
        trackNumber = trackNumber,
        discNumber = discNumber,
        genre = genre,
        composer = composer,
        year = year,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        mimeType = mimeType,
        codec = codec,
        bitrateKbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        channelCount = channelCount,
        sourceQuality = runCatching { SourceQuality.valueOf(sourceQuality) }
            .getOrDefault(SourceQuality.UNKNOWN),
        folderName = folderName,
        folderKey = folderKey,
        fileName = fileName,
        dateAddedEpochSec = dateAddedEpochSec,
        isFavorite = isFavorite,
        isAvailable = isAvailable,
    )

    companion object {
        fun fromDomain(track: Track): TrackEntity = TrackEntity(
            id = track.id,
            contentUri = track.contentUri,
            title = track.title,
            artist = track.artist,
            album = track.album,
            albumArtist = track.albumArtist,
            trackNumber = track.trackNumber,
            discNumber = track.discNumber,
            genre = track.genre,
            composer = track.composer,
            year = track.year,
            durationMs = track.durationMs,
            sizeBytes = track.sizeBytes,
            mimeType = track.mimeType,
            codec = track.codec,
            bitrateKbps = track.bitrateKbps,
            sampleRateHz = track.sampleRateHz,
            bitDepth = track.bitDepth,
            channelCount = track.channelCount,
            sourceQuality = track.sourceQuality.name,
            folderName = track.folderName,
            folderKey = track.folderKey,
            fileName = track.fileName,
            dateAddedEpochSec = track.dateAddedEpochSec,
            isFavorite = track.isFavorite,
            isAvailable = track.isAvailable,
        )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "orderIndex"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["trackId"])],
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: String,
    val orderIndex: Int,
)

@Entity(tableName = "playback_state")
data class PlaybackStateEntity(
    @PrimaryKey val singletonId: Int = 1,
    val currentTrackId: String?,
    val positionMs: Long,
    val originalOrderSerialized: String,
    val activeOrderSerialized: String,
    val currentIndex: Int,
    val isShuffled: Boolean,
    val repeatMode: String,
    val updatedAtMs: Long,
)

@Entity(tableName = "play_history")
data class PlayHistoryEntity(
    @PrimaryKey val trackId: String,
    val playCount: Int,
    val lastPlayedAtMs: Long,
    val totalListenedMs: Long,
)

@Entity(tableName = "folder_rules")
data class FolderRuleEntity(
    @PrimaryKey val uri: String,
    val displayName: String,
    val isExcluded: Boolean,
)
