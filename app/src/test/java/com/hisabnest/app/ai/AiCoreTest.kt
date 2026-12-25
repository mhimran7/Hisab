package com.hisabnest.app.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * M9 tests (kit 5.16): strict JSON validation of model output, the
 * on-device Bangladesh text parser, aggregates-only advisor context,
 * and exact JSON-number to minor-unit conversion.
 */
class AiCoreTest {

    // ---- Text-record JSON validation ----

    @Test
    fun textRecordsValid() {
        val records = AiJsonValidator.parseTextRecords(
            """
            {"records":[{"type":"EXPENSE","amount":500.50,"currency":"BDT",
            "merchantOrPayee":"Agora","date":"2026-12-20",
            "walletHint":"bKash","categoryHint":"Groceries","note":"bazar"}]}
            """.trimIndent(),
            "BDT"
        )
        assertEquals(1, records.size)
        assertEquals("EXPENSE", records[0].type)
        assertEquals(50050L, records[0].amountMinor)
        assertEquals("Agora", records[0].merchantOrPayee)
        assertEquals("GEMINI", records[0].source)
    }

    @Test
    fun textRecordsNullOptionalsAndEmpty() {
        val records = AiJsonValidator.parseTextRecords(
            """{"records":[{"type":"INCOME","amount":30000,"currency":null,
            "merchantOrPayee":null,"date":null,"walletHint":null,
            "categoryHint":null,"note":null}]}""",
            "BDT"
        )
        assertEquals(3000000L, records[0].amountMinor)
        assertEquals("BDT", records[0].currency)
        assertNull(records[0].dateMillis)
        assertTrue(
            AiJsonValidator.parseTextRecords("""{"records":[]}""", "BDT")
                .isEmpty()
        )
    }

    @Test
    fun textRecordsExtraFieldsTolerated() {
        val records = AiJsonValidator.parseTextRecords(
            """{"records":[{"type":"EXPENSE","amount":10,"confidence":0.9,
            "futureField":{"x":1}}],"model":"gemini"}""",
            "BDT"
        )
        assertEquals(1000L, records[0].amountMinor)
    }

    @Test
    fun textRecordsMalformedRejected() {
        assertParseFails { AiJsonValidator.parseTextRecords("not json", "BDT") }
        assertParseFails {
            AiJsonValidator.parseTextRecords("""{"records":"x"}""", "BDT")
        }
        assertParseFails {
            AiJsonValidator.parseTextRecords(
                """{"records":[{"type":"GIFT","amount":10}]}""", "BDT"
            )
        }
        assertParseFails {
            AiJsonValidator.parseTextRecords(
                """{"records":[{"type":"EXPENSE","amount":-5}]}""", "BDT"
            )
        }
        // Numeric-string amounts and dd/MM/yyyy dates are accepted
        // on purpose (tolerant model-JSON reading); truly invalid
        // values are still rejected.
        assertEquals(
            50000L,
            AiJsonValidator.parseTextRecords(
                """{"records":[{"type":"EXPENSE","amount":"500",
                "date":"20/12/2026"}]}""",
                "BDT"
            )[0].amountMinor
        )
        assertParseFails {
            AiJsonValidator.parseTextRecords(
                """{"records":[{"type":"EXPENSE","amount":"abc"}]}""", "BDT"
            )
        }
        assertParseFails {
            AiJsonValidator.parseTextRecords(
                """{"records":[{"type":"EXPENSE","amount":5,
                "date":"not-a-date"}]}""",
                "BDT"
            )
        }
    }

    @Test
    fun textRecordsCodeFenceStripped() {
        val records = AiJsonValidator.parseTextRecords(
            "```json\n{\"records\":[]}\n```", "BDT"
        )
        assertTrue(records.isEmpty())
    }

    // ---- Receipt JSON validation ----

    @Test
    fun receiptValid() {
        val receipt = AiJsonValidator.parseReceipt(
            """
            {"merchant":"Shwapno","date":"2026-12-19","currency":"BDT",
            "total":1234.56,"items":[{"name":"Rice","qty":2,"price":600},
            {"name":"Oil","qty":null,"price":634.56}],
            "suggestedCategory":"Groceries","confidence":0.92}
            """.trimIndent(),
            "BDT"
        )
        assertEquals("Shwapno", receipt.merchant)
        assertEquals(123456L, receipt.totalMinor)
        assertEquals(2, receipt.items.size)
        assertEquals(60000L, receipt.items[0].priceMinor)
        assertEquals(0.92, receipt.confidence!!, 0.0001)
    }

    @Test
    fun receiptAllNullsValid() {
        val receipt = AiJsonValidator.parseReceipt(
            """{"merchant":null,"date":null,"currency":null,"total":null,
            "items":[],"suggestedCategory":null,"confidence":null}""",
            "BDT"
        )
        assertNull(receipt.merchant)
        assertNull(receipt.totalMinor)
        assertTrue(receipt.items.isEmpty())
    }

    @Test
    fun receiptMalformedRejected() {
        assertParseFails { AiJsonValidator.parseReceipt("{", "BDT") }
        // Negative total is dropped, never saved as a record.
        assertNull(
            AiJsonValidator.parseReceipt(
                """{"total":-10}""", "BDT"
            ).totalMinor
        )
    }

