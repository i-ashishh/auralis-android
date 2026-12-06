package com.auralis.offlineplayer.feature.nowplaying

import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.auralis.offlineplayer.core.designsystem.AlbumArtworkSurface
import com.auralis.offlineplayer.core.designsystem.AudioInfoChip
import com.auralis.offlineplayer.core.designsystem.GlassCard
import com.auralis.offlineplayer.core.designsystem.GlassIconButton
import com.auralis.offlineplayer.core.designsystem.GlassSlider
import com.auralis.offlineplayer.core.designsystem.LocalGlassTokens
import com.auralis.offlineplayer.core.designsystem.formatDuration
import com.auralis.offlineplayer.core.media.PlaybackSnapshot
import com.auralis.offlineplayer.core.metadata.LrcParser
import com.auralis.offlineplayer.core.model.AudioTechInfo
import com.auralis.offlineplayer.core.model.LyricLine
import com.auralis.offlineplayer.core.model.RepeatMode
import com.auralis.offlineplayer.core.model.SleepTimerState
import com.auralis.offlineplayer.core.model.SourceQuality
import com.auralis.offlineplayer.core.model.Track

@Composable
fun NowPlayingScreen(
    track: Track,
    artwork: Bitmap?,
    lyrics: List<LyricLine>,
    snapshot: PlaybackSnapshot,
    techInfo: AudioTechInfo,
    sleepTimer: SleepTimerState,
    trackById: Map<String, Track>,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveQueue: (Int, Int) -> Unit,
    onRemoveQueue: (Int) -> Unit,
    onStartSleepMinutes: (Int) -> Unit,
    onStopAfterTrack: () -> Unit,
    onCancelSleep: () -> Unit,
) {
    val tokens = LocalGlassTokens.current
    var showAudioInfo by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            GlassIconButton(Icons.Rounded.Close, "Close Now Playing", onClose)
            AudioInfoChip(
                label = when (techInfo.sourceQuality) {
                    SourceQuality.LOSSLESS_SOURCE -> "Lossless source"
                    SourceQuality.LOSSY_SOURCE -> "Lossy source"
                    SourceQuality.UNKNOWN -> "Format unverified"
                },
            )
            GlassIconButton(
                icon = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorite",
                onClick = onToggleFavorite,
                tint = if (track.isFavorite) tokens.accent else tokens.textSecondary,
            )
        }

        Spacer(Modifier.height(16.dp))
        AlbumArtworkSurface(bitmap = artwork, monogramSeed = track.title, size = 250.dp)
        Spacer(Modifier.height(18.dp))

        Text(track.title, style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
        Text(
            listOfNotNull(track.artist, track.album).joinToString(" · ").ifEmpty { track.fileName },
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textSecondary,
        )

        snapshot.errorMessage?.let { err ->
            Spacer(Modifier.height(8.dp))
            Text(err, color = tokens.error, style = MaterialTheme.typography.labelMedium)
        }

        val duration = snapshot.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(1L)
        GlassSlider(
            value = snapshot.positionMs.toFloat(),
            valueRange = 0f..duration.toFloat(),
            onValueChange = { onSeek(it.toLong()) },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(snapshot.positionMs), color = tokens.textSecondary, style = MaterialTheme.typography.labelMedium)
            Text(formatDuration(duration), color = tokens.textSecondary, style = MaterialTheme.typography.labelMedium)
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(
                icon = Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                onClick = onToggleShuffle,
                tint = if (snapshot.queue.isShuffled) tokens.accent else tokens.textSecondary,
            )
            GlassIconButton(Icons.Rounded.SkipPrevious, "Previous", onPrevious)
            GlassIconButton(
                icon = if (snapshot.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (snapshot.isPlaying) "Pause" else "Play",
                onClick = onTogglePlayPause,
                tint = tokens.accent,
            )
            GlassIconButton(Icons.Rounded.SkipNext, "Next", onNext)
            GlassIconButton(
                icon = if (snapshot.queue.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = "Repeat",
                onClick = onCycleRepeat,
                tint = if (snapshot.queue.repeatMode != RepeatMode.OFF) tokens.accent else tokens.textSecondary,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showAudioInfo = !showAudioInfo }) {
                Text(if (showAudioInfo) "Hide info" else "Audio info")
            }
            OutlinedButton(onClick = { showLyrics = !showLyrics }) {
                Text(if (showLyrics) "Hide lyrics" else "Lyrics")
            }
            OutlinedButton(onClick = { if (sleepTimer.isActive) onCancelSleep() else onStartSleepMinutes(30) }) {
                Text(if (sleepTimer.isActive) "Cancel 30m" else "Sleep 30m")
            }
        }

        if (showLyrics) {
            Spacer(Modifier.height(12.dp))
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                if (lyrics.isEmpty()) {
                    Text(
                        "No embedded lyrics or local .lrc file found for this track.",
                        color = tokens.textSecondary,
                    )
                } else {
                    val activeIdx = LrcParser.activeLineIndex(lyrics, snapshot.positionMs)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        lyrics.forEachIndexed { idx, line ->
                            Text(
                                text = line.text,
                                color = if (idx == activeIdx) tokens.accent else tokens.textSecondary,
                                style = if (idx == activeIdx) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = line.timestampMs != null) {
                                        line.timestampMs?.let(onSeek)
                                    },
                            )
                        }
                    }
                }
            }
        }

        if (showAudioInfo) {
            Spacer(Modifier.height(12.dp))
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Codec: ${techInfo.containerOrCodec}", color = tokens.textPrimary)
                    Text("Sample rate: ${techInfo.sampleRateHz?.let { "$it Hz" } ?: "Unknown"}", color = tokens.textSecondary)
                    Text("Bit depth: ${techInfo.bitDepth?.let { "$it-bit" } ?: "Unknown"}", color = tokens.textSecondary)
                    Text("Channels: ${techInfo.channelCount ?: "Unknown"}", color = tokens.textSecondary)
                    Text("Bitrate: ${techInfo.bitrateKbps?.let { "$it kbps" } ?: "Unknown"}", color = tokens.textSecondary)
                    Text("Route: ${techInfo.route.label} (${techInfo.route.routeType})", color = tokens.textPrimary)
                    Text("DSP active: ${if (techInfo.dspActive) "Yes" else "No (bypass)"}", color = tokens.textSecondary)
                    Text(
                        "Direct/bit-perfect path: Not available on this device / route",
                        color = tokens.warning,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(techInfo.route.honestyNote, color = tokens.textSecondary, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        OutlinedButton(onClick = onStopAfterTrack) {
            Text("Stop after current track")
        }

        Spacer(Modifier.height(16.dp))
        Text(
            "Queue (${snapshot.queue.activeOrder.size})",
            style = MaterialTheme.typography.titleLarge,
            color = tokens.textPrimary,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        snapshot.queue.activeOrder.forEachIndexed { index, id ->
            val item = trackById[id] ?: return@forEachIndexed
            GlassCard(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (index == snapshot.queue.currentIndex) "• ${item.title}" else item.title,
                        color = if (index == snapshot.queue.currentIndex) tokens.accent else tokens.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Row {
                        GlassIconButton(Icons.Rounded.ArrowUpward, "Move up", { onMoveQueue(index, index - 1) })
                        GlassIconButton(Icons.Rounded.ArrowDownward, "Move down", { onMoveQueue(index, index + 1) })
                        GlassIconButton(Icons.Rounded.Close, "Remove", { onRemoveQueue(index) })
                    }
                }
            }
        }
    }
}
