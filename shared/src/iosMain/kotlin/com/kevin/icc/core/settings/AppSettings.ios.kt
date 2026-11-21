package com.kevin.icc.core.settings

import platform.Foundation.NSUserDefaults

private class IosAppSettings : AppSettings {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun isBiometricEnabled(): Boolean = defaults.boolForKey("biometric_enabled")
    
    override fun setBiometricEnabled(enabled: Boolean) {
        defaults.setBool(enabled, "biometric_enabled")
    }

    // Stored as "muted" so that a missing key (boolForKey = false) means sound on.
    override fun isScanSoundEnabled(): Boolean = !defaults.boolForKey("scan_sound_muted")

    override fun setScanSoundEnabled(enabled: Boolean) {
        defaults.setBool(!enabled, "scan_sound_muted")
    }

    override fun themeMode(): ThemeMode = ThemeMode.fromKey(defaults.stringForKey("theme_mode"))

    override fun setThemeMode(mode: ThemeMode) {
        defaults.setObject(mode.key, "theme_mode")
    }

    override fun pendingScans(): String? = defaults.stringForKey("pending_scans")

    override fun setPendingScans(json: String?) {
        if (json == null) defaults.removeObjectForKey("pending_scans") else defaults.setObject(json, "pending_scans")
    }
}

actual fun createAppSettings(): AppSettings = IosAppSettings()
