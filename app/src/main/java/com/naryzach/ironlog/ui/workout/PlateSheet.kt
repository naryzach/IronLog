package com.naryzach.ironlog.ui.workout

import com.naryzach.ironlog.data.displayName
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.PlateCalculator
import com.naryzach.ironlog.domain.PlateLoad
import com.naryzach.ironlog.ui.components.BarbellDiagram
import com.naryzach.ironlog.ui.components.FixedDumbbellDiagram
import com.naryzach.ironlog.ui.components.rememberPlateColors

/** True if a "how do I load this" picture makes sense for the exercise. */
fun supportsPlateView(e: ExerciseEntity) = e.equipment.isBarLoaded || e.equipment == Equipment.DUMBBELL

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlateSheet(
    exercise: ExerciseEntity,
    weightKg: Double,
    settings: AppSettings,
    onWeightKg: (Double) -> Unit,
    onDumbbellPlateLoaded: (Boolean) -> Unit,
    onEditEquipment: () -> Unit,
    onDismiss: () -> Unit,
) {
    val unit = settings.unit
    // the picture and number follow a +/- tap at once; saving the weight follows
    val (weightNow, setWeightNow) = rememberOptimistic(weightKg)
    val shown = Math.round(unit.fromKg(weightNow) * 100) / 100.0
    val isDumbbell = exercise.equipment == Equipment.DUMBBELL
    val plateMode = exercise.equipment.isBarLoaded || (isDumbbell && settings.dumbbellPlateLoaded)
    val bar = if (isDumbbell) settings.dumbbellHandleWeight else settings.barWeightFor(exercise.equipment)
    val inventory = if (isDumbbell) settings.dumbbellPlates else settings.plates
    val load: PlateLoad? = if (plateMode) remember(shown, bar, inventory) { PlateCalculator.compute(shown, bar, inventory) } else null

    fun apply(displayWeight: Double) {
        val kg = unit.toKg(displayWeight)
        setWeightNow(kg)
        onWeightKg(kg)
    }
    val fixedStep = if (unit == WeightUnit.KG) 2.5 else 5.0

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(exercise.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                when {
                    isDumbbell -> "Per dumbbell"
                    exercise.equipment == Equipment.PLATE_LOADED ->
                        if (bar > 0) "Plate loaded - sled ${formatWeight(bar)} ${unit.label}" else "Plate loaded - plates only"
                    else -> "${exercise.equipment.label} - bar ${formatWeight(bar)} ${unit.label}"
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (isDumbbell) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(!settings.dumbbellPlateLoaded, { onDumbbellPlateLoaded(false) }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Fixed dumbbells") }
                    SegmentedButton(settings.dumbbellPlateLoaded, { onDumbbellPlateLoaded(true) }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Plate-loaded") }
                }
            }

            // ---- the picture ----
            if (load != null) {
                Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(16.dp)).padding(vertical = 12.dp, horizontal = 8.dp)) {
                    BarbellDiagram(load, unit, handle = isDumbbell)
                }
            } else {
                Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(16.dp)).padding(12.dp)) {
                    FixedDumbbellDiagram(formatWeight(shown))
                }
            }

            // ---- big number + stepper ----
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                FilledTonalIconButton(
                    onClick = {
                        if (load != null) PlateCalculator.step(load.total, bar, inventory, -1)?.let(::apply)
                        else apply((shown - fixedStep).coerceAtLeast(0.0))
                    },
                ) { Icon(Icons.Filled.Remove, "Lighter") }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${formatWeight(load?.total ?: shown)} ${unit.label}",
                        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                    )
                    if (isDumbbell) Text("each", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledTonalIconButton(
                    onClick = {
                        if (load != null) PlateCalculator.step(load.total, bar, inventory, +1)?.let(::apply)
                        else apply(shown + fixedStep)
                    },
                ) { Icon(Icons.Filled.Add, "Heavier") }
            }

            // ---- what goes on each end ----
            if (load != null) {
                when {
                    load.belowBar -> Notice("That's lighter than the ${if (isDumbbell) "empty handle" else "empty bar"} (${formatWeight(bar)} ${unit.label}).")
                    load.perSide.isEmpty() -> Text(if (isDumbbell) "Just the handle - no plates." else "Just the empty bar - no plates.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> {
                        Text("On each end", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val plateColor = rememberPlateColors(unit)
                            load.grouped.forEach { (w, n) ->
                                val c = plateColor(w)
                                AssistChip(
                                    onClick = {},
                                    label = { Text("${if (n > 1) "$n × " else ""}${formatWeight(w)} ${unit.label}") },
                                    leadingIcon = { Box(Modifier.size(14.dp).background(c, CircleShape)) },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                )
                            }
                        }
                        Text(
                            "Load heaviest first, closest to the center. Both ends the same.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (!load.exact && !load.belowBar) {
                    Notice("You don't have plates for exactly ${formatWeight(shown)} ${unit.label}. The closest you can load is ${formatWeight(load.total)} ${unit.label}.")
                    Button(onClick = { apply(load.total) }, Modifier.fillMaxWidth()) { Text("Use ${formatWeight(load.total)} ${unit.label}") }
                }
            }
            TextButton(onClick = onEditEquipment, Modifier.align(Alignment.CenterHorizontally)) { Text("Edit bars & plates") }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun Notice(text: String) {
    Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(12.dp)).padding(12.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer, textAlign = TextAlign.Start)
    }
}
