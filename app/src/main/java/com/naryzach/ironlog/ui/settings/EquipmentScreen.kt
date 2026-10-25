package com.naryzach.ironlog.ui.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.data.settings.Defaults
import com.naryzach.ironlog.data.settings.PlateInventory
import com.naryzach.ironlog.domain.PlateCalculator
import com.naryzach.ironlog.ui.components.BarbellDiagram
import com.naryzach.ironlog.ui.components.ColorChoiceDialog
import com.naryzach.ironlog.ui.components.SectionTitle
import com.naryzach.ironlog.ui.components.rememberPlateColors
import com.naryzach.ironlog.ui.components.container
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EquipmentScreen(onBack: () -> Unit) {
    val c = container()
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()
    val unit = settings.unit
    var colorFor by remember { mutableStateOf<Double?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bars & plates") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Tell IronLog what you have and it will only ever suggest plate combinations you can actually build. Everything below is in ${unit.label}.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val sample = remember(settings.barWeight, settings.plates) {
                PlateCalculator.compute(settings.barWeight + 2 * (if (unit == WeightUnit.KG) 47.5 else 105.0), settings.barWeight, settings.plates)
            }
            BarbellDiagram(sample, unit, height = 110.dp)

            SectionTitle("Bar weights")
            var bar by remember(unit, settings.barWeight) { mutableStateOf(formatWeight(settings.barWeight)) }
            var ez by remember(unit, settings.ezBarWeight) { mutableStateOf(formatWeight(settings.ezBarWeight)) }
            var trap by remember(unit, settings.trapBarWeight) { mutableStateOf(formatWeight(settings.trapBarWeight)) }
            var smith by remember(unit, settings.smithBarWeight) { mutableStateOf(formatWeight(settings.smithBarWeight)) }
            var plateLoaded by remember(unit, settings.plateLoadedBarWeight) { mutableStateOf(formatWeight(settings.plateLoadedBarWeight)) }
            var handle by remember(unit, settings.dumbbellHandleWeight) { mutableStateOf(formatWeight(settings.dumbbellHandleWeight)) }
            fun save() = scope.launch {
                c.settings.setBarWeights(
                    unit,
                    bar.toDoubleOrNull() ?: Defaults.bar(unit), ez.toDoubleOrNull() ?: Defaults.ezBar(unit),
                    trap.toDoubleOrNull() ?: Defaults.trapBar(unit), smith.toDoubleOrNull() ?: Defaults.smithBar(unit),
                    handle.toDoubleOrNull() ?: Defaults.dumbbellHandle(unit),
                    plateLoaded.toDoubleOrNull() ?: Defaults.plateLoadedBar(unit),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeightField("Barbell", bar, { bar = it }, Modifier.weight(1f))
                WeightField("EZ bar", ez, { ez = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeightField("Trap bar", trap, { trap = it }, Modifier.weight(1f))
                WeightField("Smith bar", smith, { smith = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeightField("Plate-loaded sled", plateLoaded, { plateLoaded = it }, Modifier.weight(1f))
                WeightField("Dumbbell handle", handle, { handle = it }, Modifier.weight(1f))
            }
            OutlinedButton(onClick = { save() }) { Text("Save bar weights") }

            SectionTitle("Plates for barbells")
            Text(
                "Tap a plate's color dot to match it to the plates in your gym.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PlateInventoryEditor(settings.plates, unit, onPickColor = { colorFor = it }) { scope.launch { c.settings.setPlates(unit, it) } }
            TextButton({ scope.launch { c.settings.setPlates(unit, Defaults.plates(unit)) } }) { Text("Reset to a typical gym set") }

            SectionTitle("Plates for dumbbells")
            Text(
                "Only needed if you load dumbbell handles with plates. Switch between fixed and plate-loaded dumbbells from the weight sheet during a workout.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PlateInventoryEditor(settings.dumbbellPlates, unit, onPickColor = { colorFor = it }) { scope.launch { c.settings.setDumbbellPlates(unit, it) } }
            TextButton({ scope.launch { c.settings.setDumbbellPlates(unit, Defaults.dumbbellPlates(unit)) } }) { Text("Reset dumbbell plates") }

            if (settings.plateColors.isNotEmpty()) {
                SectionTitle("Plate colors")
                TextButton({ scope.launch { c.settings.resetPlateColors(unit) } }) { Text("Reset plate colors to standard") }
            }
        }
    }

    colorFor?.let { w ->
        val plateColor = rememberPlateColors(unit)
        ColorChoiceDialog(
            title = "${formatWeight(w)} ${unit.label} plate",
            current = plateColor(w).toArgb().toLong() and 0xFFFFFFFFL,
            presets = platePresets,
            onConfirm = { argb -> scope.launch { c.settings.setPlateColor(unit, w, argb) }; colorFor = null },
            onDismiss = { colorFor = null },
            onDefault = { scope.launch { c.settings.setPlateColor(unit, w, null) }; colorFor = null },
        )
    }
}

private val platePresets = listOf(
    0xFFD32F2F, 0xFFF57C00, 0xFFF2C300, 0xFF2E9E5B, 0xFF1E5FBF, 0xFF7B1FA2,
    0xFFE91E63, 0xFF00897B, 0xFFF2F2F2, 0xFFBDBDBD, 0xFF6B7683, 0xFF2B2F3A,
)

@Composable
private fun WeightField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value, { onChange(it.filter { ch -> ch.isDigit() || ch == '.' }) }, label = { Text(label) }, singleLine = true, modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

/** Editable list of plate weights with how many of each you own (total plates; two make a pair). */
@Composable
private fun PlateInventoryEditor(inventory: PlateInventory, unit: WeightUnit, onPickColor: (Double) -> Unit, onChange: (PlateInventory) -> Unit) {
    var adding by remember { mutableStateOf("") }
    val plateColor = rememberPlateColors(unit)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        inventory.entries.sortedByDescending { it.key }.forEach { (weight, count) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(plateColor(weight))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .clickable(onClickLabel = "Change plate color") { onPickColor(weight) },
                )
                Text("${formatWeight(weight)} ${unit.label}", Modifier.width(88.dp), fontWeight = FontWeight.Medium)
                IconButton({ onChange(if (count <= 1) inventory - weight else inventory + (weight to count - 1)) }) { Icon(Icons.Filled.Remove, "Fewer") }
                Text("$count", Modifier.width(28.dp), fontWeight = FontWeight.Bold)
                IconButton({ onChange(inventory + (weight to count + 1)) }) { Icon(Icons.Filled.Add, "More") }
                Text(
                    if (count % 2 == 1) "${count / 2} pairs + 1 spare" else "${count / 2} pairs", Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton({ onChange(inventory - weight) }) { Icon(Icons.Filled.Delete, "Remove ${formatWeight(weight)}") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                adding, { adding = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("Add plate (${unit.label})") },
                singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            Button(
                onClick = { adding.toDoubleOrNull()?.takeIf { it > 0 }?.let { onChange(inventory + (it to ((inventory[it] ?: 0) + 2))); adding = "" } },
                enabled = adding.toDoubleOrNull()?.let { it > 0 } == true,
            ) { Text("Add pair") }
        }
    }
}
