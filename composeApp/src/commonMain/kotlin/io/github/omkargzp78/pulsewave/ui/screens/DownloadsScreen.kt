/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.omkargzp78.pulsewave.model.DownloadedTrack
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.model.TrackSource
import io.github.omkargzp78.pulsewave.ui.components.EmptyStateCard
import io.github.omkargzp78.pulsewave.ui.components.TrackRow
import io.github.omkargzp78.pulsewave.ui.icons.PulseIcons

@Composable
fun DownloadsScreen(
    downloads: List<DownloadedTrack>,
    activeProgress: Map<String, Float>,
    favoriteIds: Set<String>,
    currentTrackId: String?,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onDeleteDownload: (DownloadedTrack) -> Unit,
    onExploreClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val offlineTracks = downloads.map { dl ->
        dl.track.copy(source = TrackSource.DOWNLOADED, uri = dl.localPath)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                text = "Downloads",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
            )
            Text(
                text = "${downloads.size} offline tracks saved locally",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }

        if (activeProgress.isNotEmpty()) {
            items(activeProgress.entries.toList(), key = { "prog:${it.key}" }) { (id, pct) ->
                Surface(shape = RoundedCornerShape(12.dp), color = colors.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Downloading $id — ${(pct * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                        LinearProgressIndicator(progress = { pct }, modifier = Modifier.fillMaxWidth().height(3.dp))
                    }
                }
            }
        }

        if (downloads.isEmpty() && activeProgress.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = PulseIcons.Download,
                    title = "No offline downloads yet",
                    subtitle = "Tap the download button on any streamed track to save it for instant offline listening.",
                    ctaLabel = if (onExploreClick != null) "Explore Music" else null,
                    onCtaClick = onExploreClick,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        } else {
            itemsIndexed(downloads, key = { _, dl -> "dl:${dl.track.id}" }) { idx, dl ->
                val mb = dl.fileSizeBytes / (1024.0 * 1024.0)
                val mbText = if (dl.fileSizeBytes > 0L) "${((mb * 10).toInt() / 10.0)} MB" else ""
                TrackRow(
                    track = offlineTracks[idx],
                    isActive = dl.track.id == currentTrackId,
                    isFavorite = dl.track.id in favoriteIds,
                    onClick = { onPlayQueue(offlineTracks, idx) },
                    onToggleFavorite = { onToggleFavorite(dl.track) },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (mbText.isNotEmpty()) {
                                Text(mbText, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            }
                            IconButton(onClick = { onDeleteDownload(dl) }, modifier = Modifier.size(32.dp)) {
                                Icon(PulseIcons.Trash, contentDescription = "Delete download", tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                )
            }
        }
    }
}
