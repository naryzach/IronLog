package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.db.WorkoutExerciseFull

/**
 * Supersets: exercises that share a `supersetId` and sit next to each other in the workout are done back to back
 * (A set 1, B set 1, rest, A set 2, B set 2, rest ...). A group that has dropped to a single exercise, or whose
 * members are no longer next to each other, is not a superset any more.
 */
object Supersets {
    /** The supersets in [entries] (which must be in workout order): each a run of two or more neighbours. */
    fun runs(entries: List<WorkoutExerciseFull>): List<List<WorkoutExerciseFull>> {
        val out = ArrayList<List<WorkoutExerciseFull>>()
        var i = 0
        while (i < entries.size) {
            val id = entries[i].entry.supersetId
            var j = i + 1
            if (id != null) while (j < entries.size && entries[j].entry.supersetId == id) j++
            if (id != null && j - i >= 2) out.add(entries.subList(i, j).toList())
            i = j
        }
        return out
    }

    /** The superset [entryId] belongs to, or null. */
    fun runOf(entries: List<WorkoutExerciseFull>, entryId: String): List<WorkoutExerciseFull>? =
        runs(entries).firstOrNull { run -> run.any { it.entry.id == entryId } }

    /** Entries that carry a superset id but are not really in a superset, so the id should be cleared. */
    fun orphans(entries: List<WorkoutExerciseFull>): List<WorkoutExerciseFull> {
        val inRun = runs(entries).flatten().mapTo(HashSet()) { it.entry.id }
        return entries.filter { it.entry.supersetId != null && it.entry.id !in inRun }
    }

    private fun done(e: WorkoutExerciseFull) = e.sets.count { it.completed }

    /** Which exercise of the superset to log next: whoever has the fewest sets done, earliest first. Null when all are finished. */
    fun next(run: List<WorkoutExerciseFull>): WorkoutExerciseFull? =
        run.filter { e -> e.sets.any { !it.completed } }.minWithOrNull(compareBy({ done(it) }, { run.indexOf(it) }))

    /**
     * True when [entry] has just finished a set that completes a round of its superset - every other exercise has
     * done at least as many sets - which is when the rest timer should start. [run] is the state after the tick.
     */
    fun roundComplete(run: List<WorkoutExerciseFull>, entryId: String): Boolean {
        val mine = run.firstOrNull { it.entry.id == entryId } ?: return true
        val n = done(mine)
        return run.filter { it.entry.id != entryId }.none { other -> done(other) < minOf(n, other.sets.size) }
    }
}
