/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.omkargzp78.pulsewave.model.PlaybackState
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.model.formatDuration
import io.github.omkargzp78.pulsewave.ui.icons.PulseIcons
import io.github.omkargzp78.pulsewave.ui.theme.ArtworkInnerBorder

@Composable
fun ArtworkThumb(
    artworkUrl: String?,
    title: String,
    size: Dp,
    cornerRadius: Dp = 10.dp,
    circular: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape: Shape = if (circular) CircleShape else RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        colors.primary.copy(alpha = 0.28f),
                        colors.surfaceVariant,
                    ),
                ),
            )
            .border(1.dp, ArtworkInnerBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size),
            )
        } else {
            Icon(
                imageVector = PulseIcons.MusicNote,
                contentDescription = null,
                tint = colors.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(size * 0.42f),
            )
        }
    }
}

@Composable
fun TrackRow(
    track: Track,
    isActive: Boolean = false,
    isPlaying: Boolean = false,
    isFavorite: Boolean = false,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var menuExpanded by remember { mutableStateOf(false) }

    val rowBg = when {
        isActive -> colors.primaryContainer.copy(alpha = 0.62f)
        hovered -> Color(0x0FFFFFFF)
        else -> Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .hoverable(interaction)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            ArtworkThumb(track.artworkUrl, track.title, size = 46.dp, cornerRadius = 8.dp)
            if (isActive) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.52f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedEqualizerBars(isPlaying = isPlaying, color = colors.primary, height = 14.dp)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isActive) colors.primary else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = buildString {
                    append(track.artist.ifBlank { "Unknown Artist" })
                    if (track.album.isNotBlank()) append(" • ${track.album}")
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onToggleFavorite != null && (hovered || isFavorite)) {
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (isFavorite) PulseIcons.HeartFilled else PulseIcons.Heart,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else if (track.durationMs > 0L) {
            Text(
                text = formatDuration(track.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        if ((onAddToQueue != null || onDownload != null) && (hovered || menuExpanded)) {
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = PulseIcons.MoreVert,
                        contentDescription = "More actions",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(17.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    if (onAddToQueue != null) {
                        DropdownMenuItem(
                            text = { Text("Add to Queue") },
                            onClick = {
                                menuExpanded = false
                                onAddToQueue()
                            },
                        )
                    }
                    if (onDownload != null && track.isStream) {
                        DropdownMenuItem(
                            text = { Text("Download Offline") },
                            onClick = {
                                menuExpanded = false
                                onDownload()
                            },
                        )
                    }
                    if (onToggleFavorite != null) {
                        DropdownMenuItem(
                            text = { Text(if (isFavorite) "Remove Favorite" else "Save Favorite") },
                            onClick = {
                                menuExpanded = false
                                onToggleFavorite()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AndroidMiniPlayer(
    state: PlaybackState,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack ?: return
    val colors = MaterialTheme.colorScheme
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, ArtworkInnerBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onExpand),
        color = colors.surfaceContainerHigh,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtworkThumb(track.artworkUrl, track.title, size = 44.dp, cornerRadius = 9.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (state.isPlaying) {
                            AnimatedEqualizerBars(isPlaying = true, color = colors.primary, height = 10.dp)
                        }
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = if (state.isBuffering) "Buffering…" else track.artist,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onPlayPause) {
                    Icon(
                        imageVector = if (state.isPlaying) PulseIcons.Pause else PulseIcons.Play,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = colors.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(
                        imageVector = PulseIcons.SkipNext,
                        contentDescription = "Next",
                        tint = colors.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = colors.primary,
                trackColor = colors.outlineVariant,
            )
        }
    }
}
