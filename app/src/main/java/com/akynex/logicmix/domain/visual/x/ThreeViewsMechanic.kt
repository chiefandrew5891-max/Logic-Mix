package com.akynex.logicmix.domain.visual.x

import kotlin.random.Random

/**
 * PROJECTION: a solid is shown, pick its [ask] view among masks.
 * MISSING_VIEW: two views are shown; exactly one option makes a realizable triple (the three views of some solid).
 * PICK_BODY: three views are shown; pick the solid (absolute positions in the box) whose projections equal them.
 * BUILD: no options; the player raises/lowers columns of a w x d floor until the three projections equal [front]/[side]/[topView];
 * every column body with those projections is accepted (alternatives are valid).
 * Box is w (x) by h (y) by d (z); views follow the conventions in Space3.kt.
 */
enum class TvKind { PROJECTION, MISSING_VIEW, PICK_BODY, BUILD }
enum class ViewType { FRONT, SIDE, TOP }

class ThreeViewsPuzzle(
    override val id: String, override val difficulty: Int, override val genVersion: Int,
    val kind: TvKind, val w: Int, val h: Int, val d: Int, val body: Set<V3>, val ask: ViewType,
    override val correct: Int, val masks: List<Mask> = emptyList(), val bodies: List<Set<V3>> = emptyList(),
) : ChoicePuzzle {
    override val mechanic get() = VxMechanic.THREE_VIEWS
    override val optionCount get() = maxOf(masks.size, bodies.size)
    val front get() = Views.front(body, w, h)
    val side get() = Views.side(body, h, d)
    val topView get() = Views.top(body, w, d)
    fun view(t: ViewType) = when (t) { ViewType.FRONT -> front; ViewType.SIDE -> side; ViewType.TOP -> topView }
    override val signature get() = listOf(kind, w, h, d, Vox.key(body), ask, correct, masks.joinToString("/") { it.enc() }, bodies.joinToString("/") { b -> b.sortedWith(compareBy({ it.x }, { it.y }, { it.z })).joinToString(";") { it.enc() } }).joinToString("|")
}

sealed class TvAction {
    data class Pick(val option: Int) : TvAction()

    /** Change the height of floor column [cell] (= x + z * w) by [delta] (+1 or -1). */
    data class Bump(val cell: Int, val delta: Int) : TvAction()
}

data class TvState(val choice: ChoiceState = ChoiceState(), val heights: List<Int> = emptyList())

object ThreeViewsRules : VxRules<ThreeViewsPuzzle, TvState, TvAction> {
    fun columnBody(p: ThreeViewsPuzzle, heights: List<Int>): Set<V3> =
        heights.indices.flatMapTo(LinkedHashSet()) { i -> (0 until heights[i]).map { V3(i % p.w, it, i / p.w) } }

    private fun matches(p: ThreeViewsPuzzle, b: Set<V3>) = Views.front(b, p.w, p.h) == p.front && Views.side(b, p.h, p.d) == p.side && Views.top(b, p.w, p.d) == p.topView

    /** Options satisfying the rule, computed from projections (independent of the generator). */
    fun truthful(p: ThreeViewsPuzzle): List<Int> = (0 until p.optionCount).filter { i ->
        when (p.kind) {
            TvKind.PROJECTION -> p.masks[i] == p.view(p.ask)
            TvKind.MISSING_VIEW -> {
                val v = ViewType.entries.associateWith { if (it == p.ask) p.masks[i] else p.view(it) }
                Views.realizable(v.getValue(ViewType.FRONT), v.getValue(ViewType.SIDE), v.getValue(ViewType.TOP))
            }
            TvKind.PICK_BODY -> matches(p, p.bodies[i])
            TvKind.BUILD -> false
        }
    }

    override fun initial(p: ThreeViewsPuzzle) = TvState(heights = if (p.kind == TvKind.BUILD) List(p.w * p.d) { 0 } else emptyList())

    override fun apply(p: ThreeViewsPuzzle, s: TvState, a: TvAction): TvState? = when (a) {
        is TvAction.Pick -> when {
            p.kind == TvKind.BUILD || s.choice.done || a.option !in 0 until p.optionCount || a.option in s.choice.wrong -> null
            a.option == p.correct -> s.copy(choice = s.choice.copy(done = true))
            else -> s.copy(choice = s.choice.copy(wrong = s.choice.wrong + a.option))
        }
        is TvAction.Bump -> {
            val nh = s.heights.getOrNull(a.cell)?.plus(a.delta)
            if (p.kind != TvKind.BUILD || (a.delta != 1 && a.delta != -1) || nh == null || nh !in 0..p.h) null
            else s.copy(heights = s.heights.toMutableList().also { it[a.cell] = nh })
        }
    }

