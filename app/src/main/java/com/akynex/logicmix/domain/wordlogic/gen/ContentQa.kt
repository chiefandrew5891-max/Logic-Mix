package com.akynex.logicmix.domain.wordlogic.gen

import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.engine.MechanicPolicy
import com.akynex.logicmix.domain.wordlogic.engine.PuzzleId
import com.akynex.logicmix.domain.wordlogic.engine.ReviewStatus
import com.akynex.logicmix.domain.wordlogic.engine.WordPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.*

/** One puzzle's QA outcome. [errors] block shipping; [manualReview] lists what a person must still judge. */
data class QaFinding(val id: String, val errors: List<String>, val manualReview: List<String>, val millis: Long)

data class QaReport(val findings: List<QaFinding>, val duplicates: List<String>) {
    val ok get() = duplicates.isEmpty() && findings.all { it.errors.isEmpty() }
    val needsReview get() = findings.filter { it.manualReview.isNotEmpty() }.map { it.id }
}

/**
 * Aggregate content validator. It re-checks every puzzle independently of the generator that made it: structure,
 * id format and policy, the mechanic-specific solvability proof, duplicates, and a list of things only a human can judge.
 */
object ContentQa {
    fun review(puzzles: List<WordPuzzle>, dictionaries: Map<com.akynex.logicmix.domain.content.ContentLanguage, WordDictionary>): QaReport {
        val guard = DuplicateGuard(maxEndpointUses = Int.MAX_VALUE, maxTasksPerProverb = Int.MAX_VALUE)
        val dups = ArrayList<String>()
        val findings = puzzles.map { p ->
            val t0 = System.nanoTime()
            val errors = ArrayList<String>(p.problems())
            val manual = ArrayList<String>()
            if (!PuzzleId.isValid(p.id)) errors += "malformed id"
            if (!MechanicPolicy.allows(p.type, p.language)) errors += "mechanic not offered for this language"
            val v = guard.check(p)
            if (v.duplicate) dups += "${p.id}: ${v.reason}" else guard.admit(p)
            val dict = p.language?.let { dictionaries[it] }
            when (p) {
                is WordLadderPuzzle -> if (dict != null) {
                    val sp = LadderSolver.shortestPath(dict, p.start, p.end)
                    if (sp == null) errors += "end is unreachable"
                    else if (sp.size - 1 < p.minSteps) errors += "shortest route is shorter than declared"
                }
                is AncientCipherPuzzle -> CipherSolver.solve(p).let {
                    if (!it.complete) errors += "solver budget exhausted"
                    else if (it.solutions != 1) errors += "key not unique (${it.solutions})"
                }
                is CryptogramPuzzle -> if (dict != null) CryptogramSolver.solve(p, dict, limit = 4, maxNodes = 200_000, timeLimitMs = 2_000).let { r ->
                    if (!r.complete) errors += "solver budget exhausted"
                    else if (r.readings.isEmpty()) errors += "no reading found"
                    else if (r.readings.size > 1) errors += "ambiguous: ${r.readings.size} readings"
                }
                is RebusPuzzle -> manual += if (p.formal) "picture/wording quality" else "all content"
                is ProverbPuzzle -> manual += "meaning and distractor fairness"
                is SemanticPuzzle -> manual += if (p.hasOverlap()) "overlapping associations" else "semantic ambiguity"
                else -> {}
            }
            if (p.review == ReviewStatus.NEEDS_REVIEW && manual.isEmpty()) manual += "flagged by author"
            QaFinding(p.id, errors, manual, (System.nanoTime() - t0) / 1_000_000)
        }
        return QaReport(findings, dups)
    }
}
