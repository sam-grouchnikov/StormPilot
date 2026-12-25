package com.example.stormpilot.features.ai.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

private val LineRevealEasing = CubicBezierEasing(0.30f, 0f, 0.25f, 1f)

@Composable
internal fun AnimatedAssistantText(text: String, animate: Boolean, onLineShown: () -> Unit) {
    val message = remember(text) { AnnotatedString(text.trim()) }
    val textColor = MaterialTheme.colorScheme.onSurface
    val style = MaterialTheme.typography.bodyMedium.copy(color = textColor)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val reveal = remember(message) { Animatable(0f) }
    var started by rememberSaveable(text) { mutableStateOf(false) }
    val revealOnMount = remember(text) { !started }
    val shouldReveal = animate && revealOnMount
    var finished by remember(text) { mutableStateOf(false) }
    val lineShown by rememberUpdatedState(onLineShown)

    BoxWithConstraints {
        val endPadding = with(density) { 16.dp.roundToPx() }
        val textLayout = measurer.measure(
            text = message,
            style = style,
            constraints = Constraints(maxWidth = (constraints.maxWidth - endPadding).coerceAtLeast(0)),
        )
        val lineCount = textLayout.lineCount
        if (lineCount == 0) return@BoxWithConstraints
        val activeLine by remember(reveal, lineCount) {
            derivedStateOf { reveal.value.toInt().coerceIn(0, lineCount - 1) }
        }

        LaunchedEffect(message, lineCount, shouldReveal) {
            if (!shouldReveal || finished) return@LaunchedEffect
            started = true
            reveal.snapTo(0f)
            val lineDuration = (5300 / lineCount).coerceIn(120, 375)
            repeat(lineCount) { line ->
                lineShown()
                reveal.animateTo(line + 1f, tween(durationMillis = lineDuration, easing = LineRevealEasing))
            }
            finished = true
        }

        val showFullText = !shouldReveal || finished
        val visibleHeight = if (showFullText) {
            textLayout.size.height
        } else {
            ceil(textLayout.getLineBottom(activeLine)).toInt()
        }
        val line = activeLine
        val top = textLayout.getLineTop(line)
        val bottom = textLayout.getLineBottom(line)
        val left = textLayout.getLineLeft(line)
        val right = textLayout.getLineRight(line)
        val fadeWidth = with(density) { minOf(30.dp.toPx(), (right - left) * 0.65f + 8.dp.toPx()) }
        val leadingWidth = right - left + fadeWidth

        Box(
            modifier = Modifier
                .size(
                    width = with(density) { (textLayout.size.width + endPadding).toDp() },
                    height = with(density) { visibleHeight.toDp() },
                )
                .semantics { this.text = message }
                .drawBehind {
                    if (showFullText) {
                        drawText(textLayout)
                        return@drawBehind
                    }

                    val fraction = (reveal.value - line).coerceIn(0f, 1f)
                    val edge = left + leadingWidth * fraction

                    clipRect(bottom = top) { drawText(textLayout) }
                    clipRect(top = top, bottom = bottom) {
                        drawText(
                            textLayoutResult = textLayout,
                            brush = Brush.horizontalGradient(
                                0f to textColor,
                                0.22f to textColor.copy(alpha = 0.91f),
                                0.50f to textColor.copy(alpha = 0.50f),
                                0.78f to textColor.copy(alpha = 0.09f),
                                1f to textColor.copy(alpha = 0f),
                                startX = edge - fadeWidth,
                                endX = edge,
                            ),
                        )
                    }
                },
        )
    }
}
