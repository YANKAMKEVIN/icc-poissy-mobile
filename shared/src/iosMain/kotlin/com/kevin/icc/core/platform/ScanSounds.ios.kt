package com.kevin.icc.core.platform

import platform.AudioToolbox.AudioServicesPlaySystemSound

/**
 * Built-in iOS system sounds (no audio file): positive acknowledge when recorded, general beep
 * for a warning, negative acknowledge when refused. They follow the ring / silent switch.
 */
private class IosScanSounds : ScanSounds {
    override fun recorded() = AudioServicesPlaySystemSound(1054u)
    override fun warning() = AudioServicesPlaySystemSound(1052u)
    override fun refused() = AudioServicesPlaySystemSound(1053u)
}

actual fun createScanSounds(): ScanSounds = IosScanSounds()
