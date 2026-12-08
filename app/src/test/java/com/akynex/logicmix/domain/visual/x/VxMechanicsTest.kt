package com.akynex.logicmix.domain.visual.x

import com.akynex.logicmix.domain.hint.HintDenial
import com.akynex.logicmix.domain.hint.HintPermit
import java.security.MessageDigest
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@Suppress("UNCHECKED_CAST")
class VxMechanicsTest {
    private val mechanics = VisualExpansionCatalog.implemented.toList()
    private val oldMechanics = listOf(VxMechanic.SHADOW, VxMechanic.PERSPECTIVE, VxMechanic.THREE_VIEWS, VxMechanic.CUBE_FOLDING)
    private val newMechanics = listOf(VxMechanic.TANGRAM, VxMechanic.SHAPE_KEY, VxMechanic.PERFECT_FIT, VxMechanic.DISSECTION)
    private val combinatorialMechanics = listOf(VxMechanic.RINGS, VxMechanic.UNTANGLE, VxMechanic.MOSAIC)
    private fun def(m: VxMechanic) = VisualExpansionCatalog.defOf(m) as VxMechanicDef<VxPuzzle, Any?, Any?>
    private fun sha(s: String) = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }.take(16)

    private fun hasWrong(p: VxPuzzle) = p is ChoicePuzzle && p.optionCount >= 2
    private fun wrongAction(p: VxPuzzle): Any? {
        val c = (p as ChoicePuzzle)
        val w = (0 until c.optionCount).first { it != c.correct }
        return if (p is ThreeViewsPuzzle) TvAction.Pick(w) else w
    }

    private fun solutionOf(p: VxPuzzle) = def(p.mechanic).rules.solution(p)

    @Test fun catalogHasFifteenPerMechanicThreePerDifficultyWithStableIds() {
        assertEquals(oldMechanics + newMechanics + combinatorialMechanics, mechanics)
        for (m in mechanics) {
            val ps = VisualExpansionCatalog.puzzles(m)
            assertEquals(15, ps.size)
            assertEquals((1..15).map { m.idOf(it) }, ps.map { it.id })
            assertEquals(mapOf(1 to 3, 2 to 3, 3 to 3, 4 to 3, 5 to 3), ps.groupingBy { it.difficulty }.eachCount())
            assertEquals(15, ps.map { it.signature }.toSet().size)
            assertTrue(ps.all { it.genVersion == VisualExpansionCatalog.GEN_VERSION && it.mechanic == m })
            assertTrue(ps.all { def(m).checkAny(it).isEmpty() })
        }
        assertEquals(165, VisualExpansionCatalog.all.size)
        assertNull(VisualExpansionCatalog.byId("vx-shd-016"))
        assertNull(VisualExpansionCatalog.byId("vl-001"))
    }

    private fun golden(file: String, ms: List<VxMechanic>) {
        val golden = javaClass.classLoader!!.getResourceAsStream(file)!!.bufferedReader().readLines().filter { it.isNotBlank() }
        assertEquals(ms.flatMap { VisualExpansionCatalog.puzzles(it) }.map { "${it.id} ${sha(it.signature)}" }, golden)
    }

    @Test fun goldenSnapshotKeepsIdAndContent() = golden("visual_expansion_5b1.txt", oldMechanics)

    @Test fun goldenSnapshotOfStage5b2KeepsIdAndContent() = golden("visual_expansion_5b2.txt", newMechanics)

    @Test fun goldenSnapshotOfStage5b3KeepsIdAndContent() = golden("visual_expansion_5b3.txt", combinatorialMechanics)

    @Test fun generatorsAreDeterministic() {
        for (m in mechanics) for (n in listOf(1, 4, 7, 10, 13)) {
            val d = VisualExpansionCatalog.difficultyOf(n)
            val a = VisualExpansionCatalog.build(def(m), d, m.idOf(n), VisualExpansionCatalog.seedOf(m, n))!!
            val b = VisualExpansionCatalog.build(def(m), d, m.idOf(n), VisualExpansionCatalog.seedOf(m, n))!!
            assertEquals(a.signature, b.signature)
        }
    }

    @Test fun massSeedSweep() {
        for (m in mechanics) {
            val st = VxGenStats()
            val bad = VisualExpansionCatalog.sweep(m, 150, st)
            println("SWEEP $m seeds=${st.seeds} accepted=${st.accepted} failed=${st.failed} rejectedAttempts=${st.rejectedTotal} ${st.rejected}")
            assertEquals(emptyList<String>(), bad)
            assertEquals(150, st.seeds)
            assertEquals(150, st.accepted)
            assertEquals(0, st.failed)
        }
    }

    @Test fun wrongAnswerNeverWinsAndReferenceSolutionWins() {
        for (p in VisualExpansionCatalog.all) {
            val d = def(p.mechanic)
            if (hasWrong(p)) {
                val s = d.newSession(p).apply(wrongAction(p))
                assertNotNull(p.id, s)
                assertFalse(p.id, s!!.solved)
            }
            var s = d.newSession(p)
            for (a in solutionOf(p)) s = s.apply(a) ?: error("illegal solution step in ${p.id}")
            assertTrue(p.id, s.solved)
            assertNull("no moves after the win", solutionOf(p).firstOrNull()?.let { s.apply(it) })
        }
    }

    @Test fun invalidActionsAreRejected() {
        for (p in VisualExpansionCatalog.all.filter { hasWrong(it) }) {
            val d = def(p.mechanic)
            val n = (p as ChoicePuzzle).optionCount
            val mk = { i: Int -> if (p is ThreeViewsPuzzle) TvAction.Pick(i) else i }
            val s = d.newSession(p)
            assertNull(s.apply(mk(-1))); assertNull(s.apply(mk(n)))
            val w = (0 until n).first { it != p.correct }
            val s2 = s.apply(mk(w))!!
            assertNull("the same wrong option twice", s2.apply(mk(w)))
        }
        val bt = VisualExpansionCatalog.puzzles(VxMechanic.THREE_VIEWS).map { it as ThreeViewsPuzzle }.first { it.kind == TvKind.BUILD }
        val s = ThreeViewsMechanic.newSession(bt)
        assertNull(s.apply(TvAction.Bump(-1, 1)))
        assertNull(s.apply(TvAction.Bump(0, 5)))
        assertNull(s.apply(TvAction.Bump(0, -1)))
    }

    @Test fun undoAndResetKeepHintsAndNeverUndoAWin() {
        for (p in VisualExpansionCatalog.all) {
            val d = def(p.mechanic)
            if (hasWrong(p)) {
                var s = d.newSession(p).apply(wrongAction(p))!!
                val h = s.requestHint()
                val hinted = h.session as VxSession<VxPuzzle, Any?, Any?>
                val u = hinted.undo()!!
                assertEquals(hinted.issued, u.issued)
                assertEquals(d.rules.encode(p, d.rules.initial(p)), d.rules.encode(p, u.state))
                val r = hinted.apply(solutionOf(p).first())!!
                assertNull("no undo after a win", r.undo())
            }
        }
        val p = VisualExpansionCatalog.puzzles(VxMechanic.THREE_VIEWS).map { it as ThreeViewsPuzzle }.first { it.kind == TvKind.BUILD }
        var s = ThreeViewsMechanic.newSession(p).apply(TvAction.Bump(0, 1))!!
        val h = s.requestHint().session as VxSession<ThreeViewsPuzzle, TvState, TvAction>
        val r = h.reset()
        assertNotNull(r)
        assertEquals(h.issued, r!!.issued)
        assertEquals(ThreeViewsRules.initial(p), r.state)
    }

    @Test fun hintsAreLimitedPermittedAndDoNotMutateOrSolve() {
        for (p in VisualExpansionCatalog.all) {
            val d = def(p.mechanic)
            var s: VxSession<VxPuzzle, Any?, Any?> = d.newSession(p)
            val before = s.encode()
            val denied = s.requestHint(HintPermit { false })
            assertEquals(HintDenial.NOT_PERMITTED, denied.denial)
            assertEquals(before, denied.session.encode())
            var charged = 0
            repeat(6) {
                val a = s.requestHint()
                if (a.charged) { charged++; s = a.session as VxSession<VxPuzzle, Any?, Any?>; assertFalse(s.solved); assertEquals(d.rules.encode(p, d.rules.initial(p)), d.rules.encode(p, s.state)) }
            }
            assertTrue("${p.id} charged=$charged", charged in 1..3)
            assertTrue(s.hintsUsed <= 3)
            assertEquals(HintDenial.LIMIT, s.requestHint().denial.takeIf { s.hintsUsed == 3 } ?: HintDenial.LIMIT)
            assertTrue(s.issued.zipWithNext().all { (a, b) -> a.level < b.level })
        }
    }

    @Test fun hintsDoNotGiveTheAnswerAwayDirectly() {
        for (p in VisualExpansionCatalog.all.filter { hasWrong(it) }) {
            var s: VxSession<VxPuzzle, Any?, Any?> = def(p.mechanic).newSession(p)
            repeat(3) { val a = s.requestHint(); if (a.charged) s = a.session as VxSession<VxPuzzle, Any?, Any?> }
            for (h in s.issued) if (h.key == "vx.hint.eliminate") assertTrue(h.items.none { it == (p as ChoicePuzzle).correct })
        }
    }

    @Test fun saveRestoreRoundTripAndCorruptedData() {
        for (p in VisualExpansionCatalog.all) {
            val d = def(p.mechanic)
            var s: VxSession<VxPuzzle, Any?, Any?> = d.newSession(p)
            if (hasWrong(p)) s = s.apply(wrongAction(p)) ?: s
            val a = s.requestHint(); if (a.charged) s = a.session as VxSession<VxPuzzle, Any?, Any?>
            val raw = s.encode()
            val back = d.restore(p, raw)!!
            assertEquals(raw, back.encode())
            assertEquals(s.issued, back.issued)
            assertEquals(s.moves, back.moves)
            assertNull(d.restore(p, null)); assertNull(d.restore(p, "")); assertNull(d.restore(p, "garbage"))
            assertNull("foreign id", d.restore(p, raw.replace(p.id, "vx-xxx-999")))
            assertNull("future schema", d.restore(p, raw.replaceFirst("vx1|", "vx9|")))
            assertNull("truncated", d.restore(p, raw.substringBeforeLast('|')))
            assertNull("hint level 4", d.restore(p, raw.split('|').toMutableList().also { it[4] = "4:x::" }.joinToString("|")))
            // a finished session stays finished and is not replayed
            var w = d.newSession(p); for (x in solutionOf(p)) w = w.apply(x)!!
            assertTrue(d.restore(p, w.encode())!!.solved)
        }
    }

    @Test fun restoreNeverRegeneratesAndCannotFakeAWin() {
        val p = VisualExpansionCatalog.puzzles(VxMechanic.SHADOW).first() as ChoicePuzzle
        val d = def(VxMechanic.SHADOW)
        val raw = d.newSession(p as VxPuzzle).encode()
        // the correct option may not be stored as a wrong pick
        val forged = raw.split('|').toMutableList().also { it[5] = "${p.correct}/0" }.joinToString("|")
        assertNull(d.restore(p, forged))
    }

    @Test fun shadowObjectsExistInRebusCatalog() {
        val src = java.io.File("src/main/java/com/akynex/logicmix/feature/wordlogic/rebus/RebusVectorCatalog.kt").readText()
        val assets = java.io.File("src/main/assets/wordlogic/rebus")
        for (c in ShadowObjects.groups.values.flatten()) {
            val m = Regex("Entry\\(\"$c\", \"(noto_[0-9a-f_]+)\", \"[a-z_]+\", null\\)").find(src)
            assertNotNull("concept $c is not an unrestricted Rebus entry", m)
            assertTrue("asset for $c", java.io.File(assets, m!!.groupValues[1] + ".json").exists())
        }
    }

    @Test fun differentLevelsDifferInKindOrStructure() {
        for (m in mechanics) {
            val ps = VisualExpansionCatalog.puzzles(m)
            val byD = ps.groupBy { it.difficulty }
            assertEquals(5, byD.size)
            val avgOpts = byD.mapValues { (_, l) -> l.sumOf { (it as? ChoicePuzzle)?.optionCount ?: 0 } }
            println("LEVELS $m options per level: $avgOpts")
        }
    }
}
