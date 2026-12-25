package com.hisabnest.app.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Feature how-to knowledge + permission-card action proposals.
 * Includes the exact example questions from the request.
 */
class AiFeatureActionTest {

    private fun classify(question: String): AdvisorClassification =
        AdvisorEngine.classify(question, null, "BDT")

    private fun facts(walletCount: Int = 2): AdvisorFacts =
        AdvisorFacts(
            currency = "BDT",
            walletCount = walletCount,
            totalBalanceMinor = 1_234_500,
            todayIncomeMinor = 0,
            todayExpenseMinor = 45_000,
            weekIncomeMinor = 500_000,
            weekExpenseMinor = 620_000,
            cycleIncomeMinor = 5_000_000,
            cycleExpenseMinor = 3_250_000,
            prevCycleIncomeMinor = 4_800_000,
            prevCycleExpenseMinor = 2_900_000,
            topCategories = listOf("Groceries" to 1_200_000L),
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
        walletCount: Int = 2
    ): String = AdvisorEngine.answer(
        facts(walletCount), classify(question), bangla, 0
    )

    private fun proposal(question: String): AiActionProposal {
        val parsed = AiActionParser.parse(question, "BDT")
        assertTrue(
            "expected proposal for: $question, got $parsed",
            parsed is AiActionParse.Proposal
        )
        return (parsed as AiActionParse.Proposal).proposal
    }

    // ------------------------------------------------ exact examples

    @Test
    fun exactHowToExamples() {
        val cases = mapOf(
            "budget kivabe banabo" to "budget",
            "warranty kothay" to "warranty",
            "profile switch kivabe" to "profiles",
            "arrange home" to "arrange_home",
            "backup kivabe" to "backup",
            "pay and track ki" to "paytrack",
            "qr scan kivabe" to "loyalty_scan",
            "group invite kivabe" to "group_invite"
        )
        for ((question, featureId) in cases) {
            val result = classify(question)
            assertEquals(
                question,
                AdvisorIntent.FEATURE_HELP, result.intent
            )
            assertEquals(question, featureId, result.featureId)
        }
    }

    @Test
    fun howToAnswersInUserLanguageStyle() {
        val banglish = answer("budget kivabe banabo")
        assertTrue(banglish.contains("Budgets"))
        assertTrue(banglish.contains("jao"))
        assertFalse(banglish.any { it in '\u0980'..'\u09FF' })

        val english = answer("how do I create a budget?")
        assertTrue(english.contains("Settings > Your data > Budgets"))

        val bangla = answer("বাজেট কীভাবে বানাব", bangla = true)
        assertTrue(bangla.any { it in '\u0980'..'\u09FF' })
        assertTrue(bangla.contains("Budgets"))
    }

    @Test
    fun howToEnglishAndBangla() {
        assertEquals(
            "warranty",
            classify("where is warranty?").featureId
        )
        assertEquals(
            "paytrack",
            classify("what is Pay and Track?").featureId
        )
        assertEquals(
            "loyalty_scan",
            classify("how to scan a loyalty QR code").featureId
        )
        assertEquals(
            "profiles",
            classify("how do I switch to my business profile?")
                .featureId
        )
        assertEquals(
            "warranty",
            classify("ওয়ারেন্টি কোথায়").featureId
        )
        assertEquals(
            "profiles",
            classify("প্রোফাইল কীভাবে বদলাব").featureId
        )
        assertEquals(
            "backup",
            classify("ব্যাকআপ কীভাবে করব").featureId
        )
    }

    @Test
    fun howToTypoTolerant() {
        assertEquals(
            "budget", classify("budjet kivabe banabo").featureId
        )
        assertEquals(
            "warranty", classify("waranty kothay").featureId
        )
        assertEquals(
            "backup", classify("bakup kivabe").featureId
        )
        assertEquals(
            "profiles",
            classify("profle switch kivabe").featureId
        )
        assertEquals(
            "arrange_home", classify("arange home").featureId
        )
    }

