package com.sebialex1.reintr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Restrained "glass": a translucent surface step and a hairline. Used only
 * for navigation and chrome — never for content, never a hue gradient or glow.
 */
@Composable
fun Modifier.frosted(
    radius: Dp = 16.dp,
    tint: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
): Modifier = this
    .background(tint, RoundedCornerShape(radius))
    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(radius))
    .padding(1.dp)
