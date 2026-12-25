package com.hisabnest.app.ai

import com.hisabnest.app.domain.DecimalText
import kotlin.math.abs

/**
 * Natural-language action proposals for the AI Advisor.
 *
 * The parser only ever *proposes*: it turns "bkash wallet add koro",
 * "last record ta delete koro" or "ajker shob khoroch muche dao"
 * into an [AiActionProposal]. Nothing is executed from here. The
 * repository resolves the proposal against the active profile, the
 * chat shows a permission card with the exact action and details,
 * and only an explicit Allow tap executes it. Cancel does nothing.
 *
 * Pure Kotlin (EN/BN/Banglish, typo-tolerant) so every parse is
 * unit-tested.
 */
enum class AiActionKind {
    ADD_WALLET, ADD_CATEGORY, ADD_BUDGET, ADD_BILL, ADD_GOAL,
    EDIT_BUDGET, EDIT_BILL, EDIT_GOAL,
    DELETE_WALLET, DELETE_CATEGORY, DELETE_BUDGET, DELETE_BILL,
    DELETE_GOAL,
    EDIT_RECORD, DELETE_RECORD, BULK_DELETE_RECORDS,
    ADD_GOAL_FUNDS,
    /** Create the missing wallet, then save the record in it. */
    ADD_WALLET_AND_RECORD
}

/** Which records a bulk delete covers. */
enum class AiBulkScope { TODAY, WEEK, CYCLE, ALL }

data class AiActionProposal(
    val kind: AiActionKind,
    /** Entity name as the user wrote it (wallet/category/bill/...). */
    val name: String? = null,
    val amountMinor: Long? = null,
    val currency: String,
    /** Category name hint for budgets / record targeting. */
    val categoryHint: String? = null,
    /** EXPENSE / INCOME filter for record actions, null = any. */
    val recordType: String? = null,
    /** Free-text target hint (note/category word) for records. */
    val targetHint: String? = null,
    val bulkScope: AiBulkScope = AiBulkScope.ALL,
    /** Bill frequency: WEEKLY/MONTHLY/QUARTERLY/YEARLY. */
    val frequency: String? = null,
    /** Wallet type hint: CASH/BANK/MFS/CARD/SAVINGS. */
    val walletType: String? = null,
    /** Category type: EXPENSE/INCOME. */
    val categoryType: String? = null,
    /** Record note for ADD_WALLET_AND_RECORD. */
    val recordNote: String? = null,
    val raw: String
)

/** Why a clear action request still needs one more detail. */
enum class AiActionMissing { NAME, AMOUNT }

sealed interface AiActionParse {
    data class Proposal(val proposal: AiActionProposal) : AiActionParse
    data class NeedsInfo(
        val kind: AiActionKind,
        val missing: AiActionMissing
    ) : AiActionParse
}

object AiActionParser {

