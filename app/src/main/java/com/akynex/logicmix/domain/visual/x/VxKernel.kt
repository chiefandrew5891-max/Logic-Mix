package com.akynex.logicmix.domain.visual.x

import com.akynex.logicmix.domain.hint.HintDenial
import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintRequest
import kotlin.random.Random

/** The 15 Stage 5 mechanics. [code] is the id infix (vx-<code>-NNN); [profileKey] is the MechanicClassification key. */
enum class VxMechanic(val code: String, val profileKey: String) {
    SHADOW("shdw", "visual.x.shadow"), PERSPECTIVE("persp", "visual.x.perspective"), RINGS("ring", "visual.x.rings"),
    SHAPE_KEY("skey", "visual.x.shapekey"), UNTANGLE("untg", "visual.x.untangle"), TANGRAM("tan", "visual.x.tangram"),
    PERFECT_FIT("pfit", "visual.x.perfectfit"), CUBE_FOLDING("cube", "visual.x.cubefold"), THREE_VIEWS("view3", "visual.x.threeviews"),
    PAPER_FOLDING("fold", "visual.x.paperfold"), MIRROR("mirr", "visual.x.mirror"), NONOGRAM("nono", "visual.x.nonogram"),
    MOSAIC("mos", "visual.x.mosaic"), DISSECTION("diss", "visual.x.dissection"), HIDDEN("hid", "visual.x.hidden");

    fun idOf(n: Int) = "vx-$code-%03d".format(n)

    companion object {
        /** Parses "vx-<code>-NNN"; null for anything else (including the legacy vl-/vg-/vi- ids). */
        fun parseId(id: String): Pair<VxMechanic, Int>? {
            val p = id.split('-')
            if (p.size != 3 || p[0] != "vx") return null
            val m = entries.firstOrNull { it.code == p[1] } ?: return null
            return p[2].toIntOrNull()?.takeIf { it > 0 }?.let { m to it }
        }
    }
}

/**
 * A language-neutral puzzle, always rebuilt from (mechanic, difficulty, seed, [genVersion]). The output of a published generator
 * version must never change (add a new version instead), so a saved id keeps meaning the same puzzle.
 */
interface VxPuzzle {
    val id: String
    val mechanic: VxMechanic
    val difficulty: Int
    val genVersion: Int

    /** Canonical text of everything that defines the puzzle; hashed into the golden catalog snapshot. */
    val signature: String
}

/**
 * A hint for the UI. Everything is numeric so it stays language independent: [key] picks the text (strings arrive in Stage 5D),
 * [items] and [params] say what to highlight (meaning documented per mechanic). A hint never changes the board.
 */
data class VxHint(val level: Int, val key: String, val items: List<Int> = emptyList(), val params: List<Int> = emptyList()) {
    fun encode() = "$level:$key:${items.joinToString(".")}:${params.joinToString(".")}"

    companion object {
        fun decode(raw: String): VxHint? {
            val p = raw.split(':')
            if (p.size != 4) return null
            val level = p[0].toIntOrNull() ?: return null
            fun ints(s: String): List<Int>? = if (s.isEmpty()) emptyList() else s.split('.').map { it.toIntOrNull() ?: return null }
            return VxHint(level, p[1], ints(p[2]) ?: return null, ints(p[3]) ?: return null)
        }
    }
}

/** The mathematical model of one mechanic: the single source of truth for legality, victory and hints. */
interface VxRules<P : VxPuzzle, S, A> {
    fun initial(p: P): S

    /** The next state, or null when the action is illegal (nothing changes). */
    fun apply(p: P, s: S, a: A): S?

    fun isSolved(p: P, s: S): Boolean

    /** Hint [level] (1..3) for the current state, or null when it would add nothing. */
    fun hint(p: P, s: S, level: Int): VxHint?

    /** Same with a cooperative budget (time limit and cancellation) for hints that may search; null when the budget runs out. */
    fun hint(p: P, s: S, level: Int, budget: SearchBudget?): VxHint? = hint(p, s, level)

