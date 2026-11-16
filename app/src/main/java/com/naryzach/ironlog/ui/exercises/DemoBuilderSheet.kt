package com.naryzach.ironlog.ui.exercises

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.ui.components.AppCard
import com.naryzach.ironlog.ui.figure.DemoBuildSpec
import com.naryzach.ironlog.ui.figure.DemoBuilder
import com.naryzach.ironlog.ui.figure.DemoMovement
import com.naryzach.ironlog.ui.figure.DemoOrientation
import com.naryzach.ironlog.ui.figure.DemoSetup
import com.naryzach.ironlog.ui.figure.DemoWeight
import com.naryzach.ironlog.ui.figure.ExerciseFigure
import com.naryzach.ironlog.ui.figure.FigureAnimations
import com.naryzach.ironlog.ui.figure.FigureView

/**
 * Compact preview + launch button for the Demo Builder inside [ExerciseEditScreen].
 * Live-colors muscles from [primaryMuscles] and [secondaryMuscles].
 */
@Composable
fun DemoBuilderSummaryCard(
    exerciseName: String,
    equipment: Equipment,
    animKey: String?,
    demoSpecJson: String?,
    primaryMuscles: List<Muscle>,
    secondaryMuscles: List<Muscle>,
    onOpenBuilder: () -> Unit,
    onClear: () -> Unit,
) {
    val tempEntity = remember(exerciseName, equipment, animKey, demoSpecJson, primaryMuscles, secondaryMuscles) {
        ExerciseEntity(
            id = "__preview__",
            name = exerciseName,
            equipment = equipment,
            primaryMuscles = primaryMuscles,
            secondaryMuscles = secondaryMuscles,
            animationKey = animKey,
            demoSpec = demoSpecJson,
        )
    }
    val anim = remember(animKey, demoSpecJson) { DemoBuilder.resolveAnims(tempEntity).firstOrNull() }
    val spec = remember(animKey, demoSpecJson, exerciseName, equipment) { DemoBuilder.specForExercise(tempEntity) }
    val hasDemo = anim != null

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.width(104.dp).aspectRatio(1f),
            ) {
                Box(Modifier.padding(4.dp), contentAlignment = Alignment.Center) {
                    if (anim != null) {
                        ExerciseFigure(
                            anim = anim,
                            modifier = Modifier.fillMaxHeight(),
                            primaryMuscles = primaryMuscles,
                            secondaryMuscles = secondaryMuscles,
                            isStretch = FigureAnimations.isStretchAnimation(anim.key) &&
                                primaryMuscles.isEmpty() && secondaryMuscles.isEmpty(),
                        )
                    } else {
                        Text("No demo", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (hasDemo) "Demo active" else "No demo set",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (hasDemo) {
                    Text(
                        "${spec.orientation.label} · ${spec.movement.label.substringBefore(" /")} · ${spec.weight.label.substringBefore(" /")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${spec.setup.label}${if (spec.unilateral) " · Single" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        "Build a custom cartoon demo by choosing orientation, movement, weight, and bench/machine.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onOpenBuilder) {
                        Icon(Icons.Filled.AutoFixHigh, null, Modifier.size(16.dp))
                        Text(if (hasDemo) "Edit in Demo Builder" else "Open Demo Builder", Modifier.padding(start = 6.dp))
                    }
                    if (hasDemo) {
                        TextButton(onClick = onClear) { Text("Clear") }
                    }
                }
            }
        }
    }
}