    /**
     * Parses an action request, or null when the text is not one
     * (a question, a how-to, a record statement, ...). How-to
     * wording ("budget kivabe banabo") is never an action.
     */
    fun parse(rawInput: String, currency: String): AiActionParse? {
        val raw = rawInput.trim()
        if (raw.isEmpty()) return null
        val q = DecimalText.normalizeDigits(raw).lowercase()
        val tokens = tokensOf(q)

        // How-to / where-is questions belong to FeatureKnowledge.
        if (hasAny(q, tokens, howToWords)) return null
        // Amount/status questions are finance questions, not actions.
        if ('?' in q && !hasAny(q, tokens, imperativeWords)) return null

        val delete = hasAny(q, tokens, deleteWords)
        val add = hasAny(q, tokens, addWords)
        // "add kore dao" contains the weak edit phrase "kore dao";
        // an explicit add always wins over it.
        val edit = hasAny(q, tokens, editWords) && !add
        val amount = extractAmountMinor(q, currency)
        // Goal funds carry no add/delete/edit verb of their own:
        // "eid goal e 500 taka joma dao" is still an action.
        val goalFunds = hasAny(q, tokens, goalWords) &&
            hasAny(q, tokens, goalFundWords) && amount != null
        if (!delete && !edit && !add && !goalFunds) return null
        val bulk = hasAny(q, tokens, bulkWords)
        val recordWord = hasAny(q, tokens, recordWords)
        val expenseWord = hasAny(q, tokens, expenseWords)
        val incomeWord = hasAny(q, tokens, incomeWords)
        val recordType = when {
            expenseWord && !incomeWord -> "EXPENSE"
            incomeWord && !expenseWord -> "INCOME"
            else -> null
        }

        // ---- bulk delete records: "ajker shob khoroch muche dao"
        if (delete && bulk && (recordWord || expenseWord || incomeWord)) {
            return AiActionParse.Proposal(
                AiActionProposal(
                    kind = AiActionKind.BULK_DELETE_RECORDS,
                    amountMinor = null,
                    currency = currency,
                    recordType = recordType,
                    targetHint = targetHint(q, tokens),
                    bulkScope = bulkScope(q, tokens),
                    raw = raw
                )
            )
        }

        // ---- delete / edit a single record
        val lastWord = hasAny(q, tokens, lastWords)
        // "shesh khoroch ta 200 koro": bare koro counts as edit
        // only beside a last/latest target, never for a fresh
        // record statement like "bazar 500 record koro".
        val recordEdit = edit || (lastWord && amount != null &&
            hasAny(q, tokens, listOf("koro", "koren", "করো")))
        if ((delete || recordEdit) &&
            (recordWord || lastWord) &&
            !hasAny(q, tokens, entityWords)
        ) {
            if (delete) {
                return AiActionParse.Proposal(
                    AiActionProposal(
                        kind = AiActionKind.DELETE_RECORD,
                        currency = currency,
                        recordType = recordType,
                        targetHint = if (lastWord) null
                        else targetHint(q, tokens),
                        raw = raw
                    )
                )
            }
            if (amount == null) {
                return AiActionParse.NeedsInfo(
                    AiActionKind.EDIT_RECORD, AiActionMissing.AMOUNT
                )
            }
            return AiActionParse.Proposal(
                AiActionProposal(
                    kind = AiActionKind.EDIT_RECORD,
                    amountMinor = amount,
                    currency = currency,
                    recordType = recordType,
                    targetHint = if (lastWord) null
                    else targetHint(q, tokens),
                    raw = raw
                )
            )
        }

        // ---- goal funds: "eid goal e 500 taka joma dao"
        if (hasAny(q, tokens, goalWords) &&
            hasAny(q, tokens, goalFundWords) && amount != null
        ) {
            val name = extractName(raw, q, goalWords)
            if (name != null) {
                return AiActionParse.Proposal(
                    AiActionProposal(
                        kind = AiActionKind.ADD_GOAL_FUNDS,
                        name = name,
                        amountMinor = amount,
                        currency = currency,
                        raw = raw
                    )
                )
            }
        }

        // ---- named entities: wallet/category/budget/bill/goal
        val entity = when {
            hasAny(q, tokens, walletWords) -> Entity.WALLET
            hasAny(q, tokens, categoryWords) -> Entity.CATEGORY
            hasAny(q, tokens, budgetWords) -> Entity.BUDGET
            hasAny(q, tokens, billWords) -> Entity.BILL
            hasAny(q, tokens, goalWords) -> Entity.GOAL
            else -> return null
        }
        val name = extractName(raw, q, entity.words)
        val kind = when (entity) {
            Entity.WALLET -> when {
                delete -> AiActionKind.DELETE_WALLET
                edit -> return null
                else -> AiActionKind.ADD_WALLET
            }
            Entity.CATEGORY -> when {
                delete -> AiActionKind.DELETE_CATEGORY
                edit -> return null
                else -> AiActionKind.ADD_CATEGORY
            }
            Entity.BUDGET -> when {
                delete -> AiActionKind.DELETE_BUDGET
                edit -> AiActionKind.EDIT_BUDGET
                else -> AiActionKind.ADD_BUDGET
            }
            Entity.BILL -> when {
                delete -> AiActionKind.DELETE_BILL
                edit -> AiActionKind.EDIT_BILL
                else -> AiActionKind.ADD_BILL
            }
            Entity.GOAL -> when {
                delete -> AiActionKind.DELETE_GOAL
                edit -> AiActionKind.EDIT_GOAL
                else -> AiActionKind.ADD_GOAL
            }
        }

        // A budget without a name is the overall budget.
        val needsName = entity != Entity.BUDGET
        if (needsName && name.isNullOrBlank()) {
            return AiActionParse.NeedsInfo(kind, AiActionMissing.NAME)
        }
        val needsAmount = kind in setOf(
            AiActionKind.ADD_BUDGET, AiActionKind.ADD_BILL,
            AiActionKind.ADD_GOAL, AiActionKind.EDIT_BUDGET,
            AiActionKind.EDIT_BILL, AiActionKind.EDIT_GOAL
        )
        if (needsAmount && amount == null) {
            return AiActionParse.NeedsInfo(kind, AiActionMissing.AMOUNT)
        }
        return AiActionParse.Proposal(
            AiActionProposal(
                kind = kind,
                name = name,
                amountMinor = amount,
                currency = currency,
                categoryHint = if (entity == Entity.BUDGET) name
                else null,
                frequency = if (entity == Entity.BILL) {
                    frequencyOf(q, tokens)
                } else {
                    null
                },
                walletType = if (entity == Entity.WALLET) {
                    walletTypeOf(q, tokens, name)
                } else {
                    null
                },
                categoryType = if (entity == Entity.CATEGORY) {
                    if (incomeWord) "INCOME" else "EXPENSE"
                } else {
                    null
                },
                raw = raw
            )
        )
    }

