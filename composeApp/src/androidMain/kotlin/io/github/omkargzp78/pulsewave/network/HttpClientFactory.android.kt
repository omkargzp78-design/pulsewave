/*
 * PulseWave — GPL-3.0
 * Adapted from YouTubeAddressFamily pattern in TeamBitChord/BitChord.
 */
package io.github.omkargzp78.pulsewave.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import okhttp3.Dns
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

private val YOUTUBE_DOMAINS = listOf(
    "youtube.com",
    "youtubei.googleapis.com",
    "googlevideo.com",
    "youtu.be",
    "ytimg.com",
)

private fun isYouTubeHost(host: String): Boolean {
    val h = host.lowercase()
    return YOUTUBE_DOMAINS.any { h == it || h.endsWith(".$it") }
}

private val ipv4YouTubeDns = Dns { host ->
    val all = Dns.SYSTEM.lookup(host)
    if (!isYouTubeHost(host)) all
    else all.filterIsInstance<Inet4Address>().ifEmpty { all }
}

actual fun createPlatformHttpClient(forceIpv4ForYouTube: Boolean): HttpClient = HttpClient(OkHttp) {
    engine {
        config {
            connectTimeout(15, TimeUnit.SECONDS)
            readTimeout(20, TimeUnit.SECONDS)
            followRedirects(true)
            if (forceIpv4ForYouTube) {
                dns(ipv4YouTubeDns)
            }
        }
    }
    install(HttpTimeout) {
        requestTimeoutMillis = 25_000
        connectTimeoutMillis = 15_000
        socketTimeoutMillis = 20_000
    }
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                isLenient = true
            },
        )
    }
}
