package com.hisabnest.app.domain

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * M4 pure math: bill/planned schedules, DPS (kit 3.9), goals (kit 5.7)
 * and reminder times (kit 5.19). No Android dependencies; unit tested.
 * Money is always Long minor units.
 */

enum class BillFrequency { WEEKLY, MONTHLY, QUARTERLY, YEARLY, CUSTOM }

enum class BillStatus { UPCOMING, DUE, OVERDUE, PAID, SKIPPED }

object BillSchedule {

    /**
     * The occurrence date [steps] periods after [firstDueMillis].
     * Monthly-family frequencies keep the anchor day-of-month, clamped
     * to the month length (due day 31 -> 28/29 Feb, 30 Apr, back to 31).
     */
    fun occurrenceAt(
        firstDueMillis: Long,
        frequency: BillFrequency,
        customIntervalDays: Int?,
        steps: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = firstDueMillis
        when (frequency) {
            BillFrequency.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 7 * steps)
            BillFrequency.CUSTOM ->
                cal.add(Calendar.DAY_OF_YEAR, max(1, customIntervalDays ?: 30) * steps)
            BillFrequency.MONTHLY, BillFrequency.QUARTERLY, BillFrequency.YEARLY -> {
                val anchorDay = cal.get(Calendar.DAY_OF_MONTH)
                val monthsPerStep = when (frequency) {
                    BillFrequency.MONTHLY -> 1
                    BillFrequency.QUARTERLY -> 3
                    else -> 12
                }
                // Move to the 1st first so month addition never clamps the
                // anchor day away, then clamp the anchor into the month.
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, monthsPerStep * steps)
                val length = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                cal.set(Calendar.DAY_OF_MONTH, min(anchorDay, length))
            }
        }
        return cal.timeInMillis
    }

    /** First occurrence strictly after [afterMillis], or null if none in range. */
    fun nextDueAfter(
        firstDueMillis: Long,
        frequency: BillFrequency,
        customIntervalDays: Int?,
        afterMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        var steps = 0
        var due = firstDueMillis
        // Bounded loop: weekly for 40 years is ~2080 steps.
        while (due <= afterMillis && steps < 5000) {
            steps++
            due = occurrenceAt(firstDueMillis, frequency, customIntervalDays, steps, timeZone)
        }
        return due
    }

    /** All occurrence dates in [fromMillis, toMillis], oldest first. */
    fun occurrencesBetween(
        firstDueMillis: Long,
        frequency: BillFrequency,
        customIntervalDays: Int?,
        fromMillis: Long,
        toMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<Long> {
        val result = mutableListOf<Long>()
        var steps = 0
        var due = firstDueMillis
        while (due <= toMillis && steps < 5000) {
            if (due >= fromMillis) result.add(due)
            steps++
            due = occurrenceAt(firstDueMillis, frequency, customIntervalDays, steps, timeZone)
        }
        return result
    }

    /**
     * Display status for an occurrence. PAID/SKIPPED are stored; the rest
     * are derived from the due date relative to today.
     */
    fun status(
        storedStatus: String,
        dueMillis: Long,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): BillStatus {
        if (storedStatus == "PAID") return BillStatus.PAID
        if (storedStatus == "SKIPPED") return BillStatus.SKIPPED
        val dueDay = epochDay(dueMillis, timeZone)
        val today = epochDay(nowMillis, timeZone)
        return when {
            dueDay < today -> BillStatus.OVERDUE
            dueDay == today -> BillStatus.DUE
            else -> BillStatus.UPCOMING
        }
    }

    /** Whole days from today to the due date; negative when overdue. */
    fun daysUntilDue(
        dueMillis: Long,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int = (epochDay(dueMillis, timeZone) - epochDay(nowMillis, timeZone)).toInt()
}

object DpsMath {

    data class Maturity(
        val totalDepositedMinor: Long,
        val interestMinor: Long,
        val maturityMinor: Long
    )

    /**
     * Kit 3.9 simple interest: maturity = D*n + D*(r/100)*(n(n+1)/2)/12.
     * [annualRatePercentX100] is the rate times 100 (750 = 7.50%).
     */
    fun maturitySimple(
        installmentMinor: Long,
        months: Int,
        annualRatePercentX100: Int
    ): Maturity {
        val n = max(0, months)
        val deposited = installmentMinor * n
        val rate = annualRatePercentX100 / 100.0
        val interest = installmentMinor * (rate / 100.0) * (n * (n + 1) / 2.0) / 12.0
        val interestMinor = interest.roundToLong()
        return Maturity(deposited, interestMinor, deposited + interestMinor)
    }

    /**
     * Quarterly compounding: each monthly installment is added at the
     * start of its month; interest compounds every 3 months at r/4 on
     * the running balance (installments inside a quarter earn simple
     * interest for the months they are present in that quarter).
     */
    fun maturityQuarterly(
        installmentMinor: Long,
        months: Int,
        annualRatePercentX100: Int
    ): Maturity {
        val n = max(0, months)
        val deposited = installmentMinor * n
        val quarterlyRate = (annualRatePercentX100 / 100.0) / 100.0 / 4.0
        var balance = 0.0
        var month = 0
        while (month < n) {
            val monthsInQuarter = min(3, n - month)
            // Installments paid at the start of months 1..k of the quarter
            // are present for k, k-1, ... months of the quarter.
            var quarterDeposits = 0.0
            for (i in 0 until monthsInQuarter) {
                quarterDeposits += installmentMinor.toDouble()
            }
            if (monthsInQuarter == 3) {
                // Full quarter: previous balance compounds; this quarter's
                // deposits are present for 3, 2 and 1 months, earning
                // D*qr*(1 + 2/3 + 1/3) = 2*D*qr.
                val depositInterest = 2.0 * installmentMinor * quarterlyRate
                balance = balance * (1.0 + quarterlyRate) +
                    quarterDeposits + depositInterest
            } else {
                // Partial final quarter: simple interest for months present.
                var depositInterest = 0.0
                for (i in 0 until monthsInQuarter) {
                    val monthsPresent = monthsInQuarter - i
                    depositInterest += installmentMinor *
                        (annualRatePercentX100 / 100.0 / 100.0) * monthsPresent / 12.0
                }
                balance += quarterDeposits + depositInterest +
                    balance * (annualRatePercentX100 / 100.0 / 100.0) * monthsInQuarter / 12.0
            }
            month += monthsInQuarter
        }
        val maturityMinor = balance.roundToLong()
        return Maturity(deposited, max(0L, maturityMinor - deposited), maturityMinor)
    }

    fun maturity(
        installmentMinor: Long,
        months: Int,
        annualRatePercentX100: Int,
        compounding: String
    ): Maturity = if (compounding == "QUARTERLY") {
        maturityQuarterly(installmentMinor, months, annualRatePercentX100)
    } else {
        maturitySimple(installmentMinor, months, annualRatePercentX100)
    }

    /**
     * Early-close payout after [paidCount] installments: deposits back
     * plus interest earned so far at the same formula for the elapsed
     * months. Never less than the deposits when the rate is positive.
     */
    fun earlyClosePayout(
        installmentMinor: Long,
        paidCount: Int,
        annualRatePercentX100: Int,
        compounding: String
    ): Maturity {
        val paid = max(0, paidCount)
        if (paid == 0) return Maturity(0L, 0L, 0L)
        return maturity(installmentMinor, paid, annualRatePercentX100, compounding)
    }

    /** Due date of installment [index] (0-based) from the start date. */
    fun installmentDue(
        startMillis: Long,
        installmentDay: Int,
        index: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = startMillis
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, index)
        val length = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, min(installmentDay.coerceIn(1, 31), length))
        return cal.timeInMillis
    }
}

