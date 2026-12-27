/*
 * PulseWave — GPL-3.0
 * Windows Desktop JVM audio engine:
 *   1. Built-in OpenJFX MediaPlayer routed through DesktopStreamProxy (attaches
 *      exact InnerTube headers & supports HTTP 206 seeking — fixes v0.1.0 403 bug!)
 *   2. Optional `mpv --no-video --vo=null` fallback for FLAC/OGG/Opus/WebM
 */
package io.github.omkargzp78.pulsewave.playback

import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.PlaybackState
import io.github.omkargzp78.pulsewave.model.RepeatMode
import io.github.omkargzp78.pulsewave.model.StreamStats
import io.github.omkargzp78.pulsewave.model.Track
import javafx.application.Platform
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import javafx.util.Duration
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
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

class DesktopAudioPlayerEngine : AudioPlayerEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    override var streamUrlResolver: (suspend (Track, Boolean) -> ResolvedStream?)? = null
    override var localDownloadLookup: ((String) -> String?)? = null
    override var onTrackStarted: ((Track) -> Unit)? = null
    override var onQueueAlmostEnded: ((Track) -> Unit)? = null

    private var fxPlayer: MediaPlayer? = null
    private var mpvProcess: Process? = null
    private var positionJob: Job? = null
    private var activeLoadJob: Job? = null
    private var retriedRefreshForTrackId: String? = null
    private var mpvChecked = false
    private var mpvAvailable = false
    private var usingMpv = false
    private var mpvStartTimeMs = 0L

    private fun ensureFxStarted(onReady: () -> Unit) {
        if (fxInitialized.compareAndSet(false, true)) {
            runCatching {
                Platform.startup {
                    Platform.setImplicitExit(false)
                    onReady()
                }
            }.onFailure { t ->
                if (t is IllegalStateException) {
                    Platform.runLater(onReady)
                } else {
                    DebugLogger.e("DesktopAudio", "Failed to initialize JavaFX audio runtime", t)
                }
            }
        } else {
            runCatching { Platform.runLater(onReady) }
                .onFailure { DebugLogger.e("DesktopAudio", "FX runLater failed", it) }
        }
    }

    private fun checkMpv(): Boolean {
        if (mpvChecked) return mpvAvailable
        mpvChecked = true
        mpvAvailable = runCatching {
            val proc = ProcessBuilder("mpv", "--version").redirectErrorStream(true).start()
            proc.waitFor() == 0
        }.getOrDefault(false)
        DebugLogger.i("DesktopAudio", "Optional mpv fallback available=$mpvAvailable")
        return mpvAvailable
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

    private fun stopCurrentBackends() {
        positionJob?.cancel()
        positionJob = null
        usingMpv = false

        mpvProcess?.let { proc ->
            runCatching { proc.destroyForcibly() }
            mpvProcess = null
        }

        val oldFx = fxPlayer
        fxPlayer = null
        if (oldFx != null) {
            runCatching {
                Platform.runLater {
                    runCatching {
                        oldFx.stop()
                        oldFx.dispose()
                    }
                }
            }
        }
    }

    private fun loadAndPlayCurrent(forceRefresh: Boolean) {
        val track = _state.value.currentTrack ?: return
        onTrackStarted?.invoke(track)
        if (_state.value.currentIndex >= _state.value.queue.lastIndex) {
            onQueueAlmostEnded?.invoke(track)
        }

        activeLoadJob?.cancel()
        stopCurrentBackends()

        activeLoadJob = scope.launch {
            _state.update { it.copy(isBuffering = true, isPlaying = false, positionMs = 0L, errorMessage = null) }

            val offlinePath = localDownloadLookup?.invoke(track.id)?.takeIf { File(it).isFile }
            val targetUri: String
            val rawUpstreamUri: String
            val mimeType: String?
            val headers: Map<String, String>
            val stats: StreamStats

            when {
                offlinePath != null -> {
                    val file = File(offlinePath)
                    targetUri = file.toURI().toString()
                    rawUpstreamUri = targetUri
                    mimeType = track.mimeType ?: "audio/mp4"
                    headers = emptyMap()
                    stats = StreamStats("Offline Download", file.extension.uppercase(), 0, "Local Disk", false)
                    DebugLogger.i("DesktopAudio", "Playing offline download '${track.title}'")
                }
                track.isLocalOrDownloaded -> {
                    val file = File(track.uri)
                    targetUri = if (file.exists()) file.toURI().toString() else track.uri
                    rawUpstreamUri = targetUri
                    mimeType = track.mimeType
                    headers = emptyMap()
                    stats = StreamStats("Local File", file.extension.uppercase(), 0, "Disk", false)
                    DebugLogger.i("DesktopAudio", "Loading local file '${track.title}'")
                }
                else -> {
                    val resolver = streamUrlResolver
                    if (resolver == null) {
                        _state.update { it.copy(isBuffering = false, errorMessage = "Stream resolver not ready") }
                        return@launch
                    }
                    val stream = resolver(track, forceRefresh)
                    if (stream == null) {
                        DebugLogger.e("DesktopAudio", "Failed to resolve stream URL for '${track.title}' (${track.id})")
                        _state.update {
                            it.copy(isBuffering = false, errorMessage = "Could not resolve audio stream for ${track.title}")
                        }
                        return@launch
                    }
                    rawUpstreamUri = stream.url
                    mimeType = stream.mimeType
                    headers = stream.headers
                    // Route through local loopback proxy so JavaFX sends exact InnerTube headers!
                    targetUri = DesktopStreamProxy.register(stream)
                    stats = StreamStats(
                        sourceLabel = "YouTube Music",
                        codec = stream.mimeType.substringBefore(';').substringAfter('/'),
                        bitrateKbps = stream.bitrateKbps,
                        clientName = stream.clientName,
                        usedIpv4 = stream.usedIpv4,
                    )
                    DebugLogger.i("DesktopAudio", "Proxying ${track.id} via ${stream.clientName} (${stream.mimeType}, ${stream.bitrateKbps} kbps)")
                }
            }

            _state.update { it.copy(stats = stats) }

            val lower = (mimeType ?: rawUpstreamUri).lowercase()
            val fxUnsupported = lower.contains(".flac") ||
                lower.contains(".ogg") ||
                lower.contains(".opus") ||
                lower.contains("audio/webm") ||
                lower.contains("opus")

            if (fxUnsupported && checkMpv()) {
                startMpv(track, rawUpstreamUri, headers)
            } else if (fxUnsupported) {
                val msg = "Codec requires mpv on PATH (built-in engine supports MP3/M4A/AAC/WAV)"
                DebugLogger.w("DesktopAudio", "$msg for '${track.title}'")
                _state.update { it.copy(isBuffering = false, errorMessage = msg) }
            } else {
                startJavaFx(track, targetUri, rawUpstreamUri, headers)
            }
        }
    }

    private fun startJavaFx(track: Track, proxyOrFileUri: String, rawUri: String, headers: Map<String, String>) {
        ensureFxStarted {
            runCatching {
                val media = Media(proxyOrFileUri)
                val player = MediaPlayer(media)
                player.volume = _state.value.volume.toDouble()
                player.rate = _state.value.playbackSpeed.toDouble()

                player.setOnReady {
                    val durMs = media.duration?.toMillis()?.toLong()?.takeIf { it > 0L } ?: track.durationMs
                    _state.update { it.copy(isBuffering = false, isPlaying = true, durationMs = durMs) }
                    player.play()
                    startPositionPolling()
                }
                player.setOnPlaying {
                    _state.update { it.copy(isPlaying = true, isBuffering = false) }
                    startPositionPolling()
                }
                player.setOnPaused { _state.update { it.copy(isPlaying = false) } }
                player.setOnEndOfMedia { handleTrackEnded() }
                player.setOnError {
                    val err = player.error
                    DebugLogger.e("DesktopAudio", "JavaFX error for '${track.title}': ${err?.message}", err)
                    if (track.isStream && retriedRefreshForTrackId != track.id) {
                        retriedRefreshForTrackId = track.id
                        DebugLogger.w("DesktopAudio", "Retrying stream URL refresh for ${track.id}")
                        loadAndPlayCurrent(forceRefresh = true)
                    } else if (checkMpv()) {
                        DebugLogger.w("DesktopAudio", "Falling back to mpv for '${track.title}'")
                        startMpv(track, rawUri, headers)
                    } else {
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                isBuffering = false,
                                errorMessage = err?.message ?: "Desktop playback error",
                            )
                        }
                    }
                }
                fxPlayer = player
            }.onFailure { t ->
                DebugLogger.e("DesktopAudio", "MediaPlayer init failed for '${track.title}'", t)
                if (checkMpv()) startMpv(track, rawUri, headers)
                else _state.update {
                    it.copy(isPlaying = false, isBuffering = false, errorMessage = t.message ?: "Unsupported audio URI")
                }
            }
        }
    }

    private fun startMpv(track: Track, uri: String, headers: Map<String, String>) {
        usingMpv = true
        mpvStartTimeMs = System.currentTimeMillis()
        scope.launch {
            runCatching {
                val cmd = mutableListOf(
                    "mpv", "--no-video", "--vo=null", "--really-quiet",
                    "--volume=${(_state.value.volume * 100).toInt()}",
                    "--speed=${_state.value.playbackSpeed}",
                )
                headers["User-Agent"]?.let { cmd.add("--user-agent=$it") }
                headers["Referer"]?.let { cmd.add("--referrer=$it") }
                cmd.add(uri)

                val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
                mpvProcess = proc
                _state.update { it.copy(isBuffering = false, isPlaying = true) }
                startPositionPolling()
                val exit = proc.waitFor()
                if (mpvProcess === proc) {
                    mpvProcess = null
                    if (exit == 0) handleTrackEnded()
                    else {
                        DebugLogger.e("DesktopAudio", "mpv exited with code $exit for '${track.title}'")
                        _state.update { it.copy(isPlaying = false, isBuffering = false) }
                    }
                }
            }.onFailure { t ->
                DebugLogger.e("DesktopAudio", "mpv launch failed", t)
                _state.update {
                    it.copy(isPlaying = false, isBuffering = false, errorMessage = "mpv launch failed: ${t.message}")
                }
            }
        }
    }

    private fun startPositionPolling() {
        positionJob?.cancel()
        positionJob = scope.launch {
            while (isActive) {
                if (usingMpv) {
                    if (_state.value.isPlaying) {
                        val pos = System.currentTimeMillis() - mpvStartTimeMs
                        _state.update { it.copy(positionMs = pos.coerceAtLeast(0L)) }
                    }
                } else {
                    val player = fxPlayer
                    if (player != null) {
                        runCatching {
                            Platform.runLater {
                                runCatching {
                                    val pos = player.currentTime?.toMillis()?.toLong() ?: 0L
                                    val dur = player.totalDuration?.toMillis()?.toLong() ?: 0L
                                    _state.update {
                                        it.copy(
                                            positionMs = pos.coerceAtLeast(0L),
                                            durationMs = if (dur > 0L) dur else it.durationMs,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                delay(400L)
            }
        }
    }

    override fun play() {
        if (usingMpv) return
        val p = fxPlayer
        if (p != null) runCatching { Platform.runLater { p.play() } }
        else if (_state.value.currentTrack != null) loadAndPlayCurrent(false)
    }

    override fun pause() {
        if (usingMpv) {
            stopCurrentBackends()
            _state.update { it.copy(isPlaying = false) }
            return
        }
        fxPlayer?.let { p -> runCatching { Platform.runLater { p.pause() } } }
    }

    override fun togglePlayPause() {
        if (_state.value.isPlaying) pause() else play()
    }

    override fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        if (!usingMpv) {
            fxPlayer?.let { p ->
                runCatching { Platform.runLater { p.seek(Duration.millis(clamped.toDouble())) } }
            }
        }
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
        if (snap.positionMs > 3000L && !usingMpv) { seekTo(0L); return }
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
            RepeatMode.ONE -> if (usingMpv) loadAndPlayCurrent(false) else { seekTo(0L); play() }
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
        fxPlayer?.let { p -> runCatching { Platform.runLater { p.volume = v.toDouble() } } }
        _state.update { it.copy(volume = v) }
    }

    override fun setPlaybackSpeed(speed: Float) {
        val s = speed.coerceIn(0.5f, 2.0f)
        fxPlayer?.let { p -> runCatching { Platform.runLater { p.rate = s.toDouble() } } }
        _state.update { it.copy(playbackSpeed = s) }
    }

    override fun setSkipSilence(enabled: Boolean) {
        // Not exposed by OpenJFX MediaPlayer; persisted for Android / future backends.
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

    override fun release() {
        activeLoadJob?.cancel()
        stopCurrentBackends()
        DesktopStreamProxy.stop()
        scope.cancel()
    }

    companion object {
        private val fxInitialized = AtomicBoolean(false)
    }
}

actual fun createAudioPlayerEngine(): AudioPlayerEngine = DesktopAudioPlayerEngine()
