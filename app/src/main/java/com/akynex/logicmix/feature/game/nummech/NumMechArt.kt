package com.akynex.logicmix.feature.game.nummech

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import com.akynex.logicmix.R
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import com.akynex.logicmix.domain.game.nummech.PuzzleGame
import com.akynex.logicmix.domain.game.nummech.TypedSession

/** Draws [img] into the rectangle at ([x], [y]) of size [w]×[h] with sub-pixel precision (no rounding jitter while animating). */
internal fun DrawScope.sprite(img: ImageBitmap, x: Float, y: Float, w: Float, h: Float, alpha: Float = 1f, filter: ColorFilter? = null, blend: BlendMode = BlendMode.SrcOver) {
    withTransform({ translate(x, y); scale(w / img.width, h / img.height, Offset.Zero) }) {
        drawImage(img, alpha = alpha, colorFilter = filter, filterQuality = FilterQuality.High, blendMode = blend)
    }
}

/** Draws [text] centred on ([cx], [cy]); a dark outline keeps it readable on metal, glass and water in both themes. */
internal fun DrawScope.centredText(measurer: TextMeasurer, text: String, cx: Float, cy: Float, style: TextStyle, color: Color, maxWidth: Float = size.width) {
    val layout = measurer.measure(text, style, overflow = TextOverflow.Clip, softWrap = false, constraints = Constraints(maxWidth = maxWidth.toInt().coerceAtLeast(1)))
    val topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f)
    drawText(layout, color = Color(0xFF0B1226), topLeft = topLeft + Offset(0f, 1.5f))
    drawText(layout, color = color, topLeft = topLeft)
}

@Suppress("UNCHECKED_CAST")
internal fun <A, G : PuzzleGame<A, G>> NumMechSession.typed(): TypedSession<A, G> = this as TypedSession<A, G>

/** Bitmaps of the processed Number Logic layers (res/drawable-nodpi). Each board loads only the layers it needs. */
internal object NumArt {
    @Composable fun scaleBase(): ImageBitmap = ImageBitmap.imageResource(R.drawable.nl_scale_base)
    @Composable fun scaleBeam(): ImageBitmap = ImageBitmap.imageResource(R.drawable.nl_scale_beam)
    @Composable fun scalePan(): ImageBitmap = ImageBitmap.imageResource(R.drawable.nl_scale_pan)
    @Composable fun weight(tier: Int): ImageBitmap = ImageBitmap.imageResource(
        when (tier) { 0 -> R.drawable.nl_weight_1; 1 -> R.drawable.nl_weight_2; else -> R.drawable.nl_weight_3 },
    )
    @Composable fun coin(): ImageBitmap = ImageBitmap.imageResource(R.drawable.nl_coin)
    @Composable fun coinGlow(): ImageBitmap = ImageBitmap.imageResource(R.drawable.nl_coin_glow)
    @Composable fun jugBody(): ImageBitmap = ImageBitmap.imageResource(R.drawable.nl_jug_body)
    @Composable fun jugMask(): ImageBitmap = ImageBitmap.imageResource(R.drawable.nl_jug_liquid_mask)
    @Composable fun jugTicks(): ImageBitmap = ImageBitmap.imageResource(R.drawable.nl_jug_ticks)
    @Composable fun hourBody(): ImageBitmap = ImageBitmap.imageResource(R.drawable.nl_hourglass_body)
    @Composable fun hourMask(): ImageBitmap = ImageBitmap.imageResource(R.drawable.nl_hourglass_sand_mask)
    @Composable fun hourSand(): ImageBitmap = ImageBitmap.imageResource(R.drawable.nl_hourglass_sand_texture)
}

/** Weight sprite tier (0 light, 1 medium, 2 heavy) from the weight's share of the heaviest one. */
internal fun weightTier(mass: Int, max: Int): Int {
    val r = mass.toFloat() / max.coerceAtLeast(1)
    return if (r <= 0.34f) 0 else if (r <= 0.67f) 1 else 2
}
