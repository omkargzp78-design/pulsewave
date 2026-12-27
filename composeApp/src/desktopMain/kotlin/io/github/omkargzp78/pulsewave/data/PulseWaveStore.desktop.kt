/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.data

import io.github.omkargzp78.pulsewave.platform.appDataDirectoryPath
import java.io.File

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
