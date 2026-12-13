package com.akynex.logicmix.domain.visual.mosaic

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Lattice-level generators: each returns a cell -> region label array. All are deterministic for a given seed. */
object MosaicRegions {
    const val COLS = 48
    const val ROWS = 36
    const val W = 120.0
    const val H = 90.0

    private fun cx(c: Int) = ((c % COLS) + 0.5) * W / COLS
    private fun cy(c: Int) = ((c / COLS) + 0.5) * H / ROWS

    /** Voronoi regions; with [weighted] the borders become circular arcs (multiplicatively weighted Voronoi). */
    fun voronoi(seed: Int, n: Int, weighted: Boolean): IntArray {
        val rnd = Random(seed)
        val sx = ArrayList<Double>(); val sy = ArrayList<Double>(); val sw = ArrayList<Double>()
        var minD = 18.0
        var tries = 0
        while (sx.size < n && tries++ < 4000) {
            val x = rnd.nextDouble() * W; val y = rnd.nextDouble() * H
            if (sx.indices.all { hypot(sx[it] - x, sy[it] - y) >= minD }) { sx += x; sy += y; sw += if (weighted) 0.6 + rnd.nextDouble() * 1.1 else 1.0 }
            if (tries % 400 == 0) minD *= 0.9
        }
        var out = IntArray(COLS * ROWS)
        repeat(3) {
            for (c in out.indices) {
                var best = 0; var bd = Double.MAX_VALUE
                for (i in sx.indices) { val d = hypot(cx(c) - sx[i], cy(c) - sy[i]) / sw[i]; if (d < bd) { bd = d; best = i } }
                out[c] = best
            }
            for (i in sx.indices) { // Lloyd relaxation keeps pieces evenly sized
                val cells = out.indices.filter { out[it] == i }
                if (cells.isNotEmpty()) { sx[i] = cells.sumOf { cx(it) } / cells.size; sy[i] = cells.sumOf { cy(it) } / cells.size }
            }
        }
        return out
    }

    /** Horizontal wave bands cut into slanted columns: water, dunes, ribbons. */
    fun waves(seed: Int): IntArray {
        val rnd = Random(seed)
        val bands = 5 + rnd.nextInt(2); val bh = H / bands
        val amp = bh * (0.55 + rnd.nextDouble() * 0.3); val freq = 1.2 + rnd.nextDouble() * 0.8; val phase = rnd.nextDouble() * 6.28
        val shear = (rnd.nextDouble() - 0.5) * 0.8
        val colW = DoubleArray(bands) { W / (3.0 + rnd.nextInt(3)) }
        val off = DoubleArray(bands) { rnd.nextDouble() * W }
        return IntArray(COLS * ROWS) { c ->
            val x = cx(c); val y = cy(c)
            val warped = y + amp * sin(2 * PI * (x / W * freq) + phase + y / H * 2.0)
            val b = floor(warped / bh).toInt().coerceIn(0, bands - 1)
            val col = floor((x + shear * y + off[b]) / colW[b]).toInt()
            b * 64 + col + 8
        }
    }

    private fun polar(c: Int): Pair<Double, Double> {
        val rx = (cx(c) - W / 2) / (W / 2); val ry = (cy(c) - H / 2) / (H / 2)
        return hypot(rx, ry) to atan2(ry, rx) + PI
    }

    /** Concentric petal rings: brick-offset sectors with wavy ring borders give flower and mandala compositions. */
    fun mandala(seed: Int, sectors: Int, rings: Int): IntArray {
        val rnd = Random(seed); val wob = 0.04 + rnd.nextDouble() * 0.05
        return IntArray(COLS * ROWS) { c ->
            val (r, a) = polar(c)
            val ring = floor((r + wob * sin(sectors * a)) * rings / 1.5).toInt().coerceAtLeast(0)
            if (ring == 0) 0 else ring * 64 + (floor(a / (2 * PI) * sectors + 0.5 * (ring % 2)).toInt().mod(sectors))
        }
    }

    /** Logarithmic-style spiral arms crossed by radial cuts. */
    fun spiral(seed: Int, sectors: Int, rings: Int, twist: Int): IntArray {
        val rnd = Random(seed); val shift = rnd.nextInt(sectors)
        return IntArray(COLS * ROWS) { c ->
            val (r, a) = polar(c)
            val u = floor(r * rings / 1.5 + a / (2 * PI) * twist).toInt().coerceAtLeast(0)
            val s = (floor(a / (2 * PI) * sectors).toInt() + shift).mod(sectors)
            if (r < 0.12) 0 else (u + 1) * 64 + s
        }
    }

    /**
     * Splits every connected area of a label map into several pieces (about [cellsPerPiece] cells each), so one artistic motif
     * can become many glass pieces. Returns the new map and the original label of every new region.
     */
    fun subdivide(labels: IntArray, cellsPerPiece: Int, seed: Int): Pair<IntArray, IntArray> {
        val rnd = Random(seed)
        val out = IntArray(labels.size) { -1 }
        val parent = ArrayList<Int>()
        val seen = BooleanArray(labels.size)
        for (s in labels.indices) {
            if (seen[s]) continue
            val comp = ArrayList<Int>(); val q = ArrayDeque<Int>(); q += s; seen[s] = true
            while (q.isNotEmpty()) {
                val c = q.removeFirst(); comp += c
                for (n in neighbours(c)) if (!seen[n] && labels[n] == labels[s]) { seen[n] = true; q += n }
            }
            val k = ((comp.size + cellsPerPiece / 2) / cellsPerPiece).coerceAtLeast(1)
            val seeds = ArrayList<Int>(); seeds += comp[rnd.nextInt(comp.size)]
            while (seeds.size < k) {
                seeds += comp.maxByOrNull { c -> seeds.minOf { sd -> hypot(cx(c) - cx(sd), cy(c) - cy(sd)) } + rnd.nextDouble() * 2.5 }!!
            }
            val base = parent.size
            repeat(k) { parent += labels[s] }
            val bfs = ArrayDeque<Int>()
            seeds.forEachIndexed { i, sd -> out[sd] = base + i; bfs += sd }
            while (bfs.isNotEmpty()) {
                val c = bfs.removeFirst()
                for (n in neighbours(c)) if (out[n] == -1 && labels[n] == labels[s]) { out[n] = out[c]; bfs += n }
            }
        }
        return out to parent.toIntArray()
    }

    private fun neighbours(c: Int): List<Int> {
        val x = c % COLS; val y = c / COLS
        val l = ArrayList<Int>(4)
        if (x > 0) l += c - 1; if (x < COLS - 1) l += c + 1; if (y > 0) l += c - COLS; if (y < ROWS - 1) l += c + COLS
        return l
    }
}
