package com.kevin.icc.core.platform

/**
 * Decodes any image the platform can read (HEIC/HEIF from iPhones and recent Androids included),
 * applies its EXIF orientation, downscales it so the longest side is at most [maxSide] px and
 * re-encodes it as JPEG. The avatar endpoint only accepts png/jpeg/webp, and full-size photos are
 * several MB. Returns null if the bytes can't be decoded. Blocking: call off the main thread.
 */
expect fun toAvatarJpeg(bytes: ByteArray, maxSide: Int = 1024, quality: Int = 85): ByteArray?
