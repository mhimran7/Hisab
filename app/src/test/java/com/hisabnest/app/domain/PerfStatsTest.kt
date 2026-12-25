package com.hisabnest.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Local p95 samples + cloud-sync retry backoff. */
class PerfStatsTest {

    @Before
    fun reset() = PerfStats.clear()

    @Test
    fun p95NearestRank() {
        assertNull(PerfStats.p95("history_page"))
        for (ms in 1L..100L) PerfStats.record("history_page", ms)
        assertEquals(100, PerfStats.count("history_page"))
        assertEquals(95L, PerfStats.p95("history_page"))
    }

    @Test
    fun p95SingleAndSmallSamples() {
        PerfStats.record("cloud_sync", 420)
        assertEquals(420L, PerfStats.p95("cloud_sync"))
        PerfStats.record("cloud_sync", 100)
        // n=2, rank=ceil(1.9)=2 -> the larger sample.
        assertEquals(420L, PerfStats.p95("cloud_sync"))
    }

    @Test
    fun samplesAreCappedAndNegativeIgnored() {
        repeat(150) { PerfStats.record("op", it.toLong()) }
        assertEquals(100, PerfStats.count("op"))
        PerfStats.record("op", -5)
        assertEquals(100, PerfStats.count("op"))
    }

    @Test
    fun summaryLineIsStructured() {
        PerfStats.record("history_page", 84)
        val lines = PerfStats.summaryLines()
        assertEquals(1, lines.size)
        assertTrue(lines[0].contains("op=history_page"))
        assertTrue(lines[0].contains("p95_ms=84"))
    }

    @Test
    fun syncBackoffDoublesToCap() {
        val minute = 60_000L
        assertEquals(5 * minute, SyncBackoff.delayMillis(0))
        assertEquals(5 * minute, SyncBackoff.delayMillis(1))
        assertEquals(10 * minute, SyncBackoff.delayMillis(2))
        assertEquals(20 * minute, SyncBackoff.delayMillis(3))
        assertEquals(40 * minute, SyncBackoff.delayMillis(4))
        assertEquals(60 * minute, SyncBackoff.delayMillis(5))
        assertEquals(60 * minute, SyncBackoff.delayMillis(50))
    }
}
