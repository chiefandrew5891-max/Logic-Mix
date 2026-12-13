package com.akynex.logicmix.domain.visual.odd

import com.akynex.logicmix.domain.visual.odd.OddBuild.d
import com.akynex.logicmix.domain.visual.odd.OddBuild.i
import com.akynex.logicmix.domain.visual.odd.OddBuild.pick
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draft generators: every kind builds three figures that share a property and a fourth (index 3) that breaks it.
 * A kind knows only geometry; hues, sizes and answer position are applied later by [OddGenerator], and the answer is re-derived from the geometry.
 */
object OddKinds {
    const val GROUP_CONTOUR = 0
    const val GROUP_COUNT = 1
    const val GROUP_SYMMETRY = 2
    const val GROUP_CONGRUENCE = 3
    const val GROUP_ORDER = 4
    const val GROUP_COLOUR = 5
    const val GROUP_GRAPH = 6

    /** Every rule tag a task can carry; each has an explanation string `odd_x_<tag>` in all seven languages. */
    val ruleKinds = listOf(
        "curve_corners", "curve_smooth", "convex", "holes", "parallel", "sides_parity", "sides_prime", "sides_mult3", "petals_parity", "petals_inner",
        "nest", "congruent", "mirror", "sym_axes", "sym_chiral", "sym_defect", "sym_central", "ring_reverse", "ring_swap", "ring_opposite",
        "ring_pattern", "ring_arrow", "graph_loop", "graph_regions", "graph_components", "graph_crossings",
    )

    val kinds = listOf("curve", "convex", "holes", "parallel", "sides", "petals", "nest", "congruent", "mirror", "symmetry", "ring_order", "ring_color", "graph")

    fun make(s: OddSpec, r: Random): OddDraft? = when (s.kind) {
        "curve" -> curve(s, r)
        "convex" -> convex(s, r)
        "holes" -> holes(s, r)
        "parallel" -> parallel(s, r)
        "sides" -> sides(s, r)
        "petals" -> petals(s, r)
        "nest" -> nest(s, r)
        "congruent" -> congruent(s, r)
        "mirror" -> mirror(s, r)
        "symmetry" -> symmetry(s, r)
        "ring_order" -> ringOrder(s, r)
        "ring_color" -> ringColor(s, r)
        "graph" -> graph(s, r)
        else -> null
    }

    // ---- shared helpers -------------------------------------------------------------------------------------------------------------

    private fun scale(o: OdPart, k: Double) = OdPart(o.k, o.pts.map { Pt(it.x * k, it.y * k) }, o.r * k, o.r2 * k, o.ang, o.color, o.fill, o.role)

    /** Scales the figure so that its farthest point lies at [r]. */
    private fun fit(parts: List<OdPart>, r: Double = 0.92): List<OdPart> {
        val m = parts.maxOf { OddGeo.reach(it) }
        return if (m < 1e-9) parts else parts.map { scale(it, r / m) }
    }

    private fun rot(parts: List<OdPart>, a: Double) = parts.map { OddXf.part(it, a, false) }

    private fun mir(parts: List<OdPart>, a: Double) = parts.map { OddXf.part(it, a, true) }

    private fun fig(parts: List<OdPart>) = OdFig(parts)

    private fun <T> sample(r: Random, pool: List<T>, k: Int): List<T> = pool.shuffled(r).take(k)

    private fun draft(n: List<OdFig>, odd: OdFig, rule: OddRule, feature: String, cat: Int, group: Int, focus: Int, must: List<String> = emptyList()) =
        OddDraft(n + odd, rule, feature, cat, group, focus, must)

    private fun twoPi(r: Random) = r.nextDouble() * 2 * PI

    // ---- contour ---------------------------------------------------------------------------------------------------------------------

    private fun smoothFig(r: Random, type: Int): OdFig {
        val a = twoPi(r)
        val p = when (type) {
            0 -> OddBuild.disc(Pt(0.0, 0.0), 1.0)
            1 -> OddBuild.oval(Pt(0.0, 0.0), 1.0, r.d(0.5, 0.72), a)
            else -> OddBuild.blob(OddBuild.smoothBlob(r, 6, 1.0, 0.62, true))
        }
        return fig(fit(listOf(p)))
    }

    private fun polyFig(r: Random, n: Int, jit: Double) = fig(fit(listOf(OddBuild.poly(OddBuild.convexPoly(r, n, 1.0, jit)))))

