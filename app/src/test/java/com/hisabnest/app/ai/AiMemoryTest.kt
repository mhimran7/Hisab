package com.hisabnest.app.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * On-device AI memory: learning from confirmations, corrections,
 * dismissals and explicit teaching; applying it back; JSON
 * round-trip for DataStore/backup; prompt privacy.
 */
class AiMemoryTest {

    private fun candidate(
        type: String = "EXPENSE",
        amountMinor: Long = 50_000,
        walletHint: String? = null,
        categoryHint: String? = null,
        note: String? = null,
        merchantOrPayee: String? = null
    ) = ParsedCandidate(
        type = type,
        amountMinor = amountMinor,
        currency = "BDT",
        merchantOrPayee = merchantOrPayee,
        walletHint = walletHint,
        categoryHint = categoryHint,
        note = note
    )

    @Test
    fun confirmedRecordTeachesCategoryAndWallet() {
        val memory = AiMemoryEngine.learnFromConfirmed(
            AiMemory(),
            candidate(note = "cha 50 tk"),
            categoryName = "Tea & Snacks",
            walletHint = "Cash",
            now = 1L
        )
        val applied = AiMemoryEngine.applyToCandidate(
            memory, candidate(note = "cha 60 tk")
        )
        assertEquals("Tea & Snacks", applied.categoryHint)
        assertEquals("Cash", applied.walletHint)
    }

    @Test
    fun correctionWinsOverGenericHintAfterRepeat() {
        var memory = AiMemory()
        repeat(2) {
            memory = AiMemoryEngine.learnFromConfirmed(
                memory,
                candidate(note = "bazar 500 tk"),
                categoryName = "Food & Dining",
                walletHint = "bKash",
                now = it.toLong()
            )
        }
        val applied = AiMemoryEngine.applyToCandidate(
            memory,
            candidate(note = "bazar 700 tk", categoryHint = "Groceries")
        )
        assertEquals("Food & Dining", applied.categoryHint)
        assertEquals("bKash", applied.walletHint)
    }

    @Test
    fun salaryConfirmationTeachesSalaryWalletAndAmount() {
        val memory = AiMemoryEngine.learnFromConfirmed(
            AiMemory(),
            candidate(
                type = "INCOME",
                amountMinor = 1_000_000,
                note = "salary 10000 tk bkash a eita add koro"
            ),
            categoryName = "Salary",
            walletHint = "bKash",
            now = 1L
        )
        assertEquals("bKash", memory.salaryWalletHint)
        assertEquals(1_000_000L, memory.salaryAmountMinor)
        val applied = AiMemoryEngine.applyToCandidate(
            memory,
            candidate(type = "INCOME", note = "salary peyechi 10000")
        )
        assertEquals("bKash", applied.walletHint)
    }

    @Test
    fun dismissalWeakensAndEventuallySuppresses() {
        var memory = AiMemoryEngine.learnFromConfirmed(
            AiMemory(),
            candidate(note = "cha 50 tk"),
            categoryName = "Tea & Snacks",
            walletHint = "Cash",
            now = 1L
        )
        repeat(2) {
            memory = AiMemoryEngine.learnFromDismissed(
                memory, candidate(note = "cha 50 tk"), now = 2L
            )
        }
        val applied = AiMemoryEngine.applyToCandidate(
            memory, candidate(note = "cha 60 tk")
        )
        assertNull(applied.categoryHint)
        assertNull(applied.walletHint)
    }

    @Test
    fun explicitTeachingInChat() {
        val (memory, learned) = AiMemoryEngine.learnFromChat(
            AiMemory(), "mone rekho amar salary bkash e ashe", now = 1L
        )
        assertEquals("bKash", memory.salaryWalletHint)
        assertTrue(learned!!.contains("bKash"))
        assertTrue(memory.facts.isNotEmpty())

        val (memory2, learned2) = AiMemoryEngine.learnFromChat(
            AiMemory(), "cha mane Tea & Snacks category", now = 1L
        )
        assertTrue(learned2!!.contains("Tea & Snacks"))
        val applied = AiMemoryEngine.applyToCandidate(
            memory2, candidate(note = "cha 40 tk")
        )
        assertEquals("Tea & Snacks", applied.categoryHint)

        val (_, learned3) = AiMemoryEngine.learnFromChat(
            AiMemory(), "how much did I spend?", now = 1L
        )
        assertNull(learned3)

        // A question is never a category lesson, even though
        // "what is my top category?" matches the teaching pattern.
        val (_, learned4) = AiMemoryEngine.learnFromChat(
            AiMemory(), "what is my top category?", now = 1L
        )
        assertNull(learned4)
        val (_, learned5) = AiMemoryEngine.learnFromChat(
            AiMemory(), "what is my top category", now = 1L
        )
        assertNull(learned5)
    }

