package com.hisabnest.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest

/**
 * M11 pure automation core (kit 5.17): Magic Rules engine, Pay and
 * Track dedupe/auto-create decisions and bank-balance reconciliation
 * math. No Android types here, so all of it is unit-tested.
 *
 * Rule safety rules, enforced by construction:
 * - One single pass over the enabled rules in priority order. A rule
 *   action never creates a record that is fed back into the engine,
 *   so rules cannot loop.
 * - Conditions are always evaluated against the record as it was
 *   created (the original snapshot), never against another rule's
 *   edits, so the result does not depend on action side effects.
 * - For conflicting category/wallet actions the first matching rule
 *   (lowest priority number) wins; later rules can still add labels,
 *   append note text and split to goals.
 * - Goal splits across all matching rules are capped at 100% of the
 *   record amount in total.
 */

/** One Magic Rule as the engine sees it (mapped from the entity). */
data class RuleSpec(
    val id: String,
    val name: String = "",
    val enabled: Boolean = true,
    /** Lower runs first. */
    val priority: Int = 100,
    val createdAt: Long = 0L,
    // Conditions; null/blank means "any".
    val conditionType: String? = null, // EXPENSE, INCOME, TRANSFER
    val conditionCategoryId: String? = null,
    val conditionWalletId: String? = null,
    /** ANY, GT, GTE, LT, LTE, EQ, BETWEEN */
    val amountOp: String = "ANY",
    val amountMinMinor: Long? = null,
    val amountMaxMinor: Long? = null,
    val noteContains: String = "",
    val payeeContains: String = "",
    // Actions; null/blank means "do nothing".
    val actionCategoryId: String? = null,
    val actionLabelId: String? = null,
    val actionNoteAppend: String = "",
    val actionWalletId: String? = null,
    val actionGoalId: String? = null,
    /** Percent x100, so 1000 = 10.00%. */
    val actionGoalPercentX100: Int? = null
) {
    val hasCondition: Boolean
        get() = conditionType != null || conditionCategoryId != null ||
            conditionWalletId != null || amountOp != "ANY" ||
            noteContains.isNotBlank() || payeeContains.isNotBlank()

    val hasAction: Boolean
        get() = actionCategoryId != null || actionLabelId != null ||
            actionNoteAppend.isNotBlank() || actionWalletId != null ||
            (actionGoalId != null && actionGoalPercentX100 != null)
}

/** The record a rule set is evaluated against. */
data class RuleInput(
    val type: String,
    val amountMinor: Long,
    val currency: String = "BDT",
    val walletId: String? = null,
    val categoryId: String? = null,
    val note: String = "",
    /** Payee/contact/merchant text, matched by payeeContains. */
    val payeeText: String = "",
    val labelIds: Set<String> = emptySet()
)

data class GoalSplit(
    val goalId: String,
    val amountMinor: Long,
    val ruleId: String
)

data class RuleOutcome(
    /** Null means "keep the record's category". */
    val categoryId: String? = null,
    /** Null means "keep the record's wallet". */
    val walletId: String? = null,
    /** Full new note text, or null to keep the original. */
    val note: String? = null,
    val labelIdsToAdd: Set<String> = emptySet(),
    val goalSplits: List<GoalSplit> = emptyList(),
    /** Rules that matched and changed something, in run order. */
    val appliedRuleIds: List<String> = emptyList()
) {
    val changed: Boolean
        get() = categoryId != null || walletId != null || note != null ||
            labelIdsToAdd.isNotEmpty() || goalSplits.isNotEmpty()
}

object MagicRuleEngine {

    /** Returns a validation problem code, or null when the rule is usable. */
    fun validate(rule: RuleSpec): String? {
        if (!rule.hasCondition) return "NO_CONDITION"
        if (!rule.hasAction) return "NO_ACTION"
        if (rule.conditionType != null &&
            rule.conditionType !in setOf("EXPENSE", "INCOME", "TRANSFER")
        ) return "BAD_TYPE"
        when (rule.amountOp) {
            "ANY" -> Unit
            "GT", "GTE", "LT", "LTE", "EQ" -> {
                val value = rule.amountMinMinor ?: return "AMOUNT_REQUIRED"
                if (value < 0L) return "AMOUNT_NEGATIVE"
            }
            "BETWEEN" -> {
                val min = rule.amountMinMinor ?: return "AMOUNT_REQUIRED"
                val max = rule.amountMaxMinor ?: return "AMOUNT_REQUIRED"
                if (min < 0L || max < min) return "AMOUNT_RANGE"
            }
            else -> return "BAD_AMOUNT_OP"
        }
        val percent = rule.actionGoalPercentX100
        if (rule.actionGoalId != null || percent != null) {
            if (rule.actionGoalId == null || percent == null) {
                return "GOAL_INCOMPLETE"
            }
            if (percent !in 1..10_000) return "GOAL_PERCENT"
        }
        return null
    }

