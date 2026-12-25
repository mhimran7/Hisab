package com.hisabnest.app.domain

import com.hisabnest.app.ai.LocalTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M11 tests (kit 5.15, 5.17): Magic Rule matching/priority/no-loop
 * semantics, Pay and Track dedupe + auto-create gate, parser reuse,
 * group split/settle math and reconciliation difference.
 */
class AutomationTest {

    private fun rule(
        id: String,
        priority: Int = 100,
        conditionType: String? = null,
        noteContains: String = "",
        payeeContains: String = "",
        amountOp: String = "ANY",
        amountMinMinor: Long? = null,
        amountMaxMinor: Long? = null,
        actionCategoryId: String? = null,
        actionLabelId: String? = null,
        actionNoteAppend: String = "",
        actionWalletId: String? = null,
        actionGoalId: String? = null,
        actionGoalPercentX100: Int? = null,
        enabled: Boolean = true
    ) = RuleSpec(
        id = id,
        name = id,
        enabled = enabled,
        priority = priority,
        conditionType = conditionType,
        amountOp = amountOp,
        amountMinMinor = amountMinMinor,
        amountMaxMinor = amountMaxMinor,
        noteContains = noteContains,
        payeeContains = payeeContains,
        actionCategoryId = actionCategoryId,
        actionLabelId = actionLabelId,
        actionNoteAppend = actionNoteAppend,
        actionWalletId = actionWalletId,
        actionGoalId = actionGoalId,
        actionGoalPercentX100 = actionGoalPercentX100
    )

    @Test
    fun ruleMatchesNoteAndTypeCaseInsensitively() {
        val r = rule(
            "r1", conditionType = "EXPENSE", noteContains = "bazar",
            actionCategoryId = "groceries"
        )
        assertTrue(
            MagicRuleEngine.matches(
                r, RuleInput("EXPENSE", 50000, note = "Weekly BAZAR")
            )
        )
        assertFalse(
            MagicRuleEngine.matches(
                r, RuleInput("INCOME", 50000, note = "bazar refund")
            )
        )
        assertFalse(
            MagicRuleEngine.matches(
                r, RuleInput("EXPENSE", 50000, note = "rickshaw")
            )
        )
    }

    @Test
    fun ruleAmountOperators() {
        val input = RuleInput("EXPENSE", 100_00, note = "x")
        assertTrue(
            MagicRuleEngine.matches(
                rule("a", amountOp = "GT", amountMinMinor = 99_00,
                    actionLabelId = "l"), input
            )
        )
        assertFalse(
            MagicRuleEngine.matches(
                rule("b", amountOp = "GT", amountMinMinor = 100_00,
                    actionLabelId = "l"), input
            )
        )
        assertTrue(
            MagicRuleEngine.matches(
                rule("c", amountOp = "BETWEEN", amountMinMinor = 50_00,
                    amountMaxMinor = 100_00, actionLabelId = "l"), input
            )
        )
        assertTrue(
            MagicRuleEngine.matches(
                rule("d", amountOp = "EQ", amountMinMinor = 100_00,
                    actionLabelId = "l"), input
            )
        )
        assertFalse(
            MagicRuleEngine.matches(
                rule("e", amountOp = "LT", amountMinMinor = 100_00,
                    actionLabelId = "l"), input
            )
        )
    }

    @Test
    fun priorityFirstCategoryWinsLabelsAndNotesAccumulate() {
        val rules = listOf(
            rule(
                "low", priority = 10, noteContains = "shop",
                actionCategoryId = "shopping", actionLabelId = "label-a",
                actionNoteAppend = "checked"
            ),
            rule(
                "high", priority = 1, noteContains = "shop",
                actionCategoryId = "groceries", actionLabelId = "label-b"
            )
        )
        val outcome = MagicRuleEngine.apply(
            rules, RuleInput("EXPENSE", 200_00, note = "corner shop")
        )
        // Priority 1 runs first and wins the category.
        assertEquals("groceries", outcome.categoryId)
        assertEquals(setOf("label-a", "label-b"), outcome.labelIdsToAdd)
        assertEquals("corner shop · checked", outcome.note)
        assertEquals(listOf("high", "low"), outcome.appliedRuleIds)
    }

    @Test
    fun disabledAndInvalidRulesNeverRun() {
        val rules = listOf(
            rule("off", noteContains = "x", actionCategoryId = "c",
                enabled = false),
            // No condition at all: invalid, must be skipped.
            rule("bad", actionCategoryId = "c")
        )
        val outcome = MagicRuleEngine.apply(
            rules, RuleInput("EXPENSE", 100, note = "x")
        )
        assertFalse(outcome.changed)
        assertEquals("NO_CONDITION", MagicRuleEngine.validate(rules[1]))
        assertEquals(
            "NO_ACTION",
            MagicRuleEngine.validate(rule("n", noteContains = "x"))
        )
    }