    private fun curve(s: OddSpec, r: Random): OddDraft? {
        return if (s.variant == 0) {
            val types = listOf(0, 1, 2).shuffled(r)
            val normals = types.map { smoothFig(r, it) }
            val odd = polyFig(r, r.i(3, 5), 0.18)
            draft(normals, odd, OddRule("curve_corners"), "curved", CAT_CONTOUR, GROUP_CONTOUR, FOCUS_MAIN)
        } else {
            val normals = sample(r, listOf(3, 4, 5, 6), 3).map { polyFig(r, it, 0.15) }
            draft(normals, smoothFig(r, 2 * r.nextInt(2)), OddRule("curve_smooth"), "curved", CAT_CONTOUR, GROUP_CONTOUR, FOCUS_MAIN)
        }
    }

    private fun concave(r: Random, n: Int): List<Pt> {
        repeat(60) {
            val base = OddBuild.convexPoly(r, n, 1.0, 0.1).toMutableList()
            val k = r.nextInt(n)
            val p = base[k]
            val f = r.d(0.28, 0.45)
            base[k] = Pt(p.x * f, p.y * f)
            if (!OddGeo.isConvex(base, 1e-4) && OddGeo.area(base) > 0.4) return base
        }
        return emptyList()
    }

    private fun convex(s: OddSpec, r: Random): OddDraft? {
        val normals: List<OdFig>
        val odd: OdFig
        if (s.variant == 0) {
            normals = List(3) { fig(fit(listOf(OddBuild.blob(OddBuild.smoothBlob(r, 6, 1.0, 0.6, true))))) }
            var b: List<Pt>
            var t = 0
            do { b = OddBuild.smoothBlob(r, 6, 1.0, 0.42, false); t++ } while (OddGeo.isConvex(OddGeo.catmull(b), 1e-7) && t < 100)
            odd = fig(fit(listOf(OddBuild.blob(b))))
        } else {
            val ns = sample(r, listOf(5, 6, 7), 3)
            normals = ns.map { polyFig(r, it, 0.12) }
            val c = concave(r, r.pick(listOf(5, 6, 7)))
            if (c.isEmpty()) return null
            odd = fig(fit(listOf(OddBuild.poly(c))))
        }
        return draft(normals, odd, OddRule("convex"), "convex", CAT_CONTOUR, GROUP_CONTOUR, FOCUS_MAIN)
    }

    private fun holeFig(r: Random, type: Int, sides: Int, k: Int, equal: Boolean): OdFig? {
        val main = when (type) {
            0 -> OddBuild.disc(Pt(0.0, 0.0), 1.0)
            1 -> OddBuild.poly(OddBuild.reg(sides, 1.0, twoPi(r)))
            else -> OddBuild.blob(OddBuild.smoothBlob(r, 6, 1.0, 0.8, true))
        }
        val parts = ArrayList<OdPart>(fit(listOf(main)))
        val base = r.d(0.11, 0.15)
        val centres = ArrayList<Pair<Pt, Double>>()
        var tries = 0
        while (centres.size < k && tries < 600) {
            tries++
            val rad = if (equal) base else r.d(0.1, 0.17)
            val a = twoPi(r); val rr = 0.58 * sqrt(r.nextDouble())
            val c = Pt(rr * cos(a), rr * sin(a))
            if (centres.all { OddGeo.dist(it.first, c) > it.second + rad + 0.07 }) centres += c to rad
        }
        if (centres.size < k) return null
        centres.forEach { parts += OddBuild.disc(it.first, it.second, C_HOLE, ROLE_INNER) }
        return fig(parts)
    }

    private fun holes(s: OddSpec, r: Random): OddDraft? {
        val type = r.nextInt(3)
        val sides = r.i(5, 8)
        val eq = s.hard == 0
        val normals = List(3) { holeFig(r, type, sides, s.n1, eq) ?: return null }
        val odd = holeFig(r, type, sides, s.n2, eq) ?: return null
        return draft(normals, odd, OddRule("holes", s.n1, s.n2), "holes", CAT_CONTOUR, GROUP_CONTOUR, FOCUS_INNER)
    }

