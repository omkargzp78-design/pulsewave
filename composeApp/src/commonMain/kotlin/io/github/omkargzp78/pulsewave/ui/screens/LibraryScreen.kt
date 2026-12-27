/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.omkargzp78.pulsewave.model.Playlist
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.ui.components.TrackRow
import io.github.omkargzp78.pulsewave.ui.icons.PulseIcons

private enum class LibraryFilter(val label: String) {
    LOCAL("Local"),
    FAVORITES("Favorites"),
    PLAYLISTS("Playlists"),
}

@Composable
fun LibraryScreen(
    localTracks: List<Track>,
    favoriteTracks: List<Track>,
    playlists: List<Playlist>,
    currentTrackId: String?,
    onRefreshLocal: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var filter by remember { mutableStateOf(LibraryFilter.LOCAL) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var expandedPlaylistId by remember { mutableStateOf<String?>(null) }

    val favoriteIds = remember(favoriteTracks) { favoriteTracks.map { it.id }.toSet() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Library",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
            )
            Row {
                if (filter == LibraryFilter.PLAYLISTS) {
                    IconButton(onClick = { showCreateDialog = true }) {
                        Icon(PulseIcons.Plus, contentDescription = "New playlist", tint = colors.onSurface)
                    }
                }
                IconButton(onClick = onRefreshLocal) {
                    Icon(PulseIcons.Refresh, contentDescription = "Rescan local music", tint = colors.onSurface)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LibraryFilter.entries.forEach { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = { Text(f.label) },
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when (filter) {
                LibraryFilter.LOCAL -> {
                    if (localTracks.isEmpty()) {
                        item {
                            Text(
                                text = "No local audio files found yet. Add songs to your Music folder and tap Refresh.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    } else {
                        itemsIndexed(localTracks, key = { _, t -> "loc:${t.id}" }) { idx, track ->
                            TrackRow(
                                track = track,
                                isActive = track.id == currentTrackId,
                                isFavorite = track.id in favoriteIds,
                                onClick = { onPlayQueue(localTracks, idx) },
                                onToggleFavorite = { onToggleFavorite(track) },
                            )
                        }
                    }
                }

                LibraryFilter.FAVORITES -> {
                    if (favoriteTracks.isEmpty()) {
                        item {
                            Text(
                                text = "Tap the heart icon on any local or streamed track to save it here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    } else {
                        itemsIndexed(favoriteTracks, key = { _, t -> "fav:${t.id}" }) { idx, track ->
                            TrackRow(
                                track = track,
                                isActive = track.id == currentTrackId,
                                isFavorite = true,
                                onClick = { onPlayQueue(favoriteTracks, idx) },
                                onToggleFavorite = { onToggleFavorite(track) },
                            )
                        }
                    }
                }

                LibraryFilter.PLAYLISTS -> {
                    if (playlists.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "No custom playlists yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "Mix local files and YouTube Music streams into one playlist.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurfaceVariant,
                                    )
                                    Button(onClick = { showCreateDialog = true }) {
                                        Text("Create Playlist")
                                    }
                                }
                            }
                        }
                    } else {
                        items(playlists, key = { it.id }) { pl ->
                            val expanded = expandedPlaylistId == pl.id
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surface,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                expandedPlaylistId = if (expanded) null else pl.id
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = pl.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "${pl.tracks.size} tracks",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.onSurfaceVariant,
                                            )
                                        }
                                        if (pl.tracks.isNotEmpty()) {
                                            IconButton(onClick = { onPlayQueue(pl.tracks, 0) }) {
                                                Icon(PulseIcons.Play, contentDescription = "Play playlist", tint = colors.primary)
                                            }
                                        }
                                        IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                            Icon(
                                                PulseIcons.Trash,
                                                contentDescription = "Delete playlist",
                                                tint = colors.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    if (expanded && pl.tracks.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        pl.tracks.forEachIndexed { idx, track ->
                                            TrackRow(
                                                track = track,
                                                isActive = track.id == currentTrackId,
                                                isFavorite = track.id in favoriteIds,
                                                onClick = { onPlayQueue(pl.tracks, idx) },
                                                onToggleFavorite = { onToggleFavorite(track) },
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
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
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
                Button(
                    onClick = {
                        val name = newPlaylistName.trim()
                        if (name.isNotEmpty()) {
                            onCreatePlaylist(name)
                            newPlaylistName = ""
                            showCreateDialog = false
                        }
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }
}
