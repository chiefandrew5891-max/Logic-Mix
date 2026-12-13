package com.akynex.logicmix.domain.visual.seq

/** Logic-based difficulty estimate: how much a solver has to track, not how ornate the picture is. */
class SeqDifficulty(
    val rules: Int, val coupled: Int, val layersUsed: Int, val groups: Int, val periods: Int, val nearest: Int, val score: Int, val level: Int,
)

object SeqDifficultyEvaluator {
    private val COUPLED = setOf("every", "cond", "alt", "logic", "mirror", "prog", "altrot", "mxor")

    /** Smallest repeat length of a layer's picture sequence (looked up to 12 steps); 12 means "does not repeat soon". */
    private fun period(sigs: List<String>): Int {
        for (p in 1..11) if ((p until sigs.size).all { sigs[it] == sigs[it - p] }) return p
        return 12
    }

    fun evaluate(m: SeqModel, distractors: List<Distractor>): SeqDifficulty {
        val descs = m.rules.map { it.desc() }
        val coupledN = descs.count { it.kind in COUPLED } + descs.count { it.kind == "cond" || it.kind == "logic" }
        val layersUsed = m.rules.map { it.layer }.toSet().size
        val groups = descs.map { it.core().kind }.toSet().size
        val run = m.run(12)
        val periods = m.rules.map { it.layer }.toSet().map { li -> period(run.map { it.layers[li].sig() }) }.filter { it > 1 }.toSet().size
        val nearest = distractors.minOfOrNull { it.state.distance(m.states[4]) } ?: 99
        val sim = if (nearest <= 2) 6 else if (nearest <= 4) 3 else 0
        val score = 9 * m.rules.size + 4 * coupledN + 3 * (layersUsed - 1) + 2 * groups + 3 * Math.max(0, periods - 1) + sim
        return SeqDifficulty(m.rules.size, coupledN, layersUsed, groups, periods, nearest, score, level(score, m.rules.size))
    }

    /** Level from the score; the number of independent rules caps and floors it so a pretty but trivial picture never becomes D5. */
    fun level(score: Int, rules: Int): Int {
        val byScore = when { score < 16 -> 1; score < 31 -> 2; score < 48 -> 3; score < 60 -> 4; else -> 5 }
        return when {
            rules <= 1 -> 1
            rules == 2 -> byScore.coerceIn(2, 3)
            rules == 3 -> byScore.coerceIn(3, 4)
            else -> byScore.coerceIn(4, 5)
        }
    }
}
