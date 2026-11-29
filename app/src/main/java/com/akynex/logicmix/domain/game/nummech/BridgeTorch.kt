package com.akynex.logicmix.domain.game.nummech

import java.util.PriorityQueue
import kotlin.random.Random

data class BridgeDef(val times: List<Int>, val limit: Int, override val difficulty: Int, override val seed: Long) : PuzzleDefinition {
    override val mechanic get() = NumMechanic.BRIDGE_TORCH
}

/** Переход: набор из 1–2 персонажей (битовая маска). */
data class Cross(val mask: Int)

/** Состояние: маска персонажей на дальнем берегу + сторона фонаря. */
data class BridgeState(val far: Int, val torchFar: Boolean)

object BridgeRules {
    fun cost(d: BridgeDef, mask: Int) = d.times.indices.filter { mask shr it and 1 == 1 }.maxOf { d.times[it] }
    fun valid(d: BridgeDef, s: BridgeState, mask: Int): Boolean {
        val c = Integer.bitCount(mask)
        if (c !in 1..2 || mask >= (1 shl d.times.size)) return false
        val side = if (s.torchFar) s.far else s.far.inv() and ((1 shl d.times.size) - 1)
        return mask and side.inv() == 0
    }
    fun next(s: BridgeState, mask: Int) = BridgeState(s.far xor mask, !s.torchFar)
    fun full(d: BridgeDef) = (1 shl d.times.size) - 1
    fun masks(n: Int) = buildList { for (i in 0 until n) { add(1 shl i); for (j in i + 1 until n) add((1 shl i) or (1 shl j)) } }
}

object BridgeSolver {
    /** Дейкстра: (минимальное время, путь) из состояния s; null при превышении бюджета. */
    fun solve(d: BridgeDef, s: BridgeState = BridgeState(0, false), budget: SearchBudget = SearchBudget()): Pair<Int, List<Cross>>? {
        val dist = HashMap<BridgeState, Int>(); val prev = HashMap<BridgeState, Pair<BridgeState, Int>>()
        val pq = PriorityQueue<Pair<Int, BridgeState>>(compareBy({ it.first }, { it.second.far }, { it.second.torchFar }))
        dist[s] = 0; pq.add(0 to s)
        val ms = BridgeRules.masks(d.times.size)
        while (pq.isNotEmpty()) {
            val (t, c) = pq.poll()
            if (t > (dist[c] ?: Int.MAX_VALUE)) continue
            if (!budget.tick()) return null
            if (c.far == BridgeRules.full(d)) {
                val path = ArrayList<Cross>(); var k = c
                while (true) { val p = prev[k] ?: break; path.add(Cross(p.second)); k = p.first }
                return t to path.reversed()
            }
            for (m in ms) {
                if (!BridgeRules.valid(d, c, m)) continue
                val n = BridgeRules.next(c, m); val nt = t + BridgeRules.cost(d, m)
                if (nt < (dist[n] ?: Int.MAX_VALUE)) { dist[n] = nt; prev[n] = c to m; pq.add(nt to n) }
            }
        }
        return null
    }
}

data class BridgeGame(
    val def: BridgeDef, val state: BridgeState = BridgeState(0, false), val elapsed: Int = 0,
    val history: List<Triple<BridgeState, Int, Int>> = emptyList(),
) : PuzzleGame<Cross, BridgeGame> {
    override val moves get() = history.size
    val finished get() = state.far == BridgeRules.full(def)
    override val solved get() = finished && elapsed <= def.limit
    override fun apply(action: Cross): BridgeGame? {
        if (!BridgeRules.valid(def, state, action.mask)) return null
        return BridgeGame(def, BridgeRules.next(state, action.mask), elapsed + BridgeRules.cost(def, action.mask),
            history + Triple(state, elapsed, action.mask))
    }
    override fun undo() = if (history.isEmpty()) this else history.last().let { BridgeGame(def, it.first, it.second, history.dropLast(1)) }
    override fun reset() = BridgeGame(def)
    /** null — лимит уже недостижим: предложить Undo/Reset. */
    override fun hint(): Cross? {
        val (best, path) = BridgeSolver.solve(def, state) ?: return null
        return if (elapsed + best <= def.limit) path.firstOrNull() else null
    }
    override fun encode() = history.joinToString(",") { it.third.toString() }
    companion object {
        fun restore(def: BridgeDef, s: String): BridgeGame? {
            var g = BridgeGame(def)
            if (s.isEmpty()) return g
            for (p in s.split(",")) g = g.apply(Cross(p.toIntOrNull() ?: return null)) ?: return null
            return g
        }
    }
}

object BridgeGenerator : PuzzleGenerator<BridgeDef> {
    override fun generate(difficulty: Int, seed: Long): BridgeDef? {
        val r = Random(seed)
        repeat(60) {
            val n = when (difficulty) { 1 -> 3; 2 -> 4; 3 -> 4; 4 -> 5; else -> 5 + r.nextInt(2) }
            val times = List(n) { r.nextInt(1, if (difficulty < 3) 8 else 13) }.sorted()
            if (times.distinct().size < n) return@repeat
            val base = BridgeDef(times, Int.MAX_VALUE, difficulty, seed)
            val best = BridgeSolver.solve(base)?.first ?: return@repeat
            // нужна «ловушка»: жадная стратегия (самый быстрый сопровождает) строго хуже оптимума
            if (difficulty >= 3 && greedy(times) <= best) return@repeat
            return base.copy(limit = best + if (difficulty <= 2) 2 else 0)
        }
        return null
    }
    /** Жадная стратегия: самый быстрый сопровождает каждого. */
    private fun greedy(t: List<Int>) = t.drop(1).sum() + (t.size - 2) * t[0]
}