    @Test
    fun languageStyleAdoptedAfterClearLead() {
        var memory = AiMemory()
        memory = AiMemoryEngine.observeLanguage(memory, "BANGLISH")
        assertNull(memory.languageStyle)
        memory = AiMemoryEngine.observeLanguage(memory, "BANGLISH")
        assertEquals("BANGLISH", memory.languageStyle)
    }

    @Test
    fun jsonRoundTripAndMalformedInput() {
        var memory = AiMemoryEngine.learnFromConfirmed(
            AiMemory(),
            candidate(
                type = "INCOME",
                amountMinor = 1_000_000,
                note = "salary 10000 tk bkash a"
            ),
            categoryName = "Salary",
            walletHint = "bKash",
            now = 5L
        )
        memory = AiMemoryEngine.learnFromChat(
            memory, "mone rekho amar salary bkash e ashe", now = 6L
        ).first
        val restored = AiMemoryEngine.fromJson(
            AiMemoryEngine.toJson(memory)
        )
        assertEquals(memory.salaryWalletHint, restored.salaryWalletHint)
        assertEquals(memory.salaryAmountMinor, restored.salaryAmountMinor)
        assertEquals(memory.mappings.size, restored.mappings.size)
        assertEquals(memory.facts, restored.facts)
        assertTrue(AiMemoryEngine.fromJson("not json").isEmpty)
        assertTrue(AiMemoryEngine.fromJson(null).isEmpty)
        assertTrue(AiMemoryEngine.fromJson("{}").isEmpty)
    }

    @Test
    fun promptBlockHasLabelsOnlyNoFactsOrAmounts() {
        var memory = AiMemoryEngine.learnFromConfirmed(
            AiMemory(),
            candidate(
                type = "INCOME",
                amountMinor = 1_000_000,
                note = "salary 10000 tk bkash a"
            ),
            categoryName = "Salary",
            walletHint = "bKash",
            now = 1L
        )
        memory = AiMemoryEngine.learnFromChat(
            memory, "mone rekho amar basha Mirpur e", now = 2L
        ).first
        val block = AiMemoryEngine.promptBlock(memory)
        assertTrue(block.contains("salary"))
        assertTrue(block.contains("bKash"))
        assertFalse(block.contains("Mirpur"))
        assertFalse(block.contains("10000"))
        assertEquals("", AiMemoryEngine.promptBlock(AiMemory()))
        assertEquals(
            "",
            AiMemoryEngine.promptBlock(memory.copy(enabled = false))
        )
    }

    @Test
    fun disabledMemoryLearnsAndAppliesNothing() {
        val memory = AiMemoryEngine.learnFromConfirmed(
            AiMemory(enabled = false),
            candidate(note = "cha 50 tk"),
            categoryName = "Tea & Snacks",
            walletHint = "Cash",
            now = 1L
        )
        assertTrue(memory.mappings.isEmpty())
        val applied = AiMemoryEngine.applyToCandidate(
            memory.copy(
                mappings = listOf(
                    LearnedMapping("cha", "Tea & Snacks", "Cash")
                )
            ),
            candidate(note = "cha 50 tk")
        )
        assertNull(applied.categoryHint)
    }

    // -------------------------------------- stronger memory (2026-12-22)

    @Test
    fun statedPreferencesAreLearnedAndRecalled() {
        var memory = AiMemoryEngine.learnFromChat(
            AiMemory(),
            "amar salary proti masher 5 tarikhe ashe",
            now = 1L
        ).first
        assertEquals(5, memory.salaryDayOfMonth)

        memory = AiMemoryEngine.learnFromChat(
            memory,
            "basha vara proti mashe 12000 taka",
            now = 2L
        ).first
        assertEquals(1_200_000L, memory.rentAmountMinor)

        memory = AiMemoryEngine.learnFromChat(
            memory, "ami shob somoy bkash use kori", now = 3L
        ).first
        assertEquals("bKash", memory.usualWalletHint)
        val applied = AiMemoryEngine.applyToCandidate(
            memory, candidate(note = "bazar 500 tk")
        )
        assertEquals("bKash", applied.walletHint)

        memory = AiMemoryEngine.learnFromChat(
            memory, "amar wife er nam Rina", now = 4L
        ).first
        assertTrue(memory.personNames.contains("wife: Rina"))

        val summary = AiMemoryEngine.summaryLines(memory)
            .joinToString("\n")
        assertTrue(summary.contains("Salary day: 5"))
        assertTrue(summary.contains("wife: Rina"))

        // Names/rent/salary day never join the Gemini prompt.
        val block = AiMemoryEngine.promptBlock(memory)
        assertFalse(block.contains("Rina"))
        assertFalse(block.contains("12000"))
    }

