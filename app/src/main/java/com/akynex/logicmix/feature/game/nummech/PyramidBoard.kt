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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.audio.LocalUiFeedback
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import com.akynex.logicmix.domain.game.nummech.PyramidAction
import com.akynex.logicmix.domain.game.nummech.PyramidGame
import com.akynex.logicmix.domain.game.nummech.PyramidGeometry
import com.akynex.logicmix.domain.game.nummech.PyramidRules

private const val KEY_BACKSPACE = 10
private const val KEY_OK = 11

/** Number Pyramids. Drawing and hit-test share [PyramidGeometry]; values come from tiles (when the task has an inventory) or from the digit panel. */
@Composable
internal fun PyramidBoard(session: NumMechSession, rev: Int, act: ((NumMechSession) -> Boolean) -> Unit) {
    // the session is a mutable object with a constant reference: `rev` is the only signal that it changed, so the game is keyed on it
    val game = remember(session, rev) { session.typed<PyramidAction, PyramidGame>().game }
    val def = game.def
    val feedback = LocalUiFeedback.current
    val measurer = rememberTextMeasurer()
    val scheme = MaterialTheme.colorScheme
    val dark = LogicMixTokens.colors.isDark
    val gold = LogicMixTokens.colors.gold
    val focus = LocalMechHint.current?.focus.orEmpty()
    var selected by remember(def) { mutableStateOf(-1) }
    var entry by remember(def) { mutableStateOf("") }
    var message by remember(def) { mutableStateOf<Int?>(null) }
    var lastMoves by remember(def) { mutableStateOf(game.moves) }
    if (game.moves != lastMoves) { if (game.moves < lastMoves) message = null; lastMoves = game.moves }

    val tap = rememberUpdatedState<(Float, Float, Float) -> Unit> { px, py, width ->
        val c = PyramidGeometry(def.rows, width).cellAt(px, py)
        if (c < 0) { selected = -1; entry = ""; message = null; return@rememberUpdatedState }
        feedback.tap()
        selected = c; entry = ""
        message = if (c !in def.hidden) R.string.nm_cell_fixed else null
    }
    val key = rememberUpdatedState<(Int) -> Unit> { id ->
        val sel = selected
        val live = session.typed<PyramidAction, PyramidGame>().game
        when {
            sel < 0 -> message = R.string.nm_pad_pick_cell
            sel !in def.hidden -> message = R.string.nm_cell_fixed
            def.useTiles -> {
                message = null
                if (id == 0) act { it.typed<PyramidAction, PyramidGame>().act(PyramidAction.Clear(sel)) }
                else act { it.typed<PyramidAction, PyramidGame>().act(PyramidAction.Put(sel, def.tiles[id - 1], id - 1)) }
            }
            id in 0..9 -> { if (entry.length < 4) entry += id.toString(); message = null }
            id == KEY_BACKSPACE -> {
                if (entry.isNotEmpty()) entry = entry.dropLast(1)
                else if (live.cells[sel] != null) act { it.typed<PyramidAction, PyramidGame>().act(PyramidAction.Clear(sel)) }
            }
            id == KEY_OK -> {
                val v = entry.toIntOrNull()
                if (v == null || v < 1) message = R.string.nm_py_err_value
                else { message = null; entry = ""; act { it.typed<PyramidAction, PyramidGame>().act(PyramidAction.Put(sel, v)) } }
            }
        }
    }

    PlayField(game.moves) {
        Text(stringResource(R.string.nm_py_goal), style = LogicMixTokens.typography.bodyMedium, color = scheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        val msg = message
        val liveSel = selected
        val hintLine = when {
            msg != null -> stringResource(msg)
            liveSel >= 0 && !def.useTiles && entry.isNotEmpty() -> stringResource(R.string.nm_py_typing, entry)
            def.useTiles -> stringResource(R.string.nm_py_tiles)
            else -> stringResource(R.string.nm_py_pick)
        }
        Text(hintLine, style = LogicMixTokens.typography.bodySmall, color = if (msg != null) scheme.error else scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        val ratio = 1f / PyramidGeometry(def.rows, 1f).height
        val related = if (liveSel >= 0) game.related(liveSel) else emptySet()
        Canvas(
            Modifier
                .widthIn(max = 460.dp).fillMaxWidth().aspectRatio(ratio)
                .pointerInput(def) { detectTapGestures { o -> tap.value(o.x, o.y, size.width.toFloat()) } },
        ) {
            val g = PyramidGeometry(def.rows, size.width)
            // links first so the blocks cover their ends
            for ((t, a, b) in PyramidRules.equations(def.rows)) {
                val (tr, tc) = rowCol(t); val (ar, ac) = rowCol(a); val (br, bc) = rowCol(b)
                val from = Offset(g.centerX(tr, tc), g.top(tr) + g.bh)
                for ((r, c) in listOf(ar to ac, br to bc)) drawLine(scheme.primary.copy(alpha = 0.35f), from, Offset(g.centerX(r, c), g.top(r)), 2f, StrokeCap.Round)
            }
            val corner = CornerRadius(g.bh * 0.22f)
            for (r in 0 until def.rows) for (c in 0..r) {
                val i = PyramidRules.idx(r, c)
                val tl = Offset(g.left(r, c), g.top(r)); val sz = Size(g.bw, g.bh)
                val hidden = i in def.hidden
                val fill = when { !hidden -> scheme.primary.copy(alpha = if (dark) 0.35f else 0.2f); dark -> Color(0xFF1E3366); else -> Color.White }
                drawRoundRect(fill, tl, sz, corner)
                drawRoundRect(scheme.primary.copy(alpha = 0.45f), tl, sz, corner, style = Stroke(1.5f))
                if (i in related) drawRoundRect(scheme.primary.copy(alpha = 0.55f), tl, sz, corner, style = Stroke(g.bh * 0.06f))
                if (i in focus) drawRoundRect(gold, tl, sz, corner, style = Stroke(g.bh * 0.08f))
                if (i == liveSel) drawRoundRect(scheme.primary, tl, sz, corner, style = Stroke(g.bh * 0.1f))
                val v = game.cells[i]
                val shown = if (i == liveSel && !def.useTiles && entry.isNotEmpty()) entry else v?.toString()
                if (shown != null) cellText(measurer, shown, tl.x + g.bw / 2, tl.y + g.bh / 2, g.bh * 0.5f, if (hidden) scheme.primary else scheme.onSurface, !hidden, g.bw * 0.86f)
                else cellText(measurer, "?", tl.x + g.bw / 2, tl.y + g.bh / 2, g.bh * 0.42f, scheme.onSurfaceVariant.copy(alpha = 0.5f), false)
            }
        }
        val clear = PadKey(if (def.useTiles) 0 else KEY_BACKSPACE, "⌫", accent = true, description = stringResource(R.string.nm_pad_clear))
        if (def.useTiles) {
            val usedTiles = game.used.values.toSet()
            val keys = def.tiles.mapIndexed { t, v -> PadKey(t + 1, v.toString(), enabled = t !in usedTiles) } + clear
            KeyPad(keys, perRow = 6) { key.value(it) }
        } else {
            val keys = (1..9).map { PadKey(it, it.toString()) } + PadKey(0, "0") + clear + PadKey(KEY_OK, "OK", accent = true, description = stringResource(R.string.nm_pad_ok))
            KeyPad(keys, perRow = 6) { key.value(it) }
        }
    }
}

private fun rowCol(i: Int): Pair<Int, Int> { var r = 0; while ((r + 1) * (r + 2) / 2 <= i) r++; return r to i - r * (r + 1) / 2 }
