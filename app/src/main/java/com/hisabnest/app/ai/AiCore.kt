package com.hisabnest.app.ai

import com.hisabnest.app.core.Currencies
import com.hisabnest.app.domain.DecimalText
import com.hisabnest.app.domain.JsonMini
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * M9 pure AI core (kit 5.16): strict JSON validation for model
 * output, the on-device Bangladesh text parser used when there is no
 * API key, the aggregates-only advisor context, and local insights /
 * report text. No Android types here, so all of it is unit-tested.
 *
 * Privacy rule (kit 5.16): the advisor context contains aggregates
 * only. There is deliberately no field that could carry a record
 * note, a contact name, a wallet name or a goal name.
 */

/**
 * Scale word right after a number: "10k" / "10 k" / "1.5k" are
 * ten / one-and-a-half thousand, like "10 hajar" and "10
 * thousand"; "2 lakh" / "2 lac" and "1 crore" scale likewise.
 * [afterText] is the text immediately following the number
 * (leading spaces allowed). A bare "k" only counts when it is
 * not the start of another word, so "10 kg" is not money.
 */
object AiAmountScale {
    fun multiplierAfter(afterText: String): Long =
        multiplierAfter(afterText, null)

    /**
     * As [multiplierAfter], but a number that is already in the
     * thousands does not scale again on a redundant thousand
     * word: "40000 hajar" is 40000 (the user named the full
     * amount and added "hajar" for emphasis), never 40,000,000.
     * A small number still scales: "40 hajar" is 40000.
     * [numberText] is the number right before the scale word.
     */
    fun multiplierAfter(afterText: String, numberText: String?): Long {
        val after = afterText.trimStart().lowercase()
        val thousandWord = after.startsWith("হাজার") ||
            Regex("^(hajar|hazar|hajaar|thousand|thousend)(?![a-z])")
                .containsMatchIn(after)
        if (thousandWord) {
            val value = numberText
                ?.replace(",", "")
                ?.toBigDecimalOrNull()
            return if (value != null &&
                value >= BigDecimal(1000)
            ) {
                1L
            } else {
                1_000L
            }
        }
        // "5 shoto" is five hundred; a number already in the
        // hundreds does not scale again ("500 shoto" = 500).
        val hundredWord = after.startsWith("শত") ||
            Regex("^(shoto|soto|hundred)(?![a-z])")
                .containsMatchIn(after)
        if (hundredWord) {
            val value = numberText
                ?.replace(",", "")
                ?.toBigDecimalOrNull()
            return if (value != null &&
                value >= BigDecimal(100)
            ) {
                1L
            } else {
                100L
            }
        }
        // Same redundant-scale guard as hajar: a number that
        // already names the full lakh/crore amount does not
        // scale again ("150000 lakh" is 150000, not 15 billion).
        val value = numberText
            ?.replace(",", "")
            ?.toBigDecimalOrNull()
        return when {
            after.startsWith("কোটি") ->
                if (value != null &&
                    value >= BigDecimal(10_000_000)
                ) 1L else 10_000_000L
            after.startsWith("লাখ") ->
                if (value != null &&
                    value >= BigDecimal(100_000)
                ) 1L else 100_000L
            Regex("^(crore|koti)(?![a-z])").containsMatchIn(after) ->
                if (value != null &&
                    value >= BigDecimal(10_000_000)
                ) 1L else 10_000_000L
            Regex("^(lakh|lakhs|lac|lacs|lak|laks)(?![a-z])")
                .containsMatchIn(after) ->
                if (value != null &&
                    value >= BigDecimal(100_000)
                ) 1L else 100_000L
            Regex("^k(?![a-z])").containsMatchIn(after) -> 1_000L
            else -> 1L
        }
    }

    /** True when the text carries any scale word above. */
    fun hasScaleWord(text: String): Boolean {
        val q = text.lowercase()
        if (listOf("হাজার", "লাখ", "কোটি", "শত").any { it in q }) {
            return true
        }
        if (Regex(
                "(?i)(?<![a-z])(hajar|hazar|hajaar|thousand|" +
                    "thousend|lakh|lakhs|lac|lacs|lak|laks|" +
                    "crore|koti|shoto|soto|" +
                    "hundred)(?![a-z])"
            ).containsMatchIn(q)
        ) return true
        return Regex("(?i)[0-9]\\s*k(?![a-z])").containsMatchIn(q)
    }
}

/**
 * Loan/credit direction, shared by every record parser.
 *
 * Loan PRINCIPAL is neither income nor expense - the same rule
 * the manual Add-loan flow uses. Borrowing puts money IN
 * (balance up, owed to the lender); repaying takes money OUT.
 * Lending is the mirror image. So a loan candidate is a
 * TRANSFER flow record (flowDirection IN/OUT): the wallet
 * balance moves with a clear +/-, but income, expense,
 * budgets and top categories never count the principal.
 * (Only loan interest/fees are real income/expense.)
 * The verb form decides, never the bare noun: "dhar niyechi"
 * (borrowed) must not fall through to the expense default just
 * because "dhar" also names the Debt & Loans expense category,
 * which is how a 3000-taka loan taken was saved as -3000.
 */
object LoanDirection {
    data class Direction(
        val type: String,
        val category: String,
        /** IN (money into the wallet) or OUT. */
        val flow: String,
        /** BORROW, REPAY, LEND or RETURN. */
        val kind: String
    )

    private val loanWords = listOf(
        "dhar", "loan", "rin", "baki", "ধার", "ঋণ", "লোন", "বাকি"
    )
    private val borrowVerbs = listOf(
        "nilam", "niyechi", "nisi", "niyechilam", "neyechi",
        "neya hoyeche", "korechi", "pelam", "peyechi", "paichi",
        "received", "amake dhar diyeche", "amake loan diyeche",
        "নিয়েছি", "নিলাম", "পেয়েছি", "পেলাম"
    )
    private val lendVerbs = listOf(
        "dilam", "diyechi", "disi", "diyechilam", "deya hoyeche",
        "amar theke dhar niyeche", "amar kach theke dhar niyeche",
        "দিয়েছি", "দিলাম"
    )
    // Repayment words that can only mean repaying a loan, even
    // with no loan noun beside them: "shodh korechi 3000 taka"
    // is money OUT as a loan flow, never a plain expense.
    // ("ferot dilam" alone stays a plain expense/refund-out and
    // "ferot pelam" alone a refund, so those stay loan-gated
    // in repayWords/gotBackWords below.)
    private val strongRepayWords = listOf(
        "porishodh", "porisodh", "shodh", "repaid", "repayment",
        "paid back", "pay back",
        "পরিশোধ", "শোধ"
    )
    private val repayWords = listOf(
        "porishodh", "porisodh", "shodh", "ferot dilam",
        "ferot diyechi", "ferot disi", "repaid", "repayment",
        // "loan payment korechi/dilam" is repaying, never a new
        // loan taken or given, even though it contains the
        // generic korechi/dilam verbs.
        "loan payment", "dhar payment", "rin payment",
        "payment korechi", "payment dilam", "payment diyechi",
        "paid back", "pay back", "i returned",
        "পরিশোধ", "শোধ", "ফেরত দিয়েছি", "ফেরত দিলাম"
    )
    // Money-back phrases that name the user as the receiver, so
    // they are a loan return even without a loan noun - and
    // must be checked before strongRepayWords, whose "repaid"
    // also appears inside "repaid to me".
    private val strongGotBackWords = listOf(
        "repaid to me", "paid me back", "returned my loan",
        "returned to me"
    )
    private val gotBackWords = listOf(
        "ferot pelam", "ferot peyechi", "ferot paichi",
        "back pelam", "back peyechi", "repaid to me",
        // Third person returning money to the user.
        "ferot diyeche", "ferot dilo", "ferot dise",
        "ferot diye geche", "paid me back", "returned my loan",
        "returned to me",
        "ফেরত পেয়েছি", "ফেরত পেলাম", "ফেরত দিয়েছে", "ফেরত দিলো"
    )

    // Whole-word match for the ungated lists: substring would
    // read the "shodh" inside "aushodh" (medicine) as repayment.
    private fun containsPhrase(q: String, phrase: String): Boolean =
        if (phrase.all { it in 'a'..'z' || it == ' ' }) {
            Regex(
                "(?<![a-z])" + Regex.escape(phrase) + "(?![a-z])"
            ).containsMatchIn(q)
        } else {
            phrase in q
        }

    fun detect(text: String): Direction? {
        val q = DecimalText.normalizeDigits(text).lowercase()
        val hasLoan = loanWords.any { it in q }
        // Repayment first: "dhar ferot dilam" contains the lend
        // verb, and "dhar ferot pelam" the borrow verb.
        if (strongGotBackWords.any { containsPhrase(q, it) } ||
            (hasLoan && gotBackWords.any { it in q })
        ) {
            return Direction("TRANSFER", "Loan returned", "IN", "RETURN")
        }
        if (strongRepayWords.any { containsPhrase(q, it) } ||
            (hasLoan && repayWords.any { it in q })
        ) {
            return Direction("TRANSFER", "Loan payment", "OUT", "REPAY")
        }
        if ("borrowed" in q || "took a loan" in q ||
            "loan received" in q ||
            (hasLoan && borrowVerbs.any { it in q })
        ) {
            return Direction("TRANSFER", "Loan received", "IN", "BORROW")
        }
        if ("lent" in q || "gave a loan" in q ||
            (hasLoan && lendVerbs.any { it in q })
        ) {
            return Direction("TRANSFER", "Loan given", "OUT", "LEND")
        }
        return null
    }
}

/**
 * Gift direction, shared by every record parser.
 *
 * A gift RECEIVED is income (category Gift); a gift GIVEN is
 * an expense (Gifts & Charity). The bare noun decides nothing:
 * "ekjon amk 2500 tk gift koreche" (someone gifted ME) was
 * saved as an expense because "gift" only named the expense
 * category and no income verb was present. The receiver /
 * giver wording decides: peyechi/pelam or a third person
 * gifting "amk/amake" is money in; diyechi/dilam/korechi
 * (I gave) is money out.
 */
