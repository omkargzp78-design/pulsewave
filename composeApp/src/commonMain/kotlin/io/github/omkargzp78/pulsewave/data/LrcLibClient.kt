/*
 * PulseWave — GPL-3.0
 * Adapted from LrcLib.kt in TeamBitChord/BitChord.
 */
package io.github.omkargzp78.pulsewave.data

import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.LyricLine
import io.github.omkargzp78.pulsewave.model.Track
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlin.math.abs

data class LyricsResult(
    val synced: List<LyricLine> = emptyList(),
    val plainText: String? = null,
    val source: String = "LRCLIB",
) {
    val isEmpty: Boolean get() = synced.isEmpty() && plainText.isNullOrBlank()
}

class LrcLibClient(
    private val httpClient: () -> HttpClient,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val cache = LinkedHashMap<String, LyricsResult>()

    suspend fun fetchLyrics(track: Track): LyricsResult {
        cache[track.id]?.let { return it }

        val cleanTitle = cleanQuery(track.title)
        val cleanArtist = cleanQuery(track.artist)
        val seconds = (track.durationMs / 1000L).toInt()

        val exact = runCatching {
            val body = httpClient().get("$BASE/get") {
                header("User-Agent", USER_AGENT)
                parameter("track_name", cleanTitle)
                parameter("artist_name", cleanArtist)
                if (seconds > 0) parameter("duration", seconds)
            }.bodyAsText()
            parseResultObject(json.parseToJsonElement(body) as? JsonObject)
        }.onFailure { t ->
            DebugLogger.d("LRCLIB", "Exact miss for '$cleanTitle': ${t.message}")
        }.getOrNull()

        val result = if (exact != null && !exact.isEmpty) {
            exact
        } else {
            runCatching {
                val body = httpClient().get("$BASE/search") {
                    header("User-Agent", USER_AGENT)
                    parameter("track_name", cleanTitle)
                    parameter("artist_name", cleanArtist)
                }.bodyAsText()
                val hits = json.parseToJsonElement(body) as? JsonArray ?: return@runCatching null
                val objects = hits.mapNotNull { it as? JsonObject }
                val best = objects
                    .filter {
                        (it["syncedLyrics"] as? JsonPrimitive)?.contentOrNull?.isNotBlank() == true ||
                            (it["plainLyrics"] as? JsonPrimitive)?.contentOrNull?.isNotBlank() == true
                    }
                    .minByOrNull { obj ->
                        val hasSynced = (obj["syncedLyrics"] as? JsonPrimitive)?.contentOrNull?.isNotBlank() == true
                        val dur = (obj["duration"] as? JsonPrimitive)?.doubleOrNull ?: 0.0
                        val diff = if (seconds > 0) abs(dur - seconds) else 0.0
                        (if (hasSynced) 0.0 else 500.0) + diff
                    }
                parseResultObject(best)
            }.onFailure { t ->
                DebugLogger.w("LRCLIB", "Search failed for '$cleanTitle': ${t.message}")
            }.getOrNull() ?: LyricsResult()
        }

        if (!result.isEmpty) {
            DebugLogger.i("LRCLIB", "Loaded lyrics for '$cleanTitle' (syncedLines=${result.synced.size})")
        }
        cache[track.id] = result
        while (cache.size > 60) {
            val first = cache.keys.firstOrNull() ?: break
            cache.remove(first)
        }
        return result
    }

    private fun parseResultObject(obj: JsonObject?): LyricsResult? {
        if (obj == null) return null
        val syncedRaw = (obj["syncedLyrics"] as? JsonPrimitive)?.contentOrNull
        val plainRaw = (obj["plainLyrics"] as? JsonPrimitive)?.contentOrNull
        val parsed = if (!syncedRaw.isNullOrBlank()) LrcParser.parse(syncedRaw) else emptyList()
        return if (parsed.isNotEmpty() || !plainRaw.isNullOrBlank()) {
            LyricsResult(synced = parsed, plainText = plainRaw?.trim())
        } else null
    }

    private fun cleanQuery(raw: String): String = raw
        .replace(NOISE_REGEX, " ")
        .substringBefore(" | ")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .ifBlank { raw }

    companion object {
        private const val BASE = "https://lrclib.net/api"
        private const val USER_AGENT = "PulseWave/0.1.0 (https://github.com/omkargzp78-design/pulsewave)"
        private val NOISE_REGEX = Regex(
            """\((?:official\s*(?:music\s*)?video|official\s*audio|lyric(?:s|al)?|hd|4k|visualizer|from\s+[^)]+|feat\.?\s+[^)]+)\)|\[(?:official[^\]]*|lyrics?[^\]]*|audio|video)\]""",
            RegexOption.IGNORE_CASE,
        )
    }
}

object LrcParser {
    private val STAMP_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{2,3}))?]""")
    private const val MIN_GAP_MS = 4_000L

    fun parse(lrc: String): List<LyricLine> {
        val parsed = mutableListOf<LyricLine>()
        for (rawLine in lrc.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val stamps = generateSequence(STAMP_REGEX.find(line)) { prev ->
                STAMP_REGEX.find(line, prev.range.last + 1)?.takeIf {
                    line.substring(prev.range.last + 1, it.range.first).isBlank()
                }
            }.toList()
            if (stamps.isEmpty()) continue
            val text = line.substring(stamps.last().range.last + 1).trim()
            for (match in stamps) {
                val mins = match.groupValues[1].toLongOrNull() ?: continue
                val secs = match.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = match.groupValues[3]
                val fracMs = when (fracRaw.length) {
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    3 -> fracRaw.toLongOrNull() ?: 0L
                    else -> 0L
                }
                parsed.add(
                    LyricLine(
                        timeMs = mins * 60_000L + secs * 1_000L + fracMs,
                        text = text,
                    ),
                )
            }
        }

        val sorted = parsed.sortedBy { it.timeMs }
        val filtered = sorted.filterIndexed { idx, item ->
            if (!item.isGap) true
            else {
                val next = sorted.getOrNull(idx + 1) ?: return@filterIndexed true
                next.timeMs - item.timeMs >= MIN_GAP_MS
            }
        }

        val first = filtered.firstOrNull() ?: return filtered
        return if (!first.isGap && first.timeMs >= MIN_GAP_MS) {
            listOf(LyricLine(0L, "")) + filtered
        } else {
            filtered
        }
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs) idx = i else break
        }
        return idx
    }
}
