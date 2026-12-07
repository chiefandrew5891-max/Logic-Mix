package com.akynex.logicmix.domain.visual.x

import kotlin.random.Random

/** Real-object silhouettes come from the existing Rebus vector set (assets/wordlogic/rebus); only concept keys are stored here. */
object ShadowObjects {
    /** Curated concepts whose Rebus pictures have clearly different outlines. Verified against RebusVectorCatalog in tests. */
    val groups: Map<String, List<String>> = linkedMapOf(
        "animal" to listOf("elephant", "snake", "panda", "frog", "fish", "whale", "crab", "bat", "giraffe", "camel", "rabbit", "kangaroo", "turtle", "dolphin", "octopus", "snail", "horse", "hedgehog"),
        "transport" to listOf("car", "plane", "train", "ship", "bike", "bus", "helicopter", "sailboat", "tractor", "scooter"),
        "building" to listOf("house", "castle", "church", "tent", "factory", "bridge", "fountain"),
        "tool" to listOf("hammer", "saw", "axe", "pencil", "brush", "needle", "telescope", "ruler", "magnet", "compass", "microscope", "screwdriver"),
    )
    val categories = groups.keys.toList()
    fun categoryOf(concept: String) = groups.entries.indexOfFirst { concept in it.value }
}

enum class ShadowKind { GEOMETRIC, OBJECT, PHYSICAL, FIND_BODY }

/**
 * GEOMETRIC: pick the silhouette of [figure] turned by [turns] quarter turns clockwise (mirror images are wrong).
 * OBJECT: pick the Rebus concept whose silhouette is shown; [objects] are concept keys, [target] the shown one.
 * PHYSICAL: [body] is lit with direction ([lightX], [lightY], -1); pick its shadow among [shapes].
 * FIND_BODY: the shadow [shadow] is cast with that light; pick the body among [bodies].
 */
class ShadowPuzzle(
    override val id: String, override val difficulty: Int, override val genVersion: Int,
    val kind: ShadowKind, override val correct: Int,
    val figure: Set<P2> = emptySet(), val turns: Int = 0,
    val body: Set<V3> = emptySet(), val lightX: Int = 0, val lightY: Int = 0, val shadow: Set<P2> = emptySet(),
    val target: String = "",
    val shapes: List<Set<P2>> = emptyList(), val bodies: List<Set<V3>> = emptyList(), val objects: List<String> = emptyList(),
) : ChoicePuzzle {
    override val mechanic get() = VxMechanic.SHADOW
    override val optionCount get() = maxOf(shapes.size, bodies.size, objects.size)
    override val signature get() = listOf(
        kind, correct, Shadows.key(figure), turns, Vox.key(body), lightX, lightY, Shadows.key(shadow), target,
        shapes.joinToString("/") { Shadows.key(it) }, bodies.joinToString("/") { Vox.key(it) }, objects.joinToString("/"),
    ).joinToString("|")
}

object ShadowRules : ChoiceRules<ShadowPuzzle>() {
    /** Options that satisfy the rule, computed from the model (independent of how the generator built them). */
    fun truthful(p: ShadowPuzzle): List<Int> = (0 until p.optionCount).filter { i ->
        when (p.kind) {
            ShadowKind.GEOMETRIC -> p.shapes[i] == Shadows.rot(p.figure, p.turns)
            ShadowKind.PHYSICAL -> p.shapes[i] == Shadows.cast(p.body, p.lightX, p.lightY)
            ShadowKind.FIND_BODY -> Shadows.cast(p.bodies[i], p.lightX, p.lightY) == Shadows.normalize(p.shadow)
            ShadowKind.OBJECT -> p.objects[i] == p.target
        }
    }

