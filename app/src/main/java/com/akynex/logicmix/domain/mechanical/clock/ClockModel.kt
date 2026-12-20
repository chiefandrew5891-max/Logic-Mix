package com.akynex.logicmix.domain.mechanical.clock

import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import kotlin.math.abs
import kotlin.math.min

object ClockMechanism {
    const val ID = "ml.clockwork"
}

/**
 * Time on a 12-hour dial is a whole number of minutes 0..719 (0 is 12:00). Only the 12-hour dial exists, so there is
 * no AM/PM and no 24-hour reading anywhere. Hands are exact: the minute hand moves 6 degrees a minute and the hour hand
 * 0.5 degrees a minute, so angles are kept in half-degrees (an Int) and never rounded.
 */
object ClockMath {
    const val CYCLE = 720

    fun norm(m: Int) = Math.floorMod(m, CYCLE)
    fun hour(m: Int) = norm(m) / 60
    fun minute(m: Int) = norm(m) % 60

    /** Hour hand position in half-degrees from 12 o'clock (one per minute of the cycle). */
    fun hourHalf(m: Int) = norm(m)

    /** Minute hand position in half-degrees from 12 o'clock (12 per minute). */
    fun minuteHalf(m: Int) = minute(m) * 12

    /** The smaller angle between the hands, in half-degrees (0..360). */
    fun angleHalf(m: Int): Int {
        val d = abs(hourHalf(m) - minuteHalf(m))
        return min(d, CYCLE - d)
    }

    fun format(m: Int): String {
        val h = hour(m).let { if (it == 0) 12 else it }
        return "$h:${minute(m).toString().padStart(2, '0')}"
    }
}

/** Speed of a clock: shown minutes per real minute is [num]/[den]; a negative [num] runs backwards. */
class Rate(val num: Int, val den: Int) {
    init { require(num != 0 && den > 0) { "bad rate" } }

    /** The shown time after [delta] real minutes, or null when that is not a whole minute. */
    fun shown(start: Int, delta: Int): Int? {
        val p = num.toLong() * delta
        if (p % den != 0L) return null
        return Math.floorMod(start + p / den, ClockMath.CYCLE.toLong()).toInt()
    }

    override fun equals(other: Any?) = other is Rate && other.num * den == num * other.den
    override fun hashCode() = (num.toDouble() / den).hashCode()
    override fun toString() = if (den == 1) "$num" else "$num/$den"
}

/** One dial: its [start] reading and how fast it runs; [geared] marks a dial driven through gears by the first one (drawn with a small gear). */
class ClockSpec(val id: Int, val start: Int, val rate: Rate = Rate(1, 1), val geared: Boolean = false)

sealed class ClockGoal {
    /** The clock's time moved by [delta] minutes (negative: earlier). */
    class ShiftTime(val clock: Int, val delta: Int) : ClockGoal()

    /** Degrees the minute hand turns while [delta] minutes pass on a standard clock. */
    class MinuteTurn(val delta: Int) : ClockGoal()

    /** Minutes that pass while the hour hand turns [degrees]. */
    class HourTurnMinutes(val degrees: Int) : ClockGoal()

    /** The minute hand is turned by [degrees] (negative: counter-clockwise) from the clock's start. */
    class TurnTo(val clock: Int, val degrees: Int) : ClockGoal()

    /** The smaller angle between the hands of the clock's start time. */
    class AngleAt(val clock: Int) : ClockGoal()

    /** The clock whose hands form exactly [halfDeg] half-degrees. */
    class FaceWithAngle(val halfDeg: Int) : ClockGoal()

    /** Any time in [from]..[to] (minutes of the cycle, inclusive, no wrap) where the hands form exactly [halfDeg]. */
    class SetAngleInRange(val halfDeg: Int, val from: Int, val to: Int) : ClockGoal()

    /** What the clock shows after [delta] real minutes, running at its own speed. */
    class ShownAfter(val clock: Int, val delta: Int) : ClockGoal()

    /** Which dial shows [target] after [delta] real minutes. */
    class WhichDial(val target: Int, val delta: Int) : ClockGoal()

    /** Whole minutes from the start reading of clock [a] forward to the start reading of clock [b]. */
    class BetweenTimes(val a: Int, val b: Int) : ClockGoal()

    /** The first number of real minutes (at least 1) after which the clock shows [shown]. */
    class RealUntilShows(val clock: Int, val shown: Int) : ClockGoal()

    /** The first moment (real minutes after the start, at least 1) when the minute hands of both clocks point the same way. */
    class FirstMinuteHandsMeet(val a: Int, val b: Int) : ClockGoal()

    /** The first moment (real minutes after the start, at least 1) when both clocks show the same time. */
    class FirstSameTime(val a: Int, val b: Int) : ClockGoal()

    val key: String
        get() = when (this) {
            is ShiftTime -> "shift"
            is MinuteTurn -> "turn"
            is HourTurnMinutes -> "hourturn"
            is TurnTo -> "turnto"
            is AngleAt -> "angle"
            is FaceWithAngle -> "face"
            is SetAngleInRange -> "setangle"
            is ShownAfter -> "shown"
            is WhichDial -> "dial"
            is BetweenTimes -> "between"
            is RealUntilShows -> "real"
            is FirstMinuteHandsMeet -> "meet"
            is FirstSameTime -> "same"
        }
}

sealed class ClockOption {
    data class Time(val minute: Int) : ClockOption()
    data class Face(val minute: Int) : ClockOption()
    data class Degrees(val degrees: Int) : ClockOption()
    data class Minutes(val minutes: Int) : ClockOption()
    data class Dial(val clock: Int) : ClockOption()
}

/** SET_TIME: the player sets the hands; CHOICE: picks a lettered card; NUMBER: sets a number with the steppers. */
enum class ClockMode { SET_TIME, CHOICE, NUMBER }

class ClockTask(
    val ref: MechanicalTaskRef,
    val clocks: List<ClockSpec>,
    val goal: ClockGoal,
    val mode: ClockMode,
    val options: List<ClockOption> = emptyList(),
    val answerClock: Int = 0,
) {
    val startTime: Int get() = clocks[answerClock].start
}

/** [time] is the hands of the answer clock, [number] the stepper value, [choice] the picked card (-1 none). */
data class ClockState(
    val time: Int = 0,
    val number: Int = 0,
    val choice: Int = -1,
    val solved: Boolean = false,
)

sealed class ClockAction {
    data class SetTime(val minute: Int) : ClockAction()
    data class SetNumber(val value: Int) : ClockAction()
    data class Choose(val index: Int) : ClockAction()
    object Check : ClockAction()
}

/** What a hint says; hints only ever concern the current task. */
sealed class ClockHint {
    data class Eliminate(val index: Int) : ClockHint()
    data class Hour(val hour: Int) : ClockHint()
    data class Minute(val minute: Int) : ClockHint()
    data class Exact(val minute: Int) : ClockHint()
    data class Range(val low: Int, val high: Int) : ClockHint()
    data class Number(val value: Int) : ClockHint()
}
