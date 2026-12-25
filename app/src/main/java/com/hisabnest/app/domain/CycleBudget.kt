package com.hisabnest.app.domain

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min

/** A monthly cycle: [startMillis, endExclusiveMillis) in local time. */
data class CycleRange(val startMillis: Long, val endExclusiveMillis: Long) {
    val endInclusiveMillis: Long get() = endExclusiveMillis - 1L

    fun daysTotal(timeZone: TimeZone = TimeZone.getDefault()): Int =
        (epochDay(endExclusiveMillis, timeZone) - epochDay(startMillis, timeZone))
            .toInt().coerceAtLeast(1)

    /** Whole days from cycle start to today inclusive; 0 before the cycle. */
    fun daysElapsed(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Int {
        if (nowMillis < startMillis) return 0
        val elapsed = (epochDay(nowMillis, timeZone) - epochDay(startMillis, timeZone))
            .toInt() + 1
        return elapsed.coerceIn(0, daysTotal(timeZone))
    }

    /** Days left including today; 0 once the cycle is over. */
    fun daysLeftInclusive(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Int {
        if (nowMillis >= endExclusiveMillis) return 0
        val from = max(nowMillis, startMillis)
        return (epochDay(endExclusiveMillis, timeZone) - epochDay(from, timeZone))
            .toInt().coerceAtLeast(1)
    }

    companion object { const val DAY_MILLIS: Long = 24L * 60 * 60 * 1000 }
}

/** Calendar-day number in [timeZone]; DST-safe (no 23/25-hour day drift). */
internal fun epochDay(millis: Long, timeZone: TimeZone): Long {
    val cal = Calendar.getInstance(timeZone)
    cal.timeInMillis = millis
    return java.time.LocalDate.of(
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    ).toEpochDay()
}

internal fun startOfDay(millis: Long, timeZone: TimeZone): Long {
    val cal = Calendar.getInstance(timeZone)
    cal.timeInMillis = millis
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

/**
 * Monthly cycle algorithm (kit 3.5). Start day 1..31 with clamping to the
 * month length, so day 31 starts on 28/29 Feb and 30 Apr.
 */
object MonthlyCycle {

    fun cycleContaining(
        dateMillis: Long,
        startDay: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): CycleRange {
        val d = startDay.coerceIn(1, 31)
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = dateMillis
        var year = cal.get(Calendar.YEAR)
        var month = cal.get(Calendar.MONTH)
        var start = clampedStart(year, month, d, timeZone)
        if (dateMillis < start) {
            month -= 1
            if (month < 0) { month = 11; year -= 1 }
            start = clampedStart(year, month, d, timeZone)
        }
        return CycleRange(start, nextStart(year, month, d, timeZone))
    }

    /** The cycle [offset] cycles away from [cycle] (negative = past). */
    fun shift(
        cycle: CycleRange,
        startDay: Int,
        offset: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): CycleRange {
        if (offset == 0) return cycle
        val d = startDay.coerceIn(1, 31)
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = cycle.startMillis
        var year = cal.get(Calendar.YEAR)
        var month = cal.get(Calendar.MONTH) + offset
        while (month > 11) { month -= 12; year += 1 }
        while (month < 0) { month += 12; year -= 1 }
        return CycleRange(
            clampedStart(year, month, d, timeZone),
            nextStart(year, month, d, timeZone)
        )
    }

    private fun clampedStart(year: Int, month: Int, day: Int, timeZone: TimeZone): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.clear()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val length = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, min(day, length))
        return cal.timeInMillis
    }

    private fun nextStart(year: Int, month: Int, day: Int, timeZone: TimeZone): Long {
        var y = year
        var m = month + 1
        if (m > 11) { m = 0; y += 1 }
        return clampedStart(y, m, day, timeZone)
    }
}

enum class BudgetStatus { SAFE, WARN, OVER }

/** Budget math (kit 3.6). All amounts are Long minor units. */
object BudgetMath {

    fun percentUsed(usedMinor: Long, limitMinor: Long): Double =
        if (limitMinor <= 0L) 0.0 else usedMinor.toDouble() / limitMinor.toDouble() * 100.0

    fun remainingMinor(usedMinor: Long, limitMinor: Long): Long = limitMinor - usedMinor

