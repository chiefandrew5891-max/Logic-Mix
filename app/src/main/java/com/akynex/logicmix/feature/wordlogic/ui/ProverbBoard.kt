package com.akynex.logicmix.feature.wordlogic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.core.designsystem.hintFrame
import com.akynex.logicmix.domain.wordlogic.mech.ProverbAction
import com.akynex.logicmix.domain.wordlogic.mech.ProverbPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.ProverbState
import com.akynex.logicmix.domain.wordlogic.mech.ProverbTask
import com.akynex.logicmix.domain.wordlogic.play.ProverbLayout
import com.akynex.logicmix.domain.wordlogic.play.WordGame
import com.akynex.logicmix.feature.game.ActionButton

/** Instruction string for the concrete task type (the four tasks play differently, so each has its own text). */
fun proverbInstruction(p: ProverbPuzzle): Int = when (p.task) {
    is ProverbTask.FillBlank -> R.string.wlm_inst_prv_fill
    is ProverbTask.OrderWords -> R.string.wlm_inst_prv_order
    is ProverbTask.MatchHalves -> R.string.wlm_inst_prv_match
    is ProverbTask.ByMeaning -> R.string.wlm_inst_prv_meaning
}

/** Proverbs (№59): four distinct interfaces chosen by the task type; all taps, no drag, so no stale gesture callbacks. */
@Composable
fun ProverbBoard(game: WordGame, io: BoardIo) {
    val p = game.puzzle as ProverbPuzzle
    val s = game.state as ProverbState
    Column(verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingM), horizontalAlignment = Alignment.CenterHorizontally) {
        when (val t = p.task) {
            is ProverbTask.FillBlank -> FillBlank(p, t, s, game.solved, io, game.focus)
            is ProverbTask.OrderWords -> OrderWords(p, t, s, game.solved, io, game.focus)
            is ProverbTask.MatchHalves -> MatchHalves(p, t, s, game.solved, io, game.focus)
            is ProverbTask.ByMeaning -> ByMeaning(p, t, s, game.solved, io, game.focus)
        }
        if (s.mistakes > 0 && !game.solved) {
            Text(stringResource(R.string.wlm_prv_mistakes, s.mistakes), style = LogicMixTokens.typography.labelMedium, color = LogicMixTokens.colors.gold)
        }
    }
}

@Composable
private fun FillBlank(p: ProverbPuzzle, t: ProverbTask.FillBlank, s: ProverbState, solved: Boolean, io: BoardIo, focus: Set<String>) {
    val words = p.words()
    TileFlow {
        words.forEachIndexed { i, w ->
            if (i == t.maskedIndex) AnswerSlot(if (solved) s.chosen.firstOrNull() else null, if (solved) TileState.CONFIRMED else TileState.SELECTED, Modifier.widthIn(min = 72.dp).hintFrame("blank" in focus), size = 44.dp)
            else WordTile(w, TileState.LOCKED)
        }
    }
    if (!solved) TileFlow {
        t.options.forEach { o -> WordTile(o, TileState.NORMAL, Modifier.hintFrame("option:$o" in focus), onClick = { io.act(ProverbAction.Choose(o)) }) }
    }
}

@Composable
private fun OrderWords(p: ProverbPuzzle, t: ProverbTask.OrderWords, s: ProverbState, solved: Boolean, io: BoardIo, focus: Set<String>) {
    val tiles = ProverbLayout.tiles(p, t, s)
    SectionTitle(stringResource(R.string.wlm_prv_answer_line))
    TileFlow {
        if (s.chosen.isEmpty()) AnswerSlot(null, TileState.NORMAL, Modifier.widthIn(min = 72.dp))
        s.chosen.forEach { WordTile(it, if (solved) TileState.CONFIRMED else TileState.FILLED) }
    }
    if (!solved) {
        TileFlow {
            tiles.forEach { tile ->
                if (tile.used) WordTile(tile.word, TileState.LOCKED)
                else WordTile(tile.word, TileState.NORMAL, Modifier.hintFrame("word:${tile.word}" in focus), onClick = { io.act(ProverbAction.Place(tile.word)) })
            }
        }
        ActionButton(stringResource(R.string.wlm_prv_remove_last), { io.act(ProverbAction.RemoveLast) }, filled = false, enabled = s.chosen.isNotEmpty())
    }
}

@Composable
private fun MatchHalves(p: ProverbPuzzle, t: ProverbTask.MatchHalves, s: ProverbState, solved: Boolean, io: BoardIo, focus: Set<String>) {
    val pairs = remember(p.id) { ProverbLayout.pairs(p, t) }
    val lefts = remember(p.id) { ProverbLayout.shuffled(p, pairs.map { it.left }, 1) }
    val rights = remember(p.id) { ProverbLayout.shuffled(p, pairs.map { it.right }, 2) }
    var pickedLeft by rememberSaveable(p.id) { mutableStateOf<String?>(null) }
    val doneRights = pairs.filter { it.left in s.matched }.map { it.right }.toSet()
    val lang = p.language
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingM)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS)) {
            lefts.forEach { l ->
                val st = when {
                    l in s.matched -> TileState.CONFIRMED
                    l == pickedLeft -> TileState.SELECTED
                    else -> TileState.NORMAL
                }
                WordTile(ProverbLayout.show(lang, l), st, Modifier.fillMaxWidth().hintFrame("left:$l" in focus), onClick = if (solved || l in s.matched) null else { { io.tap(); pickedLeft = if (pickedLeft == l) null else l } })
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS)) {
            rights.forEach { r ->
                val st = if (r in doneRights) TileState.CONFIRMED else TileState.NORMAL
                WordTile(ProverbLayout.show(lang, r), st, Modifier.fillMaxWidth().hintFrame("right:$r" in focus), onClick = if (solved || r in doneRights) null else {
                    {
                        val l = pickedLeft
                        if (l != null) { io.act(ProverbAction.Match(l, r)); pickedLeft = null }
                    }
                })
            }
        }
    }
}

@Composable
private fun ByMeaning(p: ProverbPuzzle, t: ProverbTask.ByMeaning, s: ProverbState, solved: Boolean, io: BoardIo, focus: Set<String>) {
    Text(
        p.entry.meaning, style = LogicMixTokens.typography.titleMedium, textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.fillMaxWidth().padding(LogicMixTokens.spacingS),
    )
    Column(verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS)) {
        t.options.forEach { o ->
            val picked = solved && s.chosen.firstOrNull() == o
            WordTile(o, if (picked) TileState.CONFIRMED else if (solved) TileState.LOCKED else TileState.NORMAL, Modifier.fillMaxWidth().hintFrame("option:$o" in focus), onClick = if (solved) null else { { io.act(ProverbAction.Choose(o)) } })
        }
    }
}