    private fun parallelFig(r: Random): OdFig {
        val pts: List<Pt> = when (r.nextInt(4)) {
            0 -> { val w = r.d(0.6, 1.0); val h = r.d(0.4, 0.8); listOf(Pt(-w, -h), Pt(w, -h), Pt(w, h), Pt(-w, h)) }
            1 -> { val t = r.d(0.3, 0.55); val b = r.d(0.75, 1.0); val h = r.d(0.5, 0.8); val sk = r.d(-0.2, 0.2); listOf(Pt(-b, h), Pt(b, h), Pt(t + sk, -h), Pt(-t + sk, -h)) }
            2 -> { val w = r.d(0.6, 0.9); val h = r.d(0.45, 0.7); val sh = r.d(0.3, 0.55); listOf(Pt(-w + sh, -h), Pt(w + sh, -h), Pt(w - sh, h), Pt(-w - sh, h)) }
            else -> { val sx = r.d(0.8, 1.0); val sy = r.d(0.6, 0.9); OddBuild.reg(6, 1.0, 0.0).map { Pt(it.x * sx, it.y * sy) } }
        }
        return fig(fit(rot(listOf(OddBuild.poly(pts)), twoPi(r))))
    }

    private fun parallel(s: OddSpec, r: Random): OddDraft? {
        val normals = List(3) { parallelFig(r) }
        val odd = polyFig(r, r.pick(listOf(4, 5, 6)), 0.3)
        return draft(normals, odd, OddRule("parallel"), "hasParallel", CAT_CONTOUR, GROUP_CONTOUR, FOCUS_MAIN)
    }

    // ---- counts ----------------------------------------------------------------------------------------------------------------------

    private fun sides(s: OddSpec, r: Random): OddDraft? {
        val jit = if (s.hard == 0) 0.0 else 0.18
        val (normalNs, oddN, rule, feature) = when (s.variant) {
            0 -> if (s.hard == 0) Quad(listOf(4, 6, 8), r.pick(listOf(3, 5, 7)), OddRule("sides_parity"), "cornersEven")
                 else Quad(sample(r, listOf(4, 6, 8, 10), 3), r.pick(listOf(5, 7, 9)), OddRule("sides_parity"), "cornersEven")
            1 -> Quad(listOf(9) + sample(r, listOf(4, 6, 8, 10), 2), r.pick(listOf(3, 5, 7)), OddRule("sides_prime"), "cornersPrime")
            else -> Quad(listOf(6, 9, 12), r.pick(listOf(4, 5, 7, 8, 10)), OddRule("sides_mult3"), "cornersMult3")
        }
        val figs = normalNs.shuffled(r).map { polyFig(r, it, jit) }
        return draft(figs, polyFig(r, oddN, jit), rule, feature, CAT_COUNT, GROUP_COUNT, FOCUS_MAIN)
    }

    private data class Quad(val a: List<Int>, val b: Int, val c: OddRule, val d: String)

    private fun petals(s: OddSpec, r: Random): OddDraft? {
        val layers = s.style == 3
        fun fl(n: Int, inner: Int) = fig(OddBuild.flower(n, inner, r, layers))
        return if (s.variant == 0) {
            val normals = listOf(4, 6, 8).shuffled(r).map { fl(it, 0) }
            draft(normals, fl(r.pick(listOf(5, 7)), 0), OddRule("petals_parity"), "mainEven", CAT_COUNT, GROUP_COUNT, FOCUS_MAIN)
        } else {
            val ns = sample(r, listOf(4, 5, 6, 7, 8), 4)
            val normals = ns.take(3).map { fl(it, it) }
            val n = ns[3]
            draft(normals, fl(n, if (n > 4 && r.nextBoolean()) n - 1 else n + 1), OddRule("petals_inner"), "innerEqMain", CAT_COUNT, GROUP_COUNT, FOCUS_MAIN or FOCUS_INNER)
        }
    }

    private fun inradius(p: List<Pt>): Double = p.indices.minOf { i ->
        val a = p[i]; val b = p[(i + 1) % p.size]
        kotlin.math.abs(OddGeo.cross(a, b, Pt(0.0, 0.0))) / OddGeo.dist(a, b)
    }

    private fun nestFig(r: Random, outer: Int, inner: Int, jit: Double): OdFig {
        val o = fit(listOf(OddBuild.poly(OddBuild.convexPoly(r, outer, 1.0, jit))))
        val inr = inradius(o[0].pts)
        val i = OddBuild.poly(OddBuild.convexPoly(r, inner, inr * 0.78, jit), ROLE_INNER, C_ALT)
        return fig(o + i)
    }

