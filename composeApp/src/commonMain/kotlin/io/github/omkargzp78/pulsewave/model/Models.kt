/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.model

import kotlinx.serialization.Serializable

@Serializable
enum class TrackSource {
    LOCAL,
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
enum class BrowseCardType {
    ALBUM,
    ARTIST,
    PLAYLIST,
}

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val tracks: List<Track> = emptyList(),
)

@Serializable
enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    OLED("Pure Black OLED"),
}

@Serializable
enum class AudioQuality(val label: String, val maxKbps: Int) {
    LOW("Data Saver (96 kbps)", 96),
    NORMAL("Normal (128 kbps)", 128),
    HIGH("High (256 kbps)", 256),
}

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.OLED,
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val ipv4FallbackEnabled: Boolean = true,
)

data class PlaybackState(
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 1f,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val errorMessage: String? = null,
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
    SEARCH("Search"),
    LIBRARY("Library"),
    SETTINGS("Settings"),
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
}
