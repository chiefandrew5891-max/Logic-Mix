package com.akynex.logicmix.domain.matchstick

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

private const val H = 0.8660254f

/** A recognisable figure made of unit sticks, authored as chains of points (consecutive points are 1, 2, ... sticks apart). */
class Fig(val name: String, val sticks: List<Seg>, val bowl: FloatArray? = null, val dot: Pt? = null)

private fun coord(token: String): Float = Regex("[+-]?[^+-]+").findAll(token).sumOf { m ->
    val t = m.value
    if (t.endsWith("h")) {
        val c = t.dropLast(1)
        (when (c) { "", "+" -> 1f; "-" -> -1f; else -> c.toFloat() } * H).toDouble()
    } else t.toDouble()
}.toFloat()

private fun fig(name: String, vararg chains: String, bowl: FloatArray? = null, dot: Pt? = null): Fig {
    val out = ArrayList<Seg>()
    val seen = HashSet<Long>()
    for (chain in chains) {
        val pts = chain.trim().split(" ").map { p -> p.split(",").let { Pt(coord(it[0]), coord(it[1])) } }
        for (i in 0 until pts.size - 1) {
            val (p, q) = pts[i] to pts[i + 1]
            val len = hypot(q.x - p.x, q.y - p.y)
            val n = len.roundToInt()
            require(n >= 1 && abs(len - n) < 0.01f) { "$name: step $p -> $q is not a whole number of sticks" }
            for (k in 0 until n) {
                val s = Seg(
                    Pt(p.x + (q.x - p.x) * k / n, p.y + (q.y - p.y) * k / n),
                    Pt(p.x + (q.x - p.x) * (k + 1) / n, p.y + (q.y - p.y) * (k + 1) / n),
                )
                if (seen.add(s.key)) out.add(s)
            }
        }
    }
    return Fig(name, out, bowl, dot)
}

/** Library of authored figures. Names are keys of the `sh_*` strings. */
object ShapeFigures {
    val all: Map<String, Fig> = listOf(
        fig("chair", "0,0 0,4", "0,2 2,2 2,4"),
        fig("table", "0,0 3,0", "0,0 0,2", "3,0 3,2"),
        fig("stairs", "0,3 1,3 1,2 2,2 2,1 3,1 3,0"),
        fig("house", "0,0 1,0 1,1 0,1 0,0", "0,0 0.5,-h 1,0"),
        fig("ship", "0,0 3,0", "0,0 0.5,h 2.5,h 3,0", "1.5,0 1.5,-1", "1.5,-1 1.5+h,-0.5 1.5,0"),
        fig("car", "0,1 3,1 3,2 0,2 0,1", "0,1 0,0 1,0 1,1"),
        fig("key", "0,0 1,0 1,1 0,1 0,0", "1,1 4,1", "3,1 3,2", "4,1 4,2"),
        fig("bridge", "0,2 4,2", "0,2 0.5,2-h 1.5,2-h 2,2", "2,2 2.5,2-h 3.5,2-h 4,2"),
        fig("pyramid", "0,1 3,1", "0,2 3,2", "0,1 0,2", "1,1 1,2", "2,1 2,2", "3,1 3,2", "1,0 2,0", "1,0 1,1", "2,0 2,1"),
        fig("umbrella", "0,0 3,0", "0,0 0.5,-h 2.5,-h 3,0", "1.5,0 1.5,2", "1.5,2 0.5,2"),
        fig("fish", "0,0 0.5,-h 1.5,-h 2,0 1.5,h 0.5,h 0,0", "2.5,-h 2,0 2.5,h", "0.5,-h 1,-2h 1.5,-h"),
        fig("fish3", "0,0 0.5,-h 1.5,-h 2,0 1.5,h 0.5,h 0,0", "2.5,-h 2,0 2.5,h", "2,0 3,0"),
        fig("giraffe", "0,2 2,2 2,3 0,3 0,2", "0,3 0,4", "2,3 2,4", "2,2 2,0 3,0 3,1"),
        fig("dog", "0,1 2,1 2,2 0,2 0,1", "0,2 0,3", "2,2 2,3", "2,1 3,1 3,0 2,0 2,1", "0,1 0,0"),
        fig("donkey", "0,1 2,1 2,2 0,2 0,1", "0,2 0,3", "2,2 2,3", "2,1 3,1 3,0 2,0 2,1", "2,0 2,-1", "3,0 3,-1", "0,1 0,0"),
        fig("cat", "0,1 2,1 2,2 0,2 0,1", "2,1 2,0 3,0 3,1", "2,0 2.5,-h 3,0", "0,1 0,0"),
        fig("bird", "0,0 1,0 0.5,h 0,0", "1,0 2,0 1.5,h 0.5,h", "2,0 3,0 2.5,-h 2,0", "0.5,h 0.5,h+1"),
        fig("arrow", "0,0 3,0", "3,0 2.5,h", "3,0 2.5,-h"),
        fig("rhombus", "0,0 1,0 1.5,h 0.5,h 0,0", "1,0 1.5,-h 2.5,-h 2,0 1,0"),
        fig("hexagon", "0,0 0.5,-h 1.5,-h 2,0 1.5,h 0.5,h 0,0", "0,0 2,0"),
        fig(
            "glass", "0,0 0,1 2,1 2,0", "1,1 1,2",
            bowl = floatArrayOf(0f, 0f, 2f, 1f), dot = Pt(1f, 0.5f),
        ),
    ).associateBy { it.name }
}

