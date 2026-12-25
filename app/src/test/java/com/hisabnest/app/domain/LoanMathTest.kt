package com.hisabnest.app.domain

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Loan/EMI/card math (kit 3.7/3.8). Expected values were cross-checked
 * with an independent Python mirror before being written here.
 * Example: 100,000.00 BDT = 10,000,000 minor at 12% for 12 months.
 */
class LoanMathTest {

    @Test
    fun `flat schedule sums and remainder in last installment`() {
        val schedule = LoanMath.schedule(
            principalMinor = 10_000_000,
            annualRatePercentX100 = 1200,
            months = 12,
            interestType = InterestType.FLAT
        )
        assertEquals(1_200_000L, schedule.totalInterestMinor)
        assertEquals(933_333L, schedule.monthlyEmiMinor)
        assertEquals(933_333L, schedule.installments.first().totalMinor)
        assertEquals(933_337L, schedule.installments.last().totalMinor)
        assertEquals(833_337L, schedule.installments.last().principalMinor)
        assertEquals(
            10_000_000L,
            schedule.installments.sumOf { it.principalMinor }
        )
        assertEquals(
            1_200_000L,
            schedule.installments.sumOf { it.interestMinor }
        )
        assertEquals(11_200_000L, schedule.totalPayableMinor)
        assertEquals(0L, schedule.installments.last().outstandingAfterMinor)
    }

    @Test
    fun `reducing schedule matches kit formula example`() {
        val schedule = LoanMath.schedule(
            principalMinor = 10_000_000,
            annualRatePercentX100 = 1200,
            months = 12,
            interestType = InterestType.REDUCING
        )
        assertEquals(888_488L, schedule.monthlyEmiMinor)
        assertEquals(661_853L, schedule.totalInterestMinor)
        assertEquals(10_661_853L, schedule.totalPayableMinor)
        val first = schedule.installments.first()
        assertEquals(100_000L, first.interestMinor)
        assertEquals(788_488L, first.principalMinor)
        val last = schedule.installments.last()
        assertEquals(879_688L, last.principalMinor)
        assertEquals(8_797L, last.interestMinor)
        assertEquals(888_485L, last.totalMinor)
        assertEquals(
            10_000_000L,
            schedule.installments.sumOf { it.principalMinor }
        )
        assertEquals(0L, last.outstandingAfterMinor)
    }

    @Test
    fun `reducing with zero rate splits principal evenly`() {
        val schedule = LoanMath.schedule(
            principalMinor = 1_000_001,
            annualRatePercentX100 = 0,
            months = 3,
            interestType = InterestType.REDUCING
        )
        assertEquals(0L, schedule.totalInterestMinor)
        assertEquals(
            listOf(333_333L, 333_333L, 333_335L),
            schedule.installments.map { it.principalMinor }
        )
    }

    @Test
    fun `no interest schedule has zero interest`() {
        val schedule = LoanMath.schedule(
            principalMinor = 1_000_001,
            annualRatePercentX100 = 1200,
            months = 3,
            interestType = InterestType.NONE
        )
        assertEquals(0L, schedule.totalInterestMinor)
        assertEquals(1_000_001L, schedule.totalPayableMinor)
    }

    @Test
    fun `fee in first bill is added once to first installment`() {
        val withFee = LoanMath.schedule(
            principalMinor = 10_000_000,
            annualRatePercentX100 = 1200,
            months = 12,
            interestType = InterestType.REDUCING,
            processingFeeMinor = 50_000,
            feeInFirstBill = true
        )
        assertEquals(50_000L, withFee.installments.first().feeMinor)
        assertTrue(withFee.installments.drop(1).all { it.feeMinor == 0L })
        assertEquals(888_488L, withFee.monthlyEmiMinor)
        assertEquals(10_711_853L, withFee.totalPayableMinor)

        val upfront = LoanMath.schedule(
            principalMinor = 10_000_000,
            annualRatePercentX100 = 1200,
            months = 12,
            interestType = InterestType.REDUCING,
            processingFeeMinor = 50_000,
            feeInFirstBill = false
        )
        assertTrue(upfront.installments.all { it.feeMinor == 0L })
        assertEquals(10_661_853L, upfront.totalPayableMinor)
    }

    @Test
    fun `allocation is interest then principal then fee`() {
        val allocation = LoanMath.allocate(
            amountMinor = 150_000,
            principalRemainingMinor = 1_000_000,
            interestDueMinor = 100_000,
            feeDueMinor = 20_000,
            interestRemainingMinor = 300_000
        )
        assertEquals(100_000L, allocation!!.interestMinor)
        assertEquals(50_000L, allocation.principalMinor)
        assertEquals(0L, allocation.feeMinor)
    }

    @Test
    fun `allocation extra prepays remaining interest after principal and fee`() {
        val allocation = LoanMath.allocate(
            amountMinor = 1_250_000,
            principalRemainingMinor = 1_000_000,
            interestDueMinor = 100_000,
            feeDueMinor = 20_000,
            interestRemainingMinor = 300_000
        )
        assertEquals(230_000L, allocation!!.interestMinor)
        assertEquals(1_000_000L, allocation.principalMinor)
        assertEquals(20_000L, allocation.feeMinor)
        assertEquals(1_250_000L, allocation.totalMinor)
    }