object GiftDirection {
    // Category is null when only the direction is known:
    // "ekjon amk 5000 tk diyeche" (someone gave ME money,
    // no gift word) is income, but its category is not
    // automatically Gift.
    data class Direction(val type: String, val category: String?)

    private val giftWords = listOf("gift", "upohar", "উপহার")
    private val receivedWords = listOf(
        "peyechi", "pelam", "paichi", "paisi", "pailam",
        "peyesi", "peichi", "received", "got a gift",
        "gift received", "পেয়েছি", "পেলাম"
    )
    private val recipientWords = listOf(
        "amk", "amake", "ama ke", "amay", "আমাকে", "আমায়"
    )
    private val thirdPersonGiveWords = listOf(
        "koreche", "korese", "diyeche", "diyese", "dilo",
        "dise", "diye geche", "pathiyeche", "pathiyese",
        "pathalo", "gave me", "gifted me",
        "দিয়েছে", "দিলো", "করেছে", "পাঠিয়েছে"
    )
    private val givenWords = listOf(
        "diyechi", "dilam", "disi", "diyesi", "korechi",
        "korlam", "korsi", "gave a gift", "gifted",
        "দিয়েছি", "দিলাম", "করেছি"
    )

    fun detect(text: String): Direction? {
        val q = DecimalText.normalizeDigits(text).lowercase()
        val tokens = Regex("[a-z]+").findAll(q)
            .map { it.value }.toSet()
        val hasGift = giftWords.any { word ->
            if (word.all { it in 'a'..'z' }) word in tokens
            else word in q
        }
        val isRecipient = recipientWords.any {
            if (it.all { c -> c in 'a'..'z' }) it in tokens
            else it in q
        }
        if (!hasGift) {
            // No gift word, but a third person gave/sent
            // money TO ME ("ekjon amk 2500 tk diyeche",
            // "amake 2000 taka pathiyeche"): money in,
            // category unknown. The amount sitting between
            // "amk" and the verb broke phrase matching, and
            // fuzzy "diyechi" then flipped it to expense.
            return if (isRecipient &&
                thirdPersonGiveWords.any { it in q }
            ) {
                Direction("INCOME", null)
            } else {
                null
            }
        }
        val received = receivedWords.any { it in q } ||
            (recipientWords.any {
                if (it.all { c -> c in 'a'..'z' }) it in tokens
                else it in q
            } && thirdPersonGiveWords.any { it in q }) ||
            // "ekjon amk gift" - named as the receiver, no
            // giver verb of my own.
            (recipientWords.any {
                if (it.all { c -> c in 'a'..'z' }) it in tokens
                else it in q
            } && givenWords.none { it in q })
        if (received) return Direction("INCOME", "Gift")
        if (givenWords.any { it in q }) {
            return Direction("EXPENSE", "Gifts & Charity")
        }
        return null
    }
}

/** One confirmable record candidate from the text parser. */
data class ParsedCandidate(
    val type: String, // EXPENSE, INCOME, TRANSFER
    val amountMinor: Long,
    val currency: String,
    val merchantOrPayee: String? = null,
    val dateMillis: Long? = null,
    val walletHint: String? = null,
    val categoryHint: String? = null,
    val note: String? = null,
    /** IN/OUT for loan-principal flow records, else null. */
    val flowDirection: String? = null,
    /** BORROW/REPAY/LEND/RETURN for loan candidates. */
    val loanKind: String? = null,
    /** LOCAL (on-device parser) or GEMINI (model). */
    val source: String = "LOCAL"
)

data class ReceiptItem(
    val name: String,
    val qty: Double? = null,
    val priceMinor: Long? = null
)

data class ReceiptData(
    val merchant: String? = null,
    val dateMillis: Long? = null,
    val currency: String? = null,
    val totalMinor: Long? = null,
    val items: List<ReceiptItem> = emptyList(),
    val suggestedCategory: String? = null,
    val confidence: Double? = null
)

/** Model output failed schema validation; UI shows a friendly retry. */
class AiParseException(message: String) : Exception(message)

object AiJsonValidator {

    /**
     * Validates TEXT_PARSE_SYSTEM output. Unknown extra fields are
     * ignored (forward compatible); wrong types, bad enums, negative
     * amounts and malformed dates are rejected. Never throws anything
     * but [AiParseException].
     */
    fun parseTextRecords(json: String, defaultCurrency: String): List<ParsedCandidate> {
        val root = parseObject(json, "text parse")
        val rawRecords = root["records"] as? List<*>
            ?: throw AiParseException("Missing records list")
        if (rawRecords.size > 50) throw AiParseException("Too many records")
        return rawRecords.map { item ->
            val row = item as? Map<*, *>
                ?: throw AiParseException("Record is not an object")
            val type = optString(row, "type")?.uppercase()
                ?: throw AiParseException("Record type is missing")
            if (type !in setOf("EXPENSE", "INCOME", "TRANSFER")) {
                throw AiParseException("Unknown record type")
            }
            val currency = optCurrency(row, "currency") ?: defaultCurrency
            val amount = optNumber(row, "amount", "total")
                ?: throw AiParseException("Record amount is missing")
            val amountMinor = numberToMinor(amount, currency)
                ?: throw AiParseException("Record amount is invalid")
            if (amountMinor <= 0L) throw AiParseException("Amount must be positive")
            ParsedCandidate(
                type = type,
                amountMinor = amountMinor,
                currency = currency,
                merchantOrPayee = optString(row, "merchantOrPayee"),
                dateMillis = optDate(row, "date"),
                walletHint = optString(row, "walletHint"),
                categoryHint = optString(row, "categoryHint"),
                note = optString(row, "note"),
                source = "GEMINI"
            )
        }
    }

    /** Validates RECEIPT_SYSTEM output; all-null is a valid result. */
    fun parseReceipt(json: String, defaultCurrency: String): ReceiptData {
        val root = parseObject(json, "receipt")
        val currency = runCatching { optCurrency(root, "currency") }
            .getOrNull()
        val effectiveCurrency = currency ?: defaultCurrency
        val totalMinor = optNumber(
            root, "total", "grandTotal", "amount", "totalAmount"
        )?.let { total ->
            numberToMinor(total, effectiveCurrency)
                // Same 10-crore ceiling as every other AI path:
                // above it the figure is a phone/account number
                // or an injected/invented value, not a receipt.
                ?.takeIf { it in 0L..100_000_000_00L }
        }
        val rawItems = when (val items = root["items"]) {
            null -> emptyList<Any?>()
            is List<*> -> items
            else -> emptyList<Any?>()
        }
        val items = rawItems.take(100).mapNotNull { item ->
            when (item) {
                is String -> item.trim().takeIf { it.isNotEmpty() }
                    ?.let { ReceiptItem(name = it) }
                is Map<*, *> -> {
                    val name = optStringAny(item, "name", "item", "title")
                        ?: return@mapNotNull null
                    val qty = optNumber(item, "qty", "quantity", "count")
                        ?.takeIf { it.isFinite() && it > 0.0 }
                    val priceMinor = optNumber(
                        item, "price", "amount", "total"
                    )?.let { price ->
                        numberToMinor(price, effectiveCurrency)
                            ?.takeIf { it in 0L..100_000_000_00L }
                    }
                    ReceiptItem(name = name, qty = qty, priceMinor = priceMinor)
                }
                else -> null
            }
        }
        val confidence = optNumber(root, "confidence")?.let { value ->
            when {
                value in 0.0..1.0 -> value
                value in 1.0..100.0 -> value / 100.0
                else -> null
            }
        }
        return ReceiptData(
            merchant = optStringAny(root, "merchant", "shop", "store")
                ?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
            dateMillis = runCatching { optDate(root, "date") }
                .getOrNull(),
            currency = currency,
            totalMinor = totalMinor,
            items = items,
            suggestedCategory = optStringAny(
                root, "suggestedCategory", "category"
            )?.trim()?.take(60)?.takeIf { it.isNotEmpty() },
            confidence = confidence
        )
    }

    /**
     * JSON number (major units) to exact minor units. Goes through
     * BigDecimal on the number's decimal text, so 1200.50 BDT is
     * exactly 120050 and 0.1 never becomes 9 or 11 poisha.
     */
    fun numberToMinor(value: Number, currency: String): Long? {
        val decimal = runCatching { BigDecimal(value.toString()) }.getOrNull()
            ?: return null
        val units = Currencies.of(currency).minorUnits
        return runCatching {
            decimal.setScale(units, RoundingMode.HALF_UP)
                .movePointRight(units)
                .longValueExact()
        }.getOrNull()
    }

