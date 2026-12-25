package com.hisabnest.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hisabnest.app.data.prefs.SettingsStore
import com.hisabnest.app.data.repo.FinanceRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Fires for daily / bill / DPS / planned alarms. Every fired reminder
 * is written to the in-app Notification Center first, then posted to
 * the phone when permission allows (kit 5.19).
 */
@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var repository: FinanceRepository
    @Inject lateinit var settingsStore: SettingsStore

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val kind = intent.getStringExtra(ReminderScheduler.EXTRA_KIND).orEmpty()
        val refId = intent.getStringExtra(ReminderScheduler.EXTRA_REF_ID).orEmpty()
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE).orEmpty()
        val body = intent.getStringExtra(ReminderScheduler.EXTRA_BODY).orEmpty()
        val deepLink = intent.getStringExtra(ReminderScheduler.EXTRA_DEEP_LINK)
            ?: "home"
        val dedupe = intent.getStringExtra(ReminderScheduler.EXTRA_DEDUPE)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = settingsStore.settings.first()
                when (kind) {
                    ReminderScheduler.KIND_DAILY -> {
                        if (settings.dailyReminderEnabled) {
                            repository.addNotification(
                                type = "DAILY",
                                title = title,
                                body = body,
                                deepLink = deepLink,
                                dedupeKey = dedupe,
                                channelId = Notifier.CHANNEL_DAILY
                            )
                            ReminderScheduler.scheduleDaily(
                                context, settings, System.currentTimeMillis()
                            )
                        }
                    }
                    ReminderScheduler.KIND_BILL -> {
                        if (settings.billRemindersEnabled &&
                            repository.isOccurrenceStillDue(refId)
                        ) {
                            repository.addNotification(
                                type = "BILL",
                                title = title,
                                body = body,
                                deepLink = deepLink,
                                dedupeKey = dedupe,
                                channelId = Notifier.CHANNEL_BILL
                            )
                        }
                    }
                    ReminderScheduler.KIND_DPS -> {
                        if (repository.isInstallmentStillUnpaid(refId)) {
                            repository.addNotification(
                                type = "DPS",
                                title = title,
                                body = body,
                                deepLink = deepLink,
                                dedupeKey = dedupe,
                                channelId = Notifier.CHANNEL_BILL
                            )
                        }
                    }
                    ReminderScheduler.KIND_EMI -> {
                        if (repository.isEmiInstallmentStillUnpaid(refId)) {
                            repository.addNotification(
                                type = "EMI",
                                title = title,
                                body = body,
                                deepLink = deepLink,
                                dedupeKey = dedupe,
                                channelId = Notifier.CHANNEL_DEBT
                            )
                        }
                    }
                    ReminderScheduler.KIND_LOAN -> {
                        if (repository.isLoanStillActive(refId)) {
                            repository.addNotification(
                                type = "LOAN",
                                title = title,
                                body = body,
                                deepLink = deepLink,
                                dedupeKey = dedupe,
                                channelId = Notifier.CHANNEL_DEBT
                            )
                        }
                    }
                    ReminderScheduler.KIND_CARD -> {
                        if (repository.isCardDueStillOpen(refId)) {
                            repository.addNotification(
                                type = "CARD",
                                title = title,
                                body = body,
                                deepLink = deepLink,
                                dedupeKey = dedupe,
                                channelId = Notifier.CHANNEL_DEBT
                            )
                        }
                    }
                    ReminderScheduler.KIND_WARRANTY -> {
                        if (repository.isWarrantyReminderValid(refId, dedupe)) {
                            repository.addNotification(
                                type = "WARRANTY",
                                title = title,
                                body = body,
                                deepLink = deepLink,
                                dedupeKey = dedupe,
                                channelId = Notifier.CHANNEL_WARRANTY
                            )
                        }
                    }
                    ReminderScheduler.KIND_PLANNED -> {
                        val askDue = repository.processPlannedDue()
                        for (planned in askDue) {
                            repository.addNotification(
                                type = "PLANNED",
                                title = title,
                                body = body,
                                deepLink = deepLink,
                                dedupeKey = "planned_ask_${planned.id}_${planned.nextDueDate}",
                                channelId = Notifier.CHANNEL_BILL
                            )
                        }
                        ReminderScheduler.scheduleAll(context, repository, settings)
                    }
                }
            } catch (error: Exception) {
                // A reminder must never crash the app.
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/** Reschedules every reminder after the phone restarts (kit 5.19). */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var repository: FinanceRepository
    @Inject lateinit var settingsStore: SettingsStore

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repository.ensureSeeded()
                repository.processPlannedDue()
                val settings = settingsStore.settings.first()
                ReminderScheduler.scheduleAll(context, repository, settings)
                AutoBackupScheduler.scheduleAll(context, settings)
            } catch (error: Exception) {
                // Never crash on boot.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