    @Test
    fun `overpayment beyond remaining balance is blocked`() {
        assertNull(
            LoanMath.allocate(
                amountMinor = 1_320_001,
                principalRemainingMinor = 1_000_000,
                interestDueMinor = 100_000,
                feeDueMinor = 20_000,
                interestRemainingMinor = 300_000
            )
        )
        assertNull(
            LoanMath.allocate(
                amountMinor = 0,
                principalRemainingMinor = 1_000_000,
                interestDueMinor = 0,
                feeDueMinor = 0,
                interestRemainingMinor = 0
            )
        )
    }

    @Test
    fun `early settlement reducing prorates interest and adds percent fee`() {
        val quote = LoanMath.earlySettlement(
            remainingPrincipalMinor = 5_000_000,
            annualRatePercentX100 = 1200,
            interestType = InterestType.REDUCING,
            daysSinceLastInstallment = 15,
            remainingScheduledInterestMinor = 200_000,
            rebateUnearnedFlatInterest = false,
            feeFixedMinor = 0,
            feePercentX100 = 100
        )
        assertEquals(25_000L, quote.interestMinor)
        assertEquals(50_000L, quote.feeMinor)
        assertEquals(5_075_000L, quote.totalMinor)
    }

    @Test
    fun `early settlement flat without rebate keeps remaining interest`() {
        val noRebate = LoanMath.earlySettlement(
            remainingPrincipalMinor = 5_000_000,
            annualRatePercentX100 = 1200,
            interestType = InterestType.FLAT,
            daysSinceLastInstallment = 15,
            remainingScheduledInterestMinor = 200_000,
            rebateUnearnedFlatInterest = false,
            feeFixedMinor = 10_000,
            feePercentX100 = 0
        )
        assertEquals(200_000L, noRebate.interestMinor)
        assertEquals(5_210_000L, noRebate.totalMinor)

        val rebate = LoanMath.earlySettlement(
            remainingPrincipalMinor = 5_000_000,
            annualRatePercentX100 = 1200,
            interestType = InterestType.FLAT,
            daysSinceLastInstallment = 15,
            remainingScheduledInterestMinor = 200_000,
            rebateUnearnedFlatInterest = true,
            feeFixedMinor = 10_000,
            feePercentX100 = 0
        )
        assertEquals(25_000L, rebate.interestMinor)
        assertEquals(5_035_000L, rebate.totalMinor)
    }

    @Test
    fun `minimum due percent floor and cap`() {
        // 5% of 21,500.00 = 1,075.00, above the 500.00 floor.
        assertEquals(
            107_500L,
            CardMath.minDueMinor(2_150_000, 500, 50_000)
        )
        // 5% of 5,000.00 = 250.00, floor wins.
        assertEquals(
            50_000L,
            CardMath.minDueMinor(500_000, 500, 50_000)
        )
        // Floor above statement: capped at statement.
        assertEquals(
            30_000L,
            CardMath.minDueMinor(30_000, 500, 50_000)
        )
        assertEquals(0L, CardMath.minDueMinor(0, 500, 50_000))
    }

    @Test
    fun `utilization and available credit`() {
        assertEquals(85.0, CardMath.utilizationPercent(850_000, 1_000_000), 0.001)
        assertEquals(150_000L, CardMath.availableCreditMinor(850_000, 1_000_000))
        assertEquals(0L, CardMath.availableCreditMinor(1_200_000, 1_000_000))
        assertEquals(0.0, CardMath.utilizationPercent(100, 0), 0.001)
    }

    @Test
    fun `installment due clamps month end anchor`() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val start = Calendar.getInstance(tz).apply {
            clear()
            set(2026, Calendar.JANUARY, 31, 9, 0, 0)
        }.timeInMillis
        val firstDue = LoanMath.installmentDue(start, 0, tz)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = firstDue }
        assertEquals(Calendar.FEBRUARY, cal.get(Calendar.MONTH))
        assertEquals(28, cal.get(Calendar.DAY_OF_MONTH))
        val secondDue = LoanMath.installmentDue(start, 1, tz)
        cal.timeInMillis = secondDue
        assertEquals(Calendar.MARCH, cal.get(Calendar.MONTH))
        assertEquals(31, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun `card next and last day of month clamp`() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val feb10 = Calendar.getInstance(tz).apply {
            clear()
            set(2026, Calendar.FEBRUARY, 10, 9, 0, 0)
        }.timeInMillis
        val nextDue = CardMath.nextDayOfMonth(31, feb10, tz)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nextDue }
        assertEquals(Calendar.FEBRUARY, cal.get(Calendar.MONTH))
        assertEquals(28, cal.get(Calendar.DAY_OF_MONTH))

        val lastBilling = CardMath.lastDayOfMonth(31, feb10, tz)
        cal.timeInMillis = lastBilling
        assertEquals(Calendar.JANUARY, cal.get(Calendar.MONTH))
        assertEquals(31, cal.get(Calendar.DAY_OF_MONTH))
    }
}
