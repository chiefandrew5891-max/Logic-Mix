package com.akynex.logicmix.domain.visual.mosaic

import com.akynex.logicmix.domain.hint.HintPolicy
import kotlin.math.abs
import kotlin.math.max

/** A boundary curve stored exactly once; the two pieces that touch it both reference this object. */
class MosaicEdge(val id: Int, val segs: List<MCubic>) {
    val start: MPt get() = segs.first().p0
    val end: MPt get() = segs.last().p3
}

/** An oriented use of an [MosaicEdge]: `forward = false` walks the same curve backwards (opposite direction, mirrored control points). */
class EdgeRef(val edge: Int, val forward: Boolean)

/** One glass piece: closed outline made of shared edges, plus everything needed to draw and match it. */
class MosaicPiece(val id: Int, val color: Int, val refs: List<EdgeRef>, edges: List<MosaicEdge>) {
    /** Outline in board coordinates, as consecutive cubics. */
    val outline: List<MCubic> = refs.flatMap { r ->
        val e = edges[r.edge].segs
        if (r.forward) e else e.asReversed().map { it.reversed() }
    }
    val polygon: List<MPt> = MGeo.flatten(outline)
    val area: Double = abs(MGeo.signedArea(polygon))
    val centroid: MPt = MGeo.centroid(polygon)

    /** Outline around its own centroid: this is the geometry cached by the renderer and transformed while dragging. */
    val local: List<MCubic> = outline.map { it.translated(MPt(-centroid.x, -centroid.y)) }
    val localPoly: List<MPt> = polygon.map { it - centroid }
    val sample: List<MPt> = MGeo.resample(localPoly, SAMPLES)
    val radius: Double = localPoly.maxOf { hypot(it) }
    val minX: Double = polygon.minOf { it.x }
    val maxX: Double = polygon.maxOf { it.x }
    val minY: Double = polygon.minOf { it.y }
    val maxY: Double = polygon.maxOf { it.y }

    private fun hypot(p: MPt) = kotlin.math.hypot(p.x, p.y)

    companion object { const val SAMPLES = 72 }
}

/** The finished picture: pieces tile the whole [width] x [height] board; every interior edge is shared by exactly two pieces. */
class MosaicComposition(val width: Double, val height: Double, val edges: List<MosaicEdge>, val pieces: List<MosaicPiece>) {
    /** For each edge: the one or two pieces using it. */
    val edgePieces: Map<Int, List<Int>> by lazy {
        val m = HashMap<Int, MutableList<Int>>()
        for (p in pieces) for (r in p.refs) m.getOrPut(r.edge) { ArrayList() } += p.id
        m
    }
    val neighbors: Map<Int, Set<Int>> by lazy {
        val m = HashMap<Int, MutableSet<Int>>()
        for (list in edgePieces.values) if (list.size == 2) {
            m.getOrPut(list[0]) { HashSet() } += list[1]
            m.getOrPut(list[1]) { HashSet() } += list[0]
        }
        m
    }
}

enum class MosaicSource { PROCEDURAL, VECTOR, IMAGE, ART }

/**
 * A playable task: [composition] with some pieces [missing]. Missing pieces start in the tray, rotated by a multiple of [rotStep]
 * (0 = rotation is not part of the task). A drop is accepted only when the piece outline really fits a free hole at its current rotation;
 * colour is never part of the check, which is why the generator guarantees that no two missing pieces are congruent.
 */
class MosaicPuzzle(
    val id: String,
    val title: String,
    val source: MosaicSource,
    val difficulty: Int,
    val composition: MosaicComposition,
    val missing: List<Int>,
    val rotStep: Int,
    val startRot: Map<Int, Int>,
    val templateKey: String,
    val seed: Int,
) {
    fun piece(id: Int) = composition.pieces[id]
    val snapRadius: Double get() = composition.width * 0.09
}

