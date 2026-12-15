package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class CadenceSemanticColors(
    val downbeatAccent: Color,
    val subAccent: Color,
    val regularBeat: Color,
    val mutedBeat: Color,
    val liveIndicator: Color,
    val consoleSurface: Color,
    val consoleElevated: Color,
    val consoleBorder: Color
)

private val DarkSemanticColors = CadenceSemanticColors(
    downbeatAccent = AmberDownbeat,
    subAccent = CoralSubAccent,
    regularBeat = CyanRegularBeat,
    mutedBeat = StudioTextSecondary.copy(alpha = 0.35f),
    liveIndicator = EmeraldLive,
    consoleSurface = StudioSlate,
    consoleElevated = StudioCardElevated,
    consoleBorder = StudioBorder
)

private val LightSemanticColors = CadenceSemanticColors(
    downbeatAccent = AmberDownbeatDark,
    subAccent = CoralSubAccentDark,
    regularBeat = CyanRegularBeatDark,
    mutedBeat = IvoryTextSecondary.copy(alpha = 0.35f),
    liveIndicator = EmeraldLiveDark,
    consoleSurface = IvoryCard,
    consoleElevated = IvoryCardElevated,
    consoleBorder = IvoryBorder
)

val LocalCadenceColors = staticCompositionLocalOf { DarkSemanticColors }

private val StudioDarkColorScheme = darkColorScheme(
    primary = AmberDownbeat,
    onPrimary = StudioObsidian,
    primaryContainer = Color(0xFF3E2D00),
    onPrimaryContainer = Color(0xFFFFDF99),
    secondary = CoralSubAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF471B11),
    onSecondaryContainer = Color(0xFFFFDAD2),
    tertiary = CyanRegularBeat,
    onTertiary = StudioObsidian,
    background = StudioObsidian,
    onBackground = StudioTextPrimary,
    surface = StudioSlate,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioCard,
    onSurfaceVariant = StudioTextSecondary,
    outline = StudioBorder,
    outlineVariant = StudioCardElevated
)

private val StudioLightColorScheme = lightColorScheme(
    primary = AmberDownbeatDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5B4),
    onPrimaryContainer = Color(0xFF2B1800),
    secondary = CoralSubAccentDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDAD2),
    onSecondaryContainer = Color(0xFF3A0B03),
    tertiary = CyanRegularBeatDark,
    onTertiary = Color.White,
    background = IvorySurface,
    onBackground = IvoryTextPrimary,
    surface = IvoryCard,
    onSurface = IvoryTextPrimary,
    surfaceVariant = IvoryCardElevated,
    onSurfaceVariant = IvoryTextSecondary,
    outline = IvoryBorder,
    outlineVariant = Color(0xFFE2DFD5)
)

@Composable
fun CadenceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalCadenceColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
