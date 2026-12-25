package com.hisabnest.app.ai

import com.hisabnest.app.domain.DecimalText
import java.util.Locale
import kotlin.math.abs

/**
 * On-device AI Advisor brain: intent classification plus answers built
 * only from aggregate [AdvisorFacts]. Pure Kotlin, no Android types,
 * so every path is unit-tested.
 *
 * The advisor understands English, Bangla and Banglish (Roman Bangla)
 * questions, recognises record statements such as
 * "ami ajk chips r chocolate kinechi 160 tk" and turns them into a
 * confirmable [ParsedCandidate], and answers follow-ups such as
 * "ar ager mash?" against the previous intent.
 */

enum class AdvisorIntent {
    GREETING, RECORD_STATEMENT, SPENDING, INCOME, BALANCE, BUDGET,
    SAVINGS, GOALS, DEBTS, BILLS, FORECAST, COMPARE, WEEKEND,
    TOP_CATEGORY, INSIGHT, MEMORY, FORGET_MEMORY, HELP, UNKNOWN,
    /** Conversational reply: how-are-you, I-am-fine, thanks, bye. */
    SMALLTALK,
    /** How-to / where-is question answered from [FeatureKnowledge]. */
    FEATURE_HELP,
    /** Action request; only ever a permission-card proposal. */
    ACTION
}

enum class AdvisorPeriod { TODAY, YESTERDAY, WEEK, CYCLE, PREV_CYCLE }

/**
 * A record statement understood except for its amount, e.g.
 * "ajk salary peyechi bkash a". The advisor asks for the amount
 * instead of answering as if nothing was said, and a following bare
 * amount ("10000 tk") completes it.
 */
data class PendingRecord(
    val type: String,
    val categoryHint: String? = null,
    val flowDirection: String? = null,
    val loanKind: String? = null,
    val walletHint: String? = null,
    val note: String? = null,
    /** Usual amount from memory (salary pattern), when known. */
    val usualAmountMinor: Long? = null
)

/** Conversational sub-kind for [AdvisorIntent.SMALLTALK]. */
enum class AdvisorSmalltalk {
    HOW_ARE_YOU, IM_FINE, THANKS, BYE, ACK,
    LANGUAGE_ABILITY, NAME, IDENTITY
}

data class AdvisorClassification(
    val intent: AdvisorIntent,
    val period: AdvisorPeriod = AdvisorPeriod.CYCLE,
    val candidate: ParsedCandidate? = null,
    val banglish: Boolean = false,
    /** Set when a statement is only missing its amount. */
    val pending: PendingRecord? = null,
    /** Short description of what this message taught the memory. */
    val learned: String? = null,
    /** [FeatureKnowledge] entry id for FEATURE_HELP. */
    val featureId: String? = null,
    /** Parsed action proposal / missing detail for ACTION. */
    val action: AiActionParse? = null,
    /** Conversational sub-kind for SMALLTALK. */
    val smalltalk: AdvisorSmalltalk? = null,
    /** True when this candidate corrects the previous statement. */
    val corrected: Boolean = false,
    /** True when the user asked to see the proposal card again. */
    val repeated: Boolean = false,
    /**
     * Every item when one message held several records
     * ("bazar 500, recharge 100"); [candidate] is the first.
     * Empty for ordinary single statements. Each still needs
     * its own permission card before anything is saved.
     */
    val candidates: List<ParsedCandidate> = emptyList(),
    /** User wrote in Bangla script; reply in Bangla script. */
    val banglaScript: Boolean = false
)

/**
 * One grouped expense line for a detail answer: parent category,
 * item (sub-category or the record's own short note; on-device
 * only, never sent to the online AI), total and entry count.
 */
data class ExpenseDetail(
    val category: String,
    val item: String,
    val amountMinor: Long,
    val count: Int = 1
)

/** One named detail line (wallet/budget/goal/loan/bill/DPS). */
data class AdvisorDetailLine(
    val label: String,
    val amountMinor: Long? = null,
    val detail: String = ""
)

/** Totals for one period of a contact/label query. */
data class NamedPeriodTotal(
    val incomeMinor: Long = 0L,
    val expenseMinor: Long = 0L,
    val transferMinor: Long = 0L,
    val count: Int = 0,
    val details: List<AdvisorDetailLine> = emptyList()
)

/**
 * A contact or label the user can ask about by name
 * ("Baba label e koto khoroch?", "Rahim er sathe hisab koto?").
 * On-device only: names never enter the online-AI context.
 */
data class NamedTotal(
    val kind: String, // CONTACT or LABEL
    val name: String,
    val aliases: List<String> = emptyList(),
    val all: NamedPeriodTotal = NamedPeriodTotal(),
    val byPeriod: Map<AdvisorPeriod, NamedPeriodTotal> = emptyMap()
)

/**
 * Aggregates for answers, mirroring [AdvisorContext]. The only
 * record text that can reach an answer is the short item label in
 * [ExpenseDetail], shown back to the user on this device; no
 * contact, wallet or goal names are carried.
 */
data class AdvisorFacts(
    val currency: String,
    val walletCount: Int,
    val totalBalanceMinor: Long,
    val todayIncomeMinor: Long,
    val todayExpenseMinor: Long,
    val weekIncomeMinor: Long,
    val weekExpenseMinor: Long,
    val cycleIncomeMinor: Long,
    val cycleExpenseMinor: Long,
    val prevCycleIncomeMinor: Long,
    val prevCycleExpenseMinor: Long,
    val topCategories: List<Pair<String, Long>>,
    val budgetLimitMinor: Long?,
    val budgetUsedMinor: Long,
    val daysLeft: Int,
    val dailyAllowanceMinor: Long?,
    val goalsCount: Int,
    val goalsSavedMinor: Long,
    val goalsTargetMinor: Long,
    val oweOutstandingMinor: Long,
    val lentOutstandingMinor: Long,
    val cardDueMinor: Long,
    val monthlyDebtPaymentMinor: Long,
    val nextDebtDueMinor: Long?,
    val nextDebtDueInDays: Int?,
    val billsDueCount: Int,
    val billsDueMinor: Long,
    val nextBillInDays: Int?,
    val forecastExpenseMinor: Long,
    val forecastEndBalanceMinor: Long,
    val healthScore: Int,
    val weekendExpenseMinor: Long,
    val weekendCapMinor: Long?,
    // Optional aggregates for spike/recurring/yesterday
    // insights; default to "not provided" so existing callers
    // compile unchanged. Answers use them only when present
    // and say so honestly when yesterday was not provided.
    val yesterdayIncomeMinor: Long? = null,
    val yesterdayExpenseMinor: Long? = null,
    val prevTopCategories: List<Pair<String, Long>> = emptyList(),
    val recurringExpenseMinor: Long = 0L,
    val subscriptionExpenseMinor: Long = 0L,
    // Income category breakdown per period (category label to
    // minor units; blank label = no category on the record), so
    // an answer that quotes an income total can always say what
    // the money was (e.g. all of it Salary) instead of a bare
    // "income was 40000". Empty = not provided.
    val incomeSources: Map<AdvisorPeriod, List<Pair<String, Long>>> =
        emptyMap(),
    // Every expense category/item per period, largest first, so a
    // "kothay kothay khoroch hoyeche?" answer lists each line with
    // its amount instead of naming only the biggest category.
    // Empty = not provided (answers fall back to topCategories).
    val expenseBreakdown: Map<AdvisorPeriod, List<ExpenseDetail>> =
        emptyMap(),
    // Itemised detail lines so every money answer can show its
    // breakdown, not only a total. Names stay on this device.
    val walletDetails: List<AdvisorDetailLine> = emptyList(),
    val budgetDetails: List<AdvisorDetailLine> = emptyList(),
    val goalDetails: List<AdvisorDetailLine> = emptyList(),
    val debtDetails: List<AdvisorDetailLine> = emptyList(),
    val billDetails: List<AdvisorDetailLine> = emptyList(),
    val dpsDetails: List<AdvisorDetailLine> = emptyList(),
    val weekendBreakdown: List<ExpenseDetail> = emptyList(),
    val namedTotals: List<NamedTotal> = emptyList(),
    // Aggregates already built for these facts; the online
    // chat reuses them instead of rebuilding the same context
    // (a second full DB pass) before every Gemini call.
    val advisorContext: AdvisorContext? = null
) {
    val savingsRatePercent: Double
        get() = if (cycleIncomeMinor > 0) {
            (cycleIncomeMinor - cycleExpenseMinor).toDouble() *
                100.0 / cycleIncomeMinor.toDouble()
        } else {
            0.0
        }

    /** Conservative safe-to-save amount; see [AdvisorContext]. */
    val safeToSaveMinor: Long
        get() {
            val surplus = cycleIncomeMinor - cycleExpenseMinor
            val base = minOf(surplus, forecastEndBalanceMinor)
            return maxOf(0L, base - cardDueMinor)
        }

    /** Top category as a share of cycle spending, 0..100. */
    val topCategorySharePercent: Double
        get() {
            val top = topCategories.firstOrNull() ?: return 0.0
            if (cycleExpenseMinor <= 0L) return 0.0
            return top.second.toDouble() * 100.0 /
                cycleExpenseMinor.toDouble()
        }
}

object AdvisorEngine {

    // ------------------------------------------------------------ public

    /**
     * True when the text is Roman Bangla: Latin script carrying
     * Banglish words. Bangla-script text is not Banglish, and plain
     * English that merely mentions "tk" is not either.
     */
    fun isBanglish(question: String): Boolean {
        if (question.any { it in '\u0980'..'\u09FF' }) return false
        val q = question.lowercase()
        val tokens = tokensOf(q)
        // Fuzzy too, so "khorochh koto?" still answers in Banglish,
        // but only for longer tokens: a short English word must not
        // fuzzy-match a Banglish one ("much" is not "muche").
        if (hasAny(q, tokens, banglishWords.toList(), fuzzy = false)) {
            return true
        }
        val longTokens = tokens.filter { it.length >= 5 }.toSet()
        return longTokens.isNotEmpty() &&
            hasAny(q, longTokens, banglishWords.toList(), fuzzy = true)
    }

    fun classify(
        question: String,
        previousIntent: AdvisorIntent?,
        currency: String,
        previousStatement: String? = null,
        memory: AiMemory? = null
    ): AdvisorClassification {
        val raw = question.trim()
        // A bare amount or greeting carries no language of its own;
        // the learned style (or the statement it completes) decides.
        val banglish = isBanglish(raw) ||
            (previousStatement != null && isBanglish(previousStatement) &&
                tokensOf(raw.lowercase()).none { it.length > 3 }) ||
            (memory?.languageStyle == "BANGLISH" &&
                !raw.any { it in '\u0980'..'\u09FF' } &&
                tokensOf(raw.lowercase()).size <= 2)
        if (raw.isEmpty()) {
            return AdvisorClassification(AdvisorIntent.UNKNOWN, banglish = banglish)
        }
        val banglaScript = raw.any { it in '\u0980'..'\u09FF' }
        val q = DecimalText.normalizeDigits(raw).lowercase()
        val tokens = tokensOf(q)
        val period = detectPeriod(q, tokens)

        // Wallet correction of the previous statement:
        // "nah bkash a add koro" after a salary statement only
        // changes the wallet. It must never become a fresh
        // expense or ask for the amount again.
        walletCorrectionClassification(
            raw, q, tokens, currency, previousStatement, memory,
            banglish
        )?.let { return it }

        // Amount correction of the previous statement comes
        // first: "10tk na 10000 tk", "sorry, 10000 hobe",
        // "na, 10 hajar" keep the earlier type/category/wallet
        // and only replace the amount.
        correctionClassification(
            raw, q, tokens, currency, previousStatement, memory,
            banglish
        )?.let { return it }

        // Context merge: a short follow-up that only restates /
        // corrects the pending money ("30k cash salary chilo"
        // after "30k cash a add koro", "salary chilo",
        // "medicine chilo", "gotokal chilo") merges into ONE
        // corrected proposal instead of a second fresh record
        // for the same amount and wallet.
        contextMergeClassification(
            raw, q, tokens, currency, previousStatement, memory,
            banglish
        )?.let { return it }

        // "add option ashe ni abar dao": the Add/Allow card did
        // not show (or was missed), so show the same proposal
        // again. Never a fresh expense asking for an amount the
        // user already gave.
        repeatProposalClassification(
            raw, q, tokens, currency, previousStatement, memory,
            banglish
        )?.let { return it }

        // Pure smalltalk is answered conversationally on-device,
        // never with the capability list: "ki khobr?",
        // "kemon acho?", "ami valo achi", "dhonnobad".
        smalltalkKind(q, tokens)?.let { kind ->
            return AdvisorClassification(
                intent = AdvisorIntent.SMALLTALK,
                period = period,
                banglish = banglish,
                smalltalk = kind,
                banglaScript = banglaScript
            )
        }

        // Memory commands and teaching come first: "mone rekho amar
        // salary bkash e ashe", "ki mone rekhecho?",
        // "memory muche dao".
        memoryIntent(q, tokens, raw, memory)?.let { (intent, learned) ->
            return AdvisorClassification(
                intent = intent,
                period = period,
                banglish = banglish,
                learned = learned
            )
        }

        // Action requests only ever become a permission-card
        // proposal: "bkash wallet add koro",
        // "last record ta delete koro",
        // "ajker shob khoroch muche dao". Nothing executes here.
        AiActionParser.parse(raw, currency)?.let { action ->
            return AdvisorClassification(
                intent = AdvisorIntent.ACTION,
                period = period,
                banglish = banglish,
                action = action
            )
        }

        // How-to / where-is questions answer from the feature
        // knowledge base, never from finance numbers:
        // "budget kivabe banabo", "warranty kothay",
        // "pay and track ki", bare "arrange home".
        featureHelpFor(q, tokens)?.let { feature ->
            return AdvisorClassification(
                intent = AdvisorIntent.FEATURE_HELP,
                period = period,
                banglish = banglish,
                featureId = feature.id
            )
        }

        // Follow-up: "and last month?", "ar ager mash?",
        // "tahole ager cycle?", "and today?" reuse the previous intent.
        followUpPeriod(q, tokens, previousIntent)?.let { followPeriod ->
            return AdvisorClassification(
                intent = previousIntent!!,
                period = followPeriod,
                banglish = banglish
            )
        }

        // A statement of fact is a record to confirm, never a
        // question: "kinechi 160 tk" vs "koto khoroch holo?". With
        // no amount it is still a statement: ask for the amount
        // ("ajk salary peyechi bkash a" -> "koto taka?"), and a
        // following bare amount completes the previous statement.
        if (!isQuestion(q, tokens)) {
            val parsed = statementParse(raw, q, tokens, currency, memory)
            val previousParsed = previousStatement?.let { previous ->
                val previousQ =
                    DecimalText.normalizeDigits(previous).lowercase()
                statementParse(
                    previous, previousQ, tokensOf(previousQ),
                    currency, memory
                )
            }
            val previousPending = previousParsed?.pending
            // A bare amount completes the pending statement even
            // when it carries add intent ("10 hajar add koro"):
            // parsed alone that is a fresh EXPENSE, which would
            // flip a pending Salary income to an expense. This
            // check must run before the fresh candidate below.
            if (previousStatement != null && previousPending != null &&
                isBareAmount(q, tokens)
            ) {
                val combined = previousStatement.trim() + " " + raw
                val combinedQ =
                    DecimalText.normalizeDigits(combined).lowercase()
                val combinedParsed = statementParse(
                    combined, combinedQ, tokensOf(combinedQ),
                    currency, memory
                )
                if (combinedParsed?.candidate != null) {
                    return AdvisorClassification(
                        intent = AdvisorIntent.RECORD_STATEMENT,
                        period = detectPeriod(
                            combinedQ, tokensOf(combinedQ)
                        ),
                        candidate = combinedParsed.candidate,
                        banglish = banglish ||
                            isBanglish(previousStatement)
                    )
                }
            }
            // "eita add koro" alone refers to the previous
            // statement; parsed alone it is a pending EXPENSE
            // asking for an amount the user already gave.
            if (previousStatement != null && isAddOnly(q, tokens)) {
                val previousPeriod = detectPeriod(
                    DecimalText.normalizeDigits(previousStatement)
                        .lowercase(),
                    tokensOf(
                        DecimalText.normalizeDigits(previousStatement)
                            .lowercase()
                    )
                )
                previousParsed?.candidate?.let { previousCandidate ->
                    return AdvisorClassification(
                        intent = AdvisorIntent.RECORD_STATEMENT,
                        period = previousPeriod,
                        candidate = previousCandidate,
                        banglish = banglish ||
                            isBanglish(previousStatement),
                        corrected = true
                    )
                }
                if (previousPending != null) {
                    return AdvisorClassification(
                        intent = AdvisorIntent.RECORD_STATEMENT,
                        period = previousPeriod,
                        banglish = banglish ||
                            isBanglish(previousStatement),
                        pending = previousPending,
                        corrected = true
                    )
                }
            }
            // Several items in one message ("bazar 500,
            // recharge 100, rickshaw vara 60"): every item is
            // parsed and exposed in candidates; candidate is
            // the first, which is the one the permission card
            // shows. Nothing is saved without confirmation.
            val multi = runCatching {
                LocalTextParser.parse(raw, currency)
            }.getOrDefault(emptyList())
            if (multi.size >= 2) {
                val withMemory = multi.map {
                    AiMemoryEngine.applyToCandidate(memory, it)
                }
                return AdvisorClassification(
                    intent = AdvisorIntent.RECORD_STATEMENT,
                    period = period,
                    candidate = withMemory.first(),
                    banglish = banglish,
                    candidates = withMemory
                )
            }
            if (parsed?.candidate != null) {
                return AdvisorClassification(
                    intent = AdvisorIntent.RECORD_STATEMENT,
                    period = period,
                    candidate = parsed.candidate,
                    banglish = banglish
                )
            }
            if (parsed?.pending != null) {
                return AdvisorClassification(
                    intent = AdvisorIntent.RECORD_STATEMENT,
                    period = period,
                    banglish = banglish,
                    pending = parsed.pending
                )
            }
        }

        // Exact keywords first across every intent, then a fuzzy
        // (typo-tolerant) pass, so a correctly spelled "safe"
        // (budget) is never stolen by fuzzy "save" (savings).
        val exactDetected = detectIntent(q, tokens, fuzzy = false)
        val detected = exactDetected
            ?: detectIntent(q, tokens, fuzzy = true)
        // Offline learning: when the built-in words do not know
        // this question (or only know it as generic help), a
        // pattern the on-device AI learned from earlier online
        // answers may name it - same kind of question, answered
        // from the same aggregates / feature knowledge, with no
        // network. An exact built-in keyword always wins over a
        // learned pattern, but a fuzzy-only guess does not: it
        // is one near-spelling ("protection" ~ "projection")
        // against a pattern that needs at least two exact
        // learned keywords, so the learned topic is the
        // stronger evidence. Statements never reach here as
        // questions they are not: a record statement was
        // handled above.
        val learnedTarget = if (exactDetected == null ||
            exactDetected == AdvisorIntent.HELP
        ) {
            AiMemoryEngine.patternTargetFor(memory, raw)
        } else {
            null
        }
        if (learnedTarget != null) {
            val learnedIntent = learnedTarget
                .removePrefix("intent:")
                .takeIf { learnedTarget.startsWith("intent:") }
                ?.let { name ->
                    AdvisorIntent.entries.firstOrNull {
                        it.name == name
                    }
                }
            val learnedFeature = learnedTarget
                .removePrefix("feature:")
                .takeIf { learnedTarget.startsWith("feature:") }
                ?.let { FeatureKnowledge.byId(it) }
            when {
                learnedFeature != null -> return AdvisorClassification(
                    intent = AdvisorIntent.FEATURE_HELP,
                    period = period,
                    banglish = banglish,
                    featureId = learnedFeature.id,
                    banglaScript = banglaScript
                )
                learnedIntent != null -> return AdvisorClassification(
                    intent = learnedIntent,
                    period = period,
                    banglish = banglish,
                    banglaScript = banglaScript
                )
            }
        }
        val intent = detected ?: AdvisorIntent.UNKNOWN
        val effectivePeriod = when {
            intent == AdvisorIntent.COMPARE && period == AdvisorPeriod.CYCLE ->
                AdvisorPeriod.PREV_CYCLE
            intent == AdvisorIntent.BUDGET &&
                hasAny(q, tokens, safeTodayWords, fuzzy = true) ->
                AdvisorPeriod.TODAY
            else -> period
        }
        return AdvisorClassification(
            intent = intent,
            period = effectivePeriod,
            banglish = banglish,
            banglaScript = banglaScript
        )
    }

    fun answer(
        facts: AdvisorFacts,
        classification: AdvisorClassification,
        bangla: Boolean,
        variant: Int,
        memory: AiMemory? = null
    ): String {
        val lang = when {
            bangla || classification.banglaScript -> Lang.BN
            classification.banglish -> Lang.BANGLISH
            else -> Lang.EN
        }
        val v = ((variant % 2) + 2) % 2
        val intent = classification.intent

        // Without a wallet nothing can be recorded or totalled yet.
        // A statement missing its amount still asks for the amount
        // first; memory answers never need a wallet.
        if (facts.walletCount == 0 &&
            classification.pending == null &&
            intent != AdvisorIntent.GREETING &&
            intent != AdvisorIntent.SMALLTALK &&
            intent != AdvisorIntent.HELP &&
            intent != AdvisorIntent.MEMORY &&
            intent != AdvisorIntent.FORGET_MEMORY &&
            intent != AdvisorIntent.FEATURE_HELP &&
            intent != AdvisorIntent.ACTION &&
            intent != AdvisorIntent.UNKNOWN
        ) {
            return noWalletAnswer(facts, classification, lang, v)
        }

        val baseAnswer = when (intent) {
            AdvisorIntent.GREETING -> greetingAnswer(facts, lang, v)
            AdvisorIntent.SMALLTALK ->
                smalltalkAnswer(classification, lang, v)
            AdvisorIntent.RECORD_STATEMENT ->
                recordAnswer(facts, classification, lang, v)
            AdvisorIntent.SPENDING -> spendingAnswer(facts, classification, lang, v)
            AdvisorIntent.INCOME -> incomeAnswer(facts, classification, lang, v)
            AdvisorIntent.BALANCE -> balanceAnswer(facts, lang, v)
            AdvisorIntent.BUDGET -> budgetAnswer(facts, classification, lang, v)
            AdvisorIntent.SAVINGS -> savingsAnswer(facts, lang, v)
            AdvisorIntent.GOALS -> goalsAnswer(facts, lang, v)
            AdvisorIntent.DEBTS -> debtsAnswer(facts, lang, v)
            AdvisorIntent.BILLS -> billsAnswer(facts, lang, v)
            AdvisorIntent.FORECAST -> forecastAnswer(facts, lang, v)
            AdvisorIntent.COMPARE -> compareAnswer(facts, lang, v)
            AdvisorIntent.WEEKEND -> weekendAnswer(facts, lang, v)
            AdvisorIntent.TOP_CATEGORY -> topCategoryAnswer(facts, lang, v)
            AdvisorIntent.INSIGHT -> insightAnswer(facts, lang, v, memory)
            AdvisorIntent.MEMORY ->
                memoryAnswer(classification, memory, lang, v)
            AdvisorIntent.FORGET_MEMORY -> text(
                lang,
                "Done, I have forgotten everything I learned on this " +
                    "phone. Your records are untouched.",
                "হয়ে গেছে, এই ফোনে শেখা সবকিছু ভুলে গেছি। আপনার " +
                    "record অপরিবর্তিত আছে।",
                "Hoye geche, ei phone e shekha shobkichu bhule " +
                    "gechi. Tomar record oporibortito ache."
            )
            AdvisorIntent.FEATURE_HELP ->
                featureHelpAnswer(classification, lang)
            AdvisorIntent.ACTION -> actionAnswer(classification, lang)
            AdvisorIntent.HELP -> helpAnswer(lang, v)
            AdvisorIntent.UNKNOWN -> unknownAnswer(lang, v)
        }
        if (noRecords(facts) && intent in setOf(
                AdvisorIntent.SPENDING, AdvisorIntent.INCOME,
                AdvisorIntent.SAVINGS, AdvisorIntent.FORECAST,
                AdvisorIntent.COMPARE, AdvisorIntent.WEEKEND,
                AdvisorIntent.INSIGHT
            )
        ) {
            return baseAnswer
        }
        val period = classification.period
        val details = when (intent) {
            AdvisorIntent.SPENDING ->
                incomeDetailList(facts, period, lang)
            AdvisorIntent.INCOME ->
                incomeDetailList(facts, period, lang) +
                    expenseDetailList(facts, period, lang)
            AdvisorIntent.BALANCE -> detailList(
                facts, lang,
                Triple(
                    "Wallet details:", "Wallet-এর বিবরণ:",
                    "Wallet er details:"
                ),
                facts.walletDetails
            )
            AdvisorIntent.BUDGET -> detailList(
                facts, lang,
                Triple(
                    "Budget details:", "Budget-এর বিবরণ:",
                    "Budget er details:"
                ),
                facts.budgetDetails
            ) + expenseDetailList(
                facts, AdvisorPeriod.CYCLE, lang
            )
            AdvisorIntent.SAVINGS ->
                incomeDetailList(
                    facts, AdvisorPeriod.CYCLE, lang
                ) + expenseDetailList(
                    facts, AdvisorPeriod.CYCLE, lang
                ) + detailList(
                    facts, lang,
                    Triple(
                        "Goal details:", "Goal-এর বিবরণ:",
                        "Goal er details:"
                    ),
                    facts.goalDetails
                ) + detailList(
                    facts, lang,
                    Triple(
                        "DPS details:", "DPS-এর বিবরণ:",
                        "DPS er details:"
                    ),
                    facts.dpsDetails
                )
            AdvisorIntent.GOALS -> detailList(
                facts, lang,
                Triple(
                    "Goal details:", "Goal-এর বিবরণ:",
                    "Goal er details:"
                ),
                facts.goalDetails
            )
            AdvisorIntent.DEBTS -> detailList(
                facts, lang,
                Triple(
                    "Loan/debt details:", "ঋণের বিবরণ:",
                    "Loan/debt er details:"
                ),
                facts.debtDetails
            )
            AdvisorIntent.BILLS -> detailList(
                facts, lang,
                Triple(
                    "Bill details:", "Bill-এর বিবরণ:",
                    "Bill er details:"
                ),
                facts.billDetails
            )
            AdvisorIntent.FORECAST ->
                incomeDetailList(
                    facts, AdvisorPeriod.CYCLE, lang
                ) + expenseDetailList(
                    facts, AdvisorPeriod.CYCLE, lang
                )
            AdvisorIntent.COMPARE ->
                incomeDetailList(
                    facts, AdvisorPeriod.CYCLE, lang,
                    Triple(
                        "This cycle income details:",
                        "এই cycle-এর আয়ের বিবরণ:",
                        "Ei cycle er ay er details:"
                    )
                ) + expenseDetailList(
                    facts, AdvisorPeriod.CYCLE, lang,
                    header = Triple(
                        "This cycle expense details:",
                        "এই cycle-এর খরচের বিবরণ:",
                        "Ei cycle er khoroch er details:"
                    )
                ) + incomeDetailList(
                    facts, AdvisorPeriod.PREV_CYCLE, lang,
                    Triple(
                        "Last cycle income details:",
                        "আগের cycle-এর আয়ের বিবরণ:",
                        "Ager cycle er ay er details:"
                    )
                ) + expenseDetailList(
                    facts, AdvisorPeriod.PREV_CYCLE, lang,
                    header = Triple(
                        "Last cycle expense details:",
                        "আগের cycle-এর খরচের বিবরণ:",
                        "Ager cycle er khoroch er details:"
                    )
                )
            AdvisorIntent.WEEKEND -> expenseDetailList(
                facts, AdvisorPeriod.CYCLE, lang,
                override = facts.weekendBreakdown,
                header = Triple(
                    "Weekend expense details:",
                    "ছুটির দিনের খরচের বিবরণ:",
                    "Weekend khoroch er details:"
                )
            )
            AdvisorIntent.INSIGHT ->
                incomeDetailList(
                    facts, AdvisorPeriod.CYCLE, lang
                ) + expenseDetailList(
                    facts, AdvisorPeriod.CYCLE, lang
                ) + detailList(
                    facts, lang,
                    Triple(
                        "Budget details:", "Budget-এর বিবরণ:",
                        "Budget er details:"
                    ),
                    facts.budgetDetails
                ) + detailList(
                    facts, lang,
                    Triple(
                        "Loan/debt details:", "ঋণের বিবরণ:",
                        "Loan/debt er details:"
                    ),
                    facts.debtDetails
                ) + detailList(
                    facts, lang,
                    Triple(
                        "Bill details:", "Bill-এর বিবরণ:",
                        "Bill er details:"
                    ),
                    facts.billDetails
                )
            else -> ""
        }
        return baseAnswer + details
    }

