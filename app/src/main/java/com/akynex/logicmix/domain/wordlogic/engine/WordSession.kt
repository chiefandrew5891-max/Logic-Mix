package com.akynex.logicmix.domain.wordlogic.engine

/**
 * One play-through of a puzzle: the single source of truth for the board. Immutable; every change returns a new
 * session with a higher [revision], so Compose/StateFlow observers always see a distinct value (the reason for the
 * Number Logic "tap registered but nothing happened" defects was state that was not observable or went stale).
 *
 * The chain is: user action -> view model calls [act] on the *current* session -> mechanic validates ->
 * new session (state + history + revision) -> published through one StateFlow -> UI re-renders.
 */
class WordSession<P : WordPuzzle, S, A>(
    val puzzle: P,
    private val mechanic: WordMechanic<P, S, A>,
    val state: S,
    private val history: List<S> = emptyList(),
    val hintsUsed: Int = 0,
    val hintLevel: Int = 0,
    val revision: Long = 0,
    /** Reason of the last refused action, or null; reset by every accepted action. */
    val lastRejection: String? = null,
) {
    val solved: Boolean get() = mechanic.isSolved(puzzle, state)
    val canUndo: Boolean get() = history.isNotEmpty()

    private fun next(
        state: S = this.state, history: List<S> = this.history, hintsUsed: Int = this.hintsUsed,
        hintLevel: Int = this.hintLevel, rejection: String? = null,
    ) = WordSession(puzzle, mechanic, state, history, hintsUsed, hintLevel, revision + 1, rejection)

    fun act(action: A): WordSession<P, S, A> {
        if (solved) return this
        return when (val r = mechanic.apply(puzzle, state, action)) {
            is Outcome.Applied -> if (r.state == state) this else next(state = r.state, history = (history + state).takeLast(MAX_HISTORY))
            is Outcome.Rejected -> next(rejection = r.code)
        }
    }

    fun undo(): WordSession<P, S, A> =
        if (solved || history.isEmpty()) this else next(state = history.last(), history = history.dropLast(1))

    /** Back to the initial board. The hint counter is kept so Reset cannot be used to earn a no-hint bonus. */
    fun reset(): WordSession<P, S, A> =
        if (solved) this else next(state = mechanic.initial(puzzle), history = emptyList(), hintLevel = 0)

    /** Returns the next hint (level 1, 2, then 3 repeatedly). The board itself is never modified by a hint. */
    fun requestHint(): Pair<WordSession<P, S, A>, Hint?> {
        if (solved) return this to null
        val level = (hintLevel + 1).coerceAtMost(3)
        val hint = mechanic.hint(puzzle, state, level)
        return next(hintsUsed = hintsUsed + 1, hintLevel = level) to hint
    }

    fun encode(): String = Enc.pack(listOf(FORMAT, puzzle.id, hintsUsed.toString(), hintLevel.toString(), mechanic.encode(state)))

    companion object {
        private const val FORMAT = "ws1"
        const val MAX_HISTORY = 200

        fun <P : WordPuzzle, S, A> start(puzzle: P, mechanic: WordMechanic<P, S, A>): WordSession<P, S, A> =
            WordSession(puzzle, mechanic, mechanic.initial(puzzle))

        /** Damaged, foreign or outdated data yields a fresh session; a saved session never carries over to another puzzle id. */
        fun <P : WordPuzzle, S, A> restore(puzzle: P, mechanic: WordMechanic<P, S, A>, raw: String?): WordSession<P, S, A> {
            val parts = raw?.let { Enc.unpack(it) }
            if (parts == null || parts.size != 5 || parts[0] != FORMAT || parts[1] != puzzle.id) return start(puzzle, mechanic)
            return WordSession(
                puzzle, mechanic, mechanic.decode(puzzle, parts[4]),
                hintsUsed = parts[2].toIntOrNull()?.coerceAtLeast(0) ?: 0,
                hintLevel = (parts[3].toIntOrNull() ?: 0).coerceIn(0, 3),
            )
        }
    }
}
