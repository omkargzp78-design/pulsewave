/*
 * PulseWave — GPL-3.0
 * Adapted from patterns in TeamBitChord/BitChord (PlaybackService.kt).
 */
package io.github.omkargzp78.pulsewave.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import io.github.omkargzp78.pulsewave.logging.DebugLogger
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Stores InnerTube client headers for active streams. Matches by exact URL first,
 * then falls back to active googlevideo.com headers so HTTP 302 redirects never
 * drop the required User-Agent / Origin / Referer headers.
 */
object AndroidStreamHeaders {
    private val byUrl = ConcurrentHashMap<String, Map<String, String>>()

    @Volatile
    private var activeStreamHeaders: Map<String, String> = emptyMap()

    fun register(url: String, headers: Map<String, String>) {
        if (headers.isNotEmpty()) {
            byUrl[url] = headers
            activeStreamHeaders = headers
            if (byUrl.size > 24) {
                val oldest = byUrl.keys.firstOrNull()
                if (oldest != null) byUrl.remove(oldest)
            }
        }
    }

    fun headersFor(url: String): Map<String, String> {
        byUrl[url]?.let { return it }
        val lower = url.lowercase()
        if (lower.contains("googlevideo.com") || lower.contains("youtube.com")) {
            return activeStreamHeaders
        }
        return emptyMap()
    }

    fun clear() {
        byUrl.clear()
        activeStreamHeaders = emptyMap()
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
class PulseWavePlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        DebugLogger.i("PlaybackService", "Creating Media3 ExoPlayer service")

        val headerInterceptor = Interceptor { chain ->
            val request = chain.request()
            val extra = AndroidStreamHeaders.headersFor(request.url.toString())
            if (extra.isEmpty()) {
                chain.proceed(request)
            } else {
                val builder = request.newBuilder()
                extra.forEach { (k, v) -> builder.header(k, v) }
                chain.proceed(builder.build())
            }
        }

        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor(headerInterceptor)
            .build()

        val httpFactory = OkHttpDataSource.Factory(okHttpClient)
        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                DebugLogger.e(
                    "ExoPlayer",
                    "Playback error [${error.errorCodeName}]: ${error.message}",
                    error,
                )
            }
        })

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val sessionPendingIntent = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                0,
                it,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

        val sessionBuilder = MediaSession.Builder(this, player)
        if (sessionPendingIntent != null) {
            sessionBuilder.setSessionActivity(sessionPendingIntent)
        }

        exoPlayer = player
        mediaSession = sessionBuilder.build()
        activePlayerRef = player
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        DebugLogger.i("PlaybackService", "Destroying Media3 service")
        activePlayerRef = null
        mediaSession?.release()
        mediaSession = null
        exoPlayer?.release()
        exoPlayer = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        var activePlayerRef: ExoPlayer? = null
    }
}
