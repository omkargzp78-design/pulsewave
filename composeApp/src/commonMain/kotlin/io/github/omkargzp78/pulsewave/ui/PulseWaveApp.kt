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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.omkargzp78.pulsewave.data.LrcLibClient
import io.github.omkargzp78.pulsewave.data.LyricsResult
import io.github.omkargzp78.pulsewave.data.PersistedState
import io.github.omkargzp78.pulsewave.data.PulseWaveStore
import io.github.omkargzp78.pulsewave.data.StreamResolver
import io.github.omkargzp78.pulsewave.data.YouTubeMusicSource
import io.github.omkargzp78.pulsewave.data.deleteLocalDownloadFile
import io.github.omkargzp78.pulsewave.data.downloadUrlToLocalFile
import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.AppSettings
import io.github.omkargzp78.pulsewave.model.BrowseCard
import io.github.omkargzp78.pulsewave.model.CollectionDetail
import io.github.omkargzp78.pulsewave.model.DownloadedTrack
import io.github.omkargzp78.pulsewave.model.HistoryEntry
import io.github.omkargzp78.pulsewave.model.HomeShelf
import io.github.omkargzp78.pulsewave.model.MoodGenreChip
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
import io.github.omkargzp78.pulsewave.ui.components.BitChordSidebar
import io.github.omkargzp78.pulsewave.ui.components.BitChordTopBar
import io.github.omkargzp78.pulsewave.ui.components.DesktopRightDrawer
import io.github.omkargzp78.pulsewave.ui.components.RightDrawerMode
import io.github.omkargzp78.pulsewave.ui.icons.PulseIcons
import io.github.omkargzp78.pulsewave.ui.screens.CollectionScreen
import io.github.omkargzp78.pulsewave.ui.screens.DownloadsScreen
import io.github.omkargzp78.pulsewave.ui.screens.ExploreScreen
import io.github.omkargzp78.pulsewave.ui.screens.HistoryScreen
import io.github.omkargzp78.pulsewave.ui.screens.HomeScreen
import io.github.omkargzp78.pulsewave.ui.screens.LibraryScreen
import io.github.omkargzp78.pulsewave.ui.screens.NowPlayingScreen
import io.github.omkargzp78.pulsewave.ui.screens.SearchScreen
import io.github.omkargzp78.pulsewave.ui.screens.SettingsScreen
import io.github.omkargzp78.pulsewave.ui.screens.dynamicAccentForTrack
import io.github.omkargzp78.pulsewave.ui.theme.PulseWaveTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class PlaybackCommandBridge {
    var onTogglePlayPause: (() -> Unit)? = null
    var onNext: (() -> Unit)? = null
    var onPrevious: (() -> Unit)? = null
    var onVolumeDelta: ((Float) -> Unit)? = null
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
    var history by remember { mutableStateOf(initialStore.history) }
    var downloads by remember { mutableStateOf(initialStore.downloads) }
    var lyricsOffsets by remember { mutableStateOf(initialStore.lyricsOffsetsMs) }
    var activeDownloadProgress by remember { mutableStateOf(emptyMap<String, Float>()) }

    val favoriteIds = remember(favoriteTracks) { favoriteTracks.map { it.id }.toSet() }
    val downloadedIds = remember(downloads) { downloads.map { it.track.id }.toSet() }
    val downloadLookup = remember(downloads) { downloads.associate { it.track.id to it.localPath } }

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
            player.streamUrlResolver = { track, forceRefresh -> streamResolver.resolve(track, forceRefresh) }
            player.setPlaybackSpeed(settings.playbackSpeed)
            player.setSkipSilence(settings.skipSilenceEnabled)
        }
    }
    val localScanner = remember { createLocalMusicScanner() }
    val playbackState by engine.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(NavTab.HOME) }
    var sidebarQuery by remember { mutableStateOf("") }
    var submittedSearchQuery by remember { mutableStateOf("") }
    var drawerMode by remember { mutableStateOf(RightDrawerMode.NONE) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    var localTracks by remember { mutableStateOf(emptyList<Track>()) }
    var homeShelves by remember { mutableStateOf(emptyList<HomeShelf>()) }
    var isLoadingHome by remember { mutableStateOf(false) }

    var exploreShelves by remember { mutableStateOf(emptyList<HomeShelf>()) }
    var exploreMoods by remember { mutableStateOf(emptyList<MoodGenreChip>()) }
    var selectedMood by remember { mutableStateOf<String?>(null) }
    var isLoadingExplore by remember { mutableStateOf(false) }

    var activeCollection by remember { mutableStateOf<CollectionDetail?>(null) }
    var isLoadingCollection by remember { mutableStateOf(false) }
    var activePlaylistId by remember { mutableStateOf<String?>(null) }

    var lyrics by remember { mutableStateOf(LyricsResult()) }
    var isLoadingLyrics by remember { mutableStateOf(false) }
    var sleepTimerRemainingMin by remember { mutableStateOf<Int?>(null) }

    val persistNow: () -> Unit = {
        PulseWaveStore.save(
            PersistedState(
                settings = settings,
                favoriteTracks = favoriteTracks,
                playlists = playlists,
                history = history,
                downloads = downloads,
                lyricsOffsetsMs = lyricsOffsets,
            ),
        )
    }

    LaunchedEffect(downloadLookup) {
        engine.localDownloadLookup = { id -> downloadLookup[id] }
    }

    LaunchedEffect(settings.autoplayEnabled) {
        engine.onTrackStarted = { track ->
            val entry = HistoryEntry(track = track, playedAtMs = currentEpochMillis())
            history = (listOf(entry) + history.filterNot { it.track.id == track.id }).take(200)
            persistNow()
        }
        engine.onQueueAlmostEnded = { track ->
            if (settings.autoplayEnabled && track.isStream) {
                scope.launch {
                    val related = ytSource.fetchUpNext(track.uri)
                    if (related.isNotEmpty()) {
                        engine.appendToQueue(related)
                        DebugLogger.i("Autoplay", "Appended ${related.size} related tracks")
                    }
                }
            }
        }
    }

    // Sleep timer countdown
    LaunchedEffect(sleepTimerRemainingMin) {
        val mins = sleepTimerRemainingMin ?: return@LaunchedEffect
        if (mins <= 0) {
            engine.pause()
            sleepTimerRemainingMin = null
            snackbarHostState.showSnackbar("Sleep timer paused playback")
        } else {
            delay(60_000L)
            sleepTimerRemainingMin = mins - 1
        }
    }

    DisposableEffect(engine) {
        commandBridge?.onTogglePlayPause = { engine.togglePlayPause() }
        commandBridge?.onNext = { engine.next() }
        commandBridge?.onPrevious = { engine.previous() }
        commandBridge?.onVolumeDelta = { d -> engine.setVolume((engine.state.value.volume + d).coerceIn(0f, 1f)) }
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
            if (granted) scope.launch { localTracks = localScanner.scanLocalTracks() }
            else DebugLogger.w("Library", "Audio permission denied")
        }
    }

    val refreshHome: () -> Unit = {
        scope.launch {
            isLoadingHome = true
            homeShelves = ytSource.fetchHomeShelves()
            isLoadingHome = false
        }
    }

    val loadExplore: () -> Unit = {
        scope.launch {
            isLoadingExplore = true
            selectedMood = null
            val res = ytSource.fetchExplore()
            exploreShelves = res.shelves
            exploreMoods = res.moods
            isLoadingExplore = false
        }
    }

    val openCard: (BrowseCard) -> Unit = { card ->
        activePlaylistId = null
        isLoadingCollection = true
        activeCollection = CollectionDetail(card.id, card.title, card.subtitle, card.artworkUrl)
        scope.launch {
            activeCollection = ytSource.browseCollection(card.id)
            isLoadingCollection = false
        }
    }

    val openPlaylistDetail: (Playlist) -> Unit = { pl ->
        activePlaylistId = pl.id
        isLoadingCollection = false
        activeCollection = CollectionDetail(pl.id, pl.name, "Custom Playlist", pl.tracks.firstOrNull()?.artworkUrl, pl.tracks)
    }

    val downloadTrack: (Track) -> Unit = { track ->
        if (track.isStream && track.id !in downloadedIds && track.id !in activeDownloadProgress) {
            scope.launch {
                activeDownloadProgress = activeDownloadProgress + (track.id to 0f)
                val stream = streamResolver.resolve(track, forceRefresh = false)
                if (stream == null) {
                    activeDownloadProgress = activeDownloadProgress - track.id
                    snackbarHostState.showSnackbar("Download failed: could not resolve ${track.title}")
                    return@launch
                }
                val safeName = "${track.id.replace(":", "_")}.m4a"
                val result = downloadUrlToLocalFile(stream.url, stream.headers, safeName) { pct ->
                    activeDownloadProgress = activeDownloadProgress + (track.id to pct)
                }
                activeDownloadProgress = activeDownloadProgress - track.id
                if (result != null) {
                    val dl = DownloadedTrack(track, result.first, result.second, currentEpochMillis())
                    downloads = listOf(dl) + downloads.filterNot { it.track.id == track.id }
                    persistNow()
                    snackbarHostState.showSnackbar("Downloaded ${track.title}")
                } else {
                    snackbarHostState.showSnackbar("Download failed for ${track.title}")
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        DebugLogger.i("App", "PulseWave v1.2.0 started on ${platformDisplayName()}")
        if (hasLocalAudioPermission()) localTracks = localScanner.scanLocalTracks() else refreshLocal()
        refreshHome()
    }

    LaunchedEffect(activeTab) {
        if (activeTab == NavTab.EXPLORE && exploreShelves.isEmpty() && !isLoadingExplore) {
            loadExplore()
        }
    }

    val currentTrack = playbackState.currentTrack
    LaunchedEffect(currentTrack?.id) {
        if (currentTrack == null) { lyrics = LyricsResult(); return@LaunchedEffect }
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
        favoriteTracks = if (track.id in favoriteIds) favoriteTracks.filterNot { it.id == track.id }
        else listOf(track) + favoriteTracks
        persistNow()
    }

    val createPlaylist: (String) -> Unit = { name ->
        playlists = playlists + Playlist(id = "pl:${currentEpochMillis()}", name = name)
        persistNow()
    }

    val deletePlaylist: (String) -> Unit = { id ->
        playlists = playlists.filterNot { it.id == id }
        if (activePlaylistId == id) { activePlaylistId = null; activeCollection = null }
        persistNow()
    }

    val addTrackToPlaylist: (String, Track) -> Unit = { playlistId, track ->
        playlists = playlists.map { pl ->
            if (pl.id == playlistId && pl.tracks.none { it.id == track.id }) pl.copy(tracks = pl.tracks + track) else pl
        }
        persistNow()
        scope.launch { snackbarHostState.showSnackbar("Added to playlist") }
    }

    val updateSettings: (AppSettings) -> Unit = { next ->
        settings = next
        engine.setPlaybackSpeed(next.playbackSpeed)
        engine.setSkipSilence(next.skipSilenceEnabled)
        persistNow()
    }

    val playQueue: (List<Track>, Int) -> Unit = { queue, index -> engine.setQueueAndPlay(queue, index) }
    val currentOffsetMs = currentTrack?.let { lyricsOffsets[it.id] } ?: 0L
    val adjustOffset: (Long) -> Unit = { delta ->
        currentTrack?.let { t ->
            lyricsOffsets = lyricsOffsets + (t.id to (currentOffsetMs + delta).coerceIn(-10_000L, 10_000L))
            persistNow()
        }
    }

    val dynamicAccent = remember(currentTrack?.id) { dynamicAccentForTrack(currentTrack) }

    PulseWaveTheme(themeMode = settings.themeMode, accentColor = dynamicAccent) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useDesktopLayout = maxWidth >= 760.dp

                val mainContent: @Composable (Modifier) -> Unit = { mod ->
                    if (activeCollection != null || isLoadingCollection) {
                        CollectionScreen(
                            detail = activeCollection,
                            isLoading = isLoadingCollection,
                            favoriteIds = favoriteIds,
                            downloadedIds = downloadedIds,
                            currentTrackId = currentTrack?.id,
                            onBack = { activeCollection = null; activePlaylistId = null },
                            onPlayQueue = playQueue,
                            onToggleFavorite = toggleFavorite,
                            onDownloadTrack = downloadTrack,
                            modifier = mod,
                        )
                    } else when (activeTab) {
                        NavTab.HOME -> HomeScreen(
                            shelves = homeShelves,
                            localTracks = localTracks,
                            isLoading = isLoadingHome,
                            currentTrackId = currentTrack?.id,
                            onPlayQueue = playQueue,
                            onOpenCard = openCard,
                            onRefresh = refreshHome,
                            onNavigateSearch = { activeTab = NavTab.SEARCH },
                            modifier = mod,
                        )
                        NavTab.EXPLORE -> ExploreScreen(
                            shelves = exploreShelves,
                            moods = exploreMoods,
                            isLoading = isLoadingExplore,
                            selectedMood = selectedMood,
                            currentTrackId = currentTrack?.id,
                            onSelectMood = { chip ->
                                selectedMood = chip.title
                                scope.launch {
                                    isLoadingExplore = true
                                    exploreShelves = ytSource.browseMoodGenre(chip.title, chip.params)
                                    isLoadingExplore = false
                                }
                            },
                            onResetExplore = loadExplore,
                            onPlayQueue = playQueue,
                            onOpenCard = openCard,
                            modifier = mod,
                        )
                        NavTab.SEARCH -> SearchScreen(
                            initialQuery = submittedSearchQuery,
                            localTracks = localTracks,
                            favorites = favoriteIds,
                            downloadedIds = downloadedIds,
                            currentTrackId = currentTrack?.id,
                            onSearchOnline = { q, f -> ytSource.search(q, f) },
                            onFetchSuggestions = { ytSource.fetchSearchSuggestions(it) },
                            onOpenCard = openCard,
                            onDownloadTrack = downloadTrack,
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
                        NavTab.HISTORY -> HistoryScreen(
                            entries = history,
                            favoriteIds = favoriteIds,
                            currentTrackId = currentTrack?.id,
                            onPlayQueue = playQueue,
                            onToggleFavorite = toggleFavorite,
                            onClearHistory = { history = emptyList(); persistNow() },
                            modifier = mod,
                        )
                        NavTab.DOWNLOADS -> DownloadsScreen(
                            downloads = downloads,
                            activeProgress = activeDownloadProgress,
                            favoriteIds = favoriteIds,
                            currentTrackId = currentTrack?.id,
                            onPlayQueue = playQueue,
                            onToggleFavorite = toggleFavorite,
                            onDeleteDownload = { dl ->
                                deleteLocalDownloadFile(dl.localPath)
                                downloads = downloads.filterNot { it.track.id == dl.track.id }
                                persistNow()
                            },
                            onExploreClick = { activeCollection = null; activeTab = NavTab.EXPLORE },
                            modifier = mod,
                        )
                        NavTab.LOCAL -> LibraryScreen(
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
                            BitChordTopBar(
                                state = playbackState,
                                canGoBack = activeCollection != null,
                                drawerMode = drawerMode,
                                onBack = { activeCollection = null; activePlaylistId = null },
                                onToggleShuffle = { engine.toggleShuffle() },
                                onPrevious = { engine.previous() },
                                onPlayPause = { engine.togglePlayPause() },
                                onNext = { engine.next() },
                                onCycleRepeat = { engine.cycleRepeat() },
                                onSeek = { engine.seekTo(it) },
                                onExpandNowPlaying = { if (currentTrack != null) showNowPlaying = true },
                                onVolumeChange = { engine.setVolume(it) },
                                onToggleDrawer = { drawerMode = it },
                                onOpenSettings = { activeCollection = null; activeTab = NavTab.SETTINGS },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                BitChordSidebar(
                                    activeTab = activeTab,
                                    sidebarQuery = sidebarQuery,
                                    playlists = playlists,
                                    activePlaylistId = activePlaylistId,
                                    onQueryChange = { sidebarQuery = it },
                                    onSubmitSearch = {
                                        if (sidebarQuery.isNotBlank()) {
                                            activeCollection = null
                                            submittedSearchQuery = sidebarQuery.trim()
                                            activeTab = NavTab.SEARCH
                                        }
                                    },
                                    onSelectTab = { tab ->
                                        activeCollection = null
                                        activePlaylistId = null
                                        activeTab = tab
                                    },
                                    onOpenPlaylist = openPlaylistDetail,
                                    onCreatePlaylist = { showCreatePlaylistDialog = true },
                                )
                                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Box(
                                    modifier = Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.background),
                                ) {
                                    mainContent(Modifier.fillMaxSize())
                                    SnackbarHost(
                                        hostState = snackbarHostState,
                                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                                    )
                                }
                                if (drawerMode != RightDrawerMode.NONE) {
                                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    DesktopRightDrawer(
                                        mode = drawerMode,
                                        state = playbackState,
                                        lyrics = lyrics,
                                        isLoadingLyrics = isLoadingLyrics,
                                        lyricsOffsetMs = currentOffsetMs,
                                        onAdjustOffset = adjustOffset,
                                        onSeek = { engine.seekTo(it) },
                                        onPlayQueueIndex = { idx -> engine.setQueueAndPlay(playbackState.queue, idx) },
                                        onRemoveQueueIndex = { idx -> engine.removeFromQueue(idx) },
                                        onClose = { drawerMode = RightDrawerMode.NONE },
                                    )
                                }
                            }
                        }
                    } else {
                        // Android compact layout with access to every page
                        Scaffold(
                            containerColor = MaterialTheme.colorScheme.background,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            topBar = {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (activeCollection != null) {
                                            IconButton(onClick = { activeCollection = null }, modifier = Modifier.size(34.dp)) {
                                                Icon(PulseIcons.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
                                            }
                                        } else {
                                            Icon(PulseIcons.WaveLogo, contentDescription = null, modifier = Modifier.size(22.dp))
                                        }
                                        Text("PulseWave", fontWeight = FontWeight.Bold)
                                    }
                                    Row {
                                        IconButton(onClick = { activeCollection = null; activeTab = NavTab.HISTORY }, modifier = Modifier.size(36.dp)) {
                                            Icon(PulseIcons.History, contentDescription = "History", modifier = Modifier.size(19.dp))
                                        }
                                        IconButton(onClick = { activeCollection = null; activeTab = NavTab.DOWNLOADS }, modifier = Modifier.size(36.dp)) {
                                            Icon(PulseIcons.Download, contentDescription = "Downloads", modifier = Modifier.size(19.dp))
                                        }
                                        IconButton(onClick = { activeCollection = null; activeTab = NavTab.SETTINGS }, modifier = Modifier.size(36.dp)) {
                                            Icon(PulseIcons.Settings, contentDescription = "Settings", modifier = Modifier.size(19.dp))
                                        }
                                    }
                                }
                            },
                            bottomBar = {
                                Column(modifier = Modifier.navigationBarsPadding()) {
                                    AndroidMiniPlayer(
                                        state = playbackState,
                                        onExpand = { if (currentTrack != null) showNowPlaying = true },
                                        onPlayPause = { engine.togglePlayPause() },
                                        onNext = { engine.next() },
                                    )
                                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                                        listOf(
                                            NavTab.HOME to PulseIcons.Home,
                                            NavTab.EXPLORE to PulseIcons.Explore,
                                            NavTab.SEARCH to PulseIcons.Search,
                                            NavTab.LIBRARY to PulseIcons.Library,
                                        ).forEach { (tab, icon) ->
                                            NavigationBarItem(
                                                selected = activeTab == tab && activeCollection == null,
                                                onClick = { activeCollection = null; activeTab = tab },
                                                icon = { Icon(icon, contentDescription = tab.label) },
                                                label = { Text(tab.label) },
                                            )
                                        }
                                    }
                                }
                            },
                        ) { padding ->
                            mainContent(Modifier.fillMaxSize().padding(padding))
                        }
                    }

                    AnimatedVisibility(
                        visible = showNowPlaying && currentTrack != null,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                    ) {
                        NowPlayingScreen(
                            state = playbackState,
                            lyrics = lyrics,
                            isLoadingLyrics = isLoadingLyrics,
                            lyricsOffsetMs = currentOffsetMs,
                            isFavorite = currentTrack?.id in favoriteIds,
                            isDownloaded = currentTrack?.id in downloadedIds,
                            sleepTimerRemainingMin = sleepTimerRemainingMin,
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
                            onDownloadTrack = downloadTrack,
                            onSetPlaybackSpeed = { s -> updateSettings(settings.copy(playbackSpeed = s)) },
                            onSetSleepTimer = { sleepTimerRemainingMin = it },
                            onAdjustLyricsOffset = adjustOffset,
                            onAddTrackToPlaylist = addTrackToPlaylist,
                            onPlayQueueIndex = { idx -> engine.setQueueAndPlay(playbackState.queue, idx) },
                            onRemoveQueueIndex = { idx -> engine.removeFromQueue(idx) },
                        )
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("New Playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Playlist name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(onClick = {
                    val name = newPlaylistName.trim()
                    if (name.isNotEmpty()) { createPlaylist(name); newPlaylistName = ""; showCreatePlaylistDialog = false }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancel") } },
        )
    }
}
