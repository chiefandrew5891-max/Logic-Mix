package com.akynex.logicmix.domain.wordlogic.play

/** What happens when a player solves a puzzle. Debug play uses [NoReward]; Career/Arcade supply the real XP sink. */
fun interface CompletionSink {
    /** Returns the XP actually awarded. */
    suspend fun solved(puzzleId: String, startedAt: Long, hintsUsed: Int, difficulty: Int): Int
}

object NoReward : CompletionSink {
    override suspend fun solved(puzzleId: String, startedAt: Long, hintsUsed: Int, difficulty: Int) = 0
}

/** Remembers which puzzles already reported a win in this session, so a repeated event (undo + re-solve) pays only once. */
class WinOnce {
    private val seen = HashSet<String>()
    fun first(puzzleId: String): Boolean = seen.add(puzzleId)
    fun forget(puzzleId: String) { seen.remove(puzzleId) }
}
