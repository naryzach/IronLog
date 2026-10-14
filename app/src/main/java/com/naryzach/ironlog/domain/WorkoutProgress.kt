package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseFull

/** The set that is up next in a workout. [index] is its place among the exercise's [setCount] sets (0-based). */
data class NextSet(val entry: WorkoutExerciseFull, val set: SetEntity, val index: Int, val setCount: Int)

object WorkoutProgress {
    /**
     * What to log next: the pinned exercise if it still has sets to do, otherwise the first exercise with an open
     * set - and inside a superset, whichever of its exercises has done the fewest sets. [entries] are in workout order.
     */
    fun next(entries: List<WorkoutExerciseFull>, pinnedId: String? = null): NextSet? {
        val pinned = entries.firstOrNull { it.entry.id == pinnedId && it.sets.any { s -> !s.completed } }
        val firstOpen = entries.firstOrNull { e -> e.sets.any { !it.completed } }
        val current = pinned ?: firstOpen?.let { e -> Supersets.runOf(entries, e.entry.id)?.let { Supersets.next(it) } ?: e } ?: return null
        val ordered = current.orderedSets
        val set = ordered.first { !it.completed }
        return NextSet(current, set, ordered.indexOf(set), ordered.size)
    }
}
