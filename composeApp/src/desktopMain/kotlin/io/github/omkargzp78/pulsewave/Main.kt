/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.omkargzp78.pulsewave.ui.PulseWaveApp

fun main() {
    // Hard Rule 4: Must be set BEFORE opening the desktop Window on Windows
    System.setProperty("skiko.rendering.windows.direct3DSynchronousLiveResize", "true")

    application {
        val windowState = rememberWindowState(width = 1180.dp, height = 760.dp)
        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "PulseWave",
        ) {
            PulseWaveApp()
        }
    }
}
