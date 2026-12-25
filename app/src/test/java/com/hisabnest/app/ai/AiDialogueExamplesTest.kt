package com.hisabnest.app.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The built-in dialogue training set is executable: every
 * single example and every multi-turn sequence must
 * classify to its trained record, so a parser change that
 * breaks a dialogue pattern fails here, not on the phone.
 */
class AiDialogueExamplesTest {

    @Test
    fun everyDialogueExampleClassifiesAsTrained() {
        assertTrue(AiDialogueExamples.singles.size >= 100)
        for (example in AiDialogueExamples.singles) {
            val result = AdvisorEngine.classify(
                example.text, null, "BDT"
            )
            val candidate = result.candidate
            assertNotNull(
                "no candidate for: ${example.text}",
                candidate
            )
            assertEquals(
                example.text, example.type, candidate!!.type
            )
            assertEquals(
                example.text,
                example.amountMinor,
                candidate.amountMinor
            )
            assertEquals(
                example.text,
                example.category,
                candidate.categoryHint
            )
            if (example.walletHint != null) {
                assertEquals(
                    example.text,
                    example.walletHint,
                    candidate.walletHint
                )
            }
        }
    }

    @Test
    fun everyDialogueSequenceClassifiesAsTrained() {
        assertTrue(AiDialogueExamples.sequences.size >= 20)
        for (sequence in AiDialogueExamples.sequences) {
            val previous = sequence.turns
                .dropLast(1).joinToString(" ")
            val result = AdvisorEngine.classify(
                sequence.turns.last(), null, "BDT",
                previousStatement = previous
            )
            val candidate = result.candidate
            assertNotNull(
                "no candidate for: ${sequence.turns}",
                candidate
            )
            assertEquals(
                sequence.turns.toString(),
                sequence.type,
                candidate!!.type
            )
            assertEquals(
                sequence.turns.toString(),
                sequence.amountMinor,
                candidate.amountMinor
            )
            assertEquals(
                sequence.turns.toString(),
                sequence.category,
                candidate.categoryHint
            )
            if (sequence.walletHint != null) {
                assertEquals(
                    sequence.turns.toString(),
                    sequence.walletHint,
                    candidate.walletHint
                )
            }
        }
    }

    @Test
    fun dialogueSuggestionFillsUnknownItemsOnly() {
        // Trained item words the keyword rules do not know.
        assertEquals(
            "Shopping",
            AiDialogueExamples.suggest("helmet kinlam 1200 tk")
                ?.category
        )
        assertEquals(
            "Salary",
            AiDialogueExamples.suggest("bonus ashche 7000 tk")
                ?.category
        )
        // One vague shared word teaches nothing.
        assertNull(
            AiDialogueExamples.suggest("payment korechi 500 tk")
        )
        assertNull(AiDialogueExamples.suggest("hello"))
    }

    @Test
    fun dialoguePatternsRideAlongForOnlineInterpretation() {
        val block = AiDialogueExamples.promptBlock(
            "ekjon amk gift koreche 2500 tk"
        )
        assertTrue(block.contains("INCOME / Gift"))
        val payload = Prompts.recordInterpretUserText(
            question = "ekjon amk gift koreche 2500 tk",
            previousStatement = null,
            walletLabels = listOf("bKash"),
            categoryLabels = listOf("Gift" to "INCOME"),
            learnedBlock = "",
            currency = "BDT",
            todayIso = "2026-12-24"
        )
        assertTrue(payload.contains("Dialogue patterns"))
        assertTrue(payload.contains("INCOME / Gift"))
    }
}
