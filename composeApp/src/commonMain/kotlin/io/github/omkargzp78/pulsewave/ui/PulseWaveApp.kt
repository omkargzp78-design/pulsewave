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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.AppSettings
import io.github.omkargzp78.pulsewave.model.NavTab
import io.github.omkargzp78.pulsewave.model.PlaybackState
import io.github.omkargzp78.pulsewave.model.RepeatMode
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.platform.platformDisplayName
import io.github.omkargzp78.pulsewave.ui.components.AndroidMiniPlayer
import io.github.omkargzp78.pulsewave.ui.components.DesktopPlayerBar
import io.github.omkargzp78.pulsewave.ui.icons.PulseIcons
import io.github.omkargzp78.pulsewave.ui.screens.HomeScreen
import io.github.omkargzp78.pulsewave.ui.screens.LibraryScreen
import io.github.omkargzp78.pulsewave.ui.screens.SearchScreen
import io.github.omkargzp78.pulsewave.ui.screens.SettingsScreen
import io.github.omkargzp78.pulsewave.ui.theme.PulseWaveTheme

private fun iconFor(tab: NavTab) = when (tab) {
    NavTab.HOME -> PulseIcons.Home
    NavTab.SEARCH -> PulseIcons.Search
    NavTab.LIBRARY -> PulseIcons.Library
    NavTab.SETTINGS -> PulseIcons.Settings
}

@Composable
fun PulseWaveApp() {
    var settings by remember { mutableStateOf(AppSettings()) }
    var activeTab by remember { mutableStateOf(NavTab.HOME) }
    var favorites by remember { mutableStateOf(emptySet<String>()) }
    var playbackState by remember { mutableStateOf(PlaybackState()) }
    val localTracks = remember { emptyList<Track>() }

    LaunchedEffect(Unit) {
        DebugLogger.i("App", "PulseWave started on ${platformDisplayName()}")
    }

    val toggleFavorite: (Track) -> Unit = { track ->
        favorites = if (track.id in favorites) favorites - track.id else favorites + track.id
    }

    val playQueue: (List<Track>, Int) -> Unit = { queue, index ->
        playbackState = playbackState.copy(
            queue = queue,
            currentIndex = index,
            isPlaying = true,
            positionMs = 0L,
            durationMs = queue.getOrNull(index)?.durationMs ?: 0L,
        )
    }

    val togglePlayPause: () -> Unit = {
        playbackState = playbackState.copy(isPlaying = !playbackState.isPlaying)
    }

    val skipNext: () -> Unit = {
        if (playbackState.queue.isNotEmpty()) {
            val next = (playbackState.currentIndex + 1) % playbackState.queue.size
            playbackState = playbackState.copy(
                currentIndex = next,
                positionMs = 0L,
                durationMs = playbackState.queue[next].durationMs,
            )
        }
    }

    val skipPrev: () -> Unit = {
        if (playbackState.queue.isNotEmpty()) {
            val prev = if (playbackState.currentIndex <= 0) playbackState.queue.lastIndex else playbackState.currentIndex - 1
            playbackState = playbackState.copy(
                currentIndex = prev,
                positionMs = 0L,
                durationMs = playbackState.queue[prev].durationMs,
            )
        }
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
                            favorites = favorites,
                            currentTrackId = playbackState.currentTrack?.id,
                            onPlayQueue = playQueue,
                            onToggleFavorite = toggleFavorite,
                            onNavigateSearch = { activeTab = NavTab.SEARCH },
                            modifier = mod,
                        )
                        NavTab.SEARCH -> SearchScreen(
                            localTracks = localTracks,
                            favorites = favorites,
                            currentTrackId = playbackState.currentTrack?.id,
                            onPlayQueue = playQueue,
                            onToggleFavorite = toggleFavorite,
                            modifier = mod,
                        )
                        NavTab.LIBRARY -> LibraryScreen(
                            localTracks = localTracks,
                            favorites = favorites,
                            currentTrackId = playbackState.currentTrack?.id,
                            onRefreshLocal = { DebugLogger.i("Library", "Rescan requested") },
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
                    // Windows / wide layout: Left NavigationRail + full bottom player bar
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
                                        icon = {
                                            Icon(
                                                imageVector = iconFor(tab),
                                                contentDescription = tab.label,
                                            )
                                        },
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
                            onPlayPause = togglePlayPause,
                            onPrevious = skipPrev,
                            onNext = skipNext,
                            onSeek = { playbackState = playbackState.copy(positionMs = it) },
                            onToggleShuffle = {
                                playbackState = playbackState.copy(shuffleEnabled = !playbackState.shuffleEnabled)
                            },
                            onCycleRepeat = {
                                val next = when (playbackState.repeatMode) {
                                    RepeatMode.OFF -> RepeatMode.ALL
                                    RepeatMode.ALL -> RepeatMode.ONE
                                    RepeatMode.ONE -> RepeatMode.OFF
                                }
                                playbackState = playbackState.copy(repeatMode = next)
                            },
                            onVolumeChange = { playbackState = playbackState.copy(volume = it) },
                            onToggleFavorite = { playbackState.currentTrack?.let(toggleFavorite) },
                        )
                    }
                } else {
                    // Android / compact layout: docked mini-player + bottom navigation bar
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        bottomBar = {
                            Column(modifier = Modifier.navigationBarsPadding()) {
                                AndroidMiniPlayer(
                                    state = playbackState,
                                    onExpand = {},
                                    onPlayPause = togglePlayPause,
                                    onNext = skipNext,
                                )
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp,
                                ) {
                                    NavTab.entries.forEach { tab ->
                                        NavigationBarItem(
                                            selected = activeTab == tab,
                                            onClick = { activeTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = iconFor(tab),
                                                    contentDescription = tab.label,
                                                )
                                            },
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