    fun overspentByMinor(usedMinor: Long, limitMinor: Long): Long =
        max(0L, usedMinor - limitMinor)

    fun dailyAllowanceMinor(
        usedMinor: Long,
        limitMinor: Long,
        daysLeftInclusive: Int
    ): Long {
        val remaining = max(0L, limitMinor - usedMinor)
        if (daysLeftInclusive <= 0) return remaining
        return remaining / daysLeftInclusive
    }

    fun status(usedMinor: Long, limitMinor: Long, alertAtPercent: Int): BudgetStatus {
        val percent = percentUsed(usedMinor, limitMinor)
        return when {
            percent > 100.0 -> BudgetStatus.OVER
            percent >= alertAtPercent.coerceIn(1, 100) -> BudgetStatus.WARN
            else -> BudgetStatus.SAFE
        }
    }
}

/** One expense as budget/stats math sees it. Splits replace the category. */
data class ExpenseEntry(
    val amountMinor: Long,
    val categoryId: String?,
    val subCategoryId: String? = null,
    val splits: List<Pair<String, Long>> = emptyList()
)

object BudgetUsage {

    /**
     * Used amount for an overall budget (categoryId null) or a category
     * budget. Transfers never reach here. A split record counts only its
     * split amounts per category; a subcategory counts toward its parent
     * via [parentOf].
     */
    fun usedMinor(
        entries: List<ExpenseEntry>,
        categoryId: String?,
        parentOf: Map<String, String?>
    ): Long {
        if (categoryId == null) return entries.sumOf { it.amountMinor }
        var total = 0L
        for (entry in entries) {
            if (entry.splits.isNotEmpty()) {
                for ((splitCategoryId, amount) in entry.splits) {
                    if (matches(splitCategoryId, categoryId, parentOf)) total += amount
                }
            } else {
                val effective = entry.subCategoryId ?: entry.categoryId
                if (effective != null && matches(effective, categoryId, parentOf)) {
                    total += entry.amountMinor
                }
            }
        }
        return total
    }

    private fun matches(
        actualCategoryId: String,
        budgetCategoryId: String,
        parentOf: Map<String, String?>
    ): Boolean =
        actualCategoryId == budgetCategoryId ||
            parentOf[actualCategoryId] == budgetCategoryId

    /** Spend per top-level category (parent rollup), splits counted per split. */
    fun spendByTopCategory(
        entries: List<ExpenseEntry>,
        parentOf: Map<String, String?>
    ): Map<String?, Long> {
        val result = mutableMapOf<String?, Long>()
        fun add(categoryId: String?, amount: Long) {
            val top = if (categoryId == null) null else parentOf[categoryId] ?: categoryId
            result[top] = (result[top] ?: 0L) + amount
        }
        for (entry in entries) {
            if (entry.splits.isNotEmpty()) {
                for ((splitCategoryId, amount) in entry.splits) add(splitCategoryId, amount)
            } else {
                add(entry.subCategoryId ?: entry.categoryId, entry.amountMinor)
            }
        }
        return result
    }
}

data class Forecast(
    val projectedExpenseMinor: Long,
    val projectedIncomeMinor: Long,
    val estimatedEndBalanceMinor: Long
)

/** Forecast math (kit 3.10). Safe when zero days have elapsed. */
object ForecastMath {

    fun forecast(
        spentSoFarMinor: Long,
        incomeSoFarMinor: Long,
        currentTotalBalanceMinor: Long,
        daysElapsed: Int,
        daysTotal: Int,
        remainingPlannedBillsMinor: Long = 0L,
        expectedRecurringIncomeMinor: Long = 0L
    ): Forecast {
        val paceProjection = if (daysElapsed <= 0) {
            spentSoFarMinor + remainingPlannedBillsMinor
        } else {
            (spentSoFarMinor.toDouble() / daysElapsed * max(daysTotal, daysElapsed)).toLong()
        }
        val projectedExpense = if (remainingPlannedBillsMinor > 0L && daysElapsed > 0) {
            val plannedProjection = spentSoFarMinor + remainingPlannedBillsMinor
            maxOf(
                plannedProjection,
                (0.7 * paceProjection + 0.3 * plannedProjection).toLong()
            )
        } else {
            paceProjection
        }
        val projectedIncome = max(incomeSoFarMinor, expectedRecurringIncomeMinor)
        val estimatedEnd = currentTotalBalanceMinor +
            (projectedIncome - incomeSoFarMinor) -
            (projectedExpense - spentSoFarMinor)
        return Forecast(projectedExpense, projectedIncome, estimatedEnd)
    }
}

enum class HealthBand { GREAT, GOOD, FAIR, LOW, AT_RISK }

data class HealthScore(
    val score: Int,
    val band: HealthBand,
    val savingsPoints: Double,
    val budgetPoints: Double,
    val debtPoints: Double,
    val emergencyPoints: Double
)

/** Financial health jar (kit 3.11): 40 + 30 + 20 + 10 = 100. */
object HealthMath {

