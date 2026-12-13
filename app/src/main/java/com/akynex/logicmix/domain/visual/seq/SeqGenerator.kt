package com.akynex.logicmix.domain.visual.seq

import com.akynex.logicmix.domain.visual.x.SearchBudget
import java.util.Random

enum class SK { ROT, PROG, ALTROT, MIRROR, CSHIFT, CCYCLE, CSWAP, SCALE, MORPH, GROW, SHRINK, MSHIFT, MXOR, AND, OR, XOR, INVERT, SPIN }
enum class Wrap { NONE, EVERY2, COND, ALT }

/** One rule of a recipe: [wrap] COND reads layer [arg]; ALT pairs this slot with the next slot (which must act on the same layer). */
class Slot(val kind: SK, val layer: Int, val wrap: Wrap = Wrap.NONE, val arg: Int = 0, val other: Int = -1)

/** Catalog entry: no pictures, only the recipe. [answerPos] is the planned position (0-3) of the correct option. */
class SeqSpec(val id: String, val difficulty: Int, val template: String, val seed: Long, val slots: List<Slot>, val answerPos: Int, val family: String)

/** A fully built and verified task. [seed] is the seed that actually produced it (spec seed plus retry offset). */
class SeqTask(
    val spec: SeqSpec, val seed: Long, val model: SeqModel, val options: List<SeqState>, val correct: Int,
    val distractors: Map<Int, Distractor>, val difficulty: SeqDifficulty, val motifs: Set<Motif>,
) {
    val id: String get() = spec.id
    val shown: List<SeqState> get() = model.states.subList(0, 4)
}

object SeqGenerator {
    private const val ATTEMPTS = 300

    /** Test hook: receives the reason of every rejected attempt. */
    @Volatile var trace: ((String) -> Unit)? = null
    private fun rej(why: String): SeqTask? { trace?.invoke(why); return null }

    /** Deterministic: the same spec always yields the same task. Null only if the budget ran out or no attempt passed all checks. */
    fun generate(spec: SeqSpec, budget: SearchBudget? = null): SeqTask? {
        for (attempt in 0 until ATTEMPTS) {
            if (budget != null && !budget.tick()) return null
            val seed = spec.seed * 1000 + attempt
            build(spec, seed, budget)?.let { return it }
        }
        return null
    }

    private fun build(spec: SeqSpec, seed: Long, budget: SearchBudget?): SeqTask? {
        val rnd = Random(seed)
        val tpl = SeqTemplates.byKey(spec.template)
        val over = HashMap<Int, Int>()
        val ns = tpl.layers.map { lt -> lt.ns[rnd.nextInt(lt.ns.size)] }
        for (i in ns.indices) over[i] = ns[i]
        for (s in spec.slots) if (s.kind == SK.AND || s.kind == SK.OR || s.kind == SK.XOR) over[s.other] = ns[s.layer]
        var state = tpl.instantiate(rnd, over)
        val rules = ArrayList<SeqRule>()
        val pending = ArrayList<Triple<Int, Int, SeqRule>>() // rule index, source layer, inner rule
        var i = 0
        while (i < spec.slots.size) {
            val s = spec.slots[i]
            var (r, st) = make(s, state, rnd) ?: return rej("make ${s.kind}")
            state = st
            if (s.wrap == Wrap.ALT) {
                i++
                val s2 = spec.slots.getOrNull(i) ?: return null
                val (r2, st2) = make(s2, state, rnd) ?: return rej("make2")
                state = st2
                r = Alt(r, r2)
            }
            when (s.wrap) {
                Wrap.EVERY2 -> r = Every(2, r)
                Wrap.COND -> { pending += Triple(rules.size, s.arg, r); r = NoOp(r.layer) }
                else -> {}
            }
            rules += r
            i++
        }
        for ((idx, src, inner) in pending) {
            var chosen: SeqRule? = null
            for (p in Pred.entries.shuffled(kotlin.random.Random(rnd.nextLong()))) {
                val trial = rules.toMutableList(); trial[idx] = Cond(src, p, inner)
                val m = SeqModel(state, trial)
                val pat = (0..2).map { p.eval(m.states[it].layers[src]) }
                if (pat.toSet().size == 2) { chosen = trial[idx]; break }
            }
            rules[idx] = chosen ?: return rej("cond")
        }
        val model = SeqModel(state, rules)
        if (model.run(4).any { s -> s.layers.any { it.mask == 0 } }) return rej("emptymask")
        SeqValidator.check(model, budget).let { if (!it.ok) return rej("val:" + it.reason.replace(Regex("[0-9]+"), "#").take(40)) }
        val dis = SeqDistractors.pick(model, spec.difficulty, rnd) ?: return rej("nodistr")
        val others = dis.toMutableList().also { it.shuffle(rnd) }
        val options = ArrayList<SeqState>(); val why = HashMap<Int, Distractor>()
        var oi = 0
        for (pos in 0..3) if (pos == spec.answerPos) options += model.states[4] else { why[pos] = others[oi]; options += others[oi++].state }
        if (options.map { it.sig() }.toSet().size != 4) return rej("dupopts")
        val diff = SeqDifficultyEvaluator.evaluate(model, dis)
        if (diff.level != spec.difficulty) return rej("level${diff.level}")
        val motifs = model.initial.layers.map { it.motif }.toSet()
        return SeqTask(spec, seed, model, options, spec.answerPos, why, diff, motifs)
    }

