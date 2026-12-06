
package com.auralis.offlineplayer.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.auralis.offlineplayer.core.designsystem.GlassCard
import com.auralis.offlineplayer.core.designsystem.LocalGlassTokens
import com.auralis.offlineplayer.core.model.Track

@Composable
fun SearchScreen(
    query: String,
    results: List<Track>,
    recentSearches: List<String>,
    onQueryChange: (String) -> Unit,
    onCommitSearch: (String) -> Unit,
    onClearHistory: () -> Unit,
    onPlayFromList: (List<Track>, Int) -> Unit,
) {
    val tokens = LocalGlassTokens.current

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Search",
            style = MaterialTheme.typography.headlineMedium,
            color = tokens.textPrimary,
            modifier = Modifier.padding(top = 12.dp),
        )

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text("Title, artist, album, genre, filename") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (query.isBlank() && recentSearches.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Recent searches",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary,
                )

                TextButton(onClick = onClearHistory) {
                    Text("Clear")
                }
            }

            recentSearches.forEach { term ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onQueryChange(term)
                        onCommitSearch(term)
                    },
                ) {
                    Text(term, color = tokens.textPrimary)
                }
            }
        } else if (query.isNotBlank() && results.isEmpty()) {
            Text(
                "No local matches for \"$query\".",
                color = tokens.textSecondary,
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(
                    results,
                    key = { _, track -> "search_${track.id}" },
                ) { index, track ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onCommitSearch(query)
                            onPlayFromList(results, index)
                        },
                    ) {
                        Column {
                            Text(
                                track.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary,
                            )

                            Text(
                                listOfNotNull(track.artist, track.album)
                                    .joinToString(" - ")
                                    .ifEmpty { track.fileName },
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