    private enum class Entity(val words: List<String>) {
        WALLET(walletWords),
        CATEGORY(categoryWords),
        BUDGET(budgetWords),
        BILL(billWords),
        GOAL(goalWords)
    }

    // ------------------------------------------------------------ names

    /**
     * The entity name as written: quoted text wins, then
     * "named X" / "name X", then the words before the entity word
     * ("internet bill"), then the words after it ("bill internet").
     * Amounts, imperatives and filler are stripped.
     */
    private fun extractName(
        raw: String,
        q: String,
        entityWords: List<String>
    ): String? {
        Regex("\"([^\"]{1,60})\"").find(raw)?.groupValues?.get(1)
            ?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        Regex("'([^']{1,60})'").find(raw)?.groupValues?.get(1)
            ?.trim()?.takeIf { it.isNotBlank() }?.let { return it }

        val words = raw.split(Regex("\\s+"))
            .map { it.trim(',', '.', '?', '!', ':', ';') }
            .filter { it.isNotBlank() }
        if (words.isEmpty()) return null
        val lower = words.map {
            DecimalText.normalizeDigits(it).lowercase()
        }

        // "named X ..." / "name X ..."
        for (i in lower.indices) {
            if (lower[i] in setOf("named", "name", "নাম")) {
                val rest = cleanNameWords(words.drop(i + 1))
                if (rest.isNotBlank()) return rest
            }
        }
        val entityIndex = lower.indexOfFirst { word ->
            entityWords.any { keyword ->
                val stem = keyword.removeSuffix("*")
                word == stem || word.startsWith(stem) ||
                    tokenMatches(word, stem)
            }
        }
        if (entityIndex < 0) return cleanNameWords(words)
            .takeIf { it.isNotBlank() }
        val before = cleanNameWords(words.take(entityIndex))
        if (before.isNotBlank()) return before
        val after = cleanNameWords(words.drop(entityIndex + 1))
        return after.takeIf { it.isNotBlank() }
    }

