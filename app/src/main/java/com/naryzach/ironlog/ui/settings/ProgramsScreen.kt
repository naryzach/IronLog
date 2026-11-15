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
import androidx.compose.material.icons.filled.AutoAwesome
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
import com.naryzach.ironlog.domain.PresetProgram
import com.naryzach.ironlog.domain.Programs
import com.naryzach.ironlog.ui.components.Fmt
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
    var dialogTarget by remember { mutableStateOf<PresetProgram?>(null) }
    val dialogWeights = remember { mutableStateMapOf<String, String>() }
    var dialogNotice by remember { mutableStateOf<String?>(null) }

    fun openProgramDialog(program: PresetProgram) {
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
            val prevLabel = settings.activeProgram?.fullLabel ?: "Program"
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
                activeProgram = settings.activeProgram,
                startedAt = settings.programStartedAt,
                startMode = settings.programStartMode,
                onRestart = { settings.activeProgram?.let(::openProgramDialog) },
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

            settings.activeProgram?.let { activeProg ->
                ActiveProgramSettingsSection(
                    program = activeProg,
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

            val groups = PresetProgram.entries.groupBy { it.group }
            for ((groupName, programs) in groups) {
                SectionTitle(groupName, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                programs.forEach { program ->
                    val selected = program.id == settings.activeProgramId
                    ListItem(
                        headlineContent = { Text(program.label, fontWeight = FontWeight.Medium) },
                        supportingContent = { Text(program.summary) },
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

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("How auto-calculation works", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        "• GZCLP: T1 steps 5x3+ → 6x2+ → 10x1+ on misses before resetting to your T1 reset % (5x3+); T2 steps 3x10 → 3x8 → 3x6 before resetting slightly heavier than your best 3x10.\n" +
                            "• Starting Strength / StrongLifts / Greyskull LP: Adds weight on completion; SS & StrongLifts deload 10% after consecutive misses, Greyskull deloads immediately on <5 AMRAP reps and double-jumps at 10+.\n" +
                            "• Texas Method & Madcow 5x5: Computes Monday volume/ramped sets, Wednesday light recovery, and Friday heavy PR sets from prior weeks.\n" +
                            "• 5/3/1 & nSuns: Computes warm-ups, main sets, FSL/BBB/nSuns pyramids, and opposing 5x5/T2 lifts from your Training Maxes.\n" +
                            "• Double Progression: Holds weight while pushing reps from bottom to top of the range, then adds weight once sets hit the top target.",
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
            currentActive = settings.activeProgram,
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
}

@Composable
private fun ActiveProgramCard(
    activeProgram: PresetProgram?,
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
    program: PresetProgram,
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
    program: PresetProgram,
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

    when (program) {
        PresetProgram.STARTING_STRENGTH, PresetProgram.STRONGLIFTS_5X5 -> {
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

        PresetProgram.GZCLP -> {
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

        PresetProgram.TEXAS_METHOD -> {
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

        PresetProgram.DOUBLE_PROGRESSION_UL -> {
            Text("Add weight when", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(selected = doubleProgStrict, onClick = { onDoubleProgStrictChange(true) }, label = { Text("All sets hit max reps") })
                FilterChip(selected = !doubleProgStrict, onClick = { onDoubleProgStrictChange(false) }, label = { Text("First set hits max reps") })
            }
        }

        else -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SwitchProgramDialog(
    target: PresetProgram,
    currentActive: PresetProgram?,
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

                if (target == PresetProgram.GZCLP && mode == ProgramStartMode.EQUIVALENT) {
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
