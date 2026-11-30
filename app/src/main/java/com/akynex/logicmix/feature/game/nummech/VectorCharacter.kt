package com.akynex.logicmix.feature.game.nummech

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser

internal enum class CharacterState { IDLE, SELECTED, WALKING, CARRYING_TORCH, TURNING, ARRIVED }

internal object CharacterPresets {
    private val byIndex = listOf(FamilyGeometry.SISTER, FamilyGeometry.BOY, FamilyGeometry.MOTHER, FamilyGeometry.FATHER, FamilyGeometry.GRANDPA, FamilyGeometry.BOY)

    /** Models by person index (times are sorted ascending, so the little sister is the fastest). */
    fun forPerson(index: Int): FamilyModel = byIndex[index.coerceIn(0, byIndex.lastIndex)]
}

private val PathCache = HashMap<String, Path>()
private fun pathOf(d: String): Path = PathCache.getOrPut(d) { PathParser().parsePathString(d).toPath() }

private val PartOrder = listOf("hair_back", "leg_left", "leg_right", "backpack", "arm_left", "arm_right", "body", "head")
private const val DEG = 57.29578f

private fun DrawScope.drawShapes(shapes: List<SvgShape>) {
    for (s in shapes) {
        val p = pathOf(s.d)
        s.fill?.let { drawPath(p, Color(it)) }
        s.stroke?.let { drawPath(p, Color(it), style = Stroke(s.width, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
    }
}

/**
 * Draws one family member with the feet at the origin (scene units), facing +x. The SVG geometry is drawn unchanged in the SVG order
 * (back hair, legs, backpack, arms, body, head); the legs and arms only turn about their own pivots. The caller mirrors the
 * scene transform for the other direction, so text drawn outside this call is never mirrored.
 */
internal fun DrawScope.drawCharacter(model: FamilyModel, pose: FamilyPose, highlight: Boolean) {
    val k = FamilyRig.scale(model)
    val bodyH = (FamilyRig.GROUND_Y - 13f) * k
    if (highlight) {
        val big = bodyH * 0.8f
        val mid = Offset(0f, -bodyH * 0.45f)
        drawCircle(Brush.radialGradient(listOf(Color(0x66FFD54A), Color(0x00FFD54A)), mid, big), big, mid)
    }
    drawOval(if (highlight) Color(0x99FFC83D) else Color(0x33000000), Offset(-20f * k, -1.4f), Size(40f * k, 2.8f))
    withTransform({ scale(k, k, Offset.Zero); translate(-FamilyRig.CENTER_X, -FamilyRig.GROUND_Y + pose.dy) }) {
        for (id in PartOrder) {
            val shapes = model.parts[id].orEmpty()
            if (shapes.isEmpty()) continue
            val limb: LimbPose?; val pivot: Pt?
            when (id) {
                "leg_left" -> { limb = pose.legL; pivot = FamilyRig.LEG_PIVOT_L }
                "leg_right" -> { limb = pose.legR; pivot = FamilyRig.LEG_PIVOT_R }
                "arm_left" -> { limb = pose.armL; pivot = FamilyRig.ARM_PIVOT_L }
                "arm_right" -> { limb = pose.armR; pivot = FamilyRig.ARM_PIVOT_R }
                else -> { limb = null; pivot = null }
            }
            if (limb == null || pivot == null) drawShapes(shapes)
            else withTransform({ translate(0f, -limb.lift); rotate(limb.angle * DEG, Offset(pivot.x, pivot.y)) }) { drawShapes(shapes) }
        }
    }
}

/** Lantern in its own units: handle ring at the origin, body hangs below; [glow] 0..1 scales the halo. */
internal fun DrawScope.drawLantern(scale: Float, glow: Float) {
    withTransform({ scale(scale, scale, Offset.Zero) }) {
        drawCircle(Brush.radialGradient(listOf(Color(0xAAFFE08A), Color(0x00FFE08A)), Offset(0f, 8f), 22f * glow.coerceAtLeast(0.4f)), 22f * glow.coerceAtLeast(0.4f), Offset(0f, 8f))
        drawArc(Color(0xFF5C4020), 180f, 180f, false, Offset(-3.5f, -5f), Size(7f, 7f), style = Stroke(1.2f))
        drawRoundRect(Color(0xFF6B4A22), Offset(-4.5f, 1f), Size(9f, 2f), CornerRadius(1f))
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFF3B0), Color(0xFFFFB23A)), 3f, 13f), Offset(-3.6f, 3f), Size(7.2f, 9f), CornerRadius(1.5f))
        drawRoundRect(Color(0xFF6B4A22), Offset(-3.6f, 3f), Size(7.2f, 9f), CornerRadius(1.5f), style = Stroke(0.9f))
        drawRoundRect(Color(0xFF6B4A22), Offset(-4.5f, 12f), Size(9f, 2f), CornerRadius(1f))
    }
}
