package com.akynex.logicmix.domain.visual.silhouette

import com.akynex.logicmix.domain.visual.mosaic.MCubic
import com.akynex.logicmix.domain.visual.mosaic.MGeo
import com.akynex.logicmix.domain.visual.mosaic.MPt
import com.akynex.logicmix.domain.visual.x.VxMechanic
import com.akynex.logicmix.domain.visual.x.VxPuzzle
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * One movable piece. [local] is its outline (cubic segments, board units) centred on [pivot] = the centroid, drawn in the assembled orientation:
 * the pose of the solution is therefore "translation only". Orientation [o] means: mirror if odd, then rotate by (o / 2) * rotStep degrees.
 */
class SilPiece(val id: String, val color: Int, val local: List<MCubic>) {
    val poly: List<MPt> by lazy { MGeo.flatten(local) }
    val area: Double by lazy { abs(MGeo.signedArea(poly)) }
    val perimeter: Double by lazy { MGeo.perimeter(poly) }
    val interior: List<MPt> by lazy { SilGeo.interior(poly) }

    /** Radius of the circle around the pivot that contains the piece in any orientation. */
    val radius: Double by lazy { poly.maxOf { it.dist(MPt(0.0, 0.0)) } }
}

/** Where the piece sits in the correct assembly; milli board units so the data is exact and compact. */
data class SilPose(val xm: Int, val ym: Int) {
    val x get() = xm / 1000.0
    val y get() = ym / 1000.0
}

/** Piece [piece] reproduces the solution outline of slot [slot] when turned to orientation [orient] and centred on that slot. */
class SilFit(val slot: Int, val orient: Int)

/**
 * A Silhouette Assembly task: language neutral, resolution independent, rebuilt from the compact text of [SilCodec]. Format versions only
 * ever grow; a saved state of another version is discarded and the task starts fresh (see [genVersion]).
 *
 * @property guide 0 = no inner guide lines, 1 = faint lines only on a few pieces, 2 = all inner lines faint, 3 = all inner lines clear.
 */
class SilPuzzle(
    override val id: String, val formatVersion: Int, override val difficulty: Int, val templateId: String,
    val width: Double, val height: Double, val outer: List<MCubic>, val pieces: List<SilPiece>, val solution: List<SilPose>,
    val rotStep: Int, val mirror: Boolean, val guide: Int, val palette: List<Int>,
) : VxPuzzle {
    // The mechanic code only names the id family of the shared kernel; Silhouette tasks are stored under their own "sil-" ids.
    override val mechanic get() = VxMechanic.TANGRAM
    override val genVersion get() = formatVersion

    val turns: Int get() = 360 / rotStep
    val orients: Int get() = turns * 2

    val outerPoly: List<MPt> by lazy { MGeo.flatten(outer) }
    val outerArea: Double by lazy { abs(MGeo.signedArea(outerPoly)) }
    val outerInterior: List<MPt> by lazy { SilGeo.interior(outerPoly) }

    fun legalOrient(o: Int) = o in 0 until orients && (mirror || o % 2 == 0)

    /** The outline of piece [i] in the solution, in board units. */
    fun solutionPoly(i: Int): List<MPt> = SilGeo.transform(pieces[i].poly, solution[i].x, solution[i].y, rotStep, 0)

    /** Precomputed target placements: for every piece the (slot, orientation) pairs that reproduce some solution outline. Lazy, built once. */
    val fits: List<List<SilFit>> by lazy {
        val slotPts = pieces.map { MGeo.resample(it.poly, 48) }
        pieces.indices.map { i ->
            val out = ArrayList<SilFit>()
            val pi = pieces[i]
            for (j in pieces.indices) {
                val pj = pieces[j]
                if (!SilGeo.nearlyEqual(pi.area, pj.area) || abs(pi.perimeter - pj.perimeter) > 0.01 * max(pi.perimeter, pj.perimeter)) continue
                for (o in 0 until orients) {
                    if (!legalOrient(o)) continue
                    if (i == j && o == 0) { out += SilFit(j, 0); continue }
                    val moved = SilGeo.transform(MGeo.resample(pi.poly, 48), 0.0, 0.0, rotStep, o)
                    if (MGeo.hausdorff(moved, slotPts[j]) <= SilGeo.TOL / 2) out += SilFit(j, o)
                }
            }
            out
        }
    }

    override val signature: String get() = SilCodec.encode(this)
}

/** Builds [SilPuzzle]s from an imported [SilSvg.Template]. */
object SilBuilder {
    const val FORMAT = 1

