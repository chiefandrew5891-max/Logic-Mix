package com.akynex.logicmix.domain.balance

import com.akynex.logicmix.core.balance.CompletionGate
import com.akynex.logicmix.core.locale.AppLanguage
import com.akynex.logicmix.domain.content.CategoryAvailability
import com.akynex.logicmix.domain.content.GameCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stage 5P.1: win -> record -> next, for every playable category, as the screens drive it. */
class CompletionFlowTest {
    private val lang = AppLanguage.ENGLISH
    private val cats = CategoryAvailability.arcadeAvailable(lang)

    private class App(val lang: AppLanguage) {
        var state = DirectorState()
        val solved = mutableSetOf<String>()
        var xp = 0
        fun ctx() = SelectionContext(1 + solved.size / 10, lang.tag!!, CategoryAvailability.arcadeAvailable(lang), solved)
        fun open(c: GameCategory): SelectionResult.Picked {
            val (s, r) = PuzzleDirector.forCategory(state, c, ctx())
            state = s
            return r as SelectionResult.Picked
        }
        fun career(): SelectionResult.Picked? {
            val (s, r) = PuzzleDirector.career(state, ctx())
            state = s
            return r as? SelectionResult.Picked
        }
        /** XP is paid by the repository only for the first solve of an id. */
        fun win(id: String, careerSlot: Boolean) {
            if (solved.add(id)) xp += 10
            state = PuzzleDirector.solved(state, id, 1 + solved.size / 10)
        }
    }

    @Test fun twentyConsecutivePuzzlesPerCategoryDirectEntry() {
        for (c in cats) {
            val app = App(lang)
            val seen = mutableListOf<String>()
            var puzzle = app.open(c)
            val size = PuzzleCatalogIndex.forLanguage(lang.tag!!).count { it.category == c }
            repeat(20) {
                val id = puzzle.ref.id
                assertEquals(c, puzzle.ref.category)
                // a repeat is legitimate only once the level's pool is exhausted, never twice in a row
                assertFalse("$c handed out $id twice in a row", seen.lastOrNull() == id)
                seen += id
                // a re-opened screen (recreation) keeps the same unsolved puzzle
                assertEquals(id, app.open(c).ref.id)
                app.win(id, false)
                puzzle = app.open(c)
            }
            assertTrue("$c rotates through its pool", seen.toSet().size >= minOf(size, 2))
            assertEquals("$c: XP once per distinct puzzle", 10 * seen.toSet().size, app.xp)
        }
    }

    @Test fun twentyMixedCareerStepsMoveForwardWithoutRepeatsOrDoubleXp() {
        val app = App(lang)
        val seen = mutableListOf<String>()
        repeat(60) {
            val p = app.career()!!
            assertFalse("career handed out ${p.ref.id} twice in a row", seen.lastOrNull() == p.ref.id)
            assertEquals("screen opens the career slot", p.ref.id, app.open(p.ref.category).ref.id)
            seen += p.ref.id
            app.win(p.ref.id, true)
            app.win(p.ref.id, true) // a duplicated win event never pays twice
        }
        assertEquals(10 * seen.toSet().size, app.xp)
        assertTrue(seen.map { it.substringBefore('-') }.toSet().size > 1)
    }

    @Test fun nextWaitsForTheWinToBeRecorded() = runBlocking {
        val gate = CompletionGate()
        val scope = CoroutineScope(Dispatchers.Default)
        val order = java.util.Collections.synchronizedList(mutableListOf<String>())
        gate.finish(scope) { delay(150); order += "recorded" }
        val job = gate.next(scope) { order += "next" }
        assertTrue(job)
        delay(400)
        assertEquals(listOf("recorded", "next"), order.toList())
    }

    @Test fun rapidRepeatedNextTapsRunOnce() = runBlocking {
        val gate = CompletionGate()
        val scope = CoroutineScope(Dispatchers.Default)
        val runs = java.util.concurrent.atomic.AtomicInteger()
        gate.finish(scope) { delay(100) }
        val accepted = (1..10).count { gate.next(scope) { delay(50); runs.incrementAndGet() } }
        delay(400)
        assertEquals(1, accepted)
        assertEquals(1, runs.get())
        assertTrue(gate.next(scope) { runs.incrementAndGet() }) // a later tap works again
        delay(100)
        assertEquals(2, runs.get())
    }

    @Test fun failedRecordStillSettlesTheSlotAndNextProceeds() = runBlocking {
        val gate = CompletionGate()
        val scope = CoroutineScope(Dispatchers.Default)
        val settled = java.util.concurrent.atomic.AtomicBoolean()
        val nextRan = java.util.concurrent.atomic.AtomicBoolean()
        gate.finish(scope, settle = { settled.set(true) }) { error("db down") }
        gate.next(scope) { nextRan.set(true) }
        delay(200)
        assertTrue(settled.get())
        assertTrue(nextRan.get())
    }

    @Test fun cancelledScreenStillSettlesAndFailedNextReleasesTheTap() = runBlocking {
        val gate = CompletionGate()
        val job = kotlinx.coroutines.SupervisorJob()
        val scope = CoroutineScope(Dispatchers.Default + job)
        val settled = java.util.concurrent.atomic.AtomicBoolean()
        gate.finish(scope, settle = { settled.set(true) }) { delay(10_000) }
        delay(50)
        job.cancel()
        delay(200)
        assertTrue("settle runs on cancellation", settled.get())

        val g2 = CompletionGate()
        val s2 = CoroutineScope(Dispatchers.Default)
        assertTrue(g2.next(s2) { error("boom") })
        delay(100)
        assertTrue("tap released after failure", g2.next(s2) { })
    }

    @Test fun stateRestoredFromEncodingKeepsTheSameUnsolvedPuzzle() {
        val app = App(lang)
        val first = app.open(GameCategory.VISUAL_LOGIC).ref.id
        val restored = App(lang).also { it.state = DirectorState.decode(app.state.encode()) }
        assertEquals(first, restored.open(GameCategory.VISUAL_LOGIC).ref.id)
        restored.win(first, false)
        assertFalse(first == restored.open(GameCategory.VISUAL_LOGIC).ref.id)
    }
}
