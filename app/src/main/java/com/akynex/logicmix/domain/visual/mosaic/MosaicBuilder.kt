package com.akynex.logicmix.domain.visual.mosaic

/** Cell label map on a regular lattice: every cell belongs to exactly one future piece. The lattice is only a construction aid; outlines become smooth curves. */
class RegionMap(val cols: Int, val rows: Int, val reg: IntArray)

internal class MosaicGraph(val edges: List<MosaicEdge>, val faces: List<List<EdgeRef>>, val labels: IntArray)

object MosaicBuilder {
    private const val SMOOTH_PASSES = 6
    private const val SUBSAMPLE = 3

    private fun rnd(seed: Int, a: Int, b: Int): Double {
        var h = seed * 73856093 xor a * 19349663 xor b * 83492791
        h = h xor (h ushr 13); h *= 0x5bd1e995; h = h xor (h ushr 15)
        return (h and 0xFFFFFF) / 16777216.0
    }

    /**
     * Turns a repaired region map into a planar graph. Each boundary between two regions is traced into a chain of lattice vertices, smoothed,
     * and stored as ONE edge used by both neighbours, so adjacent pieces can never disagree about their common border.
     */
    internal fun graph(map: RegionMap, w: Double, h: Double, seed: Int, minCells: Int): MosaicGraph {
        val cols = map.cols; val rows = map.rows
        val reg = MosaicRepair.repair(cols, rows, map.reg, minCells)
        val labelCount = (reg.maxOrNull() ?: -1) + 1
        fun cell(x: Int, y: Int) = if (x < 0 || y < 0 || x >= cols || y >= rows) -1 else reg[y * cols + x]
        val vw = cols + 1
        fun vid(x: Int, y: Int) = y * vw + x
        val cw = w / cols; val ch = h / rows
        val pos = Array((cols + 1) * (rows + 1)) { i ->
            val x = i % vw; val y = i / vw
            val onX = x == 0 || x == cols; val onY = y == 0 || y == rows
            val jx = if (onX) 0.0 else (rnd(seed, i, 1) - 0.5) * 0.6 * cw
            val jy = if (onY) 0.0 else (rnd(seed, i, 2) - 0.5) * 0.6 * ch
            MPt(x * cw + jx, y * ch + jy)
        }
        val junction = BooleanArray(pos.size)
        for (y in 0..rows) for (x in 0..cols) {
            var deg = 0
            if (cell(x - 1, y - 1) != cell(x, y - 1)) deg++
            if (cell(x - 1, y) != cell(x, y)) deg++
            if (cell(x - 1, y - 1) != cell(x - 1, y)) deg++
            if (cell(x, y - 1) != cell(x, y)) deg++
            junction[vid(x, y)] = deg != 2 || ((x == 0 || x == cols) && (y == 0 || y == rows))
        }

        // clockwise (y down) half-edges of every cell whose neighbour belongs to another region
        val next = Array(labelCount) { HashMap<Int, Int>() }
        for (y in 0 until rows) for (x in 0 until cols) {
            val r = cell(x, y)
            fun add(nx: Int, ny: Int, u: Int, v: Int) {
                if (cell(nx, ny) != r) check(next[r].put(u, v) == null) { "pinch at $u" }
            }
            add(x, y - 1, vid(x, y), vid(x + 1, y))
            add(x + 1, y, vid(x + 1, y), vid(x + 1, y + 1))
            add(x, y + 1, vid(x + 1, y + 1), vid(x, y + 1))
            add(x - 1, y, vid(x, y + 1), vid(x, y))
        }

        val edges = ArrayList<MosaicEdge>()
        val edgeByKey = HashMap<Long, Int>()
        val faces = ArrayList<List<EdgeRef>>()
        for (r in 0 until labelCount) {
            val nx = next[r]
            val seen = HashSet<Int>()
            val start = nx.keys.minOrNull() ?: error("empty region $r")
            val cyc = ArrayList<Int>()
            var u = start
            while (seen.add(u)) { cyc += u; u = nx.getValue(u) }
            check(u == start && seen.size == nx.size) { "region $r has holes or branches" }
            var i0 = cyc.indices.firstOrNull { junction[cyc[it]] }
            if (i0 == null) i0 = cyc.indices.minByOrNull { cyc[it] }!!
            val ring = cyc.indices.map { cyc[(it + i0) % cyc.size] }
            val cuts = ring.indices.filter { junction[ring[it]] || it == 0 }
            val refs = ArrayList<EdgeRef>()
            for (k in cuts.indices) {
                val a = cuts[k]; val b = if (k + 1 < cuts.size) cuts[k + 1] else ring.size
                val seq = ArrayList<Int>(); for (i in a..b) seq += ring[i % ring.size]
                val fwd = pairKey(seq[0], seq[1]) <= pairKey(seq.last(), seq[seq.size - 2])
                val canon = if (fwd) seq else seq.asReversed()
                val key = pairKey(canon[0], canon[1])
                val id = edgeByKey.getOrPut(key) {
                    val ids = edges.size
                    edges += MosaicEdge(ids, curve(canon, pos, vw, cols, rows, key))
                    ids
                }
                refs += EdgeRef(id, fwd)
            }
            faces += refs
        }
        return MosaicGraph(edges, faces, IntArray(labelCount) { it })
    }

