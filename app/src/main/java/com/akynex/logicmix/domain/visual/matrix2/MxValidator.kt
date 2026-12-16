package com.akynex.logicmix.domain.visual.matrix2

/**
 * Independent check. It never looks at the rules a task was generated from: for every property it asks which
 * regularities fit the visible cells and what each of them predicts for the missing one. The task is sound when
 * every property has at least one fitting regularity, all fitting regularities predict the same value, and exactly
 * one option equals the predicted cell.
 */
object MxValidator {
    fun problems(t: MxTask): List<String> {
        val p = ArrayList<String>()
        if (t.n != (if (t.level == 1) 2 else 3)) p += "wrong size"
        if (t.options.size != MxTask.OPTIONS[t.level - 1]) p += "wrong option count ${t.options.size}"
        if (t.options.toSet().size != t.options.size) p += "duplicate options"
        if (t.answer !in t.options.indices) return p + "answer out of range"
        val expectedRules = intArrayOf(1, 1, 2, 2, 3)[t.level - 1]
        if (t.rules.size != expectedRules) p += "wrong rule count"
        if (t.rules.map { it.attr }.toSet().size != t.rules.size) p += "two rules on one property"
        var cell = t.missing
        for (a in MxAttr.entries) {
            val v = Array(t.n) { r -> IntArray(t.n) { c -> t.grid[r][c][a] } }
            if (a != MxAttr.MASK && v.any { row -> row.any { it !in a.base until a.base + a.range } }) p += "$a out of range"
            val pred = predictions(a, t.n, v)
            if (pred.size != 1) p += "$a is ${if (pred.isEmpty()) "not explained" else "ambiguous $pred"} by the visible cells"
            else cell = cell.with(a, pred.single())
        }
        if (p.isNotEmpty()) return p
        if (t.options.count { it == cell } != 1) p += "predicted cell appears ${t.options.count { it == cell }} times among options"
        if (t.options[t.answer] != cell) p += "answer is not the predicted cell"
        return p
    }

    fun predictions(a: MxAttr, n: Int, v: Array<IntArray>): Set<Int> {
        val out = HashSet<Int>()
        if (a == MxAttr.MASK) {
            if (n == 2) { if (v[0][0] == v[0][1] && v[0][0] == v[1][0]) out += v[0][0]; return out }
            maskPredictions(v, out); return out
        }
        val r = a.range; val b = a.base
        fun idx(x: Int) = x - b
        if (n == 2) {
            out += b + (((idx(v[0][1]) + idx(v[1][0]) - idx(v[0][0])) % r) + r) % r
            return out
        }
        // additive grid: base + row * dr + col * dc (mod range)
        for (x in 0 until r) for (dr in 0 until r) for (dc in 0 until r) {
            var fit = true
            loop@ for (i in 0 until 3) for (j in 0 until 3) {
                if (i == 2 && j == 2) continue
                if ((x + i * dr + j * dc) % r != idx(v[i][j])) { fit = false; break@loop }
            }
            if (fit) out += b + (x + 2 * dr + 2 * dc) % r
        }
        // each value once per row and column
        val s = setOf(v[0][0], v[0][1], v[0][2])
        if (s.size == 3 && setOf(v[1][0], v[1][1], v[1][2]) == s && v[2][0] != v[2][1] && v[2][0] in s && v[2][1] in s) {
            val m = (s - v[2][0] - v[2][1]).single()
            if (setOf(v[0][2], v[1][2], m) == s && setOf(v[0][0], v[1][0], v[2][0]) == s && setOf(v[0][1], v[1][1], v[2][1]) == s) out += m
        }
        if (a == MxAttr.COUNT) {
            if (v[0][2] == v[0][0] + v[0][1] && v[1][2] == v[1][0] + v[1][1] && v[2][0] + v[2][1] in 1..4) out += v[2][0] + v[2][1]
            if (v[0][2] == v[0][0] - v[0][1] && v[1][2] == v[1][0] - v[1][1] && v[2][0] - v[2][1] in 1..4) out += v[2][0] - v[2][1]
        }
        // constant inside every row
        if (v[0][0] == v[0][1] && v[0][1] == v[0][2] && v[1][0] == v[1][1] && v[1][1] == v[1][2] && v[2][0] == v[2][1]) out += v[2][0]
        return out
    }

    private fun maskPredictions(v: Array<IntArray>, out: MutableSet<Int>) {
        val full = 0xFF
        val ops = listOf<(Int, Int) -> Int>({ x, y -> x or y }, { x, y -> x and y }, { x, y -> x and (y xor full) }, { x, y -> x xor y })
        for (op in ops) if (op(v[0][0], v[0][1]) == v[0][2] && op(v[1][0], v[1][1]) == v[1][2]) out += op(v[2][0], v[2][1])
        fun rot(m: Int, k: Int) = ((m shl k) or (m ushr (8 - k))) and full
        for (k in 1..7) {
            val fits = (0 until 3).all { i -> (0 until 2).all { j -> (i == 2 && j == 1) || rot(v[i][j], k) == v[i][j + 1] } }
            if (fits) out += rot(v[2][1], k)
        }
    }
}
