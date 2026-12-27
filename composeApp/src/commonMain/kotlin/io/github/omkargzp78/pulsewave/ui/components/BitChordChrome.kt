/*
 * PulseWave — GPL-3.0
 * BitChord-inspired desktop chrome: sidebar, top transport bar with centered
 * capsule, horizontal album-art carousels, and right lyrics/queue drawer.
 */
package io.github.omkargzp78.pulsewave.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.omkargzp78.pulsewave.data.LrcParser
import io.github.omkargzp78.pulsewave.data.LyricsResult
import io.github.omkargzp78.pulsewave.model.BrowseCard
import io.github.omkargzp78.pulsewave.model.BrowseCardType
import io.github.omkargzp78.pulsewave.model.HomeShelf
import io.github.omkargzp78.pulsewave.model.NavTab
import io.github.omkargzp78.pulsewave.model.PlaybackState
import io.github.omkargzp78.pulsewave.model.Playlist
import io.github.omkargzp78.pulsewave.model.RepeatMode
import io.github.omkargzp78.pulsewave.model.ShelfItem
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.model.formatDuration
import io.github.omkargzp78.pulsewave.ui.icons.PulseIcons
import io.github.omkargzp78.pulsewave.ui.theme.BitChordAvatar
import kotlinx.coroutines.launch

enum class RightDrawerMode {
    NONE,
    LYRICS,
    QUEUE,
}

