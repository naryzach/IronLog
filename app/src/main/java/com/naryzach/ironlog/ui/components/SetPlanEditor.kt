package com.naryzach.ironlog.ui.components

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.SetRecord
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.OneRepMax
import com.naryzach.ironlog.domain.PercentBase
import com.naryzach.ironlog.domain.PlannedSet
import com.naryzach.ironlog.domain.SetStructure
import com.naryzach.ironlog.ui.workout.CompactField
import kotlin.math.roundToInt

private const val RECENT_ONE_RM_WINDOW_MS = 90L * 24 * 60 * 60 * 1000

data class ExercisePercentRefs(
    val oneRmKg: Double = 0.0,
    val oneRmFromHistory: Boolean = false,
    val trainingMaxKg: Double = 0.0,
    val workingWeightKg: Double = 0.0,
)

fun computeExercisePercentRefs(
    records: List<SetRecord>,
    settings: AppSettings,
    nowMs: Long = System.currentTimeMillis(),
): Map<String, ExercisePercentRefs> {
    val cutoff = nowMs - RECENT_ONE_RM_WINDOW_MS
    val byExercise = records
        .filter { it.type != SetType.WARMUP && it.weightKg > 0.0 }
        .groupBy { it.exerciseId }
    val allIds = byExercise.keys + settings.programOneRmKg.keys + settings.trainingMaxKg.keys
    val out = LinkedHashMap<String, ExercisePercentRefs>()
    for (exId in allIds) {
        val exRecords = byExercise[exId].orEmpty()
        val reliable = exRecords.filter { it.reps in 1..OneRepMax.MAX_RELIABLE_REPS }
        val recent = reliable.filter { it.date >= cutoff }
        val pool = recent.ifEmpty { reliable }
        val history1Rm = pool.mapNotNull { OneRepMax.estimate(it.weightKg, it.reps, settings.oneRmFormula) }
            .maxOrNull()
            ?.takeIf { it > 0.0 }
        val est1Rm = history1Rm
            ?: settings.programOneRmKg[exId]?.takeIf { it > 0.0 }
            ?: settings.trainingMaxKg[exId]?.takeIf { it > 0.0 }?.div(0.90)
            ?: 0.0
        val tmKg = est1Rm * 0.90
        val latestWorkoutId = exRecords.maxByOrNull { it.date }?.workoutId
        val workingKg = if (latestWorkoutId != null) {
            exRecords.filter { it.workoutId == latestWorkoutId }.maxOfOrNull { it.weightKg } ?: 0.0
        } else 0.0
        if (est1Rm > 0.0 || tmKg > 0.0 || workingKg > 0.0) {
            out[exId] = ExercisePercentRefs(
                oneRmKg = est1Rm,
                oneRmFromHistory = history1Rm != null,
                trainingMaxKg = tmKg,
                workingWeightKg = workingKg,
            )
        }
    }
    return out
}

/**
 * Shared detailed set-by-set editor (warm-ups, working sets, drop sets, failure sets) configurable by
 * absolute weight or as percentages of 1RM, Training Max, or a movable Training Weight set.
 */
