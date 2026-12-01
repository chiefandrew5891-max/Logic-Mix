package com.akynex.logicmix.domain.game.nummech

import kotlin.random.Random

/**
 * Number Mazes. Поле n×n, стены, Start и Finish. Ходы только по сторонам, без повторных клеток.
 * SUM: сумма клеток пути = target. INC: значения строго растут. PARITY: чётность чередуется, первая клетка имеет чётность target.
 * MULT: соседние на пути значения кратны друг другу. ARITH: стартовое значение, клетки применяют +v, −v, ×v, ÷v (только нацело), итог = target.
 * Start и Finish значений не имеют (в ARITH/SUM не участвуют).
 */
enum class MazeKind { SUM, INC, PARITY, MULT, ARITH }

data class MazeDef(
    val kind: MazeKind, val n: Int, val vals: List<Int>, val ops: List<Int>, val walls: Set<Int>,
    val start: Int, val finish: Int, val target: Int, val startValue: Int,
    override val difficulty: Int, override val seed: Long,
) : PuzzleDefinition {
    override val mechanic get() = NumMechanic.NUMBER_MAZE
    fun neighbors(c: Int): List<Int> {
        val r = c / n; val k = c % n
        return buildList {
            if (r > 0) add(c - n); if (r < n - 1) add(c + n); if (k > 0) add(c - 1); if (k < n - 1) add(c + 1)
        }.filter { it !in walls }
    }
}

object MazeRules {
    const val MAX_VALUE = 999
    fun initial(d: MazeDef): Int = when (d.kind) {
        MazeKind.SUM, MazeKind.INC -> 0
        MazeKind.PARITY -> d.target and 1
        MazeKind.MULT -> -1
        MazeKind.ARITH -> d.startValue
    }

    /** Новое состояние после входа в клетку или null, если правило нарушено. Состояние — одно число. */
    fun advance(d: MazeDef, s: Int, c: Int): Int? {
        if (c == d.finish) {
            return if ((d.kind == MazeKind.SUM || d.kind == MazeKind.ARITH) && s != d.target) null else s
        }
        val v = d.vals[c]
        return when (d.kind) {
            MazeKind.SUM -> (s + v).takeIf { it <= d.target }
            MazeKind.INC -> if (v > s) v else null
            MazeKind.PARITY -> if (v and 1 == s) 1 - s else null
            MazeKind.MULT -> if (s == -1 || v % s == 0 || s % v == 0) v else null
            MazeKind.ARITH -> when (d.ops[c]) {
                0 -> s + v
                1 -> s - v
                2 -> s * v
                else -> if (v > 0 && s % v == 0) s / v else null
            }?.takeIf { it in 0..MAX_VALUE }
        }
    }

    /** Полная проверка пути с нуля (независима от игры). */
    fun checkPath(d: MazeDef, path: List<Int>): Boolean {
        if (path.isEmpty() || path.first() != d.start || path.last() != d.finish) return false
        if (path.toSet().size != path.size) return false
        var s = initial(d)
        for (i in 1 until path.size) {
            if (path[i] in d.walls || path[i] !in d.neighbors(path[i - 1])) return false
            s = advance(d, s, path[i]) ?: return false
        }
        return true
    }
}

class MazeResult(val count: Int, val path: List<Int>?, val exhausted: Boolean)

object MazeSolver {
    fun solve(d: MazeDef, from: List<Int> = listOf(d.start), limit: Int = 2, budget: SearchBudget = SearchBudget(300_000, 1500)): MazeResult {
        var s = MazeRules.initial(d)
        for (i in 1 until from.size) s = MazeRules.advance(d, s, from[i]) ?: return MazeResult(0, null, false)
        var count = 0; var first: List<Int>? = null; var out = false
        val path = from.toMutableList(); val seen = from.toMutableSet()
        fun dfs(state: Int) {
            if (count >= limit || out) return
            val cur = path.last()
            if (cur == d.finish) { count++; if (first == null) first = path.toList(); return }
            if (!budget.tick()) { out = true; return }
            for (nb in d.neighbors(cur)) {
                if (nb in seen) continue
                val ns = MazeRules.advance(d, state, nb) ?: continue
                seen += nb; path += nb
                dfs(ns)
                path.removeAt(path.size - 1); seen -= nb
            }
        }
        dfs(s)
        return MazeResult(count, first, out)
    }
}

data class MazeStep(val cell: Int)

