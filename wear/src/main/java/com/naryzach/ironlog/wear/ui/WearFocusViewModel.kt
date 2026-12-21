package com.naryzach.ironlog.wear.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Task
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.naryzach.ironlog.wear.protocol.AdjustRepsRequest
import com.naryzach.ironlog.wear.protocol.AdjustRestRequest
import com.naryzach.ironlog.wear.protocol.AdjustWeightRequest
import com.naryzach.ironlog.wear.protocol.HeartRateReading
import com.naryzach.ironlog.wear.protocol.WearJson
import com.naryzach.ironlog.wear.protocol.WearPaths
import com.naryzach.ironlog.wear.protocol.WearWorkoutState
import com.naryzach.ironlog.wear.sensor.HeartRateSensorManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.ceil

private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { if (cont.isActive) cont.resume(it) }
    addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}

class WearFocusViewModel(application: Application) : AndroidViewModel(application), DataClient.OnDataChangedListener {
    private val dataClient by lazy { Wearable.getDataClient(application) }
    private val messageClient by lazy { Wearable.getMessageClient(application) }
    private val nodeClient by lazy { Wearable.getNodeClient(application) }

    val heartRateManager = HeartRateSensorManager(application)

    private val _workoutState = MutableStateFlow(WearWorkoutState())
    val workoutState: StateFlow<WearWorkoutState> = _workoutState.asStateFlow()

    private val _localRemainingSeconds = MutableStateFlow(0)
    val localRemainingSeconds: StateFlow<Int> = _localRemainingSeconds.asStateFlow()

    /** Whole seconds on the stopwatch of a timed set, counted here from its start time; 0 when none is running. */
    private val _localTimerSeconds = MutableStateFlow(0)
    val localTimerSeconds: StateFlow<Int> = _localTimerSeconds.asStateFlow()

    private var restJob: Job? = null
    private var timerJob: Job? = null
    private var lastVibratedRestEndWall: Long = 0L
    private var inForeground = false
    private var lastSentHrWall: Long = 0L
    private var lastSentHrBpm: Int = 0

    init {
        dataClient.addListener(this)
        loadInitialState()
        viewModelScope.launch {
            heartRateManager.heartRate.collect { bpm ->
                val active = _workoutState.value.let { it.hasActiveWorkout && !it.isAllDone }
                if (active && bpm != null && bpm > 0) {
                    val now = System.currentTimeMillis()
                    val elapsed = now - lastSentHrWall
                    if (elapsed >= 3_000L || (elapsed >= 1_000L && abs(bpm - lastSentHrBpm) >= 4)) {
                        lastSentHrWall = now
                        lastSentHrBpm = bpm
                        val payload = WearJson.encodeToString(HeartRateReading(bpm, now)).toByteArray()
                        sendMessage(WearPaths.SENSOR_HEART_RATE, payload)
                    }
                }
            }
        }
    }

