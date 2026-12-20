package com.akynex.logicmix.domain.mechanical.clock

import com.akynex.logicmix.domain.mechanical.MechanicalGenerator
import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import com.akynex.logicmix.domain.mechanical.MechanicalTaskVerifier
import kotlin.random.Random

object ClockVerifier : MechanicalTaskVerifier<ClockTask> {
    /** Largest number a NUMBER task may ask for, so the steppers stay practical. */
    const val NUMBER_LIMIT = 300

    private val setTimeGoals = setOf("shift", "turnto", "setangle", "shown")
    private val numberGoals = setOf("angle", "hourturn", "real", "meet", "same")
    private val choiceGoals = setOf("shift", "shown", "turn", "hourturn", "real", "meet", "between", "face", "dial")

    override fun problems(task: ClockTask): List<String> = buildList {
        val n = task.clocks.size
        if (n !in 1..3) add("1..3 dials expected")
        if (task.clocks.withIndex().any { (i, c) -> c.id != i || c.start !in 0 until ClockMath.CYCLE }) add("bad dial")
        if (task.answerClock !in 0 until n) { add("bad answer dial"); return@buildList }
        fun ok(i: Int) = i in 0 until n
        when (val g = task.goal) {
            is ClockGoal.ShiftTime -> if (!ok(g.clock)) add("bad goal dial")
            is ClockGoal.TurnTo -> if (!ok(g.clock)) add("bad goal dial")
            is ClockGoal.AngleAt -> if (!ok(g.clock)) add("bad goal dial")
            is ClockGoal.ShownAfter -> if (!ok(g.clock)) add("bad goal dial") else if (task.clocks[g.clock].rate.shown(task.clocks[g.clock].start, g.delta) == null) add("fractional shown time")
            is ClockGoal.RealUntilShows -> if (!ok(g.clock)) add("bad goal dial")
            is ClockGoal.BetweenTimes -> if (!ok(g.a) || !ok(g.b)) add("bad goal dial")
            is ClockGoal.FirstMinuteHandsMeet -> if (!ok(g.a) || !ok(g.b) || g.a == g.b) add("bad goal dials")
            is ClockGoal.FirstSameTime -> if (!ok(g.a) || !ok(g.b) || g.a == g.b) add("bad goal dials")
            is ClockGoal.WhichDial -> task.clocks.forEach { if (it.rate.shown(it.start, g.delta) == null) add("fractional shown time") }
            is ClockGoal.SetAngleInRange -> if (g.from !in 0 until ClockMath.CYCLE || g.to !in g.from until ClockMath.CYCLE) add("bad range")
            else -> {}
        }
        val key = task.goal.key
        val allowed = when (task.mode) { ClockMode.SET_TIME -> setTimeGoals; ClockMode.NUMBER -> numberGoals; ClockMode.CHOICE -> choiceGoals }
        if (key !in allowed) add("goal $key does not fit ${task.mode}")
        if (task.mode == ClockMode.CHOICE) {
            if (task.options.size !in 3..4) add("3..4 cards expected")
            if (task.options.toSet().size != task.options.size) add("duplicate cards")
            if (ClockSolver.correctIndices(task).size != 1) add("exactly one card must be correct")
        } else if (task.options.isNotEmpty()) add("options only in CHOICE")
        if (hasSolution(task)) {
            if (task.mode == ClockMode.NUMBER && ClockSolver.numberAnswers(task).any { it !in 1..NUMBER_LIMIT }) add("number out of range")
            if (ClockSolver.isCorrect(task, ClockPuzzle.initialState(task))) add("already solved at the start")
        } else add("no solution")
    }

    override fun hasSolution(task: ClockTask): Boolean = when (task.mode) {
        ClockMode.SET_TIME -> ClockSolver.timeAnswers(task).isNotEmpty()
        ClockMode.NUMBER -> ClockSolver.numberAnswers(task).isNotEmpty()
        ClockMode.CHOICE -> ClockSolver.correctIndices(task).isNotEmpty()
    }

    override fun fitsDifficulty(task: ClockTask, difficulty: Int): Boolean {
        val k = task.goal.key
        val geared = task.clocks.any { it.geared }
        val reverse = task.clocks.any { it.rate.num < 0 }
        return when (difficulty) {
            1 -> k in setOf("shift", "between") && task.clocks.all { it.rate == Rate(1, 1) }
            2 -> k in setOf("turn", "hourturn", "turnto")
            3 -> k in setOf("angle", "face", "setangle")
            4 -> (k == "shown" && !geared) || k == "real" || (k == "dial" && !reverse && !geared)
            5 -> k == "meet" || k == "same" || (k == "shown" && geared) || (k == "dial" && reverse)
            else -> false
        }
    }

