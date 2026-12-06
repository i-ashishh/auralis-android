package com.auralis.offlineplayer.core.metadata

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.auralis.offlineplayer.core.model.SourceQuality

data class RawTrackMetadata(
    val embeddedTitle: String? = null,
    val mediaStoreTitle: String? = null,
    val embeddedArtist: String? = null,
    val mediaStoreArtist: String? = null,
    val album: String? = null,
    val albumArtist: String? = null,
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val genre: String? = null,
    val composer: String? = null,
    val year: Int? = null,
    val durationMs: Long = 0L,
    val mimeType: String? = null,
    val codec: String? = null,
    val bitrateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    val channelCount: Int? = null,
)

data class ResolvedTrackMetadata(
    val title: String,
    val artist: String?,
    val album: String?,
    val albumArtist: String?,
    val trackNumber: Int?,
    val discNumber: Int?,
    val genre: String?,
    val composer: String?,
    val year: Int?,
    val durationMs: Long,
    val codec: String?,
    val bitrateKbps: Int?,
    val sampleRateHz: Int?,
    val bitDepth: Int?,
    val channelCount: Int?,
    val sourceQuality: SourceQuality,
)

object MetadataFallbackResolver {
    private val leadingTrackNumRegex = Regex("^\\d{1,3}\\s*[-._)]\\s*")

    fun sanitizeText(raw: String?, maxLen: Int = 240): String? {
        if (raw == null) return null
        val cleaned = buildString(raw.length.coerceAtMost(maxLen)) {
            for (ch in raw) {
                if (ch == '\u0000') continue
                if (ch.isISOControl() && ch != ' ') continue
                append(ch)
                if (length >= maxLen) break
            }
        }.trim()
        if (cleaned.isEmpty()) return null
        if (cleaned.equals("<unknown>", ignoreCase = true)) return null
        return cleaned
    }

    fun parseFilenameFallback(fileName: String): Pair<String?, String> {
        val base = sanitizeText(fileName.substringBeforeLast('.'), maxLen = 200)
            ?: return null to fileName
        val withoutTrack = base.replace(leadingTrackNumRegex, "").trim()
        val parts = withoutTrack.split(" - ", limit = 2).map { it.trim() }
        return if (parts.size == 2 && parts[0].isNotEmpty() && parts[1].isNotEmpty()) {
            parts[0] to parts[1]
        } else {
            null to (withoutTrack.ifEmpty { base })
        }
    }

    fun classifySourceQuality(mimeType: String?, codec: String?): SourceQuality {
        val token = "${mimeType.orEmpty()} ${codec.orEmpty()}".lowercase()
        return when {
            token.contains("flac") ||
                token.contains("audio/wav") ||
                token.contains("audio/x-wav") ||
                token.contains("audio/raw") ||
                token.contains("pcm") -> SourceQuality.LOSSLESS_SOURCE

            token.contains("mpeg") ||
                token.contains("mp3") ||
                token.contains("mp4a") ||
                token.contains("aac") ||
                token.contains("vorbis") ||
                token.contains("opus") -> SourceQuality.LOSSY_SOURCE

            else -> SourceQuality.UNKNOWN
        }
    }

    fun resolve(raw: RawTrackMetadata, fileName: String): ResolvedTrackMetadata {
        val (parsedArtist, parsedTitle) = parseFilenameFallback(fileName)
        val title = sanitizeText(raw.embeddedTitle)
            ?: sanitizeText(raw.mediaStoreTitle)
            ?: sanitizeText(parsedTitle)
            ?: fileName
        val artist = sanitizeText(raw.embeddedArtist)
            ?: sanitizeText(raw.mediaStoreArtist)
            ?: sanitizeText(parsedArtist)

        val codec = sanitizeText(raw.codec, maxLen = 64) ?: sanitizeText(raw.mimeType, maxLen = 64)
        return ResolvedTrackMetadata(
            title = title,
            artist = artist,
            album = sanitizeText(raw.album),
            albumArtist = sanitizeText(raw.albumArtist),
            trackNumber = raw.trackNumber?.takeIf { it in 1..999 },
            discNumber = raw.discNumber?.takeIf { it in 1..99 },
            genre = sanitizeText(raw.genre, maxLen = 80),
            composer = sanitizeText(raw.composer, maxLen = 120),
            year = raw.year?.takeIf { it in 1000..2100 },
            durationMs = raw.durationMs.coerceAtLeast(0L),
            codec = codec,
            bitrateKbps = raw.bitrateKbps?.takeIf { it in 8..20_000 },
            sampleRateHz = raw.sampleRateHz?.takeIf { it in 8_000..768_000 },
            bitDepth = raw.bitDepth?.takeIf { it in 8..64 },
            channelCount = raw.channelCount?.takeIf { it in 1..16 },
            sourceQuality = classifySourceQuality(raw.mimeType, codec),
        )
    }
}

class MetadataExtractor(private val context: Context) {
    fun extract(
        uri: Uri,
        fileName: String,
        mediaStoreTitle: String?,
        mediaStoreArtist: String?,
        mediaStoreAlbum: String?,
        mediaStoreDurationMs: Long,
        mediaStoreMime: String?,
    ): ResolvedTrackMetadata {
        val retriever = MediaMetadataRetriever()
        var embeddedTitle: String? = null
        var embeddedArtist: String? = null
        var album: String? = mediaStoreAlbum
        var albumArtist: String? = null
        var genre: String? = null
        var composer: String? = null
        var year: Int? = null
        var trackNum: Int? = null
        var discNum: Int? = null
        var durationMs = mediaStoreDurationMs
        var bitrateKbps: Int? = null
        var sampleRateHz: Int? = null
        var bitDepth: Int? = null
        var channelCount: Int? = null
        var detectedMime: String? = mediaStoreMime

        try {
            retriever.setDataSource(context, uri)
            embeddedTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            embeddedArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: album
            albumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
            genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
            composer = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPOSER)
            year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                ?.take(4)?.toIntOrNull()
            trackNum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                ?.substringBefore('/')?.trim()?.toIntOrNull()
            discNum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)
                ?.substringBefore('/')?.trim()?.toIntOrNull()
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: durationMs
            bitrateKbps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull()?.div(1000)
            detectedMime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                ?: detectedMime
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                sampleRateHz = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                    ?.toIntOrNull()
                bitDepth = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)
                    ?.toIntOrNull()
            }
        } catch (_: Exception) {
            // Leave unknown fields null; never fabricate audio metrics.
        } finally {
            runCatching { retriever.release() }
        }

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val trackMime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (trackMime.startsWith("audio/")) {
                    detectedMime = trackMime
                    if (sampleRateHz == null && format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRateHz = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (channelCount == null && format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    break
                }
            }
        } catch (_: Exception) {
            // Some SAF providers or corrupt containers fail probing; playback reports real errors.
        } finally {
            runCatching { extractor.release() }
        }

        return MetadataFallbackResolver.resolve(
            raw = RawTrackMetadata(
                embeddedTitle = embeddedTitle,
                mediaStoreTitle = mediaStoreTitle,
                embeddedArtist = embeddedArtist,
                mediaStoreArtist = mediaStoreArtist,
                album = album,
                albumArtist = albumArtist,
                trackNumber = trackNum,
                discNumber = discNum,
                genre = genre,
                composer = composer,
                year = year,
                durationMs = durationMs,
                mimeType = detectedMime,
                codec = detectedMime,
                bitrateKbps = bitrateKbps,
                sampleRateHz = sampleRateHz,
                bitDepth = bitDepth,
                channelCount = channelCount,
            ),
            fileName = fileName,
        )
    }
}