    override fun specific(p: ShadowPuzzle, s: ChoiceState, level: Int): VxHint? = when (p.kind) {
        ShadowKind.GEOMETRIC -> when (level) {
            // items = the figure's tip cell (x, y); params = [turns, 1 when a mirror image is among the options]
            1 -> tip(p.figure)?.let { VxHint(1, "shadow.hint.feature", listOf(it.x, it.y)) }
            else -> {
                val mirrorTrap = p.shapes.any { it == Shadows.mirror(Shadows.rot(p.figure, p.turns)) }
                if (p.turns == 0 && !mirrorTrap) null else VxHint(2, "shadow.hint.compare", params = listOf(p.turns, if (mirrorTrap) 1 else 0))
            }
        }
        // params = [category index]; useful only when the options come from different categories
        ShadowKind.OBJECT -> if (level == 1 && p.objects.map { ShadowObjects.categoryOf(it) }.distinct().size > 1)
            VxHint(1, "shadow.hint.category", params = listOf(ShadowObjects.categoryOf(p.target))) else null
        ShadowKind.PHYSICAL -> when (level) {
            1 -> VxHint(1, "shadow.hint.light", params = listOf(p.lightX, p.lightY))
            else -> p.body.maxByOrNull { it.z }?.takeIf { it.z > 0 }?.let {
                // items = the highest cell (its shadow moves the most); params = its shadow shift (dx, dy)
                VxHint(2, "shadow.hint.height", listOf(it.x, it.y, it.z), listOf(p.lightX * it.z, p.lightY * it.z))
            }
        }
        ShadowKind.FIND_BODY -> when (level) {
            1 -> VxHint(1, "shadow.hint.light", params = listOf(p.lightX, p.lightY))
            // params = [shadow cells]: a body needs at least that many voxels
            else -> if (p.bodies.any { it.size < p.shadow.size }) VxHint(2, "shadow.hint.count", params = listOf(p.shadow.size)) else null
        }
    }

    private fun tip(f: Set<P2>): P2? {
        fun deg(c: P2) = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).count { (dx, dy) -> P2(c.x + dx, c.y + dy) in f }
        val n = Shadows.normalize(f)
        return n.minWithOrNull(compareBy({ deg(it) }, { it.y }, { it.x }))
    }
}

object ShadowMechanic : VxMechanicDef<ShadowPuzzle, ChoiceState, Int>(VxMechanic.SHADOW, ShadowRules) {
    override fun problems(p: ShadowPuzzle): List<String> {
        val out = mutableListOf<String>()
        if (p.optionCount !in 3..4) out += "option count ${p.optionCount}"
        if (p.correct !in 0 until p.optionCount) return out + "correct index out of range"
        val keys = when (p.kind) {
            ShadowKind.OBJECT -> p.objects
            ShadowKind.FIND_BODY -> p.bodies.map { Vox.key(it) }
            else -> p.shapes.map { Shadows.key(it) }
        }
        if (keys.toSet().size != keys.size) out += "duplicate or indistinguishable options"
        if (p.shapes.any { !Shadows.connected(it) && p.kind == ShadowKind.GEOMETRIC }) out += "disconnected silhouette"
        if (ShadowRules.truthful(p) != listOf(p.correct)) out += "answer is not unique or not the stored one: ${ShadowRules.truthful(p)}"
        if (p.kind == ShadowKind.OBJECT && p.objects.any { ShadowObjects.categoryOf(it) < 0 }) out += "unknown Rebus concept"
        if (p.kind == ShadowKind.PHYSICAL && Shadows.cast(p.body, p.lightX, p.lightY) == Shadows.cast(p.body, 0, 0)) out += "shadow equals plain projection"
        return out
    }

    private val plan = mapOf(
        1 to listOf("G0", "OM", "G0"), 2 to listOf("OS", "GR", "PH"), 3 to listOf("GR", "PH", "OS"),
        4 to listOf("PH", "FB", "GR"), 5 to listOf("FB", "PH", "FB"),
    )

