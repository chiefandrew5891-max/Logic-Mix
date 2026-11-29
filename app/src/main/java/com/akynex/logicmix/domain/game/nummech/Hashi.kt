package com.akynex.logicmix.domain.game.nummech

import kotlin.random.Random

data class Island(val x: Int, val y: Int, val n: Int)
data class HashiDef(val w: Int, val h: Int, val islands: List<Island>, override val difficulty: Int, override val seed: Long) : PuzzleDefinition {
    override val mechanic get() = NumMechanic.HASHI
}
/** a < b — индексы островов; ребро соединяет ближайших соседей по строке/столбцу. */
data class HEdge(val a: Int, val b: Int)

class HashiTopology(val d: HashiDef) {
    val edges: List<HEdge>
    val conflicts: List<List<Int>>
    val incident: List<List<Int>>
    init {
        val es = ArrayList<HEdge>()
        for ((i, p) in d.islands.withIndex()) {
            d.islands.indices.filter { d.islands[it].y == p.y && d.islands[it].x > p.x }.minByOrNull { d.islands[it].x }?.let { if (d.islands[it].x - p.x >= 2) es.add(HEdge(i, it)) }
            d.islands.indices.filter { d.islands[it].x == p.x && d.islands[it].y > p.y }.minByOrNull { d.islands[it].y }?.let { if (d.islands[it].y - p.y >= 2) es.add(HEdge(i, it)) }
        }
        edges = es
        fun horiz(e: HEdge) = d.islands[e.a].y == d.islands[e.b].y
        conflicts = es.indices.map { i ->
            es.indices.filter { j -> j != i && horiz(es[i]) != horiz(es[j]) && crosses(es[i], es[j]) }
        }
        incident = d.islands.indices.map { i -> es.indices.filter { es[it].a == i || es[it].b == i } }
    }
    private fun crosses(e: HEdge, f: HEdge): Boolean {
        val (h, v) = if (d.islands[e.a].y == d.islands[e.b].y) e to f else f to e
        val y = d.islands[h.a].y; val x = d.islands[v.a].x
        return x > d.islands[h.a].x && x < d.islands[h.b].x && y > d.islands[v.a].y && y < d.islands[v.b].y
    }
}

object HashiValidator {
    /** Независимая проверка: растеризует мосты на сетке и проверяет геометрию, степени и связность. */
    fun check(d: HashiDef, t: HashiTopology, values: List<Int>): Boolean {
        if (values.size != t.edges.size || values.any { it !in 0..2 }) return false
        val grid = HashMap<Pair<Int, Int>, Char>()
        for (p in d.islands) grid[p.x to p.y] = 'I'
        val deg = IntArray(d.islands.size); val parent = IntArray(d.islands.size) { it }
        fun find(x: Int): Int { var r = x; while (parent[r] != r) r = parent[r]; return r }
        for ((i, e) in t.edges.withIndex()) {
            if (values[i] == 0) continue
            val a = d.islands[e.a]; val b = d.islands[e.b]
            if (a.x != b.x && a.y != b.y) return false
            val horiz = a.y == b.y
            val cells = if (horiz) (minOf(a.x, b.x) + 1 until maxOf(a.x, b.x)).map { it to a.y } else (minOf(a.y, b.y) + 1 until maxOf(a.y, b.y)).map { a.x to it }
            for (c in cells) {
                val o = grid[c]
                if (o != null) return false // остров или пересечение с другим мостом
                grid[c] = if (horiz) 'H' else 'V'
            }
            deg[e.a] += values[i]; deg[e.b] += values[i]
            parent[find(e.a)] = find(e.b)
        }
        if (d.islands.indices.any { deg[it] != d.islands[it].n }) return false
        return d.islands.indices.map { find(it) }.distinct().size == 1
    }
}

object HashiSolver {
    class Result(val count: Int, val solution: List<Int>?, val exhausted: Boolean)