    fun matches(rule: RuleSpec, input: RuleInput): Boolean {
        if (!rule.enabled) return false
        if (rule.conditionType != null && rule.conditionType != input.type) {
            return false
        }
        if (rule.conditionCategoryId != null &&
            rule.conditionCategoryId != input.categoryId
        ) return false
        if (rule.conditionWalletId != null &&
            rule.conditionWalletId != input.walletId
        ) return false
        val amount = input.amountMinor
        val amountOk = when (rule.amountOp) {
            "ANY" -> true
            "GT" -> rule.amountMinMinor?.let { amount > it } ?: false
            "GTE" -> rule.amountMinMinor?.let { amount >= it } ?: false
            "LT" -> rule.amountMinMinor?.let { amount < it } ?: false
            "LTE" -> rule.amountMinMinor?.let { amount <= it } ?: false
            "EQ" -> rule.amountMinMinor?.let { amount == it } ?: false
            "BETWEEN" -> {
                val min = rule.amountMinMinor
                val max = rule.amountMaxMinor
                min != null && max != null && amount in min..max
            }
            else -> false
        }
        if (!amountOk) return false
        if (rule.noteContains.isNotBlank() &&
            !input.note.contains(rule.noteContains.trim(), ignoreCase = true)
        ) return false
        if (rule.payeeContains.isNotBlank() &&
            !input.payeeText.contains(
                rule.payeeContains.trim(), ignoreCase = true
            ) &&
            !input.note.contains(rule.payeeContains.trim(), ignoreCase = true)
        ) return false
        return true
    }

    /**
     * Runs every enabled rule once, in priority order. Category and
     * wallet actions are skipped for transfers (a transfer has no
     * category and changing its source wallet could collide with the
     * destination); goal splits only run for income/expense.
     */
    fun apply(rules: List<RuleSpec>, input: RuleInput): RuleOutcome {
        val ordered = rules
            .filter { it.enabled && validate(it) == null }
            .sortedWith(compareBy<RuleSpec> { it.priority }.thenBy { it.createdAt })
        var categoryId: String? = null
        var walletId: String? = null
        var note = input.note
        var noteChanged = false
        val labels = linkedSetOf<String>()
        val splits = mutableListOf<GoalSplit>()
        var splitPercentUsed = 0
        var splitMinorUsed = 0L
        val applied = mutableListOf<String>()

        for (rule in ordered) {
            if (!matches(rule, input)) continue
            var didSomething = false
            if (input.type != "TRANSFER") {
                if (categoryId == null && rule.actionCategoryId != null &&
                    rule.actionCategoryId != input.categoryId
                ) {
                    categoryId = rule.actionCategoryId
                    didSomething = true
                }
                if (walletId == null && rule.actionWalletId != null &&
                    rule.actionWalletId != input.walletId
                ) {
                    walletId = rule.actionWalletId
                    didSomething = true
                }
            }
            val labelId = rule.actionLabelId
            if (labelId != null && labelId !in input.labelIds &&
                labels.add(labelId)
            ) {
                didSomething = true
            }
            val append = rule.actionNoteAppend.trim()
            if (append.isNotEmpty() &&
                !note.contains(append, ignoreCase = true)
            ) {
                note = if (note.isBlank()) append else "$note · $append"
                noteChanged = true
                didSomething = true
            }
            val goalId = rule.actionGoalId
            val percent = rule.actionGoalPercentX100
            if (goalId != null && percent != null && input.type != "TRANSFER") {
                val allowed = minOf(percent, 10_000 - splitPercentUsed)
                if (allowed > 0) {
                    val part = minOf(
                        goalPartMinor(input.amountMinor, allowed),
                        input.amountMinor - splitMinorUsed
                    )
                    if (part > 0L) {
                        splitMinorUsed += part
                        splits += GoalSplit(goalId, part, rule.id)
                        splitPercentUsed += allowed
                        didSomething = true
                    }
                }
            }
            if (didSomething) applied += rule.id
        }
        return RuleOutcome(
            categoryId = categoryId,
            walletId = walletId,
            note = if (noteChanged) note else null,
            labelIdsToAdd = labels,
            goalSplits = splits,
            appliedRuleIds = applied
        )
    }

    /** Exact percent-of-amount in minor units, rounded half-up once. */
    fun goalPartMinor(amountMinor: Long, percentX100: Int): Long {
        if (amountMinor <= 0L || percentX100 <= 0) return 0L
        return BigDecimal(amountMinor)
            .multiply(BigDecimal(percentX100))
            .divide(BigDecimal(10_000), 0, RoundingMode.HALF_UP)
            .toLong()
    }
}

