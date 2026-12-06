package com.akynex.logicmix.domain.wordlogic.engine

// HintDenial, HintRequest and HintPermit moved to the shared domain.hint package (Stage 5B); the aliases keep Word Logic source-compatible.
typealias HintDenial = com.akynex.logicmix.domain.hint.HintDenial
typealias HintRequest = com.akynex.logicmix.domain.hint.HintRequest
typealias HintPermit = com.akynex.logicmix.domain.hint.HintPermit

/** Result of one request: [hint] is set when something is to be shown, [charged] tells whether the allowance was spent. */
class HintAttempt<P : WordPuzzle, S, A>(
    val session: WordSession<P, S, A>,
    val hint: Hint?,
    val charged: Boolean,
    val denial: HintDenial?,
)

/**
 * One play-through of a puzzle: the single source of truth for the board. Immutable; every change returns a new
 * session with a higher [revision], so Compose/StateFlow observers always see a distinct value.
 *
 * Hints: at most [MAX_HINTS] per session, enforced here. The allowance is spent only together with publishing a new,
 * non-empty hint (stored in [issued], persisted with the save), so undo, reset, restart or a theme change cannot restore it.
 */
class WordSession<P : WordPuzzle, S, A>(
    val puzzle: P,
    private val mechanic: WordMechanic<P, S, A>,
    val state: S,
    private val history: List<S> = emptyList(),
    val issued: List<Hint> = emptyList(),
    val revision: Long = 0,
    /** Reason of the last refused action, or null; reset by every accepted action. */
    val lastRejection: String? = null,
) {
    val solved: Boolean get() = mechanic.isSolved(puzzle, state)
    val canUndo: Boolean get() = history.isNotEmpty()
    val hintsUsed: Int get() = issued.size
    val hintsLeft: Int get() = (MAX_HINTS - issued.size).coerceAtLeast(0)

    private fun next(
        state: S = this.state, history: List<S> = this.history, issued: List<Hint> = this.issued, rejection: String? = null,
    ) = WordSession(puzzle, mechanic, state, history, issued, revision + 1, rejection)

    fun act(action: A): WordSession<P, S, A> {
        if (solved) return this
        return when (val r = mechanic.apply(puzzle, state, action)) {
            is Outcome.Applied -> if (r.state == state) this else next(state = r.state, history = (history + state).takeLast(MAX_HISTORY))
            is Outcome.Rejected -> next(rejection = r.code)
        }
    }

    fun undo(): WordSession<P, S, A> =
        if (solved || history.isEmpty()) this else next(state = history.last(), history = history.dropLast(1))

    /** Back to the initial board. Issued hints are kept, so Reset cannot refill the allowance or earn a no-hint bonus. */
    fun reset(): WordSession<P, S, A> =
        if (solved) this else next(state = mechanic.initial(puzzle), history = emptyList())

    /**
     * Request -> availability -> prepare -> permit -> publish. The caller publishes [HintAttempt.session] and shows
     * [HintAttempt.hint]; the board is never modified. Info notes ("all correct so far", "go back") are shown free.
     */
    fun requestHint(permit: HintPermit = HintPermit.Local): HintAttempt<P, S, A> {
        if (solved) return HintAttempt(this, null, false, HintDenial.SOLVED)
        if (issued.size >= MAX_HINTS) return HintAttempt(this, null, false, HintDenial.LIMIT)
        val level = issued.size + 1
        val hint = runCatching { mechanic.hint(puzzle, state, level) }.getOrNull()
        if (hint == null || hint.key.isBlank() || hint.level != level) return HintAttempt(this, null, false, HintDenial.NOTHING_USEFUL)
        if (hint.isInfo) return HintAttempt(this, hint, false, null)
        if (issued.any { it.key == hint.key && it.args == hint.args && it.focus == hint.focus }) {
            return HintAttempt(this, null, false, HintDenial.NOTHING_USEFUL)
        }
        if (!permit.allow(HintRequest(puzzle.id, level))) return HintAttempt(this, null, false, HintDenial.NOT_PERMITTED)
        return HintAttempt(next(issued = issued + hint), hint, true, null)
    }

    fun encode(): String = Enc.pack(listOf(FORMAT, puzzle.id, Enc.packList(issued.map(::packHint)), mechanic.encode(state)))

    companion object {
        private const val FORMAT = "ws2"
        const val MAX_HISTORY = 200
        const val MAX_HINTS = 3
        const val LEGACY_KEY = "wl.hint.legacy"

        private fun packHint(h: Hint) = Enc.pack(listOf(h.level.toString(), h.key, Enc.packList(h.args), Enc.packList(h.focus)))

        private fun unpackHint(raw: String): Hint? {
            val p = Enc.unpack(raw).takeIf { it.size == 4 } ?: return null
            val level = p[0].toIntOrNull()?.takeIf { it in 1..MAX_HINTS } ?: return null
            return Hint(level, p[1], Enc.unpackList(p[2]), Enc.unpackList(p[3]))
        }

        fun <P : WordPuzzle, S, A> start(puzzle: P, mechanic: WordMechanic<P, S, A>): WordSession<P, S, A> =
            WordSession(puzzle, mechanic, mechanic.initial(puzzle))

        /** Damaged, foreign or outdated data yields a fresh session; a saved session never carries over to another puzzle id. */
        fun <P : WordPuzzle, S, A> restore(puzzle: P, mechanic: WordMechanic<P, S, A>, raw: String?): WordSession<P, S, A> {
            val parts = raw?.let { Enc.unpack(it) }
            if (parts != null && parts.size == 5 && parts[0] == "ws1" && parts[1] == puzzle.id) {
                // Stage 4C save: the counter is kept (capped) so the update cannot refill the allowance; the old hint texts are gone.
                val used = (parts[2].toIntOrNull() ?: 0).coerceIn(0, MAX_HINTS)
                return WordSession(puzzle, mechanic, mechanic.decode(puzzle, parts[4]), issued = List(used) { Hint(it + 1, LEGACY_KEY) })
            }
            if (parts == null || parts.size != 4 || parts[0] != FORMAT || parts[1] != puzzle.id) return start(puzzle, mechanic)
            // Levels must be exactly 1, 2, 3 in order: a tampered save cannot grant more than the allowance.
            val hints = Enc.unpackList(parts[2]).mapNotNull(::unpackHint)
                .withIndex().takeWhile { (i, h) -> h.level == i + 1 }.map { it.value }
                .take(MAX_HINTS)
            return WordSession(puzzle, mechanic, mechanic.decode(puzzle, parts[3]), issued = hints)
        }
    }
}
