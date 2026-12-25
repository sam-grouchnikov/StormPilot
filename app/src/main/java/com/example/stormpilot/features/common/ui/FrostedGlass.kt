package com.example.stormpilot.features.common.ui

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.stormpilot.core.isAppInDarkMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

private val DarkGlassRim = Brush.verticalGradient(
    listOf(Color.LightGray.copy(alpha = 0.3f), Color.Gray.copy(alpha = 0.3f)),
)

@Composable
internal fun frostedGlassRim(): Brush {
    if (isAppInDarkMode()) return DarkGlassRim

    val colors = MaterialTheme.colorScheme
    return Brush.verticalGradient(
        listOf(colors.outlineVariant.copy(alpha = 0.65f), colors.outline.copy(alpha = 0.40f)),
    )
}

@Composable
internal fun Modifier.frostedGlass(backdrop: HazeState, shape: Shape): Modifier {
    val colors = MaterialTheme.colorScheme
    val surface = colors.surfaceContainerLowest
    val lowerTint = if (isAppInDarkMode()) surface else colors.surfaceContainerHighest
    val glassFill = Brush.verticalGradient(
        listOf(surface.copy(alpha = 0.65f), lowerTint.copy(alpha = 0.40f)),
    )
    val glassStyle = HazeStyle(
        backgroundColor = surface,
        tint = HazeTint(Color.Transparent),
        blurRadius = 20.dp,
        noiseFactor = 0f,
        fallbackTint = HazeTint(surface.copy(alpha = 0.78f)),
    )

    return clip(shape)
        .hazeEffect(backdrop, style = glassStyle)
        .background(glassFill)
}
