package com.akynex.logicmix.domain.visual.x

import com.akynex.logicmix.domain.visual.place.Cell
import kotlin.random.Random

/** Exact outlines of unit-square cell sets, shared by Shape Key and Perfect Fit (UI data and validation). */
object CellGeo {
    fun square(c: Cell) = Geo.poly(c.x, c.y, c.x + 1, c.y, c.x + 1, c.y + 1, c.x, c.y + 1)

    /** Outline of the cell set, or null when it has holes, pinch points or several components. */
    fun outline(cells: Collection<Cell>): Poly? {
        if (cells.isEmpty()) return null
        val loops = Geo.boundary(cells.map { square(it) })
        val loop = loops.singleOrNull() ?: return null
        if (loop.toSet().size != loop.size || Geo.area2(loop).sign() <= 0) return null
        return Poly(loop)
    }

    fun connected(cells: Set<Cell>): Boolean {
        if (cells.isEmpty()) return false
        val seen = HashSet<Cell>(); val q = ArrayDeque<Cell>()
        q += cells.first(); seen += cells.first()
        while (q.isNotEmpty()) {
            val c = q.removeFirst()
            for (n in listOf(Cell(c.x + 1, c.y), Cell(c.x - 1, c.y), Cell(c.x, c.y + 1), Cell(c.x, c.y - 1))) if (n in cells && seen.add(n)) q += n
        }
        return seen.size == cells.size
    }

    fun rotateTurns(cells: Collection<Cell>, turns: Int): List<Cell> {
        var out = cells.toList()
        repeat(((turns % 4) + 4) % 4) { out = out.map { Cell(-it.y, it.x) } }
        return out
    }
}

data class Ins(val key: Int, val hole: Int, val rot: Int, val flip: Boolean)

/**
 * Shape Key: every hole must receive a key whose exact outline, turned by quarter turns (and mirrored only when [mirrorAllowed]),
 * equals the hole. Symmetric outlines therefore fit in all equivalent orientations; mirror images fit only when the rules say so.
 * [reference] is one valid assignment (self checks only); any assignment of fitting keys wins.
 */
class ShapeKeyPuzzle(
    override val id: String, override val difficulty: Int, override val genVersion: Int,
    val keys: List<Poly>, val holes: List<Poly>, val mirrorAllowed: Boolean, val reference: List<Ins>,
) : VxPuzzle {
    override val mechanic get() = VxMechanic.SHAPE_KEY
    private val origin = Pt(Q2.ZERO, Q2.ZERO)
    val holeKeys: List<String> by lazy(LazyThreadSafetyMode.NONE) { holes.map { Geo.key(it) } }

    /** Precomputed immutable data: canonical outline of every key in each allowed orientation (index = flip * 4 + rot). */
    private val orient: List<List<String>> by lazy(LazyThreadSafetyMode.NONE) {
        keys.map { k -> (0 until 8).map { o -> if (o >= 4 && !mirrorAllowed) "" else Geo.key(Geo.place(k, (o % 4) * 2, o >= 4, origin)) } }
    }

    fun fits(key: Int, hole: Int, rot: Int, flip: Boolean) = orient[key][(if (flip) 4 else 0) + rot] == holeKeys[hole]

    /** First (rot, flip) that makes [key] fit [hole], trying plain rotations before mirrored ones; null when it never fits. */
    fun orientationFor(key: Int, hole: Int): Pair<Int, Boolean>? {
        for (o in 0 until 8) if (orient[key][o].isNotEmpty() && orient[key][o] == holeKeys[hole]) return (o % 4) to (o >= 4)
        return null
    }

    /** Whether the key matches the hole when mirrored although mirrors are not allowed (the classic distractor). */
    fun matchesOnlyMirrored(key: Int, hole: Int): Boolean =
        !mirrorAllowed && (0 until 4).any { Geo.key(Geo.place(keys[key], it * 2, true, origin)) == holeKeys[hole] }

    /** UI data: rotation centre (exact bounding-box centre) of a key or hole outline. */
    fun center(poly: Poly): Pt { val (lo, hi) = Geo.bounds(poly); return Pt((lo.x + hi.x) * Q2.HALF, (lo.y + hi.y) * Q2.HALF) }

    override val signature get() = "skey|$difficulty|$mirrorAllowed|" + keys.joinToString("/") { Geo.key(it) } + "|" + holes.joinToString("/") { Geo.key(it) } +
        "|" + reference.joinToString(";") { "${it.key}.${it.hole}.${it.rot}.${if (it.flip) 1 else 0}" }
}

