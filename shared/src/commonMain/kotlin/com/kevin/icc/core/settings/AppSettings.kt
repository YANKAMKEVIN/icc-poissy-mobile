package com.kevin.icc.core.settings

interface AppSettings {
    fun isBiometricEnabled(): Boolean
    fun setBiometricEnabled(enabled: Boolean)
}

expect fun createAppSettings(): AppSettings
