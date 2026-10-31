package com.naryzach.ironlog.wear.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme

val WearPrimary = Color(0xFFF5A524) // IronLog Warm Amber Accent
val WearPrimaryVariant = Color(0xFFE5484D)
val WearSuccess = Color(0xFF2E9E5B)
val WearSurface = Color(0xFF141416)
val WearBackground = Color(0xFF000000)
val WearOnBackground = Color(0xFFFFFFFF)
val WearOnSurface = Color(0xFFE5E7EB)
val WearOnSurfaceVariant = Color(0xFF9CA3AF)

private val WearColorPalette = Colors(
    primary = WearPrimary,
    primaryVariant = WearPrimaryVariant,
    secondary = WearSuccess,
    background = WearBackground,
    surface = WearSurface,
    onPrimary = Color.Black,
    onSecondary = Color.White,
    onBackground = WearOnBackground,
    onSurface = WearOnSurface,
    onSurfaceVariant = WearOnSurfaceVariant,
)

@Composable
fun IronLogWearTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colors = WearColorPalette,
        content = content,
    )
}
