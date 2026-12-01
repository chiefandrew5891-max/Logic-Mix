package com.akynex.logicmix.domain.game.nummech

/** Подсказки Magic Squares, Number Pyramids, Kakuro и Cryptarithms. Только объяснение и подсветка; партия не меняется. */
internal object GridHints {
    fun magic(g: MagicGame, level: Int): HintAdvice? {
        val d = g.def
        val m = d.magic
        val (cnt, _) = MagicSolver.count(d.n, g.cells, 1)
        if (cnt == 0) {
            val last = g.cells.indices.lastOrNull { !g.fixed(it) && g.cells[it] != 0 }
            return HintAdvice(HintKey.MS_DEAD, focus = listOfNotNull(last), dead = true)
        }
        return when (level) {
            1 -> HintAdvice(HintKey.MS_1)
            2 -> HintAdvice(HintKey.MS_2, listOf(m))
            else -> {
                val lines = MagicRules.lines(d.n)
                val open = lines.filter { l -> l.any { g.cells[it] == 0 } }
                val single = open.firstOrNull { l -> l.count { g.cells[it] == 0 } == 1 }
                if (single != null) {
                    val cell = single.first { g.cells[it] == 0 }
                    HintAdvice(HintKey.MS_3_LINE, listOf(m, single.filter { it != cell }.joinToString(" + ") { g.cells[it].toString() }), listOf(cell))
                } else {
                    val line = open.minByOrNull { l -> l.count { g.cells[it] == 0 } } ?: return null
                    val known = line.sumOf { g.cells[it] }
                    HintAdvice(HintKey.MS_3_PARTIAL, listOf(m - known, line.count { g.cells[it] == 0 }), line.filter { g.cells[it] == 0 })
                }
            }
        }
    }

    fun pyramid(g: PyramidGame, level: Int): HintAdvice? {
        val d = g.def
        val eqs = PyramidRules.equations(d.rows)
        val bad = eqs.firstOrNull { (t, a, b) -> g.cells[t] != null && g.cells[a] != null && g.cells[b] != null && g.cells[t] != g.cells[a]!! + g.cells[b]!! }
        val broken = bad != null || PyramidSolver.count(d, g.cells, 1).first == 0
        if (broken) {
            val last = d.hidden.sorted().lastOrNull { g.cells[it] != null }
            val focus = bad?.toList() ?: listOfNotNull(last)
            return HintAdvice(HintKey.PY_DEAD, focus = focus, dead = true)
        }
        return when (level) {
            1 -> HintAdvice(HintKey.PY_1)
            2 -> HintAdvice(HintKey.PY_2)
            else -> {
                val eq = eqs.firstOrNull { (t, a, b) -> listOf(t, a, b).count { g.cells[it] == null } == 1 }
                if (eq == null) {
                    val cell = d.hidden.sorted().firstOrNull { g.cells[it] == null } ?: return null
                    HintAdvice(HintKey.PY_3_TRY, focus = listOf(cell))
                } else {
                    val (t, a, b) = eq
                    if (g.cells[t] == null) HintAdvice(HintKey.PY_3_TOP, listOf(g.cells[a]!!, g.cells[b]!!), listOf(t, a, b))
                    else {
                        val known = if (g.cells[a] != null) a else b
                        HintAdvice(HintKey.PY_3_BOTTOM, listOf(g.cells[t]!!, g.cells[known]!!), listOf(t, a, b))
                    }
                }
            }
        }
    }

    /** Цифры, которые ещё могут стоять в клетке: учитываются уже стоящие цифры групп и допустимые сочетания сумм. */
    fun candidates(g: KakuroGame, cell: Int): Int {
        var m = 511
        for (r in g.runs) if (cell in r.cells) {
            var filled = 0
            for (o in r.cells) if (o != cell && g.v[o] != 0) filled = filled or (1 shl (g.v[o] - 1))
            var union = 0
            for (cm in KakuroRules.combos(r.cells.size, r.sum)) if (cm and filled == filled) union = union or (cm and filled.inv())
            m = m and union
        }
        return m
    }

