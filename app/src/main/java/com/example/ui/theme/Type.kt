@file:OptIn(ExperimentalTextApi::class)

package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

private fun vazirmatn(weight: FontWeight) = Font(
    resId = R.font.vazirmatn,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

/** Vazirmatn is a variable font, so every weight below is a real cut rather than a faked bold. */
val VazirmatnFontFamily = FontFamily(
    vazirmatn(FontWeight.Normal),
    vazirmatn(FontWeight.Medium),
    vazirmatn(FontWeight.SemiBold),
    vazirmatn(FontWeight.Bold),
    vazirmatn(FontWeight.ExtraBold),
    vazirmatn(FontWeight.Black)
)

// Persian script stacks marks above and below the line, so line heights run looser than the
// Material defaults, and letter spacing stays at zero because the letters join.
private fun style(size: Int, line: Int, weight: FontWeight) = TextStyle(
    fontFamily = VazirmatnFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = 0.sp
)

internal val PrivacyTypography = Typography(
    displayLarge = style(57, 76, FontWeight.Normal),
    displayMedium = style(45, 62, FontWeight.Normal),
    displaySmall = style(36, 50, FontWeight.Normal),
    headlineLarge = style(32, 46, FontWeight.Medium),
    headlineMedium = style(28, 40, FontWeight.Medium),
    headlineSmall = style(24, 36, FontWeight.Medium),
    titleLarge = style(22, 32, FontWeight.Medium),
    titleMedium = style(16, 26, FontWeight.SemiBold),
    titleSmall = style(14, 22, FontWeight.SemiBold),
    bodyLarge = style(16, 27, FontWeight.Normal),
    bodyMedium = style(14, 23, FontWeight.Normal),
    bodySmall = style(12, 20, FontWeight.Normal),
    labelLarge = style(14, 22, FontWeight.SemiBold),
    labelMedium = style(12, 18, FontWeight.SemiBold),
    labelSmall = style(11, 16, FontWeight.Medium),
    displayLargeEmphasized = style(57, 76, FontWeight.Black),
    displayMediumEmphasized = style(45, 62, FontWeight.Black),
    displaySmallEmphasized = style(36, 50, FontWeight.Black),
    headlineLargeEmphasized = style(32, 46, FontWeight.ExtraBold),
    headlineMediumEmphasized = style(28, 40, FontWeight.ExtraBold),
    headlineSmallEmphasized = style(24, 36, FontWeight.ExtraBold),
    titleLargeEmphasized = style(22, 32, FontWeight.Bold),
    titleMediumEmphasized = style(16, 26, FontWeight.Bold),
    titleSmallEmphasized = style(14, 22, FontWeight.Bold),
    bodyLargeEmphasized = style(16, 27, FontWeight.Medium),
    bodyMediumEmphasized = style(14, 23, FontWeight.Medium),
    bodySmallEmphasized = style(12, 20, FontWeight.Medium),
    labelLargeEmphasized = style(14, 22, FontWeight.Bold),
    labelMediumEmphasized = style(12, 18, FontWeight.Bold),
    labelSmallEmphasized = style(11, 16, FontWeight.Bold)
)