    override fun fingerprint(task: ClockTask): String =
        task.mode.name + "|" + task.goal.key + "|" + task.clocks.joinToString(",") { "${it.start}x${it.rate}${if (it.geared) "g" else ""}" } +
            "|" + goalText(task.goal) + "|" + task.options.joinToString(",")

    private fun goalText(g: ClockGoal): String = when (g) {
        is ClockGoal.ShiftTime -> "${g.clock}:${g.delta}"
        is ClockGoal.MinuteTurn -> "${g.delta}"
        is ClockGoal.HourTurnMinutes -> "${g.degrees}"
        is ClockGoal.TurnTo -> "${g.clock}:${g.degrees}"
        is ClockGoal.AngleAt -> "${g.clock}"
        is ClockGoal.FaceWithAngle -> "${g.halfDeg}"
        is ClockGoal.SetAngleInRange -> "${g.halfDeg}:${g.from}-${g.to}"
        is ClockGoal.ShownAfter -> "${g.clock}:${g.delta}"
        is ClockGoal.WhichDial -> "${g.target}:${g.delta}"
        is ClockGoal.RealUntilShows -> "${g.clock}:${g.shown}"
        is ClockGoal.BetweenTimes -> "${g.a}:${g.b}"
        is ClockGoal.FirstMinuteHandsMeet -> "${g.a}:${g.b}"
        is ClockGoal.FirstSameTime -> "${g.a}:${g.b}"
    }
}

object ClockGenerator : MechanicalGenerator<ClockTask> {
    override val mechanicId = ClockMechanism.ID
    override val generatorVersion = 1

    private val kinds = mapOf(1 to 4, 2 to 4, 3 to 3, 4 to 4, 5 to 5)

    override fun generate(difficulty: Int, seed: Long): ClockTask {
        val d = difficulty.coerceIn(1, 5)
        val rnd = Random(seed * 1_000_003L + d * 7919L + generatorVersion)
        val kind = Math.floorMod(seed, kinds.getValue(d).toLong()).toInt()
        repeat(400) {
            val task = attempt(d, kind, seed, rnd)
            if (task != null && ClockVerifier.problems(task).isEmpty() && ClockVerifier.fitsDifficulty(task, d) && ClockVerifier.hasSolution(task)) return task
        }
        error("clock generator could not build D$d seed $seed")
    }

    private fun ref(d: Int, seed: Long) = MechanicalTaskRef(ClockMechanism.ID, "clock-D$d-$seed", seed, generatorVersion, d)

    private fun spec(vararg c: Pair<Int, Rate>, geared: Int = -1) = c.mapIndexed { i, (s, r) -> ClockSpec(i, s, r, i == geared) }

    private val one = Rate(1, 1)

    private fun m5(rnd: Random) = rnd.nextInt(144) * 5

    /** Four distinct cards: the right one plus three wrong ones taken from [wrong] (shuffled). */
    private fun <T> cards(rnd: Random, right: T, wrong: List<T>): List<T> {
        val pick = wrong.filter { it != right }.distinct().shuffled(rnd)
        if (pick.size < 3) return emptyList()
        return (listOf(right) + pick.take(3)).shuffled(rnd)
    }

    private fun signed(rnd: Random, magnitude: Int) = if (rnd.nextBoolean()) magnitude else -magnitude

    private fun attempt(d: Int, kind: Int, seed: Long, rnd: Random): ClockTask? = when (d) {
        1 -> d1(kind, seed, rnd)
        2 -> d2(kind, seed, rnd)
        3 -> d3(kind, seed, rnd)
        4 -> d4(kind, seed, rnd)
        else -> d5(kind, seed, rnd)
    }

    private fun timeCards(rnd: Random, right: Int, start: Int, delta: Int): List<Int> = cards(
        rnd, right,
        listOf(
            ClockMath.norm(start - delta), right + 60, right - 60, right + 5, right - 5, right + 10, right - 10, right + 30, right - 30,
        ).map { ClockMath.norm(it) },
    )

    private fun d1(kind: Int, seed: Long, rnd: Random): ClockTask? {
        val start = m5(rnd)
        val delta = signed(rnd, 5 * (2 + rnd.nextInt(35)))
        val right = ClockMath.norm(start + delta)
        val goal = ClockGoal.ShiftTime(0, delta)
        return when (kind) {
            0 -> ClockTask(ref(1, seed), spec(start to one), goal, ClockMode.SET_TIME)
            1, 2 -> {
                val t = timeCards(rnd, right, start, delta)
                if (t.isEmpty()) return null
                ClockTask(ref(1, seed), spec(start to one), goal, ClockMode.CHOICE, t.map { if (kind == 1) ClockOption.Time(it) else ClockOption.Face(it) })
            }
            else -> {
                val gap = 5 * (3 + rnd.nextInt(34))
                val minutes = cards(rnd, gap, listOf(gap + 5, gap - 5, gap + 10, gap - 10, gap + 60, gap - 60, 720 - gap, gap + 15, gap - 15).filter { it > 0 })
                if (minutes.isEmpty()) return null
                ClockTask(ref(1, seed), spec(start to one, ClockMath.norm(start + gap) to one), ClockGoal.BetweenTimes(0, 1), ClockMode.CHOICE, minutes.map { ClockOption.Minutes(it) })
            }
        }
    }

