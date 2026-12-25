package com.example.stormpilot.features.navigation.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import com.example.stormpilot.core.isAppInDarkMode
import com.example.stormpilot.features.common.ui.stormAiShortcutBorder
import com.example.stormpilot.features.common.ui.stormAiShortcutBrush
import com.example.stormpilot.features.common.ui.stormAiShortcutGradient
import com.example.stormpilot.features.navigation.ui.TabDest
import com.example.stormpilot.ui.theme.extendedColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.roundToInt

private const val SelectionAnimationMillis = 240
private val ControlSize = 54.dp
private val SelectionInset = 6.dp
private val TabBarInset = 8.dp
private val MinTabWidth = 44.dp
private val ActiveTabExtraWidth = 66.dp
private val GlassRim = Brush.verticalGradient(
    listOf(Color.LightGray.copy(alpha = 0.3f), Color.Gray.copy(alpha = 0.3f)),
)

@Composable
fun FloatingNavBar(
    tabs: List<TabDest>,
    currentRoute: String?,
    navBackdrop: HazeState,
    onTabSelected: (TabDest) -> Unit,
    micInteractions: MutableInteractionSource,
    isRecording: Boolean,
    isTapRecording: Boolean,
    onMicActivate: (hold: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.extendedColors
    val surface = MaterialTheme.colorScheme.surfaceContainerLowest
    val glassFill = Brush.verticalGradient(
        listOf(surface.copy(alpha = 0.65f), surface.copy(alpha = 0.40f)),
    )
    val glassStyle = HazeStyle(
        backgroundColor = surface,
        tint = HazeTint(Color.Transparent),
        blurRadius = 20.dp,
        noiseFactor = 0f,
        fallbackTint = HazeTint(surface.copy(alpha = 0.78f)),
    )
    val glass = Modifier
        .coloredShadow(
            color = colors.navigation.floatingControlShadow,
            blurRadius = 6.dp,
            spread = 1.dp,
        )
        .clip(CircleShape)
        .hazeEffect(navBackdrop, style = glassStyle)
        .background(glassFill)

    Row(
        modifier = modifier.padding(bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FloatingTabBar(
            tabs = tabs,
            currentRoute = currentRoute,
            glass = glass.border(1.dp, GlassRim, CircleShape),
            onTabSelected = onTabSelected,
            modifier = Modifier.weight(1f),
        )
        StormAiMicButton(
            glass = glass,
            interactionSource = micInteractions,
            isRecording = isRecording,
            isTapRecording = isTapRecording,
            onActivate = onMicActivate,
        )
    }
}

@Composable
private fun StormAiMicButton(
    glass: Modifier,
    interactionSource: MutableInteractionSource,
    isRecording: Boolean,
    isTapRecording: Boolean,
    onActivate: (hold: Boolean) -> Unit,
) {
    val pressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .size(ControlSize)
            .then(glass)
            .border(stormAiShortcutBorder(), CircleShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                hapticFeedbackEnabled = false,
                onClick = { onActivate(false) },
                onLongClick = if (isTapRecording) null else ({ onActivate(pressed) }),
            )
            .semantics { if (isRecording) stateDescription = "Listening" },
        contentAlignment = Alignment.Center,
    ) {
        if (isTapRecording) {
            Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = "Stop recording",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(24.dp),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = "Ask StormAI",
                modifier = Modifier.size(24.dp).stormAiShortcutGradient(),
            )
        }
    }
}