    /**
     * Tolerant model-JSON reading: code fences, prose around the
     * object, numbers as strings ("27,000.00", "৳27000"),
     * confidence as a percent, and common field aliases are all
     * accepted. Values are still range-checked; only the shape
     * is forgiving, so a readable receipt never fails on format.
     */
    private fun parseObject(json: String, what: String): Map<*, *> {
        val cleaned = json.trim()
            .removePrefix("```json").removePrefix("```")
            .removeSuffix("```")
            .trim()
        val extracted = run {
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start >= 0 && end > start) {
                cleaned.substring(start, end + 1)
            } else {
                cleaned
            }
        }
        val parsed = runCatching { JsonMini.parse(cleaned) }
            .getOrNull()
            ?: runCatching { JsonMini.parse(extracted) }.getOrNull()
            ?: throw AiParseException("The $what reply was not valid JSON")
        return parsed as? Map<*, *>
            ?: throw AiParseException("The $what reply was not a JSON object")
    }

    /** Number or numeric string ("1,200.50", "৳1200", "1200 tk"). */
    private fun optNumber(row: Map<*, *>, vararg keys: String): Double? {
        for (key in keys) {
            when (val value = row[key]) {
                null -> continue
                is Number -> return value.toDouble()
                is String -> {
                    val cleaned = DecimalText.normalizeDigits(value)
                        .replace(",", "")
                        .replace("৳", "")
                        .replace(Regex("(?i)tk\\.?|bdt|taka"), "")
                        .trim()
                    cleaned.toDoubleOrNull()?.let { return it }
                }
                else -> continue
            }
        }
        return null
    }

    private fun optStringAny(
        row: Map<*, *>,
        vararg keys: String
    ): String? {
        for (key in keys) {
            val value = row[key] ?: continue
            if (value is String && value.isNotBlank()) {
                return value.trim().take(300)
            }
            if (value is Number) return value.toString()
        }
        return null
    }

    private fun optString(row: Map<*, *>, key: String): String? {
        val value = row[key] ?: return null
        if (value !is String) throw AiParseException("Field '$key' must be text")
        return value.trim().take(300).ifBlank { null }
    }

    private fun optCurrency(row: Map<*, *>, key: String): String? {
        val value = optString(row, key) ?: return null
        val code = value.uppercase()
        if (code.length != 3 || !code.all { it in 'A'..'Z' }) {
            throw AiParseException("Currency code is invalid")
        }
        return code
    }

    private fun optDate(row: Map<*, *>, key: String): Long? {
        val value = optString(row, key) ?: return null
        val normalized = DecimalText.normalizeDigits(value).trim()
        val date = runCatching { LocalDate.parse(normalized) }
            .getOrNull()
            ?: listOf(
                "dd/MM/yyyy", "dd-MM-yyyy", "MM/dd/yyyy",
                "d MMM yyyy", "dd MMM yyyy"
            ).firstNotNullOfOrNull { pattern ->
                runCatching {
                    LocalDate.parse(
                        normalized,
                        java.time.format.DateTimeFormatter
                            .ofPattern(pattern, java.util.Locale.ENGLISH)
                    )
                }.getOrNull()
            }
            ?: throw AiParseException("Date must be YYYY-MM-DD")
        if (date.year !in 2000..2100) throw AiParseException("Date is out of range")
        return date.toEpochDay() * 24L * 60L * 60L * 1000L
    }
}

/**
 * On-device parser for Bangladeshi money text (kit 5.16 local
 * fallback): bKash/Nagad/bank SMS shapes, "500 taka bazar",
 * "salary pelam 30000", Bangla digits and common Bangla words.
 * OTPs, balance-only messages and promotions return no records,
 * matching TEXT_PARSE_SYSTEM. Every result is only a candidate: the
 * user confirms each one before anything is saved.
 */
object LocalTextParser {

    private val amountRegex = Regex(
        """(?i)(?:tk\.?|bdt|৳|taka|টাকা)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:tk\.?|bdt|taka|টাকা)?"""
    )
    private val phoneRegex = Regex("""\b01[3-9][0-9]{8}\b""")
    private val trxRegex = Regex("""(?i)\b(?:trxid|txn|ref|id)[:\s]*[A-Z0-9]{6,}\b""")
    // Digits after these labels are phone / helpline / account /
    // ID numbers, never money: "Help: 8331090,16259" on a bank
    // screenshot was read as an 833-billion-taka expense.
    private val nonMoneyLabelRegex = Regex(
        """(?i)\b(help|helpline|hotline|customer\s*care|""" +
            """call\s*(centre|center)|phone|mobile|tel|telephone|""" +
            """cell|contact|account\s*(no|number|#)?|a/c|acc\s*no|""" +
            """card\s*(no|number)|nid|passport|tin|bin|imei|""" +
            """invoice\s*(no|number)|bill\s*(no|number)|""" +
            """order\s*(no|number)|token\s*(no|number)|""" +
            """serial(\s*(no|number))?)\b"""
    )
    // Plausible personal-finance ceiling (10 crore major units,
    // same cap as ReceiptOcrParser): anything above it in OCR /
    // SMS text is an account or helpline number, not an amount.
    private const val MAX_AMOUNT_MINOR = 100_000_000_00L
    private val dateRegex = Regex(
        """\b(\d{4})-(\d{1,2})-(\d{1,2})\b|\b(\d{1,2})[/-](\d{1,2})[/-](\d{2,4})\b"""
    )

    private val incomeWords = listOf(
        "received", "credited", "salary", "beton", "pelam", "peyechi",
        "income", "deposit", "cash in", "cashin", "refund", "bonus",
        "cashback", "cash back", "ক্যাশব্যাক",
        "allowance", "ashche", "esheche", "dhukeche", "paisi",
        "paichi", "pailam", "peyesi", "peichi", "got paid", "earned",
        "dhukse", "dhuklo", "ashlo", "elo", "ferot pelam",
        "joma porche", "joma porse", "peye gelam",
        "bikri korechi", "bikri korlam", "sell korechi",
        "loan nilam", "rin nilam",
        "ferot peyechi", "dhar nilam", "dhar pelam", "jog hoyeche",
        "dhar niyechi", "dhar nisi", "loan niyechi", "rin niyechi",
        "borrowed", "dhar ferot pelam",
        "jog holo", "taka ashche", "selary", "salery",
        "বেতন", "বোনাস", "পেলাম", "পেয়েছি", "জমা", "আয়", "এসেছে",
        "ঢুকেছে", "ফেরত পেলাম", "ধার নিলাম", "যোগ হয়েছে"
    )
    private val expenseWords = listOf(
        "paid", "payment", "bazar", "bajar", "khoroch", "kharcha",
        "khorcha", "bought", "recharge", "ricarge", "bill",
        "cash out", "cashout", "withdraw", "fee", "charge",
        "sent", "send money", "pathalam", "pathiyechi", "pathaisi",
        "diyechi", "diyesi", "kinlam", "kinechi", "kinsi", "kinchi",
        "buy korechi", "buy korlam", "buy korsi", "purchase korechi",
        "order korechi", "shopping korechi", "kenakata korechi",
        "khailam", "kheyechi", "dilam", "disi", "gese", "gelo",
        "laglo", "lagse", "ber hoyeche", "ber holo", "kete niyeche",
        "kete nilo", "ferot dilam", "dhar dilam", "kisti dilam",
        "shodh korlam", "vara dilam", "bhara dilam",
        "shodh korechi", "shodh kore dilam", "ferot diyechi",
        "dhar porishodh korechi", "porishodh korechi",
        "dhar ferot dilam", "lent",
        "vara diyechi", "bhara diyechi", "rent diyechi",
        "payment kore dilam", "pathiye dilam", "rin dilam",
        "dhar diyechi", "kena holo", "kine fellam",
        "বাজার", "খরচ", "পাঠালাম", "পাঠিয়েছি", "দিয়েছি", "কিনলাম",
        "কিনেছি", "খেয়েছি", "দিলাম", "রিচার্জ", "ভাড়া", "বিল",
        "বের হয়েছে", "ফেরত দিলাম", "ধার দিলাম", "কিস্তি দিলাম"
    )
    private val walletHints = listOf(
        "b-kash" to "bKash", "bkash" to "bKash",
        "bikash" to "bKash", "বিকাশ" to "bKash",
        "nagad" to "Nagad", "নগদ" to "Nagad",
        "rocket" to "Rocket", "রকেট" to "Rocket",
        "upay" to "Upay", "উপায়" to "Upay", "উপায়" to "Upay",
        "bank" to "Bank", "ব্যাংক" to "Bank",
        "card" to "Card", "কার্ড" to "Card",
        "cash" to "Cash", "nogod" to "Cash", "ক্যাশ" to "Cash"
    )
    // Order matters: specific bills and vehicle fare beat the
    // generic rent/bill words ("rickshaw vara" is Transport,
    // "basha vara" is Rent, "internet bill" is Internet).
    private val categoryHints = listOf(
        listOf(
            "salary", "beton", "selary", "bonus", "বেতন", "বোনাস"
        ) to "Salary",
        listOf("freelance", "freelancing") to "Freelance",
        listOf(
            "cashback", "cash back", "ক্যাশব্যাক"
        ) to "Cashback",
        listOf("refund", "ferot pelam", "ফেরত পেলাম") to "Refund",
        listOf("allowance", "ভাতা") to "Allowance",
        listOf(
            "vara pelam", "bhara pelam", "rent pelam",
            "vara peyechi", "rent received"
        ) to "Rental income",
        listOf(
            "bikri", "business", "dokan bikri", "sell korechi"
        ) to "Business",
        listOf(
            "gift pelam", "upohar pelam", "gift peyechi",
            "upohar peyechi", "amk gift", "amake gift"
        ) to "Gift",
        listOf("interest", "sud") to "Interest",
        listOf(
            "rickshaw", "cng", "bus", "uber", "pathao", "fuel",
            "petrol", "octane", "train", "metro", "launch",
            "ferry", "gari vara", "gadi vara",
            "রিকশা", "সিএনজি", "বাস", "ট্রেন"
        ) to "Transport",
        listOf(
            "bazar", "bajar", "grocery", "groceries", "বাজার",
            "chal", "dal", "mach", "mangsho", "dim", "dudh",
            "sobji", "shobji", "alu", "peyaj", "chini",
            "lobon", "atta", "moyda", "চাল", "ডাল", "মাছ",
            "মাংস", "ডিম", "দুধ", "সবজি"
        ) to "Groceries",
        listOf(
            "recharge", "ricarge", "flexiload", "রিচার্জ",
            "mobile bill", "phone bill"
        ) to "Mobile recharge",
        listOf("internet", "wifi", "broadband", "ইন্টারনেট") to "Internet",
        listOf(
            "electricity", "bidyut", "desco", "dpdc", "nesco",
            "বিদ্যুৎ"
        ) to "Electricity",
        listOf("gas bill", "gas", "titas", "গ্যাস") to "Gas",
        listOf(
            "pani bill", "water bill", "wasa", "পানি"
        ) to "Water",
        listOf(
            "basha vara", "basha bhara", "rent", "vara", "bhara",
            "ভাড়া", "ভাড়া"
        ) to "Rent",
        listOf(
            "medicine", "osudh", "aushodh", "osud", "tablet",
            "injection", "pharmacy", "ওষুধ"
        ) to "Medicine",
        listOf(
            "doctor", "hospital", "clinic", "diagnostic",
            "ডাক্তার", "হাসপাতাল"
        ) to "Doctor",
        listOf(
            "chips", "chocolate", "snack", "snacks", "tea", "cha",
            "biscuit", "chanachur", "fuchka", "singara",
            "samosa", "paratha", "নাস্তা", "চা", "বিস্কুট"
        ) to "Tea & Snacks",
        listOf(
            "restaurant", "coffee", "lunch", "dinner",
            "biryani", "burger", "pizza", "khichuri",
            "khailam", "kheyechi"
        ) to "Food & Dining",
        listOf("tuition", "টিউশন") to "Tuition",
        listOf(
            "course", "book", "boi", "school", "college",
            "varsity", "university", "admission", "exam",
            "semester", "বই", "স্কুল", "কলেজ"
        ) to "Education",
        listOf(
            "kapor", "clothes", "shirt", "pant", "jama",
            "shari", "saree", "panjabi", "কাপড়"
        ) to "Clothes",
        listOf(
            "watch", "ghori", "phone", "mobile", "laptop",
            "shoes", "juta", "headphone", "earbuds",
            "earphone", "charger", "bag", "sunglass",
            "perfume", "shopping"
        ) to "Shopping",
        listOf(
            "salon", "saloon", "haircut", "chul kata"
        ) to "Personal Care",
        listOf(
            "zakat", "sadaqah", "upohar", "gift", "যাকাত"
        ) to "Gifts & Charity",
        listOf(
            "netflix", "spotify", "subscription", "সাবস্ক্রিপশন"
        ) to "Subscriptions",
        listOf("emi", "kisti", "কিস্তি") to "EMI",
        listOf(
            "loan shodh", "dhar ferot dilam", "ferot dilam",
            "shodh korlam", "porishodh", "ফেরত দিলাম", "পরিশোধ"
        ) to "Loan payment",
        listOf(
            "dhar nilam", "dhar niyechi", "dhar nisi",
            "loan nilam", "loan niyechi", "rin nilam",
            "rin niyechi", "dhar pelam", "dhar ferot pelam",
            "borrowed", "ধার নিয়েছি", "ধার নিলাম"
        ) to "Loan received",
        listOf("loan", "dhar", "ধার", "লোন") to "Debt & Loans",
        listOf("bill", "বিল") to "Bills & Utilities"
    )

