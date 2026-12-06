package com.auralis.offlineplayer.core.metadata

import com.auralis.offlineplayer.core.model.LyricLine

object LrcParser {
    private const val MAX_INPUT_CHARS = 256_000
    private const val MAX_LINES = 2_000
    private val tagRegex = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]")
    private val metadataTagRegex = Regex("^\\[[a-zA-Z]{2,8}:.*\\]$")

    fun parse(rawText: String): List<LyricLine> {
        if (rawText.isBlank()) return emptyList()
        val bounded = rawText.take(MAX_INPUT_CHARS)
        val timed = mutableListOf<LyricLine>()
        val plain = mutableListOf<LyricLine>()

        for (rawLine in bounded.lineSequence().take(MAX_LINES)) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val matches = tagRegex.findAll(line).toList()
            if (matches.isEmpty()) {
                if (!metadataTagRegex.matches(line)) {
                    plain += LyricLine(timestampMs = null, text = line)
                }
                continue
            }
            val lyricText = line.replace(tagRegex, "").trim()
            if (lyricText.isEmpty()) continue
            for (m in matches) {
                val minutes = m.groupValues[1].toLongOrNull() ?: continue
                val seconds = m.groupValues[2].toLongOrNull() ?: continue
                if (seconds >= 60L) continue
                val fracRaw = m.groupValues[3]
                val millis = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                timed += LyricLine(
                    timestampMs = (minutes * 60_000L) + (seconds * 1_000L) + millis,
                    text = lyricText,
                )
            }
        }

        return if (timed.isNotEmpty()) timed.sortedBy { it.timestampMs } else plain
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var active = -1
        for (i in lines.indices) {
            val ts = lines[i].timestampMs ?: continue
            if (ts <= positionMs) active = i else break
        }
        return active
    }
}
