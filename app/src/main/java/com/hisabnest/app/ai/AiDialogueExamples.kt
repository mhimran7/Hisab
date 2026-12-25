package com.hisabnest.app.ai

import com.hisabnest.app.domain.DecimalText

/**
 * Built-in dialogue training examples for the on-device AI.
 *
 * This is the app's own training set: realistic Banglish /
 * Bangla / English money dialogues with the record each one
 * means. It is used three ways, all on-device first:
 *  1. [suggest] - nearest-example pattern matching fills a
 *     category (and, when no verb decided it, the type) the
 *     keyword rules did not know, e.g. "helmet kinechi" ->
 *     Shopping from the helmet example.
 *  2. [promptBlock] - the few examples closest to the typed
 *     statement ride along as few-shot dialogue patterns
 *     when the online AI interprets a statement, so it
 *     reads Banglish direction the same way (gift received
 *     is income, loan principal is a signed flow, a type
 *     correction flips the type).
 *  3. Unit tests classify EVERY example and sequence, so a
 *     parser change that breaks a trained pattern fails CI
 *     instead of reaching the phone.
 *
 * Examples are patterns, never user data: no real names
 * beyond common first names, no account numbers, and the
 * amounts are illustrative only - a suggestion never
 * supplies an amount, wallet or date.
 */
object AiDialogueExamples {

    data class Example(
        val text: String,
        val type: String,
        val category: String?,
        val amountMinor: Long,
        val walletHint: String? = null
    )

    /** A multi-turn dialogue; the last turn's record. */
    data class Sequence(
        val turns: List<String>,
        val type: String,
        val category: String?,
        val amountMinor: Long,
        val walletHint: String? = null
    )

    data class Suggestion(val type: String, val category: String)