    @Test
    fun goalSplitsAreExactAndCappedAtOneHundredPercent() {
        val rules = listOf(
            rule(
                "g1", priority = 1, conditionType = "INCOME",
                actionGoalId = "goal-1", actionGoalPercentX100 = 1000
            ),
            rule(
                "g2", priority = 2, conditionType = "INCOME",
                actionGoalId = "goal-2", actionGoalPercentX100 = 9500
            )
        )
        val outcome = MagicRuleEngine.apply(
            rules, RuleInput("INCOME", 30_000_00, note = "salary")
        )
        // 10% of 30,000.00 = 3,000.00; second rule capped to 90%.
        assertEquals(2, outcome.goalSplits.size)
        assertEquals(3_000_00L, outcome.goalSplits[0].amountMinor)
        assertEquals(27_000_00L, outcome.goalSplits[1].amountMinor)
        assertEquals(
            30_000_00L,
            outcome.goalSplits.sumOf { it.amountMinor }
        )
        // Half-up rounding once: 10% of 1.05 = 0.11 (10.5 -> 11).
        assertEquals(11L, MagicRuleEngine.goalPartMinor(105, 1000))
    }

    @Test
    fun transferRecordsSkipCategoryWalletAndGoalActions() {
        val rules = listOf(
            rule(
                "t", conditionType = "TRANSFER",
                actionCategoryId = "c", actionWalletId = "w2",
                actionGoalId = "g", actionGoalPercentX100 = 1000,
                actionLabelId = "moved"
            )
        )
        val outcome = MagicRuleEngine.apply(
            rules,
            RuleInput("TRANSFER", 500_00, walletId = "w1", note = "move")
        )
        assertNull(outcome.categoryId)
        assertNull(outcome.walletId)
        assertTrue(outcome.goalSplits.isEmpty())
        assertEquals(setOf("moved"), outcome.labelIdsToAdd)
    }

    @Test
    fun conditionsUseOriginalSnapshotNotRuleEdits() {
        // Rule A appends "bazar" to the note; rule B must not match
        // because of that edit (conditions see the original record),
        // which is also what makes loops impossible.
        val rules = listOf(
            rule(
                "a", priority = 1, noteContains = "shop",
                actionNoteAppend = "bazar"
            ),
            rule(
                "b", priority = 2, noteContains = "bazar",
                actionCategoryId = "groceries"
            )
        )
        val outcome = MagicRuleEngine.apply(
            rules, RuleInput("EXPENSE", 100_00, note = "shop")
        )
        assertEquals("shop · bazar", outcome.note)
        assertNull(outcome.categoryId)
        assertEquals(listOf("a"), outcome.appliedRuleIds)
    }

    @Test
    fun dedupeHashCollapsesSameWindowOnly() {
        val t0 = 1_700_000_040_000L
        val a = PayTrackCore.dedupeHash(
            "com.bKash.customerapp", "EXPENSE", 500_00, "BDT",
            "Shop", t0
        )
        val b = PayTrackCore.dedupeHash(
            "com.bKash.customerapp", "EXPENSE", 500_00, "BDT",
            "shop", t0 + 30_000L
        )
        val later = PayTrackCore.dedupeHash(
            "com.bKash.customerapp", "EXPENSE", 500_00, "BDT",
            "Shop", t0 + PayTrackCore.DEDUPE_WINDOW_MILLIS * 2
        )
        val otherAmount = PayTrackCore.dedupeHash(
            "com.bKash.customerapp", "EXPENSE", 600_00, "BDT",
            "Shop", t0
        )
        assertEquals(a, b)
        assertFalse(a == later)
        assertFalse(a == otherAmount)
        assertEquals(64, a.length)
    }

    @Test
    fun autoCreateNeedsOptInThresholdAndWallet() {
        assertFalse(PayTrackCore.shouldAutoCreate(false, 1000_00, 10_00, true))
        assertFalse(PayTrackCore.shouldAutoCreate(true, null, 10_00, true))
        assertFalse(PayTrackCore.shouldAutoCreate(true, 0L, 10_00, true))
        assertFalse(PayTrackCore.shouldAutoCreate(true, 100_00, 10_00, false))
        assertFalse(PayTrackCore.shouldAutoCreate(true, 100_00, 101_00, true))
        assertTrue(PayTrackCore.shouldAutoCreate(true, 100_00, 100_00, true))
        assertTrue(PayTrackCore.shouldAutoCreate(true, 100_00, 1_00, true))
    }

