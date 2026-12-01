package com.akynex.logicmix.feature.game.nummech

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.audio.LocalUiFeedback
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.game.nummech.CryptAction
import com.akynex.logicmix.domain.game.nummech.CryptGame
import com.akynex.logicmix.domain.game.nummech.CryptRules
import com.akynex.logicmix.domain.game.nummech.NumMechSession

/** Cryptarithms: the equation in column form (digits aligned by place), a symbol → digit table and a 0–9 panel. Equal letters are highlighted together. */
@Composable
internal fun CryptBoard(session: NumMechSession, rev: Int, act: ((NumMechSession) -> Boolean) -> Unit) {
    // the session is a mutable object with a constant reference: `rev` is the only signal that it changed, so the game is keyed on it
    val game = remember(session, rev) { session.typed<CryptAction, CryptGame>().game }
    val def = game.def
    val feedback = LocalUiFeedback.current
    val scheme = MaterialTheme.colorScheme
    val focus = LocalMechHint.current?.focus.orEmpty()
    var selected by remember(def) { mutableStateOf(-1) }
    var message by remember(def) { mutableStateOf<Int?>(null) }

    val pick = rememberUpdatedState<(Int) -> Unit> { sym -> feedback.tap(); selected = sym; message = null }
    val key = rememberUpdatedState<(Int) -> Unit> { id ->
        val sel = selected
        if (sel < 0) message = R.string.nm_pad_pick_symbol
        else {
            message = null
            if (id == CLEAR) act { it.typed<CryptAction, CryptGame>().act(CryptAction.Unassign(sel)) }
            else act { it.typed<CryptAction, CryptGame>().act(CryptAction.Assign(sel, id)) }
        }
    }

    PlayField(game.moves) {
        Text(
            stringResource(if (def.subtraction) R.string.nm_ca_goal_sub else R.string.nm_ca_goal), style = LogicMixTokens.typography.bodyMedium,
            color = scheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        if (def.leading.isNotEmpty()) Text(stringResource(R.string.nm_ca_lead_note), style = LogicMixTokens.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        val msg = message
        val liveSel = selected
        Text(
            if (msg != null) stringResource(msg) else stringResource(R.string.nm_ca_pick),
            style = LogicMixTokens.typography.bodySmall, color = if (msg != null) scheme.error else scheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )

        // addition: a + b = result; subtraction is written as result − b = a (the domain stores it as a sum)
        val lines: List<Pair<String, List<Int>>> = if (def.subtraction) {
            listOf("" to def.result) + def.terms.drop(1).map { "−" to it } + listOf("=" to def.terms.first())
        } else {
            def.terms.mapIndexed { i, t -> (if (i == def.terms.lastIndex) "+" else "") to t } + listOf("=" to def.result)
        }
        val cols = lines.maxOf { it.second.size }
        BoxWithConstraints(Modifier.fillMaxWidth().widthIn(max = 420.dp)) {
            val cell: Dp = minOf(48.dp, maxWidth / (cols + 1))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for ((idx, line) in lines.withIndex()) {
                    val (op, word) = line
                    if (op == "=") Box(Modifier.width(cell * (cols + 1)).height(3.dp).background(scheme.onSurface.copy(alpha = 0.7f)))
                    Row(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(cell).height(cell), contentAlignment = Alignment.Center) {
                            if (op != "=") Text(op, style = LogicMixTokens.typography.headlineMedium, color = scheme.onSurface)
                        }
                        repeat(cols - word.size) { Box(Modifier.width(cell).height(cell)) }
                        for (sym in word) SymbolCell(sym, game.a[sym], sym == liveSel, sym in focus, liveSel >= 0 && sym == liveSel, cell) { pick.value(sym) }
                    }
                }
            }
        }

        // symbol → digit table
        Text(stringResource(R.string.nm_ca_table), style = LogicMixTokens.typography.bodySmall, color = scheme.onSurfaceVariant)
        for (row in (0 until def.symbols).chunked(5)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (sym in row) {
                    val shape = LogicMixTokens.radii.small
                    val on = sym == liveSel
                    Box(
                        Modifier
                            .clip(shape)
                            .background(if (on) scheme.primary.copy(alpha = 0.25f) else scheme.surface.copy(alpha = 0.7f))
                            .border(BorderStroke(if (on) 2.dp else 1.dp, scheme.primary.copy(alpha = if (on) 1f else 0.5f)), shape)
                            .semantics { role = Role.Button; contentDescription = CryptRules.letter(sym) }
                            .clickable { pick.value(sym) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${CryptRules.letter(sym)} → ${game.a[sym]?.toString() ?: "?"}", style = LogicMixTokens.typography.titleMedium, color = scheme.onSurface, maxLines = 1)
                    }
                }
            }
        }

        val free = game.freeDigits().toSet()
        val keys = (0..9).map { d ->
            val ok = (d in free || (liveSel >= 0 && game.a[liveSel] == d)) && !(d == 0 && liveSel in def.leading)
            PadKey(d, d.toString(), enabled = ok && liveSel >= 0)
        } + PadKey(CLEAR, "⌫", accent = true, description = stringResource(R.string.nm_pad_clear))
        KeyPad(keys, perRow = 6) { key.value(it) }
    }
}

private const val CLEAR = 10

@Composable
private fun SymbolCell(sym: Int, digit: Int?, selected: Boolean, hinted: Boolean, same: Boolean, size: Dp, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = LogicMixTokens.radii.small
    val gold = LogicMixTokens.colors.gold
    val border = when { selected -> scheme.primary; hinted -> gold; else -> scheme.primary.copy(alpha = 0.4f) }
    Box(
        Modifier
            .padding(2.dp)
            .width(size - 4.dp).height(size - 4.dp)
            .clip(shape)
            .background(if (selected || same) scheme.primary.copy(alpha = 0.25f) else if (LogicMixTokens.colors.isDark) Color(0xFF1E3366) else Color.White)
            .border(BorderStroke(if (selected || hinted) 2.5.dp else 1.dp, border), shape)
            .semantics { role = Role.Button; contentDescription = CryptRules.letter(sym) + (digit?.let { " = $it" } ?: "") }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(CryptRules.letter(sym), style = LogicMixTokens.typography.titleMedium, color = scheme.onSurface, maxLines = 1)
            Text(digit?.toString() ?: "·", style = LogicMixTokens.typography.bodySmall, color = if (digit != null) scheme.primary else scheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