    @Test
    fun receiptTolerantShapes() {
        // Prose + fence around JSON, string amounts, percent
        // confidence, aliases, string item, dd/MM/yyyy date.
        val receipt = AiJsonValidator.parseReceipt(
            "Here is the receipt:\n```json\n" +
                "{\"shop\":\"Shwapno\",\"date\":\"19/12/2026\"," +
                "\"currency\":\"BDT\",\"grandTotal\":\"1,234.56\"," +
                "\"items\":[{\"name\":\"Rice\",\"qty\":\"2\"," +
                "\"price\":\"600\"},{\"qty\":1,\"price\":10}," +
                "\"Oil\"],\"category\":\"Groceries\"," +
                "\"confidence\":92}\n```",
            "BDT"
        )
        assertEquals("Shwapno", receipt.merchant)
        assertEquals(123456L, receipt.totalMinor)
        assertEquals(2, receipt.items.size)
        assertEquals(60000L, receipt.items[0].priceMinor)
        assertEquals("Oil", receipt.items[1].name)
        assertEquals("Groceries", receipt.suggestedCategory)
        assertEquals(0.92, receipt.confidence!!, 0.0001)
        assertTrue(receipt.dateMillis != null)
    }

    @Test
    fun receiptExtraFieldsTolerated() {
        val receipt = AiJsonValidator.parseReceipt(
            """{"merchant":"Agora","total":100,"vat":15,"items":[]}""", "BDT"
        )
        assertEquals(10000L, receipt.totalMinor)
    }

    // ---- Amount conversion ----

    @Test
    fun amountConversionExact() {
        assertEquals(120050L, AiJsonValidator.numberToMinor(1200.50, "BDT"))
        assertEquals(10L, AiJsonValidator.numberToMinor(0.1, "BDT"))
        assertEquals(3000000L, AiJsonValidator.numberToMinor(30000, "BDT"))
        // JPY has no minor units; KWD has three.
        assertEquals(500L, AiJsonValidator.numberToMinor(500, "JPY"))
        assertEquals(1234L, AiJsonValidator.numberToMinor(1.234, "KWD"))
        // Half-up rounding at the minor unit.
        assertEquals(101L, AiJsonValidator.numberToMinor(1.005, "BDT"))
    }

    // ---- Local text parser ----

    @Test
    fun localParserSimpleExpense() {
        val records = LocalTextParser.parse("500 taka bazar", "BDT")
        assertEquals(1, records.size)
        assertEquals("EXPENSE", records[0].type)
        assertEquals(50000L, records[0].amountMinor)
        assertEquals("Groceries", records[0].categoryHint)
        assertEquals("LOCAL", records[0].source)
    }

    @Test
    fun localParserSalaryIncome() {
        val records = LocalTextParser.parse("salary pelam 30000", "BDT")
        assertEquals(1, records.size)
        assertEquals("INCOME", records[0].type)
        assertEquals(3000000L, records[0].amountMinor)
        assertEquals("Salary", records[0].categoryHint)
    }

    @Test
    fun localParserBkashSentIgnoresFeeAndBalance() {
        val records = LocalTextParser.parse(
            "You have sent Tk 500.00 to 01712345678. Fee Tk 5.00. " +
                "Balance Tk 1,200.00. TrxID 9HX7K2LMNP",
            "BDT"
        )
        assertEquals(1, records.size)
        assertEquals(50000L, records[0].amountMinor)
        assertEquals("EXPENSE", records[0].type)
    }

    @Test
    fun localParserNagadReceived() {
        val records = LocalTextParser.parse(
            "You have received Tk 2,000 from 01812345678 via Nagad. " +
                "Balance Tk 3,500",
            "BDT"
        )
        assertEquals(1, records.size)
        assertEquals("INCOME", records[0].type)
        assertEquals(200000L, records[0].amountMinor)
        assertEquals("Nagad", records[0].walletHint)
    }

    @Test
    fun localParserBkashCashbackScreenshotCase() {
        // Screenshot case: "Cashback" must not be read as the
        // Cash wallet, the amount is 15 (not the 2,551.12
        // balance), and the category is Cashback.
        val records = LocalTextParser.parse(
            "Congratulations! You have received Cashback " +
                "Tk 15.00. Balance Tk 2,551.12. TrxID " +
                "DLN39S75ZJ at 23/12/2026 19:09. Explore " +
                "bKash My Offers! Thank You",
            "BDT"
        )
        assertEquals(1, records.size)
        assertEquals("INCOME", records[0].type)
        assertEquals(1500L, records[0].amountMinor)
        assertEquals("bKash", records[0].walletHint)
        assertEquals("Cashback", records[0].categoryHint)
        // A real Cash mention still matches, "cash in" does not.
        assertEquals(
            "Cash",
            LocalTextParser.parse(
                "cashback 15 tk cash e pelam", "BDT"
            )[0].walletHint
        )
        assertEquals(
            "bKash",
            LocalTextParser.parse(
                "cash in 500 tk bkash", "BDT"
            )[0].walletHint
        )
    }

    @Test
    fun localParserGiftDirection() {
        // Received gift is income; given gift is expense.
        val received = LocalTextParser.parse(
            "ekjon amk 2500 tk gift koreche", "BDT"
        )
        assertEquals(1, received.size)
        assertEquals("INCOME", received[0].type)
        assertEquals(250_000L, received[0].amountMinor)
        assertEquals("Gift", received[0].categoryHint)
        val given = LocalTextParser.parse(
            "ami 2500 tk gift diyechi", "BDT"
        )
        assertEquals("EXPENSE", given[0].type)
        assertEquals("Gifts & Charity", given[0].categoryHint)
        // Third person giving to me, no gift word: income.
        val toMe = LocalTextParser.parse(
            "ekjon amk 2500 tk diyeche", "BDT"
        )
        assertEquals("INCOME", toMe[0].type)
    }

