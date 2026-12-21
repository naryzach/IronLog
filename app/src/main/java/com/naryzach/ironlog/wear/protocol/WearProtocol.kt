package com.naryzach.ironlog.wear.protocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The phone and the watch update separately, so either side may be a version ahead. Fields the other side doesn't
 * know yet are skipped instead of making the whole message fail to decode.
 */
val WearJson = Json { ignoreUnknownKeys = true }

object WearPaths {
    const val CAPABILITY_PHONE = "ironlog_phone_app"
    const val CAPABILITY_WEAR = "ironlog_wear_app"

    const val DATA_ACTIVE_WORKOUT = "/ironlog/active_workout"

    const val ACTION_COMPLETE_SET = "/ironlog/action/complete_set"
    const val ACTION_ADJUST_WEIGHT = "/ironlog/action/adjust_weight"
    const val ACTION_ADJUST_REPS = "/ironlog/action/adjust_reps"
    const val ACTION_SKIP_REST = "/ironlog/action/skip_rest"
    const val ACTION_ADJUST_REST = "/ironlog/action/adjust_rest"
    const val ACTION_CYCLE_SET_TYPE = "/ironlog/action/cycle_set_type"
    const val ACTION_ADD_SET = "/ironlog/action/add_set"
    const val ACTION_FINISH_WORKOUT = "/ironlog/action/finish_workout"
    const val ACTION_START_TIMER = "/ironlog/action/start_timer"
    const val ACTION_STOP_TIMER = "/ironlog/action/stop_timer"
    const val SENSOR_HEART_RATE = "/ironlog/sensor/heart_rate"
}

@Serializable
data class WearWorkoutState(
    val hasActiveWorkout: Boolean = false,
    val workoutId: String? = null,
    val workoutName: String = "",
    val exerciseId: String = "",
    val exerciseName: String = "",
    val equipmentLabel: String = "",
    val trackType: String = "weight_reps", // "weight_reps", "bodyweight_reps", "duration"
    val setType: String = "normal", // "normal", "warmup", "drop", "failure"
    val setLabel: String = "",
    val supersetLabel: String? = null,
    val notes: String = "",
    val setIndex: Int = 0,
    val totalSets: Int = 0,
    val completedSets: Int = 0,
    val workoutTotalSets: Int = 0,
    val weightKg: Double = 0.0,
    val weightDisplay: String = "0",
    val weightStep: Double = 5.0,
    val reps: Int = 0,
    val durationSec: Int = 0,
    val unitLabel: String = "lb",
    val isWeightSuggested: Boolean = false,
    val isRepsSuggested: Boolean = false,
    val previousSummary: String? = null,
    val upNextSummary: String? = null,
    val isResting: Boolean = false,
    /** Only a snapshot from when it was sent; the watch counts down from [restEndsAtWall] itself. */
    val restRemainingSec: Int = 0,
    val restTotalSec: Int = 0,
    val restEndsAtWall: Long = 0L,
    val isAllDone: Boolean = false,
    /** What the weight +/- buttons go by, first to start with (the phone's setting); empty from an older phone, then [weightStep] is the only size. */
    val weightSteps: List<Double> = emptyList(),
    /** The same for the seconds of a timed set; empty from an older phone. */
    val secondSteps: List<Int> = emptyList(),
    /** A stopwatch is counting the timed set shown. Like the rest, the watch counts on from [timerStartedAtWall] itself. */
    val timerRunning: Boolean = false,
    val timerStartedAtWall: Long = 0L,
    /** The time to beat while timing (last time's seconds), 0 for none. */
    val timerTargetSec: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class AdjustWeightRequest(
    val deltaUnits: Double
)

@Serializable
data class AdjustRepsRequest(
    val delta: Int
)

@Serializable
data class AdjustRestRequest(
    val deltaSec: Int
)

@Serializable
data class HeartRateReading(
    val bpm: Int,
    val timestamp: Long = System.currentTimeMillis()
)
