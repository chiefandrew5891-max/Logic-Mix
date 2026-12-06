package com.akynex.logicmix.core.designsystem

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Marks a board object that a hint points at (shared by every category): a thick pulsing frame plus a corner triangle,
 * so the mark is readable without colour and in both themes. When [active] is false it adds nothing.
 */
fun Modifier.hintFrame(active: Boolean, description: String? = null): Modifier = if (!active) this else composed {
    val pulse = rememberInfiniteTransition(label = "hint").animateFloat(
        initialValue = 0.45f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "hintPulse",
    ).value
    val gold = LogicMixTokens.colors.gold
    this
        .drawWithContent {
            drawContent()
            val w = 3.dp.toPx()
            drawRoundRect(gold.copy(alpha = pulse), topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(w))
            val t = minOf(size.width, size.height) * 0.3f
            drawPath(Path().apply { moveTo(size.width, 0f); lineTo(size.width - t, 0f); lineTo(size.width, t); close() }, gold)
        }
        .semantics { if (description != null) contentDescription = description }
}
