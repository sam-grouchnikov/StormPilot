package com.example.stormpilot.features.ai.ui.chat

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.stormpilot.core.isAppInDarkMode
import com.example.stormpilot.features.common.ui.StormAiBolt
import com.example.stormpilot.ui.theme.extendedColors

private val LoadingBoltSize = 28.dp
private val BoltGray = Color(0xFF77777E)

@Composable
fun ThinkingIndicator() {
    val darkMode = isAppInDarkMode()
    val boltColor = MaterialTheme.extendedColors.search.stormAiGradientStart
    val bolt = rememberVectorPainter(StormAiBolt)
    val transition = rememberInfiniteTransition(label = "StormAI is thinking")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 690, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "StormAI bolt pulse",
    )

    Canvas(
        modifier = Modifier
            .size(LoadingBoltSize)
            .semantics {
                contentDescription = "StormAI is preparing a response"
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        val diameter = size.width * (0.82f + 0.18f * pulse)
        val glyphSize = Size(diameter, diameter)
        translate(left = (size.width - diameter) / 2f, top = (size.height - diameter) / 2f) {
            with(bolt) {
                if (!darkMode) {
                    val outline = 0.55.dp.toPx()
                    for ((x, y) in LightBoltOutline) {
                        translate(x * outline, y * outline) {
                            draw(glyphSize, colorFilter = ColorFilter.tint(BoltGray))
                        }
                    }
                }
                draw(glyphSize, colorFilter = ColorFilter.tint(lerp(BoltGray, boltColor, pulse)))
            }
        }
    }
}

private val LightBoltOutline = listOf(-1f to 0f, 1f to 0f, 0f to -1f, 0f to 1f)
