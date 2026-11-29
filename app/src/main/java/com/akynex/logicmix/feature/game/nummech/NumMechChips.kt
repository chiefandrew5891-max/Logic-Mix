package com.akynex.logicmix.feature.game.nummech

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.core.audio.LocalUiFeedback

/** A weight or coin lying in the tray next to the scale. Large enough for a finger (48 dp minimum touch target). */
@Composable
internal fun ItemChip(
    img: ImageBitmap, label: String, selected: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, size: Dp = 56.dp, dim: Boolean = false, description: String = label, glow: ImageBitmap? = null,
) {
    val measurer = rememberTextMeasurer()
    val violet = androidx.compose.material3.MaterialTheme.colorScheme.primary
    val feedback = LocalUiFeedback.current
    Canvas(
        modifier
            .size(size)
            .semantics { contentDescription = description; role = Role.Button }
            .clickable { feedback.tap(); onClick() },
    ) {
        if (selected) drawCircle(violet.copy(alpha = 0.4f), this.size.minDimension * 0.52f, center)
        val pad = this.size.minDimension * 0.08f
        glow?.let { sprite(it, -pad, -pad, this.size.width + 2 * pad, this.size.height + 2 * pad) }
        val filter = if (dim) ColorFilter.tint(Color(0x99101830), BlendMode.SrcAtop) else null
        sprite(img, pad, pad, this.size.width - 2 * pad, this.size.height - 2 * pad, alpha = if (dim) 0.7f else 1f, filter = filter)
        if (selected) drawCircle(violet, this.size.minDimension * 0.48f, center, style = Stroke(3f))
        centredText(measurer, label, this.size.width / 2, this.size.height / 2 + this.size.height * 0.04f, TextStyle(fontSize = (this.size.minDimension * 0.34f).toSp(), fontWeight = FontWeight.Bold), Color.White, this.size.width * 0.9f)
    }
}

/** The playfield shared by the Number Logic mechanics: opaque fill, coloured outline, rounded corners (as in Matchsticks), moves counter on top. Control buttons go below it. */
@Composable
internal fun PlayField(moves: Int, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val shape = LogicMixTokens.radii.medium
    androidx.compose.foundation.layout.Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (LogicMixTokens.colors.isDark) Color(0xFF14264F) else Color(0xFFF7F5FF))
            .border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)), shape)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.nm_moves, moves), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}
