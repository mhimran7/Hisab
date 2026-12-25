package com.hisabnest.app.ai

import com.hisabnest.app.domain.DecimalText
import com.hisabnest.app.domain.JsonMini

/**
 * Persistent on-device AI memory: patterns the user taught the
 * advisor, learned locally from confirmed records, corrections,
 * dismissals and explicit "mone rekho / remember" statements.
 *
 * Privacy: this lives only on the phone (its own DataStore file,
 * see AiMemoryStore), is never cloud-synced, and only the learned
 * category/payee/wallet labels in [AiMemoryEngine.promptBlock] may
 * join the aggregates-only Gemini context. Free-text facts the user
 * asked to remember are shown back to the user but never sent.
 * It is pattern learning, not a model that retrains itself.
 */

/** One taught association: a keyword the user uses, and where it goes. */
data class LearnedMapping(
    val keyword: String,
    val categoryName: String? = null,
    val walletHint: String? = null,
    val type: String? = null,
    val count: Int = 1,
    val updatedAt: Long = 0L
)

/**
 * One pattern the on-device AI learned from an online AI answer:
 * a content keyword from the user's question and what that kind
 * of question turned out to be ([target] is "intent:<NAME>" or
 * "feature:<id>"). Only the keyword is kept - never the question,
 * the answer, any amount or any name - and patterns are local
 * only: they never join [AiMemoryEngine.promptBlock], backup
 * import re-validates every target, and clearing AI memory
 * forgets them with everything else.
 */
data class LearnedPattern(
    val keyword: String,
    val target: String,
    val count: Int = 1,
    val updatedAt: Long = 0L
)

data class AiMemory(
    val enabled: Boolean = true,
    val mappings: List<LearnedMapping> = emptyList(),
    /** Facts the user explicitly asked to remember. Never sent out. */
    val facts: List<String> = emptyList(),
    /** BANGLISH, EN or BN, once seen often enough to be sure. */
    val languageStyle: String? = null,
    val languageCounts: Map<String, Int> = emptyMap(),
    val salaryWalletHint: String? = null,
    val salaryAmountMinor: Long? = null,
    val salaryCount: Int = 0,
    /** Keyword -> times the user dismissed/undid its suggestion. */
    val dismissed: Map<String, Int> = emptyMap(),
    /** Day of month salary usually arrives (1..31), when stated. */
    val salaryDayOfMonth: Int? = null,
    /** Wallet the user says they normally use, when stated. */
    val usualWalletHint: String? = null,
    /** Usual monthly rent, when stated as a habit (not a record). */
    val rentAmountMinor: Long? = null,
    /** Day of month rent is usually due (1..31), when stated. */
    val rentDayOfMonth: Int? = null,
    /**
     * People the user named ("wife: Rina"), capped and deduped.
     * Local only: never in [AiMemoryEngine.promptBlock].
     */
    val personNames: List<String> = emptyList(),
    /** Keyword -> intent/feature patterns learned from AI answers. */
    val patterns: List<LearnedPattern> = emptyList()
) {
    val isEmpty: Boolean
        get() = mappings.isEmpty() && facts.isEmpty() &&
            salaryWalletHint == null && languageStyle == null &&
            salaryDayOfMonth == null && usualWalletHint == null &&
            rentAmountMinor == null && rentDayOfMonth == null &&
            personNames.isEmpty() && patterns.isEmpty()
}

object AiMemoryEngine {

    private const val MAX_MAPPINGS = 100
    private const val MAX_FACTS = 30
    private const val MAX_FACT_LENGTH = 160
    private const val MAX_NAMES = 20
    private const val MAX_DISMISSED = 100
    private const val MAX_PATTERNS = 120

    /**
     * [learnFromChat] result when the user tried to teach a
     * secret: nothing was stored, and the advisor answers with
     * a refusal instead of "remembered". Never shown raw.
     */
    const val SECRET_NOT_STORED = "__secret_not_stored__"

    /**
     * True when text looks like a secret the memory must never
     * keep: a PIN / password / passcode / OTP / API key / secret
     * named with a value, or a long card-like digit run. A bare
     * mention ("pin kivabe set korbo") is a how-to question, not
     * a secret, so a value must follow the keyword.
     */
    fun containsSecret(text: String): Boolean {
        val lower = text.lowercase()
        val keyword =
            "(pin|password|passcode|pass word|otp|api[ _-]?key|" +
                "secret key|credential|card number|account number|" +
                "পিন|পাসওয়ার্ড|পাসওয়ার্ড)"
        // Keyword with an explicit value: "pin 1234",
        // "password is hunter2", "api key: abc...". A bare
        // how-to ("api key kivabe pabo", "pin set korbo") has
        // neither a digit value nor an is/:/= separator.
        if (Regex("$keyword\\s*(is|holo|hocche|:|=)\\s*\\S+")
                .containsMatchIn(lower)
        ) return true
        if (Regex("$keyword\\s*(ta|টি)?\\s*[0-9]")
                .containsMatchIn(lower)
        ) return true
        // "mone rekho amar password banana": an explicit
        // remember request naming a secret is refused whatever
        // shape the value takes.
        val remember = listOf(
            "mone rekho", "mone rakho", "remember",
            "মনে রেখো", "মনে রাখো"
        ).any { it in lower }
        if (remember && Regex(keyword).containsMatchIn(lower)) {
            return true
        }
        // Card-like runs: 13-19 digits, spaces/dashes allowed.
        val digitsOnly = lower.replace(Regex("[^0-9]"), "")
        if (Regex("(?:[0-9][ -]?){12,18}[0-9]").containsMatchIn(lower) &&
            digitsOnly.length in 13..19
        ) return true
        return false
    }

