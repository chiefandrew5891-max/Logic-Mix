package com.akynex.logicmix.feature.game.nummech

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** One object lying on a pan: a weight, the object being weighed or a coin. [glow] is drawn behind it. */
internal class PanItem(
    val key: Int, val label: String, val kind: ItemKind,
    val selected: Boolean = false, val dim: Boolean = false, val glow: Boolean = false,
)

/** Maps a signed mass difference to the beam lean in -1..1. Negative: the left pan is heavier and goes down. */
internal fun leanOf(left: Int, right: Int): Float {
    if (left == right) return 0f
    val d = abs(left - right).toFloat() / max(left, right).coerceAtLeast(1)
    val v = 0.4f + 0.6f * d
    return if (left > right) -v else v
}

private const val SCENE_W = 700f
private const val SCENE_H = 300f
private const val K = 0.5f // beam and base share one scale so their hubs match
private const val PIVOT_X = 350f
private const val PIVOT_Y = 80f
private const val KNOB_DX = 354f * K // distance from pivot to the hanging knob of the beam
private const val KNOB_DY = -5f * K
private const val PAN_SIZE = 156f // was 260: pans with chains are 0.6x, beam and base unchanged
private const val PAN_HANG_Y = 0.07f
private const val ITEM_SIZE = 91f // 76 * 1.2
// pan geometry (fractions of PAN_SIZE, see vectorPanFront): the front rim top edge is at 0.795
private const val BOWL_SEAT = 0.83f // visible item bottoms sit just below the rim top, so the rim overlaps their lower edge
private const val SPRITE_FOOT = 0.04f // empty margin under the drawn body inside the item square, as a fraction of its size
private const val MAX_TILT = 10f

private class PanGeo(val topLeftX: Float, val topLeftY: Float)

private fun panGeo(angleDeg: Float, side: Int): PanGeo {
    val a = Math.toRadians(angleDeg.toDouble())
    val x = (if (side == 1) -KNOB_DX else KNOB_DX).toDouble()
    val kx = (x * cos(a) - KNOB_DY * sin(a)).toFloat()
    val ky = (x * sin(a) + KNOB_DY * cos(a)).toFloat()
    return PanGeo(PIVOT_X + kx - PAN_SIZE / 2, PIVOT_Y + ky - PAN_SIZE * PAN_HANG_Y)
}

/** Weights and coins use different packing: coins are flat discs and may overlap far more. */
internal enum class ScaleLayout { WEIGHTS, COINS }

private const val COIN_SPAN = 0.86f // widest coin group, as a fraction of PAN_SIZE

private fun perRow(n: Int, l: ScaleLayout) = when (l) {
    ScaleLayout.WEIGHTS -> when { n <= 2 -> n; n == 3 -> 2; n <= 6 -> 3; n <= 12 -> 5; else -> 7 }
    ScaleLayout.COINS -> when { n <= 5 -> n; n <= 10 -> 5; n <= 21 -> 7; else -> 9 }
}

/** Item size shrinks as a pan fills up; a few weights stay large and ~25 coins still fit. */
private fun itemSize(n: Int, l: ScaleLayout) = when (l) {
    ScaleLayout.WEIGHTS -> when {
        n <= 1 -> ITEM_SIZE; n == 2 -> ITEM_SIZE * 0.95f; n <= 4 -> ITEM_SIZE * 0.8f
        n <= 6 -> ITEM_SIZE * 0.62f; n <= 12 -> 44f; else -> 32f
    }
    ScaleLayout.COINS -> when { n <= 1 -> 80f; n == 2 -> 72f; n == 3 -> 62f; n == 4 -> 54f; n == 5 -> 50f; n <= 10 -> 44f; n <= 21 -> 36f; else -> 30f }
}

/** Horizontal distance between neighbouring centres in a row of [inRow]: it shrinks as the row fills up and never overflows the bowl. */
private fun itemStep(s: Float, inRow: Int, l: ScaleLayout): Float {
    if (inRow <= 1) return 0f
    return when (l) {
        ScaleLayout.WEIGHTS -> min(s * 0.78f, (PAN_SIZE - s) / (inRow - 1))
        ScaleLayout.COINS -> {
            val wanted = s * when (inRow) { 2 -> 0.80f; 3 -> 0.62f; 4 -> 0.55f; else -> 0.5f }
            min(wanted, (PAN_SIZE * COIN_SPAN - s) / (inRow - 1))
        }
    }
}

/** Centre of item [i] of [n] on a pan whose top-left corner is [g]; rows are centred and stack upwards from the seat in the bowl. */
private fun itemCenter(g: PanGeo, i: Int, n: Int, l: ScaleLayout): Offset {
    val s = itemSize(n, l); val per = perRow(n, l)
    val row = i / per; val inRow = min(per, n - row * per); val col = i % per
    val x = g.topLeftX + PAN_SIZE / 2 + (col - (inRow - 1) / 2f) * itemStep(s, inRow, l)
    val y = g.topLeftY + PAN_SIZE * BOWL_SEAT + s * SPRITE_FOOT - s / 2 - row * s * 0.62f
    return Offset(x, y)
}

/** Generous touch zone of a pan (bowl, the space above it, margins); it follows the tilted pan and the two zones never overlap. */
private fun panSideAt(sx: Float, sy: Float, angle: Float): Int? {
    val side = if (sx < PIVOT_X) 1 else 2
    val g = panGeo(angle, side)
    val inX = abs(sx - (g.topLeftX + PAN_SIZE / 2)) <= PAN_SIZE / 2 + 30f && (if (side == 1) sx <= PIVOT_X - 8f else sx >= PIVOT_X + 8f)
    val inY = sy in (g.topLeftY - 140f)..(g.topLeftY + PAN_SIZE + 30f)
    return if (inX && inY) side else null
}

