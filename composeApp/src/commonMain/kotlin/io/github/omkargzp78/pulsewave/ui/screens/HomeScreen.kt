/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.omkargzp78.pulsewave.model.BrowseCard
import io.github.omkargzp78.pulsewave.model.HomeShelf
import io.github.omkargzp78.pulsewave.model.ShelfItem
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.ui.components.EmptyStateCard
import io.github.omkargzp78.pulsewave.ui.components.ShelfCarouselSection
import io.github.omkargzp78.pulsewave.ui.components.ShimmerSkeletonCarousel
import io.github.omkargzp78.pulsewave.ui.icons.PulseIcons

@Composable
fun HomeScreen(
    shelves: List<HomeShelf>,
    localTracks: List<Track>,
    isLoading: Boolean,
    currentTrackId: String?,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onOpenCard: (BrowseCard) -> Unit,
    onRefresh: () -> Unit,
    onNavigateSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val allShelves = if (localTracks.isNotEmpty()) {
        shelves + HomeShelf(
            title = "On this device",
            items = localTracks.take(14).map { ShelfItem.SongItem(it) },
        )
    } else shelves

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (isLoading && allShelves.isEmpty()) {
            item { ShimmerSkeletonCarousel() }
            item { ShimmerSkeletonCarousel() }
            item { ShimmerSkeletonCarousel() }
        } else if (!isLoading && allShelves.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = PulseIcons.MusicNote,
                    title = "Welcome to PulseWave",
                    subtitle = "Couldn't load YouTube Music mixes right now. Check your connection or jump straight into Search.",
                    ctaLabel = "Retry Home",
                    onCtaClick = onRefresh,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                )
            }
        } else {
            itemsIndexed(allShelves, key = { idx, s -> "shelf:$idx:${s.title}" }) { _, shelf ->
                ShelfCarouselSection(
                    shelf = shelf,
                    currentTrackId = currentTrackId,
                    onPlaySong = onPlayQueue,
                    onOpenCard = onOpenCard,
                )
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}
