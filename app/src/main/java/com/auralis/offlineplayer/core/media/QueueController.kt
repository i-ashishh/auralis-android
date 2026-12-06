package com.auralis.offlineplayer.core.media

import com.auralis.offlineplayer.core.model.QueueState
import com.auralis.offlineplayer.core.model.RepeatMode
import kotlin.random.Random

class QueueController(private val random: Random = Random.Default) {
    fun playCollection(trackIds: List<String>, startIndex: Int, shuffle: Boolean): QueueState {
        if (trackIds.isEmpty()) return QueueState()
        val safeIndex = startIndex.coerceIn(0, trackIds.lastIndex)
        val startId = trackIds[safeIndex]
        if (!shuffle) {
            return QueueState(
                originalOrder = trackIds,
                activeOrder = trackIds,
                currentIndex = safeIndex,
                isShuffled = false,
            )
        }
        val rest = trackIds.filterIndexed { idx, _ -> idx != safeIndex }.shuffled(random)
        return QueueState(
            originalOrder = trackIds,
            activeOrder = listOf(startId) + rest,
            currentIndex = 0,
            isShuffled = true,
        )
    }

    fun toggleShuffle(state: QueueState): QueueState {
        if (state.originalOrder.isEmpty()) return state.copy(isShuffled = !state.isShuffled)
        val currentId = state.currentTrackId
        return if (!state.isShuffled) {
            val rest = state.originalOrder.filterNot { it == currentId }.shuffled(random)
            val active = if (currentId != null) listOf(currentId) + rest else rest
            state.copy(
                activeOrder = active,
                currentIndex = if (active.isEmpty()) -1 else 0,
                isShuffled = true,
            )
        } else {
            val restoredIndex = currentId?.let { state.originalOrder.indexOf(it) } ?: 0
            state.copy(
                activeOrder = state.originalOrder,
                currentIndex = restoredIndex.coerceAtLeast(0),
                isShuffled = false,
            )
        }
    }

    fun cycleRepeat(state: QueueState): QueueState {
        val next = when (state.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        return state.copy(repeatMode = next)
    }

    fun playNext(state: QueueState, trackId: String): QueueState {
        if (state.activeOrder.isEmpty()) {
            return QueueState(
                originalOrder = listOf(trackId),
                activeOrder = listOf(trackId),
                currentIndex = 0,
                isShuffled = state.isShuffled,
                repeatMode = state.repeatMode,
            )
        }
        val insertAt = (state.currentIndex + 1).coerceIn(0, state.activeOrder.size)
        val active = state.activeOrder.toMutableList().apply { add(insertAt, trackId) }
        val original = state.originalOrder.toMutableList().apply { add(trackId) }
        return state.copy(originalOrder = original, activeOrder = active)
    }

    fun addToEnd(state: QueueState, trackId: String): QueueState {
        if (state.activeOrder.isEmpty()) return playNext(state, trackId)
        return state.copy(
            originalOrder = state.originalOrder + trackId,
            activeOrder = state.activeOrder + trackId,
        )
    }

    fun removeAt(state: QueueState, index: Int): QueueState {
        if (index !in state.activeOrder.indices) return state
        val removed = state.activeOrder[index]
        val active = state.activeOrder.toMutableList().apply { removeAt(index) }
        val original = state.originalOrder.toMutableList().apply { remove(removed) }
        val newIndex = when {
            active.isEmpty() -> -1
            index < state.currentIndex -> state.currentIndex - 1
            state.currentIndex >= active.size -> active.lastIndex
            else -> state.currentIndex
        }
        return state.copy(originalOrder = original, activeOrder = active, currentIndex = newIndex)
    }

    fun move(state: QueueState, fromIndex: Int, toIndex: Int): QueueState {
        if (fromIndex !in state.activeOrder.indices || toIndex !in state.activeOrder.indices) {
            return state
        }
        if (fromIndex == toIndex) return state
        val active = state.activeOrder.toMutableList()
        val item = active.removeAt(fromIndex)
        active.add(toIndex, item)
        val newCurrent = when (state.currentIndex) {
            fromIndex -> toIndex
            in (fromIndex + 1)..toIndex -> state.currentIndex - 1
            in toIndex until fromIndex -> state.currentIndex + 1
            else -> state.currentIndex
        }
        val updatedOriginal = if (state.isShuffled) state.originalOrder else active
        return state.copy(originalOrder = updatedOriginal, activeOrder = active, currentIndex = newCurrent)
    }

    fun nextIndex(state: QueueState): Int? {
        if (state.activeOrder.isEmpty()) return null
        if (state.repeatMode == RepeatMode.ONE) return state.currentIndex.coerceAtLeast(0)
        val candidate = state.currentIndex + 1
        return when {
            candidate in state.activeOrder.indices -> candidate
            state.repeatMode == RepeatMode.ALL -> 0
            else -> null
        }
    }
}
