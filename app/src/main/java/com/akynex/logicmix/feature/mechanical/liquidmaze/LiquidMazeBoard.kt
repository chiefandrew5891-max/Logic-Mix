package com.akynex.logicmix.feature.mechanical.liquidmaze

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeLayout
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeSolver
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmTask

/**
 * The fixed glass system inside a clipped frame that never moves. Two fingers zoom 1x-3x and one finger pans the zoomed picture;
 * there is nothing to tap, so a gesture can never change the answer. [progress] is 0 until "Check" and then runs 0..1 through
 * the computed sequence of filling and overflowing.
 */
@Composable
fun LiquidMazeBoard(
    task: LmTask,
    playback: LmPlayback,
    progress: () -> Float,
    description: String,
    text: LmText,
    resetText: String,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val colors = LogicMixTokens.colors
    val look = remember(colors.isDark) { LmLook(colors.isDark) }
    val layout = remember(task) { LiquidMazeLayout.build(task) }
    val letters = remember(task) { task.vessels.indices.map { ('A' + it).toString() } }
    var zoom by remember(task) { mutableFloatStateOf(1f) }
    var tx by remember(task) { mutableFloatStateOf(0f) }
    var ty by remember(task) { mutableFloatStateOf(0f) }
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.fillMaxWidth().aspectRatio(lmAspect(layout)).clip(shape).background(colors.cardBrush).border(1.5.dp, colors.cardBorder, shape)
            .semantics { contentDescription = description }
            .pointerInput(task) {
                val w = size.width.toFloat()
                val h = size.height.toFloat()
                fun clampT() {
                    tx = tx.coerceIn(w - w * zoom, 0f)
                    ty = ty.coerceIn(h - h * zoom, 0f)
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var multi = false
                    var moved = false
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } >= 2) {
                            multi = true
                            val c = event.calculateCentroid()
                            val z0 = zoom
                            val z1 = (z0 * event.calculateZoom()).coerceIn(1f, 3f)
                            val pan = event.calculatePan()
                            val sx = (c.x - tx) / z0
                            val sy = (c.y - ty) / z0
                            zoom = z1
                            tx = c.x - sx * z1 + pan.x
                            ty = c.y - sy * z1 + pan.y
                            clampT()
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (!multi) {
                            val ch = event.changes.first()
                            if (!moved && (ch.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                            if (moved) {
                                if (zoom > 1f) {
                                    val d = ch.positionChange()
                                    tx += d.x
                                    ty += d.y
                                    clampT()
                                }
                                ch.consume()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val p = progress()
            val tau = p * playback.endTime
            val frame = if (p <= 0f) playback.initial() else playback.at(tau)
            withTransform({ translate(tx, ty); scale(zoom, zoom, Offset.Zero) }) {
                drawLiquidMaze(task, layout, frame, if (p <= 0f) 0.0 else tau, measurer, look, text, letters)
            }
        }
        if (zoom > 1.02f) {
            Text(
                resetText,
                fontSize = 13.sp,
                color = look.ink,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).clip(RoundedCornerShape(10.dp)).background(colors.cardBorder.copy(alpha = 0.55f))
                    .clickable { zoom = 1f; tx = 0f; ty = 0f }.padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

/** Real seconds of the result replay of a task. */
fun lmReplaySeconds(task: LmTask): Float = LmPlayback(task, LiquidMazeSolver.solve(task)).seconds
