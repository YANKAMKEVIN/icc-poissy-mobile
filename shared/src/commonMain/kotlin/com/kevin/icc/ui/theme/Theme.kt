package com.kevin.icc.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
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
 * iOS dark palette, built on the near-black of the scanner (ScanBg) with its card grey (ScanCard),
 * so that moving between the scanner and the rest of the app no longer flashes white.
 */
internal val IosDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0A2A4D),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFFB7C6E0),
    background = IccColors.ScanBg,
    onBackground = Color.White,
    surface = IccColors.ScanCard,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFFAEAEB2),
    outline = Color(0xFF636366),
    outlineVariant = Color(0xFF3A3A3C),
    surfaceContainerLowest = IccColors.ScanBg,
    surfaceContainerLow = IccColors.ScanCard,
    surfaceContainer = IccColors.ScanCard,
    surfaceContainerHigh = Color(0xFF2C2C2E),
    surfaceContainerHighest = Color(0xFF2C2C2E)
)

/**
 * Platform-adaptive app theme. iOS keeps the iOS-native "grouped" look; Android renders a
 * Material 3 theme (Material You dynamic colours on Android 12+, a brand baseline otherwise).
 * [darkTheme]: the profile's Clair / Sombre / Auto choice, resolved against the phone setting.
 */
@Composable
expect fun IccTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit)
