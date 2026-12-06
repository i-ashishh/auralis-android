package com.auralis.offlineplayer.core.media

import com.auralis.offlineplayer.core.model.TransitionMode

object TransitionEnvelope {
    fun gainForPosition(
        mode: TransitionMode,
        crossfadeMs: Int,
        positionMs: Long,
        durationMs: Long,
        repeatOne: Boolean,
    ): Float {
        if (mode == TransitionMode.GAPLESS_PURE || repeatOne) return 1.0f
        val window = crossfadeMs.coerceIn(0, 8000).toLong()
        if (window <= 0L || durationMs < window * 2L) return 1.0f

        val fadeIn = (positionMs.coerceAtLeast(0L).toFloat() / window.toFloat()).coerceIn(0.05f, 1.0f)
        val remaining = (durationMs - positionMs).coerceAtLeast(0L)
        val fadeOut = (remaining.toFloat() / window.toFloat()).coerceIn(0.05f, 1.0f)
        return minOf(fadeIn, fadeOut)
    }
}