    /** Words that never identify what a record was for. */
    private val stopWords = setOf(
        "ami", "amar", "ajk", "ajke", "aj", "eita", "eta", "ei", "oi",
        "ta", "te", "e", "a", "theke", "jonno", "diye", "r", "ar",
        "kinechi", "kinlam", "kinsi", "kinchi", "dilam", "diyechi",
        "disi", "pelam", "peyechi", "paichi", "paisi", "pailam",
        "peyesi", "peichi", "diyesi", "diechi", "pathaisi",
        "pathalam", "pathiyechi", "korechi", "korlam", "korbo",
        "khoroch", "kharcha", "khorcha", "holo", "hoyeche",
        "ashche", "ashlo", "eseche", "esheche", "dhukeche",
        "dhukse", "dhuklo", "ferot", "gotokal", "agamikal",
        "porshu", "ber", "nilam", "add", "koro", "koren",
        "kore", "dao", "din", "jog", "record", "save", "likhe",
        "rakho", "tk", "taka", "bdt", "hajar", "hazar", "lakh",
        "bkash", "bikash", "kash", "nagad", "rocket", "upay",
        "bank", "cash", "nogod", "card", "chilo", "naah",
        "nah", "hobe", "mane", "bought", "paid", "spent",
        "received",
        "got", "the", "for", "from", "with", "today", "please",
        "কিনেছি", "কিনলাম", "দিলাম", "দিয়েছি", "পেলাম", "পেয়েছি",
        "আজ", "আজকে", "আমি", "আমার", "টাকা", "খরচ", "হলো"
    )

    private val walletWords = listOf(
        listOf("b-kash", "bkash", "bikash", "বিকাশ") to "bKash",
        listOf("nagad", "নগদ") to "Nagad",
        listOf("rocket", "রকেট") to "Rocket",
        listOf("upay", "উপায়", "উপায়") to "Upay",
        listOf("bank", "ব্যাংক") to "Bank",
        // "nogod" is cash in hand; Nagad is "nagad" above.
        listOf("cash", "nogod", "ক্যাশ") to "Cash",
        listOf("card", "কার্ড") to "Card"
    )

    /**
     * Whole-word wallet match for Latin words, so "cashback"
     * never teaches the Cash wallet; Bangla words match as
     * substrings (suffixes attach).
     */
    private fun walletWordIn(word: String, text: String): Boolean =
        if (word.all { it in 'a'..'z' || it == '-' }) {
            Regex(
                "(?<![a-z0-9])" + Regex.escape(word) + "(?![a-z0-9])"
            ).containsMatchIn(text)
        } else {
            word in text
        }

    /** Meaningful keywords of a candidate, payee first. */
    fun keywordsOf(candidate: ParsedCandidate): List<String> {
        val payee = candidate.merchantOrPayee
            ?.lowercase()?.trim()?.takeIf { it.isNotBlank() }
        val fromNote = wordsOf(candidate.note.orEmpty())
            .filter { it !in stopWords && it.length >= 3 }
        val all = listOfNotNull(payee) + fromNote
        return all.distinct().take(3)
    }

    private fun wordsOf(text: String): List<String> =
        text.lowercase()
            .split(Regex("[^\\p{L}]+"))
            .filter { it.isNotBlank() }

    // ------------------------------------------------------------ learning

    /**
     * The user confirmed a record (possibly after editing category
     * or wallet on the confirm card / capture editor): that final
     * choice is the lesson.
     */
    fun learnFromConfirmed(
        memory: AiMemory,
        candidate: ParsedCandidate,
        categoryName: String?,
        walletHint: String?,
        now: Long = System.currentTimeMillis()
    ): AiMemory {
        if (!memory.enabled) return memory
        // A note carrying a secret teaches nothing.
        if (containsSecret(candidate.note.orEmpty()) ||
            containsSecret(candidate.merchantOrPayee.orEmpty())
        ) return memory
        var result = memory
        for (keyword in keywordsOf(candidate)) {
            result = upsert(
                result,
                LearnedMapping(
                    keyword = keyword,
                    categoryName = categoryName,
                    walletHint = walletHint,
                    type = candidate.type,
                    updatedAt = now
                )
            )
        }
        val isSalary = candidate.type == "INCOME" &&
            (categoryName.equals("Salary", ignoreCase = true) ||
                keywordsOf(candidate).any { it == "salary" || it == "beton" || it == "বেতন" })
        if (isSalary && walletHint != null) {
            result = result.copy(
                salaryWalletHint = walletHint,
                salaryAmountMinor = candidate.amountMinor,
                salaryCount = result.salaryCount + 1
            )
        }
        return result
    }

    /**
     * Dismissed or undone suggestion: weaken what it taught, so a
     * wrong guess stops repeating. Two dismissals outweigh one
     * confirmation in [applyToCandidate].
     */
    fun learnFromDismissed(
        memory: AiMemory,
        candidate: ParsedCandidate,
        now: Long = System.currentTimeMillis()
    ): AiMemory {
        if (!memory.enabled) return memory
        val keywords = keywordsOf(candidate)
        if (keywords.isEmpty()) return memory
        val dismissed = memory.dismissed.toMutableMap()
        for (keyword in keywords) {
            dismissed[keyword] = (dismissed[keyword] ?: 0) + 1
        }
        val mappings = memory.mappings.map { mapping ->
            if (mapping.keyword in keywords && mapping.count > 1) {
                mapping.copy(count = mapping.count - 1, updatedAt = now)
            } else {
                mapping
            }
        }
        // Cap the dismissal table: the strongest signals stay.
        val prunedDismissed = dismissed.entries
            .sortedByDescending { it.value }
            .take(MAX_DISMISSED)
            .associate { it.key to it.value }
        return memory.copy(
            mappings = mappings, dismissed = prunedDismissed
        )
    }

