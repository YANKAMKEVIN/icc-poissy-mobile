package com.kevin.icc.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Material 3 scheme seeded from the ICC brand blue: keeps the brand accent while using
// Material components, shapes and typography for the Android-native feel.
private val AndroidBrand = lightColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4FF),
    onPrimaryContainer = Color(0xFF001B3F),
    secondary = Color(0xFF1C2B45),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBE2F0),
    onSecondaryContainer = Color(0xFF0A1526),
    tertiary = Color(0xFF7B4DD6),
    onTertiary = Color.White
)

// Dark counterpart, built on the scanner's near-black (ScanBg) and card grey (ScanCard) so the
// scanner and the live screens no longer alternate with a white app.
private val AndroidBrandDark = darkColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0A2A4D),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFFB7C6E0),
    onSecondary = Color(0xFF0A1526),
    secondaryContainer = Color(0xFF2A3A55),
    onSecondaryContainer = Color(0xFFDBE2F0),
    tertiary = Color(0xFFC6A8FF),
    onTertiary = Color(0xFF2A0F5C),
    background = IccColors.ScanBg,
    onBackground = Color(0xFFF2F2F7),
    surface = Color(0xFF121214),
    onSurface = Color(0xFFF2F2F7),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFFAEAEB2),
    outline = Color(0xFF636366),
    outlineVariant = Color(0xFF3A3A3C),
    surfaceContainerLowest = IccColors.ScanBg,
    surfaceContainerLow = Color(0xFF161618),
    surfaceContainer = IccColors.ScanCard,
    surfaceContainerHigh = Color(0xFF242427),
    surfaceContainerHighest = Color(0xFF2C2C2E)
)

/** Android: Material 3 with the ICC brand accent (not wallpaper dynamic), Roboto + Material shapes. */
@Composable
actual fun IccTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    // Status / navigation bar icons follow the app's appearance, not only the phone's.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    MaterialTheme(colorScheme = if (darkTheme) AndroidBrandDark else AndroidBrand, shapes = AppShapes, content = content)
}
