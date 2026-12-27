/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.model

import kotlinx.serialization.Serializable

@Serializable
enum class TrackSource {
    LOCAL,
    DOWNLOADED,
    YOUTUBE_MUSIC,
}

@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val uri: String,
    val source: TrackSource,
    val mimeType: String? = null,
) {
    val isStream: Boolean get() = source == TrackSource.YOUTUBE_MUSIC
    val isLocalOrDownloaded: Boolean get() = source == TrackSource.LOCAL || source == TrackSource.DOWNLOADED
}

@Serializable
enum class BrowseCardType {
    ALBUM,
    ARTIST,
    PLAYLIST,
}

@Serializable
data class BrowseCard(
    val id: String,
    val title: String,
    val subtitle: String,
    val artworkUrl: String? = null,
    val type: BrowseCardType,
)

@Serializable
sealed class ShelfItem {
    @Serializable
    data class SongItem(val track: Track) : ShelfItem()

    @Serializable
    data class CardItem(val card: BrowseCard) : ShelfItem()
}

@Serializable
data class HomeShelf(
    val title: String,
    val subtitle: String? = null,
    val items: List<ShelfItem>,
)

data class CollectionDetail(
    val id: String,
    val title: String,
    val subtitle: String,
    val artworkUrl: String? = null,
    val tracks: List<Track> = emptyList(),
)

data class MoodGenreChip(
    val title: String,
    val params: String,
)

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val tracks: List<Track> = emptyList(),
)

@Serializable
data class HistoryEntry(
    val track: Track,
    val playedAtMs: Long,
)

@Serializable
enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
}

@Serializable
data class DownloadedTrack(
    val track: Track,
    val localPath: String,
    val fileSizeBytes: Long = 0L,
    val downloadedAtMs: Long = 0L,
)

@Serializable
enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

@Serializable
enum class ThemeMode(val label: String) {
    DARK("Dark (BitChord)"),
    OLED("Pure Black OLED"),
    SYSTEM("System"),
}

@Serializable
enum class AudioQuality(val label: String, val maxKbps: Int) {
    LOW("Data Saver (96 kbps)", 96),
    NORMAL("Normal (128 kbps)", 128),
    HIGH("High (256 kbps)", 256),
}

enum class SearchFilter(val label: String, val params: String?) {
    ALL("All", null),
    SONGS("Songs", "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D"),
    ALBUMS("Albums", "EgWKAQIYAWoKEAkQBRAKEAMQBA%3D%3D"),
    ARTISTS("Artists", "EgWKAQIgAWoKEAkQBRAKEAMQBA%3D%3D"),
    PLAYLISTS("Playlists", "EgWKAQIoAWoKEAkQBRAKEAMQBA%3D%3D"),
}

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val ipv4FallbackEnabled: Boolean = true,
    val autoplayEnabled: Boolean = true,
    val skipSilenceEnabled: Boolean = false,
    val crossfadeSeconds: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val equalizerPreset: String = "Flat",
)

data class StreamStats(
    val sourceLabel: String = "Idle",
    val codec: String = "—",
    val bitrateKbps: Int = 0,
    val clientName: String = "—",
    val usedIpv4: Boolean = false,
)

data class PlaybackState(
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.9f,
    val playbackSpeed: Float = 1.0f,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val errorMessage: String? = null,
    val stats: StreamStats = StreamStats(),
) {
    val currentTrack: Track? get() = queue.getOrNull(currentIndex)
}

data class LyricLine(
    val timeMs: Long,
    val text: String,
) {
    val isGap: Boolean get() = text.isBlank()
}

enum class NavTab(val label: String) {
    HOME("Home"),
    EXPLORE("Explore"),
    LIBRARY("Library"),
    SEARCH("Search"),
    HISTORY("History"),
    DOWNLOADS("Downloads"),
    LOCAL("Local Music"),
    SETTINGS("Settings"),
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
}
