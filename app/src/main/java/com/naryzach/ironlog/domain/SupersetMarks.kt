package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.db.WorkoutExerciseFull

/**
 * How one exercise is marked when it is part of a superset: it is number [position] of [size], and the superset
 * is drawn in color [slot] (see `supersetColor`).
 */
data class SupersetMark(val position: Int, val size: Int, val slot: Int)

/**
 * Marks for every exercise of a workout, a routine or a finished workout's summary, so they all look alike.
 * Supersets take the colors in turn - the first is slot 0, the next slot 1, and so on around - so two supersets
 * that sit back to back never share a color.
 */
object SupersetMarks {
    /** How many different colors there are before they start to repeat. */
    const val SLOTS = 6

    /**
     * One entry per position of [ids] (the superset id of each exercise in order, null for a normal one): the
     * exercise's mark, or null when it is not in a real superset. Same rule as [RoutineSupersets] and [Supersets]:
     * only neighbors that share an id count, so a leftover id on a lone exercise is ignored.
     */
    fun of(ids: List<String?>): List<SupersetMark?> {
        val out = arrayOfNulls<SupersetMark>(ids.size)
        RoutineSupersets.runs(ids).forEachIndexed { n, run ->
            for (i in run) out[i] = SupersetMark(position = i - run.first + 1, size = run.last - run.first + 1, slot = n % SLOTS)
        }
        return out.toList()
    }

    /** [of] for workout entries, which must be in workout order. */
    fun ofEntries(entries: List<WorkoutExerciseFull>): List<SupersetMark?> = of(entries.map { it.entry.supersetId })
}