    private fun pairKey(a: Int, b: Int) = a.toLong() * 1_000_003L + b

    private fun curve(vids: List<Int>, pos: Array<MPt>, vw: Int, cols: Int, rows: Int, key: Long): List<MCubic> {
        val xs = vids.map { it % vw }; val ys = vids.map { it / vw }
        val onBorder = xs.all { it == 0 } || xs.all { it == cols } || ys.all { it == 0 } || ys.all { it == rows }
        val a = pos[vids.first()]; val b = pos[vids.last()]
        if (onBorder) return listOf(MCubic.line(a, b))
        if (vids.size == 2) {
            val d = b - a; val len = d.dist(MPt(0.0, 0.0))
            val n = MPt(-d.y / len, d.x / len)
            val k1 = (rnd(7, key.toInt(), 1) - 0.5) * 0.5; val k2 = (rnd(7, key.toInt(), 2) - 0.5) * 0.5
            return listOf(MCubic(a, a + d * (1.0 / 3) + n * (len * k1), a + d * (2.0 / 3) + n * (len * k2), b))
        }
        var pts = vids.map { pos[it] }
        repeat(SMOOTH_PASSES) {
            val q = pts.toMutableList()
            for (i in 1 until pts.size - 1) q[i] = (pts[i - 1] + pts[i] * 2.0 + pts[i + 1]) * 0.25
            pts = q
        }
        val keep = ArrayList<Int>()
        var i = 0
        while (i < pts.size - 1) { keep += i; i += SUBSAMPLE }
        if (keep.size > 1 && pts.size - 1 - keep.last() < 2) keep.removeAt(keep.size - 1)
        keep += pts.size - 1
        val p = keep.map { pts[it] }
        val out = ArrayList<MCubic>()
        for (s in 0 until p.size - 1) {
            val p0 = p[maxOf(s - 1, 0)]; val p1 = p[s]; val p2 = p[s + 1]; val p3 = p[minOf(s + 2, p.size - 1)]
            out += MCubic(p1, p1 + (p2 - p0) * (1.0 / 6), p2 - (p3 - p1) * (1.0 / 6), p2)
        }
        return out
    }

    internal fun compose(g: MosaicGraph, w: Double, h: Double, colors: IntArray): MosaicComposition {
        val pieces = g.faces.mapIndexed { i, refs -> MosaicPiece(i, colors[i], refs, g.edges) }
        return MosaicComposition(w, h, g.edges, pieces)
    }
}

/** Makes a region map safe to turn into pieces: connected, no pinch points, no tiny scraps, no pieces with holes. */
internal object MosaicRepair {
    fun repair(cols: Int, rows: Int, input: IntArray, minCells: Int): IntArray {
        val reg = input.copyOf()
        var guard = 0
        while (guard++ < 40) {
            var changed = splitComponents(cols, rows, reg)
            changed = fixPinches(cols, rows, reg) || changed
            changed = mergeSmall(cols, rows, reg, minCells) || changed
            changed = cutHoles(cols, rows, reg) || changed
            if (!changed) break
        }
        val dense = HashMap<Int, Int>()
        return IntArray(reg.size) { dense.getOrPut(reg[it]) { dense.size } }
    }

    private fun maxLabel(reg: IntArray) = reg.max()

