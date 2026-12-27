/*
 * PulseWave — GPL-3.0
 * Localhost HTTP loopback proxy for Windows Desktop playback.
 *
 * Fixes the core v0.1.0 bug where OpenJFX MediaPlayer sent its default JavaFX
 * User-Agent to googlevideo.com and received HTTP 403. This proxy fetches the
 * upstream stream via OkHttp with the exact InnerTube client headers and
 * supports Range / 206 Partial Content for smooth seeking.
 */
package io.github.omkargzp78.pulsewave.playback

import io.github.omkargzp78.pulsewave.logging.DebugLogger
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object DesktopStreamProxy {

    private data class ProxiedEntry(
        val upstreamUrl: String,
        val mimeType: String,
        val headers: Map<String, String>,
    )

    private val entries = ConcurrentHashMap<String, ProxiedEntry>()
    private val running = AtomicBoolean(false)
    private val executor = Executors.newCachedThreadPool { r ->
        Thread(r, "PulseWave-StreamProxy").apply { isDaemon = true }
    }

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var port: Int = 0

    fun register(stream: ResolvedStream): String {
        ensureStarted()
        // Keep map bounded
        if (entries.size > 16) {
            val oldest = entries.keys.firstOrNull()
            if (oldest != null) entries.remove(oldest)
        }
        val token = UUID.randomUUID().toString().replace("-", "")
        val ext = when {
            stream.mimeType.contains("mp4", ignoreCase = true) -> ".m4a"
            stream.mimeType.contains("mpeg", ignoreCase = true) -> ".mp3"
            stream.mimeType.contains("wav", ignoreCase = true) -> ".wav"
            else -> ".m4a"
        }
        entries[token] = ProxiedEntry(
            upstreamUrl = stream.url,
            mimeType = stream.mimeType.substringBefore(';').trim().ifBlank { "audio/mp4" },
            headers = stream.headers,
        )
        return "http://127.0.0.1:$port/stream/$token$ext"
    }

    private fun ensureStarted() {
        if (running.compareAndSet(false, true)) {
            val ss = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
            serverSocket = ss
            port = ss.localPort
            DebugLogger.i("StreamProxy", "Loopback proxy started on 127.0.0.1:$port")
            executor.execute {
                while (running.get() && !ss.isClosed) {
                    runCatching {
                        val client = ss.accept()
                        executor.execute { handleClient(client) }
                    }.onFailure { t ->
                        if (running.get()) {
                            DebugLogger.w("StreamProxy", "Accept error: ${t.message}")
                        }
                    }
                }
            }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0].uppercase()
                val path = parts[1]

                val reqHeaders = mutableMapOf<String, String>()
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isBlank()) break
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        reqHeaders[line.substring(0, idx).trim().lowercase()] =
                            line.substring(idx + 1).trim()
                    }
                }

                val token = path.substringAfter("/stream/", "").substringBefore(".").substringBefore("?")
                val entry = entries[token]
                val out = s.getOutputStream()

                if (entry == null) {
                    out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                    out.flush()
                    return
                }

                val upReq = Request.Builder()
                    .url(entry.upstreamUrl)
                    .apply {
                        entry.headers.forEach { (k, v) -> header(k, v) }
                        reqHeaders["range"]?.let { header("Range", it) }
                        if (method == "HEAD") head()
                    }
                    .build()

                okHttp.newCall(upReq).execute().use { upResp ->
                    val code = upResp.code
                    val reason = upResp.message.ifBlank { if (code == 206) "Partial Content" else "OK" }
                    val contentType = upResp.header("Content-Type") ?: entry.mimeType
                    val contentLength = upResp.header("Content-Length")
                    val contentRange = upResp.header("Content-Range")
                    val acceptRanges = upResp.header("Accept-Ranges") ?: "bytes"

                    val sb = StringBuilder()
                    sb.append("HTTP/1.1 $code $reason\r\n")
                    sb.append("Content-Type: $contentType\r\n")
                    sb.append("Accept-Ranges: $acceptRanges\r\n")
                    if (contentLength != null) sb.append("Content-Length: $contentLength\r\n")
                    if (contentRange != null) sb.append("Content-Range: $contentRange\r\n")
                    sb.append("Connection: close\r\n\r\n")
                    out.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
                    out.flush()

                    if (method != "HEAD") {
                        upResp.body?.byteStream()?.use { input ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                out.write(buf, 0, read)
                            }
                            out.flush()
                        }
                    }
                }
            }.onFailure { t ->
                val msg = t.message.orEmpty()
                if (!msg.contains("Broken pipe", true) &&
                    !msg.contains("aborted", true) &&
                    !msg.contains("reset", true)
                ) {
                    DebugLogger.w("StreamProxy", "Proxy transfer note: $msg")
                }
            }
        }
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        entries.clear()
    }
}
