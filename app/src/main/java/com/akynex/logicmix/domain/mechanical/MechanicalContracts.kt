package com.akynex.logicmix.domain.mechanical

/** Result of looking at a state of an interactive puzzle. */
enum class MechanicalOutcome { IN_PROGRESS, WON, LOST }

/**
 * Contract of one interactive mechanic: Initial State -> Player Action -> State Transition -> Validation -> Updated State.
 * [Task] is the immutable assignment, [State] the mathematical state and [Action] a player command. All three are
 * chosen by the mechanic; none of them may depend on screen pixels, and the outcome is decided only by [outcome].
 */
interface MechanicalPuzzle<Task, State, Action> {
    val mechanicId: String
    fun initialState(task: Task): State

    /** Whether [action] may be applied to [state] under the rules of this mechanic. */
    fun isLegal(task: Task, state: State, action: Action): Boolean

    /** Applies a legal action; called only after [isLegal] returned true. */
    fun apply(task: Task, state: State, action: Action): State
    fun outcome(task: Task, state: State): MechanicalOutcome

    /** A useful next action for the current state, or null when the mechanic offers none. Never read from a stored solution path. */
    fun hint(task: Task, state: State): Action? = null
}

/** Versioned text form of a state, so a session can be saved and restored without storing screen coordinates. */
interface MechanicalStateCodec<State> {
    val version: Int
    fun encode(state: State): String

    /** Null when the stored form is unreadable or from an unsupported version. */
    fun decode(version: Int, raw: String): State?
}

/** Identity of a generated task: enough to reproduce it. */
data class MechanicalTaskRef(
    val mechanicId: String,
    val taskId: String,
    val seed: Long,
    val generatorVersion: Int,
    val difficulty: Int,
)

/** Deterministic local generator: the same (difficulty, seed, version) always yields the same task. No network, no Firebase. */
interface MechanicalGenerator<Task> {
    val mechanicId: String
    val generatorVersion: Int
    fun generate(difficulty: Int, seed: Long): Task
}

/**
 * Independent verification of a task, separate from the generator that made it and from any stored solution path.
 * Several different action sequences may be correct; uniqueness is required only where a mechanic's rules demand it.
 */
interface MechanicalTaskVerifier<Task> {
    /** Problems with the assignment itself (empty = the task is well formed). */
    fun problems(task: Task): List<String>
    fun hasSolution(task: Task): Boolean
    fun fitsDifficulty(task: Task, difficulty: Int): Boolean

    /** Stable text used to detect repeated tasks. */
    fun fingerprint(task: Task): String
}

/** Result of one attempted player action. */
enum class MechanicalMoveResult { APPLIED, REJECTED, FINISHED }

/** Saved form of a session; the state is the codec's text, never pixel positions. */
data class MechanicalSnapshot(
    val ref: MechanicalTaskRef,
    val stateVersion: Int,
    val state: String,
    val hintsUsed: Int,
    val attemptsUsed: Int,
)

/**
 * Pure session around one task. Player actions never spend attempts or hints by themselves: the counters change only
 * through [useHint] and [registerAttempt], which each mechanic calls when its own rules say so.
 */
class MechanicalSession<Task, State, Action>(
    private val puzzle: MechanicalPuzzle<Task, State, Action>,
    private val codec: MechanicalStateCodec<State>,
    val ref: MechanicalTaskRef,
    val task: Task,
    restored: State? = null,
    hintsUsed: Int = 0,
    attemptsUsed: Int = 0,
) {
    private val history = ArrayDeque<State>()
    var state: State = restored ?: puzzle.initialState(task)
        private set
    var hintsUsed: Int = hintsUsed
        private set
    var attemptsUsed: Int = attemptsUsed
        private set

    val outcome: MechanicalOutcome get() = puzzle.outcome(task, state)
    val canUndo: Boolean get() = history.isNotEmpty()

    fun perform(action: Action): MechanicalMoveResult {
        if (outcome != MechanicalOutcome.IN_PROGRESS) return MechanicalMoveResult.FINISHED
        if (!puzzle.isLegal(task, state, action)) return MechanicalMoveResult.REJECTED
        history.addLast(state)
        state = puzzle.apply(task, state, action)
        return MechanicalMoveResult.APPLIED
    }

    fun undo(): Boolean {
        if (history.isEmpty() || outcome == MechanicalOutcome.WON) return false
        state = history.removeLast()
        return true
    }

    /** Back to the initial state of the same task; hints and attempts already spent stay spent. */
    fun restart() {
        history.clear()
        state = puzzle.initialState(task)
    }

    fun useHint(): Action? = puzzle.hint(task, state)?.also { hintsUsed++ }
    fun registerAttempt() { attemptsUsed++ }

    fun snapshot() = MechanicalSnapshot(ref, codec.version, codec.encode(state), hintsUsed, attemptsUsed)

    companion object {
        /** Null when the snapshot belongs to another mechanic or its state cannot be read. */
        fun <Task, State, Action> restore(
            puzzle: MechanicalPuzzle<Task, State, Action>,
            codec: MechanicalStateCodec<State>,
            task: Task,
            snapshot: MechanicalSnapshot,
        ): MechanicalSession<Task, State, Action>? {
            if (snapshot.ref.mechanicId != puzzle.mechanicId) return null
            val state = codec.decode(snapshot.stateVersion, snapshot.state) ?: return null
            return MechanicalSession(puzzle, codec, snapshot.ref, task, state, snapshot.hintsUsed, snapshot.attemptsUsed)
        }
    }
}
