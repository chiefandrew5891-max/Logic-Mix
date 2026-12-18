package com.akynex.logicmix.domain.mechanical

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Test-only toy model (never in the catalog): reach exactly the target by adding 1 or 2; several paths win. */
private data class Toy(val target: Int)
private sealed class ToyAction(val step: Int) { object One : ToyAction(1); object Two : ToyAction(2) }

private object ToyPuzzle : MechanicalPuzzle<Toy, Int, ToyAction> {
    override val mechanicId = "toy"
    override fun initialState(task: Toy) = 0
    override fun isLegal(task: Toy, state: Int, action: ToyAction) = state + action.step <= task.target
    override fun apply(task: Toy, state: Int, action: ToyAction) = state + action.step
    override fun outcome(task: Toy, state: Int) = when {
        state == task.target -> MechanicalOutcome.WON
        state > task.target -> MechanicalOutcome.LOST
        else -> MechanicalOutcome.IN_PROGRESS
    }
    override fun hint(task: Toy, state: Int): ToyAction? = if (state < task.target) ToyAction.One else null
}

private object ToyCodec : MechanicalStateCodec<Int> {
    override val version = 2
    override fun encode(state: Int) = state.toString()
    override fun decode(version: Int, raw: String) = if (version == 2) raw.toIntOrNull() else null
}

class MechanicalContractsTest {
    private val ref = MechanicalTaskRef("toy", "t1", 42L, 1, 1)
    private fun session() = MechanicalSession(ToyPuzzle, ToyCodec, ref, Toy(4))

    @Test fun differentPathsReachTheSameWin() {
        val a = session(); listOf(ToyAction.One, ToyAction.One, ToyAction.Two).forEach { a.perform(it) }
        val b = session(); listOf(ToyAction.Two, ToyAction.Two).forEach { b.perform(it) }
        assertEquals(MechanicalOutcome.WON, a.outcome)
        assertEquals(MechanicalOutcome.WON, b.outcome)
    }

    @Test fun actionsSpendNeitherAttemptsNorHints() {
        val s = session(); s.perform(ToyAction.One); s.perform(ToyAction.One)
        assertEquals(0, s.attemptsUsed); assertEquals(0, s.hintsUsed)
    }

    @Test fun illegalAndFinishedActionsAreRejected() {
        val s = MechanicalSession(ToyPuzzle, ToyCodec, ref, Toy(1))
        assertEquals(MechanicalMoveResult.REJECTED, s.perform(ToyAction.Two))
        assertEquals(MechanicalMoveResult.APPLIED, s.perform(ToyAction.One))
        assertEquals(MechanicalMoveResult.FINISHED, s.perform(ToyAction.One))
    }

    @Test fun undoAndRestart() {
        val s = session(); s.perform(ToyAction.Two); s.perform(ToyAction.One)
        assertTrue(s.undo()); assertEquals(2, s.state)
        s.restart(); assertEquals(0, s.state); assertFalse(s.canUndo)
    }

    @Test fun hintCountsOnlyWhenUsed() {
        val s = session()
        assertNotNull(s.useHint()); assertEquals(1, s.hintsUsed)
    }

    @Test fun snapshotRoundTrips() {
        val s = session(); s.perform(ToyAction.Two); s.useHint(); s.registerAttempt()
        val back = MechanicalSession.restore(ToyPuzzle, ToyCodec, Toy(4), s.snapshot())!!
        assertEquals(2, back.state); assertEquals(1, back.hintsUsed); assertEquals(1, back.attemptsUsed)
    }

    @Test fun restoreRejectsForeignOrUnreadableSnapshots() {
        val snap = session().snapshot()
        assertNull(MechanicalSession.restore(ToyPuzzle, ToyCodec, Toy(4), snap.copy(stateVersion = 1)))
        assertNull(MechanicalSession.restore(ToyPuzzle, ToyCodec, Toy(4), snap.copy(ref = ref.copy(mechanicId = "other"))))
    }
}
