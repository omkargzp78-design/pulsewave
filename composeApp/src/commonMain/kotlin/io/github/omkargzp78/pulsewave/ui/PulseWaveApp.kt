/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.omkargzp78.pulsewave.data.LrcLibClient
import io.github.omkargzp78.pulsewave.data.LyricsResult
import io.github.omkargzp78.pulsewave.data.PersistedState
import io.github.omkargzp78.pulsewave.data.PulseWaveStore
import io.github.omkargzp78.pulsewave.data.StreamResolver
import io.github.omkargzp78.pulsewave.data.YouTubeMusicSource
import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.AppSettings
import io.github.omkargzp78.pulsewave.model.NavTab
import io.github.omkargzp78.pulsewave.model.Playlist
import io.github.omkargzp78.pulsewave.model.ThemeMode
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.network.createPlatformHttpClient
import io.github.omkargzp78.pulsewave.platform.currentEpochMillis
import io.github.omkargzp78.pulsewave.platform.hasLocalAudioPermission
import io.github.omkargzp78.pulsewave.platform.platformDisplayName
import io.github.omkargzp78.pulsewave.platform.requestLocalAudioPermissionIfNeeded
import io.github.omkargzp78.pulsewave.playback.createAudioPlayerEngine
import io.github.omkargzp78.pulsewave.playback.createLocalMusicScanner
import io.github.omkargzp78.pulsewave.ui.components.AndroidMiniPlayer
import io.github.omkargzp78.pulsewave.ui.components.DesktopPlayerBar
import io.github.omkargzp78.pulsewave.ui.icons.PulseIcons
import io.github.omkargzp78.pulsewave.ui.screens.HomeScreen
import io.github.omkargzp78.pulsewave.ui.screens.LibraryScreen
import io.github.omkargzp78.pulsewave.ui.screens.NowPlayingScreen
import io.github.omkargzp78.pulsewave.ui.screens.SearchScreen
import io.github.omkargzp78.pulsewave.ui.screens.SettingsScreen
import io.github.omkargzp78.pulsewave.ui.screens.dynamicAccentForTrack
import io.github.omkargzp78.pulsewave.ui.theme.PulseWaveTheme
import kotlinx.coroutines.launch

/**
 * Allows desktop Main.kt (System Tray & keyboard shortcuts) to control the
 * active player engine without breaking commonMain separation.
 */
class PlaybackCommandBridge {
    var onTogglePlayPause: (() -> Unit)? = null
    var onNext: (() -> Unit)? = null
    var onPrevious: (() -> Unit)? = null
    var onVolumeDelta: ((Float) -> Unit)? = null
}

private fun iconFor(tab: NavTab) = when (tab) {
    NavTab.HOME -> PulseIcons.Home
    NavTab.SEARCH -> PulseIcons.Search
    NavTab.LIBRARY -> PulseIcons.Library
    NavTab.SETTINGS -> PulseIcons.Settings
}

