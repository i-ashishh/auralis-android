package com.auralis.offlineplayer.core.media

import com.auralis.offlineplayer.core.model.SleepTimerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SleepTimerController {
    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    fun startMinutes(minutes: Int, fadeOut: Boolean = true) {
        val safeMinutes = minutes.coerceIn(1, 480)
        _state.value = SleepTimerState(
            remainingMs = safeMinutes * 60_000L,
            stopAtEndOfTrack = false,
            fadeOutEnabled = fadeOut,
        )
    }

    fun stopAfterCurrentTrack() {
        _state.value = SleepTimerState(
            remainingMs = 0L,
            stopAtEndOfTrack = true,
            fadeOutEnabled = false,
        )
    }

    fun extendMinutes(extraMinutes: Int) {
        val cur = _state.value
        val added = extraMinutes.coerceIn(1, 120) * 60_000L
        _state.value = cur.copy(
            remainingMs = (cur.remainingMs + added).coerceAtMost(480 * 60_000L),
            stopAtEndOfTrack = false,
        )
    }

    fun cancel() {
        _state.value = SleepTimerState()
    }

    fun tick(elapsedMs: Long): Boolean {
        val cur = _state.value
        if (cur.remainingMs <= 0L) return false
        val next = (cur.remainingMs - elapsedMs.coerceAtLeast(0L)).coerceAtLeast(0L)
        _state.value = cur.copy(remainingMs = next)
        return next == 0L
    }

    fun volumeScale(): Float {
        val cur = _state.value
        if (!cur.fadeOutEnabled || cur.remainingMs <= 0L || cur.remainingMs > 15_000L) return 1.0f
        return (cur.remainingMs / 15_000f).coerceIn(0.05f, 1.0f)
    }
}
