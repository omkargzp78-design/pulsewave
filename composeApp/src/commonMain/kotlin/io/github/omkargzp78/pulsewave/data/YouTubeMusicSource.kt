/*
 * PulseWave — GPL-3.0
 * Inspired by Innertube.kt & InnertubeParser.kt from TeamBitChord/BitChord.
 */
package io.github.omkargzp78.pulsewave.data

import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.BrowseCard
import io.github.omkargzp78.pulsewave.model.BrowseCardType
import io.github.omkargzp78.pulsewave.model.CollectionDetail
import io.github.omkargzp78.pulsewave.model.HomeShelf
import io.github.omkargzp78.pulsewave.model.MoodGenreChip
import io.github.omkargzp78.pulsewave.model.SearchFilter
import io.github.omkargzp78.pulsewave.model.ShelfItem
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

data class ExploreResponse(
    val shelves: List<HomeShelf>,
    val moods: List<MoodGenreChip>,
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
            findVisitorData(json.parseToJsonElement(cleaned))
        }.onFailure { t ->
            DebugLogger.w("InnerTube", "Could not mint visitorData: ${t.message}")
        }.getOrNull()

        if (!minted.isNullOrBlank()) {
            visitorData = minted
            DebugLogger.d("InnerTube", "Minted visitorData (${minted.length} chars)")
        }
        return visitorData
    }

    private suspend fun postMusic(endpoint: String, extraBody: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit): JsonObject {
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
            extraBody()
        }
        val text = httpClient().post("$MUSIC_BASE/$endpoint") {
            contentType(ContentType.Application.Json)
            header("User-Agent", WEB_USER_AGENT)
            header("Origin", MUSIC_ORIGIN)
            header("Referer", "$MUSIC_ORIGIN/")
            header("X-YouTube-Client-Name", "67")
            header("X-YouTube-Client-Version", WEB_REMIX_VERSION)
            setBody(payload.toString())
        }.bodyAsText()
        val root = json.parseToJsonElement(text).jsonObject
        root.obj("responseContext")?.str("visitorData")?.let { if (visitorData == null) visitorData = it }
        return root
    }

    suspend fun fetchHomeShelves(): List<HomeShelf> {
        val shelves = runCatching {
            val root = postMusic("browse") { put("browseId", "FEmusic_home") }
            parseShelves(root)
        }.onFailure { t ->
            DebugLogger.w("InnerTube", "Home browse failed: ${t.message}")
        }.getOrDefault(emptyList())

        if (shelves.isNotEmpty()) {
            DebugLogger.i("InnerTube", "Home loaded ${shelves.size} shelves")
            return shelves
        }

        // Graceful guest fallback shelves matching BitChord's rich home rows
        val mixes = search("top music mixes", SearchFilter.SONGS).tracks
        val releases = search("new music releases", SearchFilter.ALBUMS).cards
        val indie = search("indie alternative hits", SearchFilter.SONGS).tracks
        return buildList {
            if (mixes.isNotEmpty()) add(HomeShelf("Song mixes", items = mixes.take(12).map { ShelfItem.SongItem(it) }))
            if (releases.isNotEmpty()) add(HomeShelf("New releases", items = releases.take(12).map { ShelfItem.CardItem(it) }))
            if (indie.isNotEmpty()) add(HomeShelf("Indie & alternative", items = indie.take(12).map { ShelfItem.SongItem(it) }))
        }
    }

    suspend fun fetchExplore(): ExploreResponse {
        val root = runCatching { postMusic("browse") { put("browseId", "FEmusic_explore") } }
            .onFailure { DebugLogger.w("InnerTube", "Explore browse failed: ${it.message}") }
            .getOrNull()

        val shelves = root?.let(::parseShelves).orEmpty()
        val moods = root?.let { r ->
            collectRenderers(r, "musicNavigationButtonRenderer").mapNotNull { btn ->
                val title = btn.obj("buttonText").runsText().ifBlank { return@mapNotNull null }
                val params = btn.obj("clickCommand")?.obj("browseEndpoint")?.str("params") ?: return@mapNotNull null
                MoodGenreChip(title = title, params = params)
            }.distinctBy { it.title }.take(18)
        }.orEmpty()

        val finalShelves = if (shelves.isNotEmpty()) shelves else {
            val charts = search("global top charts songs", SearchFilter.SONGS).tracks
            val albums = search("new albums 2026", SearchFilter.ALBUMS).cards
            buildList {
                if (charts.isNotEmpty()) add(HomeShelf("Top charts", items = charts.take(12).map { ShelfItem.SongItem(it) }))
                if (albums.isNotEmpty()) add(HomeShelf("New albums & singles", items = albums.take(12).map { ShelfItem.CardItem(it) }))
            }
        }
        return ExploreResponse(shelves = finalShelves, moods = moods)
    }

    suspend fun browseMoodGenre(title: String, params: String): List<HomeShelf> = runCatching {
        val root = postMusic("browse") {
            put("browseId", "FEmusic_moods_and_genres_category")
            put("params", params)
        }
        parseShelves(root).ifEmpty {
            listOf(HomeShelf(title, items = search(title, SearchFilter.SONGS).tracks.map { ShelfItem.SongItem(it) }))
        }
    }.getOrDefault(emptyList())

    suspend fun browseCollection(browseId: String): CollectionDetail? = runCatching {
        val root = postMusic("browse") { put("browseId", browseId) }
        val header = collectRenderers(root, "musicResponsiveHeaderRenderer").firstOrNull()
            ?: collectRenderers(root, "musicDetailHeaderRenderer").firstOrNull()
            ?: collectRenderers(root, "musicImmersiveHeaderRenderer").firstOrNull()

        val title = header?.obj("title").runsText().ifBlank { "Collection" }
        val subtitle = header?.obj("subtitle").runsText()
            .ifBlank { header?.obj("straplineTextOne").runsText() }
        val art = header?.obj("thumbnail")?.obj("musicThumbnailRenderer")?.obj("thumbnail")?.arr("thumbnails")?.bestThumbnailUrl()
            ?: header?.obj("thumbnail")?.obj("croppedSquareThumbnailRenderer")?.obj("thumbnail")?.arr("thumbnails")?.bestThumbnailUrl()

        val seen = HashSet<String>()
        val tracks = collectRenderers(root, "musicResponsiveListItemRenderer")
            .mapNotNull { parseResponsiveTrack(it) }
            .filter { seen.add(it.id) }

        DebugLogger.i("InnerTube", "Browsed $browseId '$title' -> ${tracks.size} tracks")
        CollectionDetail(
            id = browseId,
            title = title,
            subtitle = subtitle,
            artworkUrl = art,
            tracks = tracks,
        )
    }.onFailure { t ->
        DebugLogger.e("InnerTube", "browseCollection failed for $browseId", t)
    }.getOrNull()

    suspend fun fetchSearchSuggestions(input: String): List<String> {
        val q = input.trim()
        if (q.length < 2) return emptyList()
        return runCatching {
            val root = postMusic("music/get_search_suggestions") { put("input", q) }
            collectRenderers(root, "searchSuggestionRenderer").mapNotNull { r ->
                val text = r.obj("navigationEndpoint")?.obj("searchEndpoint")?.str("query")
                    ?: r.obj("suggestion").runsText()
                text.takeIf { it.isNotBlank() }
            }.distinct().take(8)
        }.getOrDefault(emptyList())
    }

    suspend fun search(query: String, filter: SearchFilter = SearchFilter.ALL): SearchResponse {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return SearchResponse(emptyList(), emptyList())
        return runCatching {
            val root = postMusic("search") {
                put("query", trimmed)
                filter.params?.let { put("params", it) }
            }
            val result = parseSearch(root)
            DebugLogger.i("InnerTube", "Search '$trimmed' [${filter.label}] -> ${result.tracks.size} songs, ${result.cards.size} cards")
            result
        }.getOrElse { t ->
            DebugLogger.e("InnerTube", "Search failed for '$trimmed'", t)
            SearchResponse(emptyList(), emptyList())
        }
    }

    suspend fun fetchUpNext(videoId: String): List<Track> {
        val cleanId = videoId.removePrefix("yt:").trim()
        if (cleanId.isBlank()) return emptyList()
        return runCatching {
            val root = postMusic("next") {
                put("videoId", cleanId)
                put("playlistId", "RDAMVM$cleanId")
                put("isAudioOnly", true)
            }
            val seen = hashSetOf("yt:$cleanId")
            collectRenderers(root, "playlistPanelVideoRenderer").mapNotNull { r ->
                val id = r.str("videoId") ?: return@mapNotNull null
                val tid = "yt:$id"
                if (!seen.add(tid)) return@mapNotNull null
                val title = r.obj("title").runsText().ifBlank { return@mapNotNull null }
                val artist = r.obj("shortBylineText").runsList().firstOrNull { it != " • " && it != "•" }.orEmpty()
                val durText = r.obj("lengthText").runsText()
                val art = r.obj("thumbnail")?.arr("thumbnails")?.bestThumbnailUrl()
                Track(
                    id = tid,
                    title = title,
                    artist = artist.ifBlank { "YouTube Music" },
                    durationMs = parseDurationMs(durText) ?: 0L,
                    artworkUrl = art,
                    uri = id,
                    source = TrackSource.YOUTUBE_MUSIC,
                )
            }.take(15)
        }.onFailure { t ->
            DebugLogger.w("InnerTube", "UpNext failed for $cleanId: ${t.message}")
        }.getOrDefault(emptyList())
    }

    private fun parseShelves(root: JsonObject): List<HomeShelf> {
        val result = mutableListOf<HomeShelf>()
        collectRenderers(root, "musicCarouselShelfRenderer").forEach { shelf ->
            val title = shelf.obj("header")
                ?.obj("musicCarouselShelfBasicHeaderRenderer")
                ?.obj("title").runsText()
                .ifBlank { return@forEach }

            val items = mutableListOf<ShelfItem>()
            shelf.arr("contents")?.forEach { entry ->
                val obj = entry as? JsonObject ?: return@forEach
                obj.obj("musicTwoRowItemRenderer")?.let { two ->
                    parseTwoRowItem(two)?.let { items.add(it) }
                }
                obj.obj("musicResponsiveListItemRenderer")?.let { row ->
                    val browse = parseBrowseCard(row)
                    if (browse != null) items.add(ShelfItem.CardItem(browse))
                    else parseResponsiveTrack(row)?.let { items.add(ShelfItem.SongItem(it)) }
                }
            }
            if (items.isNotEmpty()) {
                result.add(HomeShelf(title = title, items = items.take(18)))
            }
        }
        return result
    }

    private fun parseTwoRowItem(item: JsonObject): ShelfItem? {
        val title = item.obj("title").runsText().ifBlank { return null }
        val subtitle = item.obj("subtitle").runsText()
        val art = item.obj("thumbnailRenderer")
            ?.obj("musicThumbnailRenderer")
            ?.obj("thumbnail")
            ?.arr("thumbnails")
            ?.bestThumbnailUrl()

        val nav = item.obj("navigationEndpoint")
        val watchId = nav?.obj("watchEndpoint")?.str("videoId")
        val browse = nav?.obj("browseEndpoint")
        val browseId = browse?.str("browseId")

        if (!browseId.isNullOrBlank()) {
            val pageType = browse
                .obj("browseEndpointContextSupportedConfigs")
                ?.obj("browseEndpointContextMusicConfig")
                ?.str("pageType")
                .orEmpty()
            val type = when {
                pageType.contains("ALBUM", true) || browseId.startsWith("MPREb_") -> BrowseCardType.ALBUM
                pageType.contains("ARTIST", true) || browseId.startsWith("UC") -> BrowseCardType.ARTIST
                else -> BrowseCardType.PLAYLIST
            }
            return ShelfItem.CardItem(
                BrowseCard(
                    id = browseId,
                    title = title,
                    subtitle = subtitle,
                    artworkUrl = art,
                    type = type,
                ),
            )
        }

        if (!watchId.isNullOrBlank()) {
            return ShelfItem.SongItem(
                Track(
                    id = "yt:$watchId",
                    title = title,
                    artist = subtitle.split(" • ").firstOrNull().orEmpty().ifBlank { "YouTube Music" },
                    durationMs = 0L,
                    artworkUrl = art,
                    uri = watchId,
                    source = TrackSource.YOUTUBE_MUSIC,
                ),
            )
        }
        return null
    }

    private fun parseSearch(root: JsonObject): SearchResponse {
        val tracks = mutableListOf<Track>()
        val cards = mutableListOf<BrowseCard>()
        val seenTracks = HashSet<String>()
        val seenCards = HashSet<String>()

        collectRenderers(root, "musicCardShelfRenderer").forEach { card ->
            parseCardTrack(card)?.let { if (seenTracks.add(it.id)) tracks.add(it) }
        }

        collectRenderers(root, "musicResponsiveListItemRenderer").forEach { row ->
            val browse = parseBrowseCard(row)
            if (browse != null) {
                if (seenCards.add(browse.id)) cards.add(browse)
            } else {
                parseResponsiveTrack(row)?.let { if (seenTracks.add(it.id)) tracks.add(it) }
            }
        }

        collectRenderers(root, "musicTwoRowItemRenderer").forEach { item ->
            when (val parsed = parseTwoRowItem(item)) {
                is ShelfItem.SongItem -> if (seenTracks.add(parsed.track.id)) tracks.add(parsed.track)
                is ShelfItem.CardItem -> if (seenCards.add(parsed.card.id)) cards.add(parsed.card)
                null -> Unit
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
        val art = card.obj("thumbnail")?.obj("musicThumbnailRenderer")?.obj("thumbnail")?.arr("thumbnails")?.bestThumbnailUrl()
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
            pageType.contains("ALBUM", true) || browseId.startsWith("MPREb_") -> BrowseCardType.ALBUM
            pageType.contains("ARTIST", true) || browseId.startsWith("UC") -> BrowseCardType.ARTIST
            pageType.contains("PLAYLIST", true) || browseId.startsWith("VL") -> BrowseCardType.PLAYLIST
            else -> return null
        }

        val cols = row.arr("flexColumns") ?: return null
        val title = cols.getOrNull(0)?.jsonObjOrNull()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")?.obj("text").runsText()
            .ifBlank { return null }
        val subtitle = cols.getOrNull(1)?.jsonObjOrNull()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")?.obj("text").runsText()
        val art = row.obj("thumbnail")?.obj("musicThumbnailRenderer")?.obj("thumbnail")?.arr("thumbnails")?.bestThumbnailUrl()
        return BrowseCard(id = browseId, title = title, subtitle = subtitle, artworkUrl = art, type = type)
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
        val fixedDur = row.arr("fixedColumns")?.firstOrNull()?.jsonObjOrNull()
            ?.obj("musicResponsiveListItemFixedColumnRenderer")?.obj("text").runsText()
        val durationMs = parseDurationMs(fixedDur)
            ?: filteredMeta.firstNotNullOfOrNull(::parseDurationMs)
            ?: 0L
        val nonDuration = filteredMeta.filter { parseDurationMs(it) == null }
        val artist = nonDuration.getOrNull(0).orEmpty().ifBlank { "YouTube Music" }
        val album = nonDuration.getOrNull(1).orEmpty()
        val art = row.obj("thumbnail")?.obj("musicThumbnailRenderer")?.obj("thumbnail")?.arr("thumbnails")?.bestThumbnailUrl()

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
