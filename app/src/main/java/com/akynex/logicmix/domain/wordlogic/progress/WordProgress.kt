package com.akynex.logicmix.domain.wordlogic.progress

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.engine.Enc
import com.akynex.logicmix.domain.wordlogic.engine.PuzzleId

/**
 * Word Logic progress keyed by stable puzzle id instead of the position in a language's list.
 *
 * Why not the old `levelIndex`: it is a position, so adding puzzles, reordering a catalog or switching language moved
 * the player to a different puzzle (or marked unplayed puzzles as done). Completed ids never change meaning.
 *
 * Migration source of truth: the XP ledger already records every solved puzzle id, so legacy progress is recovered from
 * it exactly. The legacy index is deliberately *not* turned into completed ids (it is language-agnostic and would
 * mark puzzles of another language as solved). It is only kept as a pointer hint.
 */
data class WordProgress(val version: Int, val completed: Set<String>) {
    fun isDone(id: String) = id in completed
    fun with(id: String) = if (id in completed || !WordIds.isWordLogicId(id)) this else copy(completed = completed + id)

    /** Index of the first puzzle of [ordered] that is not completed, or `ordered.size` when everything is done. */
    fun firstUnsolved(ordered: List<String>): Int = ordered.indexOfFirst { it !in completed }.let { if (it < 0) ordered.size else it }

    /** Next puzzle after [from] that is not completed; wraps to the first unsolved one; `ordered.size` = all done. */
    fun nextUnsolved(ordered: List<String>, from: Int): Int {
        for (i in (from + 1) until ordered.size) if (ordered[i] !in completed) return i
        return firstUnsolved(ordered)
    }

    fun encode(): String = Enc.pack(listOf(version.toString(), Enc.packList(completed.sorted())))

    companion object {
        const val CURRENT = 2
        val EMPTY = WordProgress(CURRENT, emptySet())

        /** Damaged or unknown data yields null, so the caller falls back to migration instead of trusting garbage. */
        fun decode(raw: String?): WordProgress? {
            if (raw.isNullOrEmpty()) return null
            return try {
                val p = Enc.unpack(raw)
                if (p.size != 2) return null
                val v = p[0].toIntOrNull() ?: return null
                if (v < 2) return null
                WordProgress(CURRENT, Enc.unpackList(p[1]).filter { WordIds.isWordLogicId(it) }.toSet())
            } catch (e: RuntimeException) { null }
        }
    }
}

object WordIds {
    private val legacy = Regex("^wl-(${ContentLanguage.entries.joinToString("|") { Regex.escape(it.tag) }})-\\d{2,}$")

    /** Legacy ids (`wl-ru-03`) stay valid forever; new ids follow [PuzzleId]. Ids of other categories are not Word Logic. */
    fun isWordLogicId(id: String) = legacy.matches(id) || PuzzleId.isValid(id)
}

object WordProgressMigration {
    /**
     * Idempotent and monotonic: `migrate(migrate(x)) == migrate(x)` and progress is only ever added. Ids that are not in
     * the current catalog are kept, so shrinking, extending or not yet downloading a catalog never loses progress.
     *
     * @param stored what the new format already holds (null = never migrated or unreadable)
     * @param xpSolvedIds every puzzle id the XP ledger records as solved (any category; non-Word-Logic ids are ignored)
     */
    fun migrate(stored: WordProgress?, xpSolvedIds: Set<String>): WordProgress =
        WordProgress(WordProgress.CURRENT, (stored?.completed.orEmpty() + xpSolvedIds).filter { WordIds.isWordLogicId(it) }.toSet())
}