    val singles: List<Example> = listOf(
        Example("salary peyechi 40000 tk bkash a", "INCOME", "Salary", 4_000_000L, "bKash"),
        Example("beton pelam 35000 taka bank e", "INCOME", "Salary", 3_500_000L, "Bank"),
        Example("ajk beton dhukeche 42000 tk", "INCOME", "Salary", 4_200_000L),
        Example("salary ashche 38k nagad e", "INCOME", "Salary", 3_800_000L, "Nagad"),
        Example("bonus peyechi 5000 tk", "INCOME", "Salary", 500_000L),
        Example("eid bonus pelam 10000 taka", "INCOME", "Salary", 1_000_000L),
        Example("allowance peyechi 3000 tk", "INCOME", "Allowance", 300_000L),
        Example("baba allowance diyeche amk 2000 tk", "INCOME", "Allowance", 200_000L),
        Example("freelance payment peyechi 15000 tk", "INCOME", "Freelance", 1_500_000L),
        Example("freelancing theke pelam 8000 taka", "INCOME", "Freelance", 800_000L),
        Example("dokan bikri korechi 12000 tk", "INCOME", "Business", 1_200_000L),
        Example("business theke income holo 20000 tk", "INCOME", "Business", 2_000_000L),
        Example("gift peyechi 2500 tk", "INCOME", "Gift", 250_000L),
        Example("ekjon amk 2500 tk gift koreche", "INCOME", "Gift", 250_000L),
        Example("amake upohar diyeche 1000 taka", "INCOME", "Gift", 100_000L),
        Example("upohar pelam 500 tk", "INCOME", "Gift", 50_000L),
        Example("received a gift of 3000 taka", "INCOME", "Gift", 300_000L),
        Example("refund peyechi 750 tk bkash e", "INCOME", "Refund", 75_000L, "bKash"),
        Example("ferot pelam 1200 taka", "INCOME", "Refund", 120_000L),
        Example("cashback peyechi 15 tk bkash e", "INCOME", "Cashback", 1_500L, "bKash"),
        Example("cash back ashche 50 taka", "INCOME", "Cashback", 5_000L),
        Example("basha vara peyechi 15000 tk", "INCOME", "Rental income", 1_500_000L),
        Example("rent received 18000 taka bank e", "INCOME", "Rental income", 1_800_000L, "Bank"),
        Example("bank interest peyechi 900 tk", "INCOME", "Interest", 90_000L),
        Example("sud pelam 450 taka", "INCOME", "Interest", 45_000L),
        Example("ekjon amk 5000 tk diyeche", "INCOME", null, 500_000L),
        Example("amake 2000 taka pathiyeche bkash e", "INCOME", null, 200_000L, "bKash"),
        Example("taka dhukeche 6000 bkash e", "INCOME", null, 600_000L, "bKash"),
        Example("payment peyechi 9500 tk", "INCOME", null, 950_000L),
        Example("বেতন পেয়েছি ৪০০০০ টাকা", "INCOME", "Salary", 4_000_000L),
        Example("উপহার পেয়েছি ১০০০ টাকা", "INCOME", "Gift", 100_000L),
        Example("bazar korechi 1500 tk", "EXPENSE", "Groceries", 150_000L),
        Example("chal kinlam 800 taka", "EXPENSE", "Groceries", 80_000L),
        Example("mach kinechi 650 tk", "EXPENSE", "Groceries", 65_000L),
        Example("dim dudh kinlam 320 taka", "EXPENSE", "Groceries", 32_000L),
        Example("sobji bazar 450 tk", "EXPENSE", "Groceries", 45_000L),
        Example("biryani khailam 350 tk", "EXPENSE", "Food & Dining", 35_000L),
        Example("restaurant e lunch korechi 900 taka", "EXPENSE", "Food & Dining", 90_000L),
        Example("coffee kinechi 250 tk", "EXPENSE", "Food & Dining", 25_000L),
        Example("cha kinechi 50 tk", "EXPENSE", "Tea & Snacks", 5_000L),
        Example("chips chocolate kinlam 160 taka", "EXPENSE", "Tea & Snacks", 16_000L),
        Example("singara samosa khailam 120 tk", "EXPENSE", "Tea & Snacks", 12_000L),
        Example("বাজার করেছি ১৫০০ টাকা", "EXPENSE", "Groceries", 150_000L),
        Example("rickshaw vara dilam 60 tk", "EXPENSE", "Transport", 6_000L),
        Example("bus vara 40 taka", "EXPENSE", "Transport", 4_000L),
        Example("uber e gelam vara 280 tk", "EXPENSE", "Transport", 28_000L),
        Example("petrol kinlam 1000 taka", "EXPENSE", "Transport", 100_000L),
        Example("train ticket kinlam 450 tk", "EXPENSE", "Transport", 45_000L),
        Example("cng vara diyechi 150 taka", "EXPENSE", "Transport", 15_000L),
        Example("internet bill dilam 1200 tk", "EXPENSE", "Internet", 120_000L),
        Example("wifi bill diyechi 1000 taka", "EXPENSE", "Internet", 100_000L),
        Example("electricity bill dilam 1850 tk", "EXPENSE", "Electricity", 185_000L),
        Example("desco bill payment korechi 2100 taka", "EXPENSE", "Electricity", 210_000L),
        Example("gas bill dilam 1080 tk", "EXPENSE", "Gas", 108_000L),
        Example("pani bill diyechi 600 taka", "EXPENSE", "Water", 60_000L),
        Example("mobile recharge korechi 200 tk", "EXPENSE", "Mobile recharge", 20_000L),
        Example("recharge korlam 100 taka nagad e", "EXPENSE", "Mobile recharge", 10_000L, "Nagad"),
        Example("basha vara dilam 15000 tk", "EXPENSE", "Rent", 1_500_000L),
        Example("rent diyechi 12000 taka bank theke", "EXPENSE", "Rent", 1_200_000L, "Bank"),
        Example("osudh kinlam 540 tk", "EXPENSE", "Medicine", 54_000L),
        Example("medicine kinechi 780 taka", "EXPENSE", "Medicine", 78_000L),
        Example("doctor dekhailam fee 1000 tk", "EXPENSE", "Doctor", 100_000L),
        Example("hospital bill dilam 5000 taka", "EXPENSE", "Doctor", 500_000L),
        Example("tuition fee dilam 3000 tk", "EXPENSE", "Tuition", 300_000L),
        Example("boi kinlam 650 taka", "EXPENSE", "Education", 65_000L),
        Example("school fee diyechi 2500 tk", "EXPENSE", "Education", 250_000L),
        Example("course kinlam 4500 taka", "EXPENSE", "Education", 450_000L),
        Example("ghori kinechi 5000 tk", "EXPENSE", "Shopping", 500_000L),
        Example("watch buy korechi 4k diye", "EXPENSE", "Shopping", 400_000L),
        Example("phone kinlam 25000 taka", "EXPENSE", "Shopping", 2_500_000L),
        Example("juta kinechi 2200 tk", "EXPENSE", "Shopping", 220_000L),
        Example("headphone order korechi 1800 taka", "EXPENSE", "Shopping", 180_000L),
        Example("helmet kinechi 1500 tk", "EXPENSE", "Shopping", 150_000L),
        Example("chata kinlam 400 taka", "EXPENSE", "Shopping", 40_000L),
        Example("shirt kinlam 1200 tk", "EXPENSE", "Clothes", 120_000L),
        Example("kapor kinechi 3000 taka", "EXPENSE", "Clothes", 300_000L),
        Example("salon e haircut korechi 300 tk", "EXPENSE", "Personal Care", 30_000L),
        Example("ami 2500 tk gift diyechi", "EXPENSE", "Gifts & Charity", 250_000L),
        Example("upohar dilam 1000 taka", "EXPENSE", "Gifts & Charity", 100_000L),
        Example("zakat diyechi 10000 tk", "EXPENSE", "Gifts & Charity", 1_000_000L),
        Example("sadaqah dilam 500 taka", "EXPENSE", "Gifts & Charity", 50_000L),
        Example("netflix subscription dilam 700 tk", "EXPENSE", "Subscriptions", 70_000L),
        Example("spotify subscription payment korechi 350 taka", "EXPENSE", "Subscriptions", 35_000L),
        Example("emi kisti dilam 8500 tk", "EXPENSE", "EMI", 850_000L),
        Example("kisti diyechi 6000 taka bank e", "EXPENSE", "EMI", 600_000L, "Bank"),
        Example("salary diyechi kormochari k 20000 tk", "EXPENSE", "Salary", 2_000_000L),
        Example("bonus diyechi staff der 5000 taka", "EXPENSE", null, 500_000L),
        Example("pathiyechi 3000 tk bkash e", "EXPENSE", null, 300_000L, "bKash"),
        Example("khoroch holo 950 taka", "EXPENSE", null, 95_000L),
        Example("cash out korechi 5000 tk bkash theke", "TRANSFER", null, 500_000L, "bKash"),
        Example("shihab er theke 3000 taka dhar niyechi", "TRANSFER", "Loan received", 300_000L),
        Example("dhar nilam 5000 tk", "TRANSFER", "Loan received", 500_000L),
        Example("loan niyechi 50000 taka bank theke", "TRANSFER", "Loan received", 5_000_000L, "Bank"),
        Example("imran k 4000 tk dhar diyechi", "TRANSFER", "Loan given", 400_000L),
        Example("dhar dilam 2000 taka", "TRANSFER", "Loan given", 200_000L),
        Example("dhar porishodh korechi 3000 tk", "TRANSFER", "Loan payment", 300_000L),
        Example("shodh korechi 3000 taka", "TRANSFER", "Loan payment", 300_000L),
        Example("dhar ferot dilam 1500 tk", "TRANSFER", "Loan payment", 150_000L),
        Example("dhar ferot pelam 2000 taka", "TRANSFER", "Loan returned", 200_000L),
        Example("imran dhar ferot diyeche 2000 tk", "TRANSFER", "Loan returned", 200_000L),
        Example("bank theke bkash e 5000 tk transfer korechi", "TRANSFER", null, 500_000L),
        Example("transfer korlam 3000 taka nagad e", "TRANSFER", null, 300_000L, "Nagad"),
        Example("bazar 2.5 hajar taka", "EXPENSE", "Groceries", 250_000L),
        Example("salary peyechi 1.5 lakh tk", "INCOME", "Salary", 15_000_000L),
        Example("ghori kinlam der hajar taka diye", "EXPENSE", "Shopping", 150_000L),
        Example("cha khailam pachsho taka na 50 tk", "EXPENSE", "Tea & Snacks", 5_000L),
        Example("bazar na, medicine kinlam 500 tk", "EXPENSE", "Medicine", 50_000L),
        Example("ami gift dei nai, gift peyechi 1000 tk", "INCOME", "Gift", 100_000L),
        Example("dhar dei nai, dhar niyechi 2000 tk", "TRANSFER", "Loan received", 200_000L),
        Example("amar vag 500 tk restaurant bill e dilam", "EXPENSE", "Food & Dining", 50_000L),
        Example("selary peyechi 30000 tk", "INCOME", "Salary", 3_000_000L),
        Example("bajar korechi 1200 taka", "EXPENSE", "Groceries", 120_000L),
        Example("osud kinlam 300 tk", "EXPENSE", "Medicine", 30_000L),
        Example("rikshaw vara dilam 70 tk", "EXPENSE", "Transport", 7_000L),
        Example("gotokal bazar korechi 900 tk", "EXPENSE", "Groceries", 90_000L),
        Example("ভাড়া দিয়েছি ১২০০০ টাকা", "EXPENSE", "Rent", 1_200_000L),
        Example("ধার নিয়েছি ৩০০০ টাকা", "TRANSFER", "Loan received", 300_000L),
        Example("agamikal internet bill dilam 1000 tk", "EXPENSE", "Internet", 100_000L),
    )

