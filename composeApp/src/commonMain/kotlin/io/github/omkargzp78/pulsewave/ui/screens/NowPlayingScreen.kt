/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import io.github.omkargzp78.pulsewave.ui.components.TrackRow
import io.github.omkargzp78.pulsewave.ui.icons.PulseIcons
import kotlin.math.abs

private enum class NowPlayingTab(val label: String) {
    PLAYER("Player"),
    LYRICS("Lyrics"),
    QUEUE("Queue"),
}

/**
 * Generates a tasteful dynamic accent color for the current track without
 * running heavy full-screen blur shaders or platform-specific bitmap APIs.
 */
fun dynamicAccentForTrack(track: Track?): Color {
    if (track == null) return Color(0xFF8B6BFF)
    val palette = listOf(
        Color(0xFF8B6BFF),
        Color(0xFF4FD1C5),
        Color(0xFFFF7A90),
        Color(0xFF60A5FA),
        Color(0xFFF59E0B),
        Color(0xFFA78BFA),
        Color(0xFF34D399),
    )
    val key = "${track.artist}:${track.album.ifBlank { track.title }}"
    return palette[abs(key.hashCode()) % palette.size]
}

@Composable
fun NowPlayingScreen(
    state: PlaybackState,
    lyrics: LyricsResult,
    isLoadingLyrics: Boolean,
    isFavorite: Boolean,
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
    onAddTrackToPlaylist: (playlistId: String, track: Track) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onRemoveQueueIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack ?: return
    val colors = MaterialTheme.colorScheme
    var tab by remember { mutableStateOf(NowPlayingTab.PLAYER) }
    var showAddToPlaylist by remember { mutableStateOf(false) }

    val bgBrush = if (isOledMode) {
        // Pure Black OLED keeps background #000000 with only a subtle top accent wash
        Brush.verticalGradient(
            listOf(accentColor.copy(alpha = 0.16f), Color(0xFF000000), Color(0xFF000000)),
        )
    } else {
        Brush.verticalGradient(
            listOf(accentColor.copy(alpha = 0.24f), colors.background, colors.background),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = PulseIcons.ChevronDown,
                        contentDescription = "Close Now Playing",
                        tint = colors.onBackground,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NowPlayingTab.entries.forEach { t ->
                        FilterChip(
                            selected = tab == t,
                            onClick = { tab = t },
                            label = { Text(t.label) },
                        )
                    }
                }
                IconButton(onClick = { showAddToPlaylist = true }) {
                    Icon(
                        imageVector = PulseIcons.Plus,
                        contentDescription = "Add to playlist",
                        tint = colors.onBackground,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            when (tab) {
                NowPlayingTab.PLAYER -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        ArtworkThumb(
                            artworkUrl = track.artworkUrl,
                            title = track.title,
                            size = 260.dp,
                            cornerRadius = 22.dp,
                        )
                        Spacer(Modifier.height(26.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onBackground,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = buildString {
                                        append(track.artist)
                                        if (track.album.isNotBlank()) append(" • ${track.album}")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = onToggleFavorite) {
                                Icon(
                                    imageVector = if (isFavorite) PulseIcons.HeartFilled else PulseIcons.Heart,
                                    contentDescription = "Favorite",
                                    tint = if (isFavorite) accentColor else colors.onSurfaceVariant,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                    }
                }

                NowPlayingTab.LYRICS -> {
                    SyncedLyricsView(
                        lyrics = lyrics,
                        isLoading = isLoadingLyrics,
                        positionMs = state.positionMs,
                        accentColor = accentColor,
                        onSeek = onSeek,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }

                NowPlayingTab.QUEUE -> {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(state.queue, key = { idx, t -> "$idx:${t.id}" }) { idx, item ->
                            TrackRow(
                                track = item,
                                isActive = idx == state.currentIndex,
                                onClick = { onPlayQueueIndex(idx) },
                                trailing = {
                                    IconButton(
                                        onClick = { onRemoveQueueIndex(idx) },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            imageVector = PulseIcons.Trash,
                                            contentDescription = "Remove from queue",
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Transport bar shared across all 3 Now-Playing views
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
                Slider(
                    value = if (state.durationMs > 0L) {
                        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f,
                    onValueChange = { frac ->
                        if (state.durationMs > 0L) onSeek((frac * state.durationMs).toLong())
                    },
                    enabled = state.durationMs > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = colors.outlineVariant,
                    ),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatDuration(state.positionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        text = if (state.isBuffering) "Buffering…" else formatDuration(state.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onToggleShuffle) {
                        Icon(
                            imageVector = PulseIcons.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (state.shuffleEnabled) accentColor else colors.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = PulseIcons.SkipPrevious,
                            contentDescription = "Previous",
                            tint = colors.onBackground,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                            .clickable(onClick = onPlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) PulseIcons.Pause else PulseIcons.Play,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = Color(0xFF0A0A0A),
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = PulseIcons.SkipNext,
                            contentDescription = "Next",
                            tint = colors.onBackground,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    IconButton(onClick = onCycleRepeat) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = PulseIcons.Repeat,
                                contentDescription = "Repeat",
                                tint = if (state.repeatMode != RepeatMode.OFF) accentColor else colors.onSurfaceVariant,
                            )
                            if (state.repeatMode == RepeatMode.ONE) {
                                Text(
                                    text = "1",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddToPlaylist) {
        AlertDialog(
            onDismissRequest = { showAddToPlaylist = false },
            title = { Text("Add to playlist") },
            text = {
                if (playlists.isEmpty()) {
                    Text("No custom playlists yet. Create one in Library.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        playlists.forEach { pl ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddTrackToPlaylist(pl.id, track)
                                        showAddToPlaylist = false
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(pl.name, fontWeight = FontWeight.Medium)
                                    Text("${pl.tracks.size} songs", color = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddToPlaylist = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun SyncedLyricsView(
    lyrics: LyricsResult,
    isLoading: Boolean,
    positionMs: Long,
    accentColor: Color,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    if (isLoading) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("Searching LRCLIB for synced lyrics…", color = colors.onSurfaceVariant)
        }
        return
    }

    if (lyrics.synced.isNotEmpty()) {
        val activeIndex = LrcParser.activeLineIndex(lyrics.synced, positionMs)
        val listState = rememberLazyListState()

        LaunchedEffect(activeIndex) {
            if (activeIndex >= 0) {
                listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
            }
        }

        LazyColumn(
            state = listState,
            modifier = modifier,
            contentPadding = PaddingValues(vertical = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(lyrics.synced, key = { idx, line -> "$idx:${line.timeMs}" }) { idx, line ->
                val isActive = idx == activeIndex
                Text(
                    text = if (line.isGap) "♪  ♪  ♪" else line.text,
                    style = if (isActive) {
                        MaterialTheme.typography.headlineSmall
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (isActive) accentColor else colors.onSurfaceVariant.copy(alpha = 0.58f),
                    textAlign = TextAlign.Start,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSeek(line.timeMs) }
                        .padding(vertical = 2.dp),
                )
            }
            item {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Lyrics via ${lyrics.source}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant.copy(alpha = 0.5f),
                )
            }
        }
    } else if (!lyrics.plainText.isNullOrBlank()) {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(vertical = 20.dp),
        ) {
            item {
                Text(
                    text = lyrics.plainText,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground.copy(alpha = 0.9f),
                    lineHeight = 28.sp,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Plain lyrics via ${lyrics.source}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant.copy(alpha = 0.5f),
                )
            }
        }
    } else {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = "No synced lyrics found on LRCLIB for this track.",
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
