package com.akynex.logicmix.domain.visual.silhouette

import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.visual.x.SearchBudget
import com.akynex.logicmix.domain.visual.x.VxHint
import com.akynex.logicmix.domain.visual.x.VxSession

/**
 * What the screen holds: an immutable [VxSession] of one Silhouette task plus the hint currently shown ([shown], display only).
 * Hints, undo and reset all live in the session, so nothing here can give a spent hint back. Every action returns a new game or null if illegal.
 */
class SilGame(val puzzle: SilPuzzle, val session: VxSession<SilPuzzle, SilState, SilAct>, val shown: VxHint? = null, val lastHintFailed: Boolean = false) {
    val state: SilState get() = session.state
    val solved: Boolean get() = session.solved
    val hintsUsed: Int get() = session.hintsUsed
    val canUndo: Boolean get() = session.canUndo
    val placedCount: Int get() = state.pos.count { it != null }

    private fun act(a: SilAct): SilGame? = session.apply(a)?.let { SilGame(puzzle, it) }

    fun place(i: Int, x: Double, y: Double) = act(SilAct.Place(i, Math.round(x * 1000).toInt(), Math.round(y * 1000).toInt()))
    fun pick(i: Int) = act(SilAct.Pick(i))
    fun turn(i: Int, dir: Int = 1) = act(SilAct.Turn(i, dir))
    fun flip(i: Int) = act(SilAct.Flip(i))
    fun undo() = session.undo()?.let { SilGame(puzzle, it) }

    /** Restart: only the board returns to the start, the spent hints stay spent. */
    fun reset() = session.reset()?.let { SilGame(puzzle, it) }

    /** Piece [i] sits exactly on a slot (display of the "locked" state); a free piece is never locked. */
    fun locked(i: Int) = SilRules.slotOf(puzzle, state, i) != null

    /** Cheap; a failed or cancelled request spends nothing. Call off the main thread when a budget is given. */
    fun hint(budget: SearchBudget? = null): SilGame {
        val r = session.requestHint(HintPermit.Local, budget)
        @Suppress("UNCHECKED_CAST")
        val next = r.session as VxSession<SilPuzzle, SilState, SilAct>
        val h = r.hint
        return if (h == null) SilGame(puzzle, next, null, true) else SilGame(puzzle, next, h)
    }

    companion object {
        fun start(p: SilPuzzle) = SilGame(p, SilGen.newSession(p))
        fun restore(p: SilPuzzle, raw: String?): SilGame? = SilGen.restore(p, raw)?.let { SilGame(p, it) }
    }
}
