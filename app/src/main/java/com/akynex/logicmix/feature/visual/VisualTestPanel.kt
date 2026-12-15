package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.InfoNote
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.visual.VisualDebugCatalog
import com.akynex.logicmix.domain.visual.VisualTestMech
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.wordlogic.ui.TileFlow
import com.akynex.logicmix.feature.wordlogic.ui.TileState
import com.akynex.logicmix.feature.wordlogic.ui.WordTile

private fun geoTitle(f: com.akynex.logicmix.domain.visual.geo.GeoFamily): Int = when (f) {
    com.akynex.logicmix.domain.visual.geo.GeoFamily.MATRIX -> R.string.vtm_geo_matrix
    com.akynex.logicmix.domain.visual.geo.GeoFamily.ROTATION -> R.string.vtm_geo_rotation
    com.akynex.logicmix.domain.visual.geo.GeoFamily.MIRROR -> R.string.vtm_geo_mirror
    com.akynex.logicmix.domain.visual.geo.GeoFamily.SILHOUETTE -> R.string.vtm_geo_silhouette
    com.akynex.logicmix.domain.visual.geo.GeoFamily.ABSTRACT -> R.string.vtm_geo_abstract
    com.akynex.logicmix.domain.visual.geo.GeoFamily.KEYHOLE -> R.string.vtm_geo_keyhole
    com.akynex.logicmix.domain.visual.geo.GeoFamily.FRAGMENT -> R.string.vtm_geo_fragment
    com.akynex.logicmix.domain.visual.geo.GeoFamily.SPATIAL -> R.string.vtm_geo_spatial
    com.akynex.logicmix.domain.visual.geo.GeoFamily.PAPER_FOLD -> R.string.vtm_geo_paper_fold
    com.akynex.logicmix.domain.visual.geo.GeoFamily.CUBE_NET -> R.string.vtm_geo_cube_net
    com.akynex.logicmix.domain.visual.geo.GeoFamily.COMPOSE -> R.string.vtm_geo_compose
    com.akynex.logicmix.domain.visual.geo.GeoFamily.ODD_ONE -> R.string.vtm_geo_odd_one
    com.akynex.logicmix.domain.visual.geo.GeoFamily.SEQUENCE -> R.string.vtm_geo_sequence
}

internal fun VisualTestMech.titleRes(): Int = when (this) {
    VisualTestMech.Classic -> R.string.vtm_classic
    is VisualTestMech.Geo -> geoTitle(family)
    is VisualTestMech.Hands -> family.title()
    VisualTestMech.AreaParadox -> R.string.vtm_paradox_v2
    VisualTestMech.MosaicV2 -> R.string.vtm_mosaic_v2
    VisualTestMech.DissectV2 -> R.string.vtm_dissect_v2
    VisualTestMech.SilhouetteV2 -> R.string.vtm_silhouette_v2
    VisualTestMech.SequenceV2 -> R.string.vtm_sequence_v2
    VisualTestMech.OddV2 -> R.string.vtm_odd_v2
    VisualTestMech.CompositionV2 -> R.string.vtm_comp_v2
    VisualTestMech.KeyholeV2 -> R.string.vtm_key_v2
    VisualTestMech.KeyholeV3 -> R.string.vtm_key_v3
}

/** Debug-only test panel; same structure as the Word Logic one: mechanic tiles, difficulty tiles, id, prev / next / restart. */
@Composable
internal fun VisualTestPanel(ui: VisualTestUi, vm: VisualViewModel) {
    InfoNote(stringResource(R.string.nlt_banner))
    Text(stringResource(R.string.vtm_choose_mech), style = LogicMixTokens.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    TileFlow {
        VisualDebugCatalog.testMechanics.forEach { m ->
            WordTile(stringResource(m.titleRes()), if (m == ui.mech) TileState.SELECTED else TileState.NORMAL, onClick = { vm.testSelect(m, ui.difficulty) })
        }
    }
    val mech = ui.mech
    if (mech != null) {
        TileFlow {
            (0..5).forEach { d ->
                val label = if (d == 0) stringResource(R.string.vtm_all_diff) else d.toString()
                WordTile(label, if (d == ui.difficulty) TileState.SELECTED else TileState.NORMAL, onClick = { vm.testSelect(mech, d) })
            }
        }
        if (ui.tasks.isEmpty()) {
            Text(stringResource(R.string.nlt_empty), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        } else {
            Text(stringResource(R.string.vtm_pick_task), style = LogicMixTokens.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            TileFlow {
                ui.tasks.forEachIndexed { i, _ ->
                    WordTile("${i + 1}", if (i == ui.pos) TileState.SELECTED else TileState.NORMAL, onClick = { vm.testPick(i) })
                }
            }
            ui.current?.let { Text(it.id, style = LogicMixTokens.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        }
        TileFlow {
            ActionButton(stringResource(R.string.nlt_prev), { vm.testStep(-1) }, filled = false, enabled = ui.pos > 0)
            ActionButton(stringResource(R.string.nlt_next), { vm.testStep(1) }, filled = false, enabled = ui.pos in 0 until ui.tasks.size - 1)
            ActionButton(stringResource(R.string.nlt_restart), vm::testRestart, filled = false, enabled = ui.current != null)
        }
        ActionButton(stringResource(R.string.vtm_back), vm::testBack, filled = false)
    }
    var typed by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(
        value = typed, onValueChange = { typed = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.nlt_id_label)) },
        isError = ui.notFound, supportingText = if (ui.notFound) ({ Text(stringResource(R.string.nlt_not_found)) }) else null,
    )
    ActionButton(stringResource(R.string.nlt_go), { vm.testOpenId(typed) }, filled = false, enabled = typed.isNotBlank())
}
