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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import io.github.omkargzp78.pulsewave.model.SearchFilter
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.ui.components.ArtworkThumb
import io.github.omkargzp78.pulsewave.ui.components.TrackRow
import io.github.omkargzp78.pulsewave.ui.icons.PulseIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    initialQuery: String,
    localTracks: List<Track>,
    favorites: Set<String>,
    downloadedIds: Set<String>,
    currentTrackId: String?,
    onSearchOnline: suspend (String, SearchFilter) -> SearchResponse,
    onFetchSuggestions: suspend (String) -> List<String>,
    onOpenCard: (BrowseCard) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(initialQuery) }
    var filter by remember { mutableStateOf(SearchFilter.ALL) }
    var isSearching by remember { mutableStateOf(false) }
    var onlineTracks by remember { mutableStateOf(emptyList<Track>()) }
    var onlineCards by remember { mutableStateOf(emptyList<BrowseCard>()) }
    var suggestions by remember { mutableStateOf(emptyList<String>()) }
    var lastSearchedQuery by remember { mutableStateOf("") }

    val runSearch: (String, SearchFilter) -> Unit = { q, f ->
        val trimmed = q.trim()
        if (trimmed.isNotEmpty()) {
            query = trimmed
            filter = f
            lastSearchedQuery = trimmed
            suggestions = emptyList()
            isSearching = true
            scope.launch {
                val res = onSearchOnline(trimmed, f)
                onlineTracks = res.tracks
                onlineCards = res.cards
                isSearching = false
            }
        }
    }

    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank() && initialQuery != lastSearchedQuery) {
            runSearch(initialQuery, filter)
        }
    }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length >= 2 && q != lastSearchedQuery) {
            delay(280)
            suggestions = onFetchSuggestions(q)
        } else {
            suggestions = emptyList()
        }
    }

    val localMatches = remember(query, localTracks) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else localTracks.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q)
        }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        Text("Search", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Songs, albums, artists, playlists") },
                leadingIcon = { Icon(PulseIcons.Search, contentDescription = null, tint = colors.onSurfaceVariant) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch(query, filter) }),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { runSearch(query, filter) },
                enabled = query.isNotBlank() && !isSearching,
                modifier = Modifier.height(52.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                if (isSearching) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.onPrimary)
                else Text("Search")
            }
        }

        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SearchFilter.entries) { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = {
                        filter = f
                        if (query.isNotBlank()) runSearch(query, f)
                    },
                    label = { Text(f.label) },
                )
            }
        }

        if (suggestions.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(suggestions) { s ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.surfaceVariant,
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { runSearch(s, filter) },
                    ) {
                        Text(s, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (onlineCards.isNotEmpty()) {
                item {
                    Text("Albums, Artists & Playlists", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(onlineCards.take(12), key = { it.id }) { card ->
                            Column(
                                modifier = Modifier.width(142.dp).clip(RoundedCornerShape(10.dp)).clickable { onOpenCard(card) }.padding(bottom = 4.dp),
                            ) {
                                ArtworkThumb(card.artworkUrl, card.title, size = 142.dp, cornerRadius = 10.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(card.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(card.subtitle.ifBlank { card.type.name.lowercase().replaceFirstChar { it.uppercase() } }, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }

            if (onlineTracks.isNotEmpty()) {
                item {
                    Text("Songs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 4.dp))
                }
                itemsIndexed(onlineTracks, key = { _, t -> "yt:${t.id}" }) { idx, track ->
                    val isDownloaded = track.id in downloadedIds
                    TrackRow(
                        track = track,
                        isActive = track.id == currentTrackId,
                        isFavorite = track.id in favorites,
                        onClick = { onPlayQueue(onlineTracks, idx) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        trailing = {
                            IconButton(
                                onClick = { if (!isDownloaded) onDownloadTrack(track) },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = if (isDownloaded) PulseIcons.Check else PulseIcons.Download,
                                    contentDescription = "Download",
                                    tint = if (isDownloaded) colors.secondary else colors.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        },
                    )
                }
            }

            if (localMatches.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(10.dp))
                    Text("Local Matches", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 4.dp))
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

            if (!isSearching && onlineTracks.isEmpty() && onlineCards.isEmpty() && localMatches.isEmpty()) {
                item {
                    Text(
                        text = if (lastSearchedQuery.isBlank()) "Search YouTube Music or your local library."
                        else "No results found for \"$lastSearchedQuery\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}
