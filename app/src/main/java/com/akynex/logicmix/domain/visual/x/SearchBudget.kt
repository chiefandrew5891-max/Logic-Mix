package com.akynex.logicmix.domain.visual.x

/**
 * Cooperative limit for searches that may run on a background thread: node count, wall-clock time and an external [cancel].
 * Searches call [tick] often and stop as soon as it returns false; a stopped search yields no result (and so charges no hint).
 * The clock is injectable (nanoseconds) so tests do not depend on real time.
 */
class SearchBudget(private val maxNodes: Int, private val timeLimitMs: Long, private val clock: () -> Long = System::nanoTime) {
    private val startNs = clock()
    @Volatile private var cancelled = false
    @Volatile var stopped = false
        private set
    var nodes = 0
        private set

    fun cancel() { cancelled = true; stopped = true }

    /** Counts one unit of work; false once the budget is spent, cancelled or out of time. */
    fun tick(): Boolean {
        if (stopped) return false
        if (cancelled || ++nodes > maxNodes || (clock() - startNs) / 1_000_000 >= timeLimitMs) stopped = true
        return !stopped
    }
}
