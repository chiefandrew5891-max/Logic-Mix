package com.akynex.logicmix.domain.visual.matrix2

import kotlin.random.Random

/** Parametric generator: the same (level, family, seed) always gives the same task. Returns null when the draw is not usable. */
object MxGenerator {
    private val attrRules = listOf(
        MxPattern.SHAPE_STEP, MxPattern.COUNT_STEP, MxPattern.ROTATION_STEP, MxPattern.SIZE_STEP, MxPattern.FILL_STEP,
        MxPattern.SHAPE_LATIN, MxPattern.SIZE_LATIN, MxPattern.FILL_LATIN, MxPattern.COUNT_SUM, MxPattern.COUNT_DIFF,
        MxPattern.SHAPE_ROW, MxPattern.COUNT_ROW, MxPattern.ROTATION_ROW, MxPattern.FILL_ROW,
    )
    private val maskRules = listOf(MxPattern.MASK_UNION, MxPattern.MASK_INTERSECTION, MxPattern.MASK_DIFFERENCE, MxPattern.MASK_XOR)

    fun generate(level: Int, family: MxFamily, seed: Int, id: String): MxTask? {
        val rnd = Random(seed * 31 + level * 7 + family.ordinal)
        val n = if (level == 1) 2 else 3
        val rules = pickRules(level, family, rnd)
        val values = HashMap<MxAttr, Array<IntArray>>()
        for (a in MxAttr.entries) {
            val rule = rules.firstOrNull { it.attr == a }
            values[a] = if (rule != null) build(rule, n, rnd) ?: return null
            else Array(n) { IntArray(n) { 0 } }.also { g ->
                val v = if (a == MxAttr.MASK) 0 else a.base + rnd.nextInt(a.range)
                for (r in 0 until n) for (c in 0 until n) g[r][c] = v
            }
        }
        val grid = List(n) { r -> List(n) { c -> MxCell(values[MxAttr.SHAPE]!![r][c], values[MxAttr.COUNT]!![r][c], values[MxAttr.ROTATION]!![r][c], values[MxAttr.SIZE]!![r][c], values[MxAttr.FILL]!![r][c], values[MxAttr.MASK]!![r][c]) } }
        val answerCell = grid[n - 1][n - 1]
        val count = MxTask.OPTIONS[level - 1]
        val distractors = distractors(answerCell, rules, count - 1, rnd) ?: return null
        val options = (distractors + answerCell).shuffled(rnd)
        return MxTask(id, level, family, n, grid, rules, options, options.indexOf(answerCell), seed)
    }

    private fun pickRules(level: Int, family: MxFamily, rnd: Random): List<MxPattern> {
        val pool = attrRules.sortedBy { if (it.attr in family.preferred) 0 else 1 }
        fun attrRule(exclude: Set<MxAttr>, n3: Boolean): MxPattern {
            val ok = pool.filter { it.attr !in exclude && (n3 || it.kind == MxKind.STEP) }
            val preferred = ok.filter { it.attr in family.preferred }.ifEmpty { ok }
            return preferred[rnd.nextInt(preferred.size)]
        }
        return when (level) {
            1 -> listOf(attrRule(emptySet(), false))
            2 -> listOf(attrRule(emptySet(), true))
            3 -> { val a = attrRule(emptySet(), true); listOf(a, attrRule(setOf(a.attr), true)) }
            4 -> listOf(maskRules[rnd.nextInt(maskRules.size)], attrRule(emptySet(), true))
            else -> {
                val mask = (maskRules + MxPattern.MASK_ROTATE)[rnd.nextInt(maskRules.size + 1)]
                val a = attrRule(emptySet(), true)
                listOf(mask, a, attrRule(setOf(a.attr), true))
            }
        }
    }

