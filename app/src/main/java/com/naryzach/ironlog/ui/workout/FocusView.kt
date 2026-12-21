package com.naryzach.ironlog.ui.workout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.LocalTextStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.naryzach.ironlog.RestState
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseFull
import com.naryzach.ironlog.data.db.WorkoutFull
import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.equipmentLabel
import com.naryzach.ironlog.domain.SetFill
import com.naryzach.ironlog.domain.StepSizes
import com.naryzach.ironlog.domain.SupersetMarks
import com.naryzach.ironlog.domain.Supersets
import com.naryzach.ironlog.ui.theme.supersetColor
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.ui.components.Fmt
import com.naryzach.ironlog.ui.components.container

/**
 * Focus mode: log one set at a time. Mark a set done and the rest countdown fills the screen; when it ends the
 * next set is waiting. Everything is still the same data as the table view.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusView(
    workout: WorkoutFull,
    exercises: Map<String, ExerciseEntity>,
    previous: Map<String, List<SetEntity>>,
    settings: AppSettings,
    rest: RestState? = null,
    duration: String = "",
    volume: String? = null,
    completedSets: Int? = null,
    heartRateBpm: Int? = null,
    onTogglePinStats: (Boolean) -> Unit = {},
    onChange: (SetEntity) -> Unit,
    onDone: (WorkoutExerciseFull, SetEntity) -> Unit,
    onAddSet: (String) -> Unit,
    onAddWarmup: (String) -> Unit = {},
    onReplace: (String) -> Unit = {},
    onPlates: (entryId: String, setId: String) -> Unit,
    onEditTrainingMax: (String) -> Unit = {},
    onOpenExercise: (String) -> Unit = {},
    onAddExercise: () -> Unit = {},
    onOneRmCalculator: (weightKg: Double, reps: Int) -> Unit = { _, _ -> },
    onFinish: () -> Unit = {},
    /** Gives a timed set a stopwatch. */
    timer: SetTimer? = null,
    modifier: Modifier = Modifier,
) {
    val entries = workout.orderedEntries
    var pinned by rememberSaveable { mutableStateOf<String?>(null) }
    val pinnedEntry = entries.firstOrNull { it.entry.id == pinned && it.sets.any { s -> !s.completed } }
    // a superset alternates: A set 1, B set 1, A set 2, B set 2 ...
    val firstOpen = entries.firstOrNull { e -> e.sets.any { !it.completed } }
    val current = pinnedEntry ?: firstOpen?.let { e -> Supersets.runOf(entries, e.entry.id)?.let { Supersets.next(it) } ?: e }
    val marks = SupersetMarks.ofEntries(entries)
    val currentMark = current?.let { cur -> marks.getOrNull(entries.indexOfFirst { it.entry.id == cur.entry.id }) }
    val unit = settings.unit
    val c = container()
    val timerRest by c.restTimer.state.collectAsStateWithLifecycle()
    val activeRest = rest ?: timerRest

    // ---- rest countdown takes over the screen ------------------------------------------------
    if (activeRest != null) {
        val next = current?.orderedSets?.firstOrNull { !it.completed }
        val nextEx = current?.let { exercises[it.entry.exerciseId] }
        Column(modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("Rest", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { (activeRest.remainingSeconds.toFloat() / activeRest.totalSeconds.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.size(230.dp), strokeWidth = 10.dp, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                Text(
                    Fmt.duration(activeRest.remainingSeconds * 1000L),
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Bold,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                )
            }
            if (next != null && nextEx != null && current != null) {
                Text("Up next", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(nextEx.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(nextEx.equipmentLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val nextIndex = current.orderedSets.indexOf(next)
                val suggestion = SetFill.fill(next, SetFill.placeholder(nextIndex, current.orderedSets, previous[current.entry.id].orEmpty()), nextEx.trackType)
                if (!SetFill.isBlank(suggestion)) Text(describeSet(suggestion, nextEx, unit), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
            }
            Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ c.restTimer.adjust(-15) }) { Text("-15s") }
                OutlinedButton({ c.restTimer.adjust(15) }) { Text("+15s") }
                Button({ c.restTimer.stop() }) { Text("Skip rest") }
            }
        }
        return
    }

    // ---- everything finished ----------------------------------------------------------------
    if (current == null) {
        Column(modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(Icons.Filled.Check, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Text("All sets done", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            Text("Add another set, an exercise, or finish the workout.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                entries.lastOrNull()?.let { last -> OutlinedButton({ onAddSet(last.entry.id) }) { Text("Add set") } }
                OutlinedButton(onAddExercise) { Text("Add exercise") }
            }
            Button(onFinish, modifier = Modifier.padding(top = 12.dp)) { Text("Finish workout") }
        }
        return
    }

    // ---- the current set --------------------------------------------------------------------
    val exercise = exercises[current.entry.exerciseId]
    val ordered = current.orderedSets
    val dbSet = ordered.first { !it.completed }
    // the number moves the moment you tap + or -; saving it follows
    val (set, setLocally) = rememberOptimistic(dbSet, dbSet.id)
    val change: (SetEntity) -> Unit = { s -> setLocally(s); onChange(s) }
    val setIndex = ordered.indexOfFirst { it.id == dbSet.id }
    val setNumber = setIndex + 1
    val prevSets = previous[current.entry.id].orEmpty()
    val prev = SetFill.previousSet(setIndex, ordered, prevSets)
    val track = exercise?.trackType ?: TrackType.WEIGHT_REPS
    // a set you have not touched shows what you did last time (faint) and takes it when you press Done
    val shown = SetFill.fill(set, SetFill.placeholder(setIndex, ordered, prevSets), track)
    val weightSuggested = set.weightKg == 0.0 && shown.weightKg != 0.0
    val repsSuggested = (if (track == TrackType.DURATION) set.durationSec == 0 && shown.durationSec != 0 else set.reps == 0 && shown.reps != 0)
    val canPlates = exercise != null && supportsPlateView(exercise)
    // +/- move by the first step; tapping the small step label under the number cycles to the next (Settings > Workout & logging)
    val weightSteps = settings.weightSteps.ifEmpty { StepSizes.defaultWeight(unit) }
    val secondSteps = settings.secondSteps.ifEmpty { StepSizes.defaultSeconds }
    var weightStepIx by rememberSaveable(current.entry.id) { mutableIntStateOf(0) }
    var secondStepIx by rememberSaveable(current.entry.id) { mutableIntStateOf(0) }
    val step = weightSteps[weightStepIx % weightSteps.size]
    val secondStep = secondSteps[secondStepIx % secondSteps.size]
    var editing by remember { mutableStateOf<String?>(null) }

    val doneSets = entries.flatMap { it.sets }.filter { it.completed }
    val resolvedSetsCount = completedSets ?: doneSets.size
    val resolvedVolume = volume ?: Fmt.volume(
        doneSets.filter { it.type != SetType.WARMUP }.sumOf { it.weightKg * it.reps },
        unit,
    )
    val resolvedDuration = duration.ifBlank {
        Fmt.durationShort((System.currentTimeMillis() - workout.workout.startedAt).coerceAtLeast(0))
    }
    val pinnedStats = settings.pinFocusStats

    Column(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(entries) { i, e ->
                        val done = e.sets.all { it.completed }
                        FilterChip(
                            selected = e.entry.id == current.entry.id,
                            onClick = { pinned = e.entry.id },
                            enabled = !done,
                            label = {
                                val ex = exercises[e.entry.exerciseId]
                                val name = ex?.displayName ?: "Exercise"
                                // two exercises with the same name (Bent Over Row, dumbbell and smith machine) need their equipment to be told apart
                                val twin = entries.count { exercises[it.entry.exerciseId]?.displayName == name } > 1
                                Text(if (twin && ex != null) "$name · ${ex.equipmentLabel}" else name, maxLines = 1)
                            },
                            leadingIcon = marks.getOrNull(i)?.let { m -> { Icon(Icons.Filled.Link, null, Modifier.size(16.dp), tint = supersetColor(m.slot)) } },
                        )
                    }
                }
                Surface(
                    onClick = { onOneRmCalculator(shown.weightKg, shown.reps) },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Calculate,
                            contentDescription = "1RM calculator",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Surface(
                    onClick = { onTogglePinStats(!pinnedStats) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (pinnedStats) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    border = if (!pinnedStats) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = if (pinnedStats) "Unpin workout totals bar" else "Pin workout totals bar",
                            tint = if (pinnedStats) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            if (pinnedStats) {
                WorkoutStats(
                    duration = resolvedDuration,
                    volume = resolvedVolume,
                    sets = resolvedSetsCount,
                    heartRateBpm = heartRateBpm,
                    pinned = true,
                    onTogglePin = { onTogglePinStats(false) },
                    showPinBadge = false,
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            if (currentMark != null) Text(
                "SUPERSET · ${currentMark.position} of ${currentMark.size}",
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = supersetColor(currentMark.slot),
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { exercise?.let { onOpenExercise(it.id) } }
                    .padding(horizontal = 12.dp, vertical = 2.dp),
            ) {
                Text(exercise?.displayName ?: "Exercise", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary)
                if (exercise != null) Text(exercise.equipmentLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                current.entry.trainingMaxKg?.let { tmKg ->
                    val tmText = if (tmKg > 0.0) "TM: ${formatWeight(settings.unit.fromKg(tmKg))} ${settings.unit.label}" else "Set Training Max"
                    Surface(
                        onClick = { onEditTrainingMax(current.entry.id) },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Filled.Tune, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text(tmText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    }
                }

            }

            if (current.entry.notes.isNotBlank()) Text(
                current.entry.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, modifier = Modifier.padding(vertical = 2.dp),
            )
            val baseTypeLabel = when (set.type) {
                SetType.WARMUP -> {
                    val wIdx = ordered.take(setIndex + 1).count { it.type == SetType.WARMUP }
                    val wTotal = ordered.count { it.type == SetType.WARMUP }
                    "Warm-up set ($wIdx of $wTotal)"
                }
                SetType.DROP -> "Drop set"
                SetType.FAILURE -> "To failure"
                SetType.NORMAL -> {
                    val workIdx = ordered.take(setIndex + 1).count { it.type != SetType.WARMUP }
                    val totalWork = ordered.count { it.type != SetType.WARMUP }
                    "Set $workIdx of $totalWork"
                }
            }
            val setTypeLabel = when {
                set.isTrainingWeight -> "Training Weight · $baseTypeLabel"
                set.trainingWeightPercent != null -> "$baseTypeLabel · ${formatWeight(set.trainingWeightPercent)}% TW"
                else -> baseTypeLabel
            }
            Text(
                setTypeLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = when (set.type) {
                    SetType.WARMUP -> MaterialTheme.colorScheme.tertiary
                    SetType.DROP -> MaterialTheme.colorScheme.secondary
                    SetType.FAILURE -> MaterialTheme.colorScheme.error
                    SetType.NORMAL -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontWeight = if (set.type != SetType.NORMAL) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center,
            )
            if (prev != null) TextButton({ change(SetFill.take(set, prev, track)) }) {
                Text("Last time ${describeSet(prev, exercise, unit)} · tap to use")
            }
        }

        if (track != TrackType.DURATION) {
            BigStepper(
                value = if (shown.weightKg == 0.0 && track == TrackType.BODYWEIGHT_REPS) "BW" else formatWeight(unit.fromKg(shown.weightKg)),
                suggested = weightSuggested,
                unitLabel = if (track == TrackType.BODYWEIGHT_REPS) "+ ${unit.label}" else unit.label,
                onMinus = { change(set.copy(weightKg = unit.toKg(nudged(unit.fromKg(shown.weightKg), -step)))) },
                onPlus = { change(set.copy(weightKg = unit.toKg(nudged(unit.fromKg(shown.weightKg), step)))) },
                // the number is for typing an exact weight; the scale button next to it shows how to load it
                onValueClick = { editing = "weight" },
                stepLabel = "±${StepSizes.label(step)}",
                onStepClick = { weightStepIx = StepSizes.next(weightStepIx, weightSteps.size) },
                trailing = if (canPlates) ({
                    FilledTonalIconButton({ onPlates(current.entry.id, set.id) }) { Icon(Icons.Filled.Scale, "Show how to load this weight") }
                }) else null,
            )
        }
        // a timed set can be timed: "Time it" counts up in place of the number, and Done keeps what it counted
        val timerHere = track == TrackType.DURATION && timer?.state?.setId == set.id
        val timerSeconds = rememberStopwatchSeconds(if (timerHere) timer?.state else null)
        val timerTarget = if (timerHere) timer?.state?.targetSec ?: 0 else 0
        BigStepper(
            value = when {
                timerHere -> "$timerSeconds"
                track == TrackType.DURATION -> "${shown.durationSec}"
                else -> "${shown.reps}"
            },
            suggested = repsSuggested && !timerHere,
            unitLabel = when {
                timerHere && timerTarget > 0 -> "seconds · aim $timerTarget"
                track == TrackType.DURATION -> "seconds"
                else -> "reps"
            },
            enabled = !timerHere,
            onMinus = { change(if (track == TrackType.DURATION) set.copy(durationSec = (shown.durationSec - secondStep).coerceAtLeast(0)) else set.copy(reps = (shown.reps - 1).coerceAtLeast(0))) },
            onPlus = { change(if (track == TrackType.DURATION) set.copy(durationSec = shown.durationSec + secondStep) else set.copy(reps = shown.reps + 1)) },
            onValueClick = { if (!timerHere) editing = "reps" },
            // reps go by one already; seconds can go by five or by one
            stepLabel = if (track == TrackType.DURATION && !timerHere) "±${secondStep}s" else null,
            onStepClick = { secondStepIx = StepSizes.next(secondStepIx, secondSteps.size) },
            trailing = if (track == TrackType.DURATION && timer != null) ({
                TextButton(
                    onClick = { if (timerHere) timer.onStop() else timer.onStart(set.id, shown.durationSec) },
                    modifier = Modifier.height(32.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Icon(if (timerHere) Icons.Filled.Stop else Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                    Text(if (timerHere) "Stop" else "Time it", Modifier.padding(start = 4.dp))
                }
            }) else null,
        )

        Button(
            onClick = {
                // a superset moves on to its next exercise by itself, so a chip you tapped earlier should not hold it back
                if (currentMark != null) pinned = null
                onDone(current, set)
            },
            modifier = Modifier.fillMaxWidth().height(64.dp),
        ) { Icon(Icons.Filled.Check, null, Modifier.size(26.dp)); Text("Done", Modifier.padding(start = 8.dp), fontSize = 20.sp, fontWeight = FontWeight.SemiBold) }

        val finishedSets = ordered.filter { it.completed }
        if (finishedSets.isNotEmpty()) Text(
            "Done: " + finishedSets.joinToString("   ") { describeSet(it, exercise, unit) },
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // four short text buttons, each on one line; if a phone or a big font size can't fit them all in a row, a
        // whole button moves down to a second row instead of running off the screen
        val tight = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton({ onAddWarmup(current.entry.id) }, contentPadding = tight) { Text("+ Warm-up", maxLines = 1, softWrap = false) }
            TextButton({ onAddSet(current.entry.id) }, contentPadding = tight) { Text("+ Set", maxLines = 1, softWrap = false) }
            TextButton({ onReplace(current.entry.id) }, contentPadding = tight) { Text("Replace", maxLines = 1, softWrap = false) }
            TextButton(onAddExercise, contentPadding = tight) { Text("+ Exercise", maxLines = 1, softWrap = false) }
        }
        Spacer(Modifier.height(80.dp))
        }
    }

    editing?.let { which ->
        NumberDialog(
            title = if (which == "weight") "Weight (${unit.label})" else if (track == TrackType.DURATION) "Seconds" else "Reps",
            initial = if (which == "weight") formatWeight(unit.fromKg(shown.weightKg)) else if (track == TrackType.DURATION) "${shown.durationSec}" else "${shown.reps}",
            decimal = which == "weight",
            onDismiss = { editing = null },
            onConfirm = { v ->
                change(
                    when {
                        which == "weight" -> set.copy(weightKg = unit.toKg(v.coerceAtLeast(0.0)))
                        track == TrackType.DURATION -> set.copy(durationSec = v.toInt().coerceAtLeast(0))
                        else -> set.copy(reps = v.toInt().coerceAtLeast(0))
                    },
                )
            },
        )
    }
}

private fun describeSet(s: SetEntity, ex: ExerciseEntity?, unit: WeightUnit): String {
    val prefix = when (s.type) {
        SetType.WARMUP -> "W: "
        SetType.DROP -> "D: "
        SetType.FAILURE -> "F: "
        SetType.NORMAL -> ""
    }
    val body = when {
        ex?.trackType == TrackType.DURATION -> "${s.durationSec}s"
        ex?.trackType == TrackType.BODYWEIGHT_REPS && s.weightKg == 0.0 -> "BW × ${s.reps}"
        else -> "${formatWeight(unit.fromKg(s.weightKg))} ${unit.label} × ${s.reps}"
    }
    return "$prefix$body"
}

@Composable
private fun BigStepper(
    value: String,
    suggested: Boolean,
    unitLabel: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onValueClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    /** False greys out the minus and plus (the number is being counted by the stopwatch). */
    enabled: Boolean = true,
    /** What one tap on + or - changes by ("±5"); tapping it moves to a finer step. Null shows nothing. */
    stepLabel: String? = null,
    onStepClick: () -> Unit = {},
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        FilledTonalIconButton(onMinus, Modifier.size(60.dp), enabled = enabled) { Icon(Icons.Filled.Remove, "Less", Modifier.size(28.dp)) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            // tapping the number types an exact one
            Text(
                value, fontSize = 52.sp, fontWeight = FontWeight.Bold, lineHeight = 56.sp,
                color = if (suggested) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f) else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Type an exact number", onClick = onValueClick).padding(horizontal = 12.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(unitLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (stepLabel != null) {
                    Spacer(Modifier.size(8.dp))
                    Text(
                        stepLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                            .clickable(onClickLabel = "Change the step size", onClick = onStepClick)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                trailing?.let { Spacer(Modifier.size(8.dp)); it() }
            }
        }
        FilledTonalIconButton(onPlus, Modifier.size(60.dp), enabled = enabled) { Icon(Icons.Filled.Add, "More", Modifier.size(28.dp)) }
    }
}

/** `value` plus `delta` (display units), to two decimals, never below zero. */
private fun nudged(value: Double, delta: Double): Double = (Math.round((value + delta) * 100) / 100.0).coerceAtLeast(0.0)

/** Type an exact number: the keyboard is up with the current number selected, so typing replaces it. */
@Composable
private fun NumberDialog(title: String, initial: String, decimal: Boolean, onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    var field by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val parsed = field.text.replace(',', '.').toDoubleOrNull()
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LaunchedEffect(Unit) { focus.requestFocus() }
            OutlinedTextField(
                field, { field = it.copy(text = it.text.filter { ch -> ch.isDigit() || (decimal && (ch == '.' || ch == ',')) }) },
                singleLine = true, isError = parsed == null,
                modifier = Modifier.focusRequester(focus),
                keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { parsed?.let { onConfirm(it); onDismiss() } }),
            )
        },
        confirmButton = { TextButton({ parsed?.let { onConfirm(it); onDismiss() } }, enabled = parsed != null) { Text("Set") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
