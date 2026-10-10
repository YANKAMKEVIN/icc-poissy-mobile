package com.kevin.icc.core.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.withTimeoutOrNull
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
import platform.Foundation.NSProcessInfo
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.darwin.NSObject

@OptIn(ExperimentalForeignApi::class)
private class IosLocationProvider : LocationProvider {

    override suspend fun hasPermission(): Boolean {
        val status = CLLocationManager.authorizationStatus()
        return status == kCLAuthorizationStatusAuthorizedWhenInUse ||
            status == kCLAuthorizationStatusAuthorizedAlways
    }

    // Strong references: CLLocationManager.delegate is weak, and a manager freed while its
    // prompt is up dismisses it.
    private val permissionManager = CLLocationManager()
    private var permissionDelegate: NSObject? = null

    /** Shows the system prompt and suspends until the user answers (or it was already decided). */
    override suspend fun requestPermission(): Boolean {
        if (CLLocationManager.authorizationStatus() != kCLAuthorizationStatusNotDetermined) {
            return hasPermission()
        }
        val answered = CompletableDeferred<Unit>()
        val delegate = object : NSObject(), CLLocationManagerDelegateProtocol {
            override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
                if (CLLocationManager.authorizationStatus() != kCLAuthorizationStatusNotDetermined) {
                    answered.complete(Unit)
                }
            }
        }
        permissionDelegate = delegate
        permissionManager.delegate = delegate
        permissionManager.requestWhenInUseAuthorization()
        withTimeoutOrNull(120_000) { answered.await() }
        permissionManager.delegate = null
        permissionDelegate = null
        return hasPermission()
    }

    override suspend fun isEnabled(): Boolean = CLLocationManager.locationServicesEnabled()

    override fun positions(intervalMillis: Long): Flow<GpsFix> = callbackFlow {
        val manager = CLLocationManager()
        manager.desiredAccuracy = kCLLocationAccuracyBest
        // Keep fixes coming when the driver switches app / locks the screen (needs the
        // `location` UIBackgroundModes entry in Info.plist, otherwise this setter throws).
        manager.allowsBackgroundLocationUpdates = true
        manager.pausesLocationUpdatesAutomatically = false
        manager.showsBackgroundLocationIndicator = true

        val delegate = object : NSObject(), CLLocationManagerDelegateProtocol {
            private var lastEmitMs = 0L

            override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
                val location = didUpdateLocations.lastOrNull() as? CLLocation ?: return
                // CoreLocation reports ~1 Hz; honour the requested interval (each fix is a POST).
                val now = (NSProcessInfo.processInfo.systemUptime * 1000).toLong()
                if (lastEmitMs != 0L && now - lastEmitMs < intervalMillis) return
                lastEmitMs = now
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
            // Referencing `delegate` here also keeps it alive (the property is weak) for the
            // whole collection — otherwise the GC can free it and fixes silently stop.
            if (manager.delegate === delegate) manager.delegate = null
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
