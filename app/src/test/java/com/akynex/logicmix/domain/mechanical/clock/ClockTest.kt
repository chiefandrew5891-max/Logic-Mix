package com.akynex.logicmix.domain.mechanical.clock

import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockTest {
    private val one = Rate(1, 1)
    private fun ref() = MechanicalTaskRef(ClockMechanism.ID, "t", 1, 1, 1)
    private fun t(h: Int, m: Int) = ClockMath.norm(h * 60 + m)

    private fun task(clocks: List<ClockSpec>, goal: ClockGoal, mode: ClockMode, options: List<ClockOption> = emptyList(), answer: Int = 0) =
        ClockTask(ref(), clocks, goal, mode, options, answer)

    @Test fun handAnglesAreExact() {
        assertEquals(0, ClockMath.angleHalf(t(12, 0)))
        assertEquals(180, ClockMath.angleHalf(t(3, 0))) // 90 degrees
        assertEquals(360, ClockMath.angleHalf(t(6, 0))) // 180 degrees
        assertEquals(2 * 50, ClockMath.angleHalf(t(2, 20))) // 50 degrees
    }

    @Test fun timeIsCyclicAndTwelveHourOnly() {
        assertEquals("12:00", ClockMath.format(0))
        assertEquals("11:59", ClockMath.format(719))
        assertEquals(t(0, 10), ClockMath.norm(t(11, 50) + 20)) // crosses 12:00
        assertEquals(t(11, 50), ClockMath.norm(t(0, 10) - 20))
        assertEquals(t(2, 0), ClockMath.norm(t(2, 0) + 720))
    }

    @Test fun shiftAcrossTwelveAndBackwards() {
        val fwd = task(listOf(ClockSpec(0, t(11, 40), one)), ClockGoal.ShiftTime(0, 35), ClockMode.SET_TIME)
        assertEquals(setOf(t(0, 15)), ClockSolver.timeAnswers(fwd))
        val back = task(listOf(ClockSpec(0, t(0, 15), one)), ClockGoal.ShiftTime(0, -35), ClockMode.SET_TIME)
        assertEquals(setOf(t(11, 40)), ClockSolver.timeAnswers(back))
    }

    @Test fun handRotationAndFullTurns() {
        assertEquals(setOf(80), ClockSolver.numberAnswers(task(listOf(ClockSpec(0, 0)), ClockGoal.HourTurnMinutes(40), ClockMode.NUMBER)))
        val turn = task(listOf(ClockSpec(0, 0)), ClockGoal.MinuteTurn(90), ClockMode.CHOICE, listOf(ClockOption.Degrees(540), ClockOption.Degrees(180), ClockOption.Degrees(270)))
        assertEquals(listOf(0), ClockSolver.correctIndices(turn)) // 90 min = 540 degrees, more than one turn
        val ccw = task(listOf(ClockSpec(0, t(1, 0))), ClockGoal.TurnTo(0, -120), ClockMode.SET_TIME)
        assertEquals(setOf(t(12, 40)), ClockSolver.timeAnswers(ccw))
    }

    @Test fun angleBetweenHandsUsesSmallerAngle() {
        val a = task(listOf(ClockSpec(0, t(9, 0))), ClockGoal.AngleAt(0), ClockMode.NUMBER)
        assertEquals(setOf(90), ClockSolver.numberAnswers(a)) // not 270
        val b = task(listOf(ClockSpec(0, t(3, 30))), ClockGoal.AngleAt(0), ClockMode.NUMBER)
        assertEquals(setOf(75), ClockSolver.numberAnswers(b))
        val odd = task(listOf(ClockSpec(0, t(12, 1))), ClockGoal.AngleAt(0), ClockMode.NUMBER) // 5.5 degrees
        assertTrue(ClockSolver.numberAnswers(odd).isEmpty())
    }

    @Test fun rangeAnglesAcceptEveryExactMinute() {
        val r = task(listOf(ClockSpec(0, t(3, 0))), ClockGoal.SetAngleInRange(2 * 90, t(3, 0), t(3, 59)), ClockMode.SET_TIME)
        assertEquals(setOf(t(3, 0)), ClockSolver.timeAnswers(r)) // only 3:00 is exactly 90 degrees in that hour
        val s = task(listOf(ClockSpec(0, t(12, 0))), ClockGoal.SetAngleInRange(2 * 180, t(5, 0), t(6, 59)), ClockMode.SET_TIME)
        assertEquals(setOf(t(6, 0)), ClockSolver.timeAnswers(s))
        val p = task(listOf(ClockSpec(0, t(2, 0))), ClockGoal.SetAngleInRange(2 * 60, t(2, 0), t(2, 59)), ClockMode.SET_TIME)
        assertTrue(ClockSolver.timeAnswers(p).all { ClockMath.angleHalf(it) == 120 })
    }

    @Test fun clockSpeeds() {
        assertEquals(t(3, 40), Rate(2, 1).shown(t(1, 0), 80)) // 80 real minutes show 160
        assertEquals(t(1, 40), Rate(1, 2).shown(t(1, 0), 80))
        assertEquals(t(0, 40), Rate(-1, 1).shown(t(1, 0), 20))
        assertEquals(t(11, 50), Rate(-1, 1).shown(t(0, 10), 20))
        assertNull(Rate(1, 2).shown(0, 3)) // never a fractional reading
        assertEquals(Rate(2, 4), Rate(1, 2))
    }

    @Test fun firstMomentIsTheFirstNotAnyLater() {
        // minute hands: A normal, B twice as fast, B starts 12 minutes ahead -> B-A = 12 + t == 0 mod 60 first at t = 48
        val c = listOf(ClockSpec(0, t(2, 0)), ClockSpec(1, t(2, 12), Rate(2, 1)))
        // minute(A)=t, minute(B)=12+2t -> equal when t = 12+2t mod 60 -> t = 48
        val m = task(c, ClockGoal.FirstMinuteHandsMeet(0, 1), ClockMode.NUMBER)
        assertEquals(setOf(48), ClockSolver.numberAnswers(m))
        assertFalse(ClockSolver.isCorrect(m, ClockState(number = 108))) // the later coincidence is not accepted
        val same = task(listOf(ClockSpec(0, 0), ClockSpec(1, 120, Rate(2, 1))), ClockGoal.FirstSameTime(0, 1), ClockMode.NUMBER)
        val st = ClockSolver.numberAnswers(same).first()
        assertEquals(Rate(1, 1).shown(0, st), Rate(2, 1).shown(120, st))
        assertTrue((1 until st).none { Rate(1, 1).shown(0, it) == Rate(2, 1).shown(120, it) })
    }

    @Test fun gearedClockFollowsItsRatio() {
        val c = listOf(ClockSpec(0, 0), ClockSpec(1, t(4, 0), Rate(3, 2), geared = true))
        val g = task(c, ClockGoal.ShownAfter(1, 60), ClockMode.SET_TIME, answer = 1)
        assertEquals(setOf(t(5, 30)), ClockSolver.timeAnswers(g))
    }

    @Test fun choiceTasksHaveExactlyOneRightCard() {
        val c = listOf(ClockSpec(0, t(10, 45)))
        val ok = task(c, ClockGoal.ShiftTime(0, 35), ClockMode.CHOICE, listOf(ClockOption.Time(t(11, 20)), ClockOption.Time(t(10, 10)), ClockOption.Time(t(11, 25))))
        assertEquals(listOf(0), ClockSolver.correctIndices(ok))
        assertTrue(ClockVerifier.problems(ok).isEmpty())
        val two = task(c, ClockGoal.ShiftTime(0, 35), ClockMode.CHOICE, listOf(ClockOption.Time(t(11, 20)), ClockOption.Face(t(11, 20)), ClockOption.Time(t(1, 0))))
        assertFalse(ClockVerifier.problems(two).isEmpty())
    }

    @Test fun gameTwoAttemptsAndNoReveal() {
        val c = listOf(ClockSpec(0, t(10, 0)))
        val tk = task(c, ClockGoal.ShiftTime(0, 30), ClockMode.SET_TIME)
        val g = ClockGame(tk)
        assertTrue(g.setTime(t(10, 20)))
        assertEquals(ClockStatus.PLAYING, g.status)
        assertEquals(2, g.attemptsLeft)
        assertEquals(ClockVerdict.WRONG, g.check())
        assertEquals(ClockVerdict.UNCHANGED, g.check()) // same wrong answer costs nothing
        assertEquals(1, g.attemptsLeft)
        g.setTime(t(10, 25))
        assertEquals(ClockVerdict.LOST, g.check())
        assertTrue(g.locked)
        assertFalse(g.setTime(t(10, 30)))
        val g2 = ClockGame(tk)
        g2.setTime(t(10, 30))
        assertEquals(ClockVerdict.SOLVED, g2.check())
        assertEquals(ClockStatus.SOLVED, g2.status)
    }

    @Test fun anyAcceptedTimeWins() {
        val tk = task(listOf(ClockSpec(0, t(3, 10))), ClockGoal.SetAngleInRange(2 * 60, 0, 719), ClockMode.SET_TIME)
        val answers = ClockSolver.timeAnswers(tk)
        assertTrue(answers.size >= 2)
        for (a in answers) {
            val g = ClockGame(tk)
            g.setTime(a)
            assertEquals(ClockVerdict.SOLVED, g.check())
        }
    }

    @Test fun hintsAreThreeAndGettingMoreConcrete() {
        val tk = task(listOf(ClockSpec(0, t(10, 0))), ClockGoal.ShiftTime(0, 35), ClockMode.SET_TIME)
        val g = ClockGame(tk)
        assertEquals(ClockHint.Hour(10), g.hint())
        assertEquals(ClockHint.Minute(35), g.hint())
        assertEquals(ClockHint.Exact(t(10, 35)), g.hint())
        assertNull(g.hint())
        assertEquals(3, g.hintsUsed)
        // a hint does not spend an attempt and never changes the hands
        assertEquals(2, g.attemptsLeft)
        assertEquals(t(10, 0), g.state.time)
        val cg = ClockGame(task(listOf(ClockSpec(0, t(10, 45))), ClockGoal.ShiftTime(0, 35), ClockMode.CHOICE,
            listOf(ClockOption.Time(t(11, 20)), ClockOption.Time(t(10, 10)), ClockOption.Time(t(11, 25)), ClockOption.Time(t(1, 0)))))
        val h = cg.hint() as ClockHint.Eliminate
        assertNotNull(h)
        assertTrue(h.index != 0)
    }

    @Test fun saveAndRestore() {
        val tk = task(listOf(ClockSpec(0, t(10, 0))), ClockGoal.ShiftTime(0, 30), ClockMode.SET_TIME)
        val g = ClockGame(tk)
        g.setTime(t(10, 20)); g.check(); g.hint()
        val r = ClockGame.restore(tk, g.save())!!
        assertEquals(g.state, r.state)
        assertEquals(1, r.attemptsUsed)
        assertEquals(1, r.hintsUsed)
        assertEquals(ClockVerdict.UNCHANGED, r.check())
        assertNull(ClockGame.restore(tk, "garbage"))
    }

    @Test fun generatorIsDeterministicAndVersioned() {
        for (d in 1..5) {
            val a = ClockGenerator.generate(d, 12345)
            val b = ClockGenerator.generate(d, 12345)
            assertEquals(ClockVerifier.fingerprint(a), ClockVerifier.fingerprint(b))
            assertEquals(ClockGenerator.generatorVersion, a.ref.generatorVersion)
            assertEquals(d, a.ref.difficulty)
        }
    }

    @Test fun catalogHas25ValidVariedTasks() {
        val all = ClockCatalog.all()
        assertEquals(25, all.size)
        assertEquals(25, all.map { ClockVerifier.fingerprint(it) }.toSet().size)
        for (task in all) {
            assertTrue(task.ref.taskId, ClockVerifier.problems(task).isEmpty())
            assertTrue(ClockVerifier.fitsDifficulty(task, task.ref.difficulty))
        }
        for (d in 1..5) {
            val kinds = (0 until 5).map { ClockCatalog.task(d, it) }.map { it.goal.key + it.mode }.toSet()
            assertTrue("D$d variety", kinds.size >= 3)
        }
    }

    @Test fun hundredSeedsPerLevelAreValidAndSolvable() {
        for (d in 1..5) {
            val keys = HashSet<String>()
            for (seed in 1L..100L) {
                val task = ClockGenerator.generate(d, seed)
                assertTrue("D$d/$seed ${ClockVerifier.problems(task)}", ClockVerifier.problems(task).isEmpty())
                assertTrue(ClockVerifier.hasSolution(task))
                assertTrue(ClockVerifier.fitsDifficulty(task, d))
                keys += task.goal.key + task.mode
                // the solver's own answer must win and an arbitrary wrong state must not
                val g = ClockGame(task)
                when (task.mode) {
                    ClockMode.SET_TIME -> g.setTime(ClockSolver.timeAnswers(task).first())
                    ClockMode.NUMBER -> g.setNumber(ClockSolver.numberAnswers(task).first())
                    ClockMode.CHOICE -> g.choose(ClockSolver.correctIndices(task).single())
                }
                assertEquals(ClockVerdict.SOLVED, g.check())
                assertFalse(ClockSolver.isCorrect(task, ClockPuzzle.initialState(task)))
            }
            assertTrue("D$d should mix task kinds", keys.size >= 3)
        }
    }

    @Test fun puzzleRejectsActionsOfOtherModes() {
        val tk = task(listOf(ClockSpec(0, 0)), ClockGoal.HourTurnMinutes(10), ClockMode.NUMBER)
        val s = ClockPuzzle.initialState(tk)
        assertFalse(ClockPuzzle.isLegal(tk, s, ClockAction.SetTime(5)))
        assertFalse(ClockPuzzle.isLegal(tk, s, ClockAction.Choose(0)))
        assertFalse(ClockPuzzle.isLegal(tk, s, ClockAction.Check))
        assertTrue(ClockPuzzle.isLegal(tk, s, ClockAction.SetNumber(20)))
    }

    @Test fun codecRoundTripAndRejectsBadInput() {
        val s = ClockState(time = 359, number = 12, choice = 2, solved = true)
        assertEquals(s, ClockStateCodec.decode(1, ClockStateCodec.encode(s)))
        assertNull(ClockStateCodec.decode(2, ClockStateCodec.encode(s)))
        assertNull(ClockStateCodec.decode(1, "0;900;0;-1"))
    }
}