    /** Перебор рёбер с отсечением по степеням и пересечениям; счёт решений до limit. */
    fun solve(d: HashiDef, t: HashiTopology = HashiTopology(d), limit: Int = 2, budget: SearchBudget = SearchBudget(400_000, 3_000)): Result {
        val m = t.edges.size
        // порядок рёбер: острова по BFS, чтобы быстрее «закрывать» острова
        val rank = IntArray(d.islands.size) { -1 }; var rc = 0
        val q = ArrayDeque<Int>(); q.add(0); rank[0] = rc++
        while (q.isNotEmpty()) {
            val c = q.removeFirst()
            for (e in t.incident[c]) { val o = if (t.edges[e].a == c) t.edges[e].b else t.edges[e].a; if (rank[o] < 0) { rank[o] = rc++; q.add(o) } }
        }
        if (rank.any { it < 0 }) return Result(0, null, false)
        val order = t.edges.indices.sortedWith(compareBy({ maxOf(rank[t.edges[it].a], rank[t.edges[it].b]) }, { minOf(rank[t.edges[it].a], rank[t.edges[it].b]) }))
        val pos = IntArray(m); order.forEachIndexed { p, e -> pos[e] = p }
        val vals = IntArray(m) { -1 }; val deg = IntArray(d.islands.size)
        val remaining = IntArray(d.islands.size) { t.incident[it].size }
        var count = 0; var first: List<Int>? = null; var out = false
        fun connected(): Boolean {
            val par = IntArray(d.islands.size) { it }
            fun f(x: Int): Int { var r = x; while (par[r] != r) r = par[r]; return r }
            for (i in 0 until m) if (vals[i] > 0) par[f(t.edges[i].a)] = f(t.edges[i].b)
            return d.islands.indices.all { f(it) == f(0) }
        }
        fun rec(p: Int) {
            if (count >= limit || out) return
            if (!budget.tick()) { out = true; return }
            if (p == m) { if (connected()) { if (first == null) first = vals.toList(); count++ }; return }
            val e = order[p]; val a = t.edges[e].a; val b = t.edges[e].b
            remaining[a]--; remaining[b]--
            for (v in 0..2) {
                if (v > 0 && t.conflicts[e].any { vals[it] > 0 }) break
                val na = deg[a] + v; val nb = deg[b] + v
                if (na > d.islands[a].n || nb > d.islands[b].n) break
                if (na + 2 * remaining[a] < d.islands[a].n || nb + 2 * remaining[b] < d.islands[b].n) continue
                if (remaining[a] == 0 && na != d.islands[a].n || remaining[b] == 0 && nb != d.islands[b].n) continue
                vals[e] = v; deg[a] = na; deg[b] = nb
                rec(p + 1)
                deg[a] -= v; deg[b] -= v; vals[e] = -1
            }
            remaining[a]++; remaining[b]++
        }
        // острова без рёбер: невозможно (n>=1)
        if (d.islands.indices.any { t.incident[it].isEmpty() }) return Result(0, null, false)
        rec(0)
        return Result(count, first, out)
    }
}

data class HashiGame(val def: HashiDef, val values: List<Int>, val history: List<List<Int>> = emptyList()) : PuzzleGame<Int, HashiGame> {
    val topo = HashiTopology(def)
    constructor(def: HashiDef) : this(def, List(HashiTopology(def).edges.size) { 0 })
    override val moves get() = history.size
    override val solved get() = HashiValidator.check(def, topo, values)
    /** Степень острова и выполнено ли его число (без раскрытия решения). */
    fun degree(i: Int) = topo.incident[i].sumOf { values[it] }
    /** Цикл 0 → 1 → 2 → 0; null, если мост пересекает уже проведённый. */
    override fun apply(action: Int): HashiGame? {
        if (action !in values.indices) return null
        val nv = (values[action] + 1) % 3
        if (nv > 0 && topo.conflicts[action].any { values[it] > 0 }) return null
        return HashiGame(def, values.toMutableList().also { it[action] = nv }, history + listOf(values))
    }
    override fun undo() = if (history.isEmpty()) this else HashiGame(def, history.last(), history.dropLast(1))
    override fun reset() = HashiGame(def)
    /** Ребро, значение которого нужно изменить; null — подсказки нет (нужен Undo/Reset или уже решено). */
    override fun hint(): Int? {
        val s = HashiSolver.solve(def, topo, 1).solution ?: return null
        val diff = values.indices.filter { values[it] != s[it] }
        // сначала убираем лишнее/ошибочное, чтобы цикл не блокировался пересечением
        return diff.firstOrNull { values[it] > s[it] && (values[it] + 1) % 3 == s[it] || values[it] == 2 && s[it] == 0 }
            ?: diff.firstOrNull { apply(it) != null && values[it] < s[it] }
            ?: diff.firstOrNull { apply(it) != null }
    }
    override fun encode() = (history + listOf(values)).joinToString("|") { it.joinToString("") }
    companion object {
        fun restore(def: HashiDef, s: String): HashiGame? = runCatching {
            val m = HashiTopology(def).edges.size
            val l = s.split("|").map { p -> p.map { it.digitToInt() } }
            if (l.any { it.size != m || it.any { v -> v !in 0..2 } }) return null
            HashiGame(def, l.last(), l.dropLast(1))
        }.getOrNull()
    }
}

