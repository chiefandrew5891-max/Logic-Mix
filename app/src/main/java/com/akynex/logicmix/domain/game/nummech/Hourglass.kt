package com.akynex.logicmix.domain.game.nummech

import kotlin.random.Random

data class HourglassDef(val caps: List<Int>, val target: Int, override val difficulty: Int, override val seed: Long) : PuzzleDefinition {
    override val mechanic get() = NumMechanic.HOURGLASSES
}

/** upper — песок в верхней колбе; started=false — часы ещё не запускались. */
data class HourglassState(val upper: List<Int>, val started: List<Boolean>, val time: Int)

sealed interface HourAction { data class Flip(val i: Int) : HourAction; data object Advance : HourAction }

object HourglassRules {
    fun initial(d: HourglassDef) = HourglassState(d.caps, List(d.caps.size) { false }, 0)
    /** Sand physically in the upper bulb: a glass that was never turned has all its sand at the bottom, whatever `upper` holds. */
    fun sandUp(s: HourglassState, i: Int) = if (s.started[i]) s.upper[i] else 0
    fun running(s: HourglassState) = s.upper.indices.filter { s.started[it] && s.upper[it] > 0 }
    /** Событие: переворот или переход к ближайшему завершению (одновременные завершения обрабатываются вместе). */
    fun step(d: HourglassDef, s: HourglassState, a: HourAction): HourglassState? = when (a) {
        is HourAction.Flip -> {
            if (a.i !in s.upper.indices) null
            else if (!s.started[a.i]) s.copy(started = s.started.toMutableList().also { it[a.i] = true })
            else s.copy(upper = s.upper.toMutableList().also { it[a.i] = d.caps[a.i] - s.upper[a.i] })
        }
        HourAction.Advance -> {
            val run = running(s)
            if (run.isEmpty()) null else {
                val dt = run.minOf { s.upper[it] }
                s.copy(upper = s.upper.mapIndexed { i, u -> if (i in run) u - dt else u }, time = s.time + dt)
            }
        }
    }
    /** Цель: ровно в момент target завершилось пересыпание какой-либо колбы. */
    fun hit(d: HourglassDef, s: HourglassState, prevTime: Int) = s.time == d.target && prevTime < s.time
}

object HourglassSolver {
    /** Минимальное число действий до цели (BFS по событиям) либо null. */
    fun solve(d: HourglassDef, from: HourglassState = HourglassRules.initial(d), budget: SearchBudget = SearchBudget()): List<HourAction>? {
        val prev = HashMap<HourglassState, Pair<HourglassState, HourAction>?>(); prev[from] = null
        val q = ArrayDeque<HourglassState>(); q.add(from)
        val acts = d.caps.indices.map { HourAction.Flip(it) } + HourAction.Advance
        while (q.isNotEmpty()) {
            val c = q.removeFirst()
            if (!budget.tick()) return null
            for (a in acts) {
                val n = HourglassRules.step(d, c, a) ?: continue
                if (n.time > d.target || n in prev) continue
                prev[n] = c to a
                if (a == HourAction.Advance && n.time == d.target) {
                    val path = ArrayList<HourAction>(); var k = n
                    while (true) { val p = prev[k] ?: break; path.add(p.second); k = p.first }
                    return path.reversed()
                }
                q.add(n)
            }
        }
        return null
    }
}

data class HourglassGame(
    val def: HourglassDef, val state: HourglassState = HourglassRules.initial(def),
    val history: List<HourglassState> = emptyList(), val won: Boolean = false, val log: List<String> = emptyList(),
) : PuzzleGame<HourAction, HourglassGame> {
    override val moves get() = history.size
    override val solved get() = won
    override fun apply(action: HourAction): HourglassGame? {
        if (won) return null
        val n = HourglassRules.step(def, state, action) ?: return null
        val hit = action == HourAction.Advance && n.time == def.target
        return copy(state = n, history = history + state, won = hit, log = log + (if (action is HourAction.Flip) "f${action.i}" else "a"))
    }
    override fun undo() = if (history.isEmpty()) this else copy(state = history.last(), history = history.dropLast(1), won = false, log = log.dropLast(1))
    override fun reset() = HourglassGame(def)
    /** null — цель недостижима (время ушло): предложить Undo/Reset. */
    override fun hint(): HourAction? = HourglassSolver.solve(def, state)?.firstOrNull()
    override fun encode() = log.joinToString(",")
    companion object {
        fun restore(def: HourglassDef, s: String): HourglassGame? {
            var g = HourglassGame(def)
            if (s.isEmpty()) return g
            for (p in s.split(",")) {
                val a = if (p == "a") HourAction.Advance else p.removePrefix("f").toIntOrNull()?.let { HourAction.Flip(it) } ?: return null
                g = g.apply(a) ?: return null
            }
            return g
        }
    }
}

object HourglassGenerator : PuzzleGenerator<HourglassDef> {
    override fun generate(difficulty: Int, seed: Long): HourglassDef? {
        val r = Random(seed)
        repeat(100) {
            val n = if (difficulty >= 4 && r.nextInt(3) == 0) 3 else 2
            val caps = List(n) { r.nextInt(2, 6 + difficulty * 2) }
            if (caps.distinct().size < n) return@repeat
            val target = r.nextInt(caps.max() + 1, caps.max() * 2 + difficulty + 3)
            if (target in caps) return@repeat
            val d = HourglassDef(caps, target, difficulty, seed)
            val sol = HourglassSolver.solve(d) ?: return@repeat
            val flips = sol.size
            // обучающая простота: на уровне 1 решение короткое, дальше требуется планирование
            if (flips < 2 + difficulty || flips > 4 + difficulty * 3) return@repeat
            return d
        }
        return null
    }
}
