package com.akynex.logicmix.domain.wordlogic.play

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.dict.DictFile
import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.engine.Hint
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
    val hint: Hint? = null,
) {
    val puzzle: WordPuzzle get() = session.puzzle
    val state: Any? get() = session.state
    val solved: Boolean get() = session.solved
    val canUndo: Boolean get() = session.canUndo
    val hintsUsed: Int get() = session.hintsUsed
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
        return if (next === session) this else WordGame(next, if (next.state == session.state) hint else null)
    }

    fun undo(): WordGame = session.undo().let { if (it === session) this else WordGame(it, null) }

    fun reset(): WordGame = session.reset().let { if (it === session) this else WordGame(it, null) }

    /**
     * The next hint (levels 1..3). A hint with nothing useful to say (the board is already right, or no step exists) is
     * shown but does not count as used, so it cannot spend the allowance or affect a no-hint bonus.
     */
    fun requestHint(): WordGame {
        val (next, h) = session.requestHint()
        if (h == null) return this
        return if (h.key.endsWith(".done") || h.key.endsWith(".back")) WordGame(session, h) else WordGame(next, h)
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
