package com.akynex.logicmix.domain.visual.x

import kotlin.random.Random

/** Counters for generator runs; kept apart from the stored catalog numbers. */
class VxGenStats {
    var seeds = 0
    var accepted = 0
    var failed = 0
    val rejected = sortedMapOf<String, Int>()
    val rejectedTotal get() = rejected.values.sum()

    fun reject(reason: String) { rejected.merge(reason.take(60), 1, Int::plus) }
    fun merge(o: VxGenStats) { seeds += o.seeds; accepted += o.accepted; failed += o.failed; o.rejected.forEach { (k, v) -> rejected.merge(k, v, Int::plus) } }
}

/**
 * Stored test catalog of the Visual Logic expansion (vx- ids). It is NOT part of the normal Career/Arcade pool: the profiles in
 * MechanicClassification are ready = false until the matching UI exists. Mechanics are added here as their domain work lands.
 *
 * Every puzzle is rebuilt from (mechanic, number, [GEN_VERSION]); a published generator version must never change its output.
 * If an algorithm has to change, bump the version and keep the old branch, so a saved id keeps the same puzzle.
 */
object VisualExpansionCatalog {
    const val GEN_VERSION = 1
    const val PER_MECHANIC = 15
    const val MAX_ATTEMPTS = 60

    val defs: Map<VxMechanic, VxMechanicDef<*, *, *>> = linkedMapOf(
        VxMechanic.SHADOW to ShadowMechanic,
        VxMechanic.PERSPECTIVE to PerspectiveMechanic,
        VxMechanic.THREE_VIEWS to ThreeViewsMechanic,
        VxMechanic.CUBE_FOLDING to CubeFoldMechanic,
        VxMechanic.TANGRAM to TangramMechanic,
        VxMechanic.SHAPE_KEY to ShapeKeyMechanic,
        VxMechanic.PERFECT_FIT to PerfectFitMechanic,
        VxMechanic.DISSECTION to DissectionMechanic,
        VxMechanic.RINGS to RingsMechanic,
        VxMechanic.UNTANGLE to UntangleMechanic,
        VxMechanic.MOSAIC to MosaicMechanic,
    )

    fun difficultyOf(n: Int) = (n - 1) / 3 + 1
    fun seedOf(m: VxMechanic, n: Int) = 0x5B000000L + m.ordinal * 10000L + n * 7919L

    /** One puzzle from a seed: up to [MAX_ATTEMPTS] deterministic attempts, each fully validated; never loops forever. */
    fun build(def: VxMechanicDef<*, *, *>, d: Int, id: String, seed: Long, stats: VxGenStats? = null, seen: MutableSet<String>? = null): VxPuzzle? {
        stats?.let { it.seeds++ }
        for (attempt in 0 until MAX_ATTEMPTS) {
            val out = runCatching { def.generateOnce(d, Random(seed * 31 + attempt), id, GEN_VERSION) }.getOrElse { GenOut.reject("exception ${it::class.simpleName}") }
            val p = out.puzzle
            if (p == null) { stats?.reject(out.reason ?: "unknown"); continue }
            val problems = def.checkAny(p)
            if (problems.isNotEmpty()) { stats?.reject("check: " + problems.first().substringBefore(':')); continue }
            if (seen != null && !seen.add(p.signature)) { stats?.reject("duplicate of an earlier puzzle"); continue }
            stats?.let { it.accepted++ }
            return p
        }
        stats?.let { it.failed++ }
        return null
    }

    private val built: Map<VxMechanic, List<VxPuzzle>> by lazy {
        defs.mapValues { (m, def) ->
            val seen = HashSet<String>()
            (1..PER_MECHANIC).map { n -> build(def, difficultyOf(n), m.idOf(n), seedOf(m, n), null, seen) ?: error("cannot generate ${m.idOf(n)}") }
        }
    }

    val implemented: Set<VxMechanic> get() = defs.keys
    fun puzzles(m: VxMechanic): List<VxPuzzle> = built[m].orEmpty()
    val all: List<VxPuzzle> get() = defs.keys.flatMap { puzzles(it) }
    fun byId(id: String): VxPuzzle? = VxMechanic.parseId(id)?.let { (m, n) -> puzzles(m).getOrNull(n - 1) }
    fun defOf(m: VxMechanic) = defs[m]

    /** Mass self check that stores nothing: [count] seeds, difficulty cycling D1..D5, three puzzle kinds per level. */
    fun sweep(m: VxMechanic, count: Int, stats: VxGenStats): List<String> {
        val def = defs.getValue(m)
        val bad = mutableListOf<String>()
        for (i in 0 until count) {
            val d = (i / 3) % 5 + 1
            val id = m.idOf(i % 3 + 1)
            val p = build(def, d, id, 0x7A000000L + m.ordinal * 100000L + i, stats) ?: run { bad += "no puzzle for seed $i (D$d)"; null } ?: continue
            if (def.checkAny(p).isNotEmpty()) bad += "${p.id} failed re-check"
        }
        return bad
    }
}
