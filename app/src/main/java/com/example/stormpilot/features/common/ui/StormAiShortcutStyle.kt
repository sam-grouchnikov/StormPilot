package com.example.stormpilot.features.common.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.stormpilot.ui.theme.extendedColors

@Composable
internal fun stormAiShortcutBorder(): BorderStroke {
    val colors = MaterialTheme.extendedColors
    val borderColor = colors.search.stormAiGradientStart.takeUnless { it == Color.White }
        ?: colors.stormAi.glowStop1
    return BorderStroke(2.dp, borderColor)
}

@Composable
internal fun stormAiShortcutColors(): List<Color> {
    val colors = MaterialTheme.extendedColors.search
    return listOf(colors.stormAiGradientStart, colors.stormAiGradientEnd)
}

@Composable
internal fun stormAiShortcutBrush(): Brush = Brush.linearGradient(stormAiShortcutColors())

@Composable
internal fun Modifier.stormAiShortcutGradient(): Modifier {
    val gradient = stormAiShortcutBrush()
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            onDrawWithContent {
                drawContent()
                drawRect(gradient, blendMode = BlendMode.SrcIn)
            }
        }
}
