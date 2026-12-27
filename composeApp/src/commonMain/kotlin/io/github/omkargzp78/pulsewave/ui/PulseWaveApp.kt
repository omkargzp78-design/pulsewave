/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.ui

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.omkargzp78.pulsewave.data.StreamResolver
import io.github.omkargzp78.pulsewave.data.YouTubeMusicSource
import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.AppSettings
import io.github.omkargzp78.pulsewave.model.NavTab
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.network.createPlatformHttpClient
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
import io.github.omkargzp78.pulsewave.ui.screens.SearchScreen
import io.github.omkargzp78.pulsewave.ui.screens.SettingsScreen
import io.github.omkargzp78.pulsewave.ui.theme.PulseWaveTheme
import kotlinx.coroutines.launch

private fun iconFor(tab: NavTab) = when (tab) {
    NavTab.HOME -> PulseIcons.Home
    NavTab.SEARCH -> PulseIcons.Search
    NavTab.LIBRARY -> PulseIcons.Library
    NavTab.SETTINGS -> PulseIcons.Settings
}

@Composable
fun PulseWaveApp() {
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf(AppSettings()) }

    val normalHttp = remember { createPlatformHttpClient(forceIpv4ForYouTube = false) }
    val ipv4Http = remember { createPlatformHttpClient(forceIpv4ForYouTube = true) }
    val ytSource = remember { YouTubeMusicSource { normalHttp } }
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
    var favorites by remember { mutableStateOf(emptySet<String>()) }
    var localTracks by remember { mutableStateOf(emptyList<Track>()) }
    var recommendedTracks by remember { mutableStateOf(emptyList<Track>()) }
    var isLoadingHome by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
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

    LaunchedEffect(playbackState.errorMessage) {
        playbackState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            engine.clearError()
        }
    }

    val toggleFavorite: (Track) -> Unit = { track ->
        favorites = if (track.id in favorites) favorites - track.id else favorites + track.id
    }

    val playQueue: (List<Track>, Int) -> Unit = { queue, index ->
        engine.setQueueAndPlay(queue, index)
    }

    PulseWaveTheme(themeMode = settings.themeMode) {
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
                            favorites = favorites,
                            currentTrackId = playbackState.currentTrack?.id,
                            onPlayQueue = playQueue,
                            onToggleFavorite = toggleFavorite,
                            onRefreshHome = refreshHome,
                            onNavigateSearch = { activeTab = NavTab.SEARCH },
                            modifier = mod,
                        )
                        NavTab.SEARCH -> SearchScreen(
                            localTracks = localTracks,
                            favorites = favorites,
                            currentTrackId = playbackState.currentTrack?.id,
                            onSearchOnline = { ytSource.search(it) },
                            onPlayQueue = playQueue,
                            onToggleFavorite = toggleFavorite,
                            modifier = mod,
                        )
                        NavTab.LIBRARY -> LibraryScreen(
                            localTracks = localTracks,
                            favorites = favorites,
                            currentTrackId = playbackState.currentTrack?.id,
                            onRefreshLocal = refreshLocal,
                            onPlayQueue = playQueue,
                            onToggleFavorite = toggleFavorite,
                            modifier = mod,
                        )
                        NavTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            onUpdateSettings = { settings = it },
                            modifier = mod,
                        )
                    }
                }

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
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DesktopPlayerBar(
                            state = playbackState,
                            isFavorite = playbackState.currentTrack?.id in favorites,
                            onExpand = {},
                            onPlayPause = { engine.togglePlayPause() },
                            onPrevious = { engine.previous() },
                            onNext = { engine.next() },
                            onSeek = { engine.seekTo(it) },
                            onToggleShuffle = { engine.toggleShuffle() },
                            onCycleRepeat = { engine.cycleRepeat() },
                            onVolumeChange = { engine.setVolume(it) },
                            onToggleFavorite = { playbackState.currentTrack?.let(toggleFavorite) },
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
                                    onExpand = {},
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
            }
        }
    }
}
