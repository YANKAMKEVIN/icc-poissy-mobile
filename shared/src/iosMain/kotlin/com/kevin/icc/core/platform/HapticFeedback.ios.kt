package com.kevin.icc.core.platform

import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType
import platform.UIKit.UISelectionFeedbackGenerator

private class IosHapticFeedback : HapticFeedback {
    private val generator = UINotificationFeedbackGenerator()
    private val selectionGenerator = UISelectionFeedbackGenerator()

    override fun success() {
        generator.notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeSuccess)
    }

    override fun error() {
        generator.notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeError)
    }

    override fun warning() {
        generator.notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeWarning)
    }

    override fun selection() {
        selectionGenerator.selectionChanged()
    }
}

actual fun createHapticFeedback(): HapticFeedback = IosHapticFeedback()
