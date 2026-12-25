package com.hisabnest.app.domain

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarrantyMathTest {

    private val dhaka: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    private fun millis(
        year: Int, month: Int, day: Int, hour: Int = 10
    ): Long {
        val cal = Calendar.getInstance(dhaka)
        cal.clear()
        cal.set(year, month - 1, day, hour, 0, 0)
        return cal.timeInMillis
    }

    @Test
    fun expiryAddsWholeMonths() {
        val purchase = millis(2026, 1, 15)
        val expiry = WarrantyMath.expiryDate(purchase, 12, dhaka)
        assertEquals(millis(2027, 1, 15), expiry)
        assertEquals(
            millis(2026, 7, 15),
            WarrantyMath.expiryDate(purchase, 6, dhaka)
        )
        assertEquals(
            millis(2029, 1, 15),
            WarrantyMath.expiryDate(purchase, 36, dhaka)
        )
    }

    @Test
    fun expiryClampsMonthEnd() {
        // 31 Jan + 1 month clamps to 28 Feb (2026 is not a leap year).
        val expiry = WarrantyMath.expiryDate(millis(2026, 1, 31), 1, dhaka)
        assertEquals(millis(2026, 2, 28), expiry)
        // Leap day purchase + 12 months clamps to 28 Feb next year.
        val leap = WarrantyMath.expiryDate(millis(2028, 2, 29), 12, dhaka)
        assertEquals(millis(2029, 2, 28), leap)
    }

    @Test
    fun daysLeftCountsCalendarDaysNotHours() {
        val expiry = millis(2027, 1, 15, hour = 9)
        // Late evening the day before is still exactly 1 day left.
        assertEquals(
            1L,
            WarrantyMath.daysLeft(expiry, millis(2027, 1, 14, hour = 23), dhaka)
        )
        // Any time on the expiry day is 0 (expires today).
        assertEquals(
            0L,
            WarrantyMath.daysLeft(expiry, millis(2027, 1, 15, hour = 23), dhaka)
        )
        assertEquals(
            -1L,
            WarrantyMath.daysLeft(expiry, millis(2027, 1, 16, hour = 1), dhaka)
        )
        assertEquals(
            30L,
            WarrantyMath.daysLeft(expiry, millis(2026, 12, 16), dhaka)
        )
    }

    @Test
    fun statusBoundaries() {
        val expiry = millis(2027, 1, 15)
        assertEquals(
            WarrantyStatus.ACTIVE,
            WarrantyMath.status(expiry, millis(2026, 12, 15), dhaka)
        )
        // Exactly 30 days left is already "expiring soon".
        assertEquals(
            WarrantyStatus.EXPIRING_SOON,
            WarrantyMath.status(expiry, millis(2026, 12, 16), dhaka)
        )
        assertEquals(
            WarrantyStatus.EXPIRING_SOON,
            WarrantyMath.status(expiry, millis(2027, 1, 15), dhaka)
        )
        assertEquals(
            WarrantyStatus.EXPIRED,
            WarrantyMath.status(expiry, millis(2027, 1, 16), dhaka)
        )
    }

    @Test
    fun reminderOffsetsAreThirtySevenZero() {
        assertEquals(listOf(30, 7, 0), WarrantyMath.REMINDER_OFFSETS_DAYS)
    }

    @Test
    fun reminderOffsetsParseValidateAndFallBack() {
        assertEquals(
            listOf(90, 30, 7, 0),
            WarrantyMath.parseReminderOffsets("7,90,30,7,0,45,-1")
        )
        assertEquals(
            listOf(30, 7, 0), WarrantyMath.parseReminderOffsets(null)
        )
        assertEquals(
            listOf(30, 7, 0), WarrantyMath.parseReminderOffsets("junk")
        )
        assertEquals(
            "60,14,1",
            WarrantyMath.formatReminderOffsets(listOf(1, 60, 14, 60, 99))
        )
    }

    @Test
    fun receiptDateNormalizesToLocalNoon() {
        // AI parser date: UTC midnight for 2026-01-15.
        // Dhaka is UTC+6, so UTC midnight is 06:00 in Dhaka.
        val utcMidnight = millis(2026, 1, 15, hour = 6)
        assertEquals(
            millis(2026, 1, 15, hour = 12),
            WarrantyMath.normalizeReceiptDate(utcMidnight, dhaka)
        )
        val newYork = TimeZone.getTimeZone("America/New_York")
        val normalized =
            WarrantyMath.normalizeReceiptDate(utcMidnight, newYork)
        val cal = Calendar.getInstance(newYork)
        cal.timeInMillis = normalized
        assertEquals(15, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(12, cal.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun suggestionPicksMainItemAndLinePrice() {
        val suggestion = WarrantyMath.suggestionFromReceipt(
            merchant = " Star Tech ",
            dateMillis = null,
            currency = "bdt",
            totalMinor = 5_500_000L,
            items = listOf(
                WarrantyMath.ReceiptLine("Mouse pad", 50_000L),
                WarrantyMath.ReceiptLine("Laptop", 5_400_000L)
            ),
            timeZone = dhaka
        )
        assertEquals("Laptop", suggestion.productName)
        assertEquals("Star Tech", suggestion.shopName)
        assertEquals(5_400_000L, suggestion.priceMinor)
        assertEquals("BDT", suggestion.currency)
        val single = WarrantyMath.suggestionFromReceipt(
            merchant = null, dateMillis = null, currency = null,
            totalMinor = 100_000L,
            items = listOf(WarrantyMath.ReceiptLine("Phone", null)),
            timeZone = dhaka
        )
        assertEquals("Phone", single.productName)
        assertEquals(100_000L, single.priceMinor)
    }

    @Test
    fun duplicateDetectionNeedsTwoSignals() {
        val day = millis(2026, 1, 15)
        assertTrue(
            WarrantyMath.isLikelyDuplicate(
                "Laptop", "SN-123", "Shop A", day,
                "laptop", "sn123", "Other", millis(2026, 2, 1), dhaka
            )
        )
        assertTrue(
            WarrantyMath.isLikelyDuplicate(
                "Laptop", "", "Shop A", day,
                "Laptop", "", "shop a", millis(2026, 1, 15, hour = 22),
                dhaka
            )
        )
        // Same product alone is not a duplicate.
        assertFalse(
            WarrantyMath.isLikelyDuplicate(
                "Laptop", "", "Shop A", day,
                "Laptop", "", "Shop B", millis(2026, 3, 1), dhaka
            )
        )
        // Blank serials never match each other.
        assertFalse(
            WarrantyMath.isLikelyDuplicate(
                "Laptop", "", "Shop A", day,
                "Phone", "", "Shop B", day, dhaka
            )
        )
    }

    @Test
    fun recordSuggestionScoresAmountDateShop() {
        val purchase = millis(2026, 1, 15)
        val matches = WarrantyMath.suggestRecords(
            priceMinor = 5_400_000L,
            currency = "BDT",
            purchaseDate = purchase,
            shopName = "Star Tech",
            productName = "Laptop",
            records = listOf(
                WarrantyMath.RecordMatchInput(
                    "exact", 5_400_000L, "BDT", purchase,
                    "Laptop from Star Tech"
                ),
                WarrantyMath.RecordMatchInput(
                    "unrelated", 10_000L, "BDT", millis(2025, 1, 1),
                    "Bazar"
                ),
                WarrantyMath.RecordMatchInput(
                    "amountOnly", 5_400_000L, "BDT",
                    millis(2025, 6, 1), "Something"
                )
            ),
            timeZone = dhaka
        )
        assertEquals(listOf("exact", "amountOnly"), matches.map {
            it.recordId
        })
        assertTrue(matches.first().amountMatch)
        assertTrue(matches.first().dateMatch)
        assertTrue(matches.first().shopMatch)
    }

    @Test
    fun summaryTotalsProtectedValuePerCurrency() {
        val now = millis(2026, 12, 21)
        val summary = WarrantyMath.summarize(
            listOf(
                WarrantyMath.SummaryInput(
                    millis(2027, 12, 21), 5_400_000L, "BDT"
                ),
                WarrantyMath.SummaryInput(
                    millis(2027, 1, 10), 100_000L, "BDT"
                ),
                WarrantyMath.SummaryInput(
                    millis(2026, 1, 1), 999_000L, "BDT"
                ),
                WarrantyMath.SummaryInput(
                    millis(2028, 1, 1), 50_000L, "USD"
                ),
                WarrantyMath.SummaryInput(
                    millis(2028, 1, 1), null, "BDT"
                )
            ),
            now,
            dhaka
        )
        assertEquals(4, summary.activeCount)
        assertEquals(1, summary.expiringSoonCount)
        assertEquals(1, summary.expiredCount)
        assertEquals(5_500_000L, summary.protectedByCurrency["BDT"])
        assertEquals(50_000L, summary.protectedByCurrency["USD"])
        assertEquals(100_000L, summary.expiringByCurrency["BDT"])
    }

    @Test
    fun remainingPercentForDashboardBar() {
        val purchase = millis(2026, 1, 1)
        val expiry = millis(2027, 1, 1) // 365 days
        assertEquals(
            100.0,
            WarrantyMath.remainingPercent(purchase, expiry, purchase, dhaka),
            0.001
        )
        // 2026-07-03 is 183 days in, 182 left.
        assertEquals(
            182.0 / 365.0 * 100.0,
            WarrantyMath.remainingPercent(
                purchase, expiry, millis(2026, 7, 3), dhaka
            ),
            0.001
        )
        assertEquals(
            0.0,
            WarrantyMath.remainingPercent(purchase, expiry, expiry, dhaka),
            0.001
        )
        assertEquals(
            0.0,
            WarrantyMath.remainingPercent(
                purchase, expiry, millis(2027, 6, 1), dhaka
            ),
            0.001
        )
        // Zero-length warranty never divides by zero.
        assertEquals(
            0.0,
            WarrantyMath.remainingPercent(purchase, purchase, purchase, dhaka),
            0.001
        )
    }
}