    private fun cleanNameWords(words: List<String>): String {
        val kept = mutableListOf<String>()
        for (word in words) {
            val w = DecimalText.normalizeDigits(word).lowercase()
            if (w in stopWords) continue
            // Skip amounts anywhere: "budget 5000 groceries" and
            // "goal Eid 20000" both keep only the name words.
            if (w.all { it.isDigit() || it == ',' || it == '.' }) continue
            if (hasAny(w, setOf(w), imperativeWords)) break
            kept += word
            if (kept.size >= 4) break
        }
        return kept.joinToString(" ").trim()
    }

    /** Note/category word a record action targets, if any. */
    private fun targetHint(q: String, tokens: Set<String>): String? {
        val known = listOf(
            "bazar", "grocery", "groceries", "restaurant", "lunch",
            "dinner", "breakfast", "coffee", "tea", "cha", "chips",
            "chocolate", "medicine", "pharmacy", "recharge", "rent",
            "vara", "ticket", "book", "salary", "beton", "bonus",
            "বাজার", "ওষুধ", "রিচার্জ", "ভাড়া", "বেতন"
        )
        return known.firstOrNull { hasAny(q, tokens, listOf(it)) }
    }

    private fun bulkScope(q: String, tokens: Set<String>): AiBulkScope =
        when {
            hasAny(
                q, tokens,
                listOf(
                    "today", "ajke", "ajker", "ajk", "aj",
                    "আজ", "আজকে", "আজকের"
                )
            ) ->
                AiBulkScope.TODAY
            hasAny(q, tokens, listOf("week*", "saptah*", "soptah*", "সপ্তাহ")) ->
                AiBulkScope.WEEK
            hasAny(
                q, tokens,
                listOf(
                    "this month", "ei mash", "ei mashe", "cycle",
                    "এই মাস", "সাইকেল", "masher", "mash er"
                )
            ) -> AiBulkScope.CYCLE
            else -> AiBulkScope.ALL
        }

    private fun frequencyOf(q: String, tokens: Set<String>): String =
        when {
            hasAny(q, tokens, listOf("weekly", "saptahik", "সাপ্তাহিক")) ->
                "WEEKLY"
            hasAny(q, tokens, listOf("yearly", "annual*", "bochorik", "বার্ষিক")) ->
                "YEARLY"
            hasAny(q, tokens, listOf("quarterly", "ত্রৈমাসিক")) ->
                "QUARTERLY"
            else -> "MONTHLY"
        }

    private fun walletTypeOf(
        q: String,
        tokens: Set<String>,
        name: String?
    ): String {
        val n = name?.lowercase().orEmpty()
        return when {
            hasAny(q, tokens, listOf("bkash", "bikash", "nagad", "rocket", "upay", "mfs", "mobile banking", "বিকাশ", "নগদ")) ||
                n in setOf("bkash", "bikash", "nagad", "rocket", "upay") ->
                "MFS"
            hasAny(q, tokens, listOf("bank", "ব্যাংক")) -> "BANK"
            hasAny(q, tokens, listOf("card", "কার্ড")) -> "CARD"
            hasAny(q, tokens, listOf("savings", "sanchoy", "সঞ্চয়")) ->
                "SAVINGS"
            else -> "CASH"
        }
    }

    // ------------------------------------------------------------ amount

    /** Same rules as the advisor: currency-marked number wins,
     *  "10k" / "5 hajar" / "2 lakh" scale, bare years are
     *  not money. */
    private fun extractAmountMinor(q: String, currency: String): Long? {
        var bestScore = Int.MIN_VALUE
        var bestMinor: Long? = null
        for (match in amountRegex.findAll(q)) {
            val numberText = match.groupValues[1]
            if (numberText.isEmpty()) continue
            var minor = DecimalText.parseAmountMinor(numberText, currency)
                ?: continue
            if (minor <= 0L) continue
            val after = q.substring(
                match.range.last + 1,
                minOf(q.length, match.range.last + 14)
            )
            val before = q.substring(
                maxOf(0, match.range.first - 14), match.range.first
            )
            val multiplier = AiAmountScale.multiplierAfter(after, numberText)
            minor *= multiplier
            val plain = numberText.replace(",", "")
            val near = before + "|" + after
            val currencyMark = "৳" in near || "টাকা" in near ||
                tokensOf(near).any { token ->
                    tokenMatches(token, "taka") ||
                        tokenMatches(token, "tk") ||
                        tokenMatches(token, "bdt")
                }
            if (multiplier == 1L && plain.length == 4 &&
                plain.toIntOrNull() in 2000..2100 && !currencyMark
            ) continue
            var score = minor.toString().length
            if (currencyMark) score += 10
            if (multiplier > 1L) score += 6
            if (score > bestScore) {
                bestScore = score
                bestMinor = minor
            }
        }
        return bestMinor
    }

