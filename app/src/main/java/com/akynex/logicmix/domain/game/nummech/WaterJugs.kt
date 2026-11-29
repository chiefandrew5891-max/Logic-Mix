package com.akynex.logicmix.domain.game.nummech

import kotlin.random.Random

/** closed=true: только переливания (объём сохраняется); false: ещё Fill/Empty. */
data class WaterJugsDef(
    val caps: List<Int>, val start: List<Int>, val goal: List<Int?>,
    val closed: Boolean, val maxMoves: Int?, override val difficulty: Int, override val seed: Long,
) : PuzzleDefinition { override val mechanic get() = NumMechanic.WATER_JUGS }

sealed interface JugAction {
    data class Pour(val from: Int, val to: Int) : JugAction
    data class Fill(val i: Int) : JugAction
    data class Empty(val i: Int) : JugAction
}

object WaterJugsRules {
    fun step(d: WaterJugsDef, s: List<Int>, a: JugAction): List<Int>? {
        val n = s.toMutableList()
        when (a) {
            is JugAction.Pour -> {
                if (a.from == a.to || a.from !in s.indices || a.to !in s.indices) return null
                val t = minOf(s[a.from], d.caps[a.to] - s[a.to])
                if (t <= 0) return null
                n[a.from] -= t; n[a.to] += t
            }
            is JugAction.Fill -> { if (d.closed || a.i !in s.indices || s[a.i] == d.caps[a.i]) return null; n[a.i] = d.caps[a.i] }
            is JugAction.Empty -> { if (d.closed || a.i !in s.indices || s[a.i] == 0) return null; n[a.i] = 0 }
        }
        return n
    }
    fun isGoal(d: WaterJugsDef, s: List<Int>) = d.goal.indices.all { d.goal[it] == null || d.goal[it] == s[it] }
    fun actions(d: WaterJugsDef, n: Int): List<JugAction> = buildList {
        for (i in 0 until n) for (j in 0 until n) if (i != j) add(JugAction.Pour(i, j))
        if (!d.closed) for (i in 0 until n) { add(JugAction.Fill(i)); add(JugAction.Empty(i)) }
    }
}

object WaterJugsSolver {
    /** BFS: путь действий от s до цели или null (нет решения/превышен бюджет). */
    fun solve(d: WaterJugsDef, from: List<Int> = d.start, budget: SearchBudget = SearchBudget()): List<JugAction>? {
        val acts = WaterJugsRules.actions(d, d.caps.size)
        val prev = HashMap<List<Int>, Pair<List<Int>, JugAction>?>()
        prev[from] = null
        val q = ArrayDeque<List<Int>>(); q.add(from)
        while (q.isNotEmpty()) {
            val c = q.removeFirst()
            if (!budget.tick()) return null
            if (WaterJugsRules.isGoal(d, c)) {
                val path = ArrayList<JugAction>(); var k = c
                while (true) { val p = prev[k] ?: break; path.add(p.second); k = p.first }
                return path.reversed()
            }
            for (a in acts) {
                val n = WaterJugsRules.step(d, c, a) ?: continue
                if (n !in prev) { prev[n] = c to a; q.add(n) }
            }
        }
        return null
    }
}

data class WaterJugsGame(
    val def: WaterJugsDef, val state: List<Int>, val history: List<List<Int>> = emptyList(),
) : PuzzleGame<JugAction, WaterJugsGame> {
    override val moves get() = history.size
    override val solved get() = WaterJugsRules.isGoal(def, state) && (def.maxMoves == null || moves <= def.maxMoves)
    override fun apply(action: JugAction): WaterJugsGame? {
        if (def.maxMoves != null && moves >= def.maxMoves) return null
        val n = WaterJugsRules.step(def, state, action) ?: return null
        return copy(state = n, history = history + listOf(state))
    }
    override fun undo() = if (history.isEmpty()) this else copy(state = history.last(), history = history.dropLast(1))
    override fun reset() = WaterJugsGame(def, def.start)
    /** null: из текущего состояния цель недостижима в лимите — предложить Undo/Reset. */
    override fun hint(): JugAction? {
        val p = WaterJugsSolver.solve(def, state) ?: return null
        if (def.maxMoves != null && moves + p.size > def.maxMoves) return null
        return p.firstOrNull()
    }
    override fun encode() = history.plus(listOf(state)).joinToString("|") { it.joinToString(",") }
    companion object {
        fun restore(def: WaterJugsDef, s: String): WaterJugsGame? = runCatching {
            val l = s.split("|").map { p -> p.split(",").map { it.toInt() } }
            if (l.any { it.size != def.caps.size } || l.first() != def.start) return null
            WaterJugsGame(def, l.last(), l.dropLast(1))
        }.getOrNull()
    }
}

object WaterJugsGenerator : PuzzleGenerator<WaterJugsDef> {
    override fun generate(difficulty: Int, seed: Long): WaterJugsDef? {
        val r = Random(seed)
        repeat(80) {
            val n = when (difficulty) { 1 -> 2; 2, 3 -> 3; 4 -> 3; else -> 4 }
            val caps = List(n) { r.nextInt(2, if (difficulty <= 2) 9 else 13) }
            if (caps.distinct().size < n) return@repeat
            val closed = n >= 3 && difficulty != 1 && r.nextBoolean() || difficulty >= 3 && n >= 3
            val start = if (closed) List(n) { if (it == 0) caps[0] else 0 }.also { } else List(n) { 0 }
            val base = WaterJugsDef(caps, start, List(n) { null }, closed, null, difficulty, seed)
            // перебираем цели из достижимых состояний, берём подходящую по минимальным ходам
            val dist = HashMap<List<Int>, Int>(); dist[start] = 0
            val q = ArrayDeque<List<Int>>(); q.add(start)
            val acts = WaterJugsRules.actions(base, n)
            while (q.isNotEmpty()) {
                val c = q.removeFirst()
                for (a in acts) { val x = WaterJugsRules.step(base, c, a) ?: continue; if (x !in dist) { dist[x] = dist[c]!! + 1; q.add(x) } }
                if (dist.size > 20_000) break
            }
            val lo = 2 + difficulty; val hi = 4 + difficulty * 2
            val cand = dist.filter { it.value in lo..hi && it.key != start && it.key.any { v -> v > 0 } }.keys.toList().sortedBy { it.toString() }
            if (cand.isEmpty()) return@repeat
            val g = cand[r.nextInt(cand.size)]
            // цель: полный набор (закрытая/распределение) либо один сосуд (открытая, простая)
            val goal: List<Int?> = if (!closed && difficulty <= 2) List(n) { if (it == g.indexOfFirst { v -> v > 0 }) g[it] else null } else g
            var def = base.copy(goal = goal)
            val sol = WaterJugsSolver.solve(def) ?: return@repeat
            if (sol.size < 2) return@repeat
            if (difficulty == 4) def = def.copy(maxMoves = sol.size + 1)
            return def
        }
        return null
    }
}
