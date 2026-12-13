package com.akynex.logicmix.domain.visual.seq

import java.util.Random

/** The whole mathematical model of one task: a starting picture and the ordered rules. All five pictures derive from it. */
class SeqModel(val initial: SeqState, val rules: List<SeqRule>) {
    /** S0..S4: the four shown pictures and the correct fifth. */
    val states: List<SeqState> by lazy {
        val out = ArrayList<SeqState>(5); out += initial
        for (t in 1..4) out += SeqStep.step(out.last(), t, rules)
        out
    }

    /** Pictures [from]..[to] of the same sequence (used to look further ahead, e.g. for cycle lengths). */
    fun run(steps: Int): List<SeqState> {
        val out = ArrayList<SeqState>(steps + 1); out += initial
        for (t in 1..steps) out += SeqStep.step(out.last(), t, rules)
        return out
    }
}

class Distractor(val state: SeqState, val kind: WrongKind, val rule: Int)

/**
 * Wrong answers are readings of the sequence, not random pictures: each follows the true model except for one violated rule
 * (opposite direction, wrong phase, rule not applied, wrong parameter, partial mirror ...) or a whole-sequence slip (skipped or extra step,
 * previous step's rule, swapped order). Small random edits ([WrongKind.NOISE]) exist only for the two easiest levels.
 */
object SeqDistractors {
    fun candidates(m: SeqModel): List<Distractor> {
        val st = m.states
        val out = ArrayList<Distractor>()
        for ((i, r) in m.rules.withIndex()) for ((kind, v) in r.variants(st[0].layers[r.layer].n)) {
            val rules = m.rules.toMutableList(); rules[i] = v
            out += Distractor(SeqStep.step(st[3], 4, rules), kind, i)
        }
        out += Distractor(st[3], WrongKind.SKIPPED, -1)
        out += Distractor(SeqStep.step(st[4], 5, m.rules), WrongKind.OVERSHOOT, -1)
        out += Distractor(SeqStep.step(st[3], 3, m.rules), WrongKind.PREVIOUS, -1)
        for (li in st[0].layers.indices) {
            val idx = m.rules.indices.filter { m.rules[it].layer == li }
            if (idx.size >= 2) {
                val rs = m.rules.toMutableList()
                val rev = idx.reversed()
                for ((a, b) in idx.zip(rev)) rs[a] = m.rules[b]
                out += Distractor(SeqStep.step(st[3], 4, rs), WrongKind.ORDER, idx.first())
            }
        }
        return out
    }

    private fun noise(s: SeqState, rnd: Random, count: Int): List<Distractor> {
        val out = ArrayList<Distractor>()
        repeat(count) {
            val li = rnd.nextInt(s.layers.size); val l = s.layers[li]
            val nl = when (rnd.nextInt(4)) {
                0 -> l.copy(rot = Math.floorMod(l.rot + 15 * (1 + rnd.nextInt(5)) * (if (rnd.nextBoolean()) 1 else -1), 360))
                1 -> { val i = rnd.nextInt(l.n); l.copy(colors = l.colors.mapIndexed { j, c -> if (j == i) (c + 1 + rnd.nextInt(SEQ_PALETTE - 1)) % SEQ_PALETTE else c }) }
                2 -> { val i = rnd.nextInt(l.n); val mk = l.mask xor (1 shl i); l.copy(mask = if (mk == 0) l.mask else mk) }
                else -> l.copy(form = (l.form + 1 + rnd.nextInt(2)) % 3)
            }
            out += Distractor(SeqState(s.layers.toMutableList().also { it[li] = nl }), WrongKind.NOISE, -1)
        }
        return out
    }

    /** Three distinct wrong pictures chosen by difficulty: far from the answer on D1-D2, as close as possible on D4-D5. Null if not enough plausible ones exist. */
    fun pick(m: SeqModel, level: Int, rnd: Random): List<Distractor>? {
        val right = m.states[4].sig()
        fun order(pool: List<Distractor>): List<Distractor> {
            val scored = pool.map { it to (it.state.distance(m.states[4]) + (if (level in 2..3) rnd.nextInt(6) else 0)) }
            return when (level) {
                1 -> scored.sortedByDescending { it.second + rnd.nextInt(3) }
                2 -> scored.sortedByDescending { it.second }
                3 -> scored.sortedBy { it.second }
                else -> scored.sortedBy { it.second * 10 + rnd.nextInt(10) }
            }.map { it.first }
        }
        // Random edits are only a last resort on the easy levels; a wrong answer should be somebody's reading of the rules.
        val ordered = order(candidates(m).filter { it.state.sig() != right }) +
            (if (level <= 3) order(noise(m.states[4], rnd, 8).filter { it.state.sig() != right }) else emptyList())
        val chosen = ArrayList<Distractor>()
        val seen = HashSet<String>(); val usedRule = HashSet<Int>()
        for (pass in 0..1) for (d in ordered) {
            if (chosen.size == 3) break
            val s = d.state.sig()
            if (s in seen) continue
            if (pass == 0 && d.rule >= 0 && d.rule in usedRule) continue
            chosen += d; seen += s; if (d.rule >= 0) usedRule += d.rule
        }
        return if (chosen.size == 3) chosen else null
    }
}
