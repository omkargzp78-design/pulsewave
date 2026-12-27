/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.omkargzp78.pulsewave.model.CollectionDetail
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.ui.components.ArtworkThumb
import io.github.omkargzp78.pulsewave.ui.components.TrackRow
import io.github.omkargzp78.pulsewave.ui.icons.PulseIcons

@Composable
fun CollectionScreen(
    detail: CollectionDetail?,
    isLoading: Boolean,
    favoriteIds: Set<String>,
    downloadedIds: Set<String>,
    currentTrackId: String?,
    onBack: () -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    if (isLoading || detail == null) {
        Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(PulseIcons.ArrowBack, contentDescription = "Back")
            }
            if (isLoading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Text("   Loading collection…", color = colors.onSurfaceVariant)
                }
            } else {
                Text("Could not load this item.", color = colors.onSurfaceVariant)
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtworkThumb(detail.artworkUrl, detail.title, size = 160.dp, cornerRadius = 14.dp)
                Spacer(Modifier.width(22.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = detail.title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground,
                    )
                    if (detail.subtitle.isNotBlank()) {
                        Text(detail.subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                    Text("${detail.tracks.size} tracks", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { if (detail.tracks.isNotEmpty()) onPlayQueue(detail.tracks, 0) },
                            enabled = detail.tracks.isNotEmpty(),
                        ) {
                            Icon(PulseIcons.Play, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play")
                        }
                        OutlinedButton(
                            onClick = { if (detail.tracks.isNotEmpty()) onPlayQueue(detail.tracks.shuffled(), 0) },
                            enabled = detail.tracks.isNotEmpty(),
                        ) {
                            Icon(PulseIcons.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Shuffle")
                        }
                    }
                }
            }
        }

        itemsIndexed(detail.tracks, key = { idx, t -> "col:$idx:${t.id}" }) { idx, track ->
            val isDownloaded = track.id in downloadedIds
            TrackRow(
                track = track,
                isActive = track.id == currentTrackId,
                isFavorite = track.id in favoriteIds,
                onClick = { onPlayQueue(detail.tracks, idx) },
                onToggleFavorite = { onToggleFavorite(track) },
                trailing = {
                    if (track.isStream) {
                        IconButton(
                            onClick = { if (!isDownloaded) onDownloadTrack(track) },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = if (isDownloaded) PulseIcons.Check else PulseIcons.Download,
                                contentDescription = if (isDownloaded) "Downloaded" else "Download",
                                tint = if (isDownloaded) colors.secondary else colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                },
            )
        }
    }
}
