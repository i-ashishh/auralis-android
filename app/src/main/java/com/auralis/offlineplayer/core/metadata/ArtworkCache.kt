package com.auralis.offlineplayer.core.metadata

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import com.auralis.offlineplayer.core.storage.SecurityGuards
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

class ArtworkCache(private val context: Context) {
    private val cacheRoot: File by lazy {
        File(context.cacheDir, "artwork_v1").apply { mkdirs() }
    }

    private val keyLocks = ConcurrentHashMap<String, Mutex>()

    private val memoryCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    suspend fun loadArtwork(trackId: String, contentUri: String, maxDimensionPx: Int = 640): Bitmap? =
        withContext(Dispatchers.IO) {
            val safeUri = SecurityGuards.parseAllowedContentUri(contentUri) ?: return@withContext null
            val hashedKey = sha256Hex(trackId)
            memoryCache.get(hashedKey)?.let { return@withContext it }

            val lock = keyLocks.computeIfAbsent(hashedKey) { Mutex() }
            lock.withLock {
                ensureActive()
                memoryCache.get(hashedKey)?.let { return@withLock it }

                val diskFile = safeCacheFile(hashedKey)
                if (diskFile != null && diskFile.exists()) {
                    decodeBounded(diskFile.readBytes(), maxDimensionPx)?.let { bmp ->
                        memoryCache.put(hashedKey, bmp)
                        return@withLock bmp
                    }
                }

                val retriever = MediaMetadataRetriever()
                val embedded = try {
                    retriever.setDataSource(context, safeUri)
                    retriever.embeddedPicture
                } catch (_: Exception) {
                    null
                } finally {
                    runCatching { retriever.release() }
                } ?: return@withLock null

                if (embedded.size > 12 * 1024 * 1024) return@withLock null
                val bitmap = decodeBounded(embedded, maxDimensionPx) ?: return@withLock null
                memoryCache.put(hashedKey, bitmap)

                if (diskFile != null) {
                    runCatching {
                        diskFile.outputStream().use { out ->
                            bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
                        }
                    }
                }
                bitmap
            }
        }

    private fun safeCacheFile(hexKey: String): File? {
        if (!hexKey.all { it in '0'..'9' || it in 'a'..'f' }) return null
        val rootCanonical = cacheRoot.canonicalFile
        val candidate = File(rootCanonical, "$hexKey.jpg").canonicalFile
        return if (candidate.parentFile == rootCanonical) candidate else null
    }

    private fun decodeBounded(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    private fun sha256Hex(input: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
