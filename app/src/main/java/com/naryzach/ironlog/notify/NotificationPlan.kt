package com.naryzach.ironlog.notify

/** What the "up next" set is about. [suggestion] is the weight and reps to aim for, already formatted ("225 lb × 6"). */
data class UpNext(val exercise: String, val equipment: String?, val setNumber: Int, val setCount: Int, val suggestion: String?)

/**
 * Everything the notification shows, decided without touching Android so it can be tested.
 *
 * Collapsed it is two short lines: the exercise ([title]) and its weight and reps with set count in parentheticals ([text]).
 * Pulled open it shows the workout's name ([bigTitle]) and the up-next details ([bigText]).
 * Small header font next to app name shows elapsed time ([subText]).
 */
data class NotificationPlan(
    val title: String,
    val text: String,
    val bigTitle: String,
    val bigText: String,
    val subText: String? = null,
    /** Wall-clock time the rest finishes, shown as a countdown in the notification header; null = no clock. */
    val restEndsAt: Long?,
    val canCompleteSet: Boolean,
    val canSkipRest: Boolean,
)

object NotificationPlanner {
    /**
     * @param elapsedLabel elapsed time of the workout ("34m" or "1h 5m")
     * @param restEndsAt wall-clock time the rest timer finishes, or null when not resting
     * @param showRest the "show rest time" setting
     */
    fun plan(workoutName: String, elapsedLabel: String, next: UpNext?, restEndsAt: Long?, showRest: Boolean): NotificationPlan {
        val workout = workoutName.ifBlank { "Workout" }
        val resting = showRest && restEndsAt != null
        val clock = if (resting) restEndsAt else null
        val elapsed = elapsedLabel.takeIf { it.isNotBlank() }
        val bigTitleText = if (!elapsed.isNullOrBlank()) "$workout · $elapsed" else workout

        if (next == null) {
            return NotificationPlan(
                title = "All sets done", text = "Tap to finish",
                bigTitle = bigTitleText, bigText = "All sets done - tap to finish the workout",
                subText = null,
                restEndsAt = clock, canCompleteSet = false, canSkipRest = resting,
            )
        }
        val setLine = "Set ${next.setNumber} of ${next.setCount}"
        val setParenthetical = "(set ${next.setNumber} of ${next.setCount})"
        val exercise = if (next.equipment.isNullOrBlank()) next.exercise else "${next.exercise} · ${next.equipment}"
        val body = buildList {
            if (resting) add("Resting - up next:")
            add(exercise)
            next.suggestion?.takeIf { it.isNotBlank() }?.let { add(it) }
            add(setLine)
        }.joinToString("\n")
        return NotificationPlan(
            title = next.exercise,
            // collapsed mode: weight x reps (set # of #)
            text = if (!next.suggestion.isNullOrBlank()) "${next.suggestion} $setParenthetical" else setParenthetical,
            bigTitle = bigTitleText,
            bigText = body,
            subText = null,
            restEndsAt = clock, canCompleteSet = true, canSkipRest = resting,
        )
    }
}
