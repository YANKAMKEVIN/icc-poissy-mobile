package com.kevin.icc.core.platform

import androidx.compose.runtime.Composable

/**
 * System photo picker. Returns a launcher lambda; invoking it opens the picker and later calls
 * [onPicked] with the chosen image's bytes (or null if cancelled / failed).
 * Android: Photo Picker (PickVisualMedia). iOS: PHPickerViewController.
 */
@Composable
expect fun rememberImagePicker(onPicked: (ByteArray?) -> Unit): () -> Unit
