package com.auralis.offlineplayer.core.metadata

import android.content.Context
import android.media.MediaMetadataRetriever
import androidx.documentfile.provider.DocumentFile
import com.auralis.offlineplayer.core.model.LyricLine
import com.auralis.offlineplayer.core.model.Track
import com.auralis.offlineplayer.core.storage.SecurityGuards
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalLyricsLoader(private val context: Context) {
    private companion object {
        const val MAX_LRC_BYTES = 256 * 1024L
        // MediaMetadataRetriever.METADATA_KEY_LYRICS constant value (1002 on supported builds).
        const val KEY_EMBEDDED_LYRICS = 1002
    }

    suspend fun loadForTrack(track: Track): List<LyricLine> = withContext(Dispatchers.IO) {
        val sidecar = loadSiblingLrc(track)
        if (sidecar.isNotEmpty()) return@withContext sidecar
        loadEmbedded(track.contentUri)
    }

    private fun loadSiblingLrc(track: Track): List<LyricLine> {
        val folderUri = SecurityGuards.parseAllowedContentUri(track.folderKey) ?: return emptyList()
        val dir = DocumentFile.fromTreeUri(context, folderUri) ?: return emptyList()
        if (!dir.canRead()) return emptyList()
        val lrcName = "${track.fileName.substringBeforeLast('.')}.lrc"
        val lrcFile = dir.findFile(lrcName) ?: return emptyList()
        if (!lrcFile.isFile || lrcFile.length() <= 0L || lrcFile.length() > MAX_LRC_BYTES) {
            return emptyList()
        }
        val raw = runCatching {
            context.contentResolver.openInputStream(lrcFile.uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            }
        }.getOrNull() ?: return emptyList()
        return LrcParser.parse(raw)
    }

    private fun loadEmbedded(contentUri: String): List<LyricLine> {
        val uri = SecurityGuards.parseAllowedContentUri(contentUri) ?: return emptyList()
        val retriever = MediaMetadataRetriever()
        val text = try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(KEY_EMBEDDED_LYRICS)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        } ?: return emptyList()
        return LrcParser.parse(text)
    }
}
