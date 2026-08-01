package com.kevin.icc.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A rounded container whose background is a **real platform glass material** on iOS
 * (UIKit `UIGlassEffect`, the iOS 26 Liquid Glass), which refracts/blurs the Compose content
 * rendered behind it. On Android it is a plain Material surface (Android uses its own chrome).
 * The [content] is drawn on top of the glass.
 */
@Composable
expect fun GlassContainer(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 30.dp,
    content: @Composable BoxScope.() -> Unit
)
