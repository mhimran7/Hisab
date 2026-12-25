package com.hisabnest.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** M10 math: consumables, investments, shopping, invoices, barcodes. */
class LifeMathTest {

    // ---- ScaledDecimal ----

    @Test
    fun scaledDecimalParsesAndFormats() {
        assertEquals(
            2500L,
            ScaledDecimal.parse("2.5", ScaledDecimal.MILLI_DIGITS)
        )
        assertEquals(
            1200000L,
            ScaledDecimal.parse("1,200", ScaledDecimal.MILLI_DIGITS)
        )
        // Bangla digits: ২.৫ = 2.5
        assertEquals(
            2500L,
            ScaledDecimal.parse("২.৫", ScaledDecimal.MILLI_DIGITS)
        )
        assertEquals(
            1000L,
            ScaledDecimal.parse("0.001", ScaledDecimal.MICRO_DIGITS)
        )
        // Rounds half-up beyond the scale.
        assertEquals(
            1235L,
            ScaledDecimal.parse("1.2345", ScaledDecimal.MILLI_DIGITS)
        )
        assertNull(ScaledDecimal.parse("abc", ScaledDecimal.MILLI_DIGITS))
        assertNull(ScaledDecimal.parse("1.2.3", ScaledDecimal.MILLI_DIGITS))
        assertNull(ScaledDecimal.parse("", ScaledDecimal.MILLI_DIGITS))
        assertEquals(
            "2.5",
            ScaledDecimal.format(2500L, ScaledDecimal.MILLI_DIGITS)
        )
        assertEquals(
            "1",
            ScaledDecimal.format(1000L, ScaledDecimal.MILLI_DIGITS)
        )
        assertEquals(
            "0.001",
            ScaledDecimal.format(1000L, ScaledDecimal.MICRO_DIGITS)
        )
    }

    @Test
    fun scaledDecimalAmountRoundsHalfUpOnce() {
        // 2.5 L x 121.00 = 302.50 -> 30250 minor.
        assertEquals(30250L, ConsumableMath.logTotalMinor(2500L, 12100L))
        // 0.5 x 0.01 = 0.005 -> rounds half-up to 1 minor.
        assertEquals(1L, ScaledDecimal.amountMinor(500L, 3, 1L))
        // 0.4 x 0.01 = 0.004 -> 0 minor.
        assertEquals(0L, ScaledDecimal.amountMinor(400L, 3, 1L))
    }

    // ---- Consumables ----

    @Test
    fun consumableLimitsAndStreak() {
        assertEquals(50.0, ConsumableMath.limitPercent(5000L, 10000L)!!, 0.001)
        assertNull(ConsumableMath.limitPercent(5000L, null))
        assertNull(ConsumableMath.limitPercent(5000L, 0L))
        assertTrue(ConsumableMath.isOverLimit(10001L, 10000L))
        assertFalse(ConsumableMath.isOverLimit(10000L, 10000L))
        assertFalse(ConsumableMath.isOverLimit(99999L, null))
        assertTrue(ConsumableMath.isNearLimit(8000L, 10000L))
        assertTrue(ConsumableMath.isNearLimit(10000L, 10000L))
        assertFalse(ConsumableMath.isNearLimit(7999L, 10000L))
        assertFalse(ConsumableMath.isNearLimit(10001L, 10000L))
        assertEquals(0L, ConsumableMath.daysSinceLast(20000L, 20000L))
        assertEquals(1L, ConsumableMath.daysSinceLast(19999L, 20000L))
        assertEquals(30L, ConsumableMath.daysSinceLast(19970L, 20000L))
        assertNull(ConsumableMath.daysSinceLast(null, 20000L))
    }

    // ---- Investments ----

    @Test
    fun investmentHoldingFigures() {
        // 10.5 shares, avg cost 200.00, last price 250.00.
        val figures = InvestmentMath.holdingFigures(
            quantityMicro = 10_500_000L,
            avgCostMinor = 20000L,
            lastPriceMinor = 25000L
        )
        assertEquals(210000L, figures.costMinor)
        assertEquals(262500L, figures.valueMinor)
        assertEquals(52500L, figures.profitMinor)
        assertEquals(25.0, figures.profitPercent!!, 0.001)

        // No price update yet: value falls back to cost, profit zero.
        val flat = InvestmentMath.holdingFigures(10_500_000L, 20000L, null)
        assertEquals(210000L, flat.valueMinor)
        assertEquals(0L, flat.profitMinor)

        // 0.001 BTC at 9,000,000.00 = 9,000.00.
        assertEquals(
            900000L,
            InvestmentMath.holdingValueMinor(1000L, 900_000_000L)
        )

        // Zero cost: percent is null, not infinity.
        val free = InvestmentMath.holdingFigures(1_000_000L, 0L, 5000L)
        assertEquals(5000L, free.valueMinor)
        assertNull(free.profitPercent)
    }

