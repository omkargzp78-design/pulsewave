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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.omkargzp78.pulsewave.data.SearchResponse
import io.github.omkargzp78.pulsewave.model.BrowseCard
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.ui.components.ArtworkThumb
import io.github.omkargzp78.pulsewave.ui.components.TrackRow
import io.github.omkargzp78.pulsewave.ui.icons.PulseIcons
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    localTracks: List<Track>,
    favorites: Set<String>,
    currentTrackId: String?,
    onSearchOnline: suspend (String) -> SearchResponse,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var onlineTracks by remember { mutableStateOf(emptyList<Track>()) }
    var onlineCards by remember { mutableStateOf(emptyList<BrowseCard>()) }
    var lastSearchedQuery by remember { mutableStateOf("") }

    val localMatches = remember(query, localTracks) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else localTracks.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
    }

    val runSearch: (String) -> Unit = { q ->
        val trimmed = q.trim()
        if (trimmed.isNotEmpty()) {
            query = trimmed
            lastSearchedQuery = trimmed
            isSearching = true
            scope.launch {
                val res = onSearchOnline(trimmed)
                onlineTracks = res.tracks
                onlineCards = res.cards
                isSearching = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Text(
            text = "Search",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Songs, albums, artists on YouTube Music") },
                leadingIcon = {
                    Icon(
                        imageVector = PulseIcons.Search,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch(query) }),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { runSearch(query) },
                enabled = query.isNotBlank() && !isSearching,
                modifier = Modifier.height(52.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.onPrimary,
                    )
                } else {
                    Text("Go")
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (onlineCards.isNotEmpty()) {
                item {
                    Text(
                        text = "Albums & Artists",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(onlineCards.take(10), key = { it.id }) { card ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.surface,
                                modifier = Modifier
                                    .width(142.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { runSearch(card.title) },
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    ArtworkThumb(
                                        artworkUrl = card.artworkUrl,
                                        title = card.title,
                                        size = 122.dp,
                                        cornerRadius = 8.dp,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = card.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = colors.onSurface,
                                    )
                                    Text(
                                        text = card.type.name.lowercase().replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            if (onlineTracks.isNotEmpty()) {
                item {
                    Text(
                        text = "YouTube Music Songs",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
                itemsIndexed(onlineTracks, key = { _, t -> "yt:${t.id}" }) { idx, track ->
                    TrackRow(
                        track = track,
                        isActive = track.id == currentTrackId,
                        isFavorite = track.id in favorites,
                        onClick = { onPlayQueue(onlineTracks, idx) },
                        onToggleFavorite = { onToggleFavorite(track) },
                    )
                }
            }

            if (localMatches.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Local Library Matches",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
                itemsIndexed(localMatches, key = { _, t -> "loc:${t.id}" }) { idx, track ->
                    TrackRow(
                        track = track,
                        isActive = track.id == currentTrackId,
                        isFavorite = track.id in favorites,
                        onClick = { onPlayQueue(localMatches, idx) },
                        onToggleFavorite = { onToggleFavorite(track) },
                    )
                }
            }

            if (!isSearching && onlineTracks.isEmpty() && localMatches.isEmpty()) {
                item {
                    Text(
                        text = if (lastSearchedQuery.isBlank()) {
                            "Search for any song, artist, or album to stream from YouTube Music."
                        } else {
                            "No results found for \"$lastSearchedQuery\"."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}
