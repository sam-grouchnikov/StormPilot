package com.example.stormpilot.features.common.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

internal val StormAiBolt = ImageVector.Builder(
    name = "StormAI Bolt",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).addPath(
    pathData = PathParser().parsePathString(
        // The curved notch in the bolt leaves a transparent gap around the sparkle.
        "M17.8,2 L10.2,4 L4.5,13.3 L10,13 L4,22 L18.6,9.9 H11.9 L14.7,6.4 " +
            "L13.5,5.9 C16.1,5.3 16.8,4.5 17.8,2 Z " +
            "M18.4,2.45 C18.98,4.75 19.55,5.32 21.85,5.9 C19.55,6.48 18.98,7.05 18.4,9.35 " +
            "C17.82,7.05 17.25,6.48 14.95,5.9 C17.25,5.32 17.82,4.75 18.4,2.45 Z",
    ).toNodes(),
    fill = SolidColor(Color.White),
).build()