    val sequences: List<Sequence> = listOf(
        Sequence(listOf("ami ajk ghori kinechi", "5000 tk diye kinechi"), "EXPENSE", "Shopping", 500_000L),
        Sequence(listOf("ami ajk beton peyechi", "22k"), "INCOME", "Salary", 2_200_000L),
        Sequence(listOf("salary peyechi 40000 tk", "bkash a add koro"), "INCOME", "Salary", 4_000_000L, "bKash"),
        Sequence(listOf("bazar korechi 1500 tk", "na 1800 tk hobe"), "EXPENSE", "Groceries", 180_000L),
        Sequence(listOf("ekjon amk 2500 tk gift koreche", "gift peyechi ami"), "INCOME", "Gift", 250_000L),
        Sequence(listOf("ekjon amk 2500 tk gift koreche", "eita 2500 tk income hobe"), "INCOME", "Gift", 250_000L),
        Sequence(listOf("gift peyechi 2500 tk", "na eita 2500 tk khoroch hobe"), "EXPENSE", "Gifts & Charity", 250_000L),
        Sequence(listOf("30k cash a add koro", "30k cash salary chilo"), "INCOME", "Salary", 3_000_000L, "Cash"),
        Sequence(listOf("add 10 bkash salary", "age je add 10 bkash salary oita 10k hobe"), "INCOME", "Salary", 1_000_000L, "bKash"),
        Sequence(listOf("medicine kinlam 500 tk", "na 650 tk hobe"), "EXPENSE", "Medicine", 65_000L),
        Sequence(listOf("rickshaw vara dilam 60 tk", "na 80 tk"), "EXPENSE", "Transport", 8_000L),
        Sequence(listOf("ami phone kinechi", "25000 taka diye"), "EXPENSE", "Shopping", 2_500_000L),
        Sequence(listOf("bonus peyechi", "5000 tk"), "INCOME", "Salary", 500_000L),
        Sequence(listOf("dhar niyechi 3000 tk shihab er theke", "dhar porishodh korechi 3000 tk"), "TRANSFER", "Loan payment", 300_000L),
        Sequence(listOf("imran k dhar diyechi 4000 tk", "imran dhar ferot diyeche 4000 tk"), "TRANSFER", "Loan returned", 400_000L),
        Sequence(listOf("salary peyechi 40000 hajar", "40000 tk hobe"), "INCOME", "Salary", 4_000_000L),
        Sequence(listOf("chips kinechi 160 tk", "add option ashe ni abar dao"), "EXPENSE", "Tea & Snacks", 16_000L),
        Sequence(listOf("internet bill dilam 1200 tk", "na nagad e add koro"), "EXPENSE", "Internet", 120_000L, "Nagad"),
        Sequence(listOf("bazar 500 tk", "medicine chilo 500 tk"), "EXPENSE", "Medicine", 50_000L),
        Sequence(listOf("khoroch korechi 2000 tk", "na income chilo 2000 tk"), "INCOME", null, 200_000L),
    )