    // ------------------------------------------------------- classify core

    private enum class Lang { EN, BN, BANGLISH }

    private fun tokensOf(q: String): Set<String> =
        Regex("[a-z]+").findAll(q).map { it.value }.toSet()

    private fun detectIntent(
        q: String,
        tokens: Set<String>,
        fuzzy: Boolean
    ): AdvisorIntent? = when {
        hasAny(q, tokens, topCategoryWords, fuzzy) ->
            AdvisorIntent.TOP_CATEGORY
        hasAny(q, tokens, weekendWords, fuzzy) -> AdvisorIntent.WEEKEND
        hasAny(q, tokens, compareWords, fuzzy) -> AdvisorIntent.COMPARE
        hasAny(q, tokens, forecastWords, fuzzy) -> AdvisorIntent.FORECAST
        hasAny(q, tokens, goalWords, fuzzy) -> AdvisorIntent.GOALS
        hasAny(q, tokens, debtWords, fuzzy) ||
            (tokens.any { tokenMatches(it, "card", fuzzy) } &&
                tokens.any { tokenMatches(it, "due", fuzzy) }) ->
            AdvisorIntent.DEBTS
        hasAny(q, tokens, billWords, fuzzy) -> AdvisorIntent.BILLS
        // An explicit suggestion ask ("kivabe save korbo",
        // "suggestion dao") beats the generic savings/budget
        // words inside it; specific intents above still win.
        hasAny(q, tokens, insightWords, fuzzy) -> AdvisorIntent.INSIGHT
        hasAny(q, tokens, budgetWords, fuzzy) -> AdvisorIntent.BUDGET
        hasAny(q, tokens, savingsWords, fuzzy) -> AdvisorIntent.SAVINGS
        hasAny(q, tokens, balanceWords, fuzzy) -> AdvisorIntent.BALANCE
        hasAny(q, tokens, incomeWords, fuzzy) -> AdvisorIntent.INCOME
        hasAny(q, tokens, spendingWords, fuzzy) -> AdvisorIntent.SPENDING
        hasAny(q, tokens, helpWords, fuzzy) -> AdvisorIntent.HELP
        hasAny(q, tokens, greetingWords, fuzzy) -> AdvisorIntent.GREETING
        else -> null
    }

    /**
     * Keyword match: single Latin words match whole tokens (a trailing
     * "*" makes it a prefix), phrases and Bangla words match as
     * substrings of the normalised question.
     *
     * Typo tolerance: repeated letters are collapsed on both sides
     * ("khorochh" = "khoroch", "heello" = "hello") and common
     * misspellings are canonicalised ("balence" -> "balance",
     * "budjet" -> "budget", "lone" -> "loan", "selary" -> "salary");
     * those count as exact. With [fuzzy] on, Latin keywords also
     * match within a small edit distance (see [tokenMatches]).
     * Short keywords (4 letters or fewer: "emi", "ay", "bill",
     * "goal") stay exact-only so they cannot swallow other words.
     */
    private fun hasAny(
        q: String,
        tokens: Set<String>,
        words: List<String>,
        fuzzy: Boolean = false
    ): Boolean =
        words.any { word ->
            when {
                word.endsWith("*") -> {
                    val stem = word.dropLast(1)
                    tokens.any { stemMatches(it, stem, fuzzy) }
                }
                word.all { it in 'a'..'z' } ->
                    tokens.any { tokenMatches(it, word, fuzzy) }
                ' ' in word && word.all { it in 'a'..'z' || it == ' ' } ->
                    word in q || (fuzzy && word.split(' ').all { part ->
                        tokens.any { tokenMatches(it, part, fuzzy = true) }
                    })
                else -> word in q
            }
        }

    /** Canonical form: collapse repeated letters, fix known typos. */
    private fun canonical(word: String): String {
        fun collapse(value: String): String = buildString {
            for (c in value) {
                if (isEmpty() || last() != c) append(c)
            }
        }
        val collapsed = collapse(word)
        // Collapse the corrected word too, so "weak" -> "week" and
        // the keyword "week" land on the same canonical form.
        return collapse(misspellings[collapsed] ?: misspellings[word]
            ?: collapsed)
    }

    private fun tokenMatches(
        token: String,
        keyword: String,
        fuzzy: Boolean
    ): Boolean {
        val t = canonical(token)
        val k = canonical(keyword)
        if (t == k) return true
        if (!fuzzy) return false
        // Real Banglish minimal pairs are not typos of each
        // other: "gelam" (I went, "uber e gelam vara 280")
        // must never fuzzy-match "pelam" (I got) and flip a
        // fare expense to income; "nilam" (took) and "dilam"
        // (gave) are opposite directions too.
        if ((t == "gelam" && k == "pelam") ||
            (t == "pelam" && k == "gelam") ||
            (t == "nilam" && k == "dilam") ||
            (t == "dilam" && k == "nilam")
        ) return false
        // Short words are exact-only: "same" must not become "save",
        // "bell" must not become "bill".
        val limit = when {
            k.length <= 4 -> return false
            k.length <= 7 -> 1
            else -> 2
        }
        if (abs(t.length - k.length) > limit) return false
        val distance = editDistance(t, k, limit)
        if (distance > limit) return false
        // A wrong first letter is only forgiven for a single edit.
        return t.first() == k.first() || distance == 1
    }

    private fun stemMatches(
        token: String,
        stem: String,
        fuzzy: Boolean
    ): Boolean {
        val t = canonical(token)
        val s = canonical(stem)
        if (t.startsWith(s)) return true
        if (!fuzzy) return false
        // "budjet"/"budjets" against the "budget" stem, "expence"
        // against "expense": compare the stem-length head of the
        // token (or the whole token when it is shorter).
        val head = if (t.length > s.length) t.take(s.length) else t
        return tokenMatches(head, s, fuzzy = true)
    }