object HashiGenerator : PuzzleGenerator<HashiDef> {
    override fun generate(difficulty: Int, seed: Long): HashiDef? {
        val size = intArrayOf(0, 5, 6, 7, 8, 9)[difficulty.coerceIn(1, 5)]
        val (lo, hi) = when (difficulty) { 1 -> 4 to 6; 2 -> 6 to 9; 3 -> 9 to 13; 4 -> 13 to 18; else -> 15 to 25 }
        repeat(400) { attempt ->
            val r = Random(seed * 7919 + attempt)
            val d = build(size, r.nextInt(lo, hi + 1), difficulty, seed, r) ?: return@repeat
            val t = HashiTopology(d)
            val res = HashiSolver.solve(d, t, 2)
            if (res.count == 1 && !res.exhausted && HashiValidator.check(d, t, res.solution!!)) return d
        }
        return null
    }

    private fun build(size: Int, count: Int, difficulty: Int, seed: Long, r: Random): HashiDef? {
        val pts = ArrayList<Pair<Int, Int>>(); val bridges = ArrayList<Triple<Int, Int, Int>>() // (a,b,value)
        val occ = HashMap<Pair<Int, Int>, Char>()
        val start = r.nextInt(size) to r.nextInt(size); pts.add(start); occ[start] = 'I'
        var guard = 0
        while (pts.size < count && guard++ < 500) {
            val ai = r.nextInt(pts.size); val a = pts[ai]
            val dir = r.nextInt(4); val len = r.nextInt(2, 5)
            val (dx, dy) = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)[dir]
            val tx = a.first + dx * len; val ty = a.second + dy * len
            if (tx !in 0 until size || ty !in 0 until size) continue
            val cells = (1..len).map { a.first + dx * it to a.second + dy * it }
            if (cells.any { it in occ }) continue
            val horiz = dy == 0
            cells.dropLast(1).forEach { occ[it] = if (horiz) 'H' else 'V' }
            occ[cells.last()] = 'I'; pts.add(cells.last())
            bridges.add(Triple(ai, pts.size - 1, if (r.nextInt(100) < 30 + difficulty * 5) 2 else 1))
        }
        if (pts.size < count) return null
        val deg = IntArray(pts.size)
        val prov = HashiDef(size, size, pts.map { Island(it.first, it.second, 1) }, difficulty, seed)
        val t = HashiTopology(prov)
        val vals = IntArray(t.edges.size)
        for ((a, b, v) in bridges) {
            val e = t.edges.indexOfFirst { (it.a == a && it.b == b) || (it.a == b && it.b == a) }
            if (e < 0) return null
            vals[e] = v
        }
        // дополнительные рёбра создают циклы и ложные маршруты
        for (e in t.edges.indices.shuffled(r)) {
            if (vals[e] == 0 && r.nextInt(100) < 35 && t.conflicts[e].none { vals[it] > 0 }) vals[e] = if (r.nextInt(100) < 30) 2 else 1
        }
        for ((i, e) in t.edges.withIndex()) { deg[e.a] += vals[i]; deg[e.b] += vals[i] }
        if (deg.any { it !in 1..8 }) return null
        return HashiDef(size, size, pts.mapIndexed { i, p -> Island(p.first, p.second, deg[i]) }, difficulty, seed)
    }
}
