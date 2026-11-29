package com.akynex.logicmix.domain.game.numlogic

import org.junit.Assert.*
import org.junit.Test

class NumberLogicCatalogTest {
    private val items = NumberLogicCatalog.items

    @Test fun mergesAllWithStableIds() {
        assertEquals(408, items.size)
        assertEquals(408, items.map { it.id }.toSet().size)
        assertEquals(113, items.count { it is NumberLogicItem.Classic })
        assertEquals(295, items.count { it is NumberLogicItem.Mech })
        (0 until NumberLogicCareer.total).forEach { assertEquals(it, (items.first { i -> i is NumberLogicItem.Classic && i.careerIndex == it } as NumberLogicItem.Classic).careerIndex) }
        assertEquals("ns-001", items.filterIsInstance<NumberLogicItem.Classic>()[0].id)
    }

    @Test fun newMechanicsFromFirstLevelsAndNoLongRuns() {
        assertTrue(items.take(15).any { it is NumberLogicItem.Mech })
        val mechs = items.take(40).filterIsInstance<NumberLogicItem.Mech>().map { it.entry.mechanic }.toSet()
        assertTrue(mechs.size >= 4)
        var run = 1
        for (i in 1 until items.size) {
            val a = (items[i - 1] as? NumberLogicItem.Mech)?.entry?.mechanic
            val b = (items[i] as? NumberLogicItem.Mech)?.entry?.mechanic
            run = if (a != null && a == b) run + 1 else 1
            assertTrue("run at $i", run <= 3)
        }
    }

    @Test fun difficultyGrowsSmoothly() {
        val q = items.size / 4
        val avg = (0..3).map { k -> items.drop(k * q).take(q).map { it.difficulty }.average() }
        assertTrue(avg.toString(), avg.zipWithNext().all { it.first <= it.second + 0.01 })
        assertTrue(items.take(20).map { it.difficulty }.average() <= 2.5)
        items.windowed(40).forEach { w -> assertTrue(w.maxOf { it.difficulty } - w.minOf { it.difficulty } <= 2) }
    }

    @Test fun lookupAndResume() {
        assertEquals(-1, NumberLogicCatalog.indexOf("zz"))
        assertEquals(items[100].id, NumberLogicCatalog.itemAt(NumberLogicCatalog.indexOf(items[100].id))!!.id)
        val solved = items.take(50).map { it.id }.toSet()
        assertEquals(items[50].id, NumberLogicCatalog.firstUnsolved(solved)!!.id)
    }
}
