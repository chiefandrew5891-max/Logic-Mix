package com.akynex.logicmix.domain.visual.key

import com.akynex.logicmix.domain.hint.HintDenial
import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.hint.HintRequest
import com.akynex.logicmix.domain.visual.comp.P
import com.akynex.logicmix.domain.visual.comp.Region

/**
 * Hints never name an option. 1: the view direction and whether the key may be turned; 2: a marker on the most prominent feature of the lock;
 * 3: the lock outline after the view and half of the turn (a ghost to compare the keys with, not a finished picture of the right key).
 */
class KeyHint(val level: Int, val view: KeyView?, val marker: P?, val ghost: Region?)

/** One Keyhole V2 task being played (debug test mode only). Immutable: every action returns a new game, or null when it is illegal. */
class KeyGame private constructor(
    val task: KeyTask, val wrong: Set<Int>, val hintsUsed: Int, val solved: Boolean, val denial: HintDenial? = null,
) {
    val lastHint: KeyHint? get() = if (hintsUsed == 0) null else KeyHint(
        hintsUsed, task.spec.view,
        if (hintsUsed >= 2) KeyHints.marker(task) else null,
        if (hintsUsed >= 3) KeyHints.ghost(task) else null,
    )

    /** Keyhole V3 gives two attempts per task; V2 stays unlimited. */
    val limited: Boolean get() = KeyV3Catalog.isV3(task)
    val attemptsLeft: Int get() = if (!limited) Int.MAX_VALUE else (MAX_ATTEMPTS - wrong.size).coerceAtLeast(0)
    val lost: Boolean get() = limited && !solved && wrong.size >= MAX_ATTEMPTS

    /** Reward tier of a finished task: 1.0 first try, [SECOND_TRY_REWARD] second try, 0 when lost. Only data: debug mode applies nothing to real progress. */
    val rewardFactor: Double get() = when { lost -> 0.0; !solved -> 0.0; wrong.isEmpty() -> 1.0; else -> SECOND_TRY_REWARD }

    fun choose(option: Int): KeyGame? {
        if (lost || solved || option !in task.options.indices || option in wrong) return null
        return if (option == task.answer) KeyGame(task, wrong, hintsUsed, true) else KeyGame(task, wrong + option, hintsUsed, false)
    }

    /** Spends a hint only when one is actually delivered; a denied request changes nothing but [denial]. */
    fun hint(permit: HintPermit = HintPermit.Local): KeyGame {
        if (solved) return KeyGame(task, wrong, hintsUsed, solved, HintDenial.SOLVED)
        if (hintsUsed >= HintPolicy.DEFAULT_MAX) return KeyGame(task, wrong, hintsUsed, solved, HintDenial.LIMIT)
        if (!permit.allow(HintRequest(task.id, hintsUsed + 1))) return KeyGame(task, wrong, hintsUsed, solved, HintDenial.NOT_PERMITTED)
        return KeyGame(task, wrong, hintsUsed + 1, solved)
    }

    fun restart(): KeyGame = if (solved || limited) this else KeyGame(task, emptySet(), hintsUsed, false)

    fun encode(): String = "$VERSION|${task.id}|$hintsUsed|${if (solved) 1 else 0}|${wrong.sorted().joinToString("")}"

    companion object {
        const val VERSION = "ky1"
        const val MAX_ATTEMPTS = 2
        const val SECOND_TRY_REWARD = 0.5

        fun start(task: KeyTask) = KeyGame(task, emptySet(), 0, false)

        fun restore(task: KeyTask, raw: String?): KeyGame? {
            val p = raw?.split("|") ?: return null
            if (p.size != 5 || p[0] != VERSION || p[1] != task.id) return null
            val h = p[2].toIntOrNull()?.takeIf { it in 0..HintPolicy.DEFAULT_MAX } ?: return null
            val w = p[4].map { it.digitToIntOrNull() ?: return null }.toSet()
            if (w.any { it !in task.options.indices || it == task.answer }) return null
            return KeyGame(task, w, h, p[3] == "1")
        }
    }
}

object KeyHints {
    /** The contour point of the lock farthest from its centre: the most prominent tooth or lobe. */
    fun marker(t: KeyTask): P = t.hole.rings[0].maxByOrNull { Math.hypot(it.x - KeyGeom.C, it.y - KeyGeom.C) }!!

    fun ghost(t: KeyTask): Region = KeyTransform.shown(t.hole, t.spec.view, t.spec.angle / 2)
}

/** Technical details for tests and the technical catalog only; never shown to the player. */
object KeyDebug {
    fun explain(s: KeySpec): String {
        val v = if (s.view == KeyView.BACK) "the keys are seen from the handle, so each picture is the lock outline mirrored left-right" else "the keys are seen from the tip, same view as the lock"
        val a = if (s.angle == 0.0) "no turn" else "then turned %.0f degrees clockwise (free physical turn)".format(s.angle)
        return "$v; $a"
    }

    fun report(t: KeyTask): String = buildString {
        appendLine("${t.id} profile=${t.profile.id} (${t.profile.def.name}) level=${t.level} seed=${t.seed} attempt=${t.attempt}")
        appendLine(explain(t.spec))
        appendLine("answer=${t.answer + 1}")
        t.options.forEachIndexed { i, o ->
            if (o.reason != null) appendLine("${i + 1}: ${o.reason.kind} (${o.reason.detail}) dev=%.2f".format(KeyGeom.dev(t.hole, KeyTransform.undo(o.shown, t.spec.view, t.spec.angle)).hd))
        }
        appendLine("difficulty est=${t.difficulty.level} score=%.2f nearest=%.2f (model estimate, not human calibration)".format(t.difficulty.score, t.difficulty.nearest))
    }
}
