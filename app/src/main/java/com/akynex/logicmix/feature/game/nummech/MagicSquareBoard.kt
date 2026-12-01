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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.audio.LocalUiFeedback
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.game.nummech.MagicAction
import com.akynex.logicmix.domain.game.nummech.MagicGame
import com.akynex.logicmix.domain.game.nummech.MagicInput
import com.akynex.logicmix.domain.game.nummech.MagicRules
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import com.akynex.logicmix.domain.game.nummech.SquareGrid

private val OK_GREEN = Color(0xFF2E9E5B)
private val BAD_RED = Color(0xFFD64545)

/** Magic Squares: a square grid with one extra row and column on the right/bottom for the running line sums. Drawing and hit-test share [SquareGrid]. */
@Composable
internal fun MagicSquareBoard(session: NumMechSession, rev: Int, act: ((NumMechSession) -> Boolean) -> Unit) {
    // the game is a plain object: key it on rev so every accepted move is re-read
    val game = remember(session, rev) { session.typed<MagicAction, MagicGame>().game }
    val def = game.def
    val n = def.n
    val feedback = LocalUiFeedback.current
    val measurer = rememberTextMeasurer()
    val scheme = MaterialTheme.colorScheme
    val dark = LogicMixTokens.colors.isDark
    val gold = LogicMixTokens.colors.gold
    val focus = LocalMechHint.current?.focus.orEmpty()
    var selected by remember(def) { mutableStateOf(-1) }
    var message by remember(def) { mutableStateOf<Int?>(null) }
    var lastMoves by remember(def) { mutableStateOf(game.moves) }
    if (game.moves != lastMoves) { if (game.moves < lastMoves) { message = null }; lastMoves = game.moves }

    // the handler reads the live session on every tap, so it never acts on a stale composition
    val tap = rememberUpdatedState<(Float, Float, Float) -> Unit> { px, py, gridW ->
        val c = SquareGrid.cellAt(n, n, gridW, px, py)
        if (c < 0) { selected = -1; message = null; return@rememberUpdatedState }
        feedback.tap()
        selected = c
        message = if (session.typed<MagicAction, MagicGame>().game.fixed(c)) R.string.nm_cell_fixed else null
    }
    val key = rememberUpdatedState<(Int) -> Unit> { id ->
        val live = session.typed<MagicAction, MagicGame>().game
        when (val p = MagicInput.press(live, selected, id)) {
            MagicInput.Press.NoCell -> message = R.string.nm_pad_pick_cell
            MagicInput.Press.Fixed -> message = R.string.nm_cell_fixed
            MagicInput.Press.AlreadyEmpty -> message = R.string.nm_ms_err_empty
            is MagicInput.Press.Do -> { message = null; act { it.typed<MagicAction, MagicGame>().act(p.action) } }
        }
    }

    PlayField(game.moves) {
        Text(stringResource(R.string.nm_ms_goal), style = LogicMixTokens.typography.bodyMedium, color = scheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.nm_ms_goal_sum, def.magic), style = LogicMixTokens.typography.titleMedium, color = scheme.primary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.nm_ms_range, n * n), style = LogicMixTokens.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        val msg = message
        Text(
            if (msg != null) stringResource(msg) else stringResource(R.string.nm_ms_pick),
            style = LogicMixTokens.typography.bodyMedium, color = if (msg != null) scheme.error else scheme.onSurface,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        val liveSel = selected
        Canvas(
            Modifier
                .widthIn(max = 420.dp).fillMaxWidth().aspectRatio(1f)
                .pointerInput(def) { detectTapGestures { o -> tap.value(o.x, o.y, size.width * n / (n + 1f)) } },
        ) {
            val gridW = size.width * n / (n + 1f)
            val s = SquareGrid.cell(gridW, n)
            val inset = s * 0.05f
            val corner = CornerRadius(s * 0.16f)
            for (c in 0 until n * n) {
                val x = (c % n) * s; val y = (c / n) * s
                val fixed = game.fixed(c)
                val fill = when { fixed -> scheme.primary.copy(alpha = if (dark) 0.35f else 0.2f); dark -> Color(0xFF1E3366); else -> Color.White }
                drawRoundRect(fill, Offset(x + inset, y + inset), Size(s - 2 * inset, s - 2 * inset), corner)
                drawRoundRect(scheme.primary.copy(alpha = 0.45f), Offset(x + inset, y + inset), Size(s - 2 * inset, s - 2 * inset), corner, style = Stroke(1.5f))
                if (c in focus) drawRoundRect(gold, Offset(x + inset, y + inset), Size(s - 2 * inset, s - 2 * inset), corner, style = Stroke(s * 0.07f))
                if (c == liveSel) drawRoundRect(scheme.primary, Offset(x + inset, y + inset), Size(s - 2 * inset, s - 2 * inset), corner, style = Stroke(s * 0.09f))
                val v = game.cells[c]
                if (v != 0) cellText(measurer, v.toString(), x + s / 2, y + s / 2, s * 0.42f, if (fixed) scheme.onSurface else scheme.primary, fixed, s * 0.8f)
            }
            // running sums: neutral while a line is unfinished, green/red only when it is complete
            fun sumColour(done: Boolean, sum: Int) = if (!done) scheme.onSurfaceVariant.copy(alpha = 0.7f) else if (sum == def.magic) OK_GREEN else BAD_RED
            for (r in 0 until n) {
                val cells = (0 until n).map { r * n + it }
                val sum = cells.sumOf { game.cells[it] }
                cellText(measurer, sum.toString(), gridW + s / 2, r * s + s / 2, s * 0.3f, sumColour(cells.none { game.cells[it] == 0 }, sum), false, s * 0.9f)
            }
            for (c in 0 until n) {
                val cells = (0 until n).map { it * n + c }
                val sum = cells.sumOf { game.cells[it] }
                cellText(measurer, sum.toString(), c * s + s / 2, gridW + s / 2, s * 0.3f, sumColour(cells.none { game.cells[it] == 0 }, sum), false, s * 0.9f)
            }
            val diag = (0 until n).map { it * n + it }
            val dSum = diag.sumOf { game.cells[it] }
            cellText(measurer, dSum.toString(), gridW + s / 2, gridW + s / 2, s * 0.3f, sumColour(diag.none { game.cells[it] == 0 }, dSum), false, s * 0.9f)
        }
        val free = game.tiles().toSet()
        val keys = (1..n * n).map { PadKey(it, it.toString(), enabled = it in free) } + PadKey(0, "⌫", accent = true, description = stringResource(R.string.nm_pad_clear))
        KeyPad(keys, perRow = when (n) { 3 -> 5; 4 -> 6; else -> 9 }) { key.value(it) }
    }
}
