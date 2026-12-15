package com.akynex.logicmix.domain.visual.key

import com.akynex.logicmix.domain.visual.comp.P
import com.akynex.logicmix.domain.visual.comp.Region
import com.akynex.logicmix.domain.visual.x.SearchBudget
import java.util.Random
import kotlin.math.abs

/** Which side the key is looked at from. FRONT: from the tip, as it enters the lock (no mirroring). BACK: from the handle, so the picture is the mirror image. */
enum class KeyView { FRONT, BACK }

/** A task: which base profile, how the key pictures are viewed and turned (the turn is the physical turn of the key, free for every option). */
class KeySpec(val id: String, val level: Int, val profile: Int, val view: KeyView, val angle: Double, val seed: Long, val locks: Int = 4, val mech: Boolean = false)

/** An option as shown (view and turn already applied) and as it is in the lock frame ([lock], before the view and the turn). [reason] is null for the right key. */
class KeyOption(val lock: Region, val shown: Region, val reason: KeyReason?)

/** [score] is a model estimate (features, chirality, view, turn, closeness of the nearest wrong key), not a measure of human difficulty. */
class KeyDifficulty(val score: Double, val level: Int, val nearest: Double)

class KeyTask(val spec: KeySpec, val profile: KeyProfile, val attempt: Int, val options: List<KeyOption>, val answer: Int, val difficulty: KeyDifficulty) {
    val id get() = spec.id
    val level get() = spec.level
    val seed get() = spec.seed
    val hole: Region get() = profile.hole
}

object KeyTransform {
    /** The picture of a key whose lock-frame contour is [r]: first the view (mirror for BACK), then the physical turn. */
    fun shown(r: Region, view: KeyView, angle: Double): Region {
        val v = if (view == KeyView.BACK) KeyGeom.mirror(r) else r
        return if (angle == 0.0) v else KeyGeom.rotate(v, angle)
    }

    /** Inverse of [shown]: turn back, then undo the view. */
    fun undo(r: Region, view: KeyView, angle: Double): Region {
        val t = if (angle == 0.0) r else KeyGeom.rotate(r, -angle)
        return if (view == KeyView.BACK) KeyGeom.mirror(t) else t
    }
}

object KeyValidator {
    /** Smallest deviation (in field units, Hausdorff after the best free turn) between a wrong key and the lock, per level. */
    val minDev = doubleArrayOf(6.0, 5.0, 4.5, 3.5, 3.0)
    val targetDev = doubleArrayOf(9.0, 7.0, 5.5, 4.0, 3.4)

    fun problems(t: KeyTask): List<String> {
        val out = ArrayList<String>()
        if (t.options.size != t.spec.locks || t.answer !in t.options.indices) { out.add("need ${t.spec.locks} options"); return out }
        if (t.options.count { it.reason == null } != 1 || t.options[t.answer].reason != null) out.add("not exactly one correct option")
        val min = minDev[t.level - 1] * 0.95
        val hole = t.profile.probe
        for ((i, o) in t.options.withIndex()) {
            if (o.shown.rings.size != 1 || !KeyGeom.isSimple(o.shown.rings[0])) out.add("option $i is not one simple ring")
            if (KeyGeom.maxRadius(o.shown) > KeyGeom.MAX_R + 0.01) out.add("option $i leaves the frame")
            val back = KeyTransform.undo(o.shown, t.spec.view, t.spec.angle)
            val bp = KeyProbe(back.rings[0])
            if (o.reason == null) {
                if (KeyGeom.hd(hole, bp, 0.0) > KeyGeom.FIT_TOL) out.add("the right key does not fit the lock after the view and the turn")
            } else {
                val d = KeyGeom.near(hole, bp, min)
                if (d < min) out.add("option $i (${o.reason.kind}) fits the lock after a free turn: dev=%.2f".format(d))
            }
            val ratio = KeyGeom.area(o.shown.rings[0]) / KeyGeom.area(t.hole.rings[0])
            if (ratio !in 0.75..1.33) out.add("option $i differs in size (area ratio %.2f)".format(ratio))
        }
        for (i in t.options.indices) for (j in i + 1 until t.options.size) {
            val d = KeyGeom.near(KeyProbe(t.options[i].shown.rings[0]), KeyProbe(t.options[j].shown.rings[0]), min)
            if (d < min) out.add("options $i and $j are alike under a free turn: dev=%.2f".format(d))
        }
        if (t.spec.level >= 3 && (!t.spec.mech || t.spec.view == KeyView.BACK) && t.profile.mirrorDev < minDev[t.level - 1]) out.add("profile is not chiral enough for the view to matter")
        return out
    }
}

