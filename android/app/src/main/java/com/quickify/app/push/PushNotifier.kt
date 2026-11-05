package com.quickify.app.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.quickify.app.R
import com.quickify.app.ui.notifications.NotificationRouteActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

fun ensureNotificationChannel(context: Context) {
    val channel = NotificationChannel(
        context.getString(R.string.notification_channel_id),
        context.getString(R.string.notification_channel_name),
        NotificationManager.IMPORTANCE_HIGH
    ).apply {
        description = context.getString(R.string.notification_channel_description)
    }
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}

@Singleton
class PushNotifier @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val tag = "PushNotifier"

    fun show(id: String, payload: PushPayload) {
        ensureNotificationChannel(context)
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) {
            Log.d(tag, "Notifications are off, keeping $id in the history only")
            return
        }
        val notification = NotificationCompat.Builder(context, context.getString(R.string.notification_channel_id))
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle(payload.title)
            .setContentText(payload.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(payload.body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(tapIntent(id, payload))
            .build()
        try {
            manager.notify(id.hashCode(), notification)
        } catch (e: SecurityException) {
            Log.w(tag, "Notification permission was revoked before $id could be shown", e)
        }
    }

    private fun tapIntent(id: String, payload: PushPayload): PendingIntent =
        PendingIntent.getActivity(
            context,
            id.hashCode(),
            NotificationRouteActivity.createIntent(context, payload.requestId, unlocked = false)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
}
