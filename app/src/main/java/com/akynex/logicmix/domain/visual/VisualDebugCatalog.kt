package com.akynex.logicmix.domain.visual

import com.akynex.logicmix.domain.balance.PuzzleCatalogIndex
import com.akynex.logicmix.domain.content.GameCategory
import com.akynex.logicmix.domain.visual.geo.GeoFamily
import com.akynex.logicmix.domain.visual.geo.VisualCareer
import com.akynex.logicmix.domain.visual.dissect.DissectCatalog
import com.akynex.logicmix.domain.visual.comp.CompCatalog
import com.akynex.logicmix.domain.visual.key.KeyCatalog
import com.akynex.logicmix.domain.visual.key.KeyV3Catalog
import com.akynex.logicmix.domain.visual.matrix2.MxCatalog
import com.akynex.logicmix.domain.visual.odd.OddCatalog
import com.akynex.logicmix.domain.visual.seq.SeqCatalog
import com.akynex.logicmix.domain.visual.mosaic.MosaicCatalog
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
    /** Stained-glass Mosaic (`mp-` ids): debug-only until the owner approves it for Career/Arcade. */
    object MosaicV2 : VisualTestMech("mosaic.v2")
    /** Paper-cutting Dissection v2 (`vd-` ids): debug-only until the owner approves it for Career/Arcade. */
    object DissectV2 : VisualTestMech("dissect.v2")
    /** Sequence v2 (`sq-` ids): layered vector pictures and rule-based patterns; debug-only until the owner approves it for Career/Arcade. */
    object SequenceV2 : VisualTestMech("sequence.v2")
    /** Odd One Out v2 (`od-` ids): rule-computed answers with a rule-library ambiguity check; debug-only until the owner approves it for Career/Arcade. */
    object OddV2 : VisualTestMech("odd.v2")
    /** Composition v2 (`cp-` ids): boolean operations on free geometry with computed answers; debug-only until the owner approves it for Career/Arcade. */
    object CompositionV2 : VisualTestMech("composition.v2")
    /** Keyhole v2 (`ky-` ids): parametric key profiles, view direction and free turn; debug-only until the owner approves it. The old Keyhole stays in Career. */
    object KeyholeV2 : VisualTestMech("keyhole.v2")
    /** Keyhole V3 (`k3-` ids): one spatial key, plated locks of one profile family, 5 demo tasks D1-D5; debug-only. It replaces the V2 tile of the panel; V2 stays reachable by id (KY-xxx). */
    object KeyholeV3 : VisualTestMech("keyhole.v3")
    /** Matrix V2 (`mx2-` ids): parametric matrices with a validated unique answer, 50 tasks D1-D5; debug-only. It replaces the Matrix tile of the panel; Career keeps the old Matrix. */
    object MatrixV2 : VisualTestMech("matrix.v2")
}

/**
 * Debug-only index of the 358 active Visual Logic tasks grouped by mechanic (the inactive `vx-` pack is excluded).
 * Built from ids, mechanic and difficulty only: no puzzle is generated until one is actually opened.
 */
object VisualDebugCatalog {
    data class Entry(val index: Int, val id: String, val mech: VisualTestMech, val difficulty: Int)

    val mechanics: List<VisualTestMech> =
        listOf(VisualTestMech.Classic) + GeoFamily.entries.map { VisualTestMech.Geo(it) } + InteractiveFamily.entries.map { VisualTestMech.Hands(it) }

    /** Debug panel tiles: the old cell-based Area Paradox and Mosaic tiles are replaced by their geometric v2 versions (same positions). */
    val testMechanics: List<VisualTestMech> = mechanics.map {
        when (it) {
            VisualTestMech.Hands(InteractiveFamily.PARADOX) -> VisualTestMech.AreaParadox
            VisualTestMech.Hands(InteractiveFamily.MOSAIC) -> VisualTestMech.MosaicV2
            VisualTestMech.Hands(InteractiveFamily.DISSECTION) -> VisualTestMech.DissectV2
            VisualTestMech.Geo(GeoFamily.SEQUENCE) -> VisualTestMech.SequenceV2
            VisualTestMech.Geo(GeoFamily.ODD_ONE) -> VisualTestMech.OddV2
            VisualTestMech.Geo(GeoFamily.COMPOSE) -> VisualTestMech.CompositionV2
            VisualTestMech.Geo(GeoFamily.KEYHOLE) -> VisualTestMech.KeyholeV3
            VisualTestMech.Geo(GeoFamily.MATRIX) -> VisualTestMech.MatrixV2
            else -> it
        }
    }

