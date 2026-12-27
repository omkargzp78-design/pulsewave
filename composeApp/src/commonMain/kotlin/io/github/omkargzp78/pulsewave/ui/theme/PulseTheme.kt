/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.omkargzp78.pulsewave.model.ThemeMode

val PulseAccent = Color(0xFF8B6BFF)
val PulseSecondary = Color(0xFF4FD1C5)

fun oledColorScheme(accent: Color = PulseAccent): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = Color(0xFF0A0A0A),
    primaryContainer = accent.copy(alpha = 0.22f),
    onPrimaryContainer = Color(0xFFF3F0FF),
    secondary = PulseSecondary,
    onSecondary = Color(0xFF08201E),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F2F7),
    surface = Color(0xFF0D0D0D),
    onSurface = Color(0xFFF2F2F7),
    surfaceVariant = Color(0xFF17171A),
    onSurfaceVariant = Color(0xFFAEAEB2),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF090909),
    surfaceContainer = Color(0xFF0D0D0D),
    surfaceContainerHigh = Color(0xFF141416),
    surfaceContainerHighest = Color(0xFF1E1E22),
    outline = Color(0xFF2C2C32),
    outlineVariant = Color(0xFF1F1F24),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF1A0000),
)

fun darkColorSchemePulse(accent: Color = PulseAccent): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = Color(0xFF0A0A0A),
    primaryContainer = accent.copy(alpha = 0.24f),
    onPrimaryContainer = Color(0xFFF3F0FF),
    secondary = PulseSecondary,
    onSecondary = Color(0xFF08201E),
    background = Color(0xFF121216),
    onBackground = Color(0xFFF2F2F7),
    surface = Color(0xFF18181E),
    onSurface = Color(0xFFF2F2F7),
    surfaceVariant = Color(0xFF23232C),
    onSurfaceVariant = Color(0xFFB5B5C0),
    surfaceContainerLowest = Color(0xFF0E0E12),
    surfaceContainerLow = Color(0xFF15151B),
    surfaceContainer = Color(0xFF1A1A22),
    surfaceContainerHigh = Color(0xFF22222C),
    surfaceContainerHighest = Color(0xFF2B2B36),
    outline = Color(0xFF393946),
    outlineVariant = Color(0xFF2A2A34),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF1A0000),
)

fun lightColorSchemePulse(accent: Color = PulseAccent): ColorScheme = lightColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = accent.copy(alpha = 0.16f),
    onPrimaryContainer = Color(0xFF1F104F),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    background = Color(0xFFF7F7FA),
    onBackground = Color(0xFF141418),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF141418),
    surfaceVariant = Color(0xFFECECF2),
    onSurfaceVariant = Color(0xFF5A5A66),
    outline = Color(0xFFD2D2DC),
    outlineVariant = Color(0xFFE5E5EE),
)

@Composable
fun PulseWaveTheme(
    themeMode: ThemeMode,
    accentColor: Color = PulseAccent,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val scheme = when (themeMode) {
        ThemeMode.OLED -> oledColorScheme(accentColor)
        ThemeMode.DARK -> darkColorSchemePulse(accentColor)
        ThemeMode.SYSTEM -> if (systemDark) darkColorSchemePulse(accentColor) else lightColorSchemePulse(accentColor)
    }
    MaterialTheme(
        colorScheme = scheme,
        content = content,
    )
}