    @Test
    fun noteKeepingQuestionIsNotTheme() {
        // Exact reported question: "theke" fuzzy-matched "theme"
        // and there was no notes entry at all.
        val question = "ami app a kivabe note rakhte pari jemon " +
            "ami amar babar kaj theke koto tk nilam tar ekta " +
            "hishab rakhte chai"
        assertEquals("notes", classify(question).featureId)
        val text = answer(question)
        assertTrue(text.contains("Note field"))
        assertTrue(text.contains("Babar kaj theke nilam"))
        assertFalse(text.contains("Theme"))
        // Neighbouring topics still land on their own entries.
        assertEquals(
            "theme",
            classify("theme kivabe change korbo").featureId
        )
        assertEquals(
            "places_labels",
            classify("label kivabe add korbo").featureId
        )
        assertEquals(
            "contacts",
            classify("contact kivabe add korbo").featureId
        )
        assertEquals(
            "loan",
            classify("babar kache loan er hisab kivabe rakhbo")
                .featureId
        )
        // No confident feature: never a wrong-topic answer.
        assertEquals(
            AdvisorIntent.UNKNOWN,
            classify("kivabe xyzzy frobnicate korbo").intent
        )
    }

    @Test
    fun howToWorksWithoutWallet() {
        val text = answer("warranty kothay", walletCount = 0)
        assertTrue(text.contains("Warranty"))
    }

    @Test
    fun financeQuestionsAreNotStolenByHowTo() {
        assertEquals(
            AdvisorIntent.BUDGET,
            classify("budget koto baki ache?").intent
        )
        assertEquals(
            AdvisorIntent.BUDGET,
            classify("how much of my budget is left?").intent
        )
        assertEquals(
            AdvisorIntent.BALANCE,
            classify("amar balance koto?").intent
        )
        assertEquals(
            AdvisorIntent.BILLS,
            classify("bill kobe due?").intent
        )
        assertEquals(
            AdvisorIntent.RECORD_STATEMENT,
            classify("bazar 500 taka").intent
        )
        assertEquals(
            AdvisorIntent.RECORD_STATEMENT,
            classify("salary 10000 tk bkash a add koro").intent
        )
    }

    @Test
    fun featureKnowledgeCoversAllFeatures() {
        val ids = FeatureKnowledge.entries.map { it.id }.toSet()
        val required = setOf(
            "wallets", "records", "budget", "stats", "bills",
            "goals", "dps", "loan", "emi", "card", "export",
            "backup", "import", "pin", "widget", "account_login",
            "sync", "ai_key", "consumables", "investments",
            "shopping", "invoice", "loyalty", "loyalty_scan",
            "receipts", "contacts", "warranty", "paytrack",
            "magic_rules", "groups", "group_invite", "profiles",
            "arrange_home", "settings_groups", "language", "theme",
            "notes"
        )
        assertTrue(
            "missing: ${required - ids}",
            ids.containsAll(required)
        )
        for (entry in FeatureKnowledge.entries) {
            assertTrue(entry.id, entry.english.isNotBlank())
            assertTrue(entry.id, entry.bangla.isNotBlank())
            assertTrue(entry.id, entry.banglish.isNotBlank())
            assertTrue(entry.id, entry.promptLine.isNotBlank())
            assertTrue(entry.id, entry.keywords.isNotEmpty())
        }
    }

    @Test
    fun geminiPromptHasFeatureMapAndPermissionRule() {
        val prompt = Prompts.advisorSystem("English", "BDT")
        // Kit text unchanged at the start.
        assertTrue(
            prompt.startsWith(
                "You are a careful personal finance coach"
            )
        )
        assertTrue(prompt.contains("feature map"))
        assertTrue(prompt.contains("Settings > Life > Warranty"))
        assertTrue(prompt.contains("Arrange Home"))
        assertTrue(prompt.contains("invite code"))
        assertTrue(prompt.contains("never invent screens"))
        assertTrue(prompt.contains("tap Allow"))
        assertTrue(prompt.contains("Cancel changes nothing"))

        val report = Prompts.advisorSystem(
            "English", "BDT", includeFeatureMap = false
        )
        assertFalse(report.contains("feature map"))
    }