@Composable
fun BitChordTopBar(
    state: PlaybackState,
    canGoBack: Boolean,
    drawerMode: RightDrawerMode,
    onBack: () -> Unit,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSeek: (Long) -> Unit,
    onExpandNowPlaying: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleDrawer: (RightDrawerMode) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val track = state.currentTrack
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp),
        color = colors.surfaceContainer,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left: Logo + Back + Transport controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(0.32f),
            ) {
                Icon(
                    imageVector = PulseIcons.WaveLogo,
                    contentDescription = "PulseWave",
                    tint = colors.onSurface,
                    modifier = Modifier.size(26.dp).padding(end = 2.dp),
                )
                IconButton(onClick = onBack, enabled = canGoBack, modifier = Modifier.size(34.dp)) {
                    Icon(
                        PulseIcons.ArrowBack,
                        contentDescription = "Back",
                        tint = if (canGoBack) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onToggleShuffle, modifier = Modifier.size(32.dp)) {
                    Icon(
                        PulseIcons.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.shuffleEnabled) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
                IconButton(onClick = onPrevious, modifier = Modifier.size(32.dp)) {
                    Icon(PulseIcons.SkipPrevious, contentDescription = "Previous", tint = colors.onSurface, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onPlayPause, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (state.isPlaying) PulseIcons.Pause else PulseIcons.Play,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = colors.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(32.dp)) {
                    Icon(PulseIcons.SkipNext, contentDescription = "Next", tint = colors.onSurface, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onCycleRepeat, modifier = Modifier.size(32.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            PulseIcons.Repeat,
                            contentDescription = "Repeat",
                            tint = if (state.repeatMode != RepeatMode.OFF) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        if (state.repeatMode == RepeatMode.ONE) {
                            Text(
                                text = "1",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary,
                            )
                        }
                    }
                }
            }

            // Center: Signature BitChord Now-Playing Capsule (seekable!)
            Box(
                modifier = Modifier
                    .weight(0.40f)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 470.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceContainerHigh)
                        .border(1.dp, Color(0x1EFFFFFF), RoundedCornerShape(10.dp))
                        .clickable(enabled = track != null, onClick = onExpandNowPlaying),
                ) {
                    if (track == null) {
                        Icon(
                            imageVector = PulseIcons.MusicNote,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(18.dp).align(Alignment.Center),
                        )
                    } else {
                        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ArtworkThumb(track.artworkUrl, track.title, size = 28.dp, cornerRadius = 6.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (state.isBuffering) "Buffering…" else track.artist,
                                        fontSize = 10.sp,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (state.stats.bitrateKbps > 0) {
                                    Text(
                                        text = "${state.stats.bitrateKbps}k",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurface,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0x22FFFFFF))
                                            .padding(horizontal = 5.dp, vertical = 2.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                    text = "${formatDuration(state.positionMs)} / ${formatDuration(state.durationMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            SlimPillSlider(
                                value = progress,
                                onValueChange = { frac ->
                                    if (state.durationMs > 0L) onSeek((frac * state.durationMs).toLong())
                                },
                                enabled = state.durationMs > 0L,
                                trackHeight = 2.5.dp,
                                activeColor = colors.onSurface,
                                inactiveColor = Color(0x1FFFFFFF),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .padding(horizontal = 8.dp),
                            )
                        }
                    }
                }
            }

            // Right: Volume + Quality + Lyrics + Queue + Profile avatar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.weight(0.28f),
            ) {
                Icon(
                    PulseIcons.Volume,
                    contentDescription = "Volume",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                SlimPillSlider(
                    value = state.volume,
                    onValueChange = onVolumeChange,
                    trackHeight = 3.dp,
                    activeColor = Color.White,
                    inactiveColor = Color(0x38FFFFFF),
                    modifier = Modifier.width(86.dp),
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = onExpandNowPlaying,
                    enabled = track != null,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        PulseIcons.Headphones,
                        contentDescription = "Audio Stats",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(17.dp),
                    )
                }
                IconButton(
                    onClick = {
                        onToggleDrawer(if (drawerMode == RightDrawerMode.LYRICS) RightDrawerMode.NONE else RightDrawerMode.LYRICS)
                    },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        PulseIcons.Lyrics,
                        contentDescription = "Lyrics",
                        tint = if (drawerMode == RightDrawerMode.LYRICS) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.size(17.dp),
                    )
                }
                IconButton(
                    onClick = {
                        onToggleDrawer(if (drawerMode == RightDrawerMode.QUEUE) RightDrawerMode.NONE else RightDrawerMode.QUEUE)
                    },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        PulseIcons.Queue,
                        contentDescription = "Queue",
                        tint = if (drawerMode == RightDrawerMode.QUEUE) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(BitChordAvatar)
                        .clickable(onClick = onOpenSettings),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("P", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun BitChordSidebar(
    activeTab: NavTab,
    sidebarQuery: String,
    playlists: List<Playlist>,
    activePlaylistId: String?,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onSelectTab: (NavTab) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onCreatePlaylist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .width(226.dp)
            .fillMaxHeight()
            .background(colors.surface)
            .padding(horizontal = 10.dp, vertical = 12.dp),
    ) {
        // Search box matching BitChord-PC top-left input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surfaceVariant)
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                PulseIcons.Search,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (sidebarQuery.isEmpty()) {
                    Text("Search", fontSize = 13.sp, color = colors.onSurfaceVariant)
                }
                BasicTextField(
                    value = sidebarQuery,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = colors.onSurface, fontSize = 13.sp),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        SidebarItem(NavTab.HOME, PulseIcons.Home, activeTab == NavTab.HOME) { onSelectTab(NavTab.HOME) }
        SidebarItem(NavTab.EXPLORE, PulseIcons.Explore, activeTab == NavTab.EXPLORE) { onSelectTab(NavTab.EXPLORE) }
        SidebarItem(NavTab.LIBRARY, PulseIcons.Library, activeTab == NavTab.LIBRARY) { onSelectTab(NavTab.LIBRARY) }
        SidebarItem(NavTab.SEARCH, PulseIcons.Search, activeTab == NavTab.SEARCH) { onSelectTab(NavTab.SEARCH) }

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp), color = colors.outlineVariant)

        SidebarItem(NavTab.HISTORY, PulseIcons.History, activeTab == NavTab.HISTORY) { onSelectTab(NavTab.HISTORY) }
        SidebarItem(NavTab.DOWNLOADS, PulseIcons.Download, activeTab == NavTab.DOWNLOADS) { onSelectTab(NavTab.DOWNLOADS) }
        SidebarItem(NavTab.LOCAL, PulseIcons.Folder, activeTab == NavTab.LOCAL) { onSelectTab(NavTab.LOCAL) }

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp), color = colors.outlineVariant)

        // Playlists area
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("PLAYLISTS", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant, letterSpacing = 0.8.sp)
            IconButton(onClick = onCreatePlaylist, modifier = Modifier.size(22.dp)) {
                Icon(PulseIcons.Plus, contentDescription = "New playlist", tint = colors.onSurfaceVariant, modifier = Modifier.size(14.dp))
            }
        }
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (playlists.isEmpty()) {
                item {
                    Text(
                        text = "Your playlists will appear here",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    )
                }
            } else {
                items(playlists, key = { it.id }) { pl ->
                    val selected = activePlaylistId == pl.id
                    Text(
                        text = pl.name,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) colors.surfaceContainerHighest else Color.Transparent)
                            .clickable { onOpenPlaylist(pl) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp), color = colors.outlineVariant)
        SidebarItem(NavTab.SETTINGS, PulseIcons.Settings, activeTab == NavTab.SETTINGS) { onSelectTab(NavTab.SETTINGS) }
    }
}

