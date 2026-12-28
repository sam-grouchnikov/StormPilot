package com.example.stormpilot.features.ai.ui.chat

import android.graphics.ComposeShader
import android.graphics.PorterDuff
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.stormpilot.core.isAppInDarkMode
import com.example.stormpilot.ui.theme.extendedColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

private object StormAiChatMotion : MotionScheme by MotionScheme.standard() {
    override fun <T> defaultSpatialSpec() = tween<T>(
        durationMillis = 380,
        easing = CubicBezierEasing(0.18f, 0.9f, 0.26f, 1f),
    )

    override fun <T> fastEffectsSpec() = tween<T>(
        durationMillis = 240,
        easing = FastOutLinearInEasing,
    )
}

private val HaloSpace = 26.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StormAiChatSheet(
    visible: Boolean,
    hasMessages: Boolean,
    onDismiss: () -> Unit,
    content: @Composable (HazeState) -> Unit,
) {
    var keepMounted by remember { mutableStateOf(false) }
    if (!visible && !keepMounted) return

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    var sheetHeight by remember { mutableIntStateOf(0) }
    val chatBackdrop = rememberHazeState()

    LaunchedEffect(visible) {
        if (visible) {
            // Material opens a newly mounted sheet. Resume it here if an exit was interrupted.
            if (keepMounted) sheetState.show()
            keepMounted = true
        } else {
            if (sheetState.currentValue != SheetValue.Hidden || sheetState.targetValue != SheetValue.Hidden) {
                sheetState.hide()
            }
            keepMounted = false
        }
    }

    val palette = MaterialTheme.extendedColors
    val colors = palette.stormAi
    val darkMode = isAppInDarkMode()
    MaterialTheme(motionScheme = StormAiChatMotion) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            modifier = Modifier.onSizeChanged { sheetHeight = it.height },
            sheetState = sheetState,
            sheetMaxWidth = Dp.Unspecified,
            sheetGesturesEnabled = visible,
            shape = RectangleShape,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            dragHandle = null,
            scrimColor = colors.backdropScrim.copy(alpha = 0.70f),
            contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Top) },
            properties = ModalBottomSheetProperties(
                shouldDismissOnBackPress = visible,
                shouldDismissOnClickOutside = visible,
            ),
        ) {
            val dialogView = LocalView.current
            val sheetColor = MaterialTheme.colorScheme.surfaceContainerLowest
            val border = with(LocalDensity.current) {
                if (darkMode) {
                    Brush.verticalGradient(
                        colors = listOf(colors.glowStop2.copy(alpha = 0.42f), sheetColor),
                        endY = 72.dp.toPx(),
                    )
                } else {
                    lightSheetBorder(
                        colors = listOf(colors.aiOutlineBlue, palette.theme.vibrantPrimary, colors.aiOutlinePink),
                        fadeHeight = 96.dp.toPx(),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.88f)
                    .drawWithCache {
                        val centerY = HaloSpace.toPx()
                        val radius = (size.width * 0.36f).coerceIn(1f, 160.dp.toPx())
                        val left = Offset(size.width * 0.20f, centerY)
                        val right = Offset(size.width * 0.80f, centerY)
                        val leftHalo = cornerHalo(colors.glowStop1, left, radius)
                        val rightHalo = cornerHalo(colors.glowStop3, right, radius)

                        onDrawBehind {
                            if (sheetHeight == 0 || !sheetState.hasExpandedState) return@onDrawBehind

                            // The hidden anchor is the bottom of the full-height dialog.
                            val exposedHeight = dialogView.height - sheetState.requireOffset()
                            val progress = (exposedHeight / sheetHeight).coerceIn(0f, 1f)
                            val entranceGlow = if (sheetState.currentValue == SheetValue.Hidden) {
                                2f * progress * (1f - progress)
                            } else {
                                0f
                            }
                            val alpha = 0.36f * progress + entranceGlow
                            scale(scaleX = 1f, scaleY = centerY / radius, pivot = left) {
                                drawCircle(leftHalo, radius, left, alpha)
                            }
                            scale(scaleX = 1f, scaleY = centerY / radius, pivot = right) {
                                drawCircle(rightHalo, radius, right, alpha)
                            }
                        }
                    }
                    .padding(top = HaloSpace),
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = sheetColor,
                    shadowElevation = 12.dp,
                    border = BorderStroke(if (darkMode) 2.dp else 3.dp, border),
                ) {
                    Box(
                        modifier = Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                            ),
                        ),
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .hazeSource(chatBackdrop)
                                .drawWithCache {
                                    val horizon = if (!hasMessages) {
                                        val centerGlow = if (darkMode) Color(0xFF429CFF) else colors.glowStop1
                                        val middleGlow = if (darkMode) Color(0xFF376FDE) else colors.glowStop2
                                        Brush.radialGradient(
                                            0f to centerGlow.copy(alpha = 0.22f),
                                            0.55f to middleGlow.copy(alpha = 0.10f),
                                            1f to Color.Transparent,
                                            center = Offset(size.width / 2f, size.height),
                                            radius = (size.maxDimension * 0.85f).coerceAtLeast(1f),
                                        )
                                    } else {
                                        null
                                    }
                                    onDrawBehind {
                                        drawRect(sheetColor)
                                        if (horizon != null) drawRect(horizon)
                                    }
                                },
                        )
                        content(chatBackdrop)
                    }
                }
            }
        }
    }
}

private fun lightSheetBorder(colors: List<Color>, fadeHeight: Float): Brush = object : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val edge = LinearGradientShader(Offset.Zero, Offset(size.width, 0f), colors)
        val fade = LinearGradientShader(
            from = Offset.Zero,
            to = Offset(0f, fadeHeight),
            colors = listOf(Color.Black, Color.Black, Color.Transparent),
            colorStops = listOf(0f, 0.16f, 1f),
        )
        return ComposeShader(edge, fade, PorterDuff.Mode.DST_IN)
    }
}

private fun cornerHalo(color: Color, center: Offset, radius: Float): Brush = Brush.radialGradient(
    0f to color.copy(alpha = 0.62f),
    0.55f to color.copy(alpha = 0.22f),
    1f to color.copy(alpha = 0f),
    center = center,
    radius = radius,
)