    @Test
    fun questionsAndRecordsTeachNoPreferences() {
        val (asked, learnedAsk) = AiMemoryEngine.learnFromChat(
            AiMemory(), "amar salary kobe ashe?", now = 1L
        )
        assertNull(learnedAsk)
        assertNull(asked.salaryDayOfMonth)

        // A rent record is not a rent habit.
        val (record, _) = AiMemoryEngine.learnFromChat(
            AiMemory(), "basha vara dilam 12000 taka", now = 1L
        )
        assertNull(record.rentAmountMinor)
    }

    @Test
    fun secretsAreNeverStored() {
        val attempts = listOf(
            "mone rekho amar pin 1234",
            "remember my password is hunter2",
            "amar api key: abcdef123456",
            "mone rekho card number 1234 5678 9012 3456"
        )
        for (attempt in attempts) {
            val (memory, learned) = AiMemoryEngine.learnFromChat(
                AiMemory(), attempt, now = 1L
            )
            assertEquals(
                AiMemoryEngine.SECRET_NOT_STORED, learned
            )
            assertTrue(memory.facts.isEmpty())
            assertTrue(memory.isEmpty)
        }
        // A how-to about a key is not a secret.
        val (_, learnedHowTo) = AiMemoryEngine.learnFromChat(
            AiMemory(), "api key kivabe pabo?", now = 1L
        )
        assertNull(learnedHowTo)
        assertFalse(
            AiMemoryEngine.containsSecret("pin kivabe set korbo")
        )
    }

    @Test
    fun memoryCapsPruneAndImportFiltersSecrets() {
        var memory = AiMemory()
        repeat(40) { index ->
            memory = AiMemoryEngine.learnFromChat(
                memory, "remember fact number $index", now = 1L
            ).first
        }
        assertTrue(memory.facts.size <= 30)

        val restored = AiMemoryEngine.fromJson(
            AiMemoryEngine.toJson(
                AiMemory(
                    salaryDayOfMonth = 5,
                    usualWalletHint = "Nagad",
                    rentAmountMinor = 1_200_000L,
                    rentDayOfMonth = 10,
                    personNames = listOf("wife: Rina"),
                    facts = listOf("amar pin 1234", "basha Mirpur e")
                )
            )
        )
        assertEquals(5, restored.salaryDayOfMonth)
        assertEquals("Nagad", restored.usualWalletHint)
        assertEquals(1_200_000L, restored.rentAmountMinor)
        assertEquals(10, restored.rentDayOfMonth)
        assertEquals(listOf("wife: Rina"), restored.personNames)
        assertFalse(restored.facts.any { it.contains("1234") })
        assertTrue(restored.facts.contains("basha Mirpur e"))
    }


    @Test
    fun categoryWalletLearnedFromCorrections() {
        var memory = AiMemory()
        repeat(2) {
            memory = AiMemoryEngine.learnFromConfirmed(
                memory,
                candidate(note = "bazar 500 tk"),
                categoryName = "Groceries",
                walletHint = "bKash",
                now = it.toLong()
            )
        }
        // A new Groceries item fills the usual Groceries wallet.
        val applied = AiMemoryEngine.applyToCandidate(
            memory,
            candidate(
                note = "chal 800 tk", categoryHint = "Groceries"
            )
        )
        assertEquals("bKash", applied.walletHint)
        // An explicitly named wallet always wins over memory.
        val explicit = AiMemoryEngine.applyToCandidate(
            memory,
            candidate(
                note = "chal 800 tk",
                categoryHint = "Groceries",
                walletHint = "Cash"
            )
        )
        assertEquals("Cash", explicit.walletHint)
        // One confirmation is not a habit yet.
        val once = AiMemoryEngine.learnFromConfirmed(
            AiMemory(),
            candidate(note = "bazar 500 tk"),
            categoryName = "Groceries",
            walletHint = "bKash",
            now = 1L
        )
        assertNull(
            AiMemoryEngine.applyToCandidate(
                once,
                candidate(
                    note = "chal 800 tk",
                    categoryHint = "Groceries"
                )
            ).walletHint
        )
    }

