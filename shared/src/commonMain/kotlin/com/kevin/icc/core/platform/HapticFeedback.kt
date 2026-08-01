package com.kevin.icc.core.platform

/**
 * Provides tactile feedback for critical actions, especially useful on the field (QR scanning).
 */
interface HapticFeedback {
    /** Short vibration for successful operations (e.g., scan OK). */
    fun success()
    /** Longer or complex vibration for errors (e.g., already scanned). */
    fun error()
    /** Standard subtle vibration for warnings or secondary actions. */
    fun warning()
}

expect fun createHapticFeedback(): HapticFeedback