@Composable
private fun FloatingTabBar(
    tabs: List<TabDest>,
    currentRoute: String?,
    glass: Modifier,
    onTabSelected: (TabDest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val selectionTransition = updateTransition(
        targetState = selectedIndex,
        label = "navSelection",
    )
    val expansions = tabs.mapIndexed { index, tab ->
        selectionTransition.animateFloat(
            transitionSpec = { tween(SelectionAnimationMillis, easing = FastOutSlowInEasing) },
            label = "${tab.route}Expansion",
        ) { activeIndex ->
            if (activeIndex == index) 1f else 0f
        }
    }
    val pillColor = if (isAppInDarkMode()) {
        MaterialTheme.colorScheme.outlineVariant
    } else {
        MaterialTheme.extendedColors.navigation.selectedPillContainer
    }
    Box(modifier = modifier.selectableGroup()) {
        Box(modifier = Modifier.matchParentSize().then(glass))
        Layout(
            modifier = Modifier.padding(horizontal = TabBarInset),
            content = {
                Box(
                    modifier = Modifier.drawBehind {
                        drawRoundRect(
                            color = pillColor,
                            cornerRadius = CornerRadius(size.minDimension / 2f),
                        )
                    },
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
            val totalWidth = constraints.maxWidth
            val height = constraints.constrainHeight(ControlSize.roundToPx())
            val pillInset = SelectionInset.roundToPx().coerceAtMost(height / 2)
            val extraWidth = (totalWidth - MinTabWidth.roundToPx() * tabs.size)
                .coerceIn(0, ActiveTabExtraWidth.roundToPx())
            val baseWidth = (totalWidth - extraWidth).toFloat() / tabs.size
            val weights = expansions.map { it.value.coerceIn(0f, 1f) }
            val totalWeight = weights.sum()

            // Share the same extra space across the tabs for every frame of the transition.
            val itemStarts = IntArray(tabs.size)
            var xCursor = 0
            var cumulativeShare = 0f
            var pillStart = 0f
            var pillEnd = 0f
            val itemPlaceables = measurables.drop(1).mapIndexed { index, item ->
                val share = weights[index] / totalWeight
                cumulativeShare += share
                val end = ((index + 1) * baseWidth + extraWidth * cumulativeShare).roundToInt()
                itemStarts[index] = xCursor
                pillStart += xCursor * share
                pillEnd += end * share
                val placeable = item.measure(Constraints.fixed(end - xCursor, height))
                xCursor = end
                placeable
            }
            val pillLeft = pillStart.roundToInt()
            val pillWidth = pillEnd.roundToInt() - pillLeft
            val pill = measurables.first().measure(Constraints.fixed(pillWidth, height - pillInset * 2))

            layout(totalWidth, height) {
                pill.placeRelative(pillLeft, pillInset)
                itemPlaceables.forEachIndexed { index, placeable ->
                    placeable.placeRelative(itemStarts[index], 0)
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
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val iconScale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = tween(
            durationMillis = if (isPressed) 55 else 100,
            easing = LinearOutSlowInEasing,
        ),
        label = "${tab.route}IconScale",
    )
    val colorScheme = MaterialTheme.colorScheme
    val contentColor by selectionTransition.animateColor(
        transitionSpec = { tween(durationMillis = 120, easing = FastOutSlowInEasing) },
        label = "${tab.route}ContentColor",
    ) { selectedIndex ->
        if (selectedIndex == index) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant
    }

    val slideDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) -1 else 1
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .selectable(
                selected = selectionTransition.targetState == index,
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .semantics { contentDescription = tab.title },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        val scale = iconScale
                        scaleX = scale
                        scaleY = scale
                    },
            )
            selectionTransition.AnimatedVisibility(
                visible = { it == index },
                modifier = Modifier.weight(1f, fill = false),
                enter = expandHorizontally(tween(SelectionAnimationMillis), expandFrom = Alignment.Start) +
                    slideInHorizontally(tween(SelectionAnimationMillis)) { slideDirection * it / 3 } +
                    fadeIn(tween(durationMillis = 160, delayMillis = 50)),
                exit = shrinkHorizontally(tween(SelectionAnimationMillis), shrinkTowards = Alignment.Start) +
                    slideOutHorizontally(tween(SelectionAnimationMillis)) { slideDirection * it / 3 } +
                    fadeOut(tween(durationMillis = 100)),
            ) {
                Text(
                    text = tab.title,
                    modifier = Modifier.padding(start = 6.dp).clearAndSetSemantics {},
                    color = contentColor,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
