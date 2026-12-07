package com.akynex.logicmix.domain.visual.x

import kotlin.random.Random

/**
 * GIVEN_ROTATION: the body is turned by [steps] (axis 0..2 = x,y,z, quarter turns; applied in order) and the player picks that exact pose.
 * CAMERA: the same steps move the observer instead, so the body appears turned by the inverse rotation.
 * SAME_OBJECT: no rotation is given; the player picks the option that is the same solid in another pose (mirror images are different).
 * Renderer data: [body] and every option are voxel sets in the shared coordinate system (see Space3.kt); faces via [Vox.visibleFaces],
 * camera via [IsoCamera].
 */
enum class PerspMode { GIVEN_ROTATION, CAMERA, SAME_OBJECT }

class PerspectivePuzzle(
    override val id: String, override val difficulty: Int, override val genVersion: Int,
    val mode: PerspMode, override val correct: Int, val body: Set<V3>, val steps: List<Pair<Int, Int>>, val options: List<Set<V3>>,
) : ChoicePuzzle {
    override val mechanic get() = VxMechanic.PERSPECTIVE
    override val optionCount get() = options.size
    override val signature get() = listOf(mode, correct, Vox.key(body), steps.joinToString(",") { "${it.first}:${it.second}" }, options.joinToString("/") { Vox.key(it) }).joinToString("|")

    fun rotation(): Rot = steps.fold(Rot.IDENTITY) { r, (a, t) -> r.then(Rot.quarter(a, t)) }

    /** The pose the correct option must have (GIVEN_ROTATION / CAMERA only). */
    fun expected(): Set<V3>? = when (mode) {
        PerspMode.GIVEN_ROTATION -> Vox.rotate(body, rotation())
        PerspMode.CAMERA -> Vox.rotate(body, rotation().inverse())
        PerspMode.SAME_OBJECT -> null
    }
}

object PerspectiveRules : ChoiceRules<PerspectivePuzzle>() {
    fun truthful(p: PerspectivePuzzle): List<Int> {
        val exp = p.expected()
        return p.options.indices.filter { i -> if (exp != null) p.options[i] == exp else Vox.rotEquivalent(p.body, p.options[i]) }
    }

    /** The voxel farthest from the centroid: an easy-to-follow landmark. */
    fun landmark(b: Set<V3>): V3 {
        val n = b.size
        val sx = b.sumOf { it.x }; val sy = b.sumOf { it.y }; val sz = b.sumOf { it.z }
        return b.maxWithOrNull(compareBy<V3>({ (n * it.x - sx).let { v -> v * v } + (n * it.y - sy).let { v -> v * v } + (n * it.z - sz).let { v -> v * v } }, { -it.x }, { -it.y }, { -it.z }))!!
    }

    override fun specific(p: PerspectivePuzzle, s: ChoiceState, level: Int): VxHint? = when (p.mode) {
        PerspMode.SAME_OBJECT -> when (level) {
            // params = [1]: a mirror image of the solid is among the options
            1 -> if (p.options.any { Vox.rotEquivalent(Vox.mirror(p.body), it) }) VxHint(1, "persp.hint.handedness", params = listOf(1)) else null
            else -> VxHint(2, "persp.hint.landmark", items = landmark(p.body).let { listOf(it.x, it.y, it.z) }, params = listOf(p.body.size))
        }
        else -> when (level) {
            // params = [mode ordinal, axis, turns, axis, turns, ...]
            1 -> VxHint(1, "persp.hint.axis", params = listOf(p.mode.ordinal) + p.steps.flatMap { listOf(it.first, it.second) })
            else -> {
                val r = if (p.mode == PerspMode.CAMERA) p.rotation().inverse() else p.rotation()
                val lm = landmark(p.body)
                val shift = p.body.map { r.apply(it) }.let { V3(it.minOf { v -> v.x }, it.minOf { v -> v.y }, it.minOf { v -> v.z }) }
                val to = r.apply(lm) - shift
                // items = the landmark in the original body; params = where it ends up in the correct option
                VxHint(2, "persp.hint.landmark", items = listOf(lm.x, lm.y, lm.z), params = listOf(to.x, to.y, to.z))
            }
        }
    }
}

object PerspectiveMechanic : VxMechanicDef<PerspectivePuzzle, ChoiceState, Int>(VxMechanic.PERSPECTIVE, PerspectiveRules) {
    override fun problems(p: PerspectivePuzzle): List<String> {
        val out = mutableListOf<String>()
        if (p.options.size != 4) out += "option count ${p.options.size}"
        if (p.options.any { Vox.normalize(it) != it || !Vox.connected(it) }) out += "option not normalized or disconnected"
        if (p.options.map { Vox.key(it) }.toSet().size != p.options.size) out += "identical options"
        if (p.options.any { it == Vox.normalize(p.body) } && p.mode == PerspMode.SAME_OBJECT) out += "an option repeats the shown pose"
        if (p.options.any { it.size != p.body.size } && p.mode != PerspMode.SAME_OBJECT) out += "option with different block count"
        if (PerspectiveRules.truthful(p) != listOf(p.correct)) out += "answer is not unique or not the stored one: ${PerspectiveRules.truthful(p)}"
        if (p.mode != PerspMode.SAME_OBJECT && p.expected() == Vox.normalize(p.body)) out += "rotation leaves the pose unchanged"
        if (p.mode == PerspMode.SAME_OBJECT && Vox.symmetries(p.body) > 2) out += "solid too symmetric"
        return out
    }

