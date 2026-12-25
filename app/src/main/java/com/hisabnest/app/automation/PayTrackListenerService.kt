package com.hisabnest.app.automation

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.hisabnest.app.data.repo.AutomationRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * M11 Pay and Track listener (kit 5.17). Android only binds this
 * service after the user grants notification access in system
 * settings, and the repository re-checks the in-app master switch
 * (OFF by default) and the per-app allowlist before parsing
 * anything. Only title/text of allowlisted finance apps is read,
 * parsing happens on this phone, and nothing is uploaded.
 */
@AndroidEntryPoint
class PayTrackListenerService : NotificationListenerService() {

    @Inject
    lateinit var automation: AutomationRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        // Never read our own notifications back.
        if (notification.packageName == packageName) return
        val extras = notification.notification?.extras ?: return
        val title = extras
            .getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras
            .getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)
                ?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return
        val postedAt = if (notification.postTime > 0L) {
            notification.postTime
        } else {
            System.currentTimeMillis()
        }
        scope.launch {
            runCatching {
                automation.onFinanceNotification(
                    packageName = notification.packageName,
                    title = title,
                    text = text,
                    notificationTime = postedAt
                )
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        /** True when the user granted Android notification access. */
        fun isAccessGranted(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val component = ComponentName(
                context, PayTrackListenerService::class.java
            )
            return enabled.split(":").any { entry ->
                ComponentName.unflattenFromString(entry) == component
            }
        }
    }
}
