package com.kevin.icc.core.platform

import androidx.compose.runtime.Composable

/**
 * Cross-platform system-back handler.
 *
 * `androidx.compose.ui.backhandler.BackHandler` resolves on the iOS target but not on Android
 * (compose-ui version skew), so we bridge per platform: Android → activity-compose BackHandler,
 * iOS → Compose Multiplatform's BackHandler (predictive-back / edge-swipe).
 */
@Composable
expect fun PlatformBackHandler(enabled: Boolean = true, onBack: () -> Unit)
