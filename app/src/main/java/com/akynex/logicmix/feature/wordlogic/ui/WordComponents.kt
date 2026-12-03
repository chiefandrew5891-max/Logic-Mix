package com.akynex.logicmix.feature.wordlogic.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.LetterKeyboard
import com.akynex.logicmix.core.designsystem.LetterLayouts
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.core.designsystem.WordSafeText
import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.play.GlyphGeometry
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/** Hooks every board uses: [act] sends a domain action to the game, [tap] plays the selection sound for UI-only taps. */
@Immutable
class BoardIo(val act: (Any) -> Unit, val tap: () -> Unit)

/** Visual states shared by every tile; each state also changes border weight so colour is never the only cue. */
enum class TileState { NORMAL, SELECTED, FILLED, CONFIRMED, ERROR, LOCKED }

private class TileColors(val background: Color, val border: Color, val content: Color, val borderWidth: Dp)

@Composable
private fun tileColors(state: TileState): TileColors {
    val scheme = MaterialTheme.colorScheme
    val colors = LogicMixTokens.colors
    val target = when (state) {
        TileState.NORMAL -> TileColors(scheme.surface.copy(alpha = 0.55f), colors.cardBorder, scheme.onSurface, 1.dp)
        TileState.SELECTED -> TileColors(scheme.primary.copy(alpha = 0.22f), colors.gold, scheme.onSurface, 3.dp)
        TileState.FILLED -> TileColors(scheme.secondary.copy(alpha = 0.16f), scheme.secondary, scheme.onSurface, 1.5.dp)
        TileState.CONFIRMED -> TileColors(colors.success.copy(alpha = 0.2f), colors.success, scheme.onSurface, 2.dp)
        TileState.ERROR -> TileColors(scheme.error.copy(alpha = 0.18f), scheme.error, scheme.onSurface, 2.5.dp)
        TileState.LOCKED -> TileColors(scheme.onSurface.copy(alpha = 0.07f), scheme.onSurface.copy(alpha = 0.35f), scheme.onSurface.copy(alpha = 0.75f), 1.dp)
    }
    return TileColors(
        animateColorAsState(target.background, label = "tileBg").value,
        animateColorAsState(target.border, label = "tileBorder").value,
        target.content,
        target.borderWidth,
    )
}

@Composable
private fun stateLabel(state: TileState): String? = when (state) {
    TileState.SELECTED -> stringResource(R.string.wlm_state_selected)
    TileState.CONFIRMED -> stringResource(R.string.wlm_state_confirmed)
    TileState.ERROR -> stringResource(R.string.wlm_state_error)
    TileState.LOCKED -> stringResource(R.string.wlm_state_locked)
    else -> null
}

/** The one rounded tile all Word Logic boards are made of (letters, symbols, words, slots). */
@Composable
fun TileBox(
    state: TileState,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    description: String? = null,
    content: @Composable BoxScope.(Color) -> Unit,
) {
    val c = tileColors(state)
    val shape = LogicMixTokens.radii.medium
    val scale = animateFloatAsState(if (state == TileState.SELECTED) 1.04f else 1f, label = "tileScale").value
    val label = stateLabel(state)
    val clickable = onClick != null && state != TileState.LOCKED
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(c.background)
            .border(c.borderWidth, c.border, shape)
            .then(if (clickable) Modifier.clickable(role = Role.Button, onClick = onClick!!) else Modifier)
            .semantics {
                if (description != null) contentDescription = description
                if (label != null) stateDescription = label
            },
        contentAlignment = Alignment.Center,
    ) { content(c.content) }
}

/** A single letter (keyboard-style tile or answer cell). */
@Composable
fun LetterTile(letter: String, state: TileState, modifier: Modifier = Modifier, size: Dp = 44.dp, onClick: (() -> Unit)? = null) {
    TileBox(state, modifier.size(size), onClick) { color ->
        Text(
            TextRules.display(letter), color = color, textAlign = TextAlign.Center, maxLines = 1,
            style = LogicMixTokens.typography.titleLarge.copy(fontSize = (size.value * 0.5f).sp),
        )
    }
}

/** An empty or filled place for one answer unit; [number] is an optional small index shown in the corner. */
@Composable
fun AnswerSlot(text: String?, state: TileState, modifier: Modifier = Modifier, size: Dp = 44.dp, onClick: (() -> Unit)? = null) {
    TileBox(state, modifier.size(size), onClick) { color ->
        if (text != null) Text(
            TextRules.display(text), color = color, textAlign = TextAlign.Center, maxLines = 1,
            style = LogicMixTokens.typography.titleLarge.copy(fontSize = (size.value * 0.5f).sp),
        )
    }
}

/** A tile holding a whole word or phrase; whole words wrap, they are never broken inside. */
@Composable
fun WordTile(text: String, state: TileState, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    TileBox(state, modifier.defaultMinSize(minHeight = LogicMixTokens.minTouchTarget), onClick) { color ->
        WordSafeText(
            text, Modifier.padding(horizontal = LogicMixTokens.spacingM, vertical = LogicMixTokens.spacingS),
            style = LogicMixTokens.typography.titleMedium, color = color, maxLines = 3, textAlign = TextAlign.Center,
        )
    }
}