/**
 * Full interactive Demo Builder sheet: choose Orientation, Movement, Weight, Bench/Machine Setup,
 * Single/Both, and View, then pick from the matching final variations (or the dynamic build)
 * with live muscle-colored animation preview.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DemoBuilderSheet(
    initialSpec: DemoBuildSpec,
    fallbackKey: String?,
    primaryMuscles: List<Muscle>,
    secondaryMuscles: List<Muscle>,
    onApply: (animKey: String?, spec: DemoBuildSpec) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var spec by remember(initialSpec) { mutableStateOf(initialSpec) }
    val options = remember(spec) { DemoBuilder.variationOptions(spec) }
    val effectiveSpec = remember(spec, options) {
        val currentVar = spec.variationKey
        val selected = options.firstOrNull { it.id == currentVar } ?: options.firstOrNull()
        if (selected != null) spec.copy(variationKey = selected.id) else spec
    }
    val builtAnims = remember(effectiveSpec, fallbackKey) {
        DemoBuilder.buildAnimsForSpec(effectiveSpec, fallbackKey = fallbackKey)
    }
    val previewAnim = remember(builtAnims, effectiveSpec.preferredView) {
        builtAnims.firstOrNull { it.view == effectiveSpec.preferredView } ?: builtAnims.firstOrNull()
    }
    val isStretch = remember(effectiveSpec, primaryMuscles, secondaryMuscles) {
        effectiveSpec.movement == DemoMovement.STRETCH &&
            primaryMuscles.isEmpty() && secondaryMuscles.isEmpty()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Tune, null, tint = MaterialTheme.colorScheme.primary)
                    Text("Demo Builder", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "Close") }
            }

            // Live animated preview connected to selected Primary & Secondary muscles
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().aspectRatio(1.45f),
            ) {
                Box(Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                    if (previewAnim != null) {
                        ExerciseFigure(
                            anim = previewAnim,
                            modifier = Modifier.fillMaxHeight(),
                            primaryMuscles = primaryMuscles,
                            secondaryMuscles = secondaryMuscles,
                            isStretch = isStretch,
                        )
                    }
                }
            }

            // 1. Orientation
            BuilderDropdown(
                label = "1. Orientation / Posture",
                value = spec.orientation,
                options = DemoOrientation.entries,
                text = { it.label },
                onSelect = { spec = spec.copy(orientation = it, variationKey = null) },
            )
            // 2. Muscle movement
            BuilderDropdown(
                label = "2. Movement Pattern",
                value = spec.movement,
                options = DemoMovement.entries,
                text = { it.label },
                onSelect = { spec = spec.copy(movement = it, variationKey = null) },
            )
            // 3. Weight / Implement
            BuilderDropdown(
                label = "3. Weight / Implement",
                value = spec.weight,
                options = DemoWeight.entries,
                text = { it.label },
                onSelect = { spec = spec.copy(weight = it, variationKey = null) },
            )
            // 4. Bench / Machine / Setup
            BuilderDropdown(
                label = "4. Bench / Machine / Setup",
                value = spec.setup,
                options = DemoSetup.entries,
                text = { it.label },
                onSelect = { spec = spec.copy(setup = it, variationKey = null) },
            )

            // 5. Extra modifiers: Bilateral vs Single-arm/leg + Preferred View
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = !spec.unilateral,
                    onClick = { spec = spec.copy(unilateral = false, variationKey = null) },
                    label = { Text("Both sides") },
                )
                FilterChip(
                    selected = spec.unilateral,
                    onClick = { spec = spec.copy(unilateral = true, variationKey = null) },
                    label = { Text("Single-arm / leg") },
                )
                FilterChip(
                    selected = spec.preferredView == FigureView.SIDE,
                    onClick = { spec = spec.copy(preferredView = FigureView.SIDE) },
                    label = { Text("Side view") },
                )
                FilterChip(
                    selected = spec.preferredView == FigureView.FRONT,
                    onClick = { spec = spec.copy(preferredView = FigureView.FRONT) },
                    label = { Text("Front view") },
                )
            }

            // 6. Final matching variations / dynamic synthesis
            Text(
                "Final possibilities",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp),
            )
            options.forEach { opt ->
                val selected = opt.id == effectiveSpec.variationKey
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().clickable {
                        spec = spec.copy(variationKey = opt.id)
                    },
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selected, onClick = { spec = spec.copy(variationKey = opt.id) })
                        Column(Modifier.weight(1f).padding(start = 6.dp)) {
                            Text(opt.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(opt.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (opt.isCustomDynamic) {
                            Icon(Icons.Filled.AutoFixHigh, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onClear(); onDismiss() },
                    modifier = Modifier.weight(1f),
                ) { Text("No demo") }
                Button(
                    onClick = {
                        val compat = DemoBuilder.compatKey(effectiveSpec) ?: fallbackKey
                        onApply(compat, effectiveSpec)
                        onDismiss()
                    },
                    modifier = Modifier.weight(2f),
                ) {
                    Icon(Icons.Filled.Check, null, Modifier.size(18.dp))
                    Text("Use this demo", Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> BuilderDropdown(label: String, value: T, options: List<T>, text: (T) -> String, onSelect: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, { expanded = it }) {
        OutlinedTextField(
            value = text(value),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded, { expanded = false }) {
            options.forEach { o ->
                DropdownMenuItem(text = { Text(text(o)) }, onClick = { onSelect(o); expanded = false })
            }
        }
    }
}
