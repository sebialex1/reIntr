package com.sebialex1.reintr.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Restrained "glass": a translucent surface step and a real backdrop blur on
 * API 31+. Used only for navigation and the trace overlay — never for content.
 */
@Composable
fun Modifier.frosted(
    radius: Dp = 16.dp,
    blurRadius: Dp = 18.dp,
    tint: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
): Modifier = this
    .clip(RoundedCornerShape(radius))
    .background(tint)
    .then(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            graphicsLayer { renderEffect = RenderEffect.createBlurEffect(
                blurRadius.toPx(), blurRadius.toPx(), android.graphics.Shader.TileMode.CLAMP
            ) }
        } else {
            Modifier.blur(1.dp)
        }
    )
    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(radius))
    .padding(1.dp)