@Composable
fun PulseWaveApp(
    commandBridge: PlaybackCommandBridge? = null,
) {
    val scope = rememberCoroutineScope()
    val initialStore = remember { PulseWaveStore.load() }

    var settings by remember { mutableStateOf(initialStore.settings) }
    var favoriteTracks by remember { mutableStateOf(initialStore.favoriteTracks) }
    var playlists by remember { mutableStateOf(initialStore.playlists) }
    val favoriteIds = remember(favoriteTracks) { favoriteTracks.map { it.id }.toSet() }

    val normalHttp = remember { createPlatformHttpClient(forceIpv4ForYouTube = false) }
    val ipv4Http = remember { createPlatformHttpClient(forceIpv4ForYouTube = true) }
    val ytSource = remember { YouTubeMusicSource { normalHttp } }
    val lrcLib = remember { LrcLibClient { normalHttp } }
    val streamResolver = remember {
        StreamResolver(
            normalClient = normalHttp,
            ipv4Client = ipv4Http,
            ytSource = ytSource,
            qualityProvider = { settings.audioQuality },
            ipv4FallbackEnabled = { settings.ipv4FallbackEnabled },
        )
    }

    val engine = remember {
        createAudioPlayerEngine().also { player ->
            player.streamUrlResolver = { track, forceRefresh ->
                streamResolver.resolve(track, forceRefresh)
            }
        }
    }
    val localScanner = remember { createLocalMusicScanner() }
    val playbackState by engine.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(NavTab.HOME) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var localTracks by remember { mutableStateOf(emptyList<Track>()) }
    var recommendedTracks by remember { mutableStateOf(emptyList<Track>()) }
    var isLoadingHome by remember { mutableStateOf(false) }
    var lyrics by remember { mutableStateOf(LyricsResult()) }
    var isLoadingLyrics by remember { mutableStateOf(false) }

    val persist: (AppSettings, List<Track>, List<Playlist>) -> Unit = { s, f, p ->
        PulseWaveStore.save(PersistedState(settings = s, favoriteTracks = f, playlists = p))
    }

    // Wire external command bridge (Windows System Tray + keyboard shortcuts)
    DisposableEffect(engine) {
        commandBridge?.onTogglePlayPause = { engine.togglePlayPause() }
        commandBridge?.onNext = { engine.next() }
        commandBridge?.onPrevious = { engine.previous() }
        commandBridge?.onVolumeDelta = { delta ->
            engine.setVolume((engine.state.value.volume + delta).coerceIn(0f, 1f))
        }
        onDispose {
            commandBridge?.onTogglePlayPause = null
            commandBridge?.onNext = null
            commandBridge?.onPrevious = null
            commandBridge?.onVolumeDelta = null
            engine.release()
            normalHttp.close()
            ipv4Http.close()
        }
    }

    val refreshLocal: () -> Unit = {
        requestLocalAudioPermissionIfNeeded { granted ->
            if (granted) {
                scope.launch { localTracks = localScanner.scanLocalTracks() }
            } else {
                DebugLogger.w("Library", "Local audio permission denied by user")
            }
        }
    }

    val refreshHome: () -> Unit = {
        scope.launch {
            isLoadingHome = true
            recommendedTracks = ytSource.homeRecommendations()
            isLoadingHome = false
        }
    }

    LaunchedEffect(Unit) {
        DebugLogger.i("App", "PulseWave started on ${platformDisplayName()}")
        if (hasLocalAudioPermission()) {
            localTracks = localScanner.scanLocalTracks()
        } else {
            refreshLocal()
        }
        refreshHome()
    }

    // Automatically fetch synced lyrics via LRCLIB when active track changes
    val currentTrack = playbackState.currentTrack
    LaunchedEffect(currentTrack?.id) {
        if (currentTrack == null) {
            lyrics = LyricsResult()
            return@LaunchedEffect
        }
        isLoadingLyrics = true
        lyrics = lrcLib.fetchLyrics(currentTrack)
        isLoadingLyrics = false
    }

    LaunchedEffect(playbackState.errorMessage) {
        playbackState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            engine.clearError()
        }
    }

    val toggleFavorite: (Track) -> Unit = { track ->
        val updated = if (track.id in favoriteIds) {
            favoriteTracks.filterNot { it.id == track.id }
        } else {
            listOf(track) + favoriteTracks
        }
        favoriteTracks = updated
        persist(settings, updated, playlists)
    }

    val createPlaylist: (String) -> Unit = { name ->
        val updated = playlists + Playlist(id = "pl:${currentEpochMillis()}", name = name)
        playlists = updated
        persist(settings, favoriteTracks, updated)
        DebugLogger.i("Library", "Created playlist '$name'")
    }

    val deletePlaylist: (String) -> Unit = { id ->
        val updated = playlists.filterNot { it.id == id }
        playlists = updated
        persist(settings, favoriteTracks, updated)
    }

    val addTrackToPlaylist: (String, Track) -> Unit = { playlistId, track ->
        val updated = playlists.map { pl ->
            if (pl.id == playlistId && pl.tracks.none { it.id == track.id }) {
                pl.copy(tracks = pl.tracks + track)
            } else pl
        }
        playlists = updated
        persist(settings, favoriteTracks, updated)
        scope.launch { snackbarHostState.showSnackbar("Added to playlist") }
    }

    val updateSettings: (AppSettings) -> Unit = { next ->
        settings = next
        persist(next, favoriteTracks, playlists)
    }

    val playQueue: (List<Track>, Int) -> Unit = { queue, index ->
        engine.setQueueAndPlay(queue, index)
    }

    val dynamicAccent = remember(currentTrack?.id) { dynamicAccentForTrack(currentTrack) }

    PulseWaveTheme(themeMode = settings.themeMode, accentColor = dynamicAccent) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useDesktopLayout = maxWidth >= 700.dp

                val screenContent: @Composable (Modifier) -> Unit = { mod ->
                    when (activeTab) {
                        NavTab.HOME -> HomeScreen(
                            localTracks = localTracks,
                            recommendedTracks = recommendedTracks,
                            isLoadingHome = isLoadingHome,
                            favorites = favoriteIds,
                            currentTrackId = currentTrack?.id,
                            onPlayQueue = playQueue,
                            onToggleFavorite = toggleFavorite,
                            onRefreshHome = refreshHome,
                            onNavigateSearch = { activeTab = NavTab.SEARCH },
                            modifier = mod,
                        )
                        NavTab.SEARCH -> SearchScreen(
                            localTracks = localTracks,
                            favorites = favoriteIds,
                            currentTrackId = currentTrack?.id,
                            onSearchOnline = { ytSource.search(it) },
                            onPlayQueue = playQueue,
                            onToggleFavorite = toggleFavorite,
                            modifier = mod,
                        )
                        NavTab.LIBRARY -> LibraryScreen(
                            localTracks = localTracks,
                            favoriteTracks = favoriteTracks,
                            playlists = playlists,
                            currentTrackId = currentTrack?.id,
                            onRefreshLocal = refreshLocal,
                            onCreatePlaylist = createPlaylist,
                            onDeletePlaylist = deletePlaylist,
                            onPlayQueue = playQueue,
                            onToggleFavorite = toggleFavorite,
                            modifier = mod,
                        )
                        NavTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            onUpdateSettings = updateSettings,
                            modifier = mod,
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (useDesktopLayout) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxHeight(),
                                ) {
                                    Spacer(Modifier.height(16.dp))
                                    NavTab.entries.forEach { tab ->
                                        NavigationRailItem(
                                            selected = activeTab == tab,
                                            onClick = { activeTab = tab },
                                            icon = { Icon(iconFor(tab), contentDescription = tab.label) },
                                            label = { Text(tab.label) },
                                        )
                                    }
                                }
                                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.background),
                                ) {
                                    screenContent(Modifier.fillMaxSize())
                                    SnackbarHost(
                                        hostState = snackbarHostState,
                                        modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            DesktopPlayerBar(
                                state = playbackState,
                                isFavorite = currentTrack?.id in favoriteIds,
                                onExpand = { if (currentTrack != null) showNowPlaying = true },
                                onPlayPause = { engine.togglePlayPause() },
                                onPrevious = { engine.previous() },
                                onNext = { engine.next() },
                                onSeek = { engine.seekTo(it) },
                                onToggleShuffle = { engine.toggleShuffle() },
                                onCycleRepeat = { engine.cycleRepeat() },
                                onVolumeChange = { engine.setVolume(it) },
                                onToggleFavorite = { currentTrack?.let(toggleFavorite) },
                            )
                        }
                    } else {
                        Scaffold(
                            containerColor = MaterialTheme.colorScheme.background,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            bottomBar = {
                                Column(modifier = Modifier.navigationBarsPadding()) {
                                    AndroidMiniPlayer(
                                        state = playbackState,
                                        onExpand = { if (currentTrack != null) showNowPlaying = true },
                                        onPlayPause = { engine.togglePlayPause() },
                                        onNext = { engine.next() },
                                    )
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 0.dp,
                                    ) {
                                        NavTab.entries.forEach { tab ->
                                            NavigationBarItem(
                                                selected = activeTab == tab,
                                                onClick = { activeTab = tab },
                                                icon = { Icon(iconFor(tab), contentDescription = tab.label) },
                                                label = { Text(tab.label) },
                                            )
                                        }
                                    }
                                }
                            },
                        ) { padding ->
                            screenContent(
                                Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .padding(padding),
                            )
                        }
                    }

                    // Expandable Now-Playing overlay with synced lyrics + queue drawer
                    AnimatedVisibility(
                        visible = showNowPlaying && currentTrack != null,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                    ) {
                        NowPlayingScreen(
                            state = playbackState,
                            lyrics = lyrics,
                            isLoadingLyrics = isLoadingLyrics,
                            isFavorite = currentTrack?.id in favoriteIds,
                            playlists = playlists,
                            accentColor = dynamicAccent,
                            isOledMode = settings.themeMode == ThemeMode.OLED,
                            onClose = { showNowPlaying = false },
                            onPlayPause = { engine.togglePlayPause() },
                            onPrevious = { engine.previous() },
                            onNext = { engine.next() },
                            onSeek = { engine.seekTo(it) },
                            onToggleShuffle = { engine.toggleShuffle() },
                            onCycleRepeat = { engine.cycleRepeat() },
                            onToggleFavorite = { currentTrack?.let(toggleFavorite) },
                            onAddTrackToPlaylist = addTrackToPlaylist,
                            onPlayQueueIndex = { idx -> engine.setQueueAndPlay(playbackState.queue, idx) },
                            onRemoveQueueIndex = { idx -> engine.removeFromQueue(idx) },
                        )
                    }
                }
            }
        }
    }
}
