package com.naryzach.ironlog.domain

object OneRepMax {
    /** Highest rep count we trust for an estimate - beyond this the formulas drift badly. */
    const val MAX_RELIABLE_REPS = 15

    /** Epley formula. A single is its own 1RM. */
    fun epley(weight: Double, reps: Int): Double =
        if (reps <= 1) weight else weight * (1.0 + reps / 30.0)

    /** Estimated one-rep max, or null if the set is not usable (no weight, no reps, or too many reps). */
    fun estimate(weight: Double, reps: Int): Double? =
        if (weight > 0.0 && reps in 1..MAX_RELIABLE_REPS) epley(weight, reps) else null

    /** Weight you could lift for [reps] given a known 1RM. */
    fun weightForReps(oneRepMax: Double, reps: Int): Double =
        if (reps <= 1) oneRepMax else oneRepMax / (1.0 + reps / 30.0)
}