    @Test
    fun snippetIsTruncatedAndFlattened() {
        val long = "word ".repeat(100)
        val snippet = PayTrackCore.snippet("a\n\n  b\t" + long)
        assertTrue(snippet.length <= PayTrackCore.SNIPPET_MAX_CHARS)
        assertFalse(snippet.contains("\n"))
    }

    @Test
    fun parserReuseIgnoresOtpPromoAndBalanceOnly() {
        assertTrue(
            LocalTextParser.parse(
                "Your OTP is 123456. Do not share it.", "BDT"
            ).isEmpty()
        )
        assertTrue(
            LocalTextParser.parse(
                "50% off offer! Win a prize today.", "BDT"
            ).isEmpty()
        )
        assertTrue(
            LocalTextParser.parse(
                "Your balance is Tk 1,200.50", "BDT"
            ).isEmpty()
        )
        val sent = LocalTextParser.parse(
            "You have sent Tk 500.00 to 01712345678. Fee Tk 5.00. " +
                "Balance Tk 1,200.00. TrxID ABC123XYZ",
            "BDT"
        )
        assertEquals(1, sent.size)
        assertEquals("EXPENSE", sent[0].type)
        assertEquals(500_00L, sent[0].amountMinor)
        val received = LocalTextParser.parse(
            "You have received Tk 2,000.00 from 01812345678. " +
                "Balance Tk 3,200.00",
            "BDT"
        )
        assertEquals(1, received.size)
        assertEquals("INCOME", received[0].type)
        assertEquals(2_000_00L, received[0].amountMinor)
    }

    @Test
    fun equalSharesSumExactlyWithRemainderFirst() {
        val shares = GroupMath.equalShares(100_00, listOf("a", "b", "c"))
        assertEquals(100_00L, shares.values.sum())
        assertEquals(33_34L, shares["a"])
        assertEquals(33_33L, shares["b"])
        assertEquals(33_33L, shares["c"])
        assertTrue(GroupMath.equalShares(500, emptyList()).isEmpty())
        assertTrue(
            GroupMath.customSharesValid(
                100_00, mapOf("a" to 60_00L, "b" to 40_00L)
            )
        )
        assertFalse(
            GroupMath.customSharesValid(
                100_00, mapOf("a" to 60_00L, "b" to 30_00L)
            )
        )
    }

    @Test
    fun groupBalancesAndSettleUp() {
        // A paid 900 split equally A/B/C; B paid 300 split A/B.
        val balances = GroupMath.balances(
            memberIds = listOf("a", "b", "c"),
            expenses = listOf(
                GroupMath.ExpenseInput(
                    "a",
                    GroupMath.equalShares(900_00, listOf("a", "b", "c"))
                ),
                GroupMath.ExpenseInput(
                    "b",
                    GroupMath.equalShares(300_00, listOf("a", "b"))
                )
            )
        )
        assertEquals(0L, balances.values.sum())
        assertEquals(450_00L, balances["a"])
        assertEquals(-150_00L, balances["b"])
        assertEquals(-300_00L, balances["c"])

        val transfers = GroupMath.settleUp(balances)
        assertEquals(2, transfers.size)
        val after = GroupMath.balances(
            memberIds = listOf("a", "b", "c"),
            expenses = listOf(
                GroupMath.ExpenseInput(
                    "a",
                    GroupMath.equalShares(900_00, listOf("a", "b", "c"))
                ),
                GroupMath.ExpenseInput(
                    "b",
                    GroupMath.equalShares(300_00, listOf("a", "b"))
                )
            ),
            settlements = transfers.map {
                GroupMath.SettlementInput(
                    it.fromMemberId, it.toMemberId, it.amountMinor
                )
            }
        )
        assertTrue(after.values.all { it == 0L })
    }

    @Test
    fun reconcileDiffAndAdjustment() {
        assertEquals(0L, ReconcileMath.diffMinor(100_00, 100_00))
        assertNull(ReconcileMath.adjustment(100_00, 100_00))
        assertEquals(
            "INCOME" to 25_00L,
            ReconcileMath.adjustment(125_00, 100_00)
        )
        assertEquals(
            "EXPENSE" to 25_00L,
            ReconcileMath.adjustment(75_00, 100_00)
        )
        assertEquals(-100_00L, ReconcileMath.diffMinor(0L, 100_00))
    }
}
