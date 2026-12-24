package com.example.stormpilot.features.navigation.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.SweepGradient
import android.os.Build
import android.view.RoundedCorner
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativePaint
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.example.stormpilot.features.common.ui.stormAiShortcutColors

@Composable
internal fun StormAiScreenGlow(
    interactionSource: MutableInteractionSource,
    isRecording: Boolean,
    pulseCount: Int,
    modifier: Modifier = Modifier,
) {
    val pressed by interactionSource.collectIsPressedAsState()
    val glowActive = pressed || isRecording
    val holdGlow = animateFloatAsState(
        targetValue = if (glowActive) 0.8f else 0f,
        animationSpec = tween(durationMillis = if (glowActive) 170 else 300),
        label = "stormAiScreenHoldGlow",
    )
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(pulseCount) {
        if (pulseCount == 0) return@LaunchedEffect
        pulse.snapTo(0f)
        pulse.animateTo(1f, tween(durationMillis = 720, easing = LinearEasing))
    }

    val visible by remember(holdGlow, pulse) {
        derivedStateOf { holdGlow.value > 0f || pulse.value < 1f }
    }
    if (!visible) return

    val gradient = stormAiShortcutColors().map { it.toArgb() }
    val view = LocalView.current
    val transition = rememberInfiniteTransition(label = "stormAiScreenGradient")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 4400, easing = LinearEasing)),
        label = "stormAiScreenGradientAngle",
    )

    Box(
        modifier = modifier.drawWithCache {
            val rimInset = 3.dp.toPx()
            val rippleTravel = 22.dp.toPx()
            val viewport = Rect(rimInset, rimInset, size.width - rimInset, size.height - rimInset)
            val outline = Path().apply {
                fun radius(position: Int): CornerRadius {
                    val screenRadius = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        view.rootWindowInsets?.getRoundedCorner(position)?.radius?.toFloat()
                    } else {
                        null
                    }
                    return CornerRadius(((screenRadius ?: 24.dp.toPx()) - rimInset).coerceAtLeast(0f))
                }
                addRoundRect(
                    RoundRect(
                        rect = viewport,
                        topLeft = radius(RoundedCorner.POSITION_TOP_LEFT),
                        topRight = radius(RoundedCorner.POSITION_TOP_RIGHT),
                        bottomRight = radius(RoundedCorner.POSITION_BOTTOM_RIGHT),
                        bottomLeft = radius(RoundedCorner.POSITION_BOTTOM_LEFT),
                    ),
                )
            }
            val (blue, purple) = gradient
            val shader = SweepGradient(
                viewport.center.x,
                viewport.center.y,
                intArrayOf(blue, purple, blue, purple, blue),
                null,
            )
            val rotation = Matrix()
            val bloomPaint = Paint().apply {
                style = PaintingStyle.Stroke
                strokeWidth = 16.dp.toPx()
                nativePaint.shader = shader
                nativePaint.maskFilter = BlurMaskFilter(15.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
            val edgePaint = Paint().apply {
                style = PaintingStyle.Stroke
                strokeWidth = 5.dp.toPx()
                nativePaint.shader = shader
                nativePaint.maskFilter = BlurMaskFilter(3.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }

            onDrawBehind {
                rotation.setRotate(angle, center.x, center.y)
                shader.setLocalMatrix(rotation)

                val progress = pulse.value
                val pulseAlpha = (progress / 0.12f).coerceAtMost(1f) * (1f - progress)
                val edgeAlpha = maxOf(holdGlow.value, pulseAlpha)
                drawIntoCanvas { canvas ->
                    bloomPaint.alpha = edgeAlpha
                    canvas.drawPath(outline, bloomPaint)
                    edgePaint.alpha = edgeAlpha
                    canvas.drawPath(outline, edgePaint)
                }

                if (pulseAlpha > 0f) {
                    val inset = rippleTravel * LinearOutSlowInEasing.transform(progress)
                    scale(
                        scaleX = ((viewport.width - 2 * inset) / viewport.width).coerceAtLeast(0f),
                        scaleY = ((viewport.height - 2 * inset) / viewport.height).coerceAtLeast(0f),
                    ) {
                        drawIntoCanvas { canvas ->
                            bloomPaint.alpha = 0.72f * pulseAlpha
                            canvas.drawPath(outline, bloomPaint)
                        }
                    }
                }
            }
        },
    )
}