sealed interface SkAct {
    data class Insert(val key: Int, val hole: Int, val rot: Int, val flip: Boolean) : SkAct
    data class Remove(val key: Int) : SkAct
}

data class SkState(val inserted: Map<Int, Ins> = emptyMap())

enum class SkFit { OK, BAD_INDEX, KEY_USED, HOLE_FILLED, MIRROR_NOT_ALLOWED, NEEDS_TURN, MIRROR_IMAGE, WRONG_SHAPE }

object ShapeKeyRules : VxRules<ShapeKeyPuzzle, SkState, SkAct> {
    override fun initial(p: ShapeKeyPuzzle) = SkState()

    /** Why an insertion is refused (drives the "explain the mistake" message of the UI). */
    fun diagnose(p: ShapeKeyPuzzle, s: SkState, key: Int, hole: Int, rot: Int, flip: Boolean): SkFit = when {
        key !in p.keys.indices || hole !in p.holes.indices || rot !in 0..3 -> SkFit.BAD_INDEX
        key in s.inserted -> SkFit.KEY_USED
        s.inserted.values.any { it.hole == hole } -> SkFit.HOLE_FILLED
        flip && !p.mirrorAllowed -> SkFit.MIRROR_NOT_ALLOWED
        p.fits(key, hole, rot, flip) -> SkFit.OK
        (0 until 4).any { p.fits(key, hole, it, flip) } -> SkFit.NEEDS_TURN
        p.matchesOnlyMirrored(key, hole) -> SkFit.MIRROR_IMAGE
        else -> SkFit.WRONG_SHAPE
    }

    override fun apply(p: ShapeKeyPuzzle, s: SkState, a: SkAct): SkState? = when (a) {
        is SkAct.Remove -> if (a.key in s.inserted) SkState(s.inserted - a.key) else null
        is SkAct.Insert -> if (diagnose(p, s, a.key, a.hole, a.rot, a.flip) == SkFit.OK) SkState(s.inserted + (a.key to Ins(a.key, a.hole, a.rot, a.flip))) else null
    }

    override fun isSolved(p: ShapeKeyPuzzle, s: SkState) = p.holes.indices.all { h -> s.inserted.values.any { it.hole == h } }

    /** Free hole with the fewest fitting free keys (ties: lowest index), and its candidate keys. */
    private fun focus(p: ShapeKeyPuzzle, s: SkState): Pair<Int, List<Int>>? {
        val taken = s.inserted.values.map { it.hole }.toSet()
        return p.holes.indices.filter { it !in taken }
            .map { h -> h to p.keys.indices.filter { k -> k !in s.inserted && p.orientationFor(k, h) != null } }
            .filter { it.second.isNotEmpty() }
            .minWithOrNull(compareBy({ it.second.size }, { it.first }))
    }

    /** 1: the hole to look at (items = hole); 2: a key that fits it (hole, key); 3: its turn (key, hole; params = quarter turns, mirrored 0/1). */
    override fun hint(p: ShapeKeyPuzzle, s: SkState, level: Int): VxHint? {
        val (h, cands) = focus(p, s) ?: return null
        val k = cands.first()
        return when (level) {
            1 -> VxHint(1, "skey.hint.hole", listOf(h))
            2 -> VxHint(2, "skey.hint.key", listOf(h, k))
            else -> p.orientationFor(k, h)!!.let { (r, f) -> if (r == 0 && !f) null else VxHint(3, "skey.hint.turn", listOf(k, h), listOf(r, if (f) 1 else 0)) }
        }
    }

    override fun encode(p: ShapeKeyPuzzle, s: SkState) = s.inserted.toSortedMap().values.joinToString(";") { "${it.key}:${it.hole},${it.rot},${if (it.flip) 1 else 0}" }

    override fun decode(p: ShapeKeyPuzzle, raw: String): SkState? {
        var st = SkState()
        if (raw.isNotEmpty()) for (e in raw.split(';')) {
            val f = e.split(':')
            val g = f.getOrNull(1)?.split(',') ?: return null
            if (f.size != 2 || g.size != 3 || g[2] !in listOf("0", "1")) return null
            val key = f[0].toIntOrNull() ?: return null; val hole = g[0].toIntOrNull() ?: return null; val rot = g[1].toIntOrNull() ?: return null
            st = apply(p, st, SkAct.Insert(key, hole, rot, g[2] == "1")) ?: return null
        }
        return st
    }

    override fun solution(p: ShapeKeyPuzzle): List<SkAct> = p.reference.map { SkAct.Insert(it.key, it.hole, it.rot, it.flip) }
}

