package com.naryzach.ironlog.wear

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.naryzach.ironlog.AppContainer
import com.naryzach.ironlog.RestState
import com.naryzach.ironlog.StopwatchMath
import com.naryzach.ironlog.StopwatchState
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.WorkoutFull
import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.equipmentLabel
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.domain.SetFill
import com.naryzach.ironlog.domain.Supersets
import com.naryzach.ironlog.domain.WorkoutProgress
import com.naryzach.ironlog.notify.QuickLog
import com.naryzach.ironlog.wear.protocol.AdjustRepsRequest
import com.naryzach.ironlog.wear.protocol.AdjustRestRequest
import com.naryzach.ironlog.wear.protocol.AdjustWeightRequest
import com.naryzach.ironlog.wear.protocol.HeartRateReading
import com.naryzach.ironlog.wear.protocol.WearJson
import com.naryzach.ironlog.wear.protocol.WearPaths
import com.naryzach.ironlog.wear.protocol.WearWorkoutState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.encodeToString
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { if (cont.isActive) cont.resume(it) }
    addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}

/**
 * Bridges IronLog with Android Wear OS.
 * Observes the active workout, rest countdown, and settings to broadcast real-time state snapshots
 * over the Wearable DataClient, and handles commands incoming from the watch via MessageClient.
 */
