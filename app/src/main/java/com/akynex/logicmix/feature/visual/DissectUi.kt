package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.visual.dissect.CutCheck
import com.akynex.logicmix.domain.visual.dissect.DissectGame
import com.akynex.logicmix.domain.visual.dissect.DissectRules
import com.akynex.logicmix.domain.visual.x.Pt
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card
import com.akynex.logicmix.feature.visual.DissectArt.paper
import com.akynex.logicmix.feature.visual.DissectArt.silhouette

private fun areaText(v: Double) = if (kotlin.math.abs(v - Math.rint(v)) < 1e-6) Math.rint(v).toLong().toString() else "%.2f".format(v)

/** Dissection screen content (debug test mode only): how-to, the sheet or the target with the tray, and the tools for the current stage. */
@Composable
internal fun DissectContent(game: DissectGame, vm: VisualViewModel) {
    val puzzle = game.puzzle
    val texture: ImageBitmap = ImageBitmap.imageResource(R.drawable.dissect_paper)
    val ink = MaterialTheme.colorScheme.onBackground
    var selA by remember(puzzle.id, game.state.cuts) { mutableStateOf<Pt?>(null) }
    var selB by remember(puzzle.id, game.state.cuts) { mutableStateOf<Pt?>(null) }
    var selected by remember(puzzle.id) { mutableStateOf<Int?>(null) }
    val pieces = game.state.pieces

    // The piece both points belong to; the first that accepts the chord wins, otherwise the verdict of the first candidate is shown.
    var cutPiece = -1
    var verdict = CutCheck.BAD_POINT
    val a = selA; val b = selB
    if (a != null && b != null && !game.assembling) {
        val cands = pieces.indices.filter { i -> DissectRules.gridPoints(pieces[i], puzzle.divs).let { a in it && b in it } }
        for (i in cands) {
            val c = game.checkCut(i, a, b)
            if (cutPiece < 0 || c == CutCheck.OK) { cutPiece = i; verdict = c }
            if (c == CutCheck.OK) break
        }
        if (cands.isEmpty() && game.cutsLeft <= 0) verdict = CutCheck.LIMIT
    }
    val preview = if (a != null && b != null && !game.assembling) DissectCutPreview(a, b, verdict == CutCheck.OK) else null
    val pick = selected?.takeIf { it in game.free }

    Text(stringResource(R.string.vtm_dissect_v2), style = LogicMixTokens.typography.titleLarge, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    if (!game.solved) {
        Text(
            stringResource(if (game.assembling) R.string.dsc_how_build else R.string.dsc_how_cut),
            style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        if (!game.assembling) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, androidx.compose.ui.Alignment.CenterHorizontally), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(stringResource(R.string.dsc_cuts, game.state.cuts.size, puzzle.maxCuts), color = LogicMixTokens.colors.gold, style = LogicMixTokens.typography.titleMedium)
                Text(stringResource(R.string.dsc_target), color = MaterialTheme.colorScheme.onBackground, style = LogicMixTokens.typography.bodySmall)
                TargetSample(game, ink)
            }
        }
    }
    DissectBoard(
        game = game, texture = texture, ink = ink, selA = selA, selB = selB, preview = preview, selected = pick,
        onCutPoints = { p, q -> selA = p; selB = q },
        onSelect = { selected = it },
        onPickUp = vm::dissectPickUp,
        onDrop = vm::dissectDrop,
    )

    val msg = game.shown?.let { hintText(it, game) } ?: if (game.lastHintFailed) stringResource(R.string.dsc_h_none) else if (preview != null) when (verdict) {
        CutCheck.OK -> stringResource(R.string.dsc_cut_ready)
        CutCheck.TOO_SMALL -> stringResource(R.string.dsc_cut_small)
        CutCheck.SAME_EDGE -> stringResource(R.string.dsc_cut_same)
        CutCheck.LIMIT -> stringResource(R.string.dsc_cut_limit)
        else -> stringResource(R.string.dsc_cut_bad)
    } else if (!game.assembling && !game.canCutMore && !game.solved) stringResource(R.string.dsc_cut_limit) else null
    if (msg != null) Text(msg, style = LogicMixTokens.typography.bodyMedium, color = if (preview != null && verdict != CutCheck.OK) DissectArt.BAD else LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    val hintsLeft = game.hintsUsed < HintPolicy.DEFAULT_MAX
    if (game.solved) {
        Result(game, ink)
        ActionButton(stringResource(R.string.game_next), vm::next, filled = true)
    } else if (!game.assembling) {
        GameToolRow(listOf(
            GameTool(stringResource(R.string.dsc_cut), { if (cutPiece >= 0 && a != null && b != null) vm.dissectCut(cutPiece, a, b) }, enabled = verdict == CutCheck.OK && preview != null),
            GameTool(stringResource(R.string.dsc_clear), { selA = null; selB = null }, enabled = selA != null),
            GameTool(stringResource(R.string.vi_undo), vm::dissectUndo, enabled = game.canUndo && game.state.cuts.isNotEmpty()),
            GameTool(stringResource(R.string.cat_hint), vm::hint, enabled = hintsLeft),
        ))
        ActionButton(stringResource(R.string.dsc_assemble), vm::dissectFinish, filled = true)
    } else {
        val rots = puzzle.rots.toList().sorted()
        fun step(dir: Int) {
            val id = pick ?: return
            val cur = game.state.rotOf(id)
            val i = rots.indexOf(cur).coerceAtLeast(0)
            vm.dissectTurn(id, rots[(i + dir + rots.size) % rots.size], game.state.flipOf(id))
        }
        val tools = mutableListOf(
            GameTool(stringResource(R.string.dsc_turn_left), { step(1) }, enabled = pick != null && rots.size > 1),
            GameTool(stringResource(R.string.vi_rotate), { step(-1) }, enabled = pick != null && rots.size > 1),
        )
        if (puzzle.mirror) tools += GameTool(stringResource(R.string.dsc_flip), { pick?.let { vm.dissectTurn(it, game.state.rotOf(it), !game.state.flipOf(it)) } }, enabled = pick != null)
        tools += GameTool(stringResource(R.string.vi_undo), vm::dissectUndo, enabled = game.canUndo)
        tools += GameTool(stringResource(R.string.cat_hint), vm::hint, enabled = hintsLeft)
        GameToolRow(tools)
        GameToolRow(listOf(
            GameTool(stringResource(R.string.dsc_back), vm::dissectBack),
            GameTool(stringResource(R.string.vi_reset), vm::dissectReset, enabled = game.state.placed.isNotEmpty()),
        ))
    }
}

