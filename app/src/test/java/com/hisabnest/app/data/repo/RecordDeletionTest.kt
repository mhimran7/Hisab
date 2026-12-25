package com.hisabnest.app.data.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Record deletion classification and reversal math: plain
 * records go to Trash, managed records reverse their linked
 * entry permanently, and only truly unsafe records are blocked.
 */
class RecordDeletionTest {

    @Test
    fun `plain sources delete to trash`() {
        for (source in listOf(
            "MANUAL", "PAY_TRACK", "CONSUMABLE", "IMPORT", "CARD"
        )) {
            assertEquals(
                source,
                RecordDeleteKind.PLAIN_TRASH,
                recordDeleteKind(source, emiPlanId = null)
            )
            assertTrue(source, isUserDeletableSource(source))
            assertFalse(source, isManagedRecordSource(source))
        }
    }

    @Test
    fun `managed sources delete with linked reversal`() {
        for (source in listOf(
            "GOAL", "VAULT", "DPS", "BILL", "LOAN", "EMI"
        )) {
            assertEquals(
                source,
                RecordDeleteKind.MANAGED_REVERSAL,
                recordDeleteKind(source, emiPlanId = null)
            )
            assertTrue(source, isManagedRecordSource(source))
            // Managed records must never be duplicated as plain
            // records, which would double-count the money.
            assertFalse(source, isUserDeletableSource(source))
        }
    }

    @Test
    fun `emi linked expense and unknown sources are blocked`() {
        assertEquals(
            RecordDeleteKind.BLOCKED,
            recordDeleteKind("MANUAL", emiPlanId = "plan-1")
        )
        assertEquals(
            RecordDeleteKind.BLOCKED,
            recordDeleteKind("SOMETHING_ELSE", emiPlanId = null)
        )
    }

    @Test
    fun `deleting a pot deposit lowers the pot`() {
        // Goal saved 500.00, delete a 200.00 deposit -> 300.00.
        assertEquals(
            30_000L,
            potBalanceAfterEntryDeletion(50_000L, "DEPOSIT", 20_000L)
        )
        // Deleting the last deposit empties the pot exactly.
        assertEquals(
            0L,
            potBalanceAfterEntryDeletion(20_000L, "DEPOSIT", 20_000L)
        )
    }

    @Test
    fun `deleting a pot withdrawal raises the pot`() {
        assertEquals(
            50_000L,
            potBalanceAfterEntryDeletion(30_000L, "WITHDRAW", 20_000L)
        )
    }

    @Test
    fun `deleting an already withdrawn deposit is blocked`() {
        // Saved 100.00 after withdrawing from a 500.00 deposit:
        // removing that deposit would drive the pot negative.
        assertNull(
            potBalanceAfterEntryDeletion(10_000L, "DEPOSIT", 50_000L)
        )
    }

    @Test
    fun `invoice paid total drops and never goes negative`() {
        assertEquals(
            30_000L,
            invoicePaidAfterRecordDeletion(50_000L, 20_000L)
        )
        assertEquals(
            0L,
            invoicePaidAfterRecordDeletion(10_000L, 20_000L)
        )
    }

    @Test
    fun `closed loan reopens when a payment deletion leaves money owed`() {
        assertEquals(
            "ACTIVE",
            loanStatusAfterPaymentDeletion(
                status = "PAID",
                outstandingPrincipalMinor = 10_000L,
                interestRemainingMinor = 0L,
                feeDueMinor = 0L
            )
        )
        assertEquals(
            "ACTIVE",
            loanStatusAfterPaymentDeletion(
                status = "SETTLED",
                outstandingPrincipalMinor = 0L,
                interestRemainingMinor = 500L,
                feeDueMinor = 0L
            )
        )
        assertEquals(
            "ACTIVE",
            loanStatusAfterPaymentDeletion(
                status = "PAID",
                outstandingPrincipalMinor = 0L,
                interestRemainingMinor = 0L,
                feeDueMinor = 250L
            )
        )
    }

    @Test
    fun `closed loan stays closed when nothing is owed`() {
        assertEquals(
            "PAID",
            loanStatusAfterPaymentDeletion("PAID", 0L, 0L, 0L)
        )
        assertEquals(
            "SETTLED",
            loanStatusAfterPaymentDeletion("SETTLED", 0L, 0L, 0L)
        )
        assertEquals(
            "ACTIVE",
            loanStatusAfterPaymentDeletion("ACTIVE", 0L, 0L, 0L)
        )
    }

    @Test
    fun `delete results report deleted and blocked clearly`() {
        assertTrue(
            RecordDeleteResult(deletedRecordIds = listOf("a")).deleted
        )
        assertFalse(
            RecordDeleteResult(
                block = RecordDeleteBlock.EMI_LINKED_EXPENSE
            ).deleted
        )
        val bulk = BulkRecordDeleteResult(
            deletedRecordIds = listOf("a", "b"),
            trashIds = listOf("trash-a"),
            failures = listOf(
                RecordDeleteFailure(
                    "c",
                    RecordDeleteBlock.DPS_PLAN_CLOSED
                )
            )
        )
        assertEquals(2, bulk.deletedCount)
        assertEquals(1, bulk.failedCount)
    }
}