    // ------------------------------------------------ action parser

    @Test
    fun addEntityProposals() {
        val wallet = proposal("bkash wallet add koro")
        assertEquals(AiActionKind.ADD_WALLET, wallet.kind)
        assertEquals("bkash", wallet.name)
        assertEquals("MFS", wallet.walletType)

        val bank = proposal("add a wallet named City Bank")
        assertEquals(AiActionKind.ADD_WALLET, bank.kind)
        assertEquals("City Bank", bank.name)
        assertEquals("BANK", bank.walletType)

        val category = proposal("Tea category add koro")
        assertEquals(AiActionKind.ADD_CATEGORY, category.kind)
        assertEquals("Tea", category.name)
        assertEquals("EXPENSE", category.categoryType)

        val incomeCategory = proposal("add income category Freelance")
        assertEquals("Freelance", incomeCategory.name)
        assertEquals("INCOME", incomeCategory.categoryType)

        val budget = proposal("bazar budget 5000 taka baniye dao")
        assertEquals(AiActionKind.ADD_BUDGET, budget.kind)
        assertEquals("bazar", budget.name)
        assertEquals(500_000L, budget.amountMinor)

        val overall = proposal("add budget 20000 taka")
        assertEquals(AiActionKind.ADD_BUDGET, overall.kind)
        assertNull(overall.name)
        assertEquals(2_000_000L, overall.amountMinor)

        val bill = proposal("internet bill 1200 taka monthly add koro")
        assertEquals(AiActionKind.ADD_BILL, bill.kind)
        assertEquals("internet", bill.name)
        assertEquals(120_000L, bill.amountMinor)
        assertEquals("MONTHLY", bill.frequency)

        val goal = proposal("add goal Eid 20000 taka")
        assertEquals(AiActionKind.ADD_GOAL, goal.kind)
        assertEquals("Eid", goal.name)
        assertEquals(2_000_000L, goal.amountMinor)

        val funds = proposal("eid goal e 500 taka joma dao")
        assertEquals(AiActionKind.ADD_GOAL_FUNDS, funds.kind)
        assertEquals("eid", funds.name)
        assertEquals(50_000L, funds.amountMinor)
    }

    @Test
    fun editDeleteRecordProposals() {
        val delete = proposal("last record ta delete koro")
        assertEquals(AiActionKind.DELETE_RECORD, delete.kind)

        val edit = proposal("shesh khoroch ta 200 taka kore dao")
        assertEquals(AiActionKind.EDIT_RECORD, edit.kind)
        assertEquals(20_000L, edit.amountMinor)
        assertEquals("EXPENSE", edit.recordType)

        val editEn = proposal("edit the last expense to 250")
        assertEquals(AiActionKind.EDIT_RECORD, editEn.kind)
        assertEquals(25_000L, editEn.amountMinor)
    }

    @Test
    fun bulkDeleteProposals() {
        val today = proposal("ajker shob khoroch muche dao")
        assertEquals(AiActionKind.BULK_DELETE_RECORDS, today.kind)
        assertEquals(AiBulkScope.TODAY, today.bulkScope)
        assertEquals("EXPENSE", today.recordType)

        val cycle = proposal("delete all records this month")
        assertEquals(AiActionKind.BULK_DELETE_RECORDS, cycle.kind)
        assertEquals(AiBulkScope.CYCLE, cycle.bulkScope)

        val cycleBn = proposal("ei masher sob record delete koro")
        assertEquals(AiBulkScope.CYCLE, cycleBn.bulkScope)

        val all = proposal("shob record delete koro")
        assertEquals(AiBulkScope.ALL, all.bulkScope)
    }

