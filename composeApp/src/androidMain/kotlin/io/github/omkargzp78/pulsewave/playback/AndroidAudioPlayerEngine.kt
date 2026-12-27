/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.playback

import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.PlaybackState
import io.github.omkargzp78.pulsewave.model.RepeatMode
import io.github.omkargzp78.pulsewave.model.StreamStats
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.platform.AndroidPlatformHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

@androidx.annotation.OptIn(UnstableApi::class)
class AndroidAudioPlayerEngine : AudioPlayerEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    override var streamUrlResolver: (suspend (Track, Boolean) -> ResolvedStream?)? = null
    override var localDownloadLookup: ((String) -> String?)? = null
    override var onTrackStarted: ((Track) -> Unit)? = null
    override var onQueueAlmostEnded: ((Track) -> Unit)? = null

    private var controller: MediaController? = null
    private var positionJob: Job? = null
    private var activeLoadJob: Job? = null
    private var retriedRefreshForTrackId: String? = null
    private var connecting = false

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startPositionPolling() else stopPositionPolling()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _state.update {
                it.copy(
                    isBuffering = buffering,
                    durationMs = controller?.duration?.takeIf { d -> d > 0L } ?: it.durationMs,
                )
            }
            if (playbackState == Player.STATE_ENDED) {
                handleTrackEnded()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val current = _state.value.currentTrack
            DebugLogger.e("AndroidAudio", "Player error for '${current?.title}': ${error.errorCodeName}", error)

            if (current != null && current.isStream && retriedRefreshForTrackId != current.id) {
                retriedRefreshForTrackId = current.id
                DebugLogger.w("AndroidAudio", "Retrying stream URL refresh for ${current.id}")
                loadAndPlayCurrent(forceRefresh = true)
                return
            }

            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = error.message ?: "Playback error (${error.errorCodeName})",
                )
            }
        }
    }

    init {
        ensureControllerConnected()
    }

    private fun ensureControllerConnected(onReady: ((MediaController) -> Unit)? = null) {
        val existing = controller
        if (existing != null) {
            onReady?.invoke(existing)
            return
        }
        if (!AndroidPlatformHolder.isInitialized() || connecting) return
        connecting = true

        val ctx = AndroidPlatformHolder.appContext
        val token = SessionToken(ctx, ComponentName(ctx, PulseWavePlaybackService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        future.addListener(
            {
                connecting = false
                runCatching { future.get() }
                    .onSuccess { mc ->
                        controller = mc
                        mc.addListener(playerListener)
                        mc.volume = _state.value.volume
                        mc.setPlaybackSpeed(_state.value.playbackSpeed)
                        DebugLogger.i("AndroidAudio", "MediaController connected")
                        onReady?.invoke(mc)
                    }
                    .onFailure { t ->
                        DebugLogger.e("AndroidAudio", "Failed to connect MediaController", t)
                    }
            },
            ContextCompat.getMainExecutor(ctx),
        )
    }

    override fun setQueueAndPlay(tracks: List<Track>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        retriedRefreshForTrackId = null
        _state.update {
            it.copy(
                queue = tracks,
                currentIndex = safeIdx,
                positionMs = 0L,
                durationMs = tracks[safeIdx].durationMs,
                errorMessage = null,
            )
        }
        loadAndPlayCurrent(forceRefresh = false)
    }

    private fun loadAndPlayCurrent(forceRefresh: Boolean) {
        val track = _state.value.currentTrack ?: return
        onTrackStarted?.invoke(track)
        if (_state.value.currentIndex >= _state.value.queue.lastIndex) {
            onQueueAlmostEnded?.invoke(track)
        }

        activeLoadJob?.cancel()
        activeLoadJob = scope.launch {
            _state.update { it.copy(isBuffering = true, errorMessage = null) }

            val offlinePath = localDownloadLookup?.invoke(track.id)?.takeIf { File(it).isFile }
            val resolvedUri: String
            val mimeType: String?
            val stats: StreamStats

            when {
                offlinePath != null -> {
                    resolvedUri = Uri.fromFile(File(offlinePath)).toString()
                    mimeType = track.mimeType ?: "audio/mp4"
                    stats = StreamStats("Offline Download", mimeType.substringBefore(';'), 0, "Local Disk", false)
                    DebugLogger.i("AndroidAudio", "Playing offline download '${track.title}'")
                }
                track.isLocalOrDownloaded -> {
                    resolvedUri = if (track.uri.startsWith("/")) Uri.fromFile(File(track.uri)).toString() else track.uri
                    mimeType = track.mimeType
                    stats = StreamStats("Local File", mimeType ?: "audio", 0, "MediaStore", false)
                    DebugLogger.i("AndroidAudio", "Playing local track '${track.title}'")
                }
                else -> {
                    val resolver = streamUrlResolver
                    if (resolver == null) {
                        _state.update { it.copy(isBuffering = false, isPlaying = false, errorMessage = "Stream resolver not ready") }
                        return@launch
                    }
                    val stream = withContext(Dispatchers.IO) { resolver(track, forceRefresh) }
                    if (stream == null) {
                        DebugLogger.e("AndroidAudio", "Failed to resolve stream URL for '${track.title}' (${track.id})")
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = false,
                                errorMessage = "Could not resolve audio stream for ${track.title}",
                            )
                        }
                        return@launch
                    }
                    AndroidStreamHeaders.register(stream.url, stream.headers)
                    resolvedUri = stream.url
                    mimeType = stream.mimeType
                    stats = StreamStats(
                        sourceLabel = "YouTube Music",
                        codec = stream.mimeType.substringBefore(';').substringAfter('/'),
                        bitrateKbps = stream.bitrateKbps,
                        clientName = stream.clientName,
                        usedIpv4 = stream.usedIpv4,
                    )
                    DebugLogger.i("AndroidAudio", "Playing stream ${track.id} via ${stream.clientName} (${stream.bitrateKbps} kbps)")
                }
            }

            _state.update { it.copy(stats = stats) }

            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .apply { track.artworkUrl?.let { setArtworkUri(Uri.parse(it)) } }
                .build()

            val mediaItem = MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(resolvedUri)
                .setMediaMetadata(metadata)
                .apply {
                    if (!mimeType.isNullOrBlank()) setMimeType(mimeType.substringBefore(';').trim())
                }
                .build()

            ensureControllerConnected { mc ->
                mc.setMediaItem(mediaItem)
                mc.setPlaybackSpeed(_state.value.playbackSpeed)
                mc.prepare()
                mc.play()
            }
        }
    }

    override fun play() { ensureControllerConnected { it.play() } }
    override fun pause() { controller?.pause() }

    override fun togglePlayPause() {
        val mc = controller
        if (mc == null) {
            if (_state.value.currentTrack != null) loadAndPlayCurrent(false)
            return
        }
        if (mc.isPlaying) mc.pause() else mc.play()
    }

    override fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        controller?.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    override fun next() {
        val snap = _state.value
        if (snap.queue.isEmpty()) return
        val nextIdx = if (snap.shuffleEnabled && snap.queue.size > 1) {
            var candidate = Random.nextInt(snap.queue.size)
            while (candidate == snap.currentIndex) candidate = Random.nextInt(snap.queue.size)
            candidate
        } else {
            (snap.currentIndex + 1) % snap.queue.size
        }
        retriedRefreshForTrackId = null
        _state.update {
            it.copy(currentIndex = nextIdx, positionMs = 0L, durationMs = snap.queue[nextIdx].durationMs, errorMessage = null)
        }
        loadAndPlayCurrent(false)
    }

    override fun previous() {
        val snap = _state.value
        if (snap.queue.isEmpty()) return
        if (snap.positionMs > 3000L) {
            seekTo(0L)
            return
        }
        val prevIdx = if (snap.currentIndex <= 0) snap.queue.lastIndex else snap.currentIndex - 1
        retriedRefreshForTrackId = null
        _state.update {
            it.copy(currentIndex = prevIdx, positionMs = 0L, durationMs = snap.queue[prevIdx].durationMs, errorMessage = null)
        }
        loadAndPlayCurrent(false)
    }

    private fun handleTrackEnded() {
        val snap = _state.value
        when (snap.repeatMode) {
            RepeatMode.ONE -> { seekTo(0L); play() }
            RepeatMode.ALL -> next()
            RepeatMode.OFF -> {
                if (snap.currentIndex < snap.queue.lastIndex || snap.shuffleEnabled) next()
                else _state.update { it.copy(isPlaying = false, positionMs = it.durationMs) }
            }
        }
    }

    override fun toggleShuffle() { _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) } }

    override fun cycleRepeat() {
        _state.update {
            val next = when (it.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            it.copy(repeatMode = next)
        }
    }

    override fun setVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        controller?.volume = v
        _state.update { it.copy(volume = v) }
    }

    override fun setPlaybackSpeed(speed: Float) {
        val s = speed.coerceIn(0.5f, 2.0f)
        controller?.setPlaybackSpeed(s)
        _state.update { it.copy(playbackSpeed = s) }
    }

    override fun setSkipSilence(enabled: Boolean) {
        PulseWavePlaybackService.activePlayerRef?.skipSilenceEnabled = enabled
    }

    override fun addToQueue(track: Track) {
        _state.update {
            it.copy(queue = it.queue + track, currentIndex = if (it.currentIndex < 0) 0 else it.currentIndex)
        }
    }

    override fun appendToQueue(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        _state.update { snap ->
            val existing = snap.queue.map { it.id }.toSet()
            val fresh = tracks.filter { it.id !in existing }
            if (fresh.isEmpty()) snap else snap.copy(queue = snap.queue + fresh)
        }
    }

    override fun removeFromQueue(index: Int) {
        _state.update { snap ->
            if (index !in snap.queue.indices) return@update snap
            val newQueue = snap.queue.toMutableList().apply { removeAt(index) }
            val newIdx = when {
                newQueue.isEmpty() -> -1
                index < snap.currentIndex -> snap.currentIndex - 1
                index == snap.currentIndex -> snap.currentIndex.coerceAtMost(newQueue.lastIndex)
                else -> snap.currentIndex
            }
            snap.copy(queue = newQueue, currentIndex = newIdx)
        }
    }

    override fun clearError() { _state.update { it.copy(errorMessage = null) } }

    private fun startPositionPolling() {
        positionJob?.cancel()
        positionJob = scope.launch {
            while (isActive) {
                val mc = controller
                if (mc != null) {
                    _state.update {
                        it.copy(
                            positionMs = mc.currentPosition.coerceAtLeast(0L),
                            durationMs = mc.duration.takeIf { d -> d > 0L } ?: it.durationMs,
                        )
                    }
                }
                delay(450L)
            }
        }
    }

    private fun stopPositionPolling() { positionJob?.cancel(); positionJob = null }

    override fun release() {
        stopPositionPolling()
        activeLoadJob?.cancel()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
        scope.cancel()
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
actual fun createAudioPlayerEngine(): AudioPlayerEngine = AndroidAudioPlayerEngine()
