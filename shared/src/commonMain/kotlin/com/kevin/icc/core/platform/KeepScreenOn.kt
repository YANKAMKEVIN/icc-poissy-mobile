package com.kevin.icc.core.platform

import androidx.compose.runtime.Composable

/**
 * Composable that keeps the device screen on while it is in the composition.
 */
@Composable
expect fun KeepScreenOn()
