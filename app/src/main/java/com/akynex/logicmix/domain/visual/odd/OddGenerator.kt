package com.akynex.logicmix.domain.visual.odd

import com.akynex.logicmix.domain.visual.x.SearchBudget
import java.util.Random

/** Estimate only: the declared level is derived from the rule family plus the distractors; real difficulty is decided by playtesting. */
class OddDifficulty(val level: Int, val base: Int, val hard: Int, val distract: Int, val penalty: Int)

/** A generated task: four figures, the computed answer and everything the debug panel and explanations need. */
class OddTask(
    val spec: OddSpec, val figs: List<OdFig>, val answer: Int, val rule: OddRule, val feature: String, val cat: Int, val group: Int, val focus: Int,
    val isolations: Map<String, Int>, val shortcuts: List<String>, val attempt: Int, val difficulty: OddDifficulty,
) {
    val id: String get() = spec.id.uppercase()
    val seed: Long get() = spec.seed
}

object OddGenerator {
    const val MAX_ATTEMPTS = 600

    /** Deterministic: the same spec always gives the same task. Returns null when the budget runs out (nothing is cached or charged then). */
    fun generate(spec: OddSpec, budget: SearchBudget = SearchBudget(400_000, 4_000)): OddTask? {
        for (attempt in 0 until MAX_ATTEMPTS) {
            if (!budget.tick()) return null
            val rnd = Random(spec.seed * 31 + attempt * 7919L)
            val draft = OddKinds.make(spec, rnd) ?: continue
            val figs = finish(spec, draft, rnd)
            val verdict = validate(figs, spec.answerPos, draft) ?: continue
            return OddTask(spec, figs, spec.answerPos, draft.rule, draft.feature, draft.cat, draft.group, draft.focus, verdict.first, verdict.second, attempt, difficulty(spec, verdict.second, draft.cat))
        }
        return null
    }

    /** Puts the odd figure at the requested position and adds the decorative look (hue, size, turn) that must not decide the answer. */
    fun finish(spec: OddSpec, draft: OddDraft, rnd: Random): List<OdFig> {
        val normals = draft.figs.take(3)
        val odd = draft.figs[3]
        val ordered = normals.toMutableList().also { it.add(spec.answerPos, odd) }
        val hues = (0 until OD_PALETTE).shuffled(rnd)
        val hueOf = when (spec.col) {
            0 -> List(4) { hues[0] }
            1 -> listOf(hues[0], hues[0], hues[1], hues[1]).shuffled(rnd)
            else -> hues.take(4)
        }
        val sizes = listOf(70, 76, 82, 88, 94, 100).shuffled(rnd)
        val turns = (0 until 36).shuffled(rnd).map { it * 10 }
        return ordered.mapIndexed { i, f ->
            val rotated = if (spec.vary and VARY_TURN != 0) OddXf.fig(f, turns[i]) else f
            rotated.withLook(style = spec.style, hue = hueOf[i], sizePct = if (spec.vary and VARY_SIZE != 0) sizes[i] else 100)
        }
    }

    /**
     * Ambiguity check against the whole rule library [OddFeatures.all]:
     * the intended feature (and its required companions) must single out [answer]; no feature may single out another figure;
     * no decorative feature (size, turn, hue, extent, colours) may single out the answer either.
     * Returns the isolation map and the list of other, non-decorative features that also give the right answer (shortcuts), or null if rejected.
     */
    fun validate(figs: List<OdFig>, answer: Int, draft: OddDraft): Pair<Map<String, Int>, List<String>>? =
        check(figs, answer, draft).let { if (it.second != null) null else it.first to shortcutsOf(it.first, answer, draft) }

    private fun shortcutsOf(iso: Map<String, Int>, answer: Int, draft: OddDraft) =
        iso.filter { (id, j) -> j == answer && id != draft.feature && id !in info }.keys.sorted()

    /** The isolation map and the reason for rejection (null when the task is acceptable); the reason is also shown in debug tooling. */
    fun check(figs: List<OdFig>, answer: Int, draft: OddDraft): Pair<Map<String, Int>, String?> {
        val iso = OddFeatures.isolations(figs)
        if (iso[draft.feature] != answer) return iso to "intended feature ${draft.feature} does not single out the answer"
        draft.must.firstOrNull { iso[it] != answer }?.let { return iso to "required companion $it does not single out the answer" }
        iso.entries.firstOrNull { it.value >= 0 && it.value != answer }?.let { return iso to "alternative rule ${it.key} singles out figure ${it.value}" }
        iso.entries.firstOrNull { it.value == answer && it.key != draft.feature && it.key in OddFeatures.decor }?.let { return iso to "decorative feature ${it.key} gives the answer away" }
        return iso to null
    }

    private fun base(s: OddSpec): Int = when (s.kind) {
        "curve", "holes" -> 1
        "convex", "parallel", "nest", "congruent" -> 2
        "sides" -> if (s.variant == 0) 1 else 3
        "petals" -> if (s.variant == 0) 1 else 3
        "mirror" -> if (s.variant == 0) 3 else 4
        "symmetry" -> intArrayOf(2, 3, 4, 4)[s.variant]
        "ring_order" -> if (s.variant == 0) 3 else 4
        "ring_color" -> intArrayOf(3, 4, 4)[s.variant]
        "graph" -> intArrayOf(1, 3, 4, 4)[s.variant]
        else -> 3
    }

    /** Counts as "info" only: internal bookkeeping features no player can use. */
    private val info = setOf("pointTotal", "partTotal")

    fun difficulty(s: OddSpec, shortcuts: List<String>, cat: Int): OddDifficulty {
        val otherCats = shortcuts.filter { it !in info }.mapNotNull { OddFeatures.byId[it]?.cat }.filter { it != cat }.toSet().size
        val vary = (if (s.vary and VARY_TURN != 0) 1 else 0) + (if (s.vary and VARY_SIZE != 0) 1 else 0) + (if (s.col > 0) 1 else 0)
        val distract = if (vary >= 2) 1 else 0
        val penalty = if (otherCats >= 4) 1 else 0
        val b = base(s)
        return OddDifficulty((b + s.hard + distract - penalty).coerceIn(1, 5), b, s.hard, distract, penalty)
    }
}
