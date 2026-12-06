package com.akynex.logicmix.feature.wordlogic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.feature.game.Card
import com.akynex.logicmix.feature.wordlogic.rebus.RebusArt
import com.akynex.logicmix.feature.wordlogic.rebus.RebusPicture

/** Debug-only: every programmatic Rebus drawing with its internal id and the language words that map to it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RebusGallery() {
    val names = remember { RebusArt.namesByConcept() }
    val ids = remember { RebusArt.concepts.keys.sorted() }
    Text(
        stringResource(R.string.wlg_summary, ids.size, names.values.sumOf { it.size }),
        style = LogicMixTokens.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground,
    )
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS), verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS)) {
        ids.forEach { id ->
            val words = names[id].orEmpty()
            Column(Modifier.width(156.dp)) { Card {
                Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RebusPicture(id, Modifier.size(96.dp).semantics { contentDescription = id })
                    Text(id, style = LogicMixTokens.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        if (words.isEmpty()) stringResource(R.string.wlg_unmapped) else words.joinToString(", "),
                        style = LogicMixTokens.typography.labelSmall,
                        color = if (words.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } }
        }
    }
}