    override fun generateOnce(d: Int, rnd: Random, id: String, genVersion: Int): GenOut<ShadowPuzzle> {
        val n = VxMechanic.parseId(id)?.second ?: return GenOut.reject("bad id")
        return when (val code = plan.getValue(d)[(n - 1) % 3]) {
            "OM", "OS" -> objects(d, rnd, id, genVersion, same = code == "OS")
            "G0", "GR" -> geometric(d, rnd, id, genVersion, rotated = code == "GR")
            "PH" -> physical(d, rnd, id, genVersion)
            else -> findBody(d, rnd, id, genVersion)
        }
    }

    private fun <T> pick(correct: T, cands: List<T>, count: Int, rnd: Random, key: (T) -> String): Pair<List<T>, Int>? {
        val seen = hashSetOf(key(correct))
        val chosen = cands.shuffled(rnd).filter { seen.add(key(it)) }.take(count - 1)
        if (chosen.size < count - 1) return null
        val all = (chosen + listOf(correct)).shuffled(rnd)
        return all to all.indexOf(correct)
    }

    private fun objects(d: Int, rnd: Random, id: String, v: Int, same: Boolean): GenOut<ShadowPuzzle> {
        val cat = ShadowObjects.categories[rnd.nextInt(ShadowObjects.categories.size)]
        val target = ShadowObjects.groups.getValue(cat).let { it[rnd.nextInt(it.size)] }
        val pool = if (same) ShadowObjects.groups.getValue(cat) else ShadowObjects.groups.filterKeys { it != cat }.values.flatten()
        val (opts, ci) = pick(target, pool, if (d == 1) 3 else 4, rnd) { it } ?: return GenOut.reject("not enough distinct objects")
        return GenOut.ok(ShadowPuzzle(id, d, v, ShadowKind.OBJECT, ci, target = target, objects = opts))
    }

    private fun polyomino(rnd: Random, n: Int): Set<P2>? {
        val s = LinkedHashSet<P2>().apply { add(P2(0, 0)) }
        var g = 0
        while (s.size < n && g++ < 200) {
            val c = s.elementAt(rnd.nextInt(s.size)).let { P2(it.x + listOf(1, -1, 0, 0)[rnd.nextInt(4)], it.y + listOf(0, 0, 1, -1)[rnd.nextInt(4)]) }
            if (c.x in -3..3 && c.y in -3..3) s.add(c)
        }
        return if (s.size == n) Shadows.normalize(s) else null
    }

    /** Moves one cell of the figure to another free neighbouring spot; the result must stay connected and differ. */
    private fun nearMiss(f: Set<P2>, rnd: Random): Set<P2>? {
        repeat(20) {
            val rem = f.elementAt(rnd.nextInt(f.size))
            val rest = f - rem
            val spots = rest.flatMap { c -> listOf(P2(c.x + 1, c.y), P2(c.x - 1, c.y), P2(c.x, c.y + 1), P2(c.x, c.y - 1)) }.filter { it !in f }
            if (spots.isEmpty()) return null
            val r = Shadows.normalize(rest + spots[rnd.nextInt(spots.size)])
            if (Shadows.connected(r) && Shadows.key(r) != Shadows.key(f)) return r
        }
        return null
    }

    private fun geometric(d: Int, rnd: Random, id: String, v: Int, rotated: Boolean): GenOut<ShadowPuzzle> {
        val size = when (d) { 1 -> 4 + rnd.nextInt(2); 2 -> 5; 3 -> 5 + rnd.nextInt(2); else -> 6 }
        val fig = polyomino(rnd, size) ?: return GenOut.reject("figure growth failed")
        val turns = if (rotated) 1 + rnd.nextInt(3) else 0
        val correct = Shadows.rot(fig, turns)
        val cands = mutableListOf<Set<P2>>()
        if (!rotated) {
            repeat(6) { polyomino(rnd, (size + listOf(-1, 1, 2)[rnd.nextInt(3)]).coerceAtLeast(3))?.let(cands::add) }
        } else {
            for (t in 0..3) if (t != turns) cands += Shadows.rot(fig, t)
            if (d >= 3) { cands += Shadows.mirror(correct); nearMiss(correct, rnd)?.let(cands::add); nearMiss(Shadows.rot(fig, turns + 1), rnd)?.let(cands::add) }
        }
        val (opts, ci) = pick(correct, cands, 4, rnd) { Shadows.key(it) } ?: return GenOut.reject("not enough distinct silhouettes")
        return GenOut.ok(ShadowPuzzle(id, d, v, ShadowKind.GEOMETRIC, ci, figure = fig, turns = turns, shapes = opts))
    }

