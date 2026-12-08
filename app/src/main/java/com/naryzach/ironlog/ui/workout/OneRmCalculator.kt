package com.naryzach.ironlog.ui.workout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.domain.OneRepMax
import com.naryzach.ironlog.domain.OneRmFormula
import com.naryzach.ironlog.ui.components.AppCard

private fun defaultWeightText(weightKg: Double, unit: WeightUnit): String =
    if (weightKg > 0.0) formatWeight(unit.fromKg(weightKg)) else if (unit == WeightUnit.KG) "60" else "135"

private fun defaultRepsText(reps: Int): String = if (reps > 0) "$reps" else "5"

/**
 * 1RM Calculator embedded card, designed to sit cleanly below "Add exercise" in the workout view.
 */
@Composable
fun OneRmCalculatorCard(
    unit: WeightUnit,
    defaultFormula: OneRmFormula = OneRmFormula.EPLEY,
    initialWeight: Double = 0.0,
    initialReps: Int = 5,
    seedKey: Any? = null,
    forceCollapsed: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var userEdited by rememberSaveable { mutableStateOf(false) }
    var weightText by rememberSaveable { mutableStateOf(defaultWeightText(initialWeight, unit)) }
    var repsText by rememberSaveable { mutableStateOf(defaultRepsText(initialReps)) }
    var formula by rememberSaveable { mutableStateOf(defaultFormula) }
    // The card is a lazy list item, so its effects start over every time it scrolls back into view. Typed values are
    // only given up when the next set really changes, which means remembering which one they were typed against.
    var seenSeed by rememberSaveable { mutableStateOf(seedKey?.toString()) }

    LaunchedEffect(forceCollapsed) {
        if (forceCollapsed) {
            expanded = false
            userEdited = false
        }
    }
    LaunchedEffect(seedKey) {
        if (seenSeed != seedKey?.toString()) {
            seenSeed = seedKey?.toString()
            userEdited = false
        }
    }
    LaunchedEffect(initialWeight, initialReps, unit, expanded, userEdited) {
        if (!expanded || !userEdited) {
            weightText = defaultWeightText(initialWeight, unit)
            repsText = defaultRepsText(initialReps)
        }
    }

    val isExpanded = expanded && !forceCollapsed
    val parsedWeight = weightText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val parsedReps = repsText.toIntOrNull() ?: 0
    val oneRm = if (parsedWeight > 0.0 && parsedReps > 0) {
        OneRepMax.calculate(parsedWeight, parsedReps, formula)
    } else 0.0

    AppCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !forceCollapsed) {
                        val next = !expanded
                        expanded = next
                        if (!next) userEdited = false
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Calculate, null, tint = MaterialTheme.colorScheme.primary)
                    Text("1RM Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (oneRm > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.padding(end = 8.dp),
                        ) {
                            Text(
                                "1RM: ${formatWeight(oneRm)} ${unit.label}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Icon(
                        if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!forceCollapsed) {
                AnimatedVisibility(visible = expanded) {
                    Column(Modifier.padding(top = 12.dp)) {
                        OneRmCalculatorContent(
                            weightText = weightText,
                            onWeightChange = { userEdited = true; weightText = it },
                            repsText = repsText,
                            onRepsChange = { userEdited = true; repsText = it },
                            formula = formula,
                            onFormulaChange = { formula = it },
                            unit = unit,
                            oneRm = oneRm,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 1RM Calculator modal sheet (e.g. from Focus mode or top app bar menu).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OneRmCalculatorSheet(
    unit: WeightUnit,
    defaultFormula: OneRmFormula = OneRmFormula.EPLEY,
    initialWeight: Double = 0.0,
    initialReps: Int = 5,
    onDismiss: () -> Unit,
) {
    var weightText by rememberSaveable(initialWeight, unit) {
        mutableStateOf(defaultWeightText(initialWeight, unit))
    }
    var repsText by rememberSaveable(initialReps) {
        mutableStateOf(defaultRepsText(initialReps))
    }
    var formula by rememberSaveable { mutableStateOf(defaultFormula) }

    val parsedWeight = weightText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val parsedReps = repsText.toIntOrNull() ?: 0
    val oneRm = if (parsedWeight > 0.0 && parsedReps > 0) {
        OneRepMax.calculate(parsedWeight, parsedReps, formula)
    } else 0.0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Calculate, null, tint = MaterialTheme.colorScheme.primary)
                Text("1RM Calculator", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            OneRmCalculatorContent(
                weightText = weightText,
                onWeightChange = { weightText = it },
                repsText = repsText,
                onRepsChange = { repsText = it },
                formula = formula,
                onFormulaChange = { formula = it },
                unit = unit,
                oneRm = oneRm,
            )
        }
    }
}

@Composable
private fun OneRmCalculatorContent(
    weightText: String,
    onWeightChange: (String) -> Unit,
    repsText: String,
    onRepsChange: (String) -> Unit,
    formula: OneRmFormula,
    onFormulaChange: (OneRmFormula) -> Unit,
    unit: WeightUnit,
    oneRm: Double,
) {
    val step = if (unit == WeightUnit.KG) 2.5 else 5.0
    val currentWeight = weightText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val currentReps = repsText.toIntOrNull() ?: 0
    var formulaMenu by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // --- Weight & Reps Input Row ---
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Weight input
            Column(Modifier.weight(1f)) {
                Text("Weight (${unit.label})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(
                        onClick = { onWeightChange(formatWeight((currentWeight - step).coerceAtLeast(0.0))) },
                        modifier = Modifier.size(38.dp),
                    ) { Icon(Icons.Filled.Remove, "Less weight", modifier = Modifier.size(18.dp)) }
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { raw -> onWeightChange(raw.filter { it.isDigit() || it == '.' || it == ',' }) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
                    )
                    FilledTonalIconButton(
                        onClick = { onWeightChange(formatWeight(currentWeight + step)) },
                        modifier = Modifier.size(38.dp),
                    ) { Icon(Icons.Filled.Add, "More weight", modifier = Modifier.size(18.dp)) }
                }
            }

            // Reps input
            Column(Modifier.weight(1f)) {
                Text("Reps", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(
                        onClick = { onRepsChange("${(currentReps - 1).coerceAtLeast(1)}") },
                        modifier = Modifier.size(38.dp),
                    ) { Icon(Icons.Filled.Remove, "Fewer reps", modifier = Modifier.size(18.dp)) }
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { raw -> onRepsChange(raw.filter { it.isDigit() }) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
                    )
                    FilledTonalIconButton(
                        onClick = { onRepsChange("${(currentReps + 1).coerceAtMost(30)}") },
                        modifier = Modifier.size(38.dp),
                    ) { Icon(Icons.Filled.Add, "More reps", modifier = Modifier.size(18.dp)) }
                }
            }
        }

        // --- Formula Selector ---
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                TextButton(onClick = { formulaMenu = true }) {
                    Text("Formula: ${formula.label}", style = MaterialTheme.typography.labelLarge)
                    Icon(Icons.Filled.ArrowDropDown, null)
                }
                DropdownMenu(expanded = formulaMenu, onDismissRequest = { formulaMenu = false }) {
                    OneRmFormula.entries.forEach { f ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(f.label, fontWeight = if (f == formula) FontWeight.Bold else FontWeight.Normal)
                                    Text(f.formulaText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            onClick = {
                                onFormulaChange(f)
                                formulaMenu = false
                            },
                        )
                    }
                }
            }
        }

        // --- 1RM Result Banner ---
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    "ESTIMATED ONE-REP MAX",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (oneRm > 0) "${formatWeight(oneRm)} ${unit.label}" else "—",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // --- Percentage & Rep Maxes Table ---
        if (oneRm > 0) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)) {
                    Text("% 1RM", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("EST. REPS", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Text("WEIGHT", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                val percentages = listOf(
                    1.00 to "1 rep",
                    0.95 to "2 reps",
                    0.90 to "3-4 reps",
                    0.85 to "5-6 reps",
                    0.80 to "7-8 reps",
                    0.75 to "9-10 reps",
                    0.70 to "11-12 reps",
                    0.65 to "13-15 reps",
                    0.60 to "16-18 reps",
                    0.50 to "Speed / Warm-up",
                )

                percentages.forEach { (pct, repDesc) ->
                    val weightAtPct = oneRm * pct
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${(pct * 100).toInt()}%", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(repDesc, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        Text("${formatWeight(weightAtPct)} ${unit.label}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
