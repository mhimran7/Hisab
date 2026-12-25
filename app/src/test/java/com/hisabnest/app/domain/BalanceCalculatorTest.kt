package com.hisabnest.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceCalculatorTest {

    private fun expense(wallet: String, amount: Long, deleted: Boolean = false) =
        BalanceEntry(RecordType.EXPENSE, wallet, amountMinor = amount, deleted = deleted)

    private fun income(wallet: String, amount: Long) =
        BalanceEntry(RecordType.INCOME, wallet, amountMinor = amount)

    @Test
    fun balanceDerivesFromOpeningIncomeAndExpense() {
        val entries = listOf(
            income("cash", 5_000_00),
            expense("cash", 1_250_00),
            expense("bank", 999_00)
        )
        assertEquals(
            1_000_00L + 5_000_00L - 1_250_00L,
            BalanceCalculator.balanceMinor("cash", 1_000_00, entries)
        )
    }

    @Test
    fun editChangesDerivedBalance() {
        val before = listOf(expense("cash", 500_00))
        val afterEdit = listOf(expense("cash", 750_00))
        assertEquals(500_00L, BalanceCalculator.balanceMinor("cash", 1_000_00, before))
        assertEquals(250_00L, BalanceCalculator.balanceMinor("cash", 1_000_00, afterEdit))
    }

    @Test
    fun deleteExcludesAndRestoreIncludesAgain() {
        val active = listOf(expense("cash", 400_00))
        val deleted = listOf(expense("cash", 400_00, deleted = true))
        assertEquals(600_00L, BalanceCalculator.balanceMinor("cash", 1_000_00, active))
        // In Trash the record no longer affects the balance...
        assertEquals(1_000_00L, BalanceCalculator.balanceMinor("cash", 1_000_00, deleted))
        // ...and restoring it brings the effect back.
        assertEquals(600_00L, BalanceCalculator.balanceMinor("cash", 1_000_00, active))
    }

    @Test
    fun transferWithFeeMovesMoneyAndChargesSource() {
        val entries = listOf(
            BalanceEntry(
                type = RecordType.TRANSFER,
                walletId = "bank",
                toWalletId = "bkash",
                amountMinor = 2_000_00,
                feeMinor = 20_00
            )
        )
        assertEquals(
            10_000_00L - 2_000_00L - 20_00L,
            BalanceCalculator.balanceMinor("bank", 10_000_00, entries)
        )
        assertEquals(
            500_00L + 2_000_00L,
            BalanceCalculator.balanceMinor("bkash", 500_00, entries)
        )
    }

    @Test
    fun crossCurrencyTransferCreditsReceivedAmount() {
        val entries = listOf(
            BalanceEntry(
                type = RecordType.TRANSFER,
                walletId = "usd",
                toWalletId = "bdt",
                amountMinor = 100_00,
                feeMinor = 1_00,
                receivedAmountMinor = 11_900_00
            )
        )
        assertEquals(
            1_000_00L - 100_00L - 1_00L,
            BalanceCalculator.balanceMinor("usd", 1_000_00, entries)
        )
        assertEquals(
            11_900_00L,
            BalanceCalculator.balanceMinor("bdt", 0, entries)
        )
    }

    @Test
    fun transfersAreNeverIncomeOrExpense() {
        val entries = listOf(
            income("cash", 3_000_00),
            expense("cash", 1_000_00),
            BalanceEntry(
                type = RecordType.TRANSFER,
                walletId = "cash",
                toWalletId = "bank",
                amountMinor = 2_000_00,
                feeMinor = 10_00
            )
        )
        val (income, expense) = BalanceCalculator.incomeExpenseMinor(entries)
        assertEquals(3_000_00L, income)
        assertEquals(1_000_00L, expense)
    }

    @Test
    fun splitRemainderMustReachZero() {
        assertEquals(0L, SplitValidator.remainderMinor(1_000_00, listOf(600_00, 400_00)))
        assertEquals(150_00L, SplitValidator.remainderMinor(1_000_00, listOf(600_00, 250_00)))
        assertTrue(SplitValidator.isValid(1_000_00, listOf(600_00, 400_00)))
        assertFalse(SplitValidator.isValid(1_000_00, listOf(600_00, 250_00)))
        assertFalse(SplitValidator.isValid(1_000_00, emptyList()))
        assertFalse(SplitValidator.isValid(1_000_00, listOf(1_000_00, 0)))
    }
}