enum class Xf(val f: (Pt) -> Pt) {
    ID({ it }), MX({ Pt(-it.x, it.y) }), MY({ Pt(it.x, -it.y) }), R90({ Pt(-it.y, it.x) }),
    R180({ Pt(-it.x, -it.y) }), R270({ Pt(it.y, -it.x) }), D1({ Pt(it.y, it.x) }), D2({ Pt(-it.y, -it.x) }),
}

private class Placed(val sticks: List<Seg>, val bowl: FloatArray?) {
    val keys: Set<Long> by lazy { sticks.map { it.key }.toSet() }
}

private fun bbox(sticks: List<Seg>): FloatArray {
    val xs = sticks.flatMap { listOf(it.a.x, it.b.x) }
    val ys = sticks.flatMap { listOf(it.a.y, it.b.y) }
    return floatArrayOf(xs.min(), ys.min(), xs.max(), ys.max())
}

/** A task of the free-form library: a figure and what has to happen to it. */
data class ShapeTask(val kind: ShapeKind, val figure: String, val other: String? = null)

object ShapeLibrary {
    private const val R = 3
    private const val MAX_MOVES = 6
    private const val MAX_SLOTS = 62

    private val kindXf = mapOf(
        ShapeKind.FLIP_X to listOf(Xf.MX),
        ShapeKind.FLIP_Y to listOf(Xf.MY),
        ShapeKind.TURN to listOf(Xf.R90, Xf.R270),
        ShapeKind.CHERRY to Xf.entries,
        ShapeKind.MORPH to listOf(Xf.ID, Xf.MX, Xf.MY, Xf.R90, Xf.R180, Xf.R270),
    )

    private fun translations(): List<Pair<Float, Float>> = buildList {
        for (x in -R..R) for (y in -R..R) add(x.toFloat() to y.toFloat())
        for (k in -R..R) for (m in -R..R) {
            add(m + (k and 1) * 0.5f to k * H)
            add(m.toFloat() to k * H)
            add(m + 0.5f to k * H)
        }
    }

    private fun placements(src: Fig, xfs: List<Xf>, reference: FloatArray): List<Placed> {
        val out = LinkedHashMap<Set<Long>, Placed>()
        val trans = translations()
        for (xf in xfs) {
            val moved = src.sticks.map { Seg(xf.f(it.a), xf.f(it.b)) }
            val box = bbox(moved)
            val bowl = src.bowl?.let {
                val p = xf.f(Pt(it[0], it[1])); val q = xf.f(Pt(it[2], it[3]))
                floatArrayOf(minOf(p.x, q.x), minOf(p.y, q.y), maxOf(p.x, q.x), maxOf(p.y, q.y))
            }
            val anchors = listOf(
                reference[0] - box[0] to reference[1] - box[1],
                (reference[0] + reference[2] - box[0] - box[2]) / 2f to (reference[1] + reference[3] - box[1] - box[3]) / 2f,
            )
            for ((bx, by) in anchors) for ((tx, ty) in trans) {
                val dx = bx + tx
                val dy = by + ty
                val shifted = moved.map { Seg(Pt(it.a.x + dx, it.a.y + dy), Pt(it.b.x + dx, it.b.y + dy)) }
                val pb = bowl?.let { floatArrayOf(it[0] + dx, it[1] + dy, it[2] + dx, it[3] + dy) }
                val p = Placed(shifted, pb)
                out.putIfAbsent(p.keys, p)
            }
        }
        return out.values.toList()
    }