    @Test
    fun localParserCategoryHintFollowsDirection() {
        // Bonus received is Salary income; bonus paid out to
        // staff is an expense and must not inherit the Salary
        // income category just because the word "bonus" appears.
        val bonusIn = LocalTextParser.parse(
            "bonus peyechi 5000 tk", "BDT"
        )
        assertEquals("INCOME", bonusIn[0].type)
        assertEquals("Salary", bonusIn[0].categoryHint)
        val bonusOut = LocalTextParser.parse(
            "bonus diyechi staff der 5000 taka", "BDT"
        )
        assertEquals("EXPENSE", bonusOut[0].type)
        assertNull(bonusOut[0].categoryHint)
        // Paying staff salary stays a Salary expense.
        val salaryOut = LocalTextParser.parse(
            "salary diyechi kormochari k 20000 tk", "BDT"
        )
        assertEquals("EXPENSE", salaryOut[0].type)
        assertEquals("Salary", salaryOut[0].categoryHint)
    }

    @Test
    fun localParserBankCredit() {
        val records = LocalTextParser.parse(
            "Your account credited Tk 45,000 salary. Balance Tk 60,000",
            "BDT"
        )
        assertEquals(1, records.size)
        assertEquals("INCOME", records[0].type)
        assertEquals(4500000L, records[0].amountMinor)
    }

    @Test
    fun localParserIgnoresOtpBalanceAndPromo() {
        assertTrue(
            LocalTextParser.parse(
                "Your OTP is 123456. Do not share it.", "BDT"
            ).isEmpty()
        )
        assertTrue(
            LocalTextParser.parse(
                "Your bKash balance is Tk 1,200", "BDT"
            ).isEmpty()
        )
        assertTrue(
            LocalTextParser.parse(
                "Win Tk 10,000 prize! Special offer today", "BDT"
            ).isEmpty()
        )
    }

    @Test
    fun localParserBanglaDigitsAndWords() {
        val bazar = LocalTextParser.parse("বাজার ৫০০ টাকা", "BDT")
        assertEquals(1, bazar.size)
        assertEquals(50000L, bazar[0].amountMinor)
        assertEquals("EXPENSE", bazar[0].type)

        val salary = LocalTextParser.parse("বেতন পেলাম ৩০০০০", "BDT")
        assertEquals(1, salary.size)
        assertEquals("INCOME", salary[0].type)
        assertEquals(3000000L, salary[0].amountMinor)

        val recharge = LocalTextParser.parse("রিচার্জ ২০০ টাকা বিকাশ", "BDT")
        assertEquals(1, recharge.size)
        assertEquals(20000L, recharge[0].amountMinor)
        assertEquals("bKash", recharge[0].walletHint)
        assertEquals("Mobile recharge", recharge[0].categoryHint)
    }

    @Test
    fun localParserMultiLine() {
        val records = LocalTextParser.parse(
            "500 taka bazar\nsalary pelam 30000",
            "BDT"
        )
        assertEquals(2, records.size)
        assertEquals("EXPENSE", records[0].type)
        assertEquals("INCOME", records[1].type)
    }

    @Test
    fun localParserTransferWord() {
        val records = LocalTextParser.parse(
            "transfer 5000 taka to bank", "BDT"
        )
        assertEquals(1, records.size)
        assertEquals("TRANSFER", records[0].type)
        assertEquals(500000L, records[0].amountMinor)
    }

    @Test
    fun localParserSalaryAddKoroScreenshotCase() {
        val records = LocalTextParser.parse(
            "salary 10000 tk bkash a eita add koro", "BDT"
        )
        assertEquals(1, records.size)
        assertEquals("INCOME", records[0].type)
        assertEquals(1000000L, records[0].amountMinor)
        assertEquals("bKash", records[0].walletHint)
        assertEquals("Salary", records[0].categoryHint)
    }

    @Test
    fun localParserBetonUpayAndHajar() {
        val beton = LocalTextParser.parse(
            "beton paichi 20 hajar upay te", "BDT"
        )
        assertEquals(1, beton.size)
        assertEquals("INCOME", beton[0].type)
        assertEquals(2000000L, beton[0].amountMinor)
        assertEquals("Upay", beton[0].walletHint)
        assertEquals("Salary", beton[0].categoryHint)
        // Earliest wallet mention wins.
        val earliest = LocalTextParser.parse(
            "nagad theke bkash e 500 tk pathalam", "BDT"
        )
        assertEquals("Nagad", earliest[0].walletHint)
    }

    @Test
    fun localParserScaledAmounts() {
        val salary = LocalTextParser.parse(
            "ami ajk salary peyechi 10k tk eita bkash a add koro",
            "BDT"
        )
        assertEquals(1, salary.size)
        assertEquals(1000000L, salary[0].amountMinor)
        assertEquals("bKash", salary[0].walletHint)
        assertEquals(
            150000L,
            LocalTextParser.parse("bazar 1.5k tk", "BDT")[0]
                .amountMinor
        )
        assertEquals(
            10000000L,
            LocalTextParser.parse("salary pelam 1 lakh taka", "BDT")[0]
                .amountMinor
        )
    }

