package com.akynex.logicmix.feature.game.nummech

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.audio.LocalUiFeedback
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.game.nummech.MazeDef
import com.akynex.logicmix.domain.game.nummech.MazeGame
import com.akynex.logicmix.domain.game.nummech.MazeKind
import com.akynex.logicmix.domain.game.nummech.MazeHitTest
import com.akynex.logicmix.domain.game.nummech.MazeStep
import com.akynex.logicmix.domain.game.nummech.rejection
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import kotlinx.coroutines.launch
import kotlin.math.hypot

private val PathBlue = Color(0xFF2E9BEA)
private val GoldCell = Color(0xFFFFC83D)
private val StartGreen = Color(0xFF4CB86B)
private val FinishGold = Color(0xFFFFD36B)
private val WallLight = Color(0xFF55607A)
private val WallDark = Color(0xFF2A3350)
private val InkDark = Color(0xFF2B2418)

private fun opSymbol(op: Int) = when (op) { 0 -> "+"; 1 -> "−"; 2 -> "×"; else -> "÷" }

/** Number maze grid: rounded cells, walls, start/finish markers, visited cells and the path line (which stops short of the digits). */
internal fun DrawScope.vectorNumberMaze(
    def: MazeDef, path: List<Int>, head: Float, flashCell: Int, flash: Float, dark: Boolean, measurer: TextMeasurer,
    startLabel: String, finishLabel: String, focusCell: Int,
) {
    val n = def.n
    val cell = size.width / n
    val pad = cell * 0.05f
    val visited = path.toSet()
    val cur = path.last()
    fun centre(c: Int) = Offset((c % n + 0.5f) * cell, (c / n + 0.5f) * cell)
    val textCol = if (dark) Color(0xFFF2F4FF) else InkDark
    val digit = TextStyle(fontSize = (cell * 0.36f).toSp(), fontWeight = FontWeight.Bold)
    for (c in 0 until n * n) {
        val tl = Offset((c % n) * cell + pad, (c / n) * cell + pad)
        val sz = Size(cell - 2 * pad, cell - 2 * pad)
        val rr = CornerRadius(cell * 0.18f)
        when {
            c in def.walls -> {
                drawRoundRect(WallDark, tl, sz, rr)
                drawRoundRect(WallLight, Offset(tl.x + cell * 0.07f, tl.y + cell * 0.07f), Size(sz.width - cell * 0.14f, sz.height - cell * 0.14f), rr, style = Stroke(cell * 0.03f))
                drawLine(WallLight, Offset(tl.x + cell * 0.2f, tl.y + sz.height - cell * 0.2f), Offset(tl.x + sz.width - cell * 0.2f, tl.y + cell * 0.2f), cell * 0.04f, StrokeCap.Round)
            }
            c == def.start -> drawRoundRect(StartGreen, tl, sz, rr)
            c == def.finish -> drawRoundRect(FinishGold, tl, sz, rr)
            else -> {
                val base = if (dark) Color(0xFF263D70) else Color(0xFFFFF5DD)
                drawRoundRect(if (c == cur) GoldCell else if (c in visited) (if (dark) Color(0xFF2F5F96) else Color(0xFFCDE6FA)) else base, tl, sz, rr)
                drawRoundRect(if (dark) Color(0xFF6C86C0) else Color(0xFFB59A5C), tl, sz, rr, style = Stroke(cell * 0.025f))
            }
        }
        if (c == flashCell && flash > 0f) drawRoundRect(Color(0xFFE5484D).copy(alpha = flash * 0.7f), tl, sz, rr)
    }
    // path line between digit zones, last segment grows with [head]
    for (i in 1 until path.size) {
        val a = centre(path[i - 1]); val b = centre(path[i])
        val t = if (i == path.size - 1) head else 1f
        val len = hypot(b.x - a.x, b.y - a.y)
        val ux = (b.x - a.x) / len; val uy = (b.y - a.y) / len
        val s = Offset(a.x + ux * cell * 0.34f, a.y + uy * cell * 0.34f)
        val e = Offset(a.x + (b.x - a.x) * t - ux * cell * 0.34f * t, a.y + (b.y - a.y) * t - uy * cell * 0.34f * t)
        if (t > 0.05f) drawLine(PathBlue.copy(alpha = 0.9f), s, e, cell * 0.12f, StrokeCap.Round)
    }
    for (c in 0 until n * n) {
        if (c in def.walls) continue
        val ctr = centre(c)
        when (c) {
            def.start -> {
                val p = Path().apply { moveTo(ctr.x - cell * 0.1f, ctr.y - cell * 0.28f); lineTo(ctr.x + cell * 0.16f, ctr.y - cell * 0.12f); lineTo(ctr.x - cell * 0.1f, ctr.y + cell * 0.04f); close() }
                drawPath(p, Color.White)
                centredText(measurer, startLabel, ctr.x, ctr.y + cell * 0.26f, TextStyle(fontSize = (cell * 0.2f).toSp(), fontWeight = FontWeight.Bold), Color.White, cell * 0.9f)
            }
            def.finish -> {
                drawLine(Color(0xFF5E3F1E), Offset(ctr.x - cell * 0.12f, ctr.y + cell * 0.08f), Offset(ctr.x - cell * 0.12f, ctr.y - cell * 0.32f), cell * 0.05f, StrokeCap.Round)
                val p = Path().apply { moveTo(ctr.x - cell * 0.12f, ctr.y - cell * 0.32f); lineTo(ctr.x + cell * 0.24f, ctr.y - cell * 0.2f); lineTo(ctr.x - cell * 0.12f, ctr.y - cell * 0.08f); close() }
                drawPath(p, Color(0xFFD9382C))
                centredText(measurer, finishLabel, ctr.x, ctr.y + cell * 0.26f, TextStyle(fontSize = (cell * 0.2f).toSp(), fontWeight = FontWeight.Bold), InkDark, cell * 0.9f)
            }
            else -> {
                val v = def.vals[c]
                val label = if (def.kind == MazeKind.ARITH) opSymbol(def.ops[c]) + v else v.toString()
                centredText(measurer, label, ctr.x, ctr.y + cell * 0.01f, digit, if (c == cur) InkDark else textCol, cell * 0.86f)
            }
        }
    }
    if (focusCell in 0 until n * n) {
        val tl = Offset((focusCell % n) * cell + pad, (focusCell / n) * cell + pad)
        drawRoundRect(Color(0xFF9B6BFF), tl, Size(cell - 2 * pad, cell - 2 * pad), CornerRadius(cell * 0.18f), style = Stroke(cell * 0.07f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(cell * 0.14f, cell * 0.1f))))
    }
    // current position marker
    val cc = centre(cur)
    drawCircle(Color.White, cell * 0.11f, Offset(cc.x, cc.y - cell * 0.34f))
    drawCircle(PathBlue, cell * 0.11f, Offset(cc.x, cc.y - cell * 0.34f), style = Stroke(cell * 0.04f))
}

