/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.playback

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.Track
import io.github.omkargzp78.pulsewave.model.TrackSource
import io.github.omkargzp78.pulsewave.platform.AndroidPlatformHolder
import io.github.omkargzp78.pulsewave.platform.hasLocalAudioPermission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidLocalMusicScanner : LocalMusicScanner {

    override suspend fun scanLocalTracks(): List<Track> = withContext(Dispatchers.IO) {
        if (!AndroidPlatformHolder.isInitialized()) return@withContext emptyList()
        if (!hasLocalAudioPermission()) {
            DebugLogger.w("MediaStore", "Audio permission not granted yet; skipping scan")
            return@withContext emptyList()
        }

        val resolver = AndroidPlatformHolder.appContext.contentResolver
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        val albumArtBase = Uri.parse("content://media/external/audio/albumart")

        val results = mutableListOf<Track>()
        runCatching {
            resolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val duration = cursor.getLong(durCol)
                    if (duration < 5_000L) continue
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id,
                    ).toString()
                    val albumId = cursor.getLong(albumIdCol)
                    val artUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBase, albumId).toString()
                    } else null
                    results.add(
                        Track(
                            id = "local:$id",
                            title = cursor.getString(titleCol).orEmpty().ifBlank { "Untitled" },
                            artist = cursor.getString(artistCol).orEmpty().replace("<unknown>", "Unknown Artist"),
                            album = cursor.getString(albumCol).orEmpty().replace("<unknown>", ""),
                            durationMs = duration,
                            artworkUrl = artUri,
                            uri = contentUri,
                            source = TrackSource.LOCAL,
                            mimeType = cursor.getString(mimeCol),
                        ),
                    )
                }
            }
        }.onFailure { t ->
            DebugLogger.e("MediaStore", "Scan failed", t)
        }

        DebugLogger.i("MediaStore", "Scanned ${results.size} local audio tracks")
        results
    }
}

actual fun createLocalMusicScanner(): LocalMusicScanner = AndroidLocalMusicScanner()
