package com.akynex.logicmix.domain.visual.seq

import java.util.Random

/** One layer of a composition: which shapes it may use and how many, and where it sits. A layer with [r] = 0 is centred (n = 1) or a sector disc. */
class LayerTemplate(val motifs: List<Motif>, val ns: List<Int>, val r: Int, val base: Int, val colors: List<Int>)

/**
 * A composition: a named stack of layers (outer first). The same composition hosts many different rule sets and the same rule sets run on
 * many compositions; picking motifs and counts per seed gives further variety without any extra graphics.
 */
class SeqTemplate(val key: String, val layers: List<LayerTemplate>) {
    fun instantiate(rnd: Random, nOverride: Map<Int, Int> = emptyMap()): SeqState {
        val ls = layers.mapIndexed { i, lt ->
            val motif = lt.motifs[rnd.nextInt(lt.motifs.size)]
            val n = nOverride[i] ?: lt.ns[rnd.nextInt(lt.ns.size)]
            val hue = lt.colors
            SeqLayer(motif, n, lt.r, fit(motif, n, lt), pattern(n, hue, rnd), form = if (motif == Motif.SECTOR) 0 else rnd.nextInt(2))
        }
        return SeqState(ls)
    }

    /** Figure size that keeps ring neighbours from swallowing each other. */
    private fun fit(m: Motif, n: Int, lt: LayerTemplate): Int {
        if (lt.r == 0) return lt.base
        val chord = (2 * Math.PI * lt.r / n * 0.92).toInt()
        return Math.min(lt.base, chord)
    }

    /** Colour layout of one layer: one accent, alternation, triples or halves; always asymmetric enough for turning to show. */
    private fun pattern(n: Int, c: List<Int>, rnd: Random): List<Int> {
        if (n == 1) return listOf(c[0])
        val a = c[0]; val b = c[1 % c.size]; val d = c[2 % c.size]
        val kind = rnd.nextInt(4)
        val acc = rnd.nextInt(n)
        return List(n) { i ->
            when {
                kind == 0 -> if (i == acc) b else a
                kind == 1 -> if (i % 2 == 0) a else b
                kind == 2 && n % 3 == 0 -> when (i % 3) { 0 -> a; 1 -> b; else -> d }
                kind == 3 && n >= 4 -> if (i < n / 2) a else b
                else -> if (i == acc) b else a
            }
        }
    }
}

object SeqTemplates {
    private fun lt(m: List<Motif>, ns: List<Int>, r: Int, base: Int, c: List<Int>) = LayerTemplate(m, ns, r, base, c)
    private val M = Motif.entries