data class MazeGame(val def: MazeDef, val path: List<Int> = listOf(def.start)) : PuzzleGame<MazeStep, MazeGame> {
    override val moves get() = path.size - 1
    override val solved get() = path.last() == def.finish && MazeRules.checkPath(def, path)
    val state: Int get() = path.drop(1).fold(MazeRules.initial(def)) { s, c -> MazeRules.advance(def, s, c) ?: s }

    /** Шаг на соседнюю клетку; шаг на предыдущую клетку пути — откат. Нарушение правила или стена — null. */
    override fun apply(action: MazeStep): MazeGame? {
        val c = action.cell
        if (path.last() == def.finish) return if (path.size >= 2 && c == path[path.size - 2]) undo() else null
        if (path.size >= 2 && c == path[path.size - 2]) return undo()
        if (c !in 0 until def.n * def.n || c in def.walls || c in path || c !in def.neighbors(path.last())) return null
        MazeRules.advance(def, state, c) ?: return null
        return MazeGame(def, path + c)
    }
    override fun undo() = if (path.size <= 1) this else MazeGame(def, path.dropLast(1))
    override fun reset() = MazeGame(def)
    /** Следующий шаг по решению, совместимому с текущим путём; иначе откат на шаг назад; null — решено. */
    override fun hint(): MazeStep? {
        if (solved) return null
        MazeSolver.solve(def, path, 1).path?.let { return MazeStep(it[path.size]) }
        return if (path.size >= 2) MazeStep(path[path.size - 2]) else null
    }
    override fun encode() = path.joinToString(",")
    companion object {
        fun restore(def: MazeDef, s: String): MazeGame? = runCatching {
            val p = s.split(",").map { it.toInt() }
            if (p.first() != def.start) return null
            var g = MazeGame(def)
            for (c in p.drop(1)) g = g.apply(MazeStep(c)) ?: return null
            if (g.path != p) return null
            g
        }.getOrNull()
    }
}

object MazeGenerator : PuzzleGenerator<MazeDef> {
    private val SIZES = intArrayOf(0, 3, 4, 4, 5, 5)
    private fun kinds(d: Int) = when (d) {
        1 -> listOf(MazeKind.SUM)
        2 -> listOf(MazeKind.INC, MazeKind.PARITY, MazeKind.SUM)
        3 -> listOf(MazeKind.MULT, MazeKind.SUM, MazeKind.INC, MazeKind.PARITY)
        4 -> listOf(MazeKind.ARITH, MazeKind.MULT, MazeKind.PARITY)
        else -> listOf(MazeKind.ARITH, MazeKind.MULT, MazeKind.INC)
    }

    override fun generate(difficulty: Int, seed: Long): MazeDef? {
        val dl = difficulty.coerceIn(1, 5)
        val r = Random(seed)
        val n = SIZES[dl] + if (dl == 5 && r.nextInt(3) == 0) 1 else 0
        val kind = kinds(dl)[r.nextInt(kinds(dl).size)]
        repeat(600) {
            val path = randomPath(n, r, minLen = (n * n) / 2 + 1) ?: return@repeat
            makeDef(kind, n, path, dl, seed, r)?.let { d ->
                val res = MazeSolver.solve(d)
                if (res.count == 1 && !res.exhausted && MazeRules.checkPath(d, res.path!!)) return d
            }
        }
        return null
    }

    private fun randomPath(n: Int, r: Random, minLen: Int): List<Int>? {
        val total = n * n
        val start = r.nextInt(total)
        val path = mutableListOf(start); val seen = mutableSetOf(start)
        var steps = 0
        fun nb(c: Int): List<Int> {
            val x = c / n; val y = c % n
            return buildList { if (x > 0) add(c - n); if (x < n - 1) add(c + n); if (y > 0) add(c - 1); if (y < n - 1) add(c + 1) }
        }
        while (steps++ < 400) {
            val opts = nb(path.last()).filter { it !in seen }
            if (opts.isEmpty()) break
            val c = opts[r.nextInt(opts.size)]
            path += c; seen += c
            if (path.size >= minLen && r.nextInt(5) == 0) return path
        }
        return path.takeIf { it.size >= minOf(minLen, 4) }
    }

