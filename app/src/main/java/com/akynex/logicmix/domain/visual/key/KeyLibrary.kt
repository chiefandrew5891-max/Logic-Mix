package com.akynex.logicmix.domain.visual.key

import com.akynex.logicmix.domain.visual.comp.CompGeom
import com.akynex.logicmix.domain.visual.comp.CompOp
import com.akynex.logicmix.domain.visual.comp.P
import com.akynex.logicmix.domain.visual.comp.Region
import com.akynex.logicmix.domain.visual.x.SearchBudget
import java.util.Random

/**
 * The owner's library of working-part sections (docs/img/keyhole_profiles, 20 families K01..K20, master first then nine distractors) as geometry data:
 * the master becomes the lock/key profile, the other contours are candidate wrong options of the same family. The library is not a validator: every
 * contour is checked by [KeyValidator] (simple ring, frame, size, nothing fits after a free turn) and unsuitable ones are dropped.
 */
object KeyLibrary {
    /** Families by rising complexity (corners and curved runs of the master), four per level D1..D5. */
    val byLevel: List<List<Int>> = listOf(
        listOf(17, 1, 13, 5), listOf(10, 9, 2, 6), listOf(18, 14, 15, 7), listOf(3, 11, 19, 16), listOf(12, 20, 8, 4),
    ).map { l -> l.map { it - 1 } }

    private val num = Regex("(-?\\d+(?:\\.\\d+)?),(-?\\d+(?:\\.\\d+)?)")

    fun parse(path: String): List<P> = num.findAll(path).map { P(it.groupValues[1].toDouble(), it.groupValues[2].toDouble()) }.toList()

    private fun raw(pts: List<P>) = KeyBuilder.raw(listOf(KeyPart(true, KeyShape.Poly(pts))))

    /** Master profile of a family (one simple ring in the field), or null if its contour is not one simple ring. */
    fun profile(family: Int): KeyProfile? {
        val raw = raw(parse(KeyLibraryData.families[family][0])) ?: return null
        val norm = KeyBuilder.norm(raw)
        val part = KeyPart(true, KeyShape.Poly(parse(KeyLibraryData.families[family][0])))
        return KeyProfile(KeyDef("kl-%02d".format(family + 1), "K%02d".format(family + 1), "library", listOf(part)), norm, norm.apply(raw), raw)
    }

    /** The nine library distractors of a family in the frame of the master (same centre and scale), as lock-frame regions. */
    private fun distractors(family: Int, pr: KeyProfile) =
        (1 until KeyLibraryData.families[family].size).mapNotNull { i -> raw(parse(KeyLibraryData.families[family][i]))?.let { i to pr.norm.apply(it) } }

    fun generate(spec: KeySpec, family: Int, budget: SearchBudget): KeyTask? {
        val pr = profile(family) ?: return null
        val lv = spec.level
        val min = KeyValidator.minDev[lv - 1]; val target = KeyValidator.targetDev[lv - 1]
        val hole = pr.probe
        val need = spec.locks - 1
        class C(val i: Int, val region: Region, val probe: KeyProbe, val d: Double, val reason: KeyReason)
        val cs = ArrayList<C>()
        for ((i, r) in distractors(family, pr)) {
            if (!budget.tick()) return null
            if (r.rings.size != 1 || !KeyGeom.isSimple(r.rings[0]) || KeyGeom.maxRadius(r) > KeyGeom.MAX_R) continue
            val ratio = KeyGeom.area(r.rings[0]) / KeyGeom.area(pr.hole.rings[0])
            if (ratio !in 0.75..1.33) continue
            val p = KeyProbe(r.rings[0])
            val d = KeyGeom.near(hole, p, min * 3)
            if (d >= min) cs.add(C(i, r, p, d, KeyReason("library", "K%02d_%02d".format(family + 1, i + 1))))
        }
        val rnd = Random(spec.seed)
        // The library differs from its master by about 2 field units, far below what a phone shows, so it is topped up with edits of the same master
        // whose size follows the level target: a bump, a dent, a notch, a tab or a stretch. All stay in the family (one master, one frame).
        var tries = 0
        while (cs.size < spec.locks * 3 && tries++ < 80) {
            if (!budget.tick()) return null
            val kind = KINDS[rnd.nextInt(KINDS.size)]
            val r = edit(pr.hole, kind, target * (0.85 + rnd.nextDouble() * 0.5), rnd) ?: continue
            if (r.rings.size != 1 || !KeyGeom.isSimple(r.rings[0]) || KeyGeom.maxRadius(r) > KeyGeom.MAX_R) continue
            val ratio = KeyGeom.area(r.rings[0]) / KeyGeom.area(pr.hole.rings[0])
            if (ratio !in 0.8..1.25) continue
            val p = KeyProbe(r.rings[0])
            val d = KeyGeom.near(hole, p, target * 2.2)
            if (d >= min && d <= target * 2.2) cs.add(C(0, r, p, d, KeyReason(kind, "K%02d edited: $kind".format(family + 1))))
        }
        if (lv >= 2 && spec.view == KeyView.BACK && pr.mirrorDev >= min) {
            val m = KeyGeom.mirror(pr.hole)
            cs.add(C(0, m, KeyProbe(m.rings[0]), pr.mirrorDev, KeyReason("wrong_view", "the lock picture mirrored")))
        }
        val picked = ArrayList<C>()
        cs.firstOrNull { it.reason.kind == "wrong_view" }?.let { picked.add(it) }
        for (c in cs.filter { it !in picked }.sortedBy { Math.abs(it.d - target) + rnd.nextDouble() * 3.0 }) {
            if (picked.size >= need) break
            if (picked.all { KeyGeom.near(it.probe, c.probe, min) >= min }) picked.add(c)
        }
        if (picked.size < need) return null
        val opts = (picked.map { KeyOption(it.region, KeyTransform.shown(it.region, spec.view, spec.angle), it.reason) } +
            KeyOption(pr.hole, KeyTransform.shown(pr.hole, spec.view, spec.angle), null)).shuffled(rnd)
        val task = KeyTask(spec, pr, 0, opts, opts.indexOfFirst { it.reason == null }, KeyDifficultyEvaluator.evaluate(spec, pr, picked.minOf { it.d }))
        return if (KeyValidator.problems(task).isEmpty()) task else null
    }