/**
 * Shared animated two-pan balance used by Balance Scales and Counterfeit Coin. It only draws what the domain state says:
 * [lean] comes from the domain (never computed here from hidden data) and the beam eases to it with a short damped spring.
 * Items are laid out on the pans; taps on an item call [onItem], taps on a pan call [onPan] (1 left, 2 right).
 */
@Composable
internal fun ScalesView(
    lean: Float, left: List<PanItem>, right: List<PanItem>, highlightPans: Boolean,
    onPan: (Int) -> Unit, onItem: (key: Int, side: Int) -> Unit, modifier: Modifier = Modifier, description: String = "",
    layout: ScaleLayout = ScaleLayout.WEIGHTS,
) {
    val angle by animateFloatAsState(lean.coerceIn(-1f, 1f) * MAX_TILT, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow * 1.6f), label = "beam")
    val measurer = rememberTextMeasurer()
    val violet = androidx.compose.material3.MaterialTheme.colorScheme.primary
    val leftNow by rememberUpdatedState(left)
    val rightNow by rememberUpdatedState(right)
    val angleNow by rememberUpdatedState(angle)
    val onPanNow by rememberUpdatedState(onPan)
    val onItemNow by rememberUpdatedState(onItem)
    val layoutNow by rememberUpdatedState(layout)
    // an object that has just arrived on a pan drops in from above; restored boards start settled
    val keys = left.map { it.key to 1 }.toSet() + right.map { it.key to 2 }.toSet()
    var knownKeys by remember { mutableStateOf(keys) }
    var fresh by remember { mutableStateOf(emptySet<Pair<Int, Int>>()) }
    val drop = remember { Animatable(1f) }
    LaunchedEffect(keys) {
        val added = keys - knownKeys
        knownKeys = keys
        if (added.isNotEmpty()) { fresh = added; drop.snapTo(0f); drop.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 500f)) }
    }

    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(SCENE_W / SCENE_H)
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    val f = min(size.width / SCENE_W, size.height / SCENE_H)
                    val sx = (p.x - (size.width - SCENE_W * f) / 2) / f
                    val sy = (p.y - (size.height - SCENE_H * f) / 2) / f
                    for (side in 1..2) {
                        val items = if (side == 1) leftNow else rightNow
                        val g = panGeo(angleNow, side)
                        for (i in items.indices.reversed()) {
                            val c = itemCenter(g, i, items.size, layoutNow); val h = itemSize(items.size, layoutNow) / 2
                            if (abs(sx - c.x) <= h && abs(sy - c.y) <= h) { onItemNow(items[i].key, side); return@detectTapGestures }
                        }
                    }
                    panSideAt(sx, sy, angleNow)?.let { onPanNow(it) }
                }
            },
    ) {
        val f = min(size.width / SCENE_W, size.height / SCENE_H)
        withTransform({ translate((size.width - SCENE_W * f) / 2, (size.height - SCENE_H * f) / 2); scale(f, f, Offset.Zero) }) {
            vectorScaleBase(PIVOT_X, PIVOT_Y)
            for (side in 1..2) {
                val g = panGeo(angle, side)
                if (highlightPans) {
                    drawRoundRect(violet.copy(alpha = 0.22f), Offset(g.topLeftX + 8, g.topLeftY + PAN_SIZE * 0.66f), Size(PAN_SIZE - 16, PAN_SIZE * 0.3f), CornerRadius(26f))
                    drawRoundRect(violet.copy(alpha = 0.75f), Offset(g.topLeftX + 8, g.topLeftY + PAN_SIZE * 0.66f), Size(PAN_SIZE - 16, PAN_SIZE * 0.3f), CornerRadius(26f), style = Stroke(2.5f))
                }
                vectorPanBack(g.topLeftX, g.topLeftY, PAN_SIZE)
                val items = if (side == 1) left else right
                val spots = items.mapIndexed { i, it ->
                    val settle = if ((it.key to side) in fresh) drop.value else 1f
                    Triple(it, itemCenter(g, i, items.size, layout) - Offset(0f, (1f - settle) * 60f), itemSize(items.size, layout) * (0.5f + 0.5f * settle.coerceIn(0f, 1.2f)))
                }
                spots.forEach { (it, c, s) ->
                    if (it.selected) drawCircle(violet.copy(alpha = 0.45f), s * 0.62f, c)
                    vectorItem(it.kind, c.x - s / 2, c.y - s / 2, s, it.dim, it.glow)
                    if (it.selected) drawCircle(violet, s * 0.56f, c, style = Stroke(3f))
                }
                // numbers are drawn after all bodies of the pan so that overlapping neighbours never hide them
                spots.forEach { (it, c, s) ->
                    centredText(measurer, it.label, c.x, c.y + s * 0.06f, TextStyle(fontSize = (s * 0.34f).toSp(), fontWeight = FontWeight.Bold), Color.White, s * 0.9f)
                }
                // the front rim of the bowl covers the lower edge of the objects
                vectorPanFront(g.topLeftX, g.topLeftY, PAN_SIZE)
            }
            rotate(angle, Offset(PIVOT_X, PIVOT_Y)) {
                vectorScaleBeam(PIVOT_X, PIVOT_Y, KNOB_DX, KNOB_DY)
            }
        }
    }
}
