package com.akynex.logicmix.feature.game.nummech

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform

internal enum class Hair { SHORT, PONYTAIL, BALD_SIDES, GREY_SHORT, PIGTAILS }
internal enum class CharacterState { IDLE, SELECTED, WALKING, CARRYING_TORCH, TURNING, ARRIVED }

/** Look of one character; the skeleton and the drawing code are shared by all of them. */
internal class CharacterAppearance(
    val proportions: Proportions,
    val skin: Color, val hairColor: Color, val shirt: Color, val trousers: Color, val shoes: Color,
    val hair: Hair, val beard: Boolean = false, val glasses: Boolean = false, val backpack: Boolean = false,
    val skirt: Boolean = false, val bodyWidth: Float = 1f,
)

internal object CharacterPresets {
    val boy = CharacterAppearance(Proportions(leg = 15f, torso = 16f, arm = 15f, headR = 7.5f), Color(0xFFF2C29B), Color(0xFF5A3A22), Color(0xFF2F6FDE), Color(0xFF27407A), Color(0xFF2A2A33), Hair.SHORT)
    val woman = CharacterAppearance(Proportions(leg = 20f, torso = 20f, arm = 19f, headR = 7f), Color(0xFFF0BE96), Color(0xFF8A4B20), Color(0xFF3FA37A), Color(0xFF6B5B45), Color(0xFF4A3A2A), Hair.PONYTAIL, backpack = true)
    val man = CharacterAppearance(Proportions(leg = 23f, torso = 24f, arm = 22f, headR = 8f), Color(0xFFE6B08A), Color(0xFF3B2A20), Color(0xFFC0562E), Color(0xFF3C4552), Color(0xFF222222), Hair.SHORT, beard = true, bodyWidth = 1.3f)
    val elder = CharacterAppearance(Proportions(leg = 21f, torso = 21f, arm = 20f, headR = 7.5f), Color(0xFFE9BF9E), Color(0xFFD9D9DE), Color(0xFF7A5CB0), Color(0xFF4A4650), Color(0xFF3A3028), Hair.GREY_SHORT, beard = true, glasses = true, bodyWidth = 1.1f)
    val girl = CharacterAppearance(Proportions(leg = 11f, torso = 12f, arm = 11f, headR = 7f), Color(0xFFF5CDA8), Color(0xFFE0A030), Color(0xFFF277B0), Color(0xFFF277B0), Color(0xFFC03A78), Hair.PIGTAILS, skirt = true)

    private val boy2 = CharacterAppearance(boy.proportions, boy.skin, Color(0xFF1E1E22), Color(0xFF2FA0B0), boy.trousers, boy.shoes, Hair.SHORT)

    /** Looks by person index (times are sorted ascending, so the little girl is the fastest). */
    private val byIndex = listOf(girl, boy, woman, man, elder, boy2)
    fun forPerson(index: Int): CharacterAppearance = byIndex[index.coerceIn(0, byIndex.lastIndex)]
}

private fun Pt.o() = Offset(x, y)

