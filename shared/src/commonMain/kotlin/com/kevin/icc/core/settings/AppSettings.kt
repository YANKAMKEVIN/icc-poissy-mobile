package com.kevin.icc.core.settings

interface AppSettings {
    fun isBiometricEnabled(): Boolean
    fun setBiometricEnabled(enabled: Boolean)

    /** Offline scan queue (JSON), persisted so queued check-ins survive a process kill. */
    fun loadPendingScans(): String?
    fun savePendingScans(json: String?)
}

expect fun createAppSettings(): AppSettings
