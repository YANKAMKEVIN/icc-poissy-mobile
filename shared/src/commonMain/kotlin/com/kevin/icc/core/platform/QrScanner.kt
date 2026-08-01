package com.kevin.icc.core.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Camera-based QR scanner surface.
 *
 * Platform actuals wire the native scanner (CameraX + ML Kit on Android, AVFoundation + Vision
 * on iOS) and invoke [onResult] with the decoded badge payload (raw token or full badge URL —
 * passed as-is to /attendance/scan). Camera permission handling lives in the actual.
 */
@Composable
expect fun QrScannerView(
    onResult: (String) -> Unit,
    onError: (String) -> Unit,
    torchEnabled: Boolean = false,
    modifier: Modifier
)