@Composable
internal fun NumberMazeBoard(session: NumMechSession, rev: Int, act: ((NumMechSession) -> Boolean) -> Unit) {
    val game = session.typed<MazeStep, MazeGame>().game
    val def = game.def
    val dark = LogicMixTokens.colors.isDark
    val measurer = rememberTextMeasurer()
    val feedback = LocalUiFeedback.current
    val scope = rememberCoroutineScope()

    val head = remember(def) { Animatable(1f) }
    var message by remember(def) { mutableStateOf<Int?>(null) }
    val flash = remember { Animatable(0f) }
    var flashCell by remember { mutableStateOf(-1) }
    var lastLen by remember(def) { mutableStateOf(game.path.size) }

    LaunchedEffect(game.path) {
        // only a forward step is animated; undo, reset and restore redraw the path at once
        if (game.path.size == lastLen + 1) { head.snapTo(0f); head.animateTo(1f, tween(160)) } else head.snapTo(1f)
        lastLen = game.path.size
        if (game.path.size <= 1 || message != null && game.path.size < lastLen) message = null
    }

    val step = rememberUpdatedState<(Int, Boolean) -> Unit> { cell, silent ->
        // the rejection reason is derived from the live session, never from a possibly stale composition
        val live = session.typed<MazeStep, MazeGame>().game
        val why = live.rejection(cell)
        if (why == null) {
            message = null
            act { s -> s.typed<MazeStep, MazeGame>().act(MazeStep(cell)) }
        } else if (!silent) {
            message = mazeRejectRes(why)
            flashCell = cell; scope.launch { flash.snapTo(1f); flash.animateTo(0f, tween(450)) }
            act { false }
        }
    }
    var lastDrag by remember { mutableStateOf(-1) }

    val intro = stringResource(R.string.nm_mz_path_intro)
    val rule = when (def.kind) {
        MazeKind.SUM -> stringResource(R.string.nm_mz_rule_sum, def.target)
        MazeKind.INC -> intro + " " + stringResource(R.string.nm_mz_rule_inc)
        MazeKind.PARITY -> intro + " " + stringResource(R.string.nm_mz_rule_parity)
        MazeKind.MULT -> intro + " " + stringResource(R.string.nm_mz_rule_mult)
        MazeKind.ARITH -> intro + " " + stringResource(R.string.nm_mz_rule_arith, def.startValue, def.target)
    }
    val st = game.state
    val status = when (def.kind) {
        MazeKind.SUM -> stringResource(R.string.nm_mz_state_sum, st, def.target)
        MazeKind.INC -> if (game.path.size > 1) stringResource(R.string.nm_mz_state_last, st) else null
        MazeKind.PARITY -> stringResource(if (st == 0) R.string.nm_mz_state_even else R.string.nm_mz_state_odd)
        MazeKind.MULT -> if (st > 0) stringResource(R.string.nm_mz_state_last, st) else null
        MazeKind.ARITH -> stringResource(R.string.nm_mz_state_value, st, def.target)
    }
    val route = game.path.drop(1).filter { it != def.finish }.joinToString(" → ") { c -> if (def.kind == MazeKind.ARITH) opSymbol(def.ops[c]) + def.vals[c] else def.vals[c].toString() }
    val startLabel = stringResource(R.string.nm_mz_start)
    val finishLabel = stringResource(R.string.nm_mz_finish)
    val focus = LocalMechHint.current?.focus?.firstOrNull() ?: -1
    val msg = message

    PlayField(game.moves) {
        Text(rule, style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (status != null) Text(status, style = LogicMixTokens.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        val h = head.value; val fl = flash.value; val fc = flashCell
        Canvas(
            Modifier
                .widthIn(max = 480.dp).fillMaxWidth().aspectRatio(1f)
                .pointerInput(def) {
                    detectTapGestures { o ->
                        val c = MazeHitTest.cellAt(def.n, o.x, o.y, size.width.toFloat())
                        if (c >= 0 && c != session.typed<MazeStep, MazeGame>().game.path.last()) { feedback.tap(); step.value(c, false) }
                    }
                }
                .pointerInput(def) {
                    detectDragGestures(onDragStart = { lastDrag = -1 }) { change, _ ->
                        val c = MazeHitTest.cellAt(def.n, change.position.x, change.position.y, size.width.toFloat())
                        if (c >= 0 && c != lastDrag) {
                            lastDrag = c
                            if (c != session.typed<MazeStep, MazeGame>().game.path.last()) step.value(c, true)
                        }
                    }
                },
        ) {
            vectorNumberMaze(def, game.path, h, fc, fl, dark, measurer, startLabel, finishLabel, focus)
        }
        if (msg != null) Text(stringResource(msg), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (route.isNotEmpty()) Text(stringResource(R.string.nm_mz_route, route), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.nm_mz_legend), style = LogicMixTokens.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