    fun kakuro(g: KakuroGame, level: Int): HintAdvice? {
        val d = g.def
        val dups = g.duplicates()
        if (dups.isNotEmpty()) return HintAdvice(HintKey.KK_DUP, focus = dups.sorted(), dead = true)
        val res = KakuroSolver.count(d, g.v, 1)
        if (res.count == 0 && !res.exhausted) {
            val last = KakuroRules.whiteCells(d).lastOrNull { g.v[it] != 0 }
            return HintAdvice(HintKey.KK_DEAD, focus = listOfNotNull(last), dead = true)
        }
        return when (level) {
            1 -> HintAdvice(HintKey.KK_1)
            2 -> HintAdvice(HintKey.KK_2)
            else -> {
                val empty = KakuroRules.whiteCells(d).filter { g.v[it] == 0 }
                val forced = empty.firstOrNull { Integer.bitCount(candidates(g, it)) == 1 }
                if (forced != null) {
                    val r = g.runs.first { forced in it.cells }
                    return HintAdvice(HintKey.KK_3_SINGLE, listOf(r.cells.size, r.sum), listOf(forced))
                }
                val run = g.runs.filter { r -> r.cells.any { g.v[it] == 0 } }
                    .firstOrNull { r -> KakuroRules.combos(r.cells.size, r.sum).size == 1 }
                if (run != null) {
                    val mask = KakuroRules.combos(run.cells.size, run.sum).first()
                    val digits = (1..9).filter { mask shr (it - 1) and 1 == 1 }.joinToString(", ")
                    return HintAdvice(HintKey.KK_3_COMBO, listOf(run.cells.size, run.sum, digits), run.cells.filter { g.v[it] == 0 })
                }
                val best = empty.minByOrNull { Integer.bitCount(candidates(g, it)) } ?: return null
                val r = g.runs.first { best in it.cells }
                HintAdvice(HintKey.KK_3_FEW, listOf(Integer.bitCount(candidates(g, best))), r.cells.filter { g.v[it] == 0 })
            }
        }
    }

    fun crypt(g: CryptGame, level: Int): HintAdvice? {
        val d = g.def
        if (CryptSolver.count(d, g.a, 1).first == 0) {
            val prev = g.history.lastOrNull().orEmpty()
            val changed = g.a.keys.filter { prev[it] != g.a[it] }
            return HintAdvice(HintKey.CA_DEAD, focus = changed.ifEmpty { g.a.keys.toList().takeLast(1) }, dead = true)
        }
        return when (level) {
            1 -> HintAdvice(HintKey.CA_1)
            2 -> HintAdvice(HintKey.CA_2)
            else -> {
                val maxTerm = d.terms.maxOf { it.size }
                val top = d.result.first()
                if (d.terms.size == 2 && d.result.size > maxTerm && top !in g.a) {
                    return HintAdvice(HintKey.CA_3_CARRY, listOf(CryptRules.letter(top)), listOf(top))
                }
                val cols = maxOf(d.result.size, maxTerm)
                for (col in 0 until cols) {
                    val syms = (d.terms.map { it.getOrNull(it.size - 1 - col) } + d.result.getOrNull(d.result.size - 1 - col)).filterNotNull().distinct()
                    if (syms.all { it in g.a }) continue
                    val addends = d.terms.mapNotNull { it.getOrNull(it.size - 1 - col)?.let(CryptRules::letter) }.joinToString(" + ")
                    val res = d.result.getOrNull(d.result.size - 1 - col)?.let(CryptRules::letter) ?: "0"
                    return HintAdvice(HintKey.CA_3_COLUMN, listOf(col + 1, addends, res), syms.filter { it !in g.a })
                }
                null
            }
        }
    }
}
