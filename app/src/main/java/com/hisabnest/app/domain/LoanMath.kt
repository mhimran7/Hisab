package com.hisabnest.app.domain

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * M5 pure math: loans, EMI and credit cards (kit 3.7 and 3.8).
 * No Android dependencies; unit tested. Money is Long minor units.
 * Rates are annual percent x100 (1200 = 12.00%).
 */

enum class InterestType { NONE, FLAT, REDUCING }

data class ScheduleInstallment(
    val no: Int,
    val principalMinor: Long,
    val interestMinor: Long,
    val feeMinor: Long = 0L,
    val outstandingAfterMinor: Long = 0L
) {
    val totalMinor: Long get() = principalMinor + interestMinor + feeMinor
}

data class LoanSchedule(
    val installments: List<ScheduleInstallment>,
    val monthlyEmiMinor: Long,
    val totalInterestMinor: Long,
    val totalPayableMinor: Long
)

object LoanMath {

    fun interestTypeOf(name: String): InterestType =
        runCatching { InterestType.valueOf(name) }.getOrDefault(InterestType.NONE)

    /**
     * Kit 3.7 schedule. Flat: totalInterest = P*(r/100)*(n/12), each
     * installment rounded to minor units with the remainder in the last
     * installment. Reducing: EMI = P*i*(1+i)^n/((1+i)^n-1), interest on
     * the outstanding balance each month, last installment clears the
     * remainder. The processing fee joins the first installment only
     * when [feeInFirstBill] is true (otherwise it is charged upfront).
     */
    fun schedule(
        principalMinor: Long,
        annualRatePercentX100: Int,
        months: Int,
        interestType: InterestType,
        processingFeeMinor: Long = 0L,
        feeInFirstBill: Boolean = false
    ): LoanSchedule {
        val p = max(0L, principalMinor)
        val n = max(1, months)
        val rate = max(0, annualRatePercentX100) / 100.0
        val fee = max(0L, processingFeeMinor)
        val installments = when (interestType) {
            InterestType.NONE -> splitEvenly(p, 0L, n)
            InterestType.FLAT -> {
                val totalInterest = (p * (rate / 100.0) * (n / 12.0)).roundToLong()
                splitEvenly(p, totalInterest, n)
            }
            InterestType.REDUCING -> reducing(p, rate, n)
        }.mapIndexed { index, item ->
            item.copy(feeMinor = if (feeInFirstBill && index == 0) fee else 0L)
        }
        val totalInterest = installments.sumOf { it.interestMinor }
        return LoanSchedule(
            installments = installments,
            monthlyEmiMinor = installments.firstOrNull()?.let {
                it.principalMinor + it.interestMinor
            } ?: 0L,
            totalInterestMinor = totalInterest,
            totalPayableMinor = p + totalInterest + if (feeInFirstBill) fee else 0L
        )
    }

    private fun splitEvenly(
        principalMinor: Long,
        totalInterestMinor: Long,
        months: Int
    ): List<ScheduleInstallment> {
        val basePrincipal = principalMinor / months
        val baseInterest = totalInterestMinor / months
        var outstanding = principalMinor
        return (1..months).map { no ->
            val principal = if (no == months) {
                principalMinor - basePrincipal * (months - 1)
            } else basePrincipal
            val interest = if (no == months) {
                totalInterestMinor - baseInterest * (months - 1)
            } else baseInterest
            outstanding -= principal
            ScheduleInstallment(no, principal, interest, 0L, max(0L, outstanding))
        }
    }

    private fun reducing(
        principalMinor: Long,
        annualRatePercent: Double,
        months: Int
    ): List<ScheduleInstallment> {
        val i = annualRatePercent / 100.0 / 12.0
        if (i <= 0.0) return splitEvenly(principalMinor, 0L, months)
        val factor = (1.0 + i).pow(months)
        val emi = (principalMinor * i * factor / (factor - 1.0)).roundToLong()
        var outstanding = principalMinor
        return (1..months).map { no ->
            val interest = (outstanding * i).roundToLong()
            val principal = if (no == months) {
                outstanding
            } else {
                (emi - interest).coerceIn(0L, outstanding)
            }
            outstanding -= principal
            ScheduleInstallment(no, principal, interest, 0L, max(0L, outstanding))
        }
    }