    fun fromTemplate(
        id: String, templateId: String, difficulty: Int, t: SilSvg.Template, rotStep: Int, mirror: Boolean, guide: Int,
    ): SilPuzzle {
        val palette = ArrayList<Int>()
        val pieces = ArrayList<SilPiece>()
        val sol = ArrayList<SilPose>()
        for ((k, p) in t.pieces.withIndex()) {
            val c = MGeo.centroid(MGeo.flatten(p.segs))
            val cm = MPt((c.x * 1000).roundToInt() / 1000.0, (c.y * 1000).roundToInt() / 1000.0)
            val color = p.fill ?: DEFAULT_PALETTE[k % DEFAULT_PALETTE.size]
            if (color !in palette) palette += color
            pieces += SilPiece(p.id, color, p.segs.map { it.translated(MPt(-cm.x, -cm.y)) })
            sol += SilPose((cm.x * 1000).roundToInt(), (cm.y * 1000).roundToInt())
        }
        return SilPuzzle(id, FORMAT, difficulty, templateId, t.width, t.height, t.outer, pieces, sol, rotStep, mirror, guide, palette)
    }

    val DEFAULT_PALETTE = listOf(0x3A86FF, 0xFF6B6B, 0xFFB703, 0x2EC4B6, 0x9B5DE5, 0xF15BB5, 0x80B918, 0xFB8500, 0x00B4D8, 0xE76F51, 0x6A994E, 0x8D99AE, 0xC77DFF, 0x4CC9F0)
}

/** Compact text format of a task; its path parts are valid SVG path data (absolute M/C/Z), so [SilSvg.parsePath] reads them back. */
object SilCodec {
    private fun hex(c: Int) = "%06X".format(c and 0xFFFFFF)
    private fun num(v: Double) = (Math.round(v * 1000.0) / 1000.0).toString().removeSuffix(".0")

    fun encode(p: SilPuzzle): String = buildString {
        append("SILC").append(p.formatVersion).append('\n')
        append("task=").append(p.id).append('\n')
        append("template=").append(p.templateId).append('\n')
        append("level=").append(p.difficulty).append('\n')
        append("size=").append(num(p.width)).append(' ').append(num(p.height)).append('\n')
        append("rot=").append(p.rotStep).append('\n')
        append("mirror=").append(if (p.mirror) 1 else 0).append('\n')
        append("guide=").append(p.guide).append('\n')
        append("palette=").append(p.palette.joinToString(" ") { hex(it) }).append('\n')
        append("outer=").append(SilSvg.encodePath(p.outer)).append('\n')
        for ((i, pc) in p.pieces.withIndex()) {
            append("piece=").append(pc.id).append(' ').append(p.palette.indexOf(pc.color)).append(' ').append(p.solution[i].xm).append(' ').append(p.solution[i].ym)
                .append(' ').append(SilSvg.encodePath(pc.local)).append('\n')
        }
    }

    /** Null for damaged or unsupported text. */
    fun decode(text: String): SilPuzzle? = runCatching {
        val lines = text.lines().filter { it.isNotBlank() }
        val head = lines[0]
        if (!head.startsWith("SILC") || head.removePrefix("SILC").toIntOrNull() != SilBuilder.FORMAT) return@runCatching null
        val kv = HashMap<String, String>()
        val pcs = ArrayList<String>()
        for (l in lines.drop(1)) {
            val k = l.substringBefore('='); val v = l.substringAfter('=')
            if (k == "piece") pcs += v else kv[k] = v
        }
        val size = kv.getValue("size").split(' ').map { it.toDouble() }
        val palette = kv.getValue("palette").split(' ').filter { it.isNotEmpty() }.map { it.toInt(16) }
        val pieces = ArrayList<SilPiece>(); val sol = ArrayList<SilPose>()
        for (s in pcs) {
            val f = s.split(' ', limit = 5)
            pieces += SilPiece(f[0], palette[f[1].toInt()], SilSvg.decodePath(f[4]))
            sol += SilPose(f[2].toInt(), f[3].toInt())
        }
        SilPuzzle(
            kv.getValue("task"), SilBuilder.FORMAT, kv.getValue("level").toInt(), kv.getValue("template"), size[0], size[1],
            SilSvg.decodePath(kv.getValue("outer")), pieces, sol, kv.getValue("rot").toInt(), kv.getValue("mirror") == "1", kv.getValue("guide").toInt(), palette,
        )
    }.getOrNull()
}