    private fun lightFor(d: Int, rnd: Random): Pair<Int, Int> = when {
        d <= 2 -> listOf(-1, 1)[rnd.nextInt(2)] to 0
        else -> listOf(-1, 1)[rnd.nextInt(2)] to listOf(-1, 1)[rnd.nextInt(2)]
    }

    private fun bodySize(d: Int, rnd: Random) = when (d) { 2 -> 4; 3 -> 5; 4 -> 6 + rnd.nextInt(2); else -> 7 + rnd.nextInt(2) }

    private fun moveVoxel(b: Set<V3>, rnd: Random, box: Int): Set<V3>? {
        repeat(25) {
            val rem = b.elementAt(rnd.nextInt(b.size))
            val rest = b - rem
            val spots = rest.flatMap { c -> V3.AXES.map { c + it } }.filter { it !in b && it.x in 0 until box && it.y in 0 until box && it.z in 0 until box }
            if (spots.isEmpty()) return@repeat
            val r = rest + spots[rnd.nextInt(spots.size)]
            if (Vox.connected(r) && Vox.key(r) != Vox.key(b)) return r
        }
        return null
    }

    private fun physical(d: Int, rnd: Random, id: String, v: Int): GenOut<ShadowPuzzle> {
        val box = if (d <= 3) 3 else 4
        val body = Vox.randomBody(rnd, bodySize(d, rnd), box, box, box)?.let { Vox.normalize(it) } ?: return GenOut.reject("body growth failed")
        val (lx, ly) = lightFor(d, rnd)
        val correct = Shadows.cast(body, lx, ly)
        if (correct == Shadows.cast(body, 0, 0)) return GenOut.reject("shadow equals plain projection")
        val cands = mutableListOf<Set<P2>>()
        for (a in -1..1) for (b in -1..1) if (a != lx || b != ly) cands += Shadows.cast(body, a, b)
        cands += Shadows.rot90(correct); cands += Shadows.mirror(correct)
        moveVoxel(body, rnd, box)?.let { cands += Shadows.cast(it, lx, ly) }
        val (opts, ci) = pick(correct, cands, 4, rnd) { Shadows.key(it) } ?: return GenOut.reject("not enough distinct shadows")
        return GenOut.ok(ShadowPuzzle(id, d, v, ShadowKind.PHYSICAL, ci, body = body, lightX = lx, lightY = ly, shapes = opts))
    }

    private fun findBody(d: Int, rnd: Random, id: String, v: Int): GenOut<ShadowPuzzle> {
        val box = if (d <= 4) 3 else 4
        val body = Vox.randomBody(rnd, bodySize(d, rnd), box, box, box)?.let { Vox.normalize(it) } ?: return GenOut.reject("body growth failed")
        val (lx, ly) = lightFor(d, rnd)
        val sh = Shadows.cast(body, lx, ly)
        val cands = mutableListOf<Set<V3>>()
        repeat(8) { moveVoxel(body, rnd, box)?.let { m -> if (Shadows.cast(m, lx, ly) != sh) cands += Vox.normalize(m) } }
        if (cands.isEmpty()) return GenOut.reject("no distractor changes the shadow")
        val (opts, ci) = pick(Vox.normalize(body), cands, 4, rnd) { Vox.key(it) } ?: return GenOut.reject("not enough distinct bodies")
        return GenOut.ok(ShadowPuzzle(id, d, v, ShadowKind.FIND_BODY, ci, lightX = lx, lightY = ly, shadow = sh, bodies = opts))
    }
}
