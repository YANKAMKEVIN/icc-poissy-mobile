package com.kevin.icc.ui.components

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Runs [onStart] while the screen is visible (RESUMED) and [onStop] when it is no longer visible
 * (tab switched away or app backgrounded), so periodic polling doesn't run off-screen.
 */
@Composable
fun PollingEffect(onStart: () -> Unit, onStop: () -> Unit) {
    LifecycleResumeEffect(Unit) {
        onStart()
        onPauseOrDispose { onStop() }
    }
}
