/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.omkargzp78.pulsewave.model.HistoryEntry
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.platform.formatTimestamp
import io.github.omkargzp78.pulsewave.ui.components.TrackRow

@Composable
fun HistoryScreen(
    entries: List<HistoryEntry>,
    favoriteIds: Set<String>,
    currentTrackId: String?,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val tracks = entries.map { it.track }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "History",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground,
                )
                if (entries.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) { Text("Clear") }
                }
            }
        }
        if (entries.isEmpty()) {
            item {
                Text(
                    text = "Songs you play will appear here automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        } else {
            itemsIndexed(entries, key = { idx, e -> "h:$idx:${e.track.id}:${e.playedAtMs}" }) { idx, entry ->
                TrackRow(
                    track = entry.track,
                    isActive = entry.track.id == currentTrackId,
                    isFavorite = entry.track.id in favoriteIds,
                    onClick = { onPlayQueue(tracks, idx) },
                    onToggleFavorite = { onToggleFavorite(entry.track) },
                    trailing = {
                        Text(
                            text = formatTimestamp(entry.playedAtMs).substringBefore('.'),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    },
                )
            }
        }
    }
}