    @Test
    fun editDeleteEntityProposals() {
        val deleteBudget = proposal("groceries budget delete koro")
        assertEquals(AiActionKind.DELETE_BUDGET, deleteBudget.kind)
        assertEquals("groceries", deleteBudget.name)

        val editBill = proposal("internet bill 1500 taka kore dao")
        assertEquals(AiActionKind.EDIT_BILL, editBill.kind)
        assertEquals("internet", editBill.name)
        assertEquals(150_000L, editBill.amountMinor)

        val editGoal = proposal("eid goal target 30000 taka kore dao")
        assertEquals(AiActionKind.EDIT_GOAL, editGoal.kind)
        assertEquals(3_000_000L, editGoal.amountMinor)
    }

    @Test
    fun banglaActionProposals() {
        val wallet = proposal("বিকাশ ওয়ালেট যোগ করো")
        assertEquals(AiActionKind.ADD_WALLET, wallet.kind)
        assertEquals("বিকাশ", wallet.name)
        assertEquals("MFS", wallet.walletType)

        val delete = proposal("শেষ রেকর্ড মুছে দাও")
        assertEquals(AiActionKind.DELETE_RECORD, delete.kind)

        val bulk = proposal("আজকের সব খরচ মুছে দাও")
        assertEquals(AiActionKind.BULK_DELETE_RECORDS, bulk.kind)
        assertEquals(AiBulkScope.TODAY, bulk.bulkScope)
        assertEquals("EXPENSE", bulk.recordType)
    }

    @Test
    fun actionNeedsInfoAndNonActions() {
        val noName = AiActionParser.parse("add wallet", "BDT")
        assertTrue(noName is AiActionParse.NeedsInfo)
        assertEquals(
            AiActionMissing.NAME,
            (noName as AiActionParse.NeedsInfo).missing
        )

        val noAmount = AiActionParser.parse("add budget", "BDT")
        assertTrue(noAmount is AiActionParse.NeedsInfo)
        assertEquals(
            AiActionMissing.AMOUNT,
            (noAmount as AiActionParse.NeedsInfo).missing
        )

        // How-to is never an action.
        assertNull(AiActionParser.parse("budget kivabe banabo", "BDT"))
        assertNull(AiActionParser.parse("warranty kothay", "BDT"))
        // Finance questions and record statements are not actions.
        assertNull(AiActionParser.parse("budget koto baki?", "BDT"))
        assertNull(
            AiActionParser.parse(
                "salary 10000 tk bkash a add koro", "BDT"
            )
        )
        assertNull(AiActionParser.parse("bazar 500 taka", "BDT"))
    }

    @Test
    fun actionClassifyAndPermissionAnswer() {
        val result = classify("bkash wallet add koro")
        assertEquals(AdvisorIntent.ACTION, result.intent)
        assertNotNull(result.action)

        val text = answer("bkash wallet add koro")
        assertTrue(text.contains("Allow"))
        assertTrue(text.contains("Cancel"))
        // Banglish in, Banglish out; nothing claimed as done.
        assertTrue(text.contains("kichui hoy nai"))

        val bulkText = answer("ajker shob khoroch muche dao")
        assertTrue(bulkText.contains("Allow"))
    }

    @Test
    fun walletAndRecordProposalFromCandidate() {
        val candidate = ParsedCandidate(
            type = "INCOME",
            amountMinor = 1_000_000L,
            currency = "BDT",
            walletHint = "bKash",
            categoryHint = "Salary",
            note = "ami ajk salary peyechi 10k tk bkash a",
            source = "LOCAL"
        )
        val proposal = AiWalletRecordProposal.fromCandidate(candidate)
        assertEquals(
            AiActionKind.ADD_WALLET_AND_RECORD, proposal.kind
        )
        assertEquals("bKash", proposal.name)
        assertEquals("MFS", proposal.walletType)
        assertEquals(1_000_000L, proposal.amountMinor)
        assertEquals("INCOME", proposal.recordType)
        assertEquals("Salary", proposal.categoryHint)
        // No wallet named: Cash wallet is offered.
        val cash = AiWalletRecordProposal.fromCandidate(
            candidate.copy(walletHint = null)
        )
        assertEquals("Cash", cash.name)
        assertEquals("CASH", cash.walletType)
    }

