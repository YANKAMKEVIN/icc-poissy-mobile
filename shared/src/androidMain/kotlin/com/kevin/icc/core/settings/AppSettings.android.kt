package com.kevin.icc.core.settings

import android.content.Context
import com.kevin.icc.core.platform.AndroidContextProvider

private class AndroidAppSettings : AppSettings {
    private val prefs = AndroidContextProvider.requireContext().getSharedPreferences("icc_settings", Context.MODE_PRIVATE)

    override fun isBiometricEnabled(): Boolean = prefs.getBoolean("biometric_enabled", false)
    
    override fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("biometric_enabled", enabled).apply()
    }
}

actual fun createAppSettings(): AppSettings = AndroidAppSettings()
