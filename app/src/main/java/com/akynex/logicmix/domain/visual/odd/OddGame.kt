package com.akynex.logicmix.domain.visual.odd

import com.akynex.logicmix.domain.hint.HintDenial
import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.hint.HintRequest

/**
 * What a hint reveals, never the answer: step 1 the category of the deciding property, step 2 which kind of property it is,
 * step 3 which parts of the figures to compare ([focus] is a mask of FOCUS_* parts; all four figures are highlighted alike).
 */
data class OddHint(val level: Int, val cat: Int, val group: Int?, val focus: Int?)

/**
 * One Odd One Out task being played (debug test mode only). Immutable: every action returns a new game, or null when it is illegal.
 * Hints only count up: [restart] clears wrong picks but keeps spent hints, and [restore] cannot lower them.
 */
class OddGame private constructor(
    val task: OddTask, val wrong: Set<Int>, val hintsUsed: Int, val solved: Boolean, val denial: HintDenial? = null,
) {
    val lastHint: OddHint? get() = if (hintsUsed == 0) null else hintAt(hintsUsed)

    fun choose(option: Int): OddGame? {
        if (solved || option !in 0..3 || option in wrong) return null
        return if (option == task.answer) OddGame(task, wrong, hintsUsed, true) else OddGame(task, wrong + option, hintsUsed, false)
    }

    /** Spends a hint only when one is actually delivered; a denied request changes nothing but [denial]. */
    fun hint(permit: HintPermit = HintPermit.Local): OddGame {
        if (solved) return OddGame(task, wrong, hintsUsed, solved, HintDenial.SOLVED)
        if (hintsUsed >= HintPolicy.DEFAULT_MAX) return OddGame(task, wrong, hintsUsed, solved, HintDenial.LIMIT)
        if (!permit.allow(HintRequest(task.id, hintsUsed + 1))) return OddGame(task, wrong, hintsUsed, solved, HintDenial.NOT_PERMITTED)
        return OddGame(task, wrong, hintsUsed + 1, solved)
    }

    fun restart(): OddGame = if (solved) this else OddGame(task, emptySet(), hintsUsed, false)

    private fun hintAt(level: Int) = OddHint(level, task.cat, if (level >= 2) task.group else null, if (level >= 3) task.focus else null)

    /** The rule to explain after solving; derived from the model, with the common and the odd value in [OddRule.a] and [OddRule.b]. */
    fun explanation(): OddRule = task.rule

    fun encode(): String = "$VERSION|${task.id}|$hintsUsed|${if (solved) 1 else 0}|${wrong.sorted().joinToString("")}"

    companion object {
        const val VERSION = "od1"

        fun start(task: OddTask) = OddGame(task, emptySet(), 0, false)

        fun restore(task: OddTask, raw: String?): OddGame? {
            val p = raw?.split("|") ?: return null
            if (p.size != 5 || p[0] != VERSION || p[1] != task.id) return null
            val h = p[2].toIntOrNull()?.takeIf { it in 0..HintPolicy.DEFAULT_MAX } ?: return null
            val w = p[4].map { it.digitToIntOrNull() ?: return null }.toSet()
            if (w.any { it !in 0..3 || it == task.answer }) return null
            return OddGame(task, w, h, p[3] == "1")
        }
    }
}

/** Technical details for the debug panel only: seed, rule, per-figure property values, alternative-rule check and the difficulty estimate. */
object OddDebug {
    fun report(t: OddTask): String = buildString {
        appendLine("${t.id} seed=${t.seed} kind=${t.spec.family} style=${t.spec.style} attempt=${t.attempt}")
        appendLine("rule=${t.rule.kind} (${t.rule.a},${t.rule.b}) feature=${t.feature} answer=${"ABCD"[t.answer]}")
        appendLine("difficulty est=${t.difficulty.level} (base ${t.difficulty.base}, hard ${t.difficulty.hard}, distract ${t.difficulty.distract}, penalty ${t.difficulty.penalty})")
        appendLine("alt-rule check: ${OddFeatures.all.size} rules scanned, no other figure is singled out; shortcuts: ${t.shortcuts.ifEmpty { listOf("none") }.joinToString()}")
        for (f in OddFeatures.all) {
            val v = f.values(t.figs)
            if (v.distinct().size > 1 || f.id == t.feature) appendLine("${f.id}: ${v.joinToString(" | ")}  ->  ${f.isolates(t.figs).let { if (it < 0) "-" else "ABCD"[it].toString() }}")
        }
    }
}