    private fun d2(kind: Int, seed: Long, rnd: Random): ClockTask? {
        val start = m5(rnd)
        return when (kind) {
            0 -> {
                val delta = 5 * (2 + rnd.nextInt(39))
                val right = 6 * delta
                val c = cards(rnd, right, listOf(right + 30, right - 30, right + 60, right - 60, right + 90, right - 90, right + 360, right - 360).filter { it > 0 })
                if (c.isEmpty()) return null
                ClockTask(ref(2, seed), spec(start to one), ClockGoal.MinuteTurn(delta), ClockMode.CHOICE, c.map { ClockOption.Degrees(it) })
            }
            1 -> ClockTask(ref(2, seed), spec(start to one), ClockGoal.HourTurnMinutes(3 + rnd.nextInt(43)), ClockMode.NUMBER)
            2 -> ClockTask(ref(2, seed), spec(start to one), ClockGoal.TurnTo(0, signed(rnd, 6 * (10 + rnd.nextInt(171)))), ClockMode.SET_TIME)
            else -> {
                val deg = 5 + rnd.nextInt(56)
                val right = 2 * deg
                val c = cards(rnd, right, listOf(deg, 3 * deg, 6 * deg, right + 10, right - 10, right + 30, right - 30).filter { it > 0 })
                if (c.isEmpty()) return null
                ClockTask(ref(2, seed), spec(start to one), ClockGoal.HourTurnMinutes(deg), ClockMode.CHOICE, c.map { ClockOption.Minutes(it) })
            }
        }
    }

    private fun d3(kind: Int, seed: Long, rnd: Random): ClockTask? = when (kind) {
        0 -> {
            val m = (0 until 40).map { rnd.nextInt(720) }.firstOrNull { ClockMath.angleHalf(it) % 2 == 0 && ClockMath.angleHalf(it) > 0 }
            if (m == null) null else ClockTask(ref(3, seed), spec(m to one), ClockGoal.AngleAt(0), ClockMode.NUMBER)
        }
        1 -> {
            val times = LinkedHashMap<Int, Int>()
            repeat(80) {
                val m = rnd.nextInt(720)
                val a = ClockMath.angleHalf(m)
                if (a % 2 == 0 && a > 0 && a != 360 && a !in times) times[a] = m
            }
            if (times.size < 4) null else {
                val chosen = times.entries.take(4)
                val target = chosen[0].key
                ClockTask(ref(3, seed), spec(0 to one), ClockGoal.FaceWithAngle(target), ClockMode.CHOICE, chosen.map { it.value }.shuffled(rnd).map { ClockOption.Face(it) })
            }
        }
        else -> {
            val s = rnd.nextInt(720)
            val half = ClockMath.angleHalf(s)
            if (half % 2 != 0 || half == 0 || half == 360) null else {
                val from = maxOf(0, s - (20 + rnd.nextInt(70)))
                val to = minOf(ClockMath.CYCLE - 1, s + 20 + rnd.nextInt(70))
                ClockTask(ref(3, seed), spec(from to one), ClockGoal.SetAngleInRange(half, from, to), ClockMode.SET_TIME)
            }
        }
    }

    private val d4Rates = listOf(Rate(2, 1), Rate(3, 2), Rate(1, 2), Rate(5, 4), Rate(3, 1), Rate(3, 4))

