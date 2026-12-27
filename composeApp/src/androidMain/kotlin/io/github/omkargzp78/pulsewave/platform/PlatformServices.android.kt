/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.platform

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AndroidPlatformHolder {
    lateinit var appContext: Context
        private set

    var currentActivity: WeakReference<Activity>? = null
    var permissionRequester: ((Array<String>, (Boolean) -> Unit) -> Unit)? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun isInitialized(): Boolean = ::appContext.isInitialized
}

actual fun currentEpochMillis(): Long = System.currentTimeMillis()

actual fun formatTimestamp(epochMs: Long): String {
    val sdf = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    return sdf.format(Date(epochMs))
}

actual fun copyTextToClipboard(label: String, text: String): Boolean {
    if (!AndroidPlatformHolder.isInitialized()) return false
    return runCatching {
        val cm = AndroidPlatformHolder.appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        true
    }.getOrDefault(false)
}

actual fun platformDisplayName(): String =
    "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"

actual fun appDataDirectoryPath(): String =
    if (AndroidPlatformHolder.isInitialized()) {
        AndroidPlatformHolder.appContext.filesDir.absolutePath
    } else {
        "."
    }

actual fun isDesktopPlatform(): Boolean = false

actual fun hasLocalAudioPermission(): Boolean {
    if (!AndroidPlatformHolder.isInitialized()) return false
    val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    return ContextCompat.checkSelfPermission(
        AndroidPlatformHolder.appContext,
        perm,
    ) == PackageManager.PERMISSION_GRANTED
}

actual fun requestLocalAudioPermissionIfNeeded(onResult: (Boolean) -> Unit) {
    if (hasLocalAudioPermission()) {
        onResult(true)
        return
    }
    val permissions = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.READ_MEDIA_AUDIO)
            add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }.toTypedArray()

    val requester = AndroidPlatformHolder.permissionRequester
    if (requester != null) {
        requester(permissions, onResult)
    } else {
        onResult(false)
    }
}