@Composable
private fun SidebarItem(
    tab: NavTab,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) colors.surfaceContainerHighest else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = tab.label,
            tint = if (selected) colors.onSurface else colors.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = tab.label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) colors.onSurface else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ShelfCarouselSection(
    shelf: HomeShelf,
    currentTrackId: String?,
    onPlaySong: (List<Track>, Int) -> Unit,
    onOpenCard: (BrowseCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val shelfTracks = shelf.items.filterIsInstance<ShelfItem.SongItem>().map { it.track }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = shelf.title,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    onClick = {
                        scope.launch {
                            listState.animateScrollToItem((listState.firstVisibleItemIndex - 3).coerceAtLeast(0))
                        }
                    },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(PulseIcons.ChevronLeft, contentDescription = "Scroll left", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = {
                        scope.launch {
                            listState.animateScrollToItem((listState.firstVisibleItemIndex + 3).coerceAtMost(shelf.items.lastIndex.coerceAtLeast(0)))
                        }
                    },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(PulseIcons.ChevronRight, contentDescription = "Scroll right", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }

        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(shelf.items, key = { idx, item ->
                when (item) {
                    is ShelfItem.SongItem -> "s:$idx:${item.track.id}"
                    is ShelfItem.CardItem -> "c:$idx:${item.card.id}"
                }
            }) { _, item ->
                when (item) {
                    is ShelfItem.SongItem -> {
                        val t = item.track
                        val idx = shelfTracks.indexOfFirst { it.id == t.id }.coerceAtLeast(0)
                        ShelfSquareCard(
                            title = t.title,
                            subtitle = t.artist,
                            artworkUrl = t.artworkUrl,
                            isActive = t.id == currentTrackId,
                            onClick = { onPlaySong(shelfTracks, idx) },
                        )
                    }
                    is ShelfItem.CardItem -> {
                        val c = item.card
                        ShelfSquareCard(
                            title = c.title,
                            subtitle = c.subtitle.ifBlank { c.type.name.lowercase().replaceFirstChar { it.uppercase() } },
                            artworkUrl = c.artworkUrl,
                            isActive = false,
                            circular = c.type == BrowseCardType.ARTIST,
                            onClick = { onOpenCard(c) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfSquareCard(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    isActive: Boolean,
    circular: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Column(
        horizontalAlignment = if (circular) Alignment.CenterHorizontally else Alignment.Start,
        modifier = Modifier
            .width(168.dp)
            .clip(RoundedCornerShape(12.dp))
            .hoverable(interaction)
            .background(if (hovered) Color(0x0AFFFFFF) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(bottom = 6.dp),
    ) {
        Box {
            ArtworkThumb(
                artworkUrl = artworkUrl,
                title = title,
                size = 168.dp,
                cornerRadius = 10.dp,
                circular = circular,
            )
            // Subtle hover scrim + floating Play pill
            androidx.compose.animation.AnimatedVisibility(
                visible = hovered && !isActive,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(
                    modifier = Modifier
                        .size(168.dp)
                        .clip(if (circular) CircleShape else RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.28f)),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(PulseIcons.Play, contentDescription = "Play", tint = Color.Black, modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedEqualizerBars(isPlaying = true, color = Color.White, height = 13.dp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (isActive) colors.primary else colors.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun DesktopRightDrawer(
    mode: RightDrawerMode,
    state: PlaybackState,
    lyrics: LyricsResult,
    isLoadingLyrics: Boolean,
    lyricsOffsetMs: Long,
    onAdjustOffset: (Long) -> Unit,
    onSeek: (Long) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onRemoveQueueIndex: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .width(320.dp)
            .fillMaxHeight()
            .background(colors.surface)
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (mode == RightDrawerMode.LYRICS) "Synced Lyrics" else "Playing Next (${state.queue.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                Icon(PulseIcons.Close, contentDescription = "Close", tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
        }
        if (mode == RightDrawerMode.LYRICS) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                Text("Offset: ${lyricsOffsetMs / 1000.0}s", fontSize = 11.sp, color = colors.onSurfaceVariant)
                Text(
                    "-0.5s", fontSize = 11.sp, color = colors.primary,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(colors.surfaceVariant).clickable { onAdjustOffset(-500L) }.padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Text(
                    "+0.5s", fontSize = 11.sp, color = colors.primary,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(colors.surfaceVariant).clickable { onAdjustOffset(500L) }.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            HorizontalDivider(color = colors.outlineVariant)
            Spacer(Modifier.height(8.dp))
            when {
                isLoadingLyrics -> Text("Searching LRCLIB…", fontSize = 13.sp, color = colors.onSurfaceVariant)
                lyrics.synced.isNotEmpty() -> {
                    val active = LrcParser.activeLineIndex(lyrics.synced, state.positionMs + lyricsOffsetMs)
                    val ls = rememberLazyListState()
                    LaunchedEffect(active) { if (active >= 0) ls.animateScrollToItem((active - 2).coerceAtLeast(0)) }
                    LazyColumn(state = ls, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxHeight()) {
                        itemsIndexed(lyrics.synced) { idx, line ->
                            val isNow = idx == active
                            Text(
                                text = if (line.isGap) "♪  ♪  ♪" else line.text,
                                fontSize = if (isNow) 17.sp else 14.sp,
                                fontWeight = if (isNow) FontWeight.Bold else FontWeight.Medium,
                                color = if (isNow) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth().clickable { onSeek((line.timeMs - lyricsOffsetMs).coerceAtLeast(0L)) },
                            )
                        }
                    }
                }
                !lyrics.plainText.isNullOrBlank() -> LazyColumn {
                    item { Text(lyrics.plainText, fontSize = 14.sp, lineHeight = 22.sp, color = colors.onSurfaceVariant) }
                }
                else -> Text("No lyrics found for this track.", fontSize = 13.sp, color = colors.onSurfaceVariant)
            }
        } else {
            HorizontalDivider(color = colors.outlineVariant)
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(state.queue, key = { idx, t -> "q:$idx:${t.id}" }) { idx, item ->
                    TrackRow(
                        track = item,
                        isActive = idx == state.currentIndex,
                        isPlaying = state.isPlaying,
                        onClick = { onPlayQueueIndex(idx) },
                        trailing = {
                            IconButton(onClick = { onRemoveQueueIndex(idx) }, modifier = Modifier.size(28.dp)) {
                                Icon(PulseIcons.Trash, contentDescription = "Remove", tint = colors.onSurfaceVariant, modifier = Modifier.size(14.dp))
                            }
                        },
                    )
                }
            }
        }
    }
}
