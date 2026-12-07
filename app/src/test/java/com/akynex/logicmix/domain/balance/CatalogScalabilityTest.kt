package com.akynex.logicmix.domain.balance

import com.akynex.logicmix.domain.content.CategoryAvailability
import com.akynex.logicmix.core.locale.AppLanguage
import com.akynex.logicmix.domain.content.GameCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Stage 5P.1: synthetic catalogues. Selection must stay predictable when content grows well beyond today's size.
 * Desktop-JVM timings only; they bound the algorithmic cost, they are not device measurements.
 */
class CatalogScalabilityTest {
    private val lang = AppLanguage.ENGLISH
    private val avail = CategoryAvailability.arcadeAvailable(lang).toList()

    /** Clones real refs (real categories, registered mechanics, real difficulty mix) under fresh ids up to [n] rows. */
    private fun synthetic(n: Int): List<PuzzleRef> {
        val base = PuzzleCatalogIndex.forLanguage(lang.tag!!)
        return List(n) { i -> base[i % base.size].let { it.copy(id = "syn-$i-${it.id}") } }
    }

    private fun run(n: Int): Pair<Long, Set<String>> {
        val catalog = synthetic(n)
        val solved = mutableSetOf<String>()
        var state = DirectorState()
        val seen = mutableSetOf<String>()
        val t0 = System.nanoTime()
        repeat(30) {
            val ctx = SelectionContext(1 + it / 3, lang.tag!!, avail.toSet(), solved, catalog = catalog)
            val (s, r) = PuzzleDirector.career(state, ctx)
            state = s
            val ref = (r as SelectionResult.Picked).ref
            assertTrue("repeat ${ref.id}", seen.add(ref.id))
            solved += ref.id
            state = PuzzleDirector.solved(state, ref.id, 1 + it / 3)
        }
        return (System.nanoTime() - t0) / 30 / 1_000_000 to seen
    }

    @Test fun selectionScalesToTwentyThousandPuzzles() {
        for (n in listOf(3_000, 7_500, 10_000, 20_000)) {
            val (ms, seen) = run(n)
            println("SCALE n=$n avg select+solve = $ms ms (30 picks, ${seen.size} distinct)")
            assertEquals(30, seen.size)
            assertTrue(seen.all { it.startsWith("syn-") })
            assertTrue("n=$n took $ms ms per pick", ms < 400)
        }
    }

    @Test fun hundredThousandMetadataRowsStayCompact() {
        val catalog = synthetic(100_000)
        assertEquals(100_000, catalog.map { it.id }.toSet().size)
        val (ms, _) = run(100_000)
        println("SCALE n=100000 avg = $ms ms")
        assertTrue(ms < 2_000)
    }
}
