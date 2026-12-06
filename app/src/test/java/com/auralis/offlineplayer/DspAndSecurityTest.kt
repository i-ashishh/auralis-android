package com.auralis.offlineplayer

import com.auralis.offlineplayer.core.media.DspRuntimeConfig
import com.auralis.offlineplayer.core.media.PcmSampleKernel
import com.auralis.offlineplayer.core.media.TransitionEnvelope
import com.auralis.offlineplayer.core.model.TransitionMode
import com.auralis.offlineplayer.core.storage.SecurityGuards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DspAndSecurityTest {
    @Test
    fun pureBypassLeavesSamplesUntouched() {
        val (l, r) = PcmSampleKernel.processStereoFrame(0.42f, -0.31f, DspRuntimeConfig())
        assertEquals(0.42f, l, 0.0001f)
        assertEquals(-0.31f, r, 0.0001f)
    }

    @Test
    fun monoAndLimiterKeepOutputBounded() {
        val cfg = DspRuntimeConfig(preampDb = 12f, monoAudio = true, limiterEnabled = true)
        val (l, r) = PcmSampleKernel.processStereoFrame(0.9f, 0.5f, cfg)
        assertEquals(l, r, 0.0001f)
        assertTrue(l <= 1.0f && l >= -1.0f)
    }

    @Test
    fun gaplessSupersedesCrossfade() {
        val gain = TransitionEnvelope.gainForPosition(
            mode = TransitionMode.GAPLESS_PURE,
            crossfadeMs = 4000,
            positionMs = 100L,
            durationMs = 60_000L,
            repeatOne = false,
        )
        assertEquals(1.0f, gain, 0.0001f)
    }

    @Test
    fun uriGuardBlocksNonContentSchemesAndChunksLargeLists() {
        assertTrue(SecurityGuards.isAllowedContentUri("content://media/external/audio/media/1"))
        assertFalse(SecurityGuards.isAllowedContentUri("file:///etc/passwd"))
        assertFalse(SecurityGuards.isAllowedContentUri("https://example.com/a.mp3"))
        assertEquals(3, SecurityGuards.sqlChunks((1..1200).toList(), maxBindArgs = 500).size)
    }
}
