package com.kevin.icc.core.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.CoreLocation.CLAuthorizationStatus
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.Foundation.NSError
import platform.darwin.NSObject

@OptIn(ExperimentalForeignApi::class)
private class IosLocationProvider : LocationProvider {

    override suspend fun hasPermission(): Boolean {
        val status = CLLocationManager.authorizationStatus()
        return status == kCLAuthorizationStatusAuthorizedWhenInUse ||
            status == kCLAuthorizationStatusAuthorizedAlways
    }

    // The system prompt is fired here; the actual grant is observed via the delegate on the
    // next positions() collection. We return the current status synchronously.
    override suspend fun requestPermission(): Boolean {
        CLLocationManager().requestWhenInUseAuthorization()
        return hasPermission()
    }

    override suspend fun isEnabled(): Boolean = CLLocationManager.locationServicesEnabled()

    override fun positions(intervalMillis: Long): Flow<GpsFix> = callbackFlow {
        val manager = CLLocationManager()
        manager.desiredAccuracy = kCLLocationAccuracyBest

        val delegate = object : NSObject(), CLLocationManagerDelegateProtocol {
            override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
                val location = didUpdateLocations.lastOrNull() as? CLLocation ?: return
                location.coordinate.useContents {
                    trySend(GpsFix(latitude, longitude, location.horizontalAccuracy.toFloat()))
                }
            }

            override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
                // Keep the stream open; transient errors are common.
            }
        }

        manager.delegate = delegate
        manager.requestWhenInUseAuthorization()
        manager.startUpdatingLocation()

        awaitClose {
            manager.stopUpdatingLocation()
            manager.delegate = null
        }
    }
}

actual fun createLocationProvider(): LocationProvider = IosLocationProvider()

actual fun openLocationSettings() {
    val url = platform.Foundation.NSURL.URLWithString(platform.UIKit.UIApplicationOpenSettingsURLString)
    if (url != null) {
        platform.UIKit.UIApplication.sharedApplication.openURL(url)
    }
}
