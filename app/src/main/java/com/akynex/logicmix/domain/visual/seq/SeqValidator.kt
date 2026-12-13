package com.akynex.logicmix.domain.visual.seq

import com.akynex.logicmix.domain.visual.x.SearchBudget

enum class Grp { ROT, SPIN, COL, MASK, HOLLOW, SIZE, FORM, FLIP }

private typealias Hyp = (t: Int, hist: List<SeqState>, li: Int, v: List<Int>) -> List<Int>

/**
 * Checks that the four shown pictures really determine the fifth, within the supported rule library (this is a bounded check, not a proof
 * against every conceivable rule). For every layer and every attribute group the check enumerates alternative readings of the observed
 * values (constant, progressive, alternating, every-second-step, repeating with period 1-3, conditioned on another layer, plus the
 * attribute-specific operations) while all other attributes keep their true values. A reading that reproduces pictures 1-4 but predicts
 * a different fifth picture makes the task ambiguous.
 */
object SeqValidator {
    class Verdict(val ok: Boolean, val reason: String = "")

    private val PRED_ALL = Pred.entries
    private val STEP_DEPENDENT = setOf("grow", "hide", "rxor", "lxor")
    private fun fam(n: String) = n.takeWhile { it.isLetter() }

    fun get(l: SeqLayer, g: Grp): List<Int> = when (g) {
        Grp.ROT -> listOf(l.rot); Grp.SPIN -> listOf(l.spin); Grp.COL -> l.colors; Grp.MASK -> listOf(l.mask)
        Grp.HOLLOW -> listOf(if (l.hollow) 1 else 0); Grp.SIZE -> listOf(l.size); Grp.FORM -> listOf(l.form); Grp.FLIP -> listOf(if (l.flip) 1 else 0)
    }

    fun put(l: SeqLayer, g: Grp, v: List<Int>): SeqLayer = when (g) {
        Grp.ROT -> l.copy(rot = v[0]); Grp.SPIN -> l.copy(spin = v[0]); Grp.COL -> l.copy(colors = v); Grp.MASK -> l.copy(mask = v[0] and l.full)
        Grp.HOLLOW -> l.copy(hollow = v[0] == 1); Grp.SIZE -> l.copy(size = v[0]); Grp.FORM -> l.copy(form = v[0]); Grp.FLIP -> l.copy(flip = v[0] == 1)
    }

    private fun mod(v: Int, m: Int) = Math.floorMod(v, m)
    private fun rotl(mask: Int, k: Int, n: Int): Int { val s = mod(k, n); return ((mask shl s) or (mask ushr (n - s))) and ((1 shl n) - 1) }

    /** Observability: every rule must visibly act, consecutive pictures must differ, and the answer must differ from the fourth picture. */
    fun observable(model: SeqModel): String? {
        val st = model.states
        val sigs = st.map { it.sig() }
        for (t in 1..4) if (sigs[t] == sigs[t - 1]) return "picture $t equals the previous one"
        for ((i, r) in model.rules.withIndex()) {
            val without = model.rules.filterIndexed { j, _ -> j != i }
            var cur = st[0]; var diffs = 0
            for (t in 1..3) { cur = SeqStep.step(cur, t, without); if (cur.sig() != sigs[t]) diffs++ }
            val need = if (r is Every || r is Cond || r is Alt || r is Logic) 1 else 2
            if (diffs < need) return "rule $i is hardly observable ($diffs)"
        }
        return null
    }

    /** Rule-level reading: replace one rule by each of its wrong variants (for the whole sequence); a variant that reproduces S1..S3 but not S4 is an ambiguity. */
    fun variantAmbiguity(model: SeqModel, budget: SearchBudget?): String? {
        val sigs = model.states.map { it.sig() }
        for ((i, r) in model.rules.withIndex()) for ((kind, v) in r.variants(model.states[0].layers[r.layer].n)) {
            if (budget != null && !budget.tick()) return "budget"
            val rules = model.rules.toMutableList(); rules[i] = v
            var cur = model.states[0]; var ok = true
            for (t in 1..3) { cur = SeqStep.step(cur, t, rules); if (cur.sig() != sigs[t]) { ok = false; break } }
            if (ok && SeqStep.step(cur, 4, rules).sig() != sigs[4]) return "rule $i variant $kind fits the pictures but predicts another answer"
        }
        return null
    }