    @Test
    fun redundantHajarAfterFullAmountDoesNotScaleAgain() {
        // Screenshot case: "40000 hajar" is the full amount with
        // a redundant thousand word - 40000, never 40,000,000.
        assertEquals(
            4_000_000L,
            LocalTextParser.parse(
                "salary peyechi 40000 hajar", "BDT"
            )[0].amountMinor
        )
        assertEquals(
            4_000_000L,
            LocalTextParser.parse(
                "salary peyechi 40000 thousand taka", "BDT"
            )[0].amountMinor
        )
        // A small number still scales: "40 hajar" is 40000.
        assertEquals(
            4_000_000L,
            LocalTextParser.parse(
                "salary peyechi 40 hajar", "BDT"
            )[0].amountMinor
        )
        assertEquals(
            1L, AiAmountScale.multiplierAfter(" hajar", "40000")
        )
        assertEquals(
            1_000L, AiAmountScale.multiplierAfter(" hajar", "40")
        )
        assertEquals(
            1_000L, AiAmountScale.multiplierAfter(" hajar", "999")
        )
        assertEquals(
            1L, AiAmountScale.multiplierAfter(" hajar", "1000")
        )
    }

    @Test
    fun localParserHelplineNumbersAreNotAmounts() {
        // Bank-screenshot case: "Help: 8331090,16259" was read
        // as an 833-billion-taka expense.
        assertTrue(
            LocalTextParser.parse(
                "Islami Bank\nHelp: 8331090,16259", "BDT"
            ).isEmpty()
        )
        assertTrue(
            LocalTextParser.parse(
                "Help: 8331090, 16259", "BDT"
            ).isEmpty()
        )
        assertTrue(
            LocalTextParser.parse("Hotline: 16259", "BDT")
                .isEmpty()
        )
        // A real total on the same photo still wins.
        val records = LocalTextParser.parse(
            "Agora Super Shop\nHotline: 16259\n" +
                "Total Tk 450.00\nHelp: 8331090,16259",
            "BDT"
        )
        assertEquals(1, records.size)
        assertEquals(45000L, records[0].amountMinor)
    }

    @Test
    fun localParserAccountNumbersAndHugeAmountsRejected() {
        val records = LocalTextParser.parse(
            "Account No: 1234567890123\n" +
                "Amount paid Tk 500.00",
            "BDT"
        )
        assertEquals(1, records.size)
        assertEquals(50000L, records[0].amountMinor)
        // Above the plausible ceiling, even with a total label
        // and valid grouping, is not a personal record amount.
        assertTrue(
            LocalTextParser.parse(
                "Total Tk 833,109,016,259", "BDT"
            ).isEmpty()
        )
        // Valid lakh grouping still parses.
        assertEquals(
            123456700L,
            LocalTextParser.parse(
                "salary pelam 12,34,567 taka", "BDT"
            )[0].amountMinor
        )
        // Label words without a number list stay amounts.
        assertEquals(
            20000L,
            LocalTextParser.parse(
                "mobile recharge 200 taka", "BDT"
            )[0].amountMinor
        )
    }

    // ---- Advisor context privacy ----

    @Test
    fun advisorContextContainsNoNotesOrNames() {
        // Even if the user's data contains a secret note and a contact
        // name, the context type has nowhere to put them; the prompt
        // block must contain aggregates only.
        val secretNote = "secret note about Rahim"
        val contactName = "Rahim Uddin"
        val context = AdvisorContext(
            currency = "BDT",
            cycleIncomeMinor = 5000000,
            cycleExpenseMinor = 3200000,
            budgetLimitMinor = 4000000,
            budgetUsedMinor = 3200000,
            daysLeft = 10,
            daysTotal = 30,
            topCategories = listOf("Groceries" to 900000L),
            dailyAllowanceMinor = 80000,
            last7IncomeMinor = 0,
            last7ExpenseMinor = 700000,
            goalsCount = 2,
            goalsSavedMinor = 1500000,
            goalsTargetMinor = 5000000,
            oweOutstandingMinor = 200000,
            lentOutstandingMinor = 0,
            cardDueMinor = 0,
            monthlyDebtPaymentMinor = 50000,
            forecastExpenseMinor = 4800000,
            forecastEndBalanceMinor = 1200000,
            healthScore = 72,
            weekendCapMinor = 60000
        )
        val block = context.toPromptBlock()
        assertFalse(block.contains(secretNote))
        assertFalse(block.contains(contactName))
        assertFalse(block.contains("Rahim"))
        assertTrue(block.contains("cycle_income=50000.00"))
        assertTrue(block.contains("top_categories=Groceries:9000.00"))
        assertTrue(block.contains("days_left=10"))
    }

    @Test
    fun localInsightsAndReportSections() {
        val context = AdvisorContext(
            currency = "BDT",
            cycleIncomeMinor = 5000000,
            cycleExpenseMinor = 2500000,
            budgetLimitMinor = 4000000,
            budgetUsedMinor = 2500000,
            daysLeft = 15,
            daysTotal = 30,
            topCategories = listOf("Groceries" to 900000L),
            dailyAllowanceMinor = 100000,
            last7IncomeMinor = 0,
            last7ExpenseMinor = 500000,
            goalsCount = 1,
            goalsSavedMinor = 500000,
            goalsTargetMinor = 2000000,
            oweOutstandingMinor = 0,
            lentOutstandingMinor = 0,
            cardDueMinor = 0,
            monthlyDebtPaymentMinor = 0,
            forecastExpenseMinor = 5000000,
            forecastEndBalanceMinor = 1000000,
            healthScore = 80,
            weekendCapMinor = null
        )
        assertEquals(50.0, context.savingsRatePercent, 0.001)
        val answer = LocalInsights.advisorAnswer(
            context, "How can I save more this month?", bangla = false
        )
        assertTrue(answer.contains("50.0%"))
        val sections = LocalInsights.reportSections(context, bangla = false)
        assertEquals(6, sections.size)
        assertEquals("Financial Status", sections[0].first)
        assertEquals("Smart Saving Strategies", sections[5].first)
        val banglaSections = LocalInsights.reportSections(context, bangla = true)
        assertEquals(6, banglaSections.size)
    }

