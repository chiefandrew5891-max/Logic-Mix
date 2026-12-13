package com.akynex.logicmix.domain.visual.seq

/** Why a distractor is wrong; shown only in the debug panel. */
enum class WrongKind { KEPT, OPPOSITE, PREVIOUS, NEXT, PARAM, PARTIAL, OTHER, CONDITION, ORDER, SKIPPED, OVERSHOOT, NOISE }

enum class Pred { HOLLOW, ROT_QUARTER, LOW_COLOR, FIRST_SHOWN, COUNT_EVEN, BIG;
    fun eval(l: SeqLayer): Boolean = when (this) {
        HOLLOW -> l.hollow
        ROT_QUARTER -> Math.floorMod(l.rot, 90) == 0
        LOW_COLOR -> l.colors[0] < SEQ_PALETTE / 2
        FIRST_SHOWN -> l.mask and 1 == 1
        COUNT_EVEN -> Integer.bitCount(l.mask) % 2 == 0
        BIG -> l.size >= 2
    }
}

/** Language-neutral description of a rule; the UI turns it into text, so explanations always come from the model. */
data class RuleDesc(val kind: String, val layer: Int, val a: Int = 0, val b: Int = 0, val inner: List<RuleDesc> = emptyList()) {
    /** The kind that describes what visibly changes (wrappers are looked through). */
    fun core(): RuleDesc = if (kind == "every" || kind == "cond" || kind == "alt") inner.first().core() else this
    val category: String get() = when (core().kind) {
        "rot", "prog", "altrot", "mirror", "spin" -> "spatial"
        "cshift", "ccycle", "cswap" -> "color"
        "scale", "morph", "invert" -> "shape"
        else -> "presence"
    }
}

private fun m360(v: Int) = Math.floorMod(v, 360)
private fun rotl(mask: Int, k: Int, n: Int): Int {
    val s = Math.floorMod(k, n)
    return ((mask shl s) or (mask ushr (n - s))) and ((1 shl n) - 1)
}

/**
 * One transformation applied to one layer at step [t] (1-based: S(t) = rule(S(t-1))). Rules are pure and deterministic;
 * [variants] lists plausible wrong readings of the same rule, used to build distractors and to test for ambiguity.
 */
sealed class SeqRule {
    abstract val layer: Int
    abstract fun on(t: Int, prev: SeqState, l: SeqLayer): SeqLayer
    abstract fun desc(): RuleDesc
    open fun variants(n: Int): List<Pair<WrongKind, SeqRule>> = listOf(WrongKind.KEPT to NoOp(layer))
    protected fun kept() = WrongKind.KEPT to NoOp(layer)
}

data class NoOp(override val layer: Int) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = l
    override fun desc() = RuleDesc("noop", layer)
    override fun variants(n: Int) = emptyList<Pair<WrongKind, SeqRule>>()
}

data class Rot(override val layer: Int, val deg: Int) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = l.copy(rot = m360(l.rot + l.dir * deg))
    override fun desc() = RuleDesc("rot", layer, Math.abs(deg), if (deg >= 0) 1 else -1)
    override fun variants(n: Int) = listOf(kept(), WrongKind.OPPOSITE to Rot(layer, -deg), WrongKind.PARAM to Rot(layer, deg * 2), WrongKind.PARAM to Rot(layer, deg + 15), WrongKind.PARAM to Rot(layer, deg - 15))
}

/** Rotation whose angle grows every step: a, a+b, a+2b ... */
data class Prog(override val layer: Int, val a: Int, val b: Int) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = l.copy(rot = m360(l.rot + l.dir * (a + b * (t - 1))))
    override fun desc() = RuleDesc("prog", layer, a, b)
    override fun variants(n: Int) = listOf(kept(), WrongKind.PREVIOUS to Phase(this, -1), WrongKind.NEXT to Phase(this, 1), WrongKind.OPPOSITE to Rot(layer, -(a + b * 3)), WrongKind.PARAM to Rot(layer, a + b * 3))
}

/** Rotation alternating forwards by [a] on odd steps and backwards by [b] on even steps. */
data class AltRot(override val layer: Int, val a: Int, val b: Int) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = l.copy(rot = m360(l.rot + l.dir * (if (t % 2 == 1) a else -b)))
    override fun desc() = RuleDesc("altrot", layer, a, b)
    override fun variants(n: Int) = listOf(kept(), WrongKind.PREVIOUS to Phase(this, -1), WrongKind.OPPOSITE to Rot(layer, b), WrongKind.PARAM to Rot(layer, a), WrongKind.PARAM to Rot(layer, -b))
}

