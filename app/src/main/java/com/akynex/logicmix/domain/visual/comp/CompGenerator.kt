package com.akynex.logicmix.domain.visual.comp

import com.akynex.logicmix.domain.visual.x.SearchBudget
import java.util.Random
import kotlin.math.max
import kotlin.math.min

class CompSpec(val id: String, val difficulty: Int, val template: String, val pool: List<String>, val seed: Long)

class CompOperand(val label: Char, val kind: String, val region: Region)

class CompOption(val region: Region, val reason: CompReason?)

/** [score] is a model estimate from the number of operations, transforms, nesting, holes and the closeness of the nearest wrong answer; it is not a measure of human difficulty. */
class CompDifficulty(val score: Double, val level: Int, val nearest: Double)

class CompTask(
    val spec: CompSpec, val attempt: Int, val expr: CExpr, val operands: List<CompOperand>, val options: List<CompOption>, val answer: Int,
    val steps: List<CompStep>, val keyRegion: Region, val difficulty: CompDifficulty,
) {
    val id get() = spec.id
    val level get() = spec.difficulty
    val seed get() = spec.seed
    val correct: Region get() = options[answer].region
}

/** Everything a finished task must satisfy; used by the generator (to reject an attempt) and by the tests (to certify the catalog). */
object CompValidator {
    val minDiff = doubleArrayOf(150.0, 110.0, 80.0, 55.0, 40.0)
    const val MIN_AREA = 250.0
    const val MAX_AREA = 7500.0
    const val MIN_RING = 8.0

    fun readable(r: Region): Boolean =
        !r.isEmpty && r.area in MIN_AREA..MAX_AREA && CompGeom.ringAreas(r).all { it >= MIN_RING }

    fun problems(t: CompTask): List<String> {
        val out = ArrayList<String>()
        val regions = t.operands.map { it.region }
        for (o in t.operands) {
            if (o.region.isEmpty || CompGeom.ringAreas(o.region).any { it < 20.0 }) out.add("operand ${o.label}: degenerate ring")
            if (o.region.rings.any { r -> r.any { it.x < 1 || it.y < 1 || it.x > FIELD - 1 || it.y > FIELD - 1 } }) out.add("operand ${o.label}: leaves the field")
        }
        if (CompExpr.leaves(t.expr).map { it.index }.toSet() != regions.indices.toSet()) out.add("operands and expression do not match")
        val recomputed = CompExpr.eval(t.expr, regions)
        if (!CompGeom.equivalent(recomputed, t.correct)) out.add("stored answer differs from the recomputed expression")
        if (t.options.size != 4 || t.answer !in 0..3) { out.add("need four options"); return out }
        if (t.options.count { it.reason == null } != 1 || t.options[t.answer].reason != null) out.add("not exactly one correct option")
        val md = minDiff[t.level - 1]
        for (i in 0..3) {
            if (!readable(t.options[i].region)) out.add("option $i is degenerate or unreadable")
            for (j in i + 1..3) {
                if (CompGeom.equivalent(t.options[i].region, t.options[j].region)) out.add("options $i and $j are equivalent")
                else if (CompGeom.diffArea(t.options[i].region, t.options[j].region) < md) out.add("options $i and $j differ by less than $md")
            }
        }
        if (t.keyRegion.area < 100.0) out.add("key overlap too small")
        if (regions.any { CompGeom.diffArea(it, t.correct) < md }) out.add("answer repeats an operand")
        return out
    }
}

object CompDifficultyEvaluator {
    private val curved = setOf("leaf", "drop", "crescent", "moon2", "blob", "flower5", "flower6", "heart")

    fun evaluate(e: CExpr, answer: Region, nearest: Double, kinds: List<String> = emptyList()): CompDifficulty {
        val transforms = CompExpr.leaves(e).count { it.rot != 0 || it.mirror }
        val holes = max(0, answer.rings.size - 1)
        var s = CompExpr.opCount(e) + transforms * 0.6 + (if (CompExpr.depth(e) >= 2) 0.8 else 0.0) + min(holes, 2) * 0.2 + (if (kinds.any { it in curved }) 0.5 else 0.0)
        s += when { nearest < 60 -> 1.0; nearest < 100 -> 0.6; nearest < 160 -> 0.3; else -> 0.0 }
        val level = when { s < 1.6 -> 1; s < 2.3 -> 2; s < 3.4 -> 3; s < 4.6 -> 4; else -> 5 }
        return CompDifficulty(s, level, nearest)
    }
}

