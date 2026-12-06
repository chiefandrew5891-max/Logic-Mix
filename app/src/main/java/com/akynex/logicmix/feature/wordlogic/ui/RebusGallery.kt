package com.akynex.logicmix.feature.wordlogic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.feature.game.Card
import com.akynex.logicmix.feature.wordlogic.rebus.RebusArt
import com.akynex.logicmix.feature.wordlogic.rebus.RebusPicture
import com.akynex.logicmix.feature.wordlogic.rebus.RebusVectorCatalog

private val LightCard = Color(0xFFFFFFFF)
private val DarkCard = Color(0xFF22202E)

/**
 * Debug-only gallery of the whole Rebus picture catalogue: lazy grid, search by name/id, category and source filters,
 * enlarged view on light and dark backgrounds, per-language names, source, licence, usage count and status.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun RebusGallery(vm: WordMechanicViewModel) {
    val names = remember { RebusArt.namesByConcept() }
    val entries = remember { RebusVectorCatalog.entries.values.sortedBy { it.concept } }
    var usage by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    LaunchedEffect(Unit) { usage = vm.rebusUsage() }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) }
    var source by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<String?>(null) }
    val categories = remember { entries.map { it.category }.distinct().sorted() }
    val q = query.trim()
    val shown = entries.filter { e ->
        (category == null || e.category == category) && (source == null || source == RebusVectorCatalog.LIBRARY) &&
            (q.isEmpty() || e.concept.contains(q, true) || e.file.contains(q, true) || names[e.concept].orEmpty().any { it.contains(q, true) })
    }
    Text(
        stringResource(R.string.wlg_summary, entries.size, names.values.sumOf { it.size }),
        style = LogicMixTokens.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground,
    )
    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.wlg_search)) })
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(category == null, { category = null }, { Text(stringResource(R.string.wlg_all)) })
        categories.forEach { c -> FilterChip(category == c, { category = if (category == c) null else c }, { Text(c) }) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(source == null, { source = null }, { Text(stringResource(R.string.wlg_all)) })
        FilterChip(source != null, { source = if (source == null) RebusVectorCatalog.LIBRARY else null }, { Text(RebusVectorCatalog.LIBRARY) })
    }
    selected?.let { id ->
        val e = RebusVectorCatalog.entries[id]
        if (e != null) Card {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.clickable { selected = null }) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(LightCard, DarkCard).forEach { bg ->
                        Box(Modifier.size(150.dp).clip(RoundedCornerShape(12.dp)).background(bg).padding(8.dp)) {
                            RebusPicture(id, Modifier.size(134.dp).semantics { contentDescription = id })
                        }
                    }
                }
                Text("$id  (${e.file})  ·  ${e.category}", style = LogicMixTokens.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(names[id].orEmpty().joinToString(", ").ifEmpty { stringResource(R.string.wlg_unmapped) }, style = LogicMixTokens.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.wlg_source, RebusVectorCatalog.LIBRARY + " " + RebusVectorCatalog.VERSION, RebusVectorCatalog.LICENSE), style = LogicMixTokens.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.wlg_uses, usage[id] ?: 0), style = LogicMixTokens.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    e.restriction?.let { stringResource(R.string.wlg_restricted, it) } ?: stringResource(R.string.wlg_verified),
                    style = LogicMixTokens.typography.labelSmall,
                    color = if (e.restriction != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (shown.isEmpty()) {
        Text(stringResource(R.string.wlg_no_match), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    // Bounded height: the debug panel sits inside a scrolling column, and the lazy grid only composes the visible cells.
    LazyVerticalGrid(
        GridCells.Adaptive(104.dp), Modifier.fillMaxWidth().height(440.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(shown, key = { it.concept }) { e ->
            Column(
                Modifier.clip(RoundedCornerShape(10.dp)).background(LightCard).clickable { selected = e.concept }.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RebusPicture(e.concept, Modifier.size(84.dp).semantics { contentDescription = e.concept })
                Text(e.concept, style = LogicMixTokens.typography.labelSmall, color = if (e.restriction != null) MaterialTheme.colorScheme.error else Color(0xFF22202E))
            }
        }
    }
}
