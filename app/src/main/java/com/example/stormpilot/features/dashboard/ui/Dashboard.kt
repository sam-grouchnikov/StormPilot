package com.example.stormpilot.features.dashboard.ui

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stormpilot.core.AppSettings
import com.example.stormpilot.features.common.ui.AccountMenuAnchor
import com.example.stormpilot.features.common.ui.stormAiShortcutBorder
import com.example.stormpilot.features.shared.viewmodels.AlertsViewModel
import com.example.stormpilot.features.shared.viewmodels.WeatherViewModel
import com.example.stormpilot.ui.theme.StormPilotTheme
import com.example.stormpilot.ui.theme.extendedColors
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MinimumRefreshIndicatorMillis = 700L

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun RadarPage(
    onOpenSettings: () -> Unit = {},
    onOpenStormAiChat: () -> Unit,
) {
    val colors = MaterialTheme.extendedColors
    val isDarkMode = AppSettings.isDarkMode
    val alertsViewModel: AlertsViewModel = hiltViewModel()
    val weatherViewModel: WeatherViewModel = hiltViewModel()

    StormPilotTheme(
        opaqueNavigationBar = true,
        navigationBarColorOverride = if (isDarkMode) colors.navigation.barSurface else colorScheme.surface,
    ) {
        val dashboardBackground = if (isDarkMode) colorScheme.surfaceDim else colorScheme.surface
        val dashboardWidgetContainerColor = if (isDarkMode) {
            colorScheme.surfaceContainerLow.copy(alpha = 0.85f)
        } else {
            colorScheme.surfaceContainerLowest
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(dashboardBackground),
        ) {
            DashboardOverviewScreen(
                widgetContainerColor = dashboardWidgetContainerColor,
                alertsViewModel = alertsViewModel,
                weatherViewModel = weatherViewModel,
                onOpenStormAiChat = onOpenStormAiChat,
            )

            TopIconRow(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
                alertsViewModel = alertsViewModel,
                weatherViewModel = weatherViewModel,
                onOpenSettings = onOpenSettings,
                onOpenStormAiChat = onOpenStormAiChat,
            )
        }
    }
}

@Composable
fun TopIconRow(
    alertsViewModel: AlertsViewModel = hiltViewModel(),
    @SuppressLint("ModifierParameter") modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit = {},
    onOpenStormAiChat: () -> Unit,
    weatherViewModel: WeatherViewModel = hiltViewModel(),
) {
    val displayCityName by if (AppSettings.useDashboardPlaceholderData) {
        alertsViewModel.cityName.collectAsStateWithLifecycle()
    } else {
        alertsViewModel.cityAndState.collectAsStateWithLifecycle(initialValue = "Locating...")
    }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 20.dp, bottom = 12.dp, start = 24.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = "Location Icon",
                tint = colorScheme.onSurface,
                modifier = Modifier.size(28.dp)
            )
            val locationModifier = Modifier.weight(1f).padding(start = 6.dp)
            if (displayCityName == "Locating...") {
                LoadingLocationLabel(locationModifier)
            } else {
                Text(
                    text = displayCityName,
                    color = colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp,
                    modifier = locationModifier,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            DashboardRefreshButton(alertsViewModel, weatherViewModel)

            AccountMenuAnchor(
                modifier = Modifier.padding(start = with(LocalDensity.current) { 12.toDp() }),
                onClick = onOpenSettings,
            )
        }
    }
}

@Composable
private fun DashboardRefreshButton(
    alertsViewModel: AlertsViewModel,
    weatherViewModel: WeatherViewModel,
) {
    val alertsLocation by alertsViewModel.locationRepository.location.collectAsStateWithLifecycle()
    val weatherLocation by weatherViewModel.locationRepository.location.collectAsStateWithLifecycle()
    val canRefresh = AppSettings.useDashboardPlaceholderData ||
        (alertsLocation != null && weatherLocation != null)
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }

    if (isRefreshing) {
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(24.dp)
                    .semantics { contentDescription = "Refreshing dashboard" },
                color = colorScheme.onSurfaceVariant,
                strokeWidth = 2.dp,
            )
        }
        return
    }

    IconButton(
        enabled = canRefresh,
        onClick = {
            if (!isRefreshing) {
                isRefreshing = true
                scope.launch {
                    try {
                        coroutineScope {
                            launch { delay(MinimumRefreshIndicatorMillis) }
                            val weatherRefresh = weatherViewModel.refresh()
                            val alertsRefresh = alertsViewModel.refresh()
                            weatherRefresh?.join()
                            alertsRefresh?.join()
                        }
                    } finally {
                        isRefreshing = false
                    }
                }
            }
        },
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = colorScheme.onSurfaceVariant,
            disabledContentColor = colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
        ),
    ) {
        Icon(
            imageVector = Icons.Outlined.Refresh,
            contentDescription = "Refresh dashboard",
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
internal fun AskStormAiButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp),
        shape = RoundedCornerShape(20.dp),
        border = stormAiShortcutBorder(),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colorScheme.onSurfaceVariant),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Icon(
            imageVector = StormAiWand,
            contentDescription = null,
            tint = MaterialTheme.extendedColors.search.stormAiGradientStart,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = "Ask StormAI",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        )
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
        )
    }
}

private val StormAiWand = ImageVector.Builder("Wand Stars", 28.dp, 28.dp, 960f, 960f)
    .addPath(
        // Material Symbols Outlined wand_stars, shifted to a zero-based viewport.
        pathData = PathParser().parsePathString(
            "M176,840l-56,-56 301,-302 -181,-45 198,-123 -17,-234 179,151 216,-88 -87,217 " +
                "151,178 -234,-16 -124,198 -45,-181 -301,301Z " +
                "m24,-520 -80,-80 80,-80 80,80 -80,80Z " +
                "m355,197 48,-79 93,7 -60,-71 35,-86 -86,35 -71,-59 7,92 -79,49 90,22 23,90Z " +
                "m165,323 -80,-80 80,-80 80,80 -80,80Z",
        ).toNodes(),
        fill = SolidColor(Color.White),
    )
    .build()
