package com.akynex.logicmix.domain.game.nummech

import kotlin.random.Random

/** white[i] — клетка для цифры; иначе клетка-подсказка: right[i] — сумма вправо, down[i] — сумма вниз (0 — нет). */
data class KakuroDef(
    val w: Int, val h: Int, val white: List<Boolean>, val right: List<Int>, val down: List<Int>,
    override val difficulty: Int, override val seed: Long,
) : PuzzleDefinition { override val mechanic get() = NumMechanic.KAKURO }

class KRun(val cells: List<Int>, val sum: Int)

object KakuroRules {
    fun runs(d: KakuroDef): List<KRun> = buildList {
        for (y in 0 until d.h) { var x = 0
            while (x < d.w) {
                if (d.white[y * d.w + x]) { val s = x; while (x < d.w && d.white[y * d.w + x]) x++
                    if (s > 0 && x - s >= 1) add(KRun((s until x).map { y * d.w + it }, d.right[y * d.w + s - 1])) } else x++
            } }
        for (x in 0 until d.w) { var y = 0
            while (y < d.h) {
                if (d.white[y * d.w + x]) { val s = y; while (y < d.h && d.white[y * d.w + x]) y++
                    if (s > 0 && y - s >= 1) add(KRun((s until y).map { it * d.w + x }, d.down[(s - 1) * d.w + x])) } else y++
            } }
    }
    private val comboCache = HashMap<Int, List<Int>>()
    /** Маски цифр 1..9 (бит d-1) для набора из len различных цифр с суммой sum. */
    fun combos(len: Int, sum: Int): List<Int> = comboCache.getOrPut(len * 100 + sum) {
        val r = ArrayList<Int>()
        fun rec(d: Int, left: Int, s: Int, mask: Int) {
            if (left == 0) { if (s == 0) r.add(mask); return }
            for (x in d..9) { if (x > s) break; rec(x + 1, left - 1, s - x, mask or (1 shl (x - 1))) }
        }
        rec(1, len, sum, 0); r
    }
    /** Независимая проверка заполнения: все клетки заполнены, суммы верны, цифры в группе уникальны. */
    fun check(d: KakuroDef, v: List<Int>): Boolean {
        for (i in v.indices) if (d.white[i] && v[i] !in 1..9) return false
        return runs(d).all { r -> val xs = r.cells.map { v[it] }; xs.sum() == r.sum && xs.distinct().size == xs.size }
    }
    fun whiteCells(d: KakuroDef) = d.white.indices.filter { d.white[it] }
}

data class KResult(val count: Int, val solution: List<Int>?, val exhausted: Boolean, val other: List<Int>?)

object KakuroSolver {
    /** Решения при заданных цифрах fixed (0 — пусто): propagation по сочетаниям + backtracking. Возвращает (кол-во, первое, исчерпан бюджет). */
    fun count(d: KakuroDef, fixed: List<Int>, limit: Int = 2, budget: SearchBudget = SearchBudget(100_000, 2_000)): KResult {
        val runs = KakuroRules.runs(d); val n = d.white.size
        val cellRuns = Array(n) { ArrayList<Int>() }
        runs.forEachIndexed { i, r -> r.cells.forEach { cellRuns[it].add(i) } }
        val init = IntArray(n) { if (d.white[it]) (if (fixed[it] in 1..9) 1 shl (fixed[it] - 1) else 511) else 0 }
        var cnt = 0; var first: List<Int>? = null; var second: List<Int>? = null; var out = false
        val combos = runs.map { KakuroRules.combos(it.cells.size, it.sum) }
        fun propagate(m: IntArray): Boolean {
            var ch = true
            while (ch) {
                ch = false
                for ((ri, r) in runs.withIndex()) {
                    var union = 0; for (c in r.cells) union = union or m[c]
                    var allowed = 0
                    for (cm in combos[ri]) if (cm and union.inv() == 0) allowed = allowed or cm
                    if (allowed == 0) return false
                    for (c in r.cells) {
                        val nm = m[c] and allowed
                        if (nm == 0) return false
                        if (nm != m[c]) { m[c] = nm; ch = true }
                    }
                    for (c in r.cells) if (Integer.bitCount(m[c]) == 1) for (o in r.cells) if (o != c && m[o] and m[c] != 0) {
                        m[o] = m[o] and m[c].inv(); if (m[o] == 0) return false; ch = true
                    }
                }
            }
            return true
        }
        fun rec(m: IntArray) {
            if (cnt >= limit || out) return
            if (!budget.tick()) { out = true; return }
            if (!propagate(m)) return
            var best = -1; var bc = 10
            for (i in 0 until n) if (d.white[i]) { val c = Integer.bitCount(m[i]); if (c > 1 && c < bc) { bc = c; best = i } }
            if (best < 0) {
                val v = List(n) { if (d.white[it]) Integer.numberOfTrailingZeros(m[it]) + 1 else 0 }
                if (KakuroRules.check(d, v)) { if (first == null) first = v else if (second == null) second = v; cnt++ }
                return
            }
            for (b in 0 until 9) if (m[best] shr b and 1 == 1) {
                val c = m.copyOf(); c[best] = 1 shl b; rec(c)
                if (cnt >= limit || out) return
            }
        }
        rec(init)
        return KResult(cnt, first, out, second)
    }
}