    private fun upsert(memory: AiMemory, lesson: LearnedMapping): AiMemory {
        val existing = memory.mappings.firstOrNull {
            it.keyword == lesson.keyword
        }
        val merged = if (existing == null) {
            lesson
        } else {
            existing.copy(
                categoryName = lesson.categoryName ?: existing.categoryName,
                walletHint = lesson.walletHint ?: existing.walletHint,
                type = lesson.type ?: existing.type,
                count = existing.count + 1,
                updatedAt = lesson.updatedAt
            )
        }
        // Prune sensibly: the just-taught lesson always stays;
        // the rest keep the most-confirmed, then most recent,
        // so a one-off keyword from months ago drops first.
        val others = memory.mappings
            .filter { it.keyword != lesson.keyword }
            .sortedWith(
                compareByDescending<LearnedMapping> { it.count }
                    .thenByDescending { it.updatedAt }
            )
        val mappings = (listOf(merged) + others)
            .take(MAX_MAPPINGS)
        return memory.copy(mappings = mappings)
    }

    /**
     * Explicit teaching in chat. Returns the updated memory and a
     * short description of what was learned, or null description
     * when the text taught nothing. Understands:
     *  - "mone rekho amar salary bkash e ashe" / "remember ..."
     *  - "amar beton nagad e ashe" (habitual salary wallet)
     *  - "cha mane Tea & Snacks category" / "X is Y category" /
     *    "X ke Y category te rakho"
     *  - salary day ("salary proti masher 5 tarikhe ashe"),
     *    usual wallet ("shob somoy bkash use kori"), rent habit
     *    ("basha vara proti mashe 12000 taka") and named people
     *    ("amar wife er nam Rina")
     * Secrets (PIN/password/API key/OTP/card numbers) are never
     * stored: the result carries [SECRET_NOT_STORED] instead.
     */
    fun learnFromChat(
        memory: AiMemory,
        text: String,
        now: Long = System.currentTimeMillis()
    ): Pair<AiMemory, String?> {
        if (!memory.enabled) return memory to null
        val raw = text.trim()
        val lower = raw.lowercase()
        if (containsSecret(raw)) return memory to SECRET_NOT_STORED
        var result = memory
        var learned: String? = null

        // Category teaching: "<keyword> mane/is/ke <category> category".
        // Declarative only: a question is never a lesson. Without
        // this guard "what is my top category?" matches the pattern
        // (keyword "what", category "my top") and the advisor
        // answered MEMORY instead of the top-category finance
        // intent. Interrogative openers are blocked too, for the
        // same question typed without a question mark.
        val interrogativeOpeners = listOf(
            "what", "which", "how", "where", "when", "why", "who",
            "kon", "konta", "koto", "kivabe", "kothay",
            "কোন", "কত", "কীভাবে", "কিভাবে", "কোথায়"
        )
        val isQuestion = '?' in raw || '？' in raw ||
            interrogativeOpeners.any { opener ->
                lower == opener || lower.startsWith("$opener ")
            }
        val categoryTeach = if (isQuestion) {
            null
        } else {
            Regex(
                """^(.{2,40}?)\s+(?:mane|is|ke)\s+(.{2,40}?)\s+category\b.*$""",
                RegexOption.IGNORE_CASE
            ).find(raw)
        }
        if (categoryTeach != null) {
            val keyword = wordsOf(categoryTeach.groupValues[1])
                .lastOrNull { it !in stopWords }
            val category = categoryTeach.groupValues[2].trim()
                .trimEnd('.', ',')
            if (keyword != null && category.isNotBlank()) {
                result = upsert(
                    result,
                    LearnedMapping(
                        keyword = keyword,
                        categoryName = category,
                        count = 2,
                        updatedAt = now
                    )
                )
                learned = "$keyword -> $category"
            }
        }

        // Salary wallet habit: "amar salary bkash e ashe",
        // "my salary comes to bKash", or inside a remember phrase.
        // Habit words must stand alone: the past-tense record
        // "beton dhukeche 20000 upay te" contains "dhuke" only as
        // part of "dhukeche", and a statement carrying an amount
        // is a record to confirm, never a habit lesson (unless
        // the user explicitly said remember / mone rekho).
        val salaryWallet = salaryWalletIn(lower)
        fun phraseIn(phrase: String): Boolean =
            if (phrase.any { it in '\u0980'..'\u09FF' }) {
                phrase in lower
            } else {
                Regex(
                    "(?<![a-z])" + Regex.escape(phrase) + "(?![a-z])"
                ).containsMatchIn(lower)
            }
        val explicitRemember = listOf(
            "mone rekho", "mone rakho", "remember",
            "মনে রেখো", "মনে রাখো"
        ).any { phraseIn(it) }
        val hasAmount = raw.any {
            it.isDigit() || it in '০'..'৯'
        }
        val habitual = explicitRemember || (!hasAmount && listOf(
            "ashe", "ase", "dhuke", "comes", "come to", "received in"
        ).any { phraseIn(it) })
        if (salaryWallet != null && habitual) {
            result = result.copy(salaryWalletHint = salaryWallet)
            learned = learned ?: "salary -> $salaryWallet"
        }

        // Stated preferences/facts. Declarative only (a question
        // teaches nothing) and habit-shaped: a past-tense record
        // ("basha vara dilam 12000") is a record to confirm, so
        // rent/salary amounts need a habit marker ("proti mash",
        // "monthly", "amar ... holo/is") or explicit remember.
        if (!isQuestion) {
            val normalized = DecimalText.normalizeDigits(lower)
            val habit = explicitRemember || listOf(
                "proti mash", "proti mashe", "monthly", "every month",
                "shob somoy", "sob somoy", "shadharonoto",
                "sadharonoto", "usually", "normally", "amar",
                "my ", "প্রতি মাস", "সাধারণত", "আমার"
            ).any { it in normalized }
            val pastRecord = listOf(
                "dilam", "diyechi", "disi", "peyechi", "pelam",
                "kinechi", "kinlam", "pathalam", "pathiyechi",
                "দিলাম", "দিয়েছি", "পেয়েছি", "পেলাম", "কিনেছি"
            ).any { phraseIn(it) }
            val dayOfMonth = dayOfMonthIn(normalized)
            val amountMinor = habitAmountIn(normalized)
            // Amounts need a stronger habit marker than "amar":
            // "amar basha vara 12000 taka" is a record statement
            // for the confirm card, not a memory lesson, unless
            // the user says proti mash / monthly / remember.
            val amountHabit = explicitRemember || listOf(
                "proti mash", "proti mashe", "monthly",
                "every month", "প্রতি মাস"
            ).any { it in normalized }
            // A past-tense message carrying a real amount is a
            // record for the confirm card: preferences in it
            // are still learned silently, but the learned flag
            // must not steal the message from the record flow.
            val recordLike = pastRecord && amountMinor != null &&
                amountMinor >= 100_00L

            // Salary day: "salary proti masher 5 tarikhe ashe",
            // "beton 1 tarikh e pai", "my salary day is 5".
            val salaryMentioned = listOf(
                "salary", "beton", "বেতন"
            ).any { it in normalized }
            if (salaryMentioned && dayOfMonth != null &&
                (habit || "tarikh" in normalized ||
                    "তারিখ" in normalized || "salary day" in normalized)
            ) {
                result = result.copy(salaryDayOfMonth = dayOfMonth)
                if (!recordLike) learned = learned ?: "salary day: $dayOfMonth"
            }
            // Salary amount as a habit, never from a record.
            if (salaryMentioned && amountMinor != null &&
                amountHabit && !pastRecord &&
                amountMinor >= 100_00L
            ) {
                result = result.copy(salaryAmountMinor = amountMinor)
                if (!recordLike) learned = learned ?: "salary amount"
            }

            // Rent habit: "basha vara proti mashe 12000 taka",
            // "amar rent 15 hajar", "rent due on the 10th".
            val rentMentioned = listOf(
                "vara", "bhara", "rent", "ভাড়া", "ভাড়া"
            ).any { it in normalized } &&
                !listOf("rickshaw", "cng", "bus", "uber", "pathao")
                    .any { it in normalized }
            if (rentMentioned && amountHabit && !pastRecord) {
                if (amountMinor != null && amountMinor >= 100_00L) {
                    result = result.copy(rentAmountMinor = amountMinor)
                    if (!recordLike) learned = learned ?: "rent amount"
                }
                if (dayOfMonth != null) {
                    result = result.copy(rentDayOfMonth = dayOfMonth)
                    if (!recordLike) learned = learned ?: "rent day: $dayOfMonth"
                }
            }
            if (rentMentioned && dayOfMonth != null && habit &&
                !pastRecord && result.rentDayOfMonth == null
            ) {
                result = result.copy(rentDayOfMonth = dayOfMonth)
                if (!recordLike) learned = learned ?: "rent day: $dayOfMonth"
            }

            // Usual wallet: "shob somoy bkash use kori",
            // "amar usual wallet nagad", "cash pochondo kori".
            val usualWallet = walletWords.firstOrNull { (words, _) ->
                words.any { walletWordIn(it, normalized) }
            }?.second
            val usualMarker = listOf(
                "shob somoy", "sob somoy", "shadharonoto",
                "sadharonoto", "usually", "normally", "usual",
                "pochondo", "prefer", "সাধারণত", "পছন্দ"
            ).any { it in normalized }
            if (usualWallet != null && usualMarker && !pastRecord) {
                result = result.copy(usualWalletHint = usualWallet)
                if (!recordLike) learned = learned ?: "usual wallet: $usualWallet"
            }

            // Named people: "amar wife er nam Rina",
            // "my son's name is Arif", "baba r nam Karim".
            personNameIn(raw)?.let { (relation, name) ->
                val entry = "$relation: $name"
                val names = (listOf(entry) + result.personNames
                    .filter {
                        !it.substringBefore(':')
                            .equals(relation, ignoreCase = true)
                    }).take(MAX_NAMES)
                result = result.copy(personNames = names)
                if (!recordLike) learned = learned ?: entry
            }
        }

        // Explicit fact: "mone rekho <fact>" / "remember <fact>".
        val rememberPhrases = listOf(
            "mone rekho", "mone rakho", "মনে রেখো", "মনে রাখো",
            "remember that", "remember"
        )
        for (phrase in rememberPhrases) {
            val index = lower.indexOf(phrase)
            if (index < 0) continue
            val fact = raw.substring(index + phrase.length)
                .trim().trimStart(':', ',', ' ')
                .take(MAX_FACT_LENGTH)
            if (fact.length >= 3) {
                val facts = (listOf(fact) + result.facts
                    .filter { !it.equals(fact, ignoreCase = true) })
                    .take(MAX_FACTS)
                result = result.copy(facts = facts)
                learned = learned ?: fact
            }
            break
        }
        return result to learned
    }

