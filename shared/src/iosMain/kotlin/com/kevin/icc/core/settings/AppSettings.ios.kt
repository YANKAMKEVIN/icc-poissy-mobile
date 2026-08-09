package com.kevin.icc.core.settings

import platform.Foundation.NSUserDefaults

private class IosAppSettings : AppSettings {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun isBiometricEnabled(): Boolean = defaults.boolForKey("biometric_enabled")
    
    override fun setBiometricEnabled(enabled: Boolean) {
        defaults.setBool(enabled, "biometric_enabled")
    }
}

actual fun createAppSettings(): AppSettings = IosAppSettings()