sealed interface KakuroAction {
    data class Enter(val cell: Int, val digit: Int) : KakuroAction
    data class Clear(val cell: Int) : KakuroAction
    data class Note(val cell: Int, val digit: Int) : KakuroAction
}

data class KakuroGame(
    val def: KakuroDef, val v: List<Int> = List(def.white.size) { 0 }, val notes: List<Int> = List(def.white.size) { 0 },
    val history: List<Pair<List<Int>, List<Int>>> = emptyList(),
) : PuzzleGame<KakuroAction, KakuroGame> {
    val runs = KakuroRules.runs(def)
    override val moves get() = history.size
    override val solved get() = KakuroRules.check(def, v)
    /** Группы выбранной клетки (горизонталь и вертикаль) для подсветки. */
    fun groupsOf(cell: Int): List<List<Int>> = runs.filter { cell in it.cells }.map { it.cells }
    /** Клетки, нарушающие уникальность цифр (для информативной подсветки, без раскрытия решения). */
    fun duplicates(): Set<Int> = runs.flatMap { r -> r.cells.filter { v[it] != 0 && r.cells.count { o -> v[o] == v[it] } > 1 } }.toSet()
    override fun apply(action: KakuroAction): KakuroGame? {
        val nv = v.toMutableList(); val nn = notes.toMutableList()
        when (action) {
            is KakuroAction.Enter -> {
                if (!def.white[action.cell] || action.digit !in 1..9 || nv[action.cell] == action.digit) return null
                nv[action.cell] = action.digit; nn[action.cell] = 0
            }
            is KakuroAction.Clear -> {
                if (action.cell !in nv.indices || !def.white[action.cell] || nv[action.cell] == 0 && nn[action.cell] == 0) return null
                nv[action.cell] = 0; nn[action.cell] = 0
            }
            is KakuroAction.Note -> {
                if (action.cell !in nv.indices || !def.white[action.cell] || action.digit !in 1..9 || nv[action.cell] != 0) return null
                nn[action.cell] = nn[action.cell] xor (1 shl (action.digit - 1))
            }
        }
        return copy(v = nv, notes = nn, history = history + (v to notes))
    }
    override fun undo() = if (history.isEmpty()) this else copy(v = history.last().first, notes = history.last().second, history = history.dropLast(1))
    override fun reset() = KakuroGame(def)
    /** Неверная цифра → убрать её; иначе внести клетку с наименьшим числом кандидатов. */
    override fun hint(): KakuroAction? {
        if (solved) return null
        val (c, sol, _, _) = KakuroSolver.count(def, List(v.size) { 0 }, 1)
        if (c < 1 || sol == null) return null
        KakuroRules.whiteCells(def).firstOrNull { v[it] != 0 && v[it] != sol[it] }?.let { return KakuroAction.Clear(it) }
        val empty = KakuroRules.whiteCells(def).filter { v[it] == 0 }
        val cell = empty.minByOrNull { cand(it) } ?: return null
        return KakuroAction.Enter(cell, sol[cell])
    }
    private fun cand(cell: Int): Int {
        var m = 511
        for (r in runs) if (cell in r.cells) { for (o in r.cells) if (v[o] != 0) m = m and (1 shl (v[o] - 1)).inv()
            var u = 0; for (cm in KakuroRules.combos(r.cells.size, r.sum)) u = u or cm; m = m and u }
        return Integer.bitCount(m)
    }
    override fun encode() = (history + (v to notes)).joinToString("|") { (a, b) -> a.joinToString("") + ":" + b.joinToString(",") }
    companion object {
        fun restore(def: KakuroDef, s: String): KakuroGame? = runCatching {
            val l = s.split("|").map { p -> val (a, b) = p.split(":"); a.map { it.digitToInt() } to b.split(",").map { it.toInt() } }
            if (l.any { it.first.size != def.white.size || it.second.size != def.white.size }) return null
            if (l.first().first.any { it != 0 }) return null
            KakuroGame(def, l.last().first, l.last().second, l.dropLast(1))
        }.getOrNull()
    }
}

