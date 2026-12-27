/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.playback

import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class DesktopLocalMusicScanner : LocalMusicScanner {

    private val supportedExtensions = setOf("mp3", "m4a", "wav", "flac", "ogg", "opus", "aac")

    override suspend fun scanLocalTracks(): List<Track> = withContext(Dispatchers.IO) {
        val home = System.getProperty("user.home").orEmpty()
        val roots = listOfNotNull(
            File(home, "Music").takeIf { it.isDirectory },
            System.getenv("USERPROFILE")?.let { File(it, "Music") }?.takeIf { it.isDirectory },
        ).distinctBy { it.absolutePath }

        if (roots.isEmpty()) {
            DebugLogger.i("DesktopScanner", "No Music directory found under user profile")
            return@withContext emptyList()
        }

        val tracks = mutableListOf<Track>()
        for (root in roots) {
            root.walkTopDown()
                .maxDepth(4)
                .filter { it.isFile && it.extension.lowercase() in supportedExtensions }
                .take(500)
                .forEach { file ->
                    val base = file.nameWithoutExtension
                    val (artist, title) = if (" - " in base) {
                        val parts = base.split(" - ", limit = 2)
                        parts[0].trim() to parts[1].trim()
                    } else {
                        "Local File" to base.trim()
                    }
                    val album = file.parentFile?.name?.takeUnless { it.equals("Music", ignoreCase = true) }.orEmpty()
                    val mime = when (file.extension.lowercase()) {
                        "mp3" -> "audio/mpeg"
                        "m4a", "aac" -> "audio/mp4"
                        "wav" -> "audio/wav"
                        "flac" -> "audio/flac"
                        "ogg" -> "audio/ogg"
                        "opus" -> "audio/opus"
                        else -> "audio/*"
                    }
                    tracks.add(
                        Track(
                            id = "local:${file.absolutePath.hashCode()}",
                            title = title.ifBlank { file.nameWithoutExtension },
                            artist = artist.ifBlank { "Local File" },
                            album = album,
                            durationMs = 0L,
                            artworkUrl = null,
                            uri = file.absolutePath,
                            source = TrackSource.LOCAL,
                            mimeType = mime,
                        ),
                    )
                }
        }

        val sorted = tracks.sortedBy { it.title.lowercase() }
        DebugLogger.i("DesktopScanner", "Scanned ${sorted.size} local audio tracks from ${roots.joinToString { it.absolutePath }}")
        sorted
    }
}

actual fun createLocalMusicScanner(): LocalMusicScanner = DesktopLocalMusicScanner()