    fun parse(
        text: String,
        defaultCurrency: String,
        today: LocalDate = LocalDate.now()
    ): List<ParsedCandidate> {
        val normalized = DecimalText.normalizeDigits(text)
        val lowerAll = normalized.lowercase()
        if (isIgnoredMessage(lowerAll)) return emptyList()
        val lines = normalized.lines().map { it.trim() }
            .filter { it.isNotEmpty() }
        val chunks = if (lines.size <= 1) {
            splitMultiItem(normalized.trim())
        } else {
            lines
        }
        return chunks.mapNotNull {
            parseChunk(it, defaultCurrency, today)
        }.take(20)
    }

    /**
     * One message, several items: "bazar 500, recharge 100,
     * rickshaw vara 60" or "salary 30000 peyechi ar bazar 500".
     * Splits only when every part carries its own amount and a
     * money word, so one SMS with fee/balance figures (which
     * also contains commas) is never torn into fake records.
     */
    private fun splitMultiItem(text: String): List<String> {
        val lower = text.lowercase()
        // Word boundaries: "recharge" contains "charge" but is
        // a real item, not an SMS fee line.
        if (Regex(
                """(?i)\b(?:trxid|txn|balance|fee|charge|otp)\b"""
            ).containsMatchIn(lower) || "ব্যালেন্স" in lower
        ) return listOf(text)
        val parts = text.split(
            Regex(
                "(?i)\\s*(?:,|;|\\+|\\bar\\b|\\bebong\\b|\\band\\b|" +
                    "এবং|আর)\\s*"
            )
        ).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size < 2) return listOf(text)
        val moneyWords = incomeWords + expenseWords +
            categoryHints.flatMap { it.first } +
            listOf("taka", "tk", "টাকা", "hajar", "lakh")
        val allMoney = parts.all { part ->
            val partLower = part.lowercase()
            part.any { it.isDigit() } &&
                moneyWords.any { it in partLower }
        }
        return if (allMoney) parts else listOf(text)
    }

    /**
     * Date named in the text (explicit or relative like
     * gotokal/agamikal/porshu), as epoch millis at UTC
     * midnight, or null when no day is named.
     */
    fun dateMillisIn(
        text: String,
        today: LocalDate = LocalDate.now()
    ): Long? = extractDate(
        DecimalText.normalizeDigits(text), today
    )

    /** OTP, balance-only and promotion messages are never records. */
    fun isIgnoredMessage(lowerText: String): Boolean {
        if ("otp" in lowerText || "verification code" in lowerText ||
            "do not share" in lowerText || "ওটিপি" in lowerText
        ) return true
        val hasTransactionWord = (incomeWords + expenseWords + listOf("transfer"))
            .any { it in lowerText }
        if (!hasTransactionWord &&
            ("balance" in lowerText || "ব্যালেন্স" in lowerText)
        ) return true
        if (!hasTransactionWord &&
            ("offer" in lowerText || "% off" in lowerText ||
                "win " in lowerText || "prize" in lowerText ||
                "অফার" in lowerText)
        ) return true
        return false
    }

    private fun parseChunk(
        raw: String,
        defaultCurrency: String,
        today: LocalDate
    ): ParsedCandidate? {
        val lower = raw.lowercase()
        if (isIgnoredMessage(lower)) return null
        val dateMillis = extractDate(raw, today)
        // Remove things whose digits are not amounts before scanning.
        var scan = phoneRegex.replace(raw, " ")
        scan = trxRegex.replace(scan, " ")
        scan = dateRegex.replace(scan, " ")
        val amountMinor = pickAmount(scan, defaultCurrency) ?: return null
        if (amountMinor <= 0L) return null

        // Verb direction beats income nouns: "salary paid
        // 10000" (paying staff) is an expense and "payment
        // received" is income, although both name salary /
        // payment. When both directions appear, the later verb
        // is the one the amount belongs to. Bare "deposit" /
        // "joma" alone is not income ("goal e joma dilam").
        val strongIncome = listOf(
            "received", "credited", "pelam", "peyechi", "paichi",
            "paisi", "pailam", "peyesi", "peichi", "got paid",
            "earned", "cash in", "cashin", "ashche", "esheche",
            "dhukeche", "dhukse", "dhuklo", "ferot pelam",
            "ferot peyechi", "dhar nilam", "dhar pelam",
            "dhar niyechi", "dhar nisi", "loan niyechi",
            "rin niyechi", "borrowed", "dhar ferot pelam",
            "joma porche", "joma porse", "bikri korechi",
            "bikri korlam", "sell korechi", "loan nilam",
            "rin nilam",
            "jog hoyeche", "amk diyeche", "amake diyeche",
            "amk dilo", "amake dilo", "amk dise", "amake dise",
            "amk pathiyeche", "amake pathiyeche",
            "পেলাম", "পেয়েছি", "এসেছে", "ঢুকেছে",
            "ফেরত পেলাম", "ধার নিলাম"
        )
        val strongExpense = listOf(
            "paid", "kinechi", "kinlam", "kinsi", "kinchi",
            "bought", "buy korechi", "buy korlam",
            "purchase korechi", "order korechi", "pathalam", "pathiyechi", "pathaisi",
            "dilam", "diyechi", "diyesi", "disi", "cash out",
            "cashout", "withdraw", "sent", "send money",
            "ber hoyeche", "ber holo", "kete niyeche",
            "ferot dilam", "dhar dilam", "kisti dilam",
            "shodh korlam", "shodh korechi", "ferot diyechi",
            "dhar porishodh korechi", "porishodh korechi",
            "dhar ferot dilam", "lent",
            "vara diyechi", "bhara diyechi", "rent diyechi",
            "rin dilam", "dhar diyechi", "কিনেছি", "কিনলাম",
            "পাঠালাম",
            "পাঠিয়েছি", "দিলাম", "দিয়েছি", "বের হয়েছে",
            "ফেরত দিলাম", "ধার দিলাম"
        )
        fun lastIndexOfAny(words: List<String>): Int =
            words.maxOf { lower.lastIndexOf(it) }
        val incomeAt = lastIndexOfAny(strongIncome)
        val expenseAt = if ("got paid" in lower &&
            lower.lastIndexOf("paid") ==
            lower.lastIndexOf("got paid") + 4
        ) {
            // The only "paid" is part of "got paid" (income).
            lastIndexOfAny(strongExpense.filter { it != "paid" })
        } else {
            lastIndexOfAny(strongExpense)
        }
        val incomeNoun = listOf(
            "salary", "beton", "bonus", "income", "refund",
            "cashback", "cash back", "allowance",
            "বেতন", "বোনাস", "আয়", "ক্যাশব্যাক"
        ).any { it in lower }
        // Loan direction beats every verb-position guess:
        // borrowing is money in, repaying is money out.
        val loanDirection = LoanDirection.detect(lower)
        val giftDirection = GiftDirection.detect(lower)
        val type = when {
            loanDirection != null -> loanDirection.type
            giftDirection != null -> giftDirection.type
            "transfer" in lower || "স্থানান্তর" in lower -> "TRANSFER"
            incomeAt >= 0 && expenseAt < 0 -> "INCOME"
            expenseAt >= 0 && incomeAt < 0 -> "EXPENSE"
            incomeAt >= 0 && expenseAt >= 0 ->
                if (incomeAt > expenseAt) "INCOME" else "EXPENSE"
            incomeNoun -> "INCOME"
            else -> "EXPENSE"
        }
        // Whole-word match for Latin wallet words: substring
        // matching read "Cashback Tk 15 ... bKash" as the Cash
        // wallet (earliest "cash" inside "cashback"), so the
        // bKash wallet was never preselected. Bangla words
        // match as substrings (suffixes attach: বিকাশে).
        val walletHint = walletHints
            .mapNotNull { (word, hint) ->
                val index = if (word.all { it in 'a'..'z' || it == '-' }) {
                    Regex(
                        "(?<![a-z0-9])" + Regex.escape(word) +
                            "(?![a-z0-9])"
                    ).find(lower)?.range?.first ?: -1
                } else {
                    lower.indexOf(word)
                }
                if (index < 0) return@mapNotNull null
                if (hint == "Cash" &&
                    (lower.startsWith("cash in", index) ||
                        lower.startsWith("cash out", index) ||
                        lower.startsWith("cash back", index))
                ) {
                    return@mapNotNull null
                }
                index to hint
            }
            .minByOrNull { it.first }?.second
        val suggestion = AiDialogueExamples.suggest(lower)
        val categoryHint = loanDirection?.category
            ?: giftDirection?.category
            ?: categoryHintFor(lower, type)
            ?: suggestion?.takeIf { it.type == type }?.category
        return ParsedCandidate(
            type = type,
            amountMinor = amountMinor,
            currency = defaultCurrency,
            merchantOrPayee = extractPayee(raw),
            dateMillis = dateMillis,
            walletHint = walletHint,
            categoryHint = categoryHint,
            note = raw.trim().take(200),
            flowDirection = loanDirection?.flow,
            loanKind = loanDirection?.kind,
            source = "LOCAL"
        )
    }

    /**
     * Category hint with whole-token matching for Latin words,
     * so "cha" does not fire inside "charge" and "bus" does
     * not fire inside "business". Phrases and Bangla words
     * match as substrings (Bangla suffixes attach: বাজারে).
     *
     * The hint is gated by the resolved [type]: an income-only
     * category (Cashback, Refund, Gift...) must never label an
     * expense, nor an expense category an income, just because
     * the word appears. Two deliberate exceptions: paying staff
     * salary is a Salary expense ("salary diyechi kormochari
     * k"), and Interest exists on both sides. But "bonus" only
     * means Salary when it is received: "bonus diyechi staff
     * der 5000 taka" is an expense with no Salary hint.
     */
    private fun categoryHintFor(lower: String, type: String): String? {
        val tokens = Regex("[a-z]+").findAll(lower)
            .map { it.value }.toSet()
        val incomeOnly = setOf(
            "Freelance", "Cashback", "Refund", "Allowance",
            "Rental income", "Business", "Gift", "Loan received"
        )
        val expenseOnly = setOf(
            "Transport", "Groceries", "Mobile recharge", "Internet",
            "Electricity", "Gas", "Water", "Rent", "Medicine",
            "Doctor", "Tea & Snacks", "Food & Dining", "Tuition",
            "Education", "Clothes", "Shopping", "Personal Care",
            "Gifts & Charity", "Subscriptions", "EMI",
            "Bills & Utilities"
        )
        return categoryHints.firstOrNull { (words, category) ->
            val allowed = when (category) {
                // Loan principal is a signed TRANSFER flow, never
                // income/expense, when the direction words reach
                // here without a LoanDirection match.
                "Loan received" -> type != "EXPENSE"
                "Loan payment" -> type != "INCOME"
                in incomeOnly -> type == "INCOME"
                in expenseOnly -> type == "EXPENSE"
                "Debt & Loans" -> type != "INCOME"
                else -> true // Salary, Interest: both sides
            }
            if (!allowed) return@firstOrNull false
            val effectiveWords = if (category == "Salary" &&
                type != "INCOME"
            ) {
                words.filter { it != "bonus" && it != "বোনাস" }
            } else {
                words
            }
            effectiveWords.any { word ->
                if (word.all { it in 'a'..'z' }) {
                    word in tokens
                } else {
                    word in lower
                }
            }
        }?.second
    }

    /** Western or lakh comma grouping, or no commas at all. */
    private fun hasValidGrouping(numberText: String): Boolean {
        val integerPart = numberText.substringBefore('.')
        if (',' !in integerPart) return true
        return Regex("""^\d{1,3}(,\d{3})+$""")
            .matches(integerPart) ||
            Regex("""^\d{1,2}(,\d{2})*,\d{3}$""")
                .matches(integerPart)
    }

    /**
     * Picks the most likely amount: currency markers and transaction
     * verbs score up; balance/fee/charge figures score down, so
     * "sent Tk 500, fee 5, balance 1200" yields 500.
     */
    private fun pickAmount(scan: String, currency: String): Long? {
        val lower = scan.lowercase()
        var best: Pair<Int, Long>? = null
        for (match in amountRegex.findAll(scan)) {
            // A trailing comma is sentence punctuation
            // ("bazar 500, recharge 100"), not grouping.
            val numberText = match.groupValues[1].trimEnd(',')
            if (numberText.isEmpty()) continue
            // "8331090,16259" is two helpline numbers joined by
            // a comma, not a grouped amount: comma grouping
            // must be Western (1,234,567) or lakh (12,34,567).
            if (!hasValidGrouping(numberText)) continue
            val plainDigits = numberText
                .substringBefore('.').replace(",", "")
            // A long bare digit run is a phone / account / ID
            // number (amounts that large carry grouping or a
            // currency marker and still hit the cap below).
            if (plainDigits.length >= 10 &&
                ',' !in numberText && '.' !in numberText
            ) {
                continue
            }
            // Labelled phone/helpline/account digits are not
            // money, however amount-shaped they look.
            val labelBefore = lower.substring(
                maxOf(0, match.range.first - 40), match.range.first
            )
            // Only when nothing but digits/punctuation sits
            // between the label and this figure ("Help:
            // 8331090, 16259"); "account credited Tk 45,000"
            // and "mobile recharge 200" stay amounts.
            val label = nonMoneyLabelRegex.findAll(labelBefore)
                .lastOrNull()
            if (label != null &&
                labelBefore.substring(label.range.last + 1)
                    .all { it.isDigit() || it in " :-#,.tkbdt\u09f3" }
            ) {
                continue
            }
            val parsedMinor =
                DecimalText.parseAmountMinor(numberText, currency)
                    ?: continue
            if (parsedMinor <= 0L) continue
            val afterText = lower.substring(
                match.range.last + 1,
                minOf(lower.length, match.range.last + 16)
            ).trimStart()
            val multiplier =
                AiAmountScale.multiplierAfter(afterText, numberText)
            if (parsedMinor > MAX_AMOUNT_MINOR / multiplier) {
                continue
            }
            val minor = parsedMinor * multiplier
            val before = lower.substring(
                maxOf(0, match.range.first - 24), match.range.first
            )
            val after = lower.substring(
                match.range.last + 1,
                minOf(lower.length, match.range.last + 16)
            )
            val whole = match.value.lowercase()
            var score = 0
            if ("tk" in whole || "bdt" in whole || "৳" in whole ||
                "taka" in whole || "টাকা" in whole
            ) score += 4
            if ((incomeWords + expenseWords + listOf("amount", "total"))
                    .any { it in before }
            ) score += 3
            if ("balance" in before || "ব্যালেন্স" in before) score -= 6
            if ("fee" in before || "charge" in before) score -= 5
            if ("balance" in after) score -= 2
            // Bare 4-digit years are dates, not amounts, unless marked.
            val plain = numberText.replace(",", "")
            if (multiplier > 1L) score += 4
            if (score == 0 && plain.length == 4 &&
                plain.toIntOrNull() in 2000..2100
            ) continue
            if (best == null || score > best.first) best = score to minor
        }
        return best?.second
    }

    /**
     * Explicit date, else a relative day word: gotokal
     * (yesterday), agamikal (tomorrow), porshu (day after
     * tomorrow; "goto porshu" is the day before yesterday),
     * "3 din age" / "2 din por", and Bangla equivalents.
     * Vague spans ("last week") deliberately get no date:
     * inventing an exact day would misfile the record.
     */
    private fun extractDate(raw: String, today: LocalDate): Long? {
        val lower = raw.lowercase()
        fun millis(date: LocalDate): Long =
            date.toEpochDay() * 24L * 60L * 60L * 1000L
        Regex("""([0-9]{1,2})\s*(?:din|দিন)\s*(?:age|আগে)""")
            .find(lower)?.groupValues?.get(1)?.toIntOrNull()
            ?.takeIf { it in 1..60 }
            ?.let { return millis(today.minusDays(it.toLong())) }
        Regex("""([0-9]{1,2})\s*(?:din|দিন)\s*(?:por|pore|পর|পরে)""")
            .find(lower)?.groupValues?.get(1)?.toIntOrNull()
            ?.takeIf { it in 1..60 }
            ?.let { return millis(today.plusDays(it.toLong())) }
        val relative = when {
            listOf(
                "goto porshu", "gotoporshu", "গত পরশু"
            ).any { it in lower } -> -2L
            listOf(
                "gotokal", "goto kal", "গতকাল"
            ).any { it in lower } -> -1L
            listOf(
                "agamikal", "agami kal", "আগামীকাল"
            ).any { it in lower } -> 1L
            listOf(
                "porshu", "porsu", "পরশু"
            ).any { it in lower } -> 2L
            listOf(
                "ajke", "ajker", "আজকে", "আজকের"
            ).any { it in lower } -> 0L
            else -> null
        }
        if (relative != null) return millis(today.plusDays(relative))
        val match = dateRegex.find(raw) ?: return null
        val groups = match.groupValues
        val date = runCatching {
            if (groups[1].isNotEmpty()) {
                LocalDate.of(groups[1].toInt(), groups[2].toInt(), groups[3].toInt())
            } else {
                var year = groups[6].toInt()
                if (year < 100) year += 2000
                // Bangladeshi convention is day/month/year.
                LocalDate.of(year, groups[5].toInt(), groups[4].toInt())
            }
        }.getOrNull() ?: return null
        if (date.year !in 2000..2100) return null
        return date.toEpochDay() * 24L * 60L * 60L * 1000L
    }

    private fun extractPayee(raw: String): String? {
        val patterns = listOf(
            Regex("""(?i)\b(?:to|from)\s+([A-Za-z][A-Za-z .]{1,30})"""),
            Regex("""(?i)\bmerchant[:\s]+([A-Za-z][A-Za-z .]{1,30})""")
        )
        for (pattern in patterns) {
            val name = pattern.find(raw)?.groupValues?.get(1)?.trim()
                ?.trimEnd('.', ',')
            if (!name.isNullOrBlank() &&
                name.lowercase() !in setOf("bkash", "nagad", "rocket", "upay", "bank")
            ) return name.take(60)
        }
        return null
    }
}