    /** "5 tarikh", "5th", "day 5" -> 5, only within 1..31. */
    private fun dayOfMonthIn(normalizedLower: String): Int? {
        val patterns = listOf(
            Regex("""([0-9]{1,2})\s*(?:tarikh|tarikhe|তারিখ|তারিখে)"""),
            Regex("""(?:day|date)\s*(?:is\s*)?([0-9]{1,2})"""),
            Regex("""([0-9]{1,2})(?:st|nd|rd|th)\b""")
        )
        for (pattern in patterns) {
            val day = pattern.find(normalizedLower)
                ?.groupValues?.get(1)?.toIntOrNull()
            if (day != null && day in 1..31) return day
        }
        return null
    }

    /**
     * Largest scaled amount in the text ("15 hajar" -> 15000
     * major), in minor units of a 2-decimal currency. Day-of-
     * month numbers are small and lose to any real amount.
     */
    private fun habitAmountIn(normalizedLower: String): Long? {
        var best: Long? = null
        for (match in Regex("""([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")
            .findAll(normalizedLower)
        ) {
            val numberText = match.groupValues[1]
            val parsed = DecimalText.parseAmountMinor(
                numberText, "BDT"
            ) ?: continue
            val after = normalizedLower.substring(
                match.range.last + 1,
                minOf(normalizedLower.length, match.range.last + 16)
            )
            val minor = parsed *
                AiAmountScale.multiplierAfter(after, numberText)
            if (best == null || minor > best) best = minor
        }
        return best
    }

    /**
     * Relation + name from "amar wife er nam Rina" /
     * "my son's name is Arif". The name must look like a name
     * (capitalised or Bangla script, 2..30 chars), so ordinary
     * sentences do not invent people.
     */
    private fun personNameIn(raw: String): Pair<String, String>? {
        val relations = mapOf(
            "wife" to "wife", "bou" to "wife", "stri" to "wife",
            "husband" to "husband", "shami" to "husband",
            "son" to "son", "chele" to "son", "meye" to "daughter",
            "daughter" to "daughter", "baba" to "father",
            "father" to "father", "ma" to "mother",
            "mother" to "mother", "bhai" to "brother",
            "brother" to "brother", "bon" to "sister",
            "sister" to "sister", "bondhu" to "friend",
            "friend" to "friend",
            "স্ত্রী" to "wife", "স্বামী" to "husband",
            "ছেলে" to "son", "মেয়ে" to "daughter",
            "বাবা" to "father", "মা" to "mother",
            "ভাই" to "brother", "বোন" to "sister"
        )
        val lower = raw.lowercase()
        val relation = relations.entries.firstOrNull { (word, _) ->
            Regex(
                "(?<![\\p{L}])" + Regex.escape(word) +
                    "(?![\\p{L}])"
            ).containsMatchIn(lower)
        }?.value ?: return null
        val nameMatch = Regex(
            "(?:nam|name|নাম)\\s*(?:is|holo|হলো|:)?\\s+" +
                "([\\p{L}][\\p{L} .'-]{1,29})",
            RegexOption.IGNORE_CASE
        ).find(raw) ?: return null
        val name = nameMatch.groupValues[1].trim()
            .trimEnd('.', ',')
            .split(Regex("\\s+")).take(3).joinToString(" ")
        if (name.length < 2) return null
        val looksLikeName = name.first().isUpperCase() ||
            name.any { it in '\u0980'..'\u09FF' }
        if (!looksLikeName) return null
        if (containsSecret(name)) return null
        return relation to name
    }

    /** Wallet named with salary/beton in the text, if any. */
    fun salaryWalletIn(lowerText: String): String? {
        if (!listOf("salary", "beton", "বেতন").any { it in lowerText }) {
            return null
        }
        return walletWords.firstOrNull { (words, _) ->
            words.any { walletWordIn(it, lowerText) }
        }?.second
    }

    /** Counts the language style; adopts it once it clearly leads. */
    fun observeLanguage(memory: AiMemory, style: String): AiMemory {
        if (!memory.enabled) return memory
        val counts = memory.languageCounts.toMutableMap()
        counts[style] = (counts[style] ?: 0) + 1
        val leader = counts.maxByOrNull { it.value }
        val adopted = if (leader != null && leader.value >= 2 &&
            counts.values.count { it == leader.value } == 1
        ) {
            leader.key
        } else {
            memory.languageStyle
        }
        return memory.copy(languageCounts = counts, languageStyle = adopted)
    }


    // ------------------------------------------- learning from AI answers

    /** Question/function words that never identify a topic. */
    private val patternStopWords = stopWords + setOf(
        "kivabe", "kothay", "konta", "kon", "koto", "keno", "ki",
        "kobe", "kar", "kake", "kemne", "naki", "bolte", "bolo",
        "bolen", "jante", "chai", "chaile", "parbo", "pari",
        "how", "where", "what", "when", "why", "which", "who",
        "can", "could", "should", "would", "will", "does", "did",
        "have", "has", "had", "this", "that", "there", "here",
        "about", "into", "onto", "over", "under", "again",
        "please", "tell", "show", "give", "make", "want",
        "need", "know", "app", "hisabnest", "phone",
        "কীভাবে", "কিভাবে", "কোথায়", "কোন", "কত", "কেন",
        "কী", "কি", "কবে", "বলুন", "বলো", "জানতে", "চাই"
    )

    /**
     * Content keywords of a question/statement for pattern
     * learning: letters only (amounts and account/card numbers
     * can never be stored), function words removed, known person
     * names removed, at most four, each capped. A text carrying
     * a secret teaches nothing at all.
     */
    fun patternKeywords(memory: AiMemory, text: String): List<String> {
        if (containsSecret(text)) return emptyList()
        val names = memory.personNames
            .flatMap { wordsOf(it.substringAfter(':')) }
            .toSet()
        return wordsOf(text)
            .filter {
                it.length >= 3 && it !in patternStopWords &&
                    it !in names
            }
            .distinct()
            .take(4)
            .map { it.take(40) }
    }

    /** Intents an online answer may teach the offline engine. */
    private val learnableIntents = setOf(
        "SPENDING", "INCOME", "BALANCE", "BUDGET", "SAVINGS",
        "GOALS", "DEBTS", "BILLS", "FORECAST", "COMPARE",
        "WEEKEND", "TOP_CATEGORY", "INSIGHT"
    )

    /**
     * The online AI answered a question: keep only the pattern
     * (question keywords -> what the question was about) so the
     * on-device AI can answer the same kind of question offline
     * next time. The answer text itself is never stored; it is
     * only read here to recognise which app feature it pointed
     * at when the local classifier did not know. Nothing is
     * learned from a secret-bearing question or answer, and a
     * contrary lesson weakens the older pattern for a keyword,
     * so corrections replace mistakes instead of stacking.
     */
    fun learnFromAiAnswer(
        memory: AiMemory,
        question: String,
        intentName: String?,
        featureId: String?,
        answerText: String,
        now: Long = System.currentTimeMillis()
    ): AiMemory {
        if (!memory.enabled) return memory
        if (containsSecret(question) || containsSecret(answerText)) {
            return memory
        }
        val target = when {
            featureId != null &&
                FeatureKnowledge.byId(featureId) != null ->
                "feature:$featureId"
            intentName in learnableIntents -> "intent:$intentName"
            else -> featureTargetInAnswer(answerText)
        } ?: return memory
        val keywords = patternKeywords(memory, question)
        if (keywords.isEmpty()) return memory
        return upsertPatterns(memory, keywords, target, now)
    }

    /**
     * Which feature an answer pointed at, from the feature
     * map's own titles ("Warranty:", "Voice input:"). Only a
     * clear single winner counts; an ambiguous answer teaches
     * nothing rather than teaching a wrong topic.
     */
    private fun featureTargetInAnswer(answerText: String): String? {
        val answer = answerText.lowercase()
        val matches = FeatureKnowledge.entries.mapNotNull { entry ->
            val title = entry.promptLine.substringBefore(':')
                .trim().lowercase()
            val distinctive = title.length >= 5 ||
                ' ' in title
            if (distinctive && title in answer) {
                entry.id to title.length
            } else {
                null
            }
        }
        val best = matches.maxByOrNull { it.second } ?: return null
        val tied = matches.count { it.second == best.second } > 1
        return if (tied) null else "feature:${best.first}"
    }

    private fun upsertPatterns(
        memory: AiMemory,
        keywords: List<String>,
        target: String,
        now: Long
    ): AiMemory {
        var patterns = memory.patterns
        for (keyword in keywords) {
            // A contrary lesson weakens the older pattern for
            // this keyword; at zero it is forgotten.
            patterns = patterns.mapNotNull { pattern ->
                when {
                    pattern.keyword != keyword ||
                        pattern.target == target -> pattern
                    pattern.count <= 1 -> null
                    else -> pattern.copy(
                        count = pattern.count - 1, updatedAt = now
                    )
                }
            }
            val existing = patterns.firstOrNull {
                it.keyword == keyword && it.target == target
            }
            patterns = if (existing == null) {
                patterns + LearnedPattern(
                    keyword = keyword, target = target,
                    count = 1, updatedAt = now
                )
            } else {
                patterns.map { pattern ->
                    if (pattern === existing) {
                        pattern.copy(
                            count = pattern.count + 1,
                            updatedAt = now
                        )
                    } else {
                        pattern
                    }
                }
            }
        }
        // Cap: most-confirmed, then most recent, stay; the
        // just-taught keywords are the most recent, so they
        // survive the prune.
        val pruned = patterns
            .sortedWith(
                compareByDescending<LearnedPattern> { it.count }
                    .thenByDescending { it.updatedAt }
            )
            .take(MAX_PATTERNS)
        return memory.copy(patterns = pruned)
    }

    /**
     * The online AI understood a record statement the local
     * parser could not: the user's own content words learn the
     * category/wallet/type it found, so the same words parse
     * on-device next time (even offline). This is provisional
     * (count 1): confirming the card strengthens it through
     * [learnFromConfirmed], dismissing weakens it through
     * [learnFromDismissed]. Amounts and the statement itself
     * are never stored.
     */
    fun learnFromAiRecord(
        memory: AiMemory,
        question: String,
        candidate: ParsedCandidate,
        now: Long = System.currentTimeMillis()
    ): AiMemory {
        if (!memory.enabled) return memory
        if (containsSecret(question) ||
            containsSecret(candidate.note.orEmpty()) ||
            containsSecret(candidate.merchantOrPayee.orEmpty())
        ) return memory
        var result = memory
        for (keyword in patternKeywords(memory, question)) {
            result = upsert(
                result,
                LearnedMapping(
                    keyword = keyword,
                    categoryName = candidate.categoryHint,
                    walletHint = candidate.walletHint,
                    type = candidate.type,
                    updatedAt = now
                )
            )
        }
        return result
    }

    /**
     * What the learned patterns say this question is about:
     * the winning "intent:<NAME>" / "feature:<id>" target, or
     * null. Needs real evidence - a total score of at least 2
     * (two keywords seen once, or one seen twice) and a strict
     * lead over every other target - so one stray keyword can
     * never hijack a question offline.
     */
    fun patternTargetFor(memory: AiMemory?, question: String): String? {
        if (memory == null || !memory.enabled ||
            memory.patterns.isEmpty()
        ) return null
        val keywords = patternKeywords(memory, question).toSet()
        if (keywords.isEmpty()) return null
        val scores = memory.patterns
            .filter { it.keyword in keywords }
            .groupBy { it.target }
            .mapValues { (_, rows) -> rows.sumOf { it.count } }
        val best = scores.maxByOrNull { it.value } ?: return null
        if (best.value < 2) return null
        val runnerUp = scores.entries
            .filter { it.key != best.key }
            .maxOfOrNull { it.value } ?: 0
        return if (best.value > runnerUp) best.key else null
    }

    /**
     * The user disliked an AI answer: weaken the patterns its
     * question keywords taught, so a wrong lesson fades instead
     * of repeating offline.
     */
    fun unlearnFromDisliked(
        memory: AiMemory,
        question: String,
        now: Long = System.currentTimeMillis()
    ): AiMemory {
        if (!memory.enabled) return memory
        val keywords = patternKeywords(memory, question).toSet()
        if (keywords.isEmpty()) return memory
        val patterns = memory.patterns.mapNotNull { pattern ->
            when {
                pattern.keyword !in keywords -> pattern
                pattern.count <= 1 -> null
                else -> pattern.copy(
                    count = pattern.count - 1, updatedAt = now
                )
            }
        }
        return memory.copy(patterns = patterns)
    }

    // ------------------------------------------------------------- applying

    /**
     * Fills or corrects a candidate's category/wallet from what the
     * user taught before. Learned choices beat generic hints; a
     * keyword dismissed at least twice stops applying.
     */
    fun applyToCandidate(
        memory: AiMemory?,
        candidate: ParsedCandidate
    ): ParsedCandidate {
        if (memory == null || !memory.enabled) return candidate
        var result = candidate
        val keywords = keywordsOf(candidate)
        val mapping = memory.mappings
            .filter { it.keyword in keywords }
            // A lesson from the opposite type must not steer this
            // record: an expense "salary paid" mapping cannot
            // relabel or re-wallet a Salary income.
            .filter { it.type == null || it.type == result.type }
            .filter { (memory.dismissed[it.keyword] ?: 0) < 2 ||
                it.count > (memory.dismissed[it.keyword] ?: 0) }
            .maxByOrNull { it.count }
        if (mapping != null) {
            if (mapping.categoryName != null &&
                (result.categoryHint == null || mapping.count >= 2)
            ) {
                result = result.copy(categoryHint = mapping.categoryName)
            }
            // Learned memory only fills a wallet the statement did
            // not name. An explicitly named wallet ("bank a
            // peyechi") always wins, however often salary landed
            // in bKash before; otherwise the create-wallet card
            // for the named wallet would never appear.
            if (mapping.walletHint != null &&
                result.walletHint.isNullOrBlank()
            ) {
                result = result.copy(walletHint = mapping.walletHint)
            }
        }
        // Usual wallet for this category / income source:
        // confirmed corrections taught e.g. Groceries -> bKash
        // or Freelance -> Bank under other keywords, so a new
        // item in the same category fills that wallet. Needs
        // two confirmations, same type, and only ever fills a
        // wallet the statement did not name.
        if (result.walletHint.isNullOrBlank() &&
            !result.categoryHint.isNullOrBlank()
        ) {
            val byCategory = memory.mappings
                .filter {
                    it.walletHint != null && it.count >= 2 &&
                        it.categoryName.equals(
                            result.categoryHint, ignoreCase = true
                        ) &&
                        (it.type == null || it.type == result.type) &&
                        (memory.dismissed[it.keyword] ?: 0) < 2
                }
                .maxByOrNull { it.count }
            if (byCategory != null) {
                result = result.copy(
                    walletHint = byCategory.walletHint
                )
            }
        }
        val isSalary = result.type == "INCOME" &&
            (result.categoryHint.equals("Salary", ignoreCase = true) ||
                keywords.any { it == "salary" || it == "beton" || it == "বেতন" })
        if (isSalary && result.walletHint.isNullOrBlank() &&
            memory.salaryWalletHint != null
        ) {
            result = result.copy(walletHint = memory.salaryWalletHint)
        }
        // The stated usual wallet fills a wallet the statement
        // did not name (salary-specific memory above wins).
        if (result.walletHint.isNullOrBlank() &&
            memory.usualWalletHint != null
        ) {
            result = result.copy(walletHint = memory.usualWalletHint)
        }
        return result
    }

    // -------------------------------------------------------------- display

    /** Human-readable lines for the AI settings memory view. */
    fun summaryLines(memory: AiMemory): List<String> {
        val lines = mutableListOf<String>()
        memory.salaryWalletHint?.let { lines += "Salary -> $it" }
        memory.salaryDayOfMonth?.let {
            lines += "Salary day: $it"
        }
        memory.usualWalletHint?.let {
            lines += "Usual wallet: $it"
        }
        memory.rentAmountMinor?.let { rent ->
            val day = memory.rentDayOfMonth
                ?.let { " (day $it)" } ?: ""
            lines += "Rent: " +
                DecimalText.minorToDecimal(rent, "BDT") + day
        }
        lines += memory.personNames.take(10)
        memory.languageStyle?.let { lines += "Language: $it" }
        for (mapping in memory.mappings.take(20)) {
            val parts = listOfNotNull(
                mapping.categoryName,
                mapping.walletHint
            ).joinToString(", ")
            if (parts.isNotBlank()) {
                lines += "${mapping.keyword} -> $parts"
            }
        }
        lines += memory.facts.take(10)
        // Learned question patterns, grouped so the settings
        // view shows what the offline AI picked up (keywords
        // and topic only, exactly what is stored).
        val patternLines = memory.patterns
            .groupBy { it.target }
            .entries
            .sortedByDescending { (_, rows) ->
                rows.sumOf { it.count }
            }
            .take(10)
            .map { (target, rows) ->
                val words = rows.sortedByDescending { it.count }
                    .take(4).joinToString(", ") { it.keyword }
                val topic = target.substringAfter(':')
                    .lowercase().replace('_', ' ')
                "$words -> $topic"
            }
        lines += patternLines
        return lines
    }

    /**
     * The only memory text that may join a Gemini prompt: learned
     * category/payee/wallet labels and language style. No facts,
     * no notes, no amounts.
     */
    fun promptBlock(memory: AiMemory?): String {
        if (memory == null || !memory.enabled || memory.isEmpty) return ""
        val lines = mutableListOf<String>()
        memory.languageStyle?.let { lines += "preferred_language_style=$it" }
        memory.salaryWalletHint?.let { lines += "salary_wallet=$it" }
        for (mapping in memory.mappings.take(12)) {
            val parts = listOfNotNull(
                mapping.categoryName?.let { "category=$it" },
                mapping.walletHint?.let { "wallet=$it" }
            ).joinToString(",")
            if (parts.isNotBlank()) {
                lines += "learned: ${mapping.keyword} -> $parts"
            }
        }
        if (lines.isEmpty()) return ""
        return "Learned preferences (labels the user taught):\n" +
            lines.joinToString("\n")
    }

    // ----------------------------------------------------------------- JSON

    /** Backup-ready JSON (also the DataStore payload). */
    fun toJson(memory: AiMemory): String = JsonMini.write(
        mapOf<String, Any?>(
            "version" to 1,
            "enabled" to memory.enabled,
            "languageStyle" to memory.languageStyle,
            "languageCounts" to memory.languageCounts,
            "salaryWalletHint" to memory.salaryWalletHint,
            "salaryAmountMinor" to memory.salaryAmountMinor,
            "salaryCount" to memory.salaryCount,
            "salaryDayOfMonth" to memory.salaryDayOfMonth,
            "usualWalletHint" to memory.usualWalletHint,
            "rentAmountMinor" to memory.rentAmountMinor,
            "rentDayOfMonth" to memory.rentDayOfMonth,
            "personNames" to memory.personNames,
            "patterns" to memory.patterns.map { pattern ->
                mapOf<String, Any?>(
                    "keyword" to pattern.keyword,
                    "target" to pattern.target,
                    "count" to pattern.count,
                    "updatedAt" to pattern.updatedAt
                )
            },
            "facts" to memory.facts,
            "dismissed" to memory.dismissed,
            "mappings" to memory.mappings.map { mapping ->
                mapOf<String, Any?>(
                    "keyword" to mapping.keyword,
                    "categoryName" to mapping.categoryName,
                    "walletHint" to mapping.walletHint,
                    "type" to mapping.type,
                    "count" to mapping.count,
                    "updatedAt" to mapping.updatedAt
                )
            }
        )
    )

    /** Tolerant read: anything malformed becomes empty memory. */
    fun fromJson(json: String?): AiMemory {
        if (json.isNullOrBlank()) return AiMemory()
        val root = runCatching { JsonMini.parse(json) }.getOrNull()
            as? Map<*, *> ?: return AiMemory()
        fun string(key: String): String? =
            (root[key] as? String)?.takeIf { it.isNotBlank() }
        fun long(key: String): Long? = (root[key] as? Number)?.toLong()
        fun intMap(key: String): Map<String, Int> =
            (root[key] as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
                val name = k as? String ?: return@mapNotNull null
                val value = (v as? Number)?.toInt()
                    ?: return@mapNotNull null
                name to value
            }?.toMap() ?: emptyMap()
        val mappings = (root["mappings"] as? List<*>)?.mapNotNull { item ->
            val row = item as? Map<*, *> ?: return@mapNotNull null
            val keyword = (row["keyword"] as? String)
                ?.takeIf { it.isNotBlank() && !containsSecret(it) }
                ?: return@mapNotNull null
            LearnedMapping(
                keyword = keyword.take(60),
                categoryName = (row["categoryName"] as? String)
                    ?.takeIf { it.isNotBlank() }?.take(60),
                walletHint = (row["walletHint"] as? String)
                    ?.takeIf { it.isNotBlank() }?.take(60),
                type = (row["type"] as? String)
                    ?.takeIf { it in setOf("EXPENSE", "INCOME", "TRANSFER") },
                count = ((row["count"] as? Number)?.toInt() ?: 1)
                    .coerceIn(1, 999),
                updatedAt = (row["updatedAt"] as? Number)?.toLong() ?: 0L
            )
        }?.take(MAX_MAPPINGS) ?: emptyList()
        // Imported/backup memory is untrusted: secrets are
        // dropped on read, caps re-applied, duplicates removed.
        val facts = (root["facts"] as? List<*>)?.mapNotNull { item ->
            (item as? String)?.takeIf { it.isNotBlank() }
                ?.take(MAX_FACT_LENGTH)
                ?.takeIf { !containsSecret(it) }
        }?.distinctBy { it.lowercase() }
            ?.take(MAX_FACTS) ?: emptyList()
        val personNames = (root["personNames"] as? List<*>)
            ?.mapNotNull { item ->
                (item as? String)?.takeIf { it.isNotBlank() }
                    ?.take(60)
                    ?.takeIf { !containsSecret(it) }
            }?.distinctBy { it.lowercase() }
            ?.take(MAX_NAMES) ?: emptyList()
        // Imported patterns are untrusted too: the target must
        // name a real intent/feature, the keyword must be a
        // plain word with no secret in it, caps re-applied.
        val patterns = (root["patterns"] as? List<*>)
            ?.mapNotNull { item ->
                val row = item as? Map<*, *> ?: return@mapNotNull null
                val keyword = (row["keyword"] as? String)
                    ?.lowercase()?.trim()
                    ?.takeIf {
                        it.length in 3..40 &&
                            it.all { c -> c.isLetter() } &&
                            !containsSecret(it)
                    } ?: return@mapNotNull null
                val target = (row["target"] as? String)
                    ?.takeIf { value ->
                        val name = value.substringAfter(':', "")
                        (value.startsWith("intent:") &&
                            name in learnableIntents) ||
                            (value.startsWith("feature:") &&
                                FeatureKnowledge.byId(name) != null)
                    } ?: return@mapNotNull null
                LearnedPattern(
                    keyword = keyword,
                    target = target,
                    count = ((row["count"] as? Number)?.toInt() ?: 1)
                        .coerceIn(1, 999),
                    updatedAt = (row["updatedAt"] as? Number)
                        ?.toLong() ?: 0L
                )
            }
            ?.distinctBy { it.keyword to it.target }
            ?.sortedWith(
                compareByDescending<LearnedPattern> { it.count }
                    .thenByDescending { it.updatedAt }
            )
            ?.take(MAX_PATTERNS) ?: emptyList()
        fun day(key: String): Int? =
            (root[key] as? Number)?.toInt()?.takeIf { it in 1..31 }
        return AiMemory(
            enabled = root["enabled"] as? Boolean ?: true,
            mappings = mappings,
            facts = facts,
            languageStyle = string("languageStyle")
                ?.takeIf { it in setOf("BANGLISH", "EN", "BN") },
            languageCounts = intMap("languageCounts"),
            salaryWalletHint = string("salaryWalletHint"),
            salaryAmountMinor = long("salaryAmountMinor")
                ?.takeIf { it > 0L },
            salaryCount = (long("salaryCount") ?: 0L).toInt()
                .coerceIn(0, 9999),
            dismissed = intMap("dismissed").entries
                .sortedByDescending { it.value }
                .take(MAX_DISMISSED)
                .associate { it.key to it.value },
            salaryDayOfMonth = day("salaryDayOfMonth"),
            usualWalletHint = string("usualWalletHint")?.take(60),
            rentAmountMinor = long("rentAmountMinor")
                ?.takeIf { it > 0L },
            rentDayOfMonth = day("rentDayOfMonth"),
            personNames = personNames,
            patterns = patterns
        )
    }
}
