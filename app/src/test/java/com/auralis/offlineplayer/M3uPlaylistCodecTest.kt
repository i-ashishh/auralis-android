package com.auralis.offlineplayer

import com.auralis.offlineplayer.core.model.SourceQuality
import com.auralis.offlineplayer.core.model.Track
import com.auralis.offlineplayer.core.storage.M3uPlaylistCodec
import org.junit.Assert.assertEquals
import org.junit.Test

class M3uPlaylistCodecTest {
    @Test
    fun ignoresTraversalAndRemoteUrlsOnImport() {
        val track = Track(
            id = "ms:1",
            contentUri = "content://media/external/audio/media/1",
            title = "Echo",
            artist = "Artist",
            album = null,
            albumArtist = null,
            trackNumber = null,
            discNumber = null,
            genre = null,
            composer = null,
            year = null,
            durationMs = 120_000L,
            sizeBytes = 1024L,
            mimeType = "audio/flac",
            codec = "audio/flac",
            bitrateKbps = null,
            sampleRateHz = 44100,
            bitDepth = 16,
            channelCount = 2,
            sourceQuality = SourceQuality.LOSSLESS_SOURCE,
            folderName = "Music",
            folderKey = "Music",
            fileName = "echo.flac",
            dateAddedEpochSec = 1L,
        )
        val matched = M3uPlaylistCodec.matchImportedEntries(
            "#EXTM3U\nhttps://example.com/a.mp3\n../secret/echo.flac\nMusic/echo.flac\n",
            listOf(track),
        )
        assertEquals(listOf("ms:1"), matched)
    }
}
