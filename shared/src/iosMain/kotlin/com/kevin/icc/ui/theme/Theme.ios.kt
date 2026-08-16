package com.kevin.icc.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/** iOS: the light "grouped" palette. The system font is already San Francisco. */
@Composable
actual fun IccTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = IosColorScheme, shapes = AppShapes, content = content)
}