/**
 * Aggregates-only advisor context (kit 5.16). Category names are the
 * app's category labels; there are no notes, contact names, wallet
 * names or goal names anywhere in this type, by construction.
 */
data class AdvisorContext(
    val currency: String,
    val cycleIncomeMinor: Long,
    val cycleExpenseMinor: Long,
    val budgetLimitMinor: Long?,
    val budgetUsedMinor: Long,
    val daysLeft: Int,
    val daysTotal: Int,
    val topCategories: List<Pair<String, Long>>,
    val dailyAllowanceMinor: Long?,
    val last7IncomeMinor: Long,
    val last7ExpenseMinor: Long,
    val goalsCount: Int,
    val goalsSavedMinor: Long,
    val goalsTargetMinor: Long,
    val oweOutstandingMinor: Long,
    val lentOutstandingMinor: Long,
    val cardDueMinor: Long,
    val monthlyDebtPaymentMinor: Long,
    val forecastExpenseMinor: Long,
    val forecastEndBalanceMinor: Long,
    val healthScore: Int,
    val weekendCapMinor: Long?,
    // Optional aggregates for spike/recurring insights. They
    // default to "not provided" so existing callers compile
    // unchanged; insights use them only when present.
    val prevCycleIncomeMinor: Long = 0L,
    val prevCycleExpenseMinor: Long = 0L,
    val prevTopCategories: List<Pair<String, Long>> = emptyList(),
    val weekendExpenseMinor: Long = 0L,
    val recurringExpenseMinor: Long = 0L,
    val subscriptionExpenseMinor: Long = 0L,
    // False when no wallet / no income-or-expense record this
    // cycle: healthScore is then only default points and must
    // not be quoted as a real score.
    val hasHealthData: Boolean = true,
    // Cycle income by category label, so an answer quoting the
    // income total can name its source (e.g. Salary). Blank
    // label = income record with no category.
    val cycleIncomeSources: List<Pair<String, Long>> = emptyList(),
    // Full expense category breakdown per period key (today,
    // yesterday, last_7_days, cycle, prev_cycle): every category
    // label + total, largest first, blank label = no category.
    // Category labels only - item notes never leave the device.
    val expenseBreakdowns: Map<String, List<Pair<String, Long>>> =
        emptyMap(),
    // Detailed aggregates for every money topic (labels/types
    // only, never wallet/goal/contact names or notes).
    val incomeSourcesByPeriod:
        Map<String, List<Pair<String, Long>>> = emptyMap(),
    val walletTypeBalances: List<Pair<String, Long>> =
        emptyList(),
    val totalBalanceMinor: Long = 0L,
    val budgetDetails: List<String> = emptyList(),
    val goalDetails: List<String> = emptyList(),
    val billDueCount: Int = 0,
    val billDueMinor: Long = 0L,
    val nextBillInDays: Int? = null,
    val dpsCount: Int = 0,
    val dpsMonthlyMinor: Long = 0L,
    val emiRemainingMinor: Long = 0L,
    val emiMonthlyMinor: Long = 0L
) {
    val savingsRatePercent: Double
        get() = if (cycleIncomeMinor > 0) {
            (cycleIncomeMinor - cycleExpenseMinor).toDouble() *
                100.0 / cycleIncomeMinor.toDouble()
        } else 0.0

    /**
     * Conservative amount that could move to savings/a goal
     * now: the smaller of this cycle's surplus and the
     * forecast end balance, minus card due still to pay.
     * Never negative; 0 means "not yet".
     */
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

    /**
     * The exact text block sent to the model. Aggregates only.
     * With a [topic]/[period] (one chat question) only that
     * period's breakdowns and that topic's detail lines go:
     * sending all five periods' breakdowns plus every detail
     * group on every question cost prompt tokens - and answer
     * time - without changing the answer. Core totals always
     * stay, and no topic (report/tests) keeps the full block.
     */
    fun toPromptBlock(
        topic: String? = null,
        period: String? = null
    ): String {
        val periodKey = when (period?.uppercase()) {
            "TODAY" -> "today"
            "YESTERDAY" -> "yesterday"
            "WEEK" -> "last_7_days"
            "PREV_CYCLE" -> "prev_cycle"
            "CYCLE" -> "cycle"
            else -> null
        }
        val broad = topic == null || topic in setOf(
            "UNKNOWN", "INSIGHT", "HELP"
        )
        fun detailWanted(vararg topics: String): Boolean =
            broad || topic in topics
        fun money(minor: Long): String =
            DecimalText.minorToDecimal(minor, currency)
        val lines = mutableListOf<String>()
        lines += "currency=$currency"
        lines += "cycle_income=${money(cycleIncomeMinor)}"
        if (periodKey == null && cycleIncomeSources.isNotEmpty()) {
            lines += "cycle_income_sources=" +
                cycleIncomeSources.joinToString(", ") {
                    "${it.first.ifBlank { "no_category" }}:" +
                        money(it.second)
                }
        }
        lines += "cycle_expense=${money(cycleExpenseMinor)}"
        for ((key, breakdown) in expenseBreakdowns) {
            if (periodKey != null && key != periodKey) continue
            if (breakdown.isNotEmpty()) {
                lines += "expense_breakdown_$key=" +
                    breakdown.joinToString(", ") {
                        "${it.first.ifBlank { "no_category" }}:" +
                            money(it.second)
                    }
            }
        }
        for ((key, sources) in incomeSourcesByPeriod) {
            if (periodKey != null && key != periodKey) continue
            if (sources.isNotEmpty()) {
                lines += "income_sources_$key=" +
                    sources.joinToString(", ") {
                        "${it.first.ifBlank { "no_category" }}:" +
                            money(it.second)
                    }
            }
        }
        lines += "total_balance=${money(totalBalanceMinor)}"
        if (walletTypeBalances.isNotEmpty()) {
            lines += "wallet_type_balances=" +
                walletTypeBalances.joinToString(", ") {
                    "${it.first}:${money(it.second)}"
                }
        }
        if (detailWanted("BUDGET", "SAVINGS")) {
            budgetDetails.forEachIndexed { index, detail ->
                lines += "budget_detail_${index + 1}=$detail"
            }
        }
        if (detailWanted("GOALS", "SAVINGS")) {
            goalDetails.forEachIndexed { index, detail ->
                lines += "goal_detail_${index + 1}=$detail"
            }
        }
        lines += "bills_due_count=$billDueCount"
        lines += "bills_due_total=${money(billDueMinor)}"
        nextBillInDays?.let {
            lines += "next_bill_in_days=$it"
        }
        lines += "dps_count=$dpsCount"
        lines += "dps_monthly_total=${money(dpsMonthlyMinor)}"
        lines += "emi_remaining=${money(emiRemainingMinor)}"
        lines += "emi_monthly_total=${money(emiMonthlyMinor)}"
        lines += "savings_rate_percent=" +
            String.format(java.util.Locale.US, "%.1f", savingsRatePercent)
        if (budgetLimitMinor != null) {
            lines += "budget_limit=${money(budgetLimitMinor)}"
            lines += "budget_used=${money(budgetUsedMinor)}"
        } else {
            lines += "budget_limit=none"
        }
        lines += "days_left=$daysLeft"
        lines += "days_total=$daysTotal"
        dailyAllowanceMinor?.let { lines += "daily_allowance=${money(it)}" }
        if (topCategories.isNotEmpty()) {
            lines += "top_categories=" + topCategories.joinToString(", ") {
                "${it.first}:${money(it.second)}"
            }
        }
        lines += "last_7_days_income=${money(last7IncomeMinor)}"
        lines += "last_7_days_expense=${money(last7ExpenseMinor)}"
        lines += "goals_count=$goalsCount"
        lines += "goals_saved=${money(goalsSavedMinor)}"
        lines += "goals_target=${money(goalsTargetMinor)}"
        lines += "debts_owe=${money(oweOutstandingMinor)}"
        lines += "debts_lent=${money(lentOutstandingMinor)}"
        lines += "card_due=${money(cardDueMinor)}"
        lines += "monthly_debt_payment=${money(monthlyDebtPaymentMinor)}"
        lines += "forecast_expense=${money(forecastExpenseMinor)}"
        lines += "forecast_end_balance=${money(forecastEndBalanceMinor)}"
        lines += if (hasHealthData) {
            "health_score=$healthScore"
        } else {
            "health_score=none_not_enough_data"
        }
        weekendCapMinor?.let { lines += "weekend_cap_suggestion=${money(it)}" }
        if (topCategories.isNotEmpty() && cycleExpenseMinor > 0) {
            lines += "top_category_share_percent=" +
                String.format(
                    java.util.Locale.US, "%.1f",
                    topCategorySharePercent
                )
        }
        if (safeToSaveMinor > 0) {
            lines += "safe_to_save_suggestion=${money(safeToSaveMinor)}"
        }
        if (prevCycleExpenseMinor > 0 || prevCycleIncomeMinor > 0) {
            lines += "prev_cycle_income=${money(prevCycleIncomeMinor)}"
            lines += "prev_cycle_expense=${money(prevCycleExpenseMinor)}"
        }
        if (prevTopCategories.isNotEmpty()) {
            lines += "prev_top_categories=" +
                prevTopCategories.joinToString(", ") {
                    "${it.first}:${money(it.second)}"
                }
        }
        if (weekendExpenseMinor > 0) {
            lines += "weekend_expense=${money(weekendExpenseMinor)}"
        }
        if (recurringExpenseMinor > 0) {
            lines += "recurring_expense=${money(recurringExpenseMinor)}"
        }
        if (subscriptionExpenseMinor > 0) {
            lines += "subscription_expense=" +
                money(subscriptionExpenseMinor)
        }
        return lines.joinToString("\n")
    }
}