    fun check(model: SeqModel, budget: SearchBudget? = null): Verdict {
        observable(model)?.let { return Verdict(false, it) }
        variantAmbiguity(model, budget)?.let { return Verdict(false, it) }
        val st = model.states
        for (li in st[0].layers.indices) for (g in Grp.entries) {
            val v = st.map { get(it.layers[li], g) }
            val sigs = st.map { it.layers[li].sig() }
            val vis = (0..3).map { t -> sigs[t] }
            if (vis.toSet().size == 1 && sigs[4] == sigs[3]) continue
            val n = st[0].layers[li].n
            val bad = firstAmbiguous(st, li, g, n, sigs, budget)
            if (bad != null) return Verdict(false, "layer $li $g: $bad")
        }
        return Verdict(true)
    }

    private fun firstAmbiguous(st: List<SeqState>, li: Int, g: Grp, n: Int, sigs: List<String>, budget: SearchBudget?): String? {
        val layers = st.map { it.layers[li] }
        for ((name, h) in hypotheses(g, n, st, li)) {
            if (budget != null && !budget.tick()) return "budget"
            var consistent = true; var acts = false
            for (t in 1..3) {
                val nv = h(t, st, li, get(layers[t - 1], g))
                if (put(layers[t], g, nv).sig() != sigs[t]) { consistent = false; break }
                if (put(layers[t], g, get(layers[t - 1], g)).sig() != sigs[t]) acts = true
            }
            // A reading that explains nothing visible (e.g. moves colours of hidden figures) is not a competing interpretation.
            if (!consistent || !acts) continue
            val pred = h(4, st, li, get(layers[3], g))
            if (put(layers[4], g, pred).sig() != sigs[4]) return name
        }
        return null
    }