    private val amountRegex =
        Regex("""([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")

    // ------------------------------------------------------------ matching

    private fun tokensOf(q: String): Set<String> =
        Regex("[a-z]+").findAll(q).map { it.value }.toSet()

    private fun hasAny(
        q: String,
        tokens: Set<String>,
        words: List<String>
    ): Boolean = words.any { word ->
        when {
            word.endsWith("*") -> {
                val stem = word.dropLast(1)
                tokens.any {
                    canonical(it).startsWith(canonical(stem)) ||
                        tokenMatches(it, stem)
                }
            }
            word.all { it in 'a'..'z' } ->
                tokens.any { tokenMatches(it, word) }
            ' ' in word && word.all { it in 'a'..'z' || it == ' ' } ->
                word in q || word.split(' ').all { part ->
                    tokens.any { tokenMatches(it, part) }
                }
            else -> word in q
        }
    }

    private fun canonical(word: String): String {
        val collapsed = buildString {
            for (c in word) {
                if (isEmpty() || last() != c) append(c)
            }
        }
        return buildString {
            for (c in (misspellings[collapsed] ?: collapsed)) {
                if (isEmpty() || last() != c) append(c)
            }
        }
    }

    private fun tokenMatches(token: String, keyword: String): Boolean {
        val t = canonical(token)
        val k = canonical(keyword)
        if (t == k) return true
        val limit = when {
            k.length <= 4 -> return false
            k.length <= 7 -> 1
            else -> 2
        }
        if (abs(t.length - k.length) > limit) return false
        if (editDistance(t, k, limit) > limit) return false
        return t.first() == k.first() ||
            editDistance(t, k, limit) == 1
    }

    private fun editDistance(a: String, b: String, limit: Int): Int {
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) {
            var rowMin = Int.MAX_VALUE
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var best = minOf(
                    d[i - 1][j] + 1, d[i][j - 1] + 1,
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

    private val misspellings = mapOf(
        "budjet" to "budget", "buget" to "budget", "bajet" to "budget",
        "walet" to "wallet", "wallett" to "wallet",
        "catagory" to "category", "catagori" to "category",
        "delet" to "delete", "delt" to "delete",
        "muche" to "muche", "mucho" to "muche",
        "bil" to "bill", "gaol" to "goal", "gol" to "goal",
        "tka" to "taka", "tak" to "taka"
    )

    // ------------------------------------------------------------ keywords

    private val howToWords = listOf(
        "kivabe", "kivabey", "kemne", "kemon kore", "kothay", "koi",
        "how to", "how do", "how can", "where is", "where are",
        "where can", "what is", "ki jinish", "mane ki",
        "কীভাবে", "কিভাবে", "কোথায়", "কী জিনিস"
    )

    private val addWords = listOf(
        "add", "create", "make", "new", "baniye dao", "baniye din",
        "baniye den", "banao", "banan", "banai dao", "jog koro",
        "jog kore dao", "jog kore din", "jog korun", "tiri koro",
        "toiri koro", "toiri kore dao", "set up", "setup",
        "যোগ করো", "যোগ করুন", "যোগ করে দাও", "বানাও", "বানিয়ে দাও",
        "তৈরি করো", "নতুন"
    )

    private val deleteWords = listOf(
        "delete", "remove", "muche dao", "muche din", "muche den",
        "muche felo", "muche felen", "bad dao", "bad din",
        "soriye dao", "ডিলিট", "মুছে দাও", "মুছে দিন", "বাদ দাও",
        "সরিয়ে দাও"
    )

    private val editWords = listOf(
        "edit", "change", "update", "bodliye dao", "bodle dao",
        "bodliye din", "change koro", "change kore dao",
        "thik kore dao", "kore dao", "kore din", "kore den",
        "পরিবর্তন", "বদলে দাও", "ঠিক করে দাও", "করে দাও"
    )

    private val imperativeWords = addWords + deleteWords + editWords +
        listOf("koro", "koren", "korun", "dao", "din", "please", "করো", "করুন", "দাও")

    private val bulkWords = listOf(
        "all", "shob", "sob", "shobgulo", "sobgulo", "shob gula",
        "sob gula", "every", "সব", "সবগুলো"
    )

    private val recordWords = listOf(
        "record*", "entry", "entries", "transaction*", "রেকর্ড",
        "এন্ট্রি"
    )

    private val lastWords = listOf(
        "last", "latest", "recent", "shesh", "sesh", "শেষ"
    )

    private val expenseWords = listOf(
        "expense*", "khoroch", "khorcha", "খরচ"
    )

    private val incomeWords = listOf(
        "income*", "ay", "আয়"
    )

    private val goalFundWords = listOf(
        "joma dao", "joma din", "joma koro", "deposit", "rakho",
        "rekhe dao", "জমা দাও", "জমা করুন"
    )

    private val walletWords = listOf("wallet*", "ওয়ালেট")
    private val categoryWords = listOf("categor*", "ক্যাটাগরি")
    private val budgetWords = listOf("budget*", "বাজেট")
    private val billWords = listOf("bill*", "বিল")
    private val goalWords = listOf("goal*", "lokkho", "লক্ষ্য", "গোল")

    private val entityWords =
        walletWords + categoryWords + budgetWords + billWords + goalWords

    private val stopWords = setOf(
        "add", "create", "make", "new", "a", "an", "the", "please",
        "koro", "koren", "korun", "dao", "din", "den", "kore",
        "baniye", "banao", "banan", "jog", "delete", "remove",
        "muche", "bad", "soriye", "edit", "change", "update",
        "bodliye", "bodle", "thik", "named", "name", "for", "of",
        "to", "e", "te", "er", "ta", "ti", "ekta", "akta", "amar",
        "my", "me", "i", "want", "chai", "lagbe", "hobe", "monthly",
        "weekly", "yearly", "quarterly", "mashik", "saptahik",
        "taka", "tk", "bdt", "hajar", "hazar", "lakh", "k",
        "thousand", "crore", "limit",
        "target", "amount", "income", "expense", "overall",
        "opening", "balance", "with", "opening balance",
        "যোগ", "করো", "করুন", "দাও", "দিন", "বানাও", "নতুন", "একটা",
        "আমার", "নাম", "টাকা", "মাসিক"
    )
}

/**
 * Matching a wallet named in a statement ("bank a peyechi")
 * against the usable wallets of the active profile, as
 * (name, type) pairs. A named wallet must never be silently
 * substituted with a different one: when nothing matches, the
 * caller offers a permission card that creates the named
 * wallet and saves the record in it.
 */
object AiWalletMatch {
    /**
     * Generic wallet words that may match by wallet type.
     * Brand names (bKash/Nagad/Rocket/Upay) are deliberately
     * absent: they are specific named wallets, so "bkash" must
     * never silently match a Nagad wallet just because both
     * are MFS - a missing bKash in this profile gets the
     * create-wallet card instead.
     */
    private val genericTypes = mapOf(
        "bank" to "BANK", "card" to "CARD", "cash" to "CASH",
        "mobile banking" to "MFS", "mfs" to "MFS",
        "\u09ac\u09cd\u09af\u09be\u0982\u0995" to "BANK",
        "\u0995\u09be\u09b0\u09cd\u09a1" to "CARD",
        "\u0995\u09cd\u09af\u09be\u09b6" to "CASH",
        "\u09a8\u0997\u09a6" to "CASH"
    )

    fun typeForHint(hint: String?): String {
        val lower = hint?.trim()?.lowercase().orEmpty()
        // Type for a wallet being created: a brand name still
        // creates an MFS wallet, it just never matches a
        // different brand's existing wallet above.
        when (lower) {
            "bkash", "nagad", "rocket", "upay",
            "\u09ac\u09bf\u0995\u09be\u09b6",
            "\u09b0\u0995\u09c7\u099f" -> return "MFS"
        }
        genericTypes[lower]?.let { return it }
        return when {
            listOf(
                "bkash", "nagad", "rocket", "upay", "mobile banking",
                "mfs"
            ).any { it in lower } -> "MFS"
            "savings" in lower || "sanchoy" in lower -> "SAVINGS"
            "bank" in lower -> "BANK"
            "card" in lower -> "CARD"
            else -> "CASH"
        }
    }

    /** Whole-word containment: "Bank" matches "City Bank" but
     *  not "Bankruptcy", and a one-letter wallet name never
     *  matches every hint containing that letter. */
    private fun containsWord(haystack: String, needle: String): Boolean {
        if (needle.length < 2) return false
        return Regex(
            "(?<![\\p{L}\\p{N}])" + Regex.escape(needle) +
                "(?![\\p{L}\\p{N}])",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(haystack)
    }

    /**
     * Index of the wallet the hint refers to, or null. Name
     * match first; a generic word ("bank") may then match any
     * wallet of that type ("City" BANK). A specific name
     * ("City Bank") never matches a different wallet by type.
     */
    fun matchedIndex(
        hint: String?,
        wallets: List<Pair<String, String>>
    ): Int? {
        val clean = hint?.trim()?.takeIf { it.isNotBlank() }
            ?: return null
        // Only exact, or the wallet's own name containing the
        // hint as a word ("Bank" -> "City Bank"). The reverse
        // ("City Bank" hint -> wallet "City") would substitute
        // a specific named wallet with a different one.
        val byName = wallets.indexOfFirst { (name, _) ->
            name.isNotBlank() &&
                (name.equals(clean, ignoreCase = true) ||
                    containsWord(name, clean))
        }
        if (byName >= 0) return byName
        val type = genericTypes[clean.lowercase()] ?: return null
        return wallets.indexOfFirst { (_, walletType) ->
            walletType.equals(type, ignoreCase = true)
        }.takeIf { it >= 0 }
    }

    /**
     * True when saving needs the create-wallet permission card:
     * no usable wallet at all, or the named wallet does not
     * exist in the active profile.
     */
    fun needsCreateWallet(
        candidate: ParsedCandidate,
        wallets: List<Pair<String, String>>
    ): Boolean {
        if (wallets.isEmpty()) return true
        val hint = candidate.walletHint?.trim()
            ?.takeIf { it.isNotBlank() } ?: return false
        return matchedIndex(hint, wallets) == null
    }
}

/**
 * Builds the permission-card proposal for a record statement
 * whose named wallet does not exist yet (or a profile with no
 * wallet): Allow creates the named wallet (Bank for "eita ami
 * bank a peyechi", Cash when no wallet was named) and then
 * saves the record in it. Cancel creates nothing.
 */
object AiWalletRecordProposal {
    fun fromCandidate(candidate: ParsedCandidate): AiActionProposal {
        val hint = candidate.walletHint?.trim()?.takeIf {
            it.isNotBlank()
        }
        val name = hint ?: "Cash"
        val type = AiWalletMatch.typeForHint(hint)
        return AiActionProposal(
            kind = AiActionKind.ADD_WALLET_AND_RECORD,
            name = name,
            amountMinor = candidate.amountMinor,
            currency = candidate.currency,
            categoryHint = candidate.categoryHint,
            recordType = candidate.type,
            recordNote = candidate.note,
            walletType = type,
            raw = candidate.note ?: ""
        )
    }
}
