package com.hisabnest.app.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * On-device advisor: EN/BN/Banglish intent classification, record
 * statements, follow-ups and fact-based answers. Includes the
 * screenshot cases that used to return one canned savings answer.
 */
class AdvisorEngineTest {

    private fun classify(
        question: String,
        previous: AdvisorIntent? = null
    ): AdvisorClassification =
        AdvisorEngine.classify(question, previous, "BDT")

    private fun facts(
        walletCount: Int = 2,
        cycleIncomeMinor: Long = 5_000_000,
        cycleExpenseMinor: Long = 3_250_000
    ): AdvisorFacts = AdvisorFacts(
        currency = "BDT",
        walletCount = walletCount,
        totalBalanceMinor = 1_234_500,
        todayIncomeMinor = 0,
        todayExpenseMinor = 45_000,
        weekIncomeMinor = 500_000,
        weekExpenseMinor = 620_000,
        cycleIncomeMinor = cycleIncomeMinor,
        cycleExpenseMinor = cycleExpenseMinor,
        prevCycleIncomeMinor = 4_800_000,
        prevCycleExpenseMinor = 2_900_000,
        topCategories = listOf(
            "Groceries" to 1_200_000L,
            "Transport" to 600_000L,
            "Snacks" to 160_00L
        ),
        budgetLimitMinor = 4_000_000,
        budgetUsedMinor = 3_250_000,
        daysLeft = 10,
        dailyAllowanceMinor = 75_000,
        goalsCount = 2,
        goalsSavedMinor = 800_000,
        goalsTargetMinor = 2_000_000,
        oweOutstandingMinor = 1_500_000,
        lentOutstandingMinor = 200_000,
        cardDueMinor = 350_000,
        monthlyDebtPaymentMinor = 250_000,
        nextDebtDueMinor = 250_000,
        nextDebtDueInDays = 5,
        billsDueCount = 3,
        billsDueMinor = 420_000,
        nextBillInDays = 2,
        forecastExpenseMinor = 3_900_000,
        forecastEndBalanceMinor = 2_344_500,
        healthScore = 72,
        weekendExpenseMinor = 480_000,
        weekendCapMinor = 400_000
    )

    private fun answer(
        question: String,
        bangla: Boolean = false,
        variant: Int = 0,
        previous: AdvisorIntent? = null,
        facts: AdvisorFacts = facts()
    ): String = AdvisorEngine.answer(
        facts, classify(question, previous), bangla, variant
    )

    // ------------------------------------------------- screenshot cases