class ClockLayoutTest {
    private fun t(h: Int, m: Int) = ClockMath.norm(h * 60 + m)

    @Test fun dialsFitTheFieldWidthForEveryCountAndScreen() {
        for (width in listOf(300.0, 328.0, 360.0, 412.0)) for (count in 1..3) {
            val size = ClockLayout.dialSize(count, width, 8.0)
            assertTrue(size > 60.0)
            assertTrue("n=$count w=$width", ClockLayout.rowWidth(count, size, 8.0) <= width + 1e-9)
        }
    }

    @Test fun everyDrawnPartStaysInsideTheDialSquare() {
        val size = 100.0
        assertTrue(ClockLayout.maxReach() <= 1.0) // fractions of half the square
        for (m in 0 until ClockMath.CYCLE step 7) {
            for ((frac, deg) in listOf(ClockLayout.MINUTE_HAND to ClockLayout.minuteDeg(m), ClockLayout.HOUR_HAND to ClockLayout.hourDeg(m), -ClockLayout.TAIL to ClockLayout.minuteDeg(m))) {
                val (x, y) = ClockLayout.tip(size, frac, deg)
                assertTrue(Math.abs(x) <= size / 2 && Math.abs(y) <= size / 2)
                assertTrue(Math.hypot(x, y) <= ClockLayout.faceRadius(size) * ClockLayout.TICK_OUTER)
            }
        }
        assertTrue(ClockLayout.HOUR_HAND < ClockLayout.MINUTE_HAND)
    }

