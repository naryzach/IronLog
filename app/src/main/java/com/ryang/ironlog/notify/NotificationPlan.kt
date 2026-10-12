package com.ryang.ironlog.notify

/** What the "up next" line of the notification is about. */
data class UpNext(val exercise: String, val equipment: String?, val setNumber: Int, val setCount: Int, val suggestion: String?)

/** Everything the notification shows, decided without touching Android so it can be tested. */
data class NotificationPlan(
    val title: String,
    val text: String,
    /** Time the chronometer counts from (elapsed) or to (rest countdown), in wall-clock millis. */
    val chronometerMs: Long,
    val countDown: Boolean,
    val canCompleteSet: Boolean,
    val canSkipRest: Boolean,
)

object NotificationPlanner {
    /**
     * @param restEndsAt wall-clock time the rest timer finishes, or null when not resting
     * @param showRest the "show rest time" setting
     */
    fun plan(workoutName: String, startedAt: Long, next: UpNext?, restEndsAt: Long?, showRest: Boolean): NotificationPlan {
        val line = when {
            next == null -> "All sets done - tap to finish"
            else -> buildString {
                append(next.exercise)
                if (!next.equipment.isNullOrBlank()) append(" (").append(next.equipment).append(")")
                append(" · set ").append(next.setNumber).append(" of ").append(next.setCount)
                if (!next.suggestion.isNullOrBlank()) append(" · ").append(next.suggestion)
            }
        }
        val resting = showRest && restEndsAt != null
        return if (resting) {
            NotificationPlan(
                title = "Rest", text = if (next == null) line else "Up next: $line",
                chronometerMs = restEndsAt!!, countDown = true, canCompleteSet = next != null, canSkipRest = true,
            )
        } else {
            NotificationPlan(
                title = workoutName.ifBlank { "Workout" }, text = line,
                chronometerMs = startedAt, countDown = false, canCompleteSet = next != null, canSkipRest = false,
            )
        }
    }
}
