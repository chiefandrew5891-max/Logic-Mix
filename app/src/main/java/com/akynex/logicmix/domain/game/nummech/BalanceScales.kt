package com.akynex.logicmix.domain.game.nummech

import kotlin.random.Random

/** EQUALIZE: уравновесить предмет; SUBSET: грузы только на правую чашу; HIDDEN: масса скрыта, выводится из подсказок;
 *  USE_ALL: разместить все грузы; MINIMAL: уложиться в минимальное число грузов. */
enum class ScaleKind { EQUALIZE, SUBSET, HIDDEN, USE_ALL, MINIMAL }

/** Уравновешенная конфигурация-подсказка: a*H + b*K = c (b<0 — K на другой чаше). */
data class ScaleClue(val a: Int, val b: Int, val c: Int)

/** Предмет всегда слева. Грузы различаются индексом (id), значения могут повторяться. */
data class BalanceScalesDef(
    val kind: ScaleKind, val itemMass: Int, val weights: List<Int>, val maxWeights: Int?,
    val clues: List<ScaleClue>, override val difficulty: Int, override val seed: Long,
) : PuzzleDefinition {
    override val mechanic get() = NumMechanic.BALANCE_SCALES
    /** В HIDDEN UI не должен показывать itemMass до завершения. */
    val massVisible get() = kind != ScaleKind.HIDDEN
}

sealed interface ScaleAction { data class Place(val weight: Int, val pan: Int) : ScaleAction } // pan: 0 — убрать, 1 — лево, 2 — право

object ScaleRules {
    fun left(d: BalanceScalesDef, a: List<Int>) = d.itemMass + d.weights.indices.filter { a[it] == 1 }.sumOf { d.weights[it] }
    fun right(d: BalanceScalesDef, a: List<Int>) = d.weights.indices.filter { a[it] == 2 }.sumOf { d.weights[it] }
    /** -1 левая чаша тяжелее (опускается), 0 равновесие, 1 правая тяжелее. */
    fun tilt(d: BalanceScalesDef, a: List<Int>) = right(d, a).compareTo(left(d, a))
    fun placed(a: List<Int>) = a.count { it != 0 }
    fun allowed(d: BalanceScalesDef, w: Int, pan: Int) =
        w in d.weights.indices && pan in 0..2 && !(d.kind == ScaleKind.SUBSET && pan == 1)
    fun isSolved(d: BalanceScalesDef, a: List<Int>): Boolean {
        if (tilt(d, a) != 0) return false
        if (d.maxWeights != null && placed(a) > d.maxWeights) return false
        if (d.kind == ScaleKind.USE_ALL && a.any { it == 0 }) return false
        if (d.kind == ScaleKind.SUBSET && a.any { it == 1 }) return false
        return true
    }
    /** Значения H, при которых существует K (1..max), удовлетворяющее всем подсказкам. */
    fun hiddenCandidates(clues: List<ScaleClue>, max: Int): Set<Int> {
        val r = HashSet<Int>()
        for (h in 1..max) for (k in 1..max) if (clues.all { it.a * h + it.b * k == it.c }) r.add(h)
        return r
    }
}

object ScaleSolver {
    /** fixed[i] != 0 — уже размещённые грузы остаются; остальные свободны. */
    fun solve(d: BalanceScalesDef, fixed: List<Int>, budget: SearchBudget = SearchBudget()): List<Int>? {
        val a = fixed.toMutableList(); val n = a.size
        fun rec(i: Int): Boolean {
            if (!budget.tick()) return false
            if (i == n) return ScaleRules.isSolved(d, a)
            if (fixed[i] != 0) return rec(i + 1)
            val opts = when (d.kind) { ScaleKind.USE_ALL -> listOf(1, 2); ScaleKind.SUBSET -> listOf(0, 2); else -> listOf(0, 1, 2) }
            for (p in opts) { a[i] = p; if (rec(i + 1)) return true }
            a[i] = 0; return false
        }
        return if (rec(0)) a else null
    }
    fun countSolutions(d: BalanceScalesDef, cap: Int = 1000): Int {
        val a = MutableList(d.weights.size) { 0 }; var c = 0
        fun rec(i: Int) {
            if (c >= cap) return
            if (i == a.size) { if (ScaleRules.isSolved(d, a)) c++; return }
            val opts = when (d.kind) { ScaleKind.USE_ALL -> listOf(1, 2); ScaleKind.SUBSET -> listOf(0, 2); else -> listOf(0, 1, 2) }
            for (p in opts) { a[i] = p; rec(i + 1) }
            a[i] = 0
        }
        rec(0); return c
    }
    /** Минимальное число грузов среди решений без ограничения числа. */
    fun minWeights(d: BalanceScalesDef): Int? {
        val a = MutableList(d.weights.size) { 0 }; var best: Int? = null
        fun rec(i: Int) {
            if (i == a.size) { if (ScaleRules.tilt(d, a) == 0) { val p = ScaleRules.placed(a); if (best == null || p < best!!) best = p }; return }
            for (p in 0..2) { a[i] = p; rec(i + 1) }
            a[i] = 0
        }
        rec(0); return best
    }
}

