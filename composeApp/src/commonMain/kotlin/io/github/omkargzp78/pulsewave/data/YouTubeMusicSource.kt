/*
 * PulseWave — GPL-3.0
 * Inspired by Innertube.kt & InnertubeParser.kt from TeamBitChord/BitChord.
 */
package io.github.omkargzp78.pulsewave.data

import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.BrowseCard
import io.github.omkargzp78.pulsewave.model.BrowseCardType
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.model.TrackSource
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.concurrent.Volatile

data class SearchResponse(
    val tracks: List<Track>,
    val cards: List<BrowseCard>,
)

class YouTubeMusicSource(
    private val httpClient: () -> HttpClient,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Volatile
    var visitorData: String? = null
        private set

    suspend fun ensureVisitorData(refresh: Boolean = false): String? {
        if (!refresh && !visitorData.isNullOrBlank()) return visitorData
        val minted = runCatching {
            val raw = httpClient().get("https://www.youtube.com/sw.js_data") {
                header("User-Agent", WEB_USER_AGENT)
            }.bodyAsText()
            val cleaned = raw.substringAfter('\n', raw.drop(5))
            val parsed = json.parseToJsonElement(cleaned)
            findVisitorData(parsed)
        }.onFailure { t ->
            DebugLogger.w("InnerTube", "Could not mint visitorData: ${t.message}")
        }.getOrNull()

        if (!minted.isNullOrBlank()) {
            visitorData = minted
            DebugLogger.d("InnerTube", "Minted visitorData token (${minted.length} chars)")
        }
        return visitorData
    }

    suspend fun search(query: String): SearchResponse {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return SearchResponse(emptyList(), emptyList())

        return runCatching {
            val payload = buildJsonObject {
                putJsonObject("context") {
                    putJsonObject("client") {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", WEB_REMIX_VERSION)
                        put("hl", "en")
                        put("gl", "US")
                        visitorData?.let { put("visitorData", it) }
                    }
                }
                put("query", trimmed)
            }

            val responseText = httpClient().post("$MUSIC_BASE/search") {
                contentType(ContentType.Application.Json)
                header("User-Agent", WEB_USER_AGENT)
                header("Origin", MUSIC_ORIGIN)
                header("Referer", "$MUSIC_ORIGIN/")
                header("X-YouTube-Client-Name", "67")
                header("X-YouTube-Client-Version", WEB_REMIX_VERSION)
                setBody(payload.toString())
            }.bodyAsText()

            val root = json.parseToJsonElement(responseText).jsonObject
            extractVisitorFromContext(root)?.let { if (visitorData == null) visitorData = it }

            val result = parseSearch(root)
            DebugLogger.i("InnerTube", "Search '$trimmed' -> ${result.tracks.size} songs, ${result.cards.size} cards")
            result
        }.getOrElse { t ->
            DebugLogger.e("InnerTube", "Search failed for '$trimmed'", t)
            SearchResponse(emptyList(), emptyList())
        }
    }

    suspend fun homeRecommendations(): List<Track> {
        // Use a lightweight public music chart/trending query as dependable guest home feed
        val featured = runCatching {
            val payload = buildJsonObject {
                putJsonObject("context") {
                    putJsonObject("client") {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", WEB_REMIX_VERSION)
                        put("hl", "en")
                        put("gl", "US")
                    }
                }
                put("browseId", "FEmusic_home")
            }
            val text = httpClient().post("$MUSIC_BASE/browse") {
                contentType(ContentType.Application.Json)
                header("User-Agent", WEB_USER_AGENT)
                header("Origin", MUSIC_ORIGIN)
                header("Referer", "$MUSIC_ORIGIN/")
                header("X-YouTube-Client-Name", "67")
                header("X-YouTube-Client-Version", WEB_REMIX_VERSION)
                setBody(payload.toString())
            }.bodyAsText()
            val root = json.parseToJsonElement(text).jsonObject
            extractVisitorFromContext(root)?.let { if (visitorData == null) visitorData = it }
            parseSearch(root).tracks
        }.onFailure { t ->
            DebugLogger.w("InnerTube", "Home browse failed: ${t.message}")
        }.getOrDefault(emptyList())

        return if (featured.isNotEmpty()) {
            DebugLogger.i("InnerTube", "Home feed loaded ${featured.size} tracks")
            featured.take(20)
        } else {
            search("top music hits").tracks.take(16)
        }
    }

    private fun parseSearch(root: JsonObject): SearchResponse {
        val tracks = mutableListOf<Track>()
        val cards = mutableListOf<BrowseCard>()
        val seenTracks = HashSet<String>()
        val seenCards = HashSet<String>()

        // 1. Check promoted card shelf first
        collectRenderers(root, "musicCardShelfRenderer").forEach { card ->
            parseCardTrack(card)?.let { track ->
                if (seenTracks.add(track.id)) tracks.add(track)
            }
        }

        // 2. Parse responsive list rows; check browse items BEFORE videoId
        collectRenderers(root, "musicResponsiveListItemRenderer").forEach { row ->
            val browse = parseBrowseCard(row)
            if (browse != null) {
                if (seenCards.add(browse.id)) cards.add(browse)
            } else {
                parseResponsiveTrack(row)?.let { track ->
                    if (seenTracks.add(track.id)) tracks.add(track)
                }
            }
        }

        // 3. Parse two-row items (home shelves / carousels)
        collectRenderers(root, "musicTwoRowItemRenderer").forEach { item ->
            val videoId = item.obj("navigationEndpoint")?.obj("watchEndpoint")?.str("videoId")
            if (!videoId.isNullOrBlank()) {
                val title = item.obj("title").runsText().ifBlank { return@forEach }
                val subtitle = item.obj("subtitle").runsText()
                val art = item.obj("thumbnailRenderer")
                    ?.obj("musicThumbnailRenderer")
                    ?.obj("thumbnail")
                    ?.arr("thumbnails")
                    ?.bestThumbnailUrl()
                val id = "yt:$videoId"
                if (seenTracks.add(id)) {
                    tracks.add(
                        Track(
                            id = id,
                            title = title,
                            artist = subtitle.split(" • ").firstOrNull().orEmpty().ifBlank { "YouTube Music" },
                            durationMs = 0L,
                            artworkUrl = art,
                            uri = videoId,
                            source = TrackSource.YOUTUBE_MUSIC,
                        ),
                    )
                }
            }
        }

        return SearchResponse(tracks, cards)
    }

    private fun parseCardTrack(card: JsonObject): Track? {
        val videoId = card.obj("onTap")?.obj("watchEndpoint")?.str("videoId")
            ?: card.obj("title")?.arr("runs")?.firstOrNull()?.jsonObjOrNull()
                ?.obj("navigationEndpoint")?.obj("watchEndpoint")?.str("videoId")
            ?: return null
        val title = card.obj("title").runsText().ifBlank { return null }
        val subtitleRuns = card.obj("subtitle").runsList()
        val artist = subtitleRuns.firstOrNull { it != "Song" && it != "Video" && !it.contains(":") } ?: "YouTube Music"
        val art = card.obj("thumbnail")
            ?.obj("musicThumbnailRenderer")
            ?.obj("thumbnail")
            ?.arr("thumbnails")
            ?.bestThumbnailUrl()
        val durationMs = subtitleRuns.firstNotNullOfOrNull(::parseDurationMs) ?: 0L
        return Track(
            id = "yt:$videoId",
            title = title,
            artist = artist,
            durationMs = durationMs,
            artworkUrl = art,
            uri = videoId,
            source = TrackSource.YOUTUBE_MUSIC,
        )
    }

    private fun parseBrowseCard(row: JsonObject): BrowseCard? {
        val browseEndpoint = row.obj("navigationEndpoint")?.obj("browseEndpoint") ?: return null
        val browseId = browseEndpoint.str("browseId") ?: return null
        val pageType = browseEndpoint
            .obj("browseEndpointContextSupportedConfigs")
            ?.obj("browseEndpointContextMusicConfig")
            ?.str("pageType")
            .orEmpty()

        val type = when {
            pageType.contains("ALBUM", ignoreCase = true) || browseId.startsWith("MPREb_") -> BrowseCardType.ALBUM
            pageType.contains("ARTIST", ignoreCase = true) || browseId.startsWith("UC") -> BrowseCardType.ARTIST
            pageType.contains("PLAYLIST", ignoreCase = true) || browseId.startsWith("VL") -> BrowseCardType.PLAYLIST
            else -> return null
        }

        val cols = row.arr("flexColumns") ?: return null
        val title = cols.getOrNull(0)?.jsonObjOrNull()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")?.obj("text").runsText()
            .ifBlank { return null }
        val subtitle = cols.getOrNull(1)?.jsonObjOrNull()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")?.obj("text").runsText()
        val art = row.obj("thumbnail")
            ?.obj("musicThumbnailRenderer")
            ?.obj("thumbnail")
            ?.arr("thumbnails")
            ?.bestThumbnailUrl()

        return BrowseCard(
            id = browseId,
            title = title,
            subtitle = subtitle,
            artworkUrl = art,
            type = type,
        )
    }

    private fun parseResponsiveTrack(row: JsonObject): Track? {
        val videoId = row.obj("playlistItemData")?.str("videoId")
            ?: row.obj("overlay")
                ?.obj("musicItemThumbnailOverlayRenderer")
                ?.obj("content")
                ?.obj("musicPlayButtonRenderer")
                ?.obj("playNavigationEndpoint")
                ?.obj("watchEndpoint")
                ?.str("videoId")
            ?: return null

        val cols = row.arr("flexColumns") ?: return null
        val title = cols.getOrNull(0)?.jsonObjOrNull()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")?.obj("text").runsText()
            .ifBlank { return null }

        val metaRuns = cols.getOrNull(1)?.jsonObjOrNull()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")?.obj("text").runsList()
            .filter { it.isNotBlank() && it != " • " && it != "•" }

        val filteredMeta = metaRuns.filterNot {
            it.equals("Song", true) || it.equals("Video", true) || it.equals("Single", true) ||
                it.equals("EP", true) || it.equals("Album", true)
        }
        val durationMs = filteredMeta.firstNotNullOfOrNull(::parseDurationMs) ?: 0L
        val nonDuration = filteredMeta.filter { parseDurationMs(it) == null }
        val artist = nonDuration.getOrNull(0).orEmpty().ifBlank { "YouTube Music" }
        val album = nonDuration.getOrNull(1).orEmpty()

        val art = row.obj("thumbnail")
            ?.obj("musicThumbnailRenderer")
            ?.obj("thumbnail")
            ?.arr("thumbnails")
            ?.bestThumbnailUrl()

        return Track(
            id = "yt:$videoId",
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            artworkUrl = art,
            uri = videoId,
            source = TrackSource.YOUTUBE_MUSIC,
        )
    }

    private fun collectRenderers(element: JsonElement, key: String, out: MutableList<JsonObject> = mutableListOf()): List<JsonObject> {
        when (element) {
            is JsonObject -> {
                element[key]?.jsonObjOrNull()?.let { out.add(it) }
                element.values.forEach { collectRenderers(it, key, out) }
            }
            is JsonArray -> element.forEach { collectRenderers(it, key, out) }
            else -> Unit
        }
        return out
    }

    private fun findVisitorData(element: JsonElement): String? {
        when (element) {
            is JsonPrimitive -> {
                val s = element.contentOrNull
                if (s != null && s.startsWith("Cg") && s.length in 24..300 && s.all { it.isLetterOrDigit() || it in "-_=+%" }) {
                    return s
                }
            }
            is JsonArray -> element.forEach { findVisitorData(it)?.let { found -> return found } }
            is JsonObject -> element.values.forEach { findVisitorData(it)?.let { found -> return found } }
        }
        return null
    }

    private fun extractVisitorFromContext(root: JsonObject): String? =
        root.obj("responseContext")?.str("visitorData")

    private fun parseDurationMs(text: String): Long? {
        val parts = text.trim().split(":")
        if (parts.size !in 2..3) return null
        val nums = parts.map { it.toLongOrNull() ?: return null }
        return when (nums.size) {
            2 -> (nums[0] * 60 + nums[1]) * 1000L
            else -> (nums[0] * 3600 + nums[1] * 60 + nums[2]) * 1000L
        }
    }

    private fun JsonElement?.jsonObjOrNull(): JsonObject? = this as? JsonObject
    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject?.runsList(): List<String> =
        this?.arr("runs")?.mapNotNull { (it as? JsonObject)?.str("text") }.orEmpty()

    private fun JsonObject?.runsText(): String = runsList().joinToString("")

    private fun JsonArray.bestThumbnailUrl(): String? {
        val raw = mapNotNull { it as? JsonObject }
            .maxByOrNull { (it["width"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0 }
            ?.str("url")
            ?: return null
        return if (raw.startsWith("//")) "https:$raw" else raw
    }

    companion object {
        private const val MUSIC_BASE = "https://music.youtube.com/youtubei/v1"
        private const val MUSIC_ORIGIN = "https://music.youtube.com"
        private const val WEB_REMIX_VERSION = "1.20260707.12.00"
        const val WEB_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"
    }
}