    @Test
    fun promptsSubstituteLanguageAndCurrency() {
        val system = Prompts.advisorSystem("Bangla", "BDT")
        assertTrue(system.contains("Bangla"))
        assertTrue(system.contains("Currency: BDT."))
        assertFalse(system.contains("{lang}"))
        assertTrue(Prompts.RECEIPT_SYSTEM.contains("ONLY valid JSON"))
        assertTrue(Prompts.TEXT_PARSE_SYSTEM.contains("Ignore OTPs"))
    }

    @Test
    fun chatPromptIsRelevantOnlyAndContextFiltered() {
        // Speed: one question must not carry the whole feature
        // map or every period's breakdown.
        val full = Prompts.advisorSystem("Banglish", "BDT")
        val slim = Prompts.advisorSystem(
            "Banglish", "BDT",
            question = "warranty kivabe add korbo",
            featureId = "warranty"
        )
        assertTrue(slim.contains("Warranty"))
        assertTrue(
            "slim ${slim.length} vs full ${full.length}",
            slim.length < full.length / 2
        )
        val context = AdvisorContext(
            currency = "BDT",
            cycleIncomeMinor = 4000000,
            cycleExpenseMinor = 100000,
            budgetLimitMinor = null,
            budgetUsedMinor = 0,
            daysLeft = 10,
            daysTotal = 30,
            topCategories = emptyList(),
            dailyAllowanceMinor = null,
            last7IncomeMinor = 0,
            last7ExpenseMinor = 0,
            goalsCount = 0,
            goalsSavedMinor = 0,
            goalsTargetMinor = 0,
            oweOutstandingMinor = 0,
            lentOutstandingMinor = 0,
            cardDueMinor = 0,
            monthlyDebtPaymentMinor = 0,
            forecastExpenseMinor = 0,
            forecastEndBalanceMinor = 0,
            healthScore = 0,
            weekendCapMinor = null,
            expenseBreakdowns = mapOf(
                "today" to listOf("Food" to 5000L),
                "cycle" to listOf("Food" to 90000L)
            ),
            budgetDetails = listOf("overall:limit=1,used=1,left=0"),
            goalDetails = listOf("saved=1,target=2,remaining=1")
        )
        val today = context.toPromptBlock("SPENDING", "TODAY")
        assertTrue(today.contains("expense_breakdown_today="))
        assertFalse(today.contains("expense_breakdown_cycle="))
        assertFalse(today.contains("budget_detail_"))
        assertFalse(today.contains("goal_detail_"))
        // Core totals stay for quality.
        assertTrue(today.contains("cycle_income="))
        val whole = context.toPromptBlock()
        assertTrue(whole.contains("expense_breakdown_cycle="))
        assertTrue(whole.contains("budget_detail_1="))
    }

    @Test
    fun modelSpeedMappingAndOverride() {
        assertEquals("gemini-3.8-flash", AiModels.resolve("BALANCED", ""))
        assertEquals("gemini-3.8-flash", AiModels.resolve("DEEP", ""))
        assertEquals("gemini-3.8-flash", AiModels.resolve("COMPLEX", ""))
        // A free Flash model may be picked by name; anything
        // else (unknown, Pro, Preview) migrates to the free
        // default instead of running a paid/quota model.
        assertEquals(
            "gemini-3.5-flash",
            AiModels.resolve("BALANCED", "gemini-3.5-flash")
        )
        assertEquals(
            "gemini-3.8-flash",
            AiModels.resolve("BALANCED", "gemini-custom")
        )
        assertEquals(
            "gemini-3.8-flash",
            AiModels.resolve("BALANCED", "gemini-3.1-pro-preview")
        )
        assertEquals(
            "gemini-3.8-flash",
            AiModels.resolve("BALANCED", "gemini-3-flash-preview")
        )
        // Saved dead models migrate to the current default.
        assertEquals(
            "gemini-3.8-flash",
            AiModels.resolve("BALANCED", "gemini-2.0-flash")
        )
        assertEquals(
            "gemini-3.8-flash",
            AiModels.resolve("BALANCED", "gemini-2.5-flash")
        )
        assertEquals(
            "gemini-3.8-flash",
            AiModels.resolve("DEEP", "gemini-2.5-pro")
        )
        assertEquals(
            listOf(
                "gemini-3.8-flash",
                "gemini-flash-latest",
                "gemini-3.6-flash",
                "gemini-3.5-flash-lite"
            ),
            AiModels.FALLBACKS
        )
        // Overloaded model (503 SERVER) must try the next model;
        // a bad key must not.
        assertTrue(AiModels.shouldTryNextModel(AiErrorKind.SERVER))
        assertTrue(
            AiModels.shouldTryNextModel(AiErrorKind.MODEL_UNAVAILABLE)
        )
        assertFalse(AiModels.shouldTryNextModel(AiErrorKind.INVALID_KEY))
        assertTrue(AiModels.shouldTryNextModel(AiErrorKind.TIMEOUT))
        assertTrue(AiModels.supportsThinkingLevel("gemini-3.8-flash"))
        assertTrue(AiModels.supportsThinkingLevel("gemini-flash-latest"))
        assertFalse(AiModels.supportsThinkingLevel("gemini-2.5-flash"))
        assertEquals(
            "HTTP 503 UNAVAILABLE: overloaded",
            AiException(
                AiErrorKind.SERVER, "x",
                httpStatus = 503,
                detail = "UNAVAILABLE: overloaded"
            ).diagnostic()
        )
    }

