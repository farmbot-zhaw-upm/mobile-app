package com.example.farmbot.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = FarmGreen,
    onPrimary = Color.White,
    primaryContainer = FarmGreenLight,
    onPrimaryContainer = FarmGreenDark,
    secondary = FarmInkSoft,
    onSecondary = Color.White,
    secondaryContainer = FarmGreenLight,
    onSecondaryContainer = FarmGreenDark,
    tertiaryContainer = FarmYellowLight,
    onTertiaryContainer = FarmInk,
    background = Color.White,
    onBackground = FarmInk,
    surface = Color.White,
    onSurface = FarmInk,
    surfaceVariant = FarmSurface,
    onSurfaceVariant = FarmInkSoft,
    surfaceContainer = FarmSurface,
    surfaceContainerHighest = FarmSurface,
    outline = FarmGrey,
)

private val DarkColorScheme = darkColorScheme(
    primary = FarmGreenNight,
    onPrimary = FarmGreenNightDark,
    primaryContainer = FarmGreenNightContainer,
    onPrimaryContainer = FarmGreenLight,
    secondaryContainer = FarmGreenNightContainer,
    onSecondaryContainer = FarmGreenLight,
    tertiaryContainer = FarmYellowNight,
    onTertiaryContainer = FarmYellowLight,
)

// The app always uses the mockup's greens: no colours taken from the wallpaper (P8)
@Composable
fun FarmBotTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content,
    )
}
