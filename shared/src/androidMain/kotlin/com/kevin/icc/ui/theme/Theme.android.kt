package com.kevin.icc.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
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

/** Android: Material 3 with the ICC brand accent (not wallpaper dynamic), Roboto + Material shapes. */
@Composable
actual fun IccTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AndroidBrand, shapes = AppShapes, content = content)
}
