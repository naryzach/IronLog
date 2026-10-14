package com.naryzach.ironlog.ui.workout

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.equipmentLabel
import com.naryzach.ironlog.domain.SetFill
import com.naryzach.ironlog.domain.Supersets
import com.naryzach.ironlog.data.db.WorkoutExerciseFull
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.ui.components.CenteredProgress
import com.naryzach.ironlog.ui.components.ConfirmDialog
import com.naryzach.ironlog.ui.components.FitText
import com.naryzach.ironlog.ui.components.Fmt
import com.naryzach.ironlog.ui.components.StatTile
import com.naryzach.ironlog.ui.components.TextInputDialog
import com.naryzach.ironlog.ui.components.appViewModel
import com.naryzach.ironlog.ui.components.container
import com.naryzach.ironlog.ui.exercises.ExercisePickerDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import com.naryzach.ironlog.ui.components.AppCard

private class PlateTarget(val entryId: String, val setId: String)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun WorkoutScreen(
    workoutId: String,
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onCreateExercise: () -> Unit,
    onEditEquipment: () -> Unit,
    onFinished: (String) -> Unit,
    onOpenWorkout: (String) -> Unit,
    onRoutineSaved: (String) -> Unit,
) {
    val vm = appViewModel(key = "workout-$workoutId") { WorkoutViewModel(it, workoutId) }
    val w by vm.workout.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val previous by vm.previous.collectAsStateWithLifecycle()
    val bests by vm.bests.collectAsStateWithLifecycle()
    val rest by container().restTimer.state.collectAsStateWithLifecycle()

    val workout = w
    if (workout == null) { CenteredProgress(); return }
    val isActive = workout.workout.finishedAt == null
    // A finished workout opens as a read-only summary; "Edit" switches to the same editable screen used during a workout.
    var editing by rememberSaveable(workoutId) { mutableStateOf(false) }
    val showSummary = !isActive && !editing

    var picker by remember { mutableStateOf(false) }
    var plateTarget by remember { mutableStateOf<PlateTarget?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var savingRoutine by remember { mutableStateOf(false) }
    var editingDate by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val view = LocalView.current
    val keepOn = isActive && settings.keepScreenOn
    DisposableEffect(keepOn) { view.keepScreenOn = keepOn; onDispose { view.keepScreenOn = false } }

    val now by produceState(System.currentTimeMillis(), isActive) {
        while (isActive) { value = System.currentTimeMillis(); delay(1000) }
    }
    val end = workout.workout.finishedAt ?: now
    val elapsed = (end - workout.workout.startedAt).coerceAtLeast(0)
    val doneSets = workout.entries.flatMap { it.sets }.filter { it.completed }
    val volumeKg = doneSets.filter { it.type != SetType.WARMUP }.sumOf { it.weightKg * it.reps }

    fun finishNow(completeAll: Boolean) = vm.finish(completeAll) { result ->
        if (result == null) onBack() else onFinished(result.workout.id)
    }

    /** Deletes a set straight away, with a way to take it back. */
    fun deleteSet(set: SetEntity) {
        vm.deleteSet(set.id)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar("Set deleted", actionLabel = "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) vm.restoreSet(set)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(Modifier.clickableNoRipple { renaming = true }) {
                        Text(workout.workout.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            if (isActive) Fmt.duration(elapsed) else "${Fmt.relativeDay(workout.workout.startedAt)}, ${Fmt.time(workout.workout.startedAt)}",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (isActive) IconButton({ vm.setFocusMode(!settings.focusMode) }) {
                        Icon(
                            Icons.Filled.CenterFocusStrong, if (settings.focusMode) "Switch to the full table" else "Switch to focus mode",
                            tint = if (settings.focusMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (isActive) Button(
                        onClick = { if (vm.incompleteCount() > 0) confirmFinish = true else finishNow(true) },
                        contentPadding = PaddingValues(horizontal = 16.dp),
                    ) { Text("Finish") }
                    if (showSummary) IconButton({ editing = true }) { Icon(Icons.Filled.Edit, "Edit workout") }
                    if (!isActive && editing) Button({ editing = false }, contentPadding = PaddingValues(horizontal = 16.dp)) { Text("Done") }
                    Box {
                        IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; renaming = true })
                            if (!isActive) DropdownMenuItem(text = { Text("Change date & time") }, onClick = { menu = false; editingDate = true })
                            DropdownMenuItem(text = { Text("Save as routine") }, onClick = { menu = false; savingRoutine = true })
                            if (!isActive) DropdownMenuItem(text = { Text("Repeat this workout") }, onClick = { menu = false; vm.repeat(onOpenWorkout) })
                            DropdownMenuItem(
                                text = { Text(if (isActive) "Cancel workout" else "Delete workout", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { menu = false; if (isActive) confirmDiscard = true else confirmDelete = true },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = { if (isActive && !settings.focusMode) RestBar(rest) },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            // focus mode has no "Add exercise" button in its flow, so it gets a small plus in the corner
            if (isActive && settings.focusMode) SmallFloatingActionButton(onClick = { picker = true }) { Icon(Icons.Filled.Add, "Add exercise") }
        },
    ) { padding ->
        if (showSummary) {
            val records by vm.records.collectAsStateWithLifecycle()
            WorkoutSummaryView(
                workout = workout, exercises = exercises, records = records, unit = settings.unit,
                onOpenExercise = onOpenExercise,
                onEdit = { editing = true },
                onRepeat = { vm.repeat(onOpenWorkout) },
                modifier = Modifier.padding(padding),
            )
        } else if (isActive && settings.focusMode) {
            FocusView(
                workout = workout, exercises = exercises, previous = previous, settings = settings, rest = rest,
                onChange = vm::updateSet,
                onDone = { entry, set -> vm.toggleSet(entry, set, exercises[entry.entry.exerciseId]) },
                onAddSet = vm::addSet,
                onPlates = { entryId, setId -> plateTarget = PlateTarget(entryId, setId) },
                onFinish = { if (vm.incompleteCount() > 0) confirmFinish = true else finishNow(true) },
                modifier = Modifier.padding(padding),
            )
        } else LazyColumn(
            Modifier.padding(padding).imePadding(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val stats: @Composable () -> Unit = {
                WorkoutStats(
                    duration = Fmt.durationShort(elapsed), volume = Fmt.volume(volumeKg, settings.unit), sets = doneSets.size, pinned = settings.pinWorkoutStats,
                    onTogglePin = {
                        vm.setPinStats(!settings.pinWorkoutStats)
                        scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            snackbar.showSnackbar(if (settings.pinWorkoutStats) "Stats scroll with the workout" else "Stats pinned to the top", duration = SnackbarDuration.Short)
                        }
                    },
                )
            }
            if (settings.pinWorkoutStats) stickyHeader(key = "stats") { stats() } else item(key = "stats") { stats() }
            val entries = workout.orderedEntries
            val runs = Supersets.runs(entries)
            items(entries, key = { it.entry.id }) { entry ->
                val exercise = exercises[entry.entry.exerciseId]
                val run = runs.firstOrNull { r -> r.any { it.entry.id == entry.entry.id } }
                ExerciseCard(
                    entry = entry, exercise = exercise, previous = previous[entry.entry.id].orEmpty(),
                    settings = settings, best = if (isActive) bests[entry.entry.exerciseId] else null,
                    canMoveUp = entries.first() !== entry, canMoveDown = entries.last() !== entry,
                    supersetPart = run?.let { it.indexOfFirst { e -> e.entry.id == entry.entry.id } + 1 to it.size },
                    canJoinNext = entries.last() !== entry,
                    onOpenExercise = { onOpenExercise(entry.entry.exerciseId) },
                    onRemove = { vm.removeEntry(entry.entry.id) },
                    onMove = { vm.moveEntry(entry.entry.id, it) },
                    onNote = { vm.setEntryNotes(entry.entry.id, it) },
                    onJoinNext = { vm.linkWithNext(entry.entry.id) },
                    onLeaveSuperset = { vm.leaveSuperset(entry.entry.id) },
                    onAddSet = { vm.addSet(entry.entry.id) },
                    onChange = vm::updateSet,
                    onToggle = { vm.toggleSet(entry, it, exercise) },
                    onDelete = ::deleteSet,
                    onPlates = { plateTarget = PlateTarget(entry.entry.id, it) },
                )
            }
            item {
                var notes by remember(workoutId) { mutableStateOf(workout.workout.notes) }
                OutlinedTextField(
                    notes, { notes = it; vm.setNotes(it) }, label = { Text("Workout notes") },
                    modifier = Modifier.fillMaxWidth(), minLines = 2,
                )
            }
            item {
                OutlinedButton(onClick = { picker = true }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, null); Text("Add exercise", Modifier.padding(start = 6.dp))
                }
            }
        }
    }

    // ---- dialogs & sheets --------------------------------------------------------------------
    if (picker) ExercisePickerDialog(onPicked = vm::addExercises, onCreateNew = { picker = false; onCreateExercise() }, onDismiss = { picker = false })

    plateTarget?.let { target ->
        val entry = workout.entries.firstOrNull { it.entry.id == target.entryId }
        val set = entry?.sets?.firstOrNull { it.id == target.setId }
        val ex = entry?.let { exercises[it.entry.exerciseId] }
        if (set != null && ex != null) {
            PlateSheet(
                exercise = ex, weightKg = set.weightKg, settings = settings,
                onWeightKg = { kg -> vm.updateSet(set.copy(weightKg = kg)) },
                onDumbbellPlateLoaded = vm::setDumbbellPlateLoaded,
                onEditEquipment = { plateTarget = null; onEditEquipment() },
                onDismiss = { plateTarget = null },
            )
        }
    }

    if (renaming) TextInputDialog("Workout name", workout.workout.name, "Name", onConfirm = vm::rename, onDismiss = { renaming = false })
    if (savingRoutine) TextInputDialog("Save as routine", workout.workout.name, "Routine name", "Save", onConfirm = { name ->
        vm.saveAsRoutine(name) { id -> if (id != null) onRoutineSaved(id) }
    }, onDismiss = { savingRoutine = false })
    if (confirmFinish) {
        val n = vm.incompleteCount()
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("Finish workout?") },
            text = { Text("$n set${if (n == 1) " isn't" else "s aren't"} ticked off yet.") },
            confirmButton = { TextButton({ confirmFinish = false; finishNow(true) }) { Text("Mark all done") } },
            dismissButton = {
                Row {
                    TextButton({ confirmFinish = false }) { Text("Keep going") }
                    TextButton({ confirmFinish = false; finishNow(false) }) { Text("Discard unfinished", color = MaterialTheme.colorScheme.error) }
                }
            },
        )
    }
    if (confirmDiscard) ConfirmDialog("Cancel this workout?", "Nothing from it will be saved.", "Cancel workout", { vm.discard(onBack) }, { confirmDiscard = false }, destructive = true)
    if (confirmDelete) ConfirmDialog("Delete this workout?", "This removes it from your history and stats.", "Delete", { vm.delete(onBack) }, { confirmDelete = false }, destructive = true)
    if (editingDate) DateTimeDialog(workout.workout.startedAt, onConfirm = vm::setStart, onDismiss = { editingDate = false })
}

@Composable
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, onClick = onClick))

@Composable
private fun ExerciseCard(
    entry: WorkoutExerciseFull,
    exercise: ExerciseEntity?,
    previous: List<SetEntity>,
    settings: AppSettings,
    best: ExerciseBest?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    /** (position, size) when this exercise is part of a superset. */
    supersetPart: Pair<Int, Int>?,
    canJoinNext: Boolean,
    onOpenExercise: () -> Unit,
    onRemove: () -> Unit,
    onMove: (Int) -> Unit,
    onNote: (String) -> Unit,
    onJoinNext: () -> Unit,
    onLeaveSuperset: () -> Unit,
    onAddSet: () -> Unit,
    onChange: (SetEntity) -> Unit,
    onToggle: (SetEntity) -> Unit,
    onDelete: (SetEntity) -> Unit,
    onPlates: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    // The note lives in the card: adding one opens a field that stays put (and is saved as you type).
    var noteOpen by rememberSaveable(entry.entry.id) { mutableStateOf(entry.entry.notes.isNotBlank()) }
    var noteText by remember(entry.entry.id) { mutableStateOf(entry.entry.notes) }
    val noteFocus = remember { FocusRequester() }
    var focusNote by remember { mutableStateOf(false) }
    LaunchedEffect(focusNote) { if (focusNote) { noteFocus.requestFocus(); focusNote = false } }
    val track = exercise?.trackType ?: TrackType.WEIGHT_REPS
    val plates = exercise != null && supportsPlateView(exercise)
    AppCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            if (supersetPart != null) Box(Modifier.width(5.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
            Column(Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickableNoRipple(onOpenExercise)) {
                        if (supersetPart != null) Text(
                            "SUPERSET · ${supersetPart.first} of ${supersetPart.second}",
                            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
                        )
                        Text(exercise?.displayName ?: "Unknown exercise", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        if (exercise != null) Text(exercise.equipmentLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box {
                        IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "Exercise options") }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem(text = { Text("Exercise info") }, onClick = { menu = false; onOpenExercise() })
                            if (!noteOpen) DropdownMenuItem(text = { Text("Add note") }, onClick = { menu = false; noteOpen = true; focusNote = true })
                            else DropdownMenuItem(text = { Text("Remove note") }, onClick = { menu = false; noteText = ""; onNote(""); noteOpen = false })
                            if (canJoinNext) DropdownMenuItem(
                                text = { Text(if (supersetPart == null) "Superset with the exercise below" else "Add the exercise below to this superset") },
                                leadingIcon = { Icon(Icons.Filled.Link, null) }, onClick = { menu = false; onJoinNext() },
                            )
                            if (supersetPart != null) DropdownMenuItem(
                                text = { Text("Remove from superset") }, leadingIcon = { Icon(Icons.Filled.LinkOff, null) },
                                onClick = { menu = false; onLeaveSuperset() },
                            )
                            if (canMoveUp) DropdownMenuItem(text = { Text("Move up") }, leadingIcon = { Icon(Icons.Filled.ExpandLess, null) }, onClick = { menu = false; onMove(-1) })
                            if (canMoveDown) DropdownMenuItem(text = { Text("Move down") }, leadingIcon = { Icon(Icons.Filled.ExpandMore, null) }, onClick = { menu = false; onMove(1) })
                            DropdownMenuItem(
                                text = { Text("Remove exercise", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { menu = false; onRemove() },
                            )
                        }
                    }
                }
                if (noteOpen) OutlinedTextField(
                    noteText, { noteText = it; onNote(it) },
                    modifier = Modifier.fillMaxWidth().focusRequester(noteFocus),
                    placeholder = { Text("Note for this exercise") },
                    textStyle = MaterialTheme.typography.bodyMedium, maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedContainerColor = MaterialTheme.colorScheme.surface),
                )
                SetHeader(track, settings.unit, plates)
                var workIndex = 0
                val ordered = entry.orderedSets
                ordered.forEachIndexed { i, set ->
                    if (set.type != SetType.WARMUP) workIndex++
                    androidx.compose.runtime.key(set.id) {
                        SwipeToDeleteSet(onDelete = { onDelete(set) }) {
                            SetRow(
                                index = workIndex, set = set, previous = previous.getOrNull(i),
                                placeholder = SetFill.placeholder(i, ordered, previous), exercise = exercise, unit = settings.unit,
                                isPr = isPersonalRecord(set, best), canShowPlates = plates,
                                onChange = onChange, onToggle = { onToggle(set) }, onDelete = { onDelete(set) }, onPlates = { onPlates(set.id) },
                            )
                        }
                    }
                }
                TextButton(onClick = onAddSet, Modifier.fillMaxWidth()) { Icon(Icons.Filled.Add, null); Text("Add set", Modifier.padding(start = 4.dp)) }
            }
        }
    }
}

/** Swipe a set to the left to delete it (the right edge is where a back swipe tends to start, so it is left alone). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteSet(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value -> if (value == SwipeToDismissBoxValue.EndToStart) { onDelete(); true } else false },
        positionalThreshold = { total -> total * 0.35f },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.error).padding(end = 16.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) { Icon(Icons.Filled.Delete, "Delete set", tint = MaterialTheme.colorScheme.onError) }
            }
        },
    ) {
        // opaque, so the red only shows in the space the row has slid out of
        Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) { content() }
    }
}

/** Duration, volume and sets. Long press to pin them to the top of the workout or let them scroll away. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WorkoutStats(duration: String, volume: String, sets: Int, pinned: Boolean, onTogglePin: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Box(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(bottom = 4.dp)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
                onClick = {}, onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onTogglePin() },
                onLongClickLabel = if (pinned) "Unpin the stats" else "Pin the stats to the top",
            ),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Duration", duration, Modifier.weight(1f))
            StatTile("Volume", volume, Modifier.weight(1f))
            StatTile("Sets", "$sets", Modifier.weight(1f))
        }
        if (pinned) Icon(
            Icons.Filled.PushPin, "Pinned", Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 5.dp).size(12.dp),
            tint = MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
private fun RestBar(rest: com.naryzach.ironlog.RestState?) {
    if (rest == null) return
    val c = container()
    AppCard(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.inverseSurface),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Timer, null, tint = MaterialTheme.colorScheme.inverseOnSurface)
            // one line whatever the width: shrinks a little instead of wrapping beside the three buttons
            FitText(
                "Rest  " + Fmt.duration(rest.remainingSeconds * 1000L),
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.inverseOnSurface),
                Modifier.weight(1f), minSize = 12.sp,
            )
            TextButton({ c.restTimer.adjust(-15) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("-15s", color = MaterialTheme.colorScheme.inversePrimary, maxLines = 1, softWrap = false) }
            TextButton({ c.restTimer.adjust(15) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("+15s", color = MaterialTheme.colorScheme.inversePrimary, maxLines = 1, softWrap = false) }
            TextButton({ c.restTimer.stop() }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Skip", color = MaterialTheme.colorScheme.inversePrimary, maxLines = 1, softWrap = false) }
        }
    }
}

/** Date then time picker for changing when a past workout happened. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimeDialog(initial: Long, onConfirm: (Long) -> Unit, onDismiss: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val start = Instant.ofEpochMilli(initial).atZone(zone)
    var stage by remember { mutableStateOf(0) }
    val dateState = rememberDatePickerState(initialSelectedDateMillis = start.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    val timeState = rememberTimePickerState(start.hour, start.minute, is24Hour = false)
    if (stage == 0) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = { TextButton({ stage = 1 }, enabled = dateState.selectedDateMillis != null) { Text("Next") } },
            dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
        ) { DatePicker(dateState) }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Start time") },
            text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(timeState) } },
            confirmButton = {
                TextButton({
                    val date = LocalDate.ofEpochDay((dateState.selectedDateMillis ?: initial) / 86_400_000L)
                    val millis = date.atTime(LocalTime.of(timeState.hour, timeState.minute)).atZone(zone).toInstant().toEpochMilli()
                    onConfirm(millis); onDismiss()
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
        )
    }
}
