package com.auralis.offlineplayer.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.auralis.offlineplayer.core.designsystem.AudioInfoChip
import com.auralis.offlineplayer.core.designsystem.GlassCard
import com.auralis.offlineplayer.core.designsystem.LocalGlassTokens
import com.auralis.offlineplayer.core.designsystem.formatDuration
import com.auralis.offlineplayer.core.model.ScanProgress
import com.auralis.offlineplayer.core.model.Track

@Composable
fun HomeScreen(
    tracks: List<Track>,
    recentlyAdded: List<Track>,
    favorites: List<Track>,
    scanProgress: ScanProgress,
    hasAudioPermission: Boolean,
    onPlayFromList: (List<Track>, Int) -> Unit,
    onRequestAudioPermission: () -> Unit,
    onPickFolder: () -> Unit,
    onRescan: () -> Unit,
) {
    val tokens = LocalGlassTokens.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Auralis", style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
                    Text("${tracks.size} local tracks", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                }
                AudioInfoChip(label = if (scanProgress.isScanning) "Scanning..." else "Offline")
            }
        }

        if (!hasAudioPermission && tracks.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("No audio access yet", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                        Text(
                            "Grant audio access or pick a folder to build your local library.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onRequestAudioPermission) { Text("Grant access") }
                            OutlinedButton(onClick = onPickFolder) { Text("Choose folder") }
                        }
                    }
                }
            }
        } else if (tracks.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("No local tracks found", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                        Text(
                            "Supported local formats depend on your device decoders (typically MP3, FLAC, WAV, AAC/M4A, Ogg Vorbis, Opus).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onPickFolder) { Text("Choose folder") }
                            OutlinedButton(onClick = onRescan) { Text("Rescan") }
                        }
                    }
                }
            }
        } else {
            item {
                Text("Recently added", style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
            }
            items(recentlyAdded.take(8), key = { "recent_${it.id}" }) { track ->
                val idx = recentlyAdded.indexOf(track).coerceAtLeast(0)
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onPlayFromList(recentlyAdded, idx) },
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, color = tokens.textPrimary, style = MaterialTheme.typography.titleMedium)
                            Text(
                                listOfNotNull(track.artist, track.album).joinToString(" - ").ifEmpty { track.fileName },
                                color = tokens.textSecondary,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        Text(formatDuration(track.durationMs), color = tokens.textSecondary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (favorites.isNotEmpty()) {
                item {
                    Text("Favorites", style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                }
                items(favorites.take(6), key = { "fav_${it.id}" }) { track ->
                    val idx = favorites.indexOf(track).coerceAtLeast(0)
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onPlayFromList(favorites, idx) },
                    ) {
                        Text(track.title, color = tokens.textPrimary, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}