    @Test fun handsPointWhereTheyShould() {
        val (x, y) = ClockLayout.tip(100.0, 1.0, ClockLayout.minuteDeg(t(12, 15)))
        assertTrue(x > 0 && Math.abs(y) < 1e-9) // 3 o'clock direction
        assertEquals(97.5, ClockLayout.hourDeg(t(3, 15)), 1e-9)
        assertEquals(90.0, ClockLayout.minuteDeg(t(3, 15)), 1e-9)
    }

    @Test fun angleSectorIsTheSmallerOne() {
        val (s, w) = ClockLayout.sector(t(9, 0))
        assertEquals(90.0, w, 1e-9)
        assertEquals(270.0, s, 1e-9)
        for (m in 0 until ClockMath.CYCLE) assertEquals(ClockMath.angleHalf(m) / 2.0, ClockLayout.sector(m).second, 1e-9)
    }

    @Test fun draggingKeepsHandsLinkedAcrossTwelve() {
        assertEquals(t(2, 10), ClockLayout.dragTo(t(2, 5), 60.0)) // 10 minutes
        assertEquals(t(3, 2), ClockLayout.dragTo(t(2, 58), 12.0)) // forwards over 12: hour grows
        assertEquals(t(1, 57), ClockLayout.dragTo(t(2, 2), 342.0)) // backwards over 12: hour shrinks
        assertEquals(t(0, 5), ClockLayout.dragTo(t(11, 55), 30.0)) // 11:55 -> 12:05 wraps the cycle
        assertEquals(t(5, 30), ClockLayout.dragTo(t(5, 30), 180.0))
    }
}