    // Words that carry no category signal: verbs, fillers,
    // amounts, wallets and time words. What remains is the
    // item/topic vocabulary the examples teach.
    private val stopWords = setOf(
        "ami", "ajk", "ajke", "aj", "ekjon", "amk", "amake",
        "amar", "taka", "tk", "bdt", "hajar", "hazar", "lakh",
        "lac", "k", "thousand", "crore", "koti", "der", "arai",
        "peyechi", "pelam", "paichi", "paisi", "peyesi",
        "diyechi", "dilam", "disi", "diye", "diyeche", "dilo",
        "kinechi", "kinlam", "kinsi", "kinchi", "korechi",
        "korlam", "korsi", "khailam", "kheyechi", "pathiyechi",
        "pathalam", "pathiyeche", "ashche", "ashlo", "dhukeche",
        "holo", "hoyeche", "gelam", "theke", "kache", "er",
        "e", "a", "te", "na", "hobe", "chilo", "add", "koro",
        "dao", "received", "gave", "got", "buy", "paid",
        "bkash", "bikash", "nagad", "rocket", "upay", "bank",
        "cash", "nogod", "card", "gotokal", "agamikal",
        "porshu", "eid", "staff", "der", "kormochari", "fee"
    )

    private fun contentTokens(text: String): Set<String> =
        Regex("[a-z]+|[\u0980-\u09FF]+")
            .findAll(
                DecimalText.normalizeDigits(text).lowercase()
            )
            .map { it.value }
            .filter { it.length >= 3 && it !in stopWords }
            .toSet()