    private fun nest(s: OddSpec, r: Random): OddDraft? {
        val jit = if (s.hard == 0) 0.0 else 0.12
        val pool = listOf(3, 4, 5, 6, 7)
        val normalOuter = sample(r, pool.filter { it + s.n1 in 3..9 }, 3)
        if (normalOuter.size < 3) return null
        val oddPool = pool.filter { it + s.n2 in 3..9 }
        val oddOuter = r.pick(oddPool.filter { it !in normalOuter }.ifEmpty { oddPool })
        val normals = normalOuter.map { nestFig(r, it, it + s.n1, jit) }
        val odd = nestFig(r, oddOuter, oddOuter + s.n2, jit)
        return draft(normals, odd, OddRule("nest", s.n1, s.n2), "nestDelta", CAT_COUNT, GROUP_COUNT, FOCUS_MAIN or FOCUS_INNER)
    }

    // ---- congruence and mirror ------------------------------------------------------------------------------------------------------

    private fun congruent(s: OddSpec, r: Random): OddDraft? {
        val n = r.i(6, 8)
        val base = OddBuild.asymPoly(r, n)
        val d = if (s.hard == 0) 0.17 else 0.12
        val k = r.nextInt(n)
        val a = twoPi(r)
        val bent = base.toMutableList()
        bent[k] = Pt(base[k].x + d * cos(a), base[k].y + d * sin(a))
        val parts = { pts: List<Pt> -> rot(listOf(OddBuild.poly(pts)), twoPi(r)) }
        val normals = List(3) { fig(parts(base)) }
        return draft(normals, fig(parts(bent)), OddRule("congruent"), "congruent", CAT_POSITION, GROUP_CONGRUENCE, FOCUS_MAIN)
    }

    private fun mirror(s: OddSpec, r: Random): OddDraft? {
        if (s.variant == 0) {
            var pts = OddBuild.asymPoly(r, r.i(7, 9))
            var guard = 0
            while (guard++ < 60 && OddSig.congruent(OddSig.of(fig(listOf(OddBuild.poly(pts)))), OddSig.of(fig(mir(listOf(OddBuild.poly(pts)), 0.0))), false, 0.12)) pts = OddBuild.asymPoly(r, r.i(7, 9))
            val base = listOf(OddBuild.poly(pts))
            val normals = List(3) { fig(rot(base, twoPi(r))) }
            return draft(normals, fig(mir(base, twoPi(r))), OddRule("mirror"), "congruent", CAT_POSITION, GROUP_CONGRUENCE, FOCUS_MAIN or FOCUS_MARK)
        }
        val frame = OddBuild.poly(OddBuild.reg(r.pick(listOf(5, 6, 8)), 1.0, twoPi(r)))
        val cols = (0 until OD_PALETTE).shuffled(r)
        val kinds = listOf(0, 1, 2, 4)
        val gaps = DoubleArray(4) { r.d(0.7, 1.9) }
        val sum = gaps.sum()
        var t = twoPi(r)
        val marks = ArrayList<OdPart>()
        for (j in 0 until 4) {
            marks += OddBuild.marker(kinds[j], 0.6, t, 0.1, cols[j])
            t += gaps[j] / sum * 2 * PI
        }
        val base = fit(listOf(frame)) + marks
        val normals = List(3) { fig(rot(base, twoPi(r))) }
        return draft(normals, fig(mir(base, twoPi(r))), OddRule("mirror"), "congruent", CAT_POSITION, GROUP_CONGRUENCE, FOCUS_MARK)
    }

    // ---- symmetry --------------------------------------------------------------------------------------------------------------------

    private fun axesShape(r: Random, type: Int, n: Int, a: Double, b: Double, rin: Double, ph: Double): OdPart = when (type) {
        0 -> OddBuild.blob(OddBuild.polarBlob(n, 1.0, a, b, ph))
        1 -> OddBuild.poly(OddBuild.reg(n, 1.0, ph))
        else -> OddBuild.poly(List(2 * n) { val t = ph + PI * it / n; val rr = if (it % 2 == 0) 1.0 else rin; Pt(rr * cos(t), rr * sin(t)) })
    }

