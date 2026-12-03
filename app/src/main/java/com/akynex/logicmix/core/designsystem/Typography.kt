package com.akynex.logicmix.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import com.akynex.logicmix.R
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Nunito (SIL OFL 1.1, see licenses/Nunito-OFL.txt): rounded game face. CJK glyphs fall back to the system font. */
@OptIn(ExperimentalTextApi::class)
private val Display = FontFamily(
    listOf(
        FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold, FontWeight.Black,
    ).map { w -> Font(R.font.nunito, w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight))) },
)

private val Base = Typography()

private val RawTypography = Typography(
    displayMedium = Base.displayMedium.copy(fontFamily = Display),
    displaySmall = Base.displaySmall.copy(fontFamily = Display),
    headlineSmall = Base.headlineSmall.copy(fontFamily = Display, fontWeight = FontWeight.Bold),
    titleSmall = Base.titleSmall.copy(fontFamily = Display, fontWeight = FontWeight.Bold),
    bodySmall = Base.bodySmall.copy(fontFamily = Display),
    labelSmall = Base.labelSmall.copy(fontFamily = Display, fontWeight = FontWeight.SemiBold),
    displayLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 48.sp, lineHeight = 52.sp),
    headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, letterSpacing = 0.5.sp),
    labelMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
)

/**
 * Все стили используют LineBreak.Paragraph: перенос только по границам слов (для китайского и японского — по правилам
 * языка), без разрыва слова посередине, пока слово помещается в строку.
 */
internal val LogicMixTypography = RawTypography.copy(
    displayLarge = RawTypography.displayLarge.copy(lineBreak = LineBreak.Paragraph),
    displayMedium = RawTypography.displayMedium.copy(lineBreak = LineBreak.Paragraph),
    displaySmall = RawTypography.displaySmall.copy(lineBreak = LineBreak.Paragraph),
    headlineLarge = RawTypography.headlineLarge.copy(lineBreak = LineBreak.Paragraph),
    headlineMedium = RawTypography.headlineMedium.copy(lineBreak = LineBreak.Paragraph),
    headlineSmall = RawTypography.headlineSmall.copy(lineBreak = LineBreak.Paragraph),
    titleLarge = RawTypography.titleLarge.copy(lineBreak = LineBreak.Paragraph),
    titleMedium = RawTypography.titleMedium.copy(lineBreak = LineBreak.Paragraph),
    titleSmall = RawTypography.titleSmall.copy(lineBreak = LineBreak.Paragraph),
    bodyLarge = RawTypography.bodyLarge.copy(lineBreak = LineBreak.Paragraph),
    bodyMedium = RawTypography.bodyMedium.copy(lineBreak = LineBreak.Paragraph),
    bodySmall = RawTypography.bodySmall.copy(lineBreak = LineBreak.Paragraph),
    labelLarge = RawTypography.labelLarge.copy(lineBreak = LineBreak.Paragraph),
    labelMedium = RawTypography.labelMedium.copy(lineBreak = LineBreak.Paragraph),
    labelSmall = RawTypography.labelSmall.copy(lineBreak = LineBreak.Paragraph),
)
