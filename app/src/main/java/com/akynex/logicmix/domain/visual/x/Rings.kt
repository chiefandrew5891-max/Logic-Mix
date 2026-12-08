package com.akynex.logicmix.domain.visual.x

import kotlin.random.Random

/** One concentric ring: [segments] equal sectors carrying [symbols] (clockwise); a fixed ring never turns and acts as the landmark frame. */
class RingSpec(val segments: Int, val symbols: List<Int>, val fixed: Boolean)

/** Turning ring [from] by one segment also turns ring [to] by [mult] segments in the same ([sign] = 1) or opposite (-1) direction. */
class RingLink(val from: Int, val to: Int, val mult: Int, val sign: Int)

/**
 * Ancient Rings. The rings share one circle of [units] equal angular units (lcm of the segment counts); every ring turns in whole
 * segments, so the state is a discrete angle per ring. Reading along each radius gives a spoke (one symbol per ring). The puzzle
 * is solved when the multiset of spokes equals the goal spokes (the picture of the solved medallion shown to the player), so
 * symmetric patterns and (with no fixed ring) turning the whole picture also solve it. [start] is a shuffle of the solved picture.
 */
class RingsPuzzle(
    override val id: String, override val difficulty: Int, override val genVersion: Int,
    val rings: List<RingSpec>, val links: List<RingLink>, val alphabet: Int, val start: List<Int>,
) : VxPuzzle {
    override val mechanic get() = VxMechanic.RINGS

    val units: Int = rings.fold(1) { a, r -> a / gcd(a, r.segments) * r.segments }
    val unitsPerSegment: IntArray = IntArray(rings.size) { units / rings[it].segments }

    /** Number of discrete states (product of the segment counts of the turning rings). */
    val stateCount: Long = rings.filter { !it.fixed }.fold(1L) { a, r -> a * r.segments }

    fun symbolAt(ring: Int, unit: Int, off: List<Int>): Int {
        val r = rings[ring]
        return r.symbols[Math.floorMod(unit / unitsPerSegment[ring] - off[ring], r.segments)]
    }

    /** Sorted spoke codes of a configuration; compare with [goal]. */
    fun spokes(off: List<Int>): IntArray {
        val out = IntArray(units)
        for (u in 0 until units) { var c = 0; for (i in rings.indices) c = c * alphabet + symbolAt(i, u, off); out[u] = c }
        out.sort()
        return out
    }

    private val zero = List(rings.size) { 0 }
    val goal: IntArray by lazy(LazyThreadSafetyMode.NONE) { spokes(zero) }

    /** UI: the goal spokes in radial order (symbols per ring, outermost first). */
    val goalSpokes: List<List<Int>> get() = (0 until units).map { u -> rings.indices.map { symbolAt(it, u, zero) } }

    /** UI: ring geometry (unit outer radius 1) and angular data. */
    fun outerRadius(i: Int) = 1.0 - i * RING_PITCH
    fun innerRadius(i: Int) = outerRadius(i) - RING_PITCH * 0.85
    fun degreesOf(ring: Int, off: Int) = off * 360.0 / rings[ring].segments
    fun stepDegrees(ring: Int) = 360.0 / rings[ring].segments

    /** UI: exact angle ratio of a link (follower step / driver step) as num/den. */
    fun ratio(l: RingLink): Pair<Int, Int> {
        val n = l.mult * unitsPerSegment[l.to]; val d = unitsPerSegment[l.from]
        val g = gcd(n, d); return n / g to d / g
    }

    /** Which rings turn when [ring] turns (itself first). */
    fun movedBy(ring: Int): List<Int> = listOf(ring) + links.filter { it.from == ring }.map { it.to }

    override val signature get() = "rings|$difficulty|$alphabet|" + rings.joinToString(";") { "${it.segments}${if (it.fixed) "f" else "m"}:" + it.symbols.joinToString(".") } +
        "|" + links.joinToString(";") { "${it.from}>${it.to}x${it.mult}s${it.sign}" } + "|" + start.joinToString(".")

    companion object {
        const val RING_PITCH = 0.17
        fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
    }
}

sealed interface RgAct { data class Turn(val ring: Int, val dir: Int) : RgAct }

data class RgState(val off: List<Int>)

object RingsRules : VxRules<RingsPuzzle, RgState, RgAct> {
    const val MAX_STATES = 30000L

    override fun initial(p: RingsPuzzle) = RgState(p.start)

