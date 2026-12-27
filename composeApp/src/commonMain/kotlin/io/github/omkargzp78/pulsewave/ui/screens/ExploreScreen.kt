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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.omkargzp78.pulsewave.model.BrowseCard
import io.github.omkargzp78.pulsewave.model.HomeShelf
import io.github.omkargzp78.pulsewave.model.MoodGenreChip
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.ui.components.ShelfCarouselSection

@Composable
fun ExploreScreen(
    shelves: List<HomeShelf>,
    moods: List<MoodGenreChip>,
    isLoading: Boolean,
    selectedMood: String?,
    currentTrackId: String?,
    onSelectMood: (MoodGenreChip) -> Unit,
    onResetExplore: () -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onOpenCard: (BrowseCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = selectedMood ?: "Explore",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground,
                    )
                    Text(
                        text = "New releases, charts, moods & genres",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (selectedMood != null) {
                    TextButton(onClick = onResetExplore) { Text("All Explore") }
                }
            }
        }

        if (moods.isNotEmpty()) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(moods, key = { it.title }) { chip ->
                        FilterChip(
                            selected = selectedMood == chip.title,
                            onClick = { onSelectMood(chip) },
                            label = { Text(chip.title) },
                        )
                    }
                }
            }
        }

        if (isLoading && shelves.isEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Text("   Loading Explore…", color = colors.onSurfaceVariant)
                }
            }
        }

        itemsIndexed(shelves, key = { idx, s -> "exp:$idx:${s.title}" }) { _, shelf ->
            ShelfCarouselSection(
                shelf = shelf,
                currentTrackId = currentTrackId,
                onPlaySong = onPlayQueue,
                onOpenCard = onOpenCard,
            )
        }
    }
}
