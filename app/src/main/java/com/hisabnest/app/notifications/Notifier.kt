package com.hisabnest.app.notifications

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
import com.hisabnest.app.MainActivity
import com.hisabnest.app.R

/**
 * Notification channels and posting (kit 5.19). The app works fully
 * when POST_NOTIFICATIONS is denied: items still land in the in-app
 * Notification Center, they just do not pop up on the phone.
 */
object Notifier {

    const val CHANNEL_DAILY = "daily_reminder"
    const val CHANNEL_BILL = "bill_due"
    const val CHANNEL_BUDGET = "budget_alert"
    const val CHANNEL_GOAL = "goal_milestone"
    const val CHANNEL_ANNOUNCEMENTS = "announcements"
    const val CHANNEL_BACKUP = "backup_sync"
    const val CHANNEL_DEBT = "debt_due"
    const val CHANNEL_WARRANTY = "warranty_expiry"

    const val EXTRA_DEEP_LINK = "deep_link"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
            ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_DAILY,
                context.getString(R.string.channel_daily_reminder),
                NotificationManager.IMPORTANCE_DEFAULT
            ),
            NotificationChannel(
                CHANNEL_BILL,
                context.getString(R.string.channel_bill_due),
                NotificationManager.IMPORTANCE_HIGH
            ),
            NotificationChannel(
                CHANNEL_BUDGET,
                context.getString(R.string.channel_budget_alert),
                NotificationManager.IMPORTANCE_DEFAULT
            ),
            NotificationChannel(
                CHANNEL_GOAL,
                context.getString(R.string.channel_goal_milestone),
                NotificationManager.IMPORTANCE_DEFAULT
            ),
            NotificationChannel(
                CHANNEL_ANNOUNCEMENTS,
                context.getString(R.string.channel_announcements),
                NotificationManager.IMPORTANCE_LOW
            ),
            NotificationChannel(
                CHANNEL_BACKUP,
                context.getString(R.string.channel_backup_sync),
                NotificationManager.IMPORTANCE_LOW
            ),
            NotificationChannel(
                CHANNEL_DEBT,
                context.getString(R.string.channel_debt_due),
                NotificationManager.IMPORTANCE_HIGH
            ),
            NotificationChannel(
                CHANNEL_WARRANTY,
                context.getString(R.string.channel_warranty_expiry),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun post(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        deepLink: String
    ) {
        ensureChannels(context)
        if (!canPost(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_DEEP_LINK, deepLink)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
