
package com.auralis.offlineplayer.feature.playlists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.auralis.offlineplayer.core.designsystem.GlassCard
import com.auralis.offlineplayer.core.designsystem.GlassDialog
import com.auralis.offlineplayer.core.designsystem.GlassIconButton
import com.auralis.offlineplayer.core.designsystem.LocalGlassTokens
import com.auralis.offlineplayer.core.model.Playlist

@Composable
fun PlaylistsScreen(
    playlists: List<Playlist>,
    onCreatePlaylist: (String) -> Unit,
    onSaveQueueAsPlaylist: (String) -> Unit,
    onPlayPlaylist: (Long) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
) {
    val tokens = LocalGlassTokens.current
    var newName by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<Playlist?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Playlists",
            style = MaterialTheme.typography.headlineMedium,
            color = tokens.textPrimary,
            modifier = Modifier.padding(top = 12.dp),
        )

        OutlinedTextField(
            value = newName,
            onValueChange = { newName = it.take(80) },
            label = { Text("New playlist name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val clean = newName.trim()
                    if (clean.isNotEmpty()) {
                        onCreatePlaylist(clean)
                        newName = ""
                    }
                },
            ) {
                Text("Create")
            }

            OutlinedButton(
                onClick = {
                    val clean = newName.trim().ifEmpty { "Saved queue" }
                    onSaveQueueAsPlaylist(clean)
                    newName = ""
                },
            ) {
                Text("Save queue")
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(playlists, key = { it.id }) { playlist ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onPlayPlaylist(playlist.id) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                playlist.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary,
                            )
                            Text(
                                "${playlist.trackCount} tracks",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textSecondary,
                            )
                        }

                        GlassIconButton(
                            icon = Icons.Rounded.Delete,
                            contentDescription = "Delete playlist",
                            onClick = { pendingDelete = playlist },
                            tint = tokens.textSecondary,
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        GlassDialog(
            title = "Delete playlist?",
            onDismiss = { pendingDelete = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlaylist(target.id)
                        pendingDelete = null
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            },
        ) {
            Text("Deletes \"${target.name}\" only. Your audio files stay untouched.")
        }
    }
}
