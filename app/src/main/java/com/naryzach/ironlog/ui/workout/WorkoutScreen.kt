package com.naryzach.ironlog.ui.workout

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SpeakerNotesOff
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutFull
import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.equipmentLabel
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.domain.SetFill
import com.naryzach.ironlog.domain.SupersetMark
import com.naryzach.ironlog.domain.SupersetMarks
import com.naryzach.ironlog.domain.Supersets
import com.naryzach.ironlog.ui.theme.supersetColor
import com.naryzach.ironlog.ui.theme.supersetTint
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import com.naryzach.ironlog.ui.components.AppCard

private class PlateTarget(val entryId: String, val setId: String)

/** The loading diagram for the set in [target], when there is one. */
@Composable
private fun PlateSheetHost(
    target: MutableState<PlateTarget?>,
    workout: WorkoutFull,
    exercises: Map<String, ExerciseEntity>,
    settings: AppSettings,
    onWeightKg: (SetEntity, Double) -> Unit,
    onDumbbellPlateLoaded: (Boolean) -> Unit,
    onEditEquipment: () -> Unit,
) {
    val t = target.value ?: return // read here, not in WorkoutScreen, so opening it doesn't redraw the table
    val entry = workout.entries.firstOrNull { it.entry.id == t.entryId }
    val set = entry?.sets?.firstOrNull { it.id == t.setId }
    val ex = entry?.let { exercises[it.entry.exerciseId] }
    if (set != null && ex != null) {
        PlateSheet(
            exercise = ex, weightKg = set.weightKg, settings = settings,
            onWeightKg = { kg -> onWeightKg(set, kg) },
            onDumbbellPlateLoaded = onDumbbellPlateLoaded,
            onEditEquipment = { target.value = null; onEditEquipment() },
            onDismiss = { target.value = null },
        )
    }
}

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
    val stopwatch by vm.stopwatch.collectAsStateWithLifecycle()

    val workout = w
    if (workout == null) { CenteredProgress(); return }
    val isActive = workout.workout.finishedAt == null
    // timed sets get a stopwatch while the workout is in progress
    val timer = remember(isActive, stopwatch) {
        if (isActive) SetTimer(stopwatch, onStart = { setId, target -> vm.startTimer(setId, target) }, onStop = { vm.stopTimer() }) else null
    }
    // A finished workout opens as a read-only summary; "Edit" switches to the same editable screen used during a workout.
    var editing by rememberSaveable(workoutId) { mutableStateOf(false) }
    val showSummary = !isActive && !editing

    var picker by remember { mutableStateOf(false) }
    var showOneRmSheet by remember { mutableStateOf(false) }
    var oneRmSheetSeed by remember { mutableStateOf<Pair<Double, Int>?>(null) }
    var replacingEntryId by remember { mutableStateOf<String?>(null) }
    // held as the State itself and only read inside PlateSheetHost: reading it here would redraw the whole table of
    // sets every time the loading diagram opens, which is what made it lag
    val plateTargetState = remember { mutableStateOf<PlateTarget?>(null) }
    var plateTarget by plateTargetState
    var editingTmEntryId by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    var confirmFinishDone by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var savingRoutine by remember { mutableStateOf(false) }
    var editingDate by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    val lazyListState = rememberLazyListState()
    var viewportTopInRoot by remember { mutableFloatStateOf(0f) }
    var viewportBottomInRoot by remember { mutableFloatStateOf(0f) }
    var columnTopInRoot by remember { mutableFloatStateOf(0f) }

    // Long-press title drag-to-reorder state (collapses cards to title-only while dragging)
    var draggingEntryId by remember { mutableStateOf<String?>(null) }
    var dragOrderIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var currentFingerRootY by remember { mutableFloatStateOf(0f) }
    val collapsedHeights = remember { mutableStateMapOf<String, Int>() }
    val spacingPx = with(density) { 12.dp.toPx() }
    val defaultCollapsedHeightPx = with(density) { 64.dp.toPx() }
    val scrollEdgeThresholdPx = with(density) { 90.dp.toPx() }
    val maxScrollStepPx = with(density) { 14.dp.toPx() }

    fun slotTop(index: Int, ids: List<String>): Float {
        var top = columnTopInRoot
        for (i in 0 until index) {
            val h = collapsedHeights[ids[i]]?.toFloat() ?: defaultCollapsedHeightPx
            top += h + spacingPx
        }
        return top
    }

    fun slotCenter(index: Int, ids: List<String>): Float {
        val top = slotTop(index, ids)
        val curH = collapsedHeights[ids.getOrNull(index)]?.toFloat() ?: defaultCollapsedHeightPx
        return top + curH / 2f
    }

    fun checkAndSwap() {
        val activeId = draggingEntryId ?: return
        val currentIds = dragOrderIds.toMutableList()
        var curIdx = currentIds.indexOf(activeId)
        if (curIdx < 0) return

        val fingerY = currentFingerRootY
        var swapped = false

        while (curIdx > 0 && fingerY < slotCenter(curIdx - 1, currentIds)) {
            val tmp = currentIds[curIdx - 1]
            currentIds[curIdx - 1] = currentIds[curIdx]
            currentIds[curIdx] = tmp
            curIdx--
            swapped = true
        }
        while (curIdx >= 0 && curIdx < currentIds.lastIndex && fingerY > slotCenter(curIdx + 1, currentIds)) {
            val tmp = currentIds[curIdx + 1]
            currentIds[curIdx + 1] = currentIds[curIdx]
            currentIds[curIdx] = tmp
            curIdx++
            swapped = true
        }
        if (swapped) {
            dragOrderIds = currentIds
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LaunchedEffect(draggingEntryId) {
        if (draggingEntryId == null) return@LaunchedEffect
        while (isActive && draggingEntryId != null) {
            val fingerY = currentFingerRootY
            var scrollDelta = 0f
            if (viewportBottomInRoot > viewportTopInRoot && fingerY > 0f) {
                val topThreshold = viewportTopInRoot + scrollEdgeThresholdPx
                val bottomThreshold = viewportBottomInRoot - scrollEdgeThresholdPx
                if (fingerY < topThreshold) {
                    val ratio = ((topThreshold - fingerY) / scrollEdgeThresholdPx).coerceIn(0.15f, 1.8f)
                    scrollDelta = -maxScrollStepPx * ratio
                } else if (fingerY > bottomThreshold) {
                    val ratio = ((fingerY - bottomThreshold) / scrollEdgeThresholdPx).coerceIn(0.15f, 1.8f)
                    scrollDelta = maxScrollStepPx * ratio
                }
            }
            if (scrollDelta != 0f) {
                val consumed = lazyListState.scrollBy(scrollDelta)
                if (consumed != 0f) {
                    columnTopInRoot -= consumed
                    checkAndSwap()
                }
            }
            delay(16)
        }
    }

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

    val nextSetInfo = remember(workout, exercises, previous) {
        val orderedEntries = workout.orderedEntries
        val firstOpen = orderedEntries.firstOrNull { e -> e.sets.any { !it.completed } }
        val nextEntry = firstOpen?.let { e -> Supersets.runOf(orderedEntries, e.entry.id)?.let { Supersets.next(it) } ?: e }
        val openSet = nextEntry?.let { entry ->
            val ordered = entry.orderedSets
            val nextSet = ordered.firstOrNull { !it.completed } ?: return@let null
            val idx = ordered.indexOf(nextSet)
            val track = exercises[entry.entry.exerciseId]?.trackType ?: TrackType.WEIGHT_REPS
            val filled = SetFill.fill(nextSet, SetFill.placeholder(idx, ordered, previous[entry.entry.id].orEmpty()), track)
            Triple(nextSet.id as Any?, filled.weightKg, filled.reps)
        }
        if (openSet != null) {
            openSet
        } else {
            val lastDone = orderedEntries.asReversed()
                .flatMap { it.orderedSets.asReversed() }
                .firstOrNull { it.completed && it.weightKg > 0.0 && it.reps > 0 }
            Triple(lastDone?.id as Any?, lastDone?.weightKg ?: 0.0, lastDone?.reps ?: 5)
        }
    }

    val hr by container().wearSync.latestHeartRate.collectAsStateWithLifecycle()
    val hrReceivedAt by container().wearSync.latestHeartRateReceivedAt.collectAsStateWithLifecycle()
    val liveBpm = if (isActive && hr != null && (now - hrReceivedAt) in 0L..30_000L) hr?.bpm else null

    fun finishNow(completeAll: Boolean) = vm.finish(completeAll) { result ->
        if (result == null) onBack() else onFinished(result.workout.id)
    }

    fun requestFinish() {
        if (vm.incompleteCount() > 0) confirmFinish = true
        else if (settings.confirmFinishWorkout) confirmFinishDone = true
        else finishNow(true)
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
                        val reordering = draggingEntryId != null
                        Text(
                            when {
                                // the hint lives here (not in the list) so the pinned stats can never cover it
                                reordering -> "Drag to reorder · release"
                                isActive -> Fmt.duration(elapsed)
                                else -> "${Fmt.relativeDay(workout.workout.startedAt)}, ${Fmt.time(workout.workout.startedAt)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (reordering) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (reordering) FontWeight.SemiBold else null,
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
                        onClick = { requestFinish() },
                        contentPadding = PaddingValues(horizontal = 16.dp),
                    ) { Text("Finish") }
                    if (showSummary) IconButton({ editing = true }) { Icon(Icons.Filled.Edit, "Edit workout") }
                    if (!isActive && editing) Button({ editing = false }, contentPadding = PaddingValues(horizontal = 16.dp)) { Text("Done") }
                    Box {
                        IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Rename") },
                                leadingIcon = { Icon(Icons.Filled.Edit, null) },
                                onClick = { menu = false; renaming = true },
                            )
                            if (!isActive) DropdownMenuItem(
                                text = { Text("Change date & time") },
                                leadingIcon = { Icon(Icons.Filled.Schedule, null) },
                                onClick = { menu = false; editingDate = true },
                            )
                            DropdownMenuItem(
                                text = { Text("1RM calculator") },
                                leadingIcon = { Icon(Icons.Filled.Calculate, null) },
                                onClick = { menu = false; oneRmSheetSeed = null; showOneRmSheet = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Save as routine") },
                                leadingIcon = { Icon(Icons.Filled.BookmarkAdd, null) },
                                onClick = { menu = false; savingRoutine = true },
                            )
                            if (!isActive) DropdownMenuItem(
                                text = { Text("Repeat this workout") },
                                leadingIcon = { Icon(Icons.Filled.Repeat, null) },
                                onClick = { menu = false; vm.repeat(onOpenWorkout) },
                            )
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
        bottomBar = { if (isActive && !settings.focusMode) RestBar() },
        snackbarHost = { SnackbarHost(snackbar) },
        // no floating "Add exercise" in focus mode: it has its own button in the row under "Done", and a floating
        // one sat on top of the weight "+" in landscape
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
                workout = workout, exercises = exercises, previous = previous, settings = settings,
                duration = Fmt.durationShort(elapsed),
                volume = Fmt.volume(volumeKg, settings.unit),
                completedSets = doneSets.size,
                heartRateBpm = liveBpm,
                onTogglePinStats = { pin -> vm.setPinFocusStats(pin) },
                onChange = vm::updateSet,
                onDone = { entry, set -> vm.toggleSet(entry, set, exercises[entry.entry.exerciseId]) },
                onAddSet = vm::addSet,
                onAddWarmup = vm::addWarmup,
                onReplace = { entryId -> replacingEntryId = entryId },
                onPlates = { entryId, setId -> plateTarget = PlateTarget(entryId, setId) },
                onEditTrainingMax = { entryId -> editingTmEntryId = entryId },
                onOpenExercise = onOpenExercise,
                onAddExercise = { picker = true },
                onOneRmCalculator = { w, r -> oneRmSheetSeed = w to r; showOneRmSheet = true },
                onFinish = ::requestFinish,
                timer = timer,
                modifier = Modifier.padding(padding),
            )
        } else LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .padding(padding)
                .imePadding()
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInRoot()
                    viewportTopInRoot = pos.y
                    viewportBottomInRoot = pos.y + coords.size.height
                },
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val stats: @Composable () -> Unit = {
                WorkoutStats(
                    duration = Fmt.durationShort(elapsed), volume = Fmt.volume(volumeKg, settings.unit), sets = doneSets.size,
                    heartRateBpm = liveBpm, pinned = settings.pinWorkoutStats,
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
            val rawEntries = workout.orderedEntries
            val entries = if (draggingEntryId != null && dragOrderIds.isNotEmpty()) {
                val byId = rawEntries.associateBy { it.entry.id }
                dragOrderIds.mapNotNull { byId[it] }
            } else {
                rawEntries
            }
            val marks = SupersetMarks.ofEntries(entries)
            item(key = "entries-column") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            columnTopInRoot = coords.positionInRoot().y
                        },
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    entries.forEachIndexed { index, entry ->
                        key(entry.entry.id) {
                            val exercise = exercises[entry.entry.exerciseId]
                            val isReordering = draggingEntryId != null
                            val isBeingDragged = draggingEntryId == entry.entry.id
                            val dragTranslationY = if (isBeingDragged && dragOrderIds.isNotEmpty()) {
                                val curIdx = dragOrderIds.indexOf(entry.entry.id).coerceAtLeast(0)
                                val curH = collapsedHeights[entry.entry.id]?.toFloat() ?: defaultCollapsedHeightPx
                                (currentFingerRootY - curH / 2f) - slotTop(curIdx, dragOrderIds)
                            } else 0f

                            ExerciseCard(
                                index = index,
                                entry = entry, exercise = exercise, previous = previous[entry.entry.id].orEmpty(),
                                settings = settings, best = if (isActive) bests[entry.entry.exerciseId] else null,
                                canMoveUp = entries.first() !== entry, canMoveDown = entries.last() !== entry,
                                supersetPart = marks.getOrNull(index),
                                canJoinNext = entries.last() !== entry,
                                isReordering = isReordering,
                                isBeingDragged = isBeingDragged,
                                dragTranslationY = dragTranslationY,
                                onMeasuredCollapsedHeight = { h -> collapsedHeights[entry.entry.id] = h },
                                onStartDrag = { fingerRootY ->
                                    if (rawEntries.size > 1) {
                                        val ids = rawEntries.map { it.entry.id }
                                        if (ids.contains(entry.entry.id)) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            currentFingerRootY = fingerRootY
                                            dragOrderIds = ids
                                            draggingEntryId = entry.entry.id
                                            checkAndSwap()
                                        }
                                    }
                                },
                                onDragFingerRootY = { fingerRootY ->
                                    if (draggingEntryId == entry.entry.id) {
                                        currentFingerRootY = fingerRootY
                                        checkAndSwap()
                                    }
                                },
                                onEndDrag = { commit ->
                                    val finalIds = dragOrderIds
                                    val currentRawIds = rawEntries.map { it.entry.id }
                                    draggingEntryId = null
                                    currentFingerRootY = 0f
                                    if (commit && finalIds.isNotEmpty() && finalIds != currentRawIds) {
                                        vm.reorderEntries(finalIds)
                                    }
                                },
                                onOpenExercise = { onOpenExercise(entry.entry.exerciseId) },
                                onReplace = { replacingEntryId = entry.entry.id },
                                onRemove = { vm.removeEntry(entry.entry.id) },
                                onMove = { vm.moveEntry(entry.entry.id, it) },
                                onNote = { vm.setEntryNotes(entry.entry.id, it) },
                                onJoinNext = { vm.linkWithNext(entry.entry.id) },
                                onLeaveSuperset = { vm.leaveSuperset(entry.entry.id) },
                                onAddWarmup = { vm.addWarmup(entry.entry.id) },
                                onAddSet = { vm.addSet(entry.entry.id) },
                                onChange = vm::updateSet,
                                onToggle = { vm.toggleSet(entry, it, exercise) },
                                onDelete = ::deleteSet,
                                onPlates = { plateTarget = PlateTarget(entry.entry.id, it) },
                                onEditTrainingMax = { editingTmEntryId = entry.entry.id },
                                timer = timer,
                            )
                        }
                    }
                }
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
            item {
                OneRmCalculatorCard(
                    unit = settings.unit,
                    defaultFormula = settings.oneRmFormula,
                    initialWeight = nextSetInfo.second,
                    initialReps = nextSetInfo.third,
                    seedKey = nextSetInfo.first,
                    forceCollapsed = draggingEntryId != null,
                )
            }
        }
    }

    // ---- dialogs & sheets --------------------------------------------------------------------
    val inWorkout = workout.entries.map { it.entry.exerciseId }.toSet()
    if (picker) ExercisePickerDialog(
        onPicked = vm::addExercises, onCreateNew = { picker = false; onCreateExercise() }, onDismiss = { picker = false },
        alreadyAdded = inWorkout,
    )
    if (replacingEntryId != null) {
        ExercisePickerDialog(
            title = "Replace exercise",
            singleSelect = true,
            allowSuperset = false,
            alreadyAdded = inWorkout,
            onPicked = { ids, _ ->
                val newId = ids.firstOrNull()
                val targetId = replacingEntryId
                if (newId != null && targetId != null) vm.replaceExercise(targetId, newId)
                replacingEntryId = null
            },
            onCreateNew = { replacingEntryId = null; onCreateExercise() },
            onDismiss = { replacingEntryId = null },
        )
    }

    if (showOneRmSheet) {
        val seedWeight = oneRmSheetSeed?.first ?: nextSetInfo.second
        val seedReps = oneRmSheetSeed?.second ?: nextSetInfo.third
        OneRmCalculatorSheet(
            unit = settings.unit,
            defaultFormula = settings.oneRmFormula,
            initialWeight = seedWeight,
            initialReps = seedReps,
            onDismiss = { showOneRmSheet = false; oneRmSheetSeed = null },
        )
    }

    PlateSheetHost(
        target = plateTargetState, workout = workout, exercises = exercises, settings = settings,
        onWeightKg = { set, kg -> vm.updateSet(set.copy(weightKg = kg)) },
        onDumbbellPlateLoaded = vm::setDumbbellPlateLoaded,
        onEditEquipment = onEditEquipment,
    )

    editingTmEntryId?.let { entryId ->
        val entry = workout.entries.firstOrNull { it.entry.id == entryId }
        val currentTmKg = entry?.entry?.trainingMaxKg
        val ex = entry?.let { exercises[it.entry.exerciseId] }
        if (entry != null && currentTmKg != null && ex != null) {
            TrainingMaxWorkoutDialog(
                exerciseName = ex.displayName,
                currentTmKg = currentTmKg,
                defaultTmKg = entry.entry.defaultTrainingMaxKg,
                unit = settings.unit,
                onConfirm = { newKg, saveAsDefault ->
                    vm.setTrainingMax(entry.entry.id, ex.id, newKg, saveAsDefault)
                },
                onDismiss = { editingTmEntryId = null },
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
    if (confirmFinishDone) {
        AlertDialog(
            onDismissRequest = { confirmFinishDone = false },
            title = { Text("Finish workout?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("All sets completed. Ready to save and finish this workout?")
                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Duration: ${Fmt.durationShort(elapsed)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Volume: ${Fmt.volume(volumeKg, settings.unit)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Sets: ${doneSets.size}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton = { Button({ confirmFinishDone = false; finishNow(true) }) { Text("Finish") } },
            dismissButton = { TextButton({ confirmFinishDone = false }) { Text("Keep going") } },
        )
    }
    if (confirmDelete) ConfirmDialog("Delete this workout?", "This removes it from your history and stats.", "Delete", { vm.delete(onBack) }, { confirmDelete = false }, destructive = true)
    if (editingDate) DateTimeDialog(workout.workout.startedAt, onConfirm = vm::setStart, onDismiss = { editingDate = false })
}

@Composable
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, onClick = onClick))

@Composable
private fun ExerciseCard(
    index: Int,
    entry: WorkoutExerciseFull,
    exercise: ExerciseEntity?,
    previous: List<SetEntity>,
    settings: AppSettings,
    best: ExerciseBest?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    /** Where this exercise sits in its superset (and which color it is drawn in), or null when it is not in one. */
    supersetPart: SupersetMark?,
    canJoinNext: Boolean,
    isReordering: Boolean,
    isBeingDragged: Boolean,
    dragTranslationY: Float,
    onMeasuredCollapsedHeight: (Int) -> Unit,
    onStartDrag: (Float) -> Unit,
    onDragFingerRootY: (Float) -> Unit,
    onEndDrag: (Boolean) -> Unit,
    onOpenExercise: () -> Unit,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
    onMove: (Int) -> Unit,
    onNote: (String) -> Unit,
    onJoinNext: () -> Unit,
    onLeaveSuperset: () -> Unit,
    onAddWarmup: () -> Unit,
    onAddSet: () -> Unit,
    onChange: (SetEntity) -> Unit,
    onToggle: (SetEntity) -> Unit,
    onDelete: (SetEntity) -> Unit,
    onPlates: (String) -> Unit,
    onEditTrainingMax: () -> Unit = {},
    timer: SetTimer? = null,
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

    var titleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentOnStartDrag by rememberUpdatedState(onStartDrag)
    val currentOnDragFingerRootY by rememberUpdatedState(onDragFingerRootY)
    val currentOnEndDrag by rememberUpdatedState(onEndDrag)

    val supersetAccent = supersetPart?.let { supersetColor(it.slot) }
    val cardColor = MaterialTheme.colorScheme.surfaceContainerLow.let { if (supersetAccent != null) supersetTint(it, supersetAccent) else it }
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isBeingDragged) 1f else 0f)
            .graphicsLayer {
                translationY = if (isBeingDragged) dragTranslationY else 0f
                shadowElevation = if (isBeingDragged) 18f else 0f
                scaleX = if (isBeingDragged) 1.02f else 1f
                scaleY = if (isBeingDragged) 1.02f else 1f
            }
            .then(if (isBeingDragged) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp)) else Modifier)
            .onGloballyPositioned { coords ->
                if (isReordering) onMeasuredCollapsedHeight(coords.size.height)
            },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isBeingDragged) MaterialTheme.colorScheme.surfaceContainerHighest else cardColor,
        ),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            if (supersetAccent != null) Box(Modifier.width(5.dp).fillMaxHeight().background(supersetAccent))
            Column(Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier
                            .weight(1f)
                            .onGloballyPositioned { titleCoords = it }
                            .clickableNoRipple(onOpenExercise)
                            .pointerInput(entry.entry.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { offset ->
                                        val rootY = titleCoords?.localToRoot(offset)?.y ?: 0f
                                        currentOnStartDrag(rootY)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val rootY = titleCoords?.localToRoot(change.position)?.y ?: 0f
                                        currentOnDragFingerRootY(rootY)
                                    },
                                    onDragEnd = { currentOnEndDrag(true) },
                                    onDragCancel = { currentOnEndDrag(false) },
                                )
                            },
                    ) {
                        if (supersetPart != null && supersetAccent != null && !isReordering) Text(
                            "SUPERSET · ${supersetPart.position} of ${supersetPart.size}",
                            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = supersetAccent,
                        )
                        Text(
                            text = if (isReordering) "${index + 1}. ${exercise?.displayName ?: "Unknown exercise"}" else (exercise?.displayName ?: "Unknown exercise"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (exercise != null) {
                            Text(
                                text = if (isReordering) "${exercise.equipmentLabel} · ${entry.sets.size} set${if (entry.sets.size == 1) "" else "s"}" else exercise.equipmentLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (isReordering) {
                        Icon(
                            Icons.Filled.DragHandle,
                            contentDescription = "Drag to reorder",
                            tint = if (isBeingDragged) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    } else {
                        Box {
                            IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "Exercise options") }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Exercise info") },
                                    leadingIcon = { Icon(Icons.Filled.Info, null) },
                                    onClick = { menu = false; onOpenExercise() },
                                )
                                if (entry.entry.trainingMaxKg != null) {
                                    DropdownMenuItem(
                                        text = { Text("Set Training Max") },
                                        leadingIcon = { Icon(Icons.Filled.Tune, null) },
                                        onClick = { menu = false; onEditTrainingMax() },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Add warm-up set") },
                                    leadingIcon = { Icon(Icons.Filled.Add, null) },
                                    onClick = { menu = false; onAddWarmup() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Replace exercise") },
                                    leadingIcon = { Icon(Icons.Filled.SwapHoriz, null) },
                                    onClick = { menu = false; onReplace() },
                                )
                                if (!noteOpen) DropdownMenuItem(
                                    text = { Text("Add note") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, null) },
                                    onClick = { menu = false; noteOpen = true; focusNote = true },
                                )
                                else DropdownMenuItem(
                                    text = { Text("Remove note") },
                                    leadingIcon = { Icon(Icons.Filled.SpeakerNotesOff, null) },
                                    onClick = { menu = false; noteText = ""; onNote(""); noteOpen = false },
                                )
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
                }
                if (!isReordering) {
                    entry.entry.trainingMaxKg?.let { tmKg ->
                        val defaultTm = entry.entry.defaultTrainingMaxKg
                        val label = if (tmKg > 0.0) {
                            val formatted = "${formatWeight(settings.unit.fromKg(tmKg))} ${settings.unit.label}"
                            if (defaultTm != null && defaultTm > 0.0 && kotlin.math.abs(tmKg - defaultTm) > 0.01) {
                                "TM: $formatted (default ${formatWeight(settings.unit.fromKg(defaultTm))} ${settings.unit.label})"
                            } else {
                                "TM: $formatted"
                            }
                        } else {
                            "Set Training Max"
                        }
                        Surface(
                            onClick = onEditTrainingMax,
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Filled.Tune, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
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
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ordered.forEachIndexed { i, set ->
                            if (set.type != SetType.WARMUP) workIndex++
                            androidx.compose.runtime.key(set.id) {
                                SwipeToDeleteSet(onDelete = { onDelete(set) }) {
                                    SetRow(
                                        index = workIndex, set = set, previous = SetFill.previousSet(i, ordered, previous),
                                        placeholder = SetFill.placeholder(i, ordered, previous), exercise = exercise, unit = settings.unit,
                                        isPr = isPersonalRecord(set, best), canShowPlates = plates,
                                        onChange = onChange, onToggle = { onToggle(set) }, onDelete = { onDelete(set) }, onPlates = { onPlates(set.id) },
                                        timer = timer,
                                    )
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onAddWarmup, Modifier.weight(1f)) { Icon(Icons.Filled.Add, null); Text("Add warm-up", Modifier.padding(start = 4.dp)) }
                        TextButton(onClick = onAddSet, Modifier.weight(1f)) { Icon(Icons.Filled.Add, null); Text("Add set", Modifier.padding(start = 4.dp)) }
                    }
                }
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
internal fun WorkoutStats(
    duration: String,
    volume: String,
    sets: Int,
    heartRateBpm: Int?,
    pinned: Boolean,
    onTogglePin: () -> Unit,
    showPinBadge: Boolean = true,
) {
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
            if (heartRateBpm != null) StatTile("HR", "$heartRateBpm bpm", Modifier.weight(1f))
        }
        if (pinned && showPinBadge) Icon(
            Icons.Filled.PushPin, "Pinned", Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 5.dp).size(12.dp),
            tint = MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
private fun RestBar() {
    val rest by container().restTimer.state.collectAsStateWithLifecycle()
    val r = rest ?: return
    val c = container()
    AppCard(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.inverseSurface),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Filled.Timer, null, tint = MaterialTheme.colorScheme.inverseOnSurface)
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "Rest",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    Fmt.duration(r.remainingSeconds * 1000L),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
            TextButton({ c.restTimer.adjust(-15) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("-15s", color = MaterialTheme.colorScheme.inversePrimary, maxLines = 1, softWrap = false)
            }
            TextButton({ c.restTimer.adjust(15) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("+15s", color = MaterialTheme.colorScheme.inversePrimary, maxLines = 1, softWrap = false)
            }
            TextButton({ c.restTimer.stop() }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("Skip", color = MaterialTheme.colorScheme.inversePrimary, maxLines = 1, softWrap = false)
            }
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

@Composable
private fun TrainingMaxWorkoutDialog(
    exerciseName: String,
    currentTmKg: Double,
    defaultTmKg: Double?,
    unit: WeightUnit,
    onConfirm: (newKg: Double, saveAsDefault: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(currentTmKg, unit) {
        mutableStateOf(if (currentTmKg > 0.0) formatWeight(unit.fromKg(currentTmKg)) else "")
    }
    var saveAsDefault by remember { mutableStateOf(false) }
    val parsed = text.replace(',', '.').toDoubleOrNull()
    val valid = parsed != null && parsed > 0.0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Training Max") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(exerciseName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    label = { Text("Training Max (${unit.label})") },
                    placeholder = {
                        if (defaultTmKg != null && defaultTmKg > 0.0) {
                            Text("Default: ${formatWeight(unit.fromKg(defaultTmKg))} ${unit.label}")
                        }
                    },
                    singleLine = true,
                    isError = text.isNotEmpty() && !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (defaultTmKg != null && defaultTmKg > 0.0) {
                    val defaultText = formatWeight(unit.fromKg(defaultTmKg))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = { text = defaultText },
                            enabled = text != defaultText,
                        ) {
                            Text("Use default ($defaultText ${unit.label})")
                        }
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { saveAsDefault = !saveAsDefault },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = saveAsDefault, onCheckedChange = { saveAsDefault = it })
                    Text("Save as default Training Max", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val kg = unit.toKg(parsed ?: return@TextButton)
                    onConfirm(kg, saveAsDefault)
                    onDismiss()
                },
                enabled = valid,
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