/**
 * On-device insights used when there is no API key or no consent.
 * Clearly labeled as on-device in the UI; numbers come only from
 * [AdvisorContext] aggregates.
 */
object LocalInsights {

    /** 0 = English, 1 = Bangla, 2 = Banglish. */
    private fun langOf(question: String, bangla: Boolean): Int {
        if (bangla || question.any { it in '\u0980'..'\u09FF' }) {
            return 1
        }
        val q = question.lowercase()
        val banglishMarkers = listOf(
            "kivabe", "korbo", "kothay", "beshi", "khoroch",
            "kharcha", "suggestion dao", "poramorsho", "komabo",
            "koro", "dao", "amar", "taka", "mash", "ajke"
        )
        return if (banglishMarkers.any { it in q }) 2 else 0
    }

    private fun pickLang(
        lang: Int,
        en: String,
        bn: String,
        banglish: String
    ): String = when (lang) {
        1 -> bn
        2 -> banglish
        else -> en
    }

    /**
     * Concrete suggestion lines from aggregates only: category
     * spike vs the previous cycle (when provided), top-category
     * share with a 10%-trim figure, safe-to-save amount,
     * weekend concentration, recurring/subscription load and
     * last-7-days pace vs the daily allowance. At most three,
     * most useful first; empty when there is nothing to say.
     */
    fun suggestionLines(
        context: AdvisorContext,
        lang: Int
    ): List<String> {
        val money = { minor: Long ->
            DecimalText.minorToDecimal(minor, context.currency) +
                " " + context.currency
        }
        fun pct(value: Double): String =
            String.format(java.util.Locale.US, "%.1f%%", value)
        val lines = mutableListOf<String>()
        val top = context.topCategories.firstOrNull()

        // Category spike vs previous cycle.
        val prevByName = context.prevTopCategories.toMap()
        val spike = context.topCategories
            .mapNotNull { (name, amount) ->
                val prev = prevByName[name] ?: return@mapNotNull null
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
            lines += pickLang(
                lang,
                "${spike.first} jumped to ${money(spike.second)} " +
                    "from ${money(prev)} last cycle " +
                    "(+${pct(spike.third)}); that is the first " +
                    "place to look.",
                "${spike.first} খাতে খরচ আগের cycle-এর " +
                    "${money(prev)} থেকে বেড়ে " +
                    "${money(spike.second)} হয়েছে " +
                    "(+${pct(spike.third)}); আগে এখানেই দেখুন।",
                "${spike.first} khate khoroch ager cycle er " +
                    "${money(prev)} theke bere " +
                    "${money(spike.second)} hoyeche " +
                    "(+${pct(spike.third)}); age ekhanei dekho."
            )
        } else if (context.prevCycleExpenseMinor > 0 &&
            context.cycleExpenseMinor >
            context.prevCycleExpenseMinor &&
            context.daysLeft > 0
        ) {
            lines += pickLang(
                lang,
                "This cycle already passed last cycle's whole " +
                    "spending (${money(context.prevCycleExpenseMinor)}) " +
                    "with ${context.daysLeft} days left.",
                "এই cycle-এর খরচ ইতিমধ্যে আগের cycle-এর মোট " +
                    "(${money(context.prevCycleExpenseMinor)}) ছাড়িয়েছে, " +
                    "বাকি ${context.daysLeft} দিন।",
                "Ei cycle er khoroch itimodhye ager cycle er mot " +
                    "(${money(context.prevCycleExpenseMinor)}) " +
                    "chariyeche, baki ${context.daysLeft} din."
            )
        }

        // Top category share + what a 10% trim frees.
        if (top != null && context.cycleExpenseMinor > 0 &&
            context.topCategorySharePercent >= 25.0
        ) {
            val trim = top.second / 10
            lines += pickLang(
                lang,
                "${top.first} is ${pct(context.topCategorySharePercent)} " +
                    "of spending (${money(top.second)}); trimming " +
                    "it by 10% frees about ${money(trim)}.",
                "${top.first} খরচের " +
                    "${pct(context.topCategorySharePercent)} " +
                    "(${money(top.second)}); ১০% কমালে প্রায় " +
                    "${money(trim)} বাঁচবে।",
                "${top.first} khorocher " +
                    "${pct(context.topCategorySharePercent)} " +
                    "(${money(top.second)}); 10% komale pray " +
                    "${money(trim)} bachbe."
            )
        }

        // Safe to save now, or the daily cap that protects it.
        if (context.safeToSaveMinor > 0) {
            lines += pickLang(
                lang,
                "You could safely move ${money(context.safeToSaveMinor)} " +
                    "to savings or a goal now and still cover the " +
                    "forecast and card due.",
                "এখন ${money(context.safeToSaveMinor)} সঞ্চয় বা " +
                    "goal-এ রাখলেও forecast ও card due সামলানো যাবে।",
                "Ekhon ${money(context.safeToSaveMinor)} sanchoy ba " +
                    "goal e rakhleo forecast ar card due samlano jabe."
            )
        } else {
            context.dailyAllowanceMinor?.let { daily ->
                lines += pickLang(
                    lang,
                    "Nothing is safely spare yet; staying within " +
                        "${money(daily)} a day for the remaining " +
                        "${context.daysLeft} days is what creates " +
                        "the surplus.",
                    "এখনো নিরাপদে বাড়তি কিছু নেই; বাকি " +
                        "${context.daysLeft} দিন প্রতিদিন " +
                        "${money(daily)} এর মধ্যে থাকলেই বাড়তি তৈরি হবে।",
                    "Ekhono nirapode barti kichu nai; baki " +
                        "${context.daysLeft} din protidin " +
                        "${money(daily)} er moddhe thaklei barti " +
                        "toiri hobe."
                )
            }
        }

        // Weekend concentration.
        val weekend = context.weekendExpenseMinor
        if (weekend > 0 && context.cycleExpenseMinor > 0) {
            val share = weekend.toDouble() * 100.0 /
                context.cycleExpenseMinor
            if (share >= 30.0) {
                lines += pickLang(
                    lang,
                    "Weekends take ${pct(share)} of spending " +
                        "(${money(weekend)}); a weekend cap is " +
                        "the easiest single cut.",
                    "ছুটির দিনে খরচ মোটের ${pct(share)} " +
                        "(${money(weekend)}); weekend cap রাখলেই " +
                        "সবচেয়ে সহজে কমবে।",
                    "Chhutir dine khoroch moter ${pct(share)} " +
                        "(${money(weekend)}); weekend cap rakhlei " +
                        "sobcheye shohoje kombe."
                )
            }
        } else {
            context.weekendCapMinor?.let { cap ->
                lines += pickLang(
                    lang,
                    "A weekend cap of ${money(cap)} would help.",
                    "ছুটির দিনে ${money(cap)} cap রাখলে সাশ্রয় বাড়বে।",
                    "Chhutir dine ${money(cap)} cap rakhle " +
                        "sashroy barbe."
                )
            }
        }

        // Recurring / subscription load.
        val recurring = context.recurringExpenseMinor +
            context.subscriptionExpenseMinor
        if (recurring > 0 && context.cycleIncomeMinor > 0) {
            val share = recurring.toDouble() * 100.0 /
                context.cycleIncomeMinor
            if (share >= 10.0) {
                lines += pickLang(
                    lang,
                    "Recurring and subscription spending is " +
                        "${money(recurring)} (${pct(share)} of " +
                        "income); cancelling one unused item is " +
                        "a permanent saving.",
                    "Recurring ও subscription খরচ " +
                        "${money(recurring)} (আয়ের ${pct(share)}); " +
                        "ব্যবহার না করা একটি বন্ধ করলেই স্থায়ী সাশ্রয়।",
                    "Recurring ar subscription khoroch " +
                        "${money(recurring)} (ayer ${pct(share)}); " +
                        "bebohar na kora ekta bondho korlei " +
                        "sthayi sashroy."
                )
            }
        }

        // Last-7-days pace vs allowance.
        val daily = context.dailyAllowanceMinor
        if (daily != null && daily > 0 &&
            context.last7ExpenseMinor > daily * 7 * 6 / 5
        ) {
            lines += pickLang(
                lang,
                "The last 7 days ran hot: " +
                    "${money(context.last7ExpenseMinor)} against a " +
                    "${money(daily * 7)} allowance pace.",
                "গত ৭ দিন খরচ বেশি হয়েছে: " +
                    "${money(context.last7ExpenseMinor)}, যেখানে " +
                    "ভাতা অনুযায়ী ${money(daily * 7)} হওয়ার কথা।",
                "Goto 7 din khoroch beshi hoyeche: " +
                    "${money(context.last7ExpenseMinor)}, jekhane " +
                    "bhata onujayi ${money(daily * 7)} howar kotha."
            )
        }
        return lines.take(3)
    }

