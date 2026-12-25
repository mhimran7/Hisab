package com.hisabnest.app.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSectionsTest {

    @Test
    fun `legacy dashboard expands into combined list in place`() {
        val legacy = "balance=1,wallets=0,quick_actions=1,quick_log=1," +
            "bills=1,goals=1,debts=1,dashboard=1,recent=1,shortcuts=1"
        val combined = normalizeHomeSections(
            legacy,
            listOf("warranty", "budget")
        )
        assertFalse(combined.any { it.startsWith("dashboard=") })
        // Section order and toggles preserved.
        assertEquals("balance=1", combined[0])
        assertEquals("wallets=0", combined[1])
        // Selected cards expand at the dashboard position, in
        // their stored order; unselected cards follow, off.
        val cardEntries = combined.filter { it.startsWith("card_") }
        assertEquals(
            listOf(
                "card_warranty=1", "card_budget=1", "card_forecast=0",
                "card_health=0", "card_top_categories=0",
                "card_cash_flow=0", "card_weekend_cap=0",
                "card_investments=0", "card_shopping=0"
            ),
            cardEntries
        )
        assertTrue(
            combined.indexOf("card_warranty=1") <
                combined.indexOf("recent=1")
        )
        // Every item present exactly once.
        assertEquals(
            ALL_HOME_ITEMS.size,
            combined.map { it.substringBefore("=") }.distinct().size
        )
    }

    @Test
    fun `dashboard off keeps selected cards off`() {
        val legacy = "balance=1,debts=1,quick_log=1,dashboard=0,recent=1"
        val combined = normalizeHomeSections(
            legacy,
            listOf("budget", "debts", "consumables")
        )
        assertTrue("card_budget=0" in combined)
        // Debts/quick log sections were shown, so they stay on.
        assertTrue("debts=1" in combined)
        assertTrue("quick_log=1" in combined)
        assertEquals(
            1,
            combined.count { it.substringBefore("=") == "debts" }
        )
        assertEquals(
            1,
            combined.count { it.substringBefore("=") == "quick_log" }
        )
        assertEquals(ALL_HOME_ITEMS.size, combined.size)
    }

    @Test
    fun `debts card merges into single debts entry at card position`() {
        val legacy = "balance=1,debts=0,dashboard=1,recent=1"
        val combined = normalizeHomeSections(
            legacy,
            listOf("debts", "budget")
        )
        assertEquals(
            1,
            combined.count { it.substringBefore("=") == "debts" }
        )
        assertTrue("debts=1" in combined)
        assertTrue(
            combined.indexOf("debts=1") <
                combined.indexOf("card_budget=1")
        )
    }

    @Test
    fun `combined value is preserved as stored`() {
        val stored = "card_warranty=0,balance=1,recent=0,card_budget=1"
        val combined = normalizeHomeSections(stored, listOf("budget"))
        assertEquals(
            listOf("card_warranty=0", "balance=1", "recent=0", "card_budget=1"),
            combined.take(4)
        )
        assertEquals(ALL_HOME_ITEMS.size, combined.size)
    }

    @Test
    fun `empty value gives default order with card selection`() {
        val combined = normalizeHomeSections(null, listOf("budget"))
        assertEquals("balance=1", combined.first())
        assertTrue("card_budget=1" in combined)
        assertTrue("card_warranty=0" in combined)
        assertEquals(ALL_HOME_ITEMS.size, combined.size)
    }

    @Test
    fun `quick shortcuts default order and stored order`() {
        // Never chosen: the approved 4x2 defaults (seven + More).
        assertEquals(
            listOf(
                "calculators", "import", "categories", "templates",
                "contacts", "labels", "warranty"
            ),
            normalizeQuickShortcuts(null)
        )
        // Stored order is the user's order; unknown and
        // duplicate keys drop, nothing is re-sorted.
        assertEquals(
            listOf("labels", "calculators", "trash"),
            normalizeQuickShortcuts("labels,calculators,labels,bogus,trash")
        )
        // Explicitly emptied stays empty (More still shows).
        assertEquals(emptyList<String>(), normalizeQuickShortcuts(""))
        // Every default is a real catalog feature.
        assertTrue(DEFAULT_QUICK_SHORTCUTS.all { it in ALL_QUICK_SHORTCUTS })
    }
}
