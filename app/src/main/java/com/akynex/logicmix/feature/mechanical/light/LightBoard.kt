package com.akynex.logicmix.feature.mechanical.light

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.domain.mechanical.light.DeviceModel
import com.akynex.logicmix.domain.mechanical.light.EnvironmentModel
import com.akynex.logicmix.domain.mechanical.light.LightEnvironment
import com.akynex.logicmix.domain.mechanical.light.EnvironmentScene
import com.akynex.logicmix.domain.mechanical.light.IslandPiece
import com.akynex.logicmix.domain.mechanical.light.IslandProjection
import com.akynex.logicmix.domain.mechanical.light.ProjectedFace
import com.akynex.logicmix.domain.mechanical.light.DeviceProjection
import com.akynex.logicmix.domain.mechanical.light.LightCamera
import com.akynex.logicmix.domain.mechanical.light.V2
import com.akynex.logicmix.domain.mechanical.light.P3
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.derivedStateOf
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
import com.akynex.logicmix.domain.mechanical.light.Dir3
import com.akynex.logicmix.domain.mechanical.light.LightWorld
import com.akynex.logicmix.domain.mechanical.light.LightLayout
import com.akynex.logicmix.domain.mechanical.light.GemRole
import com.akynex.logicmix.domain.mechanical.light.LightColor
import com.akynex.logicmix.domain.mechanical.light.LightKind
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
import kotlin.math.roundToInt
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
    val entrance = Color(0xFFFFB02E)
    val exit = Color(0xFF3BE6FF)
    val metal = Stone(Color(0xFFC9CFD8), Color(0xFF8E96A3), Color(0xFF6C7482))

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
    val pm = GemProjection.build(library.mesh(cut), library.palette(palette), deg, 0.0, 0.0, 1.0, glass = true)
    return GemSprite(
        pm.faces.map { f ->
            val path = Path()
            f.points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x.toFloat(), p.y.toFloat()) else path.lineTo(p.x.toFloat(), p.y.toFloat()) }
            path.close()
            path to Color(f.argb)
        },
    )
}

private fun spriteOf(faces: List<ProjectedFace>) = GemSprite(
    faces.map { f ->
        val path = Path()
        f.points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x.toFloat(), p.y.toFloat()) else path.lineTo(p.x.toFloat(), p.y.toFloat()) }
        path.close()
        path to Color(f.argb)
    },
)

/**
 * The static Emerald Island geometry seen from one camera angle (half-degree steps). It is projected only when the angle
 * changes; panning and zooming merely move the finished paths.
 */
private class IslandFrames(private val model: EnvironmentModel, private val scene: EnvironmentScene) {
    class Frame(val terrain: GemSprite, val decor: GemSprite, val stacks: List<GemSprite>)

    private val cx = scene.task.width / 2.0
    private val cy = scene.task.depth / 2.0
    private var step = Int.MIN_VALUE
    private var frame: Frame? = null
    private val extras = HashMap<Long, GemSprite>()

    private fun project(pieces: List<IslandPiece>, yaw: Double) = spriteOf(IslandProjection.project(model, pieces, yaw, cx, cy))

    fun at(yaw: Double): Frame {
        val s = Math.round(yaw * 2).toInt()
        frame?.let { if (s == step) return it }
        val y = s / 2.0
        extras.clear()
        step = s
        return Frame(project(listOf(scene.terrain), y), project(scene.decorations, y), scene.stacks.map { project(it, y) }).also { frame = it }
    }

    /** The narrow holder under an object that sits above the cap of pedestal [p]; null when it sits right on the cap. */
    fun holder(p: Int, seatZ: Double, yaw: Double): GemSprite? {
        if (seatZ <= LightLayout.capTop(scene.task.pedestals[p].h) + 1e-6) return null
        val key = (p.toLong() shl 32) or (Math.round(seatZ * 1000).toLong() + 1_000_000L)
        return extras.getOrPut(key) { project(scene.holder(p, seatZ), Math.round(yaw * 2) / 2.0) }
    }

