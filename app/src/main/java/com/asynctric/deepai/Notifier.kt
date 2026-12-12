// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object Notifier {

    const val SERVER_NOTIFICATION_ID = 4101
    const val AUTH_NOTIFICATION_ID = 4102

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val server = NotificationChannel(
            App.CHANNEL_SERVER,
            context.getString(R.string.notif_channel),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notif_channel_desc)
            setShowBadge(false)
        }
        val auth = NotificationChannel(
            App.CHANNEL_AUTH,
            context.getString(R.string.notif_auth_channel),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_auth_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(server)
        manager.createNotificationChannel(auth)
    }

    fun serverNotification(
        context: Context,
        port: Int? = null,
        status: String? = null
    ): Notification {
        val text = when {
            !status.isNullOrBlank() -> status
            port != null && port > 0 -> context.getString(R.string.notif_engine_text, port)
            else -> context.getString(R.string.notif_starting_text)
        }
        return NotificationCompat.Builder(context, App.CHANNEL_SERVER)
            .setSmallIcon(R.drawable.ic_stat_engine)
            .setColor(ContextCompat.getColor(context, R.color.accent))
            .setContentTitle(context.getString(R.string.notif_running))
            .setContentText(text)
            .setSubText(context.getString(R.string.brand_short))
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp(context, 0))
            .addAction(0, context.getString(R.string.notif_open), openApp(context, 1))
            .addAction(0, context.getString(R.string.notif_stop), stopEngine(context))
            .build()
    }

    fun updateServer(context: Context, port: Int? = null, status: String? = null) {
        if (!PermissionCenter.notificationsGranted(context)) return
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(SERVER_NOTIFICATION_ID, serverNotification(context, port, status))
        }
    }

    fun showAuth(context: Context) {
        if (!PermissionCenter.notificationsGranted(context)) return
        val notification = NotificationCompat.Builder(context, App.CHANNEL_AUTH)
            .setSmallIcon(R.drawable.ic_stat_engine)
            .setColor(ContextCompat.getColor(context, R.color.accent))
            .setContentTitle(context.getString(R.string.notif_auth_title))
            .setContentText(context.getString(R.string.notif_auth_text))
            .setSubText(context.getString(R.string.brand_short))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, 2))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(AUTH_NOTIFICATION_ID, notification)
        }
    }

    fun cancelAuth(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(AUTH_NOTIFICATION_ID)
        }
    }

    private fun openApp(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun stopEngine(context: Context): PendingIntent {
        val intent = Intent(context, ServerService::class.java).setAction(ServerService.ACTION_STOP)
        return PendingIntent.getService(
            context,
            3,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
// Mad By Jamal • Asynctric
