/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.omkargzp78.pulsewave.logging.DebugLogger
import io.github.omkargzp78.pulsewave.model.AppSettings
import io.github.omkargzp78.pulsewave.model.AudioQuality
import io.github.omkargzp78.pulsewave.model.ThemeMode
import io.github.omkargzp78.pulsewave.platform.copyTextToClipboard
import io.github.omkargzp78.pulsewave.platform.platformDisplayName
import io.github.omkargzp78.pulsewave.ui.icons.PulseIcons

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val logs by DebugLogger.entries.collectAsState()
    var copyFeedback by remember { mutableStateOf<String?>(null) }
    val eqPresets = listOf("Flat", "Bass Boost", "Vocal", "Acoustic", "Electronic", "Late Night")

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = colors.onBackground)
        }

        // Appearance
        item {
            SettingsCard("Appearance") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ThemeMode.entries) { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onUpdateSettings(settings.copy(themeMode = mode)) },
                            label = { Text(mode.label) },
                        )
                    }
                }
            }
        }

        // Playback Engine
        item {
            SettingsCard("Audio & Playback Engine") {
                Text("Streaming Quality", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AudioQuality.entries) { q ->
                        FilterChip(
                            selected = settings.audioQuality == q,
                            onClick = { onUpdateSettings(settings.copy(audioQuality = q)) },
                            label = { Text(q.label) },
                        )
                    }
                }

                ToggleRow(
                    title = "Autoplay / Radio",
                    subtitle = "Automatically queue related songs via InnerTube /next when your queue nears the end.",
                    checked = settings.autoplayEnabled,
                    onCheckedChange = { onUpdateSettings(settings.copy(autoplayEnabled = it)) },
                )

                ToggleRow(
                    title = "Skip Silence",
                    subtitle = "Trims silent sections during playback (active on Android Media3).",
                    checked = settings.skipSilenceEnabled,
                    onCheckedChange = { onUpdateSettings(settings.copy(skipSilenceEnabled = it)) },
                )

                ToggleRow(
                    title = "IPv4 Fallback for YouTube",
                    subtitle = "Pins YouTube/googlevideo hosts to IPv4 if dual-stack networks return HTTP 403.",
                    checked = settings.ipv4FallbackEnabled,
                    onCheckedChange = { onUpdateSettings(settings.copy(ipv4FallbackEnabled = it)) },
                )

                Column {
                    Text("Crossfade: ${settings.crossfadeSeconds}s", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Slider(
                        value = settings.crossfadeSeconds.toFloat(),
                        onValueChange = { onUpdateSettings(settings.copy(crossfadeSeconds = it.toInt())) },
                        valueRange = 0f..12f,
                        steps = 11,
                    )
                }

                Text("Equalizer Preset", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(eqPresets) { preset ->
                        FilterChip(
                            selected = settings.equalizerPreset == preset,
                            onClick = { onUpdateSettings(settings.copy(equalizerPreset = preset)) },
                            label = { Text(preset) },
                        )
                    }
                }
            }
        }

        // Diagnostics
        item {
            SettingsCard("Diagnostics") {
                Text(
                    "Rolling 500-line log (${logs.size} lines captured) on ${platformDisplayName()}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = {
                        val ok = copyTextToClipboard("PulseWave Debug Log", DebugLogger.exportText())
                        copyFeedback = if (ok) "Copied ${logs.size} lines!" else "Copy unavailable."
                    }) {
                        Icon(PulseIcons.Copy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Copy Debug Log")
                    }
                    OutlinedButton(onClick = {
                        DebugLogger.clear()
                        copyFeedback = "Log cleared."
                    }) { Text("Clear") }
                }
                copyFeedback?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = colors.primary) }
                if (logs.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(10.dp), color = colors.surfaceContainerLowest, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            logs.takeLast(10).forEach { entry ->
                                Text(entry.format(), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // About
        item {
            SettingsCard("About PulseWave") {
                Text("PulseWave v1.2.0", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Open-source Material 3 music player for Android & Windows. Licensed under GNU GPL-3.0. " +
                        "UI & architecture inspired by TeamBitChord/BitChord. Independent third-party client not affiliated with YouTube or Google.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
