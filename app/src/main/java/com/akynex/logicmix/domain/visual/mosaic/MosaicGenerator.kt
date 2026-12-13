package com.akynex.logicmix.domain.visual.mosaic

import kotlin.math.PI
import kotlin.random.Random

/** Compact vector template: a coarse label map plus one colour per label. It is the format produced by tools/mosaic/prepare_template.py. */
class TemplateData(val rows: List<String>, val palette: Map<Char, Int>)

enum class MosaicKind { GLASS, WAVES, MANDALA, SPIRAL, ORNAMENT, TEMPLATE, ART }

/** Everything that defines a task; the same spec always yields the same puzzle. */
class MosaicSpec(
    val id: String,
    val source: MosaicSource,
    val kind: MosaicKind,
    val difficulty: Int,
    val seed: Int,
    val template: String? = null,
    val variant: Int = 0,
    val palette: Int = 0,
)

object MosaicPalettes {
    val SAPPHIRE = 0xFF2F5BD8.toInt(); val TEAL = 0xFF14B8B0.toInt(); val EMERALD = 0xFF1E9E5A.toInt(); val AMBER = 0xFFF5A524.toInt()
    val GOLD = 0xFFFFD23F.toInt(); val CORAL = 0xFFF2674F.toInt(); val RUBY = 0xFFD6334C.toInt(); val VIOLET = 0xFF8E4FD6.toInt()
    val PINK = 0xFFF277B8.toInt(); val SKY = 0xFF54C3F0.toInt()

    val SETS: List<IntArray> = listOf(
        intArrayOf(SAPPHIRE, TEAL, SKY, VIOLET, GOLD, CORAL),
        intArrayOf(EMERALD, TEAL, GOLD, AMBER, SKY, SAPPHIRE),
        intArrayOf(VIOLET, PINK, SAPPHIRE, SKY, AMBER, CORAL),
        intArrayOf(RUBY, CORAL, AMBER, GOLD, VIOLET, TEAL),
    )

    fun shade(argb: Int, f: Double): Int {
        fun ch(v: Int) = if (f >= 0) (v + (255 - v) * f).toInt() else (v * (1 + f)).toInt()
        return (0xFF shl 24) or (ch(argb shr 16 and 255) shl 16) or (ch(argb shr 8 and 255) shl 8) or ch(argb and 255)
    }
}

object MosaicGenerator {
    private const val MIN_CELLS = 14
    private const val ATTEMPTS = 10
    private const val MIN_AREA_SHARE = 0.008
    private const val MAX_AREA_SHARE = 0.14
    private fun maxMissingShare(d: Int) = 0.30 + 0.06 * d
    const val DISTINCT_MIN = 3.0
    // artistic pictures contain many small similar leaves/petals: smaller pieces may go missing, and shapes only need to be clearly farther apart than the match tolerance (0.9)
    private const val ART_MIN_SHARE = 0.003
    private const val ART_DISTINCT = 2.0

    private class Params(val k: IntRange, val rotStep: Int, val adjacent: Double, val perPiece: Int)

    private fun params(d: Int) = when (d) {
        1 -> Params(4..4, 0, 0.0, 120)
        2 -> Params(6..7, 90, 0.2, 100)
        3 -> Params(9..10, 90, 0.4, 85)
        4 -> Params(11..12, 45, 0.6, 55)
        else -> Params(13..14, 30, 0.8, 42)
    }

    /** Builds the puzzle for [spec]; throws only if every bounded attempt fails (the catalog test guards against that). */
    fun generate(spec: MosaicSpec): MosaicPuzzle {
        var last: Throwable? = null
        for (attempt in 0 until ATTEMPTS) {
            try {
                return attempt(spec, spec.seed + attempt * 7919)
            } catch (e: IllegalStateException) { last = e }
        }
        throw IllegalStateException("no valid mosaic for ${spec.id}", last)
    }

    /** Artistic catalog: the picture is fixed, difficulty only decides how many pieces are missing and whether they must be turned. */
    private fun artParams(d: Int) = when (d) {
        1 -> Params(3..5, 0, 0.0, 0)
        2 -> Params(5..7, 90, 0.2, 0)
        3 -> Params(7..9, 90, 0.4, 0)
        4 -> Params(9..11, 45, 0.6, 0)
        else -> Params(11..14, 30, 0.8, 0)
    }

