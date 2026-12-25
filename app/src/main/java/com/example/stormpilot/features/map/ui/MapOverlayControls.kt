package com.example.stormpilot.features.map.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.stormpilot.R
import com.example.stormpilot.features.navigation.ui.components.coloredShadow
import com.example.stormpilot.ui.theme.ExtendedColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapOverlayControls(
    showRadarOverlay: Boolean,
    onRadarOverlayChange: (Boolean) -> Unit,
    showSevereAlertsOverlay: Boolean,
    onSevereAlertsOverlayChange: (Boolean) -> Unit,
    navMode: Boolean,
    is2dNavView: Boolean,
    onNavViewToggleClick: () -> Unit,
    colors: ExtendedColors,
) {
    var showLayersSheet by rememberSaveable { mutableStateOf(false) }
    val anyLayerEnabled = showRadarOverlay || showSevereAlertsOverlay
    val scheme = MaterialTheme.colorScheme

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FilledIconButton(
            onClick = { showLayersSheet = true },
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = if (anyLayerEnabled) {
                    scheme.primary
                } else {
                    colors.navigation.floatingControlContainer
                },
                contentColor = if (anyLayerEnabled) scheme.onPrimary else scheme.onSurface,
            ),
        ) {
            Icon(
                imageVector = Icons.Outlined.Layers,
                contentDescription = "Map layers",
            )
        }

        if (navMode) {
            FilledIconButton(
                onClick = onNavViewToggleClick,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = colors.navigation.floatingControlContainer,
                ),
                modifier = Modifier.coloredShadow(
                    color = colors.navigation.floatingControlShadow,
                    blurRadius = 2.dp,
                ),
            ) {
                Icon(
                    imageVector = if (!is2dNavView) Icons.Outlined.Navigation else Icons.Filled.Crop,
                    contentDescription = if (!is2dNavView) "Enable 2D view" else "Enable 3D view",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }

    if (showLayersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLayersSheet = false },
            containerColor = scheme.surfaceContainerLowest,
            sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Map layers",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp).semantics { heading() },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MapLayerOption(
                        label = "Radar",
                        preview = R.drawable.map_layer_radar_preview,
                        enabled = showRadarOverlay,
                        onEnabledChange = onRadarOverlayChange,
                        modifier = Modifier.weight(1f),
                    )
                    MapLayerOption(
                        label = "Warnings",
                        preview = R.drawable.map_layer_warnings_preview,
                        enabled = showSevereAlertsOverlay,
                        onEnabledChange = onSevereAlertsOverlayChange,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MapLayerOption(
    label: String,
    @DrawableRes preview: Int,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = modifier
            .clip(shape)
            .toggleable(value = enabled, role = Role.Checkbox, onValueChange = onEnabledChange),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(preview),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(shape)
                .border(2.dp, if (enabled) scheme.primary else Color.Transparent, shape),
        )
        Text(
            text = label,
            color = if (enabled) scheme.primary else scheme.onSurface,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}
