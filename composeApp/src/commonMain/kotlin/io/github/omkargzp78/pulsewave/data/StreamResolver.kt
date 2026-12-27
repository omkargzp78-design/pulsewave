/*
 * PulseWave — GPL-3.0
 * Inspired by StreamResolver.kt, PlayerClient.kt, and YouTubeAddressFamily.kt
 * from TeamBitChord/BitChord.
 */
package io.github.omkargzp78.pulsewave.data

import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.AudioQuality
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.platform.currentEpochMillis
import io.github.omkargzp78.pulsewave.platform.isDesktopPlatform
import io.github.omkargzp78.pulsewave.playback.ResolvedStream
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Url
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

private data class InnerTubeClientProfile(
    val clientName: String,
    val clientId: String,
    val clientVersion: String,
    val userAgent: String,
    val endpoint: String,
    val origin: String? = null,
    val androidSdkVersion: Int? = null,
) {
    fun mediaHeaders(): Map<String, String> = buildMap {
        put("User-Agent", userAgent)
        origin?.let {
            put("Origin", it)
            put("Referer", "$it/")
        }
    }
}

class StreamResolver(
    private val normalClient: HttpClient,
    private val ipv4Client: HttpClient,
    private val ytSource: YouTubeMusicSource,
    private val qualityProvider: () -> AudioQuality,
    private val ipv4FallbackEnabled: () -> Boolean,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val cache = LinkedHashMap<String, ResolvedStream>()
    private var preferIpv4 = false

    private val clientProfiles = listOf(
        InnerTubeClientProfile(
            clientName = "ANDROID_VR",
            clientId = "28",
            clientVersion = "1.65.10",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 " +
                "(Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            endpoint = "https://youtubei.googleapis.com/youtubei/v1/player",
            androidSdkVersion = 32,
        ),
        InnerTubeClientProfile(
            clientName = "IOS",
            clientId = "5",
            clientVersion = "21.26.4",
            userAgent = "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            endpoint = "https://youtubei.googleapis.com/youtubei/v1/player",
        ),
        InnerTubeClientProfile(
            clientName = "ANDROID",
            clientId = "3",
            clientVersion = "21.26.364",
            userAgent = "com.google.android.youtube/21.26.364 " +
                "(Linux; U; Android 15; en_US; Pixel 9 Pro; Build/AP4A.250205.002) gzip",
            endpoint = "https://youtubei.googleapis.com/youtubei/v1/player",
            androidSdkVersion = 35,
        ),
        InnerTubeClientProfile(
            clientName = "ANDROID_MUSIC",
            clientId = "21",
            clientVersion = "8.39.42",
            userAgent = "com.google.android.apps.youtube.music/8.39.42 " +
                "(Linux; U; Android 15; en_US; Pixel 9 Pro; Build/AP4A.250205.002) gzip",
            endpoint = "https://music.youtube.com/youtubei/v1/player",
            androidSdkVersion = 35,
        ),
        InnerTubeClientProfile(
            clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
            clientId = "85",
            clientVersion = "2.0",
            userAgent = "Mozilla/5.0 (SMART-TV; Linux; Tizen 4.0.0.2) AppleWebKit/605.1.15 " +
                "(KHTML, like Gecko) SamsungBrowser/9.2 TV Safari/605.1.15",
            endpoint = "https://www.youtube.com/youtubei/v1/player",
            origin = "https://www.youtube.com",
        ),
        InnerTubeClientProfile(
            clientName = "WEB_REMIX",
            clientId = "67",
            clientVersion = "1.20260707.12.00",
            userAgent = YouTubeMusicSource.WEB_USER_AGENT,
            endpoint = "https://music.youtube.com/youtubei/v1/player",
            origin = "https://music.youtube.com",
        ),
    )

    suspend fun resolve(track: Track, forceRefresh: Boolean = false): ResolvedStream? {
        val videoId = track.uri.removePrefix("yt:").trim()
        if (videoId.isBlank()) return null

        if (!forceRefresh) {
            cache[videoId]?.let { cached ->
                if (cached.expiresAtMs > currentEpochMillis() + EXPIRY_BUFFER_MS) {
                    DebugLogger.d("StreamResolver", "Cache hit $videoId (${cached.clientName})")
                    return cached
                }
                cache.remove(videoId)
            }
        } else {
            cache.remove(videoId)
        }

        ytSource.ensureVisitorData(refresh = forceRefresh)

        val attemptIpv4Modes = buildList {
            if (preferIpv4 && ipv4FallbackEnabled()) add(true)
            else {
                add(false)
                if (ipv4FallbackEnabled()) add(true)
            }
        }

        for (useIpv4 in attemptIpv4Modes) {
            val client = if (useIpv4) ipv4Client else normalClient
            if (useIpv4) DebugLogger.w("StreamResolver", "Retrying $videoId pinned to IPv4")
            for (profile in clientProfiles) {
                val candidate = tryProfile(client, profile, videoId, useIpv4) ?: continue
                if (probeUrl(client, candidate)) {
                    if (useIpv4 && !preferIpv4) {
                        preferIpv4 = true
                        DebugLogger.i("StreamResolver", "IPv4 fallback worked; pinning session")
                    }
                    cache[videoId] = candidate
                    while (cache.size > 40) {
                        cache.keys.firstOrNull()?.let(cache::remove) ?: break
                    }
                    return candidate
                }
            }
        }

        DebugLogger.e("StreamResolver", "All ${clientProfiles.size} InnerTube clients failed for $videoId")
        return null
    }

    private suspend fun tryProfile(
        client: HttpClient,
        profile: InnerTubeClientProfile,
        videoId: String,
        usedIpv4: Boolean,
    ): ResolvedStream? = runCatching {
        val body = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", profile.clientName)
                    put("clientVersion", profile.clientVersion)
                    put("hl", "en")
                    put("gl", "US")
                    profile.androidSdkVersion?.let { put("androidSdkVersion", it) }
                    ytSource.visitorData?.let { put("visitorData", it) }
                }
            }
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }

        val respText = client.post(profile.endpoint) {
            contentType(ContentType.Application.Json)
            header("User-Agent", profile.userAgent)
            header("X-YouTube-Client-Name", profile.clientId)
            header("X-YouTube-Client-Version", profile.clientVersion)
            profile.origin?.let {
                header("Origin", it)
                header("Referer", "$it/")
            }
            setBody(body.toString())
        }.bodyAsText()

        val root = json.parseToJsonElement(respText).jsonObject
        val status = (root["playabilityStatus"] as? JsonObject)
            ?.let { (it["status"] as? JsonPrimitive)?.contentOrNull }
        if (status != "OK") {
            val reason = (root["playabilityStatus"] as? JsonObject)
                ?.let { (it["reason"] as? JsonPrimitive)?.contentOrNull }
            DebugLogger.w("StreamResolver", "${profile.clientName} rejected $videoId: $status ($reason)")
            return null
        }

        val streamingData = root["streamingData"] as? JsonObject ?: return null
        val maxBps = qualityProvider().maxKbps * 1000
        val preferMp4 = isDesktopPlatform()

        data class CandidateFormat(val url: String, val mime: String, val bitrate: Int, val isMp4: Boolean, val isAudioOnly: Boolean)

        fun collect(arr: JsonArray?, audioOnlyFlag: Boolean): List<CandidateFormat> =
            arr?.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val mime = (obj["mimeType"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                if (audioOnlyFlag && !mime.startsWith("audio/")) return@mapNotNull null
                if (!audioOnlyFlag && !mime.startsWith("video/mp4")) return@mapNotNull null
                val directUrl = (obj["url"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                val bitrate = (obj["bitrate"] as? JsonPrimitive)?.intOrNull
                    ?: (obj["averageBitrate"] as? JsonPrimitive)?.intOrNull
                    ?: 128_000
                CandidateFormat(directUrl, mime, bitrate, mime.contains("mp4"), audioOnlyFlag)
            }.orEmpty()

        val candidates = collect(streamingData["adaptiveFormats"] as? JsonArray, true)
            .ifEmpty { collect(streamingData["formats"] as? JsonArray, false) }

        if (candidates.isEmpty()) {
            DebugLogger.w("StreamResolver", "${profile.clientName} had no direct URLs for $videoId (ciphered/PoToken?)")
            return null
        }

        val chosen = candidates
            .sortedWith(
                compareByDescending<CandidateFormat> { it.isAudioOnly }
                    .thenByDescending { if (preferMp4) it.isMp4 else true }
                    .thenByDescending { it.bitrate <= maxBps }
                    .thenByDescending { if (it.bitrate <= maxBps) it.bitrate else -it.bitrate },
            )
            .first()

        ResolvedStream(
            url = chosen.url,
            mimeType = chosen.mime,
            bitrateKbps = chosen.bitrate / 1000,
            headers = profile.mediaHeaders(),
            expiresAtMs = extractExpireEpochMs(chosen.url) ?: (currentEpochMillis() + DEFAULT_TTL_MS),
            clientName = profile.clientName,
            usedIpv4 = usedIpv4,
        )
    }.onFailure { t ->
        DebugLogger.w("StreamResolver", "${profile.clientName} error for $videoId: ${t.message}")
    }.getOrNull()

    private suspend fun probeUrl(client: HttpClient, stream: ResolvedStream): Boolean = runCatching {
        val resp = client.get(stream.url) {
            header("Range", "bytes=0-4096")
            stream.headers.forEach { (k, v) -> header(k, v) }
        }
        val code = resp.status.value
        val contentType = resp.headers["Content-Type"].orEmpty()
        val ok = code in 200..299 &&
            (contentType.startsWith("audio/", true) || contentType.startsWith("video/mp4", true))
        if (!ok) {
            DebugLogger.w("StreamResolver", "Probe failed (${stream.clientName}): HTTP $code type=$contentType")
        }
        ok
    }.getOrElse { t ->
        DebugLogger.w("StreamResolver", "Probe exception (${stream.clientName}): ${t.message}")
        false
    }

    private fun extractExpireEpochMs(url: String): Long? = runCatching {
        Url(url).parameters["expire"]?.toLongOrNull()?.times(1000L)
    }.getOrNull()

    companion object {
        private const val EXPIRY_BUFFER_MS = 2 * 60 * 1000L
        private const val DEFAULT_TTL_MS = 45 * 60 * 1000L
    }
}
