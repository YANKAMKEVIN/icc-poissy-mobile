package com.kevin.icc.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset

/**
 * iOS-like push/pop transition for [androidx.compose.animation.AnimatedContent]:
 *  - forward: the new screen slides in from the right, the old one drifts left (parallax) + fades.
 *  - back: the reverse.
 */
fun pushTransform(forward: Boolean, durationMillis: Int = 300): ContentTransform {
    val spec = tween<IntOffset>(durationMillis)
    val fadeSpec = tween<Float>(durationMillis)
    return if (forward) {
        (slideInHorizontally(spec) { it } + fadeIn(fadeSpec)) togetherWith
            (slideOutHorizontally(spec) { -it / 4 } + fadeOut(fadeSpec))
    } else {
        (slideInHorizontally(spec) { -it / 4 } + fadeIn(fadeSpec)) togetherWith
            (slideOutHorizontally(spec) { it } + fadeOut(fadeSpec))
    }
}