    private fun hypotheses(g: Grp, n: Int, st: List<SeqState>, li: Int): List<Pair<String, Hyp>> {
        val out = ArrayList<Pair<String, Hyp>>()
        for (p in 1..3) out += "period$p" to { t, hist, l, _ -> get(hist[if (t >= p) t - p else t].layers[l], g) }
        when (g) {
            Grp.ROT, Grp.SPIN -> {
                val grid = (0 until 24).map { it * 15 }
                fun add(v: List<Int>, d: Int) = listOf(mod(v[0] + d, 360))
                for (d in grid) {
                    out += "add$d" to { _, _, _, v -> add(v, d) }
                    out += "every2-even$d" to { t, _, _, v -> if (t % 2 == 0) add(v, d) else v }
                    out += "every2-odd$d" to { t, _, _, v -> if (t % 2 == 1) add(v, d) else v }
                    for (a in grid) out += "alt$a/$d" to { t, _, _, v -> add(v, if (t % 2 == 1) a else d) }
                    for (b in -45..45 step 15) out += "prog$d/$b" to { t, _, _, v -> add(v, d + b * (t - 1)) }
                }
                out += "negate" to { _, _, _, v -> listOf(mod(-v[0], 360)) }
                conds(out, grid.filter { it != 0 }.map { d -> "add$d" to { _: Int, v: List<Int> -> add(v, d) } }, st, li)
            }
            Grp.COL -> {
                val ops = ArrayList<Pair<String, (Int, List<Int>) -> List<Int>>>()
                for (k in 1 until n) ops += "shift$k" to { _, v -> List(n) { j -> v[mod(j - k, n)] } }
                for (k in 1 until SEQ_PALETTE) ops += "cycle$k" to { _, v -> v.map { (it + k) % SEQ_PALETTE } }
                for (a in 0 until SEQ_PALETTE) for (b in a + 1 until SEQ_PALETTE) ops += "swap$a$b" to { _, v -> v.map { if (it == a) b else if (it == b) a else it } }
                ops += "reverse" to { _, v -> List(n) { j -> v[mod(-j, n)] } }
                addOps(out, ops, st, li)
            }
            Grp.MASK -> {
                val ops = ArrayList<Pair<String, (Int, List<Int>) -> List<Int>>>()
                for (k in 1 until n) ops += "mshift$k" to { _, v -> listOf(rotl(v[0], k, n)) }
                ops += "not" to { _, v -> listOf(v[0].inv() and ((1 shl n) - 1)) }
                for (s in 0 until n) for (d in intArrayOf(1, -1)) {
                    ops += "grow$s/$d" to { t, v -> listOf(v[0] or (1 shl mod(s + (t - 1) * d, n))) }
                    ops += "hide$s/$d" to { t, v -> listOf(v[0] and (1 shl mod(s + (t - 1) * d, n)).inv()) }
                }
                val m = st.map { it.layers[li].mask }
                for (t0 in 1..3) {
                    val x = m[t0] xor m[t0 - 1]
                    ops += "xor$t0" to { _, v -> listOf(v[0] xor x) }
                    ops += "rxor$t0" to { t, v -> listOf(v[0] xor rotl(x, t - t0, n)) }
                    ops += "lxor$t0" to { t, v -> listOf(v[0] xor rotl(x, t0 - t, n)) }
                }
                addOps(out, ops, st, li)
            }
            Grp.HOLLOW, Grp.FLIP -> addOps(out, listOf("toggle" to { _: Int, v: List<Int> -> listOf(1 - v[0]) }), st, li)
            Grp.SIZE -> {
                val ops = ArrayList<Pair<String, (Int, List<Int>) -> List<Int>>>()
                for (d in 1..3) ops += "size+$d" to { _, v -> listOf(mod(v[0] + d, 4)) }
                for (sd in intArrayOf(1, -1)) out += "pingpong$sd" to { t, hist, l, _ ->
                    var s = hist[0].layers[l].size; var d = sd
                    for (i in 1..t) { if (s + d !in 0..3) d = -d; s += d }
                    listOf(s)
                }
                addOps(out, ops, st, li)
            }
            Grp.FORM -> addOps(out, (1..2).map { d -> "form+$d" to { _: Int, v: List<Int> -> listOf((v[0] + d) % 3) } }, st, li)
        }
        return out
    }

    private fun addOps(out: MutableList<Pair<String, Hyp>>, ops: List<Pair<String, (Int, List<Int>) -> List<Int>>>, st: List<SeqState>, li: Int) {
        for ((nm, f) in ops) {
            out += "op:$nm" to { t, _, _, v -> f(t, v) }
            out += "every2-even:$nm" to { t, _, _, v -> if (t % 2 == 0) f(t, v) else v }
            out += "every2-odd:$nm" to { t, _, _, v -> if (t % 2 == 1) f(t, v) else v }
        }
        // Alternation is read as "the same kind of step with two parameters"; mixing unrelated operations, or step-dependent ones, fits almost any data.
        val plain = ops.filter { fam(it.first) !in STEP_DEPENDENT }
        for ((n1, f1) in plain) for ((n2, f2) in plain) if (fam(n1) == fam(n2)) out += "alt:$n1/$n2" to { t, _, _, v -> if (t % 2 == 1) f1(t, v) else f2(t, v) }
        conds(out, ops, st, li)
    }

    /** "Applied only while another layer satisfies a predicate"; considered only when the predicate really varies over the observed steps. */
    private fun conds(out: MutableList<Pair<String, Hyp>>, ops: List<Pair<String, (Int, List<Int>) -> List<Int>>>, st: List<SeqState>, li: Int) {
        for (src in st[0].layers.indices) for (p in PRED_ALL) {
            val seen = (0..2).map { p.eval(st[it].layers[src]) }
            if (seen.toSet().size < 2) continue
            for ((nm, f) in ops) {
                out += "cond($src,$p):$nm" to { t, hist, _, v -> if (p.eval(hist[t - 1].layers[src])) f(t, v) else v }
                out += "ncond($src,$p):$nm" to { t, hist, _, v -> if (!p.eval(hist[t - 1].layers[src])) f(t, v) else v }
            }
        }
    }
}
