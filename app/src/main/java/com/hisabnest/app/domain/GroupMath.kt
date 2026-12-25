package com.hisabnest.app.domain

/**
 * M11 local group sharing math (kit 5.15 shell): split a shared
 * expense between members and work out who owes whom. Everything is
 * exact minor units; the equal split distributes the remainder one
 * minor unit at a time so shares always add up to the total.
 * Cloud invites/roles need Firebase and are not faked here: groups
 * work fully on this phone.
 */
object GroupMath {

    /**
     * Equal shares for [memberIds] (order preserved). The remainder
     * goes to the first members, one minor unit each, so the shares
     * sum to exactly [totalMinor].
     */
    fun equalShares(totalMinor: Long, memberIds: List<String>): Map<String, Long> {
        require(totalMinor >= 0L) { "Total cannot be negative" }
        val members = memberIds.distinct()
        if (members.isEmpty()) return emptyMap()
        val base = totalMinor / members.size
        var remainder = (totalMinor - base * members.size).toInt()
        val result = linkedMapOf<String, Long>()
        for (memberId in members) {
            var share = base
            if (remainder > 0) {
                share += 1L
                remainder--
            }
            result[memberId] = share
        }
        return result
    }

    /** Custom shares are valid only when they add up to the total. */
    fun customSharesValid(totalMinor: Long, shares: Map<String, Long>): Boolean =
        shares.isNotEmpty() &&
            shares.values.all { it >= 0L } &&
            shares.values.sum() == totalMinor

    /** One shared expense as the balance calculation sees it. */
    data class ExpenseInput(
        val paidByMemberId: String,
        val shares: Map<String, Long>
    )

    /** One settle-up payment already made between two members. */
    data class SettlementInput(
        val fromMemberId: String,
        val toMemberId: String,
        val amountMinor: Long
    )

    /**
     * Net balance per member: positive means the group owes them,
     * negative means they owe the group. Payer is credited the full
     * expense, each member is debited their share; a settlement moves
     * the payer's balance up and the receiver's down. Balances always
     * sum to zero.
     */
    fun balances(
        memberIds: List<String>,
        expenses: List<ExpenseInput>,
        settlements: List<SettlementInput> = emptyList()
    ): Map<String, Long> {
        val result = memberIds.distinct().associateWith { 0L }.toMutableMap()
        fun add(memberId: String, delta: Long) {
            result[memberId] = (result[memberId] ?: 0L) + delta
        }
        for (expense in expenses) {
            val total = expense.shares.values.sum()
            add(expense.paidByMemberId, total)
            for ((memberId, share) in expense.shares) {
                add(memberId, -share)
            }
        }
        for (settlement in settlements) {
            if (settlement.amountMinor <= 0L) continue
            add(settlement.fromMemberId, settlement.amountMinor)
            add(settlement.toMemberId, -settlement.amountMinor)
        }
        return result
    }

    data class Transfer(
        val fromMemberId: String,
        val toMemberId: String,
        val amountMinor: Long
    )

    /**
     * Smallest practical settle-up list: repeatedly match the biggest
     * debtor with the biggest creditor. Deterministic for equal
     * amounts (member id order), and applying every transfer brings
     * all balances to zero.
     */
    fun settleUp(balances: Map<String, Long>): List<Transfer> {
        val debtors = balances.entries
            .filter { it.value < 0L }
            .map { it.key to -it.value }
            .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
            .toMutableList()
        val creditors = balances.entries
            .filter { it.value > 0L }
            .map { it.key to it.value }
            .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
            .toMutableList()
        val transfers = mutableListOf<Transfer>()
        var d = 0
        var c = 0
        while (d < debtors.size && c < creditors.size) {
            val (debtorId, debt) = debtors[d]
            val (creditorId, credit) = creditors[c]
            val amount = minOf(debt, credit)
            if (amount > 0L) {
                transfers += Transfer(debtorId, creditorId, amount)
            }
            debtors[d] = debtorId to debt - amount
            creditors[c] = creditorId to credit - amount
            if (debtors[d].second == 0L) d++
            if (creditors[c].second == 0L) c++
        }
        return transfers
    }
}