    /** The outline of the free landing socket of pedestal [p]. */
    fun socket(p: Int, yaw: Double): GemSprite = extras.getOrPut(-1L - p) { project(scene.socket(p), Math.round(yaw * 2) / 2.0) }
}

private data class DeviceKey(val receiver: Boolean, val fx: Int, val fy: Int, val fz: Int, val yaw: Int, val glow: Int)

private fun buildDeviceSprite(model: DeviceModel, forward: V3, yaw: Double, glow: Double): GemSprite {
    val pm = DeviceProjection.build(model, forward, yaw, glow)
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
    resetDescription: String,
    environment: LightEnvironment,
    onGem: (Int) -> Unit,
    onSlot: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LogicMixTokens.colors
    val shape = RoundedCornerShape(16.dp)
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val gold = colors.gold
    val devices = LightAssets.devices(LocalContext.current)
    val island = LightAssets.environment(LocalContext.current, environment)
    val scene = remember(task, island) { EnvironmentScene(island, task, environment.layout) }
    val layout = remember(task, library, scene) { LightLayout(task, library, scene.bounds) }
    val frames = remember(scene) { IslandFrames(island, scene) }
    val deviceSprites = remember(devices) { HashMap<DeviceKey, GemSprite>() }
    val sprites = remember(library) { HashMap<Long, GemSprite>() }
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

    // single beam for CLASSIC, branching flow for the other kinds; both are computed once per successful check
    val trace = remember(task, state, solved) { if (solved && task.kind == LightKind.CLASSIC) LightOptics.trace(task, state) else null }
    val flow = remember(task, state, solved) { if (solved && task.kind != LightKind.CLASSIC) LightOptics.flow(task, state) else null }
    val progress = remember(task) { Animatable(if (solved) 1f else 0f) }
    // The emitter breathes; the value is quantised so the field is redrawn only a few times a second.
    val breath = rememberInfiniteTransition(label = "sunstar").animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart), label = "breath")
    val breathStep by remember { derivedStateOf { (breath.value * 16).toInt() } }
    LaunchedEffect(solved, task) {
        if (solved) progress.animateTo(1f, tween(durationMillis = max(900, 380 * (trace?.points?.size ?: ((flow?.segments?.size ?: 3) + 1))), easing = LinearEasing)) else progress.snapTo(0f)
    }

    val sel by rememberUpdatedState(selected)
    val hintAt by rememberUpdatedState(hintSlot)
    val onGemNow by rememberUpdatedState(onGem)
    val onSlotNow by rememberUpdatedState(onSlot)
    val onMoveNow by rememberUpdatedState(onMove)
    var cam by remember(task) { mutableStateOf(LightCamera()) }
    val camNow by rememberUpdatedState(cam)
    val scope = rememberCoroutineScope()
    var dragGem by remember(task) { mutableStateOf<Int?>(null) }
    var dragPos by remember(task) { mutableStateOf(Offset.Zero) }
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

        fun at(x: Double, y: Double, z: Double): Offset = cam.map(layout.screen(V3(x, y, z), fit, cam.yaw)).let { Offset(it.x.toFloat(), it.y.toFloat()) }

        fun slotAt(p: Offset, reach: Float): Int = layout.pick(V2(p.x.toDouble(), p.y.toDouble()), fit, camNow, reach.toDouble())

        Box(
            Modifier.fillMaxWidth().height(fieldHeight).clip(shape).background(colors.cardBrush).border(1.dp, colors.cardBorder, shape)
                .semantics { contentDescription = description }
                .pointerInput(fit, task, widthPx, heightPx) {
                    val anchor = layout.anchor(fit)
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startSlot = slotAt(down.position, (fit.scale * 0.5).toFloat())
                        val startGem = if (startSlot < 0) -1 else stateNow.slots.indexOf(startSlot)
                        var multi = false
                        var moved = false
                        var dragging = false
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.count { it.pressed } >= 2) {
                                // two fingers drive only the camera: never a gem
                                if (!multi) { multi = true; dragging = false; dragGem = null }
                                val c = event.calculateCentroid()
                                val pan = event.calculatePan()
                                camNow.gesture(
                                    V2(c.x.toDouble(), c.y.toDouble()), event.calculateZoom().toDouble(), event.calculateRotation().toDouble(),
                                    V2(pan.x.toDouble(), pan.y.toDouble()), anchor, widthPx, heightPx,
                                ).let { cam = it }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else if (!multi) {
                                val ch = event.changes.first()
                                if (!moved && (ch.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                    moved = true
                                    if (startGem >= 0 && task.canMove && !task.gems[startGem].fixed) { dragging = true; dragGem = startGem; dragPos = ch.position }
                                } else if (moved) {
                                    if (dragging) dragPos = ch.position
                                    else ch.positionChange().let { d -> cam = camNow.panned(d.x.toDouble(), d.y.toDouble(), anchor, widthPx, heightPx) }
                                }
                                if (moved) ch.consume()
                            }
                        } while (event.changes.any { it.pressed })
                        val g = dragGem
                        if (!multi) {
                            if (dragging && g != null) {
                                val slot = slotAt(dragPos, (fit.scale * 0.6).toFloat())
                                if (slot >= 0 && slot != stateNow.slots[g] && slot in task.freeSlots && stateNow.slots.indexOf(slot) < 0) onMoveNow(g, slot)
                            } else if (!moved && startSlot >= 0) {
                                if (startGem >= 0) onGemNow(startGem) else if (startSlot in task.freeSlots) onSlotNow(startSlot)
                            }
                        }
                        dragGem = null
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize().padding(0.dp)) {
                val rockStone = LightLooks.rock(dark)

                fun poly(stone: Color, pts: List<Offset>) {
                    val p = Path()
                    pts.forEachIndexed { i, o -> if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y) }
                    p.close()
                    drawPath(p, stone)
                    drawPath(p, Color(0x33000000), style = Stroke(width = 0.8f * px))
                }
                fun box(x0: Double, y0: Double, x1: Double, y1: Double, z0: Double, z1: Double, s: Stone) {
                    // a side is drawn only when its normal, turned by the camera, faces the viewer
                    fun side(nx: Int, ny: Int, pts: List<Offset>) {
                        val n = GemProjection.rotateYaw(V3(nx.toDouble(), ny.toDouble(), 0.0), cam.yaw)
                        if (n.x + n.y <= 1e-9) return
                        poly(if (n.x - n.y >= 0) s.sideX else s.sideY, pts)
                    }
                    side(1, 0, listOf(at(x1, y0, z0), at(x1, y1, z0), at(x1, y1, z1), at(x1, y0, z1)))
                    side(-1, 0, listOf(at(x0, y0, z0), at(x0, y1, z0), at(x0, y1, z1), at(x0, y0, z1)))
                    side(0, 1, listOf(at(x0, y1, z0), at(x1, y1, z0), at(x1, y1, z1), at(x0, y1, z1)))
                    side(0, -1, listOf(at(x0, y0, z0), at(x1, y0, z0), at(x1, y0, z1), at(x0, y0, z1)))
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

                val zsc = fit.scale * cam.zoom
                fun drawGem(g: Int, o: Offset) {
                    val gem = task.gems[g]
                    // the mesh itself is rotated by its own turn plus the camera angle; nothing flat is spun
                    val deg = shown[g].toDouble() + cam.yaw
                    val key = ((gem.cut.ordinal * 8 + gem.palette).toLong() shl 20) or (Math.floorMod(round(deg * 2).toInt(), 720)).toLong()
                    if (sprites.size > 700) sprites.clear()
                    val sprite = sprites.getOrPut(key) { buildSprite(library, gem.cut, gem.palette, round(deg * 2) / 2.0) }
                    val s = (zsc * LightLayout.GEM).toFloat()
                    withTransform({ translate(o.x, o.y); scale(s, s, Offset.Zero) }) {
                        for ((path, color) in sprite.faces) {
                            drawPath(path, color)
                            drawPath(path, Color(0x40000000), style = Stroke(width = 0.7f * px / s))
                        }
                    }
                }

                // painter's order for the current camera: the farther from the viewer, the earlier
                val order = (task.pedestals.indices.map { false to it } + task.rocks.indices.map { true to it }).sortedWith(
                    compareBy(
                        { (rock, i) -> if (rock) layout.depth(task.rocks[i].x, task.rocks[i].y, cam.yaw) else layout.depth(task.pedestals[i].x, task.pedestals[i].y, cam.yaw) },
                        { (rock, i) -> if (rock) task.rocks[i].h else task.pedestals[i].h },
                    ),
                )

                val style = devices.emitter.beam
                val cellPx = (zsc * 1.732).toFloat()
                // three layers: soft golden aura, translucent glow and a thin white-gold core
                val pulse = 0.88f + 0.12f * sin(2 * PI * breathStep / 16.0).toFloat()
                fun glowPath(path: Path, tint: Color? = null, alpha: Float = 1f, thin: Float = 1f) {
                    val layers = if (tint == null) listOf(Color(style.outer), Color(style.middle), Color(style.core)) else listOf(tint, tint, Color.White)
                    for (k in 0..2) {
                        val w = max(style.widths[k].toFloat() * cellPx, if (k == 0) 3f * px else if (k == 1) 1.8f * px else 1f * px) * thin
                        drawPath(path, layers[k].copy(alpha = (style.opacities[k].toFloat() * alpha).coerceIn(0f, 1f)), style = Stroke(width = w, cap = StrokeCap.Round))
                    }
                    // thin bright white core on top of every layer
                    drawPath(path, Color.White.copy(alpha = 0.75f * alpha), style = Stroke(width = 0.9f * px * thin, cap = StrokeCap.Round))
                }
                fun glowLine(a: Offset, b: Offset, tint: Color? = null) = glowPath(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y) }, tint)
                fun drawHalo(model: DeviceModel, centre: Offset, strength: Float) {
                    for (k in model.halo.opacities.indices) {
                        drawCircle(Color(model.halo.color).copy(alpha = (model.halo.opacities[k] * strength).toFloat()), radius = (zsc * model.halo.radius * model.scale * model.halo.multipliers[k]).toFloat(), center = centre)
                    }
                }
                fun drawDevice(model: DeviceModel, receiver: Boolean, fwd: V3, o: Offset, glow: Float) {
                    val step = DeviceProjection.glowStep(glow.toDouble())
                    val deg = round(cam.yaw * 2) / 2.0
                    val key = DeviceKey(receiver, (fwd.x * 1000).roundToInt(), (fwd.y * 1000).roundToInt(), (fwd.z * 1000).roundToInt(), (deg * 2).roundToInt(), step)
                    if (deviceSprites.size > 400) deviceSprites.clear()
                    val sprite = deviceSprites.getOrPut(key) { buildDeviceSprite(model, fwd, deg, step / 16.0) }
                    val s = zsc.toFloat()
                    withTransform({ translate(o.x, o.y); scale(s, s, Offset.Zero) }) {
                        for ((path, color) in sprite.faces) {
                            drawPath(path, color)
                            drawPath(path, color, style = Stroke(width = 0.6f * px / s))
                        }
                    }
                }

                // the island is drawn first; its sprites are in projection units, so one transform moves them with pan and zoom
                val frame = frames.at(cam.yaw)
                fun drawSprite(sprite: GemSprite) {
                    val k = zsc.toFloat()
                    withTransform({ translate((cam.tx + cam.zoom * fit.ox).toFloat(), (cam.ty + cam.zoom * fit.oy).toFloat()); scale(k, k, Offset.Zero) }) {
                        for ((path, color) in sprite.faces) {
                            drawPath(path, color)
                            drawPath(path, color, style = Stroke(width = 0.55f * px / k))
                        }
                    }
                }
                drawSprite(frame.terrain)
                drawSprite(frame.decor)

                // the receiver lights up as the beam arrives, smoothly over the last part of the run
                val glow = if (solved) ((progress.value - 0.7f) / 0.3f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) } else 0f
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
                    drawSprite(frame.stacks[i])
                    val cx = p.x + 0.5; val cy = p.y + 0.5
                    if (i == hintAt) drawPath(ringPath(cx, cy, top, 0.47), LightLooks.beam, style = Stroke(width = 2.4f * px))
                    if (i in task.freeSlots && i !in gemAt) drawSprite(frames.socket(i, cam.yaw))
                    task.sourceAt(i)?.let { src ->
                        // Sunstar emitter: its lens shoots along the source direction; the halo is always on
                        val c = LightWorld.centre(p.x, p.y, p.h)
                        val fwd = layout.drawnDir(c, src.dir)
                        val srcTint = if (task.coloured) Color(LightColor.argb(src.color)) else null
                        val o = layout.centre(p).let { at(it.x, it.y, it.z) }
                        frames.holder(i, layout.centre(p).z + DeviceProjection.minZ(devices.emitter, fwd), cam.yaw)?.let { drawSprite(it) }
                        val anchor = (layout.centre(p) + fwd * LightLayout.SUN_ANCHOR).let { at(it.x, it.y, it.z) }
                        val (s0, s1) = layout.stub(src)
                        val facing = GemProjection.rotateYaw(fwd, cam.yaw).dot(devices.emitter.cameraToward) > 0
                        if (!facing) glowLine(at(s0.x, s0.y, s0.z), at(s1.x, s1.y, s1.z), srcTint)
                        drawHalo(devices.emitter, anchor, pulse)
                        drawDevice(devices.emitter, false, fwd, o, 0f)
                        // bright core of the lens
                        if (facing) {
                            drawCircle(Color.White.copy(alpha = 0.55f * pulse), radius = (zsc * 0.045).toFloat(), center = anchor)
                            drawCircle(Color(devices.emitter.halo.color).copy(alpha = 0.35f * pulse), radius = (zsc * 0.085).toFloat(), center = anchor)
                        }
                        if (srcTint != null) drawCircle(srcTint.copy(alpha = 0.85f), radius = (zsc * 0.11).toFloat(), center = anchor, style = Stroke(width = 2f * px))
                        if (facing) glowLine(at(s0.x, s0.y, s0.z), at(s1.x, s1.y, s1.z), srcTint)
                    }
                    task.receiverAt(i)?.let { rcv ->
                        // Aether Orb receiver: its aperture faces the direction light arrives from and lights up on success
                        val c = LightWorld.centre(p.x, p.y, p.h)
                        val fwd = layout.drawnDir(c, rcv.port)
                        val o = layout.centre(p).let { at(it.x, it.y, it.z) }
                        frames.holder(i, layout.centre(p).z + DeviceProjection.minZ(devices.receiver, fwd), cam.yaw)?.let { drawSprite(it) }
                        val anchor = (layout.centre(p) + fwd * LightLayout.ORB_ANCHOR).let { at(it.x, it.y, it.z) }
                        // calm weak glow at rest, filling with light as the beam arrives
                        drawHalo(devices.receiver, anchor, 0.2f + 0.8f * glow)
                        if (glow > 0f && glow < 1f) {
                            drawCircle(Color(devices.receiver.halo.color).copy(alpha = 0.7f * (1f - glow)), radius = (zsc * (0.12 + 0.5 * glow)).toFloat(), center = anchor, style = Stroke(width = 1.6f * px))
                        }
                        drawDevice(devices.receiver, true, fwd, o, glow)
                        // the colour the receiver asks for is shown in advance; it only lights after a successful check
                        if (rcv.need != 0) drawCircle(Color(LightColor.argb(rcv.need)).copy(alpha = 0.6f + 0.4f * glow), radius = (zsc * 0.17).toFloat(), center = anchor, style = Stroke(width = (2.4f + 1.4f * glow) * px))
                    }
                    val g = gemAt[i]
                    if (g != null) {
                        val gem = task.gems[g]
                        frames.holder(i, layout.centre(p).z + library.mesh(gem.cut).minZ * LightLayout.GEM, cam.yaw)?.let { drawSprite(it) }
                        drawPath(ringPath(cx, cy, top, 0.34), Color(0x44000000))
                        if (gem.fixed) drawPath(ringPath(cx, cy, top, 0.38), gold.copy(alpha = 0.8f), style = Stroke(width = 1.4f * px))
                        if (g != dragGem) drawGem(g, layout.centre(p).let { at(it.x, it.y, it.z) })
                    }
                    if (g != null && g == sel) drawPath(ringPath(cx, cy, top, 0.45), gold.copy(alpha = 0.55f), style = Stroke(width = 1.6f * px))
                }

                // port markers: an arrow into the stone is an entrance, an arrow out of it an exit. They describe
                // the stone as it stands, never whether the placement is right.
                fun arrow(from: Offset, to: Offset, color: Color) {
                    val d = to - from
                    val len = d.getDistance()
                    if (len < 1f) return
                    val u = Offset(d.x / len, d.y / len)
                    val n = Offset(-u.y, u.x)
                    val head = 5.5f * px
                    val base = to - u * head
                    val tri = Path()
                    tri.moveTo(to.x, to.y); tri.lineTo(base.x + n.x * head * 0.6f, base.y + n.y * head * 0.6f); tri.lineTo(base.x - n.x * head * 0.6f, base.y - n.y * head * 0.6f); tri.close()
                    drawLine(Color(0xCC101820), from, base, strokeWidth = 4.2f * px, cap = StrokeCap.Round)
                    drawLine(color, from, base, strokeWidth = 2.4f * px, cap = StrokeCap.Round)
                    drawPath(tri, Color(0xCC101820), style = Stroke(width = 2f * px))
                    drawPath(tri, color)
                }
                for (g in task.gems.indices) {
                    val slot = state.slots[g]
                    val p = task.pedestals[slot]
                    val shift = if (g == dragGem) dragPos - layout.centre(p).let { at(it.x, it.y, it.z) } else Offset.Zero
                    val gm = task.gems[g]
                    for (d in gm.entrances(state.yaws[g])) {
                        val (ei, eo) = layout.portArrow(p, d, true)
                        arrow(at(ei.x, ei.y, ei.z) + shift, at(eo.x, eo.y, eo.z) + shift, LightLooks.entrance)
                    }
                    for (d in gm.exits(state.yaws[g])) {
                        val (xi, xo) = layout.portArrow(p, d, false)
                        arrow(at(xi.x, xi.y, xi.z) + shift, at(xo.x, xo.y, xo.z) + shift, LightLooks.exit)
                    }
                    // splitters and mergers are told apart by a small symbol as well as by their cut: a fork opens, a funnel closes
                    if (gm.role != GemRole.PLAIN) {
                        val c = layout.centre(p).let { at(it.x, it.y, it.z) } + shift + Offset(0f, -(zsc * 0.5).toFloat())
                        val r = 8.5f * px
                        drawCircle(Color(0xE0101820), r + 1.5f * px, c)
                        drawCircle(Color.White.copy(alpha = 0.9f), r + 1.5f * px, c, style = Stroke(width = 1f * px))
                        val up = if (gm.role == GemRole.SPLITTER) 1f else -1f
                        val stem = Offset(c.x, c.y + up * r * 0.75f)
                        val fork = Offset(c.x, c.y)
                        val w = StrokeCap.Round
                        drawLine(Color.White, stem, fork, strokeWidth = 1.8f * px, cap = w)
                        drawLine(Color.White, fork, Offset(c.x - r * 0.7f, c.y - up * r * 0.75f), strokeWidth = 1.8f * px, cap = w)
                        drawLine(Color.White, fork, Offset(c.x + r * 0.7f, c.y - up * r * 0.75f), strokeWidth = 1.8f * px, cap = w)
                        if (gm.exits(0).size + gm.entrances(0).size > 3) drawLine(Color.White, fork, Offset(c.x, c.y - up * r * 0.9f), strokeWidth = 1.8f * px, cap = w)
                    }
                }
                dragGem?.let { g -> drawGem(g, dragPos) }

                // enlarged scheme of the chosen stone: plan view and side view of its current ports
                val chosen = sel
                if (chosen != null && !solved && chosen in task.gems.indices) {
                    val gem = task.gems[chosen]
                    val cell = 54f * px
                    val left = 6f * px; val topY = 6f * px
                    drawRoundRect(Color(0xB0101820), Offset(left, topY), androidx.compose.ui.geometry.Size(cell * 2 + 4f * px, cell), androidx.compose.ui.geometry.CornerRadius(8f * px))
                    val plan = Offset(left + cell / 2, topY + cell / 2)
                    val side = Offset(left + cell * 1.5f + 4f * px, topY + cell / 2)
                    drawLine(Color(0x44FFFFFF), Offset(side.x - cell * 0.42f, side.y), Offset(side.x + cell * 0.42f, side.y), strokeWidth = 1f * px)
                    drawCircle(Color(0x66FFFFFF), radius = 3f * px, center = plan)
                    drawCircle(Color(0x66FFFFFF), radius = 3f * px, center = side)
                    fun drawPorts(d: Dir3, entrance: Boolean) {
                        // seen as the camera sees it: the horizontal part is turned by the camera angle
                        val r = GemProjection.rotateYaw(V3(d.x.toDouble(), d.y.toDouble(), 0.0), cam.yaw)
                        val color = if (entrance) LightLooks.entrance else LightLooks.exit
                        val pv = Offset((r.x - r.y).toFloat(), ((r.x + r.y) * 0.5).toFloat())
                        val sv = Offset((r.x - r.y).toFloat(), -0.5f * d.h)
                        for ((o, v) in listOf(plan to pv, side to sv)) {
                            val l = v.getDistance()
                            if (l < 0.001f) continue
                            val u = Offset(v.x / l, v.y / l)
                            val near = o + u * (7f * px); val far = o + u * (cell * 0.42f)
                            if (entrance) arrow(far, near, color) else arrow(near, far, color)
                        }
                    }
                    gem.entrances(state.yaws[chosen]).forEach { drawPorts(it, true) }
                    gem.exits(state.yaws[chosen]).forEach { drawPorts(it, false) }
                }

                // every branch of the light is revealed only by a successful check; logical colours, the pulse runs branch by branch
                val fl = flow
                if (fl != null) {
                    val pieces = layout.flowPieces(fl).map { Triple(at(it.a.x, it.a.y, it.a.z), at(it.b.x, it.b.y, it.b.z), it.colour) }
                    val lens = pieces.map { (a, b, _) -> (b - a).getDistance() }
                    var left = lens.sum() * progress.value
                    for ((k, pc) in pieces.withIndex()) {
                        if (left <= 0f) break
                        val f = if (lens[k] <= 0f) 1f else minOf(1f, left / lens[k])
                        val end = Offset(pc.first.x + (pc.second.x - pc.first.x) * f, pc.first.y + (pc.second.y - pc.first.y) * f)
                        glowLine(pc.first, end, if (task.coloured) Color(LightColor.argb(pc.third)) else null)
                        if (progress.value < 1f && f < 1f) {
                            drawCircle(Color(style.outer).copy(alpha = 0.35f), radius = 9f * px, center = end)
                            drawCircle(Color.White.copy(alpha = 0.9f), radius = 3.2f * px, center = end)
                        }
                        left -= lens[k]
                    }
                    // a gem that takes light in glows softly in its own palette; purely visual
                    val reveal = progress.value.coerceIn(0f, 1f)
                    for (g in fl.gemsLit) {
                        val gem = task.gems[g]
                        val pal = library.palette(gem.palette)
                        val mid = layout.centre(task.pedestals[state.slots[g]]).let { at(it.x, it.y, it.z) }
                        drawCircle(Color(pal.base).copy(alpha = 0.22f * reveal), radius = (zsc * 0.30).toFloat(), center = mid)
                        drawCircle(Color(pal.light).copy(alpha = 0.30f * reveal), radius = (zsc * 0.15).toFloat(), center = mid)
                    }
                }
                val t = trace
                if (t != null) {
                    val segs = layout.beamSegments(t).map { (a, b) -> at(a.x, a.y, a.z) to at(b.x, b.y, b.z) }
                    val pts = ArrayList<Offset>()
                    segs.forEach { (a, b) -> pts.add(a); pts.add(b) }
                    if (pts.size >= 2) {
                        val lens = pts.zipWithNext { a, b -> (b - a).getDistance() }
                        val total = lens.sum()
                        var left = total * progress.value
                        var head = pts[0]
                        val path = Path()
                        path.moveTo(pts[0].x, pts[0].y)
                        for (k in lens.indices) {
                            if (left <= 0f) break
                            val f = if (lens[k] <= 0f) 1f else minOf(1f, left / lens[k])
                            val end = Offset(pts[k].x + (pts[k + 1].x - pts[k].x) * f, pts[k].y + (pts[k + 1].y - pts[k].y) * f)
                            path.lineTo(end.x, end.y)
                            head = end
                            left -= lens[k]
                        }
                        glowPath(path)
                        // the travelling pulse of light
                        if (progress.value < 1f) {
                            drawCircle(Color(style.outer).copy(alpha = 0.35f), radius = 9f * px, center = head)
                            drawCircle(Color.White.copy(alpha = 0.9f), radius = 3.2f * px, center = head)
                        }
                    }
                    // inside every gem the beam takes the colour of the stone; purely visual, the trace is not touched
                    fun scr(q: P3) = layout.point(q).let { at(it.x, it.y, it.z) }
                    fun toward(c: P3, o: P3): P3 {
                        val dx = o.x - c.x; val dy = o.y - c.y; val dz = o.z - c.z
                        val l = Math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-9)
                        return P3(c.x + dx / l * 0.3, c.y + dy / l * 0.3, c.z + dz / l * 0.3)
                    }
                    val legs = (t.points.size - 1).coerceAtLeast(1)
                    for (k in 1..t.hits.size) {
                        val gem = task.gems.firstOrNull { it.id == t.hits[k - 1] } ?: continue
                        val reveal = (progress.value * legs - (k - 0.5f)).coerceIn(0f, 1f)
                        if (reveal <= 0f) continue
                        val pal = library.palette(gem.palette)
                        val tint = Color(pal.light)
                        val mid = scr(t.points[k])
                        drawCircle(Color(pal.base).copy(alpha = 0.22f * reveal), radius = (zsc * 0.30).toFloat(), center = mid)
                        drawCircle(tint.copy(alpha = 0.30f * reveal), radius = (zsc * 0.15).toFloat(), center = mid)
                        val inner = Path().apply {
                            val a = scr(toward(t.points[k], t.points[k - 1]))
                            val b = scr(toward(t.points[k], t.points[k + 1]))
                            moveTo(a.x, a.y); lineTo(mid.x, mid.y); lineTo(b.x, b.y)
                        }
                        glowPath(inner, tint, reveal, 0.7f)
                    }
                }
            }
            if (!cam.isDefault) {
                val resetShape = RoundedCornerShape(12.dp)
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(40.dp).clip(resetShape).background(colors.cardBrush).border(1.dp, colors.cardBorder, resetShape)
                        .semantics { contentDescription = resetDescription }
                        .clickable {
                            val start = camNow
                            scope.launch { animate(0f, 1f, animationSpec = tween(250)) { f, _ -> cam = start.towardsDefault(f.toDouble()) } }
                        },
                    contentAlignment = Alignment.Center,
                ) { Text("\u27F2", fontSize = 20.sp, color = MaterialTheme.colorScheme.onBackground) }
            }
        }
    }
}