    @Test
    fun investmentAccountAndAllocation() {
        val account = InvestmentMath.accountFigures(
            holdings = listOf(
                InvestmentMath.holdingFigures(10_500_000L, 20000L, 25000L),
                InvestmentMath.holdingFigures(1_000_000L, 10000L, 9000L)
            ),
            cashMinor = 50000L
        )
        assertEquals(271500L, account.holdingsValueMinor)
        assertEquals(220000L, account.costMinor)
        assertEquals(321500L, account.totalValueMinor)
        assertEquals(51500L, account.profitMinor)

        val allocation = InvestmentMath.allocationPermille(
            listOf(262500L, 9000L, 50000L)
        )
        assertEquals(3, allocation.size)
        assertTrue(allocation.sum() in 999..1001)
        assertEquals(
            listOf(0, 0),
            InvestmentMath.allocationPermille(listOf(0L, 0L))
        )
        assertEquals(
            listOf(1000),
            InvestmentMath.allocationPermille(listOf(12345L))
        )
    }

    // ---- Shopping ----

    @Test
    fun shoppingTotals() {
        // 2 x 500.00 checked, 1.5 x 200.00 unchecked.
        val totals = ShoppingMath.totals(
            listOf(
                Triple(2000L, 50000L, true),
                Triple(1500L, 20000L, false)
            )
        )
        assertEquals(130000L, totals.allMinor)
        assertEquals(100000L, totals.checkedMinor)
        assertEquals(30000L, totals.uncheckedMinor)
        assertEquals(1, totals.checkedCount)
        assertEquals(2, totals.totalCount)
        assertEquals(0L, ShoppingMath.totals(emptyList()).allMinor)
    }

    // ---- Invoices ----

    @Test
    fun invoiceTotalsWithTaxAndDiscount() {
        // Lines: 2 x 500.00 + 1.5 x 200.00 = 1300.00 subtotal.
        // Discount 100.00, tax 15% on 1200.00 = 180.00, total 1380.00.
        val totals = InvoiceMath.totals(
            lines = listOf(2000L to 50000L, 1500L to 20000L),
            taxPercentX100 = 1500,
            discountMinor = 10000L,
            paidMinor = 38000L
        )
        assertEquals(130000L, totals.subtotalMinor)
        assertEquals(10000L, totals.discountMinor)
        assertEquals(120000L, totals.taxableMinor)
        assertEquals(18000L, totals.taxMinor)
        assertEquals(138000L, totals.totalMinor)
        assertEquals(100000L, totals.balanceMinor)
    }

    @Test
    fun invoiceDiscountClampedAndNoTax() {
        val totals = InvoiceMath.totals(
            lines = listOf(1000L to 10000L),
            taxPercentX100 = 0,
            discountMinor = 999999L,
            paidMinor = 0L
        )
        assertEquals(10000L, totals.discountMinor)
        assertEquals(0L, totals.taxMinor)
        assertEquals(0L, totals.totalMinor)
        assertEquals(0L, totals.balanceMinor)
    }

    @Test
    fun invoiceDisplayStatus() {
        val now = 1_000_000L
        assertEquals(
            "DRAFT",
            InvoiceMath.displayStatus("DRAFT", 10000L, 0L, now + 1000, now)
        )
        assertEquals(
            "SENT",
            InvoiceMath.displayStatus("SENT", 10000L, 0L, now + 1000, now)
        )
        assertEquals(
            "OVERDUE",
            InvoiceMath.displayStatus("SENT", 10000L, 0L, now - 1000, now)
        )
        assertEquals(
            "PARTIAL",
            InvoiceMath.displayStatus("SENT", 10000L, 4000L, now - 1000, now)
        )
        assertEquals(
            "PAID",
            InvoiceMath.displayStatus("SENT", 10000L, 10000L, now - 1000, now)
        )
        assertEquals(
            "CANCELLED",
            InvoiceMath.displayStatus("CANCELLED", 10000L, 10000L, null, now)
        )
    }

    // ---- Barcodes ----

    @Test
    fun code128SubsetCAndB() {
        // Even digit count packs into subset C; checksum verified by
        // Python mirror during M10 development.
        assertEquals(
            listOf(105, 12, 34, 56, 44, 106),
            BarcodeMath.code128Symbols("123456")
        )
        assertEquals(
            listOf(104, 33, 34, 35, 1, 106),
            BarcodeMath.code128Symbols("ABC")
        )
        assertNull(BarcodeMath.code128Symbols(""))
        assertNull(BarcodeMath.code128Symbols("ক123"))
        // 6 symbols: 5 x 11 modules + 13 stop = 68.
        assertEquals(68, BarcodeMath.code128Modules("123456")!!.length)
        assertTrue(
            BarcodeMath.code128Modules("123456")!!.startsWith("11010011100")
        )
    }

    @Test
    fun ean13ChecksumAndModules() {
        assertEquals(7, BarcodeMath.ean13CheckDigit("590123412345"))
        assertEquals(1, BarcodeMath.ean13CheckDigit("400638133393"))
        assertTrue(BarcodeMath.isValidEan13("5901234123457"))
        assertFalse(BarcodeMath.isValidEan13("5901234123458"))
        assertEquals(
            "5901234123457",
            BarcodeMath.normalizeEan13("590123412345")
        )
        assertEquals(
            "5901234123457",
            BarcodeMath.normalizeEan13("5901234123457")
        )
        assertNull(BarcodeMath.normalizeEan13("5901234123458"))
        assertNull(BarcodeMath.normalizeEan13("12345"))
        val modules = BarcodeMath.ean13Modules("5901234123457")!!
        assertEquals(95, modules.length)
        assertTrue(modules.startsWith("101"))
        assertTrue(modules.endsWith("101"))
        assertEquals("01010", modules.substring(45, 50))
        assertNull(BarcodeMath.ean13Modules("5901234123458"))
    }
}
