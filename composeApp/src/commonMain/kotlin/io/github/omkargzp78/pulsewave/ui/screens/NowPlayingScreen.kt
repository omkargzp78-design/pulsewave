/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.omkargzp78.pulsewave.data.LrcParser
import io.github.omkargzp78.pulsewave.data.LyricsResult
import io.github.omkargzp78.pulsewave.model.PlaybackState
import io.github.omkargzp78.pulsewave.model.Playlist
import io.github.omkargzp78.pulsewave.model.RepeatMode
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.model.formatDuration
import io.github.omkargzp78.pulsewave.ui.components.ArtworkThumb
import io.github.omkargzp78.pulsewave.ui.components.SlimPillSlider
import io.github.omkargzp78.pulsewave.ui.components.TrackRow
import io.github.omkargzp78.pulsewave.ui.icons.PulseIcons
import kotlin.math.abs

private enum class NowPlayingTab(val label: String) {
    PLAYER("Player"),
    LYRICS("Lyrics"),
    QUEUE("Queue"),
}

fun dynamicAccentForTrack(track: Track?): Color {
    if (track == null) return Color(0xFFFF3B5C)
    val palette = listOf(
        Color(0xFFFF3B5C),
        Color(0xFF8B6BFF),
        Color(0xFF4FD1C5),
        Color(0xFF60A5FA),
        Color(0xFFF59E0B),
        Color(0xFFA78BFA),
        Color(0xFF34D399),
    )
    val key = "${track.artist}:${track.album.ifBlank { track.title }}"
    return palette[abs(key.hashCode()) % palette.size]
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NowPlayingScreen(
    state: PlaybackState,
    lyrics: LyricsResult,
    isLoadingLyrics: Boolean,
    lyricsOffsetMs: Long,
    isFavorite: Boolean,
    isDownloaded: Boolean,
    sleepTimerRemainingMin: Int?,
    playlists: List<Playlist>,
    accentColor: Color,
    isOledMode: Boolean,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onAdjustLyricsOffset: (Long) -> Unit,
    onAddTrackToPlaylist: (playlistId: String, track: Track) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onRemoveQueueIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack ?: return
    val colors = MaterialTheme.colorScheme
    var tab by remember { mutableStateOf(NowPlayingTab.PLAYER) }
    var desktopRightTab by remember { mutableStateOf(NowPlayingTab.LYRICS) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }

    val bgBrush = if (isOledMode) {
        Brush.verticalGradient(listOf(accentColor.copy(alpha = 0.16f), Color(0xFF000000), Color(0xFF000000)))
    } else {
        Brush.radialGradient(
            colors = listOf(accentColor.copy(alpha = 0.30f), Color(0xFF101014), Color(0xFF0A0A0D)),
            radius = 1200f,
        )
    }

    val statsPills: @Composable () -> Unit = {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                state.stats.sourceLabel,
                state.stats.codec.uppercase(),
                if (state.stats.bitrateKbps > 0) "${state.stats.bitrateKbps} kbps" else "LOCAL",
                state.stats.clientName,
                if (state.stats.usedIpv4) "IPv4" else "Dual-Stack",
            ).forEach { chip ->
                Text(
                    text = chip,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }

    val transportBlock: @Composable (Modifier) -> Unit = { mod ->
        Column(modifier = mod) {
            SlimPillSlider(
                value = if (state.durationMs > 0L) (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                onValueChange = { if (state.durationMs > 0L) onSeek((it * state.durationMs).toLong()) },
                enabled = state.durationMs > 0L,
                trackHeight = 4.dp,
                activeColor = Color.White,
                inactiveColor = Color.White.copy(alpha = 0.22f),
                alwaysShowThumb = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(state.positionMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                Text(if (state.isBuffering) "Buffering…" else formatDuration(state.durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(PulseIcons.Shuffle, contentDescription = "Shuffle", tint = if (state.shuffleEnabled) accentColor else Color.White.copy(alpha = 0.75f))
                }
                IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                    Icon(PulseIcons.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Box(
                    modifier = Modifier.size(62.dp).clip(CircleShape).background(Color.White).clickable(onClick = onPlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) PulseIcons.Pause else PulseIcons.Play,
                        contentDescription = "Play/Pause",
                        tint = Color.Black,
                        modifier = Modifier.size(30.dp),
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                    Icon(PulseIcons.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                IconButton(onClick = onCycleRepeat) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(PulseIcons.Repeat, contentDescription = "Repeat", tint = if (state.repeatMode != RepeatMode.OFF) accentColor else Color.White.copy(alpha = 0.75f))
                        if (state.repeatMode == RepeatMode.ONE) Text("1", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = accentColor)
                    }
                }
            }
        }
    }

    val actionPills: @Composable () -> Unit = {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (track.isStream) {
                FilterChip(
                    selected = isDownloaded,
                    onClick = { if (!isDownloaded) onDownloadTrack(track) },
                    label = { Text(if (isDownloaded) "Saved" else "Download") },
                    leadingIcon = { Icon(if (isDownloaded) PulseIcons.Check else PulseIcons.Download, contentDescription = null, modifier = Modifier.size(14.dp)) },
                )
            }
            FilterChip(
                selected = sleepTimerRemainingMin != null,
                onClick = { showSleepDialog = true },
                label = { Text(if (sleepTimerRemainingMin != null) "${sleepTimerRemainingMin}m" else "Sleep") },
                leadingIcon = { Icon(PulseIcons.Timer, contentDescription = null, modifier = Modifier.size(14.dp)) },
            )
            FilterChip(
                selected = state.playbackSpeed != 1.0f,
                onClick = {
                    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                    val next = speeds[(speeds.indexOfFirst { abs(it - state.playbackSpeed) < 0.05f } + 1) % speeds.size]
                    onSetPlaybackSpeed(next)
                },
                label = { Text("${state.playbackSpeed}×") },
            )
            FilterChip(
                selected = false,
                onClick = { showAddToPlaylist = true },
                label = { Text("Playlist") },
                leadingIcon = { Icon(PulseIcons.Plus, contentDescription = null, modifier = Modifier.size(14.dp)) },
            )
        }
    }

    val lyricsPane: @Composable (Modifier) -> Unit = { mod ->
        Column(modifier = mod) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                Text("Timing offset: ${lyricsOffsetMs / 1000.0}s", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.68f))
                Text(
                    "-0.5s", fontSize = 11.sp, color = Color.White,
                    modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable { onAdjustLyricsOffset(-500L) }.padding(horizontal = 8.dp, vertical = 3.dp),
                )
                Text(
                    "+0.5s", fontSize = 11.sp, color = Color.White,
                    modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable { onAdjustLyricsOffset(500L) }.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            if (isLoadingLyrics) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Searching LRCLIB for synced lyrics…", color = Color.White.copy(alpha = 0.65f))
                }
            } else if (lyrics.synced.isNotEmpty()) {
                val activeIndex = LrcParser.activeLineIndex(lyrics.synced, state.positionMs + lyricsOffsetMs)
                val listState = rememberLazyListState()
                LaunchedEffect(activeIndex) {
                    if (activeIndex >= 0) listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
                }
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    itemsIndexed(lyrics.synced) { idx, line ->
                        val isActive = idx == activeIndex
                        Text(
                            text = if (line.isGap) "♪  ♪  ♪" else line.text,
                            fontSize = if (isActive) 28.sp else 21.sp,
                            lineHeight = if (isActive) 34.sp else 27.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isActive) Color.White else Color.White.copy(alpha = 0.34f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSeek((line.timeMs - lyricsOffsetMs).coerceAtLeast(0L)) }
                                .padding(vertical = 2.dp),
                        )
                    }
                }
            } else if (!lyrics.plainText.isNullOrBlank()) {
                LazyColumn(contentPadding = PaddingValues(vertical = 18.dp)) {
                    item { Text(lyrics.plainText, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.88f), lineHeight = 28.sp) }
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No synced lyrics found on LRCLIB.", color = Color.White.copy(alpha = 0.65f), textAlign = TextAlign.Center)
                }
            }
        }
    }

    val queuePane: @Composable (Modifier) -> Unit = { mod ->
        LazyColumn(modifier = mod, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(state.queue, key = { idx, t -> "npq:$idx:${t.id}" }) { idx, item ->
                TrackRow(
                    track = item,
                    isActive = idx == state.currentIndex,
                    isPlaying = state.isPlaying,
                    onClick = { onPlayQueueIndex(idx) },
                    trailing = {
                        IconButton(onClick = { onRemoveQueueIndex(idx) }, modifier = Modifier.size(34.dp)) {
                            Icon(PulseIcons.Trash, contentDescription = "Remove", tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        }
                    },
                )
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(bgBrush).statusBarsPadding()) {
        val isWide = maxWidth >= 820.dp

        Column(modifier = Modifier.fillMaxSize().padding(horizontal = if (isWide) 40.dp else 22.dp, vertical = 14.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onClose) {
                    Icon(PulseIcons.ChevronDown, contentDescription = "Close", tint = Color.White)
                }
                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = desktopRightTab == NowPlayingTab.LYRICS, onClick = { desktopRightTab = NowPlayingTab.LYRICS }, label = { Text("Lyrics") })
                        FilterChip(selected = desktopRightTab == NowPlayingTab.QUEUE, onClick = { desktopRightTab = NowPlayingTab.QUEUE }, label = { Text("Queue (${state.queue.size})") })
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NowPlayingTab.entries.forEach { t ->
                            FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(t.label) })
                        }
                    }
                }
                IconButton(onClick = { showStats = !showStats }) {
                    Icon(PulseIcons.Headphones, contentDescription = "Stats for nerds", tint = if (showStats) accentColor else Color.White)
                }
            }

            if (isWide) {
                // True 2-column Desktop Now Playing (big art left + big Apple-Music-style lyrics right)
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(0.46f).widthIn(max = 430.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        ArtworkThumb(track.artworkUrl, track.title, size = 340.dp, cornerRadius = 18.dp)
                        Spacer(Modifier.height(22.dp))
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.headlineSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = buildString {
                                        append(track.artist)
                                        if (track.album.isNotBlank()) append(" • ${track.album}")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = onToggleFavorite) {
                                Icon(
                                    imageVector = if (isFavorite) PulseIcons.HeartFilled else PulseIcons.Heart,
                                    contentDescription = "Favorite",
                                    tint = if (isFavorite) accentColor else Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        transportBlock(Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        actionPills()
                        if (showStats) {
                            Spacer(Modifier.height(10.dp))
                            statsPills()
                        }
                    }

                    Box(modifier = Modifier.weight(0.54f).fillMaxHeight()) {
                        if (desktopRightTab == NowPlayingTab.LYRICS) {
                            lyricsPane(Modifier.fillMaxSize())
                        } else {
                            queuePane(Modifier.fillMaxSize())
                        }
                    }
                }
            } else {
                // Compact Android layout with wrapped Stats pills
                if (showStats) {
                    Spacer(Modifier.height(8.dp))
                    statsPills()
                }
                Spacer(Modifier.height(10.dp))
                when (tab) {
                    NowPlayingTab.PLAYER -> {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            ArtworkThumb(track.artworkUrl, track.title, size = 264.dp, cornerRadius = 18.dp)
                            Spacer(Modifier.height(22.dp))
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.headlineSmall, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = buildString {
                                            append(track.artist)
                                            if (track.album.isNotBlank()) append(" • ${track.album}")
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = onToggleFavorite) {
                                    Icon(
                                        imageVector = if (isFavorite) PulseIcons.HeartFilled else PulseIcons.Heart,
                                        contentDescription = "Favorite",
                                        tint = if (isFavorite) accentColor else Color.White.copy(alpha = 0.8f),
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            actionPills()
                        }
                    }
                    NowPlayingTab.LYRICS -> lyricsPane(Modifier.weight(1f).fillMaxWidth())
                    NowPlayingTab.QUEUE -> queuePane(Modifier.weight(1f).fillMaxWidth())
                }
                transportBlock(Modifier.fillMaxWidth().padding(bottom = 14.dp))
            }
        }
    }

    if (showAddToPlaylist) {
        AlertDialog(
            onDismissRequest = { showAddToPlaylist = false },
            title = { Text("Add to playlist") },
            text = {
                if (playlists.isEmpty()) Text("No playlists yet. Create one from the sidebar or Library.")
                else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    playlists.forEach { pl ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().clickable {
                                onAddTrackToPlaylist(pl.id, track)
                                showAddToPlaylist = false
                            },
                        ) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(pl.name, fontWeight = FontWeight.Medium)
                                Text("${pl.tracks.size} songs", color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddToPlaylist = false }) { Text("Close") } },
        )
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = { Text("Sleep Timer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(null to "Off", 15 to "15 minutes", 30 to "30 minutes", 45 to "45 minutes", 60 to "60 minutes").forEach { (mins, label) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().clickable {
                                onSetSleepTimer(mins)
                                showSleepDialog = false
                            },
                        ) {
                            Text(label, modifier = Modifier.padding(12.dp), fontWeight = FontWeight.Medium)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSleepDialog = false }) { Text("Close") } },
        )
    }
}
