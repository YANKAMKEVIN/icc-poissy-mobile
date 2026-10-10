package com.kevin.icc.core.platform

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** FusedLocationProvider-backed GPS stream for the driver mode. */
private class AndroidLocationProvider : LocationProvider {

    private val context get() = AndroidContextProvider.requireContext()

    override suspend fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    override suspend fun requestPermission(): Boolean =
        hasPermission() || AndroidPermissions.request(Manifest.permission.ACCESS_FINE_LOCATION)

    override suspend fun isEnabled(): Boolean =
        Settings.Secure.getInt(
            context.contentResolver,
            Settings.Secure.LOCATION_MODE,
            Settings.Secure.LOCATION_MODE_OFF
        ) != Settings.Secure.LOCATION_MODE_OFF

    override suspend fun keepAliveInBackground(active: Boolean) {
        if (active) {
            // Android 13+: without this the service still runs, but its notification is hidden.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                AndroidPermissions.request(Manifest.permission.POST_NOTIFICATIONS)
            }
            DriverLocationService.start(context)
        } else {
            DriverLocationService.stop(context)
        }
    }

    @SuppressLint("MissingPermission")
    override fun positions(intervalMillis: Long): Flow<GpsFix> = callbackFlow {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMillis)
            .setMinUpdateIntervalMillis(intervalMillis)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { loc ->
                    trySend(GpsFix(loc.latitude, loc.longitude, loc.accuracy))
                }
            }
        }

        client.requestLocationUpdates(request, callback, context.mainLooper)
        awaitClose { client.removeLocationUpdates(callback) }
    }
}

actual fun createLocationProvider(): LocationProvider = AndroidLocationProvider()

actual fun openLocationSettings() {
    val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    AndroidContextProvider.requireContext().startActivity(intent)
}
