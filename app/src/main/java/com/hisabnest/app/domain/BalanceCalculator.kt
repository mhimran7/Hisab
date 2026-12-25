package com.hisabnest.app.domain

enum class RecordType { EXPENSE, INCOME, TRANSFER }

/** Pure record shape used by balance math and unit tests (no Room/Android). */
data class BalanceEntry(
    val type: RecordType,
    val walletId: String,
    val toWalletId: String? = null,
    val amountMinor: Long,
    val feeMinor: Long = 0L,
    val receivedAmountMinor: Long? = null,
    val deleted: Boolean = false,
    val pending: Boolean = false
)

/**
 * Balance rule (kit 3.4): opening + income - expense + transfer in
 * - transfer out - transfer fees. Transfers are never income/expense.
 * The SQL aggregate in WalletDao mirrors this exactly.
 */
object BalanceCalculator {

    fun balanceMinor(
        walletId: String,
        openingBalanceMinor: Long,
        entries: List<BalanceEntry>
    ): Long {
        var balance = openingBalanceMinor
        for (entry in entries) {
            if (entry.deleted || entry.pending) continue
            when (entry.type) {
                RecordType.INCOME -> if (entry.walletId == walletId) {
                    balance += entry.amountMinor
                }
                RecordType.EXPENSE -> if (entry.walletId == walletId) {
                    balance -= entry.amountMinor
                }
                RecordType.TRANSFER -> {
                    if (entry.walletId == walletId) {
                        balance -= entry.amountMinor + entry.feeMinor
                    }
                    if (entry.toWalletId == walletId) {
                        balance += entry.receivedAmountMinor ?: entry.amountMinor
                    }
                }
            }
        }
        return balance
    }

    /** Income/expense totals for a period; transfers excluded by design. */
    fun incomeExpenseMinor(entries: List<BalanceEntry>): Pair<Long, Long> {
        var income = 0L
        var expense = 0L
        for (entry in entries) {
            if (entry.deleted || entry.pending) continue
            when (entry.type) {
                RecordType.INCOME -> income += entry.amountMinor
                RecordType.EXPENSE -> expense += entry.amountMinor
                RecordType.TRANSFER -> Unit
            }
        }
        return income to expense
    }
}

object SplitValidator {
    /** Remaining minor units to allocate; 0 means the split is complete. */
    fun remainderMinor(totalMinor: Long, splitAmountsMinor: List<Long>): Long =
        totalMinor - splitAmountsMinor.sum()

    fun isValid(totalMinor: Long, splitAmountsMinor: List<Long>): Boolean =
        totalMinor > 0 &&
            splitAmountsMinor.isNotEmpty() &&
            splitAmountsMinor.all { it > 0 } &&
            remainderMinor(totalMinor, splitAmountsMinor) == 0L
}