/** An invented rune, drawn on a canvas from its polyline description (no font glyphs, no bitmaps). */
@Composable
fun GlyphCanvas(vector: String, color: Color, modifier: Modifier = Modifier, stroke: Dp = 3.dp) {
    val shape = remember(vector) { GlyphGeometry.parse(vector) }
    val ring = color.copy(alpha = 0.18f)
    Canvas(modifier) {
        val side = size.minDimension
        val pad = side * 0.2f
        val inner = side - 2 * pad
        val left = (size.width - side) / 2f + pad
        val top = (size.height - side) / 2f + pad
        fun at(p: Pair<Float, Float>) = Offset(left + p.first / GlyphGeometry.GRID * inner, top + p.second / GlyphGeometry.GRID * inner)
        val w = stroke.toPx()
        drawCircle(ring, radius = side / 2f - 1.dp.toPx(), style = Stroke(width = 1.dp.toPx()))
        for (line in shape.strokes) {
            val path = Path().apply {
                val first = at(line[0]); moveTo(first.x, first.y)
                for (i in 1 until line.size) { val o = at(line[i]); lineTo(o.x, o.y) }
            }
            drawPath(path, color, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        for (d in shape.dots) drawCircle(color, radius = w * 0.85f, center = at(d))
    }
}

/** A rune on a tile; [number] is the small id used by hints ("sign 3"). */
@Composable
fun SymbolTile(vector: String, state: TileState, modifier: Modifier = Modifier, size: Dp = 52.dp, number: Int? = null, onClick: (() -> Unit)? = null) {
    TileBox(state, modifier.size(size), onClick, description = number?.let { stringResource(R.string.wlm_sign_number, it) }) { color ->
        GlyphCanvas(vector, color, Modifier.size(size))
        if (number != null) Text(
            number.toString(), color = color.copy(alpha = 0.7f), style = LogicMixTokens.typography.labelSmall,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = 1.dp),
        )
    }
}

/** One legend row of the cipher table: rune -> symbol slot. */
@Composable
fun CipherMapping(vector: String, number: Int, symbol: String?, glyphState: TileState, slotState: TileState, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingXs)) {
        SymbolTile(vector, glyphState, size = 48.dp, number = number, onClick = onClick)
        AnswerSlot(symbol, slotState, size = 40.dp, onClick = onClick)
    }
}

/** A box for a group of cards, with a number badge and a text label next to the colour (so colour is never the only cue). */
@Composable
fun SelectionGroup(number: Int, label: String, accent: Color, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = LogicMixTokens.radii.medium
    Column(
        modifier.fillMaxWidth().clip(shape).background(accent.copy(alpha = 0.16f)).border(2.dp, accent, shape).padding(LogicMixTokens.spacingM),
        verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS)) {
            Box(Modifier.size(28.dp).clip(LogicMixTokens.radii.small).background(accent), contentAlignment = Alignment.Center) {
                Text(number.toString(), color = Color.White, style = LogicMixTokens.typography.titleMedium)
            }
            Text(label, color = MaterialTheme.colorScheme.onSurface, style = LogicMixTokens.typography.titleMedium, modifier = Modifier.weight(1f))
        }
        content()
    }
}

/** Letters of the language's keyboard plus the accented letters the puzzle's dictionary needs. */
@Composable
fun WordInputPanel(language: ContentLanguage, extraLetters: List<String>, onLetter: (String) -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val rows = remember(language, extraLetters) {
        LetterLayouts.forLanguage(language) + extraLetters.filter { it.length == 1 }.chunked(10).map { it.joinToString("") }
    }
    LetterKeyboard(rows, { onLetter(it.toString().lowercase()) }, onDelete, modifier, enabled)
}

@Composable
fun PuzzleInstruction(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center, modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun PuzzleActionBar(canUndo: Boolean, onUndo: () -> Unit, onReset: () -> Unit, onHint: () -> Unit, hintsUsed: Int, enabled: Boolean = true) {
    GameToolRow(
        listOf(
            GameTool(stringResource(R.string.wlm_undo), onUndo, enabled && canUndo),
            GameTool(stringResource(R.string.wlm_reset), onReset, enabled),
            GameTool(if (hintsUsed > 0) stringResource(R.string.wlm_hint_with_count, hintsUsed) else stringResource(R.string.cat_hint), onHint, enabled),
        ),
    )
}

/** Wrapping row of tiles/words; whole items move to the next line, never part of an item. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TileFlow(modifier: Modifier = Modifier, horizontal: Arrangement.Horizontal = Arrangement.spacedBy(LogicMixTokens.spacingS, Alignment.CenterHorizontally), content: @Composable () -> Unit) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = horizontal, verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS)) { content() }
}
