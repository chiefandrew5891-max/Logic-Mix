package com.akynex.logicmix.domain.visual.x

import kotlin.random.Random

/**
 * Untangle. A connected planar graph sits on an integer board [W]x[H]; the player drags free nodes (round, radius [R]) until no
 * edge crosses another. All geometry is exact (Long arithmetic on integer coordinates). Any layout with zero conflicts wins,
 * the reference embedding is only the proof of planarity and the source of hints.
 */
class UntanglePuzzle(
    override val id: String, override val difficulty: Int, override val genVersion: Int,
    val ea: List<Int>, val eb: List<Int>, val fixed: Set<Int>,
    val startX: List<Int>, val startY: List<Int>, val refX: List<Int>, val refY: List<Int>,
) : VxPuzzle {
    override val mechanic get() = VxMechanic.UNTANGLE
    val nodeCount get() = startX.size
    val edgeCount get() = ea.size
    val width = W
    val height = H
    val nodeRadius = R

    /** Precomputed once: edges touching each node (incremental checks only look at these). */
    val incident: List<List<Int>> = List(startX.size) { v -> ea.indices.filter { ea[it] == v || eb[it] == v } }

    fun edgesOfNode(v: Int) = incident[v]

    override val signature get() = "untg|$difficulty|${startX.size}|" + ea.indices.joinToString(";") { "${ea[it]}-${eb[it]}" } +
        "|" + fixed.sorted().joinToString(".") + "|" + startX.indices.joinToString(";") { "${startX[it]},${startY[it]}" } +
        "|" + refX.indices.joinToString(";") { "${refX[it]},${refY[it]}" }

    companion object { const val W = 1000; const val H = 1000; const val R = 28 }
}

/** Positions plus the cached number of conflicts (kept incrementally; [UntangleRules.fullCount] recomputes from scratch). */
class UgState(val xs: List<Int>, val ys: List<Int>, val conflicts: Int) {
    override fun equals(other: Any?) = other is UgState && xs == other.xs && ys == other.ys
    override fun hashCode() = xs.hashCode() * 31 + ys.hashCode()
}

sealed interface UgAct { data class Move(val node: Int, val x: Int, val y: Int) : UgAct }

object UntangleRules : VxRules<UntanglePuzzle, UgState, UgAct> {
    private fun orient(ax: Int, ay: Int, bx: Int, by: Int, cx: Int, cy: Int): Int =
        java.lang.Long.signum((bx - ax).toLong() * (cy - ay) - (by - ay).toLong() * (cx - ax))

    private fun onSeg(ax: Int, ay: Int, bx: Int, by: Int, px: Int, py: Int) =
        px >= minOf(ax, bx) && px <= maxOf(ax, bx) && py >= minOf(ay, by) && py <= maxOf(ay, by)

    /** Do two edges conflict: crossing or touching, collinear overlap, or (shared endpoint) running along each other. */
    fun pairConflict(p: UntanglePuzzle, xs: List<Int>, ys: List<Int>, e: Int, f: Int): Boolean {
        val a = p.ea[e]; val b = p.eb[e]; val c = p.ea[f]; val d = p.eb[f]
        val shared = when { a == c || a == d -> a; b == c || b == d -> b; else -> -1 }
        if (shared >= 0) {
            val o1 = if (shared == a) b else a
            val o2 = if (shared == c) d else c
            val ux = (xs[o1] - xs[shared]).toLong(); val uy = (ys[o1] - ys[shared]).toLong()
            val vx = (xs[o2] - xs[shared]).toLong(); val vy = (ys[o2] - ys[shared]).toLong()
            return ux * vy - uy * vx == 0L && ux * vx + uy * vy > 0
        }
        val o1 = orient(xs[a], ys[a], xs[b], ys[b], xs[c], ys[c]); val o2 = orient(xs[a], ys[a], xs[b], ys[b], xs[d], ys[d])
        val o3 = orient(xs[c], ys[c], xs[d], ys[d], xs[a], ys[a]); val o4 = orient(xs[c], ys[c], xs[d], ys[d], xs[b], ys[b])
        if (o1 * o2 < 0 && o3 * o4 < 0) return true
        if (o1 == 0 && onSeg(xs[a], ys[a], xs[b], ys[b], xs[c], ys[c])) return true
        if (o2 == 0 && onSeg(xs[a], ys[a], xs[b], ys[b], xs[d], ys[d])) return true
        if (o3 == 0 && onSeg(xs[c], ys[c], xs[d], ys[d], xs[a], ys[a])) return true
        if (o4 == 0 && onSeg(xs[c], ys[c], xs[d], ys[d], xs[b], ys[b])) return true
        return false
    }

