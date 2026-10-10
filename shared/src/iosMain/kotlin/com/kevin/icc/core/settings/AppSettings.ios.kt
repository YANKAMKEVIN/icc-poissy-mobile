package com.kevin.icc.core.settings

import platform.Foundation.NSUserDefaults

private class IosAppSettings : AppSettings {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun isBiometricEnabled(): Boolean = defaults.boolForKey("biometric_enabled")
    
    override fun setBiometricEnabled(enabled: Boolean) {
        defaults.setBool(enabled, "biometric_enabled")
    }

    override fun loadPendingScans(): String? = defaults.stringForKey("pending_scans")

    override fun savePendingScans(json: String?) {
        if (json == null) defaults.removeObjectForKey("pending_scans") else defaults.setObject(json, "pending_scans")
    }
}

actual fun createAppSettings(): AppSettings = IosAppSettings()
