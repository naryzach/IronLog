package com.naryzach.ironlog.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.naryzach.ironlog.AppContainer
import com.naryzach.ironlog.StopwatchState
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseFull
import com.naryzach.ironlog.data.db.WorkoutFull
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.Analytics
import com.naryzach.ironlog.domain.OneRepMax
import com.naryzach.ironlog.domain.PrEvent
import com.naryzach.ironlog.domain.SetFill
import com.naryzach.ironlog.domain.Supersets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Best previous performance per exercise, used to flag PRs while you train. */
data class ExerciseBest(val weightKg: Double, val e1rmKg: Double)

class WorkoutViewModel(private val c: AppContainer, val workoutId: String) : ViewModel() {
    val workout: StateFlow<WorkoutFull?> =
        c.workouts.observe(workoutId).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val exercises: StateFlow<Map<String, ExerciseEntity>> =
        c.exercises.exercises.map { list -> list.associateBy { it.id } }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val settings: StateFlow<AppSettings> =
        c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    /** Heaviest weight / best estimated 1RM from finished workouts. */
    val bests: StateFlow<Map<String, ExerciseBest>> = combine(
        c.workouts.setRecords,
        settings.map { it.oneRmFormula }.distinctUntilChanged(),
    ) { records, formula ->
        records.filter { it.type != SetType.WARMUP && it.weightKg > 0 && it.reps > 0 }
            .groupBy { it.exerciseId }
            .mapValues { (_, sets) ->
                ExerciseBest(
                    weightKg = sets.maxOf { it.weightKg },
                    e1rmKg = sets.maxOf { OneRepMax.estimate(it.weightKg, it.reps, formula) ?: 0.0 },
                )
            }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** Records this workout set, by exercise id (only looked at by the summary of a finished workout). */
    val records: StateFlow<Map<String, PrEvent>> = combine(
        c.workouts.setRecords,
        settings.map { it.oneRmFormula }.distinctUntilChanged(),
    ) { all, formula ->
        Analytics.personalRecordEvents(all, formula = formula).filter { it.workoutId == workoutId }.associateBy { it.exerciseId }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** The stopwatch of a timed set in THIS workout, if one is running. */
    val stopwatch: StateFlow<StopwatchState?> =
        c.stopwatch.state.map { it?.takeIf { s -> s.workoutId == workoutId } }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _previous = MutableStateFlow<Map<String, List<SetEntity>>>(emptyMap())
    /** entry id -> the sets you did last time you trained that exercise. */
    val previous: StateFlow<Map<String, List<SetEntity>>> = _previous

    init {
        // a stopwatch for a set that was deleted or ticked done some other way (the watch) has nothing left to time
        viewModelScope.launch {
            workout.filterNotNull().collect { w ->
                val running = c.stopwatch.state.value?.takeIf { it.workoutId == workoutId } ?: return@collect
                val set = w.entries.flatMap { it.sets }.firstOrNull { it.id == running.setId }
                if (set == null || set.completed) c.stopwatch.stop()
            }
        }
        viewModelScope.launch {
            // what counts as "previous" depends on the same-workout setting and on which workout this is, so a change
            // to either throws away what was loaded and it is looked up again
            var scope: Triple<Boolean, String, String?>? = null
            val sameWorkout = settings.map { it.previousFromSameWorkout }.distinctUntilChanged()
            combine(workout.filterNotNull(), sameWorkout) { w, same -> w to same }.collect { (w, same) ->
                val now = Triple(same, w.workout.name, w.workout.routineId)
                if (scope != now) { scope = now; _previous.value = emptyMap() }
                val missing = w.entries.filter { it.entry.id !in _previous.value }
                if (missing.isNotEmpty()) {
                    val loaded = missing.associate { it.entry.id to c.workouts.previousSets(it.entry.exerciseId, workoutId) }
                    _previous.update { it + loaded }
                }
            }
        }
    }

    // ---- editing ---------------------------------------------------------------------------

    fun addExercises(ids: List<String>, superset: Boolean = false) = viewModelScope.launch { c.workouts.addExercises(workoutId, ids, superset) }
    fun removeEntry(entryId: String) = viewModelScope.launch { c.workouts.removeEntry(workoutId, entryId) }
    fun replaceExercise(entryId: String, newExerciseId: String) = viewModelScope.launch {
        c.workouts.replaceExercise(entryId, newExerciseId)
        val prev = c.workouts.previousSets(newExerciseId, workoutId)
        _previous.update { it + (entryId to prev) }
    }
    fun linkWithNext(entryId: String) = viewModelScope.launch { c.workouts.linkWithNext(workoutId, entryId) }
    fun leaveSuperset(entryId: String) = viewModelScope.launch { c.workouts.leaveSuperset(workoutId, entryId) }
    fun moveEntry(entryId: String, delta: Int) = viewModelScope.launch { c.workouts.moveEntry(workoutId, entryId, delta) }
    fun reorderEntries(orderedEntryIds: List<String>) = viewModelScope.launch { c.workouts.reorderEntries(workoutId, orderedEntryIds) }
    fun setTrainingMax(entryId: String, exerciseId: String, kg: Double, saveAsDefault: Boolean = false) = viewModelScope.launch {
        val savedToRoutine = c.workouts.updateEntryTrainingMax(entryId, kg, saveAsDefault)
        if (saveAsDefault && !savedToRoutine && kg > 0.0) c.settings.setTrainingMaxKg(exerciseId, kg)
    }
    fun addSet(entryId: String) = viewModelScope.launch { c.workouts.addSet(entryId) }
    fun addWarmup(entryId: String) = viewModelScope.launch { c.workouts.addWarmup(entryId) }
    fun updateSet(set: SetEntity) = viewModelScope.launch { c.workouts.updateSet(set) }
    fun deleteSet(setId: String) = viewModelScope.launch { c.workouts.deleteSet(setId) }
    /** Puts back a set that was just deleted (the undo of a swipe). */
    fun restoreSet(set: SetEntity) = viewModelScope.launch { c.workouts.updateSet(set) }
    fun setEntryNotes(entryId: String, notes: String) = viewModelScope.launch { c.workouts.setEntryNotes(entryId, notes) }
    fun rename(name: String) = viewModelScope.launch { c.workouts.rename(workoutId, name) }
    fun setNotes(notes: String) = viewModelScope.launch { c.workouts.setNotes(workoutId, notes) }
    fun setStart(millis: Long) = viewModelScope.launch { c.workouts.setStartTime(workoutId, millis) }
    fun setDumbbellPlateLoaded(on: Boolean) = viewModelScope.launch { c.settings.setDumbbellPlateLoaded(on) }
    fun setFocusMode(on: Boolean) = viewModelScope.launch { c.settings.setFocusMode(on) }
    fun setPinStats(on: Boolean) = viewModelScope.launch { c.settings.setPinWorkoutStats(on) }
    fun setPinFocusStats(on: Boolean) = viewModelScope.launch { c.settings.setPinFocusStats(on) }

    // ---- timed sets -------------------------------------------------------------------------

    /** Starts timing [setId]; [targetSec] is the time to beat (0 for none). Whatever was being timed is dropped. */
    fun startTimer(setId: String, targetSec: Int) = c.stopwatch.start(workoutId, setId, targetSec)

    /** Stops the stopwatch and writes the time it counted into its set. */
    fun stopTimer() = viewModelScope.launch { commitTimer() }

    private suspend fun commitTimer() {
        val running = c.stopwatch.state.value?.takeIf { it.workoutId == workoutId } ?: return
        if (running.frozenSec != null) return // already being saved
        // the count holds still while the time is written, and goes once the set shows it: stopping first would let
        // the box flash its old value (last time's, faint) in between
        val seconds = c.stopwatch.freeze()
        try {
            val set = workout.value?.entries?.flatMap { it.sets }?.firstOrNull { it.id == running.setId } ?: return
            if (seconds > 0 && !set.completed) {
                withContext(NonCancellable) { c.workouts.updateSet(set.copy(durationSec = seconds)) }
                awaitShown(set.id) { it.durationSec == seconds }
            }
        } finally {
            c.stopwatch.stop()
        }
    }

    /** Waits (briefly) until the screen's copy of set [setId] satisfies [shown]. */
    private suspend fun awaitShown(setId: String, shown: (SetEntity) -> Boolean) {
        withTimeoutOrNull(1_000) {
            workout.first { w -> w?.entries?.any { e -> e.sets.any { it.id == setId && shown(it) } } == true }
        }
    }

    /**
     * Ticks a set done / not done. Completing a set you left empty takes the numbers shown as its placeholder
     * (what you did last time), and starts the rest timer - in a superset, once the whole round is done.
     * Ticking a set whose stopwatch is running stops it and keeps the time it counted.
     */
    fun toggleSet(entry: WorkoutExerciseFull, set: SetEntity, exercise: ExerciseEntity?) = viewModelScope.launch {
        val completing = !set.completed
        var s = set
        val timed = completing && c.stopwatch.state.value?.setId == set.id
        if (timed) {
            val seconds = c.stopwatch.freeze()
            if (seconds > 0) s = s.copy(durationSec = seconds)
        }
        if (completing) {
            val ordered = entry.orderedSets
            val index = ordered.indexOfFirst { it.id == set.id }
            s = SetFill.fill(s, SetFill.placeholder(index, ordered, _previous.value[entry.entry.id].orEmpty()), exercise?.trackType)
        }
        try {
            c.workouts.setCompleted(s, completing)
            if (timed) awaitShown(set.id) { it.completed } // the counted time stays up until the ticked row is there
        } finally {
            if (timed) c.stopwatch.stop()
        }
        val cfg = settings.value
        val current = workout.value
        val inProgress = current?.workout?.finishedAt == null
        if (completing && inProgress && cfg.autoStartRest && set.type != SetType.WARMUP) {
            val after = current?.orderedEntries?.map { e ->
                if (e.entry.id == entry.entry.id) e.copy(sets = e.sets.map { if (it.id == set.id) s.copy(completed = true) else it }) else e
            }
            val run = after?.let { Supersets.runOf(it, entry.entry.id) }
            if (run == null || Supersets.roundComplete(run, entry.entry.id)) {
                c.restTimer.start(entry.entry.restSeconds ?: cfg.defaultRestSeconds)
            }
        }
    }

    // ---- lifecycle -------------------------------------------------------------------------

    fun incompleteCount(): Int = workout.value?.let { c.workouts.incompleteSetCount(it) } ?: 0

    fun finish(completeAll: Boolean, onDone: (WorkoutFull?) -> Unit) = viewModelScope.launch {
        c.restTimer.stop()
        commitTimer() // a hold still being timed keeps its time
        val result = c.workouts.finish(workoutId, completeAll)
        if (result != null) c.backups.onWorkoutFinished()
        onDone(result)
    }

    fun discard(onDone: () -> Unit) = viewModelScope.launch {
        c.restTimer.stop()
        if (c.stopwatch.state.value?.workoutId == workoutId) c.stopwatch.stop()
        c.workouts.discard(workoutId)
        onDone()
    }

    fun delete(onDone: () -> Unit) = viewModelScope.launch { c.workouts.delete(workoutId); onDone() }

    fun repeat(onStarted: (String) -> Unit) = viewModelScope.launch { onStarted(c.workouts.startFromWorkout(workoutId)) }

    fun saveAsRoutine(name: String, onDone: (String?) -> Unit) = viewModelScope.launch {
        onDone(c.workouts.saveAsRoutine(workoutId, name, c.routines))
    }
}