    override fun isSolved(p: ThreeViewsPuzzle, s: TvState) = if (p.kind == TvKind.BUILD) matches(p, columnBody(p, s.heights)) else s.choice.done

    override fun solution(p: ThreeViewsPuzzle): List<TvAction> =
        if (p.kind != TvKind.BUILD) listOf(TvAction.Pick(p.correct))
        else (0 until p.w * p.d).flatMap { c -> List(p.body.count { it.x == c % p.w && it.z == c / p.w }) { TvAction.Bump(c, 1) } }

    override fun encode(p: ThreeViewsPuzzle, s: TvState) =
        s.choice.wrong.sorted().joinToString(".") + "/" + (if (s.choice.done) "1" else "0") + "/" + s.heights.joinToString(".")

    override fun decode(p: ThreeViewsPuzzle, raw: String): TvState? {
        val f = raw.split('/')
        if (f.size != 3 || f[1] !in listOf("0", "1")) return null
        val wrong = if (f[0].isEmpty()) emptySet() else f[0].split('.').map { it.toIntOrNull() ?: return null }.toSet()
        val hs = if (f[2].isEmpty()) emptyList() else f[2].split('.').map { it.toIntOrNull() ?: return null }
        if (wrong.any { it !in 0 until p.optionCount || it == p.correct }) return null
        if (p.kind == TvKind.BUILD && (hs.size != p.w * p.d || hs.any { it !in 0..p.h } || wrong.isNotEmpty())) return null
        if (p.kind != TvKind.BUILD && hs.isNotEmpty()) return null
        return TvState(ChoiceState(wrong, f[1] == "1"), hs)
    }

    /** First line (row or column) of the asked view where the correct mask differs in occupancy from some option. */
    private fun lineHint(correct: Mask, options: List<Mask>, level: Int, key: String, view: Int): VxHint? {
        fun occ(m: Mask, row: Boolean, i: Int) = if (row) (0 until m.w).count { m.has(it, i) } else (0 until m.h).count { m.has(i, it) }
        for (row in listOf(true, false)) for (i in 0 until (if (row) correct.h else correct.w)) {
            val c = occ(correct, row, i)
            if (options.any { it.w == correct.w && it.h == correct.h && occ(it, row, i) != c }) return VxHint(level, key, listOf(view, if (row) 0 else 1, i), listOf(c))
        }
        return null
    }

    override fun hint(p: ThreeViewsPuzzle, s: TvState, level: Int): VxHint? = when (p.kind) {
        TvKind.PROJECTION -> when (level) {
            // params = [asked view ordinal]: look from that side
            1 -> VxHint(1, "tv.hint.axis", params = listOf(p.ask.ordinal))
            // items = [asked view, 0 row / 1 column, index]; params = [filled cells in that line of the correct view]
            2 -> lineHint(p.view(p.ask), p.masks, 2, "tv.hint.line", p.ask.ordinal)
            else -> eliminate(p, s)
        }
        TvKind.MISSING_VIEW -> when (level) {
            // items = [asked view, the two shown views]: the shared axes link them
            1 -> VxHint(1, "tv.hint.relation", ViewType.entries.let { all -> listOf(p.ask.ordinal) + all.filter { it != p.ask }.map { it.ordinal } })
            2 -> lineHint(p.view(p.ask), p.masks, 2, "tv.hint.line", p.ask.ordinal)
            else -> eliminate(p, s)
        }
        TvKind.PICK_BODY -> when (level) {
            // params = [cells of the top view]: the footprint of the solid
            1 -> if (p.bodies.any { b -> b.map { it.x to it.z }.toSet().size != p.topView.on.size }) VxHint(1, "tv.hint.relation", listOf(ViewType.TOP.ordinal), listOf(p.topView.on.size)) else null
            2 -> {
                val o = p.bodies.map { Views.front(it, p.w, p.h) }
                lineHint(p.front, o, 2, "tv.hint.line", ViewType.FRONT.ordinal)
                    ?: lineHint(p.topView, p.bodies.map { Views.top(it, p.w, p.d) }, 2, "tv.hint.line", ViewType.TOP.ordinal)
            }
            else -> eliminate(p, s)
        }
        TvKind.BUILD -> buildHint(p, s, level)
    }

    private fun eliminate(p: ThreeViewsPuzzle, s: TvState): VxHint? {
        val live = (0 until p.optionCount).filter { it !in s.choice.wrong }
        return if (live.size < 3) null else VxHint(3, "vx.hint.eliminate", listOf(live.first { it != p.correct }))
    }

    private fun bound(p: ThreeViewsPuzzle, x: Int, z: Int): Int {
        val f = (0 until p.h).lastOrNull { y -> p.front.has(x, p.h - 1 - y) }?.plus(1) ?: 0
        val sd = (0 until p.h).lastOrNull { y -> p.side.has(p.d - 1 - z, p.h - 1 - y) }?.plus(1) ?: 0
        return if (p.topView.has(x, z)) minOf(f, sd) else 0
    }