    @Test
    fun availableModelsListFiltersToChatModels() {
        val models = AiModels.parseAvailableModels(
            mapOf(
                "models" to listOf(
                    mapOf(
                        "name" to "models/gemini-3.5-flash-lite",
                        "displayName" to "Gemini 3.5 Flash-Lite",
                        "supportedGenerationMethods" to
                            listOf("generateContent")
                    ),
                    mapOf(
                        "name" to "models/gemini-3.8-flash",
                        "displayName" to "Gemini 3.8 Flash",
                        "supportedGenerationMethods" to
                            listOf("generateContent")
                    ),
                    mapOf(
                        "name" to "models/gemini-3-pro-image",
                        "displayName" to "Gemini 3 Pro Image",
                        "supportedGenerationMethods" to
                            listOf("generateContent")
                    ),
                    // Paid / Pro / Preview / retired models the
                    // key lists must stay hidden (free only).
                    mapOf(
                        "name" to "models/gemini-2.5-pro",
                        "displayName" to "Gemini 2.5 Pro",
                        "supportedGenerationMethods" to
                            listOf("generateContent")
                    ),
                    mapOf(
                        "name" to "models/gemini-3.1-pro-preview",
                        "displayName" to "Gemini 3.1 Pro Preview",
                        "supportedGenerationMethods" to
                            listOf("generateContent")
                    ),
                    mapOf(
                        "name" to
                            "models/gemini-3.1-pro-preview-customtools",
                        "displayName" to
                            "Gemini 3.1 Pro Preview Custom Tools",
                        "supportedGenerationMethods" to
                            listOf("generateContent")
                    ),
                    mapOf(
                        "name" to "models/gemini-3-flash-preview",
                        "displayName" to "Gemini 3 Flash Preview",
                        "supportedGenerationMethods" to
                            listOf("generateContent")
                    ),
                    mapOf(
                        "name" to
                            "models/gemini-3.1-flash-lite-preview",
                        "displayName" to
                            "Gemini 3.1 Flash Lite Preview",
                        "supportedGenerationMethods" to
                            listOf("generateContent")
                    ),
                    mapOf(
                        "name" to "models/gemini-2.5-flash",
                        "displayName" to "Gemini 2.5 Flash",
                        "supportedGenerationMethods" to
                            listOf("generateContent")
                    ),
                    mapOf(
                        "name" to "models/gemini-3.1-flash-lite",
                        "displayName" to "Gemini 3.1 Flash Lite",
                        "supportedGenerationMethods" to
                            listOf("generateContent")
                    ),
                    mapOf(
                        "name" to "models/gemini-embedding-2",
                        "displayName" to "Gemini Embedding 2",
                        "supportedGenerationMethods" to
                            listOf("embedContent")
                    ),
                    mapOf(
                        "name" to "models/gemini-3.8-flash",
                        "displayName" to "Duplicate",
                        "supportedGenerationMethods" to
                            listOf("generateContent")
                    )
                )
            )
        )
        assertEquals(
            listOf(
                "gemini-3.8-flash",
                "gemini-3.5-flash-lite",
                "gemini-3.1-flash-lite"
            ),
            models.map { it.id }
        )
        assertEquals("AI 3.8 Flash", models.first().displayName)
        assertTrue(AiModels.isFreeTierModel("gemini-flash-latest"))
        assertTrue(
            AiModels.isFreeTierModel("models/gemini-3.6-flash")
        )
        assertFalse(AiModels.isFreeTierModel("gemini-2.5-pro"))
        assertFalse(
            AiModels.isFreeTierModel("gemini-3-flash-preview")
        )
    }

    private fun assertParseFails(block: () -> Unit) {
        try {
            block()
            fail("Expected AiParseException")
        } catch (expected: AiParseException) {
            // expected
        }
    }

    // -------------------------------------- Banglish depth (2026-12-22)