object CompGenerator {
    private const val ATTEMPTS = 800

    /** Deterministic: attempt k uses its own seed derived from the spec seed, so the same spec always yields the same task. Null if the budget ran out. */
    fun generate(spec: CompSpec, budget: SearchBudget = SearchBudget(60_000, 20_000)): CompTask? {
        val expr = CompExpr.parse(spec.template)
        val n = CompExpr.leaves(expr).map { it.index }.toSet().size
        for (attempt in 0 until ATTEMPTS) {
            if (!budget.tick()) return null
            val rng = Random(spec.seed * 1_000_003L + attempt)
            val operands = place(spec, n, rng) ?: continue
            build(spec, attempt, expr, operands, rng, budget)?.let { return it }
        }
        return null
    }

    private fun place(spec: CompSpec, n: Int, rng: Random): List<CompOperand>? {
        val kinds = spec.pool.shuffled(rng).take(n)
        if (kinds.size < n) return null
        val ops = kinds.mapIndexed { i, k ->
            val radius = 23 + rng.nextDouble() * 11
            val deg = if (spec.difficulty == 1) 45.0 * rng.nextInt(2) else rng.nextDouble() * 360
            val cx = 50 + (rng.nextDouble() - 0.5) * 28; val cy = 50 + (rng.nextDouble() - 0.5) * 28
            CompOperand("ABCD"[i], k, CompShapes.place(CompShapes.make(k, rng.nextInt(1000)), radius, deg, false, cx, cy))
        }
        return if (ops.all { o -> o.region.rings.all { r -> r.all { it.x in 2.0..98.0 && it.y in 2.0..98.0 } } }) ops else null
    }

    private fun build(spec: CompSpec, attempt: Int, expr: CExpr, operands: List<CompOperand>, rng: Random, budget: SearchBudget): CompTask? {
        val regions = operands.map { it.region }
        val first = CompExpr.firstOp(expr)!!
        val l = CompExpr.eval(first.left, regions); val r = CompExpr.eval(first.right, regions)
        val key = CompGeom.op(l, r, CompOp.INTERSECT)
        if (key.area < 160.0 || key.area > 0.7 * min(l.area, r.area)) return null
        val steps = CompExpr.steps(expr, regions)
        val correct = steps.last().region
        if (!CompValidator.readable(correct)) return null
        val md = CompValidator.minDiff[spec.difficulty - 1]
        if (regions.any { CompGeom.diffArea(it, correct) < md * 2 }) return null

        class Cand(val region: Region, val reason: CompReason, val diff: Double)
        val cands = ArrayList<Cand>()
        for (m in CompMistakes.all(expr)) {
            if (!budget.tick()) return null
            val reg = CompExpr.eval(m.expr, regions)
            if (!CompValidator.readable(reg)) continue
            val d = CompGeom.diffArea(correct, reg)
            if (d < md || CompGeom.equivalent(reg, correct)) continue
            if (cands.any { CompGeom.equivalent(it.region, reg) }) continue
            cands.add(Cand(reg, m.reason, d))
        }
        if (cands.size < 3) return null
        val ordered = when {
            spec.difficulty == 1 -> cands.shuffled(rng)
            spec.difficulty == 2 -> cands.sortedBy { it.diff }.take(6).shuffled(rng).plus(cands.sortedBy { it.diff }.drop(6))
            else -> cands.sortedBy { it.diff }
        }
        val picked = ArrayList<Cand>()
        fun fits(c: Cand) = picked.none { CompGeom.diffArea(it.region, c.region) < md }
        for (c in ordered) if (picked.size < 3 && picked.none { it.reason.kind == c.reason.kind } && fits(c)) picked.add(c)
        for (c in ordered) if (picked.size < 3 && c !in picked && fits(c)) picked.add(c)
        if (picked.size < 3) return null

        val all = (picked.map { CompOption(it.region, it.reason) } + CompOption(correct, null)).shuffled(rng)
        val answer = all.indexOfFirst { it.reason == null }
        val nearest = picked.minOf { it.diff }
        val task = CompTask(spec, attempt, expr, operands, all, answer, steps, key, CompDifficultyEvaluator.evaluate(expr, correct, nearest, operands.map { it.kind }))
        return if (CompValidator.problems(task).isEmpty()) task else null
    }
}