    /** One sector of a k-fold pinwheel; with [mirrorSector] the sector is symmetric about its middle, giving dihedral symmetry. */
    private fun pinwheel(r: Random, k: Int, mirrorSector: Boolean, ph: Double): OdPart {
        val s = 2 * PI / k
        val j = r.d(-0.04, 0.04)
        val a = r.d(0.0, 0.0)
        val sector = listOf(0.0 to 0.95, 0.3 to 0.62 + j, 0.5 to 0.36 + j, 0.7 to if (mirrorSector) 0.62 + j else 0.8 + a)
        val pts = ArrayList<Pt>()
        for (q in 0 until k) for ((f, rr) in sector) {
            val t = ph + s * (q + f)
            pts += Pt(rr * cos(t), rr * sin(t))
        }
        return OddBuild.poly(pts)
    }

    private fun symmetry(s: OddSpec, r: Random): OddDraft? {
        when (s.variant) {
            0 -> {
                val type = r.pick(listOf(0, 2))
                fun f(n: Int) = fig(fit(listOf(axesShape(r, type, n, r.d(0.16, 0.26), r.d(-0.05, 0.05), r.d(0.5, 0.66), twoPi(r)))))
                return draft(List(3) { f(s.n1) }, f(s.n2), OddRule("sym_axes", s.n1, s.n2), "axes", CAT_SYMMETRY, GROUP_SYMMETRY, FOCUS_MAIN)
            }
            1 -> {
                val ks = List(4) { r.i(3, 6) }
                val normals = (0 until 3).map { fig(listOf(pinwheel(r, ks[it], false, twoPi(r)))) }
                return draft(normals, fig(listOf(pinwheel(r, ks[3], true, twoPi(r)))), OddRule("sym_chiral"), "mirrorSym", CAT_SYMMETRY, GROUP_SYMMETRY, FOCUS_MAIN)
            }
            2 -> {
                val k = s.n1
                val types = listOf(0, 1).shuffled(r)
                fun f(type: Int, defect: Boolean): OdFig {
                    val ph = twoPi(r)
                    val parts = ArrayList<OdPart>()
                    parts += fit(listOf(axesShape(r, type, k, r.d(0.16, 0.24), 0.0, 0.6, ph)))
                    val gap = 2 * PI / k
                    val bad = r.nextInt(k)
                    for (q in 0 until k) {
                        val t = ph + gap * q + if (defect && q == bad) gap * (if (s.hard > 0) 0.3 else 0.36) else 0.0
                        parts += OddBuild.dot(Pt(0.56 * cos(t), 0.56 * sin(t)), 0.085, C_ALT, ROLE_MARK)
                    }
                    return fig(parts)
                }
                return draft(listOf(f(types[0], false), f(types[1], false), f(types[0], false)), f(types[1], true), OddRule("sym_defect"), "mirrorSym", CAT_SYMMETRY, GROUP_SYMMETRY, FOCUS_MARK)
            }
            else -> {
                val evens = listOf(2, 4, 6).shuffled(r)
                val normals = evens.map { fig(listOf(pinwheel(r, it, false, twoPi(r)))) }
                return draft(normals, fig(listOf(pinwheel(r, r.pick(listOf(3, 5)), false, twoPi(r)))), OddRule("sym_central"), "central", CAT_SYMMETRY, GROUP_SYMMETRY, FOCUS_MAIN)
            }
        }
    }

    // ---- ring tasks ------------------------------------------------------------------------------------------------------------------

    private val markKinds = listOf(0, 1, 2, 4)

    private fun hub(r: Random, m: Int): OdPart = scale(OddBuild.poly(OddBuild.reg(m, 1.0, twoPi(r))), 0.34)