    private fun d4(kind: Int, seed: Long, rnd: Random): ClockTask? {
        val start = m5(rnd)
        return when (kind) {
            0 -> {
                val rate = d4Rates[rnd.nextInt(d4Rates.size)]
                ClockTask(ref(4, seed), spec(start to rate), ClockGoal.ShownAfter(0, 4 * (3 + rnd.nextInt(43))), ClockMode.SET_TIME)
            }
            1 -> {
                val rate = listOf(Rate(2, 1), Rate(3, 1), Rate(3, 2), Rate(1, 2), Rate(-1, 1), Rate(-2, 1))[rnd.nextInt(6)]
                val t0 = 4 * (2 + rnd.nextInt(28))
                val shown = rate.shown(start, t0) ?: return null
                ClockTask(ref(4, seed), spec(start to rate), ClockGoal.RealUntilShows(0, shown), ClockMode.NUMBER)
            }
            2 -> {
                val rate = listOf(Rate(-1, 1), Rate(-2, 1), Rate(-1, 2))[rnd.nextInt(3)]
                val delta = 4 * (3 + rnd.nextInt(43))
                val right = rate.shown(start, delta) ?: return null
                val t = timeCards(rnd, right, start, delta).takeIf { it.isNotEmpty() } ?: return null
                ClockTask(ref(4, seed), spec(start to rate), ClockGoal.ShownAfter(0, delta), ClockMode.CHOICE, t.map { ClockOption.Time(it) })
            }
            else -> dialTask(4, seed, rnd, listOf(Rate(2, 1), Rate(1, 1), Rate(1, 2)).shuffled(rnd))
        }
    }

    /** Three dials running at [rates]; the player names the one that shows the target after the interval. */
    private fun dialTask(d: Int, seed: Long, rnd: Random, rates: List<Rate>): ClockTask? {
        val delta = 12 * (1 + rnd.nextInt(12))
        val starts = List(3) { m5(rnd) }
        val clocks = rates.indices.map { ClockSpec(it, starts[it], rates[it]) }
        val right = rnd.nextInt(3)
        val target = clocks[right].let { it.rate.shown(it.start, delta) } ?: return null
        val opts = (0 until 3).map { ClockOption.Dial(it) }
        return ClockTask(ref(d, seed), clocks, ClockGoal.WhichDial(target, delta), ClockMode.CHOICE, opts)
    }

    private fun d5(kind: Int, seed: Long, rnd: Random): ClockTask? {
        val a = m5(rnd)
        val b = m5(rnd)
        return when (kind) {
            0 -> {
                val rate = listOf(Rate(2, 1), Rate(3, 1), Rate(-1, 1), Rate(5, 1), Rate(-2, 1))[rnd.nextInt(5)]
                ClockTask(ref(5, seed), spec(a to one, b to rate), ClockGoal.FirstMinuteHandsMeet(0, 1), ClockMode.NUMBER)
            }
            1 -> {
                val rate = listOf(Rate(2, 1), Rate(3, 1), Rate(-1, 1), Rate(5, 1), Rate(-2, 1))[rnd.nextInt(5)]
                val t0 = 10 + rnd.nextInt(150)
                val sb = ClockMath.norm(a + (1 - rate.num) * t0)
                ClockTask(ref(5, seed), spec(a to one, sb to rate), ClockGoal.FirstSameTime(0, 1), ClockMode.NUMBER)
            }
            2, 3 -> {
                val ratio = listOf(Rate(3, 2), Rate(2, 3), Rate(3, 1), Rate(2, 1), Rate(1, 2), Rate(4, 3))[rnd.nextInt(6)]
                val delta = 12 * (1 + rnd.nextInt(12))
                val clocks = spec(a to one, b to ratio, geared = 1)
                val goal = ClockGoal.ShownAfter(1, delta)
                if (kind == 2) ClockTask(ref(5, seed), clocks, goal, ClockMode.SET_TIME, answerClock = 1)
                else {
                    val right = ratio.shown(b, delta) ?: return null
                    val t = timeCards(rnd, right, b, delta).takeIf { it.isNotEmpty() } ?: return null
                    ClockTask(ref(5, seed), clocks, goal, ClockMode.CHOICE, t.map { ClockOption.Time(it) }, answerClock = 1)
                }
            }
            else -> dialTask(5, seed, rnd, listOf(Rate(-1, 1), Rate(2, 1), Rate(3, 2)).shuffled(rnd))
        }
    }
}

/** Frozen demonstration tasks: five seeds per difficulty (consecutive, so every task kind shows up), reproducible for a generator version. */
object ClockCatalog {
    private val seeds = mapOf(
        1 to longArrayOf(601, 602, 603, 604, 605),
        2 to longArrayOf(701, 702, 703, 704, 705),
        3 to longArrayOf(801, 802, 803, 804, 805),
        4 to longArrayOf(901, 902, 903, 904, 905),
        5 to longArrayOf(1001, 1002, 1003, 1004, 1005),
    )

    const val PER_LEVEL = 5
    fun seed(difficulty: Int, index: Int): Long = seeds.getValue(difficulty.coerceIn(1, 5))[index.coerceIn(0, PER_LEVEL - 1)]
    fun task(difficulty: Int, index: Int): ClockTask = ClockGenerator.generate(difficulty.coerceIn(1, 5), seed(difficulty, index))
    fun all(): List<ClockTask> = (1..5).flatMap { d -> (0 until PER_LEVEL).map { task(d, it) } }
}