    @Test
    fun localParserBanglishVariants() {
        val kharcha = LocalTextParser.parse(
            "ajke bazar e kharcha holo 500 taka", "BDT"
        )
        assertEquals(1, kharcha.size)
        assertEquals("EXPENSE", kharcha[0].type)
        assertEquals("Groceries", kharcha[0].categoryHint)

        val peyesi = LocalTextParser.parse(
            "beton peyesi 30000 taka bkash e", "BDT"
        )
        assertEquals("INCOME", peyesi[0].type)
        assertEquals("Salary", peyesi[0].categoryHint)
        assertEquals("bKash", peyesi[0].walletHint)

        val disi = LocalTextParser.parse("2000 taka disi", "BDT")
        assertEquals("EXPENSE", disi[0].type)

        val ber = LocalTextParser.parse(
            "bank theke 5000 taka ber hoyeche", "BDT"
        )
        assertEquals("EXPENSE", ber[0].type)

        val ferot = LocalTextParser.parse(
            "ferot pelam 700 taka", "BDT"
        )
        assertEquals("INCOME", ferot[0].type)
        assertEquals("Refund", ferot[0].categoryHint)

        val dhar = LocalTextParser.parse(
            "dhar nilam 10000 taka", "BDT"
        )
        // Loan principal is a signed flow, never income/expense.
        assertEquals("TRANSFER", dhar[0].type)
        assertEquals("IN", dhar[0].flowDirection)
        assertEquals("BORROW", dhar[0].loanKind)
        assertEquals("Loan received", dhar[0].categoryHint)

        // Screenshot case + mirror directions.
        val borrowed = LocalTextParser.parse(
            "add kore dao shihab er theke 3000 taka dhar niyechi",
            "BDT"
        )
        assertEquals("TRANSFER", borrowed[0].type)
        assertEquals("IN", borrowed[0].flowDirection)
        assertEquals(300_000L, borrowed[0].amountMinor)
        val repaid = LocalTextParser.parse(
            "shihab ke dhar porishodh korechi 3000 taka", "BDT"
        )
        assertEquals("TRANSFER", repaid[0].type)
        assertEquals("OUT", repaid[0].flowDirection)
        assertEquals("REPAY", repaid[0].loanKind)
        assertEquals("Loan payment", repaid[0].categoryHint)
        val lent = LocalTextParser.parse(
            "rahim ke dhar diyechi 2000 taka", "BDT"
        )
        assertEquals("TRANSFER", lent[0].type)
        assertEquals("OUT", lent[0].flowDirection)
        assertEquals("LEND", lent[0].loanKind)
        assertEquals("Loan given", lent[0].categoryHint)
        val gotBack = LocalTextParser.parse(
            "dhar ferot pelam 2000 taka", "BDT"
        )
        assertEquals("TRANSFER", gotBack[0].type)
        assertEquals("IN", gotBack[0].flowDirection)
        assertEquals("RETURN", gotBack[0].loanKind)
        assertEquals("Loan returned", gotBack[0].categoryHint)

        // "payment korechi" is repayment, not a new loan taken;
        // a third person returning money is money back in.
        val loanPayment = LocalTextParser.parse(
            "loan payment korechi 3000 taka", "BDT"
        )
        assertEquals("TRANSFER", loanPayment[0].type)
        assertEquals("OUT", loanPayment[0].flowDirection)
        assertEquals("REPAY", loanPayment[0].loanKind)
        val returnedByRahim = LocalTextParser.parse(
            "rahim dhar ferot diyeche 2000 taka", "BDT"
        )
        assertEquals("TRANSFER", returnedByRahim[0].type)
        assertEquals("IN", returnedByRahim[0].flowDirection)
        assertEquals("RETURN", returnedByRahim[0].loanKind)

        // "shodh" alone (no loan noun) is still repayment, and
        // "repaid to me" is money back in, never repayment out.
        val shodh = LocalTextParser.parse(
            "shodh korechi 3000 taka", "BDT"
        )
        assertEquals("TRANSFER", shodh[0].type)
        assertEquals("OUT", shodh[0].flowDirection)
        assertEquals("REPAY", shodh[0].loanKind)
        assertEquals("Loan payment", shodh[0].categoryHint)
        val repaidToMe = LocalTextParser.parse(
            "repaid to me 2000 taka", "BDT"
        )
        assertEquals("TRANSFER", repaidToMe[0].type)
        assertEquals("IN", repaidToMe[0].flowDirection)
        assertEquals("RETURN", repaidToMe[0].loanKind)
        // The "shodh" inside "aushodh" (medicine) is not repayment.
        val aushodh = LocalTextParser.parse(
            "aushodh kinlam 350 taka", "BDT"
        )
        assertEquals("EXPENSE", aushodh[0].type)
        assertEquals("Medicine", aushodh[0].categoryHint)

        val fare = LocalTextParser.parse(
            "rickshaw vara 60 taka", "BDT"
        )
        assertEquals("Transport", fare[0].categoryHint)

        val rent = LocalTextParser.parse(
            "basha vara 12000 taka dilam", "BDT"
        )
        assertEquals("Rent", rent[0].categoryHint)

        val flexi = LocalTextParser.parse(
            "flexiload 100 taka", "BDT"
        )
        assertEquals("Mobile recharge", flexi[0].categoryHint)

        // "cha" must not fire inside "charge".
        val charge = LocalTextParser.parse(
            "service charge 200 taka dilam", "BDT"
        )
        assertFalse(charge[0].categoryHint == "Tea & Snacks")
    }

    @Test
    fun localParserMixedScript() {
        val mixed = LocalTextParser.parse(
            "bkash এ salary পেয়েছি 20000 টাকা", "BDT"
        )
        assertEquals("INCOME", mixed[0].type)
        assertEquals("bKash", mixed[0].walletHint)

        val rent = LocalTextParser.parse(
            "ভাড়া দিলাম ১২০০০ টাকা", "BDT"
        )
        assertEquals(1_200_000L, rent[0].amountMinor)
        assertEquals("Rent", rent[0].categoryHint)
    }

    @Test
    fun localParserRelativeDates() {
        val today = java.time.LocalDate.of(2026, 12, 22)
        fun day(offset: Long): Long =
            today.plusDays(offset).toEpochDay() *
                24L * 60L * 60L * 1000L
        assertEquals(
            day(-1),
            LocalTextParser.parse(
                "gotokal bazar 500 taka", "BDT", today
            )[0].dateMillis
        )
        assertEquals(
            day(1),
            LocalTextParser.parse(
                "agamikal bill 1200 taka", "BDT", today
            )[0].dateMillis
        )
        assertEquals(
            day(2),
            LocalTextParser.parse(
                "porshu bazar 500 taka", "BDT", today
            )[0].dateMillis
        )
        assertEquals(
            day(-2),
            LocalTextParser.parse(
                "goto porshu bazar 500 taka", "BDT", today
            )[0].dateMillis
        )
        assertEquals(
            day(-3),
            LocalTextParser.parse(
                "3 din age bazar 500 taka", "BDT", today
            )[0].dateMillis
        )
    }

