package com.mguuschedule.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.mguuschedule.R

// Полный набор начертаний Inter из локального variable-шрифта (работает офлайн и без GMS)
@OptIn(ExperimentalTextApi::class)
val fontFamily = FontFamily(
    Font(
        resId = R.font.inter,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Normal.weight))
    ),
    Font(
        resId = R.font.inter,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Medium.weight))
    ),
    Font(
        resId = R.font.inter,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.SemiBold.weight))
    ),
    Font(
        resId = R.font.inter,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Bold.weight))
    ),
    Font(
        resId = R.font.inter,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.ExtraBold.weight))
    )
)

private val DisplayLargeBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 57.sp,
    lineHeight = 64.sp,
    letterSpacing = (-0.5).sp,
    fontFeatureSettings = "tnum"
)

private val DisplayMediumBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 45.sp,
    lineHeight = 52.sp,
    letterSpacing = (-0.35).sp,
    fontFeatureSettings = "tnum"
)

private val DisplaySmallBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 36.sp,
    lineHeight = 44.sp,
    letterSpacing = (-0.25).sp,
    fontFeatureSettings = "tnum"
)

private val HeadlineLargeBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 32.sp,
    lineHeight = 40.sp,
    letterSpacing = (-0.4).sp,
    fontFeatureSettings = "tnum"
)

private val HeadlineMediumBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 28.sp,
    lineHeight = 36.sp,
    letterSpacing = (-0.25).sp,
    fontFeatureSettings = "tnum"
)

private val HeadlineSmallBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 24.sp,
    lineHeight = 32.sp,
    letterSpacing = (-0.15).sp,
    fontFeatureSettings = "tnum"
)

private val TitleLargeBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 22.sp,
    lineHeight = 28.sp,
    letterSpacing = (-0.1).sp,
    fontFeatureSettings = "tnum"
)

private val TitleMediumBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 24.sp,
    letterSpacing = 0.sp,
    fontFeatureSettings = "tnum"
)

private val TitleSmallBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.05.sp,
    fontFeatureSettings = "tnum"
)

private val BodyLargeBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
    lineHeight = 24.sp,
    letterSpacing = 0.15.sp,
    fontFeatureSettings = "tnum"
)

private val BodyMediumBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.15.sp,
    fontFeatureSettings = "tnum"
)

private val BodySmallBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.2.sp,
    fontFeatureSettings = "tnum"
)

private val LabelLargeBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.05.sp,
    fontFeatureSettings = "tnum"
)

private val LabelMediumBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.25.sp,
    fontFeatureSettings = "tnum"
)

private val LabelSmallBase = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.3.sp,
    fontFeatureSettings = "tnum"
)

// Material 3 Expressive Type Scale (all 15 baseline + 15 *Emphasized twins) on local Inter variable font.
// Every emphasized twin preserves exact fontSize and lineHeight while stepping weight up for layout stability.
val AppTypography = Typography(
    displayLarge = DisplayLargeBase,
    displayMedium = DisplayMediumBase,
    displaySmall = DisplaySmallBase,
    headlineLarge = HeadlineLargeBase,
    headlineMedium = HeadlineMediumBase,
    headlineSmall = HeadlineSmallBase,
    titleLarge = TitleLargeBase,
    titleMedium = TitleMediumBase,
    titleSmall = TitleSmallBase,
    bodyLarge = BodyLargeBase,
    bodyMedium = BodyMediumBase,
    bodySmall = BodySmallBase,
    labelLarge = LabelLargeBase,
    labelMedium = LabelMediumBase,
    labelSmall = LabelSmallBase,
    displayLargeEmphasized = DisplayLargeBase.copy(fontWeight = FontWeight.ExtraBold),
    displayMediumEmphasized = DisplayMediumBase.copy(fontWeight = FontWeight.ExtraBold),
    displaySmallEmphasized = DisplaySmallBase.copy(fontWeight = FontWeight.ExtraBold),
    headlineLargeEmphasized = HeadlineLargeBase.copy(fontWeight = FontWeight.ExtraBold),
    headlineMediumEmphasized = HeadlineMediumBase.copy(fontWeight = FontWeight.ExtraBold),
    headlineSmallEmphasized = HeadlineSmallBase.copy(fontWeight = FontWeight.ExtraBold),
    titleLargeEmphasized = TitleLargeBase.copy(fontWeight = FontWeight.ExtraBold),
    titleMediumEmphasized = TitleMediumBase.copy(fontWeight = FontWeight.Bold),
    titleSmallEmphasized = TitleSmallBase.copy(fontWeight = FontWeight.Bold),
    bodyLargeEmphasized = BodyLargeBase.copy(fontWeight = FontWeight.SemiBold),
    bodyMediumEmphasized = BodyMediumBase.copy(fontWeight = FontWeight.SemiBold),
    bodySmallEmphasized = BodySmallBase.copy(fontWeight = FontWeight.SemiBold),
    labelLargeEmphasized = LabelLargeBase.copy(fontWeight = FontWeight.Bold),
    labelMediumEmphasized = LabelMediumBase.copy(fontWeight = FontWeight.Bold),
    labelSmallEmphasized = LabelSmallBase.copy(fontWeight = FontWeight.Bold)
)