    private fun build(rule: MxPattern, n: Int, rnd: Random): Array<IntArray>? {
        val a = rule.attr
        val g = Array(n) { IntArray(n) }
        when (rule.kind) {
            MxKind.STEP -> {
                val steps = if (a == MxAttr.ROTATION) listOf(1, 2, 3) else (1 until a.range).toList()
                val b = rnd.nextInt(a.range); val dr = steps[rnd.nextInt(steps.size)]; val dc = steps[rnd.nextInt(steps.size)]
                for (r in 0 until n) for (c in 0 until n) g[r][c] = a.base + (b + r * dr + c * dc) % a.range
            }
            MxKind.LATIN -> {
                val p = (0 until 3).shuffled(rnd); val s = 1 + rnd.nextInt(2)
                for (r in 0 until 3) for (c in 0 until 3) g[r][c] = a.base + p[(c + r * s) % 3]
            }
            MxKind.SUM -> {
                val t = (1..4).flatMap { x -> (1..4).filter { x + it <= 4 }.map { y -> intArrayOf(x, y, x + y) } }.shuffled(rnd).take(3)
                for (r in 0 until 3) for (c in 0 until 3) g[r][c] = t[r][c]
            }
            MxKind.DIFF -> {
                val t = (2..4).flatMap { x -> (1 until x).map { y -> intArrayOf(x, y, x - y) } }.shuffled(rnd).take(3)
                for (r in 0 until 3) for (c in 0 until 3) g[r][c] = t[r][c]
            }
            MxKind.ROW_CONST -> {
                val v = (0 until a.range).shuffled(rnd).take(3)
                for (r in 0 until 3) for (c in 0 until 3) g[r][c] = a.base + v[r]
            }
            MxKind.UNION, MxKind.INTERSECTION, MxKind.DIFFERENCE, MxKind.XOR -> {
                val seen = HashSet<Pair<Int, Int>>()
                var r = 0; var tries = 0
                while (r < 3 && tries++ < 400) {
                    val m0 = rnd.nextInt(1, 255); val m1 = rnd.nextInt(1, 255)
                    if (Integer.bitCount(m0) !in 2..5 || Integer.bitCount(m1) !in 2..5) continue
                    val res = MxLogic.apply(rule.kind, m0, m1)
                    if (res == 0 || res == m0 || res == m1 || !seen.add(m0 to m1)) continue
                    g[r][0] = m0; g[r][1] = m1; g[r][2] = res; r++
                }
                if (r < 3) return null
            }
            MxKind.ROTATE -> {
                val k = listOf(1, 2, 3)[rnd.nextInt(3)]
                val seen = HashSet<Int>()
                var r = 0; var tries = 0
                while (r < 3 && tries++ < 400) {
                    val m = rnd.nextInt(1, 255)
                    if (Integer.bitCount(m) !in 2..4 || !seen.add(m)) continue
                    val m1 = MxLogic.rotl(m, k); val m2 = MxLogic.rotl(m, 2 * k)
                    if (m1 == m || m2 == m || m2 == m1) continue
                    g[r][0] = m; g[r][1] = m1; g[r][2] = m2; r++
                }
                if (r < 3) return null
            }
        }
        return g
    }

    private fun distractors(answer: MxCell, rules: List<MxPattern>, need: Int, rnd: Random): List<MxCell>? {
        val ruled = rules.map { it.attr }.toSet()
        fun alternatives(a: MxAttr): List<Int> =
            if (a == MxAttr.MASK) (0 until 8).map { answer.mask xor (1 shl it) }.filter { it != 0 }
            else (0 until a.range).map { a.base + it }.filter { it != answer[a] }
        val first = ruled.flatMap { a -> alternatives(a).map { answer.with(a, it) } }.shuffled(rnd)
        val second = (MxAttr.entries.filter { it != MxAttr.MASK && it !in ruled }).flatMap { a -> alternatives(a).map { answer.with(a, it) } }.shuffled(rnd)
        val pairs = ruled.toList().let { rl ->
            rl.flatMap { a -> (MxAttr.entries - MxAttr.MASK).filter { it != a }.flatMap { b ->
                alternatives(a).flatMap { x -> alternatives(b).map { y -> answer.with(a, x).with(b, y) } }
            } }
        }.shuffled(rnd)
        val out = LinkedHashSet<MxCell>()
        // Single changes of a ruled property first (the near misses), then of the others; double changes fill the large levels.
        val firstTake = if (need >= 8) first.take(need / 2 + 1) else first
        for (c in firstTake + second + first + pairs) { if (c != answer) out += c; if (out.size == need) break }
        return if (out.size == need) out.toList() else null
    }
}

object MxLogic {
    fun rotl(m: Int, k: Int): Int { val s = ((k % 8) + 8) % 8; return ((m shl s) or (m ushr (8 - s))) and 0xFF }
    fun apply(kind: MxKind, a: Int, b: Int): Int = when (kind) {
        MxKind.UNION -> a or b
        MxKind.INTERSECTION -> a and b
        MxKind.DIFFERENCE -> a and b.inv() and 0xFF
        MxKind.XOR -> a xor b
        else -> error("not a logic kind: $kind")
    }
}
