/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.ui.PlaybackCommandBridge
import io.github.omkargzp78.pulsewave.ui.PulseWaveApp
import java.awt.Color
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage

private fun buildTrayImage(): BufferedImage {
    val size = 32
    val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.color = Color(0x0D, 0x0D, 0x0D)
    g.fillRoundRect(0, 0, size, size, 10, 10)
    g.color = Color(0x8B, 0x6B, 0xFF)
    g.fillRect(6, 13, 3, 6)
    g.fillRect(11, 9, 3, 14)
    g.color = Color.WHITE
    g.fillRect(16, 5, 3, 22)
    g.color = Color(0x4F, 0xD1, 0xC5)
    g.fillRect(21, 10, 3, 12)
    g.fillRect(26, 14, 3, 4)
    g.dispose()
    return img
}

fun main() {
    // Hard Rule 4: Must be set BEFORE opening the desktop Window on Windows
    System.setProperty("skiko.rendering.windows.direct3DSynchronousLiveResize", "true")

    application {
        val windowState = rememberWindowState(width = 1180.dp, height = 760.dp)
        val bridge = remember { PlaybackCommandBridge() }
        var isVisible by remember { mutableStateOf(true) }
        val traySupported = remember {
            runCatching { SystemTray.isSupported() }.getOrDefault(false)
        }

        // System Tray integration (minimize to tray + playback controls)
        DisposableEffect(traySupported) {
            var trayIcon: TrayIcon? = null
            if (traySupported) {
                runCatching {
                    val tray = SystemTray.getSystemTray()
                    val menu = PopupMenu().apply {
                        add(MenuItem("Show PulseWave").apply {
                            addActionListener { isVisible = true }
                        })
                        addSeparator()
                        add(MenuItem("Play / Pause").apply {
                            addActionListener { bridge.onTogglePlayPause?.invoke() }
                        })
                        add(MenuItem("Next Track").apply {
                            addActionListener { bridge.onNext?.invoke() }
                        })
                        add(MenuItem("Previous Track").apply {
                            addActionListener { bridge.onPrevious?.invoke() }
                        })
                        addSeparator()
                        add(MenuItem("Quit").apply {
                            addActionListener { exitApplication() }
                        })
                    }
                    trayIcon = TrayIcon(buildTrayImage(), "PulseWave", menu).apply {
                        isImageAutoSize = true
                        addActionListener { isVisible = true }
                    }
                    tray.add(trayIcon)
                }.onFailure { t ->
                    DebugLogger.w("Tray", "System tray unavailable: ${t.message}")
                }
            }
            onDispose {
                trayIcon?.let { icon ->
                    runCatching { SystemTray.getSystemTray().remove(icon) }
                }
            }
        }

        Window(
            onCloseRequest = {
                if (traySupported) {
                    isVisible = false
                    DebugLogger.d("Window", "Minimized to system tray")
                } else {
                    exitApplication()
                }
            },
            visible = isVisible,
            state = windowState,
            title = "PulseWave",
            onPreviewKeyEvent = { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when {
                        event.isCtrlPressed && event.key == Key.DirectionRight -> {
                            bridge.onNext?.invoke(); true
                        }
                        event.isCtrlPressed && event.key == Key.DirectionLeft -> {
                            bridge.onPrevious?.invoke(); true
                        }
                        event.isCtrlPressed && event.key == Key.DirectionUp -> {
                            bridge.onVolumeDelta?.invoke(0.05f); true
                        }
                        event.isCtrlPressed && event.key == Key.DirectionDown -> {
                            bridge.onVolumeDelta?.invoke(-0.05f); true
                        }
                        event.isCtrlPressed && event.key == Key.Spacebar -> {
                            bridge.onTogglePlayPause?.invoke(); true
                        }
                        else -> false
                    }
                } else false
            },
        ) {
            // Match AWT backing surface to dark app canvas to eliminate white resize flashes
            window.background = Color(0x0C, 0x0C, 0x0E)
            window.contentPane.background = Color(0x0C, 0x0C, 0x0E)
            PulseWaveApp(commandBridge = bridge)
        }
    }
}
