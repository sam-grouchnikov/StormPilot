package com.example.stormpilot.features.map.ui.search

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.stormpilot.features.common.ui.StormAiBolt
import com.example.stormpilot.features.common.ui.stormAiShortcutBorder
import com.example.stormpilot.ui.theme.extendedColors

private const val ShortcutStaggerMillis = 55

@Composable
internal fun AnimatedVisibilityScope.SearchShortcutRow(
    containerColor: Color,
    onOpenStormAiChat: () -> Unit,
    onPlaceSearch: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SearchShortcutPill(
            label = "Ask StormAI",
            icon = StormAiBolt,
            containerColor = containerColor,
            entranceIndex = 0,
            isStormAi = true,
            onClick = onOpenStormAiChat,
        )
        SearchShortcutPill("Gas", Icons.Rounded.LocalGasStation, containerColor, entranceIndex = 1) {
            onPlaceSearch("gas")
        }
        SearchShortcutPill("Hotel", Icons.Rounded.Hotel, containerColor, entranceIndex = 2) {
            onPlaceSearch("hotel")
        }
        SearchShortcutPill("Food", Icons.Rounded.Restaurant, containerColor, entranceIndex = 3) {
            onPlaceSearch("restaurant")
        }
    }
}

@Composable
private fun AnimatedVisibilityScope.SearchShortcutPill(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    entranceIndex: Int,
    isStormAi: Boolean = false,
    onClick: () -> Unit,
) {
    val border = if (isStormAi) stormAiShortcutBorder() else null
    val entranceDelay = entranceIndex * ShortcutStaggerMillis
    Surface(
        onClick = onClick,
        modifier = Modifier.animateEnterExit(
            enter = fadeIn(tween(durationMillis = 170, delayMillis = entranceDelay)) +
                scaleIn(
                    initialScale = 0.88f,
                    animationSpec = keyframes {
                        durationMillis = 275
                        delayMillis = entranceDelay
                        0.88f at 0 using LinearOutSlowInEasing
                        1.06f at 150 using FastOutSlowInEasing
                    },
                ),
            exit = ExitTransition.None,
        ),
        shape = CircleShape,
        color = containerColor,
        border = border,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (isStormAi) {
                    MaterialTheme.extendedColors.search.stormAiGradientStart
                } else {
                    LocalContentColor.current
                },
            )
            Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
