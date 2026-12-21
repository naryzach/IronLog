package com.naryzach.ironlog.wear

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.naryzach.ironlog.wear.protocol.WearJson
import com.naryzach.ironlog.wear.protocol.WearPaths
import com.naryzach.ironlog.wear.protocol.WearWorkoutState
import kotlinx.serialization.encodeToString

/**
 * SCREENSHOT/TEST HARNESS ONLY. It is compiled into the watch DEBUG build by screenshots.init.gradle and is never part
 * of the project's own sources or of a release build. It stands in for the phone: it puts the same DataItem that
 * WearSyncManager publishes, filled with invented training data, so every watch screen can be shown without a phone.
 *
 *   adb shell am broadcast -n <package>/com.naryzach.ironlog.wear.HarnessReceiver --es kind bench
 *
 * kinds: bench, rest (--ei sec N), ohp, squat, pullup, plank, done, idle, and full (the most crowded set screen,
 * for checking the layout; not a store screenshot). Also, for checking the layout: steps (bench with the step-size
 * label), plank-steps and timing (a plank with a stopwatch 23 s in, aiming for 60).
 */
class HarnessReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra("kind") ?: "bench"
        val now = System.currentTimeMillis()

        val bench = lifting("Bench Press", "Barbell", setNumber = 3, totalSets = 4, weight = "185", reps = 6, previous = "180 lb × 6")
        val state = when (kind) {
            "idle" -> WearWorkoutState(hasActiveWorkout = false)
            "done" -> WearWorkoutState(
                hasActiveWorkout = true, workoutId = "demo", workoutName = "Push Day", isAllDone = true,
                completedSets = 14, workoutTotalSets = 14,
            )
            "full" -> lifting("Incline Dumbbell Bench Press", "Dumbbell", setNumber = 1, totalSets = 6, weight = "185", reps = 12, previous = "180 lb × 12")
                .copy(
                    setType = "warmup", setLabel = "Warm-up 1 of 3", supersetLabel = "Superset 1 of 2",
                    notes = "Keep elbows tucked and pause one second on the chest every rep",
                )
            "rest" -> {
                val sec = intent.getIntExtra("sec", 120)
                bench.copy(
                    isResting = true,
                    restTotalSec = 120,
                    restRemainingSec = sec,
                    restEndsAtWall = now + sec * 1000L,
                    upNextSummary = "Set 4 of 4 · Bench Press · 185 lb × 6",
                )
            }
            "ohp" -> lifting("Overhead Press", "Barbell", setNumber = 2, totalSets = 3, weight = "95", reps = 8, previous = "95 lb × 7")
            "squat" -> lifting("Back Squat", "Barbell", setNumber = 4, totalSets = 5, weight = "225", reps = 5, previous = "220 lb × 5")
            "pullup" -> lifting("Pull Up", "Bodyweight", setNumber = 2, totalSets = 4, weight = "BW", reps = 10, previous = "BW × 9")
                .copy(trackType = "bodyweight_reps", unitLabel = "+ lb", weightKg = 0.0)
            "plank" -> plank()
            // the phone's step sizes and a running stopwatch: for checking the layout, not store screenshots
            "steps" -> bench.copy(weightSteps = listOf(5.0, 2.5, 1.0))
            "plank-steps" -> plank().copy(secondSteps = listOf(5, 1))
            "timing" -> plank().copy(
                secondSteps = listOf(5, 1), timerRunning = true, timerStartedAtWall = now - 23_000L, timerTargetSec = 60,
            )
            else -> bench
        }

        val request = PutDataMapRequest.create(WearPaths.DATA_ACTIVE_WORKOUT).apply {
            dataMap.putString("state", WearJson.encodeToString(state))
            dataMap.putLong("timestamp", now)
        }
        Wearable.getDataClient(context).putDataItem(request.asPutDataRequest().setUrgent())
            .addOnCompleteListener { Log.i("Harness", "put kind=$kind ok=${it.isSuccessful} err=${it.exception}") }
    }

    private fun plank() = lifting("Plank", "Bodyweight", setNumber = 3, totalSets = 3, weight = "0", reps = 0, previous = "55s")
        .copy(trackType = "duration", durationSec = 60, unitLabel = "")

    private fun lifting(name: String, equipment: String, setNumber: Int, totalSets: Int, weight: String, reps: Int, previous: String) =
        WearWorkoutState(
            hasActiveWorkout = true,
            workoutId = "demo",
            workoutName = "Push Day",
            exerciseId = name.lowercase().replace(' ', '_'),
            exerciseName = name,
            equipmentLabel = equipment,
            setIndex = setNumber - 1,
            totalSets = totalSets,
            setLabel = "Set $setNumber of $totalSets",
            completedSets = 6,
            workoutTotalSets = 14,
            weightKg = (weight.toDoubleOrNull() ?: 0.0) / 2.2046,
            weightDisplay = weight,
            weightStep = 5.0,
            reps = reps,
            unitLabel = "lb",
            previousSummary = previous,
        )
}
