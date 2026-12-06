package com.auralis.offlineplayer.app

import android.content.Context
import com.auralis.offlineplayer.core.database.AuralisDatabase
import com.auralis.offlineplayer.core.datastore.UserPreferencesRepository
import com.auralis.offlineplayer.core.media.AudioPathInspector
import com.auralis.offlineplayer.core.media.PlaybackConnection
import com.auralis.offlineplayer.core.metadata.ArtworkCache
import com.auralis.offlineplayer.core.metadata.LocalLyricsLoader
import com.auralis.offlineplayer.core.metadata.MetadataExtractor
import com.auralis.offlineplayer.core.storage.AudioScanner

class AppContainer(context: Context) {
    val database = AuralisDatabase.build(context)
    val preferences = UserPreferencesRepository(context)
    val metadataExtractor = MetadataExtractor(context)
    val artworkCache = ArtworkCache(context)
    val lyricsLoader = LocalLyricsLoader(context)
    val audioPathInspector = AudioPathInspector(context)
    val scanner = AudioScanner(
        context = context,
        trackDao = database.trackDao(),
        folderRuleDao = database.folderRuleDao(),
        metadataExtractor = metadataExtractor,
    )
    val playback = PlaybackConnection(
        context = context,
        playbackStateDao = database.playbackStateDao(),
        playHistoryDao = database.playHistoryDao(),
    )
}
