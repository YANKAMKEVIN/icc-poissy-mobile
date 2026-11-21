package com.kevin.icc.core.settings

import android.content.Context
import com.kevin.icc.core.platform.AndroidContextProvider

private class AndroidAppSettings : AppSettings {
    private val prefs = AndroidContextProvider.requireContext().getSharedPreferences("icc_settings", Context.MODE_PRIVATE)

    override fun isBiometricEnabled(): Boolean = prefs.getBoolean("biometric_enabled", false)
    
    override fun setBiometricEnabled(enabled: Boolean) {
        // commit() (synchronous): this security setting gates the app-open lock and is read at
        // startup, so it must be durably written before a possible process kill. It's a single
        // boolean, so the blocking cost is negligible.
        prefs.edit().putBoolean("biometric_enabled", enabled).commit()
    }

    override fun isScanSoundEnabled(): Boolean = prefs.getBoolean("scan_sound_enabled", true)

    override fun setScanSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("scan_sound_enabled", enabled).apply()
    }

    override fun themeMode(): ThemeMode = ThemeMode.fromKey(prefs.getString("theme_mode", null))

    override fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString("theme_mode", mode.key).apply()
    }

    override fun pendingScans(): String? = prefs.getString("pending_scans", null)

    override fun setPendingScans(json: String?) {
        // commit(): a check-in kept offline must survive the app being killed right after the scan.
        prefs.edit().apply { if (json == null) remove("pending_scans") else putString("pending_scans", json) }.commit()
    }
}

actual fun createAppSettings(): AppSettings = AndroidAppSettings()
