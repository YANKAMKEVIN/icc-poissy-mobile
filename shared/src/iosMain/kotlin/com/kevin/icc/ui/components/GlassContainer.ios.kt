package com.kevin.icc.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIBlurEffect
import platform.UIKit.UIBlurEffectStyle
import platform.UIKit.UIView
import platform.UIKit.UIVisualEffectView

/**
 * Supplies the native glass background view. Set by the iOS app at launch to return a real
 * iOS 26 `UIGlassEffect` view (Swift guards it with `if #available(iOS 26)` — Kotlin/Native can't
 * weak-link the class). When unset (or on older iOS), we fall back to a native blur material here.
 */
object GlassBridge {
    var factory: (() -> UIView)? = null
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun GlassContainer(
    modifier: Modifier,
    cornerRadius: Dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val radiusPx = cornerRadius.value.toDouble()
    Box(modifier.clip(shape).border(0.5.dp, Color.White.copy(alpha = 0.6f), shape)) {
        UIKitView(
            factory = {
                // iOS 26 Liquid Glass (via the Swift bridge) when available; native blur otherwise.
                val view: UIView = GlassBridge.factory?.invoke()
                    ?: UIVisualEffectView(
                        effect = UIBlurEffect.effectWithStyle(UIBlurEffectStyle.UIBlurEffectStyleSystemThinMaterial)
                    )
                view.layer.cornerRadius = radiusPx
                view.clipsToBounds = true
                view
            },
            modifier = Modifier.fillMaxSize(),
            // Not interactive: taps fall through to the Compose tab items drawn on top.
            properties = UIKitInteropProperties(isInteractive = false, isNativeAccessibilityEnabled = false)
        )
        content()
    }
}
