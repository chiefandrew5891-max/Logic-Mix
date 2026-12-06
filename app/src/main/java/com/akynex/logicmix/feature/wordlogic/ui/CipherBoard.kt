package com.akynex.logicmix.feature.wordlogic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.core.designsystem.hintFrame
import com.akynex.logicmix.domain.wordlogic.mech.AncientCipherPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.AncientCipherState
import com.akynex.logicmix.domain.wordlogic.mech.CipherAction
import com.akynex.logicmix.domain.wordlogic.mech.CipherClue
import com.akynex.logicmix.domain.wordlogic.mech.Glyph
import com.akynex.logicmix.domain.wordlogic.play.WordGame

/**
 * Ancient Cipher (№49): invented runes drawn on a canvas, a legend table the player fills in, and a symbol pad.
 * Every tap becomes a [CipherAction]; the board shows only [AncientCipherState], nothing is kept locally.
 */
@Composable
fun CipherBoard(game: WordGame, io: BoardIo) {
    val p = game.puzzle as AncientCipherPuzzle
    val s = game.state as AncientCipherState
    val solved = game.solved
    val byId = p.glyphs.associateBy { it.id }
    val focus = game.focus

    fun slotState(g: Glyph): TileState = when {
        solved -> TileState.CONFIRMED
        g.id in p.revealed -> TileState.LOCKED
        s.selected == g.id -> TileState.SELECTED
        s.assignment[g.id] != null -> TileState.FILLED
        else -> TileState.NORMAL
    }
    fun glyphState(g: Glyph) = if (solved) TileState.CONFIRMED else if (s.selected == g.id) TileState.SELECTED else if (g.id in p.revealed) TileState.LOCKED else TileState.NORMAL
    fun select(g: Glyph) { io.tap(); io.act(CipherAction.Select(if (s.selected == g.id) null else g.id)) }

    Column(verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingM)) {
        SectionTitle(stringResource(R.string.wlm_ac_message))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val n = p.message.size.coerceAtLeast(1)
            val cell = ((maxWidth - LogicMixTokens.spacingS * (n - 1)) / n).coerceIn(30.dp, 56.dp)
            TileFlow {
                p.message.forEach { id ->
                    val g = byId.getValue(id)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingXs)) {
                        SymbolTile(g.vector, glyphState(g), Modifier.hintFrame("glyph:${g.id}" in focus), size = cell, onClick = if (solved) null else ({ select(g) }))
                        AnswerSlot(s.assignment[id], slotState(g), size = cell * 0.8f, onClick = if (solved) null else ({ select(g) }))
                    }
                }
            }
        }

        if (p.clues.isNotEmpty()) {
            SectionTitle(stringResource(R.string.wlm_ac_clues))
            Column(verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS)) {
                p.clues.forEach { clue -> ClueRow(p, s, clue, byId) }
            }
        }

        SectionTitle(stringResource(R.string.wlm_ac_legend))
        TileFlow {
            p.glyphs.forEach { g ->
                CipherMapping(g.vector, g.id, s.assignment[g.id], glyphState(g), slotState(g), onClick = { if (!solved) select(g) })
            }
        }

        if (!solved) {
            SectionTitle(stringResource(R.string.wlm_ac_symbols))
            val usedBy = s.assignment.entries.associate { it.value to it.key }
            TileFlow {
                p.symbols.forEach { sym ->
                    val owner = usedBy[sym]
                    val state = when {
                        s.selected != null && owner == s.selected -> TileState.SELECTED
                        owner != null -> TileState.FILLED
                        else -> TileState.NORMAL
                    }
                    AnswerSlot(sym, state, size = 44.dp, onClick = { io.act(CipherAction.AssignSelected(sym)) })
                }
                val sel = s.selected
                if (sel != null && sel !in p.revealed && s.assignment[sel] != null) {
                    TileBox(TileState.NORMAL, Modifier.size(width = 76.dp, height = 44.dp), onClick = { io.act(CipherAction.Clear(sel)) }) { color ->
                        Text(stringResource(R.string.wlm_ac_clear), color = color, style = LogicMixTokens.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(text, style = LogicMixTokens.typography.labelLarge, color = LogicMixTokens.colors.gold, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun ClueRow(p: AncientCipherPuzzle, s: AncientCipherState, clue: CipherClue, byId: Map<Int, Glyph>) {
    val verdict = AncientCipherPuzzle.satisfied(clue, s.assignment, p.symbols)
    val color = when (verdict) {
        true -> LogicMixTokens.colors.success
        false -> MaterialTheme.colorScheme.error
        null -> LogicMixTokens.colors.cardBorder
    }
    val shape = LogicMixTokens.radii.small
    Column(Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.4f)).border(if (verdict == null) 1.dp else 2.dp, color, shape).padding(LogicMixTokens.spacingS)) {
      TileFlow(horizontal = Arrangement.spacedBy(LogicMixTokens.spacingXs, Alignment.CenterHorizontally)) {
        fun rune(id: Int) = byId.getValue(id)
        when (clue) {
            is CipherClue.Anchor -> { Mini(rune(clue.glyph)); Op("="); Sym(clue.symbol) }
            is CipherClue.KnownWord -> {
                clue.glyphs.forEach { Mini(rune(it)) }; Op("="); clue.symbols.forEach { Sym(it) }
            }
            is CipherClue.Order -> { Mini(rune(clue.lower)); Op("<"); Mini(rune(clue.higher)) }
            is CipherClue.Sum -> {
                clue.glyphs.forEachIndexed { i, g -> if (i > 0) Op("+"); Mini(rune(g)) }
                Op("="); Sym(clue.total.toString())
            }
        }
      }
    }
}

@Composable
private fun Mini(g: Glyph) = SymbolTile(g.vector, TileState.NORMAL, size = 36.dp, number = g.id)

@Composable
private fun Sym(text: String) = AnswerSlot(text, TileState.LOCKED, size = 32.dp)

@Composable
private fun Op(text: String) = Text(text, style = LogicMixTokens.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