    fun advisorAnswer(context: AdvisorContext, question: String, bangla: Boolean): String {
        val q = question.lowercase()
        val money = { minor: Long ->
            DecimalText.minorToDecimal(minor, context.currency) +
                " " + context.currency
        }
        val top = context.topCategories.firstOrNull()
        val lang = langOf(question, bangla)
        val wantsSuggestion = listOf(
            "suggestion", "kivabe save", "save korbo",
            "kivabe sanchoy", "sanchoy korbo", "kothay beshi",
            "kothay khoroch", "poramorsho", "tips", "advice",
            "komabo", "how can i save", "save more",
            "পরামর্শ", "কীভাবে সঞ্চয়", "কিভাবে সঞ্চয়",
            "কোথায় বেশি", "সাজেশন"
        ).any { it in q }
        if (wantsSuggestion) {
            val lines = suggestionLines(context, lang)
            if (lines.isNotEmpty()) {
                val rate = String.format(
                    java.util.Locale.US, "%.1f%%",
                    context.savingsRatePercent
                )
                val intro = if (context.cycleIncomeMinor > 0) {
                    pickLang(
                        lang,
                        "Your savings rate is $rate. " +
                            "Here is what your numbers say: ",
                        "সঞ্চয়ের হার $rate। আপনার হিসাব যা বলছে: ",
                        "Sanchoyer har $rate. " +
                            "Tomar hisab ja bolche: "
                    )
                } else {
                    pickLang(
                        lang,
                        "Here is what your numbers say: ",
                        "আপনার হিসাব যা বলছে: ",
                        "Tomar hisab ja bolche: "
                    )
                }
                return intro + lines.joinToString(" ")
            }
        }
        return when {
            "overspend" in q || "beshi khoroch" in q || "বেশি খরচ" in q -> {
                if (bangla) {
                    buildString {
                        append("এই cycle-এ আয় ${money(context.cycleIncomeMinor)}, ")
                        append("খরচ ${money(context.cycleExpenseMinor)}। ")
                        if (top != null) {
                            append("সবচেয়ে বেশি খরচ ${top.first} খাতে: ${money(top.second)}। ")
                        }
                        context.dailyAllowanceMinor?.let {
                            append("বাকি ${context.daysLeft} দিনের জন্য প্রতিদিন ${money(it)} এর মধ্যে থাকলে budget ঠিক থাকবে।")
                        }
                    }
                } else {
                    buildString {
                        append("This cycle you earned ${money(context.cycleIncomeMinor)} ")
                        append("and spent ${money(context.cycleExpenseMinor)}. ")
                        if (top != null) {
                            append("Your biggest category is ${top.first} at ${money(top.second)}. ")
                        }
                        context.dailyAllowanceMinor?.let {
                            append(
                                "Keeping to ${money(it)} a day for the " +
                                    "remaining ${context.daysLeft} days holds the budget."
                            )
                        }
                    }
                }
            }
            "plan" in q || "week" in q || "সপ্তাহ" in q -> {
                if (bangla) {
                    buildString {
                        append("আগামী সপ্তাহের পরিকল্পনা: ")
                        context.dailyAllowanceMinor?.let {
                            append("প্রতিদিন সর্বোচ্চ ${money(it)} খরচের লক্ষ্য রাখুন। ")
                        }
                        append("গত ৭ দিনে খরচ ${money(context.last7ExpenseMinor)}। ")
                        context.weekendCapMinor?.let {
                            append("সাপ্তাহিক ছুটির দিনে ${money(it)} cap রাখলে সাশ্রয় বাড়বে।")
                        }
                    }
                } else {
                    buildString {
                        append("Plan for next week: ")
                        context.dailyAllowanceMinor?.let {
                            append("aim to spend at most ${money(it)} a day. ")
                        }
                        append("You spent ${money(context.last7ExpenseMinor)} in the last 7 days. ")
                        context.weekendCapMinor?.let {
                            append("A weekend cap of ${money(it)} would help.")
                        }
                    }
                }
            }
            else -> {
                if (bangla) {
                    buildString {
                        append("সঞ্চয়ের হার ")
                        append(
                            String.format(
                                java.util.Locale.US, "%.1f%%",
                                context.savingsRatePercent
                            )
                        )
                        append("। ")
                        if (top != null) {
                            append("${top.first} খাতে খরচ কমালে সবচেয়ে বেশি সাশ্রয় হবে (${money(top.second)})। ")
                        }
                        append("Cycle শেষে আনুমানিক balance ${money(context.forecastEndBalanceMinor)}।")
                    }
                } else {
                    buildString {
                        append("Your savings rate is ")
                        append(
                            String.format(
                                java.util.Locale.US, "%.1f%%",
                                context.savingsRatePercent
                            )
                        )
                        append(". ")
                        if (top != null) {
                            append(
                                "Trimming ${top.first} (${money(top.second)}) " +
                                    "saves the most. "
                            )
                        }
                        append(
                            "Projected cycle-end balance is " +
                                "${money(context.forecastEndBalanceMinor)}."
                        )
                    }
                }
            }
        }
    }