/**
 * Pay and Track decisions (kit 5.17). The listener only ever reads
 * notifications from apps the user selected, parses on-device and
 * stores a review item; a record is created silently only when the
 * user enabled auto-create for that app and the amount is within
 * their threshold.
 */
object PayTrackCore {

    /** Review snippet cap; the full notification text is never stored. */
    const val SNIPPET_MAX_CHARS = 160

    /** Same transaction re-notified inside this window is a duplicate. */
    const val DEDUPE_WINDOW_MILLIS = 2L * 60L * 1000L

    /**
     * Dedupe identity: app + type + amount + merchant + 2-minute time
     * bucket (kit 5.17). The bucket makes the same payment notified
     * twice (heads-up + shade) collapse into one review item, while a
     * genuinely repeated payment later gets its own item.
     */
    fun dedupeHash(
        packageName: String,
        type: String,
        amountMinor: Long,
        currency: String,
        merchant: String?,
        notificationTimeMillis: Long
    ): String {
        val bucket = notificationTimeMillis / DEDUPE_WINDOW_MILLIS
        val raw = listOf(
            packageName.lowercase(),
            type.uppercase(),
            amountMinor.toString(),
            currency.uppercase(),
            merchant.orEmpty().trim().lowercase(),
            bucket.toString()
        ).joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun snippet(text: String): String =
        text.replace(Regex("\\s+"), " ").trim().take(SNIPPET_MAX_CHARS)

    /**
     * Auto-create is opt-in per app with an amount threshold. A null
     * or non-positive threshold means "never auto-create", so turning
     * the toggle on without a threshold still cannot create silently.
     */
    fun shouldAutoCreate(
        autoCreateEnabled: Boolean,
        maxAmountMinor: Long?,
        amountMinor: Long,
        hasWallet: Boolean
    ): Boolean {
        if (!autoCreateEnabled || !hasWallet) return false
        val max = maxAmountMinor ?: return false
        return max > 0L && amountMinor in 1..max
    }

    /**
     * Known Bangladeshi finance apps offered by default. Package names
     * are best-effort: banks rename/republish apps, so the user can
     * remove any of these and add a package name by hand. Nothing is
     * read until the user turns Pay and Track on and grants Android
     * notification access.
     */
    val DEFAULT_APPS: List<Pair<String, String>> = listOf(
        "bKash" to "com.bKash.customerapp",
        "Nagad" to "com.konasl.nagad",
        "Rocket (DBBL)" to "com.dbbl.mbs.apps.main",
        "Upay" to "bd.com.upay.customer",
        "Citytouch (City Bank)" to "com.citybank.citytouch",
        "Astha (BRAC Bank)" to "com.bracbank.astha",
        "EBL Skybanking" to "com.ebl.skybanking",
        "iBanking (Islami Bank)" to "com.ibbl.ibanking",
        "Pi Banking (Pubali Bank)" to "com.pubalibank.pibanking",
        "Bank Asia Smart App" to "com.bankasia.smartapp",
        "Prime Bank MyPrime" to "com.primebank.myprime",
        "UCB Upay / Uclick" to "com.ucb.uclick",
        "Southeast Bank" to "com.southeastbank.sebl",
        "Google Wallet" to "com.google.android.apps.walletnfcrel"
    )

    /** Providers shown in the bank-sync shell (kit 5.17). */
    val BANK_PROVIDERS: List<String> = listOf(
        "bKash", "Nagad", "Rocket (DBBL)", "Upay",
        "City Bank", "BRAC Bank", "Eastern Bank", "Islami Bank",
        "Pubali Bank", "Bank Asia", "Prime Bank", "UCB",
        "Southeast Bank", "Dutch-Bangla Bank", "Sonali Bank",
        "Janata Bank", "Agrani Bank", "Mutual Trust Bank"
    )
}

/**
 * Manual bank-balance reconciliation (kit 5.17 shell): the user types
 * the balance their bank/MFS app shows, the app compares it with the
 * wallet balance and can create one adjustment record for the
 * difference. No bank connection and no credentials are involved.
 */
object ReconcileMath {

    /** Signed difference: bank balance minus app balance. */
    fun diffMinor(bankBalanceMinor: Long, appBalanceMinor: Long): Long =
        bankBalanceMinor - appBalanceMinor

    /**
     * The adjustment record that makes the app match the bank: a
     * positive difference is money the app missed (INCOME), a negative
     * difference is money that left without a record (EXPENSE).
     * Returns type to positive amount, or null when already matching.
     */
    fun adjustment(bankBalanceMinor: Long, appBalanceMinor: Long): Pair<String, Long>? {
        val diff = diffMinor(bankBalanceMinor, appBalanceMinor)
        return when {
            diff > 0L -> "INCOME" to diff
            diff < 0L -> "EXPENSE" to -diff
            else -> null
        }
    }
}