    @Test
    fun screenshotBanglishStatementIsRecord() {
        val result = classify("ami ajk chips r chocolate kinechi 160 tk")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, result.intent)
        assertEquals(AdvisorPeriod.TODAY, result.period)
        assertTrue(result.banglish)
        val candidate = result.candidate
        assertNotNull(candidate)
        assertEquals("EXPENSE", candidate!!.type)
        assertEquals(16_000L, candidate.amountMinor)
        assertEquals("BDT", candidate.currency)
        assertEquals("Tea & Snacks", candidate.categoryHint)
    }

    @Test
    fun screenshotOverspendIsSpending() {
        val result = classify("Why did I overspend?")
        assertEquals(AdvisorIntent.SPENDING, result.intent)
        assertEquals(AdvisorPeriod.CYCLE, result.period)
        assertFalse(result.banglish)
        assertNull(result.candidate)
    }

    @Test
    fun screenshotHelloIsGreeting() {
        val result = classify("hello")
        assertEquals(AdvisorIntent.GREETING, result.intent)
        assertFalse(result.banglish)
    }

    @Test
    fun greetingIntroducesHisabNestAdvisorPersona() {
        // User direction 2026-12-24: the AI greets like a
        // friendly companion - "Ami apnar HisabNest advisor" -
        // in the user's own language style.
        val en = answer("hi")
        assertTrue(en.contains("I am your HisabNest advisor"))
        assertTrue(en.contains("How are you doing today?"))
        val bl = answer("assalamu alaikum")
        assertTrue(bl.contains("Ami apnar HisabNest advisor"))
        assertTrue(bl.contains("kemon"))
        val bn = answer("hello", bangla = true)
        assertTrue(bn.contains("আমি আপনার HisabNest advisor"))
        // Identity keeps the same persona, never another brand.
        assertTrue(
            answer("tumi ke?")
                .contains("Ami apnar HisabNest advisor")
        )
        assertFalse(bl.contains("BeHisabi"))
        assertFalse(en.contains("BeHisabi"))
    }

    @Test
    fun screenshotAnswersAreNotTheSameCannedText() {
        val statement = answer("ami ajk chips r chocolate kinechi 160 tk")
        val overspend = answer("Why did I overspend?")
        val greeting = answer("hello")
        assertNotEquals(statement, overspend)
        assertNotEquals(statement, greeting)
        assertNotEquals(overspend, greeting)
        assertTrue(statement.contains("160"))
        assertTrue(statement.contains("Add"))
        assertTrue(overspend.contains("32500"))
    }

    // ------------------------------------------------------- statements

    @Test
    fun englishExpenseStatement() {
        val result = classify("I bought a book for 450 taka")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, result.intent)
        assertEquals("EXPENSE", result.candidate!!.type)
        assertEquals(45_000L, result.candidate.amountMinor)
    }

    @Test
    fun banglishIncomeStatement() {
        val result = classify("salary pelam 30000")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, result.intent)
        assertEquals("INCOME", result.candidate!!.type)
        assertEquals(3_000_000L, result.candidate.amountMinor)
    }

    @Test
    fun banglaStatementWithBanglaDigits() {
        val result = classify("আমি আজ চিপস কিনেছি ১৬০ টাকা")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, result.intent)
        assertEquals(16_000L, result.candidate!!.amountMinor)
        assertFalse(result.banglish)
    }

    @Test
    fun itemAndAmountWithoutVerbIsStatement() {
        val result = classify("chips 160 tk")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, result.intent)
        assertEquals(16_000L, result.candidate!!.amountMinor)
        assertEquals("Tea & Snacks", result.candidate.categoryHint)
    }

    @Test
    fun hajarAmountStatement() {
        val result = classify("basha vara dilam 12 hajar taka")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, result.intent)
        assertEquals(1_200_000L, result.candidate!!.amountMinor)
    }

    @Test
    fun questionWithAmountIsNotStatement() {
        val result = classify("koto khoroch holo 500?")
        assertEquals(AdvisorIntent.SPENDING, result.intent)
        assertNull(result.candidate)
    }

    @Test
    fun englishQuestionWithAmountIsNotStatement() {
        val result = classify("did I really spend 5000 on food?")
        assertEquals(AdvisorIntent.SPENDING, result.intent)
        assertNull(result.candidate)
    }

    // ---------------------------------------------------------- intents

    @Test
    fun spendingPeriodsEnglish() {
        assertEquals(
            AdvisorPeriod.TODAY,
            classify("how much did I spend today?").period
        )
        assertEquals(
            AdvisorPeriod.WEEK,
            classify("spending in the last 7 days?").period
        )
        assertEquals(
            AdvisorPeriod.CYCLE,
            classify("how much have I spent this cycle?").period
        )
        assertEquals(
            AdvisorPeriod.PREV_CYCLE,
            classify("how much did I spend last month?").period
        )
        assertEquals(
            AdvisorIntent.SPENDING,
            classify("how much did I spend last month?").intent
        )
    }

    @Test
    fun spendingBanglishAndBangla() {
        val banglish = classify("ei mashe koto khoroch holo?")
        assertEquals(AdvisorIntent.SPENDING, banglish.intent)
        assertTrue(banglish.banglish)
        val bangla = classify("আজ কত খরচ হলো?")
        assertEquals(AdvisorIntent.SPENDING, bangla.intent)
        assertEquals(AdvisorPeriod.TODAY, bangla.period)
        assertFalse(bangla.banglish)
        assertEquals(
            AdvisorIntent.SPENDING,
            classify("beshi khoroch keno holo?").intent
        )
    }

    @Test
    fun incomeIntent() {
        assertEquals(
            AdvisorIntent.INCOME,
            classify("how much income this cycle?").intent
        )
        assertEquals(
            AdvisorIntent.INCOME,
            classify("ei mashe ay koto holo?").intent
        )
        assertEquals(
            AdvisorIntent.INCOME,
            classify("এই মাসে আয় কত?").intent
        )
        assertEquals(
            AdvisorPeriod.PREV_CYCLE,
            classify("goto mashe ay koto chilo?").period
        )
    }

    @Test
    fun balanceIntent() {
        assertEquals(
            AdvisorIntent.BALANCE,
            classify("what is my total balance?").intent
        )
        assertEquals(
            AdvisorIntent.BALANCE,
            classify("amar kache koto taka ache?").intent
        )
        assertEquals(
            AdvisorIntent.BALANCE,
            classify("আমার ব্যালেন্স কত?").intent
        )
    }

    @Test
    fun budgetIntent() {
        assertEquals(
            AdvisorIntent.BUDGET,
            classify("how much budget is left?").intent
        )
        val safe = classify("ajke koto khoroch korte parbo?")
        assertEquals(AdvisorIntent.BUDGET, safe.intent)
        assertEquals(AdvisorPeriod.TODAY, safe.period)
        assertEquals(
            AdvisorIntent.BUDGET,
            classify("বাজেট কত বাকি আছে?").intent
        )
        assertEquals(
            AdvisorIntent.BUDGET,
            classify("how much can I spend safely today?").intent
        )
    }

    @Test
    fun savingsIntent() {
        assertEquals(
            AdvisorIntent.SAVINGS,
            classify("what is my savings rate?").intent
        )
        assertEquals(
            AdvisorIntent.SAVINGS,
            classify("kivabe beshi sanchoy korbo?").intent
        )
        assertEquals(
            AdvisorIntent.SAVINGS,
            classify("কীভাবে বেশি সঞ্চয় করব?").intent
        )
        assertEquals(
            AdvisorIntent.SAVINGS,
            classify("khoroch komabo kivabe?").intent
        )
    }

    @Test
    fun goalsIntent() {
        assertEquals(
            AdvisorIntent.GOALS,
            classify("how are my goals doing?").intent
        )
        assertEquals(
            AdvisorIntent.GOALS,
            classify("goal e koto jomlo?").intent
        )
        assertEquals(
            AdvisorIntent.GOALS,
            classify("আমার লক্ষ্যে কত জমেছে?").intent
        )
    }

    @Test
    fun debtsIntent() {
        assertEquals(
            AdvisorIntent.DEBTS,
            classify("when is my next EMI due?").intent
        )
        assertEquals(
            AdvisorIntent.DEBTS,
            classify("loan er kisti kobe dite hobe?").intent
        )
        assertEquals(
            AdvisorIntent.DEBTS,
            classify("আমার ঋণ কত বাকি?").intent
        )
        assertEquals(
            AdvisorIntent.DEBTS,
            classify("credit card due koto?").intent
        )
    }

    @Test
    fun billsIntent() {
        assertEquals(
            AdvisorIntent.BILLS,
            classify("which bills are due?").intent
        )
        assertEquals(
            AdvisorIntent.BILLS,
            classify("kon bill baki ache?").intent
        )
        assertEquals(
            AdvisorIntent.BILLS,
            classify("কোন বিল বাকি আছে?").intent
        )
    }

    @Test
    fun forecastIntent() {
        assertEquals(
            AdvisorIntent.FORECAST,
            classify("what is the cycle end forecast?").intent
        )
        assertEquals(
            AdvisorIntent.FORECAST,
            classify("mash seshe koto thakbe?").intent
        )
        assertEquals(
            AdvisorIntent.FORECAST,
            classify("মাস শেষে কত থাকবে?").intent
        )
    }

    @Test
    fun compareIntent() {
        val english = classify("compare with last cycle")
        assertEquals(AdvisorIntent.COMPARE, english.intent)
        assertEquals(AdvisorPeriod.PREV_CYCLE, english.period)
        assertEquals(
            AdvisorIntent.COMPARE,
            classify("ager masher sathe tulona koro").intent
        )
        assertEquals(
            AdvisorIntent.COMPARE,
            classify("আগের মাসের সঙ্গে তুলনা করো").intent
        )
    }

    @Test
    fun weekendIntent() {
        assertEquals(
            AdvisorIntent.WEEKEND,
            classify("how much did I spend on weekends?").intent
        )
        assertEquals(
            AdvisorIntent.WEEKEND,
            classify("chhutir dine khoroch koto?").intent
        )
        assertEquals(
            AdvisorIntent.WEEKEND,
            classify("ছুটির দিনে খরচ কত?").intent
        )
    }

    @Test
    fun topCategoryIntent() {
        assertEquals(
            AdvisorIntent.TOP_CATEGORY,
            classify("what is my top category?").intent
        )
        assertEquals(
            AdvisorIntent.TOP_CATEGORY,
            classify("kon khate sobcheye beshi khoroch?").intent
        )
        assertEquals(
            AdvisorIntent.TOP_CATEGORY,
            classify("কোন খাতে সবচেয়ে বেশি খরচ?").intent
        )
    }

    @Test
    fun helpAndGreetingIntent() {
        assertEquals(AdvisorIntent.HELP, classify("help").intent)
        assertEquals(
            AdvisorIntent.HELP,
            classify("what can you do?").intent
        )
        assertEquals(
            AdvisorIntent.HELP,
            classify("tumi ki korte paro?").intent
        )
        assertEquals(
            AdvisorIntent.GREETING,
            classify("assalamu alaikum").intent
        )
        assertEquals(AdvisorIntent.GREETING, classify("হ্যালো").intent)
        // A greeting plus a real question answers the question.
        assertEquals(
            AdvisorIntent.BUDGET,
            classify("hello, budget koto baki?").intent
        )
    }

    @Test
    fun unknownIntent() {
        assertEquals(
            AdvisorIntent.UNKNOWN,
            classify("tell me a joke").intent
        )
        assertEquals(AdvisorIntent.UNKNOWN, classify("").intent)
        assertEquals(
            AdvisorIntent.UNKNOWN,
            classify("weather kemon ajke?").intent
        )
    }

    // -------------------------------------------------- typo tolerance

    @Test
    fun misspelledIntentKeywords() {
        assertEquals(
            AdvisorIntent.BALANCE,
            classify("amar balence koto?").intent
        )
        assertEquals(
            AdvisorIntent.BUDGET,
            classify("budjet koto baki ache?").intent
        )
        assertEquals(
            AdvisorIntent.DEBTS,
            classify("amar lone koto baki?").intent
        )
        assertEquals(
            AdvisorIntent.INCOME,
            classify("ei mashe selary koto?").intent
        )
        assertEquals(
            AdvisorIntent.INCOME,
            classify("incom koto holo?").intent
        )
        assertEquals(
            AdvisorIntent.SPENDING,
            classify("expence koto holo?").intent
        )
        assertEquals(
            AdvisorIntent.SAVINGS,
            classify("sonchoy kivabe korbo?").intent
        )
        assertEquals(
            AdvisorIntent.FORECAST,
            classify("forcast dekhao").intent
        )
        assertEquals(
            AdvisorIntent.BILLS,
            classify("bil koto baki?").intent
        )
        assertEquals(
            AdvisorIntent.GREETING,
            classify("heello").intent
        )
        assertEquals(
            AdvisorIntent.BALANCE,
            classify("আমার ব্যালান্স কত?").intent
        )
        assertEquals(
            AdvisorIntent.SPENDING,
            classify("আজ কত খরছ হলো?").intent
        )
    }

    @Test
    fun repeatedLettersStillUnderstand() {
        val spending = classify("khorochh koto holo?")
        assertEquals(AdvisorIntent.SPENDING, spending.intent)
        assertTrue(spending.banglish)
        assertEquals(
            AdvisorIntent.BUDGET,
            classify("budgett koto baki?").intent
        )
        assertEquals(
            AdvisorPeriod.TODAY,
            classify("ajkee koto khoroch holo?").period
        )
    }

    @Test
    fun misspelledPeriodWords() {
        val today = classify("how much did i spend todai?")
        assertEquals(AdvisorIntent.SPENDING, today.intent)
        assertEquals(AdvisorPeriod.TODAY, today.period)
        val prev = classify("last mont khoroch koto?")
        assertEquals(AdvisorIntent.SPENDING, prev.intent)
        assertEquals(AdvisorPeriod.PREV_CYCLE, prev.period)
        val followUp = classify("ar ager mas?", AdvisorIntent.SPENDING)
        assertEquals(AdvisorIntent.SPENDING, followUp.intent)
        assertEquals(AdvisorPeriod.PREV_CYCLE, followUp.period)
    }

    @Test
    fun misspelledStatementsStillNeedAmount() {
        val chips = classify("ami ajk chips kineci 160 tka")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, chips.intent)
        assertEquals("EXPENSE", chips.candidate!!.type)
        assertEquals(16_000L, chips.candidate.amountMinor)
        assertEquals("Tea & Snacks", chips.candidate.categoryHint)

        val salary = classify("salary pelm 30000")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, salary.intent)
        assertEquals("INCOME", salary.candidate!!.type)
        assertEquals(3_000_000L, salary.candidate.amountMinor)

        val book = classify("bougt a book 450 taka")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, book.intent)
        assertEquals(45_000L, book.candidate!!.amountMinor)

        val rent = classify("basha vara dilam 12 hajaar taka")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, rent.intent)
        assertEquals(1_200_000L, rent.candidate!!.amountMinor)

        // A statement without an amount asks for the amount; it
        // never falls back to the no-records guidance.
        val noAmount = classify("ami chips kineci")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, noAmount.intent)
        assertNull(noAmount.candidate)
        assertNotNull(noAmount.pending)
        assertEquals("EXPENSE", noAmount.pending!!.type)
    }

    @Test
    fun typoToleranceDoesNotStealExactIntents() {
        // "safe" is budget, even though it is one edit from "save".
        assertEquals(
            AdvisorIntent.BUDGET,
            classify("how much can I spend safely today?").intent
        )
        assertEquals(
            AdvisorIntent.SAVINGS,
            classify("how can I save more?").intent
        )
        // Short words stay exact-only.
        assertEquals(AdvisorIntent.UNKNOWN, classify("same koto?").intent)
        assertEquals(AdvisorIntent.UNKNOWN, classify("bell bajche").intent)
        assertEquals(AdvisorIntent.INCOME, classify("ay koto?").intent)
        assertEquals(AdvisorIntent.DEBTS, classify("emi kobe?").intent)
        // "salad" is food, not salary.
        val salad = classify("salad kinechi 200 tk")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, salad.intent)
        assertEquals("EXPENSE", salad.candidate!!.type)
        assertEquals(20_000L, salad.candidate.amountMinor)
    }

    @Test
    fun banglishBuyPatterns() {
        val watch = classify("4k diye watch buy korechi")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, watch.intent)
        assertEquals("EXPENSE", watch.candidate!!.type)
        assertEquals(400_000L, watch.candidate.amountMinor)
        assertEquals("Shopping", watch.candidate.categoryHint)
        val shoes = classify("2500 takar juta kinlam")
        assertEquals(250_000L, shoes.candidate!!.amountMinor)
        val order = classify("1200 taka diye headphone order korechi")
        assertEquals("EXPENSE", order.candidate!!.type)
        assertEquals(120_000L, order.candidate.amountMinor)
    }

    @Test
    fun giftReceivedIncomeAndTypeCorrection() {
        // Exact screenshot sequence. Watch first: amount
        // follow-up keeps the Shopping category.
        val watchPending = classify("ami ajk ghori kinechi")
        assertEquals(
            AdvisorIntent.RECORD_STATEMENT, watchPending.intent
        )
        assertNotNull(watchPending.pending)
        assertEquals(
            "Shopping", watchPending.pending!!.categoryHint
        )
        val watch = AdvisorEngine.classify(
            "5000 tk diye kinechi", null, "BDT",
            previousStatement = AdvisorEngine
                .targetedPreviousStatement(
                    "5000 tk diye kinechi",
                    listOf(
                        "5000 tk dhar diyechi Imran er kache",
                        "ami ajk ghori kinechi"
                    )
                )
        )
        assertEquals("EXPENSE", watch.candidate!!.type)
        assertEquals(500_000L, watch.candidate.amountMinor)
        assertEquals("Shopping", watch.candidate.categoryHint)

        // Gift received: someone gifted ME = income, never
        // the Gifts & Charity expense.
        val gift = classify(
            "r ajk ekjon amk 2500 tk gift koreche"
        )
        assertEquals("INCOME", gift.candidate!!.type)
        assertEquals(250_000L, gift.candidate.amountMinor)
        assertEquals("Gift", gift.candidate.categoryHint)

        // Gift given stays expense.
        val given = classify("ami 2500 tk gift diyechi")
        assertEquals("EXPENSE", given.candidate!!.type)
        assertEquals(
            "Gifts & Charity", given.candidate.categoryHint
        )

        // "gift peyechi ami" restates the same gift: same
        // amount, income, no amount asked again.
        val restated = AdvisorEngine.classify(
            "gift peyechi ami", null, "BDT",
            previousStatement =
                "r ajk ekjon amk 2500 tk gift koreche"
        )
        assertEquals("INCOME", restated.candidate!!.type)
        assertEquals(250_000L, restated.candidate.amountMinor)
        assertEquals("Gift", restated.candidate.categoryHint)
        assertNull(restated.pending)

        // Explicit type correction wins: "income hobe" must
        // flip the proposal, not keep the old expense.
        val corrected = AdvisorEngine.classify(
            "eita 2500 tk income hobe", null, "BDT",
            previousStatement =
                "r ajk ekjon amk 2500 tk gift koreche"
        )
        assertTrue(corrected.corrected)
        assertEquals("INCOME", corrected.candidate!!.type)
        assertEquals(250_000L, corrected.candidate.amountMinor)
        assertEquals("Gift", corrected.candidate.categoryHint)

        // Mirror: expense correction flips an income back.
        val flippedBack = AdvisorEngine.classify(
            "na eita 2500 tk khoroch hobe", null, "BDT",
            previousStatement = "gift peyechi 2500 tk"
        )
        assertEquals("EXPENSE", flippedBack.candidate!!.type)
        assertEquals(
            "Gifts & Charity",
            flippedBack.candidate.categoryHint
        )
    }

    @Test
    fun amountsUnaffectedByTypoTolerance() {
        val exact = classify("chips kinechi 160.50 tk")
        assertEquals(16_050L, exact.candidate!!.amountMinor)
        val year = classify("ami 2026 sale chips kinechi")
        assertNull(year.candidate)
        assertNotNull(year.pending)
    }

    // -------------------------------------------------------- follow-ups

    @Test
    fun followUpUsesPreviousIntentWithPrevCycle() {
        val english = classify("and last month?", AdvisorIntent.SPENDING)
        assertEquals(AdvisorIntent.SPENDING, english.intent)
        assertEquals(AdvisorPeriod.PREV_CYCLE, english.period)

        val banglish = classify("ar ager mash?", AdvisorIntent.INCOME)
        assertEquals(AdvisorIntent.INCOME, banglish.intent)
        assertEquals(AdvisorPeriod.PREV_CYCLE, banglish.period)
        assertTrue(banglish.banglish)

        val tahole = classify("tahole ager cycle?", AdvisorIntent.SPENDING)
        assertEquals(AdvisorIntent.SPENDING, tahole.intent)
        assertEquals(AdvisorPeriod.PREV_CYCLE, tahole.period)
    }

    @Test
    fun followUpTodayAndNoPrevious() {
        val today = classify("and today?", AdvisorIntent.SPENDING)
        assertEquals(AdvisorIntent.SPENDING, today.intent)
        assertEquals(AdvisorPeriod.TODAY, today.period)
        // Without a previous intent it is not a follow-up.
        assertEquals(
            AdvisorIntent.UNKNOWN,
            classify("and last month?").intent
        )
        // A fresh keyword question is not hijacked as a follow-up.
        assertEquals(
            AdvisorIntent.COMPARE,
            classify("compare with last month", AdvisorIntent.SPENDING).intent
        )
    }

    @Test
    fun banglishDetection() {
        assertTrue(AdvisorEngine.isBanglish("ami ajke bazar korechi"))
        assertTrue(AdvisorEngine.isBanglish("koto taka ache?"))
        assertFalse(AdvisorEngine.isBanglish("how much did I spend?"))
        assertFalse(AdvisorEngine.isBanglish("আমি আজ বাজার করেছি"))
        assertFalse(AdvisorEngine.isBanglish("I spent 500 tk"))
    }

    // ----------------------------------------------------------- answers

    @Test
    fun spendingAnswerContainsRealNumbers() {
        val cycle = answer("how much have I spent this cycle?")
        assertTrue(cycle.contains("32500"))
        assertTrue(cycle.contains("Groceries"))
        val today = answer("how much did I spend today?")
        assertTrue(today.contains("450"))
        val prev = answer(
            "and last month?", previous = AdvisorIntent.SPENDING
        )
        assertTrue(prev.contains("29000"))
    }

    @Test
    fun incomeTotalNamesItsSource() {
        // Screenshot case: "Ay chilo 40000" said nothing about
        // what the 40000 was; it was all Salary.
        val salaryFacts = facts().copy(
            todayIncomeMinor = 4_000_000,
            todayExpenseMinor = 6_500,
            incomeSources = mapOf(
                AdvisorPeriod.TODAY to
                    listOf("Salary" to 4_000_000L)
            )
        )
        val banglish = answer(
            "ajke khoroch koto?", facts = salaryFacts
        )
        assertTrue(banglish.contains("40000"))
        assertTrue(banglish.contains("shobtai Salary theke"))
        val income = answer(
            "ajke ay koto?", facts = salaryFacts
        )
        assertTrue(income.contains("Salary"))
        // Multiple sources are itemised, never guessed.
        val mixed = answer(
            "how much income this cycle?",
            facts = facts().copy(
                incomeSources = mapOf(
                    AdvisorPeriod.CYCLE to listOf(
                        "Salary" to 4_000_000L,
                        "Bonus" to 1_000_000L
                    )
                )
            )
        )
        assertTrue(mixed.contains("Salary"))
        assertTrue(mixed.contains("Bonus"))
        // No breakdown provided: say so, do not invent a source.
        val unknown = answer("how much income this cycle?")
        assertTrue(unknown.contains("source not recorded"))
    }

    @Test
    fun expenseAnswerListsEveryCategoryAndItem() {
        // Screenshot case: "kothay kothay khoroch hoyeche?" only
        // named the biggest category (Food & Dining 50 of 65);
        // the other 15 was never explained.
        val detailFacts = facts(
            cycleIncomeMinor = 4_000_000,
            cycleExpenseMinor = 6_500
        ).copy(
            incomeSources = mapOf(
                AdvisorPeriod.CYCLE to
                    listOf("Salary" to 4_000_000L)
            ),
            expenseBreakdown = mapOf(
                AdvisorPeriod.CYCLE to listOf(
                    ExpenseDetail(
                        "Food & Dining", "Cha", 5_000, count = 2
                    ),
                    ExpenseDetail("Transport", "Bus fare", 1_500)
                ),
                AdvisorPeriod.TODAY to listOf(
                    ExpenseDetail("Food & Dining", "Cha", 5_000),
                    ExpenseDetail("Transport", "Bus fare", 1_500)
                )
            )
        )
        val banglish = answer(
            "kothay kothay khoroch hoyeche?", facts = detailFacts
        )
        assertTrue(banglish.contains("Khoroch er details:"))
        assertTrue(banglish.contains("Food & Dining — Cha"))
        assertTrue(banglish.contains("50"))
        assertTrue(banglish.contains("Transport — Bus fare"))
        assertTrue(banglish.contains("15"))
        assertTrue(banglish.contains("shobtai Salary theke"))
        // Today period lists its own lines too.
        val today = answer(
            "ajke kothay khoroch hoyeche?", facts = detailFacts
        )
        assertTrue(today.contains("Transport — Bus fare"))
        // Top-category answer also lists every line, not top 3.
        val top = answer(
            "kothay beshi khoroch?", facts = detailFacts
        )
        assertTrue(top.contains("Food & Dining — Cha"))
        assertTrue(top.contains("Transport — Bus fare"))
        // No breakdown provided: cycle falls back to listing all
        // top categories instead of only the biggest.
        val fallback = answer("how much did I spend this cycle?")
        assertTrue(fallback.contains("Groceries"))
        assertTrue(fallback.contains("Transport"))
        assertTrue(fallback.contains("Snacks"))
    }

    @Test
    fun overspendAnswerExplainsGap() {
        val text = answer(
            "Why did I overspend?",
            facts = facts(cycleIncomeMinor = 3_000_000)
        )
        assertTrue(text.contains("32500"))
        assertTrue(text.contains("2500"))
    }

    @Test
    fun balanceBudgetSavingsAnswersContainNumbers() {
        assertTrue(answer("what is my balance?").contains("12345"))
        val budget = answer("how much budget is left?")
        assertTrue(budget.contains("7500"))
        assertTrue(budget.contains("40000"))
        val safe = answer("ajke koto khoroch korte parbo?")
        assertTrue(safe.contains("750"))
        val savings = answer("what is my savings rate?")
        assertTrue(savings.contains("35.0%"))
        assertTrue(savings.contains("17500"))
    }

    @Test
    fun goalsDebtsBillsAnswersContainNumbers() {
        val goals = answer("how are my goals doing?")
        assertTrue(goals.contains("8000"))
        assertTrue(goals.contains("20000"))
        assertTrue(goals.contains("40.0%"))
        val debts = answer("when is my next EMI due?")
        assertTrue(debts.contains("15000"))
        assertTrue(debts.contains("5"))
        val bills = answer("which bills are due?")
        assertTrue(bills.contains("4200"))
        assertTrue(bills.contains("3"))
    }

    @Test
    fun forecastCompareWeekendTopAnswersContainNumbers() {
        val forecast = answer("mash seshe koto thakbe?")
        assertTrue(forecast.contains("39000"))
        assertTrue(forecast.contains("23445"))
        val compare = answer("compare with last cycle")
        assertTrue(compare.contains("32500"))
        assertTrue(compare.contains("29000"))
        assertTrue(compare.contains("3500"))
        val weekend = answer("weekend e khoroch koto?")
        assertTrue(weekend.contains("4800"))
        assertTrue(weekend.contains("4000"))
        val top = answer("kon khate sobcheye beshi khoroch?")
        assertTrue(top.contains("Groceries"))
        assertTrue(top.contains("12000"))
    }

    @Test
    fun recordAnswerConfirmsAmountCategoryAndAdd() {
        val text = answer("ami ajk chips r chocolate kinechi 160 tk")
        assertTrue(text.contains("160"))
        assertTrue(text.contains("Snacks"))
        assertTrue(text.contains("Add"))
        val income = answer("salary pelam 30000")
        assertTrue(income.contains("30000"))
        assertTrue(income.contains("Add"))
    }

    @Test
    fun variantChangesWording() {
        val questions = listOf(
            "hello",
            "how much have I spent this cycle?",
            "what is my balance?",
            "how much budget is left?",
            "what is my savings rate?",
            "which bills are due?",
            "tell me a joke"
        )
        for (question in questions) {
            assertNotEquals(
                "variant should differ for: $question",
                answer(question, variant = 0),
                answer(question, variant = 1)
            )
        }
    }

    @Test
    fun banglaAnswersWhenBanglaFlagSet() {
        val text = answer("how much have I spent this cycle?", bangla = true)
        assertTrue(text.any { it in '\u0980'..'\u09FF' })
        assertTrue(text.contains("32500"))
        val greeting = answer("hello", bangla = true)
        assertTrue(greeting.any { it in '\u0980'..'\u09FF' })
    }

    @Test
    fun banglishAnswersForBanglishQuestions() {
        val text = answer("ei mashe koto khoroch holo?")
        assertTrue(text.contains("khoroch"))
        assertTrue(text.contains("32500"))
        val balance = answer("amar kache koto taka ache?")
        assertTrue(balance.contains("12345"))
        assertTrue(balance.lowercase().contains("balance"))
    }

    @Test
    fun unknownAnswerIsShortHelpKeepsCapabilities() {
        val text = answer("tell me a joke")
        assertTrue(text.lowercase().contains("budget"))
        assertTrue(text.contains("bazar 500 taka"))
        // Unknown is a short nudge, not the capability wall.
        assertTrue(text.length < 220)
        assertFalse(text.lowercase().contains("savings rate"))
        val help = answer("what can you do?").lowercase()
        assertTrue(help.contains("budget"))
        assertTrue(help.contains("goals"))
        assertTrue(help.length > text.length)
    }

    @Test
    fun noWalletGuidance() {
        val empty = facts(walletCount = 0)
        val spending = answer(
            "how much have I spent this cycle?", facts = empty
        )
        assertTrue(spending.lowercase().contains("wallet"))
        val record = answer(
            "ami ajk chips kinechi 160 tk", facts = empty
        )
        assertTrue(record.contains("160"))
        assertTrue(record.lowercase().contains("wallet"))
        // Greeting and help still work without a wallet.
        assertTrue(answer("hello", facts = empty).isNotBlank())
        assertTrue(
            answer("what can you do?", facts = empty)
                .lowercase().contains("budget")
        )
    }

    @Test
    fun noRecordsGuidance() {
        val empty = facts(cycleIncomeMinor = 0, cycleExpenseMinor = 0)
            .copy(
                todayExpenseMinor = 0,
                weekIncomeMinor = 0,
                weekExpenseMinor = 0,
                prevCycleIncomeMinor = 0,
                prevCycleExpenseMinor = 0,
                topCategories = emptyList()
            )
        val text = answer(
            "how much have I spent this cycle?", facts = empty
        )
        assertTrue(text.lowercase().contains("record"))
        assertFalse(text.contains("32500"))
    }

    @Test
    fun savingsRateProperty() {
        assertEquals(35.0, facts().savingsRatePercent, 0.001)
        assertEquals(
            0.0,
            facts(cycleIncomeMinor = 0).savingsRatePercent,
            0.001
        )
    }

    // ------------------------------------------- salary screenshot cases

    @Test
    fun screenshotSalaryWithoutAmountAsksAmount() {
        val result = classify("ajk salary peyechi bkash a")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, result.intent)
        assertNull(result.candidate)
        assertNotNull(result.pending)
        assertEquals("INCOME", result.pending!!.type)
        assertEquals("Salary", result.pending.categoryHint)
        assertEquals("bKash", result.pending.walletHint)
        assertTrue(result.banglish)
        // Even with no records at all, the answer asks the amount.
        val empty = facts(cycleIncomeMinor = 0, cycleExpenseMinor = 0)
            .copy(
                todayExpenseMinor = 0, weekIncomeMinor = 0,
                weekExpenseMinor = 0, prevCycleIncomeMinor = 0,
                prevCycleExpenseMinor = 0, topCategories = emptyList()
            )
        val text = AdvisorEngine.answer(empty, result, false, 0)
        assertTrue(text.contains("Koto taka"))
        assertTrue(text.contains("bKash"))
        assertFalse(text.contains("kono record nai"))
    }

    @Test
    fun screenshotSalaryWithAmountAndAddKoroIsRecord() {
        val result = classify("salary 10000 tk bkash a eita add koro")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, result.intent)
        val candidate = result.candidate!!
        assertEquals("INCOME", candidate.type)
        assertEquals(1_000_000L, candidate.amountMinor)
        assertEquals("Salary", candidate.categoryHint)
        assertEquals("bKash", candidate.walletHint)
        val text = answer("salary 10000 tk bkash a eita add koro")
        assertTrue(text.contains("10000"))
        assertTrue(text.contains("bKash"))
        assertTrue(text.contains("Add"))
    }

    @Test
    fun bareAmountCompletesPreviousStatement() {
        val result = AdvisorEngine.classify(
            "10000 tk", null, "BDT",
            previousStatement = "ajk salary peyechi bkash a"
        )
        assertEquals(AdvisorIntent.RECORD_STATEMENT, result.intent)
        assertEquals("INCOME", result.candidate!!.type)
        assertEquals(1_000_000L, result.candidate.amountMinor)
        assertEquals("Salary", result.candidate.categoryHint)
        assertEquals("bKash", result.candidate.walletHint)
        assertTrue(result.banglish)
        val hajar = AdvisorEngine.classify(
            "10 hajar add koro", null, "BDT",
            previousStatement = "ajk salary peyechi bkash a"
        )
        assertEquals(1_000_000L, hajar.candidate!!.amountMinor)
        // A fresh statement is not swallowed as the amount.
        val fresh = AdvisorEngine.classify(
            "bazar 500 tk", null, "BDT",
            previousStatement = "ajk salary peyechi bkash a"
        )
        assertEquals("EXPENSE", fresh.candidate!!.type)
        assertEquals(50_000L, fresh.candidate.amountMinor)
        assertEquals("Groceries", fresh.candidate.categoryHint)
        assertFalse(fresh.corrected)
        // A bare amount with no pending statement is not a record.
        assertNull(classify("10000 tk").candidate)
    }

    @Test
    fun incomeVerbAndWalletVariants() {
        val cases = listOf(
            "beton paichi 25000 nagad e" to "Nagad",
            "salary pelam 30000 bank account e" to "Bank",
            "bonus peyechi 5000 rocket e" to "Rocket",
            "beton dhukeche 20000 upay te" to "Upay",
            "I received my salary 45000 in cash" to "Cash",
            "বেতন পেয়েছি ৩০০০০ বিকাশে" to "bKash",
            "selary peyechi 10000 bikash e" to "bKash",
            "salary 10 hajar tk add koro" to null
        )
        for ((text, wallet) in cases) {
            val result = classify(text)
            assertEquals(text, AdvisorIntent.RECORD_STATEMENT, result.intent)
            assertEquals(text, "INCOME", result.candidate!!.type)
            assertEquals(text, wallet, result.candidate.walletHint)
        }
        assertEquals(
            1_000_000L,
            classify("salary 10 hajar tk add koro").candidate!!.amountMinor
        )
        // Salary question is still a question, not a record.
        assertEquals(AdvisorIntent.INCOME, classify("salary koto pelam?").intent)
        assertNull(classify("salary koto pelam?").candidate)
    }

    @Test
    fun addIntentAndExpenseStatements() {
        val bazar = classify("bazar 500 tk add koro")
        assertEquals("EXPENSE", bazar.candidate!!.type)
        assertEquals("Groceries", bazar.candidate.categoryHint)
        val khoroch = classify("ajk khoroch 700 tk")
        assertEquals("EXPENSE", khoroch.candidate!!.type)
        assertEquals(70_000L, khoroch.candidate.amountMinor)
        val pending = classify("bazar korechi, add koro")
        assertNull(pending.candidate)
        assertNotNull(pending.pending)
    }

    @Test
    fun memoryTeachingQueryAndForget() {
        val teach = classify("mone rekho amar salary bkash e ashe")
        assertEquals(AdvisorIntent.MEMORY, teach.intent)
        assertNotNull(teach.learned)
        val query = classify("ki mone rekhecho?")
        assertEquals(AdvisorIntent.MEMORY, query.intent)
        assertNull(query.learned)
        assertEquals(
            AdvisorIntent.FORGET_MEMORY,
            classify("memory muche dao").intent
        )
        assertEquals(
            AdvisorIntent.MEMORY,
            classify("what do you remember?").intent
        )
    }

    @Test
    fun insightIntentUsesRealAggregates() {
        val result = classify("poramorsho dao")
        assertEquals(AdvisorIntent.INSIGHT, result.intent)
        val text = answer("give me some advice")
        assertTrue(text.isNotBlank())
        assertTrue(text.contains("Budget"))
        assertTrue(text.contains("81"))
    }

    @Test
    fun learnedSalaryWalletFillsCandidateAndPending() {
        val memory = AiMemory(
            salaryWalletHint = "Nagad",
            salaryAmountMinor = 2_500_000,
            salaryCount = 2
        )
        val result = AdvisorEngine.classify(
            "salary peyechi 25000", null, "BDT", memory = memory
        )
        assertEquals("Nagad", result.candidate!!.walletHint)
        val pending = AdvisorEngine.classify(
            "ajk salary peyechi", null, "BDT", memory = memory
        )
        assertEquals("Nagad", pending.pending!!.walletHint)
        assertEquals(2_500_000L, pending.pending.usualAmountMinor)
        val text = AdvisorEngine.answer(
            facts(), pending, false, 0, memory
        )
        assertTrue(text.contains("25000"))
    }

    // -------------------------------------- screenshot 2026-12-21 cases

    @Test
    fun screenshotKiKhobrIsSmalltalk() {
        val result = classify("ki khobr?")
        assertEquals(AdvisorIntent.SMALLTALK, result.intent)
        assertEquals(AdvisorSmalltalk.HOW_ARE_YOU, result.smalltalk)
        assertTrue(result.banglish)
        val text = answer("ki khobr?")
        assertTrue(text.contains("valo achi"))
        assertTrue(text.contains("Apni kemon achen"))
        assertTrue(text.length < 220)
        assertEquals(
            AdvisorSmalltalk.HOW_ARE_YOU,
            classify("kemon acho?").smalltalk
        )
        assertEquals(
            AdvisorSmalltalk.HOW_ARE_YOU,
            classify("ki obostha?").smalltalk
        )
        // Smalltalk plus a real question answers the question.
        assertEquals(
            AdvisorIntent.BUDGET,
            classify("ki khobor, budget koto baki?").intent
        )
    }

    @Test
    fun smalltalkRepliesAreConversational() {
        val fine = classify("ami valo achi")
        assertEquals(AdvisorIntent.SMALLTALK, fine.intent)
        assertEquals(AdvisorSmalltalk.IM_FINE, fine.smalltalk)
        assertTrue(answer("ami valo achi").contains("valo laglo"))
        assertEquals(
            AdvisorSmalltalk.IM_FINE,
            classify("valo achi, alhamdulillah").smalltalk
        )
        assertEquals(
            AdvisorSmalltalk.THANKS,
            classify("dhonnobad").smalltalk
        )
        assertTrue(answer("dhonnobad").contains("Welcome"))
        assertEquals(
            AdvisorSmalltalk.BYE,
            classify("allah hafez").smalltalk
        )
        assertEquals(
            AdvisorSmalltalk.ACK,
            classify("accha").smalltalk
        )
        assertEquals(AdvisorIntent.GREETING, classify("hi").intent)
        assertEquals(AdvisorIntent.GREETING, classify("hello").intent)
    }

    @Test
    fun languageQuestionAnswersYesInBanglish() {
        // Screenshot 2026-12-23: "Bangla bolte paro?" used to
        // fall through to UNKNOWN ("bujhte pari nai").
        val result = classify("Bangla bolte paro ?")
        assertEquals(AdvisorIntent.SMALLTALK, result.intent)
        assertEquals(
            AdvisorSmalltalk.LANGUAGE_ABILITY, result.smalltalk
        )
        assertTrue(result.banglish)
        val text = answer("Bangla bolte paro ?")
        assertTrue(text.contains("Hya, ami Bangla bolte pari"))
        assertFalse(text.contains("bujhte pari nai"))
        for (q in listOf(
            "banglay bolo", "bangla bujho?",
            "tumi ki bangla te kotha bolte paro"
        )) {
            assertEquals(
                q, AdvisorSmalltalk.LANGUAGE_ABILITY,
                classify(q).smalltalk
            )
        }
        // Asked in English, answered in English.
        val en = classify("can you speak Bangla?")
        assertEquals(
            AdvisorSmalltalk.LANGUAGE_ABILITY, en.smalltalk
        )
        assertFalse(en.banglish)
        assertTrue(
            answer("can you speak Bangla?")
                .contains("Yes, I can speak Bangla")
        )
        // Bangla script is answered in Bangla script.
        val bn = classify("বাংলা বলতে পারো?")
        assertEquals(
            AdvisorSmalltalk.LANGUAGE_ABILITY, bn.smalltalk
        )
        assertTrue(bn.banglaScript)
        assertTrue(
            answer("বাংলা বলতে পারো?").contains("হ্যাঁ")
        )
        // Name / identity smalltalk, in Banglish.
        assertEquals(
            AdvisorSmalltalk.NAME,
            classify("tomar nam ki?").smalltalk
        )
        assertTrue(
            answer("tomar nam ki?")
                .contains("Ami apnar HisabNest advisor")
        )
        assertEquals(
            AdvisorSmalltalk.IDENTITY,
            classify("tumi ke?").smalltalk
        )
        // Banglish greetings reply in Banglish.
        for (q in listOf(
            "assalamu alaikum", "salam", "shuvo sokal"
        )) {
            val g = classify(q)
            assertEquals(q, AdvisorIntent.GREETING, g.intent)
            assertTrue(q, g.banglish)
        }
        assertTrue(
            answer("assalamu alaikum").contains("Ajke")
        )
    }

    @Test
    fun screenshotSalary10kIsTenThousand() {
        val result = classify(
            "ami ajk salary peyechi 10k tk eita bkash a add koro"
        )
        assertEquals(AdvisorIntent.RECORD_STATEMENT, result.intent)
        val candidate = result.candidate!!
        assertEquals("INCOME", candidate.type)
        assertEquals(1_000_000L, candidate.amountMinor)
        assertEquals("Salary", candidate.categoryHint)
        assertEquals("bKash", candidate.walletHint)
        val text = answer(
            "ami ajk salary peyechi 10k tk eita bkash a add koro"
        )
        assertTrue(text.contains("10000"))
        assertFalse(text.contains("10.00"))
    }

    @Test
    fun scaledAmountShapes() {
        val cases = mapOf(
            "salary peyechi 10 k tk bkash a" to 1_000_000L,
            "salary peyechi 1.5k tk" to 150_000L,
            "bazar korechi 2.5k tk" to 250_000L,
            "basha vara dilam 10 hajar taka" to 1_000_000L,
            "salary pelam 10 thousand taka" to 1_000_000L,
            "salary pelam 1 lakh taka" to 10_000_000L,
            "salary pelam 1.5 lakh taka" to 15_000_000L,
            "বেতন পেয়েছি ১০ হাজার টাকা বিকাশে" to 1_000_000L
        )
        for ((text, amount) in cases) {
            val result = classify(text)
            assertEquals(text, AdvisorIntent.RECORD_STATEMENT, result.intent)
            assertEquals(text, amount, result.candidate!!.amountMinor)
        }
        // "10 kg" is a weight, never ten thousand taka.
        assertEquals(
            1_000L,
            AiAmountScale.multiplierAfter("k tk")
        )
        assertEquals(1L, AiAmountScale.multiplierAfter("kg chal"))
        assertEquals(1L, AiAmountScale.multiplierAfter("km"))
    }

    @Test
    fun screenshotCorrectionUpdatesPreviousAmount() {
        val previous =
            "ami ajk salary peyechi 10k tk eita bkash a add koro"
        val result = AdvisorEngine.classify(
            "10tk na 10000 tk", null, "BDT",
            previousStatement = previous
        )
        assertEquals(AdvisorIntent.RECORD_STATEMENT, result.intent)
        assertTrue(result.corrected)
        val candidate = result.candidate!!
        assertEquals("INCOME", candidate.type)
        assertEquals(1_000_000L, candidate.amountMinor)
        assertEquals("Salary", candidate.categoryHint)
        assertEquals("bKash", candidate.walletHint)
        val text = AdvisorEngine.answer(facts(), result, false, 0)
        assertTrue(text.contains("Thik kore dilam"))
        assertTrue(text.contains("10000"))
    }

    @Test
    fun correctionVariants() {
        val previous = "ajk salary peyechi bkash a"
        for (correction in listOf(
            "na, 10 hajar", "sorry 10000 tk", "10000 hobe",
            "vul hoyeche, 10k tk", "10 na 10000"
        )) {
            val result = AdvisorEngine.classify(
                correction, null, "BDT",
                previousStatement = previous
            )
            assertEquals(
                correction,
                AdvisorIntent.RECORD_STATEMENT, result.intent
            )
            assertTrue(correction, result.corrected)
            assertEquals(
                correction, 1_000_000L,
                result.candidate!!.amountMinor
            )
            assertEquals(correction, "bKash", result.candidate.walletHint)
        }
        // No previous statement: a correction alone is no record.
        assertNull(classify("10tk na 10000 tk").candidate)
        // A budget request is not a salary correction.
        val budget = AdvisorEngine.classify(
            "budget 5000 hobe", null, "BDT",
            previousStatement = previous
        )
        assertFalse(budget.corrected)
    }

    @Test
    fun correctionTargetsNamedOlderProposalNotLatestLoan() {
        // Exact screenshot sequence: salary proposal first,
        // then two loan proposals, then a correction naming
        // the salary. It must correct the salary (10 -> 10k),
        // never merge into the latest loan.
        val proposals = listOf(
            "add 10 bkash salary",
            "500 taka dhar niyechi jihad er theke",
            "5000 tk dhar diyechi Imran er kache"
        )
        val correction = "age je add 10 bkash salary oita 10k hobe"
        val target = AdvisorEngine.targetedPreviousStatement(
            correction, proposals
        )
        assertEquals(proposals[0], target)
        val result = AdvisorEngine.classify(
            correction, null, "BDT", previousStatement = target
        )
        assertTrue(result.corrected)
        val candidate = result.candidate!!
        assertEquals("INCOME", candidate.type)
        assertEquals(1_000_000L, candidate.amountMinor)
        assertEquals("Salary", candidate.categoryHint)
        assertEquals("bKash", candidate.walletHint)
        assertNull(candidate.loanKind)

        // "na salary 10 k" also targets the salary proposal.
        val restated = AdvisorEngine.classify(
            "na salary 10 k", null, "BDT",
            previousStatement = AdvisorEngine
                .targetedPreviousStatement(
                    "na salary 10 k", proposals
                )
        )
        assertEquals("INCOME", restated.candidate!!.type)
        assertEquals(1_000_000L, restated.candidate.amountMinor)
        assertEquals("Salary", restated.candidate.categoryHint)

        // A correction naming a person targets that loan.
        assertEquals(
            proposals[2],
            AdvisorEngine.targetedPreviousStatement(
                "Imran er ta 6000 hobe", proposals
            )
        )
        // Naming nothing distinguishing keeps the latest.
        assertEquals(
            proposals[2],
            AdvisorEngine.targetedPreviousStatement(
                "abar dao", proposals
            )
        )
    }

    @Test
    fun repeatRequestShowsProposalAgain() {
        // "add option ashe ni abar dao" after the corrected
        // salary: same Salary 10000 bKash card again, never a
        // fresh expense asking for the amount.
        val previous =
            "add 10 bkash salary age je add 10 bkash salary " +
                "oita 10k hobe na salary 10 k"
        for (request in listOf(
            "add option ashe ni abar dao",
            "abar dao",
            "abar dekhao"
        )) {
            val result = AdvisorEngine.classify(
                request, null, "BDT",
                previousStatement = previous
            )
            assertEquals(
                request,
                AdvisorIntent.RECORD_STATEMENT, result.intent
            )
            assertTrue(request, result.repeated)
            assertNull(request, result.pending)
            val candidate = result.candidate!!
            assertEquals(request, "INCOME", candidate.type)
            assertEquals(request, 1_000_000L, candidate.amountMinor)
            assertEquals(request, "Salary", candidate.categoryHint)
            assertEquals(request, "bKash", candidate.walletHint)
            val text = AdvisorEngine.answer(facts(), result, false, 0)
            assertTrue(request, text.contains("Abar dilam"))
            assertTrue(request, text.contains("10000"))
            assertFalse(request, text.contains("Koto taka"))
        }
        // No proposal to repeat: no invented record.
        assertNull(classify("add option ashe ni abar dao").candidate)
    }

    @Test
    fun walletCorrectionKeepsSalaryIncomeContext() {
        // Exact screenshot conversation: salary statement, bare
        // amount, then a wallet correction. The correction must
        // keep Salary income + 22000 and only set bKash; it must
        // never become an expense or ask the amount again.
        val pending = classify("ami ajk beton peyechi")
        assertEquals("INCOME", pending.pending!!.type)
        assertEquals("Salary", pending.pending.categoryHint)

        val completed = AdvisorEngine.classify(
            "22k", null, "BDT",
            previousStatement = "ami ajk beton peyechi"
        )
        assertEquals("INCOME", completed.candidate!!.type)
        assertEquals(2_200_000L, completed.candidate.amountMinor)

        for (correction in listOf(
            "nah bkash a add koro", "bkash a add koro",
            "na, bkash e", "nah bkash a"
        )) {
            val result = AdvisorEngine.classify(
                correction, null, "BDT",
                previousStatement = "ami ajk beton peyechi 22k"
            )
            assertEquals(
                correction,
                AdvisorIntent.RECORD_STATEMENT, result.intent
            )
            assertTrue(correction, result.corrected)
            assertNull(correction, result.pending)
            val candidate = result.candidate!!
            assertEquals(correction, "INCOME", candidate.type)
            assertEquals(correction, 2_200_000L, candidate.amountMinor)
            assertEquals(correction, "Salary", candidate.categoryHint)
            assertEquals(correction, "bKash", candidate.walletHint)
            val text = AdvisorEngine.answer(
                facts(walletCount = 0), result, false, 0
            )
            assertTrue(correction, text.contains("22000"))
            assertTrue(correction, text.contains("Salary"))
            assertTrue(correction, text.contains("bKash"))
            assertFalse(correction, text.contains("Koto taka"))
            assertFalse(correction, text.contains("khoroch"))
        }
        // Wallet correction before the amount: pending keeps
        // Salary income and gains bKash, still asking amount.
        val early = AdvisorEngine.classify(
            "nah bkash a add koro", null, "BDT",
            previousStatement = "ami ajk beton peyechi"
        )
        assertEquals("INCOME", early.pending!!.type)
        assertEquals("Salary", early.pending.categoryHint)
        assertEquals("bKash", early.pending.walletHint)
        // Creating a wallet stays an action, not a correction.
        val create = AdvisorEngine.classify(
            "bkash wallet add koro", null, "BDT",
            previousStatement = "ami ajk beton peyechi 22k"
        )
        assertEquals(AdvisorIntent.ACTION, create.intent)
    }

    @Test
    fun screenshotSalary40000HajarThenBkashCorrection() {
        // Exact screenshot conversation: "ami ajk salary
        // peyechi" -> "40000 hajar" -> "bkash a peyechi taka ta".
        // 40000 hajar is 40000 (not 40,000,000), and the bKash
        // correction keeps amount + Salary, switching only the
        // wallet to the permission card - no amount re-ask.
        val pending = classify("ami ajk salary peyechi")
        assertEquals("INCOME", pending.pending!!.type)
        assertEquals("Salary", pending.pending.categoryHint)

        val completed = AdvisorEngine.classify(
            "40000 hajar", null, "BDT",
            previousStatement = "ami ajk salary peyechi"
        )
        assertNull(completed.pending)
        assertEquals("INCOME", completed.candidate!!.type)
        assertEquals(4_000_000L, completed.candidate.amountMinor)
        assertEquals("Salary", completed.candidate.categoryHint)

        // Small number still scales the same way.
        val small = AdvisorEngine.classify(
            "40 hajar", null, "BDT",
            previousStatement = "ami ajk salary peyechi"
        )
        assertEquals(4_000_000L, small.candidate!!.amountMinor)

        for (correction in listOf(
            "bkash a peyechi taka ta",
            "bkash a salary peyechi",
            "taka ta bkash a peyechi"
        )) {
            val result = AdvisorEngine.classify(
                correction, null, "BDT",
                previousStatement =
                    "ami ajk salary peyechi 40000 hajar"
            )
            assertEquals(
                correction,
                AdvisorIntent.RECORD_STATEMENT, result.intent
            )
            assertTrue(correction, result.corrected)
            assertNull(correction, result.pending)
            val candidate = result.candidate!!
            assertEquals(correction, "INCOME", candidate.type)
            assertEquals(
                correction, 4_000_000L, candidate.amountMinor
            )
            assertEquals(
                correction, "Salary", candidate.categoryHint
            )
            assertEquals(correction, "bKash", candidate.walletHint)
            val text = AdvisorEngine.answer(
                facts(walletCount = 0), result, false, 0
            )
            assertTrue(correction, text.contains("40000"))
            assertFalse(correction, text.contains("40000000"))
            assertTrue(correction, text.contains("bKash"))
            assertTrue(correction, text.contains("Allow"))
            assertFalse(correction, text.contains("Amount koto"))
        }
        // A fresh item statement is not swallowed as a correction.
        val fresh = AdvisorEngine.classify(
            "bkash a bazar korechi 500", null, "BDT",
            previousStatement = "ami ajk salary peyechi 40000 hajar"
        )
        assertFalse(fresh.corrected)
        assertEquals(50_000L, fresh.candidate!!.amountMinor)
    }

    @Test
    fun noWalletAnswerOffersPermissionCard() {
        val empty = facts(walletCount = 0)
        val text = answer(
            "ami ajk salary peyechi 10k tk eita bkash a add koro",
            facts = empty
        )
        assertTrue(text.contains("10000"))
        assertTrue(text.contains("Allow"))
        assertTrue(text.contains("wallet baniye"))
    }

    // -------------------------------------- Banglish depth (2026-12-22)

    @Test
    fun banglishVariantStatements() {
        val kharcha = classify("ajke bazar e kharcha holo 500 taka")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, kharcha.intent)
        assertEquals("EXPENSE", kharcha.candidate!!.type)
        assertEquals(50_000L, kharcha.candidate!!.amountMinor)
        assertEquals("Groceries", kharcha.candidate!!.categoryHint)

        val peyesi = classify("beton peyesi 30000 taka")
        assertEquals("INCOME", peyesi.candidate!!.type)
        assertEquals("Salary", peyesi.candidate!!.categoryHint)

        val disi = classify("rahim ke 2000 taka disi")
        assertEquals("EXPENSE", disi.candidate!!.type)
        assertEquals(200_000L, disi.candidate!!.amountMinor)

        val pathaisi = classify("bkash e 1000 taka pathaisi")
        assertEquals("EXPENSE", pathaisi.candidate!!.type)
        assertEquals("bKash", pathaisi.candidate!!.walletHint)

        val ber = classify("bank theke 5000 taka ber hoyeche")
        assertEquals("EXPENSE", ber.candidate!!.type)
        assertEquals("Bank", ber.candidate!!.walletHint)

        val ferotIn = classify("ferot pelam 700 taka")
        assertEquals("INCOME", ferotIn.candidate!!.type)
        assertEquals("Refund", ferotIn.candidate!!.categoryHint)

        // Cashback is income in the Cashback category, and
        // its "cash" prefix is not the Cash wallet.
        val cashback = classify("bkash cashback pelam 15 taka")
        assertEquals("INCOME", cashback.candidate!!.type)
        assertEquals(1_500L, cashback.candidate!!.amountMinor)
        assertEquals("Cashback", cashback.candidate!!.categoryHint)
        assertEquals("bKash", cashback.candidate!!.walletHint)

        val ferotOut = classify("ferot dilam 700 taka")
        assertEquals("EXPENSE", ferotOut.candidate!!.type)

        val dhar = classify("dhar nilam 10000 taka")
        assertEquals("TRANSFER", dhar.candidate!!.type)
        assertEquals("IN", dhar.candidate!!.flowDirection)

        val rent = classify("basha vara dilam 12000 taka")
        assertEquals("Rent", rent.candidate!!.categoryHint)

        val fare = classify("rickshaw vara 60 taka")
        assertEquals("Transport", fare.candidate!!.categoryHint)

        val internet = classify("internet bill dilam 1200 taka")
        assertEquals("Internet", internet.candidate!!.categoryHint)

        // Fuzzy matching must not conflate near-spellings:
        // interest is not internet, lunch is not launch.
        val interest = classify("interest pelam 500 taka")
        assertEquals("Interest", interest.candidate!!.categoryHint)
        val lunch = classify("lunch 300 taka")
        assertEquals("Food & Dining", lunch.candidate!!.categoryHint)
        val launch = classify("launch vara 400 taka")
        assertEquals("Transport", launch.candidate!!.categoryHint)

        val ricarge = classify("ricarge korlam 100 taka")
        assertEquals("Mobile recharge", ricarge.candidate!!.categoryHint)

        val dhukse = classify("salary dhukse bkash e 25000")
        assertEquals("INCOME", dhukse.candidate!!.type)
        assertEquals("bKash", dhukse.candidate!!.walletHint)
    }

    @Test
    fun mixedBanglaScriptAndEnglishStatements() {
        val mixed = classify("bkash এ salary পেয়েছি 20000")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, mixed.intent)
        assertEquals("INCOME", mixed.candidate!!.type)
        assertEquals("Salary", mixed.candidate!!.categoryHint)

        val recharge = classify("আজকে recharge করলাম 100 টাকা")
        assertEquals("EXPENSE", recharge.candidate!!.type)
        assertEquals(
            "Mobile recharge", recharge.candidate!!.categoryHint
        )

        val rent = classify("ভাড়া দিলাম ১২০০০ টাকা")
        assertEquals("EXPENSE", rent.candidate!!.type)
        assertEquals(1_200_000L, rent.candidate!!.amountMinor)
        assertEquals("Rent", rent.candidate!!.categoryHint)
    }

    @Test
    fun relativeDateStatementsCarryDate() {
        val yesterday = java.time.LocalDate.now().minusDays(1)
        val result = classify("gotokal bazar 500 taka")
        assertEquals(AdvisorPeriod.YESTERDAY, result.period)
        assertEquals(
            yesterday.toEpochDay() * 24L * 60L * 60L * 1000L,
            result.candidate!!.dateMillis
        )
        val tomorrow = java.time.LocalDate.now().plusDays(1)
        val bill = classify("agamikal internet bill 1200 taka")
        assertEquals(
            tomorrow.toEpochDay() * 24L * 60L * 60L * 1000L,
            bill.candidate!!.dateMillis
        )
    }

    @Test
    fun relativePeriodQuestions() {
        val yesterday = classify("gotokal koto khoroch holo?")
        assertEquals(AdvisorIntent.SPENDING, yesterday.intent)
        assertEquals(AdvisorPeriod.YESTERDAY, yesterday.period)

        val withData = AdvisorEngine.answer(
            facts().copy(
                yesterdayIncomeMinor = 0L,
                yesterdayExpenseMinor = 32_000L
            ),
            yesterday, false, 0
        )
        assertTrue(withData.contains("320"))

        // No yesterday aggregates provided: honest, not cycle data.
        val withoutData = AdvisorEngine.answer(
            facts(), yesterday, false, 0
        )
        assertTrue(
            withoutData.contains("Gotokaler") ||
                withoutData.contains("yesterday")
        )

        assertEquals(
            AdvisorPeriod.WEEK,
            classify("last week koto khoroch?").period
        )
        assertEquals(
            AdvisorPeriod.WEEK,
            classify("goto soptah koto khoroch?").period
        )
    }

    @Test
    fun multiItemMessageParsesEveryItem() {
        val result = classify(
            "bazar 500, recharge 100, rickshaw vara 60"
        )
        assertEquals(AdvisorIntent.RECORD_STATEMENT, result.intent)
        assertEquals(3, result.candidates.size)
        assertEquals(50_000L, result.candidates[0].amountMinor)
        assertEquals(10_000L, result.candidates[1].amountMinor)
        assertEquals(6_000L, result.candidates[2].amountMinor)
        assertEquals(
            result.candidates[0].amountMinor,
            result.candidate!!.amountMinor
        )
        val text = AdvisorEngine.answer(facts(), result, false, 0)
        assertTrue(text.contains("660"))
        assertTrue(
            text.contains("save hoy nai") ||
                text.contains("Nothing is saved")
        )
    }

    @Test
    fun shortVoiceCommandsUseSameParser() {
        assertEquals(
            AdvisorIntent.BALANCE, classify("balance koto").intent
        )
        val today = classify("ajker khoroch")
        assertEquals(AdvisorIntent.SPENDING, today.intent)
        assertEquals(AdvisorPeriod.TODAY, today.period)

        val bazar = classify("500 taka bazar")
        assertEquals(AdvisorIntent.RECORD_STATEMENT, bazar.intent)
        assertEquals("Groceries", bazar.candidate!!.categoryHint)

        // Spelled-out Bangla amounts, as speech-to-text writes them.
        val pachsho = classify("pachsho taka bazar")
        assertEquals(50_000L, pachsho.candidate!!.amountMinor)
        val hajar = classify("ek hajar taka dilam")
        assertEquals("EXPENSE", hajar.candidate!!.type)
        assertEquals(100_000L, hajar.candidate!!.amountMinor)

        assertEquals(
            AdvisorIntent.BUDGET, classify("budget koto baki").intent
        )
    }

    @Test
    fun suggestionTriggersAndAnswers() {
        // "How much is my savings" is the savings amount/rate
        // question; only an explicit suggestion ask is INSIGHT.
        assertEquals(
            AdvisorIntent.SAVINGS,
            classify("amar sanchoy koto?").intent
        )
        assertEquals(
            AdvisorIntent.INSIGHT, classify("suggestion dao").intent
        )
        val top = classify("kothay beshi khoroch hocche?")
        assertEquals(AdvisorIntent.TOP_CATEGORY, top.intent)
        val topText = AdvisorEngine.answer(facts(), top, false, 0)
        assertTrue(topText.contains("Groceries"))
        assertTrue(topText.contains("1200"))

        val saveText = answer("amar sanchoy koto?")
        assertTrue(saveText.contains("Groceries"))
    }

    @Test
    fun insightSpikeWeekendRecurringAndMemoryRecall() {
        val rich = facts().copy(
            budgetLimitMinor = null,
            prevTopCategories = listOf("Groceries" to 600_000L),
            weekendExpenseMinor = 1_500_000L,
            recurringExpenseMinor = 600_000L
        )
        val text = AdvisorEngine.answer(
            rich, classify("suggestion dao"), false, 0
        )
        assertTrue(text.contains("Groceries"))
        assertTrue(text.contains("100.0%"))
        assertTrue(text.contains("Weekends"))

        val memory = AiMemory(
            salaryDayOfMonth = 5,
            salaryWalletHint = "bKash"
        )
        val recalled = AdvisorEngine.answer(
            facts(), classify("give me advice"), false, 0, memory
        )
        assertTrue(recalled.contains("day 5"))
    }

    @Test
    fun secretTeachingIsRefused() {
        val result = classify("mone rekho amar pin 1234")
        assertEquals(AdvisorIntent.MEMORY, result.intent)
        val text = AdvisorEngine.answer(facts(), result, false, 0)
        assertFalse(text.contains("1234"))
        assertTrue(
            text.contains("rakhi na") ||
                text.contains("will not store")
        )
    }


    // ---------------- context merge / new patterns (2026-12-22)

    @Test
    fun salaryChiloMergesIntoOneProposal() {
        // Exact user flow: "30k cash a add koro" (no Cash wallet
        // yet, create-wallet proposal), then "30k cash salary
        // chilo". The follow-up must merge into ONE corrected
        // Salary income proposal, not a second fresh record.
        val previous = "30k cash a add koro"
        for (followUp in listOf(
            "30k cash salary chilo", "salary chilo",
            "30k cash salary"
        )) {
            val result = AdvisorEngine.classify(
                followUp, null, "BDT",
                previousStatement = previous
            )
            assertEquals(
                followUp,
                AdvisorIntent.RECORD_STATEMENT, result.intent
            )
            assertTrue(followUp, result.corrected)
            assertNull(followUp, result.pending)
            val candidate = result.candidate!!
            assertEquals(followUp, "INCOME", candidate.type)
            assertEquals(followUp, 3_000_000L, candidate.amountMinor)
            assertEquals(followUp, "Salary", candidate.categoryHint)
            assertEquals(followUp, "Cash", candidate.walletHint)
        }
        // Type-only correction keeps amount and wallet.
        val typeOnly = AdvisorEngine.classify(
            "nah income chilo", null, "BDT",
            previousStatement = previous
        )
        assertTrue(typeOnly.corrected)
        assertEquals("INCOME", typeOnly.candidate!!.type)
        assertEquals(3_000_000L, typeOnly.candidate.amountMinor)
        assertEquals("Cash", typeOnly.candidate.walletHint)
        // Exact restatement is one proposal, not a duplicate.
        val duplicate = AdvisorEngine.classify(
            "salary peyechi 30000 bkash", null, "BDT",
            previousStatement = "salary peyechi 30000 bkash"
        )
        assertTrue(duplicate.corrected)
        assertEquals(3_000_000L, duplicate.candidate!!.amountMinor)
        // Pending statement completed by a corrected restatement.
        val completed = AdvisorEngine.classify(
            "30k cash salary chilo", null, "BDT",
            previousStatement = "ami ajk beton peyechi"
        )
        assertTrue(completed.corrected)
        assertEquals("INCOME", completed.candidate!!.type)
        assertEquals("Salary", completed.candidate.categoryHint)
        assertEquals("Cash", completed.candidate.walletHint)
        assertEquals(3_000_000L, completed.candidate.amountMinor)
    }

    @Test
    fun categoryAndDateOnlyCorrectionsMerge() {
        val category = AdvisorEngine.classify(
            "medicine chilo", null, "BDT",
            previousStatement = "500 taka khoroch"
        )
        assertTrue(category.corrected)
        assertEquals("EXPENSE", category.candidate!!.type)
        assertEquals(50_000L, category.candidate.amountMinor)
        assertEquals("Medicine", category.candidate.categoryHint)

        val dated = AdvisorEngine.classify(
            "gotokal chilo", null, "BDT",
            previousStatement = "bazar 500 taka"
        )
        assertTrue(dated.corrected)
        assertEquals(AdvisorPeriod.YESTERDAY, dated.period)
        assertEquals("Groceries", dated.candidate!!.categoryHint)
        assertEquals(
            java.time.LocalDate.now().minusDays(1)
                .toEpochDay() * 24L * 60L * 60L * 1000L,
            dated.candidate.dateMillis
        )

        // A fresh item with its own category and no correction
        // marker stays a fresh record, even at the same amount.
        val fresh = AdvisorEngine.classify(
            "recharge 100 taka", null, "BDT",
            previousStatement = "bazar 100 taka"
        )
        assertFalse(fresh.corrected)
        assertEquals(
            "Mobile recharge", fresh.candidate!!.categoryHint
        )
        // A different amount is a fresh record too.
        val different = AdvisorEngine.classify(
            "medicine kinechi 700 taka", null, "BDT",
            previousStatement = "bazar 500 taka"
        )
        assertFalse(different.corrected)
        assertEquals(70_000L, different.candidate!!.amountMinor)
        assertEquals("Medicine", different.candidate.categoryHint)
    }

    @Test
    fun naahNegationCorrections() {
        val wallet = AdvisorEngine.classify(
            "naah bkash a add koro", null, "BDT",
            previousStatement = "ami ajk beton peyechi 22k"
        )
        assertTrue(wallet.corrected)
        assertEquals("INCOME", wallet.candidate!!.type)
        assertEquals("Salary", wallet.candidate.categoryHint)
        assertEquals("bKash", wallet.candidate.walletHint)
        assertEquals(2_200_000L, wallet.candidate.amountMinor)

        val amount = AdvisorEngine.classify(
            "naah, 10 hajar", null, "BDT",
            previousStatement = "ajk salary peyechi bkash a"
        )
        assertTrue(amount.corrected)
        assertEquals(1_000_000L, amount.candidate!!.amountMinor)
        assertEquals("bKash", amount.candidate.walletHint)
    }

    @Test
    fun newBanglishVerbsCategoriesAndAliases() {
        // text, type, amountMinor, category, wallet (optional)
        val cases = listOf<List<Any?>>(
            listOf("bikri korechi 5000 taka", "INCOME", 500_000L, "Business"),
            listOf("loan nilam 10000 taka", "TRANSFER", 1_000_000L, "Loan received"),
            // Screenshot case: borrowing is money IN, never -3000.
            listOf(
                "add kore dao shihab er theke 3000 taka dhar niyechi",
                "TRANSFER", 300_000L, "Loan received"
            ),
            listOf("dhar nisi 3000 taka", "TRANSFER", 300_000L, "Loan received"),
            listOf("borrowed 3000 taka", "TRANSFER", 300_000L, "Loan received"),
            // Repaying is money OUT; lending out, getting back in.
            listOf(
                "shihab ke dhar porishodh korechi 3000 taka",
                "TRANSFER", 300_000L, "Loan payment"
            ),
            listOf("dhar ferot dilam 3000 taka", "TRANSFER", 300_000L, "Loan payment"),
            listOf("rahim ke dhar diyechi 2000 taka", "TRANSFER", 200_000L, "Loan given"),
            listOf("dhar ferot pelam 2000 taka", "TRANSFER", 200_000L, "Loan returned"),
            listOf("shodh korechi 3000 taka", "TRANSFER", 300_000L, "Loan payment"),
            listOf("loan payment korechi 3000 taka", "TRANSFER", 300_000L, "Loan payment"),
            listOf("loan payment dilam 3000 taka", "TRANSFER", 300_000L, "Loan payment"),
            listOf("rahim dhar ferot diyeche 2000 taka", "TRANSFER", 200_000L, "Loan returned"),
            listOf("basha bhara diyechi 12000 taka", "EXPENSE", 1_200_000L, "Rent"),
            listOf("school fee dilam 2000 taka", "EXPENSE", 200_000L, "Education"),
            listOf("osudh kinlam 350 taka", "EXPENSE", 35_000L, "Medicine"),
            listOf("chal kinlam 800 taka", "EXPENSE", 80_000L, "Groceries"),
            listOf("desco bill dilam 1500 taka", "EXPENSE", 150_000L, "Electricity"),
            listOf("gas bill dilam 900 taka", "EXPENSE", 90_000L, "Gas"),
            listOf("train ticket kinlam 450 taka", "EXPENSE", 45_000L, "Transport"),
            listOf("gari vara dilam 600 taka", "EXPENSE", 60_000L, "Transport"),
            listOf(
                "mobile bill dilam 700 taka", "EXPENSE", 70_000L,
                "Mobile recharge"
            ),
            listOf(
                "nogod e bazar 500 taka", "EXPENSE", 50_000L,
                "Groceries", "Cash"
            ),
            listOf(
                "b-kash e salary peyechi 20000", "INCOME",
                2_000_000L, "Salary", "bKash"
            ),
            listOf("der hajar taka bazar", "EXPENSE", 150_000L, "Groceries"),
            listOf(
                "arai lakh taka salary peyechi", "INCOME",
                25_000_000L, "Salary"
            )
        )
        for (case in cases) {
            val text = case[0] as String
            val result = classify(text)
            assertEquals(
                text,
                AdvisorIntent.RECORD_STATEMENT, result.intent
            )
            val candidate = result.candidate!!
            assertEquals(text, case[1], candidate.type)
            assertEquals(text, case[2], candidate.amountMinor)
            assertEquals(text, case[3], candidate.categoryHint)
            if (case.size > 4) {
                assertEquals(text, case[4], candidate.walletHint)
            }
        }
    }

    @Test
    fun everyMoneyAnswerListsItsBreakdown() {
        val detailed = facts().copy(
            incomeSources = mapOf(
                AdvisorPeriod.CYCLE to listOf(
                    "Salary" to 4_000_000L,
                    "Bonus" to 1_000_000L
                )
            ),
            expenseBreakdown = mapOf(
                AdvisorPeriod.CYCLE to listOf(
                    ExpenseDetail("Groceries", "Bazar", 1_200_000),
                    ExpenseDetail("Transport", "Bus", 600_000)
                )
            ),
            walletDetails = listOf(
                AdvisorDetailLine("Cash", 500_000, "cash"),
                AdvisorDetailLine("bKash", 734_500, "mfs")
            ),
            budgetDetails = listOf(
                AdvisorDetailLine(
                    "Monthly", 3_250_000,
                    "limit 40000.00 BDT, left 7500.00 BDT"
                )
            ),
            goalDetails = listOf(
                AdvisorDetailLine(
                    "Bike", 800_000, "target 20000.00 BDT"
                )
            ),
            debtDetails = listOf(
                AdvisorDetailLine(
                    "Bank (loan taken)", 1_500_000,
                    "principal 20000.00 BDT"
                )
            ),
            billDetails = listOf(
                AdvisorDetailLine(
                    "Electricity", 150_000, "due in 2 day(s)"
                )
            ),
            dpsDetails = listOf(
                AdvisorDetailLine(
                    "City Bank (DPS)", 500_000, "60 months"
                )
            ),
            weekendBreakdown = listOf(
                ExpenseDetail("Food & Dining", "Cha", 50_000)
            )
        )
        val income = answer(
            "ei cycle e ay koto?", facts = detailed
        )
        assertTrue(income.contains("Ay er details:"))
        assertTrue(income.contains("Salary"))
        assertTrue(income.contains("Bonus"))
        assertTrue(income.contains("Khoroch er details:"))
        val balance = answer(
            "amar balance koto?", facts = detailed
        )
        assertTrue(balance.contains("Cash"))
        assertTrue(balance.contains("bKash"))
        val budget = answer(
            "budget koto baki?", facts = detailed
        )
        assertTrue(budget.contains("Budget er details:"))
        assertTrue(budget.contains("Monthly"))
        val goals = answer(
            "amar goal er obostha ki?", facts = detailed
        )
        assertTrue(goals.contains("Bike"))
        val debts = answer(
            "amar loan koto baki?", facts = detailed
        )
        assertTrue(debts.contains("Bank (loan taken)"))
        val bills = answer(
            "bill koto baki?", facts = detailed
        )
        assertTrue(bills.contains("Electricity"))
        val savings = answer(
            "amar sanchoy koto?", facts = detailed
        )
        assertTrue(savings.contains("City Bank (DPS)"))
    }
}