    @Test
    fun salaryNogodHabitAndCorrectionKeywords() {
        val (memory, _) = AiMemoryEngine.learnFromChat(
            AiMemory(),
            "mone rekho amar salary nogod e ashe",
            now = 1L
        )
        assertEquals("Cash", memory.salaryWalletHint)

        // The merged correction note teaches salary -> Cash,
        // without filler words becoming keywords.
        val learned = AiMemoryEngine.learnFromConfirmed(
            AiMemory(),
            candidate(
                type = "INCOME",
                amountMinor = 3_000_000,
                note = "30k cash salary chilo"
            ),
            categoryName = "Salary",
            walletHint = "Cash",
            now = 1L
        )
        assertEquals("Cash", learned.salaryWalletHint)
        assertTrue(
            learned.mappings.any { it.keyword == "salary" }
        )
        assertFalse(
            learned.mappings.any {
                it.keyword == "chilo" || it.keyword == "kash"
            }
        )
    }

    @Test
    fun aiAnswerTeachesOfflinePatternKeywordsOnly() {
        // Online answer about a feature the local words did not
        // know: only keywords -> feature is kept, never the
        // question or answer text, and the same kind of
        // question then classifies offline.
        val memory = AiMemoryEngine.learnFromAiAnswer(
            AiMemory(),
            question = "gadget protection meyad check korbo kivabe",
            intentName = "UNKNOWN",
            featureId = null,
            answerText = "Warranty: Settings > Life > Warranty " +
                "theke meyad dekha jay.",
            now = 1L
        )
        assertTrue(memory.patterns.isNotEmpty())
        assertTrue(
            memory.patterns.all { it.target == "feature:warranty" }
        )
        assertFalse(
            AiMemoryEngine.toJson(memory).contains("Settings > Life")
        )
        assertFalse(
            AiMemoryEngine.promptBlock(memory).contains("gadget")
        )
        val offline = AdvisorEngine.classify(
            "gadget protection meyad check korbo kivabe",
            null, "BDT", memory = memory
        )
        assertEquals(AdvisorIntent.FEATURE_HELP, offline.intent)
        assertEquals("warranty", offline.featureId)
    }

    @Test
    fun aiAnswerTeachesIntentAndNeedsEvidence() {
        val memory = AiMemoryEngine.learnFromAiAnswer(
            AiMemory(),
            question = "snacks drinks outflow hocche naki",
            intentName = "SPENDING",
            featureId = null,
            answerText = "Hya, ei cycle e khoroch beshi.",
            now = 1L
        )
        val offline = AdvisorEngine.classify(
            "snacks drinks outflow hocche naki",
            null, "BDT", memory = memory
        )
        assertEquals(AdvisorIntent.SPENDING, offline.intent)
        // One stray keyword seen once is not evidence enough.
        assertNull(
            AiMemoryEngine.patternTargetFor(memory, "snacks?")
        )
        // A disliked answer fades the lesson.
        val unlearned = AiMemoryEngine.unlearnFromDisliked(
            memory, "snacks drinks outflow hocche naki", now = 2L
        )
        assertTrue(unlearned.patterns.isEmpty())
    }

    @Test
    fun aiRecordTeachesWordsAndSecretsTeachNothing() {
        val memory = AiMemoryEngine.learnFromAiRecord(
            AiMemory(),
            question = "osudh kinlam 450 tk",
            candidate = candidate(
                categoryHint = "Health", walletHint = "Cash",
                note = "medicine"
            ),
            now = 1L
        )
        val applied = AiMemoryEngine.applyToCandidate(
            memory, candidate(note = "osudh")
        )
        assertEquals("Health", applied.categoryHint)
        // No amount is ever stored as a keyword.
        assertFalse(
            memory.mappings.any { m -> m.keyword.any { it.isDigit() } }
        )
        val secret = AiMemoryEngine.learnFromAiAnswer(
            AiMemory(),
            question = "amar pin 1234 warranty kothay",
            intentName = "FEATURE_HELP",
            featureId = "warranty",
            answerText = "Warranty: Settings > Life > Warranty.",
            now = 1L
        )
        assertTrue(secret.patterns.isEmpty())
    }

    @Test
    fun patternsRoundTripAndBadTargetsDropped() {
        val memory = AiMemoryEngine.learnFromAiAnswer(
            AiMemory(),
            question = "snacks drinks outflow hocche naki",
            intentName = "SPENDING",
            featureId = null,
            answerText = "answer",
            now = 5L
        )
        val restored = AiMemoryEngine.fromJson(
            AiMemoryEngine.toJson(memory)
        )
        assertEquals(memory.patterns, restored.patterns)
        val tampered = AiMemoryEngine.fromJson(
            "{\"patterns\":[{\"keyword\":\"snacks\"," +
                "\"target\":\"intent:DELETE_EVERYTHING\"," +
                "\"count\":9},{\"keyword\":\"pin1234\"," +
                "\"target\":\"intent:SPENDING\",\"count\":9}]}"
        )
        assertTrue(tampered.patterns.isEmpty())
    }

}