    @Test
    fun namedMissingWalletIsNeverSubstituted() {
        // Exact device case: "eita ami bank a peyechi" + "27000"
        // with only a bKash wallet. The card must offer creating
        // a Bank wallet, never save into bKash.
        val pending = classify("eita ami bank a peyechi")
        assertEquals(
            AdvisorIntent.RECORD_STATEMENT, pending.intent
        )
        val completed = AdvisorEngine.classify(
            "27000", null, "BDT",
            previousStatement = "eita ami bank a peyechi"
        )
        val candidate = completed.candidate
        assertNotNull(candidate)
        assertEquals("INCOME", candidate!!.type)
        assertEquals(2_700_000L, candidate.amountMinor)
        assertEquals("Bank", candidate.walletHint)

        val onlyBkash = listOf("bKash" to "MFS")
        assertNull(AiWalletMatch.matchedIndex("Bank", onlyBkash))
        assertTrue(
            AiWalletMatch.needsCreateWallet(candidate, onlyBkash)
        )
        val proposal = AiWalletRecordProposal.fromCandidate(candidate)
        assertEquals(
            AiActionKind.ADD_WALLET_AND_RECORD, proposal.kind
        )
        assertEquals("Bank", proposal.name)
        assertEquals("BANK", proposal.walletType)
        assertEquals(2_700_000L, proposal.amountMinor)
        assertEquals("INCOME", proposal.recordType)

        // Generic "bank" matches an existing BANK wallet by type;
        // a specific name never matches a different wallet.
        val withBank = listOf("bKash" to "MFS", "City" to "BANK")
        assertEquals(1, AiWalletMatch.matchedIndex("Bank", withBank))
        assertFalse(
            AiWalletMatch.needsCreateWallet(candidate, withBank)
        )
        assertNull(
            AiWalletMatch.matchedIndex("City Bank", withBank)
        )
        // A brand name is a specific wallet: "bkash" salary in
        // a profile with only a Nagad wallet must offer
        // creating bKash, never save into Nagad because both
        // are MFS. Creating it still makes an MFS wallet.
        val onlyNagad = listOf("Nagad" to "MFS")
        assertNull(AiWalletMatch.matchedIndex("bKash", onlyNagad))
        val bkashSalary = candidate.copy(walletHint = "bKash")
        assertTrue(
            AiWalletMatch.needsCreateWallet(bkashSalary, onlyNagad)
        )
        assertEquals("MFS", AiWalletMatch.typeForHint("bKash"))
        assertEquals(
            0,
            AiWalletMatch.matchedIndex(
                "bKash", listOf("bKash" to "MFS", "Nagad" to "MFS")
            )
        )
        // No wallet named: existing wallet is used, no create card
        // unless the profile has no wallet at all.
        val unnamed = candidate.copy(walletHint = null)
        assertFalse(
            AiWalletMatch.needsCreateWallet(unnamed, onlyBkash)
        )
        assertTrue(
            AiWalletMatch.needsCreateWallet(unnamed, emptyList())
        )
    }

    @Test
    fun actionAmountsUnderstandK() {
        val budget = proposal("groceries budget 10k taka add koro")
        assertEquals(AiActionKind.ADD_BUDGET, budget.kind)
        assertEquals(1_000_000L, budget.amountMinor)
        val goal = proposal("eid goal 1.5 lakh taka add koro")
        assertEquals(15_000_000L, goal.amountMinor)
    }
}