    /** A node (not an endpoint of [e]) lying within the node radius of the edge body. */
    fun nodeHits(p: UntanglePuzzle, xs: List<Int>, ys: List<Int>, v: Int, e: Int): Boolean {
        val a = p.ea[e]; val b = p.eb[e]
        if (v == a || v == b) return false
        val dx = (xs[b] - xs[a]).toLong(); val dy = (ys[b] - ys[a]).toLong()
        val len2 = dx * dx + dy * dy
        if (len2 == 0L) return false
        val vx = (xs[v] - xs[a]).toLong(); val vy = (ys[v] - ys[a]).toLong()
        val dot = vx * dx + vy * dy
        if (dot <= 0 || dot >= len2) return false
        val cross = vx * dy - vy * dx
        return cross * cross < UntanglePuzzle.R.toLong() * UntanglePuzzle.R * len2
    }

    /** Conflicts that involve node [v] at its current coordinates (every conflict counted once). */
    private fun partial(p: UntanglePuzzle, xs: List<Int>, ys: List<Int>, v: Int): Int {
        var n = 0
        val inc = p.incident[v]
        for (e in inc) {
            for (f in 0 until p.edgeCount) {
                if (f == e) continue
                if (f < e && (p.ea[f] == v || p.eb[f] == v)) continue
                if (pairConflict(p, xs, ys, e, f)) n++
            }
        }
        for (e in 0 until p.edgeCount) if (nodeHits(p, xs, ys, v, e)) n++
        for (e in inc) for (u in 0 until p.nodeCount) if (u != v && nodeHits(p, xs, ys, u, e)) n++
        return n
    }

    fun fullCount(p: UntanglePuzzle, xs: List<Int>, ys: List<Int>): Int {
        var n = 0
        for (e in 0 until p.edgeCount) for (f in e + 1 until p.edgeCount) if (pairConflict(p, xs, ys, e, f)) n++
        for (v in 0 until p.nodeCount) for (e in 0 until p.edgeCount) if (nodeHits(p, xs, ys, v, e)) n++
        return n
    }

    override fun initial(p: UntanglePuzzle) = UgState(p.startX, p.startY, fullCount(p, p.startX, p.startY))

    fun legal(p: UntanglePuzzle, s: UgState, v: Int, x: Int, y: Int): Boolean {
        if (v !in 0 until p.nodeCount || v in p.fixed) return false
        val r = UntanglePuzzle.R
        if (x < r || y < r || x > UntanglePuzzle.W - r || y > UntanglePuzzle.H - r) return false
        if (x == s.xs[v] && y == s.ys[v]) return false
        val lim = 4L * r * r
        for (u in 0 until p.nodeCount) {
            if (u == v) continue
            val dx = (s.xs[u] - x).toLong(); val dy = (s.ys[u] - y).toLong()
            if (dx * dx + dy * dy < lim) return false
        }
        return true
    }

    override fun apply(p: UntanglePuzzle, s: UgState, a: UgAct): UgState? = when (a) {
        is UgAct.Move -> if (!legal(p, s, a.node, a.x, a.y)) null else {
            val before = partial(p, s.xs, s.ys, a.node)
            val xs = s.xs.toMutableList().also { it[a.node] = a.x }
            val ys = s.ys.toMutableList().also { it[a.node] = a.y }
            UgState(xs, ys, s.conflicts - before + partial(p, xs, ys, a.node))
        }
    }

    override fun isSolved(p: UntanglePuzzle, s: UgState) = s.conflicts == 0