    private val KINDS = listOf("bump", "dent", "notch", "tab", "stretch")

    private fun signedArea(r: List<P>): Double { var a = 0.0; for (i in r.indices) { val p = r[i]; val q = r[(i + 1) % r.size]; a += p.x * q.y - q.x * p.y }; return a / 2 }

    /** One controlled local change of the master contour [m] of strength [amp] (field units); null if it cannot be made. */
    private fun edit(m: Region, kind: String, amp: Double, rnd: Random): Region? {
        val ring = m.rings[0]
        val n = ring.size
        val sgn = if (signedArea(ring) > 0) 1.0 else -1.0
        val c = KeyGeom.centroid(ring)
        if (kind == "stretch") {
            val f = 1.0 + amp * 0.025 * (if (rnd.nextBoolean()) 1 else -1)
            val k = Math.toRadians(rnd.nextInt(180).toDouble())
            val cs = Math.cos(k); val sn = Math.sin(k)
            return Region(listOf(ring.map { p ->
                val x = p.x - c.x; val y = p.y - c.y
                val u = x * cs + y * sn; val v = -x * sn + y * cs
                val uu = u * f; val vv = v / f
                P(c.x + uu * cs - vv * sn, c.y + uu * sn + vv * cs)
            }))
        }
        val i = rnd.nextInt(n)
        val a = ring[i]
        fun normal(j: Int): P {
            val p = ring[(j + n - 1) % n]; val q = ring[(j + 1) % n]
            val tx = q.x - p.x; val ty = q.y - p.y
            val l = Math.hypot(tx, ty).coerceAtLeast(1e-9)
            return P(ty / l * sgn, -tx / l * sgn)
        }
        val nm = normal(i)
        val tx = -nm.y * sgn; val ty = nm.x * sgn
        when (kind) {
            "bump", "dent" -> {
                val radius = 7.0 + amp * 1.3
                val out = if (kind == "bump") 1.0 else -1.0
                val arc = DoubleArray(n)
                for (k in 1 until n) arc[k] = arc[k - 1] + Math.hypot(ring[k].x - ring[k - 1].x, ring[k].y - ring[k - 1].y)
                val total = arc[n - 1] + Math.hypot(ring[0].x - ring[n - 1].x, ring[0].y - ring[n - 1].y)
                return Region(listOf(ring.mapIndexed { j, p ->
                    var s = Math.abs(arc[j] - arc[i]); if (s > total / 2) s = total - s
                    if (s >= radius) p else {
                        val w = 0.5 * (1 + Math.cos(Math.PI * s / radius)) * amp * 0.9 * out
                        val q = normal(j)
                        P(p.x + q.x * w, p.y + q.y * w)
                    }
                }))
            }
            else -> {
                val w = 5.0 + amp * 0.8; val h = 4.0 + amp * 0.9
                val add = kind == "tab"
                val cx = a.x + nm.x * (if (add) h / 2 - 1 else -(h / 2 - 1)); val cy = a.y + nm.y * (if (add) h / 2 - 1 else -(h / 2 - 1))
                fun corner(su: Double, sv: Double) = P(cx + tx * w / 2 * su + nm.x * h / 2 * sv, cy + ty * w / 2 * su + nm.y * h / 2 * sv)
                val box = Region(listOf(listOf(corner(-1.0, -1.0), corner(1.0, -1.0), corner(1.0, 1.0), corner(-1.0, 1.0))))
                val res = CompGeom.op(m, box, if (add) CompOp.UNION else CompOp.DIFF)
                if (res.isEmpty) return null
                return Region(res.rings.map { CompGeom.simplify(it, 1e-7) }.filter { KeyGeom.area(it) > 1.0 })
            }
        }
    }
}
