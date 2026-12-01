package com.akynex.logicmix.feature.game.nummech

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.core.audio.LocalUiFeedback
import com.akynex.logicmix.core.designsystem.LogicMixTokens

/** One key of the compact number panel. [id] is handed back to the board; [enabled] false dims the key and ignores taps. */
internal data class PadKey(val id: Int, val label: String, val enabled: Boolean = true, val accent: Boolean = false, val description: String = label)

/** Compact in-app number panel (no system keyboard). Keys are laid out in rows of at most [perRow] and are at least 44 dp high. */
@Composable
internal fun KeyPad(keys: List<PadKey>, perRow: Int, onKey: (Int) -> Unit) {
    val feedback = LocalUiFeedback.current
    val shape = LogicMixTokens.radii.small
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        for (row in keys.chunked(perRow)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                for (k in row) {
                    val tint = if (k.accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    Box(
                        Modifier
                            .weight(1f)
                            .widthIn(max = 64.dp)
                            .heightIn(min = 44.dp)
                            .clip(shape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = if (k.enabled) 0.9f else 0.35f))
                            .border(BorderStroke(1.5.dp, tint.copy(alpha = if (k.enabled) 0.8f else 0.25f)), shape)
                            .semantics { contentDescription = k.description; role = Role.Button }
                            .clickable(enabled = k.enabled) { feedback.tap(); onKey(k.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(k.label, style = LogicMixTokens.typography.titleMedium, color = tint.copy(alpha = if (k.enabled) 1f else 0.4f), maxLines = 1)
                    }
                }
                // keep the last short row aligned with the full ones
                repeat(perRow - row.size) { Box(Modifier.weight(1f).widthIn(max = 64.dp)) }
            }
        }
    }
}

/** Draws [text] centred on ([cx], [cy]), scaled down to fit [maxWidth]; no outline, so it works on any cell fill. */
internal fun DrawScope.cellText(measurer: TextMeasurer, text: String, cx: Float, cy: Float, fontPx: Float, color: Color, bold: Boolean = true, maxWidth: Float = Float.MAX_VALUE) {
    var px = fontPx
    var layout = measurer.measure(text, TextStyle(fontSize = px.toSp(), fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium), overflow = TextOverflow.Clip, softWrap = false, constraints = Constraints())
    if (layout.size.width > maxWidth) {
        px *= maxWidth / layout.size.width
        layout = measurer.measure(text, TextStyle(fontSize = px.toSp(), fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium), overflow = TextOverflow.Clip, softWrap = false, constraints = Constraints())
    }
    drawText(layout, color = color, topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f))
}