    private fun art(spec: MosaicSpec, seed: Int): MosaicPuzzle {
        val p = artParams(spec.difficulty)
        val rnd = Random(seed)
        val comp = MosaicArtData.load(spec.template ?: error("art key"))
        val missing = pickMissing(comp, p.k.first + rnd.nextInt(p.k.last - p.k.first + 1), p.rotStep, p.adjacent, rnd, spec.difficulty, ART_MIN_SHARE, ART_DISTINCT)
        check(missing != null) { "cannot pick missing pieces" }
        val rot = if (p.rotStep == 0) emptyMap() else missing.associateWith { (1 + rnd.nextInt(360 / p.rotStep - 1)) * p.rotStep }
        return MosaicPuzzle(spec.id, spec.id, spec.source, spec.difficulty, comp, missing, p.rotStep, rot, spec.template, seed)
    }

    private fun attempt(spec: MosaicSpec, seed: Int): MosaicPuzzle {
        if (spec.kind == MosaicKind.ART) return art(spec, seed)
        val p = params(spec.difficulty)
        val rnd = Random(seed)
        var parent: IntArray? = null
        val reg: IntArray = when (spec.kind) {
            MosaicKind.GLASS -> MosaicRegions.voronoi(seed, 20 + 5 * spec.difficulty + rnd.nextInt(4), false)
            MosaicKind.ORNAMENT -> MosaicRegions.voronoi(seed, 20 + 5 * spec.difficulty + rnd.nextInt(4), true)
            MosaicKind.WAVES -> MosaicRegions.waves(seed)
            MosaicKind.MANDALA -> MosaicRegions.mandala(seed, 8 + 2 * rnd.nextInt(3), 3 + rnd.nextInt(2))
            MosaicKind.SPIRAL -> MosaicRegions.spiral(seed, 6 + spec.difficulty + rnd.nextInt(3), 4 + rnd.nextInt(2), 1 + rnd.nextInt(2))
            MosaicKind.ART -> error("handled earlier")
            MosaicKind.TEMPLATE -> {
                val t = MosaicTemplates.get(spec.template ?: error("template key"))
                val chars = t.rows.joinToString("").toSet().toList()
                val labels = IntArray(MosaicRegions.COLS * MosaicRegions.ROWS) { chars.indexOf(t.rows[it / MosaicRegions.COLS][it % MosaicRegions.COLS]) }
                val (r, par) = MosaicRegions.subdivide(labels, maxOf(p.perPiece, 70) + spec.variant * 12, seed)
                parent = IntArray(par.size) { t.palette.getValue(chars[par[it]]) }
                r
            }
        }
        val graph = MosaicBuilder.graph(RegionMap(MosaicRegions.COLS, MosaicRegions.ROWS, reg), MosaicRegions.W, MosaicRegions.H, seed, MIN_CELLS)
        val colors = colorize(graph, parent, spec.palette, seed)
        val comp = MosaicBuilder.compose(graph, MosaicRegions.W, MosaicRegions.H, colors)
        val missing = pickMissing(comp, p.k.first + rnd.nextInt(p.k.last - p.k.first + 1), p.rotStep, p.adjacent, rnd, spec.difficulty)
        check(missing != null) { "cannot pick missing pieces" }
        check(validate(comp).isEmpty()) { "invalid composition" }
        val rot = if (p.rotStep == 0) emptyMap() else missing.associateWith { (1 + rnd.nextInt(360 / p.rotStep - 1)) * p.rotStep }
        return MosaicPuzzle(spec.id, spec.id, spec.source, spec.difficulty, comp, missing, p.rotStep, rot, spec.template ?: spec.kind.name.lowercase(), seed)
    }

    private fun colorize(g: MosaicGraph, parentColor: IntArray?, paletteIdx: Int, seed: Int): IntArray {
        val adj = HashMap<Int, MutableSet<Int>>()
        val users = HashMap<Int, MutableList<Int>>()
        g.faces.forEachIndexed { i, refs -> for (r in refs) users.getOrPut(r.edge) { ArrayList() } += i }
        for (l in users.values) if (l.size == 2) { adj.getOrPut(l[0]) { HashSet() } += l[1]; adj.getOrPut(l[1]) { HashSet() } += l[0] }
        val out = IntArray(g.faces.size)
        val set = MosaicPalettes.SETS[paletteIdx % MosaicPalettes.SETS.size]
        val rnd = Random(seed xor 0x5f3)
        // repair may add labels beyond the parent table; inherit from an adjacent face
        val bases = IntArray(g.faces.size)
        for (i in g.faces.indices) bases[i] = parentColor?.getOrNull(i) ?: adj[i].orEmpty().firstOrNull { it < i }?.let { bases[it] } ?: 0
        fun baseOf(i: Int) = bases[i]
        for (i in g.faces.indices) {
            val around = adj[i].orEmpty().filter { it < i }.map { out[it] }.toSet()
            if (parentColor != null) {
                val base = baseOf(i)
                val shades = listOf(0.0, 0.12, -0.12, 0.22, -0.2)
                val used = adj[i].orEmpty().filter { it < i && baseOf(it) == base }.map { out[it] }.toSet()
                out[i] = shades.map { MosaicPalettes.shade(base, it) }.firstOrNull { it !in used } ?: base
            } else {
                val pref = rnd.nextInt(set.size)
                out[i] = (0 until set.size).map { set[(pref + it) % set.size] }.firstOrNull { it !in around } ?: set[pref]
            }
        }
        return out
    }