    /** Due date of installment [index] (0-based): monthly from start + 1 month. */
    fun installmentDue(
        startMillis: Long,
        index: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = startMillis
        val anchorDay = cal.get(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, index + 1)
        val length = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, min(anchorDay, length))
        return cal.timeInMillis
    }

    data class Allocation(
        val interestMinor: Long,
        val principalMinor: Long,
        val feeMinor: Long
    ) {
        val totalMinor: Long get() = interestMinor + principalMinor + feeMinor
    }

    /**
     * Kit 3.7 payment split: interest first, then principal, then fee.
     * Interest already due is taken first; any extra after principal
     * and fee may prepay remaining scheduled interest. Returns null
     * when the payment exceeds the remaining balance (overpayment).
     */
    fun allocate(
        amountMinor: Long,
        principalRemainingMinor: Long,
        interestDueMinor: Long,
        feeDueMinor: Long,
        interestRemainingMinor: Long = interestDueMinor
    ): Allocation? {
        if (amountMinor <= 0L) return null
        val principalCap = max(0L, principalRemainingMinor)
        val interestCap = max(0L, max(interestDueMinor, interestRemainingMinor))
        val feeCap = max(0L, feeDueMinor)
        if (amountMinor > principalCap + interestCap + feeCap) return null
        var rest = amountMinor
        var interest = min(rest, max(0L, interestDueMinor))
        rest -= interest
        val principal = min(rest, principalCap)
        rest -= principal
        val fee = min(rest, feeCap)
        rest -= fee
        if (rest > 0L) {
            val extraInterest = min(rest, interestCap - interest)
            interest += extraInterest
            rest -= extraInterest
        }
        if (rest > 0L) return null
        return Allocation(interest, principal, fee)
    }

    data class EarlySettlement(
        val principalMinor: Long,
        val interestMinor: Long,
        val feeMinor: Long
    ) {
        val totalMinor: Long get() = principalMinor + interestMinor + feeMinor
    }

    /**
     * Kit 3.7 early settlement. Reducing (and flat with the rebate
     * setting on): prorated interest R*i*(days/30). Flat without the
     * rebate: all remaining scheduled interest stays payable. The fee
     * is the fixed fee plus the percent fee when both are entered.
     */
    fun earlySettlement(
        remainingPrincipalMinor: Long,
        annualRatePercentX100: Int,
        interestType: InterestType,
        daysSinceLastInstallment: Int,
        remainingScheduledInterestMinor: Long = 0L,
        rebateUnearnedFlatInterest: Boolean = false,
        feeFixedMinor: Long = 0L,
        feePercentX100: Int = 0,
        dueInterestMinor: Long = 0L,
        dueFeeMinor: Long = 0L
    ): EarlySettlement {
        val r = max(0L, remainingPrincipalMinor)
        val i = max(0, annualRatePercentX100) / 100.0 / 100.0 / 12.0
        val days = daysSinceLastInstallment.coerceIn(0, 366)
        val prorated = (r * i * (days / 30.0)).roundToLong()
        val earned = max(0L, dueInterestMinor) + prorated
        val cappedEarned = if (remainingScheduledInterestMinor > 0L) {
            minOf(earned, remainingScheduledInterestMinor)
        } else {
            earned
        }
        val interest = when (interestType) {
            InterestType.NONE -> max(0L, dueInterestMinor)
            InterestType.REDUCING -> cappedEarned
            InterestType.FLAT -> if (rebateUnearnedFlatInterest) {
                cappedEarned
            } else {
                max(0L, remainingScheduledInterestMinor)
            }
        }
        val percentFee = (r * max(0, feePercentX100) / 100.0 / 100.0).roundToLong()
        return EarlySettlement(
            principalMinor = r,
            interestMinor = interest,
            feeMinor = max(0L, feeFixedMinor) + percentFee + max(0L, dueFeeMinor)
        )
    }

    /** Whole days between two instants, never negative. */
    fun daysBetween(fromMillis: Long, toMillis: Long): Int =
        max(0L, (toMillis - fromMillis) / CycleRange.DAY_MILLIS).toInt()
}

/** Credit card math (kit 3.8). Percent values are percent x100. */
object CardMath {

    /** minDue = max(floor, percent x statement), never above statement. */
    fun minDueMinor(
        statementMinor: Long,
        minDuePercentX100: Int,
        minDueFloorMinor: Long
    ): Long {
        val statement = max(0L, statementMinor)
        if (statement == 0L) return 0L
        val percentPart = (statement * max(0, minDuePercentX100) / 100.0 / 100.0)
            .roundToLong()
        return min(statement, max(max(0L, minDueFloorMinor), percentPart))
    }

    fun utilizationPercent(usedMinor: Long, creditLimitMinor: Long): Double =
        if (creditLimitMinor <= 0L) 0.0
        else max(0L, usedMinor).toDouble() / creditLimitMinor.toDouble() * 100.0

    fun availableCreditMinor(usedMinor: Long, creditLimitMinor: Long): Long =
        max(0L, creditLimitMinor - max(0L, usedMinor))

    /** Next date (start of day) with day-of-month [day], today included. */
    fun nextDayOfMonth(
        day: Int,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val d = day.coerceIn(1, 31)
        fun candidate(monthOffset: Int): Long {
            val cal = Calendar.getInstance(timeZone)
            cal.timeInMillis = nowMillis
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.add(Calendar.MONTH, monthOffset)
            val length = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            cal.set(Calendar.DAY_OF_MONTH, min(d, length))
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
        val today = startOfDay(nowMillis, timeZone)
        val thisMonth = candidate(0)
        return if (thisMonth >= today) thisMonth else candidate(1)
    }

    /** Most recent date (start of day) with day-of-month [day], today included. */
    fun lastDayOfMonth(
        day: Int,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val d = day.coerceIn(1, 31)
        fun candidate(monthOffset: Int): Long {
            val cal = Calendar.getInstance(timeZone)
            cal.timeInMillis = nowMillis
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.add(Calendar.MONTH, monthOffset)
            val length = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            cal.set(Calendar.DAY_OF_MONTH, min(d, length))
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
        val today = startOfDay(nowMillis, timeZone)
        val thisMonth = candidate(0)
        return if (thisMonth <= today) thisMonth else candidate(-1)
    }
}