    fun turned(p: RingsPuzzle, off: List<Int>, ring: Int, dir: Int): List<Int>? {
        if (ring !in p.rings.indices || (dir != 1 && dir != -1) || p.rings[ring].fixed) return null
        val o = off.toMutableList()
        o[ring] = Math.floorMod(o[ring] + dir, p.rings[ring].segments)
        for (l in p.links) if (l.from == ring) o[l.to] = Math.floorMod(o[l.to] + dir * l.sign * l.mult, p.rings[l.to].segments)
        return o
    }

    override fun apply(p: RingsPuzzle, s: RgState, a: RgAct): RgState? = when (a) {
        is RgAct.Turn -> turned(p, s.off, a.ring, a.dir)?.let { RgState(it) }
    }

    override fun isSolved(p: RingsPuzzle, s: RgState) = p.spokes(s.off).contentEquals(p.goal)

    // ---- exact search over the discrete state space (mixed radix keys) ----

    // Fixed rings never turn, so they do not take part in the state key.
    private fun key(p: RingsPuzzle, off: List<Int>): Int { var k = 0; for (i in p.rings.indices) if (!p.rings[i].fixed) k = k * p.rings[i].segments + off[i]; return k }
    private fun offOf(p: RingsPuzzle, key: Int): List<Int> {
        val o = IntArray(p.rings.size); var k = key
        for (i in p.rings.indices.reversed()) if (!p.rings[i].fixed) { o[i] = k % p.rings[i].segments; k /= p.rings[i].segments }
        return o.toList()
    }
    private fun total(p: RingsPuzzle) = p.stateCount

    /** Marks every solved state (cached per puzzle through [lazy] owner map would be overkill: computed on demand, background only). */
    fun solvedStates(p: RingsPuzzle): BooleanArray {
        val t = total(p).toInt()
        return BooleanArray(t).also { arr -> for (k in 0 until t) if (p.spokes(offOf(p, k)).contentEquals(p.goal)) arr[k] = true }
    }

    /** Shortest turn sequence from [from] to a solved configuration (breadth first); null when over budget. */
    fun path(p: RingsPuzzle, from: List<Int>, budget: SearchBudget? = null, solved: BooleanArray? = null): List<RgAct>? {
        if (total(p) > MAX_STATES) return null
        val t = total(p).toInt()
        val goalTable = solved ?: solvedStates(p)
        val parent = IntArray(t) { -2 }; val how = IntArray(t)
        val queue = IntArray(t); var head = 0; var tail = 0
        val k0 = key(p, from)
        parent[k0] = -1; queue[tail++] = k0
        val moves = p.rings.indices.filter { !p.rings[it].fixed }.flatMap { r -> listOf(r to 1, r to -1) }
        while (head < tail) {
            val k = queue[head++]
            if (goalTable[k]) {
                val out = ArrayList<RgAct>(); var c = k
                while (parent[c] != -1) { val m = moves[how[c]]; out += RgAct.Turn(m.first, m.second); c = parent[c] }
                return out.reversed()
            }
            if (budget?.tick() == false) return null
            val o = offOf(p, k)
            for ((mi, m) in moves.withIndex()) {
                val n = key(p, turned(p, o, m.first, m.second)!!)
                if (parent[n] == -2) { parent[n] = k; how[n] = mi; queue[tail++] = n }
            }
        }
        return null
    }

    override fun hint(p: RingsPuzzle, s: RgState, level: Int) = hint(p, s, level, null)

    override fun hint(p: RingsPuzzle, s: RgState, level: Int, budget: SearchBudget?): VxHint? {
        val first = (path(p, s.off, budget ?: SearchBudget(60000, 300)) ?: return null).firstOrNull() as RgAct.Turn? ?: return null
        val moved = p.movedBy(first.ring)
        return when (level) {
            1 -> VxHint(1, "rings.hint.ring", listOf(first.ring))
            2 -> VxHint(2, "rings.hint.dir", listOf(first.ring), listOf(first.dir))
            else -> if (moved.size > 1) VxHint(3, "rings.hint.link", moved) else VxHint(3, "rings.hint.left", listOf(first.ring), listOf((path(p, s.off, budget)?.size ?: return null)))
        }
    }

    override fun encode(p: RingsPuzzle, s: RgState) = s.off.joinToString(",")

    override fun decode(p: RingsPuzzle, raw: String): RgState? {
        val f = raw.split(',').map { it.toIntOrNull() ?: return null }
        if (f.size != p.rings.size) return null
        for (i in f.indices) if (f[i] !in 0 until p.rings[i].segments || (p.rings[i].fixed && f[i] != 0)) return null
        return RgState(f)
    }

    override fun solution(p: RingsPuzzle): List<RgAct> = path(p, p.start) ?: emptyList()
}

