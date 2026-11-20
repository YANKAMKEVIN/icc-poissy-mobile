package com.kevin.icc.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/** iOS: the "grouped" palette, light or dark. The system font is already San Francisco. */
@Composable
actual fun IccTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) IosDarkColorScheme else IosColorScheme,
        shapes = AppShapes,
        content = content
    )
}
