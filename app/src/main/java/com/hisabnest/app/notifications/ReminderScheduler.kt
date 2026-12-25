package com.hisabnest.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.data.repo.FinanceRepository
import com.hisabnest.app.data.repo.cardSummary
import com.hisabnest.app.data.repo.loanSummary
import com.hisabnest.app.domain.CardMath
import com.hisabnest.app.domain.BillSchedule
import com.hisabnest.app.domain.ReminderMath
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.formatDate
import java.util.Calendar

/**
 * AlarmManager scheduling for daily reminder, bill due reminders, DPS
 * installment reminders and planned payments (kit 5.19). Exact alarms
 * are used when the system allows them; otherwise the alarm is
 * inexact and Settings tells the user. No WorkManager dependency.
 */
object ReminderScheduler {

    const val KIND_DAILY = "daily"
    const val KIND_BILL = "bill"
    const val KIND_DPS = "dps"
    const val KIND_PLANNED = "planned"
    const val KIND_EMI = "emi"
    const val KIND_LOAN = "loan"
    const val KIND_CARD = "card"
    const val KIND_WARRANTY = "warranty"

    const val EXTRA_KIND = "kind"
    const val EXTRA_REF_ID = "ref_id"
    const val EXTRA_TITLE = "title"
    const val EXTRA_BODY = "body"
    const val EXTRA_DEEP_LINK = "deep_link"
    const val EXTRA_DEDUPE = "dedupe"

