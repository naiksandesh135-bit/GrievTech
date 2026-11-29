package com.grievtech.app.util

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.grievtech.app.GrievTechApp
import com.grievtech.app.MainActivity
import com.grievtech.app.R
import com.grievtech.app.data.model.NotificationItem

object SystemNotificationHelper {

    fun postNotification(context: Context, item: NotificationItem) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("tracking_id", item.trackingId)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            item.trackingId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = NotificationTextBuilder.buildTitle(item)
        val body = NotificationTextBuilder.buildBody(item)

        val builder = NotificationCompat.Builder(context, GrievTechApp.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        val notificationManager = NotificationManagerCompat.from(context)
        try {
            notificationManager.notify(item.trackingId.hashCode(), builder.build())
        } catch (e: Exception) {
            // Permission check covered above
        }
    }
}