@Composable
private fun hintText(h: com.akynex.logicmix.domain.visual.x.VxHint, game: DissectGame): String? = when (h.key) {
    "dsc.hint.area" -> stringResource(R.string.dsc_h_area)
    "dsc.hint.point" -> stringResource(R.string.dsc_h_point)
    "dsc.hint.direction" -> stringResource(R.string.dsc_h_dir)
    "dsc.hint.finish" -> stringResource(R.string.dsc_h_finish)
    "dsc.hint.undo" -> stringResource(R.string.dsc_h_undo)
    "dsa.hint.piece" -> stringResource(R.string.dsc_h_piece)
    "dsa.hint.area" -> stringResource(R.string.dsc_h_place)
    "dsa.hint.turn" -> {
        val deg = (h.params.getOrNull(0) ?: 0) * 45
        if ((h.params.getOrNull(1) ?: 0) == 1) stringResource(R.string.dsc_h_flip, deg) else stringResource(R.string.dsc_h_turn, deg)
    }
    "dsa.hint.rethink" -> stringResource(R.string.dsc_h_rethink)
    else -> null
}

/** Small picture of the figure to be built, always visible while cutting. */
@Composable
private fun TargetSample(game: DissectGame, ink: androidx.compose.ui.graphics.Color) {
    val art = remember(game.puzzle.id) { DissectArtCache(game.puzzle, listOf(game.puzzle.source)) }
    Canvas(Modifier.size(64.dp, 48.dp)) {
        val b = art.tb
        val u = DissectArt.fitScale(b.width, b.height, size.width - 8f, size.height - 8f)
        val k = 1f / u
        translate((size.width - b.width * u) / 2 - b.left * u, (size.height + b.height * u) / 2 + b.top * u) {
            scale(u, -u, Offset.Zero) { silhouette(art, ink, k, seams = false) }
        }
    }
}

/** Finish: sheet and the new figure side by side with the cuts used and the shared area. */
@Composable
private fun Result(game: DissectGame, ink: androidx.compose.ui.graphics.Color) {
    val art = remember(game.puzzle.id) { DissectArtCache(game.puzzle, game.state.pieces) }
    val area = areaText(game.puzzle.sourceArea.toDouble())
    Card {
        Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center)
        Text(stringResource(R.string.dsc_done), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Mini(R.string.dsc_sheet, boundsOf = art.sb) { k -> paper(art.sourcePath, art.sb, DissectArt.color(0), null, k) }
            Mini(R.string.dsc_result, boundsOf = art.tb) { k -> silhouette(art, ink, k, seams = false, glow = 1f) }
        }
        Text(stringResource(R.string.dsc_summary, game.state.cuts.size, area), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Mini(label: Int, boundsOf: androidx.compose.ui.geometry.Rect? = null, draw: DrawScope.(Float) -> Unit) {
    androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
        Canvas(Modifier.width(120.dp).height(90.dp)) {
            val b = boundsOf ?: return@Canvas
            val u = DissectArt.fitScale(b.width, b.height, size.width - 16f, size.height - 16f)
            translate((size.width - b.width * u) / 2 - b.left * u, (size.height + b.height * u) / 2 + b.top * u) {
                scale(u, -u, Offset.Zero) { draw(1f / u) }
            }
        }
        Text(stringResource(label), color = MaterialTheme.colorScheme.onSurface, style = LogicMixTokens.typography.bodySmall)
    }
}