    private fun loadInitialState() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val buffer = dataClient.dataItems.awaitTask()
                try {
                    for (i in 0 until buffer.count) {
                        val item = buffer.get(i)
                        if (item.uri.path == WearPaths.DATA_ACTIVE_WORKOUT) {
                            val map = DataMapItem.fromDataItem(item).dataMap
                            val json = map.getString("state")
                            if (!json.isNullOrBlank()) {
                                val state = WearJson.decodeFromString<WearWorkoutState>(json)
                                withContext(Dispatchers.Main) {
                                    applyNewState(state)
                                }
                            }
                        }
                    }
                } finally {
                    buffer.release()
                }
            } catch (_: Exception) {}
        }
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        for (i in 0 until dataEvents.count) {
            val event = dataEvents.get(i)
            if (event.type == DataEvent.TYPE_CHANGED && event.dataItem.uri.path == WearPaths.DATA_ACTIVE_WORKOUT) {
                val map = DataMapItem.fromDataItem(event.dataItem).dataMap
                val json = map.getString("state")
                if (!json.isNullOrBlank()) {
                    val state = runCatching { WearJson.decodeFromString<WearWorkoutState>(json) }.getOrNull()
                    if (state != null) {
                        viewModelScope.launch(Dispatchers.Main) {
                            applyNewState(state)
                        }
                    }
                }
            }
        }
    }

    private fun applyNewState(newState: WearWorkoutState) {
        _workoutState.value = newState
        if (newState.isResting && newState.restEndsAtWall > 0L) {
            startLocalRestCountdown(newState.restEndsAtWall, newState.restTotalSec)
        } else {
            restJob?.cancel()
            restJob = null
            _localRemainingSeconds.value = 0
        }
        if (newState.timerRunning && newState.timerStartedAtWall > 0L) {
            startLocalTimer(newState.timerStartedAtWall)
        } else {
            stopLocalTimer()
        }
    }

    private fun startLocalTimer(startedAtWall: Long) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                val now = System.currentTimeMillis()
                _localTimerSeconds.value = timerSeconds(startedAtWall, now)
                // wake just after the next whole second on the stopwatch
                delay(1_005L - ((now - startedAtWall).coerceAtLeast(0L) % 1_000L))
            }
        }
    }

    private fun stopLocalTimer() {
        timerJob?.cancel()
        timerJob = null
        _localTimerSeconds.value = 0
    }

    private fun startLocalRestCountdown(endsAtWall: Long, totalSec: Int) {
        restJob?.cancel()
        restJob = viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                val remainingMs = endsAtWall - System.currentTimeMillis()
                val remSec = ceil(remainingMs / 1000.0).toInt().coerceAtLeast(0)
                _localRemainingSeconds.value = remSec
                if (remSec <= 0) {
                    if (lastVibratedRestEndWall != endsAtWall) {
                        lastVibratedRestEndWall = endsAtWall
                        vibrate()
                    }
                    break
                }
                delay(250)
            }
        }
    }

    /** The heart-rate sensor only runs while the app is on screen; it would drain the battery in the background. */
    fun onForegroundChanged(foreground: Boolean) {
        inForeground = foreground
        syncHeartRate()
    }

    /**
     * Starts or stops the sensor to match the app being on screen. Also called when the sensor permission is
     * granted, because that answer arrives after the screen has already started.
     */
    fun syncHeartRate() {
        if (inForeground) heartRateManager.startListening() else heartRateManager.stopListening()
    }

    fun completeSet() {
        vibrateClick()
        // a stopwatch still counting this set is stopped by Done, and the phone keeps the time it counted
        if (_workoutState.value.timerRunning) {
            stopLocalTimer()
            _workoutState.value = _workoutState.value.copy(timerRunning = false, timerStartedAtWall = 0L, timerTargetSec = 0)
        }
        sendMessage(WearPaths.ACTION_COMPLETE_SET, ByteArray(0))
    }

    fun adjustWeight(deltaUnits: Double) {
        vibrateClick()
        val current = _workoutState.value
        val displayStr = steppedWeightText(current.weightDisplay, deltaUnits, current.trackType == "bodyweight_reps")
        _workoutState.value = current.copy(weightDisplay = displayStr, isWeightSuggested = false)

        val req = WearJson.encodeToString(AdjustWeightRequest(deltaUnits)).toByteArray()
        sendMessage(WearPaths.ACTION_ADJUST_WEIGHT, req)
    }

    fun cycleSetType() {
        vibrateClick()
        val current = _workoutState.value
        val nextType = when (current.setType) {
            "normal" -> "warmup"
            "warmup" -> "drop"
            "drop" -> "failure"
            else -> "normal"
        }
        val nextLabel = when (nextType) {
            "warmup" -> "Warm-up set"
            "drop" -> "Drop set"
            "failure" -> "To failure"
            else -> "Working set"
        }
        _workoutState.value = current.copy(setType = nextType, setLabel = nextLabel)
        sendMessage(WearPaths.ACTION_CYCLE_SET_TYPE, ByteArray(0))
    }

    fun addSet() {
        vibrateClick()
        sendMessage(WearPaths.ACTION_ADD_SET, ByteArray(0))
    }

    fun finishWorkout() {
        vibrateClick()
        restJob?.cancel()
        sendMessage(WearPaths.ACTION_FINISH_WORKOUT, ByteArray(0))
    }

    fun adjustReps(delta: Int) {
        vibrateClick()
        val current = _workoutState.value
        if (current.trackType == "duration") {
            val newSec = (current.durationSec + delta).coerceAtLeast(0)
            _workoutState.value = current.copy(durationSec = newSec, isRepsSuggested = false)
        } else {
            val newReps = (current.reps + delta).coerceAtLeast(0)
            _workoutState.value = current.copy(reps = newReps, isRepsSuggested = false)
        }
        val req = WearJson.encodeToString(AdjustRepsRequest(delta)).toByteArray()
        sendMessage(WearPaths.ACTION_ADJUST_REPS, req)
    }

    /** Starts the stopwatch of the timed set shown; the count begins here at once and the phone confirms it. */
    fun startTimer() {
        vibrateClick()
        val current = _workoutState.value
        if (current.trackType != "duration" || current.timerRunning) return
        val now = System.currentTimeMillis()
        _workoutState.value = current.copy(timerRunning = true, timerStartedAtWall = now, timerTargetSec = current.durationSec)
        startLocalTimer(now)
        sendMessage(WearPaths.ACTION_START_TIMER, ByteArray(0))
    }

    /** Stops it; the time it counted goes into the set (the phone does that, the watch shows it straight away). */
    fun stopTimer() {
        vibrateClick()
        val current = _workoutState.value
        if (!current.timerRunning) return
        val counted = timerSeconds(current.timerStartedAtWall, System.currentTimeMillis())
        stopLocalTimer()
        _workoutState.value = current.copy(
            timerRunning = false, timerStartedAtWall = 0L, timerTargetSec = 0,
            durationSec = if (counted > 0) counted else current.durationSec, isRepsSuggested = current.isRepsSuggested && counted == 0,
        )
        sendMessage(WearPaths.ACTION_STOP_TIMER, ByteArray(0))
    }

    fun skipRest() {
        vibrateClick()
        restJob?.cancel()
        _workoutState.value = _workoutState.value.copy(isResting = false)
        sendMessage(WearPaths.ACTION_SKIP_REST, ByteArray(0))
    }

    fun adjustRest(deltaSec: Int) {
        vibrateClick()
        val req = WearJson.encodeToString(AdjustRestRequest(deltaSec)).toByteArray()
        sendMessage(WearPaths.ACTION_ADJUST_REST, req)
    }

    private fun sendMessage(path: String, data: ByteArray) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val nodes = nodeClient.connectedNodes.awaitTask()
                for (node in nodes) {
                    messageClient.sendMessage(node.id, path, data).awaitTask()
                }
            } catch (_: Exception) {}
        }
    }

    fun vibrate() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getApplication<Application>().getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getApplication<Application>().getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.takeIf { it.hasVibrator() }?.vibrate(
            VibrationEffect.createWaveform(longArrayOf(0, 200, 120, 200, 120, 400), -1)
        )
    }

    private fun vibrateClick() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getApplication<Application>().getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getApplication<Application>().getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.takeIf { it.hasVibrator() }?.vibrate(
            VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE)
        )
    }

    override fun onCleared() {
        dataClient.removeListener(this)
        heartRateManager.stopListening()
        restJob?.cancel()
        timerJob?.cancel()
        super.onCleared()
    }
}