/** Mirror image about the vertical axis. [parts] bit 1 = positions, 2 = shape flip, 4 = colours and visibility; 7 is the true mirror. */
data class Mirror(override val layer: Int, val parts: Int = 7) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer): SeqLayer {
        var x = l
        if (parts and 1 != 0) x = x.copy(rot = m360(-l.rot), dir = -l.dir, spin = m360(-l.spin))
        if (parts and 2 != 0) x = x.copy(flip = !l.flip)
        if (parts and 4 != 0) {
            var mk = 0
            for (i in 0 until l.n) if ((l.mask shr i) and 1 == 1) mk = mk or (1 shl Math.floorMod(-i, l.n))
            x = x.copy(colors = List(l.n) { j -> l.colors[Math.floorMod(-j, l.n)] }, mask = mk)
        }
        return x
    }
    override fun desc() = RuleDesc("mirror", layer)
    override fun variants(n: Int) = listOf(kept(), WrongKind.PARTIAL to Mirror(layer, 3), WrongKind.PARTIAL to Mirror(layer, 5), WrongKind.PARTIAL to Mirror(layer, 6), WrongKind.PARTIAL to Mirror(layer, 1), WrongKind.PARTIAL to Mirror(layer, 4))
}

/** The colour pattern moves [k] places around the ring (an accent travelling). */
data class ColShift(override val layer: Int, val k: Int) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = l.copy(colors = List(l.n) { j -> l.colors[Math.floorMod(j - k, l.n)] })
    override fun desc() = RuleDesc("cshift", layer, Math.abs(k), if (k >= 0) 1 else -1)
    override fun variants(n: Int) = listOf(kept(), WrongKind.OPPOSITE to ColShift(layer, -k), WrongKind.PARAM to ColShift(layer, k + 1), WrongKind.PARAM to ColShift(layer, k - 1), WrongKind.PARAM to ColShift(layer, k * 2))
}

/** Every colour steps [k] places forward through the palette. */
data class ColCycle(override val layer: Int, val k: Int) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = l.copy(colors = l.colors.map { (it + k) % SEQ_PALETTE })
    override fun desc() = RuleDesc("ccycle", layer, k)
    override fun variants(n: Int) = listOf(kept(), WrongKind.OPPOSITE to ColCycle(layer, SEQ_PALETTE - k), WrongKind.PARAM to ColCycle(layer, k % (SEQ_PALETTE - 1) + 1), WrongKind.PARAM to ColCycle(layer, (k + 1) % SEQ_PALETTE))
}

/** Two colours exchange places everywhere in the layer. */
data class ColSwap(override val layer: Int, val a: Int, val b: Int) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = l.copy(colors = l.colors.map { if (it == a) b else if (it == b) a else it })
    override fun desc() = RuleDesc("cswap", layer, a, b)
    override fun variants(n: Int) = buildList {
        add(kept())
        for (c in 0 until SEQ_PALETTE) if (c != a && c != b) { add(WrongKind.OTHER to ColSwap(layer, a, c)); add(WrongKind.OTHER to ColSwap(layer, b, c)) }
    }
}

/** Figures grow and shrink: the size index bounces between its limits. */
data class Scale(override val layer: Int) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer): SeqLayer {
        var d = l.sdir
        if (l.size + d !in 0..3) d = -d
        return l.copy(size = l.size + d, sdir = d)
    }
    override fun desc() = RuleDesc("scale", layer)
    override fun variants(n: Int) = listOf(kept(), WrongKind.OPPOSITE to Opposite(this))
}

/** Marker for "the other way round" of rules with a hidden direction (kept as a rule so variants stay data). */
data class Opposite(val inner: SeqRule) : SeqRule() {
    override val layer get() = inner.layer
    override fun on(t: Int, prev: SeqState, l: SeqLayer): SeqLayer = inner.on(t, prev, l.copy(sdir = -l.sdir))
    override fun desc() = inner.desc()
}

data class Morph(override val layer: Int, val k: Int = 1) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = l.copy(form = (l.form + k) % 3)
    override fun desc() = RuleDesc("morph", layer, k)
    override fun variants(n: Int) = listOf(kept(), WrongKind.PARAM to Morph(layer, k % 2 + 1))
}

/** One more (or one fewer) figure appears at ring slot start + (t-1)*step. */
data class Grow(override val layer: Int, val start: Int, val step: Int, val add: Boolean) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer): SeqLayer {
        val bit = 1 shl Math.floorMod(start + (t - 1) * step, l.n)
        return l.copy(mask = if (add) l.mask or bit else l.mask and bit.inv() and l.full)
    }
    override fun desc() = RuleDesc(if (add) "grow" else "shrink", layer, step)
    override fun variants(n: Int) = listOf(kept(), WrongKind.OPPOSITE to Grow(layer, start, -step, add), WrongKind.PREVIOUS to Phase(this, -1), WrongKind.NEXT to Phase(this, 1), WrongKind.OPPOSITE to Grow(layer, start, step, !add))
}

/** The visible/hidden pattern rotates [k] places (a gap or a marker travelling). */
data class MaskShift(override val layer: Int, val k: Int) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = l.copy(mask = rotl(l.mask, k, l.n))
    override fun desc() = RuleDesc("mshift", layer, Math.abs(k), if (k >= 0) 1 else -1)
    override fun variants(n: Int) = listOf(kept(), WrongKind.OPPOSITE to MaskShift(layer, -k), WrongKind.PARAM to MaskShift(layer, k + 1), WrongKind.PARAM to MaskShift(layer, k - 1))
}

