package com.auralis.offlineplayer.core.media

import android.media.audiofx.Equalizer
import com.auralis.offlineplayer.core.model.EqState
import kotlin.math.roundToInt

class DeviceDspController {
    private var equalizer: Equalizer? = null
    private var attachedSessionId: Int = 0

    fun attach(audioSessionId: Int, state: EqState): Boolean {
        if (audioSessionId <= 0) return false
        if (attachedSessionId != audioSessionId) {
            release()
            equalizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
            attachedSessionId = if (equalizer != null) audioSessionId else 0
        }
        apply(state)
        return equalizer != null
    }

    fun apply(state: EqState) {
        val eq = equalizer ?: return
        runCatching {
            eq.enabled = state.enabled
            if (!state.enabled) return@runCatching
            val bands = eq.numberOfBands.toInt().coerceAtMost(state.bandLevelsDb.size)
            val range = eq.bandLevelRange
            val minMb = range[0].toFloat()
            val maxMb = range[1].toFloat()
            for (band in 0 until bands) {
                val targetMb = ((state.bandLevelsDb[band] + state.preampDb) * 100f)
                    .coerceIn(minMb, maxMb)
                    .roundToInt()
                    .toShort()
                eq.setBandLevel(band.toShort(), targetMb)
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        equalizer = null
        attachedSessionId = 0
    }
}