object ShapeKeyMechanic : VxMechanicDef<ShapeKeyPuzzle, SkState, SkAct>(VxMechanic.SHAPE_KEY, ShapeKeyRules) {
    private val STEPS = listOf(0, 2, 4, 6)

    private fun chiral(p: Poly) = Geo.orientations(p, STEPS, false).size == 4 && !Geo.congruent(p, Geo.mirror(p), STEPS, false)

    override fun problems(p: ShapeKeyPuzzle): List<String> {
        val out = mutableListOf<String>()
        if (p.keys.size < p.holes.size || p.holes.isEmpty()) return listOf("keys fewer than holes")
        if ((p.keys + p.holes).any { it.area.sign() <= 0 || Geo.clean(it.pts).size < 3 }) return listOf("degenerate outline")
        // Pairwise distinct keys and holes under the rules of the puzzle (no hidden duplicates under another id of a shape).
        for (i in p.keys.indices) for (j in i + 1 until p.keys.size) if (Geo.congruent(p.keys[i], p.keys[j], STEPS, p.mirrorAllowed)) out += "keys $i and $j are equivalent"
        for (i in p.holes.indices) for (j in i + 1 until p.holes.size) if (Geo.congruent(p.holes[i], p.holes[j], STEPS, p.mirrorAllowed)) out += "holes $i and $j are equivalent"
        val fitting = p.holes.indices.map { h -> p.keys.indices.filter { p.orientationFor(it, h) != null } }
        if (fitting.any { it.size != 1 }) out += "a hole does not have exactly one fitting key"
        val used = p.reference.map { it.key }.toSet()
        if (p.reference.map { it.hole }.toSet() != p.holes.indices.toSet() || used.size != p.holes.size) out += "reference is not a perfect assignment"
        for (r in p.reference) if (!p.fits(r.key, r.hole, r.rot, r.flip)) out += "reference insertion does not fit"
        for (k in p.keys.indices) if (k !in used && p.holes.indices.any { p.orientationFor(k, it) != null }) out += "a decoy key fits a hole"
        val needsTurn = p.reference.any { it.rot != 0 || it.flip }
        when (p.difficulty) {
            1 -> if (needsTurn || p.holes.size != 1) out += "D1 must need no turn"
            2 -> if (!needsTurn || p.holes.size != 1) out += "D2 must need a turn"
            3 -> if (!needsTurn || p.keys.count { it.area == p.holes[0].area } < 3) out += "D3 needs similar keys and a turn"
            4 -> {
                val trap = p.holes.indices.any { h -> p.keys.indices.any { k -> p.matchesOnlyMirrored(k, h) } }
                val flipNeeded = p.mirrorAllowed && p.reference.any { it.flip }
                if (p.holes.size != 2 || !(trap || flipNeeded)) out += "D4 needs a mirror decoy or a required reflection"
            }
            5 -> if (p.holes.size != 3 || p.keys.size < 6 || !p.holes.any { chiral(it) } || p.holes.none { h -> p.holes.any { o -> o !== h && Geo.congruent(h, o, STEPS, true) } }) out += "D5 needs three holes with a mirror pair"
        }
        return out
    }

    private fun grow(rnd: Random, n: Int, box: Int): Set<Cell> {
        val cells = linkedSetOf(Cell(rnd.nextInt(box), rnd.nextInt(box)))
        var guard = 0
        while (cells.size < n && guard++ < 200) {
            val c = cells.elementAt(rnd.nextInt(cells.size))
            val nb = listOf(Cell(c.x + 1, c.y), Cell(c.x - 1, c.y), Cell(c.x, c.y + 1), Cell(c.x, c.y - 1)).filter { it.x in 0 until box && it.y in 0 until box && it !in cells }
            if (nb.isNotEmpty()) cells += nb[rnd.nextInt(nb.size)]
        }
        return cells
    }

    private fun shape(rnd: Random, n: Int): Pair<Set<Cell>, Poly>? {
        val cells = grow(rnd, n, 4)
        if (cells.size != n) return null
        return CellGeo.outline(cells)?.let { cells to it }
    }

    /** Same number of cells, one cell moved: looks alike but is a different outline. */
    private fun nearMiss(rnd: Random, cells: Set<Cell>): Set<Cell>? {
        val spots = cells.toList().shuffled(rnd)
        for (rem in spots) {
            val rest = cells - rem
            if (!CellGeo.connected(rest)) continue
            val adds = rest.flatMap { c -> listOf(Cell(c.x + 1, c.y), Cell(c.x - 1, c.y), Cell(c.x, c.y + 1), Cell(c.x, c.y - 1)) }.distinct().filter { it !in cells && it.x in 0..4 && it.y in 0..4 }.shuffled(rnd)
            for (add in adds) { val s = rest + add; if (CellGeo.outline(s) != null) return s }
        }
        return null
    }

