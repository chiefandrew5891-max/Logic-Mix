package com.akynex.logicmix.domain.wordlogic.engine

import com.akynex.logicmix.domain.content.ContentLanguage

/** The six new Word Logic mechanics; [number] is the catalogue number of the 75 planned LogicMIX mechanics. */
enum class MechanicType(val number: Int, val code: String) {
    ANCIENT_CIPHER(49, "ac"),
    WORD_LADDER(56, "wlad"),
    REBUS(57, "reb"),
    CRYPTOGRAM(58, "cry"),
    PROVERBS(59, "prv"),
    SEMANTIC_GROUPING(60, "sem"),
}

/** Formal checks are automatic; linguistic and semantic quality needs a person. Never promote a status silently. */
enum class ReviewStatus { AUTO_VALIDATED, NEEDS_REVIEW, HUMAN_VERIFIED }

/** Provenance and licence of authored or imported content (required for proverbs, optional elsewhere). */
data class ContentSource(val name: String, val license: String, val url: String? = null, val attribution: String? = null)

/** Common contract of every puzzle, whatever its mechanic. Pure data; no UI types. */
interface WordPuzzle {
    val id: String
    val type: MechanicType

    /** null for language-independent puzzles (symbols, numbers, shapes). */
    val language: ContentLanguage?
    val difficulty: Int
    val review: ReviewStatus
    val schemaVersion: Int get() = SCHEMA_VERSION

    /** Deterministic description of the puzzle; the same content always yields the same string. */
    fun canonical(includeId: Boolean = true): String

    /** Structural problems; empty means well formed. Semantic quality is a separate, human matter ([review]). */
    fun problems(): List<String>

    /** Identity of the content regardless of id and difficulty; used to reject duplicates. */
    fun contentKey(): String = canonical(includeId = false)

    companion object { const val SCHEMA_VERSION = 1 }
}

sealed interface Outcome<out S> {
    data class Applied<S>(val state: S) : Outcome<S>

    /** The action was refused and the state is unchanged; [code] is a stable machine-readable reason. */
    data class Rejected(val code: String) : Outcome<Nothing>
}

/**
 * A three-level contextual hint as data: a string key and arguments for the UI to localise.
 * Level 1 explains the principle, 2 points the analysis in a direction, 3 names the next logical step.
 * A hint never touches the game state, never finishes a puzzle and never earns XP.
 */
data class Hint(
    val level: Int,
    val key: String,
    val args: List<String> = emptyList(),
    /** Board objects to highlight, as "kind:value" (e.g. "glyph:3", "word:abc", "pair:left"); the board decides how to draw them. */
    val focus: List<String> = emptyList(),
) {
    /** A free informational note ("everything entered is right", "go back"): shown, never charged. */
    val isInfo: Boolean get() = key.endsWith(".done") || key.endsWith(".back")
}

/** Rules of one mechanic. Implementations are stateless and pure, so they run in plain JVM tests. */
interface WordMechanic<P : WordPuzzle, S, A> {
    val type: MechanicType
    fun initial(p: P): S
    fun apply(p: P, s: S, a: A): Outcome<S>
    fun isSolved(p: P, s: S): Boolean

    /** Pure: computes the hint for [level] (1..3) from the current state without changing it; null when nothing useful can be said. */
    fun hint(p: P, s: S, level: Int): Hint?
    fun encode(s: S): String

    /** Tolerant restore: unknown or damaged data falls back to [initial]; invalid parts are dropped, never trusted. */
    fun decode(p: P, raw: String?): S
}

fun hintKey(type: MechanicType, level: Int) = "wl.hint.${type.code}.$level"

/** Free informational note of a mechanic ("done", "back"); never charged. */
fun infoKey(type: MechanicType, name: String) = "wl.hint.${type.code}.$name"

/**
 * How much of a solution of [n] remaining parts a hint of [level] shows, cumulatively: about 30%, 60% and 90%, always
 * at least one part, strictly more than the previous level while parts remain, and the last level leaves one part to the player.
 */
object HintDepth {
    fun reveal(level: Int, n: Int): Int {
        if (n <= 0) return 0
        fun pct(f: Double) = Math.ceil(n * f).toInt()
        val c1 = pct(0.3).coerceIn(1, n)
        val c2 = maxOf(pct(0.6), minOf(c1 + 1, n)).coerceIn(1, n)
        val c3 = maxOf(pct(0.9), minOf(c2 + 1, n)).coerceAtMost(maxOf(1, n - 1)).coerceAtLeast(c2)
        return when (level) { 1 -> c1; 2 -> c2; else -> c3 }
    }
}
