package com.ryang.ironlog.ui.settings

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ryang.ironlog.data.Muscle
import com.ryang.ironlog.data.settings.AppSettings
import com.ryang.ironlog.data.settings.BackgroundStyle
import com.ryang.ironlog.data.settings.ColorSlot
import com.ryang.ironlog.data.settings.ThemeMode
import com.ryang.ironlog.ui.body.MuscleMap
import com.ryang.ironlog.ui.components.ColorChoiceDialog
import com.ryang.ironlog.ui.components.ColorSwatch
import com.ryang.ironlog.ui.components.SectionTitle
import com.ryang.ironlog.ui.components.container
import kotlinx.coroutines.launch
import com.ryang.ironlog.ui.components.AppCard

private val presets: Map<ColorSlot, List<Long>> = mapOf(
    ColorSlot.ACCENT to listOf(0xFF2563EB, 0xFFD2470B, 0xFFC62828, 0xFFD81B60, 0xFF8E3FD1, 0xFF4A55C7, 0xFF00796B, 0xFF2E7D32, 0xFF8A8D00, 0xFFB26A00, 0xFF546E7A),
    ColorSlot.SECONDARY to listOf(0xFF475569, 0xFF3F6B86, 0xFF546E7A, 0xFF00796B, 0xFF6B7A3A, 0xFF7B4A7D, 0xFF8A6D3B, 0xFF4A4F57, 0xFFB5472B),
    ColorSlot.MUSCLE_PRIMARY to listOf(0xFFE5484D, 0xFFF76B15, 0xFFE93D82, 0xFFC026D3, 0xFF3E63DD, 0xFF30A46C, 0xFF05A2C2),
    ColorSlot.MUSCLE_SECONDARY to listOf(0xFFF5A524, 0xFFE5C000, 0xFFF28C28, 0xFF8DB600, 0xFF3BA8E0, 0xFF9B8AFB, 0xFF56C2A0),
)

private val slotHints = mapOf(
    ColorSlot.ACCENT to "Buttons, links, the active tab and highlights.",
    ColorSlot.SECONDARY to "Chips, the tab indicator, charts and equipment.",
    ColorSlot.MUSCLE_PRIMARY to "The muscles an exercise mainly works.",
    ColorSlot.MUSCLE_SECONDARY to "The muscles that help.",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val c = container()
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Appearance & colors") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // The whole app re-themes as you choose, but a pinned sample makes the effect easy to judge.
            AppCard(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    MuscleMap(
                        Modifier.weight(1.1f),
                        primary = setOf(Muscle.CHEST, Muscle.QUADS), secondary = setOf(Muscle.FRONT_DELTS, Muscle.TRICEPS, Muscle.ABS),
                        showLabels = false,
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Preview", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = {}, Modifier.fillMaxWidth()) { Text("Finish") }
                        OutlinedButton(onClick = {}, Modifier.fillMaxWidth()) { Text("Add set") }
                        FilterChip(selected = true, onClick = {}, label = { Text("Chest") })
                    }
                }
            }

            SectionTitle("Theme")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { i, m ->
                    SegmentedButton(settings.theme == m, { scope.launch { c.settings.setTheme(m) } }, SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size)) { Text(m.label) }
                }
            }
            SectionTitle("Background")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                BackgroundStyle.entries.forEachIndexed { i, b ->
                    SegmentedButton(settings.background == b, { scope.launch { c.settings.setBackground(b) } }, SegmentedButtonDefaults.itemShape(i, BackgroundStyle.entries.size)) { Text(b.label) }
                }
            }
            Text(
                "Clean is white (or near-black) with outlined cards. Warm and Neutral tint the surfaces. Pure is white in light mode and true black in dark mode, best on OLED screens. This applies to both light and dark themes.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            ColorSlot.entries.forEach { slot ->
                ColorPickerRow(slot, current = settings.color(slot), onPick = { argb -> scope.launch { c.settings.setColor(slot, argb) } })
            }

            TextButton({ scope.launch { c.settings.resetColors(); c.settings.setBackground(BackgroundStyle.CLEAN) } }, Modifier.padding(top = 8.dp)) { Text("Reset colors to default") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPickerRow(slot: ColorSlot, current: Long, onPick: (Long) -> Unit) {
    var custom by remember { mutableStateOf(false) }
    val options = presets.getValue(slot)
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(slot.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(slotHints.getValue(slot), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            options.forEach { argb -> ColorSwatch(argb, selected = argb == current) { onPick(argb) } }
            if (current !in options) ColorSwatch(current, selected = true) {}
            Box(
                Modifier.size(36.dp).clip(CircleShape).border(BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline), CircleShape).clickable { custom = true },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Edit, "Custom color", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    if (custom) HexDialog(slot, current, onDismiss = { custom = false }, onConfirm = { onPick(it); custom = false })
}

@Composable
private fun HexDialog(slot: ColorSlot, current: Long, onDismiss: () -> Unit, onConfirm: (Long) -> Unit) {
    ColorChoiceDialog(slot.label, current, presets.getValue(slot), onConfirm = onConfirm, onDismiss = onDismiss, onDefault = { onConfirm(slot.default) })
}