    /** Six kit report sections, generated on-device from aggregates. */
    fun reportSections(
        context: AdvisorContext,
        bangla: Boolean
    ): List<Pair<String, String>> {
        val money = { minor: Long ->
            DecimalText.minorToDecimal(minor, context.currency) +
                " " + context.currency
        }
        val top = context.topCategories.firstOrNull()
        val titles = if (bangla) {
            listOf(
                "আর্থিক অবস্থা", "Budget ভাতা", "Cash flow",
                "Category highlight", "খরচের insight", "সাশ্রয়ের কৌশল"
            )
        } else {
            listOf(
                "Financial Status", "Budget Allowance", "Cash Flow",
                "Category Highlights", "Spending Insights",
                "Smart Saving Strategies"
            )
        }
        val bodies = if (bangla) {
            listOf(
                (if (context.hasHealthData) {
                    "Health score ${context.healthScore}/100। "
                } else {
                    "Health score এখনো হিসাব করা যায়নি — " +
                        "wallet ও এই cycle-এর record লাগবে। "
                }) + "Cycle-এ আয় " +
                    "${money(context.cycleIncomeMinor)}, খরচ " +
                    "${money(context.cycleExpenseMinor)}।",
                if (context.budgetLimitMinor != null) {
                    "Budget ${money(context.budgetLimitMinor)}, ব্যবহৃত " +
                        "${money(context.budgetUsedMinor)}, বাকি " +
                        "${context.daysLeft} দিন" +
                        (context.dailyAllowanceMinor?.let {
                            ", প্রতিদিন ${money(it)}"
                        } ?: "") + "।"
                } else {
                    "এই cycle-এ কোনো overall budget set করা নেই।"
                },
                "গত ৭ দিনে আয় ${money(context.last7IncomeMinor)}, খরচ " +
                    "${money(context.last7ExpenseMinor)}। Cycle শেষে " +
                    "আনুমানিক balance ${money(context.forecastEndBalanceMinor)}।",
                if (top != null) {
                    "সবচেয়ে বড় খাত ${top.first}: ${money(top.second)}।"
                } else {
                    "এই cycle-এ এখনো কোনো খরচ নেই।"
                },
                "সঞ্চয়ের হার " + String.format(
                    java.util.Locale.US, "%.1f%%", context.savingsRatePercent
                ) + "। ঋণ বাকি ${money(context.oweOutstandingMinor)}, " +
                    "card due ${money(context.cardDueMinor)}।" +
                    suggestionLines(context, 1).firstOrNull()
                        ?.let { " $it" }.orEmpty(),
                buildString {
                    suggestionLines(context, 1).drop(1)
                        .forEach { append("$it ") }
                    context.dailyAllowanceMinor?.let {
                        append("প্রতিদিন ${money(it)} এর মধ্যে থাকুন। ")
                    }
                    context.weekendCapMinor?.let {
                        append("ছুটির দিনে ${money(it)} cap রাখুন। ")
                    }
                    if (context.goalsCount > 0) {
                        append(
                            "Goal-এ জমা ${money(context.goalsSavedMinor)} / " +
                                "${money(context.goalsTargetMinor)}।"
                        )
                    }
                }.ifBlank { "নিয়মিত record রাখলেই insight আরও সঠিক হবে।" }
            )
        } else {
            listOf(
                (if (context.hasHealthData) {
                    "Health score ${context.healthScore}/100. "
                } else {
                    "Health score is not available yet - it needs " +
                        "a wallet and records this cycle. "
                }) + "This cycle: " +
                    "income ${money(context.cycleIncomeMinor)}, expense " +
                    "${money(context.cycleExpenseMinor)}.",
                if (context.budgetLimitMinor != null) {
                    "Budget ${money(context.budgetLimitMinor)}, used " +
                        "${money(context.budgetUsedMinor)}, " +
                        "${context.daysLeft} days left" +
                        (context.dailyAllowanceMinor?.let {
                            ", ${money(it)} a day"
                        } ?: "") + "."
                } else {
                    "No overall budget is set for this cycle."
                },
                "Last 7 days: income ${money(context.last7IncomeMinor)}, " +
                    "expense ${money(context.last7ExpenseMinor)}. " +
                    "Projected cycle-end balance " +
                    "${money(context.forecastEndBalanceMinor)}.",
                if (top != null) {
                    "Biggest category is ${top.first} at ${money(top.second)}."
                } else {
                    "No expenses recorded this cycle yet."
                },
                "Savings rate " + String.format(
                    java.util.Locale.US, "%.1f%%", context.savingsRatePercent
                ) + ". You owe ${money(context.oweOutstandingMinor)}, " +
                    "card due ${money(context.cardDueMinor)}." +
                    suggestionLines(context, 0).firstOrNull()
                        ?.let { " $it" }.orEmpty(),
                buildString {
                    suggestionLines(context, 0).drop(1)
                        .forEach { append("$it ") }
                    context.dailyAllowanceMinor?.let {
                        append("Stay within ${money(it)} a day. ")
                    }
                    context.weekendCapMinor?.let {
                        append("Try a weekend cap of ${money(it)}. ")
                    }
                    if (context.goalsCount > 0) {
                        append(
                            "Goals saved ${money(context.goalsSavedMinor)} " +
                                "of ${money(context.goalsTargetMinor)}."
                        )
                    }
                }.ifBlank {
                    "Keep recording regularly and these insights get sharper."
                }
            )
        }
        return titles.zip(bodies)
    }
}