    fun score(
        incomeMinor: Long,
        expenseMinor: Long,
        budgetAdherence: Double,
        debtToIncomeRatio: Double,
        emergencyFundMonths: Double
    ): HealthScore {
        val savingsRate = if (incomeMinor > 0L) {
            (incomeMinor - expenseMinor).toDouble() / incomeMinor.toDouble()
        } else 0.0
        val savingsPoints = 40.0 * (savingsRate.coerceIn(0.0, 0.30) / 0.30)
        val budgetPoints = 30.0 * budgetAdherence.coerceIn(0.0, 1.0)
        val debtPoints = 20.0 * (1.0 - debtToIncomeRatio.coerceIn(0.0, 1.0))
        val emergencyPoints = 10.0 * (emergencyFundMonths.coerceIn(0.0, 6.0) / 6.0)
        val total = (savingsPoints + budgetPoints + debtPoints + emergencyPoints)
            .toInt().coerceIn(0, 100)
        val band = when {
            total >= 85 -> HealthBand.GREAT
            total >= 70 -> HealthBand.GOOD
            total >= 50 -> HealthBand.FAIR
            total >= 30 -> HealthBand.LOW
            else -> HealthBand.AT_RISK
        }
        return HealthScore(total, band, savingsPoints, budgetPoints, debtPoints, emergencyPoints)
    }

    fun bandFor(score: Int): HealthBand = when {
        score >= 85 -> HealthBand.GREAT
        score >= 70 -> HealthBand.GOOD
        score >= 50 -> HealthBand.FAIR
        score >= 30 -> HealthBand.LOW
        else -> HealthBand.AT_RISK
    }
}

/** Smart Budget Plan 50/30/20 and weekend cap (kit 3.6). */
object SmartPlanMath {

    data class Pools(val needsMinor: Long, val wantsMinor: Long, val savingsMinor: Long)

    fun pools(averageMonthlyIncomeMinor: Long): Pools {
        val income = max(0L, averageMonthlyIncomeMinor)
        val needs = income * 50 / 100
        val wants = income * 30 / 100
        return Pools(needs, wants, income - needs - wants)
    }

    /**
     * Scale historical average spend per category so the bucket totals the
     * pool. With no history, split the pool equally across [fallbackIds].
     */
    fun distribute(
        poolMinor: Long,
        averageSpendByCategory: Map<String, Long>,
        fallbackIds: List<String>
    ): Map<String, Long> {
        if (poolMinor <= 0L) return emptyMap()
        val history = averageSpendByCategory.filterValues { it > 0L }
        if (history.isEmpty()) {
            if (fallbackIds.isEmpty()) return emptyMap()
            val each = poolMinor / fallbackIds.size
            return fallbackIds.associateWith { each }.filterValues { it > 0L }
        }
        val totalHistory = history.values.sum().toDouble()
        return history.mapValues { (_, avg) ->
            (poolMinor.toDouble() * avg.toDouble() / totalHistory).toLong()
        }.filterValues { it > 0L }
    }

    /** Weekend cap suggestion, or null when weekend pace is not high. */
    fun weekendCapMinor(weekendDailyAverageMinor: Long, weekdayDailyAverageMinor: Long): Long? {
        if (weekdayDailyAverageMinor <= 0L) return null
        return if (weekendDailyAverageMinor > weekdayDailyAverageMinor * 14 / 10) {
            weekdayDailyAverageMinor * 12 / 10
        } else null
    }
}
