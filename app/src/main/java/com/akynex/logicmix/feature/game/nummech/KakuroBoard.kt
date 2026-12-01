package com.akynex.logicmix.feature.game.nummech

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.audio.LocalUiFeedback
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.game.nummech.KakuroAction
import com.akynex.logicmix.domain.game.nummech.KakuroGame
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import com.akynex.logicmix.domain.game.nummech.SquareGrid

private val CLUE_DARK = Color(0xFF263253)
private val CLUE_DARK_LIGHT_THEME = Color(0xFF4A5680)
private val DUP_RED = Color(0xFFD64545)

/** Kakuro. Square cells (drawing and hit-test share [SquareGrid]); a selected cell softly highlights only its own horizontal and vertical groups. */
@Composable
internal fun KakuroBoard(session: NumMechSession, rev: Int, act: ((NumMechSession) -> Boolean) -> Unit) {
    // the session is a mutable object with a constant reference: `rev` is the only signal that it changed, so the game is keyed on it
    val game = remember(session, rev) { session.typed<KakuroAction, KakuroGame>().game }
    val def = game.def
    val feedback = LocalUiFeedback.current
    val measurer = rememberTextMeasurer()
    val scheme = MaterialTheme.colorScheme
    val dark = LogicMixTokens.colors.isDark
    val gold = LogicMixTokens.colors.gold
    val focus = LocalMechHint.current?.focus.orEmpty()
    var selected by remember(def) { mutableStateOf(-1) }
    var message by remember(def) { mutableStateOf<Int?>(null) }
    var lastMoves by remember(def) { mutableStateOf(game.moves) }
    if (game.moves != lastMoves) { if (game.moves < lastMoves) message = null; lastMoves = game.moves }

    val tap = rememberUpdatedState<(Float, Float, Float) -> Unit> { px, py, width ->
        val c = SquareGrid.cellAt(def.w, def.h, width, px, py)
        if (c < 0) { selected = -1; message = null; return@rememberUpdatedState }
        feedback.tap()
        if (def.white[c]) { selected = c; message = null } else { selected = -1; message = R.string.nm_kk_err_clue }
    }
    val key = rememberUpdatedState<(Int) -> Unit> { id ->
        val sel = selected
        val live = session.typed<KakuroAction, KakuroGame>().game
        when {
            sel < 0 -> message = R.string.nm_pad_pick_cell
            id == 0 -> if (live.v[sel] == 0) message = R.string.nm_kk_err_empty else { message = null; act { it.typed<KakuroAction, KakuroGame>().act(KakuroAction.Clear(sel)) } }
            else -> { message = null; act { it.typed<KakuroAction, KakuroGame>().act(KakuroAction.Enter(sel, id)) } }
        }
    }

    PlayField(game.moves) {
        Text(stringResource(R.string.nm_kk_goal), style = LogicMixTokens.typography.bodyMedium, color = scheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        val dups = game.duplicates()
        val msg = message
        Text(
            when { msg != null -> stringResource(msg); dups.isNotEmpty() -> stringResource(R.string.nm_kk_dup); else -> stringResource(R.string.nm_kk_pick) },
            style = LogicMixTokens.typography.bodySmall, color = if (msg != null || dups.isNotEmpty()) scheme.error else scheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        val liveSel = selected
        val groupCells = if (liveSel >= 0) game.groupsOf(liveSel).flatten().toSet() else emptySet()
        Canvas(
            Modifier
                .widthIn(max = 460.dp).fillMaxWidth().aspectRatio(def.w.toFloat() / def.h)
                .pointerInput(def) { detectTapGestures { o -> tap.value(o.x, o.y, size.width.toFloat()) } },
        ) {
            val s = SquareGrid.cell(size.width, def.w)
            val line = scheme.onSurface.copy(alpha = 0.35f)
            for (c in 0 until def.w * def.h) {
                val x = (c % def.w) * s; val y = (c / def.w) * s
                if (def.white[c]) {
                    val fill = when { c in groupCells -> scheme.primary.copy(alpha = if (dark) 0.28f else 0.16f); dark -> Color(0xFF1E3366); else -> Color.White }
                    drawRect(fill, Offset(x, y), Size(s, s))
                    drawRect(line, Offset(x, y), Size(s, s), style = Stroke(1.2f))
                    val v = game.v[c]
                    if (v != 0) cellText(measurer, v.toString(), x + s / 2, y + s / 2, s * 0.5f, if (c in dups) DUP_RED else scheme.primary, true, s * 0.8f)
                    if (c in focus) drawRect(gold, Offset(x + 1.5f, y + 1.5f), Size(s - 3f, s - 3f), style = Stroke(s * 0.07f))
                    if (c == liveSel) drawRect(scheme.primary, Offset(x + 1.5f, y + 1.5f), Size(s - 3f, s - 3f), style = Stroke(s * 0.1f))
                } else {
                    drawRect(if (dark) CLUE_DARK else CLUE_DARK_LIGHT_THEME, Offset(x, y), Size(s, s))
                    drawRect(line, Offset(x, y), Size(s, s), style = Stroke(1.2f))
                    val r = def.right[c]; val d = def.down[c]
                    if (r > 0 || d > 0) {
                        drawLine(Color.White.copy(alpha = 0.55f), Offset(x, y), Offset(x + s, y + s), 1.5f)
                        // the horizontal clue sits in the upper-right triangle (towards the group on its right), the vertical one in the lower-left (towards the group below)
                        if (r > 0) cellText(measurer, r.toString(), x + s * 0.7f, y + s * 0.3f, s * 0.28f, Color.White, true, s * 0.5f)
                        if (d > 0) cellText(measurer, d.toString(), x + s * 0.3f, y + s * 0.72f, s * 0.28f, Color.White, true, s * 0.5f)
                    }
                }
            }
        }
        val keys = (1..9).map { PadKey(it, it.toString()) } + PadKey(0, "⌫", accent = true, description = stringResource(R.string.nm_pad_clear))
        KeyPad(keys, perRow = 5) { key.value(it) }
    }
}