object RingsMechanic : VxMechanicDef<RingsPuzzle, RgState, RgAct>(VxMechanic.RINGS, RingsRules) {
    private fun period(sym: List<Int>): Int {
        for (q in 1..sym.size) if (sym.size % q == 0 && sym.indices.all { sym[it] == sym[(it + q) % sym.size] }) return q
        return sym.size
    }

    private fun minMoves(p: RingsPuzzle) = RingsRules.path(p, p.start)?.size

    override fun problems(p: RingsPuzzle): List<String> {
        val out = mutableListOf<String>()
        if (p.rings.isEmpty() || !p.rings[0].fixed) out += "ring 0 must be the fixed frame"
        if (p.rings.any { it.symbols.size != it.segments || it.symbols.any { s -> s !in 0 until p.alphabet } }) return out + "bad ring data"
        if (p.stateCount > RingsRules.MAX_STATES) return out + "state space too large"
        if (p.links.any { p.rings[it.to].fixed || p.rings[it.from].fixed || it.from == it.to || it.sign !in listOf(-1, 1) || it.mult !in 1..2 }) out += "bad link"
        if (p.rings.any { !it.fixed && period(it.symbols) == 1 }) out += "a turning ring shows one symbol only"
        val t = RingsRules.solvedStates(p)
        val solvedCount = t.count { it }
        if (solvedCount == 0) return out + "no solved state"
        val mm = RingsRules.path(p, p.start)?.size ?: return out + "unreachable"
        val movable = p.rings.count { !it.fixed }
        when (p.difficulty) {
            1 -> if (movable != 2 || p.links.isNotEmpty() || mm < 3 || p.rings.any { period(it.symbols) != it.segments }) out += "D1 needs two independent plain rings"
            2 -> if (movable != 3 || p.links.isNotEmpty() || mm < 5) out += "D2 needs three independent rings"
            3 -> if (movable !in 3..4 || p.links.isNotEmpty() || p.alphabet > 4 || mm < 6) out += "D3 needs look-alike symbols"
            4 -> if (p.links.isEmpty() || mm < 6) out += "D4 needs linked rings"
            5 -> if (movable != 4 || p.links.size < 3 || p.links.none { p.ratio(it).let { r -> r.first != r.second } } || p.links.none { it.sign < 0 } || mm < 9) out += "D5 needs gears, a reversing link and planning"
        }
        return out
    }

    override fun generateOnce(d: Int, rnd: Random, id: String, genVersion: Int): GenOut<RingsPuzzle> {
        val alphabet = if (d == 3) 4 else 6
        val counts = when (d) {
            1 -> listOf(12, listOf(6, 12).random(rnd), listOf(6, 12).random(rnd))
            2 -> listOf(12, listOf(4, 6, 12).random(rnd), listOf(6, 12).random(rnd), 12)
            3 -> listOf(12) + List(3 + rnd.nextInt(2)) { listOf(4, 6, 12).random(rnd) }
            4 -> listOf(12, listOf(6, 12).random(rnd), 12, listOf(6, 12).random(rnd))
            else -> listOf(12, 6, 12, 12, 6)
        }
        val rings = counts.mapIndexed { i, n ->
            var sym: List<Int>
            var tries = 0
            do { sym = List(n) { rnd.nextInt(alphabet) }; tries++ } while ((period(sym) == 1 || (d <= 2 || i == 0) && period(sym) != n) && tries < 40)
            if (period(sym) == 1 || (d <= 2 || i == 0) && period(sym) != n) return GenOut.reject("no usable ring pattern")
            RingSpec(n, sym, i == 0)
        }
        val links = ArrayList<RingLink>()
        if (d == 4) {
            val a = 1 + rnd.nextInt(3); val b = 1 + (a + rnd.nextInt(2)) % 3
            val s = if (rnd.nextBoolean()) 1 else -1
            links += RingLink(a, b, 1, s); if (rnd.nextBoolean()) links += RingLink(b, a, 1, s)
        } else if (d == 5) {
            links += RingLink(1, 2, 1, 1); links += RingLink(2, 3, 1, -1); links += RingLink(3, 4, 1, 1)
            if (rnd.nextBoolean()) links += RingLink(4, 1, 1, -1)
        }
        val shell = RingsPuzzle(id, d, genVersion, rings, links, alphabet, rings.map { 0 })
        var off = shell.start
        val moves = rings.indices.filter { !rings[it].fixed }
        repeat(18 + rnd.nextInt(14)) { off = RingsRules.turned(shell, off, moves.random(rnd), if (rnd.nextBoolean()) 1 else -1)!! }
        val p = RingsPuzzle(id, d, genVersion, rings, links, alphabet, off)
        if (RingsRules.isSolved(p, RgState(off))) return GenOut.reject("shuffle left the puzzle solved")
        return GenOut.ok(p)
    }
}
