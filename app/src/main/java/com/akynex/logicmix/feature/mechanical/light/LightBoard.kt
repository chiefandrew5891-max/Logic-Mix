package com.akynex.logicmix.feature.mechanical.light

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.mechanical.light.GemCut
import com.akynex.logicmix.domain.mechanical.light.GemLibrary
import com.akynex.logicmix.domain.mechanical.light.GemProjection
import com.akynex.logicmix.domain.mechanical.light.Heading
import com.akynex.logicmix.domain.mechanical.light.LightLayout
import com.akynex.logicmix.domain.mechanical.light.LightOptics
import com.akynex.logicmix.domain.mechanical.light.LightState
import com.akynex.logicmix.domain.mechanical.light.LightTask
import com.akynex.logicmix.domain.mechanical.light.V3
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sin

/** Three shades of one stone: lit top, the +X side and the darker +Y side. */
private class Stone(val top: Color, val sideX: Color, val sideY: Color)

private object LightLooks {
    private val stones = listOf(
        Stone(Color(0xFFD9C7A3), Color(0xFFB59E78), Color(0xFF93805F)), // sandstone
        Stone(Color(0xFFB9C4D2), Color(0xFF8D9AAD), Color(0xFF6F7C90)), // slate
        Stone(Color(0xFFC3CBA4), Color(0xFF9AA37C), Color(0xFF7B845F)), // moss
        Stone(Color(0xFFD9BBB4), Color(0xFFB39289), Color(0xFF917069)), // rose granite
    )
    val rockStone = Stone(Color(0xFF9B9488), Color(0xFF766F65), Color(0xFF5C564E))
    val beam = Color(0xFF3BE6FF)
    val beamCore = Color(0xFFEFFFFF)

    fun ground(seed: Long, dark: Boolean) = tint(stones[Math.floorMod(seed, stones.size.toLong()).toInt()], dark, 0.0f)
    fun pedestal(seed: Long, dark: Boolean) = tint(stones[Math.floorMod(seed + 1, stones.size.toLong()).toInt()], dark, 0.12f)
    fun rock(dark: Boolean) = tint(rockStone, dark, 0f)

    private fun tint(s: Stone, dark: Boolean, lift: Float): Stone {
        fun f(c: Color) = lerp(c, Color.White, lift).let { if (dark) lerp(it, Color.Black, 0.38f) else it }
        return Stone(f(s.top), f(s.sideX), f(s.sideY))
    }
}

private class GemSprite(val faces: List<Pair<Path, Color>>)

private fun buildSprite(library: GemLibrary, cut: GemCut, palette: Int, deg: Double): GemSprite {
    val pm = GemProjection.build(library.mesh(cut), library.palette(palette), deg, 0.0, 0.0, 1.0)
    return GemSprite(
        pm.faces.map { f ->
            val path = Path()
            f.points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x.toFloat(), p.y.toFloat()) else path.lineTo(p.x.toFloat(), p.y.toFloat()) }
            path.close()
            path to Color(f.argb)
        },
    )
}

/**
 * The Light Path field: stone floor, pedestals, rocks and gems in one axonometric view. Gems are the supplied meshes,
 * rotated in space and projected by [GemProjection]; nothing here judges the arrangement. The beam appears only
 * after a successful check ([solved]) and then runs through the whole system.
 */
