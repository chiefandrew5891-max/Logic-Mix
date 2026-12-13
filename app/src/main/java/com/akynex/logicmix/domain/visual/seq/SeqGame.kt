package com.akynex.logicmix.domain.visual.seq

import com.akynex.logicmix.domain.hint.HintDenial
import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.hint.HintRequest

/** What a hint reveals: step 1 the layer, step 2 also the kind of change, step 3 one full rule. Never the answer, and never more than one rule. */
data class SeqHint(val level: Int, val layer: Int, val category: String?, val rule: RuleDesc?)

/** Picture role of a layer for texts and highlighting: 0 outer, 1 middle, 2 centre. */
fun seqRole(layers: List<SeqLayer>, i: Int): Int = when {
    layers.size == 1 -> 0
    i == 0 -> 0
    layers[i].n == 1 && layers[i].r == 0 -> 2
    else -> 1
}

/**
 * One Sequence task being played (debug test mode only for now). Immutable: every action returns a new game, or null when it is illegal.
 * Hints are only ever counted up: [restart] clears the wrong picks but keeps the spent hints, and [restore] cannot lower them.
 */
class SeqGame private constructor(
    val task: SeqTask, val wrong: Set<Int>, val hintsUsed: Int, val solved: Boolean, val denial: HintDenial? = null,
) {
    val lastHint: SeqHint? get() = if (hintsUsed == 0) null else hintAt(hintsUsed)

    fun choose(option: Int): SeqGame? {
        if (solved || option !in 0..3 || option in wrong) return null
        return if (option == task.correct) SeqGame(task, wrong, hintsUsed, true) else SeqGame(task, wrong + option, hintsUsed, false)
    }

    /** Spends a hint only when one is actually delivered; a denied request changes nothing but [denial]. */
    fun hint(permit: HintPermit = HintPermit.Local): SeqGame {
        if (solved) return SeqGame(task, wrong, hintsUsed, solved, HintDenial.SOLVED)
        if (hintsUsed >= HintPolicy.DEFAULT_MAX) return SeqGame(task, wrong, hintsUsed, solved, HintDenial.LIMIT)
        if (!permit.allow(HintRequest(task.id, hintsUsed + 1))) return SeqGame(task, wrong, hintsUsed, solved, HintDenial.NOT_PERMITTED)
        return SeqGame(task, wrong, hintsUsed + 1, solved)
    }

    fun restart(): SeqGame = if (solved) this else SeqGame(task, emptySet(), hintsUsed, false)

    private fun hintAt(level: Int): SeqHint {
        val descs = task.model.rules.map { it.desc() }.filter { it.kind != "noop" }
        val d = descs[Math.floorMod(task.seed, descs.size.toLong()).toInt()]
        return SeqHint(level, d.layer, if (level >= 2) d.category else null, if (level >= 3) d else null)
    }

    /** The rules to explain after solving; always derived from the model. */
    fun explanation(): List<RuleDesc> = task.model.rules.map { it.desc() }.filter { it.kind != "noop" }

    fun encode(): String = "$VERSION|${task.id}|$hintsUsed|${if (solved) 1 else 0}|${wrong.sorted().joinToString("")}"

    companion object {
        /** Bump when the task model changes incompatibly; older saves (including the former hexagon Sequence) are then dropped. */
        const val VERSION = "sq2"

        fun start(task: SeqTask) = SeqGame(task, emptySet(), 0, false)

        fun restore(task: SeqTask, raw: String?): SeqGame? {
            val p = raw?.split("|") ?: return null
            if (p.size != 5 || p[0] != VERSION || p[1] != task.id) return null
            val h = p[2].toIntOrNull()?.takeIf { it in 0..HintPolicy.DEFAULT_MAX } ?: return null
            val w = p[4].map { it.digitToIntOrNull() ?: return null }.toSet()
            if (w.any { it !in 0..3 || it == task.correct }) return null
            return SeqGame(task, w, h, p[3] == "1")
        }
    }
}

/** Technical details shown only in the debug panel: seed, rules, per-picture parameters, why each wrong option is wrong, computed difficulty. */
object SeqDebug {
    fun layerLine(l: SeqLayer) = "${l.motif}#${l.form} n=${l.n} rot=${l.rot} spin=${l.spin} flip=${l.flip} size=${l.size} hollow=${l.hollow} mask=${Integer.toBinaryString(l.mask)} col=${l.colors.joinToString("")}"

    fun report(t: SeqTask): String = buildString {
        appendLine("${t.id} seed=${t.seed} tpl=${t.spec.template} fam=${t.spec.family}")
        appendLine("score=${t.difficulty.score} level=${t.difficulty.level} nearest=${t.difficulty.nearest}")
        t.model.rules.forEachIndexed { i, r -> appendLine("rule $i: ${r.desc()}") }
        t.model.states.forEachIndexed { s, st -> st.layers.forEachIndexed { i, l -> appendLine("S$s L$i ${layerLine(l)}") } }
        for (i in 0..3) appendLine("${"ABCD"[i]}: " + if (i == t.correct) "correct" else t.distractors[i]!!.let { "${it.kind} (rule ${it.rule})" })
    }
}
