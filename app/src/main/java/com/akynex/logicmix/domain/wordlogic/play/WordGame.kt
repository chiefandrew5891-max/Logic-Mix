package com.akynex.logicmix.domain.wordlogic.play

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.dict.DictFile
import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.engine.Hint
import com.akynex.logicmix.domain.wordlogic.engine.HintDenial
import com.akynex.logicmix.domain.wordlogic.engine.HintPermit
import com.akynex.logicmix.domain.wordlogic.engine.WordMechanic
import com.akynex.logicmix.domain.wordlogic.engine.WordPuzzle
import com.akynex.logicmix.domain.wordlogic.engine.WordSession
import com.akynex.logicmix.domain.wordlogic.mech.*

/** Dictionaries of the ladder mechanic, parsed once per language from the bundled processed dictionary files. */
class LadderDictionaries(private val loader: (ContentLanguage) -> String?) {
    private val cache = HashMap<ContentLanguage, WordDictionary?>()

    @Synchronized
    fun get(language: ContentLanguage): WordDictionary? =
        cache.getOrPut(language) { loader(language)?.let { DictFile.parse(it).toDictionary() } }
}

/**
 * One play-through as the UI sees it: an immutable wrapper around [WordSession], the single source of truth of the board.
 * Every accepted change returns a new object, so a StateFlow always publishes a distinct value. The displayed [hint] is
 * dropped as soon as the board changes, and a hint never modifies the board.
 */
class WordGame internal constructor(
    val session: WordSession<WordPuzzle, Any?, Any?>,
    /** A free informational note ("all correct so far", "go back", "no new hint"); never charged, dropped on the next change. */
    val note: Hint? = null,
    /** Why the last request produced nothing new, or null. */
    val denial: HintDenial? = null,
) {
    val puzzle: WordPuzzle get() = session.puzzle
    val state: Any? get() = session.state
    val solved: Boolean get() = session.solved
    val canUndo: Boolean get() = session.canUndo
    val hintsUsed: Int get() = session.hintsUsed
    val hintsLeft: Int get() = session.hintsLeft
    val canHint: Boolean get() = !solved && session.hintsLeft > 0

    /** Every hint received in this session (levels 1..3), shown in a persistent card and re-viewable for free. */
    val hints: List<Hint> get() = session.issued
    val revision: Long get() = session.revision
    val lastRejection: String? get() = session.lastRejection

    /** Wrong tries counted by the mechanic itself (semantic/proverb mistakes, rebus attempts); 0 for the others. */
    val mistakes: Int get() = when (val s = state) {
        is SemanticState -> s.mistakes
        is ProverbState -> s.mistakes
        is RebusState -> s.attempts
        else -> 0
    }

    /** Applies a mechanic action (the type must match the mechanic; each board only emits its own actions). */
    fun act(action: Any): WordGame {
        val next = session.act(action)
        return if (next === session) this else WordGame(next)
    }

    fun undo(): WordGame = session.undo().let { if (it === session) this else WordGame(it) }

    fun reset(): WordGame = session.reset().let { if (it === session) this else WordGame(it) }

    /**
     * Requests the next hint through the permit. The allowance is spent only when a valid new hint is published in the
     * returned game; otherwise the same session comes back (with a free note or a denial reason).
     */
    fun requestHint(permit: HintPermit = HintPermit.Local): WordGame {
        val r = session.requestHint(permit)
        return when {
            r.charged -> WordGame(r.session)
            r.hint != null -> WordGame(session, note = r.hint)
            else -> WordGame(session, denial = r.denial)
        }
    }

    fun encode(): String = session.encode()
}

/** Creates and restores games for every mechanic; the only place that maps a puzzle class to its rules. */
class WordMechanics(dictionaries: LadderDictionaries) {
    private val ladder = WordLadderMechanic { dictionaries.get(it) }

    @Suppress("UNCHECKED_CAST")
    fun forPuzzle(p: WordPuzzle): WordMechanic<WordPuzzle, Any?, Any?> = (when (p) {
        is AncientCipherPuzzle -> AncientCipherMechanic
        is WordLadderPuzzle -> ladder
        is RebusPuzzle -> RebusMechanic
        is CryptogramPuzzle -> CryptogramMechanic
        is ProverbPuzzle -> ProverbsMechanic
        is SemanticPuzzle -> SemanticMechanic
        else -> throw IllegalArgumentException("not a new-mechanic puzzle: ${p.id}")
    }) as WordMechanic<WordPuzzle, Any?, Any?>

    fun start(p: WordPuzzle): WordGame = WordGame(WordSession.start(p, forPuzzle(p)))

    /** Restores a saved play-through; damaged data or data of another puzzle id gives a fresh game. */
    fun restore(p: WordPuzzle, raw: String?): WordGame = WordGame(WordSession.restore(p, forPuzzle(p), raw))
}
