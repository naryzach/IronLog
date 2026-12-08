package com.naryzach.ironlog.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.naryzach.ironlog.AppContainer
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.equipmentLabel
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.ExerciseScheme
import com.naryzach.ironlog.domain.PlannedSet
import com.naryzach.ironlog.domain.PresetDay
import com.naryzach.ironlog.domain.PresetExercise
import com.naryzach.ironlog.domain.PresetProgram
import com.naryzach.ironlog.domain.ProgramStage
import com.naryzach.ironlog.domain.Programs
import com.naryzach.ironlog.domain.SetPlan
import com.naryzach.ironlog.domain.StageAdvanceTrigger
import com.naryzach.ironlog.ui.components.AppCard
import com.naryzach.ironlog.ui.components.CenteredProgress
import com.naryzach.ironlog.ui.components.ConfirmDialog
import com.naryzach.ironlog.ui.components.ExercisePercentRefs
import com.naryzach.ironlog.ui.components.SectionTitle
import com.naryzach.ironlog.ui.components.SetPlanDetailedEditor
import com.naryzach.ironlog.ui.components.appViewModel
import com.naryzach.ironlog.ui.components.computeExercisePercentRefs
import com.naryzach.ironlog.ui.components.container
import com.naryzach.ironlog.ui.exercises.ExercisePickerDialog
import kotlinx.coroutines.launch

private val standardProgramGroups = listOf(
    "Linear progression",
    "Weekly progression",
    "5/3/1",
    "Hypertrophy progression",
)

/**
 * The program being edited. It lives in a ViewModel so that unsaved work survives a rotation, and a trip to
 * another screen (creating a new exercise from the picker).
 */
class ProgramEditViewModel(c: AppContainer, programId: String?) : ViewModel() {
    var loaded by mutableStateOf(programId == null)
        private set
    var name by mutableStateOf("")
    var group by mutableStateOf("Custom")
    var customCategoryMode by mutableStateOf(programId == null)
    var customGroupText by mutableStateOf("Custom")
    var summary by mutableStateOf("")
    var days by mutableStateOf(listOf(PresetDay(id = "day_1", name = "Day 1", notes = "", exercises = emptyList())))
    var isBuiltIn by mutableStateOf(false)
        private set
    var isModified by mutableStateOf(false)
    var expandedExerciseKey by mutableStateOf<String?>(null)

    init {
        if (programId != null) viewModelScope.launch {
            c.programs.getInfo(programId)?.let { info ->
                name = info.label
                group = info.group
                customCategoryMode = info.group == "Custom" || info.group.isBlank()
                customGroupText = if (info.group.isBlank()) "Custom" else info.group
                summary = info.summary
                days = info.days.ifEmpty { listOf(PresetDay(id = "day_1", name = "Day 1")) }
                isBuiltIn = info.isBuiltIn
                isModified = info.isModified
            }
            loaded = true
        }
    }
}