    /** Builds a puzzle for [task]; null if the figure cannot reach a valid goal in 1..6 moves. */
    fun plan(index: Int, task: ShapeTask): ShapePuzzle? {
        val fig = ShapeFigures.all.getValue(task.figure)
        val target = task.other?.let { ShapeFigures.all.getValue(it) } ?: fig
        val ref = bbox(fig.sticks)
        val startKeys = fig.sticks.map { it.key }.toSet()
        if (task.kind == ShapeKind.MORPH && target.sticks.size != fig.sticks.size) return null
        var goals = placements(target, kindXf.getValue(task.kind), ref).filter { it.keys != startKeys }
        if (task.kind == ShapeKind.CHERRY) {
            val dot = fig.dot!!
            goals = goals.filter { g ->
                val b = g.bowl!!
                val inside = dot.x > b[0] - 0.05f && dot.x < b[2] + 0.05f && dot.y > b[1] - 0.05f && dot.y < b[3] + 0.05f
                !inside && g.sticks.none { s -> distToSeg(dot, s) < 0.2f }
            }
        }
        val scored = goals.map { g -> startKeys.count { it !in g.keys } to g }.filter { it.first >= 1 }
        val dmin = scored.minOfOrNull { it.first } ?: return null
        if (dmin > MAX_MOVES) return null
        val best = scored.filter { it.first == dmin }.map { it.second }.take(6)

        val slots = LinkedHashMap<Long, Seg>()
        fig.sticks.forEach { slots[it.key] = it }
        best.forEach { g -> g.sticks.forEach { slots.putIfAbsent(it.key, it) } }
        if (slots.size > MAX_SLOTS) return null
        val pts = slots.values.flatMap { listOf(it.a, it.b) }.distinctBy { (it.x * 1000).roundToInt() * 100000 + (it.y * 1000).roundToInt() }
        val cx = pts.map { it.x }.average().toFloat()
        val cy = pts.map { it.y }.average().toFloat()
        val extra = ArrayList<Pair<Float, Seg>>()
        for (i in pts.indices) for (j in i + 1 until pts.size) {
            if (abs(hypot(pts[i].x - pts[j].x, pts[i].y - pts[j].y) - 1f) < 0.01f) {
                val seg = Seg(pts[i], pts[j])
                if (seg.key !in slots) extra.add(hypot(seg.center.x - cx, seg.center.y - cy) to seg)
            }
        }
        for ((_, seg) in extra.sortedBy { it.first }) if (slots.size < MAX_SLOTS) slots.putIfAbsent(seg.key, seg)

        val list = slots.values.toList()
        val indexOf = slots.keys.withIndex().associate { it.value to it.index }
        fun mask(keys: Collection<Long>) = keys.fold(0L) { m, k -> m or (1L shl indexOf.getValue(k)) }
        return ShapePuzzle(
            index = index, kind = task.kind, figure = task.figure, other = task.other,
            slots = list, fixed = emptyList(), dot = fig.dot, start = mask(startKeys), maxMoves = dmin,
            goal = MaskGoal(best.map { mask(it.keys) }), showSlots = true,
        )
    }

    private fun distToSeg(p: Pt, s: Seg): Float {
        val dx = s.b.x - s.a.x; val dy = s.b.y - s.a.y
        val t = (((p.x - s.a.x) * dx + (p.y - s.a.y) * dy) / (dx * dx + dy * dy)).coerceIn(0f, 1f)
        return hypot(p.x - (s.a.x + t * dx), p.y - (s.a.y + t * dy))
    }

    /** Hand-picked order: difficulty rises, kinds and figure types alternate. Verified by tests (every entry builds). */
    val TASKS: List<ShapeTask> = ShapeTaskTable.tasks

    /** Roman-numeral equations come after the authored figures; deterministic per index. */
    const val ROMAN_COUNT = 30
    val COUNT get() = TASKS.size + ROMAN_COUNT

    private val cache = HashMap<Int, ShapePuzzle>()

    fun build(index: Int): ShapePuzzle = cache.getOrPut(index) {
        if (index < TASKS.size) plan(index, TASKS[index]) ?: error("bad shape task $index")
        else RomanEquations.build(index, index - TASKS.size)
    }

    fun byId(id: String): ShapePuzzle? =
        id.removePrefix("matchshape-").toIntOrNull()?.let { it - 1 }?.takeIf { it in 0 until COUNT }?.let(::build)
}

/** Roman numerals I, V, X built from sticks: slot layout and equation rules. */
object RomanEquations {
    private const val CW = 0.9f
    private const val CH = 1.2f
    private val cellX = floatArrayOf(0f, 1.1f, 3.3f, 4.4f, 6.6f, 7.7f, 8.8f)
    const val OP_H = 35
    const val OP_V = 36
    private val groups = listOf(listOf(0, 1), listOf(2, 3), listOf(4, 5, 6))

    /** Slots per cell: I, left and right arm of V, both strokes of X. */
    private val symbolMask = mapOf('I' to 1, 'V' to 6, 'X' to 24)

    val slots: List<Seg> = buildList {
        for (c in 0 until 7) {
            val x = cellX[c]
            add(Seg(Pt(x + CW / 2, 0f), Pt(x + CW / 2, CH)))
            add(Seg(Pt(x, 0f), Pt(x + CW / 2, CH)))
            add(Seg(Pt(x + CW, 0f), Pt(x + CW / 2, CH)))
            add(Seg(Pt(x, 0f), Pt(x + CW, CH)))
            add(Seg(Pt(x + CW, 0f), Pt(x, CH)))
        }
        add(Seg(Pt(2.2f, 0.6f), Pt(2.9f, 0.6f)))
        add(Seg(Pt(2.55f, 0.25f), Pt(2.55f, 0.95f)))
    }

