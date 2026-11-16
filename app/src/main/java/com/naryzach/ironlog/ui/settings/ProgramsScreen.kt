package com.naryzach.ironlog.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.data.repo.ProgramSync
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.data.settings.Defaults
import com.naryzach.ironlog.data.settings.ProgramStartMode
import com.naryzach.ironlog.domain.ExerciseScheme
import com.naryzach.ironlog.domain.PresetProgram
import com.naryzach.ironlog.domain.ProgramInfo
import com.naryzach.ironlog.domain.Programs
import com.naryzach.ironlog.ui.components.ConfirmDialog
import com.naryzach.ironlog.ui.components.Fmt
import com.naryzach.ironlog.ui.components.SectionTitle
import com.naryzach.ironlog.ui.components.container
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProgramsScreen(
    onBack: () -> Unit,
    onNewProgram: () -> Unit = {},
    onEditProgram: (String) -> Unit = {},
) {
    val c = container()
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val overrides by c.programs.overrides.collectAsStateWithLifecycle(initialValue = emptyList())
    val catalog = remember(overrides) { Programs.catalog(overrides) }
    val removedBuiltIns = remember(overrides) { Programs.catalog(overrides, includeRemoved = true).filter { it.isRemoved } }
    val activeProg = remember(settings.activeProgramId, overrides) {
        Programs.findProgram(settings.activeProgramId, overrides)
    }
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
    var dialogTarget by remember { mutableStateOf<ProgramInfo?>(null) }
    val dialogWeights = remember { mutableStateMapOf<String, String>() }
    var dialogNotice by remember { mutableStateOf<String?>(null) }
    var modifyPickerOpen by remember { mutableStateOf(false) }
    var removePickerOpen by remember { mutableStateOf(false) }
    var restorePickerOpen by remember { mutableStateOf(false) }
    var confirmRemoveTarget by remember { mutableStateOf<ProgramInfo?>(null) }

    fun openProgramDialog(program: ProgramInfo) {
        scope.launch {
            val estimated1Rms = ProgramSync.estimateRecentOneRepMaxesKg(c.db, settings)
            for ((id, _) in Programs.CORE_LIFTS) {
                val prefKg = if (program.usesTrainingMax) {
                    settings.trainingMaxKg[id]?.takeIf { it > 0.0 }
                        ?: estimated1Rms[id]?.times(0.90)
                        ?: settings.programOneRmKg[id]?.takeIf { it > 0.0 }?.times(0.90)
                } else {
                    estimated1Rms[id]
                        ?: settings.trainingMaxKg[id]?.takeIf { it > 0.0 }?.div(0.90)
                        ?: settings.programOneRmKg[id]?.takeIf { it > 0.0 }
                }
                dialogWeights[id] = if (prefKg != null && prefKg > 0.0) formatWeight(unit.fromKg(prefKg)) else ""
            }
            dialogNotice = null
            dialogTarget = program
        }
    }

    fun deactivateProgram() {
        scope.launch {
            val prevLabel = activeProg?.fullLabel ?: "Program"
            c.settings.switchProgram(programId = null)
            ProgramSync.sync(c.db, null)
            statusText = "$prevLabel turned off and removed from your routine list."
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
                "One built-in program can be active at a time so your routine list and Next Up rotation stay focused. Switching lets you continue at equivalent weights or start fresh from 1RMs.",
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            ActiveProgramCard(
                activeProgram = activeProg,
                startedAt = settings.programStartedAt,
                startMode = settings.programStartMode,
                onRestart = { activeProg?.let(::openProgramDialog) },
                onTurnOff = ::deactivateProgram,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )

            statusText?.let {
                Text(
                    it,
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            activeProg?.let { active ->
                ActiveProgramSettingsSection(
                    program = active,
                    settings = settings,
                    unit = unit,
                    unitLabel = unitLabel,
                    tmInputs = tmInputs,
                    onUpdateTm = { id, clean ->
                        tmInputs[id] = clean
                        val num = clean.toDoubleOrNull()
                        scope.launch {
                            c.settings.setTrainingMaxKg(id, if (num != null && num > 0.0) unit.toKg(num) else 0.0)
                        }
                    },
                    onEstimateTms = {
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
                                statusText = "Estimated 90% TMs from your recent sets for ${rounded.size} lift(s)."
                            }
                        }
                    },
                    onSetFiveThreeOneWeek = { wk -> scope.launch { c.settings.setFiveThreeOneWeek(wk) } },
                    onSetMicroStep = { micro -> scope.launch { c.settings.setProgressionMicroStep(micro) } },
                    onSetLpDeload = { misses -> scope.launch { c.settings.setLpMissDeloadThreshold(misses) } },
                    onSetGzclResetPct = { pct -> scope.launch { c.settings.setGzclT1ResetPercent(pct) } },
                    onSetTexasVolumePct = { pct -> scope.launch { c.settings.setTexasVolumePercent(pct) } },
                    onSetDoubleProgStrict = { strict -> scope.launch { c.settings.setDoubleProgressionStrict(strict) } },
                )
            }

            val groups = catalog.groupBy { it.group }
            for ((groupName, programs) in groups) {
                SectionTitle(groupName, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                programs.forEach { program ->
                    val selected = program.id == settings.activeProgramId
                    val badge = when {
                        !program.isBuiltIn -> " · Custom"
                        program.isModified -> " · Modified"
                        else -> ""
                    }
                    ListItem(
                        headlineContent = { Text(program.label + badge, fontWeight = FontWeight.Medium) },
                        supportingContent = { Text(program.summary.ifBlank { "${program.days.size} training day(s)" }) },
                        trailingContent = {
                            RadioButton(selected = selected, onClick = { openProgramDialog(program) })
                        },
                        modifier = Modifier.clickable { openProgramDialog(program) },
                    )
                    HorizontalDivider(
                        Modifier.padding(start = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                }
            }

            // Manage programs section at the bottom of the page
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Manage programs", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Create your own multi-day program, customize any existing program's days & progression rules, or remove programs you don't use.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onNewProgram, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Add, null)
                        Text("Add program", Modifier.padding(start = 6.dp), maxLines = 1, softWrap = false)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { modifyPickerOpen = true }, enabled = catalog.isNotEmpty(), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Edit, null)
                            Text("Modify", Modifier.padding(start = 6.dp), maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(onClick = { removePickerOpen = true }, enabled = catalog.isNotEmpty(), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Delete, null)
                            Text("Remove", Modifier.padding(start = 6.dp), maxLines = 1, softWrap = false)
                        }
                    }
                    if (removedBuiltIns.isNotEmpty()) {
                        TextButton(onClick = { restorePickerOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Restore, null)
                            Text("Restore removed built-in programs (${removedBuiltIns.size})", Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("How auto-calculation works", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        "• GZCLP: T1 steps 5x3+ → 6x2+ → 10x1+ on misses before resetting to your T1 reset % (5x3+); T2 steps 3x10 → 3x8 → 3x6 before resetting slightly heavier than your best 3x10.\n" +
                            "• Starting Strength / StrongLifts / Greyskull LP: Adds weight on completion; StrongLifts automatically steps 5x5 → 3x5 → 3x3 (-10%) on stalls, SS deloads 10% after consecutive misses, Greyskull deloads immediately on <5 AMRAP reps and double-jumps at 10+.\n" +
                            "• Texas Method & Madcow 5x5: Computes Monday volume/ramped sets, Wednesday light recovery, and Friday heavy PR sets from prior weeks.\n" +
                            "• 5/3/1 & nSuns: Computes warm-ups, main sets, FSL/BBB/nSuns pyramids, auto-rotates weekly waves + bumps TMs on cycle completion (and adjusts nSuns TM from 1+ AMRAPs).\n" +
                            "• Double Progression & Custom Subroutines: Holds weight while pushing reps, or define your own % 1RM / % TM / % Train Wt sets & auto-switching subroutines in the Program Builder.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    dialogTarget?.let { target ->
        SwitchProgramDialog(
            target = target,
            currentActive = activeProg,
            settings = settings,
            unit = unit,
            unitLabel = unitLabel,
            weightInputs = dialogWeights,
            estimateNotice = dialogNotice,
            onEstimate = { editingTms ->
                scope.launch {
                    val estKg = if (editingTms) {
                        ProgramSync.estimateTrainingMaxesFromHistory(c.db, settings)
                    } else {
                        ProgramSync.estimateRecentOneRepMaxesKg(c.db, settings)
                    }
                    if (estKg.isEmpty()) {
                        dialogNotice = "No completed barbell lift history found yet."
                    } else {
                        val barDisplay = settings.barWeight.takeIf { it > 0.0 } ?: Defaults.bar(unit)
                        val plates = settings.plates.ifEmpty { Defaults.plates(unit) }
                        for ((id, _) in Programs.CORE_LIFTS) {
                            val kg = estKg[id]
                            if (kg != null && kg > 0.0) {
                                val rounded = Programs.roundToBarStepKg(kg, unit, barDisplay, plates)
                                dialogWeights[id] = formatWeight(unit.fromKg(rounded))
                            }
                        }
                        dialogNotice = if (editingTms) {
                            "Estimated 90% TMs from recent sets."
                        } else {
                            "Estimated 1RMs from recent sets."
                        }
                    }
                }
            },
            onDismiss = { dialogTarget = null },
            onConfirm = { mode, kgMap, editingTms, week, micro, lpMiss, gzclReset, gzclT1Stage, gzclT2Stage, tmVolPct, dpStrict ->
                scope.launch {
                    val barDisplay = settings.barWeight.takeIf { it > 0.0 } ?: Defaults.bar(unit)
                    val plates = settings.plates.ifEmpty { Defaults.plates(unit) }
                    val oneRmKgMap: Map<String, Double>
                    val nextTms: Map<String, Double>
                    if (editingTms) {
                        nextTms = if (kgMap.isEmpty()) settings.trainingMaxKg else settings.trainingMaxKg.toMutableMap().apply { putAll(kgMap) }
                        oneRmKgMap = kgMap.mapValues { (_, tm) -> tm / 0.90 }
                    } else {
                        oneRmKgMap = kgMap
                        val factor = if (mode == ProgramStartMode.FRESH_1RM) 0.85 else 0.90
                        val computedTms = kgMap.mapValues { (_, oneRm) ->
                            Programs.roundToBarStepKg(oneRm * factor, unit, barDisplay, plates)
                        }
                        nextTms = if (mode == ProgramStartMode.FRESH_1RM) {
                            computedTms
                        } else {
                            settings.trainingMaxKg.toMutableMap().apply { putAll(computedTms) }
                        }
                    }

                    c.settings.setProgressionMicroStep(micro)
                    c.settings.setLpMissDeloadThreshold(lpMiss)
                    c.settings.setGzclT1ResetPercent(gzclReset)
                    c.settings.setTexasVolumePercent(tmVolPct)
                    c.settings.setDoubleProgressionStrict(dpStrict)

                    c.settings.switchProgram(
                        programId = target.id,
                        startedAt = System.currentTimeMillis(),
                        startMode = mode,
                        oneRmKg = oneRmKgMap,
                        trainingMaxKg = nextTms,
                        fiveThreeOneWeek = week,
                        gzclStartT1Stage = if (mode == ProgramStartMode.FRESH_1RM) 0 else gzclT1Stage,
                        gzclStartT2Stage = if (mode == ProgramStartMode.FRESH_1RM) 0 else gzclT2Stage,
                    )
                    ProgramSync.sync(c.db, target.id)
                    dialogTarget = null
                    statusText = "${target.fullLabel} is now active (${mode.label.lowercase()})."
                }
            },
        )
    }

    if (modifyPickerOpen) {
        ProgramPickerDialog(
            title = "Modify which program?",
            programs = catalog,
            onPick = { chosen ->
                modifyPickerOpen = false
                onEditProgram(chosen.id)
            },
            onDismiss = { modifyPickerOpen = false },
        )
    }

    if (removePickerOpen) {
        ProgramPickerDialog(
            title = "Remove which program?",
            programs = catalog,
            onPick = { chosen ->
                removePickerOpen = false
                confirmRemoveTarget = chosen
            },
            onDismiss = { removePickerOpen = false },
        )
    }

    if (restorePickerOpen) {
        ProgramPickerDialog(
            title = "Restore built-in program",
            programs = removedBuiltIns,
            onPick = { chosen ->
                restorePickerOpen = false
                scope.launch {
                    c.programs.restoreBuiltIn(chosen.id)
                    statusText = "${chosen.label} restored to your program list."
                }
            },
            onDismiss = { restorePickerOpen = false },
        )
    }

    confirmRemoveTarget?.let { target ->
        ConfirmDialog(
            title = if (target.isBuiltIn) "Remove \"${target.label}\"?" else "Delete \"${target.label}\"?",
            message = if (target.isBuiltIn) "It will be hidden from your programs list (and turned off if active). You can restore it anytime."
            else "It will be removed (and turned off if active). Your logged workouts stay intact.",
            confirmLabel = if (target.isBuiltIn) "Remove" else "Delete",
            destructive = true,
            onConfirm = {
                scope.launch {
                    c.programs.remove(target.id)
                    statusText = "${target.label} removed."
                }
            },
            onDismiss = { confirmRemoveTarget = null },
        )
    }
}

@Composable
private fun ProgramPickerDialog(
    title: String,
    programs: List<ProgramInfo>,
    onPick: (ProgramInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                programs.forEach { prog ->
                    ListItem(
                        headlineContent = { Text(prog.fullLabel, fontWeight = FontWeight.Medium) },
                        supportingContent = { Text("${prog.group} · ${prog.days.size} day(s)") },
                        modifier = Modifier.clickable { onPick(prog) },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ActiveProgramCard(
    activeProgram: ProgramInfo?,
    startedAt: Long,
    startMode: ProgramStartMode,
    onRestart: () -> Unit,
    onTurnOff: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (activeProgram != null) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (activeProgram != null) {
                Text(
                    "ACTIVE PROGRAM · ${activeProgram.group.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
                Text(
                    activeProgram.fullLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    activeProgram.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                )
                if (startedAt > 0L) {
                    Text(
                        "Started ${Fmt.relativeDay(startedAt).lowercase()} · ${startMode.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(onClick = onRestart) {
                        Text("Restart / recalibrate")
                    }
                    TextButton(onClick = onTurnOff) {
                        Text("Turn off")
                    }
                }
            } else {
                Text(
                    "No active program",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Select any program below to configure it and add its workouts to your routine list.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveProgramSettingsSection(
    program: ProgramInfo,
    settings: AppSettings,
    unit: WeightUnit,
    unitLabel: String,
    tmInputs: Map<String, String>,
    onUpdateTm: (String, String) -> Unit,
    onEstimateTms: () -> Unit,
    onSetFiveThreeOneWeek: (Int) -> Unit,
    onSetMicroStep: (Boolean) -> Unit,
    onSetLpDeload: (Int) -> Unit,
    onSetGzclResetPct: (Int) -> Unit,
    onSetTexasVolumePct: (Int) -> Unit,
    onSetDoubleProgStrict: (Boolean) -> Unit,
) {
    SectionTitle("${program.fullLabel} settings", Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
    Column(
        Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ProgramSubSettingsContent(
            program = program,
            unit = unit,
            fiveThreeOneWeek = settings.fiveThreeOneWeek,
            onFiveThreeOneWeekChange = onSetFiveThreeOneWeek,
            microStep = settings.progressionMicroStep,
            onMicroStepChange = onSetMicroStep,
            lpMissThreshold = settings.lpMissDeloadThreshold,
            onLpMissThresholdChange = onSetLpDeload,
            gzclResetPct = settings.gzclT1ResetPercent,
            onGzclResetPctChange = onSetGzclResetPct,
            texasVolumePct = settings.texasVolumePercent,
            onTexasVolumePctChange = onSetTexasVolumePct,
            doubleProgStrict = settings.doubleProgressionStrict,
            onDoubleProgStrictChange = onSetDoubleProgStrict,
        )

        if (program.usesTrainingMax) {
            Text(
                "Training Maxes ($unitLabel) — typically 85–90% of your 1RM:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Programs.CORE_LIFTS.chunked(2).forEach { pair ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    pair.forEach { (id, label) ->
                        TrainingMaxField(
                            label = label,
                            unitLabel = unitLabel,
                            value = tmInputs[id].orEmpty(),
                            onValueChange = { raw ->
                                val clean = raw.filter { ch -> ch.isDigit() || ch == '.' }
                                onUpdateTm(id, clean)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = onEstimateTms,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Icon(Icons.Filled.AutoAwesome, null)
                Text(
                    "Estimate TMs from history",
                    Modifier.padding(start = 8.dp),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProgramSubSettingsContent(
    program: ProgramInfo,
    unit: WeightUnit,
    fiveThreeOneWeek: Int,
    onFiveThreeOneWeekChange: (Int) -> Unit,
    microStep: Boolean,
    onMicroStepChange: (Boolean) -> Unit,
    lpMissThreshold: Int,
    onLpMissThresholdChange: (Int) -> Unit,
    gzclResetPct: Int,
    onGzclResetPctChange: (Int) -> Unit,
    texasVolumePct: Int,
    onTexasVolumePctChange: (Int) -> Unit,
    doubleProgStrict: Boolean,
    onDoubleProgStrictChange: (Boolean) -> Unit,
) {
    val schemes = remember(program.days) {
        program.days.flatMapTo(HashSet()) { d -> d.exercises.map { it.scheme } }
    }
    if (program.usesFiveThreeOneCycle) {
        Text("Cycle week", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                1 to "Week 1 (5s · 65/75/85%)",
                2 to "Week 2 (3s · 70/80/90%)",
                3 to "Week 3 (5/3/1 · 75/85/95%)",
                4 to "Week 4 (Deload)",
            ).forEach { (wk, label) ->
                FilterChip(
                    selected = fiveThreeOneWeek == wk,
                    onClick = { onFiveThreeOneWeekChange(wk) },
                    label = { Text(label) },
                )
            }
        }
    }

    if (!program.usesTrainingMax) {
        val stdLabel = if (unit == WeightUnit.KG) "Standard (+2.5/5 kg)" else "Standard (+5/10 lb)"
        val microLabel = if (unit == WeightUnit.KG) "Micro (+1.25/2.5 kg)" else "Micro (+2.5/5 lb)"
        Text("Weight increments", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(selected = !microStep, onClick = { onMicroStepChange(false) }, label = { Text(stdLabel) })
            FilterChip(selected = microStep, onClick = { onMicroStepChange(true) }, label = { Text(microLabel) })
        }
    }

    if (ExerciseScheme.LP_3X5 in schemes || ExerciseScheme.LP_5X5 in schemes) {
        Text("Stall deload (-10%)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(2 to "After 2 misses", 3 to "After 3 misses", 0 to "Off").forEach { (n, label) ->
                FilterChip(
                    selected = lpMissThreshold == n,
                    onClick = { onLpMissThresholdChange(n) },
                    label = { Text(label) },
                )
            }
        }
    }
    if (ExerciseScheme.GZCL_T1 in schemes) {
        Text("T1 reset % after missing 10×1+", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(80, 85, 90).forEach { pct ->
                FilterChip(
                    selected = gzclResetPct == pct,
                    onClick = { onGzclResetPctChange(pct) },
                    label = { Text("$pct%") },
                )
            }
        }
    }
    if (ExerciseScheme.TM_MON_VOLUME in schemes) {
        Text("Monday 5×5 volume (% of Fri 5RM)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(80, 85, 90).forEach { pct ->
                FilterChip(
                    selected = texasVolumePct == pct,
                    onClick = { onTexasVolumePctChange(pct) },
                    label = { Text("$pct%") },
                )
            }
        }
    }
    if (ExerciseScheme.DOUBLE_PROGRESSION in schemes) {
        Text("Add weight when", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(selected = doubleProgStrict, onClick = { onDoubleProgStrictChange(true) }, label = { Text("All sets hit max reps") })
            FilterChip(selected = !doubleProgStrict, onClick = { onDoubleProgStrictChange(false) }, label = { Text("First set hits max reps") })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SwitchProgramDialog(
    target: ProgramInfo,
    currentActive: ProgramInfo?,
    settings: AppSettings,
    unit: WeightUnit,
    unitLabel: String,
    weightInputs: MutableMap<String, String>,
    estimateNotice: String?,
    onEstimate: (editingTms: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (
        mode: ProgramStartMode,
        kgMap: Map<String, Double>,
        editingTms: Boolean,
        week: Int,
        microStep: Boolean,
        lpMiss: Int,
        gzclReset: Int,
        gzclT1Stage: Int,
        gzclT2Stage: Int,
        texasVolumePct: Int,
        doubleProgStrict: Boolean,
    ) -> Unit,
) {
    var mode by remember(target) {
        mutableStateOf(
            if (weightInputs.values.any { it.isNotBlank() } || (currentActive?.usesTrainingMax == true && target.usesTrainingMax)) {
                ProgramStartMode.EQUIVALENT
            } else {
                ProgramStartMode.FRESH_1RM
            },
        )
    }
    val same531Family = currentActive?.usesFiveThreeOneCycle == true && target.usesFiveThreeOneCycle
    var week by remember(target) { mutableIntStateOf(if (same531Family) settings.fiveThreeOneWeek else 1) }
    var microStep by remember(target) { mutableStateOf(settings.progressionMicroStep) }
    var lpMiss by remember(target) { mutableIntStateOf(settings.lpMissDeloadThreshold) }
    var gzclReset by remember(target) { mutableIntStateOf(settings.gzclT1ResetPercent) }
    var gzclT1Stage by remember(target) { mutableIntStateOf(settings.gzclStartT1Stage) }
    var gzclT2Stage by remember(target) { mutableIntStateOf(settings.gzclStartT2Stage) }
    var texasVolPct by remember(target) { mutableIntStateOf(settings.texasVolumePercent) }
    var doubleProgStrict by remember(target) { mutableStateOf(settings.doubleProgressionStrict) }

    val editingTms = target.usesTrainingMax && mode == ProgramStartMode.EQUIVALENT
    var prevEditingTms by remember(target) { mutableStateOf(editingTms) }
    LaunchedEffect(mode) {
        if (prevEditingTms != editingTms) {
            val scale = if (editingTms) 0.90 else (1.0 / 0.90)
            for ((id, _) in Programs.CORE_LIFTS) {
                val cur = weightInputs[id]?.toDoubleOrNull()
                if (cur != null && cur > 0.0) {
                    weightInputs[id] = formatWeight(cur * scale)
                }
            }
            prevEditingTms = editingTms
        }
        if (mode == ProgramStartMode.FRESH_1RM && target.usesFiveThreeOneCycle) {
            week = 1
        }
    }

    val title = when {
        target.id == currentActive?.id -> "Restart ${target.fullLabel}"
        currentActive != null -> "Switch to ${target.fullLabel}"
        else -> "Start ${target.fullLabel}"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ModeOptionCard(
                    selected = mode == ProgramStartMode.EQUIVALENT,
                    title = ProgramStartMode.EQUIVALENT.label,
                    subtitle = when {
                        same531Family -> "Keeps your Training Maxes and lets you continue mid-cycle without losing progress."
                        target.usesTrainingMax -> "Uses 90% Training Maxes matched to your current strength."
                        else -> "Maps your current 1RMs (~95% of target rep-max) to Day 1 working weights cleanly without carrying over old stalls."
                    },
                    onClick = { mode = ProgramStartMode.EQUIVALENT },
                )
                ModeOptionCard(
                    selected = mode == ProgramStartMode.FRESH_1RM,
                    title = ProgramStartMode.FRESH_1RM.label,
                    subtitle = "Starts at Week 1 / Stage 1 (~85% TM or ~85% of rep-max) for fresh progression runway, ignoring prior stall history.",
                    onClick = { mode = ProgramStartMode.FRESH_1RM },
                )

                HorizontalDivider(Modifier.padding(vertical = 2.dp))

                ProgramSubSettingsContent(
                    program = target,
                    unit = unit,
                    fiveThreeOneWeek = week,
                    onFiveThreeOneWeekChange = { week = it },
                    microStep = microStep,
                    onMicroStepChange = { microStep = it },
                    lpMissThreshold = lpMiss,
                    onLpMissThresholdChange = { lpMiss = it },
                    gzclResetPct = gzclReset,
                    onGzclResetPctChange = { gzclReset = it },
                    texasVolumePct = texasVolPct,
                    onTexasVolumePctChange = { texasVolPct = it },
                    doubleProgStrict = doubleProgStrict,
                    onDoubleProgStrictChange = { doubleProgStrict = it },
                )

                if (target.id == PresetProgram.GZCLP.id && mode == ProgramStartMode.EQUIVALENT) {
                    Text("Starting stages", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(0 to "T1 5×3+", 1 to "T1 6×2+", 2 to "T1 10×1+").forEach { (idx, lbl) ->
                            FilterChip(selected = gzclT1Stage == idx, onClick = { gzclT1Stage = idx }, label = { Text(lbl) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(0 to "T2 3×10", 1 to "T2 3×8", 2 to "T2 3×6").forEach { (idx, lbl) ->
                            FilterChip(selected = gzclT2Stage == idx, onClick = { gzclT2Stage = idx }, label = { Text(lbl) })
                        }
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 2.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (editingTms) "Training Maxes ($unitLabel)" else "1RMs ($unitLabel)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (mode == ProgramStartMode.FRESH_1RM) {
                        TextButton(onClick = { Programs.CORE_LIFTS.forEach { (id, _) -> weightInputs[id] = "" } }) {
                            Text("Clear")
                        }
                    }
                }

                OutlinedButton(
                    onClick = { onEstimate(editingTms) },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Filled.AutoAwesome, null)
                    Text(
                        if (editingTms) "Estimate TMs from history" else "Estimate 1RMs from history",
                        Modifier.padding(start = 8.dp),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                estimateNotice?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                Programs.CORE_LIFTS.chunked(2).forEach { pair ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { (id, label) ->
                            TrainingMaxField(
                                label = label,
                                unitLabel = unitLabel,
                                value = weightInputs[id].orEmpty(),
                                onValueChange = { raw ->
                                    weightInputs[id] = raw.filter { ch -> ch.isDigit() || ch == '.' }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val kgMap = Programs.CORE_LIFTS.mapNotNull { (id, _) ->
                        val v = weightInputs[id]?.toDoubleOrNull()
                        if (v != null && v > 0.0) id to unit.toKg(v) else null
                    }.toMap()
                    onConfirm(mode, kgMap, editingTms, week, microStep, lpMiss, gzclReset, gzclT1Stage, gzclT2Stage, texasVolPct, doubleProgStrict)
                },
            ) {
                Text(if (currentActive != null && target.id != currentActive.id) "Switch program" else "Start")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun ModeOptionCard(
    selected: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            Modifier.padding(10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TrainingMaxField(
    label: String,
    unitLabel: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
        suffix = { Text(unitLabel, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}
