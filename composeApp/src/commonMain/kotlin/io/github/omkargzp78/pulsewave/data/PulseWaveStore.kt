/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.data

import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.AppSettings
import io.github.omkargzp78.pulsewave.model.DownloadedTrack
import io.github.omkargzp78.pulsewave.model.HistoryEntry
import io.github.omkargzp78.pulsewave.model.Playlist
import io.github.omkargzp78.pulsewave.model.Track
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class PersistedState(
    val settings: AppSettings = AppSettings(),
    val favoriteTracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val downloads: List<DownloadedTrack> = emptyList(),
    val lyricsOffsetsMs: Map<String, Long> = emptyMap(),
)

expect fun readStorageFile(fileName: String): String?

expect fun writeStorageFile(fileName: String, contents: String): Boolean

expect suspend fun downloadUrlToLocalFile(
    url: String,
    headers: Map<String, String>,
    relativeFileName: String,
    onProgress: (Float) -> Unit,
): Pair<String, Long>?

expect fun deleteLocalDownloadFile(absolutePath: String): Boolean

object PulseWaveStore {
    private const val FILE_NAME = "pulsewave_state.json"
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
    }

    fun load(): PersistedState {
        val raw = runCatching { readStorageFile(FILE_NAME) }.getOrNull()
        if (raw.isNullOrBlank()) return PersistedState()
        return runCatching { json.decodeFromString<PersistedState>(raw) }
            .onFailure { DebugLogger.e("Store", "Failed to decode persisted state", it) }
            .getOrDefault(PersistedState())
    }

    fun save(state: PersistedState) {
        val encoded = runCatching { json.encodeToString(state) }.getOrNull() ?: return
        if (!runCatching { writeStorageFile(FILE_NAME, encoded) }.getOrDefault(false)) {
            DebugLogger.w("Store", "Failed to persist state to $FILE_NAME")
        }
    }
}