@Composable
fun SetPlanDetailedEditor(
    itemUid: String,
    exerciseName: String,
    plan: List<PlannedSet>,
    equipment: Equipment?,
    settings: AppSettings,
    autoRefs: ExercisePercentRefs,
    onSetFallbackOneRm: (Double) -> Unit,
    onChange: (List<PlannedSet>) -> Unit,
) {
    val unit = settings.unit
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val label = MaterialTheme.typography.labelSmall
    val firstPercentSet = plan.firstOrNull { it.oneRmPercent != null }
    val hasTwSet = plan.any { it.isTrainingWeight }
    val hasPercentSets = firstPercentSet != null || hasTwSet
    val initialBase = if (hasTwSet) PercentBase.WORKING_WEIGHT else firstPercentSet?.percentBase ?: PercentBase.ONE_RM
    var percentMode by remember(itemUid) { mutableStateOf(hasPercentSets) }
    var selectedBase by remember(itemUid) { mutableStateOf(initialBase) }
    val savedTmRefKg = if (firstPercentSet?.percentBase == PercentBase.TRAINING_MAX) {
        plan.firstNotNullOfOrNull { it.referenceOneRmKg }
    } else null
    var isCustomTm by remember(itemUid) { mutableStateOf(savedTmRefKg != null) }
    var showMissingOneRmDialog by remember(itemUid) { mutableStateOf(false) }

    fun autoTmKg(): Double = SetStructure.deriveTrainingMaxKg(autoRefs.oneRmKg, equipment, settings)

    fun twPreviewKg(targetPlan: List<PlannedSet> = plan): Double =
        targetPlan.firstOrNull { it.isTrainingWeight }?.weightKg?.takeIf { it > 0.0 }
            ?: autoRefs.workingWeightKg.takeIf { it > 0.0 }
            ?: SetStructure.deriveWorkingWeightKg(autoRefs.oneRmKg, targetPlan, equipment, settings)

    var tmText by remember(itemUid, unit) {
        val initKg = savedTmRefKg ?: autoTmKg()
        mutableStateOf(if (initKg > 0.0) formatWeight(unit.fromKg(initKg)) else "")
    }

    LaunchedEffect(hasPercentSets, hasTwSet, firstPercentSet?.percentBase) {
        if (hasPercentSets) {
            percentMode = true
            selectedBase = if (hasTwSet) PercentBase.WORKING_WEIGHT else firstPercentSet?.percentBase ?: selectedBase
        }
    }
    LaunchedEffect(savedTmRefKg, unit) {
        if (savedTmRefKg != null && !isCustomTm) {
            isCustomTm = true
            tmText = formatWeight(unit.fromKg(savedTmRefKg))
        }
    }
    val currentAutoTmKg = autoTmKg()
    LaunchedEffect(currentAutoTmKg, selectedBase, isCustomTm, unit) {
        if (selectedBase == PercentBase.TRAINING_MAX && !isCustomTm) {
            tmText = if (currentAutoTmKg > 0.0) formatWeight(unit.fromKg(currentAutoTmKg)) else ""
        }
    }

    val enteredTmKg = tmText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { unit.toKg(it) }
    val effectiveTmKg = if (isCustomTm) (enteredTmKg ?: currentAutoTmKg) else currentAutoTmKg
    val persistedTmRefKg = if (isCustomTm) enteredTmKg else null

    fun baseKgFor(base: PercentBase, targetPlan: List<PlannedSet> = plan): Double = when (base) {
        PercentBase.ONE_RM -> autoRefs.oneRmKg
        PercentBase.TRAINING_MAX -> effectiveTmKg
        PercentBase.WORKING_WEIGHT -> twPreviewKg(targetPlan)
    }

    fun convertPlanToWorkingWeight(source: List<PlannedSet>): List<PlannedSet> {
        if (source.any { it.isTrainingWeight }) {
            return source.map { s ->
                if (s.isTrainingWeight) s.copy(percentBase = PercentBase.WORKING_WEIGHT, referenceOneRmKg = null)
                else s.copy(weightKg = null, percentBase = PercentBase.WORKING_WEIGHT, referenceOneRmKg = null)
            }
        }
        val anchorIdx = source.withIndex()
            .filter { (_, s) -> s.type != SetType.WARMUP && s.weightKg != null }
            .maxByOrNull { (_, s) -> s.weightKg ?: 0.0 }
            ?.index
        if (anchorIdx != null && source.none { it.oneRmPercent != null }) {
            val anchorWeightKg = source[anchorIdx].weightKg ?: 0.0
            return source.mapIndexed { idx, s ->
                if (idx == anchorIdx) {
                    PlannedSet(
                        type = if (s.type == SetType.WARMUP) SetType.NORMAL else s.type,
                        reps = s.reps,
                        percentBase = PercentBase.WORKING_WEIGHT,
                        isTrainingWeight = true,
                    )
                } else {
                    val pct = if (s.weightKg != null && anchorWeightKg > 0.0) {
                        ((s.weightKg / anchorWeightKg * 100.0 * 2.0).roundToInt() / 2.0).takeIf { it > 0.0 }
                    } else s.oneRmPercent
                    s.copy(
                        weightKg = null,
                        oneRmPercent = pct,
                        referenceOneRmKg = null,
                        percentBase = PercentBase.WORKING_WEIGHT,
                        isTrainingWeight = false,
                    )
                }
            }
        }
        if (source.any { it.oneRmPercent != null || it.weightKg != null }) {
            val insertAt = source.takeWhile { it.type == SetType.WARMUP }.size
            val firstWorkingReps = source.firstOrNull { it.type != SetType.WARMUP }?.reps
            val converted = source.map { s ->
                val pct = s.oneRmPercent ?: if (s.weightKg != null && twPreviewKg(source) > 0.0) {
                    (((s.weightKg / twPreviewKg(source)) * 100.0 * 2.0).roundToInt() / 2.0).takeIf { it > 0.0 }
                } else null
                s.copy(
                    weightKg = null,
                    oneRmPercent = pct,
                    referenceOneRmKg = null,
                    percentBase = PercentBase.WORKING_WEIGHT,
                    isTrainingWeight = false,
                )
            }.toMutableList()
            converted.add(
                insertAt,
                PlannedSet(type = SetType.NORMAL, reps = firstWorkingReps, percentBase = PercentBase.WORKING_WEIGHT, isTrainingWeight = true),
            )
            return converted
        }
        val firstWorkingIdx = source.indexOfFirst { it.type != SetType.WARMUP }
        return if (firstWorkingIdx >= 0) {
            source.mapIndexed { idx, s ->
                if (idx == firstWorkingIdx) s.copy(weightKg = null, oneRmPercent = null, referenceOneRmKg = null, percentBase = PercentBase.WORKING_WEIGHT, isTrainingWeight = true)
                else s.copy(weightKg = null, referenceOneRmKg = null, percentBase = PercentBase.WORKING_WEIGHT, isTrainingWeight = false)
            }
        } else {
            source.map { it.copy(weightKg = null, referenceOneRmKg = null, percentBase = PercentBase.WORKING_WEIGHT, isTrainingWeight = false) } +
                PlannedSet(type = SetType.NORMAL, percentBase = PercentBase.WORKING_WEIGHT, isTrainingWeight = true)
        }
    }

    fun moveSet(from: Int, delta: Int) {
        val to = (from + delta).coerceIn(0, plan.lastIndex)
        if (from in plan.indices && to != from) {
            onChange(plan.toMutableList().also { it.add(to, it.removeAt(from)) })
        }
    }

    if (showMissingOneRmDialog) {
        MissingOneRmDialog(
            exerciseName = exerciseName,
            initialKg = autoRefs.oneRmKg.takeIf { it > 0.0 },
            unit = unit,
            onDismiss = { showMissingOneRmDialog = false },
            onConfirmKg = { kg ->
                onSetFallbackOneRm(kg)
                showMissingOneRmDialog = false
            },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = !percentMode,
                onClick = {
                    if (percentMode) {
                        percentMode = false
                        isCustomTm = false
                        val previewTwKg = twPreviewKg()
                        onChange(
                            plan.map { s ->
                                val pct = s.oneRmPercent
                                val baseKg = s.referenceOneRmKg?.takeIf { it > 0.0 } ?: when {
                                    s.isTrainingWeight -> previewTwKg
                                    else -> baseKgFor(s.percentBase)
                                }
                                val convertedKg = when {
                                    s.isTrainingWeight -> previewTwKg.takeIf { it > 0.0 } ?: s.weightKg
                                    pct != null && baseKg > 0.0 ->
                                        SetStructure.resolvePercentWeightKg(baseKg, pct, equipment, settings).takeIf { it > 0.0 }
                                    else -> s.weightKg
                                }
                                s.copy(
                                    weightKg = convertedKg,
                                    oneRmPercent = null,
                                    referenceOneRmKg = null,
                                    percentBase = PercentBase.ONE_RM,
                                    isTrainingWeight = false,
                                )
                            },
                        )
                    }
                },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
            ) { Text("Weight (${unit.label.uppercase()})", maxLines = 1, softWrap = false) }
            SegmentedButton(
                selected = percentMode,
                onClick = {
                    if (!percentMode) {
                        percentMode = true
                        if (selectedBase == PercentBase.ONE_RM && autoRefs.oneRmKg <= 0.0) {
                            showMissingOneRmDialog = true
                        }
                        if (selectedBase == PercentBase.TRAINING_MAX && !isCustomTm) {
                            tmText = if (currentAutoTmKg > 0.0) formatWeight(unit.fromKg(currentAutoTmKg)) else ""
                        }
                        if (selectedBase == PercentBase.WORKING_WEIGHT) {
                            onChange(convertPlanToWorkingWeight(plan))
                        } else {
                            val activeBaseKg = baseKgFor(selectedBase)
                            onChange(
                                plan.map { s ->
                                    val pct = when {
                                        s.oneRmPercent != null -> s.oneRmPercent
                                        s.weightKg != null && activeBaseKg > 0.0 -> {
                                            val raw = (s.weightKg / activeBaseKg) * 100.0
                                            ((raw * 2.0).roundToInt() / 2.0).takeIf { it > 0.0 }
                                        }
                                        else -> null
                                    }
                                    s.copy(
                                        weightKg = null,
                                        oneRmPercent = pct,
                                        referenceOneRmKg = if (pct != null && selectedBase == PercentBase.TRAINING_MAX) persistedTmRefKg else null,
                                        percentBase = selectedBase,
                                        isTrainingWeight = false,
                                    )
                                },
                            )
                        }
                    }
                },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
            ) { Text("Percent (%)", maxLines = 1, softWrap = false) }
        }

        if (percentMode) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                PercentBase.entries.forEachIndexed { idx, base ->
                    SegmentedButton(
                        selected = selectedBase == base,
                        onClick = {
                            if (selectedBase != base) {
                                selectedBase = base
                                when (base) {
                                    PercentBase.ONE_RM -> {
                                        isCustomTm = false
                                        if (autoRefs.oneRmKg <= 0.0) showMissingOneRmDialog = true
                                        onChange(
                                            plan.map { s ->
                                                s.copy(
                                                    weightKg = null,
                                                    referenceOneRmKg = null,
                                                    percentBase = PercentBase.ONE_RM,
                                                    isTrainingWeight = false,
                                                )
                                            },
                                        )
                                    }
                                    PercentBase.TRAINING_MAX -> {
                                        isCustomTm = false
                                        val nextTmKg = autoTmKg()
                                        tmText = if (nextTmKg > 0.0) formatWeight(unit.fromKg(nextTmKg)) else ""
                                        onChange(
                                            plan.map { s ->
                                                s.copy(
                                                    weightKg = null,
                                                    referenceOneRmKg = null,
                                                    percentBase = PercentBase.TRAINING_MAX,
                                                    isTrainingWeight = false,
                                                )
                                            },
                                        )
                                    }
                                    PercentBase.WORKING_WEIGHT -> {
                                        isCustomTm = false
                                        onChange(convertPlanToWorkingWeight(plan))
                                    }
                                }
                            } else if (base == PercentBase.ONE_RM && autoRefs.oneRmKg <= 0.0) {
                                showMissingOneRmDialog = true
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(idx, PercentBase.entries.size),
                    ) { Text(base.label, maxLines = 1) }
                }
            }

            when (selectedBase) {
                PercentBase.ONE_RM -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = when {
                                autoRefs.oneRmKg > 0.0 && autoRefs.oneRmFromHistory ->
                                    "Auto 1RM: ~${formatWeight(unit.fromKg(autoRefs.oneRmKg))} ${unit.label} (from workouts)"
                                autoRefs.oneRmKg > 0.0 ->
                                    "Fallback 1RM: ${formatWeight(unit.fromKg(autoRefs.oneRmKg))} ${unit.label}"
                                else -> "No 1RM history yet"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (autoRefs.oneRmKg > 0.0) muted else MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f),
                        )
                        if (autoRefs.oneRmKg <= 0.0 || !autoRefs.oneRmFromHistory) {
                            TextButton({ showMissingOneRmDialog = true }) {
                                Text(if (autoRefs.oneRmKg > 0.0) "Edit 1RM" else "Set fallback 1RM")
                            }
                        }
                    }
                }
                PercentBase.TRAINING_MAX -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("TM", Modifier.width(48.dp), color = muted)
                        CompactField(
                            value = tmText,
                            onValueChange = { raw ->
                                tmText = raw.filter { it.isDigit() || it == '.' || it == ',' }
                                isCustomTm = true
                                val parsedKg = tmText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { unit.toKg(it) }
                                if (plan.any { it.oneRmPercent != null }) {
                                    onChange(plan.map { s -> if (s.oneRmPercent != null) s.copy(referenceOneRmKg = parsedKg, percentBase = PercentBase.TRAINING_MAX) else s })
                                }
                            },
                            modifier = Modifier.weight(1f),
                            placeholder = "enter weight",
                            keyboardType = KeyboardType.Decimal,
                        )
                        Text(unit.label, color = muted)
                        if (isCustomTm) {
                            TextButton({
                                isCustomTm = false
                                val refreshedKg = autoTmKg()
                                tmText = if (refreshedKg > 0.0) formatWeight(unit.fromKg(refreshedKg)) else ""
                                if (plan.any { it.oneRmPercent != null }) {
                                    onChange(plan.map { s -> if (s.oneRmPercent != null) s.copy(referenceOneRmKg = null, percentBase = PercentBase.TRAINING_MAX) else s })
                                }
                            }) { Text("Auto") }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = when {
                                isCustomTm && enteredTmKg != null ->
                                    "Weights calculate from your custom ${formatWeight(unit.fromKg(enteredTmKg))} ${unit.label} TM."
                                currentAutoTmKg > 0.0 ->
                                    "Auto-calculated 90% TM (${formatWeight(unit.fromKg(currentAutoTmKg))} ${unit.label}) from 1RM. Edit above to customize."
                                else -> "Enter a TM above or set a fallback 1RM."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = muted,
                            modifier = Modifier.weight(1f),
                        )
                        if (autoRefs.oneRmKg <= 0.0 && currentAutoTmKg <= 0.0) {
                            TextButton({ showMissingOneRmDialog = true }) { Text("Set 1RM") }
                        }
                    }
                }
                PercentBase.WORKING_WEIGHT -> {
                    Text(
                        text = "Move the TW set wherever you want — entering its weight during a workout fills in all other % sets (including warm-ups).",
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                    )
                }
            }
        }

        val pctColHeader = when (selectedBase) {
            PercentBase.ONE_RM -> "% 1RM"
            PercentBase.TRAINING_MAX -> "% TM"
            PercentBase.WORKING_WEIGHT -> "% TRAIN"
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("SET", Modifier.width(48.dp), style = label, color = muted, textAlign = TextAlign.Center)
            Text(if (percentMode) pctColHeader else unit.label.uppercase(), Modifier.weight(1f), style = label, color = muted, textAlign = TextAlign.Center)
            Text("REPS", Modifier.weight(1f), style = label, color = muted, textAlign = TextAlign.Center)
            Spacer(Modifier.width(40.dp))
        }
        var working = 0
        plan.forEachIndexed { i, set ->
            if (set.type != SetType.WARMUP) working++
            if (percentMode && set.isTrainingWeight) {
                TrainingWeightSetRow(
                    index = i,
                    planSize = plan.size,
                    set = set,
                    canMoveUp = i > 0,
                    canMoveDown = i < plan.lastIndex,
                    canDelete = plan.size > 1,
                    onChange = { updated -> onChange(plan.toMutableList().also { it[i] = updated }) },
                    onMove = { delta -> moveSet(i, delta) },
                    onDelete = { onChange(plan.toMutableList().also { it.removeAt(i) }) },
                )
            } else {
                val effectiveKg = when {
                    set.referenceOneRmKg != null && set.referenceOneRmKg > 0.0 -> set.referenceOneRmKg
                    set.percentBase == selectedBase -> baseKgFor(selectedBase)
                    else -> baseKgFor(set.percentBase)
                }
                PlannedSetRow(
                    index = i,
                    number = working,
                    set = set,
                    percentMode = percentMode,
                    effectiveBaseKg = effectiveKg,
                    equipment = equipment,
                    settings = settings,
                    planSize = plan.size,
                    onChange = { updated ->
                        val refKg = if (selectedBase == PercentBase.TRAINING_MAX) persistedTmRefKg else null
                        val normalized = if (percentMode && updated.oneRmPercent != null) {
                            updated.copy(referenceOneRmKg = refKg, percentBase = selectedBase, isTrainingWeight = false)
                        } else updated
                        onChange(plan.toMutableList().also { it[i] = normalized })
                    },
                    onDelete = { onChange(plan.toMutableList().also { it.removeAt(i) }) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton({
                val at = plan.takeWhile { it.type == SetType.WARMUP }.size
                onChange(plan.toMutableList().also { it.add(at, PlannedSet(SetType.WARMUP, percentBase = selectedBase)) })
            }) { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Text("Warm-up", Modifier.padding(start = 4.dp), maxLines = 1, softWrap = false) }
            TextButton({
                val last = plan.lastOrNull { it.type != SetType.WARMUP && !it.isTrainingWeight }
                    ?: plan.lastOrNull { it.type != SetType.WARMUP }
                val next = if (percentMode) {
                    PlannedSet(
                        type = SetType.NORMAL,
                        reps = last?.reps,
                        oneRmPercent = last?.oneRmPercent,
                        referenceOneRmKg = if (last?.oneRmPercent != null && selectedBase == PercentBase.TRAINING_MAX) persistedTmRefKg else null,
                        percentBase = selectedBase,
                    )
                } else {
                    PlannedSet(SetType.NORMAL, last?.weightKg, last?.reps)
                }
                onChange(plan + next)
            }) { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Text("Set", Modifier.padding(start = 4.dp), maxLines = 1, softWrap = false) }
            if (percentMode && selectedBase == PercentBase.WORKING_WEIGHT && plan.none { it.isTrainingWeight }) {
                TextButton({
                    val at = plan.takeWhile { it.type == SetType.WARMUP }.size
                    onChange(
                        plan.toMutableList().also {
                            it.add(at, PlannedSet(SetType.NORMAL, percentBase = PercentBase.WORKING_WEIGHT, isTrainingWeight = true))
                        },
                    )
                }) { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Text("Train Wt", Modifier.padding(start = 4.dp), maxLines = 1, softWrap = false) }
            }
        }
    }
}

@Composable
private fun TrainingWeightSetRow(
    index: Int,
    planSize: Int,
    set: PlannedSet,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canDelete: Boolean,
    onChange: (PlannedSet) -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    var reps by remember(index, planSize) { mutableStateOf(set.reps?.toString() ?: "") }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                    Text("TW", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    modifier = Modifier.weight(1f).height(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            "In workout",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                CompactField(
                    reps,
                    { raw ->
                        reps = raw.filter { it.isDigit() }.take(3)
                        onChange(set.copy(reps = reps.toIntOrNull()?.takeIf { it > 0 }))
                    },
                    Modifier.weight(1f),
                    placeholder = "reps",
                    keyboardType = KeyboardType.Number,
                )
                IconButton(onDelete, Modifier.size(40.dp), enabled = canDelete) {
                    Icon(Icons.Filled.Close, "Remove Training Weight set", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Training Weight set",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ onMove(-1) }, enabled = canMoveUp, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.ArrowUpward, "Move Training Weight set up", Modifier.size(18.dp))
                    }
                    IconButton({ onMove(1) }, enabled = canMoveDown, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.ArrowDownward, "Move Training Weight set down", Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingOneRmDialog(
    exerciseName: String,
    initialKg: Double?,
    unit: WeightUnit,
    onDismiss: () -> Unit,
    onConfirmKg: (Double) -> Unit,
) {
    var input by remember(initialKg, unit) {
        mutableStateOf(initialKg?.let { formatWeight(unit.fromKg(it)) } ?: "")
    }
    val parsedKg = input.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }?.let { unit.toKg(it) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fallback 1RM") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "No workout history was found to auto-calculate a 1RM for $exerciseName. " +
                        "Enter a fallback 1RM in ${unit.label} (auto-calculation takes over automatically once sets are logged).",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw -> input = raw.filter { it.isDigit() || it == '.' || it == ',' } },
                    label = { Text("1RM (${unit.label})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { parsedKg?.let(onConfirmKg) }, enabled = parsedKg != null) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun PlannedSetRow(
    index: Int,
    number: Int,
    set: PlannedSet,
    percentMode: Boolean,
    effectiveBaseKg: Double,
    equipment: Equipment?,
    settings: AppSettings,
    planSize: Int,
    onChange: (PlannedSet) -> Unit,
    onDelete: () -> Unit,
) {
    val unit = settings.unit
    var menu by remember { mutableStateOf(false) }
    var weightOrPct by remember(index, planSize, unit, percentMode) {
        mutableStateOf(
            if (percentMode) set.oneRmPercent?.let { formatWeight(it) } ?: ""
            else set.weightKg?.let { formatWeight(unit.fromKg(it)) } ?: "",
        )
    }
    var reps by remember(index, planSize) { mutableStateOf(set.reps?.toString() ?: "") }
    val typeColor = when (set.type) {
        SetType.WARMUP -> MaterialTheme.colorScheme.tertiary
        SetType.DROP -> MaterialTheme.colorScheme.secondary
        SetType.FAILURE -> MaterialTheme.colorScheme.error
        SetType.NORMAL -> MaterialTheme.colorScheme.onSurface
    }
    val resolvedWeightText = if (percentMode && set.oneRmPercent != null && effectiveBaseKg > 0.0) {
        val kg = SetStructure.resolvePercentWeightKg(effectiveBaseKg, set.oneRmPercent, equipment, settings)
        if (kg > 0.0) "-> ${formatWeight(unit.fromKg(kg))} ${unit.label}" else null
    } else null

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(48.dp)) {
            Box(
                Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(10.dp))
                    .then(Modifier.clickable { menu = true }),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (set.type == SetType.NORMAL) "$number" else set.type.short, fontWeight = FontWeight.Bold, color = typeColor)
            }
            DropdownMenu(menu, { menu = false }) {
                SetType.entries.forEach { t ->
                    DropdownMenuItem(
                        text = { Text(t.label) },
                        leadingIcon = { SetTypeMenuItemIcon(t) },
                        onClick = { menu = false; onChange(set.copy(type = t)) },
                        trailingIcon = if (t == set.type) ({ Icon(Icons.Filled.Check, null) }) else null,
                    )
                }
            }
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            CompactField(
                weightOrPct,
                { raw ->
                    weightOrPct = raw.filter { it.isDigit() || it == '.' || it == ',' }
                    val num = weightOrPct.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
                    if (percentMode) {
                        val pct = num?.coerceAtMost(200.0)
                        onChange(set.copy(weightKg = null, oneRmPercent = pct))
                    } else {
                        onChange(set.copy(weightKg = num?.let { unit.toKg(it) }, oneRmPercent = null, referenceOneRmKg = null, percentBase = PercentBase.ONE_RM))
                    }
                },
                Modifier.fillMaxWidth(),
                placeholder = if (percentMode) "%" else "last",
                keyboardType = KeyboardType.Decimal,
            )
            if (resolvedWeightText != null) {
                Text(
                    resolvedWeightText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        CompactField(
            reps,
            { raw ->
                reps = raw.filter { it.isDigit() }.take(3)
                onChange(set.copy(reps = reps.toIntOrNull()?.takeIf { it > 0 }))
            },
            Modifier.weight(1f), placeholder = "last", keyboardType = KeyboardType.Number,
        )
        IconButton(onDelete, Modifier.size(40.dp), enabled = planSize > 1) {
            Icon(Icons.Filled.Close, "Remove this set", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
