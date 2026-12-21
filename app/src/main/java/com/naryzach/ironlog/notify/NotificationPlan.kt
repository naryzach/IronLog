package com.naryzach.ironlog.notify

/**
 * What the "up next" set is about. [suggestion] is the weight and reps to aim for, already formatted ("225 lb × 6").
 * [timed] is a hold (plank, carry): the notification then offers to time it.
 */
data class UpNext(
    val exercise: String, val equipment: String?, val setNumber: Int, val setCount: Int, val suggestion: String?,
    val timed: Boolean = false,
)

/**
 * Everything the notification shows, decided without touching Android so it can be tested.
 *
 * Collapsed it is two short lines: the exercise ([title]) and, under it, [text]: its weight and reps with the set count
 * in parentheticals - or, while a timed set is being timed or a rest is running, that clock in the same place.
 * Pulled open it shows the workout's name and total time ([bigTitle], always) and the up-next details ([bigText]).
 */
data class NotificationPlan(
    val title: String,
    val text: String,
    val bigTitle: String,
    val bigText: String,
    val subText: String? = null,
    /** Wall-clock time the rest finishes; null = not resting (or the rest is hidden by its setting). */
    val restEndsAt: Long?,
    val canCompleteSet: Boolean,
    val canSkipRest: Boolean,
    /** A timed set's stopwatch is running: [text] and [bigText] carry its count, which is stale a second later. */
    val timing: Boolean = false,
    /** The set up next is a hold and nothing is being timed: offer "Start timer". */
    val canStartTimer: Boolean = false,
)

object NotificationPlanner {
    /**
     * The workout's elapsed time in whole minutes: "0m", "34m", "1h 5m". Whole minutes on purpose - a label that
     * changes every second would mean re-posting the notification every second for the whole workout.
     */
    fun elapsedLabel(elapsedMs: Long): String {
        val minutes = (elapsedMs.coerceAtLeast(0L) / 60_000L).toInt()
        return if (minutes < 60) "${minutes}m" else "${minutes / 60}h ${minutes % 60}m"
    }

    /** How long until [elapsedLabel] next changes, i.e. until the workout's next whole minute. Always 1..60000 ms. */
    fun millisToNextMinute(elapsedMs: Long): Long = 60_000L - (elapsedMs.coerceAtLeast(0L) % 60_000L)

    /**
     * A stopwatch reading: "0:23 / 1:00" (the count out of the time to beat), or just "0:23" when there is none.
     * Under an hour it is m:ss, beyond that h:mm:ss.
     */
    fun timerLabel(seconds: Int, targetSec: Int): String =
        if (targetSec > 0) "${clockLabel(seconds)} / ${clockLabel(targetSec)}" else clockLabel(seconds)

    /** A number of seconds as a clock: "0:07", "1:23", "1:02:03". */
    fun clockLabel(totalSec: Int): String {
        val t = totalSec.coerceAtLeast(0)
        val s = (t % 60).toString().padStart(2, '0')
        return if (t < 3600) "${t / 60}:$s" else "${t / 3600}:${(t % 3600 / 60).toString().padStart(2, '0')}:$s"
    }

    /**
     * @param elapsedLabel elapsed time of the workout ("34m" or "1h 5m"), see [elapsedLabel]; always in the expanded title
     * @param restEndsAt wall-clock time the rest timer finishes, or null when not resting
     * @param showRest the "show rest time" setting
     * @param timer the reading of a running set stopwatch ([timerLabel]); it takes the weight-and-reps line while it runs
     * @param rest the rest time left ([clockLabel]); it takes that line while resting, unless a stopwatch is running
     */
    fun plan(
        workoutName: String, elapsedLabel: String, next: UpNext?, restEndsAt: Long?, showRest: Boolean,
        timer: String? = null, rest: String? = null,
    ): NotificationPlan {
        val workout = workoutName.ifBlank { "Workout" }
        val resting = showRest && restEndsAt != null
        val clock = if (resting) restEndsAt else null
        val elapsed = elapsedLabel.takeIf { it.isNotBlank() }
        val bigTitleText = if (elapsed != null) "$workout · $elapsed" else workout
        val timing = !timer.isNullOrBlank()
        val restLine = if (resting && !rest.isNullOrBlank()) "Rest $rest" else null

        if (next == null) {
            return NotificationPlan(
                title = "All sets done", text = if (restLine != null) "$restLine · tap to finish" else "Tap to finish",
                bigTitle = bigTitleText, bigText = "All sets done - tap to finish the workout",
                subText = null,
                restEndsAt = clock, canCompleteSet = false, canSkipRest = resting, timing = timing,
            )
        }
        val setLine = "Set ${next.setNumber} of ${next.setCount}"
        val setParenthetical = "(set ${next.setNumber} of ${next.setCount})"
        val exercise = if (next.equipment.isNullOrBlank()) next.exercise else "${next.exercise} · ${next.equipment}"
        // A rest is announced on a line of its own at the top, which tells it apart from an exercise. A held set's
        // stopwatch is not a separate thing, so it takes the weight-and-reps line and moves nothing: starting or
        // stopping it never shifts the other lines. (A timed set with nothing to suggest still has that line, so a
        // first-ever hold doesn't shift either when its timer starts.)
        val suggestion = next.suggestion?.takeIf { it.isNotBlank() }
        val detail = when {
            timing -> timer // the aim is already in the count, so last time's seconds would only repeat it
            else -> suggestion ?: if (next.timed) "Not timed yet" else null
        }
        val body = buildList {
            if (resting && !timing) add(if (rest.isNullOrBlank()) "Resting - up next:" else "Resting $rest - up next:")
            add(exercise)
            detail?.let { add(it) }
            add(setLine)
        }.joinToString("\n")
        return NotificationPlan(
            title = next.exercise,
            // collapsed: the live clock if there is one, else weight x reps; then (set # of #)
            text = when {
                timing -> "$timer $setParenthetical"
                restLine != null -> "$restLine $setParenthetical"
                suggestion != null -> "$suggestion $setParenthetical"
                else -> setParenthetical
            },
            bigTitle = bigTitleText,
            bigText = body,
            subText = null,
            restEndsAt = clock, canCompleteSet = true, canSkipRest = resting, timing = timing,
            canStartTimer = next.timed && !timing,
        )
    }
}
