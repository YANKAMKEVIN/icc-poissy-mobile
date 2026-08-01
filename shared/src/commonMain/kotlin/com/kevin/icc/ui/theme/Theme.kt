package com.kevin.icc.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// iOS system blue as the accent, matching the mobile web app.
private val Blue = Color(0xFF0A84FF)

/**
 * iOS "grouped" light palette (matches the mobile web app): light-gray page, white cards.
 * Used as-is on iOS; Android builds its own Material 3 / Material You scheme instead.
 */
internal val IosColorScheme: ColorScheme = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7F1FF),
    onPrimaryContainer = Color(0xFF0A2A4D),
    secondary = IccColors.Navy,
    background = Color(0xFFF2F2F7),
    surface = Color.White,
    surfaceVariant = Color(0xFFEDEDF2),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White
)

/**
 * Platform-adaptive app theme. iOS keeps the iOS-native "grouped" look; Android renders a
 * Material 3 theme (Material You dynamic colours on Android 12+, a brand baseline otherwise).
 */
@Composable
expect fun IccTheme(content: @Composable () -> Unit)
