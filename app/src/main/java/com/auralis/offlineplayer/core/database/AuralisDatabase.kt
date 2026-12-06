package com.auralis.offlineplayer.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        PlaybackStateEntity::class,
        PlayHistoryEntity::class,
        FolderRuleEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AuralisDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun playbackStateDao(): PlaybackStateDao
    abstract fun playHistoryDao(): PlayHistoryDao
    abstract fun folderRuleDao(): FolderRuleDao

    companion object {
        // Future schema changes must register explicit Migration(from, to) instances;
        // destructive migration is intentionally omitted to protect playlists and history.
        fun build(context: Context): AuralisDatabase = Room.databaseBuilder(
            context.applicationContext,
            AuralisDatabase::class.java,
            "auralis_library.db",
        ).build()
    }
}