    // ---- UI data ----

    /** Pairs of edges in conflict (for highlighting). */
    fun crossings(p: UntanglePuzzle, s: UgState): List<Pair<Int, Int>> =
        buildList { for (e in 0 until p.edgeCount) for (f in e + 1 until p.edgeCount) if (pairConflict(p, s.xs, s.ys, e, f)) add(e to f) }

    /** (node, edge) pairs where a node sits on an unrelated edge. */
    fun nodesOnEdges(p: UntanglePuzzle, s: UgState): List<Pair<Int, Int>> =
        buildList { for (v in 0 until p.nodeCount) for (e in 0 until p.edgeCount) if (nodeHits(p, s.xs, s.ys, v, e)) add(v to e) }

    /** Edges that are part of any conflict. */
    fun problemEdges(p: UntanglePuzzle, s: UgState): Set<Int> =
        crossings(p, s).flatMap { listOf(it.first, it.second) }.toSet() + nodesOnEdges(p, s).map { it.second }

    // ---- hints ----

    private fun gridCell(v: Int) = (v * 5 / UntanglePuzzle.W).coerceIn(0, 4)

    /** The free node and target that reduce the conflicts the most (reference spot first, then the centres of a 5x5 grid). */
    private fun bestMove(p: UntanglePuzzle, s: UgState): Triple<Int, Int, Int>? {
        var best: Triple<Int, Int, Int>? = null; var bestDrop = 0
        val xs = s.xs.toMutableList(); val ys = s.ys.toMutableList()
        for (v in 0 until p.nodeCount) {
            if (v in p.fixed) continue
            val before = partial(p, xs, ys, v)
            if (before == 0) continue
            val ox = xs[v]; val oy = ys[v]
            val cands = ArrayList<Pair<Int, Int>>(26).also { c -> c += p.refX[v] to p.refY[v]; for (i in 0..4) for (j in 0..4) c += (100 + 200 * i) to (100 + 200 * j) }
            for ((cx, cy) in cands) {
                if (!legal(p, s, v, cx, cy)) continue
                xs[v] = cx; ys[v] = cy
                val drop = before - partial(p, xs, ys, v)
                xs[v] = ox; ys[v] = oy
                if (drop > bestDrop) { bestDrop = drop; best = Triple(v, cx, cy) }
            }
        }
        return best
    }

    override fun hint(p: UntanglePuzzle, s: UgState, level: Int): VxHint? {
        if (s.conflicts == 0) return null
        return when (level) {
            1 -> {
                val c = crossings(p, s).firstOrNull()
                if (c != null) VxHint(1, "untg.hint.crossing", listOf(c.first, c.second))
                else nodesOnEdges(p, s).firstOrNull()?.let { VxHint(1, "untg.hint.overlap", listOf(it.first, it.second)) }
            }
            2 -> bestMove(p, s)?.let { VxHint(2, "untg.hint.node", listOf(it.first)) }
            else -> bestMove(p, s)?.let { VxHint(3, "untg.hint.area", listOf(it.first, gridCell(it.second), gridCell(it.third))) }
        }
    }

    override fun encode(p: UntanglePuzzle, s: UgState) = s.xs.indices.joinToString(";") { "${s.xs[it]},${s.ys[it]}" }

    override fun decode(p: UntanglePuzzle, raw: String): UgState? {
        val f = raw.split(';')
        if (f.size != p.nodeCount) return null
        val xs = ArrayList<Int>(); val ys = ArrayList<Int>()
        for (t in f) {
            val q = t.split(','); if (q.size != 2) return null
            xs += q[0].toIntOrNull() ?: return null; ys += q[1].toIntOrNull() ?: return null
        }
        val r = UntanglePuzzle.R
        val lim = 4L * r * r
        for (v in xs.indices) {
            if (xs[v] < r || ys[v] < r || xs[v] > UntanglePuzzle.W - r || ys[v] > UntanglePuzzle.H - r) return null
            if (v in p.fixed && (xs[v] != p.startX[v] || ys[v] != p.startY[v])) return null
            for (u in 0 until v) { val dx = (xs[u] - xs[v]).toLong(); val dy = (ys[u] - ys[v]).toLong(); if (dx * dx + dy * dy < lim) return null }
        }
        return UgState(xs, ys, fullCount(p, xs, ys))
    }

