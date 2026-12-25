package com.hisabnest.app.core

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyTest {

    @Test
    fun `formats BDT with symbol and paisa`() {
        assertEquals("৳92,430.00", Money(9_243_000, "BDT").format())
        assertEquals("৳1,850.50", Money(185_050, "BDT").format())
    }

    @Test
    fun `formats USD`() {
        assertEquals("$1,234.56", Money(123_456, "USD").format())
    }

    @Test
    fun `formats JPY with no minor units`() {
        assertEquals("¥12,345", Money(12_345, "JPY").format())
    }

    @Test
    fun `formats KWD with three minor units`() {
        assertEquals("د.ك 12.345", Money(12_345, "KWD").format())
    }

    @Test
    fun `south asian grouping`() {
        assertEquals(
            "৳2,00,000",
            Money(20_000_000, "BDT").format(
                fractionDigits = 0,
                southAsianGrouping = true
            )
        )
        assertEquals(
            "৳12,34,567",
            Money(123_456_700, "BDT").format(
                fractionDigits = 0,
                southAsianGrouping = true
            )
        )
    }

    @Test
    fun `negative amounts keep the sign before the symbol`() {
        assertEquals("-৳500.00", Money(-50_000, "BDT").format())
    }

    @Test
    fun `fromMajor rounds half up to the minor unit`() {
        assertEquals(10_001L, Money.fromMajor(BigDecimal("100.005"), "BDT").minor)
        assertEquals(10_000L, Money.fromMajor(BigDecimal("100.004"), "BDT").minor)
        assertEquals(101L, Money.fromMajor(BigDecimal("100.5"), "JPY").minor)
    }

    @Test
    fun `parse accepts calculator expressions`() {
        assertEquals(190_000L, Money.parse("1200+350*2", "BDT").minor)
        assertEquals(185_050L, Money.parse("1850.50", "BDT").minor)
    }

    @Test
    fun `addition and subtraction stay in minor units`() {
        val total = Money(150_050, "BDT") + Money(49_950, "BDT")
        assertEquals(200_000L, total.minor)
        assertEquals(100_100L, (total - Money(99_900, "BDT")).minor)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `mixing currencies is rejected`() {
        Money(100, "BDT") + Money(100, "USD")
    }

    @Test
    fun `currency table has at least forty currencies with BDT default`() {
        assertTrue(Currencies.all.size >= 40)
        assertEquals("BDT", Currencies.BDT.code)
        assertEquals(2, Currencies.BDT.minorUnits)
        assertEquals(0, Currencies.of("JPY").minorUnits)
        assertEquals(3, Currencies.of("KWD").minorUnits)
    }
}