    /** Text without '|' and '~'. */
    fun encode(p: P, s: S): String

    /** Null when the text is damaged or does not fit the puzzle. */
    fun decode(p: P, raw: String): S?

    /** Some action sequence that solves the puzzle from [initial]; for self checks only, never to judge the player. */
    fun solution(p: P): List<A>
}

class VxHintAttempt(val session: VxSession<*, *, *>, val hint: VxHint?, val charged: Boolean, val denial: HintDenial?)

/**
 * One play-through, immutable. Hints are capped at [MAX_HINTS]; the allowance lives in [issued] and is persisted,
 * so Undo, Reset and restore cannot give it back.
 */
class VxSession<P : VxPuzzle, S, A>(
    val puzzle: P,
    private val rules: VxRules<P, S, A>,
    val state: S,
    private val history: List<S> = emptyList(),
    val issued: List<VxHint> = emptyList(),
    val moves: Int = 0,
    val revision: Long = 0,
) {
    val solved: Boolean get() = rules.isSolved(puzzle, state)
    val hintsUsed: Int get() = issued.size
    val canUndo: Boolean get() = !solved && history.isNotEmpty()

    private fun next(s: S, h: List<S>, moves: Int = this.moves) = VxSession(puzzle, rules, s, h, issued, moves, revision + 1)

    fun apply(a: A): VxSession<P, S, A>? {
        if (solved) return null
        val n = rules.apply(puzzle, state, a) ?: return null
        return next(n, (history + listOf(state)).takeLast(MAX_HISTORY), moves + 1)
    }

    fun undo(): VxSession<P, S, A>? = if (!canUndo) null else next(history.last(), history.dropLast(1))

    fun reset(): VxSession<P, S, A>? {
        if (solved) return null
        val init = rules.initial(puzzle)
        if (rules.encode(puzzle, init) == rules.encode(puzzle, state)) return null
        return next(init, (history + listOf(state)).takeLast(MAX_HISTORY))
    }

    /** Availability -> usefulness -> permit -> publish. The allowance is spent only when a new, different hint is published. */
    /** Pass a [budget] when running off the main thread: a cancelled or exhausted search charges nothing. */
    fun requestHint(permit: HintPermit = HintPermit.Local, budget: SearchBudget? = null): VxHintAttempt {
        if (solved) return VxHintAttempt(this, null, false, HintDenial.SOLVED)
        if (issued.size >= MAX_HINTS) return VxHintAttempt(this, issued.lastOrNull(), false, HintDenial.LIMIT)
        // Levels whose hint would add nothing are skipped, so a useless level never blocks the later ones.
        var level = (issued.lastOrNull()?.level ?: 0) + 1
        var h: VxHint? = null
        while (level <= MAX_HINTS && h == null && budget?.stopped != true) { h = rules.hint(puzzle, state, level, budget)?.takeIf { it.level == level }; level++ }
        val hint = h ?: return VxHintAttempt(this, null, false, HintDenial.NOTHING_USEFUL)
        issued.firstOrNull { it.key == hint.key && it.items == hint.items && it.params == hint.params }
            ?.let { return VxHintAttempt(this, it, false, HintDenial.NOTHING_USEFUL) }
        if (!permit.allow(HintRequest(puzzle.id, hint.level))) return VxHintAttempt(this, null, false, HintDenial.NOT_PERMITTED)
        return VxHintAttempt(VxSession(puzzle, rules, state, history, issued + hint, moves, revision + 1), hint, true, null)
    }

    /** vx1|id|genVersion|moves|hints(;)|state|history(~) */
    fun encode(): String = listOf(
        "vx1", puzzle.id, puzzle.genVersion.toString(), moves.toString(), issued.joinToString(";") { it.encode() },
        rules.encode(puzzle, state), history.joinToString("~") { rules.encode(puzzle, it) },
    ).joinToString("|")

    companion object {
        const val MAX_HINTS = 3
        const val MAX_HISTORY = 60

        /** Null for damaged, foreign or version-incompatible data; the caller then starts the same puzzle fresh. */
        fun <P : VxPuzzle, S, A> restore(puzzle: P, rules: VxRules<P, S, A>, raw: String?): VxSession<P, S, A>? {
            if (raw == null) return null
            return runCatching {
                val f = raw.split('|')
                if (f.size != 7 || f[0] != "vx1" || f[1] != puzzle.id || f[2] != puzzle.genVersion.toString()) return@runCatching null
                val moves = f[3].toInt()
                if (moves < 0) return@runCatching null
                val hints = if (f[4].isEmpty()) emptyList() else f[4].split(';').map { VxHint.decode(it) ?: return@runCatching null }
                if (hints.size > MAX_HINTS || hints.any { it.level !in 1..MAX_HINTS } || hints.zipWithNext().any { (a, b) -> b.level <= a.level }) return@runCatching null
                val state = rules.decode(puzzle, f[5]) ?: return@runCatching null
                val hist = if (f[6].isEmpty()) emptyList() else f[6].split('~').map { rules.decode(puzzle, it) ?: return@runCatching null }
                VxSession(puzzle, rules, state, hist, hints, moves)
            }.getOrNull()
        }
    }
}

