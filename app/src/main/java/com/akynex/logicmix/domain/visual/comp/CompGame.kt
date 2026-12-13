package com.akynex.logicmix.domain.visual.comp

import com.akynex.logicmix.domain.hint.HintDenial
import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.hint.HintRequest

/** Hints never name an option. 1: what the operations in this task mean and in which order they run; 2: the overlap of the first two shapes; 3: the result of the first step. */
data class CompHint(val level: Int, val ops: Set<CompOp>, val ordered: Boolean)

/**
 * One Composition task being played (debug test mode only). Immutable: every action returns a new game, or null when it is illegal.
 * Hints only count up: [restart] clears wrong picks but keeps spent hints, and [restore] cannot lower them.
 */
class CompGame private constructor(
    val task: CompTask, val wrong: Set<Int>, val hintsUsed: Int, val solved: Boolean, val denial: HintDenial? = null,
) {
    val lastHint: CompHint? get() = if (hintsUsed == 0) null else CompHint(hintsUsed, CompExpr.ops(task.expr), CompExpr.opCount(task.expr) > 1)

    fun choose(option: Int): CompGame? {
        if (solved || option !in 0..3 || option in wrong) return null
        return if (option == task.answer) CompGame(task, wrong, hintsUsed, true) else CompGame(task, wrong + option, hintsUsed, false)
    }

    /** Spends a hint only when one is actually delivered; a denied request changes nothing but [denial]. */
    fun hint(permit: HintPermit = HintPermit.Local): CompGame {
        if (solved) return CompGame(task, wrong, hintsUsed, solved, HintDenial.SOLVED)
        if (hintsUsed >= HintPolicy.DEFAULT_MAX) return CompGame(task, wrong, hintsUsed, solved, HintDenial.LIMIT)
        if (!permit.allow(HintRequest(task.id, hintsUsed + 1))) return CompGame(task, wrong, hintsUsed, solved, HintDenial.NOT_PERMITTED)
        return CompGame(task, wrong, hintsUsed + 1, solved)
    }

    fun restart(): CompGame = if (solved) this else CompGame(task, emptySet(), hintsUsed, false)

    fun encode(): String = "$VERSION|${task.id}|$hintsUsed|${if (solved) 1 else 0}|${wrong.sorted().joinToString("")}"

    companion object {
        const val VERSION = "cp1"

        fun start(task: CompTask) = CompGame(task, emptySet(), 0, false)

        fun restore(task: CompTask, raw: String?): CompGame? {
            val p = raw?.split("|") ?: return null
            if (p.size != 5 || p[0] != VERSION || p[1] != task.id) return null
            val h = p[2].toIntOrNull()?.takeIf { it in 0..HintPolicy.DEFAULT_MAX } ?: return null
            val w = p[4].map { it.digitToIntOrNull() ?: return null }.toSet()
            if (w.any { it !in 0..3 || it == task.answer }) return null
            return CompGame(task, w, h, p[3] == "1")
        }
    }
}

/** Technical details for the debug panel only. */
object CompDebug {
    fun report(t: CompTask): String = buildString {
        appendLine("${t.id} seed=${t.seed} attempt=${t.attempt} level=${t.level}")
        appendLine("expr=${CompExpr.text(t.expr)}  operands=" + t.operands.joinToString { "${it.label}:${it.kind}" })
        appendLine("transforms=" + CompExpr.leaves(t.expr).filter { it.rot != 0 || it.mirror }.joinToString { CompExpr.text(it) }.ifEmpty { "none" })
        t.steps.forEachIndexed { i, s -> appendLine("step ${i + 1}: ${CompExpr.text(s.expr)} area=${"%.0f".format(s.region.area)} rings=${s.region.rings.size}") }
        appendLine("answer=${(t.answer + 1)} area=${"%.0f".format(t.correct.area)}")
        t.options.forEachIndexed { i, o -> if (i != t.answer) appendLine("${(i + 1)}: ${o.reason!!.kind} (${o.reason.detail}) diff=${"%.0f".format(CompGeom.diffArea(o.region, t.correct))}") }
        appendLine("difficulty est=${t.difficulty.level} score=${"%.2f".format(t.difficulty.score)} nearest=${"%.0f".format(t.difficulty.nearest)} (model estimate, not human calibration)")
    }
}
