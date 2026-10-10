package com.kevin.icc.core.platform

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Location foreground service held while a shuttle is being driven. It does no work itself: the
 * position loop lives in DriverViewModel. Its only role is to keep the app "in use" for Android,
 * so that with the while-in-use location permission the GPS keeps delivering fixes (and the
 * process keeps posting them) when the driver switches to Waze/Maps or locks the screen.
 * Without it, background location is cut to a few fixes per hour and the server marks the
 * shuttle stale.
 */
class DriverLocationService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        } else 0
        val started = runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), type)
        }
        if (started.isFailure) {
            // E.g. permission revoked meanwhile (SecurityException): nothing to keep alive.
            stopSelf()
        }
        // Not sticky: if the process dies, the driving ViewModel is gone too.
        return START_NOT_STICKY
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Navette en cours", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Affichée tant que votre position de conducteur est partagée."
                    setShowBadge(false)
                }
            )
        }
        val openApp = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(
                this, 0, it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Navette en cours")
            .setContentText("Votre position est partagée avec les passagers.")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "driver_location"
        private const val NOTIFICATION_ID = 4201

        fun start(context: Context) {
            // Started from the "Démarrer" tap (app in foreground), as Android 12+ requires.
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, DriverLocationService::class.java))
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DriverLocationService::class.java))
        }
    }
}