    private fun buildHint(p: ThreeViewsPuzzle, s: TvState, level: Int): VxHint? {
        val b = columnBody(p, s.heights)
        val cur = listOf(Views.front(b, p.w, p.h), Views.side(b, p.h, p.d), Views.top(b, p.w, p.d))
        val tgt = listOf(p.front, p.side, p.topView)
        return when (level) {
            1 -> cur.indices.firstNotNullOfOrNull { v ->
                (0 until tgt[v].w * tgt[v].h).firstOrNull { (it in cur[v].on) != (it in tgt[v].on) }
                    // items = [view, column, row]; params = [1 when that cell must be filled]
                    ?.let { VxHint(1, "tv.hint.cell", listOf(v, it % tgt[v].w, it / tgt[v].w), listOf(if (it in tgt[v].on) 1 else 0)) }
            }
            // items = [x, z]; params = [largest height the front and side views allow]
            2 -> (0 until p.w * p.d).firstOrNull { s.heights[it] > bound(p, it % p.w, it / p.w) }?.let { VxHint(2, "tv.hint.bound", listOf(it % p.w, it / p.w), listOf(bound(p, it % p.w, it / p.w))) }
            else -> {
                // a filled front cell that only one column of its x can supply: that column must reach above y
                for (x in 0 until p.w) for (y in 0 until p.h) if (p.front.has(x, p.h - 1 - y)) {
                    val zs = (0 until p.d).filter { z -> bound(p, x, z) > y }
                    if (zs.size == 1 && s.heights[x + zs[0] * p.w] <= y) return VxHint(3, "tv.hint.forced", listOf(x, zs[0]), listOf(y + 1))
                }
                null
            }
        }
    }
}

object ThreeViewsMechanic : VxMechanicDef<ThreeViewsPuzzle, TvState, TvAction>(VxMechanic.THREE_VIEWS, ThreeViewsRules) {
    override fun problems(p: ThreeViewsPuzzle): List<String> {
        val out = mutableListOf<String>()
        if (p.body.isEmpty() || p.body.any { it.x !in 0 until p.w || it.y !in 0 until p.h || it.z !in 0 until p.d }) out += "body outside the box"
        if (p.kind == TvKind.BUILD) {
            if (p.optionCount != 0) out += "build puzzle has options"
            if (p.body != ThreeViewsRules.columnBody(p, List(p.w * p.d) { i -> p.body.count { it.x == i % p.w && it.z == i / p.w } })) out += "build target is not a column body"
            return out
        }
        if (p.optionCount != 4) out += "option count ${p.optionCount}"
        val keys = if (p.kind == TvKind.PICK_BODY) p.bodies.map { b -> b.sortedWith(compareBy({ it.x }, { it.y }, { it.z })).joinToString(";") { it.enc() } } else p.masks.map { it.enc() }
        if (keys.toSet().size != keys.size) out += "identical options"
        if (ThreeViewsRules.truthful(p) != listOf(p.correct)) out += "answer is not unique or not the stored one: ${ThreeViewsRules.truthful(p)}"
        if (p.kind == TvKind.PICK_BODY && p.bodies.any { !Vox.connected(it) }) out += "disconnected option"
        return out
    }

    private val plan = mapOf(
        1 to listOf("PJ", "PJ", "PJ"), 2 to listOf("PN", "PN", "PN"), 3 to listOf("MV", "PN", "MV"),
        4 to listOf("PB", "PB", "BL"), 5 to listOf("BL", "PH", "BL"),
    )

    override fun generateOnce(d: Int, rnd: Random, id: String, genVersion: Int): GenOut<ThreeViewsPuzzle> {
        val n = VxMechanic.parseId(id)?.second ?: return GenOut.reject("bad id")
        val code = plan.getValue(d)[(n - 1) % 3]
        val ask = ViewType.entries[rnd.nextInt(3)]
        return when (code) {
            "BL" -> build(d, rnd, id, genVersion)
            "PB", "PH" -> pickBody(d, rnd, id, genVersion, hard = code == "PH")
            else -> masks(d, rnd, id, genVersion, ask, missing = code == "MV", near = code != "PJ")
        }
    }

    private fun toggled(m: Mask, rnd: Random): Mask? {
        val i = rnd.nextInt(m.w * m.h)
        val on = if (i in m.on) m.on - i else m.on + i
        return if (on.isEmpty()) null else Mask(m.w, m.h, on)
    }

