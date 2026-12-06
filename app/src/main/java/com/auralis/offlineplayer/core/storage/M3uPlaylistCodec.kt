package com.auralis.offlineplayer.core.storage

import com.auralis.offlineplayer.core.model.Track

object M3uPlaylistCodec {
    private const val MAX_BYTES = 512 * 1024

    fun export(tracks: List<Track>): String = buildString {
        appendLine("#EXTM3U")
        for (track in tracks) {
            val seconds = (track.durationMs / 1000L).coerceAtLeast(0L)
            val label = listOfNotNull(track.artist, track.title).joinToString(" - ")
                .replace('\r', ' ')
                .replace('\n', ' ')
            appendLine("#EXTINF:$seconds,$label")
            appendLine(track.fileName)
        }
    }

    fun matchImportedEntries(rawText: String, libraryTracks: List<Track>): List<String> {
        val bounded = rawText.take(MAX_BYTES)
        val byFileName = libraryTracks.associateBy { it.fileName.lowercase() }
        val matched = mutableListOf<String>()

        for (rawLine in bounded.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            // Reject URLs and parent traversal segments; match only against indexed local tracks.
            if (line.contains("://") || line.contains("..")) continue
            val leaf = line.substringAfterLast('/').substringAfterLast('\\').lowercase()
            val track = byFileName[leaf] ?: continue
            if (track.id !in matched) {
                matched += track.id
            }
        }
        return matched
    }
}