@Composable
internal fun LightBoard(
    task: LightTask,
    library: GemLibrary,
    state: LightState,
    selected: Int?,
    hintSlot: Int?,
    solved: Boolean,
    description: String,
    onGem: (Int) -> Unit,
    onSlot: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LogicMixTokens.colors
    val shape = RoundedCornerShape(16.dp)
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val gold = colors.gold
    val layout = remember(task, library) { LightLayout(task, library) }
    val sprites = remember(library) { HashMap<Int, GemSprite>() }
    val order = remember(task) {
        // painter's order: the farther the cell (smaller x + y) the earlier it is drawn
        task.pedestals.indices.map { false to it }.plus(task.rocks.indices.map { true to it })
            .sortedWith(compareBy({ (rock, i) -> if (rock) task.rocks[i].x + task.rocks[i].y else task.pedestals[i].x + task.pedestals[i].y }, { (rock, i) -> if (rock) task.rocks[i].h else task.pedestals[i].h }))
    }

    // Continuous drawn yaw per gem, so turning is a smooth rotation of the mesh itself.
    var shown by remember(task) { mutableStateOf(state.yaws.map { GemLibrary.yawDegrees(it).toFloat() }) }
    val targets = remember(task) { state.yaws.map { GemLibrary.yawDegrees(it).toFloat() }.toMutableList() }
    val prev = remember(task) { state.yaws.toIntArray() }
    LaunchedEffect(state.yaws, task) {
        state.yaws.forEachIndexed { g, y ->
            if (prev[g] != y) {
                val d = Math.floorMod(y - prev[g], 4).let { if (it == 3) -1 else it }
                targets[g] = targets[g] + d * GemLibrary.STEP_DEG.toFloat()
                prev[g] = y
            }
        }
        coroutineScope {
            for (g in targets.indices) {
                val from = shown[g]
                if (abs(from - targets[g]) > 0.01f) launch {
                    animate(from, targets[g], animationSpec = tween(200)) { v, _ -> shown = shown.toMutableList().also { it[g] = v } }
                }
            }
        }
    }

    val trace = remember(task, state, solved) { if (solved) LightOptics.trace(task, state) else null }
    val progress = remember(task) { Animatable(if (solved) 1f else 0f) }
    LaunchedEffect(solved, task) {
        if (solved) progress.animateTo(1f, tween(durationMillis = max(900, 380 * (trace?.points?.size ?: 4)), easing = LinearEasing)) else progress.snapTo(0f)
    }

    val sel by rememberUpdatedState(selected)
    val hintAt by rememberUpdatedState(hintSlot)
    val onGemNow by rememberUpdatedState(onGem)
    val onSlotNow by rememberUpdatedState(onSlot)
    val stateNow by rememberUpdatedState(state)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val boardWidth = maxWidth
        val density = LocalDensity.current
        val fieldHeight = (boardWidth * 0.95f).coerceAtMost(400.dp)
        val widthPx = with(density) { boardWidth.toPx() }.toDouble()
        val heightPx = with(density) { fieldHeight.toPx() }.toDouble()
        val padPx = with(density) { 14.dp.toPx() }.toDouble()
        val fit = remember(layout, widthPx, heightPx, padPx) { layout.fit(widthPx, heightPx, padPx) }
        val px = with(density) { 1.dp.toPx() }

        fun at(x: Double, y: Double, z: Double): Offset = layout.screen(V3(x, y, z), fit).let { Offset(it.x.toFloat(), it.y.toFloat()) }

        Box(
            Modifier.fillMaxWidth().height(fieldHeight).clip(shape).background(colors.cardBrush).border(1.dp, colors.cardBorder, shape)
                .semantics { contentDescription = description }
                .pointerInput(fit, task) {
                    detectTapGestures { tap ->
                        var best = -1
                        var bestD = Float.MAX_VALUE
                        val reach = (fit.scale * 0.5).toFloat()
                        for (slot in task.pedestals.indices) {
                            val c = layout.centre(task.point(slot)).let { at(it.x, it.y, it.z) }
                            val d = (c - tap).getDistance()
                            if (d <= reach && d <= bestD) { best = slot; bestD = d }
                        }
                        if (best < 0) return@detectTapGestures
                        val gem = stateNow.slots.indexOf(best)
                        if (gem >= 0) onGemNow(gem) else if (best in task.freeSlots) onSlotNow(best)
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize().padding(0.dp)) {
                val ground = LightLooks.ground(task.ref.seed, dark)
                val ped = LightLooks.pedestal(task.ref.seed, dark)
                val rockStone = LightLooks.rock(dark)

                fun poly(stone: Color, pts: List<Offset>) {
                    val p = Path()
                    pts.forEachIndexed { i, o -> if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y) }
                    p.close()
                    drawPath(p, stone)
                    drawPath(p, Color(0x33000000), style = Stroke(width = 0.8f * px))
                }
                fun box(x0: Double, y0: Double, x1: Double, y1: Double, z0: Double, z1: Double, s: Stone) {
                    poly(s.sideX, listOf(at(x1, y0, z0), at(x1, y1, z0), at(x1, y1, z1), at(x1, y0, z1)))
                    poly(s.sideY, listOf(at(x0, y1, z0), at(x1, y1, z0), at(x1, y1, z1), at(x0, y1, z1)))
                    poly(s.top, listOf(at(x0, y0, z1), at(x1, y0, z1), at(x1, y1, z1), at(x0, y1, z1)))
                }
                fun ringPath(cx: Double, cy: Double, z: Double, r: Double): Path {
                    val p = Path()
                    for (k in 0..24) {
                        val a = 2 * PI * k / 24
                        val o = at(cx + r * cos(a), cy + r * sin(a), z)
                        if (k == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y)
                    }
                    p.close()
                    return p
                }

                // floor slab with a faint cell grid
                box(0.0, 0.0, task.width.toDouble(), task.depth.toDouble(), -LightLayout.FLOOR, 0.0, ground)
                for (x in 0 until task.width) for (y in 0 until task.depth) {
                    if ((x + y) % 2 == 0) continue
                    val p = Path()
                    p.moveTo(at(x.toDouble(), y.toDouble(), 0.0).x, at(x.toDouble(), y.toDouble(), 0.0).y)
                    for ((dx, dy) in listOf(1 to 0, 1 to 1, 0 to 1)) at(x + dx.toDouble(), y + dy.toDouble(), 0.0).let { p.lineTo(it.x, it.y) }
                    p.close()
                    drawPath(p, Color(if (dark) 0x14FFFFFF else 0x14000000))
                }

                val gemAt = HashMap<Int, Int>()
                state.slots.forEachIndexed { g, s -> gemAt[s] = g }

                for ((isRock, i) in order) {
                    if (isRock) {
                        val r = task.rocks[i]
                        val top = layout.top(r.h + 1)
                        box(r.x + 0.05, r.y + 0.05, r.x + 0.95, r.y + 0.95, 0.0, top - 0.1, rockStone)
                        box(r.x + 0.14, r.y + 0.14, r.x + 0.86, r.y + 0.86, top - 0.1, top, rockStone)
                        continue
                    }
                    val p = task.pedestals[i]
                    val top = layout.top(p.h)
                    if (p.h > 0) box(p.x + 0.12, p.y + 0.12, p.x + 0.88, p.y + 0.88, 0.0, top - 0.08, ped)
                    box(p.x + 0.05, p.y + 0.05, p.x + 0.95, p.y + 0.95, if (p.h > 0) top - 0.08 else 0.0, top, ped)
                    val cx = p.x + 0.5; val cy = p.y + 0.5
                    val isSource = i == task.source.slot
                    val isReceiver = i == task.receiverSlot
                    if (i == hintAt) drawPath(ringPath(cx, cy, top, 0.47), LightLooks.beam, style = Stroke(width = 3.4f * px))
                    if (i in task.freeSlots) drawPath(ringPath(cx, cy, top, 0.3), Color(if (dark) 0x66FFFFFF else 0x55000000), style = Stroke(width = 1.4f * px))
                    if (isReceiver) {
                        val glow = if (solved) progress.value else 0f
                        drawPath(ringPath(cx, cy, top, 0.36), gold, style = Stroke(width = 2.2f * px))
                        drawPath(ringPath(cx, cy, top, 0.22), LightLooks.beam.copy(alpha = 0.55f + 0.45f * glow), style = Stroke(width = 2.2f * px))
                        drawPath(ringPath(cx, cy, top, 0.09), LightLooks.beam.copy(alpha = 0.6f + 0.4f * glow))
                    }
                    if (isSource) {
                        val c = layout.centre(task.point(i))
                        val tip = at(c.x + Heading.dx(task.source.heading) * 0.45, c.y + Heading.dy(task.source.heading) * 0.45, c.z + task.source.dz * 0.45 * LightLayout.HS)
                        val o = at(c.x, c.y, c.z)
                        drawPath(ringPath(cx, cy, top, 0.3), gold, style = Stroke(width = 2.2f * px))
                        drawLine(LightLooks.beam.copy(alpha = 0.55f), o, tip, strokeWidth = 4f * px, cap = StrokeCap.Round)
                        drawCircle(LightLooks.beam, radius = (fit.scale * 0.13).toFloat(), center = o)
                        drawCircle(LightLooks.beamCore, radius = (fit.scale * 0.06).toFloat(), center = o)
                    }
                    val g = gemAt[i]
                    if (g != null) {
                        val gem = task.gems[g]
                        drawPath(ringPath(cx, cy, top, 0.34), Color(0x44000000))
                        if (gem.fixed) drawPath(ringPath(cx, cy, top, 0.38), gold, style = Stroke(width = 2f * px))
                        val deg = shown[g].toDouble()
                        val k = (deg - GemProjection.DEFAULT_YAW) / GemLibrary.STEP_DEG
                        val sprite = if (abs(k - round(k)) < 1e-3) {
                            val step = Math.floorMod(round(k).toInt(), 4)
                            sprites.getOrPut((gem.cut.ordinal * 8 + gem.palette) * 4 + step) { buildSprite(library, gem.cut, gem.palette, GemLibrary.yawDegrees(step)) }
                        } else buildSprite(library, gem.cut, gem.palette, deg)
                        val s = (fit.scale * LightLayout.GEM).toFloat()
                        val o = layout.centre(task.point(i)).let { at(it.x, it.y, it.z) }
                        withTransform({ translate(o.x, o.y); scale(s, s, Offset.Zero) }) {
                            for ((path, color) in sprite.faces) {
                                drawPath(path, color)
                                drawPath(path, Color(0x40000000), style = Stroke(width = 0.7f * px / s))
                            }
                        }
                    }
                    if (g != null && g == sel) {
                        drawPath(ringPath(cx, cy, top, 0.45), gold, style = Stroke(width = 3f * px))
                        // neutral optical faces of the chosen gem as it stands now: where light may enter and leave it
                        val gem = task.gems[g]
                        val c = layout.centre(task.point(i))
                        val headings = if (gem.cut in setOf(GemCut.ROUND, GemCut.OVAL, GemCut.TRILLION, GemCut.PRINCESS)) 0..1 else 0..3
                        for (h in headings) {
                            val r = LightOptics.redirect(gem.cut, h, 0, state.yaws[g]) ?: continue
                            val h2 = Math.floorMod(h + r.turn, 4)
                            val a = at(c.x - Heading.dx(h) * 0.5, c.y - Heading.dy(h) * 0.5, c.z)
                            val m = at(c.x, c.y, c.z)
                            val b = at(c.x + Heading.dx(h2) * 0.5, c.y + Heading.dy(h2) * 0.5, c.z)
                            drawLine(gold.copy(alpha = 0.55f), a, m, strokeWidth = 2f * px, cap = StrokeCap.Round)
                            drawLine(gold, m, b, strokeWidth = 2.4f * px, cap = StrokeCap.Round)
                            drawCircle(gold, radius = 3.2f * px, center = b)
                            if (r.dz != 0) {
                                val tri = Path()
                                val up = if (r.dz > 0) -1f else 1f
                                val t = 5f * px
                                tri.moveTo(b.x, b.y + up * t); tri.lineTo(b.x - t, b.y - up * t); tri.lineTo(b.x + t, b.y - up * t); tri.close()
                                drawPath(tri, gold)
                            }
                        }
                    }
                }

                // the beam is revealed only by a successful check
                val t = trace
                if (t != null) {
                    val pts = layout.beamPath(t).map { at(it.x, it.y, it.z) }
                    if (pts.size >= 2) {
                        val lens = pts.zipWithNext { a, b -> (b - a).getDistance() }
                        val total = lens.sum()
                        var left = total * progress.value
                        val path = Path()
                        path.moveTo(pts[0].x, pts[0].y)
                        for (k in lens.indices) {
                            if (left <= 0f) break
                            val f = if (lens[k] <= 0f) 1f else minOf(1f, left / lens[k])
                            val end = Offset(pts[k].x + (pts[k + 1].x - pts[k].x) * f, pts[k].y + (pts[k + 1].y - pts[k].y) * f)
                            path.lineTo(end.x, end.y)
                            left -= lens[k]
                        }
                        drawPath(path, LightLooks.beam.copy(alpha = 0.18f), style = Stroke(width = 14f * px, cap = StrokeCap.Round))
                        drawPath(path, LightLooks.beam.copy(alpha = 0.45f), style = Stroke(width = 7f * px, cap = StrokeCap.Round))
                        drawPath(path, LightLooks.beamCore, style = Stroke(width = 2.4f * px, cap = StrokeCap.Round))
                    }
                }
            }
        }
    }
}
