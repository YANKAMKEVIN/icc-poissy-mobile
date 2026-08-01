package com.kevin.icc.core.platform

import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType

private class IosHapticFeedback : HapticFeedback {
    private val generator = UINotificationFeedbackGenerator()

    override fun success() {
        generator.notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeSuccess)
    }

    override fun error() {
        generator.notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeError)
    }

    override fun warning() {
        generator.notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeWarning)
    }
}

actual fun createHapticFeedback(): HapticFeedback = IosHapticFeedback()
