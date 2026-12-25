package com.hisabnest.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {

    @Test
    fun pinHashVerifiesOnlyTheRightPin() {
        val record = PinHasher.createRecord("1234")
        assertTrue(PinHasher.verify("1234", record))
        assertFalse(PinHasher.verify("1235", record))
        assertFalse(PinHasher.verify("123", record))
        assertFalse(PinHasher.verify("", record))
        assertFalse(PinHasher.verify("1234", null))
        assertFalse(PinHasher.verify("1234", "not-a-record"))
        // The plain PIN never appears in the stored record.
        assertFalse(record.contains("1234"))
    }

    @Test
    fun pinHashUsesARandomSaltEachTime() {
        assertNotEquals(
            PinHasher.createRecord("246810"),
            PinHasher.createRecord("246810")
        )
        assertTrue(PinHasher.verify("246810", PinHasher.createRecord("246810")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun pinMustBeFourOrSixDigits() {
        PinHasher.createRecord("12345")
    }

    @Test
    fun lockoutScheduleDoublesAndCaps() {
        assertEquals(0L, LockoutPolicy.lockoutMillis(0))
        assertEquals(0L, LockoutPolicy.lockoutMillis(4))
        assertEquals(30_000L, LockoutPolicy.lockoutMillis(5))
        assertEquals(60_000L, LockoutPolicy.lockoutMillis(6))
        assertEquals(120_000L, LockoutPolicy.lockoutMillis(7))
        assertEquals(240_000L, LockoutPolicy.lockoutMillis(8))
        assertEquals(480_000L, LockoutPolicy.lockoutMillis(9))
        assertEquals(900_000L, LockoutPolicy.lockoutMillis(10))
        assertEquals(900_000L, LockoutPolicy.lockoutMillis(50))
    }

    @Test
    fun lockoutRemainingCountsDownToZero() {
        assertTrue(LockoutPolicy.isLockedOut(lockoutUntil = 10_000L, now = 4_000L))
        assertEquals(6_000L, LockoutPolicy.remainingMillis(10_000L, 4_000L))
        assertFalse(LockoutPolicy.isLockedOut(lockoutUntil = 10_000L, now = 10_000L))
        assertEquals(0L, LockoutPolicy.remainingMillis(10_000L, 99_000L))
    }

    @Test
    fun lockTimeoutDecisions() {
        val backgroundedAt = 1_000_000L
        // Lock off or no PIN: never lock (existing installs stay open).
        assertFalse(
            LockTimeoutPolicy.shouldLock(false, true, backgroundedAt, backgroundedAt, 0)
        )
        assertFalse(
            LockTimeoutPolicy.shouldLock(true, false, backgroundedAt, backgroundedAt, 0)
        )
        // Immediate locks on any return from background.
        assertTrue(
            LockTimeoutPolicy.shouldLock(true, true, backgroundedAt, backgroundedAt, 0)
        )
        // 30s timeout: 29s away is fine, 30s away locks.
        assertFalse(
            LockTimeoutPolicy.shouldLock(
                true, true, backgroundedAt, backgroundedAt + 29_999L, 30
            )
        )
        assertTrue(
            LockTimeoutPolicy.shouldLock(
                true, true, backgroundedAt, backgroundedAt + 30_000L, 30
            )
        )
        // Never backgrounded: no lock.
        assertFalse(LockTimeoutPolicy.shouldLock(true, true, 0L, backgroundedAt, 0))
    }

    @Test
    fun onboardingOnlyForFreshInstalls() {
        assertTrue(OnboardingPolicy.shouldShowOnboarding(false, walletCount = 0))
        assertFalse(OnboardingPolicy.shouldShowOnboarding(false, walletCount = 1))
        assertFalse(OnboardingPolicy.shouldShowOnboarding(true, walletCount = 0))
        assertTrue(
            OnboardingPolicy.shouldMarkDoneForExistingUser(false, walletCount = 2)
        )
        assertFalse(
            OnboardingPolicy.shouldMarkDoneForExistingUser(false, walletCount = 0)
        )
        assertFalse(
            OnboardingPolicy.shouldMarkDoneForExistingUser(true, walletCount = 2)
        )
    }

    @Test
    fun widgetTotalsRespectCurrencyHiddenAndIncluded() {
        val wallets = listOf(
            WidgetMath.WalletSlice("BDT", 10_000L, includeInTotal = true, hidden = false),
            WidgetMath.WalletSlice("BDT", 5_000L, includeInTotal = true, hidden = false),
            WidgetMath.WalletSlice("BDT", 7_000L, includeInTotal = false, hidden = false),
            WidgetMath.WalletSlice("BDT", 9_000L, includeInTotal = true, hidden = true),
            WidgetMath.WalletSlice("USD", 3_000L, includeInTotal = true, hidden = false)
        )
        assertEquals("BDT", WidgetMath.widgetCurrency(wallets, "BDT"))
        assertEquals(15_000L, WidgetMath.totalBalanceMinor(wallets, "BDT"))
        // Main currency unused: fall back to the first included wallet.
        assertEquals("BDT", WidgetMath.widgetCurrency(wallets, "EUR"))
        assertEquals("EUR", WidgetMath.widgetCurrency(emptyList(), "EUR"))
        assertEquals(0L, WidgetMath.totalBalanceMinor(emptyList(), "BDT"))
    }

    @Test
    fun widgetTodaySpentUsesDayBounds() {
        val expenses = listOf(
            999L to 100L,        // yesterday
            1_000L to 200L,      // start of today, included
            1_500L to 300L,      // today
            2_000L to 400L       // tomorrow, excluded
        )
        assertEquals(
            500L,
            WidgetMath.todaySpentMinor(expenses, 1_000L, 2_000L)
        )
    }
}