    /** Damerau (optimal string alignment) distance, capped. */
    private fun editDistance(a: String, b: String, limit: Int): Int {
        val rows = a.length + 1
        val cols = b.length + 1
        val d = Array(rows) { IntArray(cols) }
        for (i in 0 until rows) d[i][0] = i
        for (j in 0 until cols) d[0][j] = j
        for (i in 1 until rows) {
            var rowMin = Int.MAX_VALUE
            for (j in 1 until cols) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var best = minOf(
                    d[i - 1][j] + 1,
                    d[i][j - 1] + 1,
                    d[i - 1][j - 1] + cost
                )
                if (i > 1 && j > 1 &&
                    a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]
                ) {
                    best = minOf(best, d[i - 2][j - 2] + 1)
                }
                d[i][j] = best
                if (best < rowMin) rowMin = best
            }
            if (rowMin > limit) return limit + 1
        }
        return d[a.length][b.length]
    }

    /**
     * Common misspellings and transliteration variants, keyed by
     * their collapsed form (see [canonical]).
     */
    private val misspellings = mapOf(
        "balence" to "balance", "balnce" to "balance",
        "balanse" to "balance", "balans" to "balance",
        "budjet" to "budget", "buget" to "budget",
        "budgt" to "budget", "bajet" to "budget",
        "lone" to "loan", "loen" to "loan",
        "selary" to "salary", "salery" to "salary",
        "selery" to "salary", "beton" to "salary",
        "incom" to "income", "incme" to "income",
        "expence" to "expense", "expanse" to "expense",
        "expnse" to "expense",
        "kharoch" to "khoroch", "khoroc" to "khoroch",
        "koroch" to "khoroch", "khorcha" to "khoroch",
        "sonchoy" to "sanchoy", "sancoy" to "sanchoy",
        "sanchai" to "sanchoy",
        "tka" to "taka", "tak" to "taka",
        "mas" to "mash", "mase" to "mashe",
        "bil" to "bill", "bils" to "bill",
        "gaol" to "goal", "crad" to "card", "deu" to "due",
        "weak" to "week", "mont" to "month",
        "lakhs" to "lakh", "lac" to "lakh",
        "kinlm" to "kinlam", "kinchi" to "kinechi",
        "kineci" to "kinechi", "pelm" to "pelam",
        "peyesi" to "peyechi", "peichi" to "peyechi",
        "nagod" to "nagad", "roket" to "rocket",
        "upai" to "upay", "bnak" to "bank",
        "ajkee" to "ajke", "todai" to "today",
        // Banglish spelling variants people actually type.
        // Keys are the collapsed form (see canonical()).
        "kharcha" to "khoroch",
        "kharca" to "khoroch", "koroc" to "khoroch",
        "diyesi" to "diyechi", "diechi" to "diyechi",
        "disi" to "diyechi", "dilum" to "dilam",
        "pathaisi" to "pathiyechi", "pathiyesi" to "pathiyechi",
        "pathaichi" to "pathiyechi",
        "dhukse" to "dhukeche", "dhukche" to "dhukeche",
        "dhuklo" to "dhukeche",
        "bajar" to "bazar",
        "bhara" to "vara",
        "ricarge" to "recharge", "rechrge" to "recharge",
        "lon" to "loan", "ferod" to "ferot", "phirot" to "ferot",
        "selari" to "salary",
        "gotokale" to "gotokal",
        "porsu" to "porshu", "porso" to "porshu",
        "sugestion" to "suggestion", "sajeson" to "suggestion",
        "poramosho" to "poramorsho",
        "kivabey" to "kivabe",
        "kemne" to "kivabe", "osudh" to "medicine",
        "kapor" to "clothes",
        "intrest" to "interest", "interst" to "interest",
        "intarnet" to "internet", "internat" to "internet",
        "lanch" to "launch", "launc" to "launch"
    )

    private fun detectPeriod(q: String, tokens: Set<String>): AdvisorPeriod {
        // Exact period words win over fuzzy ones ("last month" must
        // not become a week because "month" is near "week" stems).
        for (fuzzy in listOf(false, true)) {
            when {
                hasAny(q, tokens, yesterdayWords, fuzzy) ->
                    return AdvisorPeriod.YESTERDAY
                hasAny(q, tokens, weekWords, fuzzy) ->
                    return AdvisorPeriod.WEEK
                hasAny(q, tokens, prevWords, fuzzy) ->
                    return AdvisorPeriod.PREV_CYCLE
                hasAny(q, tokens, todayWords, fuzzy) ->
                    return AdvisorPeriod.TODAY
            }
        }
        return AdvisorPeriod.CYCLE
    }

    private fun followUpPeriod(
        q: String,
        tokens: Set<String>,
        previousIntent: AdvisorIntent?
    ): AdvisorPeriod? {
        if (previousIntent == null) return null
        if (previousIntent in setOf(
                AdvisorIntent.GREETING, AdvisorIntent.HELP,
                AdvisorIntent.UNKNOWN, AdvisorIntent.RECORD_STATEMENT,
                AdvisorIntent.FEATURE_HELP, AdvisorIntent.ACTION
            )
        ) return null
        val wordCount = q.split(Regex("\\s+")).count { it.isNotBlank() }
        if (wordCount > 6) return null
        // A real keyword means it is a fresh question, not a follow-up.
        if (hasAny(q, tokens, strongIntentWords, fuzzy = true)) return null
        val period = detectPeriod(q, tokens)
        if (period == AdvisorPeriod.CYCLE &&
            !hasAny(q, tokens, cycleWords, fuzzy = true)
        ) return null
        val hasConnector = hasAny(q, tokens, followUpConnectors, fuzzy = true) ||
            period != AdvisorPeriod.CYCLE
        return if (hasConnector) period else null
    }

    private fun isQuestion(q: String, tokens: Set<String>): Boolean {
        if ('?' in q || '？' in q) return true
        if (hasAny(q, tokens, questionWords, fuzzy = true)) return true
        // Bangla question words must stand alone: as substrings, কি
        // would match inside কিনেছি ("bought") and block statements.
        val banglaTokens = q.split(Regex("[\\s?।,.!]+")).toSet()
        return banglaQuestionWords.any { it in banglaTokens }
    }

    /**
     * Which earlier record statement this message refers to.
     * A correction may name an older proposal, not the latest
     * one: "age je add 10 bkash salary oita 10k hobe" after two
     * loan statements still corrects the salary, never the
     * loan. Distinguishing words (category, wallet, person,
     * loan direction, the old amount) score each statement;
     * the best score wins, ties go to the most recent, and a
     * message naming nothing distinguishing ("nah bkash a add
     * koro" aside, a bare amount, "abar dao") keeps the latest
     * statement, exactly as before.
     */
    fun targetedPreviousStatement(
        question: String,
        statements: List<String>
    ): String? {
        if (statements.isEmpty()) return null
        val wanted = distinguishingTokens(question)
        if (wanted.isEmpty()) return statements.last()
        // An amount follow-up naming no item/category/person
        // ("5000 tk diye kinechi" after "ami ajk ghori
        // kinechi") completes the latest statement when that
        // one is still waiting for its amount (no digits of
        // its own) - it must not be stolen by an older
        // proposal that merely shares the amount/verb, which
        // lost the watch's Shopping category.
        val weakWanted = setOf(
            "diyechi", "dilam", "disi", "diye", "niyechi",
            "nilam", "nisi", "pelam", "peyechi", "korechi",
            "korlam", "kinlam", "kinechi", "ferot",
            "porishodh", "shodh", "income", "expense",
            "khoroch", "kharcha", "ay"
        )
        if (question.any { it.isDigit() } &&
            wanted.all {
                it.all { c -> c.isDigit() } || it in weakWanted
            } &&
            statements.last().none { it.isDigit() }
        ) {
            return statements.last()
        }
        var best: String? = null
        var bestScore = 0
        for (statement in statements) {
            val present = distinguishingTokens(statement)
            var score = 0
            for (token in wanted) {
                if (token in present) {
                    // Category/wallet/person words identify a
                    // proposal most strongly; a bare number or
                    // a common direction verb (diyechi/niyechi,
                    // shared by every loan) only weakly, so
                    // "jihad er ta ferot diyechi" targets
                    // Jihad's loan, not Imran's.
                    score += if (
                        token.all { it.isDigit() } ||
                        token in setOf(
                            "diyechi", "dilam", "disi", "niyechi",
                            "nilam", "nisi", "pelam", "peyechi",
                            "korechi", "korlam", "kinlam", "kinechi",
                            "ferot", "porishodh", "shodh"
                        )
                    ) {
                        1
                    } else {
                        2
                    }
                }
            }
            // >= so a tie keeps the most recent statement.
            if (score > 0 && score >= bestScore) {
                bestScore = score
                best = statement
            }
        }
        return best ?: statements.last()
    }

    /** Content tokens of a statement, synonyms folded. */
    private fun distinguishingTokens(text: String): Set<String> {
        val filler = setOf(
            "age", "je", "oita", "eta", "eita", "oi", "ei", "ta",
            "ti", "hobe", "chilo", "hocche", "na", "nah", "naah",
            "naa", "add", "koro", "koren", "kore", "dao", "din",
            "den", "abar", "option", "ashe", "aseni", "ase", "ni",
            "nei", "taka", "tk", "bdt", "k", "hajar", "hazar",
            "lakh", "lac", "thousand", "crore", "koti", "please",
            "plz", "er", "theke", "kache", "ke", "ami", "amar",
            "tumi", "apni", "ajk", "ajke", "gotokal", "record",
            "save", "entry", "card", "button", "dekhao", "pathao",
            "again", "show", "repeat", "a", "e", "te", "mane",
            "actually", "sorry", "vul", "bhul"
        )
        val synonyms = mapOf(
            "beton" to "salary", "bikash" to "bkash",
            "nogod" to "cash", "loan" to "dhar",
            "বেতন" to "salary", "বিকাশ" to "bkash",
            "ধার" to "dhar", "নগদ" to "cash"
        )
        val normalized =
            DecimalText.normalizeDigits(text).lowercase()
        return Regex("[a-z0-9]+|[\u0980-\u09FF]+")
            .findAll(normalized)
            .map { synonyms[it.value] ?: it.value }
            .filter { it !in filler && it.length >= 2 }
            .toSet()
    }

    /**
     * "add option ashe ni abar dao" / "abar dekhao": show the
     * targeted proposal's Add/Allow card again, unchanged.
     * The previous statement is the one
     * [targetedPreviousStatement] picked, so after correcting
     * the salary this repeats the corrected salary, not an
     * intervening loan. Null when this is not a repeat request
     * or the previous text holds no proposal to repeat.
     */
    private fun repeatProposalClassification(
        raw: String,
        q: String,
        tokens: Set<String>,
        currency: String,
        previousStatement: String?,
        memory: AiMemory?,
        banglish: Boolean
    ): AdvisorClassification? {
        if (!isRepeatProposalRequest(q, tokens)) return null
        if (previousStatement.isNullOrBlank()) {
            return AdvisorClassification(
                intent = AdvisorIntent.UNKNOWN,
                banglish = banglish
            )
        }
        val previousQ =
            DecimalText.normalizeDigits(previousStatement).lowercase()
        val previous = statementParse(
            previousStatement, previousQ, tokensOf(previousQ),
            currency, memory
        ) ?: return null
        val period = detectPeriod(previousQ, tokensOf(previousQ))
        val repeatedBanglish = banglish ||
            isBanglish(previousStatement)
        previous.candidate?.let { candidate ->
            return AdvisorClassification(
                intent = AdvisorIntent.RECORD_STATEMENT,
                period = period,
                candidate = AiMemoryEngine.applyToCandidate(
                    memory, candidate
                ).copy(
                    type = candidate.type,
                    walletHint = candidate.walletHint,
                    categoryHint = candidate.categoryHint,
                    amountMinor = candidate.amountMinor
                ),
                banglish = repeatedBanglish,
                repeated = true
            )
        }
        previous.pending?.let { pending ->
            return AdvisorClassification(
                intent = AdvisorIntent.RECORD_STATEMENT,
                period = period,
                banglish = repeatedBanglish,
                pending = pending,
                repeated = true
            )
        }
        return null
    }

    private fun isRepeatProposalRequest(
        q: String,
        tokens: Set<String>
    ): Boolean {
        // A repeat request carries no new amount; "abar 500
        // dao" is a statement/correction of its own.
        if (q.any { it.isDigit() }) return false
        val phrases = listOf(
            "abar dao", "abar dekhao", "abar pathao", "abar add",
            "add option", "option ashe ni", "option aseni",
            "option ase ni", "add ashe ni", "add aseni",
            "card ashe ni", "card aseni", "show again",
            "send again", "repeat koro", "abar bolo",
            "আবার দাও", "আবার দেখাও"
        )
        if (phrases.any { it in q }) return true
        return "abar" in tokens && tokens.any {
            it in setOf(
                "add", "dao", "dekhao", "pathao", "option", "card"
            )
        }
    }

    /**
     * Wallet-only correction of the previous statement:
     * "nah bkash a add koro", "bkash a add koro", "na, nagad e",
     * and the same correction said as a plain fact about the
     * pending money: "bkash a peyechi taka ta" after a salary
     * amount was already given. The earlier type/category/amount
     * are kept exactly; only the wallet changes, and the reply
     * is the permission card again - never a fresh statement
     * asking for the amount. A fresh statement naming its own
     * item ("bkash a bazar korechi 500") is not this, and
     * "bkash wallet add koro" stays a create-wallet action.
     */
    private fun walletCorrectionClassification(
        raw: String,
        q: String,
        tokens: Set<String>,
        currency: String,
        previousStatement: String?,
        memory: AiMemory?,
        banglish: Boolean
    ): AdvisorClassification? {
        if (previousStatement.isNullOrBlank()) return null
        if (tokens.size > 7) return null
        val wallet = walletHint(q, tokens) ?: return null
        val startsWithNo = q.trimStart().let {
            it.startsWith("nah ") || it.startsWith("nah,") ||
                it.startsWith("naah ") || it.startsWith("naah,") ||
                it.startsWith("naa ") || it.startsWith("naa,") ||
                it.startsWith("na ") || it.startsWith("na,") ||
                it.startsWith("না ") || it.startsWith("না,")
        }
        val addIntent = hasAny(q, tokens, addIntentWords, fuzzy = true)
        val locative = tokens.any { it in setOf("a", "e", "te", "এ", "তে") }
        if (!startsWithNo && !addIntent && !locative) return null
        // Creating a wallet is an action, not a correction,
        // unless the user is explicitly correcting ("nah ...").
        if ("wallet" in tokens && !startsWithNo) return null
        if (hasAny(
                q, tokens,
                listOf(
                    "budget", "goal", "bill", "category",
                    "delete", "muche", "record"
                ),
                fuzzy = true
            )
        ) return null
        // Only wallet/filler/amount words may appear; naming an
        // item or a different category means a fresh statement
        // of its own. A bare direction verb about the pending
        // money is still a correction, though: "bkash a peyechi
        // taka ta" names no new item, it only says where the
        // already-stated amount landed.
        val previousQ =
            DecimalText.normalizeDigits(previousStatement).lowercase()
        val previous = statementParse(
            previousStatement, previousQ, tokensOf(previousQ),
            currency, memory
        ) ?: return null
        val previousCategory = previous.candidate?.categoryHint
            ?: previous.pending?.categoryHint
        val filler = setOf(
            "nah", "naah", "naa", "na", "chilo", "a", "e", "te",
            "add", "koro", "koren",
            "kore", "dao", "din", "den", "eita", "eta", "please",
            "plz", "tk", "taka", "bdt", "hajar", "hazar", "lakh",
            "lac", "k", "thousand", "crore", "koti", "jog",
            "save", "entry", "likhe", "rakho", "bkash", "bikash",
            "kash", "b", "nagad", "rocket", "upay", "bank",
            "cash", "nogod", "card",
            // "taka ta" / "ei taka" - pointing at the pending money.
            "ta", "ti", "ei", "oi", "ekhane", "okhane", "sekhane",
            // Bare direction verbs with no item of their own.
            "peyechi", "pelam", "paichi", "paisi", "pailam",
            "peyesi", "peichi", "received", "got", "ashche",
            "ashlo", "eseche", "esheche", "dhukeche", "hoyeche",
            "holo", "diyechi", "dilam", "disi", "paid", "sent",
            "pathiyechi", "pathalam", "kinechi", "kinlam", "kinsi"
        ) + if (previousCategory == "Salary") {
            // Restating the same category is not a new statement:
            // "bkash a salary peyechi" after a salary amount.
            setOf("salary", "beton")
        } else {
            emptySet()
        }
        if (tokens.any { token ->
                token !in filler && token.any { it.isLetter() }
            }
        ) return null
        val amounts = extractAmountsMinor(q, currency)
        val candidate = when {
            previous.candidate != null -> previous.candidate.copy(
                amountMinor = amounts.lastOrNull()
                    ?: previous.candidate.amountMinor,
                walletHint = wallet
            )
            previous.pending != null && amounts.isNotEmpty() ->
                ParsedCandidate(
                    type = previous.pending.type,
                    amountMinor = amounts.last(),
                    currency = currency,
                    walletHint = wallet,
                    categoryHint = previous.pending.categoryHint,
                    flowDirection = previous.pending.flowDirection,
                    loanKind = previous.pending.loanKind,
                    note = previous.pending.note ?: raw.take(200),
                    source = "LOCAL"
                )
            previous.pending != null -> return AdvisorClassification(
                intent = AdvisorIntent.RECORD_STATEMENT,
                period = detectPeriod(previousQ, tokensOf(previousQ)),
                banglish = banglish || isBanglish(previousStatement),
                pending = previous.pending.copy(walletHint = wallet),
                corrected = true
            )
            else -> return null
        }
        return AdvisorClassification(
            intent = AdvisorIntent.RECORD_STATEMENT,
            period = detectPeriod(previousQ, tokensOf(previousQ)),
            candidate = AiMemoryEngine.applyToCandidate(
                memory, candidate
            ).copy(walletHint = wallet),
            banglish = banglish || isBanglish(previousStatement),
            corrected = true
        )
    }

    /**
     * Amount correction for the previous statement:
     * "10tk na 10000 tk", "na, 10 hajar", "sorry 10000",
     * "10000 hobe". The earlier type/category/wallet are kept;
     * only the amount changes. Null when this is not a
     * correction or there is no statement to correct.
     */
    private fun correctionClassification(
        raw: String,
        q: String,
        tokens: Set<String>,
        currency: String,
        previousStatement: String?,
        memory: AiMemory?,
        banglish: Boolean
    ): AdvisorClassification? {
        if (previousStatement.isNullOrBlank()) return null
        if (tokens.size > 8) return null
        // A fresh entity/action request is not a correction:
        // "budget 5000 hobe" must not rewrite a salary record.
        if (hasAny(
                q, tokens,
                listOf(
                    "budget", "wallet", "goal", "bill", "category",
                    "delete", "muche", "record"
                ),
                fuzzy = true
            )
        ) return null
        val amounts = extractAmountsMinor(q, currency)
        if (amounts.isEmpty()) return null
        val naBetween = amounts.size >= 2 &&
            Regex("""[0-9][^0-9]*\bna\b[^0-9]*[0-9]""")
                .containsMatchIn(q)
        val marker = naBetween ||
            q.trimStart().startsWith("na ") ||
            q.trimStart().startsWith("na,") ||
            q.trimStart().startsWith("nah ") ||
            q.trimStart().startsWith("nah,") ||
            q.trimStart().startsWith("naah ") ||
            q.trimStart().startsWith("naah,") ||
            q.trimStart().startsWith("naa ") ||
            q.trimStart().startsWith("naa,") ||
            hasAny(
                q, tokens,
                listOf(
                    "sorry", "vul", "bhul", "wrong", "actually",
                    "correction", "hobe", "ভুল"
                ),
                fuzzy = true
            )
        if (!marker) return null
        val correctedAmount = amounts.last()
        val previousQ =
            DecimalText.normalizeDigits(previousStatement).lowercase()
        val previous = statementParse(
            previousStatement, previousQ, tokensOf(previousQ),
            currency, memory
        ) ?: return null
        // An explicit type in the correction wins over the
        // earlier parse: "eita 2500 tk income hobe" after a
        // gift read as expense is INCOME, never the old
        // expense with a new amount. Both type words present
        // ("khoroch na income hobe"): the later one is the
        // correction. A named wallet/category likewise wins.
        val orderedTokens = Regex("[a-z]+").findAll(q)
            .map { it.value }.toList()
        val lastIncomeWord = listOf("income", "ay", "aay")
            .maxOf { orderedTokens.lastIndexOf(it) }
        val lastExpenseWord = listOf(
            "expense", "khoroch", "kharcha", "khorcha"
        ).maxOf { orderedTokens.lastIndexOf(it) }
        val giftDirection = GiftDirection.detect(q)
        val explicitType = when {
            giftDirection != null -> giftDirection.type
            lastIncomeWord > lastExpenseWord &&
                lastIncomeWord >= 0 -> "INCOME"
            lastExpenseWord > lastIncomeWord &&
                lastExpenseWord >= 0 -> "EXPENSE"
            else -> null
        }
        val previousType = previous.candidate?.type
            ?: previous.pending?.type ?: return null
        val correctedType = explicitType ?: previousType
        val previousCategory = previous.candidate?.categoryHint
            ?: previous.pending?.categoryHint
        // Category follows the corrected type: the expense
        // Gifts & Charity becomes the income Gift (and back);
        // a category with no counterpart of the new type is
        // dropped rather than saved under the wrong type.
        val counterpart = when (previousCategory) {
            "Gifts & Charity" -> "Gift"
            "Gift" -> "Gifts & Charity"
            "Interest", "Other" -> previousCategory
            else -> null
        }
        val correctedCategory = giftDirection?.category
            ?: categoryHint(q, tokens, correctedType)
            ?: if (correctedType == previousType) {
                previousCategory
            } else {
                counterpart
            }
        val correctedWallet = walletHint(q, tokens)
            ?: previous.candidate?.walletHint
            ?: previous.pending?.walletHint
        val candidate = when {
            previous.candidate != null -> previous.candidate.copy(
                type = correctedType,
                amountMinor = correctedAmount,
                walletHint = correctedWallet,
                categoryHint = correctedCategory,
                flowDirection = previous.candidate.flowDirection
                    .takeIf { correctedType == "TRANSFER" },
                loanKind = previous.candidate.loanKind
                    .takeIf { correctedType == "TRANSFER" }
            )
            previous.pending != null -> ParsedCandidate(
                type = correctedType,
                amountMinor = correctedAmount,
                currency = currency,
                walletHint = correctedWallet,
                categoryHint = correctedCategory,
                flowDirection = previous.pending.flowDirection
                    .takeIf { correctedType == "TRANSFER" },
                loanKind = previous.pending.loanKind
                    .takeIf { correctedType == "TRANSFER" },
                note = previous.pending.note ?: raw.take(200),
                source = "LOCAL"
            )
            else -> return null
        }
        return AdvisorClassification(
            intent = AdvisorIntent.RECORD_STATEMENT,
            period = detectPeriod(previousQ, tokensOf(previousQ)),
            // Learned memory fills gaps only; the explicit
            // correction the user just typed always wins.
            candidate = AiMemoryEngine.applyToCandidate(
                memory, candidate
            ).copy(
                type = candidate.type,
                walletHint = candidate.walletHint,
                categoryHint = candidate.categoryHint
            ),
            banglish = banglish || isBanglish(previousStatement),
            corrected = true
        )
    }

    /**
     * Context merge for a short follow-up that only restates or
     * corrects the pending money: "30k cash salary chilo" after
     * "30k cash a add koro" (same amount + wallet, now named
     * Salary income), "salary chilo", "nah income chilo",
     * "medicine chilo", "gotokal chilo". The result is ONE
     * corrected proposal carrying the earlier amount/wallet and
     * the new type/category/date - never a second fresh record
     * for the same money. Guards: a different amount, a
     * question, an action/entity request, or a fresh item with
     * its own category and no correction marker all stay fresh
     * statements of their own.
     */
    private fun contextMergeClassification(
        raw: String,
        q: String,
        tokens: Set<String>,
        currency: String,
        previousStatement: String?,
        memory: AiMemory?,
        banglish: Boolean
    ): AdvisorClassification? {
        if (previousStatement.isNullOrBlank()) return null
        if (tokens.size > 8) return null
        if (isQuestion(q, tokens)) return null
        if ("wallet" in tokens || hasAny(
                q, tokens,
                listOf(
                    "budget", "goal", "delete", "muche",
                    "category"
                ),
                fuzzy = true
            )
        ) return null
        val previousQ =
            DecimalText.normalizeDigits(previousStatement).lowercase()
        val previous = statementParse(
            previousStatement, previousQ, tokensOf(previousQ),
            currency, memory
        ) ?: return null
        val previousCandidate = previous.candidate
        val previousPending = previous.pending
        if (previousCandidate == null && previousPending == null) {
            return null
        }
        val previousType = previousCandidate?.type
            ?: previousPending!!.type
        val previousCategory = previousCandidate?.categoryHint
            ?: previousPending?.categoryHint
        val previousWallet = previousCandidate?.walletHint
            ?: previousPending?.walletHint

        val marker = tokens.any {
            it in setOf(
                "na", "nah", "naah", "naa", "chilo", "hobe",
                "hocche", "actually", "mane", "eta", "eita"
            )
        } || "ভুল" in q || "ছিল" in q
        val amounts = extractAmountsMinor(q, currency)
        if (previousCandidate != null && amounts.isNotEmpty() &&
            amounts.last() != previousCandidate.amountMinor
        ) return null
        // "gift peyechi ami" after the same gift was read as
        // an expense: an unmarked direction restatement of
        // the SAME gift proposal (amount already given), not
        // a fresh pending record asking for the amount again.
        val giftDirection = GiftDirection.detect(q)
        val giftRestatement = giftDirection != null &&
            previousCategory in setOf("Gift", "Gifts & Charity")
        if (amounts.isEmpty() && !marker && !giftRestatement) {
            return null
        }

        val newWallet = walletHint(q, tokens)
        val incomeSignal = hasAny(q, tokens, incomeVerbs, fuzzy = true) ||
            hasAny(q, tokens, incomeNouns, fuzzy = true)
        val expenseSignal = hasAny(
            q, tokens, expenseVerbs, fuzzy = true
        ) || hasAny(q, tokens, expenseNouns, fuzzy = true)
        // "khoroch na income chilo": both type words appear, the
        // later explicit one is the correction.
        val orderedTokens = Regex("[a-z]+").findAll(q)
            .map { it.value }.toList()
        // List has no lastIndexOfAny (that is CharSequence);
        // scan each word's last position and take the max.
        val lastIncomeWord = listOf(
            "salary", "beton", "income", "ay", "bonus"
        ).maxOf { orderedTokens.lastIndexOf(it) }
        val lastExpenseWord = listOf(
            "khoroch", "kharcha", "expense"
        ).maxOf { orderedTokens.lastIndexOf(it) }
        val mergeLoan = LoanDirection.detect(q)
        val newType = when {
            mergeLoan != null -> mergeLoan.type
            giftDirection != null -> giftDirection.type
            "transfer" in tokens -> "TRANSFER"
            incomeSignal && !expenseSignal -> "INCOME"
            expenseSignal && !incomeSignal -> "EXPENSE"
            lastIncomeWord > lastExpenseWord &&
                lastIncomeWord >= 0 -> "INCOME"
            lastExpenseWord > lastIncomeWord &&
                lastExpenseWord >= 0 -> "EXPENSE"
            else -> null
        }
        val newCategory = mergeLoan?.category
            ?: giftDirection?.category
            ?: categoryHint(q, tokens, newType ?: previousType)
        val newDate = LocalTextParser.dateMillisIn(raw)
        // An amount alone still completes a pending
        // statement ("ami phone kinechi" -> "25000 taka
        // diye"): it carries no type/category/wallet of
        // its own, so it must not be turned away here.
        if (newType == null && newCategory == null &&
            newWallet == null && newDate == null &&
            !(previousPending != null && amounts.isNotEmpty())
        ) return null

        if (!marker && !giftRestatement) {
            // Unmarked restatement only merges when it fills a
            // gap in the pending proposal (no category yet, or
            // the type was a default guess) or repeats it
            // exactly; a fresh item of its own stays fresh.
            val exactRestatement = previousCandidate != null &&
                (amounts.lastOrNull() ==
                    previousCandidate.amountMinor ||
                    // "gift peyechi ami" after the same gift
                    // proposal: a direction restatement with
                    // no amount of its own repeats the
                    // proposal, it does not ask again.
                    (amounts.isEmpty() && giftRestatement)) &&
                (newWallet == null ||
                    newWallet == previousWallet) &&
                (newCategory == null ||
                    newCategory == previousCategory) &&
                (newType == null || newType == previousType)
            // A pending statement is only completed by an
            // unmarked follow-up that agrees with it: a fresh
            // item naming its own different category/type
            // ("bazar 500 tk" after a pending salary) is a new
            // record, not the salary amount.
            val completesPending = previousPending != null &&
                (newCategory == null ||
                    previousCategory == null ||
                    newCategory == previousCategory) &&
                (newType == null || newType == previousType)
            val fillsGap = completesPending ||
                (previousCategory == null && newCategory != null) ||
                (newType != null && newType != previousType)
            if (!exactRestatement && !fillsGap) return null
            if (newWallet != null && previousWallet != null &&
                newWallet != previousWallet
            ) return null
        }

        val period = if (newDate != null) {
            detectPeriod(q, tokens)
        } else {
            detectPeriod(previousQ, tokensOf(previousQ))
        }
        val mergedBanglish = banglish ||
            isBanglish(previousStatement)
        if (previousCandidate == null) {
            // Pending statement: an amount here completes it
            // with the corrected type/category/wallet; without
            // an amount only the pending fields change (a date
            // alone cannot ride on a pending record).
            val pending = previousPending!!
            if (amounts.isEmpty()) {
                if (newType == null && newCategory == null &&
                    newWallet == null
                ) return null
                return AdvisorClassification(
                    intent = AdvisorIntent.RECORD_STATEMENT,
                    period = period,
                    banglish = mergedBanglish,
                    pending = pending.copy(
                        type = newType ?: pending.type,
                        categoryHint = newCategory
                            ?: pending.categoryHint,
                        flowDirection = mergeLoan?.flow
                            ?: pending.flowDirection.takeIf {
                                (newType ?: pending.type) == "TRANSFER"
                            },
                        loanKind = mergeLoan?.kind
                            ?: pending.loanKind.takeIf {
                                (newType ?: pending.type) == "TRANSFER"
                            },
                        walletHint = newWallet ?: pending.walletHint
                    ),
                    corrected = true
                )
            }
            val completed = ParsedCandidate(
                type = newType ?: pending.type,
                amountMinor = amounts.last(),
                currency = currency,
                walletHint = newWallet ?: pending.walletHint,
                categoryHint = newCategory
                    ?: pending.categoryHint,
                flowDirection = mergeLoan?.flow
                    ?: pending.flowDirection.takeIf {
                        (newType ?: pending.type) == "TRANSFER"
                    },
                loanKind = mergeLoan?.kind
                    ?: pending.loanKind.takeIf {
                        (newType ?: pending.type) == "TRANSFER"
                    },
                dateMillis = newDate,
                note = raw.take(200),
                source = "LOCAL"
            )
            return AdvisorClassification(
                intent = AdvisorIntent.RECORD_STATEMENT,
                period = period,
                candidate = AiMemoryEngine.applyToCandidate(
                    memory, completed
                ).copy(
                    walletHint = completed.walletHint,
                    categoryHint = completed.categoryHint
                ),
                banglish = mergedBanglish,
                corrected = true
            )
        }
        val merged = previousCandidate.copy(
            type = newType ?: previousCandidate.type,
            categoryHint = newCategory
                ?: previousCandidate.categoryHint,
            flowDirection = mergeLoan?.flow
                ?: previousCandidate.flowDirection.takeIf {
                    (newType ?: previousCandidate.type) == "TRANSFER"
                },
            loanKind = mergeLoan?.kind
                ?: previousCandidate.loanKind.takeIf {
                    (newType ?: previousCandidate.type) == "TRANSFER"
                },
            walletHint = newWallet ?: previousCandidate.walletHint,
            dateMillis = newDate ?: previousCandidate.dateMillis,
            note = raw.take(200)
        )
        return AdvisorClassification(
            intent = AdvisorIntent.RECORD_STATEMENT,
            period = period,
            // Learned memory may fill gaps, but the explicit
            // correction the user just typed always wins.
            candidate = AiMemoryEngine.applyToCandidate(
                memory, merged
            ).copy(
                type = merged.type,
                walletHint = merged.walletHint,
                categoryHint = merged.categoryHint
            ),
            banglish = mergedBanglish,
            corrected = true
        )
    }

    /** Every scaled amount in the text, in order. */
    private fun extractAmountsMinor(
        q: String,
        currency: String
    ): List<Long> {
        val amounts = mutableListOf<Long>()
        for (match in amountRegex.findAll(q)) {
            val numberText = match.groupValues[1]
            if (numberText.isEmpty()) continue
            val parsed = DecimalText.parseAmountMinor(
                numberText, currency
            ) ?: continue
            if (parsed <= 0L) continue
            val after = q.substring(
                match.range.last + 1,
                minOf(q.length, match.range.last + 16)
            )
            val multiplier = AiAmountScale.multiplierAfter(after, numberText)
            val plain = numberText.replace(",", "")
            if (multiplier == 1L && plain.length == 4 &&
                plain.toIntOrNull() in 2000..2100
            ) continue
            amounts += parsed * multiplier
        }
        return amounts
    }

    /**
     * Pure conversation, kept short and friendly instead of the
     * capability list. A finance word in the same message means
     * it is a real question, not smalltalk.
     */
    private fun smalltalkKind(
        q: String,
        tokens: Set<String>
    ): AdvisorSmalltalk? {
        val words = q.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size > 8) return null
        if (hasAny(q, tokens, strongIntentWords, fuzzy = true)) {
            return null
        }
        val clean = q.trim().trim('.', '!', '?', ',', '।')
        fun phrase(vararg phrases: String): Boolean =
            phrases.any { it in q }
        return when {
            // Language questions are conversation, never a
            // finance/record question: "Bangla bolte paro?",
            // "banglay bolo", "can you speak Bangla?".
            phrase(
                "bangla bolte paro", "bangla bolte paren",
                "banglay bolte paro", "bangla te bolte paro",
                "banglate bolte paro", "bangla bujho",
                "bangla bujhen", "bangla bujhte paro",
                "banglish bolte paro", "banglish bujho",
                "banglay bolo", "bangla te bolo",
                "banglate bolo", "banglish e bolo",
                "banglish bolo", "english bolte paro",
                "kotha bolte paro",
                "can you speak bangla", "can you speak bengali",
                "do you speak bangla", "do you speak bengali",
                "speak bangla", "speak bengali",
                "বাংলা বলতে পারো", "বাংলা বলতে পারেন",
                "বাংলা বুঝো", "বাংলায় বলো", "বাংলাতে বলো"
            ) -> AdvisorSmalltalk.LANGUAGE_ABILITY
            phrase(
                "tomar nam ki", "tomar naam ki", "apnar nam ki",
                "what is your name", "what's your name",
                "তোমার নাম কী", "আপনার নাম কী"
            ) -> AdvisorSmalltalk.NAME
            phrase(
                "tumi ke", "apni ke", "who are you",
                "তুমি কে", "আপনি কে"
            ) -> AdvisorSmalltalk.IDENTITY
            phrase(
                "ki khobor", "ki khobr", "khobor ki", "kemon acho",
                "kemon asen", "kamon acho", "ki obostha",
                "how are you", "whats up", "what's up",
                "কী খবর", "কি খবর", "কেমন আছো", "কেমন আছেন"
            ) -> AdvisorSmalltalk.HOW_ARE_YOU
            phrase(
                "ami valo achi", "valo achi", "bhalo achi",
                "ami thik achi", "thik achi", "ami valo",
                "ami bhalo", "alhamdulillah", "i am fine",
                "i'm fine", "im fine", "i am good",
                "ভালো আছি", "আমি ভালো"
            ) || clean in setOf("valo", "bhalo", "ভালো") ->
                AdvisorSmalltalk.IM_FINE
            phrase(
                "dhonnobad", "thank you", "thanks", "shukriya",
                "ধন্যবাদ"
            ) -> AdvisorSmalltalk.THANKS
            phrase(
                "allah hafez", "khoda hafez", "good night",
                "shuvo ratri", "বিদায়"
            ) || clean == "bye" -> AdvisorSmalltalk.BYE
            clean in setOf(
                "ok", "okay", "accha", "acha", "thik ache",
                "bujhlam", "hmm", "ha", "hya", "ji",
                "আচ্ছা", "ঠিক আছে", "বুঝলাম"
            ) -> AdvisorSmalltalk.ACK
            else -> null
        }
    }

    private data class StatementParse(
        val candidate: ParsedCandidate? = null,
        val pending: PendingRecord? = null
    )

    /**
     * Memory commands and teaching: forget, "what do you
     * remember?", and explicit lessons ("mone rekho ...",
     * "cha mane Tea & Snacks category"). Returns intent to what
     * was learned (null when only asking).
     */
    private fun memoryIntent(
        q: String,
        tokens: Set<String>,
        raw: String,
        memory: AiMemory?
    ): Pair<AdvisorIntent, String?>? {
        if (hasAny(q, tokens, forgetWords, fuzzy = true)) {
            return AdvisorIntent.FORGET_MEMORY to null
        }
        if (memory != null && !memory.enabled) {
            return if (hasAny(q, tokens, memoryQueryWords, fuzzy = true)) {
                AdvisorIntent.MEMORY to null
            } else {
                null
            }
        }
        val (_, learned) = AiMemoryEngine.learnFromChat(
            AiMemory(), raw, now = 0L
        )
        if (learned != null) return AdvisorIntent.MEMORY to learned
        if (hasAny(q, tokens, memoryQueryWords, fuzzy = true)) {
            return AdvisorIntent.MEMORY to null
        }
        return null
    }

    /**
     * True for a reply that is only an amount, optionally with a
     * currency/scale word, a wallet, or "add koro": "10000",
     * "10000 tk", "10 hajar", "10k", "10000 bkash a add koro".
     */
    private fun isBareAmount(q: String, tokens: Set<String>): Boolean {
        if (!q.any { it.isDigit() }) return false
        val filler = setOf(
            "tk", "taka", "bdt", "hajar", "hazar", "lakh", "lac",
            "k", "thousand", "crore", "koti",
            "add", "koro", "koren", "kore", "dao", "din", "eita",
            "eta", "please", "plz", "a", "e", "te", "bkash",
            "bikash", "kash", "b", "nagad", "rocket", "upay",
            "bank", "cash", "nogod", "card",
            // "25000 taka diye" - bought FOR that amount.
            "diye", "diya"
        )
        if (tokens.any { it !in filler }) return false
        // Bangla filler words ride along as substrings.
        val banglaFiller =
            listOf("টাকা", "হাজার", "লাখ", "কোটি", "বিকাশ", "নগদ")
        val stripped = banglaFiller.fold(q) { acc, word ->
            acc.replace(word, " ")
        }
        return stripped.none { it in '\u0980'..'\u09FF' }
    }

    /** True for a bare "add koro" / "eita add koro" reply. */
    private fun isAddOnly(q: String, tokens: Set<String>): Boolean {
        if (q.any { it.isDigit() }) return false
        if (!hasAny(q, tokens, addIntentWords, fuzzy = true)) {
            return false
        }
        val filler = setOf(
            "add", "koro", "koren", "kore", "dao", "din", "den",
            "jog", "eita", "eta", "please", "plz", "record",
            "save", "entry", "likhe", "rakho"
        )
        if (tokens.isNotEmpty()) return tokens.all { it in filler }
        val clean = q.trim().trim('.', '!', ',')
        return clean in setOf(
            "যোগ করো", "যোগ করুন", "অ্যাড করো", "লিখে রাখো",
            "এটা যোগ করো"
        )
    }

    /**
     * Wallet named in the statement, earliest mention wins:
     * "salary 10000 tk bkash a" -> bKash, "nagad theke cash" ->
     * Nagad. Typo-tolerant ("bikash", "nagod", "roket"). "cash in"
     * / "cash out" are transaction kinds, not the Cash wallet.
     */
    private fun walletHint(q: String, tokens: Set<String>): String? {
        val ordered = Regex("[a-z]+").findAll(q)
            .map { it.value to it.range.first }.toList()
        // Re-parsing a combined context ("... nagad e, nah bkash
        // a add koro"): a wallet named after the correction
        // marker replaces the earlier one. Without a wallet
        // after the marker ("bkash a add koro na") the earliest
        // mention still wins.
        val markerEnd = correctionMarkerEnd(q)
        val mentions = mutableListOf<Pair<Int, String>>()
        var best: Pair<Int, String>? = null
        for ((words, hint) in walletWords) {
            for (word in words) {
                val position = if (word.all { it in 'a'..'z' }) {
                    ordered.firstOrNull { (token, _) ->
                        tokenMatches(token, word, fuzzy = true)
                    }?.second
                } else {
                    q.indexOf(word).takeIf { it >= 0 }
                } ?: continue
                if (hint == "Cash") {
                    val after = ordered.firstOrNull {
                        it.second > position
                    }?.first
                    if (after == "in" || after == "out") continue
                }
                mentions += position to hint
                if (best == null || position < best.first) {
                    best = position to hint
                }
            }
        }
        if (markerEnd >= 0) {
            mentions.filter { it.first > markerEnd }
                .minByOrNull { it.first }?.let { return it.second }
        }
        return best?.second
    }

    /**
     * End index of the last correction marker ("nah", "na",
     * "sorry", "vul", "bhul", "না"), or -1. Used when a combined
     * statement + correction is re-parsed for context, so the
     * corrected wallet/amount wins over the original.
     */
    private fun correctionMarkerEnd(q: String): Int {
        var end = -1
        for (match in Regex(
            "(?<![a-z])(naah|nah|naa|na|sorry|vul|bhul)(?![a-z])"
        ).findAll(q)) {
            end = maxOf(end, match.range.last)
        }
        for (marker in listOf("না ", "না,", "ভুল")) {
            val index = q.lastIndexOf(marker)
            if (index >= 0) end = maxOf(end, index + marker.length - 1)
        }
        return end
    }

    /**
     * Parses a record statement. With an amount it builds a
     * confirmable candidate; without one it returns a
     * [PendingRecord] so the advisor asks for the amount instead
     * of answering as if no record exists. Triggers: income/expense
     * verbs ("peyechi", "kinechi"), income nouns ("salary 10000 tk
     * bkash a eita add koro", "beton pelam"), items, and explicit
     * add intent ("add koro", "jog kore dao"). Learned memory fills
     * category/wallet the statement did not name.
     */
    private fun statementParse(
        raw: String,
        q: String,
        tokens: Set<String>,
        currency: String,
        memory: AiMemory?
    ): StatementParse? {
        val incomeExact = hasAny(q, tokens, incomeVerbs)
        val expenseExact = hasAny(
            q, tokens, expenseVerbs.filter { it != "paid" }
        )
        // An exact verb beats a fuzzy opposite: "dhar nilam"
        // (took a loan, income) must not match fuzzy "dilam".
        val incomeVerb = incomeExact || (!expenseExact &&
            hasAny(q, tokens, incomeVerbs, fuzzy = true))
        // "got paid" is income; bare "paid" alone is expense.
        val expenseVerb = expenseExact || (!incomeExact && hasAny(
            q, tokens, expenseVerbs.filter { it != "paid" }, fuzzy = true
        )) || ("paid" in tokens && !incomeVerb)
        val transferVerb = hasAny(q, tokens, transferVerbs, fuzzy = true)
        val incomeNoun = hasAny(q, tokens, incomeNouns, fuzzy = true)
        val expenseNoun = hasAny(q, tokens, expenseNouns, fuzzy = true)
        val addIntent = hasAny(q, tokens, addIntentWords, fuzzy = true)
        val item = hasAny(q, tokens, itemWords, fuzzy = true)
        val wallet = walletHint(q, tokens)
        val verb = incomeVerb || expenseVerb || transferVerb ||
            LoanDirection.detect(q) != null
        // Dialogue-example training: a statement matching a
        // trained pattern ("helmet kinechi", "bonus
        // peyechi") is a record even when no keyword rule
        // knows its item word.
        val suggestion = AiDialogueExamples.suggest(q)
        if (!verb && !incomeNoun && !expenseNoun && !item &&
            !addIntent && suggestion == null
        ) {
            return null
        }
        // "bkash theke cash e transfer kore dilam": the generic
        // "dilam" is an expense verb, but an explicit transfer
        // verb still makes it a TRANSFER. Only a real purchase
        // verb or an income verb overrides the transfer.
        val strongExpenseVerb = hasAny(
            q, tokens,
            listOf(
                "kinechi", "kinlam", "kinsi", "kinchi", "bought",
                "buy korechi", "buy korlam", "purchase korechi",
                "order korechi", "shopping korechi", "khailam", "kheyechi", "khoroch korlam",
                "khoroch korechi", "কিনেছি", "কিনলাম", "খেয়েছি"
            ),
            fuzzy = true
        )
        // Loan direction beats the expense default: "shihab er
        // theke 3000 taka dhar niyechi" is money IN, and its
        // repayment is money OUT (never both minus).
        val loanDirection = LoanDirection.detect(q)
        // Gift received is income, gift given is expense:
        // "ekjon amk 2500 tk gift koreche" must not fall to
        // the expense default just because "gift" also names
        // the Gifts & Charity expense category.
        val giftDirection = GiftDirection.detect(q)
        val type = when {
            loanDirection != null -> loanDirection.type
            giftDirection != null -> giftDirection.type
            transferVerb && !incomeVerb && !strongExpenseVerb ->
                "TRANSFER"
            (incomeVerb || incomeNoun) && !expenseVerb -> "INCOME"
            // No verb/noun decided the direction: the
            // trained dialogue pattern does.
            !expenseVerb && !incomeVerb && suggestion != null ->
                suggestion.type
            else -> "EXPENSE"
        }
        val hint = loanDirection?.category
            ?: giftDirection?.category
            ?: categoryHint(q, tokens, type)
            ?: suggestion?.takeIf { it.type == type }?.category
        val amountMinor = extractAmountMinor(q, currency)
            ?: wordAmountMinor(tokens, currency)
        if (amountMinor == null || amountMinor <= 0L) {
            // Missing amount: only a real statement asks for one.
            // A bare noun ("salary", "chips") alone is not enough;
            // it needs a verb, a wallet, or add intent beside it.
            val strong = verb || addIntent ||
                (incomeNoun && wallet != null)
            if (!strong) return null
            val pendingWallet = wallet ?: if (type == "INCOME" &&
                hint == "Salary"
            ) {
                memory?.takeIf { it.enabled }?.salaryWalletHint
                    ?: memory?.takeIf { it.enabled }?.usualWalletHint
            } else {
                memory?.takeIf { it.enabled }?.usualWalletHint
            }
            return StatementParse(
                pending = PendingRecord(
                    type = type,
                    categoryHint = hint,
                    flowDirection = loanDirection?.flow,
                    loanKind = loanDirection?.kind,
                    walletHint = pendingWallet,
                    note = raw.take(200),
                    usualAmountMinor = if (hint == "Salary") {
                        memory?.takeIf { it.enabled }
                            ?.salaryAmountMinor
                    } else {
                        null
                    }
                )
            )
        }
        val parsed = runCatching {
            LocalTextParser.parse(raw, currency).firstOrNull()
        }.getOrNull()
        val candidate = if (parsed != null && parsed.amountMinor > 0L) {
            // Scale words ("12 hajar", "2 lakh", "10k") are
            // resolved by our extractor, so it wins for those.
            val scaledAmount = AiAmountScale.hasScaleWord(q)
            parsed.copy(
                type = type,
                flowDirection = loanDirection?.flow
                    ?: parsed.flowDirection.takeIf { type == "TRANSFER" },
                loanKind = loanDirection?.kind
                    ?: parsed.loanKind.takeIf { type == "TRANSFER" },
                amountMinor = if (scaledAmount) amountMinor
                else parsed.amountMinor,
                walletHint = wallet ?: parsed.walletHint,
                categoryHint = hint ?: parsed.categoryHint,
                note = parsed.note ?: raw.take(200)
            )
        } else {
            ParsedCandidate(
                type = type,
                amountMinor = amountMinor,
                currency = currency,
                walletHint = wallet,
                categoryHint = hint,
                flowDirection = loanDirection?.flow,
                loanKind = loanDirection?.kind,
                dateMillis = LocalTextParser.dateMillisIn(raw),
                note = raw.take(200),
                source = "LOCAL"
            )
        }
        return StatementParse(
            candidate = AiMemoryEngine.applyToCandidate(memory, candidate)
        )
    }

    private fun categoryHint(
        rawQ: String,
        rawTokens: Set<String>,
        type: String = "EXPENSE"
    ): String? {
        // Negated first guess is not the category: "bazar
        // na, medicine kinlam 500" is Medicine, never
        // Groceries from the corrected-away word.
        val q = rawQ.substringAfterLast(" na, ", rawQ)
        val tokens = if (q == rawQ) rawTokens else tokensOf(q)
        return when {
        // Salary/beton income is Salary even if a snack is mentioned
        // ("salary peyechi, chips o kinechi" splits by verb first).
        type == "INCOME" && hasAny(
            q, tokens,
            listOf("salary", "beton", "bonus", "বেতন", "বোনাস"),
            fuzzy = true
        ) -> "Salary"
        type == "INCOME" && hasAny(
            q, tokens, listOf("freelance", "freelancing"), fuzzy = true
        ) -> "Freelance"
        type == "INCOME" && hasAny(
            q, tokens,
            listOf("cashback", "cash back", "ক্যাশব্যাক"),
            fuzzy = true
        ) -> "Cashback"
        type == "INCOME" && hasAny(
            q, tokens, listOf("refund", "ferot", "ফেরত"), fuzzy = true
        ) -> "Refund"
        type == "INCOME" && hasAny(
            q, tokens, listOf("allowance", "ভাতা"), fuzzy = true
        ) -> "Allowance"
        type == "INCOME" && hasAny(
            q, tokens,
            listOf(
                "vara pelam", "bhara pelam", "rent pelam",
                "vara peyechi", "rent received"
            ),
            fuzzy = true
        ) -> "Rental income"
        type == "INCOME" && hasAny(
            q, tokens,
            listOf("bikri", "business", "sell korechi"),
            fuzzy = true
        ) -> "Business"
        type == "INCOME" && hasAny(
            q, tokens, listOf("gift", "upohar"), fuzzy = true
        ) -> "Gift"
        // Exact only: fuzzy edit distance conflates "internet"
        // with "interest" (distance 2), which would steal every
        // internet bill. Typos still land via misspellings.
        hasAny(
            q, tokens, listOf("interest", "sud")
        ) -> "Interest"
        hasAny(q, tokens, snackWords, fuzzy = true) -> "Tea & Snacks"
        // Vehicle fare before rent: "rickshaw vara 60" is
        // Transport, "basha vara 12000" is Rent.
        // "launch" exact only: fuzzy would steal "lunch".
        hasAny(
            q, tokens,
            listOf(
                "rickshaw", "cng", "bus", "uber", "pathao",
                "fuel", "petrol", "octane", "ticket",
                "train", "metro", "ferry",
                "gari vara", "gadi vara",
                "রিকশা", "সিএনজি", "ট্রেন"
            ),
            fuzzy = true
        ) || hasAny(q, tokens, listOf("launch")) -> "Transport"
        hasAny(
            q, tokens,
            listOf(
                "bazar", "bajar", "grocery", "groceries", "বাজার",
                "chal", "dal", "mach", "mangsho", "dim", "dudh",
                "sobji", "shobji", "alu", "peyaj", "chini",
                "lobon", "atta", "moyda",
                "চাল", "ডাল", "মাছ", "মাংস", "ডিম", "দুধ", "সবজি"
            ),
            fuzzy = true
        ) -> "Groceries"
        hasAny(
            q, tokens,
            listOf(
                "restaurant", "lunch", "dinner", "breakfast",
                "cha", "coffee", "tea", "biryani", "burger",
                "pizza", "khichuri", "khailam", "kheyechi"
            ),
            fuzzy = true
        ) -> "Food & Dining"
        hasAny(
            q, tokens,
            listOf(
                "recharge", "ricarge", "flexiload", "রিচার্জ",
                "mobile bill", "phone bill"
            ),
            fuzzy = true
        ) -> "Mobile recharge"
        hasAny(
            q, tokens,
            listOf("internet", "wifi", "broadband", "ইন্টারনেট"),
            fuzzy = true
        ) -> "Internet"
        hasAny(
            q, tokens,
            listOf(
                "electricity", "bidyut", "desco", "dpdc",
                "nesco", "বিদ্যুৎ"
            ),
            fuzzy = true
        ) -> "Electricity"
        hasAny(
            q, tokens,
            listOf("gas bill", "gas", "titas", "গ্যাস"),
            fuzzy = true
        ) -> "Gas"
        hasAny(
            q, tokens,
            listOf("pani bill", "water bill", "wasa", "পানি"),
            fuzzy = true
        ) -> "Water"
        hasAny(
            q, tokens,
            listOf("rent", "vara", "bhara", "ভাড়া", "basha"),
            fuzzy = true
        ) -> "Rent"
        hasAny(
            q, tokens,
            listOf(
                "medicine", "osudh", "aushodh", "osud",
                "tablet", "injection", "pharmacy", "ওষুধ"
            ),
            fuzzy = true
        ) -> "Medicine"
        hasAny(
            q, tokens,
            listOf(
                "doctor", "hospital", "clinic", "diagnostic",
                "ডাক্তার", "হাসপাতাল"
            ),
            fuzzy = true
        ) -> "Doctor"
        hasAny(
            q, tokens,
            listOf("tuition", "টিউশন"),
            fuzzy = true
        ) -> "Tuition"
        hasAny(
            q, tokens,
            listOf(
                "course", "book", "boi", "school", "college",
                "varsity", "university", "admission", "exam",
                "semester", "বই", "স্কুল", "কলেজ"
            ),
            fuzzy = true
        ) -> "Education"
        hasAny(
            q, tokens,
            listOf(
                "kapor", "clothes", "shirt", "pant", "jama",
                "shari", "saree", "panjabi", "কাপড়"
            ),
            fuzzy = true
        ) -> "Clothes"
        hasAny(
            q, tokens,
            listOf(
                "watch", "ghori", "phone", "mobile", "laptop",
                "shoes", "juta", "headphone", "earbuds",
                "earphone", "charger", "bag", "sunglass",
                "perfume", "shopping"
            ),
            fuzzy = true
        ) -> "Shopping"
        hasAny(
            q, tokens,
            listOf("salon", "saloon", "haircut", "chul kata"),
            fuzzy = true
        ) -> "Personal Care"
        hasAny(
            q, tokens,
            listOf("zakat", "sadaqah", "upohar", "gift", "যাকাত"),
            fuzzy = true
        ) -> "Gifts & Charity"
        hasAny(
            q, tokens,
            listOf("netflix", "spotify", "subscription"),
            fuzzy = true
        ) -> "Subscriptions"
        hasAny(
            q, tokens,
            listOf("emi", "kisti", "কিস্তি"),
            fuzzy = true
        ) -> "EMI"
        hasAny(
            q, tokens,
            listOf(
                "ferot dilam", "shodh", "porishodh",
                "ফেরত দিলাম", "পরিশোধ"
            ),
            fuzzy = true
        ) -> "Loan payment"
        type == "TRANSFER" && hasAny(
            q, tokens, listOf("loan", "dhar", "rin", "ধার", "ঋণ"),
            fuzzy = true
        ) -> "Loan received"
        hasAny(
            q, tokens,
            listOf("loan", "dhar", "ধার"),
            fuzzy = true
        ) -> "Debt & Loans"
        hasAny(q, tokens, listOf("salary", "beton", "বেতন"), fuzzy = true) -> "Salary"
        hasAny(q, tokens, listOf("bill", "বিল"), fuzzy = true) -> "Bills & Utilities"
        else -> null
        }
    }

    /**
     * Bangla number words, as voice transcription often spells
     * them out: "pachsho taka bazar", "ek hajar taka dilam",
     * "duisho ponchash" is NOT composed (single word only, so
     * a wrong guess never invents money). Returns minor units.
     */
    private fun wordAmountMinor(
        tokens: Set<String>,
        currency: String
    ): Long? {
        val hundreds = mapOf(
            "eksho" to 100L, "duisho" to 200L, "tinsho" to 300L,
            "charsho" to 400L, "pachsho" to 500L,
            "chhoysho" to 600L, "choysho" to 600L,
            "satsho" to 700L, "atsho" to 800L, "noysho" to 900L
        )
        val small = mapOf(
            "dosh" to 10L, "bish" to 20L, "trish" to 30L,
            "challish" to 40L, "ponchash" to 50L,
            "shat" to 60L, "sottor" to 70L, "ashi" to 80L,
            "nobboi" to 90L
        )
        val multipliers = mapOf(
            "ek" to 1L, "dui" to 2L, "tin" to 3L, "char" to 4L,
            "pach" to 5L, "choy" to 6L, "sat" to 7L, "at" to 8L,
            "noy" to 9L, "dosh" to 10L
        )
        val major: Long? = when {
            // "der hajar" = 1500, "arai lakh" = 250000.
            "der" in tokens && ("hajar" in tokens ||
                "hazar" in tokens) -> 1_500L
            "der" in tokens && "lakh" in tokens -> 150_000L
            "arai" in tokens && ("hajar" in tokens ||
                "hazar" in tokens) -> 2_500L
            "arai" in tokens && "lakh" in tokens -> 250_000L
            tokens.any { it in hundreds } ->
                hundreds.entries.first { it.key in tokens }.value
            ("hajar" in tokens || "hazar" in tokens) &&
                tokens.any { it in multipliers } ->
                multipliers.entries
                    .first { it.key in tokens }.value * 1000L
            tokens.any { it in small } ->
                small.entries.first { it.key in tokens }.value
            else -> null
        }
        val value = major ?: return null
        return DecimalText.parseAmountMinor(
            value.toString(), currency
        )
    }

    /**
     * Most likely amount in the statement: a number next to a currency
     * word wins, then the largest number, so "2 ta chips 160 tk" and
     * "500 taka diye 2 ta kinlam" both pick the money. Supports
     * Bangla digits (already normalised), "10k", "5 hajar"
     * and "2 lakh".
     */
    private fun extractAmountMinor(q: String, currency: String): Long? {
        var bestScore = Int.MIN_VALUE
        var bestMinor: Long? = null
        // Combined context re-parse: "salary 10k bkash, na 22k"
        // must keep 22k, not the first/largest original amount.
        val markerEnd = correctionMarkerEnd(q)
        val amountAfterMarker = markerEnd >= 0 &&
            amountRegex.containsMatchIn(q.substring(markerEnd + 1))
        for (match in amountRegex.findAll(q)) {
            if (amountAfterMarker && match.range.first <= markerEnd) {
                continue
            }
            val numberText = match.groupValues[1]
            if (numberText.isEmpty()) continue
            var minor = DecimalText.parseAmountMinor(numberText, currency)
                ?: continue
            if (minor <= 0L) continue
            val after = q.substring(
                match.range.last + 1,
                minOf(q.length, match.range.last + 14)
            )
            val before = q.substring(maxOf(0, match.range.first - 14), match.range.first)
            // Scale right after the number: "10k", "10 k",
            // "1.5k", "12 hajar", "2 lakh", "1 crore".
            val multiplier = AiAmountScale.multiplierAfter(after, numberText)
            minor *= multiplier
            // A bare year is a date, not money.
            val plain = numberText.replace(",", "")
            if (multiplier == 1L && plain.length == 4 &&
                plain.toIntOrNull() in 2000..2100 &&
                !hasCurrencyMark(before, after)
            ) continue
            var score = 0
            if (hasCurrencyMark(before, after)) score += 10
            if (multiplier > 1L) score += 6
            // Magnitude breaks ties between plain numbers.
            score += minor.toString().length
            if (score > bestScore) {
                bestScore = score
                bestMinor = minor
            }
        }
        return bestMinor
    }

    private fun hasCurrencyMark(before: String, after: String): Boolean {
        val near = before + "|" + after
        if ("৳" in near || "টাকা" in near) return true
        // Whole neighbouring words only, typo-tolerant: "160 tka",
        // "500 takaa", "300 bdt" count; letters inside other words
        // do not.
        val nearTokens = tokensOf(near)
        return nearTokens.any { token ->
            tokenMatches(token, "taka", fuzzy = true) ||
                tokenMatches(token, "tk", fuzzy = true) ||
                tokenMatches(token, "bdt", fuzzy = true)
        }
    }

    private val amountRegex =
        Regex("""([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")

    // ------------------------------------------------------------ keywords

    private val banglishWords = setOf(
        "ami", "amar", "tumi", "tomar", "ajk", "ajke", "aj", "kinechi",
        "kinlam", "kinsi", "khoroch", "khorcha", "koto", "taka", "mash",
        "mashe", "masher", "ager", "tahole", "ar", "ki", "keno", "kobe",
        "kivabe", "pelam", "peyechi", "dilam", "diyechi", "baki", "ache",
        "holo", "hocche", "korbo", "korechi", "korlam", "paro", "saptah",
        "soptah", "chuti", "chhutir", "rin", "dhar", "kisti", "jomano",
        "joma", "sanchoy", "lokkho", "tulona", "seshe", "thakbe", "beshi",
        "kom", "ekhon", "valo", "dhonnobad", "salam", "assalamu",
        "alaikum", "assalamualaikum", "kemon", "acho", "asen", "pathalam",
        "pathiyechi", "ashche", "ashlo", "eseche", "bazar", "basha",
        "vara", "ay", "goto", "ei", "oi", "ta", "te", "e", "theke",
        "jonno", "chai", "lagbe", "hobe", "parbo", "sahajjo", "kon",
        "khate", "kothay", "koi", "sobcheye", "moddhe", "dite", "nite",
        "nilam", "pabo", "jabe", "thaklo", "roilo", "shesh", "protidin",
        "beton", "paichi", "paisi", "pailam", "dhukeche", "esheche",
        "koro", "koren", "dao", "eita", "mone", "rekho", "rakho",
        "bhule", "muche", "poramorsho", "upay", "nagad", "bkash",
        "banabo", "banai", "kemne", "shob", "sob", "shesh", "ajker",
        "sajano", "sajabo", "dekhbo", "pabo", "chalabo",
        "bikash", "rocket", "khobor", "khobr", "khabar", "obostha",
        "achi", "acho", "achen", "accha", "acha", "bhalo", "valo",
        "alhamdulillah", "shukriya", "hafez", "ratri", "bujhlam",
        "vul", "bhul", "thik",
        "kharcha", "peyesi", "disi", "ferot", "gotokal",
        "chilo", "naah", "nogod", "bikri", "shodh", "osudh",
        "agamikal", "porshu", "bajar", "bhara", "ricarge",
        "dhukse", "pathaisi", "komabo", "bolte", "bolo", "bujho",
        "bujhen", "shuvo", "sokal",
        "bikal", "sondha", "dupur", "naam", "bhai", "bondhu",
        "abar", "ashe", "aseni", "dekhao", "oita"
    )

    private val greetingWords = listOf(
        "hello", "hi", "hey", "hai", "salam", "assalamu alaikum",
        "assalamualaikum", "good morning", "good afternoon",
        "good evening", "shuvo sokal", "shuvo bikal",
        "shuvo sondha", "shuvo dupur", "kemon acho", "kemon asen",
        "kamon acho", "ki khobor", "ki khobr", "khobor ki",
        "ki obostha", "how are you", "whats up", "what's up",
        "হ্যালো", "সালাম", "আসসালামু", "কেমন আছো",
        "কেমন আছেন", "শুভ সকাল", "কী খবর", "কি খবর"
    )

    private val helpWords = listOf(
        "help", "what can you do", "ki korte paro", "tumi ki paro",
        "ki ki paro", "sahajjo", "options", "menu", "সাহায্য",
        "কী করতে পারো", "কি করতে পারো", "তুমি কী পারো"
    )

    private val questionWords = listOf(
        "how", "why", "what", "when", "where", "which", "whose",
        "koto", "keno", "kobe", "kivabe", "kon", "ki", "koi",
        "kothay", "kar"
    )

    /** Matched as whole words only; see [isQuestion]. */
    private val banglaQuestionWords = listOf(
        "কত", "কতো", "কেন", "কেনো", "কবে", "কীভাবে", "কিভাবে", "কোন", "কী", "কি",
        "কোথায়", "কার", "কেমন"
    )

    private val todayWords = listOf(
        "today", "ajke", "ajker", "ajk", "aj", "আজ", "আজকে", "আজকের"
    )

    private val yesterdayWords = listOf(
        "yesterday", "gotokal", "goto kal", "গতকাল"
    )

    private val weekWords = listOf(
        "week*", "saptah*", "soptah*", "7 din", "last 7",
        "last week", "goto soptah", "goto saptah",
        "ager soptah", "ager saptah",
        "সপ্তাহ", "গত সপ্তাহ", "7 দিন"
    )

    private val prevWords = listOf(
        "last month", "previous month", "previous cycle", "last cycle",
        "ager mash", "ager mashe", "ager cycle", "goto mash",
        "goto mashe", "previous", "ager", "গত মাস", "আগের মাস",
        "আগের সাইকেল", "গত সাইকেল"
    )

    private val cycleWords = listOf(
        "cycle", "this month", "ei mash", "ei mashe", "এই মাস", "সাইকেল"
    )

    private val followUpConnectors = listOf(
        "and", "ar", "tahole", "what about", "how about", "আর", "তাহলে"
    )

    /** Presence of any of these means a fresh question, not a follow-up. */
    private val strongIntentWords = listOf(
        "spend*", "spent", "khoroch", "expense*", "overspen*", "income",
        "ay", "balance", "budget", "save*", "saving*", "sanchoy",
        "goal*", "lokkho", "loan*", "debt*", "emi", "rin", "dhar",
        "kisti", "bill*", "forecast", "compare", "tulona", "weekend",
        "category", "khate", "help", "খরচ", "আয়", "বাজেট", "সঞ্চয়",
        "লক্ষ্য", "ঋণ", "বিল", "তুলনা"
    )

    private val incomeVerbs = listOf(
        "pelam", "peyechi", "paichi", "paisi", "pailam", "peyesi",
        "received", "got paid", "earned",
        "salary pelam", "salary peyechi", "beton pelam",
        "beton peyechi", "income holo", "ay holo", "bonus pelam",
        "ashche", "ashlo", "eseche", "esheche", "dhukeche", "dhukse",
        "dhuklo", "joma holo", "joma hoyeche", "jog hoyeche",
        "jog holo", "credited", "credit hoyeche",
        "deposit korlam", "receive korechi", "payment peyechi",
        "joma porche", "joma porse", "peye gelam",
        "bikri korechi", "bikri korlam", "sell korechi",
        "loan nilam", "rin nilam",
        "taka pelam", "ferot pelam", "ferot peyechi",
        "amk diyeche", "amake diyeche", "amk dilo",
        "amake dilo", "amk dise", "amake dise",
        "amk pathiyeche", "amake pathiyeche",
        "diyeche amk", "diyeche amake", "dilo amk",
        "pathiyeche amk", "pathiyeche amake",
        "dhar nilam", "dhar pelam", "loan pelam",
        "dhar niyechi", "dhar nisi", "loan niyechi",
        "rin niyechi", "borrowed", "dhar ferot pelam",
        "পেলাম", "পেয়েছি", "জমা হলো", "জমা হয়েছে",
        "এসেছে", "ঢুকেছে", "ফেরত পেলাম", "ধার নিলাম",
        "যোগ হয়েছে"
    )

    /** Income named without a verb: "salary 10000 tk bkash a". */
    private val incomeNouns = listOf(
        "salary", "beton", "bonus", "income", "ay",
        "cashback", "cash back", "refund",
        "বেতন", "বোনাস", "আয়", "ক্যাশব্যাক"
    )

    /** Expense named without a verb: "khoroch 500 tk". */
    private val expenseNouns = listOf(
        "khoroch", "kharcha", "khorcha", "expense", "খরচ"
    )

    /** Explicit "add this" intent, EN/BN/Banglish. */
    private val addIntentWords = listOf(
        "add koro", "add koren", "add kore dao", "add kore din",
        "add kore den", "add dao", "add din", "add",
        "jog koro", "jog kore dao", "jog kore din",
        "record koro", "record kore dao", "save koro",
        "likhe rakho", "likhe dao", "entry dao",
        "যোগ করো", "যোগ করুন", "অ্যাড করো", "লিখে রাখো"
    )

    private val walletWords = listOf(
        listOf("bkash", "bikash", "বিকাশ") to "bKash",
        listOf("nagad", "নগদ") to "Nagad",
        listOf("rocket", "রকেট") to "Rocket",
        listOf("upay", "উপায়", "উপায়") to "Upay",
        listOf("bank", "ব্যাংক") to "Bank",
        // "nogod" (নগদ as cash in hand) is Cash; the Nagad
        // wallet is "nagad"/"nagod" above.
        listOf("cash", "nogod", "ক্যাশ") to "Cash",
        listOf("card", "কার্ড") to "Card"
    )

    private val insightWords = listOf(
        "insight*", "advice", "advise", "tips", "tip", "suggestion*",
        "poramorsho", "poramossho", "ki kora uchit", "what should i do",
        "suggestion dao", "poramorsho dao", "tips dao",
        "kivabe save", "save korbo",
        "upay bolo", "ki korle valo",
        "পরামর্শ", "কী করা উচিত", "পরামর্শ দাও", "সাজেশন"
    )

    private val memoryQueryWords = listOf(
        "what do you remember", "ki mone rekhecho", "ki mone ache",
        "memory dekhao", "show memory", "your memory",
        "salary kobe", "beton kobe", "usual wallet",
        "amar wallet konta", "basha vara koto",
        "rent koto mone", "কী মনে রেখেছ", "কি মনে রেখেছ",
        "মেমোরি দেখাও", "বেতন কবে"
    )

    private val forgetWords = listOf(
        "forget everything", "forget all", "memory muche dao",
        "memory clear koro", "shob bhule jao", "sob bhule jao",
        "clear memory", "সব ভুলে যাও", "মেমোরি মুছে দাও"
    )

    private val expenseVerbs = listOf(
        "kinechi", "kinlam", "kinsi", "kinchi", "kena holo", "bought",
        "buy korechi", "buy korlam", "buy korsi", "buy kore fellam",
        "purchase korechi", "purchase korlam", "order korechi",
        "order korlam", "shopping korechi", "shopping korlam",
        "kenakata korechi", "kenakata korlam", "kine fellam",
        "paid", "spent", "dilam", "diyechi", "disi", "diye dilam",
        "khoroch korlam", "khoroch korechi", "khoroch holo",
        "khoroch hoyeche", "kharcha holo", "khailam", "kheyechi",
        "pathalam", "pathiyechi", "pathaisi", "sent",
        "payment dilam", "payment korechi",
        "pay korlam", "pay korechi", "bill pay korlam",
        "recharge korlam", "recharge korechi", "bill dilam",
        "bill diyechi", "vara dilam", "bhara dilam", "rent dilam",
        "ber hoyeche", "ber holo", "kete niyeche", "kete nilo",
        "ferot dilam", "dhar dilam", "kisti dilam",
        "shodh korlam", "loan dilam", "shodh korechi",
        "shodh kore dilam", "ferot diyechi", "vara diyechi",
        "dhar porishodh korechi", "porishodh korechi",
        "dhar ferot dilam", "lent",
        "bhara diyechi", "rent diyechi", "payment kore dilam",
        "pathiye dilam", "rin dilam", "dhar diyechi",
        "কিনেছি", "কিনলাম", "দিলাম", "দিয়েছি", "খরচ করলাম",
        "খরচ করেছি", "খরচ হলো", "খরচ হয়েছে", "পাঠালাম", "পাঠিয়েছি",
        "খেয়েছি", "বের হয়েছে", "ফেরত দিলাম", "ধার দিলাম",
        "কিস্তি দিলাম"
    )

    private val transferVerbs = listOf(
        "transfer korlam", "transfer korechi", "transfer kore dilam",
        "transfer dilam", "transfer kore dao", "transferred",
        "cash out", "cashout", "withdraw korechi",
        "withdraw korlam", "taka tulechi", "tulechi",
        "স্থানান্তর করলাম"
    )

    private val snackWords = listOf(
        "cha", "tea", "chips", "chocolate", "biscuit",
        "chanachur", "fuchka",
        "burger", "pizza", "sandwich", "cake", "ice cream", "badam",
        "singara", "samosa", "paratha",
        "চিপস", "চকলেট", "বিস্কুট", "ফুচকা"
    )

    /** Items that with an amount read as a record even without a verb. */
    private val itemWords = snackWords + listOf(
        "bazar", "bajar", "grocery", "groceries", "medicine",
        "osudh", "pharmacy", "recharge", "ricarge", "flexiload",
        "ticket", "book", "restaurant", "lunch", "dinner",
        "breakfast", "coffee", "vara", "bhara", "rent", "bill",
        "internet", "wifi", "rickshaw", "cng", "bus", "uber",
        "pathao", "tuition", "kapor", "netflix", "spotify",
        "subscription", "kisti", "emi", "loan", "dhar", "watch",
        "ghori", "phone", "mobile", "laptop", "shoes", "juta",
        "headphone", "earbuds", "bag", "perfume",
        "chal", "dal", "mach", "mangsho", "dim", "dudh",
        "sobji", "shobji", "biryani", "school", "college",
        "exam", "admission", "hospital", "clinic", "tablet",
        "doctor",
        "charger", "salon", "saloon", "haircut",
        "zakat", "gift", "upohar", "desco", "dpdc", "wasa",
        "titas", "train", "metro", "gas", "sud", "interest",
        "বাজার", "ওষুধ", "রিচার্জ", "টিকিট", "ভাড়া", "বিল",
        "রিকশা", "ইন্টারনেট", "কিস্তি", "ধার"
    )

    private val topCategoryWords = listOf(
        "top category", "biggest category", "highest category",
        "kon khate", "kon category", "sobcheye beshi khoroch",
        "kothay beshi khoroch", "kothay khoroch beshi",
        "kon khate beshi", "beshi khoroch kothay",
        "where did my money go", "taka koi gelo", "taka kothay gelo",
        "main expense", "largest expense", "সবচেয়ে বেশি কোন খাতে",
        "কোন খাতে", "টাকা কোথায় গেল", "কোথায় বেশি খরচ"
    )

    private val weekendWords = listOf(
        "weekend*", "week end", "chhutir din", "chutir din",
        "saptahik chuti", "সাপ্তাহিক ছুটি", "ছুটির দিন"
    )

    private val compareWords = listOf(
        "compar*", "comparison", "tulona", "vs", "versus",
        "ager cycle er sathe", "ager masher sathe", "parthokko",
        "difference", "beshi na kom", "তুলনা", "পার্থক্য"
    )

    private val forecastWords = listOf(
        "forecast*", "projection", "predict*", "cycle end",
        "end of cycle", "mash seshe", "masher seshe", "seshe koto thakbe",
        "koto thakbe", "onuman", "মাস শেষে", "কত থাকবে", "অনুমান",
        "cycle শেষে"
    )

    private val goalWords = listOf(
        "goal*", "lokkho", "dps", "লক্ষ্য", "গোল"
    )

    private val debtWords = listOf(
        "loan*", "debt*", "emi", "rin", "dhar", "kisti", "owe",
        "card due", "credit card", "ঋণ", "ধার", "কিস্তি", "লোন", "রিন"
    )

    private val billWords = listOf(
        "bill*", "বিল", "বীল"
    )

    private val budgetWords = listOf(
        "budget*", "safe today", "safe", "safely", "korte parbo",
        "daily allowance",
        "protidin koto", "per day", "বাজেট", "প্রতিদিন কত"
    )

    private val safeTodayWords = listOf(
        "safe today", "ajke koto", "today", "ajke", "ajk", "আজকে"
    )

    private val savingsWords = listOf(
        "save*", "saving*", "sanchoy", "jomano", "joma", "jomlo",
        "komabo", "komano", "cut spending", "reduce spending",
        "সঞ্চয়", "সন্চয়", "জমানো", "জমা"
    )

    private val balanceWords = listOf(
        "balance*", "koto taka ache", "taka ache", "koto ache",
        "amar kache koto", "total koto", "mot koto", "ব্যালেন্স", "ব্যালান্স",
        "কত টাকা আছে", "মোট কত", "কত আছে"
    )

    private val incomeWords = listOf(
        "income*", "earned", "earning*", "salary", "beton", "ay", "আয়", "বেতন",
        "উপার্জন"
    )

    private val spendingWords = listOf(
        "spend*", "spent", "expense*", "overspen*", "khoroch",
        "khorcha", "খরচ", "খরছ"
    )

    // -------------------------------------------------------- answer helpers

    private fun money(facts: AdvisorFacts, minor: Long): String =
        DecimalText.minorToDecimal(minor, facts.currency) + " " + facts.currency

    private fun money(currency: String, minor: Long): String =
        DecimalText.minorToDecimal(minor, currency) + " " + currency

    private fun percent(value: Double): String =
        String.format(Locale.US, "%.1f%%", value)

    private fun pick(variant: Int, first: String, second: String): String =
        if (variant == 0) first else second

    private fun text(lang: Lang, en: String, bn: String, banglish: String): String =
        when (lang) {
            Lang.EN -> en
            Lang.BN -> bn
            Lang.BANGLISH -> banglish
        }

    private fun periodName(period: AdvisorPeriod, lang: Lang): String =
        when (period) {
            AdvisorPeriod.TODAY -> text(lang, "today", "আজ", "ajke")
            AdvisorPeriod.YESTERDAY ->
                text(lang, "yesterday", "গতকাল", "gotokal")
            AdvisorPeriod.WEEK -> text(lang, "in the last 7 days", "গত ৭ দিনে", "goto 7 dine")
            AdvisorPeriod.CYCLE -> text(lang, "this cycle", "এই cycle-এ", "ei cycle e")
            AdvisorPeriod.PREV_CYCLE ->
                text(lang, "last cycle", "আগের cycle-এ", "ager cycle e")
        }

    /**
     * Yesterday was asked but the caller did not provide
     * yesterday aggregates: say so instead of silently
     * answering with today's or the cycle's numbers.
     */
    private fun yesterdayMissing(
        facts: AdvisorFacts,
        classification: AdvisorClassification,
        lang: Lang
    ): String? {
        if (classification.period != AdvisorPeriod.YESTERDAY) {
            return null
        }
        if (facts.yesterdayExpenseMinor != null ||
            facts.yesterdayIncomeMinor != null
        ) return null
        return text(
            lang,
            "I do not have yesterday's totals in front of me " +
                "right now. Ask me about today, the last 7 days " +
                "or this cycle and I will answer from your records.",
            "গতকালের মোট হিসাব এখন আমার সামনে নেই। আজ, গত ৭ দিন " +
                "বা এই cycle নিয়ে জিজ্ঞেস করুন, record থেকে উত্তর দেব।",
            "Gotokaler mot hisab ekhon amar shamne nai. Ajke, " +
                "goto 7 din ba ei cycle niye jiggasa koro, " +
                "record theke uttor dibo."
        )
    }

    private fun noRecords(facts: AdvisorFacts): Boolean =
        facts.cycleIncomeMinor == 0L && facts.cycleExpenseMinor == 0L &&
            facts.todayIncomeMinor == 0L && facts.todayExpenseMinor == 0L &&
            facts.weekIncomeMinor == 0L && facts.weekExpenseMinor == 0L &&
            facts.prevCycleIncomeMinor == 0L &&
            facts.prevCycleExpenseMinor == 0L

    private fun addRecordsGuidance(lang: Lang, variant: Int): String = text(
        lang,
        pick(
            variant,
            "No income or expense is recorded yet, so there is nothing " +
                "to calculate from. Add your first record with the + " +
                "button, or tell me one like \"bazar 500 taka\", and " +
                "then ask again.",
            "I do not have any records to work with yet. Record a few " +
                "expenses and income first, then I can give you real " +
                "numbers instead of guesses."
        ),
        pick(
            variant,
            "এখনো কোনো আয় বা খরচ record করা নেই, তাই হিসাব করার মতো " +
                "কিছু নেই। + button দিয়ে প্রথম record যোগ করুন, অথবা " +
                "আমাকে বলুন যেমন \"বাজার ৫০০ টাকা\", তারপর আবার জিজ্ঞেস করুন।",
            "আমার কাছে এখনো কোনো record নেই। আগে কিছু খরচ আর আয় " +
                "record করুন, তাহলে অনুমানের বদলে আসল সংখ্যা দিতে পারব।"
        ),
        pick(
            variant,
            "Ekhono kono income ba khoroch record kora nai, tai hisab " +
                "korar moto kichu nai. + button diye prothom record jog " +
                "koro, othoba amake bolo jemon \"bazar 500 taka\", tarpor " +
                "abar jiggasa koro.",
            "Amar kache ekhono kono record nai. Age kichu khoroch ar ay " +
                "record koro, tahole onumaner bodle asol number dite parbo."
        )
    )

    private fun noWalletAnswer(
        facts: AdvisorFacts,
        classification: AdvisorClassification,
        lang: Lang,
        variant: Int
    ): String {
        val candidate = classification.candidate
        if (classification.intent == AdvisorIntent.RECORD_STATEMENT &&
            candidate != null
        ) {
            val amount = money(candidate.currency, candidate.amountMinor)
            // Name the exact record (type/category/wallet) so a
            // correction never reads as a repeat of the last
            // message: "Salary income (bKash)", not just amount.
            val kindEn = when (candidate.type) {
                "INCOME" -> "income"
                "TRANSFER" -> "transfer"
                else -> "expense"
            }
            val kindBn = when (candidate.type) {
                "INCOME" -> "আয়"
                "TRANSFER" -> "transfer"
                else -> "খরচ"
            }
            val detailEn = listOfNotNull(
                candidate.categoryHint, kindEn,
                candidate.walletHint?.let { "in $it" }
            ).joinToString(" ")
            val detailBn = listOfNotNull(
                candidate.categoryHint, kindBn,
                candidate.walletHint?.let { "($it)" }
            ).joinToString(" ")
            val detailBl = listOfNotNull(
                candidate.categoryHint, kindEn,
                candidate.walletHint?.let { "($it)" }
            ).joinToString(" ")
            val corrected = classification.corrected
            return text(
                lang,
                if (corrected) {
                    "Corrected: $amount $detailEn. This profile " +
                        "has no wallet yet; Allow on the card " +
                        "below and I will create the wallet and " +
                        "save this record."
                } else {
                    "I understood $amount $detailEn, but this " +
                        "profile has no wallet yet. Allow on the " +
                        "card below and I will create the wallet " +
                        "and save this record."
                },
                if (corrected) {
                    "ঠিক করে দিলাম: $amount $detailBn। এই " +
                        "profile-এ এখনো wallet নেই; নিচের card-এ " +
                        "Allow চাপলে wallet তৈরি করে record save " +
                        "করে দেব।"
                } else {
                    "$amount $detailBn বুঝেছি, কিন্তু এই " +
                        "profile-এ এখনো কোনো wallet নেই। নিচের " +
                        "card-এ Allow চাপলে wallet তৈরি করে এই " +
                        "record save করে দেব।"
                },
                if (corrected) {
                    "Thik kore dilam: $amount $detailBl. Ei " +
                        "profile e ekhono wallet nai; nicher card " +
                        "e Allow tap korle wallet baniye ei record " +
                        "save kore dibo."
                } else {
                    "$amount $detailBl bujhechi, kintu ei profile " +
                        "e ekhono kono wallet nai. Nicher card e " +
                        "Allow tap korle wallet baniye ei record " +
                        "save kore dibo."
                }
            )
        }
        return text(
            lang,
            pick(
                variant,
                "You have no wallet yet, so I cannot total anything. " +
                    "Add your first wallet from Home, then Wallets, " +
                    "record a few expenses, and ask me again.",
                "First add a wallet: Home, then Wallets. Once money " +
                    "and records are in, I can answer with real numbers."
            ),
            pick(
                variant,
                "আপনার এখনো কোনো wallet নেই, তাই কিছুই যোগ করতে পারছি না। " +
                    "Home থেকে Wallets-এ গিয়ে প্রথম wallet যোগ করুন, " +
                    "কিছু খরচ record করুন, তারপর আবার জিজ্ঞেস করুন।",
                "আগে একটি wallet যোগ করুন: Home, তারপর Wallets। টাকা আর " +
                    "record থাকলে আসল সংখ্যা দিয়ে উত্তর দিতে পারব।"
            ),
            pick(
                variant,
                "Tomar ekhono kono wallet nai, tai kichui jog korte " +
                    "parchi na. Home theke Wallets e giye prothom wallet " +
                    "jog koro, kichu khoroch record koro, tarpor abar " +
                    "jiggasa koro.",
                "Age ekta wallet jog koro: Home, tarpor Wallets. Taka ar " +
                    "record thakle asol number diye uttor dite parbo."
            )
        )
    }

    private fun greetingAnswer(facts: AdvisorFacts, lang: Lang, variant: Int): String {
        val spentToday = money(facts, facts.todayExpenseMinor)
        val teaserEn = if (facts.walletCount > 0) {
            " You have spent $spentToday today. What would you " +
                "like to check, or tell me a record like " +
                "\"chips kinechi 160 tk\"."
        } else {
            " Tell me a record like \"salary 10k tk bkash a " +
                "add koro\" and I will set it up for you."
        }
        val teaserBn = if (facts.walletCount > 0) {
            " আজ খরচ হয়েছে $spentToday। কী দেখতে চান, অথবা " +
                "record বলুন যেমন \"চিপস কিনেছি ১৬০ টাকা\"।"
        } else {
            " Record বলুন যেমন \"বেতন ১০ হাজার টাকা বিকাশে\", " +
                "আমি সাজিয়ে দেব।"
        }
        val teaserBl = if (facts.walletCount > 0) {
            " Ajke khoroch hoyeche $spentToday. Ki dekhte chan, " +
                "othoba record bolun jemon \"chips kinechi 160 tk\"."
        } else {
            " Record bolun jemon \"salary 10k tk bkash a add " +
                "korun\", ami sajiye dibo."
        }
        return text(
            lang,
            pick(
                variant,
                "Hello! \uD83D\uDC4B I am your HisabNest " +
                    "advisor - a friendly companion to keep " +
                    "your income, expenses, budget and savings " +
                    "in order. How are you doing today?",
                "Hi there! I am your HisabNest advisor, here " +
                    "beside you for everyday money matters. " +
                    "How is your day going?"
            ) + teaserEn,
            pick(
                variant,
                "হ্যালো! \uD83D\uDC4B আমি আপনার HisabNest " +
                    "advisor - বন্ধুর মতো পাশে থেকে আয়-খরচ, " +
                    "budget আর সঞ্চয়ের হিসাব গুছিয়ে রাখতে " +
                    "সাহায্য করি। আজ কেমন আছেন?",
                "আসসালামু আলাইকুম! আমি আপনার HisabNest " +
                    "advisor, প্রতিদিনের টাকার হিসাবে আপনার " +
                    "সঙ্গী। আজ দিনটা কেমন যাচ্ছে?"
            ) + teaserBn,
            pick(
                variant,
                "Hello! \uD83D\uDC4B Ami apnar HisabNest " +
                    "advisor - bondhur moto pashe theke " +
                    "ay-khoroch, budget ar sanchoyer hisab " +
                    "guchiye rakhte sahajjo kori. Ajke kemon " +
                    "achen?",
                "Assalamu alaikum! Ami apnar HisabNest " +
                    "advisor, protidiner takar hisabe apnar " +
                    "songi. Ajke dinta kemon jacche?"
            ) + teaserBl
        )
    }

    /** Short conversational replies, in the user's own style. */
    private fun smalltalkAnswer(
        classification: AdvisorClassification,
        lang: Lang,
        variant: Int
    ): String = when (classification.smalltalk) {
        AdvisorSmalltalk.HOW_ARE_YOU -> text(
            lang,
            pick(
                variant,
                "I am doing well, thank you! How are you? " +
                    "Tell me a record, or ask about your money.",
                "All good here! How are you doing today?"
            ),
            pick(
                variant,
                "আমি ভালো আছি, ধন্যবাদ! আপনি কেমন আছেন? " +
                    "Record বলুন, অথবা টাকার হিসাব জিজ্ঞেস করুন।",
                "ভালো আছি! আপনি কেমন আছেন আজ?"
            ),
            pick(
                variant,
                "Ami valo achi, dhonnobad! Apni kemon achen? " +
                    "Record bolun, othoba takar hisab jiggasa korun.",
                "Valo achi! Apni kemon achen ajke?"
            )
        )
        AdvisorSmalltalk.IM_FINE -> text(
            lang,
            pick(
                variant,
                "Glad to hear that! What shall we look at: " +
                    "today's spending, budget, or a new record?",
                "Good to know. Tell me a record whenever you " +
                    "are ready, like \"bazar 500 taka\"."
            ),
            pick(
                variant,
                "শুনে ভালো লাগল! কী দেখব: আজকের খরচ, budget, " +
                    "নাকি নতুন record?",
                "ভালো। যখন ইচ্ছা record বলুন, যেমন " +
                    "\"বাজার ৫০০ টাকা\"।"
            ),
            pick(
                variant,
                "Shune valo laglo! Ki dekhbo: ajker khoroch, " +
                    "budget, naki notun record?",
                "Valo. Jokhon iccha record bolo, jemon " +
                    "\"bazar 500 taka\"."
            )
        )
        AdvisorSmalltalk.THANKS -> text(
            lang,
            pick(
                variant,
                "You are welcome! Anything else about your money?",
                "Anytime. Ask me whenever you need a number."
            ),
            pick(
                variant,
                "স্বাগতম! টাকার হিসাব নিয়ে আর কিছু?",
                "যেকোনো সময়। হিসাব দরকার হলে জিজ্ঞেস করুন।"
            ),
            pick(
                variant,
                "Welcome! Takar hisab niye ar kichu?",
                "Jekono somoy. Hisab dorkar hole jiggasa koro."
            )
        )
        AdvisorSmalltalk.BYE -> text(
            lang,
            "Allah hafez! Your records are safe here whenever " +
                "you come back.",
            "আল্লাহ হাফেজ! ফিরে এলেই আপনার record এখানেই পাবেন।",
            "Allah hafez! Fire elei tomar record ekhanei pabe."
        )
        AdvisorSmalltalk.LANGUAGE_ABILITY -> text(
            lang,
            pick(
                variant,
                "Yes, I can speak Bangla and Banglish too. " +
                    "Write the way you like; I will reply " +
                    "in the same style.",
                "Yes! Bangla, Banglish or English - " +
                    "whichever you write in, I will answer " +
                    "in that style."
            ),
            pick(
                variant,
                "হ্যাঁ, আমি বাংলা বলতে পারি, Banglish-ও পারি। " +
                    "আপনি যেভাবে লিখবেন, সেভাবেই উত্তর দেব।",
                "হ্যাঁ পারি! বাংলা, Banglish বা English - " +
                    "যেভাবে লিখবেন সেভাবেই উত্তর দেব।"
            ),
            pick(
                variant,
                "Hya, ami Bangla bolte pari, Banglish-eo " +
                    "pari. Tumi jemon kore likhba, temon " +
                    "korei uttor dibo. Ekhon bolo, ki hisab " +
                    "dekhte chao?",
                "Hya pari! Bangla, Banglish ba English - " +
                    "jevabe likhba sevabei uttor dibo."
            )
        )
        AdvisorSmalltalk.NAME -> text(
            lang,
            "I am your HisabNest advisor, your friendly " +
                "companion for everyday money matters. Ask " +
                "me about your money, or tell me a record.",
            "আমি আপনার HisabNest advisor, প্রতিদিনের টাকার " +
                "হিসাবে আপনার বন্ধুসুলভ সঙ্গী। টাকার হিসাব " +
                "জিজ্ঞেস করুন, অথবা record বলুন।",
            "Ami apnar HisabNest advisor, protidiner takar " +
                "hisabe apnar bondhu-shulov songi. Takar hisab " +
                "jiggasa korun, othoba record bolun."
        )
        AdvisorSmalltalk.IDENTITY -> text(
            lang,
            "I am your HisabNest advisor - a friendly " +
                "companion who helps you track income, " +
                "expenses, budget and savings, and chats " +
                "with you about your day and plans.",
            "আমি আপনার HisabNest advisor - বন্ধুর মতো সঙ্গী, " +
                "আয়, খরচ, budget আর সঞ্চয়ের হিসাব রাখতে " +
                "সাহায্য করি, আপনার দিন আর পরিকল্পনা নিয়েও " +
                "কথা বলতে পারি।",
            "Ami apnar HisabNest advisor - bondhur moto " +
                "songi, ay, khoroch, budget ar sanchoyer hisab " +
                "rakhte sahajjo kori, apnar din ar porikolpona " +
                "niyeo kotha bolte pari."
        )
        AdvisorSmalltalk.ACK, null -> text(
            lang,
            pick(
                variant,
                "Okay. Tell me a record, or ask about spending, " +
                    "budget or balance.",
                "Got it. What next?"
            ),
            pick(
                variant,
                "আচ্ছা। Record বলুন, অথবা খরচ, budget বা " +
                    "balance জিজ্ঞেস করুন।",
                "বুঝলাম। তারপর?"
            ),
            pick(
                variant,
                "Accha. Record bolo, othoba khoroch, budget ba " +
                    "balance jiggasa koro.",
                "Bujhlam. Tarpor?"
            )
        )
    }

    private fun recordAnswer(
        facts: AdvisorFacts,
        classification: AdvisorClassification,
        lang: Lang,
        variant: Int
    ): String {
        val candidate = classification.candidate
        if (candidate == null) {
            val pending = classification.pending
            if (pending != null) {
                return pendingAmountAnswer(facts, pending, lang, variant)
            }
            return text(
                lang,
                "I could not find an amount in that. Tell me like " +
                    "\"bazar 500 taka\" and I will prepare the record.",
                "ওখানে কোনো amount পাইনি। \"বাজার ৫০০ টাকা\" এভাবে বলুন, " +
                    "আমি record তৈরি করে দেব।",
                "Okhane kono amount pai nai. \"bazar 500 taka\" evabe " +
                    "bolo, ami record toiri kore dibo."
            )
        }
        if (classification.candidates.size >= 2) {
            val items = classification.candidates
            val list = items.joinToString(", ") { item ->
                money(item.currency, item.amountMinor) +
                    (item.categoryHint?.let { " ($it)" } ?: "")
            }
            val total = money(
                candidate.currency,
                items.sumOf { it.amountMinor }
            )
            return text(
                lang,
                "I found ${items.size} items: $list. Total $total. " +
                    "The card below is the first one; tap Add to " +
                    "save it, then send the rest again so each " +
                    "gets its own card. Nothing is saved yet.",
                "${items.size} টি item পেয়েছি: $list। মোট $total। " +
                    "নিচের card-টি প্রথমটির; Add চাপলে save হবে, " +
                    "তারপর বাকিগুলো আবার পাঠান যাতে প্রতিটির " +
                    "আলাদা card হয়। এখনো কিছু save হয়নি।",
                "${items.size} ta item peyechi: $list. Mot $total. " +
                    "Nicher card ta prothom tar; Add tap korle " +
                    "save hobe, tarpor bakigulo abar pathao jate " +
                    "prottektar alada card hoy. Ekhono kichu " +
                    "save hoy nai."
            )
        }
        val amount = money(candidate.currency, candidate.amountMinor)
        val category = candidate.categoryHint
        val kindEn = when (candidate.type) {
            "INCOME" -> "income"
            "TRANSFER" -> "transfer"
            else -> "expense"
        }
        val kindBn = when (candidate.type) {
            "INCOME" -> "আয়"
            "TRANSFER" -> "transfer"
            else -> "খরচ"
        }
        val kindBl = when (candidate.type) {
            "INCOME" -> "income"
            "TRANSFER" -> "transfer"
            else -> "khoroch"
        }
        val wallet = candidate.walletHint
        val catEn = buildString {
            if (category != null) append(" in $category")
            if (wallet != null) append(" ($wallet)")
        }
        val catBn = buildString {
            if (category != null) append(" ($category)")
            if (wallet != null) append(" ($wallet)")
        }
        val catBl = catBn
        if (classification.repeated) {
            return text(
                lang,
                "Here it is again: $amount $kindEn$catEn. " +
                    "Tap Add below to save it.",
                "আবার দিলাম: $amount $kindBn$catBn। নিচে " +
                    "Add চাপ দিলে save হবে।",
                "Abar dilam: $amount $kindBl$catBl. Niche " +
                    "Add chap dile save hobe."
            )
        }
        if (classification.corrected) {
            return text(
                lang,
                "Corrected: $amount $kindEn$catEn. Check it and " +
                    "tap Add below to save.",
                "ঠিক করে দিলাম: $amount $kindBn$catBn। ঠিক " +
                    "থাকলে নিচে Add চাপ দিয়ে save করুন।",
                "Thik kore dilam: $amount $kindBl$catBl. Thik " +
                    "thakle niche Add chap diye save koro."
            )
        }
        return text(
            lang,
            pick(
                variant,
                "Got it: $amount $kindEn$catEn. Check it and tap Add " +
                    "below to save.",
                "Noted: $amount $kindEn$catEn. If it looks right, tap " +
                    "Add below."
            ),
            pick(
                variant,
                "বুঝেছি: $amount $kindBn$catBn। ঠিক থাকলে নিচে Add " +
                    "চাপ দিয়ে save করুন।",
                "নোট করেছি: $amount $kindBn$catBn। ঠিক থাকলে নিচে " +
                    "Add চাপ দিন।"
            ),
            pick(
                variant,
                "Bujhechi: $amount $kindBl$catBl. Thik thakle niche " +
                    "Add chap diye save koro.",
                "Note korechi: $amount $kindBl$catBl. Thik thakle " +
                    "niche Add chap dao."
            )
        )
    }

    /**
     * Statement understood, amount missing: ask for it, naming what
     * was understood, instead of the no-records guidance. A bare
     * amount reply completes it (see classify).
     */
    private fun pendingAmountAnswer(
        facts: AdvisorFacts,
        pending: PendingRecord,
        lang: Lang,
        variant: Int
    ): String {
        val whatEn = listOfNotNull(
            pending.categoryHint,
            when (pending.type) {
                "INCOME" -> "income"
                "TRANSFER" -> "transfer"
                else -> "expense"
            },
            pending.walletHint?.let { "in $it" }
        ).joinToString(" ")
        val whatBn = listOfNotNull(
            pending.categoryHint,
            when (pending.type) {
                "INCOME" -> "আয়"
                "TRANSFER" -> "transfer"
                else -> "খরচ"
            },
            pending.walletHint?.let { "($it)" }
        ).joinToString(" ")
        val whatBl = listOfNotNull(
            pending.categoryHint,
            when (pending.type) {
                "INCOME" -> "income"
                "TRANSFER" -> "transfer"
                else -> "khoroch"
            },
            pending.walletHint?.let { "($it)" }
        ).joinToString(" ")
        val usual = pending.usualAmountMinor?.let {
            money(facts.currency, it)
        }
        val usualEn = if (usual != null) {
            " Last time it was $usual; reply with the amount."
        } else {
            " Reply with just the amount, like \"10000 tk\"."
        }
        val usualBn = if (usual != null) {
            " গতবার ছিল $usual; amount টা লিখে পাঠান।"
        } else {
            " শুধু amount টা লিখুন, যেমন \"১০০০০ টাকা\"।"
        }
        val usualBl = if (usual != null) {
            " Gotobar chilo $usual; amount ta likhe pathao."
        } else {
            " Shudhu amount ta bolo, jemon \"10000 tk\"."
        }
        return text(
            lang,
            pick(
                variant,
                "Got it: $whatEn. How much was it?",
                "Understood: $whatEn. What is the amount?"
            ) + usualEn,
            pick(
                variant,
                "বুঝেছি: $whatBn। কত টাকা?",
                "বুঝেছি: $whatBn। Amount কত?"
            ) + usualBn,
            pick(
                variant,
                "Bujhechi: $whatBl. Koto taka?",
                "Bujhlam: $whatBl. Amount koto?"
            ) + usualBl
        )
    }

    private fun memoryAnswer(
        classification: AdvisorClassification,
        memory: AiMemory?,
        lang: Lang,
        variant: Int
    ): String {
        val learned = classification.learned
        if (learned == AiMemoryEngine.SECRET_NOT_STORED) {
            return text(
                lang,
                "I will not store PINs, passwords, OTPs or API " +
                    "keys in my memory, so I have not saved that. " +
                    "Keep secrets in a password manager instead.",
                "PIN, password, OTP বা API key আমি memory-তে রাখি " +
                    "না, তাই ওটা save করিনি। গোপন তথ্য password " +
                    "manager-এ রাখুন।",
                "PIN, password, OTP ba API key ami memory te " +
                    "rakhi na, tai ota save kori nai. Gopon tothyo " +
                    "password manager e rakho."
            )
        }
        if (learned != null) {
            return text(
                lang,
                pick(
                    variant,
                    "Remembered: $learned. I will use it next time. " +
                        "You can view or clear my memory in AI settings.",
                    "Noted and saved on this phone: $learned."
                ),
                pick(
                    variant,
                    "মনে রেখেছি: $learned। পরেরবার এটা ব্যবহার করব। " +
                        "AI settings থেকে memory দেখা বা মোছা যাবে।",
                    "নোট করে রেখেছি এই ফোনে: $learned।"
                ),
                pick(
                    variant,
                    "Mone rekhechi: $learned. Porerbar eta bebohar " +
                        "korbo. AI settings theke memory dekha ba " +
                        "mocha jabe.",
                    "Note kore rekhechi ei phone e: $learned."
                )
            )
        }
        val lines = memory?.let { AiMemoryEngine.summaryLines(it) }
            ?: emptyList()
        if (lines.isEmpty()) {
            return text(
                lang,
                "I have not learned anything yet. Confirm records, " +
                    "correct a category, or tell me \"remember my " +
                    "salary comes to bKash\" and I will learn it " +
                    "on this phone.",
                "এখনো কিছু শিখিনি। Record confirm করুন, category ঠিক " +
                    "করে দিন, অথবা বলুন \"মনে রেখো আমার বেতন বিকাশে " +
                    "আসে\", তাহলে এই ফোনেই শিখে রাখব।",
                "Ekhono kichu shikhini. Record confirm koro, " +
                    "category thik kore dao, othoba bolo \"mone " +
                    "rekho amar salary bkash e ashe\", tahole ei " +
                    "phone ei shikhe rakhbo."
            )
        }
        val joined = lines.joinToString("\n") { "- $it" }
        return text(
            lang,
            "Here is what I have learned on this phone:\n$joined\n" +
                "You can clear it in AI settings.",
            "এই ফোনে যা শিখেছি:\n$joined\nAI settings থেকে মোছা যাবে।",
            "Ei phone e ja shikhechi:\n$joined\n" +
                "AI settings theke mocha jabe."
        )
    }

    /**
     * Proactive insight from real aggregates: the single most
     * useful observation right now, with its numbers.
     */
    private fun insightAnswer(
        facts: AdvisorFacts,
        lang: Lang,
        variant: Int,
        memory: AiMemory? = null
    ): String {
        if (noRecords(facts)) return addRecordsGuidance(lang, variant)
        val lines = mutableListOf<Triple<String, String, String>>()
        if (facts.forecastEndBalanceMinor < 0) {
            lines += Triple(
                "At the current pace this cycle ends " +
                    "${money(facts, -facts.forecastEndBalanceMinor)} " +
                    "short. Cutting the biggest category first helps most.",
                "বর্তমান গতিতে এই cycle শেষে " +
                    "${money(facts, -facts.forecastEndBalanceMinor)} " +
                    "কম পড়বে। সবচেয়ে বড় খাতে কমানোই সবচেয়ে কাজের।",
                "Bortoman gotite ei cycle seshe " +
                    "${money(facts, -facts.forecastEndBalanceMinor)} " +
                    "kom porbe. Sobcheye boro khate komanoi " +
                    "sobcheye kajer."
            )
        }
        val limit = facts.budgetLimitMinor
        if (limit != null && limit > 0 &&
            facts.budgetUsedMinor * 100 / limit >= 80
        ) {
            lines += Triple(
                "Budget is ${percent(facts.budgetUsedMinor * 100.0 / limit)} " +
                    "used with ${facts.daysLeft} days left" +
                    (facts.dailyAllowanceMinor?.let {
                        "; about ${money(facts, it)} a day keeps it safe."
                    } ?: "."),
                "Budget এর ${percent(facts.budgetUsedMinor * 100.0 / limit)} " +
                    "ব্যবহৃত, বাকি ${facts.daysLeft} দিন" +
                    (facts.dailyAllowanceMinor?.let {
                        "; প্রতিদিন প্রায় ${money(facts, it)} রাখলে নিরাপদ।"
                    } ?: "।"),
                "Budget er ${percent(facts.budgetUsedMinor * 100.0 / limit)} " +
                    "bebohrito, baki ${facts.daysLeft} din" +
                    (facts.dailyAllowanceMinor?.let {
                        "; protidin pray ${money(facts, it)} rakhle nirapod."
                    } ?: ".")
            )
        }
        // Category spike vs previous cycle (when provided),
        // else whole-cycle spending already past last cycle.
        val prevByName = facts.prevTopCategories.toMap()
        val spike = facts.topCategories
            .mapNotNull { (name, amount) ->
                val prev = prevByName[name]
                    ?: return@mapNotNull null
                if (prev <= 0L) return@mapNotNull null
                val rise = amount - prev
                if (rise < 50_00L) return@mapNotNull null
                val risePct = rise.toDouble() * 100.0 / prev
                if (risePct < 30.0) return@mapNotNull null
                Triple(name, amount, risePct)
            }
            .maxByOrNull { it.third }
        if (spike != null) {
            val prev = prevByName.getValue(spike.first)
            lines += Triple(
                "${spike.first} jumped to " +
                    "${money(facts, spike.second)} from " +
                    "${money(facts, prev)} last cycle " +
                    "(+${percent(spike.third)}); look there first.",
                "${spike.first} খাতে খরচ আগের cycle-এর " +
                    "${money(facts, prev)} থেকে বেড়ে " +
                    "${money(facts, spike.second)} " +
                    "(+${percent(spike.third)}); আগে এখানেই দেখুন।",
                "${spike.first} khate khoroch ager cycle er " +
                    "${money(facts, prev)} theke bere " +
                    "${money(facts, spike.second)} " +
                    "(+${percent(spike.third)}); age ekhanei dekho."
            )
        } else if (facts.prevCycleExpenseMinor > 0 &&
            facts.cycleExpenseMinor > facts.prevCycleExpenseMinor &&
            facts.daysLeft > 0
        ) {
            lines += Triple(
                "This cycle already passed last cycle's whole " +
                    "spending " +
                    "(${money(facts, facts.prevCycleExpenseMinor)}) " +
                    "with ${facts.daysLeft} days left.",
                "এই cycle-এর খরচ ইতিমধ্যে আগের cycle-এর মোট " +
                    "(${money(facts, facts.prevCycleExpenseMinor)}) " +
                    "ছাড়িয়েছে, বাকি ${facts.daysLeft} দিন।",
                "Ei cycle er khoroch itimodhye ager cycle er mot " +
                    "(${money(facts, facts.prevCycleExpenseMinor)}) " +
                    "chariyeche, baki ${facts.daysLeft} din."
            )
        }
        if (facts.safeToSaveMinor > 0) {
            lines += Triple(
                "You could safely move " +
                    "${money(facts, facts.safeToSaveMinor)} to " +
                    "savings or a goal now.",
                "এখন ${money(facts, facts.safeToSaveMinor)} " +
                    "সঞ্চয় বা goal-এ নিরাপদে রাখা যায়।",
                "Ekhon ${money(facts, facts.safeToSaveMinor)} " +
                    "sanchoy ba goal e nirapode rakha jay."
            )
        }
        if (facts.weekendExpenseMinor > 0 &&
            facts.cycleExpenseMinor > 0
        ) {
            val share = facts.weekendExpenseMinor.toDouble() *
                100.0 / facts.cycleExpenseMinor
            if (share >= 30.0) {
                lines += Triple(
                    "Weekends take ${percent(share)} of spending " +
                        "(${money(facts, facts.weekendExpenseMinor)}); " +
                        "a weekend cap is the easiest single cut.",
                    "ছুটির দিনে খরচ মোটের ${percent(share)} " +
                        "(${money(facts, facts.weekendExpenseMinor)}); " +
                        "weekend cap রাখলেই সবচেয়ে সহজে কমবে।",
                    "Weekends e khoroch moter ${percent(share)} " +
                        "(${money(facts, facts.weekendExpenseMinor)}); " +
                        "weekend cap rakhlei sobcheye shohoje kombe."
                )
            }
        }
        val recurring = facts.recurringExpenseMinor +
            facts.subscriptionExpenseMinor
        if (recurring > 0 && facts.cycleIncomeMinor > 0) {
            val share = recurring.toDouble() * 100.0 /
                facts.cycleIncomeMinor
            if (share >= 10.0) {
                lines += Triple(
                    "Recurring/subscription spending is " +
                        "${money(facts, recurring)} " +
                        "(${percent(share)} of income); cancelling " +
                        "one unused item is a permanent saving.",
                    "Recurring/subscription খরচ " +
                        "${money(facts, recurring)} " +
                        "(আয়ের ${percent(share)}); ব্যবহার না করা " +
                        "একটি বন্ধ করলেই স্থায়ী সাশ্রয়।",
                    "Recurring/subscription khoroch " +
                        "${money(facts, recurring)} " +
                        "(ayer ${percent(share)}); bebohar na kora " +
                        "ekta bondho korlei sthayi sashroy."
                )
            }
        }
        // Remembered preferences, recalled where they help.
        memory?.takeIf { it.enabled }?.let { mem ->
            val rent = mem.rentAmountMinor
            if (rent != null && facts.budgetLimitMinor != null &&
                facts.budgetLimitMinor > 0
            ) {
                val rentShare = rent.toDouble() * 100.0 /
                    facts.budgetLimitMinor
                if (rentShare >= 30.0) {
                    lines += Triple(
                        "Your remembered rent " +
                            "(${money(facts, rent)}) alone is " +
                            "${percent(rentShare)} of the budget, " +
                            "so other categories carry the squeeze.",
                        "মনে রাখা ভাড়া (${money(facts, rent)}) একাই " +
                            "budget-এর ${percent(rentShare)}, তাই " +
                            "চাপটা অন্য খাতে পড়ে।",
                        "Mone rakha vara (${money(facts, rent)}) " +
                            "ekai budget er ${percent(rentShare)}, " +
                            "tai chap ta onno khate pore."
                    )
                }
            }
            mem.salaryDayOfMonth?.let { day ->
                lines += Triple(
                    "Your salary usually arrives on day $day" +
                        (mem.salaryWalletHint?.let {
                            " in $it"
                        } ?: "") +
                        "; plan big spending after that date.",
                    "আপনার বেতন সাধারণত $day তারিখে আসে" +
                        (mem.salaryWalletHint?.let {
                            " $it-এ"
                        } ?: "") +
                        "; বড় খরচ ওই তারিখের পরে রাখুন।",
                    "Tomar salary shadharonoto $day tarikhe ashe" +
                        (mem.salaryWalletHint?.let {
                            " $it e"
                        } ?: "") +
                        "; boro khoroch oi tarikher pore rakho."
                )
            }
        }
        if (facts.billsDueCount > 0 &&
            (facts.nextBillInDays ?: 99) <= 3
        ) {
            lines += Triple(
                "${facts.billsDueCount} bill(s) totalling " +
                    "${money(facts, facts.billsDueMinor)} are due " +
                    "within ${facts.nextBillInDays} day(s).",
                "${facts.billsDueCount} টি bill মোট " +
                    "${money(facts, facts.billsDueMinor)}, " +
                    "${facts.nextBillInDays} দিনের মধ্যে দিতে হবে।",
                "${facts.billsDueCount} ta bill mot " +
                    "${money(facts, facts.billsDueMinor)}, " +
                    "${facts.nextBillInDays} diner moddhe dite hobe."
            )
        }
        if (facts.cardDueMinor > 0) {
            lines += Triple(
                "Card due is ${money(facts, facts.cardDueMinor)}; " +
                    "paying at least the minimum avoids interest.",
                "Card due ${money(facts, facts.cardDueMinor)}; " +
                    "অন্তত minimum টা দিলে সুদ এড়ানো যাবে।",
                "Card due ${money(facts, facts.cardDueMinor)}; " +
                    "ontoto minimum ta dile shud erano jabe."
            )
        }
        val top = facts.topCategories.firstOrNull()
        if (top != null && facts.cycleExpenseMinor > 0 &&
            top.second * 100 / facts.cycleExpenseMinor >= 25
        ) {
            lines += Triple(
                "${top.first} is " +
                    "${percent(top.second * 100.0 / facts.cycleExpenseMinor)} " +
                    "of this cycle's spending (${money(facts, top.second)}).",
                "${top.first} এই cycle এর খরচের " +
                    "${percent(top.second * 100.0 / facts.cycleExpenseMinor)} " +
                    "(${money(facts, top.second)})।",
                "${top.first} ei cycle er khorocher " +
                    "${percent(top.second * 100.0 / facts.cycleExpenseMinor)} " +
                    "(${money(facts, top.second)})."
            )
        }
        if (facts.cycleIncomeMinor > 0) {
            val rate = facts.savingsRatePercent
            lines += if (rate >= 20) {
                Triple(
                    "Savings rate is ${percent(rate)} this cycle, " +
                        "which is healthy. Moving the surplus to a " +
                        "goal keeps it safe.",
                    "এই cycle এ সঞ্চয়ের হার ${percent(rate)}, ভালো " +
                        "অবস্থা। বাড়তি টাকা goal এ রাখলে নিরাপদ থাকবে।",
                    "Ei cycle e sanchoyer har ${percent(rate)}, " +
                        "valo obostha. Barti taka goal e rakhle " +
                        "nirapod thakbe."
                )
            } else {
                Triple(
                    "Savings rate is ${percent(rate)} this cycle. " +
                        "Even a small daily cap lifts it quickly.",
                    "এই cycle এ সঞ্চয়ের হার ${percent(rate)}। ছোট " +
                        "একটা দৈনিক সীমা রাখলেই দ্রুত বাড়বে।",
                    "Ei cycle e sanchoyer har ${percent(rate)}. " +
                        "Choto ekta doinik sima rakhlei druto barbe."
                )
            }
        }
        if (lines.isEmpty()) {
            return text(
                lang,
                "Nothing needs attention right now: spending is " +
                    "${money(facts, facts.cycleExpenseMinor)} this " +
                    "cycle and the forecast end balance is " +
                    "${money(facts, facts.forecastEndBalanceMinor)}.",
                "এখনই মনোযোগ দেওয়ার মতো কিছু নেই: এই cycle এ খরচ " +
                    "${money(facts, facts.cycleExpenseMinor)}, শেষে " +
                    "আনুমানিক balance " +
                    "${money(facts, facts.forecastEndBalanceMinor)}।",
                "Ekhoni monojog dewar moto kichu nai: ei cycle e " +
                    "khoroch ${money(facts, facts.cycleExpenseMinor)}, " +
                    "seshe anumanik balance " +
                    "${money(facts, facts.forecastEndBalanceMinor)}."
            )
        }
        val picked = lines.take(6)
        return text(
            lang,
            picked.joinToString(" ") { it.first },
            picked.joinToString(" ") { it.second },
            picked.joinToString(" ") { it.third }
        )
    }

    /**
     * Parenthetical naming where [incomeMinor] came from, in the
     * answer's language: "(all from Salary)", "(Salary X,
     * Bonus Y)", or an honest "(source not recorded)" when the
     * breakdown was not provided / the records have no category.
     * Never invents a source.
     */
    private fun incomeSourceClause(
        facts: AdvisorFacts,
        period: AdvisorPeriod,
        incomeMinor: Long,
        lang: Lang
    ): String {
        if (incomeMinor <= 0) return ""
        val sources = facts.incomeSources[period]
            .orEmpty()
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
        fun label(name: String): String = name.ifBlank {
            text(lang, "no category", "খাত দেওয়া নেই", "khat deya nai")
        }
        if (sources.isEmpty()) {
            return text(
                lang,
                " (source not recorded)",
                " (উৎস record করা নেই)",
                " (source record kora nai)"
            )
        }
        if (sources.size == 1 && sources[0].second >= incomeMinor) {
            val name = sources[0].first
            if (name.isBlank()) {
                return text(
                    lang,
                    " (no category recorded)",
                    " (খাত record করা নেই)",
                    " (khat record kora nai)"
                )
            }
            return text(
                lang,
                " (all from $name)",
                " (সবটাই $name থেকে)",
                " (shobtai $name theke)"
            )
        }
        val shown = sources.take(3)
        val parts = shown.map {
            "${label(it.first)} ${money(facts, it.second)}"
        }.toMutableList()
        val rest = incomeMinor - shown.sumOf { it.second }
        if (rest > 0) {
            parts += text(lang, "other", "অন্যান্য", "onnanno") +
                " " + money(facts, rest)
        }
        return " (" + parts.joinToString(", ") + ")"
    }

    /**
     * Full expense detail list for [period]: every category/item
     * line with its amount, largest first, one per line. Falls
     * back to the cycle top categories when no breakdown was
     * provided. At most 30 lines are spelled out; anything past
     * that is summed into one honest "more" line, never dropped
     * silently. Empty string when there is nothing to list.
     */
    private fun expenseDetailList(
        facts: AdvisorFacts,
        period: AdvisorPeriod,
        lang: Lang,
        override: List<ExpenseDetail>? = null,
        header: Triple<String, String, String>? = null
    ): String {
        var details = (override ?: facts.expenseBreakdown[period])
            .orEmpty()
            .filter { it.amountMinor > 0 }
            .sortedByDescending { it.amountMinor }
        if (details.isEmpty() && override == null &&
            period == AdvisorPeriod.CYCLE
        ) {
            details = facts.topCategories
                .filter { it.second > 0 }
                .map { ExpenseDetail(it.first, "", it.second) }
        }
        if (details.isEmpty()) return ""
        fun label(detail: ExpenseDetail): String {
            val category = detail.category.ifBlank {
                text(
                    lang, "No category", "খাত দেওয়া নেই",
                    "Khat deya nai"
                )
            }
            val item = detail.item.trim()
            val base = if (item.isEmpty() ||
                item.equals(category, ignoreCase = true)
            ) {
                category
            } else {
                "$category — $item"
            }
            return if (detail.count > 1) {
                base + text(
                    lang, " (${detail.count} times)",
                    " (${detail.count} বার)",
                    " (${detail.count} bar)"
                )
            } else {
                base
            }
        }
        val shown = details.take(30)
        val lines = shown.map {
            "• ${label(it)}: ${money(facts, it.amountMinor)}"
        }.toMutableList()
        val rest = details.drop(30)
        if (rest.isNotEmpty()) {
            lines += "• " + text(
                lang,
                "and ${rest.size} more: " +
                    money(facts, rest.sumOf { it.amountMinor }),
                "আরও ${rest.size}টি: " +
                    money(facts, rest.sumOf { it.amountMinor }),
                "aro ${rest.size}ta: " +
                    money(facts, rest.sumOf { it.amountMinor })
            )
        }
        val headerText = header?.let {
            text(lang, it.first, it.second, it.third)
        } ?: text(
            lang, "Expense details:", "খরচের বিবরণ:",
            "Khoroch er details:"
        )
        return "\n" + headerText + "\n" + lines.joinToString("\n")
    }

    /** Every income source for [period], amount + share. */
    private fun incomeDetailList(
        facts: AdvisorFacts,
        period: AdvisorPeriod,
        lang: Lang,
        header: Triple<String, String, String>? = null
    ): String {
        val sources = facts.incomeSources[period]
            .orEmpty()
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
        if (sources.isEmpty()) return ""
        val total = sources.sumOf { it.second }
        val lines = sources.map { (name, amount) ->
            val label = name.ifBlank {
                text(
                    lang, "No category", "খাত দেওয়া নেই",
                    "Khat deya nai"
                )
            }
            val share = if (total > 0) {
                " (" + percent(
                    amount.toDouble() * 100.0 / total
                ) + ")"
            } else {
                ""
            }
            AdvisorDetailLine(label, amount, share.trim())
        }
        return detailList(
            facts, lang,
            header ?: Triple(
                "Income details:", "আয়ের বিবরণ:",
                "Ay er details:"
            ),
            lines
        )
    }

    /** Generic bullet detail list, max 30 + honest more line. */
    private fun detailList(
        facts: AdvisorFacts,
        lang: Lang,
        header: Triple<String, String, String>,
        details: List<AdvisorDetailLine>
    ): String {
        if (details.isEmpty()) return ""
        val shown = details.take(30)
        val lines = shown.map { line ->
            buildString {
                append("• ").append(line.label)
                line.amountMinor?.let {
                    append(": ").append(money(facts, it))
                }
                if (line.detail.isNotBlank()) {
                    append(" (").append(line.detail).append(")")
                }
            }
        }.toMutableList()
        val rest = details.drop(30)
        if (rest.isNotEmpty()) {
            val restAmount = rest.mapNotNull { it.amountMinor }
                .takeIf { it.isNotEmpty() }?.sum()
            lines += "• " + text(
                lang,
                "and ${rest.size} more" +
                    (restAmount?.let {
                        ": " + money(facts, it)
                    } ?: ""),
                "আরও ${rest.size}টি" +
                    (restAmount?.let {
                        ": " + money(facts, it)
                    } ?: ""),
                "aro ${rest.size}ta" +
                    (restAmount?.let {
                        ": " + money(facts, it)
                    } ?: "")
            )
        }
        return "\n" + text(
            lang, header.first, header.second, header.third
        ) + "\n" + lines.joinToString("\n")
    }

    private fun spendingAnswer(
        facts: AdvisorFacts,
        classification: AdvisorClassification,
        lang: Lang,
        variant: Int
    ): String {
        yesterdayMissing(facts, classification, lang)
            ?.let { return it }
        if (noRecords(facts)) return addRecordsGuidance(lang, variant)
        val (income, expense) = when (classification.period) {
            AdvisorPeriod.TODAY -> facts.todayIncomeMinor to facts.todayExpenseMinor
            AdvisorPeriod.YESTERDAY ->
                (facts.yesterdayIncomeMinor ?: 0L) to
                    (facts.yesterdayExpenseMinor ?: 0L)
            AdvisorPeriod.WEEK -> facts.weekIncomeMinor to facts.weekExpenseMinor
            AdvisorPeriod.CYCLE -> facts.cycleIncomeMinor to facts.cycleExpenseMinor
            AdvisorPeriod.PREV_CYCLE ->
                facts.prevCycleIncomeMinor to facts.prevCycleExpenseMinor
        }
        val whenName = periodName(classification.period, lang)
        val spent = money(facts, expense)
        val earned = money(facts, income)
        val sourceEn = incomeSourceClause(
            facts, classification.period, income, Lang.EN
        )
        val sourceBn = incomeSourceClause(
            facts, classification.period, income, Lang.BN
        )
        val sourceBl = incomeSourceClause(
            facts, classification.period, income, Lang.BANGLISH
        )
        val over = expense - income
        val extraEn = buildString {
            if (income > 0 && over > 0) {
                append(
                    " That is ${money(facts, over)} more than the " +
                        "$earned income$sourceEn, which is why it " +
                        "feels like overspending."
                )
            } else if (income > 0) {
                append(
                    " Income was $earned$sourceEn, so you " +
                        "stayed within it."
                )
            }
        }
        val extraBn = buildString {
            if (income > 0 && over > 0) {
                append(
                    " আয় $earned$sourceBn এর চেয়ে ${money(facts, over)} " +
                        "বেশি, " +
                        "তাই বেশি খরচ মনে হচ্ছে।"
                )
            } else if (income > 0) {
                append(" আয় ছিল $earned$sourceBn, তাই সীমার মধ্যে আছেন।")
            }
        }
        val extraBl = buildString {
            if (income > 0 && over > 0) {
                append(
                    " Ay $earned$sourceBl er cheye ${money(facts, over)} " +
                        "beshi, " +
                        "tai beshi khoroch mone hocche."
                )
            } else if (income > 0) {
                append(" Ay chilo $earned$sourceBl, tai simar moddhe acho.")
            }
        }
        return text(
            lang,
            pick(
                variant,
                "You spent $spent $whenName.",
                "Spending $whenName comes to $spent."
            ) + extraEn + expenseDetailList(
                facts, classification.period, Lang.EN
            ),
            pick(
                variant,
                "${whenName.replaceFirstChar { it.uppercase() }} খরচ " +
                    "হয়েছে $spent।",
                "$whenName মোট খরচ $spent।"
            ) + extraBn + expenseDetailList(
                facts, classification.period, Lang.BN
            ),
            pick(
                variant,
                "${whenName.replaceFirstChar { it.uppercase() }} khoroch " +
                    "hoyeche $spent.",
                "$whenName mot khoroch $spent."
            ) + extraBl + expenseDetailList(
                facts, classification.period, Lang.BANGLISH
            )
        )
    }

    private fun incomeAnswer(
        facts: AdvisorFacts,
        classification: AdvisorClassification,
        lang: Lang,
        variant: Int
    ): String {
        yesterdayMissing(facts, classification, lang)
            ?.let { return it }
        if (noRecords(facts)) return addRecordsGuidance(lang, variant)
        val (income, expense) = when (classification.period) {
            AdvisorPeriod.TODAY -> facts.todayIncomeMinor to facts.todayExpenseMinor
            AdvisorPeriod.YESTERDAY ->
                (facts.yesterdayIncomeMinor ?: 0L) to
                    (facts.yesterdayExpenseMinor ?: 0L)
            AdvisorPeriod.WEEK -> facts.weekIncomeMinor to facts.weekExpenseMinor
            AdvisorPeriod.CYCLE -> facts.cycleIncomeMinor to facts.cycleExpenseMinor
            AdvisorPeriod.PREV_CYCLE ->
                facts.prevCycleIncomeMinor to facts.prevCycleExpenseMinor
        }
        val whenName = periodName(classification.period, lang)
        val earned = money(facts, income)
        val spent = money(facts, expense)
        val sourceEn = incomeSourceClause(
            facts, classification.period, income, Lang.EN
        )
        val sourceBn = incomeSourceClause(
            facts, classification.period, income, Lang.BN
        )
        val sourceBl = incomeSourceClause(
            facts, classification.period, income, Lang.BANGLISH
        )
        return text(
            lang,
            pick(
                variant,
                "Income $whenName is $earned$sourceEn, against " +
                    "$spent of spending.",
                "You earned $earned$sourceEn $whenName and " +
                    "spent $spent."
            ),
            pick(
                variant,
                "$whenName আয় $earned$sourceBn, খরচ $spent।",
                "$whenName আয় হয়েছে $earned$sourceBn, আর খরচ $spent।"
            ),
            pick(
                variant,
                "$whenName ay $earned$sourceBl, khoroch $spent.",
                "$whenName ay hoyeche $earned$sourceBl, ar " +
                    "khoroch $spent."
            )
        )
    }

    private fun balanceAnswer(facts: AdvisorFacts, lang: Lang, variant: Int): String {
        val total = money(facts, facts.totalBalanceMinor)
        val wallets = facts.walletCount
        return text(
            lang,
            pick(
                variant,
                "Your total balance is $total across $wallets wallet(s).",
                "Altogether you have $total in $wallets wallet(s)."
            ),
            pick(
                variant,
                "আপনার মোট balance $total, $wallets টি wallet মিলিয়ে।",
                "সব মিলিয়ে আপনার কাছে $total আছে $wallets টি wallet-এ।"
            ),
            pick(
                variant,
                "Tomar mot balance $total, $wallets ta wallet miliye.",
                "Shob miliye tomar kache $total ache $wallets ta wallet e."
            )
        )
    }

    private fun budgetAnswer(
        facts: AdvisorFacts,
        classification: AdvisorClassification,
        lang: Lang,
        variant: Int
    ): String {
        val limit = facts.budgetLimitMinor
        if (limit == null) {
            val spent = money(facts, facts.cycleExpenseMinor)
            return text(
                lang,
                pick(
                    variant,
                    "No overall budget is set for this cycle. You have " +
                        "spent $spent so far with ${facts.daysLeft} " +
                        "days left. Set a budget in Stats and I can " +
                        "track what is safe to spend.",
                    "There is no budget for this cycle yet, so there is " +
                        "no safe-spend number. Spending so far is " +
                        "$spent; set a budget in Stats to get one."
                ),
                pick(
                    variant,
                    "এই cycle-এর জন্য কোনো overall budget set করা নেই। " +
                        "এখন পর্যন্ত খরচ $spent, বাকি ${facts.daysLeft} " +
                        "দিন। Stats-এ budget set করলে নিরাপদ খরচের হিসাব " +
                        "দিতে পারব।",
                    "এই cycle-এ budget নেই, তাই নিরাপদ খরচের সংখ্যা নেই। " +
                        "এখন পর্যন্ত খরচ $spent; Stats-এ budget set করুন।"
                ),
                pick(
                    variant,
                    "Ei cycle er jonno kono overall budget set kora nai. " +
                        "Ekhon porjonto khoroch $spent, baki " +
                        "${facts.daysLeft} din. Stats e budget set korle " +
                        "nirapod khorocher hisab dite parbo.",
                    "Ei cycle e budget nai, tai nirapod khorocher number " +
                        "nai. Ekhon porjonto khoroch $spent; Stats e " +
                        "budget set koro."
                )
            )
        }
        val left = limit - facts.budgetUsedMinor
        val limitText = money(facts, limit)
        val usedText = money(facts, facts.budgetUsedMinor)
        val leftText = money(facts, abs(left))
        val daily = facts.dailyAllowanceMinor
        val dailyEn = daily?.let {
            " That is about ${money(facts, it)} a day for the " +
                "remaining ${facts.daysLeft} days."
        } ?: ""
        val dailyBn = daily?.let {
            " বাকি ${facts.daysLeft} দিনে প্রতিদিন প্রায় " +
                "${money(facts, it)} করে।"
        } ?: ""
        val dailyBl = daily?.let {
            " Baki ${facts.daysLeft} dine protidin pray " +
                "${money(facts, it)} kore."
        } ?: ""
        if (left < 0) {
            return text(
                lang,
                pick(
                    variant,
                    "You are over budget: $usedText used of $limitText, " +
                        "so $leftText over with ${facts.daysLeft} days left.",
                    "Budget exceeded. Limit $limitText, used $usedText, " +
                        "which is $leftText too much."
                ),
                pick(
                    variant,
                    "Budget ছাড়িয়ে গেছে: $limitText এর মধ্যে $usedText " +
                        "ব্যবহৃত, অর্থাৎ $leftText বেশি, বাকি " +
                        "${facts.daysLeft} দিন।",
                    "Budget শেষ। সীমা $limitText, ব্যবহৃত $usedText, " +
                        "$leftText বেশি খরচ হয়েছে।"
                ),
                pick(
                    variant,
                    "Budget chariye geche: $limitText er moddhe " +
                        "$usedText used, mane $leftText beshi, baki " +
                        "${facts.daysLeft} din.",
                    "Budget shesh. Limit $limitText, used $usedText, " +
                        "$leftText beshi khoroch hoyeche."
                )
            )
        }
        val safeToday = daily?.let { minOf(it, left) } ?: left
        if (classification.period == AdvisorPeriod.TODAY) {
            val safe = money(facts, safeToday)
            return text(
                lang,
                pick(
                    variant,
                    "Safe to spend today: up to $safe. Budget left is " +
                        "$leftText of $limitText." + dailyEn,
                    "Keep today within $safe and the budget stays on " +
                        "track; $leftText remains overall."
                ),
                pick(
                    variant,
                    "আজ নিরাপদ খরচ সর্বোচ্চ $safe। Budget বাকি " +
                        "$leftText / $limitText।" + dailyBn,
                    "আজ $safe এর মধ্যে থাকলে budget ঠিক থাকবে; মোট " +
                        "বাকি $leftText।"
                ),
                pick(
                    variant,
                    "Ajke nirapod khoroch sorbochcho $safe. Budget baki " +
                        "$leftText / $limitText." + dailyBl,
                    "Ajke $safe er moddhe thakle budget thik thakbe; " +
                        "mot baki $leftText."
                )
            )
        }
        return text(
            lang,
            pick(
                variant,
                "Budget: $usedText used of $limitText, so $leftText " +
                    "left." + dailyEn,
                "You still have $leftText of your $limitText budget." +
                    dailyEn
            ),
            pick(
                variant,
                "Budget: $limitText এর মধ্যে $usedText ব্যবহৃত, বাকি " +
                    "$leftText।" + dailyBn,
                "আপনার $limitText budget-এর $leftText এখনো বাকি।" +
                    dailyBn
            ),
            pick(
                variant,
                "Budget: $limitText er moddhe $usedText used, baki " +
                    "$leftText." + dailyBl,
                "Tomar $limitText budget er $leftText ekhono baki." +
                    dailyBl
            )
        )
    }

    private fun savingsAnswer(facts: AdvisorFacts, lang: Lang, variant: Int): String {
        if (noRecords(facts) || facts.cycleIncomeMinor == 0L) {
            return if (noRecords(facts)) {
                addRecordsGuidance(lang, variant)
            } else {
                text(
                    lang,
                    "No income is recorded this cycle, so a savings " +
                        "rate cannot be calculated yet. Record your " +
                        "income first, then ask again.",
                    "এই cycle-এ কোনো আয় record করা নেই, তাই সঞ্চয়ের হার " +
                        "হিসাব করা যাচ্ছে না। আগে আয় record করুন।",
                    "Ei cycle e kono ay record kora nai, tai sanchoyer " +
                        "har hisab kora jacche na. Age ay record koro."
                )
            }
        }
        val rate = percent(facts.savingsRatePercent)
        val saved = money(
            facts, facts.cycleIncomeMinor - facts.cycleExpenseMinor
        )
        val top = facts.topCategories.firstOrNull()
        val tipEn = buildString {
            if (top != null) {
                append(
                    " To save more, start with ${top.first} " +
                        "(${money(facts, top.second)} this cycle), " +
                        "your biggest category."
                )
            }
            facts.dailyAllowanceMinor?.let {
                append(
                    " Staying within ${money(facts, it)} a day for " +
                        "the last ${facts.daysLeft} days protects it."
                )
            }
            if (facts.safeToSaveMinor > 0) {
                append(
                    " Safe to move to savings now: " +
                        "${money(facts, facts.safeToSaveMinor)}."
                )
            }
        }
        val tipBn = buildString {
            if (top != null) {
                append(
                    " বেশি সঞ্চয়ের জন্য প্রথমে ${top.first} খাত " +
                        "(${money(facts, top.second)}) কমান, এটাই " +
                        "সবচেয়ে বড় খরচ।"
                )
            }
            facts.dailyAllowanceMinor?.let {
                append(
                    " বাকি ${facts.daysLeft} দিন প্রতিদিন " +
                        "${money(facts, it)} এর মধ্যে থাকলে সঞ্চয় " +
                        "ঠিক থাকবে।"
                )
            }
            if (facts.safeToSaveMinor > 0) {
                append(
                    " এখন নিরাপদে সঞ্চয়ে রাখা যায় " +
                        "${money(facts, facts.safeToSaveMinor)}।"
                )
            }
        }
        val tipBl = buildString {
            if (top != null) {
                append(
                    " Beshi sanchoyer jonno prothome ${top.first} khat " +
                        "(${money(facts, top.second)}) komao, etai " +
                        "sobcheye boro khoroch."
                )
            }
            facts.dailyAllowanceMinor?.let {
                append(
                    " Baki ${facts.daysLeft} din protidin " +
                        "${money(facts, it)} er moddhe thakle sanchoy " +
                        "thik thakbe."
                )
            }
            if (facts.safeToSaveMinor > 0) {
                append(
                    " Ekhon nirapode sanchoye rakha jay " +
                        "${money(facts, facts.safeToSaveMinor)}."
                )
            }
        }
        return text(
            lang,
            pick(
                variant,
                "Your savings rate this cycle is $rate, keeping $saved " +
                    "of your income.",
                "You are saving $rate of your income this cycle " +
                    "($saved kept)."
            ) + tipEn,
            pick(
                variant,
                "এই cycle-এ আপনার সঞ্চয়ের হার $rate, আয়ের $saved " +
                    "থেকে যাচ্ছে।",
                "এই cycle-এ আয়ের $rate সঞ্চয় হচ্ছে ($saved থেকে যাচ্ছে)।"
            ) + tipBn,
            pick(
                variant,
                "Ei cycle e tomar sanchoyer har $rate, ayer $saved " +
                    "theke jacche.",
                "Ei cycle e ayer $rate sanchoy hocche ($saved theke " +
                    "jacche)."
            ) + tipBl
        )
    }

    private fun goalsAnswer(facts: AdvisorFacts, lang: Lang, variant: Int): String {
        if (facts.goalsCount == 0) {
            return text(
                lang,
                pick(
                    variant,
                    "You have no savings goal yet. Create one in " +
                        "Regulars, then Goals, and I will track how " +
                        "close you are.",
                    "No goals set up yet. Add one under Regulars, " +
                        "Goals, and ask me again for progress."
                ),
                pick(
                    variant,
                    "আপনার এখনো কোনো সঞ্চয়ের goal নেই। Regulars থেকে " +
                        "Goals-এ একটি তৈরি করুন, আমি অগ্রগতি হিসাব রাখব।",
                    "এখনো কোনো goal নেই। Regulars-এর Goals-এ একটি যোগ " +
                        "করে আবার জিজ্ঞেস করুন।"
                ),
                pick(
                    variant,
                    "Tomar ekhono kono sanchoyer goal nai. Regulars " +
                        "theke Goals e ekta toiri koro, ami ogrogoti " +
                        "hisab rakhbo.",
                    "Ekhono kono goal nai. Regulars er Goals e ekta jog " +
                        "kore abar jiggasa koro."
                )
            )
        }
        val saved = money(facts, facts.goalsSavedMinor)
        val target = money(facts, facts.goalsTargetMinor)
        val remaining = money(
            facts, maxOf(0L, facts.goalsTargetMinor - facts.goalsSavedMinor)
        )
        val pct = if (facts.goalsTargetMinor > 0) {
            percent(
                facts.goalsSavedMinor.toDouble() * 100.0 /
                    facts.goalsTargetMinor.toDouble()
            )
        } else {
            percent(0.0)
        }
        return text(
            lang,
            pick(
                variant,
                "Across ${facts.goalsCount} goal(s) you have saved " +
                    "$saved of $target ($pct), with $remaining to go.",
                "Goal progress: $saved saved toward $target, that " +
                    "is $pct done and $remaining remaining."
            ),
            pick(
                variant,
                "${facts.goalsCount} টি goal-এ $target এর মধ্যে " +
                    "$saved জমেছে ($pct), বাকি $remaining।",
                "Goal-এর অগ্রগতি: $target লক্ষ্যে $saved জমেছে, " +
                    "$pct সম্পূর্ণ, বাকি $remaining।"
            ),
            pick(
                variant,
                "${facts.goalsCount} ta goal e $target er moddhe " +
                    "$saved jomeche ($pct), baki $remaining.",
                "Goal er ogrogoti: $target lokkhe $saved jomeche, " +
                    "$pct shesh, baki $remaining."
            )
        )
    }

    private fun debtsAnswer(facts: AdvisorFacts, lang: Lang, variant: Int): String {
        val owe = money(facts, facts.oweOutstandingMinor)
        val lent = money(facts, facts.lentOutstandingMinor)
        val card = money(facts, facts.cardDueMinor)
        val monthly = money(facts, facts.monthlyDebtPaymentMinor)
        if (facts.oweOutstandingMinor == 0L && facts.cardDueMinor == 0L &&
            facts.lentOutstandingMinor == 0L
        ) {
            return text(
                lang,
                pick(
                    variant,
                    "Good news: no loans, card dues or money lent out " +
                        "are outstanding right now.",
                    "You are debt-free on the records: nothing owed, " +
                        "no card due, nothing lent."
                ),
                pick(
                    variant,
                    "ভালো খবর: এখন কোনো ঋণ, card due বা ধার দেওয়া টাকা " +
                        "বাকি নেই।",
                    "Record অনুযায়ী আপনি ঋণমুক্ত: কিছু দিতে হবে না, " +
                        "card due নেই, ধারও দেওয়া নেই।"
                ),
                pick(
                    variant,
                    "Valo khobor: ekhon kono rin, card due ba dhar deya " +
                        "taka baki nai.",
                    "Record onujayi tumi rinmukto: kichu dite hobe na, " +
                        "card due nai, dharo deya nai."
                )
            )
        }
        val nextEn = if (facts.nextDebtDueMinor != null &&
            facts.nextDebtDueInDays != null
        ) {
            " Next payment ${money(facts, facts.nextDebtDueMinor)} " +
                "is due in ${facts.nextDebtDueInDays} day(s)."
        } else {
            ""
        }
        val nextBn = if (facts.nextDebtDueMinor != null &&
            facts.nextDebtDueInDays != null
        ) {
            " পরের কিস্তি ${money(facts, facts.nextDebtDueMinor)}, " +
                "${facts.nextDebtDueInDays} দিনের মধ্যে দিতে হবে।"
        } else {
            ""
        }
        val nextBl = if (facts.nextDebtDueMinor != null &&
            facts.nextDebtDueInDays != null
        ) {
            " Porer kisti ${money(facts, facts.nextDebtDueMinor)}, " +
                "${facts.nextDebtDueInDays} diner moddhe dite hobe."
        } else {
            ""
        }
        return text(
            lang,
            pick(
                variant,
                "You owe $owe, card due is $card, and you have lent " +
                    "out $lent. Monthly debt payments total $monthly.",
                "Debt picture: $owe owed, $card on cards, $lent " +
                    "lent to others, $monthly going out monthly."
            ) + nextEn,
            pick(
                variant,
                "আপনার ঋণ বাকি $owe, card due $card, আর ধার দিয়েছেন " +
                    "$lent। মাসিক কিস্তি মোট $monthly।",
                "ঋণের চিত্র: দিতে হবে $owe, card-এ $card, ধার " +
                    "দিয়েছেন $lent, মাসে কিস্তি $monthly।"
            ) + nextBn,
            pick(
                variant,
                "Tomar rin baki $owe, card due $card, ar dhar " +
                    "diyechen $lent. Masik kisti mot $monthly.",
                "Riner chitro: dite hobe $owe, card e $card, dhar " +
                    "diyechen $lent, mashe kisti $monthly."
            ) + nextBl
        )
    }

    private fun billsAnswer(facts: AdvisorFacts, lang: Lang, variant: Int): String {
        if (facts.billsDueCount == 0) {
            return text(
                lang,
                pick(
                    variant,
                    "No bills are due right now. I will count them " +
                        "here as their dates come close.",
                    "Nothing due: no unpaid bills are waiting."
                ),
                pick(
                    variant,
                    "এখন কোনো bill বাকি নেই। তারিখ কাছে এলে এখানে " +
                        "দেখাব।",
                    "কিছু বাকি নেই: কোনো unpaid bill অপেক্ষা করছে না।"
                ),
                pick(
                    variant,
                    "Ekhon kono bill baki nai. Tarikh kache ele ekhane " +
                        "dekhabo.",
                    "Kichu baki nai: kono unpaid bill opekkha korche na."
                )
            )
        }
        val amount = money(facts, facts.billsDueMinor)
        val nextEn = facts.nextBillInDays?.let {
            " The next one is due in $it day(s)."
        } ?: ""
        val nextBn = facts.nextBillInDays?.let {
            " পরেরটি $it দিনের মধ্যে দিতে হবে।"
        } ?: ""
        val nextBl = facts.nextBillInDays?.let {
            " Porerti $it diner moddhe dite hobe."
        } ?: ""
        return text(
            lang,
            pick(
                variant,
                "${facts.billsDueCount} bill(s) totalling $amount " +
                    "are due.",
                "Bills due: ${facts.billsDueCount}, adding up to $amount."
            ) + nextEn,
            pick(
                variant,
                "${facts.billsDueCount} টি bill বাকি, মোট $amount।",
                "বাকি bill ${facts.billsDueCount} টি, মোট $amount।"
            ) + nextBn,
            pick(
                variant,
                "${facts.billsDueCount} ta bill baki, mot $amount.",
                "Baki bill ${facts.billsDueCount} ta, mot $amount."
            ) + nextBl
        )
    }

    private fun forecastAnswer(facts: AdvisorFacts, lang: Lang, variant: Int): String {
        if (noRecords(facts)) return addRecordsGuidance(lang, variant)
        val expense = money(facts, facts.forecastExpenseMinor)
        val endBalance = money(facts, facts.forecastEndBalanceMinor)
        val spent = money(facts, facts.cycleExpenseMinor)
        return text(
            lang,
            pick(
                variant,
                "At the current pace, cycle spending is heading for " +
                    "about $expense, leaving an end balance near " +
                    "$endBalance. You have spent $spent so far with " +
                    "${facts.daysLeft} days left, and your health " +
                    "score is ${facts.healthScore}/100.",
                "Forecast: roughly $expense of spending this cycle " +
                    "and about $endBalance left at the end, from " +
                    "$spent spent so far. Health score " +
                    "${facts.healthScore}/100."
            ),
            pick(
                variant,
                "বর্তমান গতিতে cycle-এর খরচ প্রায় $expense হতে পারে, " +
                    "শেষে balance থাকবে প্রায় $endBalance। এখন পর্যন্ত " +
                    "খরচ $spent, বাকি ${facts.daysLeft} দিন, health " +
                    "score ${facts.healthScore}/100।",
                "অনুমান: এই cycle-এ খরচ প্রায় $expense, শেষে প্রায় " +
                    "$endBalance থাকবে; এখন পর্যন্ত খরচ $spent। Health " +
                    "score ${facts.healthScore}/100।"
            ),
            pick(
                variant,
                "Bortoman gotite cycle er khoroch pray $expense hote " +
                    "pare, seshe balance thakbe pray $endBalance. Ekhon " +
                    "porjonto khoroch $spent, baki ${facts.daysLeft} " +
                    "din, health score ${facts.healthScore}/100.",
                "Onuman: ei cycle e khoroch pray $expense, seshe pray " +
                    "$endBalance thakbe; ekhon porjonto khoroch $spent. " +
                    "Health score ${facts.healthScore}/100."
            )
        )
    }

    private fun compareAnswer(facts: AdvisorFacts, lang: Lang, variant: Int): String {
        if (noRecords(facts)) return addRecordsGuidance(lang, variant)
        val expenseDiff = facts.cycleExpenseMinor - facts.prevCycleExpenseMinor
        val incomeDiff = facts.cycleIncomeMinor - facts.prevCycleIncomeMinor
        val nowExpense = money(facts, facts.cycleExpenseMinor)
        val prevExpense = money(facts, facts.prevCycleExpenseMinor)
        val nowIncome = money(facts, facts.cycleIncomeMinor)
        val prevIncome = money(facts, facts.prevCycleIncomeMinor)
        val diffText = money(facts, abs(expenseDiff))
        val incomeDiffText = money(facts, abs(incomeDiff))
        val directionEn = when {
            expenseDiff > 0 -> "$diffText more than last cycle"
            expenseDiff < 0 -> "$diffText less than last cycle"
            else -> "exactly the same as last cycle"
        }
        val directionBn = when {
            expenseDiff > 0 -> "আগের cycle-এর চেয়ে $diffText বেশি"
            expenseDiff < 0 -> "আগের cycle-এর চেয়ে $diffText কম"
            else -> "আগের cycle-এর সমান"
        }
        val directionBl = when {
            expenseDiff > 0 -> "ager cycle er cheye $diffText beshi"
            expenseDiff < 0 -> "ager cycle er cheye $diffText kom"
            else -> "ager cycle er soman"
        }
        val incomeEn = when {
            incomeDiff > 0 -> " Income is $incomeDiffText higher."
            incomeDiff < 0 -> " Income is $incomeDiffText lower."
            else -> " Income is unchanged."
        }
        val incomeBn = when {
            incomeDiff > 0 -> " আয় $incomeDiffText বেড়েছে।"
            incomeDiff < 0 -> " আয় $incomeDiffText কমেছে।"
            else -> " আয় একই আছে।"
        }
        val incomeBl = when {
            incomeDiff > 0 -> " Ay $incomeDiffText bereche."
            incomeDiff < 0 -> " Ay $incomeDiffText komeche."
            else -> " Ay eki ache."
        }
        return text(
            lang,
            pick(
                variant,
                "This cycle you spent $nowExpense against " +
                    "$prevExpense last cycle: $directionEn. Income " +
                    "$nowIncome vs $prevIncome.",
                "Compared with last cycle ($prevExpense spent, " +
                    "$prevIncome earned), this cycle is $nowExpense " +
                    "spent and $nowIncome earned: $directionEn."
            ) + incomeEn,
            pick(
                variant,
                "এই cycle-এ খরচ $nowExpense, আগের cycle-এ ছিল " +
                    "$prevExpense: $directionBn। আয় $nowIncome বনাম " +
                    "$prevIncome।",
                "আগের cycle-এর তুলনায় (খরচ $prevExpense, আয় " +
                    "$prevIncome) এই cycle-এ খরচ $nowExpense, আয় " +
                    "$nowIncome: $directionBn।"
            ) + incomeBn,
            pick(
                variant,
                "Ei cycle e khoroch $nowExpense, ager cycle e chilo " +
                    "$prevExpense: $directionBl. Ay $nowIncome bonam " +
                    "$prevIncome.",
                "Ager cycle er tulonay (khoroch $prevExpense, ay " +
                    "$prevIncome) ei cycle e khoroch $nowExpense, ay " +
                    "$nowIncome: $directionBl."
            ) + incomeBl
        )
    }

    private fun weekendAnswer(facts: AdvisorFacts, lang: Lang, variant: Int): String {
        if (noRecords(facts)) return addRecordsGuidance(lang, variant)
        val spent = money(facts, facts.weekendExpenseMinor)
        val cap = facts.weekendCapMinor
        val shareText = if (facts.cycleExpenseMinor > 0 &&
            facts.weekendExpenseMinor > 0
        ) {
            percent(
                facts.weekendExpenseMinor.toDouble() * 100.0 /
                    facts.cycleExpenseMinor
            )
        } else {
            null
        }
        val shareEn = shareText?.let {
            " That is $it of this cycle's spending."
        } ?: ""
        val shareBn = shareText?.let {
            " এটি এই cycle-এর খরচের $it।"
        } ?: ""
        val shareBl = shareText?.let {
            " Eta ei cycle er khorocher $it."
        } ?: ""
        val capEn = when {
            cap == null -> " No weekend cap is set; try one in Stats."
            facts.weekendExpenseMinor > cap ->
                " That is ${money(facts, facts.weekendExpenseMinor - cap)} " +
                    "over your ${money(facts, cap)} weekend cap."
            else ->
                " That is within your ${money(facts, cap)} weekend cap."
        }
        val capBn = when {
            cap == null -> " কোনো weekend cap set করা নেই; Stats-এ চেষ্টা করুন।"
            facts.weekendExpenseMinor > cap ->
                " এটি আপনার ${money(facts, cap)} weekend cap-এর চেয়ে " +
                    "${money(facts, facts.weekendExpenseMinor - cap)} বেশি।"
            else -> " এটি আপনার ${money(facts, cap)} weekend cap-এর মধ্যে আছে।"
        }
        val capBl = when {
            cap == null -> " Kono weekend cap set kora nai; Stats e chesta koro."
            facts.weekendExpenseMinor > cap ->
                " Eta tomar ${money(facts, cap)} weekend cap er cheye " +
                    "${money(facts, facts.weekendExpenseMinor - cap)} beshi."
            else -> " Eta tomar ${money(facts, cap)} weekend cap er moddhe ache."
        }
        return text(
            lang,
            pick(
                variant,
                "Weekend spending this cycle is $spent.",
                "You have spent $spent on weekends this cycle."
            ) + shareEn + capEn,
            pick(
                variant,
                "এই cycle-এ ছুটির দিনে খরচ $spent।",
                "এই cycle-এ weekend-এ খরচ হয়েছে $spent।"
            ) + shareBn + capBn,
            pick(
                variant,
                "Ei cycle e chhutir dine khoroch $spent.",
                "Ei cycle e weekend e khoroch hoyeche $spent."
            ) + shareBl + capBl
        )
    }

    private fun topCategoryAnswer(facts: AdvisorFacts, lang: Lang, variant: Int): String {
        val top = facts.topCategories.take(3)
        if (top.isEmpty()) {
            return if (noRecords(facts)) {
                addRecordsGuidance(lang, variant)
            } else {
                text(
                    lang,
                    "No category spending is recorded this cycle yet, " +
                        "so there is no top category to name.",
                    "এই cycle-এ এখনো কোনো খাতে খরচ record হয়নি, তাই " +
                        "সবচেয়ে বড় খাত বলা যাচ্ছে না।",
                    "Ei cycle e ekhono kono khate khoroch record hoy " +
                        "nai, tai sobcheye boro khat bola jacche na."
                )
            }
        }
        val share = if (facts.cycleExpenseMinor > 0) {
            percent(
                top.first().second.toDouble() * 100.0 /
                    facts.cycleExpenseMinor.toDouble()
            )
        } else {
            percent(0.0)
        }
        val trim = money(facts, top.first().second / 10)
        val prevTop = facts.prevTopCategories
            .firstOrNull { it.first == top.first().first }?.second
        val spikeEn = if (prevTop != null && prevTop > 0 &&
            top.first().second > prevTop
        ) {
            " It rose from ${money(facts, prevTop)} last cycle."
        } else {
            ""
        }
        val spikeBn = if (prevTop != null && prevTop > 0 &&
            top.first().second > prevTop
        ) {
            " আগের cycle-এ ছিল ${money(facts, prevTop)}।"
        } else {
            ""
        }
        val spikeBl = if (prevTop != null && prevTop > 0 &&
            top.first().second > prevTop
        ) {
            " Ager cycle e chilo ${money(facts, prevTop)}."
        } else {
            ""
        }
        return text(
            lang,
            pick(
                variant,
                "Your top category this cycle is ${top.first().first} " +
                    "at ${money(facts, top.first().second)} ($share of " +
                    "spending).",
                "Most money goes to ${top.first().first}: " +
                    "${money(facts, top.first().second)}, $share of " +
                    "this cycle's spending."
            ) + spikeEn +
                " Trimming it by 10% frees about $trim." +
                expenseDetailList(facts, AdvisorPeriod.CYCLE, Lang.EN),
            pick(
                variant,
                "এই cycle-এ সবচেয়ে বড় খাত ${top.first().first}, " +
                    "${money(facts, top.first().second)} (খরচের " +
                    "$share)।",
                "সবচেয়ে বেশি টাকা যাচ্ছে ${top.first().first} খাতে: " +
                    "${money(facts, top.first().second)}, এই cycle-এর " +
                    "খরচের $share।"
            ) + spikeBn +
                " ১০% কমালে প্রায় $trim বাঁচবে।" +
                expenseDetailList(facts, AdvisorPeriod.CYCLE, Lang.BN),
            pick(
                variant,
                "Ei cycle e sobcheye boro khat ${top.first().first}, " +
                    "${money(facts, top.first().second)} (khorocher " +
                    "$share).",
                "Sobcheye beshi taka jacche ${top.first().first} " +
                    "khate: ${money(facts, top.first().second)}, ei " +
                    "cycle er khorocher $share."
            ) + spikeBl +
                " 10% komale pray $trim bachbe." +
                expenseDetailList(
                    facts, AdvisorPeriod.CYCLE, Lang.BANGLISH
                )
        )
    }


    // ------------------------------------------------- feature how-to

    private val howToStrongWords = listOf(
        "kivabe", "kivabey", "kemne", "kemon kore", "kothay",
        "kotha theke", "koi pabo", "koi ache", "where", "how to",
        "how do", "how can", "how does", "setup korbo",
        "chalabo", "use korbo", "on korbo", "enable korbo",
        "কীভাবে", "কিভাবে", "কোথায়", "কোথায়"
    )

    private val howToWeakWords = listOf(
        "ki", "what", "mane ki", "ki jinish", "kaj ki", "how"
    )

    private val statusWords = listOf(
        "koto", "how much", "baki", "left", "remaining", "ache",
        "due", "কত", "বাকি", "আছে"
    )

    /** "My money" markers: personal finance, not feature help. */
    private val personalFinanceWords = listOf(
        "my", "amar", "tomar", "apnar", "doing", "top", "biggest",
        "highest", "largest", "rate", "progress", "obostha",
        "আমার", "তোমার", "আপনার"
    )

    /** Bare names that are finance questions, not how-to. */
    private val bareFeatureExcluded = setOf(
        "budget", "goals", "bills", "loan", "emi", "card", "dps"
    )

    /** Banglish function words excluded from fuzzy feature match. */
    private val featureFuzzyStopWords = setOf(
        "theke", "thekei", "ache", "achi", "kivabe", "kemne",
        "kothay", "amar", "tomar", "apnar", "ami", "tumi", "koro",
        "korbo", "pari", "chai", "rakhte", "rakhbo", "nilam",
        "dibo", "hobe", "ekta", "koto", "kore", "the", "how",
        "can", "where", "what"
    )

    /**
     * Feature entry for a how-to / where-is / what-is question, or
     * a bare feature name ("arrange home", "warranty"). Finance
     * questions ("budget koto baki", "how much budget left") and
     * record statements never match: they carry no how-to marker
     * and are not bare feature names.
     */
    private fun featureHelpFor(
        q: String,
        tokens: Set<String>
    ): FeatureHelp? {
        val banglaTokens = q.split(Regex("[\\s?।,.!]+")).toSet()
        fun marker(words: List<String>): Boolean = words.any { word ->
            if (word.any { it in '\u0980'..'\u09FF' }) {
                word in banglaTokens
            } else {
                hasAny(q, tokens, listOf(word), fuzzy = true)
            }
        }
        val strong = marker(howToStrongWords)
        val weak = marker(howToWeakWords) ||
            "কী" in banglaTokens || "কি" in banglaTokens
        val wordCount = q.split(Regex("\\s+"))
            .count { it.isNotBlank() }
        val bare = wordCount <= 4 &&
            q.none { it.isDigit() } &&
            !hasAny(q, tokens, statusWords, fuzzy = true) &&
            !hasAny(
                q, tokens,
                listOf(
                    "add", "delete", "edit", "create", "remove",
                    "change", "koro", "dao", "muche", "baniye",
                    "jog", "যোগ", "মুছে", "করো"
                ),
                fuzzy = true
            )
        if (!strong && !weak && !bare) return null
        // A record statement is never feature help: "ami ajk
        // ghori kinechi" (bought a watch, amount still to
        // come) carries a money verb and must stay a pending
        // Shopping expense asking for the amount, not drift
        // to a feature topic / online prose.
        if (!strong && (
                hasAny(q, tokens, incomeVerbs, fuzzy = true) ||
                    hasAny(q, tokens, expenseVerbs, fuzzy = true)
                )
        ) return null
        if (!strong && weak && marker(statusWords)) return null
        // A weak marker alone ("how", "what", "ki") must not steal
        // a question about the user's own money: "how are my goals
        // doing?" and "what is my top category?" are finance
        // questions, while "what is Pay and Track?" (no personal
        // marker, no finance intent) is feature help. A strong
        // how-to marker ("goal kivabe banabo") still wins.
        if (!strong && marker(personalFinanceWords) &&
            (detectIntent(q, tokens, fuzzy = false) != null ||
                detectIntent(q, tokens, fuzzy = true) != null)
        ) return null
        // Common Banglish function words sit one edit away from
        // real feature names ("theke" ~ "theme"), so they never
        // take part in the fuzzy pass; exact matching still sees
        // every token. With no confident feature match this
        // returns null: the question then goes to Gemini when a
        // key is set, or to the honest clarify answer, never to
        // a wrong-topic feature.
        val fuzzyTokens = tokens - featureFuzzyStopWords
        val feature = FeatureKnowledge.find(
            exactMatches = { words ->
                hasAny(q, tokens, words, fuzzy = false)
            },
            fuzzyMatches = { words ->
                hasAny(q, fuzzyTokens, words, fuzzy = true)
            }
        ) ?: return null
        if (!strong && !weak && feature.id in bareFeatureExcluded) {
            return null
        }
        return feature
    }

    private fun featureHelpAnswer(
        classification: AdvisorClassification,
        lang: Lang
    ): String {
        val feature = FeatureKnowledge.byId(classification.featureId)
            ?: return unknownAnswer(lang, 0)
        return text(
            lang, feature.english, feature.bangla, feature.banglish
        )
    }

    // ------------------------------------------------- action proposals

    /**
     * The chat text for an action request. The exact action and
     * details live on the permission card the repository resolves;
     * this text only states that nothing has happened yet.
     */
    private fun actionAnswer(
        classification: AdvisorClassification,
        lang: Lang
    ): String = when (val action = classification.action) {
        is AiActionParse.NeedsInfo -> when (action.missing) {
            AiActionMissing.NAME -> text(
                lang,
                "I can prepare that, but I need a name first. " +
                    "Tell me the name, like \"add wallet bKash\" " +
                    "or \"internet bill 1200 taka add koro\". " +
                    "Nothing has been changed.",
                "আমি তৈরি করে দিতে পারি, কিন্তু আগে নাম লাগবে। " +
                    "নামটা বলুন, যেমন \"বিকাশ ওয়ালেট যোগ করো\"। " +
                    "কিছুই বদলানো হয়নি।",
                "Ami toiri kore dite pari, kintu age nam lagbe. " +
                    "Nam ta bolo, jemon \"bkash wallet add koro\" " +
                    "ba \"internet bill 1200 taka add koro\". " +
                    "Kichui bodlano hoy nai."
            )
            AiActionMissing.AMOUNT -> text(
                lang,
                "I can prepare that, but I need the amount first. " +
                    "Tell me how much, like \"groceries budget " +
                    "5000 taka\". Nothing has been changed.",
                "আমি তৈরি করে দিতে পারি, কিন্তু আগে amount লাগবে। " +
                    "কত টাকা বলুন, যেমন \"বাজার বাজেট ৫০০০ টাকা\"। " +
                    "কিছুই বদলানো হয়নি।",
                "Ami toiri kore dite pari, kintu age amount " +
                    "lagbe. Koto taka bolo, jemon \"bazar budget " +
                    "5000 taka\". Kichui bodlano hoy nai."
            )
        }
        is AiActionParse.Proposal -> text(
            lang,
            "I have prepared this action, but nothing is done " +
                "yet. Check the exact details on the card below: " +
                "tap Allow to do it, or Cancel and nothing will " +
                "change.",
            "আমি এই কাজটা তৈরি করে রেখেছি, কিন্তু এখনো কিছুই " +
                "হয়নি। নিচের card-এ exact details দেখুন: Allow " +
                "চাপলে হবে, Cancel চাপলে কিছুই বদলাবে না।",
            "Ami ei kaj ta toiri kore rekhechi, kintu ekhono " +
                "kichui hoy nai. Nicher card e exact details " +
                "dekho: Allow tap korle hobe, Cancel tap korle " +
                "kichui bodlabe na."
        )
        null -> unknownAnswer(lang, 0)
    }

    private fun capabilityList(lang: Lang): String = text(
        lang,
        "I can answer from your records: spending today, this week " +
            "or this cycle; income; total balance; budget left and " +
            "what is safe to spend today; savings rate and how to save " +
            "more; goals; loans, EMI and card dues; bills due; the " +
            "cycle-end forecast; comparison with last cycle; weekend " +
            "spending; and your top category. You can also tell me a " +
            "record like \"bazar 500 taka\" or \"salary 10000 tk " +
            "bkash a add koro\" and I will prepare it for you to " +
            "confirm. I also learn on this phone: say \"remember " +
            "my salary comes to bKash\", or ask \"what do you " +
            "remember?\". Ask me how any feature works, like " +
            "\"budget kivabe banabo\" or \"warranty kothay\". " +
            "You can also ask me to add or change things, like " +
            "\"bkash wallet add koro\" or \"last record delete " +
            "koro\": I will show a permission card with the exact " +
            "details and only do it after you tap Allow.",
        "আমি আপনার record থেকে উত্তর দিতে পারি: আজ, এই সপ্তাহ বা এই " +
            "cycle-এর খরচ; আয়; মোট balance; budget বাকি আর আজ নিরাপদ " +
            "খরচ; সঞ্চয়ের হার আর কীভাবে বেশি সঞ্চয় করবেন; goal; ঋণ, " +
            "EMI ও card due; বাকি bill; cycle শেষের অনুমান; আগের " +
            "cycle-এর সঙ্গে তুলনা; ছুটির দিনের খরচ; আর সবচেয়ে বড় খাত। " +
            "আপনি record-ও বলতে পারেন, যেমন \"বাজার ৫০০ টাকা\" বা " +
            "\"বেতন ১০০০০ টাকা বিকাশে\", আমি confirm করার জন্য " +
            "তৈরি করে দেব। এই ফোনেই শিখিও: \"মনে রেখো আমার বেতন " +
            "বিকাশে আসে\" বলুন। যেকোনো feature কীভাবে কাজ করে " +
            "জিজ্ঞেস করুন, যেমন \"বাজেট কীভাবে বানাব\" বা " +
            "\"warranty কোথায়\"। যোগ বা বদলের কথাও বলতে " +
            "পারেন, যেমন \"বিকাশ ওয়ালেট যোগ করো\": exact " +
            "detailsসহ permission card দেখাব, Allow চাপলেই " +
            "কেবল হবে।",
        "Ami tomar record theke uttor dite pari: ajke, ei saptah ba " +
            "ei cycle er khoroch; ay; mot balance; budget baki ar ajke " +
            "nirapod khoroch; sanchoyer har ar kivabe beshi sanchoy " +
            "korbe; goal; rin, EMI o card due; baki bill; cycle sesher " +
            "onuman; ager cycle er sathe tulona; chhutir diner khoroch; " +
            "ar sobcheye boro khat. Tumi record o bolte paro, jemon " +
            "\"bazar 500 taka\" ba \"salary 10000 tk bkash a add " +
            "koro\", ami confirm korar jonno toiri kore dibo. Ei " +
            "phone ei shikhio: \"mone rekho amar salary bkash e " +
            "ashe\" bolo. Jekono feature kivabe kaj kore " +
            "jiggesh koro, jemon \"budget kivabe banabo\" ba " +
            "\"warranty kothay\". Add ba change er kothao bolte " +
            "paro, jemon \"bkash wallet add koro\" ba \"last " +
            "record delete koro\": exact details shoho " +
            "permission card dekhabo, Allow tap korlei kebol hobe."
    )

    private fun helpAnswer(lang: Lang, variant: Int): String {
        val intro = text(
            lang,
            pick(variant, "Here is what I can do. ", "Happy to help. "),
            pick(variant, "আমি যা যা করতে পারি। ", "অবশ্যই, সাহায্য করছি। "),
            pick(variant, "Ami ja ja korte pari. ", "Obosshoi, sahajjo korchi. ")
        )
        return intro + capabilityList(lang)
    }

    private fun unknownAnswer(lang: Lang, variant: Int): String =
        text(
            lang,
            pick(
                variant,
                "I did not quite catch that. Try asking about " +
                    "spending, budget or balance, or tell me a " +
                    "record like \"bazar 500 taka\".",
                "Sorry, I could not work that one out. Ask me " +
                    "\"budget koto baki?\" or say \"salary 10k " +
                    "tk bkash a add koro\"."
            ),
            pick(
                variant,
                "ঠিক বুঝতে পারিনি। খরচ, budget বা balance " +
                    "জিজ্ঞেস করুন, অথবা record বলুন যেমন " +
                    "\"বাজার ৫০০ টাকা\"।",
                "দুঃখিত, ওটা বুঝতে পারিনি। \"বাজেট কত বাকি?\" " +
                    "জিজ্ঞেস করুন, অথবা বলুন \"বেতন ১০ হাজার " +
                    "টাকা বিকাশে\"।"
            ),
            pick(
                variant,
                "Thik bujhte pari nai. Khoroch, budget ba " +
                    "balance jiggasa koro, othoba record bolo " +
                    "jemon \"bazar 500 taka\".",
                "Sorry, ota bujhte pari nai. \"budget koto " +
                    "baki?\" jiggasa koro, othoba bolo \"salary " +
                    "10k tk bkash a add koro\"."
            )
        )
}
