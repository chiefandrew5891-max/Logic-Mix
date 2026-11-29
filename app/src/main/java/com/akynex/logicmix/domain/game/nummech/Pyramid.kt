package com.akynex.logicmix.domain.game.nummech

import kotlin.random.Random

/** Расширение семейства Pyramid: несколько пропусков на разных уровнях. Клетка (row, col): row 0 — вершина. */
data class PyramidDef(
    val rows: Int, val values: List<Int>, val hidden: Set<Int>, val maxValue: Int, val useTiles: Boolean,
    override val difficulty: Int, override val seed: Long,
) : PuzzleDefinition {
    override val mechanic get() = NumMechanic.PYRAMID
    /** Плитки инвентаря (ID = индекс); значения могут повторяться. */
    val tiles: List<Int> get() = if (useTiles) hidden.sorted().map { values[it] }.sorted() else emptyList()
}

sealed interface PyramidAction {
    data class Put(val cell: Int, val value: Int, val tile: Int? = null) : PyramidAction
    data class Clear(val cell: Int) : PyramidAction
}

object PyramidRules {
    fun idx(r: Int, c: Int) = r * (r + 1) / 2 + c
    fun count(rows: Int) = rows * (rows + 1) / 2
    /** Уравнения: верх = левый низ + правый низ. */
    fun equations(rows: Int): List<Triple<Int, Int, Int>> = buildList {
        for (r in 0 until rows - 1) for (c in 0..r) add(Triple(idx(r, c), idx(r + 1, c), idx(r + 1, c + 1)))
    }
    fun valid(rows: Int, v: List<Int>) = v.size == count(rows) && v.all { it > 0 } && equations(rows).all { (t, a, b) -> v[t] == v[a] + v[b] }
}

object PyramidSolver {
    /** Решения при известных клетках; неизвестные: распространение + перебор из диапазона или из плиток. Возвращает (число, первое). */
    fun count(d: PyramidDef, known: List<Int?>, limit: Int = 2, budget: SearchBudget = SearchBudget(300_000, 2_000)): Pair<Int, List<Int>?> {
        val v = known.toMutableList(); val eqs = PyramidRules.equations(d.rows)
        val pool = if (d.useTiles) d.tiles.toMutableList().also { t -> known.indices.forEach { i -> if (known[i] != null && i in d.hidden) t.remove(known[i]!!) } } else null
        var cnt = 0; var first: List<Int>? = null
        fun propagate(trail: ArrayList<Int>): Boolean {
            var ch = true
            while (ch) {
                ch = false
                for ((t, a, b) in eqs) {
                    val n = listOf(t, a, b).count { v[it] == null }
                    if (n == 0) { if (v[t] != v[a]!! + v[b]!!) return false }
                    else if (n == 1) {
                        val x = when { v[t] == null -> v[a]!! + v[b]!!; v[a] == null -> v[t]!! - v[b]!!; else -> v[t]!! - v[a]!! }
                        val cell = if (v[t] == null) t else if (v[a] == null) a else b
                        if (x < 1 || x > d.maxValue * 2 * d.rows) return false
                        if (cell in d.hidden && d.useTiles && !pool!!.remove(x)) return false
                        v[cell] = x; trail.add(cell); ch = true
                    }
                }
            }
            return true
        }
        fun undo(trail: List<Int>) { for (c in trail) { if (c in d.hidden && d.useTiles) pool!!.add(v[c]!!); v[c] = null } }
        fun rec() {
            if (cnt >= limit || !budget.tick()) return
            val trail = ArrayList<Int>()
            if (!propagate(trail)) { undo(trail); return }
            val c = v.indices.firstOrNull { v[it] == null }
            if (c == null) { if (PyramidRules.valid(d.rows, v.map { it!! })) { if (first == null) first = v.map { it!! }; cnt++ } }
            else {
                val cands = if (d.useTiles) pool!!.distinct() else (1..d.maxValue).toList()
                for (x in cands) {
                    if (c in d.hidden && d.useTiles) pool!!.remove(x)
                    v[c] = x
                    rec()
                    v[c] = null
                    if (c in d.hidden && d.useTiles) pool!!.add(x)
                    if (cnt >= limit) break
                }
            }
            undo(trail)
        }
        rec(); return cnt to first
    }
    fun known(d: PyramidDef) = d.values.indices.map { if (it in d.hidden) null else d.values[it] }
}