    private fun makeDef(kind: MazeKind, n: Int, path: List<Int>, dl: Int, seed: Long, r: Random): MazeDef? {
        val total = n * n
        val start = path.first(); val finish = path.last()
        val vals = MutableList(total) { 0 }; val ops = MutableList(total) { 0 }
        val onPath = path.toSet()
        val interior = path.subList(1, path.size - 1)
        var target = 0; var startValue = 0
        val offMax = when (kind) { MazeKind.SUM, MazeKind.PARITY -> 9; MazeKind.INC -> 20; MazeKind.MULT -> 36; MazeKind.ARITH -> 9 }
        for (c in 0 until total) if (c !in onPath) { vals[c] = 1 + r.nextInt(offMax); ops[c] = r.nextInt(4) }
        when (kind) {
            MazeKind.SUM -> { interior.forEach { vals[it] = 1 + r.nextInt(9) }; target = interior.sumOf { vals[it] } }
            MazeKind.INC -> {
                if (interior.size > 20) return null
                val v = (1..20).shuffled(r).take(interior.size).sorted()
                interior.forEachIndexed { i, c -> vals[c] = v[i] }
            }
            MazeKind.PARITY -> { target = r.nextInt(2); interior.forEachIndexed { i, c -> vals[c] = (1 + r.nextInt(5)) * 2 - 1 - ((i + target + 1) and 1) } }
            MazeKind.MULT -> {
                var cur = 1 + r.nextInt(12)
                for (c in interior) {
                    val cands = (1..36).filter { it != cur && (it % cur == 0 || cur % it == 0) }
                    if (cands.isEmpty()) return null
                    cur = cands[r.nextInt(cands.size)]; vals[c] = cur
                }
            }
            MazeKind.ARITH -> {
                var s = 1 + r.nextInt(9); startValue = s
                for (c in interior) {
                    val v = 1 + r.nextInt(if (dl >= 5) 6 else 9)
                    val opt = buildList {
                        add(0); if (s - v >= 0) add(1); if (s * v <= 99) add(2); if (s % v == 0) add(3)
                    }
                    val o = opt[r.nextInt(opt.size)]
                    vals[c] = v; ops[c] = o
                    s = when (o) { 0 -> s + v; 1 -> s - v; 2 -> s * v; else -> s / v }
                }
                target = s
            }
        }
        val wallP = when (dl) { 1 -> 0; 2 -> 10; 3 -> 15; 4 -> 20; else -> 25 }
        val walls = (0 until total).filter { it !in onPath && r.nextInt(100) < wallP }.toSet()
        return MazeDef(kind, n, vals, ops, walls, start, finish, target, startValue, dl, seed)
    }
}

enum class MazeReject { NOT_ADJACENT, DIAGONAL, WALL, VISITED, OVER_TARGET, WRONG_SUM, NOT_INCREASING, PARITY, NOT_MULTIPLE, ARITH }

object MazeHitTest {
    /** Клетка под точкой касания квадратного поля шириной [size] пикселей; -1 — вне поля. Те же размеры использует отрисовка (cell = size / n). */
    fun cellAt(n: Int, x: Float, y: Float, size: Float): Int {
        val cell = size / n
        val c = (x / cell).toInt(); val r = (y / cell).toInt()
        return if (x >= 0f && y >= 0f && c in 0 until n && r in 0 until n) r * n + c else -1
    }
}

/** Причина, по которой шаг на [cell] недопустим; null — шаг разрешён (в том числе откат на предыдущую клетку). Состояние игры не меняется. */
fun MazeGame.rejection(cell: Int): MazeReject? {
    if (apply(MazeStep(cell)) != null) return null
    val d = def
    if (cell !in 0 until d.n * d.n) return MazeReject.NOT_ADJACENT
    if (cell in d.walls) return MazeReject.WALL
    if (cell in path) return MazeReject.VISITED
    val last = path.last()
    if (cell !in d.neighbors(last)) {
        val dr = kotlin.math.abs(cell / d.n - last / d.n); val dc = kotlin.math.abs(cell % d.n - last % d.n)
        return if (dr == 1 && dc == 1) MazeReject.DIAGONAL else MazeReject.NOT_ADJACENT
    }
    if (cell == d.finish) return MazeReject.WRONG_SUM
    return when (d.kind) {
        MazeKind.SUM -> MazeReject.OVER_TARGET
        MazeKind.INC -> MazeReject.NOT_INCREASING
        MazeKind.PARITY -> MazeReject.PARITY
        MazeKind.MULT -> MazeReject.NOT_MULTIPLE
        MazeKind.ARITH -> MazeReject.ARITH
    }
}
