package com.akynex.logicmix.feature.mechanical

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.CategoryScaffold
import com.akynex.logicmix.core.designsystem.GameHeader
import com.akynex.logicmix.core.designsystem.HelpSpec
import com.akynex.logicmix.core.designsystem.InfoNote
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.core.help.currentAppLanguageTag
import com.akynex.logicmix.domain.help.HelpTopics
import com.akynex.logicmix.domain.help.loc
import com.akynex.logicmix.domain.mechanical.MechanicalMechanic
import com.akynex.logicmix.domain.mechanical.MechanicalRegistry

private val notImplemented = loc(
    "This mechanic is not implemented yet.",
    "Ця механіка ще не реалізована.",
    "Эта механика ещё не реализована.",
    "Questa meccanica non è ancora implementata.",
    "Esta mecánica aún no está implementada.",
    "Diese Mechanik ist noch nicht umgesetzt.",
    "Cette mécanique n'est pas encore implémentée.",
)

private val testCatalog = loc(
    "Test catalog (debug build only)",
    "Тестовий каталог (лише debug-збірка)",
    "Тестовый каталог (только debug-сборка)",
    "Catalogo di test (solo build debug)",
    "Catálogo de pruebas (solo compilación debug)",
    "Testkatalog (nur Debug-Build)",
    "Catalogue de test (build debug uniquement)",
)

/**
 * Debug-only foundation screen of Mechanical Logic: the catalog of planned mechanics with their statuses.
 * It holds no game state and touches no progress; a mechanic opens only once it is testable and has a registered UI.
 */
@Composable
fun MechanicalLogicRoute(onBack: () -> Unit) {
    val lang = currentAppLanguageTag()
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    // A testable mechanic opens in place; Back returns to this catalog instead of leaving the category.
    val openScreen = openId?.let { id -> MechanicalRegistry.get(id)?.takeIf { MechanicalRegistry.canOpenInTestMode(it) }?.let { MechanicalUiRegistry.screen(id) } }
    if (openScreen != null) {
        BackHandler { openId = null }
        openScreen { openId = null }
        return
    }
    CategoryScaffold {
        GameHeader(
            title = stringResource(R.string.category_mechanic_logic),
            onBack = onBack,
            help = HelpSpec(HelpTopics.MECHANICAL_CATEGORY, persist = false),
        )
        InfoNote(testCatalog[lang])
        message?.let { InfoNote(it) }
        MechanicalRegistry.byGroup().forEach { (group, items) ->
            Text(
                group.title[lang],
                style = LogicMixTokens.typography.titleMedium,
                color = LogicMixTokens.colors.gold,
                modifier = Modifier.fillMaxWidth().padding(top = LogicMixTokens.spacingS),
            )
            items.forEach { m ->
                MechanicRow(m, lang) {
                    if (MechanicalRegistry.canOpenInTestMode(m) && MechanicalUiRegistry.hasScreen(m.id)) {
                        message = null
                        openId = m.id
                    } else {
                        message = m.title[lang] + ": " + notImplemented[lang]
                    }
                }
            }
        }
    }
}

@Composable
private fun MechanicRow(m: MechanicalMechanic, lang: String, onClick: () -> Unit) {
    val colors = LogicMixTokens.colors
    val shape = LogicMixTokens.radii.large
    val ready = MechanicalRegistry.canOpenInTestMode(m)
    Column(
        Modifier
            .fillMaxWidth()
            .alpha(if (ready) 1f else 0.7f)
            .clip(shape)
            .background(colors.cardBrush)
            .border(BorderStroke(1.dp, colors.cardBorder), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(LogicMixTokens.spacingM),
        verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                "№${m.catalogNo}  " + m.title[lang],
                style = LogicMixTokens.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Text(m.status.title[lang], style = LogicMixTokens.typography.labelMedium, color = colors.gold, textAlign = TextAlign.End)
        }
        Text(m.summary[lang], style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
    }
}
