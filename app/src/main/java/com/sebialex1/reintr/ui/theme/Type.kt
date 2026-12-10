package com.sebialex1.reintr.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection

private val systemSans = FontFamily.SansSerif
private val systemMono = FontFamily.Monospace

val AppTypography = Typography().copy(
    displayLarge = Typography().displayLarge.copy(fontFamily = systemSans, textDirection = TextDirection.Content),
    headlineMedium = Typography().headlineMedium.copy(fontFamily = systemSans, textDirection = TextDirection.Content),
    titleLarge = Typography().titleLarge.copy(fontFamily = systemSans),
    titleMedium = Typography().titleMedium.copy(fontFamily = systemSans),
    bodyLarge = Typography().bodyLarge.copy(fontFamily = systemSans),
    bodyMedium = Typography().bodyMedium.copy(fontFamily = systemSans),
    labelLarge = Typography().labelLarge.copy(fontFamily = systemSans),
    labelMedium = Typography().labelMedium.copy(fontFamily = systemSans),
    // Figures use tabular numerals through the monospace partner family.
    bodySmall = Typography().bodySmall.copy(fontFamily = systemMono),
)
