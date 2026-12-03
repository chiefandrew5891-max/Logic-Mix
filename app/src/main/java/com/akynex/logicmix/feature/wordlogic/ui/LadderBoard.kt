package com.akynex.logicmix.feature.wordlogic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LetterLayouts
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.wordlogic.mech.LadderAction
import com.akynex.logicmix.domain.wordlogic.mech.LadderState
import com.akynex.logicmix.domain.wordlogic.mech.WordLadderPuzzle
import com.akynex.logicmix.domain.wordlogic.play.LadderKeys
import com.akynex.logicmix.domain.wordlogic.play.WordGame
import com.akynex.logicmix.domain.wordlogic.text.TextRules
import com.akynex.logicmix.feature.game.ActionButton

/**
 * Word Ladders (№56). The accepted words form the vertical ladder; the active row is an input buffer (the only local
 * state) that is sent as a [LadderAction.Append] on confirmation. Any dictionary route is accepted by the rules.
 */
@Composable
fun LadderBoard(game: WordGame, ui: WordMechanicUi, io: BoardIo) {
    val p = game.puzzle as WordLadderPuzzle
    val s = game.state as LadderState
    val lang = p.language
    val last = s.chain.last()
    val solved = game.solved
    val key = p.id + ":" + s.chain.size
    var draft by rememberSaveable(key) { mutableStateOf(last) }
    var position by rememberSaveable(key) { mutableIntStateOf(0) }
    val lastUnits = remember(last) { TextRules.units(last, lang) }
    val draftUnits = remember(draft, last) { TextRules.units(draft, lang).takeIf { it.size == lastUnits.size } ?: lastUnits }
    val extra = remember(p.id, ui.ladderDictionary) { LadderKeys.extraLetters(p, ui.ladderDictionary, LetterLayouts.alphabet(lang)) }

    Column(verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS), horizontalAlignment = Alignment.CenterHorizontally) {
        SectionTitle(stringResource(R.string.wlm_ladder_start))
        s.chain.forEachIndexed { i, word ->
            val prev = if (i > 0) TextRules.units(s.chain[i - 1], lang) else null
            WordRow(
                TextRules.units(word, lang),
                changed = { idx -> prev != null && prev.getOrNull(idx) != TextRules.units(word, lang)[idx] },
                base = when { i == 0 -> TileState.LOCKED; solved && i == s.chain.lastIndex -> TileState.CONFIRMED; else -> TileState.FILLED },
            )
        }
        if (!solved) {
            val diffs = draftUnits.indices.count { draftUnits[it] != lastUnits[it] }
            WordRow(
                draftUnits, changed = { it < lastUnits.size && draftUnits[it] != lastUnits[it] }, base = TileState.NORMAL,
                selected = position, onTile = { io.tap(); position = it },
            )
            Text(stringResource(R.string.wlm_ladder_steps, s.chain.size - 1), style = LogicMixTokens.typography.labelMedium, color = LogicMixTokens.colors.gold)
            ActionButton(stringResource(R.string.wlm_ladder_confirm), { io.act(LadderAction.Append(draft)) }, filled = true, enabled = diffs > 0)
            WordInputPanel(
                lang, extra,
                onLetter = { letter ->
                    io.tap()
                    draft = LadderKeys.replaceAt(draftUnits, position, letter).joinToString("")
                    if (position < draftUnits.lastIndex) position += 1
                },
                onDelete = {
                    io.tap()
                    draft = LadderKeys.replaceAt(draftUnits, position, lastUnits[position]).joinToString("")
                },
            )
        }
        SectionTitle(stringResource(R.string.wlm_ladder_goal))
        WordRow(TextRules.units(p.end, lang), changed = { false }, base = if (solved) TileState.CONFIRMED else TileState.LOCKED)
    }
}

@Composable
private fun WordRow(units: List<String>, changed: (Int) -> Boolean, base: TileState, selected: Int? = null, onTile: ((Int) -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingXs, Alignment.CenterHorizontally)) {
        units.forEachIndexed { i, u ->
            val state = when {
                selected == i -> TileState.SELECTED
                changed(i) -> TileState.FILLED
                else -> base
            }
            LetterTile(u, state, size = 48.dp, onClick = onTile?.let { f -> { f(i) } })
        }
    }
}