    private fun splitComponents(cols: Int, rows: Int, reg: IntArray): Boolean {
        val seen = BooleanArray(reg.size)
        val firstOf = HashSet<Int>()
        var fresh = maxLabel(reg) + 1
        var changed = false
        for (s in reg.indices) {
            if (seen[s]) continue
            val label = reg[s]
            val comp = floodSame(cols, rows, reg, s, seen)
            if (!firstOf.add(label)) { for (c in comp) reg[c] = fresh; fresh++; changed = true }
        }
        return changed
    }

    private fun floodSame(cols: Int, rows: Int, reg: IntArray, s: Int, seen: BooleanArray): List<Int> {
        val label = reg[s]; val q = ArrayDeque<Int>(); val out = ArrayList<Int>()
        q += s; seen[s] = true
        while (q.isNotEmpty()) {
            val c = q.removeFirst(); out += c
            val x = c % cols; val y = c / cols
            for ((dx, dy) in DIRS) {
                val nx = x + dx; val ny = y + dy
                if (nx < 0 || ny < 0 || nx >= cols || ny >= rows) continue
                val n = ny * cols + nx
                if (!seen[n] && reg[n] == label) { seen[n] = true; q += n }
            }
        }
        return out
    }

    private fun fixPinches(cols: Int, rows: Int, reg: IntArray): Boolean {
        var changed = false
        for (vy in 1 until rows) for (vx in 1 until cols) {
            val a = (vy - 1) * cols + vx - 1; val b = (vy - 1) * cols + vx; val c = vy * cols + vx - 1; val d = vy * cols + vx
            if (reg[a] == reg[d] && reg[b] != reg[a] && reg[c] != reg[a]) { reg[d] = reg[b]; changed = true }
            else if (reg[b] == reg[c] && reg[a] != reg[b] && reg[d] != reg[b]) { reg[c] = reg[a]; changed = true }
        }
        return changed
    }

    private fun mergeSmall(cols: Int, rows: Int, reg: IntArray, minCells: Int): Boolean {
        val count = HashMap<Int, Int>()
        for (r in reg) count.merge(r, 1, Int::plus)
        if (count.size <= 1) return false
        val small = count.filter { it.value < minCells }.minByOrNull { it.value }?.key ?: return false
        val border = HashMap<Int, Int>()
        for (c in reg.indices) if (reg[c] == small) {
            val x = c % cols; val y = c / cols
            for ((dx, dy) in DIRS) {
                val nx = x + dx; val ny = y + dy
                if (nx < 0 || ny < 0 || nx >= cols || ny >= rows) continue
                val o = reg[ny * cols + nx]
                if (o != small) border.merge(o, 1, Int::plus)
            }
        }
        val into = border.maxByOrNull { it.value }?.key ?: return false
        for (c in reg.indices) if (reg[c] == small) reg[c] = into
        return true
    }

    private fun cutHoles(cols: Int, rows: Int, reg: IntArray): Boolean {
        for (r in reg.toSet()) {
            val seen = BooleanArray(reg.size); val q = ArrayDeque<Int>()
            for (c in reg.indices) {
                val x = c % cols; val y = c / cols
                if (reg[c] != r && (x == 0 || y == 0 || x == cols - 1 || y == rows - 1)) { seen[c] = true; q += c }
            }
            while (q.isNotEmpty()) {
                val c = q.removeFirst(); val x = c % cols; val y = c / cols
                for ((dx, dy) in DIRS) {
                    val nx = x + dx; val ny = y + dy
                    if (nx < 0 || ny < 0 || nx >= cols || ny >= rows) continue
                    val n = ny * cols + nx
                    if (!seen[n] && reg[n] != r) { seen[n] = true; q += n }
                }
            }
            val hole = reg.indices.filter { reg[it] != r && !seen[it] }
            if (hole.isEmpty()) continue
            val hx = hole.sumOf { it % cols } / hole.size
            val mine = reg.indices.filter { reg[it] == r }
            val right = mine.filter { it % cols >= hx }; val left = mine.filter { it % cols < hx }
            if (right.isNotEmpty() && left.isNotEmpty()) { val fresh = maxLabel(reg) + 1; for (c in right) reg[c] = fresh }
            else for (c in hole) reg[c] = r
            return true
        }
        return false
    }

    private val DIRS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
}
