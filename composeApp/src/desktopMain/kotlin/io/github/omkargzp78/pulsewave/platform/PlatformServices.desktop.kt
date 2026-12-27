/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.platform

import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")

actual fun currentEpochMillis(): Long = System.currentTimeMillis()

actual fun formatTimestamp(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .toLocalTime()
        .format(timeFormatter)

actual fun copyTextToClipboard(label: String, text: String): Boolean = runCatching {
    val clipboard = Toolkit.getDefaultToolkit().systemClipboard
    clipboard.setContents(StringSelection(text), null)
    true
}.getOrDefault(false)

actual fun platformDisplayName(): String =
    "${System.getProperty("os.name")} ${System.getProperty("os.arch")} (Java ${System.getProperty("java.version")})"

actual fun appDataDirectoryPath(): String {
    val appData = System.getenv("APPDATA")
    val base = if (!appData.isNullOrBlank()) File(appData, "PulseWave") else File(System.getProperty("user.home"), ".pulsewave")
    if (!base.exists()) base.mkdirs()
    return base.absolutePath
}

actual fun isDesktopPlatform(): Boolean = true

actual fun hasLocalAudioPermission(): Boolean = true

actual fun requestLocalAudioPermissionIfNeeded(onResult: (Boolean) -> Unit) {
    onResult(true)
}
