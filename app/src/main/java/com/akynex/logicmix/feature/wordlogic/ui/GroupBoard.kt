package com.akynex.logicmix.feature.wordlogic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.core.designsystem.hintFrame
import com.akynex.logicmix.domain.wordlogic.mech.SemanticAction
import com.akynex.logicmix.domain.wordlogic.mech.SemanticPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.SemanticState
import com.akynex.logicmix.domain.wordlogic.play.SemanticLayout
import com.akynex.logicmix.domain.wordlogic.play.WordGame
import com.akynex.logicmix.feature.game.ActionButton

private val GroupAccents = listOf(Color(0xFFD4A62A), Color(0xFF2FA7A0), Color(0xFF8E6BD8), Color(0xFFE8604C), Color(0xFF4F8FE0), Color(0xFF5BAE5B))

/**
 * Semantic Grouping (№60): select the cards that share a feature and confirm. Accepted groups move out of the pool into a
 * numbered, labelled box (colour + number + label). There is no separate drop area: the rules define a group by its
 * member set, so selection plus Confirm is the whole interaction. The label of a group is only shown once it is found.
 */
@Composable
fun GroupBoard(game: WordGame, io: BoardIo) {
    val p = game.puzzle as SemanticPuzzle
    val s = game.state as SemanticState
    val found = SemanticLayout.found(p, s)
    val remaining = SemanticLayout.remaining(p, s)

    Column(verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingM), horizontalAlignment = Alignment.CenterHorizontally) {
        found.forEach { g ->
            SelectionGroup(g.number, g.label, GroupAccents[(g.number - 1) % GroupAccents.size]) {
                TileFlow { g.words.forEach { WordTile(it, TileState.CONFIRMED) } }
            }
        }
        if (!game.solved) {
            TileFlow {
                remaining.forEach { w ->
                    val st = if (p.n(w) in s.selected) TileState.SELECTED else TileState.NORMAL
                    WordTile(w, st, Modifier.hintFrame("word:${p.n(w)}" in game.focus), onClick = { io.tap(); io.act(SemanticAction.Toggle(w)) })
                }
            }
            Text(stringResource(R.string.wlm_sem_selected, s.selected.size), style = LogicMixTokens.typography.labelMedium)
            TileFlow {
                ActionButton(stringResource(R.string.wlm_sem_confirm), { io.act(SemanticAction.SubmitSelection) }, filled = true, enabled = s.selected.size >= 2)
                ActionButton(stringResource(R.string.wlm_ac_clear), { io.act(SemanticAction.ClearSelection) }, filled = false, enabled = s.selected.isNotEmpty())
            }
            if (s.mistakes > 0) Text(stringResource(R.string.wlm_prv_mistakes, s.mistakes), style = LogicMixTokens.typography.labelMedium, color = LogicMixTokens.colors.gold)
        }
    }
}