data class PyramidGame(val def: PyramidDef, val cells: List<Int?> = PyramidSolver.known(def), val used: Map<Int, Int> = emptyMap(), val history: List<Pair<List<Int?>, Map<Int, Int>>> = emptyList()) : PuzzleGame<PyramidAction, PyramidGame> {
    override val moves get() = history.size
    override val solved get() = cells.all { it != null } && PyramidRules.valid(def.rows, cells.map { it!! })
    /** Клетки, связанные с выбранной: нижние пары и верхняя сумма. */
    fun related(cell: Int): Set<Int> = PyramidRules.equations(def.rows).filter { cell in listOf(it.first, it.second, it.third) }.flatMap { listOf(it.first, it.second, it.third) }.toSet() - cell
    override fun apply(action: PyramidAction): PyramidGame? {
        val nc = cells.toMutableList(); val nu = used.toMutableMap()
        when (action) {
            is PyramidAction.Put -> {
                if (action.cell !in def.hidden || action.value < 1) return null
                if (def.useTiles) {
                    val t = action.tile ?: return null
                    if (t !in def.tiles.indices || def.tiles[t] != action.value || nu.containsValue(t) && nu[action.cell] != t) return null
                    nu[action.cell] = t
                } else if (action.tile != null) return null
                if (nc[action.cell] == action.value && nu[action.cell] == action.tile) return null
                nc[action.cell] = action.value
            }
            is PyramidAction.Clear -> { if (action.cell !in def.hidden || nc[action.cell] == null) return null; nc[action.cell] = null; nu.remove(action.cell) }
        }
        return PyramidGame(def, nc, nu, history + (cells to used))
    }
    override fun undo() = if (history.isEmpty()) this else PyramidGame(def, history.last().first, history.last().second, history.dropLast(1))
    override fun reset() = PyramidGame(def)
    /** Решение достраивает текущие значения; иначе подсказка убрать неверно введённую клетку. */
    override fun hint(): PyramidAction? {
        if (solved) return null
        val (c, s) = PyramidSolver.count(def, cells, 1)
        if (c >= 1 && s != null) {
            // ставим клетку, значение которой выводится из текущих (наименее «свободную»)
            val i = def.hidden.sorted().firstOrNull { cells[it] == null } ?: return null
            val tile = if (def.useTiles) def.tiles.indices.firstOrNull { def.tiles[it] == s[i] && it !in used.values } else null
            return PyramidAction.Put(i, s[i], tile)
        }
        val i = def.hidden.sorted().lastOrNull { cells[it] != null } ?: return null
        return PyramidAction.Clear(i)
    }
    override fun encode() = (history + (cells to used)).joinToString("|") { (l, u) ->
        l.joinToString(",") { it?.toString() ?: "_" } + "#" + u.entries.joinToString(",") { "${it.key}:${it.value}" }
    }
    companion object {
        fun restore(def: PyramidDef, s: String): PyramidGame? = runCatching {
            val l = s.split("|").map { st ->
                val (cs, us) = st.split("#")
                cs.split(",").map { if (it == "_") null else it.toInt() } to
                    (if (us.isEmpty()) emptyMap() else us.split(",").associate { x -> x.split(":").let { it[0].toInt() to it[1].toInt() } })
            }
            if (l.any { it.first.size != def.values.size } || l.first().first != PyramidSolver.known(def)) return null
            PyramidGame(def, l.last().first, l.last().second, l.dropLast(1))
        }.getOrNull()
    }
}

object PyramidGenerator : PuzzleGenerator<PyramidDef> {
    override fun generate(difficulty: Int, seed: Long): PyramidDef? {
        val r = Random(seed)
        val rows = intArrayOf(0, 3, 4, 4, 5, 6)[difficulty.coerceIn(1, 5)] + if (difficulty == 3 && r.nextBoolean()) 1 else 0
        val hiddenN = when (difficulty) { 1 -> 1; 2 -> 2 + r.nextInt(2); 3 -> 3; 4 -> 4 + r.nextInt(2); else -> 6 + r.nextInt(3) }
        val maxV = 4 + difficulty * 2
        val tiles = difficulty in 2..4 && r.nextBoolean() || difficulty == 1
        repeat(200) {
            val base = List(rows) { r.nextInt(1, maxV + 1) }
            val v = MutableList(PyramidRules.count(rows)) { 0 }
            base.forEachIndexed { i, x -> v[PyramidRules.idx(rows - 1, i)] = x }
            for (rr in rows - 2 downTo 0) for (c in 0..rr) v[PyramidRules.idx(rr, c)] = v[PyramidRules.idx(rr + 1, c)] + v[PyramidRules.idx(rr + 1, c + 1)]
            val cells = v.indices.shuffled(r)
            var hidden = cells.take(hiddenN).toSet()
            // сложные уровни: пропуски на разных рядах
            if (difficulty >= 3 && hidden.map { rowOf(it) }.distinct().size < minOf(3, rows - 1)) return@repeat
            val d = PyramidDef(rows, v, hidden, maxV, tiles, difficulty, seed)
            if (PyramidSolver.count(d, PyramidSolver.known(d), 2).first == 1) return d
        }
        return null
    }
    private fun rowOf(i: Int): Int { var r = 0; while ((r + 1) * (r + 2) / 2 <= i) r++; return r }
}
