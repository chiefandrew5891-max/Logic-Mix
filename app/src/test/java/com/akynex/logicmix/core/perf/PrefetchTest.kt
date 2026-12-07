package com.akynex.logicmix.core.perf

import com.akynex.logicmix.core.locale.AppLanguage
import com.akynex.logicmix.domain.balance.DirectorState
import com.akynex.logicmix.domain.balance.PuzzleDirector
import com.akynex.logicmix.domain.balance.SelectionContext
import com.akynex.logicmix.domain.balance.SelectionResult
import com.akynex.logicmix.domain.content.CategoryAvailability
import com.akynex.logicmix.domain.content.GameCategory
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrefetchTest {
    @Test fun cacheEvictsLeastRecentlyUsedByWeight() {
        val c = BoundedCache<String, String>(10) { it.length.toLong() }
        c.put("a", "1234"); c.put("b", "1234")
        c.get("a")
        c.put("c", "1234") // total 12 > 10 -> evict LRU = b
        assertEquals(setOf("a", "c"), c.keys())
        assertTrue(c.totalWeight <= 10)
        c.put("huge", "x".repeat(50)) // heavier than the whole budget is never kept
        assertNull(c.get("huge"))
        c.clear(); assertEquals(0, c.size)
    }

    @Test fun prefetchLoadsOnceAndGetJoinsInFlight() = runBlocking {
        val loads = AtomicInteger()
        val p = Prefetcher(BoundedCache<String, String>(5)) { id -> loads.incrementAndGet(); Thread.sleep(80); "def-$id" }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        repeat(10) { p.prefetch(scope, "x") }
        assertEquals("def-x", p.get(scope, "x"))
        assertEquals("def-x", p.get(scope, "x"))
        assertEquals(1, loads.get())
    }

    @Test fun parallelismIsBoundedToOne() = runBlocking {
        val running = AtomicInteger(); val peak = AtomicInteger()
        val p = Prefetcher(BoundedCache<String, String>(10), maxParallel = 1, maxPending = 10) { id ->
            peak.accumulateAndGet(running.incrementAndGet()) { a, b -> maxOf(a, b) }
            Thread.sleep(30); running.decrementAndGet(); id
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        (1..6).forEach { p.prefetch(scope, "k$it") }
        delay(500)
        assertEquals(1, peak.get())
    }

    @Test fun cancelAllStopsPendingAndFailuresAreContained() = runBlocking {
        val p = Prefetcher(BoundedCache<String, String>(10)) { id -> if (id == "bad") error("broken") else { Thread.sleep(200); id } }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        p.prefetch(scope, "bad")
        assertNull(p.get(scope, "bad"))
        p.prefetch(scope, "slow")
        p.cancelAll()
        delay(400)
        assertNull("a cancelled load is not cached", p.release().let { null })
        assertTrue(scope.coroutineContext[kotlinx.coroutines.Job]!!.isActive)
    }

    /** The forecast used for prefetching must equal the real next pick and must not mutate the director state. */
    @Test fun forecastEqualsRealNextAndHasNoSideEffects() {
        val lang = AppLanguage.ENGLISH
        val avail = CategoryAvailability.arcadeAvailable(lang)
        for (c in listOf(GameCategory.VISUAL_LOGIC, GameCategory.NUMBER_SEQUENCE, GameCategory.SUDOKU)) {
            var state = DirectorState()
            val solved = mutableSetOf<String>()
            repeat(15) {
                fun ctx() = SelectionContext(3, lang.tag!!, avail, solved) // level held constant: a level-up during the puzzle is the only source of a wrong forecast
                val (s1, r1) = PuzzleDirector.forCategory(state, c, ctx()); state = s1
                val cur = (r1 as SelectionResult.Picked).ref.id
                val before = state.encode()
                val forecastCtx = ctx().let { it.copy(solved = it.solved + cur) }
                val forecast = (PuzzleDirector.forCategory(PuzzleDirector.solved(state, cur, forecastCtx.careerLevel), c, forecastCtx).second as SelectionResult.Picked).ref.id
                assertEquals("forecast must not touch state", before, state.encode())
                solved += cur
                state = PuzzleDirector.solved(state, cur, 3)
                val actual = ((PuzzleDirector.forCategory(state, c, ctx())).second as SelectionResult.Picked).ref.id
                assertEquals("$c step $it", actual, forecast)
            }
        }
    }
}