    private fun move(b: Set<V3>, rnd: Random, box: Int): Set<V3>? {
        repeat(25) {
            val rem = b.elementAt(rnd.nextInt(b.size))
            val rest = b - rem
            val spots = rest.flatMap { c -> V3.AXES.map { c + it } }.filter { it !in b && it.x in 0 until box && it.y in 0 until box && it.z in 0 until box }
            if (spots.isEmpty()) return@repeat
            val r = Vox.normalize(rest + spots[rnd.nextInt(spots.size)])
            if (Vox.connected(r) && !Vox.rotEquivalent(b, r)) return r
        }
        return null
    }

    override fun generateOnce(d: Int, rnd: Random, id: String, genVersion: Int): GenOut<PerspectivePuzzle> {
        val n = VxMechanic.parseId(id)?.second ?: return GenOut.reject("bad id")
        val size = when (d) { 1 -> 4; 2 -> 5; 3 -> 5 + rnd.nextInt(2); 4 -> 6 + rnd.nextInt(2); else -> 7 + rnd.nextInt(2) }
        val box = if (d <= 2) 3 else 4
        val body = Vox.randomBody(rnd, size, box, box, box)?.let { Vox.normalize(it) } ?: return GenOut.reject("body growth failed")
        if (Vox.symmetries(body) > 1) return GenOut.reject("body has rotational symmetry")
        if (d >= 3 && !Vox.isChiral(body)) return GenOut.reject("body is achiral")
        val mode = when (d) { 1, 2 -> PerspMode.GIVEN_ROTATION; 3 -> if (n % 2 == 0) PerspMode.CAMERA else PerspMode.GIVEN_ROTATION; else -> PerspMode.SAME_OBJECT }
        return if (mode == PerspMode.SAME_OBJECT) sameObject(d, rnd, id, genVersion, body, box) else givenRotation(d, rnd, id, genVersion, body, box, mode)
    }

    private fun givenRotation(d: Int, rnd: Random, id: String, v: Int, body: Set<V3>, box: Int, mode: PerspMode): GenOut<PerspectivePuzzle> {
        val steps = if (d == 3) listOf(rnd.nextInt(3) to 1 + rnd.nextInt(3), rnd.nextInt(3) to 1 + rnd.nextInt(3)) else listOf(rnd.nextInt(3) to if (d == 1) 1 else 1 + rnd.nextInt(3))
        val proto = PerspectivePuzzle(id, d, v, mode, 0, body, steps, emptyList())
        val correct = proto.expected()!!
        if (correct == Vox.normalize(body)) return GenOut.reject("rotation leaves the pose unchanged")
        val cands = mutableListOf<Set<V3>>()
        for (a in 0..2) for (t in 1..3) cands += Vox.rotate(body, Rot.quarter(a, t))
        if (d >= 3) Vox.mirror(correct).let { cands += it }
        if (d >= 2) move(correct, rnd, box)?.let { cands += it }
        val seen = hashSetOf(Vox.key(correct))
        val chosen = cands.shuffled(rnd).filter { Vox.key(it) != Vox.key(body) || d == 1 }.filter { seen.add(Vox.key(it)) }.take(3)
        if (chosen.size < 3) return GenOut.reject("not enough distinct distractors")
        val opts = (chosen + listOf(correct)).shuffled(rnd)
        return GenOut.ok(PerspectivePuzzle(id, d, v, mode, opts.indexOf(correct), body, steps, opts))
    }

    private fun sameObject(d: Int, rnd: Random, id: String, v: Int, body: Set<V3>, box: Int): GenOut<PerspectivePuzzle> {
        val pose = { b: Set<V3> -> Vox.rotate(b, Rot.ALL[1 + rnd.nextInt(23)]) }
        val correct = pose(body)
        val dec = mutableListOf<Set<V3>>()
        repeat(2) { dec += pose(Vox.mirror(body)) }
        repeat(3) { move(body, rnd, box)?.let { m -> dec += pose(m) } }
        val seen = hashSetOf(Vox.key(correct), Vox.key(body))
        val chosen = dec.filter { seen.add(Vox.key(it)) }.take(3)
        if (chosen.size < 3) return GenOut.reject("not enough distinct distractors")
        if (d == 4 && chosen.none { Vox.rotEquivalent(Vox.mirror(body), it) }) return GenOut.reject("no mirror distractor")
        val opts = (chosen + listOf(correct)).shuffled(rnd)
        return GenOut.ok(PerspectivePuzzle(id, d, v, PerspMode.SAME_OBJECT, opts.indexOf(correct), body, emptyList(), opts))
    }
}
