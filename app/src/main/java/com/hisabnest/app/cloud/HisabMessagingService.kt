package com.hisabnest.app.cloud

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.hisabnest.app.data.local.AppNotificationEntity
import com.hisabnest.app.di.WidgetEntryPoint
import com.hisabnest.app.notifications.Notifier
import dagger.hilt.android.EntryPointAccessors
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * M8 FCM (kit 5.23/5.19): announcement pushes land in the in-app
 * Notification Center (announcements channel) and, permission
 * allowing, as a phone notification. There is no app server: the
 * owner sends announcements from the Firebase console (see
 * FIREBASE-SETUP.md). Without google-services.json this service is
 * simply never invoked.
 */
class HisabMessagingService : FirebaseMessagingService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // Token is (re)registered under the user on next sync/sign-in;
        // storing it needs the signed-in uid, which may not exist yet.
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title
            ?: message.data["title"]
            ?: return
        val body = message.notification?.body
            ?: message.data["body"]
            ?: ""
        val deepLink = message.data["deepLink"] ?: "notifications"
        val dedupeKey = message.data["id"]?.let { "fcm_$it" }
            ?: message.messageId?.let { "fcm_$it" }
        scope.launch {
            runCatching {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext, WidgetEntryPoint::class.java
                )
                val dao = entryPoint.database().notificationDao()
                if (dedupeKey == null ||
                    dao.countByDedupeKey(dedupeKey) == 0
                ) {
                    val now = System.currentTimeMillis()
                    dao.insert(
                        AppNotificationEntity(
                            id = UUID.randomUUID().toString(),
                            type = "ANNOUNCEMENT",
                            title = title,
                            body = body,
                            deepLink = deepLink,
                            dedupeKey = dedupeKey,
                            read = false,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                }
            }
            Notifier.post(
                context = applicationContext,
                channelId = Notifier.CHANNEL_ANNOUNCEMENTS,
                notificationId = (dedupeKey ?: title).hashCode(),
                title = title,
                body = body,
                deepLink = deepLink
            )
        }
    }
}