    @Test
    fun localParserMultiItemAndSmsGuard() {
        val items = LocalTextParser.parse(
            "bazar 500, recharge 100, rickshaw vara 60", "BDT"
        )
        assertEquals(3, items.size)
        assertEquals(50_000L, items[0].amountMinor)
        assertEquals(10_000L, items[1].amountMinor)
        assertEquals(6_000L, items[2].amountMinor)

        val mixed = LocalTextParser.parse(
            "salary 30000 peyechi ar bazar 500 taka", "BDT"
        )
        assertEquals(2, mixed.size)
        assertEquals("INCOME", mixed[0].type)
        assertEquals("EXPENSE", mixed[1].type)

        // One SMS with fee/balance commas stays one record.
        val sms = LocalTextParser.parse(
            "You have sent Tk 500, fee 5, balance 1200", "BDT"
        )
        assertEquals(1, sms.size)
        assertEquals(50_000L, sms[0].amountMinor)
    }

    @Test
    fun shotoScaleWord() {
        val parsed = LocalTextParser.parse(
            "2 shoto taka bazar", "BDT"
        )
        assertEquals(20_000L, parsed[0].amountMinor)
        assertEquals(
            100L, AiAmountScale.multiplierAfter(" shoto", "2")
        )
        assertEquals(
            1L, AiAmountScale.multiplierAfter(" shoto", "500")
        )
    }

    @Test
    fun suggestionLinesFromAggregates() {
        val context = AdvisorContext(
            currency = "BDT",
            cycleIncomeMinor = 5_000_000,
            cycleExpenseMinor = 3_250_000,
            budgetLimitMinor = 4_000_000,
            budgetUsedMinor = 3_250_000,
            daysLeft = 10,
            daysTotal = 30,
            topCategories = listOf("Groceries" to 1_200_000L),
            dailyAllowanceMinor = 75_000,
            last7IncomeMinor = 0,
            last7ExpenseMinor = 700_000,
            goalsCount = 1,
            goalsSavedMinor = 0,
            goalsTargetMinor = 1_000_000,
            oweOutstandingMinor = 0,
            lentOutstandingMinor = 0,
            cardDueMinor = 100_000,
            monthlyDebtPaymentMinor = 0,
            forecastExpenseMinor = 3_900_000,
            forecastEndBalanceMinor = 2_000_000,
            healthScore = 72,
            weekendCapMinor = null,
            prevTopCategories = listOf("Groceries" to 600_000L),
            weekendExpenseMinor = 1_500_000,
            recurringExpenseMinor = 600_000
        )
        assertTrue(context.safeToSaveMinor > 0)
        val lines = LocalInsights.suggestionLines(context, 2)
        assertTrue(lines.isNotEmpty())
        assertTrue(lines.joinToString(" ").contains("Groceries"))

        val answer = LocalInsights.advisorAnswer(
            context, "kivabe save korbo?", bangla = false
        )
        assertTrue(answer.contains("Groceries"))

        val sections = LocalInsights.reportSections(
            context, bangla = false
        )
        assertEquals(6, sections.size)
        val report = sections.joinToString(" ") { it.second }
        assertTrue(report.contains("Groceries"))

        val block = context.toPromptBlock()
        assertTrue(block.contains("prev_top_categories="))
        assertTrue(block.contains("safe_to_save_suggestion="))
        assertTrue(block.contains("weekend_expense="))
    }


    @Test
    fun localParserWalletAliasesAndNewCategories() {
        val bkash = LocalTextParser.parse(
            "b-kash e salary peyechi 20000", "BDT"
        )
        assertEquals(1, bkash.size)
        assertEquals("INCOME", bkash[0].type)
        assertEquals("bKash", bkash[0].walletHint)
        assertEquals("Salary", bkash[0].categoryHint)
        assertEquals(2_000_000L, bkash[0].amountMinor)

        // "nogod" is cash in hand; Nagad stays "nagad".
        val nogod = LocalTextParser.parse(
            "nogod taka diye bazar 500", "BDT"
        )
        assertEquals("EXPENSE", nogod[0].type)
        assertEquals("Cash", nogod[0].walletHint)
        assertEquals("Groceries", nogod[0].categoryHint)

        val bikri = LocalTextParser.parse(
            "bikri korechi 5000 taka", "BDT"
        )
        assertEquals("INCOME", bikri[0].type)
        assertEquals("Business", bikri[0].categoryHint)

        val school = LocalTextParser.parse(
            "school fee dilam 2000 taka", "BDT"
        )
        assertEquals("EXPENSE", school[0].type)
        assertEquals("Education", school[0].categoryHint)

        val desco = LocalTextParser.parse(
            "desco bill 1500 taka dilam", "BDT"
        )
        assertEquals("Electricity", desco[0].categoryHint)

        val chal = LocalTextParser.parse(
            "chal kinlam 800 taka", "BDT"
        )
        assertEquals("Groceries", chal[0].categoryHint)

        // Redundant lakh after a full amount does not rescale;
        // "2 lak" still scales like "2 lakh".
        assertEquals(
            1L, AiAmountScale.multiplierAfter(" lakh", "150000")
        )
        assertEquals(
            100_000L, AiAmountScale.multiplierAfter(" lakh", "2")
        )
        assertEquals(
            20_000_000L,
            LocalTextParser.parse(
                "salary pelam 2 lak taka", "BDT"
            )[0].amountMinor
        )
    }

}
