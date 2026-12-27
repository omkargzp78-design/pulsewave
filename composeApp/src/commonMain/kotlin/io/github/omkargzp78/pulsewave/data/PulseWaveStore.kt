/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.data

import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.AppSettings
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
)

expect fun readStorageFile(fileName: String): String?

expect fun writeStorageFile(fileName: String, contents: String): Boolean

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
        return runCatching {
            json.decodeFromString<PersistedState>(raw)
        }.onFailure { t ->
            DebugLogger.e("Store", "Failed to decode persisted state", t)
        }.getOrDefault(PersistedState())
    }

    fun save(state: PersistedState) {
        val encoded = runCatching { json.encodeToString(state) }.getOrNull() ?: return
        val ok = runCatching { writeStorageFile(FILE_NAME, encoded) }.getOrDefault(false)
        if (!ok) {
            DebugLogger.w("Store", "Failed to persist state to $FILE_NAME")
        }
    }
}