    private fun ringOrder(s: OddSpec, r: Random): OddDraft? {
        val m = s.n1
        val cols = (0 until OD_PALETTE).shuffled(r)
        val seq = List(m) { it }.shuffled(r)
        fun build(order: List<Int>, ph: Double): OdFig {
            val parts = ArrayList<OdPart>()
            parts += hub(r, m)
            for (q in 0 until m) {
                val id = order[q]
                parts += OddBuild.marker(markKinds[id % 4], 0.72, ph + 2 * PI * q / m, 0.145, cols[id % OD_PALETTE])
            }
            return fig(parts)
        }
        fun shifted(l: List<Int>) = r.nextInt(m).let { k -> l.drop(k) + l.take(k) }
        val normals = List(3) { build(shifted(seq), twoPi(r)) }
        val oddSeq: List<Int>
        if (s.variant == 0) oddSeq = seq.reversed()
        else {
            val a = r.nextInt(m)
            val l = seq.toMutableList()
            val t = l[a]; l[a] = l[(a + 1) % m]; l[(a + 1) % m] = t
            oddSeq = l
        }
        return draft(normals, build(shifted(oddSeq), twoPi(r)), OddRule(if (s.variant == 0) "ring_reverse" else "ring_swap"), "ringOrder", CAT_POSITION, GROUP_ORDER, FOCUS_MARK,
            if (s.variant == 1) listOf("ringOrderMirror") else emptyList())
    }

    private fun beadFig(r: Random, colours: List<Int>, ph: Double, extra: List<OdPart> = emptyList(), withHub: Boolean = true): OdFig {
        val m = colours.size
        val parts = ArrayList<OdPart>()
        if (withHub) parts += hub(r, m)
        parts += extra
        for (q in 0 until m) parts += OddBuild.dot(Pt(0.74 * cos(ph + 2 * PI * q / m), 0.74 * sin(ph + 2 * PI * q / m)), 0.15, colours[q], ROLE_MARK)
        return fig(parts)
    }

    private fun ringColor(s: OddSpec, r: Random): OddDraft? {
        val m = s.n1
        val pal = { (0 until OD_PALETTE).shuffled(r) }
        when (s.variant) {
            0 -> {
                fun pairs(): List<Int> { val c = pal(); val h = m / 2; val x = List(h) { c[r.nextInt(minOf(h, 4))] }; return x + x }
                val normals = List(3) { beadFig(r, pairs(), twoPi(r)) }
                var seq: List<Int>
                var t = 0
                do {
                    seq = pairs().toMutableList().also { l ->
                        val a = r.nextInt(m); val b = (a + 1) % m
                        val tmp = l[a]; l[a] = l[b]; l[b] = tmp
                    }
                    t++
                } while ((0 until m / 2).all { seq[it] == seq[it + m / 2] } && t < 50)
                return draft(normals, beadFig(r, seq, twoPi(r)), OddRule("ring_opposite"), "oppositeEqual", CAT_COLOR, GROUP_COLOUR, FOCUS_MARK)
            }
            1 -> {
                val base = List(m) { r.nextInt(3) }
                fun relabel(l: List<Int>): List<Int> { val p = pal(); return l.map { p[it] } }
                fun shifted(l: List<Int>) = r.nextInt(m).let { k -> l.drop(k) + l.take(k) }
                val normals = List(3) { beadFig(r, relabel(shifted(base)), twoPi(r)) }
                val a = r.nextInt(m)
                val l = base.toMutableList()
                val tmp = l[a]; l[a] = l[(a + 1) % m]; l[(a + 1) % m] = tmp
                return draft(normals, beadFig(r, relabel(shifted(l)), twoPi(r)), OddRule("ring_pattern"), "ringPattern", CAT_COLOR, GROUP_COLOUR, FOCUS_MARK, listOf("ringPatternMirror"))
            }
            else -> {
                fun f(ok: Boolean): OdFig {
                    val c = pal().take(m)
                    val ph = twoPi(r)
                    val target = r.nextInt(m)
                    val point = if (ok) target else (target + r.i(1, m - 1)) % m
                    val ang = ph + 2 * PI * point / m
                    val extra = listOf(
                        OddBuild.dot(Pt(0.0, 0.0), 0.2, c[target], ROLE_INNER),
                        OddBuild.arrow(Pt(0.3 * cos(ang), 0.3 * sin(ang)), Pt(0.55 * cos(ang), 0.55 * sin(ang))),
                    )
                    return beadFig(r, c, ph, extra, false)
                }
                return draft(List(3) { f(true) }, f(false), OddRule("ring_arrow"), "arrowMatches", CAT_COLOR, GROUP_COLOUR, FOCUS_INNER or FOCUS_MARK)
            }
        }
    }

    // ---- graphs ----------------------------------------------------------------------------------------------------------------------

    private fun segDist(p: Pt, a: Pt, b: Pt): Double {
        val dx = b.x - a.x; val dy = b.y - a.y
        val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
        return hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
    }

