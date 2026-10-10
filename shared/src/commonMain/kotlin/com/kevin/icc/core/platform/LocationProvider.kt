package com.kevin.icc.core.platform

import kotlinx.coroutines.flow.Flow

data class GpsFix(val lat: Double, val lng: Double, val accuracyMeters: Float? = null)

/**
 * Streams GPS fixes for the driver mode. Actuals request the location permission and emit
 * periodic updates (FusedLocationProvider on Android, CoreLocation on iOS).
 */
interface LocationProvider {
    /** Emits a fix roughly every [intervalMillis]. Cold flow: starts on collect, stops on cancel. */
    fun positions(intervalMillis: Long = 5_000): Flow<GpsFix>
    suspend fun hasPermission(): Boolean
    suspend fun requestPermission(): Boolean
    /** Whether device location services are turned on (distinct from app permission). */
    suspend fun isEnabled(): Boolean

    /**
     * Keep receiving fixes while the app is in the background (driver switched app / locked the
     * screen). Android: location foreground service + notification. iOS: background location is
     * enabled on the manager by [positions] itself, so this is a no-op there.
     */
    suspend fun keepAliveInBackground(active: Boolean) = Unit
}

expect fun createLocationProvider(): LocationProvider

/** Opens the OS location settings (Android) or the app settings (iOS) so the user can enable GPS. */
expect fun openLocationSettings()
