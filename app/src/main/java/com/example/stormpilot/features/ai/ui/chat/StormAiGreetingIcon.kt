package com.example.stormpilot.features.ai.ui.chat

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.example.stormpilot.core.isAppInDarkMode
import com.example.stormpilot.ui.theme.extendedColors
import kotlin.math.PI
import kotlin.math.sin

private const val GlyphMillis = 1_130
private const val SwitchMillis = 510
private const val DrawingSize = 88f

private enum class StormGlyph { Radar, Cloud, Lightning, Sparkle }

@Composable
internal fun StormAiGreetingIcon(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.extendedColors.stormAi
    val darkMode = isAppInDarkMode()
    val glyphCount = StormGlyph.entries.size
    val transition = rememberInfiniteTransition(label = "StormAI greeting")
    val cycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = glyphCount.toFloat(),
        animationSpec = infiniteRepeatable(tween(GlyphMillis * glyphCount, easing = LinearEasing)),
        label = "Storm glyph sequence",
    )

    Box(
        modifier.drawWithCache {
            val glyphs = if (darkMode) {
                StormGlyphDrawing(colors.glowStop1, colors.glowStop2, colors.glowStop3)
            } else {
                StormGlyphDrawing(Color(0xFF246BDD), Color(0xFF7845D6), Color(0xFFD52CB7))
            }
            val drawingScale = size.minDimension / DrawingSize
            onDrawBehind {
                val step = cycle.toInt()
                val phase = cycle - step
                val progress = (phase * GlyphMillis / SwitchMillis).coerceIn(0f, 1f)
                val blend = progress * progress * (3f - 2f * progress)
                val current = StormGlyph.entries[step % glyphCount]
                val previous = StormGlyph.entries[(step + glyphCount - 1) % glyphCount]

                translate(center.x, center.y) {
                    scale(drawingScale, pivot = Offset.Zero) {
                        glyphs.draw(
                            this,
                            glyph = previous,
                            phase = 1f,
                            opacity = 1f - blend,
                            zoom = 1f - 0.15f * blend,
                            rotation = -21f * blend,
                        )
                        glyphs.draw(
                            this,
                            glyph = current,
                            phase = phase,
                            opacity = blend,
                            zoom = 0.84f + 0.16f * blend,
                            rotation = 25f * (1f - blend),
                        )
                    }
                }
            }
        },
    )
}