    private fun mirrored(cells: Set<Cell>) = cells.map { Cell(-it.x, it.y) }.toSet()

    override fun generateOnce(d: Int, rnd: Random, id: String, genVersion: Int): GenOut<ShapeKeyPuzzle> {
        val mirrorOk = d == 4 && (VxMechanic.parseId(id)?.second ?: 0) % 3 == 0 // the third D4 task explicitly allows reflection
        fun origin() = Pt(Q2.ZERO, Q2.ZERO)
        fun display(cells: Collection<Cell>, flip: Boolean): Poly? {
            val base = CellGeo.outline(cells) ?: return null
            val turned = Geo.place(base, if (d == 1) 0 else rnd.nextInt(4) * 2, flip, origin())
            return Poly(Geo.normalized(turned))
        }
        val holeCells = mutableListOf<Set<Cell>>()
        val keyCells = mutableListOf<Pair<Set<Cell>, Boolean>>() // cells, mirrored
        val nHoles = when (d) { 4 -> 2; 5 -> 3; else -> 1 }
        val size = when (d) { 1 -> 5; 2 -> 5; 3 -> 6; 4 -> 5; else -> 5 }
        when {
            d == 5 -> {
                val x = shape(rnd, size) ?: return GenOut.reject("shape")
                val y = shape(rnd, size + 1) ?: return GenOut.reject("shape")
                holeCells += x.first; holeCells += mirrored(x.first); holeCells += y.first
                keyCells += listOf(x.first to false, mirrored(x.first) to false, y.first to false)
                for (base in listOf(x.first, y.first)) keyCells += (nearMiss(rnd, base) ?: return GenOut.reject("no near miss")) to false
                keyCells += (nearMiss(rnd, mirrored(x.first)) ?: return GenOut.reject("no near miss")) to false
            }
            d == 4 -> {
                val x = shape(rnd, size) ?: return GenOut.reject("shape")
                val y = shape(rnd, size + 1) ?: return GenOut.reject("shape")
                holeCells += x.first; holeCells += y.first
                if (mirrorOk) {
                    keyCells += mirrored(x.first) to true; keyCells += y.first to false
                    keyCells += (nearMiss(rnd, x.first) ?: return GenOut.reject("no near miss")) to false
                    keyCells += (nearMiss(rnd, y.first) ?: return GenOut.reject("no near miss")) to false
                } else {
                    keyCells += x.first to false; keyCells += y.first to false
                    keyCells += mirrored(x.first) to false // the mirror decoy
                    keyCells += (nearMiss(rnd, y.first) ?: return GenOut.reject("no near miss")) to false
                    keyCells += (nearMiss(rnd, x.first) ?: return GenOut.reject("no near miss")) to false
                }
            }
            else -> {
                val x = shape(rnd, size) ?: return GenOut.reject("shape")
                holeCells += x.first; keyCells += x.first to false
                if (d == 3) {
                    repeat(3) { keyCells += (nearMiss(rnd, if (it == 0) x.first else keyCells.last().first) ?: return GenOut.reject("no near miss")) to false }
                } else {
                    for (n in listOf(size + 2, size - 2)) keyCells += (shape(rnd, n) ?: return GenOut.reject("decoy")).first to false
                }
            }
        }
        val holes = holeCells.map { c -> CellGeo.outline(c) ?: return GenOut.reject("hole outline") }
        val keys = keyCells.map { (c, _) -> display(c, false) ?: return GenOut.reject("key outline") }
        val order = keys.indices.shuffled(rnd)
        val shuffled = order.map { keys[it] }
        val puzzle0 = ShapeKeyPuzzle(id, d, genVersion, shuffled, holes, mirrorOk, emptyList())
        val ref = mutableListOf<Ins>()
        for (h in holes.indices) {
            val k = shuffled.indices.firstOrNull { puzzle0.orientationFor(it, h) != null && ref.none { r -> r.key == it } } ?: return GenOut.reject("no key for a hole")
            val (r, f) = puzzle0.orientationFor(k, h)!!
            ref += Ins(k, h, r, f)
        }
        return GenOut.ok(ShapeKeyPuzzle(id, d, genVersion, shuffled, holes, mirrorOk, ref))
    }
}