/** XOR the visibility mask with a pattern that itself shifts one place per step. */
data class MaskXor(override val layer: Int, val pat: Int) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = l.copy(mask = l.mask xor rotl(pat, t - 1, l.n))
    override fun desc() = RuleDesc("mxor", layer)
    override fun variants(n: Int) = listOf(kept(), WrongKind.PREVIOUS to Phase(this, -1), WrongKind.NEXT to Phase(this, 1), WrongKind.OPPOSITE to MaskXor(layer, rotl(pat, -6, n)), WrongKind.PARAM to MaskXor(layer, rotl(pat, 1, n)))
}

/** Visibility of this layer combined with the visibility of another layer of the previous picture: 0 AND, 1 OR, 2 XOR. */
data class Logic(override val layer: Int, val other: Int, val op: Int) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer): SeqLayer {
        val o = prev.layers[other].mask
        return l.copy(mask = when (op) { 0 -> l.mask and o; 1 -> l.mask or o; else -> l.mask xor o } and l.full)
    }
    override fun desc() = RuleDesc("logic", layer, op, other)
    override fun variants(n: Int) = listOf(kept()) + (0..2).filter { it != op }.map { WrongKind.OTHER to Logic(layer, other, it) }
}

/** Fill inversion: solid figures become outlines and the other way round. */
data class Invert(override val layer: Int) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = l.copy(hollow = !l.hollow)
    override fun desc() = RuleDesc("invert", layer)
}

/** Each figure turns in place by [deg] (independent of the ring turning). */
data class Spin(override val layer: Int, val deg: Int) : SeqRule() {
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = l.copy(spin = m360(l.spin + deg))
    override fun desc() = RuleDesc("spin", layer, Math.abs(deg), if (deg >= 0) 1 else -1)
    override fun variants(n: Int) = listOf(kept(), WrongKind.OPPOSITE to Spin(layer, -deg), WrongKind.PARAM to Spin(layer, deg * 2), WrongKind.PARAM to Spin(layer, deg + 15))
}

/** Wrong-phase reading of a rule: it is applied as if the step number were shifted by [dt]. */
data class Phase(val inner: SeqRule, val dt: Int) : SeqRule() {
    override val layer get() = inner.layer
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = inner.on(t + dt, prev, l)
    override fun desc() = inner.desc()
}

/** [inner] works only on every [k]-th step. */
data class Every(val k: Int, val inner: SeqRule) : SeqRule() {
    override val layer get() = inner.layer
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = if (t % k == 0) inner.on(t, prev, l) else l
    override fun desc() = RuleDesc("every", layer, k, 0, listOf(inner.desc()))
    override fun variants(n: Int) = listOf(kept(), WrongKind.CONDITION to inner, WrongKind.PREVIOUS to Phase(this, -1), WrongKind.NEXT to Phase(this, 1))
}

/** [inner] works only when the picture of layer [src] satisfied [pred] in the previous step (an interdependence between layers). */
data class Cond(val src: Int, val pred: Pred, val inner: SeqRule) : SeqRule() {
    override val layer get() = inner.layer
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = if (pred.eval(prev.layers[src])) inner.on(t, prev, l) else l
    override fun desc() = RuleDesc("cond", layer, src, pred.ordinal, listOf(inner.desc()))
    override fun variants(n: Int) = listOf(kept(), WrongKind.CONDITION to inner, WrongKind.CONDITION to Negated(this))
}

data class Negated(val c: Cond) : SeqRule() {
    override val layer get() = c.layer
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = if (!c.pred.eval(prev.layers[c.src])) c.inner.on(t, prev, l) else l
    override fun desc() = c.desc()
}

/** Two different rules taking turns: [a] on odd steps, [b] on even steps. */
data class Alt(val a: SeqRule, val b: SeqRule) : SeqRule() {
    override val layer get() = a.layer
    override fun on(t: Int, prev: SeqState, l: SeqLayer) = if (t % 2 == 1) a.on(t, prev, l) else b.on(t, prev, l)
    override fun desc() = RuleDesc("alt", layer, 0, 0, listOf(a.desc(), b.desc()))
    override fun variants(n: Int) = listOf(kept(), WrongKind.PREVIOUS to Phase(this, -1), WrongKind.NEXT to Phase(this, 1), WrongKind.OTHER to a, WrongKind.OTHER to b)
}

/** Applies every rule in order; rules on the same layer therefore compose in list order. */
object SeqStep {
    fun step(prev: SeqState, t: Int, rules: List<SeqRule>): SeqState {
        val ls = prev.layers.toMutableList()
        for (r in rules) ls[r.layer] = r.on(t, prev, ls[r.layer])
        return SeqState(ls)
    }
}