    private fun thinness(p: MosaicPiece): Double { val per = MGeo.perimeter(p.polygon); return 4 * PI * p.area / (per * per) }

    internal fun pickMissing(c: MosaicComposition, k: Int, rotStep: Int, adjacency: Double, rnd: Random, difficulty: Int, minShare: Double = MIN_AREA_SHARE, distinct: Double = DISTINCT_MIN): List<Int>? {
        val total = c.width * c.height
        val cand = c.pieces.filter { it.area in minShare * total..MAX_AREA_SHARE * total && thinness(it) >= 0.15 }.map { it.id }.toMutableList()
        cand.shuffle(rnd)
        val chosen = ArrayList<Int>()
        var area = 0.0
        while (chosen.size < k && cand.isNotEmpty()) {
            val near = if (chosen.isNotEmpty() && rnd.nextDouble() < adjacency) cand.filter { n -> chosen.any { n in c.neighbors[it].orEmpty() } } else emptyList()
            val pick = (near.ifEmpty { cand }).first()
            cand.remove(pick)
            val pc = c.pieces[pick]
            if (area + pc.area > maxMissingShare(difficulty) * total) continue
            if (chosen.all { MosaicRules.distinctness(c.pieces[it], pc, rotStep) > distinct }) { chosen += pick; area += pc.area }
        }
        return if (chosen.size == k) chosen.sorted() else null
    }

    /** Independent checks used by tests and tooling (not run while playing). Returns a list of problems, empty when the composition is sound. */
    fun validate(c: MosaicComposition): List<String> {
        val bad = ArrayList<String>()
        val sum = c.pieces.sumOf { it.area }
        if (kotlin.math.abs(sum - c.width * c.height) > 1e-6 * c.width * c.height) bad += "area sum $sum != ${c.width * c.height}"
        for ((e, users) in c.edgePieces) {
            val onBorder = c.edges[e].segs.let { s ->
                val a = s.first().p0; val b = s.last().p3
                s.size == 1 && ((a.x == b.x && s[0].c1.x == a.x && (a.x == 0.0 || a.x == c.width)) || (a.y == b.y && s[0].c1.y == a.y && (a.y == 0.0 || a.y == c.height)))
            }
            if (users.size != if (onBorder) 1 else 2) bad += "edge $e used by ${users.size}"
        }
        for (p in c.pieces) {
            if (p.outline.zipWithNext().any { (a, b) -> a.p3.dist(b.p0) > 1e-9 } || p.outline.last().p3.dist(p.outline.first().p0) > 1e-9) bad += "piece ${p.id} not closed"
            if (MGeo.signedArea(p.polygon) <= 0) bad += "piece ${p.id} has wrong orientation"
            if (thinness(p) < 0.04) bad += "piece ${p.id} too thin"
        }
        // no two chords of different edges may cross, which excludes self-intersections and overlaps
        class Chord(val a: MPt, val b: MPt, val edge: Int)
        val chords = ArrayList<Chord>()
        for (e in c.edges) { val pts = MGeo.flatten(e.segs) + e.end; for (i in 0 until pts.size - 1) chords += Chord(pts[i], pts[i + 1], e.id) }
        for (i in chords.indices) for (j in i + 1 until chords.size) {
            val x = chords[i]; val y = chords[j]
            if (maxOf(x.a.x, x.b.x) < minOf(y.a.x, y.b.x) || maxOf(y.a.x, y.b.x) < minOf(x.a.x, x.b.x)) continue
            if (maxOf(x.a.y, x.b.y) < minOf(y.a.y, y.b.y) || maxOf(y.a.y, y.b.y) < minOf(x.a.y, x.b.y)) continue
            if (MGeo.properCross(x.a, x.b, y.a, y.b)) { bad += "chords of edges ${x.edge}/${y.edge} cross"; break }
        }
        return bad
    }
}