data class BalanceScalesGame(
    val def: BalanceScalesDef, val assign: List<Int> = List(def.weights.size) { 0 }, val history: List<List<Int>> = emptyList(),
) : PuzzleGame<ScaleAction, BalanceScalesGame> {
    override val moves get() = history.size
    override val solved get() = ScaleRules.isSolved(def, assign)
    val tilt get() = ScaleRules.tilt(def, assign)
    override fun apply(action: ScaleAction): BalanceScalesGame? {
        val a = action as ScaleAction.Place
        if (!ScaleRules.allowed(def, a.weight, a.pan) || assign[a.weight] == a.pan) return null
        return copy(assign = assign.toMutableList().also { it[a.weight] = a.pan }, history = history + listOf(assign))
    }
    override fun undo() = if (history.isEmpty()) this else copy(assign = history.last(), history = history.dropLast(1))
    override fun reset() = BalanceScalesGame(def)
    /** null — из текущей расстановки решения нет: предложить Undo/Reset. */
    override fun hint(): ScaleAction? {
        val s = ScaleSolver.solve(def, assign) ?: return null
        val i = assign.indices.firstOrNull { assign[it] == 0 && s[it] != 0 } ?: return null
        return ScaleAction.Place(i, s[i])
    }
    override fun encode() = (history + listOf(assign)).joinToString("|") { it.joinToString("") }
    companion object {
        fun restore(def: BalanceScalesDef, s: String): BalanceScalesGame? = runCatching {
            val l = s.split("|").map { p -> p.map { it.digitToInt() } }
            if (l.any { it.size != def.weights.size || it.any { v -> v !in 0..2 } } || l.first().any { it != 0 }) return null
            BalanceScalesGame(def, l.last(), l.dropLast(1))
        }.getOrNull()
    }
}

object BalanceScalesGenerator : PuzzleGenerator<BalanceScalesDef> {
    override fun generate(difficulty: Int, seed: Long): BalanceScalesDef? {
        val r = Random(seed)
        val pool = when (difficulty) {
            1 -> listOf(ScaleKind.EQUALIZE, ScaleKind.SUBSET)
            2 -> listOf(ScaleKind.EQUALIZE, ScaleKind.SUBSET, ScaleKind.USE_ALL)
            3 -> listOf(ScaleKind.SUBSET, ScaleKind.USE_ALL, ScaleKind.MINIMAL, ScaleKind.HIDDEN)
            4 -> listOf(ScaleKind.MINIMAL, ScaleKind.USE_ALL, ScaleKind.HIDDEN)
            else -> listOf(ScaleKind.HIDDEN, ScaleKind.MINIMAL, ScaleKind.USE_ALL)
        }
        val kind = pool[(seed.mod(pool.size.toLong())).toInt()]
        repeat(120) {
            val n = 3 + difficulty + if (kind == ScaleKind.MINIMAL) 1 else 0
            val maxW = 4 + 3 * difficulty
            val w = List(n) { r.nextInt(1, maxW + 1) }
            if (kind != ScaleKind.USE_ALL && w.distinct().size < n) return@repeat
            var def: BalanceScalesDef
            when (kind) {
                ScaleKind.EQUALIZE, ScaleKind.SUBSET -> {
                    val item = r.nextInt(2, w.sum() / 2 + 2)
                    if (difficulty >= 2 && item in w) return@repeat
                    def = BalanceScalesDef(kind, item, w, null, emptyList(), difficulty, seed)
                }
                ScaleKind.USE_ALL -> {
                    val side = List(n) { r.nextBoolean() }
                    val item = w.indices.filter { !side[it] }.sumOf { w[it] } - w.indices.filter { side[it] }.sumOf { w[it] }
                    if (item < 1) return@repeat
                    def = BalanceScalesDef(kind, item, w, null, emptyList(), difficulty, seed)
                }
                ScaleKind.MINIMAL -> {
                    val item = r.nextInt(w.max(), w.sum() / 2 + 3)
                    var t = BalanceScalesDef(kind, item, w, null, emptyList(), difficulty, seed)
                    val m = ScaleSolver.minWeights(t) ?: return@repeat
                    if (m < 2 + difficulty / 4) return@repeat
                    def = t.copy(maxWeights = m)
                }
                ScaleKind.HIDDEN -> {
                    val lim = 6 + 2 * difficulty
                    val h = r.nextInt(2, lim + 1); val k = r.nextInt(1, lim + 1)
                    val clues = ArrayList<ScaleClue>()
                    repeat(if (difficulty <= 3) 2 else 3) {
                        val a = r.nextInt(1, 4); val b = r.nextInt(-2, 3).let { x -> if (x == 0) 1 else x }
                        val c = a * h + b * k
                        if (c >= 1) clues.add(ScaleClue(a, b, c))
                    }
                    if (clues.size < 2 || ScaleRules.hiddenCandidates(clues, lim) != setOf(h)) return@repeat
                    def = BalanceScalesDef(kind, h, w, null, clues, difficulty, seed)
                }
            }
            val sol = ScaleSolver.solve(def, List(n) { 0 }) ?: return@repeat
            if (ScaleRules.placed(sol) < 2 && difficulty > 1) return@repeat
            return def
        }
        return null
    }
}
