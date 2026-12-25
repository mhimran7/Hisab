package com.hisabnest.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.data.prefs.SettingsStore
import com.hisabnest.app.data.repo.AutoBackupStatus
import com.hisabnest.app.data.repo.DataPortRepository
import dagger.hilt.android.AndroidEntryPoint
import java.util.Calendar
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * M6 scheduled maintenance with AlarmManager (no WorkManager in the
 * pinned catalog): periodic auto backup to the SAF folder and the
 * daily 30-day trash purge. Exact alarms when allowed, inexact
 * otherwise, same policy as reminders.
 */
object AutoBackupScheduler {

    const val KIND_AUTO_BACKUP = "auto_backup"
    const val KIND_TRASH_PURGE = "trash_purge"
    const val KIND_CLOUD_SYNC = "cloud_sync"
    const val EXTRA_KIND = "maintenance_kind"

    private const val REQUEST_AUTO_BACKUP = 9101
    private const val REQUEST_TRASH_PURGE = 9102
    private const val REQUEST_CLOUD_SYNC = 9103
    /** Periodic cloud auto-sync / offline-queue flush interval. */
    const val CLOUD_SYNC_INTERVAL_MILLIS = 6L * 60 * 60 * 1000
    private const val DAY_MILLIS = 24L * 60 * 60 * 1000

    fun intervalMillis(frequency: String): Long = when (frequency) {
        "DAILY" -> DAY_MILLIS
        "MONTHLY" -> 30L * DAY_MILLIS
        else -> 7L * DAY_MILLIS
    }

    /** Next auto-backup time: last run + interval, at 02:00 local. */
    fun nextAutoBackupAt(settings: AppSettings, now: Long): Long {
        val interval = intervalMillis(settings.autoBackupFrequency)
        val base = if (settings.autoBackupLastRun > 0L) {
            settings.autoBackupLastRun + interval
        } else {
            now + interval
        }
        val cal = Calendar.getInstance()
        cal.timeInMillis = maxOf(base, now + 60_000L)
        cal.set(Calendar.HOUR_OF_DAY, 2)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= now) {
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    fun isAutoBackupDue(settings: AppSettings, now: Long): Boolean {
        if (!settings.autoBackupEnabled) return false
        if (settings.autoBackupLastRun <= 0L) return true
        return now - settings.autoBackupLastRun >=
            intervalMillis(settings.autoBackupFrequency)
    }

    fun scheduleAll(context: Context, settings: AppSettings) {
        val now = System.currentTimeMillis()
        schedule(
            context,
            nextTrashPurgeAt(now),
            KIND_TRASH_PURGE,
            REQUEST_TRASH_PURGE
        )
        if (settings.autoBackupEnabled) {
            schedule(
                context,
                nextAutoBackupAt(settings, now),
                KIND_AUTO_BACKUP,
                REQUEST_AUTO_BACKUP
            )
        } else {
            cancel(context, KIND_AUTO_BACKUP, REQUEST_AUTO_BACKUP)
        }
        if (settings.autoSyncEnabled) {
            scheduleCloudSync(context)
        } else {
            cancel(context, KIND_CLOUD_SYNC, REQUEST_CLOUD_SYNC)
        }
    }

    /**
     * Periodic cloud sync alarm (inexact on purpose: no exact-alarm
     * permission needed for a backup). The receiver no-ops when
     * signed out, and reschedules itself through scheduleAll.
     */
    fun scheduleCloudSync(context: Context) {
        val manager = context.getSystemService(AlarmManager::class.java)
            ?: return
        runCatching {
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + CLOUD_SYNC_INTERVAL_MILLIS,
                pendingIntent(context, KIND_CLOUD_SYNC, REQUEST_CLOUD_SYNC)
            )
        }
    }

    fun nextTrashPurgeAt(now: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        cal.set(Calendar.HOUR_OF_DAY, 3)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_MONTH, 1)
        return cal.timeInMillis
    }

    private fun pendingIntent(
        context: Context,
        kind: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MaintenanceReceiver::class.java).apply {
            putExtra(EXTRA_KIND, kind)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun schedule(
        context: Context,
        triggerAtMillis: Long,
        kind: String,
        requestCode: Int
    ) {
        val manager = context.getSystemService(AlarmManager::class.java)
            ?: return
        val pendingIntent = pendingIntent(context, kind, requestCode)
        runCatching {
            if (ReminderScheduler.exactAlarmAllowed(context)) {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent
                )
            } else {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent
                )
            }
        }.onFailure {
            runCatching {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent
                )
            }
        }
    }

    private fun cancel(context: Context, kind: String, requestCode: Int) {
        val manager = context.getSystemService(AlarmManager::class.java)
            ?: return
        runCatching {
            manager.cancel(pendingIntent(context, kind, requestCode))
        }
    }
}

/** Runs auto backup / trash purge alarms and reschedules the next one. */
@AndroidEntryPoint
class MaintenanceReceiver : BroadcastReceiver() {

    @Inject lateinit var dataPortRepository: DataPortRepository
    @Inject lateinit var settingsStore: SettingsStore
    @Inject lateinit var cloudRepository:
        com.hisabnest.app.cloud.CloudRepository

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val kind = intent.getStringExtra(AutoBackupScheduler.EXTRA_KIND)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (kind) {
                    AutoBackupScheduler.KIND_AUTO_BACKUP -> {
                        val result = dataPortRepository.runAutoBackup()
                        if (result.status == AutoBackupStatus.NOT_WIFI) {
                            // Retry on next app open / next schedule; the
                            // status card keeps the previous result.
                        }
                    }
                    AutoBackupScheduler.KIND_TRASH_PURGE -> {
                        dataPortRepository.purgeTrash()
                    }
                    AutoBackupScheduler.KIND_CLOUD_SYNC -> {
                        // Periodic auto backup + offline queue flush.
                        // No-op signed out / auto sync off; a failure
                        // stays queued for the next trigger.
                        cloudRepository.startAutoSync()
                        cloudRepository.autoSyncNow()
                    }
                }
                val settings = settingsStore.settings.first()
                AutoBackupScheduler.scheduleAll(context, settings)
            } catch (error: Exception) {
                // Maintenance must never crash the app.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
