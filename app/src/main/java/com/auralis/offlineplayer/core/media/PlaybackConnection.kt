package com.auralis.offlineplayer.core.media

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.auralis.offlineplayer.core.database.PlayHistoryDao
import com.auralis.offlineplayer.core.database.PlayHistoryEntity
import com.auralis.offlineplayer.core.database.PlaybackStateDao
import com.auralis.offlineplayer.core.database.PlaybackStateEntity
import com.auralis.offlineplayer.core.model.QueueState
import com.auralis.offlineplayer.core.model.RepeatMode
import com.auralis.offlineplayer.core.model.Track
import com.auralis.offlineplayer.core.model.TransitionMode
import com.auralis.offlineplayer.core.storage.SecurityGuards
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch

data class PlaybackSnapshot(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null,
    val queue: QueueState = QueueState(),
)

class PlaybackConnection(
    private val context: Context,
    private val playbackStateDao: PlaybackStateDao,
    private val playHistoryDao: PlayHistoryDao,
    private val queueController: QueueController = QueueController(),
    val sleepTimer: SleepTimerController = SleepTimerController(),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private var trackLookup: Map<String, Track> = emptyMap()

    @Volatile
    private var transitionMode: TransitionMode = TransitionMode.GAPLESS_PURE

    @Volatile
    private var crossfadeMs: Int = 2500

    private val _snapshot = MutableStateFlow(PlaybackSnapshot())
    val snapshot: StateFlow<PlaybackSnapshot> = _snapshot.asStateFlow()

    fun updateTrackCatalog(tracks: List<Track>) {
        trackLookup = tracks.associateBy { it.id }
    }

    fun updateTransitionSettings(mode: TransitionMode, fadeMs: Int) {
        transitionMode = mode
        crossfadeMs = fadeMs.coerceIn(0, 8000)
    }

    suspend fun connect() {
        if (controller != null) return
        val token = SessionToken(context, ComponentName(context, AuralisPlaybackService::class.java))
        val built = runCatching {
            MediaController.Builder(context, token).buildAsync().await()
        }.getOrNull() ?: return

        controller = built
        built.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _snapshot.value = _snapshot.value.copy(isPlaying = isPlaying, errorMessage = null)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    _snapshot.value = _snapshot.value.copy(
                        isBuffering = playbackState == Player.STATE_BUFFERING,
                        durationMs = built.duration.coerceAtLeast(0L),
                    )
                    if (playbackState == Player.STATE_ENDED && sleepTimer.state.value.stopAtEndOfTrack) {
                        built.pause()
                        sleepTimer.cancel()
                    }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    val mediaId = mediaItem?.mediaId ?: return
                    val queue = _snapshot.value.queue
                    val idx = queue.activeOrder.indexOf(mediaId)
                    if (idx >= 0) {
                        _snapshot.value = _snapshot.value.copy(queue = queue.copy(currentIndex = idx))
                        recordPlay(mediaId)
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    _snapshot.value = _snapshot.value.copy(
                        errorMessage = "Could not decode this audio file on this device.",
                    )
                }
            },
        )

        restoreState()
        startTicker()
    }

    fun playTracks(tracks: List<Track>, startIndex: Int, shuffle: Boolean = _snapshot.value.queue.isShuffled) {
        if (tracks.isEmpty()) return
        val nextQueue = queueController.playCollection(tracks.map { it.id }, startIndex, shuffle)
        applyQueueToPlayer(nextQueue, startPositionMs = 0L, autoPlay = true)
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
        persistDebounced()
    }

    fun seekTo(positionMs: Long) {
        val safe = positionMs.coerceAtLeast(0L)
        controller?.seekTo(safe)
        _snapshot.value = _snapshot.value.copy(positionMs = safe)
        persistDebounced()
    }

    fun next() {
        controller?.seekToNextMediaItem()
    }

    fun previous() {
        controller?.seekToPreviousMediaItem()
    }

    fun toggleShuffle() {
        val next = queueController.toggleShuffle(_snapshot.value.queue)
        applyQueueToPlayer(next, startPositionMs = _snapshot.value.positionMs, autoPlay = _snapshot.value.isPlaying)
    }

    fun cycleRepeat() {
        val next = queueController.cycleRepeat(_snapshot.value.queue)
        _snapshot.value = _snapshot.value.copy(queue = next)
        controller?.repeatMode = when (next.repeatMode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
        persistDebounced()
    }

    fun playNext(trackId: String) {
        val next = queueController.playNext(_snapshot.value.queue, trackId)
        applyQueueToPlayer(next, startPositionMs = _snapshot.value.positionMs, autoPlay = _snapshot.value.isPlaying)
    }

    fun addToEnd(trackId: String) {
        val next = queueController.addToEnd(_snapshot.value.queue, trackId)
        applyQueueToPlayer(next, startPositionMs = _snapshot.value.positionMs, autoPlay = _snapshot.value.isPlaying)
    }

    fun removeQueueIndex(index: Int) {
        val next = queueController.removeAt(_snapshot.value.queue, index)
        applyQueueToPlayer(next, startPositionMs = 0L, autoPlay = _snapshot.value.isPlaying)
    }

    fun moveQueueItem(from: Int, to: Int) {
        val next = queueController.move(_snapshot.value.queue, from, to)
        applyQueueToPlayer(next, startPositionMs = _snapshot.value.positionMs, autoPlay = _snapshot.value.isPlaying)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        controller?.playbackParameters = PlaybackParameters(clamped, 1.0f)
    }

    private fun applyQueueToPlayer(queue: QueueState, startPositionMs: Long, autoPlay: Boolean) {
        _snapshot.value = _snapshot.value.copy(queue = queue, errorMessage = null)
        val c = controller ?: return
        val items = queue.activeOrder.mapNotNull { id ->
            val t = trackLookup[id] ?: return@mapNotNull null
            val safeUri = SecurityGuards.parseAllowedContentUri(t.contentUri) ?: return@mapNotNull null
            MediaItem.Builder()
                .setMediaId(t.id)
                .setUri(safeUri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(t.title)
                        .setArtist(t.artist)
                        .setAlbumTitle(t.album)
                        .build(),
                )
                .build()
        }
        if (items.isEmpty()) {
            c.clearMediaItems()
            persistDebounced()
            return
        }
        val idx = queue.currentIndex.coerceIn(0, items.lastIndex)
        c.setMediaItems(items, idx, startPositionMs)
        c.prepare()
        if (autoPlay) c.play()
        persistDebounced()
    }

    private fun startTicker() {
        scope.launch {
            var ticks = 0
            while (true) {
                delay(250L)
                val c = controller ?: continue
                if (c.isPlaying) {
                    val pos = c.currentPosition.coerceAtLeast(0L)
                    val dur = c.duration.coerceAtLeast(0L)
                    _snapshot.value = _snapshot.value.copy(positionMs = pos, durationMs = dur)
                    if (sleepTimer.tick(250L)) {
                        c.pause()
                    }
                    val envGain = TransitionEnvelope.gainForPosition(
                        mode = transitionMode,
                        crossfadeMs = crossfadeMs,
                        positionMs = pos,
                        durationMs = dur,
                        repeatOne = _snapshot.value.queue.repeatMode == RepeatMode.ONE,
                    )
                    c.volume = (sleepTimer.volumeScale() * envGain).coerceIn(0.05f, 1.0f)
                    ticks++
                    if (ticks % 20 == 0) persistDebounced()
                }
            }
        }
    }

    private fun recordPlay(trackId: String) {
        scope.launch(Dispatchers.IO) {
            val prev = playHistoryDao.getByTrackId(trackId)
            playHistoryDao.upsert(
                PlayHistoryEntity(
                    trackId = trackId,
                    playCount = (prev?.playCount ?: 0) + 1,
                    lastPlayedAtMs = System.currentTimeMillis(),
                    totalListenedMs = prev?.totalListenedMs ?: 0L,
                ),
            )
        }
    }

    private fun persistDebounced() {
        val snap = _snapshot.value
        scope.launch(Dispatchers.IO) {
            playbackStateDao.saveState(
                PlaybackStateEntity(
                    currentTrackId = snap.queue.currentTrackId,
                    positionMs = snap.positionMs,
                    originalOrderSerialized = snap.queue.originalOrder.joinToString("\n"),
                    activeOrderSerialized = snap.queue.activeOrder.joinToString("\n"),
                    currentIndex = snap.queue.currentIndex,
                    isShuffled = snap.queue.isShuffled,
                    repeatMode = snap.queue.repeatMode.name,
                    updatedAtMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    private suspend fun restoreState() {
        val saved = playbackStateDao.getState() ?: return
        val original = saved.originalOrderSerialized.split("\n").filter { it.isNotEmpty() }
        val active = saved.activeOrderSerialized.split("\n").filter { it.isNotEmpty() }
        val restoredQueue = QueueState(
            originalOrder = original,
            activeOrder = active,
            currentIndex = saved.currentIndex,
            isShuffled = saved.isShuffled,
            repeatMode = runCatching { RepeatMode.valueOf(saved.repeatMode) }
                .getOrDefault(RepeatMode.OFF),
        )
        applyQueueToPlayer(restoredQueue, startPositionMs = saved.positionMs, autoPlay = false)
    }
}
