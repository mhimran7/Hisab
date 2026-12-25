package com.hisabnest.app.domain

/**
 * Local-only performance samples (p95) for a few hot paths:
 * history page loads and cloud sync. Samples live in memory
 * only, hold operation names + durations (never user data,
 * amounts or text), and never leave the phone — there is no
 * telemetry upload. The structured summary line is for logcat
 * debugging on the user's own device.
 */
object PerfStats {

    private const val CAPACITY_PER_OP = 100

    private val samples = mutableMapOf<String, ArrayDeque<Long>>()

    @Synchronized
    fun record(operation: String, durationMillis: Long) {
        if (durationMillis < 0) return
        val queue = samples.getOrPut(operation) { ArrayDeque() }
        queue.addLast(durationMillis)
        while (queue.size > CAPACITY_PER_OP) queue.removeFirst()
    }

    @Synchronized
    fun count(operation: String): Int = samples[operation]?.size ?: 0

    /** 95th percentile in ms, or null when nothing sampled yet. */
    @Synchronized
    fun p95(operation: String): Long? {
        val queue = samples[operation] ?: return null
        if (queue.isEmpty()) return null
        val sorted = queue.sorted()
        // Nearest-rank: ceil(0.95 * n), 1-based.
        val rank = ((95 * sorted.size + 99) / 100).coerceIn(1, sorted.size)
        return sorted[rank - 1]
    }

    /** One structured line per sampled operation, e.g.
     *  "perf op=history_page n=12 p95_ms=84". */
    @Synchronized
    fun summaryLines(): List<String> =
        samples.keys.sorted().mapNotNull { op ->
            val p95 = p95(op) ?: return@mapNotNull null
            "perf op=$op n=${count(op)} p95_ms=$p95"
        }

    @Synchronized
    fun clear() = samples.clear()
}

/**
 * Circuit-breaker style retry delay for automatic cloud sync.
 * Repeated failures (offline, rules/permission errors) back off
 * exponentially instead of retrying every 5 minutes forever and
 * draining battery/data; the pending queue itself is persisted,
 * so nothing is lost, and connectivity returning or a local
 * change still triggers an immediate attempt. A success resets
 * the failure count (handled by the caller).
 */
object SyncBackoff {

    const val BASE_DELAY_MILLIS = 5L * 60 * 1000
    const val MAX_DELAY_MILLIS = 60L * 60 * 1000

    /** Delay before the next retry after [consecutiveFailures]
     *  failures in a row (1 = first failure). */
    fun delayMillis(consecutiveFailures: Int): Long {
        if (consecutiveFailures <= 1) return BASE_DELAY_MILLIS
        var delay = BASE_DELAY_MILLIS
        repeat(consecutiveFailures - 1) {
            delay = (delay * 2).coerceAtMost(MAX_DELAY_MILLIS)
        }
        return delay.coerceAtMost(MAX_DELAY_MILLIS)
    }
}
