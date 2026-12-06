package com.auralis.offlineplayer.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auralis.offlineplayer.core.designsystem.GlassCard
import com.auralis.offlineplayer.core.designsystem.GlassIconButton
import com.auralis.offlineplayer.core.designsystem.LocalGlassTokens
import com.auralis.offlineplayer.core.designsystem.formatDuration
import com.auralis.offlineplayer.core.model.LibraryTab
import com.auralis.offlineplayer.core.model.Track

@Composable
fun LibraryScreen(
    tracks: List<Track>,
    onPlayFromList: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
) {
    val tokens = LocalGlassTokens.current
    var activeTab by remember { mutableStateOf(LibraryTab.SONGS) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(
            "Library",
            style = MaterialTheme.typography.headlineMedium,
            color = tokens.textPrimary,
            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LibraryTab.entries) { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    label = { Text(tab.label) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (activeTab) {
                LibraryTab.SONGS -> {
                    itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                        TrackRowCard(
                            track = track,
                            onClick = { onPlayFromList(tracks, index) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onAddToQueue = { onAddToQueue(track) },
                        )
                    }
                }

                LibraryTab.ALBUMS -> {
                    val grouped = tracks.groupBy { it.album ?: "Unknown album" }.entries.toList()
                    items(grouped, key = { "album_${it.key}" }) { (album, itemsInAlbum) ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onPlayFromList(itemsInAlbum, 0) },
                        ) {
                            Column {
                                Text(album, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                Text(
                                    "${itemsInAlbum.size} tracks",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary,
                                )
                            }
                        }
                    }
                }

                LibraryTab.ARTISTS -> {
                    val grouped = tracks.groupBy { it.artist ?: "Unknown artist" }.entries.toList()
                    items(grouped, key = { "artist_${it.key}" }) { (artist, itemsByArtist) ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onPlayFromList(itemsByArtist, 0) },
                        ) {
                            Column {
                                Text(artist, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                Text(
                                    "${itemsByArtist.size} tracks",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary,
                                )
                            }
                        }
                    }
                }

                LibraryTab.GENRES -> {
                    val grouped = tracks.groupBy { it.genre ?: "Unspecified genre" }.entries.toList()
                    items(grouped, key = { "genre_${it.key}" }) { (genre, itemsInGenre) ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onPlayFromList(itemsInGenre, 0) },
                        ) {
                            Column {
                                Text(genre, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                Text(
                                    "${itemsInGenre.size} tracks",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary,
                                )
                            }
                        }
                    }
                }

                LibraryTab.FOLDERS -> {
                    val grouped = tracks.groupBy { it.folderKey }.entries.toList()
                    items(grouped, key = { "folder_${it.key}" }) { (_, itemsInFolder) ->
                        val label = itemsInFolder.firstOrNull()?.folderName ?: "Folder"
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onPlayFromList(itemsInFolder, 0) },
                        ) {
                            Column {
                                Text(label, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                Text(
                                    "${itemsInFolder.size} tracks",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRowCard(
    track: Track,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToQueue: () -> Unit,
) {
    val tokens = LocalGlassTokens.current
    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    track.title,
                    color = tokens.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(track.artist, formatDuration(track.durationMs)).joinToString(" · "),
                    color = tokens.textSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            GlassIconButton(
                icon = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (track.isFavorite) "Remove favorite" else "Add favorite",
                onClick = onToggleFavorite,
                tint = if (track.isFavorite) tokens.accent else tokens.textSecondary,
            )
            GlassIconButton(
                icon = Icons.Rounded.QueueMusic,
                contentDescription = "Add to queue",
                onClick = onAddToQueue,
                tint = tokens.textSecondary,
            )
        }
    }
}
