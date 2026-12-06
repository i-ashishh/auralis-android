package com.auralis.offlineplayer

import com.auralis.offlineplayer.core.metadata.MetadataFallbackResolver
import com.auralis.offlineplayer.core.metadata.RawTrackMetadata
import com.auralis.offlineplayer.core.model.SourceQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MetadataFallbackTest {
    @Test
    fun fallsBackToFilenameWithoutInventingSampleRate() {
        val resolved = MetadataFallbackResolver.resolve(
            raw = RawTrackMetadata(mimeType = "audio/mpeg"),
            fileName = "02 - Night Drive.mp3",
        )
        assertEquals("Night Drive", resolved.title)
        assertNull(resolved.sampleRateHz)
        assertNull(resolved.bitDepth)
        assertEquals(SourceQuality.LOSSY_SOURCE, resolved.sourceQuality)
    }

    @Test
    fun classifiesFlacAsLosslessSource() {
        assertEquals(
            SourceQuality.LOSSLESS_SOURCE,
            MetadataFallbackResolver.classifySourceQuality("audio/flac", "audio/flac"),
        )
    }
}