    /** Smallest set of displaced nodes whose move to the reference spots clears everything (always a valid winning line). */
    override fun solution(p: UntanglePuzzle): List<UgAct> {
        val moved = (0 until p.nodeCount).filter { p.startX[it] != p.refX[it] || p.startY[it] != p.refY[it] }
        val subset = minimalClearingSet(p, moved) ?: return emptyList()
        return subset.map { UgAct.Move(it, p.refX[it], p.refY[it]) }
    }

    internal fun minimalClearingSet(p: UntanglePuzzle, moved: List<Int>): List<Int>? {
        if (moved.size > 12) return null
        var best: List<Int>? = null
        for (mask in 0 until (1 shl moved.size)) {
            val pick = moved.indices.filter { mask shr it and 1 == 1 }
            if (best != null && pick.size >= best.size) continue
            val xs = p.startX.toMutableList(); val ys = p.startY.toMutableList()
            for (i in pick) { xs[moved[i]] = p.refX[moved[i]]; ys[moved[i]] = p.refY[moved[i]] }
            if (fullCount(p, xs, ys) == 0) best = pick.map { moved[it] }
        }
        return best
    }
}

object UntangleMechanic : VxMechanicDef<UntanglePuzzle, UgState, UgAct>(VxMechanic.UNTANGLE, UntangleRules) {
    // nodes, edges, fixed, displaced, minimal moves needed
    private class Spec(val n: Int, val e: Int, val fixed: Int, val displaced: Int, val depth: Int)
    private fun spec(d: Int) = when (d) {
        1 -> Spec(6, 8, 0, 2, 2); 2 -> Spec(8, 11, 0, 3, 3); 3 -> Spec(10, 15, 0, 4, 3)
        4 -> Spec(10, 14, 3, 4, 3); else -> Spec(13, 19, 3, 5, 4)
    }

    private fun displaced(p: UntanglePuzzle) = (0 until p.nodeCount).filter { p.startX[it] != p.refX[it] || p.startY[it] != p.refY[it] }

    override fun problems(p: UntanglePuzzle): List<String> {
        val out = mutableListOf<String>()
        val sp = spec(p.difficulty)
        val ref = UntangleRules.fullCount(p, p.refX, p.refY)
        if (ref != 0) out += "reference layout is not planar"
        if (p.nodeCount != sp.n || p.edgeCount != sp.e || p.fixed.size != sp.fixed) out += "D${p.difficulty} wrong size"
        if (p.ea.indices.any { p.ea[it] == p.eb[it] } || p.ea.indices.map { minOf(p.ea[it], p.eb[it]) to maxOf(p.ea[it], p.eb[it]) }.toSet().size != p.edgeCount) out += "bad edges"
        // connectivity
        val seen = BooleanArray(p.nodeCount); val stack = ArrayDeque<Int>().also { it.add(0) }; seen[0] = true
        while (stack.isNotEmpty()) { val v = stack.removeLast(); for (e in p.incident[v]) { val w = if (p.ea[e] == v) p.eb[e] else p.ea[e]; if (!seen[w]) { seen[w] = true; stack.add(w) } } }
        if (seen.any { !it }) out += "graph is not connected"
        val lim = 4L * UntanglePuzzle.R * UntanglePuzzle.R
        for (a in 0 until p.nodeCount) for (b in a + 1 until p.nodeCount) {
            for ((xs, ys) in listOf(p.startX to p.startY, p.refX to p.refY)) {
                val dx = (xs[a] - xs[b]).toLong(); val dy = (ys[a] - ys[b]).toLong()
                if (dx * dx + dy * dy < lim) { out += "nodes overlap"; return out }
            }
        }
        if (p.fixed.any { p.startX[it] != p.refX[it] || p.startY[it] != p.refY[it] }) out += "fixed node displaced"
        if (UntangleRules.fullCount(p, p.startX, p.startY) == 0) out += "start already untangled"
        val mv = displaced(p)
        if (mv.size != sp.displaced) out += "wrong number of displaced nodes"
        val depth = UntangleRules.minimalClearingSet(p, mv)?.size ?: return out + "no clearing set"
        if (depth < sp.depth) out += "D${p.difficulty} too easy: $depth moves"
        return out
    }

