package com.akynex.logicmix.domain.game.nummech

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Единый источник геометрии Hashi: и отрисовка, и определение попадания берут координаты и радиусы отсюда. Единицы — доли клетки сетки. */
object HashiGeometry {
    /** Визуальный радиус острова в долях клетки. */
    const val ISLAND_RADIUS = 0.36f
    /** Допуск для пальца; 2 * HIT_RADIUS < 1, поэтому области соседних островов (расстояние >= 1 клетка) никогда не пересекаются. */
    const val HIT_RADIUS = ISLAND_RADIUS * 1.2f

    fun centreX(def: HashiDef, i: Int, cell: Float) = (def.islands[i].x + 0.5f) * cell
    fun centreY(def: HashiDef, i: Int, cell: Float) = (def.islands[i].y + 0.5f) * cell

    /** Индекс острова, в чью круглую область попала точка касания, либо -1 (вода). Ближайший остров без ограничения расстояния не выбирается. */
    fun hit(def: HashiDef, px: Float, py: Float, cell: Float): Int {
        val r = HIT_RADIUS * cell
        for (i in def.islands.indices) if (hypot(px - centreX(def, i, cell), py - centreY(def, i, cell)) <= r) return i
        return -1
    }
}

enum class HashiReject { NOT_ALIGNED, ADJACENT, BLOCKED, CROSSING }

/** Результат попытки соединить два острова: допустимое ребро либо причина отказа. */
sealed interface HashiLink {
    data class Edge(val index: Int) : HashiLink
    data class Rejected(val reason: HashiReject) : HashiLink
}

object HashiRules {
    fun link(game: HashiGame, a: Int, b: Int): HashiLink {
        val d = game.def
        val ia = d.islands[a]; val ib = d.islands[b]
        if (ia.x != ib.x && ia.y != ib.y) return HashiLink.Rejected(HashiReject.NOT_ALIGNED)
        val e = game.topo.edges.indexOfFirst { (it.a == a && it.b == b) || (it.a == b && it.b == a) }
        if (e < 0) {
            val gap = if (ia.y == ib.y) kotlin.math.abs(ia.x - ib.x) else kotlin.math.abs(ia.y - ib.y)
            return HashiLink.Rejected(if (gap < 2) HashiReject.ADJACENT else HashiReject.BLOCKED)
        }
        if (game.apply(e) == null) return HashiLink.Rejected(HashiReject.CROSSING)
        return HashiLink.Edge(e)
    }
}