    private fun pick(rnd: Random, vararg v: Int) = v[rnd.nextInt(v.size)]
    private fun sign(rnd: Random) = if (rnd.nextBoolean()) 1 else -1

    /** Builds the rule for one slot and prepares the starting layer so the rule has something to act on. */
    private fun make(s: Slot, st: SeqState, rnd: Random): Pair<SeqRule, SeqState>? {
        val li = s.layer
        val l = st.layers[li]
        val n = l.n
        fun upd(nl: SeqLayer) = SeqState(st.layers.toMutableList().also { it[li] = nl })
        fun set(r: SeqRule, nl: SeqLayer = l) = r to upd(nl)
        return when (s.kind) {
            SK.ROT -> set(Rot(li, sign(rnd) * pick(rnd, 30, 45, 60, 90, 120, 135)))
            SK.PROG -> set(Prog(li, pick(rnd, 15, 30), sign(rnd) * pick(rnd, 15, 30)))
            SK.ALTROT -> set(AltRot(li, pick(rnd, 45, 60, 90, 120), pick(rnd, 15, 30)))
            SK.MIRROR -> set(Mirror(li), l.copy(rot = pick(rnd, 15, 30, 45, 60, 90), flip = rnd.nextBoolean()))
            SK.CSHIFT -> if (n < 3) null else set(ColShift(li, sign(rnd) * (1 + rnd.nextInt(Math.min(3, n - 1)))))
            SK.CCYCLE -> set(ColCycle(li, 1 + rnd.nextInt(3)))
            SK.CSWAP -> {
                val a = l.colors[0]
                val b = l.colors.firstOrNull { it != a } ?: ((a + 1 + rnd.nextInt(SEQ_PALETTE - 1)) % SEQ_PALETTE)
                set(ColSwap(li, a, b))
            }
            SK.SCALE -> set(Scale(li), l.copy(size = pick(rnd, 1, 2), sdir = sign(rnd)))
            SK.MORPH -> set(Morph(li, 1 + rnd.nextInt(2)), l.copy(form = rnd.nextInt(3)))
            SK.GROW -> {
                if (n < 5) return null
                val start = rnd.nextInt(n); val step = sign(rnd); val c0 = if (n >= 6) 2 else 1
                var mk = 0
                for (j in 1..c0) mk = mk or (1 shl Math.floorMod(start - j * step, n))
                set(Grow(li, start, step, true), l.copy(mask = mk))
            }
            SK.SHRINK -> if (n < 6) null else set(Grow(li, rnd.nextInt(n), sign(rnd), false))
            SK.MSHIFT -> {
                if (n < 4) return null
                val g = rnd.nextInt(n)
                var mk = l.full and (1 shl g).inv()
                if (n >= 6 && rnd.nextBoolean()) mk = mk and (1 shl Math.floorMod(g + n / 2, n)).inv()
                set(MaskShift(li, sign(rnd) * pick(rnd, 1, 1, 2)), l.copy(mask = mk))
            }
            SK.MXOR -> {
                if (n < 4) return null
                var mk = 0
                for (j in 0 until n) if (rnd.nextInt(3) != 0) mk = mk or (1 shl j)
                if (mk == l.full) mk = mk and 1.inv()
                val pat = 1 shl rnd.nextInt(n) or (if (rnd.nextBoolean()) 1 shl rnd.nextInt(n) else 0)
                set(MaskXor(li, pat), l.copy(mask = mk))
            }
            SK.AND, SK.OR, SK.XOR -> {
                if (s.other !in st.layers.indices || st.layers[s.other].n != n) return null
                fun rm(): Int { var mk = 0; for (j in 0 until n) if (rnd.nextInt(5) < 3) mk = mk or (1 shl j); return if (mk == 0) 1 else mk }
                val ls = st.layers.toMutableList(); ls[li] = l.copy(mask = rm()); ls[s.other] = ls[s.other].copy(mask = rm())
                Logic(li, s.other, when (s.kind) { SK.AND -> 0; SK.OR -> 1; else -> 2 }) to SeqState(ls)
            }
            SK.INVERT -> set(Invert(li), l.copy(hollow = rnd.nextBoolean()))
            SK.SPIN -> set(Spin(li, sign(rnd) * pick(rnd, 30, 45, 60, 90)))
        }
    }
}