    /** Mosaic entries; their [Entry.index] is the position in [MosaicCatalog.specs]. Only ids and difficulty: nothing is generated here. */
    val mosaicEntries: List<Entry> by lazy {
        MosaicCatalog.specs.mapIndexed { i, s -> Entry(i, s.id, VisualTestMech.MosaicV2, s.difficulty) }
    }

    /** Dissection entries; their [Entry.index] is the position in [DissectCatalog.specs]. Only ids and difficulty: nothing is built here. */
    val dissectEntries: List<Entry> by lazy {
        DissectCatalog.specs.mapIndexed { i, s -> Entry(i, s.id, VisualTestMech.DissectV2, s.difficulty) }
    }

    /** Sequence entries; their [Entry.index] is the position in [SeqCatalog.specs]. Only ids and difficulty: no task is generated here. */
    val sequenceEntries: List<Entry> by lazy {
        SeqCatalog.specs.mapIndexed { i, s -> Entry(i, s.id, VisualTestMech.SequenceV2, s.difficulty) }
    }

    /** Odd One Out entries; their [Entry.index] is the position in [OddCatalog.specs]. Only ids and difficulty: no task is generated here. */
    val oddEntries: List<Entry> by lazy {
        OddCatalog.specs.mapIndexed { i, s -> Entry(i, s.id.uppercase(), VisualTestMech.OddV2, s.difficulty) }
    }

    /** Composition entries; their [Entry.index] is the position in [CompCatalog.specs]. Only ids and difficulty: no task is generated here. */
    val compositionEntries: List<Entry> by lazy {
        CompCatalog.specs.mapIndexed { i, s -> Entry(i, s.id.uppercase(), VisualTestMech.CompositionV2, s.difficulty) }
    }

    /** Keyhole v2 entries; their [Entry.index] is the position in [KeyCatalog.specs]. Only ids and difficulty: no task is generated here. */
    val keyholeEntries: List<Entry> by lazy {
        KeyCatalog.specs.mapIndexed { i, s -> Entry(i, s.id.uppercase(), VisualTestMech.KeyholeV2, s.level) }
    }

    /** Keyhole V3 entries; their [Entry.index] is the position in [KeyV3Catalog.specs]. Only ids and difficulty: no task is generated here. */
    val keyholeV3Entries: List<Entry> by lazy {
        KeyV3Catalog.specs.mapIndexed { i, s -> Entry(i, s.id.uppercase(), VisualTestMech.KeyholeV3, s.level) }
    }

    /** Matrix V2 entries; their [Entry.index] is the position in [MxCatalog.tasks]. Ids and difficulty only. */
    val matrixV2Entries: List<Entry> by lazy {
        MxCatalog.tasks.mapIndexed { i, t -> Entry(i, t.id.uppercase(), VisualTestMech.MatrixV2, t.level) }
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
        (when (mech) { VisualTestMech.AreaParadox -> paradoxEntries; VisualTestMech.MosaicV2 -> mosaicEntries; VisualTestMech.DissectV2 -> dissectEntries; VisualTestMech.SequenceV2 -> sequenceEntries; VisualTestMech.OddV2 -> oddEntries; VisualTestMech.CompositionV2 -> compositionEntries; VisualTestMech.KeyholeV2 -> keyholeEntries; VisualTestMech.KeyholeV3 -> keyholeV3Entries; VisualTestMech.MatrixV2 -> matrixV2Entries; else -> byMech[mech].orEmpty() }).filter { difficulty == 0 || it.difficulty == difficulty }

    fun byId(id: String): Entry? = (entries + paradoxEntries + mosaicEntries + dissectEntries + sequenceEntries + oddEntries + compositionEntries + keyholeEntries + keyholeV3Entries + matrixV2Entries).firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }
}
