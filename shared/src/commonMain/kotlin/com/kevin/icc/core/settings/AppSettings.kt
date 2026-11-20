package com.kevin.icc.core.settings

interface AppSettings {
    fun isBiometricEnabled(): Boolean
    fun setBiometricEnabled(enabled: Boolean)
    /** Short sound on each check-in result (on by default). */
    fun isScanSoundEnabled(): Boolean
    fun setScanSoundEnabled(enabled: Boolean)
    /** Light / dark / follow the phone (default). */
    fun themeMode(): ThemeMode
    fun setThemeMode(mode: ThemeMode)
}

expect fun createAppSettings(): AppSettings
