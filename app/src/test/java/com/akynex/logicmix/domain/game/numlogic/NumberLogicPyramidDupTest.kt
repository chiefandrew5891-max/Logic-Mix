package com.akynex.logicmix.domain.game.numlogic

import com.akynex.logicmix.domain.game.NumFamily
import com.akynex.logicmix.domain.game.nummech.NumMechCatalog
import com.akynex.logicmix.domain.game.nummech.NumMechanic
import com.akynex.logicmix.domain.game.nummech.PyramidDef
import org.junit.Assert.*
import org.junit.Test

class NumberLogicPyramidDupTest {
    /** Восстанавливает старую пирамиду (строки сверху вниз, "?"/"_" — неизвестные) распространением; null — не полностью. */
    private fun solveOld(rows: List<List<String>>): List<Int>? {
        val n = rows.size
        val v = rows.flatMap { r -> r.map { it.toIntOrNull() } }.toMutableList()
        fun idx(r: Int, c: Int) = r * (r + 1) / 2 + c
        var ch = true
        while (ch) {
            ch = false
            for (r in 0 until n - 1) for (c in 0..r) {
                val t = idx(r, c); val a = idx(r + 1, c); val b = idx(r + 1, c + 1)
                val u = listOf(t, a, b).filter { v[it] == null }
                if (u.size != 1) continue
                when (u[0]) { t -> v[t] = v[a]!! + v[b]!!; a -> v[a] = v[t]!! - v[b]!!; else -> v[b] = v[t]!! - v[a]!! }
                ch = true
            }
        }
        return if (v.all { it != null }) v.map { it!! } else null
    }

    @Test fun newPyramidsDoNotRepeatOldOnes() {
        val old = (0 until NumberLogicCareer.generatedCount).mapNotNull { g ->
            NumberLogicCareer.levelAt(NumberLogicCareer.total - NumberLogicCareer.generatedCount + g)
        }.filter { NumberLogicCareer.familyAt(it.id.removePrefix("nl-").toInt() - 1) == NumFamily.PYRAMID }
        assertEquals(NumberLogicCareer.BLOCKS, old.size)
        val oldFull = old.mapNotNull { p -> solveOld(p.rows)?.let { p.rows.size to it } }
        assertTrue(oldFull.size >= 8)
        val news = NumMechCatalog.entries.filter { it.mechanic == NumMechanic.PYRAMID }.map { NumMechCatalog.define(it) as PyramidDef }
        assertEquals(25, news.size)
        for (d in news) for ((rows, full) in oldFull) {
            if (rows != d.rows) continue
            assertNotEquals("full dup ${d.values}", full, d.values)
            assertNotEquals("base dup ${d.values}", full.takeLast(rows), d.values.takeLast(rows))
        }
    }
}