object KeyDifficultyEvaluator {
    fun evaluate(spec: KeySpec, profile: KeyProfile, nearest: Double): KeyDifficulty {
        val features = profile.def.parts.size - 1
        var s = 0.25 * minOf(features, 6)
        if (spec.view == KeyView.BACK) s += 1.0
        val a = spec.angle % 360
        s += when { a == 0.0 -> 0.0; a % 90 == 0.0 -> 0.5; a % 45 == 0.0 -> 0.8; else -> 1.1 }
        if (profile.mirrorDev >= KeyValidator.minDev[1]) s += 0.4
        s += when { nearest < 3.5 -> 1.2; nearest < 5 -> 0.8; nearest < 8 -> 0.4; else -> 0.0 }
        val level = when { s < 1.0 -> 1; s < 2.0 -> 2; s < 3.0 -> 3; s < 3.9 -> 4; else -> 5 }
        return KeyDifficulty(s, level, nearest)
    }
}

object KeyGenerator {
    private const val ATTEMPTS = 60
    private const val POOL = 14
    private fun pool(locks: Int) = maxOf(POOL, locks * 3)

    /** Deterministic: attempt k has its own seed derived from the spec seed. Null if the budget ran out or no attempt passed the validator. */
    fun generate(spec: KeySpec, budget: SearchBudget = SearchBudget(60_000, 30_000), profile: KeyProfile = KeyProfiles.all[spec.profile]): KeyTask? {
        for (attempt in 0 until ATTEMPTS) {
            if (!budget.tick()) return null
            build(spec, profile, attempt, Random(spec.seed * 1_000_003L + attempt), budget)?.let { return it }
        }
        return null
    }

    private fun build(spec: KeySpec, profile: KeyProfile, attempt: Int, rnd: Random, budget: SearchBudget): KeyTask? {
        val lv = spec.level
        val min = KeyValidator.minDev[lv - 1]; val target = KeyValidator.targetDev[lv - 1]
        val hole = profile.probe
        class C(val cand: KeyCand, val probe: KeyProbe, val d: Double)
        val cs = ArrayList<C>()
        val kinds = if (spec.mech) listOf("move_feature", "resize_feature", "remove_feature", "add_feature", "swap_shape", "curvature", "turn_feature") else if (lv == 1) listOf("move_feature", "resize_feature", "remove_feature", "add_feature", "swap_shape", "curvature") else KeyMutations.kinds
        if (lv >= 2 && profile.mirrorDev >= min) {
            val m = KeyGeom.mirror(profile.hole)
            val mp = KeyProbe(m.rings[0])
            cs.add(C(KeyCand(profile.def, m, KeyReason("wrong_view", "the lock picture with the view treated the other way round")), mp, profile.mirrorDev))
        }
        var tries = 0
        val pool = pool(spec.locks); val need = spec.locks - 1
        while (cs.size < pool && tries++ < pool * 5) {
            if (!budget.tick()) return null
            val c = KeyMutations.make(profile, rnd, kinds[rnd.nextInt(kinds.size)], spec.mech) ?: continue
            val p = KeyProbe(c.region.rings[0])
            val d = KeyGeom.near(hole, p, target * 2.2)
            if (d < min || d > target * 2.2) continue
            cs.add(C(c, p, d))
        }
        if (cs.size < need) return null
        val picked = ArrayList<C>()
        fun fits(c: C) = picked.all { KeyGeom.near(it.probe, c.probe, min) >= min }
        cs.firstOrNull { it.cand.reason.kind == "wrong_view" && lv >= 3 }?.let { picked.add(it) }
        val ordered = cs.filter { it !in picked }.sortedBy { abs(it.d - target) + rnd.nextDouble() * (if (lv <= 2) 6.0 else 1.2) }
        val distinct = lv <= 3
        for (c in ordered) if (picked.size < need && (!distinct || picked.none { it.cand.reason.kind == c.cand.reason.kind }) && fits(c)) picked.add(c)
        for (c in ordered) if (picked.size < need && c !in picked && fits(c)) picked.add(c)
        if (picked.size < need) return null
        val opts = (picked.map { c -> KeyOption(c.cand.region, KeyTransform.shown(c.cand.region, spec.view, spec.angle), c.cand.reason) } +
            KeyOption(profile.hole, KeyTransform.shown(profile.hole, spec.view, spec.angle), null)).shuffled(rnd)
        val answer = opts.indexOfFirst { it.reason == null }
        val task = KeyTask(spec, profile, attempt, opts, answer, KeyDifficultyEvaluator.evaluate(spec, profile, picked.minOf { it.d }))
        return if (KeyValidator.problems(task).isEmpty()) task else null
    }
}
