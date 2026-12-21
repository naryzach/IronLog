package com.naryzach.ironlog.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.naryzach.ironlog.domain.SupersetMarks

// Six colors that are easy to tell apart, in an order where neighbors are far apart in hue (blue, orange, purple,
// green, rose, teal). They are fixed rather than taken from the accent color, so a superset never looks like the
// rest of the screen. The light set is dark enough to read as text on white, the dark set light enough on black.
private val Light = listOf(
    Color(0xFF2F6FDE), Color(0xFFE0700F), Color(0xFF8A4FD3), Color(0xFF1F9A55), Color(0xFFD63A6E), Color(0xFF0E8FA3),
)
private val Dark = listOf(
    Color(0xFF7DA9FF), Color(0xFFFFA95C), Color(0xFFC6A0FF), Color(0xFF6ED49A), Color(0xFFFF8DB0), Color(0xFF5DD3E6),
)

/** The color of superset [slot] (a [com.naryzach.ironlog.domain.SupersetMark.slot]) for the current theme. */
@Composable
@ReadOnlyComposable
fun supersetColor(slot: Int): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return (if (dark) Dark else Light)[slot.mod(SupersetMarks.SLOTS)]
}

/** [card] with a faint wash of a superset's [accent] over it, so the whole card belongs to the superset. */
fun supersetTint(card: Color, accent: Color): Color = lerp(card, accent, 0.09f)
