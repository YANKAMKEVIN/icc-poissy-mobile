package com.kevin.icc.core.platform

import androidx.compose.runtime.Composable

/**
 * Take a photo with the device camera. Returns a launcher lambda; invoking it opens the camera
 * and later calls [onPhoto] with the captured image bytes (or null if cancelled / unavailable).
 * Android: ACTION_IMAGE_CAPTURE via FileProvider. iOS: UIImagePickerController (camera source).
 */
@Composable
expect fun rememberCameraCapture(onPhoto: (ByteArray?) -> Unit): () -> Unit