private class StormGlyphDrawing(
    private val blue: Color,
    private val violet: Color,
    private val pink: Color,
) {
    private val gradient = Brush.linearGradient(
        0f to blue,
        0.49f to violet,
        1f to pink,
        start = Offset(-24f, -16f),
        end = Offset(23f, 18f),
    )
    private val starGradient = Brush.linearGradient(
        0f to blue,
        0.49f to violet,
        1f to pink,
        start = Offset(-1f, 0.5f),
        end = Offset(0.8f, -0.65f),
    )
    private val solidPink = SolidColor(pink)
    private val solidBlue = SolidColor(blue)
    private val rainColors = listOf(blue, violet, pink)
    private val sweep = Brush.sweepGradient(
        0f to blue.copy(alpha = 0.68f),
        0.14f to violet.copy(alpha = 0.28f),
        0.29f to pink.copy(alpha = 0f),
        1f to blue.copy(alpha = 0f),
        center = Offset.Zero,
    )
    private val cloud = Path().apply {
        moveTo(-15f, 7f)
        cubicTo(-26f, 7f, -25f, -9f, -14f, -9f)
        cubicTo(-12f, -24f, 10f, -24f, 14f, -10f)
        cubicTo(27f, -11f, 28f, 7f, 16f, 7f)
        close()
    }
    private val bolt = Path().apply {
        moveTo(3f, -25f)
        lineTo(-19f, 3f)
        lineTo(-4f, 3f)
        lineTo(-8f, 25f)
        lineTo(20f, -8f)
        lineTo(4f, -8f)
        lineTo(11f, -25f)
        close()
    }
    private val star = Path().apply {
        moveTo(0f, -1f)
        quadraticTo(0.27f, -0.27f, 1f, 0f)
        quadraticTo(0.27f, 0.27f, 0f, 1f)
        quadraticTo(-0.27f, 0.27f, -1f, 0f)
        quadraticTo(-0.27f, -0.27f, 0f, -1f)
        close()
    }

    fun draw(
        scope: DrawScope,
        glyph: StormGlyph,
        phase: Float,
        opacity: Float,
        zoom: Float,
        rotation: Float,
    ) = with(scope) {
        if (opacity <= 0f) return@with
        rotate(rotation, pivot = Offset.Zero) {
            scale(zoom, pivot = Offset.Zero) {
                when (glyph) {
                    StormGlyph.Radar -> drawRadar(phase, opacity)
                    StormGlyph.Cloud -> drawCloud(phase, opacity)
                    StormGlyph.Lightning -> drawLightning(phase, opacity)
                    StormGlyph.Sparkle -> drawSparkle(phase, opacity)
                }
            }
        }
    }

    private fun DrawScope.drawRadar(phase: Float, opacity: Float) {
        rotate(-144f + phase * 360f, pivot = Offset.Zero) {
            drawCircle(sweep, radius = 20f, center = Offset.Zero, alpha = opacity)
            drawLine(
                blue, Offset.Zero, Offset(20f, 0f), strokeWidth = 2.1f,
                cap = StrokeCap.Round, alpha = opacity,
            )
        }
        drawCircle(gradient, 21f, Offset.Zero, alpha = opacity, style = Stroke(2.9f))
        drawCircle(violet, 12f, Offset.Zero, alpha = opacity * 0.58f, style = Stroke(1.5f))
        drawCircle(pink, 2.7f, Offset(-8f, -11f), alpha = opacity)
        drawCircle(blue, 2.4f, Offset(10f, 7f), alpha = opacity)
        drawCircle(violet, 2.5f, Offset.Zero, alpha = opacity)
    }

    private fun DrawScope.drawCloud(phase: Float, opacity: Float) {
        drawPath(cloud, violet, alpha = opacity * 0.28f)
        drawPath(cloud, gradient, alpha = opacity, style = Stroke(3.5f, join = StrokeJoin.Round))
        rainColors.forEachIndexed { index, color ->
            val travel = (phase * 1.9f + index * 0.18f) % 1f
            val x = -10f + index * 10f
            val y = 10f + travel * 9f
            drawLine(
                color = color,
                start = Offset(x, y),
                end = Offset(x - 4f, y + 6f),
                strokeWidth = 2.8f,
                cap = StrokeCap.Round,
                alpha = opacity * sin(travel * PI).toFloat(),
            )
        }
    }

    private fun DrawScope.drawLightning(phase: Float, opacity: Float) {
        val shimmer = sin(phase * PI).toFloat()
        drawPath(bolt, gradient, alpha = opacity)
        drawStar(Offset(21f, -14f), 4f + 2f * shimmer, solidPink, opacity)
        drawStar(Offset(-20f, 13f), 3.5f, solidBlue, opacity)
    }

    private fun DrawScope.drawSparkle(phase: Float, opacity: Float) {
        val shimmer = sin(phase * PI).toFloat()
        drawStar(Offset(-3f, 1f), 21f + 1.2f * shimmer, starGradient, opacity)
        drawStar(Offset(19f, -17f), 7f + 2f * shimmer, solidPink, opacity)
        drawStar(Offset(19f, 16f), 5f, solidBlue, opacity)
    }

    private fun DrawScope.drawStar(position: Offset, radius: Float, brush: Brush, opacity: Float) {
        translate(position.x, position.y) {
            scale(radius, pivot = Offset.Zero) {
                drawPath(star, brush, alpha = opacity)
            }
        }
    }
}
