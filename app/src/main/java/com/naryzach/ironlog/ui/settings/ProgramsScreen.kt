package com.naryzach.ironlog.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.data.repo.ProgramSync
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.data.settings.Defaults
import com.naryzach.ironlog.domain.PresetProgram
import com.naryzach.ironlog.domain.Programs
import com.naryzach.ironlog.ui.components.SectionTitle
import com.naryzach.ironlog.ui.components.container
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProgramsScreen(onBack: () -> Unit) {
    val c = container()
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()
    val unit = settings.unit
    val unitLabel = if (unit == WeightUnit.KG) "kg" else "lb"

    val tmInputs = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(settings.trainingMaxKg, unit) {
        for ((id, _) in Programs.CORE_LIFTS) {
            val kg = settings.trainingMaxKg[id]
            tmInputs[id] = if (kg != null && kg > 0.0) formatWeight(unit.fromKg(kg)) else ""
        }
    }
    var statusText by remember { mutableStateOf<String?>(null) }

    fun toggleProgram(program: PresetProgram, enabled: Boolean) {
        scope.launch {
            val next = settings.enabledPrograms.toMutableSet()
            if (enabled) next.add(program.id) else next.remove(program.id)
            c.settings.setEnabledPrograms(next)
            ProgramSync.sync(c.db, next)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Preset programs") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 96.dp),
        ) {
            Text(
                "Pick which built-in programs appear in your routine list. When you start a program workout, IronLog automatically calculates today's working weights and warm-ups from your Training Maxes or recent workouts.",
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val groups = PresetProgram.entries.groupBy { it.group }
            for ((groupName, programs) in groups) {
                SectionTitle(groupName, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                programs.forEach { program ->
                    val checked = program.id in settings.enabledPrograms
                    ListItem(
                        headlineContent = { Text(program.label, fontWeight = FontWeight.Medium) },
                        supportingContent = { Text(program.summary) },
                        trailingContent = {
                            Switch(checked = checked, onCheckedChange = { toggleProgram(program, it) })
                        },
                        modifier = Modifier.clickable { toggleProgram(program, !checked) },
                    )
                    HorizontalDivider(
                        Modifier.padding(start = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                }
            }

            SectionTitle("5/3/1 cycle & Training Maxes", Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Current 5/3/1 week", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        1 to "Week 1 (5s · 65/75/85%)",
                        2 to "Week 2 (3s · 70/80/90%)",
                        3 to "Week 3 (5/3/1 · 75/85/95%)",
                        4 to "Week 4 (Deload)",
                    ).forEach { (wk, label) ->
                        FilterChip(
                            selected = settings.fiveThreeOneWeek == wk,
                            onClick = { scope.launch { c.settings.setFiveThreeOneWeek(wk) } },
                            label = { Text(label) },
                        )
                    }
                }

                Text(
                    "Training Maxes ($unitLabel) — typically 85–90% of your true 1RM. Used by all 5/3/1 variations:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Programs.CORE_LIFTS.take(2).forEach { (id, label) ->
                        TrainingMaxField(
                            label = "$label TM ($unitLabel)",
                            value = tmInputs[id].orEmpty(),
                            onValueChange = { raw ->
                                tmInputs[id] = raw
                                val num = raw.toDoubleOrNull()
                                scope.launch {
                                    c.settings.setTrainingMaxKg(id, if (num != null && num > 0.0) unit.toKg(num) else 0.0)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Programs.CORE_LIFTS.drop(2).forEach { (id, label) ->
                        TrainingMaxField(
                            label = "$label TM ($unitLabel)",
                            value = tmInputs[id].orEmpty(),
                            onValueChange = { raw ->
                                tmInputs[id] = raw
                                val num = raw.toDoubleOrNull()
                                scope.launch {
                                    c.settings.setTrainingMaxKg(id, if (num != null && num > 0.0) unit.toKg(num) else 0.0)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val estimated = ProgramSync.estimateTrainingMaxesFromHistory(c.db, settings)
                            if (estimated.isEmpty()) {
                                statusText = "No completed barbell lift history found yet to estimate TMs."
                            } else {
                                val barDisplay = settings.barWeight.takeIf { it > 0.0 } ?: Defaults.bar(unit)
                                val plates = settings.plates.ifEmpty { Defaults.plates(unit) }
                                val rounded = estimated.mapValues { (_, kg) ->
                                    Programs.roundToBarStepKg(kg, unit, barDisplay, plates)
                                }
                                val merged = settings.trainingMaxKg.toMutableMap().apply { putAll(rounded) }
                                c.settings.setAllTrainingMaxesKg(merged)
                                statusText = "Estimated 90% TMs from your best logged sets for ${rounded.size} lift(s)."
                            }
                        }
                    },
                    Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.AutoAwesome, null)
                    Text("Estimate TMs from history (90% e1RM)", Modifier.padding(start = 8.dp))
                }

                statusText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("How auto-calculation works", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            "• Texas Method: Monday Volume uses 5x5 @ 90% of your last Friday weight; Wednesday uses 80% of Monday; Friday targets +5 lb (+10 lb Deadlift) over last Friday.\n" +
                                "• 5/3/1: Computes warm-ups, main sets, 5x5 FSL, BBB 5x10 (50% TM), and 1000% Awesome 5x5 (85% TM) from each lift's Training Max and current week.\n" +
                                "• Starting Strength & GZCLP: Increments working weights when all sets hit target reps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainingMaxField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}
