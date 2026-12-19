package com.akynex.logicmix.domain.mechanical.gear

import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.hint.HintRequest
import com.akynex.logicmix.domain.mechanical.MechanicalMoveResult
import com.akynex.logicmix.domain.mechanical.MechanicalOutcome
import com.akynex.logicmix.domain.mechanical.MechanicalSession
import com.akynex.logicmix.domain.mechanical.MechanicalSnapshot
import com.akynex.logicmix.domain.progression.Progression

enum class GearStatus { PLAYING, SOLVED, LOST }

/** Result of the player's explicit answer. Only [WRONG] and [LOST] cost an attempt. */
enum class GearVerdict { SOLVED, WRONG, LOST, NOTHING, UNCHANGED, LOCKED }

/**
 * One play of a Gear Mechanism task under the common LogicMIX rules: two attempts, three hints, one result.
 * Placing, removing, undoing, restarting and running the mechanism are free experiments; an attempt is spent only by
 * [check], and a configuration that was already judged wrong is not judged (and charged) again until it changes.
 */
class GearGame private constructor(
    val task: GearTask,
    private val session: MechanicalSession<GearTask, GearState, GearAction>,
    attemptsUsed: Int,
    private var wrongKey: String?,
) {
    constructor(task: GearTask) : this(task, newSession(task), 0, null)

    var attemptsUsed: Int = attemptsUsed
        private set

    val state: GearState get() = session.state
    val hintsUsed: Int get() = session.hintsUsed
    val attemptsLeft: Int get() = (MAX_ATTEMPTS - attemptsUsed).coerceAtLeast(0)
    val canUndo: Boolean get() = session.canUndo && !locked

    val status: GearStatus
        get() = when {
            session.outcome == MechanicalOutcome.WON -> GearStatus.SOLVED
            attemptsUsed >= MAX_ATTEMPTS -> GearStatus.LOST
            else -> GearStatus.PLAYING
        }
    val locked: Boolean get() = status != GearStatus.PLAYING

    private fun key(placed: Map<Int, String>) = placed.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" }

    /** Moving pieces is allowed any number of times, but never after the task is finished. */
    fun place(pieceId: String, axleId: Int): Boolean {
        if (locked || !GearPhysics.canPlace(task, state.placed - axleId, pieceId, axleId)) return false
        if (axleId in state.placed) session.perform(GearAction.Remove(axleId))
        return session.perform(GearAction.Place(pieceId, axleId)) == MechanicalMoveResult.APPLIED
    }

    fun remove(axleId: Int): Boolean = !locked && session.perform(GearAction.Remove(axleId)) == MechanicalMoveResult.APPLIED

    fun run(): Boolean = !locked && state.placed.isNotEmpty() && session.perform(GearAction.Start) == MechanicalMoveResult.APPLIED
    fun stop(): Boolean = !locked && session.perform(GearAction.Stop) == MechanicalMoveResult.APPLIED
    fun undo(): Boolean = !locked && session.undo()

    /** Clears the board; spent hints and attempts stay spent. */
    fun restart() {
        if (!locked) session.restart()
    }

    fun check(): GearVerdict {
        if (locked) return GearVerdict.LOCKED
        if (state.placed.isEmpty()) return GearVerdict.NOTHING
        if (GearPhysics.evaluate(task, state.placed).solved) {
            session.perform(GearAction.Check)
            wrongKey = null
            return GearVerdict.SOLVED
        }
        val k = key(state.placed)
        if (k == wrongKey) return GearVerdict.UNCHANGED
        wrongKey = k
        attemptsUsed++
        return if (attemptsUsed >= MAX_ATTEMPTS) GearVerdict.LOST else GearVerdict.WRONG
    }

    /** Next useful action from the local solver, limited by the shared hint policy; null when there is none or no hints are left. */
    fun hint(): GearAction? {
        if (locked || HintPolicy.left(hintsUsed) <= 0) return null
        if (!HintPermit.Local.allow(HintRequest(task.ref.taskId, hintsUsed + 1))) return null
        return session.useHint()
    }

    /** Compact text for saving across recreation of the screen. */
    fun save(): String = listOf(attemptsUsed, hintsUsed, wrongKey.orEmpty(), GearStateCodec.encode(state)).joinToString("#")

    companion object {
        const val MAX_ATTEMPTS = 2

        private fun newSession(task: GearTask) = MechanicalSession(GearPuzzle, GearStateCodec, task.ref, task)

        fun restore(task: GearTask, raw: String): GearGame? {
            val p = raw.split("#", limit = 4)
            if (p.size != 4) return null
            val attempts = p[0].toIntOrNull()?.coerceIn(0, MAX_ATTEMPTS) ?: return null
            val hints = p[1].toIntOrNull()?.coerceIn(0, HintPolicy.DEFAULT_MAX) ?: return null
            val snap = MechanicalSnapshot(task.ref, GearStateCodec.version, p[3], hints, attempts)
            val session = MechanicalSession.restore(GearPuzzle, GearStateCodec, task, snap) ?: return null
            return GearGame(task, session, attempts, p[2].ifEmpty { null })
        }
    }
}

/**
 * Debug Test Mode reward ledger: shows what the real economy would pay (same formula as Progression) without touching any
 * stored progress, and pays each task id once per process like the real once-per-puzzle rule.
 */
object GearTestLedger {
    private val paid = HashMap<String, Int>()

    /** Tier 0..2 of the shared XP table for difficulty D1..D5. */
    fun tier(difficulty: Int): Int = when (difficulty) { 1, 2 -> 0; 3, 4 -> 1; else -> 2 }

    @Synchronized
    fun award(taskId: String, difficulty: Int, hintsUsed: Int): Int {
        if (taskId in paid) return 0
        val xp = Progression.awardFor(null, tier(difficulty), hintsUsed).total
        paid[taskId] = xp
        return xp
    }

    /** What the task paid in this process (0 if not solved yet); lets a recreated screen show the same amount. */
    @Synchronized
    fun amount(taskId: String): Int = paid[taskId] ?: 0

    @Synchronized
    fun clear() = paid.clear()
}