    val all: List<SeqTemplate> = listOf(
        SeqTemplate("bloom", listOf(
            lt(listOf(Motif.PETAL, Motif.TEARDROP, Motif.LEAF), listOf(6, 8, 10), 640, 520, listOf(0, 1, 3)),
            lt(listOf(Motif.DIAMOND, Motif.CIRCLE, Motif.TEARDROP), listOf(6, 8), 340, 300, listOf(2, 4, 5)),
            lt(listOf(Motif.STAR, Motif.CLOVER, Motif.HEART), listOf(1), 0, 260, listOf(1, 0)))),
        SeqTemplate("orbit", listOf(
            lt(listOf(Motif.CIRCLE), listOf(8, 10, 12), 780, 170, listOf(2, 4, 0)),
            lt(listOf(Motif.CRESCENT, Motif.ARROW, Motif.PETAL), listOf(5, 6, 8), 520, 340, listOf(3, 1, 5)),
            lt(listOf(Motif.DIAMOND, Motif.FLAG, Motif.BLADE), listOf(1), 0, 280, listOf(0, 2)))),
        SeqTemplate("prism", listOf(
            lt(listOf(Motif.TRIANGLE, Motif.TRAPEZOID, Motif.DIAMOND), listOf(5, 6, 8), 660, 440, listOf(4, 0, 2)),
            lt(listOf(Motif.SQUARE, Motif.CIRCLE, Motif.TRIANGLE), listOf(5, 6, 8), 360, 300, listOf(1, 3, 5)),
            lt(listOf(Motif.COMMA, Motif.ARROW, Motif.STAR), listOf(1), 0, 250, listOf(2, 1)))),
        SeqTemplate("pinwheel", listOf(
            lt(listOf(Motif.BLADE, Motif.COMMA, Motif.FLAG), listOf(3, 4, 5, 6), 520, 560, listOf(1, 4, 3)),
            lt(listOf(Motif.CRESCENT, Motif.TEARDROP, Motif.LEAF), listOf(3, 4, 5, 6), 250, 330, listOf(0, 5, 2)))),
        SeqTemplate("sectors", listOf(
            lt(listOf(Motif.SECTOR), listOf(4, 5, 6, 8), 0, 900, listOf(3, 5, 1)),
            lt(listOf(Motif.CIRCLE, Motif.DIAMOND, Motif.TEARDROP, Motif.STAR), listOf(4, 5, 6, 8), 520, 230, listOf(0, 4, 2)),
            lt(listOf(Motif.STAR, Motif.CLOVER, Motif.HEART), listOf(1), 0, 250, listOf(1, 0)))),
        SeqTemplate("solo", listOf(
            lt(listOf(Motif.COMMA, Motif.BLADE, Motif.FLAG, Motif.ARROW, Motif.HEART, Motif.CRESCENT), listOf(1), 0, 700, listOf(4, 1)),
            lt(listOf(Motif.CIRCLE, Motif.DIAMOND), listOf(4, 6, 8), 800, 150, listOf(0, 2, 3)))),
        SeqTemplate("starburst", listOf(
            lt(listOf(Motif.STAR), listOf(6, 8, 10), 660, 360, listOf(1, 3, 0)),
            lt(listOf(Motif.TEARDROP, Motif.PETAL, Motif.LEAF), listOf(6, 8, 10), 380, 360, listOf(4, 2, 5)),
            lt(listOf(Motif.CIRCLE, Motif.SQUARE, Motif.DIAMOND), listOf(1), 0, 210, listOf(0, 3)))),
        SeqTemplate("garden", listOf(
            lt(listOf(Motif.HEART, Motif.CLOVER, Motif.LEAF), listOf(4, 6, 8), 600, 470, listOf(0, 2, 4)),
            lt(listOf(Motif.SQUARE, Motif.TRAPEZOID, Motif.CIRCLE), listOf(4, 6, 8), 310, 300, listOf(3, 1, 5)),
            lt(listOf(Motif.PETAL, Motif.CRESCENT, Motif.ARROW), listOf(1), 0, 240, listOf(5, 2)))),
        SeqTemplate("gear", listOf(
            lt(listOf(Motif.SQUARE, Motif.TRAPEZOID, Motif.TRIANGLE), listOf(8, 10, 12), 740, 250, listOf(5, 2, 1)),
            lt(listOf(Motif.SECTOR), listOf(6, 8), 0, 600, listOf(0, 3, 4)),
            lt(listOf(Motif.STAR, Motif.DIAMOND, Motif.CLOVER), listOf(1), 0, 230, listOf(1, 5)))),
        SeqTemplate("wreath", listOf(
            lt(listOf(Motif.LEAF, Motif.PETAL, Motif.TEARDROP), listOf(8, 10, 12), 680, 360, listOf(2, 4, 1)),
            lt(listOf(Motif.CIRCLE, Motif.PETAL, Motif.DIAMOND), listOf(6, 8), 380, 270, listOf(0, 3, 5)),
            lt(listOf(Motif.HEART, Motif.COMMA, Motif.STAR, Motif.FLAG), listOf(1), 0, 260, listOf(3, 1)))),
    )

    fun byKey(k: String): SeqTemplate = all.first { it.key == k }
    val motifCount: Int get() = M.size
}
