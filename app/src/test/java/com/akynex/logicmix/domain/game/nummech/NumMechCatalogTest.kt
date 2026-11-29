package com.akynex.logicmix.domain.game.nummech

import org.junit.Assert.*
import org.junit.Test

class NumMechCatalogTest {
    private val es = NumMechCatalog.entries

    @Test fun countsAndIds() {
        assertEquals(295, es.size)
        assertEquals(es.size, es.map { it.id }.toSet().size)
        assertEquals((1..295).map { "nm-%03d".format(it) }, es.map { it.id })
        NumMechCatalog.PLAN.forEach { (m, c) -> assertEquals(m.name, c, es.count { it.mechanic == m }) }
        assertTrue(es.none { it.id.startsWith("ns-") || it.id.startsWith("nl-") })
    }

    @Test fun difficultyGrowsAndMixes() {
        val third = es.size / 3
        fun avg(l: List<NumMechEntry>) = l.map { it.difficulty }.average()
        assertTrue(avg(es.take(third)) < avg(es.drop(es.size - third)))
        assertTrue(es.take(30).all { it.difficulty <= 2 })
        assertTrue(es.take(11).map { it.mechanic }.toSet().size >= 6)
        NumMechCatalog.PLAN.keys.forEach { m -> assertEquals((1..5).toSet(), es.filter { it.mechanic == m }.map { it.difficulty }.toSet()) }
    }

    @Test fun everyEntryGeneratesUniqueAndStable() {
        val keys = HashSet<String>()
        for (e in es) {
            val d = NumMechCatalog.define(e)
            assertNotNull(e.id, d)
            assertEquals(e.mechanic, d!!.mechanic); assertEquals(e.difficulty, d.difficulty)
            assertTrue("dup ${e.id}", keys.add(e.mechanic.code + d.dedupKey))
            assertEquals(d, NumMechCatalog.define(e))
        }
    }
}