object KakuroGenerator : PuzzleGenerator<KakuroDef> {
    /** Крайние цифры дают меньше вариантов сочетаний, поэтому единственное решение встречается чаще. */
    private val WEIGHT = doubleArrayOf(3.0, 3.0, 2.0, 1.0, 1.0, 1.0, 2.0, 3.0, 3.0)
    override fun generate(difficulty: Int, seed: Long): KakuroDef? {
        val size = intArrayOf(0, 4, 5, 6, 7, 7)[difficulty.coerceIn(1, 5)]
        val start = System.nanoTime()
        for (attempt in 0 until 600) {
            if ((System.nanoTime() - start) / 1_000_000 > 6_000) break
            val r = Random(seed * 104729 + attempt)
            val white = pattern(size, r, intArrayOf(0, 22, 40, 36, 34, 28)[difficulty.coerceIn(1, 5)]) ?: continue
            val sol = fill(size, white, r) ?: continue
            val d = clues(size, white, sol, difficulty, seed)
            val res = KakuroSolver.count(d, List(size * size) { 0 }, 2, SearchBudget(20_000, 300))
            if (res.count == 1 && !res.exhausted && res.solution == sol) return d
        }
        return null
    }

    private fun pattern(n: Int, r: Random, blockPct: Int): List<Boolean>? {
        val w = MutableList(n * n) { it / n > 0 && it % n > 0 }
        fun valid(): Boolean {
            val whites = w.indices.filter { w[it] }
            for (c in whites) {
                val x = c % n; val y = c / n
                if (!((x > 1 && w[c - 1]) || (x < n - 1 && w[c + 1]))) return false
                if (!((y > 1 && w[c - n]) || (y < n - 1 && w[c + n]))) return false
            }
            val seen = HashSet<Int>(); val st = ArrayDeque<Int>(); st.add(whites[0]); seen.add(whites[0])
            while (st.isNotEmpty()) { val c = st.removeLast(); for (o in listOf(c - 1, c + 1, c - n, c + n)) if (o in w.indices && w[o] && (o % n == c % n || o / n == c / n) && seen.add(o)) st.add(o) }
            return seen.size == whites.size
        }
        val target = (n - 1) * (n - 1) * blockPct / 100
        var placed = 0
        for (c in w.indices.filter { w[it] }.shuffled(r)) {
            if (placed >= target) break
            w[c] = false
            if (valid()) placed++ else w[c] = true
        }
        return if (placed >= target * 2 / 3) w else null
    }

    private fun fill(n: Int, white: List<Boolean>, r: Random): List<Int>? {
        val d = KakuroDef(n, n, white, List(n * n) { 0 }, List(n * n) { 0 }, 1, 0)
        val runs = KakuroRules.runs(d)
        val cellRuns = Array(n * n) { ArrayList<KRun>() }; runs.forEach { rr -> rr.cells.forEach { cellRuns[it].add(rr) } }
        val g = IntArray(n * n); val cells = KakuroRules.whiteCells(d)
        var steps = 0
        fun rec(i: Int): Boolean {
            if (i == cells.size) return true
            if (steps++ > 20000) return false
            val c = cells[i]
            for (x in (1..9).sortedBy { -Math.log(1 - r.nextDouble()) / WEIGHT[it - 1] }) {
                if (cellRuns[c].any { rr -> rr.cells.any { g[it] == x } }) continue
                g[c] = x; if (rec(i + 1)) return true; g[c] = 0
            }
            return false
        }
        return if (rec(0)) g.toList() else null
    }

    private fun clues(n: Int, white: List<Boolean>, sol: List<Int>, difficulty: Int, seed: Long): KakuroDef {
        val right = IntArray(n * n); val down = IntArray(n * n)
        for (y in 0 until n) for (x in 0 until n) if (!white[y * n + x]) {
            var s = 0; var k = x + 1; while (k < n && white[y * n + k]) { s += sol[y * n + k]; k++ }
            right[y * n + x] = s
            s = 0; k = y + 1; while (k < n && white[k * n + x]) { s += sol[k * n + x]; k++ }
            down[y * n + x] = s
        }
        return KakuroDef(n, n, white, right.toList(), down.toList(), difficulty, seed)
    }
}