    // How many examples each content token appears in, and
    // the categories it votes for. A token seen in examples
    // of only one category (helmet -> Shopping, bonus ->
    // Salary) is a strong teacher on its own.
    private val tokenCategories: Map<String, Set<String>> by lazy {
        val map = mutableMapOf<String, MutableSet<String>>()
        for (example in singles) {
            val category = example.category ?: continue
            for (token in contentTokens(example.text)) {
                map.getOrPut(token) { mutableSetOf() } += category
            }
        }
        map
    }

    private val tokenTypes: Map<String, Set<String>> by lazy {
        val map = mutableMapOf<String, MutableSet<String>>()
        for (example in singles) {
            if (example.category == null) continue
            for (token in contentTokens(example.text)) {
                map.getOrPut(token) { mutableSetOf() } +=
                    example.type
            }
        }
        map
    }

    /**
     * Nearest-example suggestion for a statement the keyword
     * rules could not categorise. A category needs either a
     * token that only ever means that category in training,
     * or two agreeing content tokens with a clear lead -
     * one vague shared word never relabels a record.
     */
    fun suggest(text: String): Suggestion? {
        val tokens = contentTokens(text)
        if (tokens.isEmpty()) return null
        val scores = mutableMapOf<String, Int>()
        val types = mutableMapOf<String, MutableSet<String>>()
        for (token in tokens) {
            val categories = tokenCategories[token] ?: continue
            val weight = if (categories.size == 1) 2 else 1
            for (category in categories) {
                scores[category] =
                    (scores[category] ?: 0) + weight
                types.getOrPut(category) { mutableSetOf() } +=
                    (tokenTypes[token] ?: emptySet())
            }
        }
        val ranked = scores.entries.sortedByDescending { it.value }
        val best = ranked.firstOrNull() ?: return null
        if (best.value < 2) return null
        val second = ranked.getOrNull(1)?.value ?: 0
        if (best.value <= second) return null
        val type = types[best.key]?.singleOrNull() ?: return null
        return Suggestion(type, best.key)
    }

    /** Examples closest to [text], for few-shot prompting. */
    fun relevantExamples(
        text: String,
        limit: Int = 8
    ): List<Example> {
        val tokens = contentTokens(text)
        if (tokens.isEmpty()) return emptyList()
        return singles
            .map { example ->
                example to contentTokens(example.text)
                    .count { it in tokens }
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    /**
     * Few-shot dialogue patterns for the online interpreter:
     * only the examples relevant to this statement, as
     * text -> type/category lines. No amounts are taught as
     * answers; the model must still read the amount from
     * the user's own message.
     */
    fun promptBlock(text: String): String {
        val examples = relevantExamples(text)
        if (examples.isEmpty()) return ""
        return buildString {
            append("Dialogue patterns from training examples ")
            append("(same direction rules apply):\n")
            for (example in examples) {
                append("- \"").append(example.text)
                append("\" -> ").append(example.type)
                example.category?.let { append(" / ").append(it) }
                append("\n")
            }
            for (sequence in sequences) {
                val joined = sequence.turns.joinToString(" ")
                if (contentTokens(joined).any {
                        it in contentTokens(text)
                    }
                ) {
                    append("- dialogue: ")
                    append(
                        sequence.turns.joinToString(" | ") {
                            "\"$it\""
                        }
                    )
                    append(" -> ").append(sequence.type)
                    sequence.category?.let {
                        append(" / ").append(it)
                    }
                    append("\n")
                }
            }
        }.trimEnd()
    }
}