object GoalMath {

    fun progressPercent(savedMinor: Long, targetMinor: Long): Double =
        if (targetMinor <= 0L) 0.0
        else (savedMinor.toDouble() / targetMinor.toDouble() * 100.0).coerceIn(0.0, 100.0)

    fun remainingMinor(savedMinor: Long, targetMinor: Long): Long =
        max(0L, targetMinor - savedMinor)

    /** Highest milestone reached: 0, 25, 50, 75 or 100. */
    fun milestone(savedMinor: Long, targetMinor: Long): Int {
        val percent = progressPercent(savedMinor, targetMinor)
        return when {
            percent >= 100.0 -> 100
            percent >= 75.0 -> 75
            percent >= 50.0 -> 50
            percent >= 25.0 -> 25
            else -> 0
        }
    }

    /**
     * Amount still needed per month to reach the target by [targetMillis].
     * Null when there is no target date or it has passed; 0 when achieved.
     */
    fun neededPerMonthMinor(
        savedMinor: Long,
        targetMinor: Long,
        targetMillis: Long?,
        nowMillis: Long
    ): Long? {
        val remaining = remainingMinor(savedMinor, targetMinor)
        if (remaining == 0L) return 0L
        if (targetMillis == null || targetMillis <= nowMillis) return null
        val days = max(1L, (targetMillis - nowMillis) / CycleRange.DAY_MILLIS)
        val months = max(1.0, days / 30.44)
        return (remaining.toDouble() / months).roundToLong().coerceAtLeast(1L)
    }