/**
 * Full multi-day program editor supporting both clean Simple progressions and expandable Advanced
 * set-by-set percentages (`% 1RM`, `% TM`, `% Train Wt`) and auto-switching dynamic subroutines.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProgramEditScreen(
    programId: String?,
    onBack: () -> Unit,
    onCreateExercise: () -> Unit,
) {
    val c = container()
    val scope = rememberCoroutineScope()
    val exercises by c.exercises.exercises.collectAsStateWithLifecycle(initialValue = emptyList())
    val exerciseMap = remember(exercises) { exercises.associateBy { it.id } }
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val setRecords by c.workouts.setRecords.collectAsStateWithLifecycle(initialValue = emptyList())
    val overrides by c.programs.overrides.collectAsStateWithLifecycle(initialValue = emptyList())

    val percentRefs = remember(setRecords, settings) { computeExercisePercentRefs(setRecords, settings) }
    val dynamicGroups = remember(overrides) {
        val fromCatalog = Programs.catalog(overrides).map { it.group }.filter { it.isNotBlank() && it != "Custom" }
        (standardProgramGroups + fromCatalog).distinct()
    }

    val vm = appViewModel(key = "program-${programId ?: "new"}") { ProgramEditViewModel(it, programId) }
    val loaded = vm.loaded
    var name by vm::name
    var group by vm::group
    var customCategoryMode by vm::customCategoryMode
    var customGroupText by vm::customGroupText
    var summary by vm::summary
    var days by vm::days
    val isBuiltIn = vm.isBuiltIn
    var isModified by vm::isModified
    var expandedExerciseKey by vm::expandedExerciseKey

    var pickerForDayIndex by remember { mutableStateOf<Int?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    if (!loaded) { CenteredProgress(); return }

    fun resolvedGroupName(): String = if (customCategoryMode) {
        customGroupText.trim().ifEmpty { "Custom" }
    } else {
        group.trim().ifEmpty { "Custom" }
    }

    fun saveAndBack() {
        scope.launch {
            c.programs.save(
                id = programId,
                name = name,
                group = resolvedGroupName(),
                summary = summary,
                days = days,
            )
            onBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (programId == null) "New program" else "Edit program") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (isBuiltIn && isModified && programId != null) {
                        IconButton({ confirmReset = true }) { Icon(Icons.Filled.Restore, "Reset to default") }
                    }
                    if (programId != null) {
                        IconButton({ confirmRemove = true }) { Icon(Icons.Filled.Delete, "Remove program") }
                    }
                    TextButton(
                        onClick = ::saveAndBack,
                        enabled = name.isNotBlank() && days.isNotEmpty(),
                    ) { Text("Save") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Program name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = customCategoryMode,
                            onClick = {
                                customCategoryMode = true
                                customGroupText = if (group.isNotBlank() && group !in dynamicGroups) group else "Custom"
                                group = customGroupText
                            },
                            label = { Text("Custom") },
                        )
                        dynamicGroups.forEach { g ->
                            FilterChip(
                                selected = !customCategoryMode && group == g,
                                onClick = {
                                    customCategoryMode = false
                                    group = g
                                },
                                label = { Text(g) },
                            )
                        }
                    }
                    if (customCategoryMode) {
                        OutlinedTextField(
                            value = customGroupText,
                            onValueChange = { raw ->
                                customGroupText = raw
                                group = raw.trim().ifEmpty { "Custom" }
                            },
                            label = { Text("Custom category name") },
                            placeholder = { Text("Custom") },
                            supportingText = { Text("Creates a new section in Preset Programs if it doesn't exist yet.") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = summary,
                        onValueChange = { summary = it },
                        label = { Text("Summary / description") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item { SectionTitle("Training days") }

            days.forEachIndexed { dayIndex, day ->
                item(key = "day_${day.id}_$dayIndex") {
                    ProgramDayCard(
                        dayIndex = dayIndex,
                        dayCount = days.size,
                        day = day,
                        exerciseMap = exerciseMap,
                        settings = settings,
                        percentRefs = percentRefs,
                        expandedExerciseKey = expandedExerciseKey,
                        onToggleExpand = { k -> expandedExerciseKey = if (expandedExerciseKey == k) null else k },
                        onSetFallbackOneRm = { exId, kg -> scope.launch { c.settings.setProgramOneRmKg(exId, kg) } },
                        onUpdateDay = { updated ->
                            days = days.toMutableList().also { it[dayIndex] = updated }
                        },
                        onMoveDay = { delta ->
                            val to = (dayIndex + delta).coerceIn(0, days.lastIndex)
                            if (to != dayIndex) {
                                days = days.toMutableList().also { list -> list.add(to, list.removeAt(dayIndex)) }
                            }
                        },
                        onDeleteDay = {
                            if (days.size > 1) days = days.toMutableList().also { it.removeAt(dayIndex) }
                        },
                        onAddExercise = { pickerForDayIndex = dayIndex },
                    )
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        val nextNum = days.size + 1
                        days = days + PresetDay(
                            id = "day_${nextNum}_${System.currentTimeMillis().toString().takeLast(4)}",
                            name = "Day $nextNum",
                            notes = "",
                            exercises = emptyList(),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Add, null)
                    Text("Add training day", Modifier.padding(start = 6.dp))
                }
            }

            item {
                Button(
                    onClick = ::saveAndBack,
                    enabled = name.isNotBlank() && days.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) { Text("Save program") }
            }
        }
    }

    pickerForDayIndex?.let { idx ->
        val currentDay = days.getOrNull(idx)
        ExercisePickerDialog(
            onPicked = { pickedIds, _ ->
                if (currentDay != null) {
                    val additions = pickedIds.map { exId ->
                        PresetExercise(
                            exerciseId = exId,
                            targetSets = 3,
                            repsMin = 5,
                            repsMax = 8,
                            restSeconds = 120,
                            scheme = ExerciseScheme.DOUBLE_PROGRESSION,
                            notes = "",
                        )
                    }
                    days = days.toMutableList().also {
                        it[idx] = currentDay.copy(exercises = currentDay.exercises + additions)
                    }
                }
            },
            onCreateNew = { pickerForDayIndex = null; onCreateExercise() },
            onDismiss = { pickerForDayIndex = null },
            allowSuperset = false,
            alreadyAdded = currentDay?.exercises?.mapTo(HashSet()) { it.exerciseId }.orEmpty(),
        )
    }

    if (confirmRemove && programId != null) {
        ConfirmDialog(
            title = if (isBuiltIn) "Remove \"$name\"?" else "Delete \"$name\"?",
            message = if (isBuiltIn) "It will be removed from your program list. You can restore removed built-in programs from the Programs page."
            else "Your logged workouts are not affected.",
            confirmLabel = if (isBuiltIn) "Remove" else "Delete",
            destructive = true,
            onConfirm = { scope.launch { c.programs.remove(programId); onBack() } },
            onDismiss = { confirmRemove = false },
        )
    }

    if (confirmReset && programId != null) {
        ConfirmDialog(
            title = "Reset to built-in default?",
            message = "Discards your edits to \"$name\" and restores its original days and progressions.",
            confirmLabel = "Reset",
            onConfirm = {
                scope.launch {
                    c.programs.resetBuiltIn(programId)
                    val preset = PresetProgram.entries.firstOrNull { it.id == programId }
                    if (preset != null) {
                        name = preset.label
                        group = preset.group
                        customCategoryMode = false
                        customGroupText = preset.group
                        summary = preset.summary
                        days = Programs.daysFor(preset)
                        isModified = false
                    }
                    confirmReset = false
                }
            },
            onDismiss = { confirmReset = false },
        )
    }
}

private fun exerciseSummaryLine(ex: PresetExercise, equipmentLabel: String?): String {
    val base = when {
        ex.stages.isNotEmpty() -> {
            val preview = ex.stages.take(3).joinToString(" → ") { s ->
                s.label.ifBlank { "${s.targetSets}×${s.reps}${if (s.lastSetAmrap) "+" else ""}" }
            }
            val extra = if (ex.stages.size > 3) " (+${ex.stages.size - 3})" else ""
            "Subroutines: $preview$extra"
        }
        ex.setPlan != null -> {
            val decoded = SetPlan.decode(ex.setPlan).orEmpty()
            val work = decoded.filter { it.type != SetType.WARMUP }
            val hasPct = decoded.any { it.oneRmPercent != null || it.isTrainingWeight }
            val setsTxt = "${work.size.coerceAtLeast(1)} working set${if (work.size == 1) "" else "s"}"
            if (hasPct) "$setsTxt · % plan" else "$setsTxt · custom plan"
        }
        else -> {
            val reps = if (ex.repsMin == ex.repsMax) "${ex.repsMin}" else "${ex.repsMin}-${ex.repsMax}"
            "${ex.targetSets}×$reps · ${ex.scheme.label}"
        }
    }
    return base + (equipmentLabel?.let { " · $it" } ?: "")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProgramDayCard(
    dayIndex: Int,
    dayCount: Int,
    day: PresetDay,
    exerciseMap: Map<String, ExerciseEntity>,
    settings: AppSettings,
    percentRefs: Map<String, ExercisePercentRefs>,
    expandedExerciseKey: String?,
    onToggleExpand: (String) -> Unit,
    onSetFallbackOneRm: (String, Double) -> Unit,
    onUpdateDay: (PresetDay) -> Unit,
    onMoveDay: (Int) -> Unit,
    onDeleteDay: () -> Unit,
    onAddExercise: () -> Unit,
) {
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = day.name,
                    onValueChange = { onUpdateDay(day.copy(name = it)) },
                    label = { Text("Day ${dayIndex + 1} name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onMoveDay(-1) }, enabled = dayIndex > 0) {
                    Icon(Icons.Filled.ArrowUpward, "Move day up")
                }
                IconButton(onClick = { onMoveDay(1) }, enabled = dayIndex < dayCount - 1) {
                    Icon(Icons.Filled.ArrowDownward, "Move day down")
                }
                IconButton(onClick = onDeleteDay, enabled = dayCount > 1) {
                    Icon(Icons.Filled.Delete, "Remove day")
                }
            }
            OutlinedTextField(
                value = day.notes,
                onValueChange = { onUpdateDay(day.copy(notes = it)) },
                label = { Text("Day notes (optional)") },
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            if (day.exercises.isEmpty()) {
                Text(
                    "No exercises on this day yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                day.exercises.forEachIndexed { exIndex, exSpec ->
                    val rowKey = "${dayIndex}_$exIndex"
                    val expanded = expandedExerciseKey == rowKey
                    val exEntity = exerciseMap[exSpec.exerciseId]
                    val exName = exEntity?.displayName ?: exSpec.exerciseId
                    val autoRefs = percentRefs[exSpec.exerciseId] ?: ExercisePercentRefs()

                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onToggleExpand(rowKey) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(exName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    exerciseSummaryLine(exSpec, exEntity?.equipmentLabel),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onToggleExpand(rowKey) }) {
                                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, "Edit exercise rules")
                            }
                        }

                        if (expanded) {
                            ProgramExerciseEditor(
                                rowKey = rowKey,
                                exName = exName,
                                exEntity = exEntity,
                                exSpec = exSpec,
                                exIndex = exIndex,
                                exCount = day.exercises.size,
                                settings = settings,
                                autoRefs = autoRefs,
                                onSetFallbackOneRm = { kg -> onSetFallbackOneRm(exSpec.exerciseId, kg) },
                                onUpdate = { updated ->
                                    onUpdateDay(day.copy(exercises = day.exercises.toMutableList().also { it[exIndex] = updated }))
                                },
                                onMove = { delta ->
                                    val to = (exIndex + delta).coerceIn(0, day.exercises.lastIndex)
                                    if (to != exIndex) {
                                        onUpdateDay(day.copy(exercises = day.exercises.toMutableList().also { l -> l.add(to, l.removeAt(exIndex)) }))
                                    }
                                },
                                onRemove = {
                                    onUpdateDay(day.copy(exercises = day.exercises.toMutableList().also { it.removeAt(exIndex) }))
                                },
                            )
                        }
                        if (exIndex < day.exercises.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        }
                    }
                }
            }

            OutlinedButton(onClick = onAddExercise, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, null)
                Text(
                    "Add exercise to ${day.name.ifBlank { "day" }}",
                    Modifier.padding(start = 6.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProgramExerciseEditor(
    rowKey: String,
    exName: String,
    exEntity: ExerciseEntity?,
    exSpec: PresetExercise,
    exIndex: Int,
    exCount: Int,
    settings: AppSettings,
    autoRefs: ExercisePercentRefs,
    onSetFallbackOneRm: (Double) -> Unit,
    onUpdate: (PresetExercise) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    val advanced = exSpec.isAdvancedConfigured
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = !advanced,
                onClick = {
                    if (advanced) {
                        onUpdate(
                            exSpec.copy(
                                setPlan = null,
                                stages = emptyList(),
                                finalStageResetPercent = null,
                                resetAboveLastStage0Pass = false,
                                useGlobalFiveThreeOneWeek = false,
                            ),
                        )
                    }
                },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
            ) { Text("Simple", maxLines = 1, softWrap = false) }
            SegmentedButton(
                selected = advanced,
                onClick = {
                    if (!advanced) {
                        onUpdate(Programs.toAdvancedEditable(exSpec))
                    }
                },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
            ) { Text("Advanced", maxLines = 1, softWrap = false) }
        }
        Text(
            if (advanced) "Custom % sets, weights, or auto-switching subroutines."
            else "Simple target sets, reps, and built-in progression rule.",
            style = MaterialTheme.typography.bodySmall,
            color = muted,
        )

        if (!advanced) {
            var schemeExpanded by remember(rowKey) { mutableStateOf(false) }
            var setsText by remember(rowKey, exSpec.targetSets) { mutableStateOf(exSpec.targetSets.toString()) }
            var minText by remember(rowKey, exSpec.repsMin) { mutableStateOf(exSpec.repsMin.toString()) }
            var maxText by remember(rowKey, exSpec.repsMax) { mutableStateOf(exSpec.repsMax.toString()) }

            ExposedDropdownMenuBox(schemeExpanded, { schemeExpanded = it }) {
                OutlinedTextField(
                    value = exSpec.scheme.label,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Progression") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(schemeExpanded) },
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth(),
                )
                ExposedDropdownMenu(schemeExpanded, { schemeExpanded = false }) {
                    ExerciseScheme.entries.forEach { s ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(s.label, fontWeight = FontWeight.Medium)
                                    Text(s.hint, style = MaterialTheme.typography.labelSmall, color = muted)
                                }
                            },
                            onClick = { onUpdate(exSpec.copy(scheme = s)); schemeExpanded = false },
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = setsText,
                    onValueChange = { raw ->
                        setsText = raw.filter { it.isDigit() }
                        setsText.toIntOrNull()?.takeIf { it > 0 }?.let { onUpdate(exSpec.copy(targetSets = it)) }
                    },
                    label = { Text("Sets") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = minText,
                    onValueChange = { raw ->
                        minText = raw.filter { it.isDigit() }
                        minText.toIntOrNull()?.takeIf { it > 0 }?.let { v ->
                            onUpdate(exSpec.copy(repsMin = v, repsMax = maxOf(v, exSpec.repsMax)))
                        }
                    },
                    label = { Text("Min reps") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = maxText,
                    onValueChange = { raw ->
                        maxText = raw.filter { it.isDigit() }
                        maxText.toIntOrNull()?.takeIf { it > 0 }?.let { v ->
                            onUpdate(exSpec.copy(repsMax = maxOf(v, exSpec.repsMin)))
                        }
                    },
                    label = { Text("Max reps") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            val useSubroutines = exSpec.stages.isNotEmpty()
            var presetMenu by remember(rowKey) { mutableStateOf(false) }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Dynamic subroutines", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Auto-switch between set/rep or % stages on miss, stall, or each session.",
                            style = MaterialTheme.typography.bodySmall,
                            color = muted,
                        )
                    }
                    Switch(
                        checked = useSubroutines,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                val firstStage = ProgramStage(
                                    label = "Stage 1 · ${exSpec.targetSets}×${exSpec.repsMin}",
                                    targetSets = exSpec.targetSets.coerceAtLeast(1),
                                    reps = exSpec.repsMin.coerceAtLeast(1),
                                    repsMax = exSpec.repsMax.coerceAtLeast(exSpec.repsMin),
                                    setPlan = exSpec.setPlan,
                                    advanceTrigger = StageAdvanceTrigger.ON_FAIL,
                                )
                                val secondStage = ProgramStage(
                                    label = "Stage 2 · ${exSpec.targetSets + 1}×${(exSpec.repsMin - 1).coerceAtLeast(1)}",
                                    targetSets = (exSpec.targetSets + 1).coerceAtMost(12),
                                    reps = (exSpec.repsMin - 1).coerceAtLeast(1),
                                    repsMax = (exSpec.repsMin - 1).coerceAtLeast(1),
                                    advanceTrigger = StageAdvanceTrigger.ON_FAIL,
                                )
                                onUpdate(exSpec.copy(stages = listOf(firstStage, secondStage), setPlan = null))
                            } else {
                                val firstPlan = exSpec.stages.firstOrNull()?.setPlan ?: Programs.toAdvancedEditable(exSpec.copy(stages = emptyList(), setPlan = null)).setPlan
                                onUpdate(exSpec.copy(stages = emptyList(), setPlan = firstPlan))
                            }
                        },
                    )
                }
            }

            if (useSubroutines) {
                SubroutineListEditor(
                    rowKey = rowKey,
                    exName = exName,
                    exEntity = exEntity,
                    exSpec = exSpec,
                    settings = settings,
                    autoRefs = autoRefs,
                    presetMenuOpen = presetMenu,
                    onTogglePresetMenu = { presetMenu = it },
                    onSetFallbackOneRm = onSetFallbackOneRm,
                    onUpdate = onUpdate,
                )
            } else {
                val plan = remember(exSpec.setPlan) {
                    SetPlan.decode(exSpec.setPlan) ?: List(exSpec.targetSets.coerceAtLeast(1)) {
                        PlannedSet(reps = exSpec.repsMin.coerceAtLeast(1))
                    }
                }
                SetPlanDetailedEditor(
                    itemUid = "${rowKey}_plan",
                    exerciseName = exName,
                    plan = plan,
                    equipment = exEntity?.equipment,
                    settings = settings,
                    autoRefs = autoRefs,
                    onSetFallbackOneRm = onSetFallbackOneRm,
                    onChange = { nextPlan ->
                        val workSets = SetPlan.workingSets(nextPlan).coerceAtLeast(1)
                        val repsRange = SetPlan.repsRange(nextPlan)
                        onUpdate(
                            exSpec.copy(
                                setPlan = SetPlan.encode(nextPlan),
                                targetSets = workSets,
                                repsMin = repsRange?.first ?: exSpec.repsMin,
                                repsMax = repsRange?.last ?: exSpec.repsMax,
                            ),
                        )
                    },
                )

                var optionsExpanded by remember(rowKey) { mutableStateOf(false) }
                TextButton(onClick = { optionsExpanded = !optionsExpanded }) {
                    Icon(if (optionsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, Modifier.size(18.dp))
                    Text("Progression options", Modifier.padding(start = 4.dp))
                }
                if (optionsExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Auto-add weight on pass (% Train Wt)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Switch(checked = exSpec.incrementOnPass, onCheckedChange = { onUpdate(exSpec.copy(incrementOnPass = it)) })
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Auto-adjust TM from heavy 1+ AMRAP", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Switch(checked = exSpec.autoAdjustTmFromAmrap, onCheckedChange = { onUpdate(exSpec.copy(autoAdjustTmFromAmrap = it)) })
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Share progression across program days", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Switch(checked = !exSpec.scopeToRoutineDay, onCheckedChange = { onUpdate(exSpec.copy(scopeToRoutineDay = !it)) })
                        }
                    }
                }
            }
        }

        // Rest & notes (shared across both modes)
        var restText by remember(rowKey, exSpec.restSeconds) { mutableStateOf(exSpec.restSeconds.toString()) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = restText,
                onValueChange = { raw ->
                    restText = raw.filter { it.isDigit() }
                    restText.toIntOrNull()?.let { onUpdate(exSpec.copy(restSeconds = it)) }
                },
                label = { Text("Rest (s)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(104.dp),
            )
            OutlinedTextField(
                value = exSpec.notes,
                onValueChange = { onUpdate(exSpec.copy(notes = it)) },
                label = { Text("Note (optional)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { onMove(-1) }, enabled = exIndex > 0) { Text("Up") }
            TextButton(onClick = { onMove(1) }, enabled = exIndex < exCount - 1) { Text("Down") }
            TextButton(onClick = onRemove) {
                Text("Remove", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubroutineListEditor(
    rowKey: String,
    exName: String,
    exEntity: ExerciseEntity?,
    exSpec: PresetExercise,
    settings: AppSettings,
    autoRefs: ExercisePercentRefs,
    presetMenuOpen: Boolean,
    onTogglePresetMenu: (Boolean) -> Unit,
    onSetFallbackOneRm: (Double) -> Unit,
    onUpdate: (PresetExercise) -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var expandedStageIdx by remember(rowKey) { mutableStateOf<Int?>(0) }

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Subroutine stages (${exSpec.stages.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Box {
            TextButton(onClick = { onTogglePresetMenu(true) }) {
                Icon(Icons.Filled.AutoAwesome, null, Modifier.size(18.dp))
                Text("Templates", Modifier.padding(start = 4.dp))
            }
            DropdownMenu(expanded = presetMenuOpen, onDismissRequest = { onTogglePresetMenu(false) }) {
                Programs.SUBROUTINE_TEMPLATES.forEach { tpl ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(tpl.label, fontWeight = FontWeight.Medium)
                                Text(tpl.description, style = MaterialTheme.typography.labelSmall, color = muted)
                            }
                        },
                        onClick = {
                            onTogglePresetMenu(false)
                            val updated = Programs.applySubroutineTemplate(exSpec, tpl.id)
                            val first = updated.stages.firstOrNull()
                            onUpdate(
                                updated.copy(
                                    targetSets = first?.targetSets ?: updated.targetSets,
                                    repsMin = first?.reps ?: updated.repsMin,
                                    repsMax = first?.repsMax ?: updated.repsMax,
                                ),
                            )
                            expandedStageIdx = 0
                        },
                    )
                }
            }
        }
    }

    exSpec.stages.forEachIndexed { idx, stage ->
        val isExpanded = expandedStageIdx == idx
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth().clickable { expandedStageIdx = if (isExpanded) null else idx },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        val title = stage.label.ifBlank {
                            "${stage.targetSets}×${stage.reps}${if (stage.lastSetAmrap) "+" else ""}"
                        }
                        val detailTag = if (stage.setPlan != null) "Custom % / Sets" else "${stage.targetSets}×${stage.reps}${if (stage.lastSetAmrap) "+" else ""}"
                        Text("Stage ${idx + 1}: $title", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text("${stage.advanceTrigger.label} · $detailTag", style = MaterialTheme.typography.labelSmall, color = muted)
                    }
                    if (exSpec.stages.size > 1) {
                        IconButton(
                            onClick = {
                                val next = exSpec.stages.toMutableList().also { it.removeAt(idx) }
                                onUpdate(exSpec.copy(stages = next))
                                expandedStageIdx = null
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Filled.Delete, "Remove stage", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    Icon(if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
                }

                if (isExpanded) {
                    fun updateStage(nextStage: ProgramStage) {
                        val nextList = exSpec.stages.toMutableList().also { it[idx] = nextStage }
                        onUpdate(
                            exSpec.copy(
                                stages = nextList,
                                targetSets = if (idx == 0) nextStage.targetSets else exSpec.targetSets,
                                repsMin = if (idx == 0) nextStage.reps else exSpec.repsMin,
                                repsMax = if (idx == 0) nextStage.repsMax else exSpec.repsMax,
                            ),
                        )
                    }

                    OutlinedTextField(
                        value = stage.label,
                        onValueChange = { updateStage(stage.copy(label = it)) },
                        label = { Text("Stage label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text("Switch trigger", style = MaterialTheme.typography.labelSmall, color = muted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StageAdvanceTrigger.entries.forEach { trigger ->
                            FilterChip(
                                selected = stage.advanceTrigger == trigger,
                                onClick = { updateStage(stage.copy(advanceTrigger = trigger)) },
                                label = { Text(trigger.label, maxLines = 1, softWrap = false) },
                            )
                        }
                    }

                    if (stage.advanceTrigger == StageAdvanceTrigger.ON_STALL) {
                        var missesText by remember(idx, stage.stallSessions) { mutableStateOf(stage.stallSessions.toString()) }
                        var transPctText by remember(idx, stage.nextStageWeightPercent) { mutableStateOf(stage.nextStageWeightPercent?.toString() ?: "") }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = missesText,
                                onValueChange = { raw ->
                                    missesText = raw.filter { it.isDigit() }.take(2)
                                    missesText.toIntOrNull()?.takeIf { it > 0 }?.let { updateStage(stage.copy(stallSessions = it)) }
                                },
                                label = { Text("Misses to switch") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = transPctText,
                                onValueChange = { raw ->
                                    transPctText = raw.filter { it.isDigit() }.take(3)
                                    updateStage(stage.copy(nextStageWeightPercent = transPctText.toIntOrNull()?.coerceIn(50, 120)))
                                },
                                label = { Text("Carry % wt (opt)") },
                                placeholder = { Text("100") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    val hasCustomStagePlan = stage.setPlan != null
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = !hasCustomStagePlan,
                            onClick = { if (hasCustomStagePlan) updateStage(stage.copy(setPlan = null)) },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                        ) { Text("Sets × Reps", maxLines = 1, softWrap = false) }
                        SegmentedButton(
                            selected = hasCustomStagePlan,
                            onClick = {
                                if (!hasCustomStagePlan) {
                                    val count = stage.targetSets.coerceIn(1, 12)
                                    val reps = stage.reps.coerceAtLeast(1)
                                    val encoded = (1..count).joinToString(";") { s ->
                                        val code = if (stage.lastSetAmrap && s == count) "F" else "N"
                                        val pct = if (s == 1) "TW" else "100%TW"
                                        "$code:$pct:$reps"
                                    }
                                    updateStage(stage.copy(setPlan = encoded))
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                        ) { Text("Custom %", maxLines = 1, softWrap = false) }
                    }

                    if (!hasCustomStagePlan) {
                        var sSets by remember(idx, stage.targetSets) { mutableStateOf(stage.targetSets.toString()) }
                        var sReps by remember(idx, stage.reps) { mutableStateOf(stage.reps.toString()) }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = sSets,
                                onValueChange = { raw ->
                                    sSets = raw.filter { it.isDigit() }.take(2)
                                    sSets.toIntOrNull()?.takeIf { it > 0 }?.let { updateStage(stage.copy(targetSets = it)) }
                                },
                                label = { Text("Sets") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = sReps,
                                onValueChange = { raw ->
                                    sReps = raw.filter { it.isDigit() }.take(2)
                                    sReps.toIntOrNull()?.takeIf { it > 0 }?.let { updateStage(stage.copy(reps = it, repsMax = maxOf(it, stage.repsMax))) }
                                },
                                label = { Text("Reps") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("AMRAP +", style = MaterialTheme.typography.labelSmall, color = muted)
                                Switch(checked = stage.lastSetAmrap, onCheckedChange = { updateStage(stage.copy(lastSetAmrap = it)) })
                            }
                        }
                    } else {
                        val decodedStagePlan = remember(stage.setPlan) {
                            SetPlan.decode(stage.setPlan) ?: listOf(PlannedSet(reps = stage.reps))
                        }
                        SetPlanDetailedEditor(
                            itemUid = "${rowKey}_stage_$idx",
                            exerciseName = exName,
                            plan = decodedStagePlan,
                            equipment = exEntity?.equipment,
                            settings = settings,
                            autoRefs = autoRefs,
                            onSetFallbackOneRm = onSetFallbackOneRm,
                            onChange = { nextPlan ->
                                val workSets = SetPlan.workingSets(nextPlan).coerceAtLeast(1)
                                val repsRange = SetPlan.repsRange(nextPlan)
                                updateStage(
                                    stage.copy(
                                        setPlan = SetPlan.encode(nextPlan),
                                        targetSets = workSets,
                                        reps = repsRange?.first ?: stage.reps,
                                        repsMax = repsRange?.last ?: stage.repsMax,
                                        lastSetAmrap = nextPlan.lastOrNull()?.type == SetType.FAILURE,
                                    ),
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    OutlinedButton(
        onClick = {
            val nextIdx = exSpec.stages.size + 1
            val last = exSpec.stages.lastOrNull()
            val newStage = ProgramStage(
                label = "Stage $nextIdx",
                targetSets = last?.targetSets ?: 3,
                reps = last?.reps ?: 5,
                repsMax = last?.repsMax ?: 5,
                lastSetAmrap = last?.lastSetAmrap ?: false,
                advanceTrigger = last?.advanceTrigger ?: StageAdvanceTrigger.ON_FAIL,
            )
            onUpdate(exSpec.copy(stages = exSpec.stages + newStage))
            expandedStageIdx = exSpec.stages.size
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Filled.Add, null)
        Text("Add subroutine", Modifier.padding(start = 6.dp))
    }

    // Compact Cycle & Reset Rules
    var cycleRulesExpanded by remember(rowKey) { mutableStateOf(false) }
    TextButton(onClick = { cycleRulesExpanded = !cycleRulesExpanded }) {
        Icon(if (cycleRulesExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, Modifier.size(18.dp))
        Text("Cycle & reset rules", Modifier.padding(start = 4.dp))
    }
    if (cycleRulesExpanded) {
        val isWave = exSpec.stages.firstOrNull()?.advanceTrigger == StageAdvanceTrigger.EACH_SESSION
        val unit = settings.unit
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isWave) {
                var resetPctText by remember(rowKey, exSpec.finalStageResetPercent) {
                    mutableStateOf(exSpec.finalStageResetPercent?.toString() ?: "")
                }
                OutlinedTextField(
                    value = resetPctText,
                    onValueChange = { raw ->
                        resetPctText = raw.filter { it.isDigit() }.take(3)
                        onUpdate(exSpec.copy(finalStageResetPercent = resetPctText.toIntOrNull()?.coerceIn(50, 100)))
                    },
                    label = { Text("Reset % after final stage fails (blank = hold)") },
                    placeholder = { Text("e.g. 85") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Add weight on pass", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = exSpec.incrementOnPass, onCheckedChange = { onUpdate(exSpec.copy(incrementOnPass = it)) })
                }
            } else {
                var bumpText by remember(rowKey, exSpec.cycleWeightBumpKg, unit) {
                    mutableStateOf(exSpec.cycleWeightBumpKg?.let { formatWeight(unit.fromKg(it)) } ?: "")
                }
                OutlinedTextField(
                    value = bumpText,
                    onValueChange = { raw ->
                        bumpText = raw.filter { it.isDigit() || it == '.' || it == ',' }
                        val num = bumpText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0.0 }
                        onUpdate(exSpec.copy(cycleWeightBumpKg = num?.let { unit.toKg(it) }))
                    },
                    label = { Text("Per-cycle TM / 1RM bump (${unit.label}, blank = auto)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Share progress across all program days", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Switch(checked = !exSpec.scopeToRoutineDay, onCheckedChange = { onUpdate(exSpec.copy(scopeToRoutineDay = !it)) })
            }
        }
    }
}
