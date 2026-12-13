package com.akynex.logicmix.domain.visual.dissect

import com.akynex.logicmix.domain.visual.x.Arrange
import com.akynex.logicmix.domain.visual.x.GenOut
import com.akynex.logicmix.domain.visual.x.Geo
import com.akynex.logicmix.domain.visual.x.PieceDef
import com.akynex.logicmix.domain.visual.x.Pl
import com.akynex.logicmix.domain.visual.x.Poly
import com.akynex.logicmix.domain.visual.x.Pt
import com.akynex.logicmix.domain.visual.x.Q2
import com.akynex.logicmix.domain.visual.x.Region
import com.akynex.logicmix.domain.visual.x.SearchBudget
import com.akynex.logicmix.domain.visual.x.VxMechanic
import com.akynex.logicmix.domain.visual.x.VxMechanicDef
import kotlin.random.Random

/**
 * A compact task recipe. Hand-made recipes give the target ([target] parts) and the cuts, the reference placement is found by the exact solver.
 * Generated recipes ([target] == null) cut the source and re-arrange the pieces edge to edge from [seed], so they are solvable by construction.
 * [chords] are 4 ints each: x1, y1, x2, y2 (integer lattice coordinates of the source).
 */
class DissectSpec(
    val id: String, val difficulty: Int, val family: String, val source: IntArray, val divs: Int,
    val rots: List<Int>, val chords: List<IntArray> = emptyList(), val target: List<IntArray>? = null,
    val seed: Int = 0, val cutCount: Int = 0, val mirror: Boolean = false,
)

object DissectGen : VxMechanicDef<DissectPuzzle, DState, DAct>(VxMechanic.DISSECTION, DissectRules) {
    const val GEN_VERSION = 1

    private fun poly(xy: IntArray) = Geo.poly(*xy)

    /** Builds the puzzle of a recipe; null if the recipe is invalid (the catalog test makes sure none is). */
    fun build(spec: DissectSpec): DissectPuzzle? = try {
        if (spec.target != null) buildHand(spec) else buildGenerated(spec)
    } catch (_: ArithmeticException) { null }

    private fun skeleton(spec: DissectSpec, target: Region, cuts: List<Chord>, ref: List<Pl>) =
        DissectPuzzle(spec.id, spec.difficulty, GEN_VERSION, spec.family, poly(spec.source), target, spec.divs, cuts.size, spec.rots, spec.mirror, cuts, ref)

    private fun buildHand(spec: DissectSpec): DissectPuzzle? {
        val src = poly(spec.source)
        val target = Region(spec.target!!.map { poly(it) })
        if (target.area != src.area) return null
        val probe = skeleton(spec, target, emptyList(), emptyList())
        var pieces = listOf(src)
        val cuts = ArrayList<Chord>()
        for (c in spec.chords) {
            val a = Pt.of(c[0], c[1]); val b = Pt.of(c[2], c[3])
            val idx = pieces.indices.firstOrNull { DissectRules.checkChord(probe, pieces, it, a, b) == CutCheck.OK } ?: return null
            val ch = Chord.of(idx, a, b)
            pieces = DissectRules.cut(probe, pieces, ch) ?: return null
            cuts += ch
        }
        val out = DissectRules.assemblyOf(probe, pieces).solve(emptyMap(), 60000, SearchBudget(400000, 20000))
        val sol = out.solution ?: return null
        return skeleton(spec, target, cuts, pieces.indices.map { sol[it] ?: return null })
    }

    private fun buildGenerated(spec: DissectSpec): DissectPuzzle? {
        for (attempt in 0 until 60) {
            val rnd = Random(spec.seed * 1000L + attempt)
            val out = generateFrom(spec, rnd)
            if (out != null) return out
        }
        return null
    }

    private fun generateFrom(spec: DissectSpec, rnd: Random): DissectPuzzle? {
        val src = poly(spec.source)
        val probe0 = skeleton(spec, Region(listOf(src)), emptyList(), emptyList())
        var pieces = listOf(src)
        val cuts = ArrayList<Chord>()
        repeat(spec.cutCount) {
            val opts = ArrayList<Chord>()
            for (i in pieces.indices) {
                val g = DissectRules.gridPoints(pieces[i], spec.divs).sorted()
                for (x in g.indices) for (y in x + 1 until g.size)
                    if (DissectRules.checkChord(probe0, pieces, i, g[x], g[y]) == CutCheck.OK) opts += Chord(i, g[x], g[y])
            }
            if (opts.isEmpty()) return null
            val ch = opts[rnd.nextInt(opts.size)]
            pieces = DissectRules.cut(probe0, pieces, ch) ?: return null
            cuts += ch
        }
        // Re-arrange: the first piece stays, every next piece is attached edge to edge (best of a few random candidates by outline compactness).
        val defs = pieces.map { PieceDef(it, spec.rots, spec.mirror) }
        val placed = arrayListOf(pieces[0]); val pls = arrayListOf(Pl(0, false, Pt(Q2.ZERO, Q2.ZERO)))
        for (i in 1 until pieces.size) {
            val c = Arrange.attach(placed, defs[i])
            if (c.isEmpty()) return null
            var best: Pl? = null; var bestScore = Int.MAX_VALUE
            repeat(minOf(8, c.size)) {
                val pl = c[rnd.nextInt(c.size)]
                val loops = Geo.boundary(placed + Geo.place(pieces[i], pl.rot, pl.flip, pl.t))
                if (loops.size == 1 && loops[0].size == loops[0].toSet().size) {
                    val sc = loops[0].size * 10 + rnd.nextInt(10)
                    if (sc < bestScore) { bestScore = sc; best = pl }
                }
            }
            val pl = best ?: return null
            placed += Geo.place(pieces[i], pl.rot, pl.flip, pl.t); pls += pl
        }
        val loops = Geo.boundary(placed)
        if (loops.size != 1) return null
        if (Geo.congruent(src, Poly(loops[0]), spec.rots, spec.mirror)) return null
        // A real task: the target differs clearly from the sheet (at least 4 corners and not the source pose).
        if (loops[0].size < 4) return null
        val w = loops[0].maxOf { it.x.toDouble() } - loops[0].minOf { it.x.toDouble() }
        val h = loops[0].maxOf { it.y.toDouble() } - loops[0].minOf { it.y.toDouble() }
        if (w / h !in 0.45..2.2 || w * h > 2.4 * src.area.toDouble()) return null
        return skeleton(spec, Region(placed), cuts, pls)
    }

    override fun generateOnce(d: Int, rnd: Random, id: String, genVersion: Int): GenOut<DissectPuzzle> {
        val sources = DissectTemplates.sources.filter { it.minLevel <= d }
        val s = sources[rnd.nextInt(sources.size)]
        val spec = DissectSpec(id, d, s.family, s.pts, s.divs, if (d <= 2) listOf(0, 4) else listOf(0, 2, 4, 6), cutCount = if (d >= 5) 3 else 2, seed = rnd.nextInt(1000000))
        val p = generateFrom(spec, rnd) ?: return GenOut.reject("no arrangement")
        return GenOut.ok(p)
    }

    override fun problems(p: DissectPuzzle): List<String> {
        val out = ArrayList<String>()
        if (p.target.area != p.source.area) out += "areas differ"
        if (p.target.loops.size != 1) out += "target is not one simple region"
        if (p.refPlacement.size != p.refCuts.size + 1) out += "reference placement size"
        if (p.refCuts.size > p.maxCuts) out += "reference exceeds the cut limit"
        return out
    }
}