    override fun generateOnce(d: Int, rnd: Random, id: String, genVersion: Int): GenOut<UntanglePuzzle> {
        val sp = spec(d)
        val r = UntanglePuzzle.R
        val cells = (0 until 16).shuffled(rnd).take(sp.n)
        val rx = cells.map { 125 + 250 * (it % 4) + rnd.nextInt(-80, 81) }
        val ry = cells.map { 125 + 250 * (it / 4) + rnd.nextInt(-80, 81) }
        // Planar embedding: connect first (shortest planar edges that join components), then fill up to the target.
        val cand = (0 until sp.n).flatMap { a -> (a + 1 until sp.n).map { b -> a to b } }
            .sortedBy { (a, b) -> val dx = (rx[a] - rx[b]).toLong(); val dy = (ry[a] - ry[b]).toLong(); dx * dx + dy * dy }
        val ea = ArrayList<Int>(); val eb = ArrayList<Int>()
        val comp = IntArray(sp.n) { it }
        fun root(x: Int): Int { var y = x; while (comp[y] != y) y = comp[y]; return y }
        fun planarWith(a: Int, b: Int): Boolean {
            val tmp = UntanglePuzzle("t", d, genVersion, ea + a, eb + b, emptySet(), rx, ry, rx, ry)
            return UntangleRules.fullCount(tmp, rx, ry) == 0
        }
        for ((a, b) in cand) { if (root(a) != root(b) && planarWith(a, b)) { ea += a; eb += b; comp[root(a)] = root(b) } }
        if ((0 until sp.n).any { root(it) != root(0) }) return GenOut.reject("embedding not connected")
        if (ea.size > sp.e) return GenOut.reject("spanning tree already too large")
        for ((a, b) in cand.shuffled(rnd).sortedBy { (x, y) -> val dx = (rx[x] - rx[y]).toLong(); val dy = (ry[x] - ry[y]).toLong(); (dx * dx + dy * dy) / 40000 }) {
            if (ea.size >= sp.e) break
            if (ea.indices.any { (ea[it] == a && eb[it] == b) || (ea[it] == b && eb[it] == a) }) continue
            if (planarWith(a, b)) { ea += a; eb += b }
        }
        if (ea.size != sp.e) return GenOut.reject("not enough planar edges")
        val fixed = (0 until sp.n).shuffled(rnd).take(sp.fixed).toSet()
        val free = (0 until sp.n).filter { it !in fixed }
        val moved = free.shuffled(rnd).take(sp.displaced)
        val sx = rx.toMutableList(); val sy = ry.toMutableList()
        val min = 3 * r
        for (v in moved) {
            var placed = false
            for (t in 0 until 40) {
                val x = r + rnd.nextInt(UntanglePuzzle.W - 2 * r + 1); val y = r + rnd.nextInt(UntanglePuzzle.H - 2 * r + 1)
                val ok = (0 until sp.n).all { u ->
                    val ox = if (u == v) rx[v] else sx[u]; val oy = if (u == v) ry[v] else sy[u]
                    val dx = (ox - x).toLong(); val dy = (oy - y).toLong()
                    val dr = (rx[u] - x).toLong().let { it * it } + (ry[u] - y).toLong().let { it * it }
                    dx * dx + dy * dy >= min.toLong() * min && dr >= min.toLong() * min
                }
                if (ok) { sx[v] = x; sy[v] = y; placed = true; break }
            }
            if (!placed) return GenOut.reject("no free spot for a displaced node")
        }
        val p = UntanglePuzzle(id, d, genVersion, ea, eb, fixed, sx, sy, rx, ry)
        val bad = problems(p)
        return if (bad.isEmpty()) GenOut.ok(p) else GenOut.reject(bad.first())
    }
}
