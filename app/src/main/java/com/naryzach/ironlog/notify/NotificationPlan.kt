package com.naryzach.ironlog.notify

/** What the "up next" set is about. [suggestion] is the weight and reps to aim for, already formatted ("225 lb × 6"). */
data class UpNext(val exercise: String, val equipment: String?, val setNumber: Int, val setCount: Int, val suggestion: String?)

/**
 * Everything the notification shows, decided without touching Android so it can be tested.
 *
 * Collapsed it is two short lines: the exercise ([title]) and its weight and reps ([text]). Pulled open it shows the
 * workout's name ([bigTitle]) and the rest ([bigText]). The only clock is the rest countdown ([restEndsAt]), and only
 * while resting.
 */
data class NotificationPlan(
    val title: String,
    val text: String,
    val bigTitle: String,
    val bigText: String,
    /** Wall-clock time the rest finishes, shown as a countdown in the notification header; null = no clock. */
    val restEndsAt: Long?,
    val canCompleteSet: Boolean,
    val canSkipRest: Boolean,
)

object NotificationPlanner {
    /**
     * @param startedLabel when the workout began, already formatted ("4:25 PM")
     * @param restEndsAt wall-clock time the rest timer finishes, or null when not resting
     * @param showRest the "show rest time" setting
     */
    fun plan(workoutName: String, startedLabel: String, next: UpNext?, restEndsAt: Long?, showRest: Boolean): NotificationPlan {
        val workout = workoutName.ifBlank { "Workout" }
        val resting = showRest && restEndsAt != null
        val clock = if (resting) restEndsAt else null

        if (next == null) {
            return NotificationPlan(
                title = "All sets done", text = "Tap to finish",
                bigTitle = workout, bigText = "All sets done - tap to finish the workout\nStarted $startedLabel",
                restEndsAt = clock, canCompleteSet = false, canSkipRest = resting,
            )
        }
        val setLine = "Set ${next.setNumber} of ${next.setCount}"
        val exercise = if (next.equipment.isNullOrBlank()) next.exercise else "${next.exercise} · ${next.equipment}"
        val body = buildList {
            if (resting) add("Resting - up next:")
            add(exercise)
            next.suggestion?.takeIf { it.isNotBlank() }?.let { add(it) }
            add(setLine)
            add("Started $startedLabel")
        }.joinToString("\n")
        return NotificationPlan(
            title = next.exercise,
            // one short line, so it never wraps; with nothing to suggest it says which set is next
            text = next.suggestion?.takeIf { it.isNotBlank() } ?: setLine,
            bigTitle = workout, bigText = body,
            restEndsAt = clock, canCompleteSet = true, canSkipRest = resting,
        )
    }
}
