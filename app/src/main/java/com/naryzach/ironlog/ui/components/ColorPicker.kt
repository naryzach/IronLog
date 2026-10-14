package com.naryzach.ironlog.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A round colour chip; the selected one gets a heavy outline and a tick. */
@Composable
fun ColorSwatch(argb: Long, selected: Boolean, modifier: Modifier = Modifier, size: Dp = 36.dp, onClick: () -> Unit) {
    val color = Color(argb)
    Box(
        modifier.size(size).clip(CircleShape).background(color)
            .border(BorderStroke(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Filled.Check, "Selected", Modifier.size(size / 2), tint = readableOn(color))
    }
}

/** Black or white, whichever reads better on [c]. */
fun readableOn(c: Color): Color = if (c.red * 0.299f + c.green * 0.587f + c.blue * 0.114f > 0.5f) Color.Black else Color.White

/** "#RRGGBB" to an opaque ARGB long, or null if it isn't six hex digits. */
fun parseHexColor(text: String): Long? =
    text.trim().removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)?.let { 0xFF000000 or it }

/**
 * Pick from [presets] or type a hex value. [onDefault] (if given) shows a "Default" button that puts the colour back to
 * whatever the app uses when the user hasn't chosen one.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorChoiceDialog(
    title: String,
    current: Long,
    presets: List<Long>,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
    onDefault: (() -> Unit)? = null,
) {
    var text by remember { mutableStateOf("#%06X".format(current and 0xFFFFFF)) }
    val parsed = parseHexColor(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    presets.forEach { argb -> ColorSwatch(argb, selected = parsed == argb) { text = "#%06X".format(argb and 0xFFFFFF) } }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(parsed?.let { Color(it) } ?: Color.Transparent).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    OutlinedTextField(
                        text, { text = it.take(7) }, singleLine = true, label = { Text("Hex color") },
                        isError = parsed == null, supportingText = { Text(if (parsed == null) "Use 6 digits, like #1E88E5" else "Looks good") },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = { TextButton({ parsed?.let(onConfirm) }, enabled = parsed != null) { Text("Use color") } },
        dismissButton = {
            Row {
                if (onDefault != null) TextButton(onDefault) { Text("Default") }
                TextButton(onDismiss) { Text("Cancel") }
            }
        },
    )
}
