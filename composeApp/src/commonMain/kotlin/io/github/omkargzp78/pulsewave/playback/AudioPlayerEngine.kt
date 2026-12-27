/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.playback

import io.github.omkargzp78.pulsewave.model.PlaybackState
import io.github.omkargzp78.pulsewave.model.Track
import kotlinx.coroutines.flow.StateFlow

data class ResolvedStream(
    val url: String,
    val mimeType: String,
    val bitrateKbps: Int,
    val headers: Map<String, String> = emptyMap(),
    val expiresAtMs: Long = 0L,
    val clientName: String = "",
)

interface AudioPlayerEngine {
    val state: StateFlow<PlaybackState>

    /** Optional streaming URL resolver injected by Milestone 2 (InnerTube). */
    var streamUrlResolver: (suspend (track: Track, forceRefresh: Boolean) -> ResolvedStream?)?

    fun setQueueAndPlay(tracks: List<Track>, startIndex: Int)
    fun play()
    fun pause()
    fun togglePlayPause()
    fun seekTo(positionMs: Long)
    fun next()
    fun previous()
    fun toggleShuffle()
    fun cycleRepeat()
    fun setVolume(volume: Float)
    fun addToQueue(track: Track)
    fun removeFromQueue(index: Int)
    fun clearError()
    fun release()
}

interface LocalMusicScanner {
    suspend fun scanLocalTracks(): List<Track>
}

expect fun createAudioPlayerEngine(): AudioPlayerEngine

expect fun createLocalMusicScanner(): LocalMusicScanner
