/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.omkargzp78.pulsewave.model.ThemeMode

// BitChord-inspired palette
val BitChordCanvas = Color(0xFF131316)
val BitChordSidebar = Color(0xFF0C0C0E)
val BitChordTopBar = Color(0xFF121215)
val BitChordCapsule = Color(0xFF232327)
val BitChordCard = Color(0xFF1B1B1F)
val BitChordBorder = Color(0xFF242429)
val BitChordAccent = Color(0xFFFF3B5C)
val BitChordAvatar = Color(0xFFE8861A)
val ArtworkInnerBorder = Color(0x24FFFFFF)

val PulseTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp,
    ),
    bodyLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        lineHeight = 13.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
    ),
)

fun oledColorScheme(accent: Color = BitChordAccent): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1F1F24),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF4FD1C5),
    onSecondary = Color(0xFF08201E),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF0D0D0D),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF17171A),
    onSurfaceVariant = Color(0xFF9E9EA8),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF080809),
    surfaceContainer = Color(0xFF0D0D0D),
    surfaceContainerHigh = Color(0xFF161619),
    surfaceContainerHighest = Color(0xFF222226),
    outline = Color(0xFF2C2C32),
    outlineVariant = Color(0xFF1D1D22),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF1A0000),
)

fun darkBitChordScheme(accent: Color = BitChordAccent): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2A2A2F),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF4FD1C5),
    onSecondary = Color(0xFF08201E),
    background = BitChordCanvas,
    onBackground = Color(0xFFF5F5F7),
    surface = BitChordSidebar,
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = BitChordCard,
    onSurfaceVariant = Color(0xFF9898A2),
    surfaceContainerLowest = Color(0xFF09090B),
    surfaceContainerLow = BitChordSidebar,
    surfaceContainer = BitChordTopBar,
    surfaceContainerHigh = BitChordCapsule,
    surfaceContainerHighest = Color(0xFF2E2E34),
    outline = Color(0xFF34343B),
    outlineVariant = BitChordBorder,
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF1A0000),
)

fun lightPulseScheme(accent: Color = BitChordAccent): ColorScheme = lightColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFECECF1),
    onPrimaryContainer = Color(0xFF141418),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    background = Color(0xFFF7F7FA),
    onBackground = Color(0xFF141418),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF141418),
    surfaceVariant = Color(0xFFEDEDF2),
    onSurfaceVariant = Color(0xFF5D5D69),
    outline = Color(0xFFD2D2DC),
    outlineVariant = Color(0xFFE4E4EC),
)

@Composable
fun PulseWaveTheme(
    themeMode: ThemeMode,
    accentColor: Color = BitChordAccent,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val scheme = when (themeMode) {
        ThemeMode.OLED -> oledColorScheme(accentColor)
        ThemeMode.DARK -> darkBitChordScheme(accentColor)
        ThemeMode.SYSTEM -> if (systemDark) darkBitChordScheme(accentColor) else lightPulseScheme(accentColor)
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = PulseTypography,
        content = content,
    )
}
