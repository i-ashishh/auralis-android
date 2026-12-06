package com.auralis.offlineplayer.core.model

enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

enum class TransitionMode {
    GAPLESS_PURE,
    CROSSFADE,
}

enum class SourceQuality {
    LOSSLESS_SOURCE,
    LOSSY_SOURCE,
    UNKNOWN,
}

enum class ThemeMode {
    DARK,
    LIGHT,
    AMOLED,
}

enum class AccentPalette(val label: String) {
    SEA_GLASS("Sea-Glass Cyan"),
    ICE_BLUE("Muted Ice Blue"),
    SAGE_MIST("Sage Mist"),
}

enum class LibraryTab(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    GENRES("Genres"),
    FOLDERS("Folders"),
}

enum class ReplayGainMode(val label: String) {
    OFF("Off"),
    TRACK("Track"),
    ALBUM("Album"),
}

data class Track(
    val id: String,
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
    val sourceQuality: SourceQuality,
    val folderName: String,
    val folderKey: String,
    val fileName: String,
    val dateAddedEpochSec: Long,
    val isFavorite: Boolean = false,
    val isAvailable: Boolean = true,
    val replayGainTrackDb: Float? = null,
    val replayGainAlbumDb: Float? = null,
)

data class Playlist(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val trackCount: Int,
)

data class FolderRule(
    val uri: String,
    val displayName: String,
    val isExcluded: Boolean,
    val isAccessible: Boolean = true,
)

data class QueueState(
    val originalOrder: List<String> = emptyList(),
    val activeOrder: List<String> = emptyList(),
    val currentIndex: Int = -1,
    val isShuffled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
) {
    val currentTrackId: String?
        get() = activeOrder.getOrNull(currentIndex)
}

data class AudioRouteInfo(
    val label: String,
    val routeType: String,
    val exclusivePathVerified: Boolean = false,
    val honestyNote: String,
)

data class AudioTechInfo(
    val containerOrCodec: String,
    val sampleRateHz: Int?,
    val bitDepth: Int?,
    val channelCount: Int?,
    val bitrateKbps: Int?,
    val durationMs: Long,
    val sizeBytes: Long,
    val sourceQuality: SourceQuality,
    val route: AudioRouteInfo,
    val dspActive: Boolean,
)

data class LyricLine(
    val timestampMs: Long?,
    val text: String,
)

data class SleepTimerState(
    val remainingMs: Long = 0L,
    val stopAtEndOfTrack: Boolean = false,
    val fadeOutEnabled: Boolean = true,
) {
    val isActive: Boolean
        get() = remainingMs > 0L || stopAtEndOfTrack
}

data class ScanProgress(
    val isScanning: Boolean = false,
    val scannedCount: Int = 0,
    val skippedCount: Int = 0,
    val message: String? = null,
)

data class EqState(
    val enabled: Boolean = false,
    val supportedOnSession: Boolean = false,
    val preampDb: Float = 0f,
    val bandLevelsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val bandCenterHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val balance: Float = 0f,
    val monoAudio: Boolean = false,
    val replayGainMode: ReplayGainMode = ReplayGainMode.OFF,
    val replayGainPreampDb: Float = 0f,
    val limiterEnabled: Boolean = true,
) {
    val isAnyDspActive: Boolean
        get() = enabled ||
            preampDb != 0f ||
            monoAudio ||
            balance != 0f ||
            replayGainMode != ReplayGainMode.OFF
}