    fun exactAlarmAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val manager = context.getSystemService(AlarmManager::class.java)
            ?: return false
        return manager.canScheduleExactAlarms()
    }

    suspend fun scheduleAll(
        context: Context,
        repository: FinanceRepository,
        settings: AppSettings
    ) {
        Notifier.ensureChannels(context)
        val now = System.currentTimeMillis()
        if (settings.dailyReminderEnabled) {
            scheduleDaily(context, settings, now)
        }
        val snapshot = runCatching { repository.reminderSnapshot() }.getOrNull()
            ?: return

        if (settings.billRemindersEnabled) {
            val billsById = snapshot.bills.associateBy { it.id }
            for (occurrence in snapshot.occurrences) {
                if (occurrence.status != "UPCOMING") continue
                val bill = billsById[occurrence.billId] ?: continue
                if (!bill.active) continue
                val offsets = bill.reminderOffsetsDays
                    .split(",")
                    .mapNotNull { it.trim().toIntOrNull() }
                    .ifEmpty { listOf(1, 0) }
                val (hour, minute) = ReminderMath.parseTime(bill.reminderTime)
                val snoozedUntil = occurrence.snoozedUntil
                val times = if (snoozedUntil != null && snoozedUntil > now) {
                    listOf(snoozedUntil)
                } else {
                    ReminderMath.reminderTimes(
                        occurrence.dueDate, offsets, hour, minute, now
                    )
                }
                val amountText = bill.amountMinor?.let {
                    Money(it, bill.currency).display()
                } ?: context.getString(R.string.variable_amount)
                val days = BillSchedule.daysUntilDue(occurrence.dueDate, now)
                val body = when {
                    days < 0 -> context.getString(
                        R.string.bill_overdue_body, bill.name, amountText
                    )
                    days == 0 -> context.getString(
                        R.string.bill_due_today_body, bill.name, amountText
                    )
                    days == 1 -> context.getString(
                        R.string.bill_due_tomorrow_body, bill.name, amountText
                    )
                    else -> context.getString(
                        R.string.bill_due_in_days_body, bill.name, amountText, days
                    )
                }
                for (time in times) {
                    schedule(
                        context = context,
                        triggerAtMillis = time,
                        kind = KIND_BILL,
                        refId = occurrence.id,
                        title = context.getString(R.string.bill_reminder_title),
                        body = body,
                        deepLink = "regulars",
                        dedupeKey = "bill_${occurrence.id}_$time"
                    )
                }
            }
        }

        val plansById = snapshot.dpsPlans.associateBy { it.id }
        for (installment in snapshot.dpsInstallments) {
            val plan = plansById[installment.planId] ?: continue
            val times = ReminderMath.reminderTimes(
                installment.dueDate, listOf(2, 0), 9, 0, now
            )
            val body = context.getString(
                R.string.dps_due_body,
                plan.institution,
                Money(installment.amountMinor, plan.currency).display(),
                formatDate(installment.dueDate)
            )
            for (time in times) {
                schedule(
                    context = context,
                    triggerAtMillis = time,
                    kind = KIND_DPS,
                    refId = installment.id,
                    title = context.getString(R.string.dps_reminder_title),
                    body = body,
                    deepLink = "dps",
                    dedupeKey = "dps_${installment.id}_$time"
                )
            }
        }

        // EMI installment reminders (M5): 3 days, 1 day and due day.
        val emiPlansById = snapshot.emiPlans.associateBy { it.id }
        for (installment in snapshot.emiInstallments) {
            val plan = emiPlansById[installment.planId] ?: continue
            if (plan.status != "ACTIVE") continue
            val times = ReminderMath.reminderTimes(
                installment.dueDate, listOf(3, 1, 0), 9, 0, now
            )
            val body = context.getString(
                R.string.emi_due_body,
                plan.planName,
                installment.no,
                formatDate(installment.dueDate)
            )
            for (time in times) {
                schedule(
                    context = context,
                    triggerAtMillis = time,
                    kind = KIND_EMI,
                    refId = installment.id,
                    title = context.getString(R.string.emi_due_title),
                    body = body,
                    deepLink = "emi",
                    dedupeKey = "emi_${installment.id}_$time"
                )
            }
        }

        // Loan installment reminders (M5) from the derived schedule.
        for (loan in snapshot.loans) {
            if (loan.status != "ACTIVE") continue
            val summary = loanSummary(loan, snapshot.loanPayments, now)
            val due = summary.nextDueMillis ?: continue
            val times = ReminderMath.reminderTimes(
                due, listOf(3, 1, 0), 9, 0, now
            )
            val body = context.getString(
                R.string.loan_due_body,
                loan.counterpartyName,
                formatDate(due)
            )
            for (time in times) {
                schedule(
                    context = context,
                    triggerAtMillis = time,
                    kind = KIND_LOAN,
                    refId = loan.id,
                    title = context.getString(R.string.loan_due_title),
                    body = body,
                    deepLink = "loans",
                    dedupeKey = "loan_${loan.id}_${due}_$time"
                )
            }
        }

        // Credit card due reminders (kit 3.8): 3 days and 1 day before.
        val walletsById = snapshot.wallets.associateBy { it.wallet.id }
        for (profile in snapshot.cardProfiles) {
            val wallet = walletsById[profile.walletId] ?: continue
            val summary = cardSummary(
                profile = profile,
                walletName = wallet.wallet.name,
                balanceMinor = wallet.balanceMinor,
                computedStatementMinor =
                    kotlin.math.max(0L, -wallet.balanceMinor),
                nowMillis = now
            )
            if (summary.usedMinor <= 0L && summary.statementMinor <= 0L) continue
            val due = CardMath.nextDayOfMonth(profile.dueDay, now)
            val times = ReminderMath.reminderTimes(
                due, listOf(3, 1), 9, 0, now
            )
            val body = context.getString(
                R.string.card_due_body,
                wallet.wallet.name,
                formatDate(due),
                Money(summary.minDueMinor, profile.currency).display()
            )
            for (time in times) {
                schedule(
                    context = context,
                    triggerAtMillis = time,
                    kind = KIND_CARD,
                    refId = profile.walletId,
                    title = context.getString(R.string.card_due_title),
                    body = body,
                    deepLink = "cards",
                    dedupeKey = "card_${profile.walletId}_${due}_$time"
                )
            }
        }

        // Warranty expiry reminders at the user-chosen offsets
        // (SettingsStore, default 30/7/0 days) at 9:00. Past
        // instants are dropped by reminderTimes, so an
        // already-expired warranty never alarms.
        val warrantyOffsets = com.hisabnest.app.domain.WarrantyMath
            .parseReminderOffsets(settings.warrantyReminderOffsets)
        for (warranty in snapshot.warranties) {
            if (!warranty.reminderEnabled) continue
            val expiry = com.hisabnest.app.domain.WarrantyMath.expiryDate(
                warranty.purchaseDate, warranty.warrantyMonths
            )
            for (offset in warrantyOffsets) {
                val times = ReminderMath.reminderTimes(
                    expiry, listOf(offset), 9, 0, now
                )
                val body = when (offset) {
                    0 -> context.getString(
                        R.string.warranty_expires_today_body,
                        warranty.productName
                    )
                    else -> context.getString(
                        R.string.warranty_expiring_body,
                        warranty.productName, offset,
                        formatDate(expiry)
                    )
                }
                for (time in times) {
                    schedule(
                        context = context,
                        triggerAtMillis = time,
                        kind = KIND_WARRANTY,
                        refId = warranty.id,
                        title = context.getString(
                            R.string.warranty_reminder_title
                        ),
                        body = body,
                        deepLink = "warranty",
                        dedupeKey = "warranty_${warranty.id}_${expiry}_$offset"
                    )
                }
            }
        }

        for (planned in snapshot.planned) {
            if (!planned.active) continue
            // Overdue items are handled on app open/boot; re-arming
            // them every minute would loop forever.
            if (planned.nextDueDate <= now) continue
            val trigger = planned.nextDueDate
            schedule(
                context = context,
                triggerAtMillis = trigger,
                kind = KIND_PLANNED,
                refId = planned.id,
                title = context.getString(R.string.planned_due_title),
                body = context.getString(
                    R.string.planned_due_body,
                    planned.name,
                    Money(planned.amountMinor, planned.currency).display()
                ),
                deepLink = "regulars",
                dedupeKey = "planned_${planned.id}_${planned.nextDueDate}"
            )
        }
    }

    fun scheduleDaily(context: Context, settings: AppSettings, now: Long) {
        val trigger = ReminderMath.nextDailyReminder(
            now, settings.dailyReminderHour, settings.dailyReminderMinute
        )
        val cal = Calendar.getInstance()
        cal.timeInMillis = trigger
        val dayKey = "%04d%02d%02d".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        schedule(
            context = context,
            triggerAtMillis = trigger,
            kind = KIND_DAILY,
            refId = "daily",
            title = context.getString(R.string.daily_reminder_title),
            body = context.getString(R.string.daily_reminder_body),
            deepLink = "home",
            dedupeKey = "daily_$dayKey"
        )
    }

    private fun schedule(
        context: Context,
        triggerAtMillis: Long,
        kind: String,
        refId: String,
        title: String,
        body: String,
        deepLink: String,
        dedupeKey: String
    ) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_KIND, kind)
            putExtra(EXTRA_REF_ID, refId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_DEEP_LINK, deepLink)
            putExtra(EXTRA_DEDUPE, dedupeKey)
        }
        val requestCode = dedupeKey.hashCode()
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            if (exactAlarmAllowed(context)) {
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
}
