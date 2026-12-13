package com.akynex.logicmix.domain.visual

import com.akynex.logicmix.domain.balance.PuzzleCatalogIndex
import com.akynex.logicmix.domain.content.GameCategory
import com.akynex.logicmix.domain.visual.geo.GeoFamily
import com.akynex.logicmix.domain.visual.geo.VisualCareer
import com.akynex.logicmix.domain.visual.paradox.ParadoxCatalog
import com.akynex.logicmix.domain.visual.place.InteractiveFamily
import com.akynex.logicmix.domain.visual.place.VisualMix

/** A Visual Logic mechanic as shown in the debug test mode (one tile per mechanic). */
sealed class VisualTestMech(val key: String) {
    object Classic : VisualTestMech("classic")
    data class Geo(val family: GeoFamily) : VisualTestMech("geo.${family.key}")
    data class Hands(val family: InteractiveFamily) : VisualTestMech("hands.${family.name.lowercase()}")
    /** Geometric Area Paradox v2 (`vp-` ids): debug-only until the owner approves it for Career/Arcade. */
    object AreaParadox : VisualTestMech("paradox.v2")
}

/**
 * Debug-only index of the 438 active Visual Logic tasks grouped by mechanic (the inactive `vx-` pack is excluded).
 * Built from ids, mechanic and difficulty only: no puzzle is generated until one is actually opened.
 */
object VisualDebugCatalog {
    data class Entry(val index: Int, val id: String, val mech: VisualTestMech, val difficulty: Int)

    val mechanics: List<VisualTestMech> =
        listOf(VisualTestMech.Classic) + GeoFamily.entries.map { VisualTestMech.Geo(it) } + InteractiveFamily.entries.map { VisualTestMech.Hands(it) }

    /** Debug panel tiles: the old cell-based Area Paradox tile is replaced by the geometric Area Paradox v2 (same position). */
    val testMechanics: List<VisualTestMech> = mechanics.map {
        if (it == VisualTestMech.Hands(InteractiveFamily.PARADOX)) VisualTestMech.AreaParadox else it
    }

    /** Paradox v2 entries; their [Entry.index] is the position in [ParadoxCatalog.all], not a VisualMix index. */
    val paradoxEntries: List<Entry> by lazy {
        ParadoxCatalog.all.mapIndexed { i, p -> Entry(i, p.id, VisualTestMech.AreaParadox, p.difficulty) }
    }

    val entries: List<Entry> by lazy {
        val meta = PuzzleCatalogIndex.all.filter { it.category == GameCategory.VISUAL_LOGIC }.associateBy { it.id }
        (0 until VisualMix.total).mapNotNull { i ->
            val id = VisualMix.levelId(i) ?: return@mapNotNull null
            Entry(i, id, mechOf(id), meta[id]?.difficulty ?: 0)
        }
    }

    private fun mechOf(id: String): VisualTestMech = when {
        id.startsWith("vi-") -> VisualTestMech.Hands(VisualMix.interactiveFamilyAt(id.removePrefix("vi-").toInt() - 1))
        id.startsWith("vg-") -> VisualTestMech.Geo(VisualCareer.familyAt(id.removePrefix("vg-").toInt() - 1))
        else -> VisualTestMech.Classic
    }

    private val byMech: Map<VisualTestMech, List<Entry>> by lazy { entries.groupBy { it.mech } }

    /** Tasks of one mechanic in catalog order; [difficulty] 0 means any. */
    fun tasks(mech: VisualTestMech, difficulty: Int = 0): List<Entry> =
        (if (mech == VisualTestMech.AreaParadox) paradoxEntries else byMech[mech].orEmpty()).filter { difficulty == 0 || it.difficulty == difficulty }

    fun byId(id: String): Entry? = (entries + paradoxEntries).firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }
}
