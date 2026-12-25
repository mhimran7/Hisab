package com.hisabnest.app.domain

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CycleBudgetTest {

    private val tz: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 12): Long {
        val cal = Calendar.getInstance(tz)
        cal.clear()
        cal.set(year, month - 1, day, hour, 0, 0)
        return cal.timeInMillis
    }

    private fun ymd(millis: Long): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance(tz)
        cal.timeInMillis = millis
        return Triple(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    @Test
    fun cycleStartDayOneIsCalendarMonth() {
        val cycle = MonthlyCycle.cycleContaining(millis(2026, 12, 21), 1, tz)
        assertEquals(Triple(2026, 12, 1), ymd(cycle.startMillis))
        assertEquals(Triple(2027, 1, 1), ymd(cycle.endExclusiveMillis))
        assertEquals(31, cycle.daysTotal(tz))
    }

    @Test
    fun cycleStartDayFifteen() {
        val after = MonthlyCycle.cycleContaining(millis(2026, 12, 21), 15, tz)
        assertEquals(Triple(2026, 12, 15), ymd(after.startMillis))
        assertEquals(Triple(2027, 1, 15), ymd(after.endExclusiveMillis))
        val before = MonthlyCycle.cycleContaining(millis(2026, 12, 10), 15, tz)
        assertEquals(Triple(2026, 11, 15), ymd(before.startMillis))
        assertEquals(Triple(2026, 12, 15), ymd(before.endExclusiveMillis))
    }

    @Test
    fun cycleStartDayThirtyOneClampsInFebruary() {
        // 10 Feb 2027: current cycle started 31 Jan, ends 28 Feb (clamped).
        val janCycle = MonthlyCycle.cycleContaining(millis(2027, 2, 10), 31, tz)
        assertEquals(Triple(2027, 1, 31), ymd(janCycle.startMillis))
        assertEquals(Triple(2027, 2, 28), ymd(janCycle.endExclusiveMillis))
        // 28 Feb itself starts the next cycle, ending 31 Mar.
        val febCycle = MonthlyCycle.cycleContaining(millis(2027, 2, 28), 31, tz)
        assertEquals(Triple(2027, 2, 28), ymd(febCycle.startMillis))
        assertEquals(Triple(2027, 3, 31), ymd(febCycle.endExclusiveMillis))
        // Leap year: Feb 2028 clamps to 29.
        val leap = MonthlyCycle.cycleContaining(millis(2028, 2, 29), 31, tz)
        assertEquals(Triple(2028, 2, 29), ymd(leap.startMillis))
        assertEquals(Triple(2028, 3, 31), ymd(leap.endExclusiveMillis))
        // April clamps to 30.
        val apr = MonthlyCycle.cycleContaining(millis(2027, 4, 30), 31, tz)
        assertEquals(Triple(2027, 4, 30), ymd(apr.startMillis))
        assertEquals(Triple(2027, 5, 31), ymd(apr.endExclusiveMillis))
    }

    @Test
    fun cycleYearBoundaryAndShift() {
        val dec = MonthlyCycle.cycleContaining(millis(2026, 12, 20), 5, tz)
        assertEquals(Triple(2026, 12, 5), ymd(dec.startMillis))
        assertEquals(Triple(2027, 1, 5), ymd(dec.endExclusiveMillis))
        val prev = MonthlyCycle.shift(dec, 5, -1, tz)
        assertEquals(Triple(2026, 11, 5), ymd(prev.startMillis))
        val next = MonthlyCycle.shift(dec, 5, 1, tz)
        assertEquals(Triple(2027, 1, 5), ymd(next.startMillis))
        val jan31 = MonthlyCycle.cycleContaining(millis(2027, 1, 31), 31, tz)
        val feb = MonthlyCycle.shift(jan31, 31, 1, tz)
        assertEquals(Triple(2027, 2, 28), ymd(feb.startMillis))
        val mar = MonthlyCycle.shift(jan31, 31, 2, tz)
        assertEquals(Triple(2027, 3, 31), ymd(mar.startMillis))
    }

    @Test
    fun cycleDaysElapsedAndLeft() {
        val cycle = MonthlyCycle.cycleContaining(millis(2026, 12, 21), 1, tz)
        assertEquals(21, cycle.daysElapsed(millis(2026, 12, 21), tz))
        assertEquals(11, cycle.daysLeftInclusive(millis(2026, 12, 21), tz))
        assertEquals(1, cycle.daysLeftInclusive(millis(2026, 12, 31), tz))
        assertEquals(0, cycle.daysLeftInclusive(millis(2027, 1, 1), tz))
        assertEquals(0, cycle.daysElapsed(millis(2026, 11, 30), tz))
    }

    @Test
    fun budgetPercentOverspendDailyAllowance() {
        assertEquals(68.0, BudgetMath.percentUsed(27_200, 40_000), 0.001)
        assertEquals(0L, BudgetMath.overspentByMinor(27_200, 40_000))
        assertEquals(350L, BudgetMath.overspentByMinor(12_350, 12_000))
        assertEquals(12_800L, BudgetMath.remainingMinor(27_200, 40_000))
        // Last day of cycle: whole remainder is today's allowance.
        assertEquals(12_800L, BudgetMath.dailyAllowanceMinor(27_200, 40_000, 1))
        assertEquals(914L, BudgetMath.dailyAllowanceMinor(27_200, 40_000, 14))
        // Overspent: allowance never negative.
        assertEquals(0L, BudgetMath.dailyAllowanceMinor(12_350, 12_000, 5))
        assertEquals(BudgetStatus.SAFE, BudgetMath.status(5_000, 10_000, 80))
        assertEquals(BudgetStatus.WARN, BudgetMath.status(8_000, 10_000, 80))
        assertEquals(BudgetStatus.OVER, BudgetMath.status(10_001, 10_000, 80))
    }

    @Test
    fun budgetUsedCountsSplitsAndSubcategories() {
        val parentOf = mapOf<String, String?>(
            "food" to null, "groceries" to "food", "tea" to "food",
            "transport" to null, "fuel" to "transport"
        )
        val entries = listOf(
            ExpenseEntry(1_000, "food", "groceries"),
            ExpenseEntry(500, null, null, listOf("tea" to 200L, "fuel" to 300L)),
            ExpenseEntry(700, "transport", "fuel")
        )
        assertEquals(2_200L, BudgetUsage.usedMinor(entries, null, parentOf))
        assertEquals(1_200L, BudgetUsage.usedMinor(entries, "food", parentOf))
        assertEquals(1_000L, BudgetUsage.usedMinor(entries, "transport", parentOf))
        val byTop = BudgetUsage.spendByTopCategory(entries, parentOf)
        assertEquals(1_200L, byTop["food"])
        assertEquals(1_000L, byTop["transport"])
    }

    @Test
    fun forecastZeroElapsedDays() {
        val f = ForecastMath.forecast(
            spentSoFarMinor = 0,
            incomeSoFarMinor = 0,
            currentTotalBalanceMinor = 50_000,
            daysElapsed = 0,
            daysTotal = 30,
            remainingPlannedBillsMinor = 10_000,
            expectedRecurringIncomeMinor = 60_000
        )
        assertEquals(10_000L, f.projectedExpenseMinor)
        assertEquals(60_000L, f.projectedIncomeMinor)
        assertEquals(100_000L, f.estimatedEndBalanceMinor)
    }

    @Test
    fun forecastPaceAndBlend() {
        val pace = ForecastMath.forecast(15_000, 60_000, 45_000, 15, 30)
        assertEquals(30_000L, pace.projectedExpenseMinor)
        assertEquals(30_000L, pace.estimatedEndBalanceMinor)
        val blended = ForecastMath.forecast(
            spentSoFarMinor = 15_000,
            incomeSoFarMinor = 60_000,
            currentTotalBalanceMinor = 45_000,
            daysElapsed = 15,
            daysTotal = 30,
            remainingPlannedBillsMinor = 5_000
        )
        // 0.7 * 30000 + 0.3 * 20000 = 27000
        assertEquals(27_000L, blended.projectedExpenseMinor)
    }

    @Test
    fun healthScoreBands() {
        val great = HealthMath.score(100_000, 60_000, 1.0, 0.0, 6.0)
        assertEquals(100, great.score)
        assertEquals(HealthBand.GREAT, great.band)
        val fair = HealthMath.score(100_000, 90_000, 0.5, 0.2, 1.0)
        // savings 13.33 + budget 15 + debt 16 + emergency 1.67 = 46
        assertEquals(46, fair.score)
        assertEquals(HealthBand.LOW, fair.band)
        assertEquals(HealthBand.GREAT, HealthMath.bandFor(85))
        assertEquals(HealthBand.GOOD, HealthMath.bandFor(70))
        assertEquals(HealthBand.FAIR, HealthMath.bandFor(50))
        assertEquals(HealthBand.LOW, HealthMath.bandFor(30))
        assertEquals(HealthBand.AT_RISK, HealthMath.bandFor(29))
        val noIncome = HealthMath.score(0, 5_000, 0.0, 1.0, 0.0)
        assertEquals(0, noIncome.score)
        assertTrue(noIncome.savingsPoints == 0.0)
    }

    @Test
    fun smartPlanPoolsAndWeekendCap() {
        val pools = SmartPlanMath.pools(60_001)
        assertEquals(30_000L, pools.needsMinor)
        assertEquals(18_000L, pools.wantsMinor)
        assertEquals(12_001L, pools.savingsMinor)
        assertEquals(1_200L, SmartPlanMath.weekendCapMinor(2_000, 1_000))
        assertNull(SmartPlanMath.weekendCapMinor(1_300, 1_000))
        val distributed = SmartPlanMath.distribute(
            30_000, mapOf("food" to 20_000L, "rent" to 10_000L), listOf("food")
        )
        assertEquals(20_000L, distributed["food"])
        assertEquals(10_000L, distributed["rent"])
    }
}