/** Result of one generation attempt: a puzzle, or the reason this configuration was rejected. */
class GenOut<P>(val puzzle: P?, val reason: String?) {
    companion object {
        fun <P> ok(p: P) = GenOut(p, null)
        fun <P> reject(why: String) = GenOut<P>(null, why)
    }
}

/** One mechanic: versioned generator, rules and generic self checks. */
abstract class VxMechanicDef<P : VxPuzzle, S, A>(val mechanic: VxMechanic, val rules: VxRules<P, S, A>) {
    /** One deterministic attempt; must terminate quickly and not throw for valid input. */
    abstract fun generateOnce(d: Int, rnd: Random, id: String, genVersion: Int): GenOut<P>

    /** Mechanic specific structural checks (unique answers, distinct options...). */
    open fun problems(p: P): List<String> = emptyList()

    @Suppress("UNCHECKED_CAST")
    fun checkAny(p: VxPuzzle): List<String> = check(p as P)

    fun newSession(p: P) = VxSession(p, rules, rules.initial(p))

    fun restore(p: P, raw: String?): VxSession<P, S, A>? = VxSession.restore(p, rules, raw)

    @Suppress("UNCHECKED_CAST")
    fun newSessionAny(p: VxPuzzle): VxSession<*, *, *> = newSession(p as P)

    @Suppress("UNCHECKED_CAST")
    fun restoreAny(p: VxPuzzle, raw: String?): VxSession<*, *, *>? = restore(p as P, raw)

    /** Generic checks for every accepted puzzle: no false win, the reference solution wins, hints do not mutate. */
    fun check(p: P): List<String> {
        val out = problems(p).toMutableList()
        val init = rules.initial(p)
        if (rules.isSolved(p, init)) out += "solved at the start"
        var s: VxSession<P, S, A>? = newSession(p)
        val sol = rules.solution(p)
        if (sol.isEmpty()) out += "no reference solution"
        for ((i, a) in sol.withIndex()) {
            val cur = s ?: break
            if (cur.solved) { out += "solved before the last solution step"; break }
            s = cur.apply(a)
            if (s == null) out += "solution step $i is illegal"
        }
        if (s != null && !s.solved) out += "reference solution does not win"
        val before = rules.encode(p, init)
        for (lv in 1..3) rules.hint(p, init, lv)?.let { h ->
            if (h.level != lv) out += "hint level mismatch"
            if (rules.encode(p, init) != before) out += "hint mutated the state"
        }
        val rt = newSession(p).let { restore(p, it.encode()) }
        if (rt == null || rt.encode() != newSession(p).encode()) out += "save/restore roundtrip failed"
        return out
    }
}
