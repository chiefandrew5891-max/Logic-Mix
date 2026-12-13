package com.akynex.logicmix.domain.visual.dissect

import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.visual.x.Pl
import com.akynex.logicmix.domain.visual.x.Pt
import com.akynex.logicmix.domain.visual.x.SearchBudget
import com.akynex.logicmix.domain.visual.x.VxHint
import com.akynex.logicmix.domain.visual.x.VxSession

/**
 * What the screen holds: an immutable [VxSession] of one Dissection task plus the hint currently shown ([shown], display only).
 * Hints, undo and reset all live in the session, so nothing here can give a spent hint back. Every action returns a new game or null if illegal.
 */
class DissectGame(val puzzle: DissectPuzzle, val session: VxSession<DissectPuzzle, DState, DAct>, val shown: VxHint? = null, val lastHintFailed: Boolean = false) {
    val state: DState get() = session.state
    val solved: Boolean get() = session.solved
    val assembling: Boolean get() = state.assembling
    val hintsUsed: Int get() = session.hintsUsed
    val canUndo: Boolean get() = session.canUndo
    val cutsLeft: Int get() = puzzle.maxCuts - state.cuts.size
    val canCutMore: Boolean get() = !assembling && cutsLeft > 0

    /** Pieces that are still in the free area. */
    val free: List<Int> get() = state.pieces.indices.filter { it !in state.placed }

    private fun act(a: DAct): DissectGame? = session.apply(a)?.let { DissectGame(puzzle, it) }

    fun cut(piece: Int, a: Pt, b: Pt) = act(DAct.Cut(piece, a, b))
    fun finishCutting() = act(DAct.Finish)
    fun backToCutting() = act(DAct.Back)
    fun place(piece: Int, pl: Pl) = act(DAct.Place(piece, pl))
    fun pickUp(piece: Int) = act(DAct.Remove(piece))
    fun turn(piece: Int, rot: Int, flip: Boolean) = act(DAct.Turn(piece, rot, flip))
    fun undo() = session.undo()?.let { DissectGame(puzzle, it) }

    /** Restart: only the board returns to the start, the spent hints stay spent. */
    fun reset() = session.reset()?.let { DissectGame(puzzle, it) }

    fun checkCut(piece: Int, a: Pt, b: Pt) = DissectRules.checkCut(puzzle, state, piece, a, b)

    /** Runs the (bounded) hint search; call off the main thread. A failed or cancelled search spends nothing. */
    fun hint(budget: SearchBudget = DissectRules.defaultBudget()): DissectGame {
        val r = session.requestHint(HintPermit.Local, budget)
        @Suppress("UNCHECKED_CAST")
        val next = r.session as VxSession<DissectPuzzle, DState, DAct>
        val h = r.hint
        return if (h == null) DissectGame(puzzle, next, null, true) else DissectGame(puzzle, next, h)
    }

    companion object {
        fun start(p: DissectPuzzle) = DissectGame(p, DissectGen.newSession(p))
    }
}
