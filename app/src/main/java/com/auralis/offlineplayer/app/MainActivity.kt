package com.auralis.offlineplayer.app

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.auralis.offlineplayer.core.database.PlaylistEntity
import com.auralis.offlineplayer.core.datastore.UserPreferences
import com.auralis.offlineplayer.core.designsystem.AuralisTheme
import com.auralis.offlineplayer.core.designsystem.GlassBottomBar
import com.auralis.offlineplayer.core.designsystem.GlassIconButton
import com.auralis.offlineplayer.core.designsystem.LocalGlassTokens
import com.auralis.offlineplayer.core.designsystem.NowPlayingMiniBar
import com.auralis.offlineplayer.core.model.LyricLine
import com.auralis.offlineplayer.core.model.Playlist
import com.auralis.offlineplayer.core.model.Track
import com.auralis.offlineplayer.core.storage.PermissionHelper
import com.auralis.offlineplayer.feature.home.HomeScreen
import com.auralis.offlineplayer.feature.library.LibraryScreen
import com.auralis.offlineplayer.feature.nowplaying.NowPlayingScreen
import com.auralis.offlineplayer.feature.onboarding.OnboardingScreen
import com.auralis.offlineplayer.feature.playlists.PlaylistsScreen
import com.auralis.offlineplayer.feature.search.SearchScreen
import com.auralis.offlineplayer.feature.settings.SettingsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class MainDestination {
    HOME,
    LIBRARY,
    SEARCH,
    PLAYLISTS,
    SETTINGS,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as AuralisApplication).container

        setContent {
            val scope = rememberCoroutineScope()
            val prefs by container.preferences.preferences.collectAsState(initial = UserPreferences())
            val tracks by container.database.trackDao().observeAvailableTracks()
                .map { rows -> rows.map { it.toDomain() } }
                .collectAsState(initial = emptyList())
            val recentlyAdded by container.database.trackDao().observeRecentlyAdded()
                .map { rows -> rows.map { it.toDomain() } }
                .collectAsState(initial = emptyList())
            val favorites by container.database.trackDao().observeFavorites()
                .map { rows -> rows.map { it.toDomain() } }
                .collectAsState(initial = emptyList())
            val playlists by container.database.playlistDao().observePlaylists()
                .map { rows -> rows.map { Playlist(it.id, it.name, it.createdAtMs, it.updatedAtMs, it.trackCount) } }
                .collectAsState(initial = emptyList())
            val folderRules by container.scanner.observeFolderRules()
                .collectAsState(initial = emptyList())

            val scanProgress by container.scanner.progress.collectAsState()
            val playbackSnapshot by container.playback.snapshot.collectAsState()
            val sleepTimer by container.playback.sleepTimer.state.collectAsState()

            var destination by remember { mutableStateOf(MainDestination.HOME) }
            var showNowPlaying by remember { mutableStateOf(false) }
            var searchQuery by remember { mutableStateOf("") }
            var searchResults by remember { mutableStateOf<List<Track>>(emptyList()) }
            var activeArtwork by remember { mutableStateOf<Bitmap?>(null) }
            var activeLyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }

            LaunchedEffect(Unit) { container.playback.connect() }
            LaunchedEffect(tracks) { container.playback.updateTrackCatalog(tracks) }
            LaunchedEffect(prefs.transitionMode, prefs.crossfadeMs) {
                container.playback.updateTransitionSettings(prefs.transitionMode, prefs.crossfadeMs)
            }
            LaunchedEffect(searchQuery, tracks) {
                delay(180L)
                val trimmed = searchQuery.trim()
                searchResults = if (trimmed.isEmpty()) {
                    emptyList()
                } else {
                    withContext(Dispatchers.Default) {
                        val q = trimmed.lowercase()
                        tracks.filter {
                            it.title.lowercase().contains(q) ||
                                it.artist.orEmpty().lowercase().contains(q) ||
                                it.album.orEmpty().lowercase().contains(q) ||
                                it.albumArtist.orEmpty().lowercase().contains(q) ||
                                it.genre.orEmpty().lowercase().contains(q) ||
                                it.composer.orEmpty().lowercase().contains(q) ||
                                it.fileName.lowercase().contains(q)
                        }
                    }
                }
            }

            val audioPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { granted ->
                scope.launch {
                    container.preferences.setOnboardingCompleted(true)
                    if (granted) container.scanner.rescanAll()
                }
            }

            val folderPickerLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocumentTree(),
            ) { uri ->
                if (uri != null) {
                    runCatching {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                    scope.launch {
                        container.preferences.setOnboardingCompleted(true)
                        container.scanner.addIncludedFolder(uri, uri.lastPathSegment ?: "Music")
                        container.scanner.rescanAll()
                    }
                }
            }

            val trackById = remember(tracks) { tracks.associateBy { it.id } }
            val currentTrack = playbackSnapshot.queue.currentTrackId?.let { trackById[it] }

            LaunchedEffect(currentTrack?.id) {
                activeArtwork = currentTrack?.let {
                    container.artworkCache.loadArtwork(it.id, it.contentUri)
                }
                activeLyrics = currentTrack?.let {
                    container.lyricsLoader.loadForTrack(it)
                } ?: emptyList()
            }

            AuralisTheme(
                themeMode = prefs.themeMode,
                accentPalette = prefs.accentPalette,
                reducedMotion = prefs.reducedMotion,
                lowPerfGlass = prefs.lowPerfGlass,
            ) {
                val tokens = LocalGlassTokens.current
                Box(modifier = Modifier.fillMaxSize().background(tokens.canvas)) {
                    if (!prefs.onboardingCompleted) {
                        OnboardingScreen(
                            onScanDeviceAudio = {
                                audioPermissionLauncher.launch(PermissionHelper.requiredAudioPermission())
                            },
                            onChooseFolders = { folderPickerLauncher.launch(null) },
                            onContinueLimited = {
                                scope.launch { container.preferences.setOnboardingCompleted(true) }
                            },
                        )
                    } else if (showNowPlaying && currentTrack != null) {
                        NowPlayingScreen(
                            track = currentTrack,
                            artwork = activeArtwork,
                            lyrics = activeLyrics,
                            snapshot = playbackSnapshot,
                            techInfo = container.audioPathInspector.inspectTrack(
                                track = currentTrack,
                                dspActive = prefs.eqState.isAnyDspActive,
                            ),
                            sleepTimer = sleepTimer,
                            trackById = trackById,
                            onClose = { showNowPlaying = false },
                            onTogglePlayPause = container.playback::togglePlayPause,
                            onSeek = container.playback::seekTo,
                            onPrevious = container.playback::previous,
                            onNext = container.playback::next,
                            onToggleShuffle = container.playback::toggleShuffle,
                            onCycleRepeat = container.playback::cycleRepeat,
                            onToggleFavorite = {
                                scope.launch(Dispatchers.IO) {
                                    container.database.trackDao()
                                        .setFavorite(currentTrack.id, !currentTrack.isFavorite)
                                }
                            },
                            onMoveQueue = container.playback::moveQueueItem,
                            onRemoveQueue = container.playback::removeQueueIndex,
                            onStartSleepMinutes = container.playback.sleepTimer::startMinutes,
                            onStopAfterTrack = container.playback.sleepTimer::stopAfterCurrentTrack,
                            onCancelSleep = container.playback.sleepTimer::cancel,
                        )
                    } else {
                        Scaffold(
                            containerColor = tokens.canvas,
                            bottomBar = {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (currentTrack != null) {
                                        NowPlayingMiniBar(
                                            track = currentTrack,
                                            artwork = activeArtwork,
                                            isPlaying = playbackSnapshot.isPlaying,
                                            onOpenNowPlaying = { showNowPlaying = true },
                                            onTogglePlayPause = container.playback::togglePlayPause,
                                            onNext = container.playback::next,
                                        )
                                    }
                                    GlassBottomBar {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceEvenly,
                                        ) {
                                            GlassIconButton(
                                                Icons.Rounded.Home,
                                                "Home",
                                                { destination = MainDestination.HOME },
                                                tint = if (destination == MainDestination.HOME) tokens.accent else tokens.textSecondary,
                                            )
                                            GlassIconButton(
                                                Icons.Rounded.LibraryMusic,
                                                "Library",
                                                { destination = MainDestination.LIBRARY },
                                                tint = if (destination == MainDestination.LIBRARY) tokens.accent else tokens.textSecondary,
                                            )
                                            GlassIconButton(
                                                Icons.Rounded.Search,
                                                "Search",
                                                { destination = MainDestination.SEARCH },
                                                tint = if (destination == MainDestination.SEARCH) tokens.accent else tokens.textSecondary,
                                            )
                                            GlassIconButton(
                                                Icons.Rounded.QueueMusic,
                                                "Playlists",
                                                { destination = MainDestination.PLAYLISTS },
                                                tint = if (destination == MainDestination.PLAYLISTS) tokens.accent else tokens.textSecondary,
                                            )
                                            GlassIconButton(
                                                Icons.Rounded.Settings,
                                                "Settings",
                                                { destination = MainDestination.SETTINGS },
                                                tint = if (destination == MainDestination.SETTINGS) tokens.accent else tokens.textSecondary,
                                            )
                                        }
                                    }
                                }
                            },
                        ) { innerPadding ->
                            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                                when (destination) {
                                    MainDestination.HOME -> HomeScreen(
                                        tracks = tracks,
                                        recentlyAdded = recentlyAdded,
                                        favorites = favorites,
                                        scanProgress = scanProgress,
                                        hasAudioPermission = PermissionHelper.hasAudioPermission(this@MainActivity),
                                        onPlayFromList = { list, idx -> container.playback.playTracks(list, idx) },
                                        onRequestAudioPermission = {
                                            audioPermissionLauncher.launch(PermissionHelper.requiredAudioPermission())
                                        },
                                        onPickFolder = { folderPickerLauncher.launch(null) },
                                        onRescan = { scope.launch { container.scanner.rescanAll() } },
                                    )

                                    MainDestination.LIBRARY -> LibraryScreen(
                                        tracks = tracks,
                                        onPlayFromList = { list, idx -> container.playback.playTracks(list, idx) },
                                        onToggleFavorite = { t ->
                                            scope.launch(Dispatchers.IO) {
                                                container.database.trackDao().setFavorite(t.id, !t.isFavorite)
                                            }
                                        },
                                        onAddToQueue = { t -> container.playback.addToEnd(t.id) },
                                    )

                                    MainDestination.SEARCH -> SearchScreen(
                                        query = searchQuery,
                                        results = searchResults,
                                        recentSearches = prefs.recentSearches,
                                        onQueryChange = { searchQuery = it },
                                        onCommitSearch = { term ->
                                            scope.launch { container.preferences.addRecentSearch(term) }
                                        },
                                        onClearHistory = {
                                            scope.launch { container.preferences.clearRecentSearches() }
                                        },
                                        onPlayFromList = { list, idx -> container.playback.playTracks(list, idx) },
                                    )

                                    MainDestination.PLAYLISTS -> PlaylistsScreen(
                                        playlists = playlists,
                                        onCreatePlaylist = { name ->
                                            scope.launch(Dispatchers.IO) {
                                                val now = System.currentTimeMillis()
                                                container.database.playlistDao()
                                                    .insertPlaylist(PlaylistEntity(name = name, createdAtMs = now, updatedAtMs = now))
                                            }
                                        },
                                        onSaveQueueAsPlaylist = { name ->
                                            scope.launch(Dispatchers.IO) {
                                                val now = System.currentTimeMillis()
                                                val id = container.database.playlistDao()
                                                    .insertPlaylist(PlaylistEntity(name = name, createdAtMs = now, updatedAtMs = now))
                                                container.database.playlistDao().replacePlaylistTracks(
                                                    playlistId = id,
                                                    trackIds = playbackSnapshot.queue.activeOrder,
                                                    nowMs = now,
                                                )
                                            }
                                        },
                                        onPlayPlaylist = { playlistId ->
                                            scope.launch(Dispatchers.IO) {
                                                val ids = container.database.playlistDao().getPlaylistTrackIds(playlistId)
                                                val list = ids.mapNotNull { trackById[it] }
                                                launch(Dispatchers.Main) {
                                                    container.playback.playTracks(list, 0)
                                                }
                                            }
                                        },
                                        onDeletePlaylist = { playlistId ->
                                            scope.launch(Dispatchers.IO) {
                                                container.database.playlistDao().deletePlaylist(playlistId)
                                            }
                                        },
                                    )

                                    MainDestination.SETTINGS -> SettingsScreen(
                                        prefs = prefs,
                                        folderRules = folderRules,
                                        onThemeMode = { scope.launch { container.preferences.setThemeMode(it) } },
                                        onReducedMotion = { scope.launch { container.preferences.setReducedMotion(it) } },
                                        onLowPerfGlass = { scope.launch { container.preferences.setLowPerfGlass(it) } },
                                        onTransitionMode = { scope.launch { container.preferences.setTransitionMode(it) } },
                                        onCrossfadeMs = { scope.launch { container.preferences.setCrossfadeMs(it) } },
                                        onUpdateEq = { scope.launch { container.preferences.updateEq(it) } },
                                        onPureBypass = { scope.launch { container.preferences.enablePureBypass() } },
                                        onPickFolder = { folderPickerLauncher.launch(null) },
                                        onToggleFolderExcluded = { rule ->
                                            scope.launch {
                                                container.scanner.toggleFolderExcluded(
                                                    uri = rule.uri,
                                                    displayName = rule.displayName,
                                                    excluded = !rule.isExcluded,
                                                )
                                            }
                                        },
                                        onRemoveFolderRule = { rule ->
                                            scope.launch { container.scanner.removeFolderRule(rule.uri) }
                                        },
                                        onRescan = { scope.launch { container.scanner.rescanAll() } },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