    private fun masks(d: Int, rnd: Random, id: String, v: Int, ask: ViewType, missing: Boolean, near: Boolean): GenOut<ThreeViewsPuzzle> {
        val box = 3
        val body = Vox.randomBody(rnd, if (d == 1) 4 else 5 + rnd.nextInt(2), box, box, box) ?: return GenOut.reject("body growth failed")
        val proto = ThreeViewsPuzzle(id, d, v, TvKind.PROJECTION, box, box, box, body, ask, 0)
        val correct = proto.view(ask)
        val cands = mutableListOf<Mask>()
        if (!near) ViewType.entries.filter { it != ask }.forEach { cands += proto.view(it) }
        repeat(10) { toggled(correct, rnd)?.let(cands::add) }
        if (near) {
            cands += Mask(box, box, correct.on.map { (it / box) * box + (box - 1 - it % box) }.toSet())
            cands += Mask(box, box, correct.on.map { (it % box) * box + it / box }.toSet())
        }
        val given = ViewType.entries.filter { it != ask }.map { proto.view(it) }
        val seen = hashSetOf(correct.enc())
        val pool = cands.filter { it.on.isNotEmpty() && seen.add(it.enc()) }
        val usable = if (missing) pool.filter { c -> !orderViews(ask, given, c).let { (a, b, cc) -> Views.realizable(a, b, cc) } } else pool
        if (usable.size < 3) return GenOut.reject(if (missing) "too few non-realizable distractors" else "not enough distinct masks")
        val chosen = if (near) usable.shuffled(rnd).take(3) else usable.sortedBy { rnd.nextInt() }.take(3)
        val opts = (chosen + listOf(correct)).shuffled(rnd)
        return GenOut.ok(ThreeViewsPuzzle(id, d, v, if (missing) TvKind.MISSING_VIEW else TvKind.PROJECTION, box, box, box, body, ask, opts.indexOf(correct), masks = opts))
    }

    private fun orderViews(ask: ViewType, given: List<Mask>, c: Mask): Array<Mask> {
        val it = given.iterator()
        return Array(3) { i -> if (ViewType.entries[i] == ask) c else it.next() }
    }

    private fun pickBody(d: Int, rnd: Random, id: String, v: Int, hard: Boolean): GenOut<ThreeViewsPuzzle> {
        val box = if (hard) 4 else 3
        val body = Vox.randomBody(rnd, if (hard) 8 else 6, box, box, box) ?: return GenOut.reject("body growth failed")
        val proto = ThreeViewsPuzzle(id, d, v, TvKind.PICK_BODY, box, box, box, body, ViewType.FRONT, 0)
        val dec = LinkedHashMap<String, Pair<Set<V3>, Int>>()
        repeat(40) {
            val rem = body.elementAt(rnd.nextInt(body.size))
            val rest = body - rem
            val spots = rest.flatMap { c -> V3.AXES.map { c + it } }.filter { it !in body && it.x in 0 until box && it.y in 0 until box && it.z in 0 until box }
            if (spots.isEmpty()) return@repeat
            val m = rest + spots[rnd.nextInt(spots.size)]
            val same = listOf(Views.front(m, box, box) == proto.front, Views.side(m, box, box) == proto.side, Views.top(m, box, box) == proto.topView)
            if (Vox.connected(m) && same.any { !it }) dec.putIfAbsent(m.sortedWith(compareBy({ it.x }, { it.y }, { it.z })).joinToString(";") { it.enc() }, m to same.count { it })
        }
        val ranked = dec.values.sortedByDescending { if (hard) it.second else 0 }.let { if (hard) it else it.shuffled(rnd) }
        val chosen = ranked.take(3).map { it.first }
        if (chosen.size < 3) return GenOut.reject("not enough distractor bodies")
        if (hard && ranked.take(3).count { it.second >= 2 } < 2) return GenOut.reject("distractors share too few views")
        val opts = (chosen + listOf(body)).shuffled(rnd)
        return GenOut.ok(ThreeViewsPuzzle(id, d, v, TvKind.PICK_BODY, box, box, box, body, ViewType.FRONT, opts.indexOf(body), bodies = opts))
    }

    private fun build(d: Int, rnd: Random, id: String, v: Int): GenOut<ThreeViewsPuzzle> {
        val box = if (d == 4) 3 else 4
        val hs = List(box * box) { if (rnd.nextInt(3) == 0) 0 else 1 + rnd.nextInt(box) }
        val proto = ThreeViewsPuzzle(id, d, v, TvKind.BUILD, box, box, box, emptySet(), ViewType.FRONT, -1)
        val body = ThreeViewsRules.columnBody(proto, hs)
        if (body.size < box * 2 + 1) return GenOut.reject("build target too small")
        // distinct non-trivial views: every projection needs at least two filled cells
        val p = ThreeViewsPuzzle(id, d, v, TvKind.BUILD, box, box, box, body, ViewType.FRONT, -1)
        if (listOf(p.front, p.side, p.topView).any { it.on.size < 3 }) return GenOut.reject("degenerate projection")
        return GenOut.ok(p)
    }
}
