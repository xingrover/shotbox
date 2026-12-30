package com.shotbox.app.ui.theme

import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography

/**
 * System font only. v1.4 tightens the display sizes, adds a little negative
 * tracking on large titles and trims the cap-height padding so headings sit
 * closer to the content below them. Body copy stays at 14-16sp.
 */
private val Trimmed = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.Both,
)

private fun style(
    size: Int,
    line: Int,
    weight: FontWeight,
    tracking: Double = 0.0,
) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
    lineHeightStyle = Trimmed,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

val ShotBoxTypography = Typography(
    displaySmall = style(34, 40, FontWeight.Bold, tracking = -0.4),
    displayMedium = style(40, 46, FontWeight.Bold, tracking = -0.5),
    headlineLarge = style(30, 36, FontWeight.Bold, tracking = -0.3),
    headlineMedium = style(26, 32, FontWeight.SemiBold, tracking = -0.2),
    headlineSmall = style(23, 30, FontWeight.SemiBold),
    titleLarge = style(20, 26, FontWeight.SemiBold),
    titleMedium = style(16, 22, FontWeight.SemiBold),
    titleSmall = style(14, 20, FontWeight.Medium),
    bodyLarge = style(16, 26, FontWeight.Normal),
    bodyMedium = style(14, 22, FontWeight.Normal),
    bodySmall = style(12, 18, FontWeight.Normal),
    labelLarge = style(14, 20, FontWeight.SemiBold),
    labelMedium = style(12, 16, FontWeight.SemiBold),
    labelSmall = style(11, 16, FontWeight.SemiBold),
)

/** Wide-tracked Latin eyebrow used under page titles ("SHOTBOX", "PROJECT 01"). */
val EyebrowStyle = style(11, 14, FontWeight.SemiBold, tracking = 1.6)

/** Tabular figures so shot numbers and durations do not jitter while editing. */
val NumericStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum",
)
