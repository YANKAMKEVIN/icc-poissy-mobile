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

    override fun loadPendingScans(): String? = prefs.getString("pending_scans", null)

    override fun savePendingScans(json: String?) {
        // commit(): a queued check-in must be on disk before the usher can kill the app.
        prefs.edit().apply { if (json == null) remove("pending_scans") else putString("pending_scans", json) }.commit()
    }
}

actual fun createAppSettings(): AppSettings = AndroidAppSettings()