private fun DrawScope.limb(a: Pt, b: Pt, c: Pt, w: Float, color: Color) {
    val p = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y) }
    drawPath(p, color, style = Stroke(w, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
}

private fun DrawScope.leg(ap: CharacterAppearance, l: LegPose, shade: Float) {
    val p = ap.proportions
    val trouser = if (ap.skirt) ap.skin else ap.trousers
    limb(l.hip, l.knee, l.ankle, p.leg * 0.2f * ap.bodyWidth.coerceAtMost(1.15f), trouser.shaded(shade))
    drawLine(ap.shoes.shaded(shade), l.ankle.o(), l.toe.o(), p.leg * 0.17f, StrokeCap.Round)
}

private fun DrawScope.arm(ap: CharacterAppearance, a: ArmPose, shade: Float) {
    val w = ap.proportions.arm * 0.16f
    limb(a.shoulder, a.elbow, a.hand, w, ap.shirt.shaded(shade))
    drawCircle(ap.skin.shaded(shade), w * 0.62f, a.hand.o())
}

private fun Color.shaded(f: Float) = if (f >= 1f) this else Color(red * f, green * f, blue * f, alpha)

/**
 * Draws one character with its feet at the origin, facing +x. The caller mirrors the scene transform for the other direction,
 * so text drawn outside this call is never mirrored. Parts are layered far limbs, torso, near leg, head, near arm.
 */
internal fun DrawScope.drawCharacter(ap: CharacterAppearance, pose: BodyPose, highlight: Boolean) {
    val p = ap.proportions
    if (highlight) {
        val big = p.leg + p.torso
        val mid = Offset(0f, -p.leg - p.torso * 0.6f)
        drawCircle(Brush.radialGradient(listOf(Color(0x66FFD54A), Color(0x00FFD54A)), mid, big), big, mid)
    }
    drawOval(Color(0x33000000), Offset(-p.torso * 0.5f, -1.2f), androidx.compose.ui.geometry.Size(p.torso, 2.4f))
    arm(ap, pose.farArm, 0.72f)
    leg(ap, pose.farLeg, 0.72f)
    if (ap.backpack) drawRoundRect(Color(0xFFB5482A), Offset(pose.hip.x - p.torso * 0.42f, pose.neck.y + p.torso * 0.12f), androidx.compose.ui.geometry.Size(p.torso * 0.34f, p.torso * 0.6f), androidx.compose.ui.geometry.CornerRadius(2f))
    val tw = p.torso * 0.5f * ap.bodyWidth
    drawLine(ap.shirt, Offset(pose.hip.x, pose.hip.y + 0.5f), Offset((pose.neck.x + pose.hip.x) / 2f + (pose.neck.x - pose.hip.x) * 0.3f, pose.neck.y + p.torso * 0.08f), tw, StrokeCap.Round)
    if (ap.skirt) {
        val sk = Path().apply { moveTo(pose.hip.x - tw * 0.6f, pose.hip.y - p.torso * 0.25f); lineTo(pose.hip.x + tw * 0.6f, pose.hip.y - p.torso * 0.25f); lineTo(pose.hip.x + tw * 1.1f, pose.hip.y + p.leg * 0.22f); lineTo(pose.hip.x - tw * 1.1f, pose.hip.y + p.leg * 0.22f); close() }
        drawPath(sk, ap.trousers)
    }
    leg(ap, pose.nearLeg, 1f)
    drawLine(ap.skin, pose.neck.o(), Offset(pose.head.x, pose.head.y + p.headR * 0.6f), p.headR * 0.4f, StrokeCap.Round)
    head(ap, pose.head, p.headR)
    arm(ap, pose.nearArm, 1f)
}

private fun DrawScope.head(ap: CharacterAppearance, c: Pt, r: Float) {
    val o = c.o()
    if (ap.beard) drawArc(ap.hairColor, 5f, 170f, true, Offset(o.x - r * 0.9f, o.y - r * 0.55f), androidx.compose.ui.geometry.Size(r * 1.8f, r * 1.75f))
    drawCircle(ap.skin, r, o)
    // hair
    when (ap.hair) {
        Hair.SHORT, Hair.GREY_SHORT, Hair.BALD_SIDES -> drawArc(ap.hairColor, 170f, 200f, true, Offset(o.x - r * 1.04f, o.y - r * 1.06f), androidx.compose.ui.geometry.Size(r * 2.08f, r * 1.7f))
        Hair.PONYTAIL -> {
            drawArc(ap.hairColor, 170f, 200f, true, Offset(o.x - r * 1.04f, o.y - r * 1.06f), androidx.compose.ui.geometry.Size(r * 2.08f, r * 1.7f))
            drawCircle(ap.hairColor, r * 0.38f, Offset(o.x - r * 1.05f, o.y - r * 0.1f))
        }
        Hair.PIGTAILS -> {
            drawArc(ap.hairColor, 170f, 200f, true, Offset(o.x - r * 1.04f, o.y - r * 1.06f), androidx.compose.ui.geometry.Size(r * 2.08f, r * 1.7f))
            drawCircle(ap.hairColor, r * 0.36f, Offset(o.x - r * 0.95f, o.y + r * 0.1f))
            drawCircle(Color(0xFFF277B0), r * 0.2f, Offset(o.x - r * 0.85f, o.y - r * 0.2f))
        }
    }
    val eye = Offset(o.x + r * 0.42f, o.y - r * 0.05f)
    drawCircle(Color(0xFF222222), r * 0.12f, eye)
    drawLine(Color(0x99A04030), Offset(o.x + r * 0.2f, o.y + r * 0.45f), Offset(o.x + r * 0.55f, o.y + r * 0.42f), r * 0.09f, StrokeCap.Round)
    if (ap.glasses) drawCircle(Color(0xFF333333), r * 0.27f, eye, style = Stroke(r * 0.07f))
}

/** Lantern in its own units: handle ring at the origin, body hangs below; [glow] 0..1 scales the halo. */
internal fun DrawScope.drawLantern(scale: Float, glow: Float) {
    withTransform({ scale(scale, scale, Offset.Zero) }) {
        drawCircle(Brush.radialGradient(listOf(Color(0xAAFFE08A), Color(0x00FFE08A)), Offset(0f, 8f), 22f * glow.coerceAtLeast(0.4f)), 22f * glow.coerceAtLeast(0.4f), Offset(0f, 8f))
        drawArc(Color(0xFF5C4020), 180f, 180f, false, Offset(-3.5f, -5f), androidx.compose.ui.geometry.Size(7f, 7f), style = Stroke(1.2f))
        drawRoundRect(Color(0xFF6B4A22), Offset(-4.5f, 1f), androidx.compose.ui.geometry.Size(9f, 2f), androidx.compose.ui.geometry.CornerRadius(1f))
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFF3B0), Color(0xFFFFB23A)), 3f, 13f), Offset(-3.6f, 3f), androidx.compose.ui.geometry.Size(7.2f, 9f), androidx.compose.ui.geometry.CornerRadius(1.5f))
        drawRoundRect(Color(0xFF6B4A22), Offset(-3.6f, 3f), androidx.compose.ui.geometry.Size(7.2f, 9f), androidx.compose.ui.geometry.CornerRadius(1.5f), style = Stroke(0.9f))
        drawRoundRect(Color(0xFF6B4A22), Offset(-4.5f, 12f), androidx.compose.ui.geometry.Size(9f, 2f), androidx.compose.ui.geometry.CornerRadius(1f))
    }
}