    private val fixed = listOf(Seg(Pt(5.65f, 0.45f), Pt(6.35f, 0.45f)), Seg(Pt(5.65f, 0.75f), Pt(6.35f, 0.75f)))

    fun toRoman(v: Int): String {
        var n = v
        val sb = StringBuilder()
        for ((value, s) in listOf(10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")) while (n >= value) { sb.append(s); n -= value }
        return sb.toString()
    }

    private fun symbol(mask: Long, cell: Int): Char? {
        val bits = ((mask shr (5 * cell)) and 31L).toInt()
        return when (bits) { 0 -> ' '; 1 -> 'I'; 6 -> 'V'; 24 -> 'X'; else -> null }
    }

    /** The numeral in a group of cells; null when a cell is malformed or the group has a gap. */
    private fun numeral(mask: Long, group: List<Int>): String? {
        val sb = StringBuilder()
        var gap = false
        for (c in group) {
            val s = symbol(mask, c) ?: return null
            if (s == ' ') gap = true else { if (gap) return null; sb.append(s) }
        }
        return sb.toString()
    }

    private fun valueOf(s: String): Int? = parse(s)?.takeIf { toRoman(it) == s }

    private fun parse(s: String): Int? {
        fun n(c: Char) = when (c) { 'I' -> 1; 'V' -> 5; else -> 10 }
        var total = 0
        for (i in s.indices) total += if (i + 1 < s.length && n(s[i]) < n(s[i + 1])) -n(s[i]) else n(s[i])
        return total.takeIf { it > 0 }
    }

    private fun op(mask: Long): Boolean? = when (((mask shr OP_H) and 3L).toInt()) { 1 -> false; 3 -> true; else -> null }

    fun wellFormed(mask: Long) = op(mask) != null && groups.all { numeral(mask, it) != null && numeral(mask, it)!!.isNotEmpty() }

    fun isCorrect(mask: Long): Boolean {
        val plus = op(mask) ?: return false
        val (a, b, c) = groups.map { g -> numeral(mask, g)?.let(::valueOf) ?: return false }
        return (if (plus) a + b else a - b) == c
    }

    fun text(mask: Long): String {
        if (!wellFormed(mask)) return "?"
        val g = groups.map { numeral(mask, it)!! }
        return "${g[0]} ${if (op(mask)!!) "+" else "-"} ${g[1]} = ${g[2]}"
    }

    private fun encode(a: String, plus: Boolean, b: String, c: String): Long {
        var m = 0L
        for ((g, s) in groups.zip(listOf(a, b, c))) for ((i, ch) in s.withIndex()) m = m or (symbolMask.getValue(ch).toLong() shl (5 * g[i]))
        return m or ((if (plus) 3L else 1L) shl OP_H)
    }

    private val correct: List<Long> by lazy {
        val short = (1..39).map { toRoman(it) }
        buildList {
            for (a in short.filter { it.length <= 2 }) for (b in short.filter { it.length <= 2 }) {
                val va = valueOf(a)!!; val vb = valueOf(b)!!
                for (plus in listOf(true, false)) {
                    val c = if (plus) va + vb else va - vb
                    if (c in 1..39 && toRoman(c).length <= 3) add(encode(a, plus, b, toRoman(c)))
                }
            }
        }
    }

    fun build(index: Int, n: Int): ShapePuzzle {
        val moves = if (n < ROMAN_ONE) 1 else 2
        val random = Random(n * 6151L + 7)
        val total = slots.size
        while (true) {
            var s = correct[random.nextInt(correct.size)]
            repeat(moves) {
                val full = (0 until total).filter { s shr it and 1L == 1L }
                val empty = (0 until total).filter { s shr it and 1L == 0L }
                s = (s and (1L shl full[random.nextInt(full.size)]).inv()) or (1L shl empty[random.nextInt(empty.size)])
            }
            if (!wellFormed(s) || isCorrect(s)) continue
            val shorter = (1 until moves).any { k -> FigureSolver.reachSlots(total, s, k).any(::isCorrect) }
            if (shorter || FigureSolver.reachSlots(total, s, moves).none(::isCorrect)) continue
            return ShapePuzzle(
                index = index, kind = ShapeKind.ROMAN, figure = "roman", other = null,
                slots = slots, fixed = fixed, dot = null, start = s, maxMoves = moves,
                goal = RuleGoal(::isCorrect), showSlots = false,
            )
        }
    }

    private const val ROMAN_ONE = 14
}
