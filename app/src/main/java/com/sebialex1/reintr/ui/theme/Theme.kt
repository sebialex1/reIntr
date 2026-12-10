package com.sebialex1.reintr.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// One tinted neutral ramp. No hue gradients, no glow.
val Ink900 = Color(0xFF111214)
val Ink850 = Color(0xFF17191B)
val Ink800 = Color(0xFF1E2023)
val Ink700 = Color(0xFF2A2D31)
val Ink500 = Color(0xFF6B7078)
val Ink300 = Color(0xFFB7BCC4)
val Ink100 = Color(0xFFECEEF1)
val Accent = Color(0xFF7FB69A) // muted sage from the instrument world

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Ink900,
    background = Ink900,
    onBackground = Ink100,
    surface = Ink850,
    onSurface = Ink100,
    surfaceVariant = Ink800,
    onSurfaceVariant = Ink300,
    outline = Ink700,
    outlineVariant = Ink700.copy(alpha = 0.6f),
    secondary = Ink300,
    onSecondary = Ink900,
    error = Color(0xFFD88A8A),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF3F7256),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFFF4F5F3),
    onBackground = Color(0xFF1B1E20),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1E20),
    surfaceVariant = Color(0xFFECEEEB),
    onSurfaceVariant = Color(0xFF555B60),
    outline = Ink300,
    secondary = Color(0xFF555B60),
)

@Composable
fun ReIntrTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
