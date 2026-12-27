/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import io.github.omkargzp78.pulsewave.platform.AndroidPlatformHolder
import io.github.omkargzp78.pulsewave.ui.PulseWaveApp
import java.lang.ref.WeakReference

class MainActivity : ComponentActivity() {

    private var pendingPermissionCallback: ((Boolean) -> Unit)? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = results.values.any { it }
        pendingPermissionCallback?.invoke(granted)
        pendingPermissionCallback = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AndroidPlatformHolder.init(this)
        AndroidPlatformHolder.currentActivity = WeakReference(this)
        AndroidPlatformHolder.permissionRequester = { perms, callback ->
            pendingPermissionCallback = callback
            permissionLauncher.launch(perms)
        }
        enableEdgeToEdge()
        setContent {
            PulseWaveApp()
        }
    }

    override fun onDestroy() {
        AndroidPlatformHolder.permissionRequester = null
        super.onDestroy()
    }
}
