package com.akynex.logicmix.domain.visual.matrix2

import com.akynex.logicmix.domain.hint.HintDenial
import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.hint.HintRequest

/** 50 tasks: ten per level D1-D5, families rotating so that every level shows all six. Built on the device from seeds, validated on build. */
object MxCatalog {
    const val PER_LEVEL = 10
    const val PREFIX = "mx2-"

    private fun make(level: Int, index: Int, avoid: Set<String>, firstSeed: Int): MxTask {
        val family = MxFamily.entries[(index + level) % MxFamily.entries.size]
        var seed = firstSeed
        while (true) {
            val t = MxGenerator.generate(level, family, seed, "$PREFIX" + "d$level-${"%02d".format(index + 1)}")
            if (t != null && MxValidator.problems(t).isEmpty() && t.fingerprint() !in avoid) return t
            seed++
        }
    }

    val tasks: List<MxTask> by lazy {
        val seen = HashSet<String>()
        val out = ArrayList<MxTask>()
        for (level in 1..MxTask.LEVELS) for (i in 0 until PER_LEVEL) {
            val t = make(level, i, seen, level * 1000 + i * 17)
            seen += t.fingerprint(); out += t
        }
        out
    }

    /** One demo task per artistic family (the first task of that family). */
    val demos: List<MxTask> by lazy { MxFamily.entries.map { f -> tasks.first { it.family == f } } }

    fun byId(id: String): MxTask? = tasks.firstOrNull { it.id == id }
    fun isMatrixV2(id: String): Boolean = id.startsWith(PREFIX)

    /** A fresh task of the same level, different from every id in [excluding]; falls back to a newly generated one when the level is used up. */
    fun replacement(level: Int, excluding: Set<String>): MxTask {
        tasks.firstOrNull { it.level == level && it.id !in excluding }?.let { return it }
        val avoid = tasks.map { it.fingerprint() }.toSet()
        val n = excluding.size
        return make(level, n, avoid, 100_000 + level * 1000 + n * 13).let { MxTask(PREFIX + "x$level-$n", it.level, it.family, it.n, it.grid, it.rules, it.options, it.answer, it.seed) }
    }
}

/** A hint never names or removes an option: 1 = which properties change, 2 = which kind of rule, 3 = the same for every rule plus the direction. */
class MxHint(val level: Int, val attrs: List<MxAttr>, val kinds: List<MxKind>?)

/** One task being played: two attempts, three hints, immutable like the other Visual Logic games. */
class MxGame private constructor(
    val task: MxTask, val wrong: Set<Int>, val hintsUsed: Int, val solved: Boolean, val denial: HintDenial? = null,
) {
    val attemptsLeft: Int get() = (MAX_ATTEMPTS - wrong.size).coerceAtLeast(0)
    val lost: Boolean get() = !solved && wrong.size >= MAX_ATTEMPTS
    val rewardFactor: Double get() = when { !solved -> 0.0; wrong.isEmpty() -> 1.0; else -> SECOND_TRY_REWARD }

    val lastHint: MxHint? get() = if (hintsUsed == 0) null else MxHint(
        hintsUsed,
        task.rules.map { it.attr },
        if (hintsUsed >= 2) task.rules.map { it.kind } else null,
    )

    fun choose(option: Int): MxGame? {
        if (lost || solved || option !in task.options.indices || option in wrong) return null
        return if (option == task.answer) MxGame(task, wrong, hintsUsed, true) else MxGame(task, wrong + option, hintsUsed, false)
    }

    fun hint(permit: HintPermit = HintPermit.Local): MxGame {
        if (solved) return MxGame(task, wrong, hintsUsed, solved, HintDenial.SOLVED)
        if (hintsUsed >= HintPolicy.DEFAULT_MAX) return MxGame(task, wrong, hintsUsed, solved, HintDenial.LIMIT)
        if (!permit.allow(HintRequest(task.id, hintsUsed + 1))) return MxGame(task, wrong, hintsUsed, solved, HintDenial.NOT_PERMITTED)
        return MxGame(task, wrong, hintsUsed + 1, solved)
    }

    /** Restarting never gives free attempts. */
    fun restart(): MxGame = this

    fun encode(): String = "$VERSION|${task.id}|$hintsUsed|${if (solved) 1 else 0}|${wrong.sorted().joinToString("")}"

    companion object {
        const val VERSION = "mx1"
        const val MAX_ATTEMPTS = 2
        const val SECOND_TRY_REWARD = 0.5

        fun start(task: MxTask) = MxGame(task, emptySet(), 0, false)

        fun restore(task: MxTask, raw: String?): MxGame? {
            val p = raw?.split("|") ?: return null
            if (p.size != 5 || p[0] != VERSION || p[1] != task.id) return null
            val h = p[2].toIntOrNull()?.takeIf { it in 0..HintPolicy.DEFAULT_MAX } ?: return null
            val w = p[4].map { it.digitToIntOrNull() ?: return null }.toSet()
            if (w.any { it !in task.options.indices || it == task.answer } || w.size > MAX_ATTEMPTS) return null
            return MxGame(task, w, h, p[3] == "1")
        }
    }
}
