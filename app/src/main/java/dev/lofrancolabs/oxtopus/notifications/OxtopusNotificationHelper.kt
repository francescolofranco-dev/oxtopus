package dev.lofrancolabs.oxtopus.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.lofrancolabs.oxtopus.MainActivity
import dev.lofrancolabs.oxtopus.R

object OxtopusNotificationHelper {

    const val CHANNEL_ID_TRIP_ACTIVITY = "oxtopus_trip_activity"
    const val EXTRA_TRIP_SHARE_TOKEN = "extra_trip_share_token"
    private const val PREFS_NAME = "oxtopus_notifications"
    private const val KEY_INITIAL_PERMISSION_REQUESTED = "initial_permission_requested"

    fun shouldRequestInitialPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_INITIAL_PERMISSION_REQUESTED, false)) return false
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            markInitialPermissionRequested(context)
            return false
        }
        return true
    }

    fun markInitialPermissionRequested(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INITIAL_PERMISSION_REQUESTED, true)
            .apply()
    }

    fun ensureNotificationChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID_TRIP_ACTIVITY) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID_TRIP_ACTIVITY,
            "Trip activity",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Expenses, settlements, and member updates in your shared trips"
        }
        manager.createNotificationChannel(channel)
    }

    fun showTripNotification(
        context: Context,
        title: String,
        body: String,
        shareToken: String?
    ) {
        ensureNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!shareToken.isNullOrBlank()) {
                putExtra(EXTRA_TRIP_SHARE_TOKEN, shareToken)
            }
        }
        val requestCode = (shareToken ?: title).hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_TRIP_ACTIVITY)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .build()

        val notificationId = (System.currentTimeMillis() and 0x7FFFFFFF).toInt()
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission may have been revoked between check and notify
        }
    }
}
