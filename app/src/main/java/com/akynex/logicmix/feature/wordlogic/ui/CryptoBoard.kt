package com.akynex.logicmix.feature.wordlogic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.core.designsystem.hintFrame
import com.akynex.logicmix.domain.wordlogic.mech.CryptogramAction
import com.akynex.logicmix.domain.wordlogic.mech.CryptogramPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.CryptogramState
import com.akynex.logicmix.domain.wordlogic.play.CryptoLayout
import com.akynex.logicmix.domain.wordlogic.play.CryptoUnit
import com.akynex.logicmix.domain.wordlogic.play.WordGame
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/**
 * Cryptograms (№58): the encrypted phrase as letter cells grouped by word (a word is never split across lines). Selecting
 * any cell highlights every occurrence of that cipher letter; a guess is applied to all of them by the rules.
 * Visually unrelated to Ancient Cipher (real letters, a phrase, no rune legend).
 */
@Composable
fun CryptoBoard(game: WordGame, io: BoardIo) {
    val p = game.puzzle as CryptogramPuzzle
    val s = game.state as CryptogramState
    val words = remember(p.id) { CryptoLayout.words(p) }
    val solved = game.solved
    val lang = p.language
    val focus = game.focus

    Column(verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingM), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val longest = words.maxOfOrNull { it.size } ?: 1
            val cell = ((maxWidth - 2.dp * (longest - 1)) / longest).coerceIn(22.dp, 38.dp)
            TileFlow(horizontal = Arrangement.spacedBy(LogicMixTokens.spacingM, Alignment.CenterHorizontally)) {
                words.forEach { word ->
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Top) {
                        word.forEach { u -> UnitCell(u, s, p, cell, solved, "cipher:${u.unit}" in focus) { io.tap(); io.act(CryptogramAction.Select(if (s.selected == u.unit) null else u.unit)) } }
                    }
                }
            }
        }

        if (!solved) {
            SectionTitle(stringResource(R.string.wlm_cry_letters))
            val usedBy = s.guesses.entries.associate { it.value to it.key }
            TileFlow {
                p.alphabet.sorted().forEach { letter ->
                    val owner = usedBy[letter]
                    val state = when {
                        s.selected != null && owner == s.selected -> TileState.SELECTED
                        owner != null -> TileState.FILLED
                        else -> TileState.NORMAL
                    }
                    LetterTile(letter, state, size = 40.dp, onClick = { io.act(CryptogramAction.GuessSelected(letter)) })
                }
                val sel = s.selected
                if (sel != null && sel !in p.givens && s.guesses[sel] != null) {
                    TileBox(TileState.NORMAL, Modifier.size(width = 76.dp, height = 40.dp), onClick = { io.act(CryptogramAction.Clear(sel)) }) { color ->
                        Text(stringResource(R.string.wlm_ac_clear), color = color, style = LogicMixTokens.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitCell(u: CryptoUnit, s: CryptogramState, p: CryptogramPuzzle, size: Dp, solved: Boolean, marked: Boolean, onSelect: () -> Unit) {
    if (!u.isLetter) {
        Text(u.unit, style = LogicMixTokens.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(width = size * 0.6f, height = size * 1.7f))
        return
    }
    val guess = s.guesses[u.unit]
    val state = when {
        solved -> TileState.CONFIRMED
        u.unit in p.givens -> TileState.LOCKED
        s.selected == u.unit -> TileState.SELECTED
        guess != null -> TileState.FILLED
        else -> TileState.NORMAL
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(TextRules.display(u.unit), style = LogicMixTokens.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f), maxLines = 1)
        AnswerSlot(guess, state, Modifier.hintFrame(marked), size = size, onClick = if (solved) null else onSelect)
    }
}
