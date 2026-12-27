/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.data

import io.github.omkargzp78.pulsewave.platform.appDataDirectoryPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

private val downloadClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
}

actual fun readStorageFile(fileName: String): String? {
    val file = File(appDataDirectoryPath(), fileName)
    return if (file.isFile) file.readText() else null
}

actual fun writeStorageFile(fileName: String, contents: String): Boolean = runCatching {
    val dir = File(appDataDirectoryPath())
    if (!dir.exists()) dir.mkdirs()
    val tmp = File(dir, "$fileName.tmp")
    val target = File(dir, fileName)
    tmp.writeText(contents)
    if (!tmp.renameTo(target)) {
        target.writeText(contents)
        tmp.delete()
    }
    true
}.getOrDefault(false)

actual suspend fun downloadUrlToLocalFile(
    url: String,
    headers: Map<String, String>,
    relativeFileName: String,
    onProgress: (Float) -> Unit,
): Pair<String, Long>? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(appDataDirectoryPath(), "downloads")
        if (!dir.exists()) dir.mkdirs()
        val dest = File(dir, relativeFileName)
        val req = Request.Builder().url(url).apply {
            headers.forEach { (k, v) -> header(k, v) }
        }.build()
        downloadClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val body = resp.body ?: return@withContext null
            val total = body.contentLength()
            var copied = 0L
            body.byteStream().use { input ->
                FileOutputStream(dest).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        output.write(buf, 0, read)
                        copied += read
                        if (total > 0L) onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            dest.absolutePath to copied
        }
    }.getOrNull()
}

actual fun deleteLocalDownloadFile(absolutePath: String): Boolean = runCatching {
    val f = File(absolutePath)
    !f.exists() || f.delete()
}.getOrDefault(false)
