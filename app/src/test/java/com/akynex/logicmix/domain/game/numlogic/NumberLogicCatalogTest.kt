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

    @Test fun unreadyMechanicsAreNeverServed() {
        val none = NumberLogicCatalog.playable(emptySet())
        assertEquals(113, none.size)
        assertTrue(none.all { it is NumberLogicItem.Classic })
        assertEquals(items.filterIsInstance<NumberLogicItem.Classic>().map { it.id }, none.map { it.id })
        val one = NumberLogicCatalog.playable(setOf(com.akynex.logicmix.domain.game.nummech.NumMechanic.HASHI))
        assertEquals(113 + 30, one.size)
        assertEquals(408, NumberLogicCatalog.playable(com.akynex.logicmix.domain.game.nummech.NumMechanic.values().toSet()).size)
    }

    @Test fun stage3dBoardsExposeExactly303() {
                val ready = setOf(com.akynex.logicmix.domain.game.nummech.NumMechanic.WATER_JUGS, com.akynex.logicmix.domain.game.nummech.NumMechanic.BALANCE_SCALES, com.akynex.logicmix.domain.game.nummech.NumMechanic.COUNTERFEIT, com.akynex.logicmix.domain.game.nummech.NumMechanic.HOURGLASSES, com.akynex.logicmix.domain.game.nummech.NumMechanic.BRIDGE_TORCH, com.akynex.logicmix.domain.game.nummech.NumMechanic.HASHI, com.akynex.logicmix.domain.game.nummech.NumMechanic.NUMBER_MAZE)
        val playable = NumberLogicCatalog.playable(ready)
        assertEquals(303, playable.size)
        val byMech = playable.filterIsInstance<NumberLogicItem.Mech>().groupingBy { it.entry.mechanic }.eachCount()
        assertEquals(mapOf(com.akynex.logicmix.domain.game.nummech.NumMechanic.WATER_JUGS to 30, com.akynex.logicmix.domain.game.nummech.NumMechanic.BALANCE_SCALES to 30, com.akynex.logicmix.domain.game.nummech.NumMechanic.COUNTERFEIT to 25, com.akynex.logicmix.domain.game.nummech.NumMechanic.HOURGLASSES to 20, com.akynex.logicmix.domain.game.nummech.NumMechanic.BRIDGE_TORCH to 25, com.akynex.logicmix.domain.game.nummech.NumMechanic.HASHI to 30, com.akynex.logicmix.domain.game.nummech.NumMechanic.NUMBER_MAZE to 30), byMech)
        assertEquals(105, items.size - playable.size)
        assertTrue(playable.filterIsInstance<NumberLogicItem.Mech>().none { it.entry.mechanic !in ready })
    }

    @Test fun stageBreakdownAndVisualTestSequence() {
        val mech = items.filterIsInstance<NumberLogicItem.Mech>().groupingBy { it.entry.mechanic }.eachCount()
        val s3d = listOf(com.akynex.logicmix.domain.game.nummech.NumMechanic.BRIDGE_TORCH, com.akynex.logicmix.domain.game.nummech.NumMechanic.HASHI, com.akynex.logicmix.domain.game.nummech.NumMechanic.NUMBER_MAZE).sumOf { mech[it] ?: 0 }
        assertEquals(85, s3d)
        assertEquals(105, listOf(com.akynex.logicmix.domain.game.nummech.NumMechanic.MAGIC_SQUARE, com.akynex.logicmix.domain.game.nummech.NumMechanic.PYRAMID, com.akynex.logicmix.domain.game.nummech.NumMechanic.KAKURO, com.akynex.logicmix.domain.game.nummech.NumMechanic.CRYPTARITHM).sumOf { mech[it] ?: 0 })
        val seq = NumberLogicCatalog.visualTestSequence()
        assertEquals(33, seq.size)
        assertEquals(listOf(com.akynex.logicmix.domain.game.nummech.NumMechanic.WATER_JUGS, com.akynex.logicmix.domain.game.nummech.NumMechanic.BALANCE_SCALES, com.akynex.logicmix.domain.game.nummech.NumMechanic.COUNTERFEIT, com.akynex.logicmix.domain.game.nummech.NumMechanic.HOURGLASSES, com.akynex.logicmix.domain.game.nummech.NumMechanic.BRIDGE_TORCH, com.akynex.logicmix.domain.game.nummech.NumMechanic.HASHI, com.akynex.logicmix.domain.game.nummech.NumMechanic.NUMBER_MAZE, com.akynex.logicmix.domain.game.nummech.NumMechanic.MAGIC_SQUARE, com.akynex.logicmix.domain.game.nummech.NumMechanic.PYRAMID, com.akynex.logicmix.domain.game.nummech.NumMechanic.KAKURO, com.akynex.logicmix.domain.game.nummech.NumMechanic.CRYPTARITHM), seq.map { (it as NumberLogicItem.Mech).entry.mechanic }.distinct())
        assertEquals(33, seq.map { it.id }.toSet().size)
    }

    @Test fun legacyIdsStillResolve() {
        for (i in 0 until NumberLogicCareer.total) {
            val p = NumberLogicCareer.levelAt(i)!!
            assertTrue(p.id, NumberLogicCatalog.indexOf(p.id) >= 0)
            assertEquals(i, (items[NumberLogicCatalog.indexOf(p.id)] as NumberLogicItem.Classic).careerIndex)
        }
    }
}
