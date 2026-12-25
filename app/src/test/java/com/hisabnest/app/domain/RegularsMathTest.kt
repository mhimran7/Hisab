package com.hisabnest.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * M4 pure-math tests: DPS (kit 3.9), goals, bill schedule/status and
 * reminder timing. Expected DPS values were cross-checked with an
 * independent mirror calculation before being written here.
 */
class RegularsMathTest {

    private val dhaka: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 9, minute: Int = 0): Long {
        val cal = Calendar.getInstance(dhaka)
        cal.clear()
        cal.set(year, month - 1, day, hour, minute, 0)
        return cal.timeInMillis
    }

    // ---- DPS -----------------------------------------------------------

    @Test
    fun dpsSimpleMaturityMatchesKitFormula() {
        // 1,000.00/month at 12% for a year: 12,000 + 780 interest.
        assertEquals(1_278_000L, DpsMath.maturitySimple(100_000L, 12, 1200).maturityMinor)
        assertEquals(306_000L, DpsMath.maturitySimple(100_000L, 3, 1200).maturityMinor)
        assertEquals(621_000L, DpsMath.maturitySimple(100_000L, 6, 1200).maturityMinor)
        assertEquals(4_266_000L, DpsMath.maturitySimple(100_000L, 36, 1200).maturityMinor)
        // Zero rate returns exactly the deposits.
        assertEquals(1_200_000L, DpsMath.maturitySimple(100_000L, 12, 0).maturityMinor)
        val m = DpsMath.maturitySimple(100_000L, 12, 1200)
        assertEquals(1_200_000L, m.totalDepositedMinor)
        assertEquals(78_000L, m.interestMinor)
    }

    @Test
    fun dpsQuarterlyMaturityCompounds() {
        assertEquals(306_000L, DpsMath.maturityQuarterly(100_000L, 3, 1200).maturityMinor)
        assertEquals(621_180L, DpsMath.maturityQuarterly(100_000L, 6, 1200).maturityMinor)
        assertEquals(1_280_190L, DpsMath.maturityQuarterly(100_000L, 12, 1200).maturityMinor)
        assertEquals(4_342_761L, DpsMath.maturityQuarterly(100_000L, 36, 1200).maturityMinor)
        // 5,000.00/month, 60 months, 7.5%.
        assertEquals(36_445_790L, DpsMath.maturityQuarterly(500_000L, 60, 750).maturityMinor)
        // Quarterly never pays less than simple at a positive rate.
        assertTrue(
            DpsMath.maturityQuarterly(100_000L, 24, 900).maturityMinor >=
                DpsMath.maturitySimple(100_000L, 24, 900).maturityMinor
        )
    }

    @Test
    fun dpsEarlyClosePayoutUsesPaidMonthsOnly() {
        // Closed after 6 of 36 quarterly installments: same as a 6-month DPS.
        assertEquals(
            DpsMath.maturity(100_000L, 6, 1200, "QUARTERLY").maturityMinor,
            DpsMath.earlyClosePayout(100_000L, 6, 1200, "QUARTERLY").maturityMinor
        )
        assertEquals(0L, DpsMath.earlyClosePayout(100_000L, 0, 1200, "QUARTERLY").maturityMinor)
        assertEquals(
            621_000L,
            DpsMath.earlyClosePayout(100_000L, 6, 1200, "SIMPLE").maturityMinor
        )
    }

    @Test
    fun dpsInstallmentDueClampsMonthEnds() {
        val start = millis(2026, 1, 31)
        assertEquals(start, DpsMath.installmentDue(start, 31, 0, dhaka))
        assertEquals(millis(2026, 2, 28), DpsMath.installmentDue(start, 31, 1, dhaka))
        // Returns to the 31st anchor when the month allows it.
        assertEquals(millis(2026, 3, 31), DpsMath.installmentDue(start, 31, 2, dhaka))
    }

    // ---- Goals ----------------------------------------------------------

    @Test
    fun goalProgressAndMilestones() {
        assertEquals(0.0, GoalMath.progressPercent(0L, 100_000L), 0.001)
        assertEquals(25.0, GoalMath.progressPercent(25_000L, 100_000L), 0.001)
        assertEquals(100.0, GoalMath.progressPercent(150_000L, 100_000L), 0.001)
        assertEquals(0.0, GoalMath.progressPercent(10L, 0L), 0.001)
        assertEquals(0, GoalMath.milestone(24_000L, 100_000L))
        assertEquals(25, GoalMath.milestone(25_000L, 100_000L))
        assertEquals(50, GoalMath.milestone(74_000L, 100_000L))
        assertEquals(75, GoalMath.milestone(99_000L, 100_000L))
        assertEquals(100, GoalMath.milestone(100_000L, 100_000L))
        assertEquals(75_000L, GoalMath.remainingMinor(25_000L, 100_000L))
        assertEquals(0L, GoalMath.remainingMinor(150_000L, 100_000L))
    }

    @Test
    fun goalNeededPerMonthAndDay() {
        val now = millis(2026, 1, 1, 0)
        val target = millis(2026, 7, 1, 0)
        // 60,000.00 remaining over 181 days.
        assertEquals(
            1_009_061L,
            GoalMath.neededPerMonthMinor(0L, 6_000_000L, target, now)
        )
        assertEquals(
            33_149L,
            GoalMath.neededPerDayMinor(0L, 6_000_000L, target, now)
        )
        // No target date or already due: nothing scheduled.
        assertNull(GoalMath.neededPerMonthMinor(0L, 6_000_000L, null, now))
        assertNull(GoalMath.neededPerDayMinor(0L, 6_000_000L, now, now))
        // Achieved: zero needed.
        assertEquals(0L, GoalMath.neededPerMonthMinor(6_000_000L, 6_000_000L, target, now))
    }

    @Test
    fun goalDistributeSplitsByRemainingAndSumsExactly() {
        val parts = GoalMath.distribute(100_000L, listOf(300_000L, 100_000L))
        assertEquals(100_000L, parts.sum())
        assertEquals(75_000L, parts[0])
        assertEquals(25_000L, parts[1])
        // All achieved: equal split, remainder to the first goal.
        val equal = GoalMath.distribute(100_001L, listOf(0L, 0L))
        assertEquals(100_001L, equal.sum())
        assertEquals(50_001L, equal[0])
        assertTrue(GoalMath.distribute(100L, emptyList()).isEmpty())
    }

    // ---- Bills ----------------------------------------------------------

    @Test
    fun billMonthlyAnchorClampsAndReturns() {
        val first = millis(2026, 1, 31)
        assertEquals(
            millis(2026, 2, 28),
            BillSchedule.occurrenceAt(first, BillFrequency.MONTHLY, null, 1, dhaka)
        )
        assertEquals(
            millis(2026, 3, 31),
            BillSchedule.occurrenceAt(first, BillFrequency.MONTHLY, null, 2, dhaka)
        )
        assertEquals(
            millis(2026, 4, 30),
            BillSchedule.occurrenceAt(first, BillFrequency.MONTHLY, null, 3, dhaka)
        )
        // Leap year February.
        assertEquals(
            millis(2028, 2, 29),
            BillSchedule.occurrenceAt(millis(2028, 1, 31), BillFrequency.MONTHLY, null, 1, dhaka)
        )
    }

    @Test
    fun billOtherFrequencies() {
        val first = millis(2026, 1, 5)
        assertEquals(
            millis(2026, 1, 12),
            BillSchedule.occurrenceAt(first, BillFrequency.WEEKLY, null, 1, dhaka)
        )
        assertEquals(
            millis(2026, 4, 5),
            BillSchedule.occurrenceAt(first, BillFrequency.QUARTERLY, null, 1, dhaka)
        )
        assertEquals(
            millis(2027, 1, 5),
            BillSchedule.occurrenceAt(first, BillFrequency.YEARLY, null, 1, dhaka)
        )
        assertEquals(
            millis(2026, 1, 25),
            BillSchedule.occurrenceAt(first, BillFrequency.CUSTOM, 10, 2, dhaka)
        )
    }

    @Test
    fun billNextDueAndOccurrencesBetween() {
        val first = millis(2026, 1, 31)
        assertEquals(
            millis(2026, 2, 28),
            BillSchedule.nextDueAfter(
                first, BillFrequency.MONTHLY, null, millis(2026, 2, 1), dhaka
            )
        )
        // Strictly after: the same instant rolls to the next occurrence.
        assertEquals(
            millis(2026, 3, 31),
            BillSchedule.nextDueAfter(
                first, BillFrequency.MONTHLY, null, millis(2026, 2, 28), dhaka
            )
        )
        val inWindow = BillSchedule.occurrencesBetween(
            first, BillFrequency.MONTHLY, null,
            millis(2026, 1, 1), millis(2026, 4, 30), dhaka
        )
        assertEquals(
            listOf(
                millis(2026, 1, 31),
                millis(2026, 2, 28),
                millis(2026, 3, 31),
                millis(2026, 4, 30)
            ),
            inWindow
        )
    }

    @Test
    fun billStatusDerivation() {
        val now = millis(2026, 6, 15, 12)
        assertEquals(
            BillStatus.UPCOMING,
            BillSchedule.status("UPCOMING", millis(2026, 6, 16), now, dhaka)
        )
        assertEquals(
            BillStatus.DUE,
            BillSchedule.status("UPCOMING", millis(2026, 6, 15, 23), now, dhaka)
        )
        assertEquals(
            BillStatus.OVERDUE,
            BillSchedule.status("UPCOMING", millis(2026, 6, 14), now, dhaka)
        )
        // Stored terminal states win over the calendar.
        assertEquals(
            BillStatus.PAID,
            BillSchedule.status("PAID", millis(2026, 6, 14), now, dhaka)
        )
        assertEquals(
            BillStatus.SKIPPED,
            BillSchedule.status("SKIPPED", millis(2026, 6, 15), now, dhaka)
        )
        assertEquals(3, BillSchedule.daysUntilDue(millis(2026, 6, 18), now, dhaka))
        assertEquals(-2, BillSchedule.daysUntilDue(millis(2026, 6, 13), now, dhaka))
    }

    // ---- Reminders -------------------------------------------------------

    @Test
    fun dailyReminderRollsToTomorrowAfterTime() {
        assertEquals(
            millis(2026, 6, 15, 21),
            ReminderMath.nextDailyReminder(millis(2026, 6, 15, 20), 21, 0, dhaka)
        )
        assertEquals(
            millis(2026, 6, 16, 21),
            ReminderMath.nextDailyReminder(millis(2026, 6, 15, 21, 30), 21, 0, dhaka)
        )
    }

    @Test
    fun reminderOffsetsDropPastTimes() {
        val due = millis(2026, 6, 20)
        val now = millis(2026, 6, 19, 10)
        val times = ReminderMath.reminderTimes(due, listOf(3, 1, 0), 9, 0, now, dhaka)
        // 3-days-before and 1-day-before 09:00 are past; due-day 09:00 remains.
        assertEquals(1, times.size)
        assertEquals(millis(2026, 6, 20, 9), times.first())
        assertEquals(9 to 0, ReminderMath.parseTime("09:00"))
        assertEquals(9 to 0, ReminderMath.parseTime("nonsense"))
        assertEquals(21 to 30, ReminderMath.parseTime("21:30"))
    }
}
