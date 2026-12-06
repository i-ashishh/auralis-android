package com.auralis.offlineplayer.core.storage

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.auralis.offlineplayer.core.database.FolderRuleDao
import com.auralis.offlineplayer.core.database.FolderRuleEntity
import com.auralis.offlineplayer.core.database.TrackDao
import com.auralis.offlineplayer.core.database.TrackEntity
import com.auralis.offlineplayer.core.metadata.MetadataExtractor
import com.auralis.offlineplayer.core.model.FolderRule
import com.auralis.offlineplayer.core.model.ScanProgress
import com.auralis.offlineplayer.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

class AudioScanner(
    private val context: Context,
    private val trackDao: TrackDao,
    private val folderRuleDao: FolderRuleDao,
    private val metadataExtractor: MetadataExtractor,
) {
    private companion object {
        const val MAX_INDEXED_TRACKS = 10_000
    }

    private val scanningGate = AtomicBoolean(false)
    private val _progress = MutableStateFlow(ScanProgress())
    val progress: StateFlow<ScanProgress> = _progress.asStateFlow()

    fun observeFolderRules(): Flow<List<FolderRule>> =
        folderRuleDao.observeFolderRules().map { rows ->
            rows.map { row ->
                val uri = SecurityGuards.parseAllowedContentUri(row.uri)
                val accessible = if (uri != null) {
                    runCatching { DocumentFile.fromTreeUri(context, uri)?.canRead() == true }
                        .getOrDefault(false)
                } else {
                    true
                }
                FolderRule(
                    uri = row.uri,
                    displayName = row.displayName,
                    isExcluded = row.isExcluded,
                    isAccessible = accessible,
                )
            }
        }

    suspend fun rescanAll(): Unit = withContext(Dispatchers.IO) {
        if (!scanningGate.compareAndSet(false, true)) return@withContext
        try {
            _progress.value = ScanProgress(isScanning = true, message = "Scanning local audio...")
            val favoriteIds = trackDao.getFavoriteIds().toSet()
            val folderRules = folderRuleDao.getAll()
            val excludedKeys = folderRules.filter { it.isExcluded }.map { it.uri.lowercase() }.toSet()

            val discovered = LinkedHashMap<String, Track>()
            val dedupeSignatures = mutableSetOf<String>()
            var skipped = 0

            if (PermissionHelper.hasAudioPermission(context)) {
                scanMediaStore(favoriteIds, excludedKeys, discovered, dedupeSignatures) { skipped++ }
            }

            val includedTrees = folderRules.filter { !it.isExcluded }
            for (rule in includedTrees) {
                currentCoroutineContext().ensureActive()
                if (discovered.size >= MAX_INDEXED_TRACKS) break
                val treeUri = SecurityGuards.parseAllowedContentUri(rule.uri) ?: continue
                val root = DocumentFile.fromTreeUri(context, treeUri)
                if (root == null || !root.canRead()) {
                    skipped++
                    continue
                }
                walkDocumentTree(
                    dir = root,
                    folderKey = rule.uri,
                    folderName = rule.displayName,
                    favoriteIds = favoriteIds,
                    excludedKeys = excludedKeys,
                    out = discovered,
                    dedupeSignatures = dedupeSignatures,
                    depth = 0,
                    onSkipped = { skipped++ },
                )
            }

            val entities = discovered.values.map { TrackEntity.fromDomain(it) }
            trackDao.reconcileScannedTracks(entities)

            _progress.value = ScanProgress(
                isScanning = false,
                scannedCount = entities.size,
                skippedCount = skipped,
                message = if (entities.isEmpty()) "No playable local audio found" else "Indexed ${entities.size} tracks",
            )
        } finally {
            scanningGate.set(false)
        }
    }

    suspend fun addIncludedFolder(treeUri: Uri, displayName: String) {
        if (!SecurityGuards.isAllowedContentUri(treeUri.toString())) return
        folderRuleDao.upsert(
            FolderRuleEntity(
                uri = treeUri.toString(),
                displayName = displayName.ifBlank { "Selected folder" }.take(120),
                isExcluded = false,
            ),
        )
    }

    suspend fun toggleFolderExcluded(uri: String, displayName: String, excluded: Boolean) {
        folderRuleDao.upsert(
            FolderRuleEntity(uri = uri, displayName = displayName, isExcluded = excluded),
        )
    }

    suspend fun removeFolderRule(uri: String) {
        folderRuleDao.deleteByUri(uri)
    }

    private suspend fun scanMediaStore(
        favoriteIds: Set<String>,
        excludedKeys: Set<String>,
        out: MutableMap<String, Track>,
        dedupeSignatures: MutableSet<String>,
        onSkipped: () -> Unit,
    ) {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val cursor = runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                null,
            )
        }.getOrNull() ?: return

        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val nameIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val titleIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val sizeIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val mimeIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val addedIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val relIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                -1
            }

            while (c.moveToNext() && out.size < MAX_INDEXED_TRACKS) {
                currentCoroutineContext().ensureActive()
                val sizeBytes = c.getLong(sizeIdx)
                if (sizeBytes <= 0L) {
                    onSkipped()
                    continue
                }
                val fileName = c.getString(nameIdx) ?: continue
                val relPath = if (relIdx >= 0) c.getString(relIdx).orEmpty() else "Music/"
                val folderKey = relPath.trimEnd('/').ifEmpty { "Device Audio" }
                if (excludedKeys.contains(folderKey.lowercase()) || folderKey.contains("/.")) {
                    continue
                }

                val rowId = c.getLong(idIdx)
                val uri = ContentUris.withAppendedId(collection, rowId)
                val resolved = metadataExtractor.extract(
                    uri = uri,
                    fileName = fileName,
                    mediaStoreTitle = c.getString(titleIdx),
                    mediaStoreArtist = c.getString(artistIdx),
                    mediaStoreAlbum = c.getString(albumIdx),
                    mediaStoreDurationMs = c.getLong(durIdx),
                    mediaStoreMime = c.getString(mimeIdx),
                )

                val signature = "${fileName.lowercase()}|$sizeBytes|${resolved.durationMs}"
                if (!dedupeSignatures.add(signature)) continue

                val id = "ms:$rowId"
                out[id] = Track(
                    id = id,
                    contentUri = uri.toString(),
                    title = resolved.title,
                    artist = resolved.artist,
                    album = resolved.album,
                    albumArtist = resolved.albumArtist,
                    trackNumber = resolved.trackNumber,
                    discNumber = resolved.discNumber,
                    genre = resolved.genre,
                    composer = resolved.composer,
                    year = resolved.year,
                    durationMs = resolved.durationMs,
                    sizeBytes = sizeBytes,
                    mimeType = c.getString(mimeIdx),
                    codec = resolved.codec,
                    bitrateKbps = resolved.bitrateKbps,
                    sampleRateHz = resolved.sampleRateHz,
                    bitDepth = resolved.bitDepth,
                    channelCount = resolved.channelCount,
                    sourceQuality = resolved.sourceQuality,
                    folderName = folderKey.substringAfterLast('/').ifEmpty { folderKey },
                    folderKey = folderKey,
                    fileName = fileName,
                    dateAddedEpochSec = c.getLong(addedIdx),
                    isFavorite = favoriteIds.contains(id),
                    isAvailable = true,
                )
                if (out.size % 25 == 0) {
                    _progress.value = _progress.value.copy(scannedCount = out.size)
                }
            }
        }
    }

    private suspend fun walkDocumentTree(
        dir: DocumentFile,
        folderKey: String,
        folderName: String,
        favoriteIds: Set<String>,
        excludedKeys: Set<String>,
        out: MutableMap<String, Track>,
        dedupeSignatures: MutableSet<String>,
        depth: Int,
        onSkipped: () -> Unit,
    ) {
        if (depth > 8 || out.size >= MAX_INDEXED_TRACKS) return
        if (excludedKeys.contains(folderKey.lowercase())) return

        val children = runCatching { dir.listFiles() }.getOrElse {
            onSkipped()
            return
        }
        if (children.any { it.isFile && it.name == ".nomedia" }) return

        for (child in children) {
            currentCoroutineContext().ensureActive()
            if (out.size >= MAX_INDEXED_TRACKS) break
            val name = child.name ?: continue
            if (name.startsWith(".")) continue
            if (child.isDirectory) {
                walkDocumentTree(
                    dir = child,
                    folderKey = "$folderKey/$name",
                    folderName = name,
                    favoriteIds = favoriteIds,
                    excludedKeys = excludedKeys,
                    out = out,
                    dedupeSignatures = dedupeSignatures,
                    depth = depth + 1,
                    onSkipped = onSkipped,
                )
                continue
            }
            val mime = child.type.orEmpty()
            if (!mime.startsWith("audio/") && !hasCandidateAudioExt(name)) continue
            val sizeBytes = child.length()
            if (sizeBytes <= 0L) {
                onSkipped()
                continue
            }
            val resolved = metadataExtractor.extract(
                uri = child.uri,
                fileName = name,
                mediaStoreTitle = null,
                mediaStoreArtist = null,
                mediaStoreAlbum = null,
                mediaStoreDurationMs = 0L,
                mediaStoreMime = mime.ifEmpty { null },
            )
            val signature = "${name.lowercase()}|$sizeBytes|${resolved.durationMs}"
            if (!dedupeSignatures.add(signature)) continue

            val id = "saf:${child.uri}"
            out[id] = Track(
                id = id,
                contentUri = child.uri.toString(),
                title = resolved.title,
                artist = resolved.artist,
                album = resolved.album,
                albumArtist = resolved.albumArtist,
                trackNumber = resolved.trackNumber,
                discNumber = resolved.discNumber,
                genre = resolved.genre,
                composer = resolved.composer,
                year = resolved.year,
                durationMs = resolved.durationMs,
                sizeBytes = sizeBytes,
                mimeType = mime.ifEmpty { null },
                codec = resolved.codec,
                bitrateKbps = resolved.bitrateKbps,
                sampleRateHz = resolved.sampleRateHz,
                bitDepth = resolved.bitDepth,
                channelCount = resolved.channelCount,
                sourceQuality = resolved.sourceQuality,
                folderName = folderName,
                folderKey = folderKey,
                fileName = name,
                dateAddedEpochSec = child.lastModified() / 1000L,
                isFavorite = favoriteIds.contains(id),
                isAvailable = true,
            )
            if (out.size % 25 == 0) {
                _progress.value = _progress.value.copy(scannedCount = out.size)
            }
        }
    }

    private fun hasCandidateAudioExt(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in setOf("mp3", "flac", "wav", "m4a", "aac", "ogg", "opus")
    }
}
