package com.kevin.icc.core.platform

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

actual fun toAvatarJpeg(bytes: ByteArray, maxSide: Int, quality: Int): ByteArray? {
    // Bounds first, to decode with a power-of-two subsample instead of the full-size bitmap.
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    val decoded = BitmapFactory.decodeByteArray(
        bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }
    ) ?: return null

    val matrix = Matrix()
    val longest = maxOf(decoded.width, decoded.height)
    if (longest > maxSide) {
        val scale = maxSide.toFloat() / longest
        matrix.postScale(scale, scale)
    }
    val rotation = runCatching {
        ExifInterface(ByteArrayInputStream(bytes)).rotationDegrees
    }.getOrDefault(0)
    if (rotation != 0) matrix.postRotate(rotation.toFloat())

    val output = if (matrix.isIdentity) decoded
    else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    return ByteArrayOutputStream().use { out ->
        output.compress(Bitmap.CompressFormat.JPEG, quality, out)
        out.toByteArray()
    }
}
