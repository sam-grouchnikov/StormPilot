package com.example.stormpilot.features.navigation.ui.components

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateInt
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stormpilot.features.navigation.ui.TabDest
import com.example.stormpilot.ui.theme.extendedColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

private const val SelectionAnimationMillis = 70
private const val PillAnimationMillis = 100
private val LeadingEdgeEasing = CubicBezierEasing(0.32f, 0.38f, 0.27f, 1.18f)
private val TrailingEdgeEasing = CubicBezierEasing(0.32f, 0.24f, 0.27f, 1f)

private val PillColor = Color(0xFFFEFEFE)
private val UnselectedTabColor = Color(0xFF9593A8)
private val PillGlow = Shadow(radius = 8.dp, color = Color(0xFF6B5CFF), alpha = 0.78f)
private val PillEdgeGlow = Shadow(radius = 3.dp, color = Color(0xFFDAD6FF), alpha = 0.72f)

@Composable
fun FloatingNavBar(
    tabs: List<TabDest>,
    currentRoute: String?,
    navBackdrop: HazeState,
    onTabSelected: (TabDest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val itemStarts = remember(tabs.size) { mutableStateOf(IntArray(tabs.size)) }
    val itemEnds = remember(tabs.size) { mutableStateOf(IntArray(tabs.size)) }

    val selectionTransition = updateTransition(
        targetState = selectedIndex,
        label = "navSelection",
    )
    val animatedPillStart by selectionTransition.animateInt(
        transitionSpec = {
            tween(
                durationMillis = PillAnimationMillis,
                easing = if (targetState < initialState) LeadingEdgeEasing else TrailingEdgeEasing,
            )
        },
        label = "pillStart",
    ) { index ->
        itemStarts.value.getOrElse(index) { 0 }
    }
    val animatedPillEnd by selectionTransition.animateInt(
        transitionSpec = {
            tween(
                durationMillis = PillAnimationMillis,
                easing = if (targetState > initialState) LeadingEdgeEasing else TrailingEdgeEasing,
            )
        },
        label = "pillEnd",
    ) { index ->
        itemEnds.value.getOrElse(index) { 0 }
    }

    val colors = MaterialTheme.extendedColors
    val glassGradient = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 1f),
            MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.62f),
        ),
    )
    val glassRim = Brush.verticalGradient(
        listOf(Color.Gray.copy(alpha = 0.48f), Color.Gray.copy(alpha = 0.06f)),
    )
    val glassStyle = HazeStyle(
        backgroundColor = Color.Black,
        tint = HazeTint(Color.Transparent),
        blurRadius = 20.dp,
        noiseFactor = 0f,
        fallbackTint = HazeTint(Color.Black.copy(alpha = 0.75f)),
    )

    Box(
        modifier = modifier
            .wrapContentWidth()
            .padding(bottom = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .coloredShadow(
                    color = colors.navigation.floatingControlShadow,
                    blurRadius = 6.dp,
                    spread = 1.dp,
                )
                .clip(CircleShape)
                .hazeEffect(navBackdrop, style = glassStyle)
                .background(glassGradient)
                .border(0.5.dp, glassRim, CircleShape),
        )
        Layout(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            content = {
                Box(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                )

                tabs.forEachIndexed { index, tab ->
                    FloatingNavItem(
                        tab = tab,
                        index = index,
                        selectionTransition = selectionTransition,
                        onClick = { onTabSelected(tab) },
                    )
                }
            },
        ) { measurables, constraints ->
            val itemMeasurables = measurables.drop(1)
            val pillMeasurable = measurables[0]
            val preferredWidths = itemMeasurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
            val preferredTotalWidth = preferredWidths.sum()
            val widthScale = minOf(1f, constraints.maxWidth.toFloat() / preferredTotalWidth)
            val itemPlaceables = itemMeasurables.zip(preferredWidths) { item, preferredWidth ->
                item.measure(constraints.copy(minWidth = 0, maxWidth = (preferredWidth * widthScale).toInt()))
            }
            val totalWidth = itemPlaceables.sumOf { it.width }
            val height = itemPlaceables.maxOf { it.height }

            var xCursor = 0
            val starts = IntArray(itemPlaceables.size)
            val ends = IntArray(itemPlaceables.size)
            itemPlaceables.forEachIndexed { index, placeable ->
                starts[index] = xCursor
                xCursor += placeable.width
                ends[index] = xCursor
            }
            itemStarts.value = starts
            itemEnds.value = ends

            val rimClearance = 4.dp.roundToPx()
            val pillStart = animatedPillStart.coerceAtLeast(-rimClearance)
            val pillEnd = animatedPillEnd.coerceAtMost(totalWidth + rimClearance)
            val pillWidth = (pillEnd - pillStart).coerceAtLeast(0)
            val pillPlaceable = pillMeasurable.measure(Constraints.fixed(pillWidth, height))

            layout(totalWidth, height) {
                pillPlaceable.placeRelative(pillStart, 0)
                var x = 0
                itemPlaceables.forEach { placeable ->
                    placeable.placeRelative(x, (height - placeable.height) / 2)
                    x += placeable.width
                }
            }
        }
    }
}

@Composable
private fun FloatingNavItem(
    tab: TabDest,
    index: Int,
    selectionTransition: Transition<Int>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val contentColor by selectionTransition.animateColor(
        transitionSpec = { tween(durationMillis = SelectionAnimationMillis, easing = FastOutSlowInEasing) },
        label = "${tab.route}ContentColor",
    ) { selectedIndex ->
        if (selectedIndex == index) Color.White else UnselectedTabColor
    }
    val fontWeight = if (selectionTransition.targetState == index) FontWeight.Medium else FontWeight.Medium

    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 8.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = tab.title,
                color = contentColor,
                fontSize = 16.sp,
                fontWeight = fontWeight,
                textAlign = TextAlign.Center,
            )
        }
    }
}