class WearSyncManager(
    private val context: Context,
    private val container: AppContainer,
) {
    private val dataClient by lazy { Wearable.getDataClient(context) }
    private val _latestHeartRate = MutableStateFlow<HeartRateReading?>(null)
    val latestHeartRate: StateFlow<HeartRateReading?> = _latestHeartRate.asStateFlow()
    private val _latestHeartRateReceivedAt = MutableStateFlow(0L)
    val latestHeartRateReceivedAt: StateFlow<Long> = _latestHeartRateReceivedAt.asStateFlow()

    private val gate = WearPublishGate()
    private val started = AtomicBoolean(false)

    private class Command(val path: String, val data: ByteArray)

    private val inbox = Channel<Command>(Channel.UNLIMITED)

    /** Hands a message from the watch to [start]'s consumer, which applies them one at a time in arrival order. */
    fun enqueue(path: String, data: ByteArray) {
        inbox.trySend(Command(path, data))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun start() {
        if (!started.compareAndSet(false, true)) return

        container.appScope.launch {
            val workoutFlow = container.workouts.activeWorkout.map { it?.id }.distinctUntilChanged()
                .flatMapLatest { id -> if (id == null) flowOf(null) else container.workouts.observe(id) }
            // The rest timer ticks every second, but the watch counts down by itself from the end time, so only a
            // new end time or length (rest started, adjusted, finished) is worth building and sending a snapshot for.
            val restFlow = container.restTimer.state.distinctUntilChangedBy { r -> r?.let { it.totalSeconds to it.endsAtWall } }
            val prefsFlow = container.settings.settings.map { WatchPrefs(it.unit, it.weightSteps, it.secondSteps) }.distinctUntilChanged()
            // a stopwatch only changes when it starts or stops; the watch counts it up by itself from its start time
            val stopwatchFlow = container.stopwatch.state

            combine(workoutFlow, restFlow, prefsFlow, stopwatchFlow) { w, rest, prefs, sw -> Snapshot(w, rest, prefs, sw) }
                .conflate()
                .collect { (w, rest, prefs, sw) ->
                    // the watch is optional: a failure building one snapshot must not take the app down
                    try {
                        publishState(w, rest, prefs, sw)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Could not build the watch snapshot", e)
                    }
                }
        }

        container.appScope.launch {
            for (command in inbox) {
                try {
                    handleMessage(command.path, command.data)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Could not apply ${command.path} from the watch", e)
                }
            }
        }
    }

    /** The settings the watch shows or follows. */
    private data class WatchPrefs(val unit: WeightUnit, val weightSteps: List<Double>, val secondSteps: List<Int>)

    private data class Snapshot(val workout: WorkoutFull?, val rest: RestState?, val prefs: WatchPrefs, val stopwatch: StopwatchState?)

    private suspend fun publishState(
        workout: WorkoutFull?,
        rest: RestState?,
        prefs: WatchPrefs,
        stopwatch: StopwatchState?,
    ) {
        val unit = prefs.unit
        val state = if (workout == null || workout.workout.finishedAt != null) {
            WearWorkoutState(hasActiveWorkout = false)
        } else {
            val allSets = workout.orderedEntries.flatMap { it.sets }
            val completedCount = allSets.count { it.completed }
            val workoutTotalCount = allSets.size
            val next = WorkoutProgress.next(workout.orderedEntries)
            if (next == null) {
                // All sets completed
                WearWorkoutState(
                    hasActiveWorkout = true,
                    workoutId = workout.workout.id,
                    workoutName = workout.workout.name,
                    completedSets = completedCount,
                    workoutTotalSets = workoutTotalCount,
                    isAllDone = true,
                    unitLabel = unit.label,
                )
            } else {
                val exercise = container.exercises.get(next.entry.entry.exerciseId)
                val previous = container.workouts.previousSets(next.entry.entry.exerciseId, workout.workout.id)
                val ordered = next.entry.orderedSets
                val track = exercise?.trackType ?: TrackType.WEIGHT_REPS
                val suggestion = SetFill.fill(next.set, SetFill.placeholder(next.index, ordered, previous), track)
                val prevSet = SetFill.previousSet(next.index, ordered, previous)
                val prevSummary = prevSet?.let {
                    if (track == TrackType.DURATION) "${it.durationSec}s"
                    else if (track == TrackType.BODYWEIGHT_REPS && it.weightKg == 0.0) "BW × ${it.reps}"
                    else "${formatWeight(unit.fromKg(it.weightKg))} ${unit.label} × ${it.reps}"
                }

                val setLabel = when (next.set.type) {
                    SetType.WARMUP -> {
                        val wIdx = ordered.take(next.index + 1).count { it.type == SetType.WARMUP }
                        val wTotal = ordered.count { it.type == SetType.WARMUP }
                        "Warm-up $wIdx of $wTotal"
                    }
                    SetType.DROP -> "Drop set"
                    SetType.FAILURE -> "To failure"
                    SetType.NORMAL -> {
                        val workIdx = ordered.take(next.index + 1).count { it.type != SetType.WARMUP }
                        val totalWork = ordered.count { it.type != SetType.WARMUP }
                        "Set $workIdx of $totalWork"
                    }
                }
                val run = Supersets.runOf(workout.orderedEntries, next.entry.entry.id)
                val supersetLabel = run?.let {
                    "Superset ${it.indexOfFirst { e -> e.entry.id == next.entry.entry.id } + 1} of ${it.size}"
                }

                val upNextSummary = if (rest != null) {
                    val exName = exercise?.displayName ?: "Exercise"
                    val desc = if (track == TrackType.DURATION) "${suggestion.durationSec}s"
                    else if (track == TrackType.BODYWEIGHT_REPS && suggestion.weightKg == 0.0) "BW × ${suggestion.reps}"
                    else "${formatWeight(unit.fromKg(suggestion.weightKg))} ${unit.label} × ${suggestion.reps}"
                    "$setLabel · $exName · $desc"
                } else null

                val step = prefs.weightSteps.firstOrNull() ?: if (unit == WeightUnit.LB) 5.0 else 2.5
                val isResting = rest != null
                // a stopwatch counting this very set (not one for a later set, nor one still being saved)
                val timing = stopwatch?.takeIf {
                    it.workoutId == workout.workout.id && it.setId == next.set.id && it.frozenSec == null
                }

                WearWorkoutState(
                    hasActiveWorkout = true,
                    workoutId = workout.workout.id,
                    workoutName = workout.workout.name,
                    exerciseId = next.entry.entry.exerciseId,
                    exerciseName = exercise?.displayName ?: "Exercise",
                    equipmentLabel = exercise?.equipmentLabel ?: "",
                    trackType = when (track) {
                        TrackType.BODYWEIGHT_REPS -> "bodyweight_reps"
                        TrackType.DURATION -> "duration"
                        else -> "weight_reps"
                    },
                    setType = when (next.set.type) {
                        SetType.WARMUP -> "warmup"
                        SetType.DROP -> "drop"
                        SetType.FAILURE -> "failure"
                        else -> "normal"
                    },
                    setLabel = setLabel,
                    supersetLabel = supersetLabel,
                    notes = next.entry.entry.notes.trim(),
                    setIndex = next.index,
                    totalSets = next.setCount,
                    completedSets = completedCount,
                    workoutTotalSets = workoutTotalCount,
                    weightKg = suggestion.weightKg,
                    weightDisplay = if (track == TrackType.BODYWEIGHT_REPS && suggestion.weightKg == 0.0) "BW" else formatWeight(unit.fromKg(suggestion.weightKg)),
                    weightStep = step,
                    reps = suggestion.reps,
                    durationSec = suggestion.durationSec,
                    unitLabel = if (track == TrackType.BODYWEIGHT_REPS) "+ ${unit.label}" else unit.label,
                    isWeightSuggested = next.set.weightKg == 0.0 && suggestion.weightKg != 0.0,
                    isRepsSuggested = if (track == TrackType.DURATION) next.set.durationSec == 0 && suggestion.durationSec != 0 else next.set.reps == 0 && suggestion.reps != 0,
                    previousSummary = prevSummary,
                    upNextSummary = upNextSummary,
                    isResting = isResting,
                    restRemainingSec = rest?.remainingSeconds ?: 0,
                    restTotalSec = rest?.totalSeconds ?: 0,
                    restEndsAtWall = rest?.endsAtWall ?: 0L,
                    isAllDone = false,
                    weightSteps = prefs.weightSteps,
                    secondSteps = prefs.secondSteps,
                    timerRunning = timing != null,
                    timerStartedAtWall = timing?.let {
                        StopwatchMath.wallStart(it.startedAt, SystemClock.elapsedRealtime(), System.currentTimeMillis())
                    } ?: 0L,
                    timerTargetSec = timing?.targetSec ?: 0,
                )
            }
        }

        if (!gate.hasChanged(state)) return

        try {
            val json = WearJson.encodeToString(state)
            val putDataMapReq = PutDataMapRequest.create(WearPaths.DATA_ACTIVE_WORKOUT).apply {
                dataMap.putString("state", json)
                dataMap.putLong("timestamp", System.currentTimeMillis())
            }
            dataClient.putDataItem(putDataMapReq.asPutDataRequest().setUrgent()).awaitTask()
            gate.sent(state)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // No watch paired, or Play services is unavailable. Leave it alone for a while rather than retrying on
            // every update; changes meanwhile pile up behind this collector (conflate), so the newest state goes out next.
            delay(WearPublishGate.RETRY_AFTER_MS)
        }
    }

    suspend fun handleMessage(path: String, data: ByteArray) {
        when (path) {
            WearPaths.ACTION_COMPLETE_SET -> {
                QuickLog.completeNextSet(container)
            }
            WearPaths.ACTION_SKIP_REST -> {
                container.restTimer.stop()
            }
            WearPaths.ACTION_START_TIMER -> {
                QuickLog.startTimer(container)
            }
            WearPaths.ACTION_STOP_TIMER -> {
                QuickLog.stopTimer(container)
            }
            WearPaths.ACTION_ADJUST_REST -> {
                val req = runCatching { WearJson.decodeFromString<AdjustRestRequest>(data.decodeToString()) }.getOrNull()
                if (req != null) {
                    container.restTimer.adjust(req.deltaSec)
                }
            }
            WearPaths.ACTION_ADJUST_WEIGHT -> {
                val req = runCatching { WearJson.decodeFromString<AdjustWeightRequest>(data.decodeToString()) }.getOrNull()
                if (req != null) {
                    adjustCurrentSetWeight(req.deltaUnits)
                }
            }
            WearPaths.ACTION_ADJUST_REPS -> {
                val req = runCatching { WearJson.decodeFromString<AdjustRepsRequest>(data.decodeToString()) }.getOrNull()
                if (req != null) {
                    adjustCurrentSetReps(req.delta)
                }
            }
            WearPaths.ACTION_CYCLE_SET_TYPE -> {
                cycleCurrentSetType()
            }
            WearPaths.ACTION_ADD_SET -> {
                addSetFromWatch()
            }
            WearPaths.ACTION_FINISH_WORKOUT -> {
                finishWorkoutFromWatch()
            }
            WearPaths.SENSOR_HEART_RATE -> {
                val reading = runCatching { WearJson.decodeFromString<HeartRateReading>(data.decodeToString()) }.getOrNull()
                if (reading != null && reading.bpm in 31..239) {
                    _latestHeartRate.value = reading
                    _latestHeartRateReceivedAt.value = System.currentTimeMillis()
                }
            }
        }
    }

    private suspend fun cycleCurrentSetType() {
        val workoutId = container.workouts.activeId() ?: return
        val full = container.workouts.get(workoutId) ?: return
        val next = WorkoutProgress.next(full.orderedEntries) ?: return
        val nextType = when (next.set.type) {
            SetType.NORMAL -> SetType.WARMUP
            SetType.WARMUP -> SetType.DROP
            SetType.DROP -> SetType.FAILURE
            SetType.FAILURE -> SetType.NORMAL
        }
        container.workouts.updateSet(next.set.copy(type = nextType))
    }

    private suspend fun addSetFromWatch() {
        val workoutId = container.workouts.activeId() ?: return
        val full = container.workouts.get(workoutId) ?: return
        val targetEntry = WorkoutProgress.next(full.orderedEntries)?.entry ?: full.orderedEntries.lastOrNull() ?: return
        container.workouts.addSet(targetEntry.entry.id)
    }

    private suspend fun finishWorkoutFromWatch() {
        val workoutId = container.workouts.activeId() ?: return
        container.restTimer.stop()
        // the same steps as finishing on the phone (WorkoutViewModel.finish), or "back up after every workout" misses it
        if (container.workouts.finish(workoutId, completeAll = false) != null) container.backups.onWorkoutFinished()
    }

    private suspend fun adjustCurrentSetWeight(deltaUnits: Double) {
        val workoutId = container.workouts.activeId() ?: return
        val full = container.workouts.get(workoutId) ?: return
        val next = WorkoutProgress.next(full.orderedEntries) ?: return
        val unit = container.settings.current().unit
        val deltaKg = unit.toKg(deltaUnits)

        val currentKg = if (next.set.weightKg != 0.0) next.set.weightKg else {
            val previous = container.workouts.previousSets(next.entry.entry.exerciseId, workoutId)
            val placeholder = SetFill.placeholder(next.index, next.entry.orderedSets, previous)
            placeholder?.weightKg ?: 0.0
        }
        val newKg = (currentKg + deltaKg).coerceAtLeast(0.0)
        container.workouts.updateSet(next.set.copy(weightKg = newKg))
    }

    private suspend fun adjustCurrentSetReps(delta: Int) {
        val workoutId = container.workouts.activeId() ?: return
        val full = container.workouts.get(workoutId) ?: return
        val next = WorkoutProgress.next(full.orderedEntries) ?: return
        val exercise = container.exercises.get(next.entry.entry.exerciseId)
        val track = exercise?.trackType ?: TrackType.WEIGHT_REPS

        if (track == TrackType.DURATION) {
            val currentSec = if (next.set.durationSec != 0) next.set.durationSec else {
                val previous = container.workouts.previousSets(next.entry.entry.exerciseId, workoutId)
                val placeholder = SetFill.placeholder(next.index, next.entry.orderedSets, previous)
                placeholder?.durationSec ?: 0
            }
            val newSec = (currentSec + delta).coerceAtLeast(0)
            container.workouts.updateSet(next.set.copy(durationSec = newSec))
        } else {
            val currentReps = if (next.set.reps != 0) next.set.reps else {
                val previous = container.workouts.previousSets(next.entry.entry.exerciseId, workoutId)
                val placeholder = SetFill.placeholder(next.index, next.entry.orderedSets, previous)
                placeholder?.reps ?: 0
            }
            val newReps = (currentReps + delta).coerceAtLeast(0)
            container.workouts.updateSet(next.set.copy(reps = newReps))
        }
    }

    private companion object {
        const val TAG = "WearSync"
    }
}