/** Session state: which holes are filled, current tray rotations, undo history and hints. Immutable; every action returns a new value. */
data class MosaicGame(
    val puzzle: MosaicPuzzle,
    val placed: Set<Int> = emptySet(),
    val rot: Map<Int, Int> = puzzle.startRot,
    val history: List<Pair<Set<Int>, Map<Int, Int>>> = emptyList(),
    val hintsUsed: Int = 0,
    val hintTarget: Int? = null,
    val hintLevel: Int = 0,
) {
    val solved: Boolean get() = placed.size == puzzle.missing.size
    val free: List<Int> get() = puzzle.missing.filter { it !in placed }

    fun rotationOf(id: Int) = rot[id] ?: 0

    /** Does [pieceId] turned by [deg] fill the hole of piece [slot]? Geometry only: outlines are compared with a fixed tolerance. */
    fun fits(pieceId: Int, deg: Int, slot: Int): Boolean = MosaicRules.matches(puzzle, pieceId, deg, slot)

    /** All holes this piece can legally fill at [deg] (more than one only for congruent holes, which the generator avoids). */
    fun slotFor(pieceId: Int, deg: Int, at: MPt): Int? {
        val r = puzzle.snapRadius
        return free.filter { puzzle.piece(it).centroid.dist(at) <= r && fits(pieceId, deg, it) }.minByOrNull { puzzle.piece(it).centroid.dist(at) }
    }

    /** Drops [pieceId] with its centre at [at] (board units). Null = rejected, the piece goes back to the tray. */
    fun place(pieceId: Int, at: MPt): MosaicGame? {
        if (solved || pieceId in placed || pieceId !in puzzle.missing) return null
        slotFor(pieceId, rotationOf(pieceId), at) ?: return null
        val cleared = hintTarget == pieceId
        return copy(
            placed = placed + pieceId, history = history + listOf(placed to rot),
            hintTarget = if (cleared) null else hintTarget, hintLevel = if (cleared) 0 else hintLevel,
        )
    }

    fun rotate(pieceId: Int, dir: Int): MosaicGame? {
        if (puzzle.rotStep == 0 || pieceId in placed || solved) return null
        val next = ((rotationOf(pieceId) + dir * puzzle.rotStep) % 360 + 360) % 360
        return copy(rot = rot + (pieceId to next))
    }

    fun undo(): MosaicGame? {
        if (solved || history.isEmpty()) return null
        val (p, r) = history.last()
        return copy(placed = p, rot = r, history = history.dropLast(1), hintTarget = null, hintLevel = 0)
    }

    fun reset(): MosaicGame? =
        if (solved || (placed.isEmpty() && rot == puzzle.startRot)) null
        else copy(placed = emptySet(), rot = puzzle.startRot, history = history + listOf(placed to rot), hintTarget = null, hintLevel = 0)

    /**
     * Three escalating hints, never an automatic placement: 1 = highlight the hole to study, 2 = also highlight the matching piece,
     * 3 = turn that piece to its correct orientation and show its outline in the hole.
     */
    fun hint(): MosaicGame? {
        if (solved || hintsUsed >= HintPolicy.DEFAULT_MAX) return null
        val target = hintTarget ?: free.minOrNull() ?: return null
        val level = (if (hintTarget == null) 0 else hintLevel) + 1
        if (level > 3) return null
        val turned = if (level == 3) rot + (target to 0) else rot
        return copy(hintsUsed = hintsUsed + 1, hintTarget = target, hintLevel = level, rot = turned)
    }

    fun encode(): String =
        "h$hintsUsed|" + placed.sorted().joinToString(",") + "|" + rot.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }

    companion object {
        fun restore(puzzle: MosaicPuzzle, raw: String?): MosaicGame {
            val fresh = MosaicGame(puzzle)
            if (raw.isNullOrBlank()) return fresh
            return runCatching {
                val (h, p, r) = raw.split("|").also { require(it.size == 3) }
                val placed = p.split(",").filter { it.isNotEmpty() }.map { it.toInt() }.toSet()
                require(placed.all { it in puzzle.missing })
                val rots = r.split(",").filter { it.isNotEmpty() }.associate { s -> s.substringBefore(':').toInt() to s.substringAfter(':').toInt() }
                fresh.copy(placed = placed, rot = puzzle.startRot + rots, hintsUsed = h.removePrefix("h").toInt().coerceIn(0, HintPolicy.DEFAULT_MAX))
            }.getOrDefault(fresh)
        }
    }
}

object MosaicRules {
    const val MATCH_TOLERANCE = 0.9

    /** Compares the turned piece outline with the hole outline, both around their centroids. */
    fun matches(puzzle: MosaicPuzzle, pieceId: Int, deg: Int, slot: Int): Boolean {
        val a = puzzle.piece(pieceId); val b = puzzle.piece(slot)
        if (abs(a.area - b.area) > 0.08 * max(a.area, b.area)) return false
        return MGeo.hausdorff(a.sample.map { it.rotated(deg) }, b.sample) <= MATCH_TOLERANCE
    }

    /** Smallest distance between two pieces over all allowed rotations; large means they cannot be confused. */
    fun distinctness(a: MosaicPiece, b: MosaicPiece, rotStep: Int): Double {
        var best = Double.MAX_VALUE
        val steps = if (rotStep == 0) listOf(0) else (0 until 360 step rotStep).toList()
        for (d in steps) best = minOf(best, MGeo.hausdorff(a.sample.map { it.rotated(d) }, b.sample))
        return best
    }
}