    private fun sampleGraph(r: Random, v: Int, e: Int, ok: (OdFig) -> Boolean): OdFig? {
        repeat(700) {
            val pts = ArrayList<Pt>()
            var tries = 0
            while (pts.size < v && tries < 300) {
                tries++
                val a = twoPi(r); val rr = 0.84 * sqrt(r.nextDouble())
                val p = Pt(rr * cos(a), rr * sin(a))
                if (pts.all { OddGeo.dist(it, p) > 0.38 }) pts += p
            }
            if (pts.size < v) return@repeat
            val all = ArrayList<Pair<Int, Int>>()
            for (a in 0 until v) for (b in a + 1 until v) all += a to b
            val edges = all.shuffled(r).take(e)
            var good = true
            for ((a, b) in edges) for (n in 0 until v) if (n != a && n != b && segDist(pts[n], pts[a], pts[b]) < 0.1) good = false
            if (!good) return@repeat
            for (x in edges.indices) for (y in x + 1 until edges.size) {
                val (a, b) = edges[x]; val (c, d) = edges[y]
                val shared = when { a == c -> a to listOf(b, d); a == d -> a to listOf(b, c); b == c -> b to listOf(a, d); b == d -> b to listOf(a, c); else -> null }
                if (shared != null) {
                    val o = pts[shared.first]
                    val u = OddGeo.angleOf(Pt(pts[shared.second[0]].x - o.x, pts[shared.second[0]].y - o.y))
                    val w = OddGeo.angleOf(Pt(pts[shared.second[1]].x - o.x, pts[shared.second[1]].y - o.y))
                    val dd = OddGeo.norm(u - w).let { minOf(it, 2 * PI - it) }
                    if (dd < 0.3) good = false
                }
            }
            if (!good) return@repeat
            val parts = ArrayList<OdPart>()
            edges.forEach { parts += OddBuild.seg(pts[it.first], pts[it.second]) }
            pts.forEach { parts += OddBuild.dot(it, 0.105, C_MAIN, ROLE_STRUCT) }
            val f = fig(parts)
            if (ok(f)) return f
        }
        return null
    }

    private fun hasLone(f: OdFig): Boolean = f.parts.count { it.k == K.DOT && it.role == ROLE_STRUCT }.let { nodes -> f.parts.filter { it.k == K.SEG }.flatMap { listOf(it.pts[0], it.pts[1]) }.toSet().size < nodes }

    private fun graph(s: OddSpec, r: Random): OddDraft? {
        fun g(n: Int, odd: Boolean): OdFig? {
            return when (s.variant) {
                0 -> {
                    val v = r.i(5, 7)
                    if (!odd) sampleGraph(r, v, v - 1) { OddFeatures.components(it) == 1 && OddFeatures.cyclomatic(it) == 0 && OddFeatures.crossings(it) == 0 }
                    else sampleGraph(r, v, v) { OddFeatures.components(it) == 1 && OddFeatures.cyclomatic(it) == 1 && OddFeatures.crossings(it) == 0 }
                }
                1 -> {
                    val v = r.i(5, 7)
                    val e = v - 1 + n - (if (s.hard > 0 && r.nextBoolean()) 1 else 0)
                    sampleGraph(r, v, e) { OddFeatures.components(it) == 1 && OddFeatures.regions(it) == n && (s.hard > 0 || OddFeatures.crossings(it) == 0) }
                }
                2 -> {
                    val v = r.i(6, 8)
                    val e = v - n + r.i(0, 2)
                    sampleGraph(r, v, e) { OddFeatures.components(it) == n && OddFeatures.crossings(it) == 0 && !hasLone(it) }
                }
                else -> {
                    val v = r.i(5, 6)
                    sampleGraph(r, v, v + r.i(0, 2)) { OddFeatures.components(it) == 1 && OddFeatures.crossings(it) == n }
                }
            }
        }
        val normals = List(3) { g(s.n1, false) ?: return null }
        val odd = g(s.n2, true) ?: return null
        val tag = listOf("graph_loop", "graph_regions", "graph_components", "graph_crossings")[s.variant]
        val feat = listOf("hasLoop", "regions", "components", "crossings")[s.variant]
        return draft(normals, odd, OddRule(tag, s.n1, s.n2), feat, CAT_LINKS, GROUP_GRAPH, FOCUS_STRUCT)
    }
}