    fun neededPerDayMinor(
        savedMinor: Long,
        targetMinor: Long,
        targetMillis: Long?,
        nowMillis: Long
    ): Long? {
        val remaining = remainingMinor(savedMinor, targetMinor)
        if (remaining == 0L) return 0L
        if (targetMillis == null || targetMillis <= nowMillis) return null
        val days = max(1L, (targetMillis - nowMillis) / CycleRange.DAY_MILLIS)
        return (remaining.toDouble() / days.toDouble()).roundToLong().coerceAtLeast(1L)
    }

    /**
     * Split [totalMinor] across goals proportionally to what each still
     * needs (equal split when all are achieved). The parts always add
     * up to the total; the rounding remainder goes to the first goal.
     */
    fun distribute(
        totalMinor: Long,
        remainingByGoal: List<Long>
    ): List<Long> {
        if (remainingByGoal.isEmpty() || totalMinor <= 0L) {
            return remainingByGoal.map { 0L }
        }
        val weights = remainingByGoal.map { max(0L, it) }
        val totalWeight = weights.sum()
        val exact = if (totalWeight <= 0L) {
            weights.map { totalMinor.toDouble() / weights.size }
        } else {
            weights.map {
                totalMinor.toDouble() * it.toDouble() / totalWeight.toDouble()
            }
        }
        val parts = exact.map { kotlin.math.floor(it).toLong() }
            .toMutableList()
        var remainder = totalMinor - parts.sum()
        val order = exact.indices.sortedByDescending {
            exact[it] - kotlin.math.floor(exact[it])
        }
        var i = 0
        while (remainder > 0L && order.isNotEmpty()) {
            parts[order[i % order.size]] += 1L
            remainder -= 1L
            i += 1
        }
        return parts
    }
}

object ReminderMath {

    /** Next daily-reminder time strictly after [nowMillis]. */
    fun nextDailyReminder(
        nowMillis: Long,
        hour: Int,
        minute: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = nowMillis
        cal.set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        cal.set(Calendar.MINUTE, minute.coerceIn(0, 59))
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= nowMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    /**
     * Reminder instants for a due date: [offsetsDays] before the due
     * date at [hour]:[minute]. Past instants are dropped.
     */
    fun reminderTimes(
        dueMillis: Long,
        offsetsDays: List<Int>,
        hour: Int,
        minute: Int,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<Long> = offsetsDays.distinct().mapNotNull { offset ->
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = dueMillis
        cal.add(Calendar.DAY_OF_YEAR, -offset)
        cal.set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        cal.set(Calendar.MINUTE, minute.coerceIn(0, 59))
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.timeInMillis.takeIf { it > nowMillis }
    }.sorted()

    /** Parse "HH:mm" into hour to minute; falls back to 9:00. */
    fun parseTime(text: String): Pair<Int, Int> {
        val parts = text.split(":")
        val hour = parts.getOrNull(0)?.trim()?.toIntOrNull()
        val minute = parts.getOrNull(1)?.trim()?.toIntOrNull()
        return if (hour != null && minute != null && hour in 0..23 && minute in 0..59) {
            hour to minute
        } else {
            9 to 0
        }
    }
}
