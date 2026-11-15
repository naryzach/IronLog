package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.db.SetEntity

/**
 * Sets start out empty. What a blank set shows as faint placeholder text - and what it takes when you tick it
 * without typing anything - comes from here.
 */
object SetFill {
    /** True when nothing has been entered for the set. */
    fun isBlank(set: SetEntity): Boolean = set.weightKg == 0.0 && set.reps == 0 && set.durationSec == 0

    private fun hasData(set: SetEntity): Boolean = set.weightKg > 0.0 || set.reps > 0 || set.durationSec > 0

    /**
     * Finds the corresponding completed set from last time for the set at [index] of [sets]:
     * - A warm-up set matches the corresponding previous warm-up set by warm-up order (or null if none/not done).
     * - A working set (normal, drop, failure) matches the corresponding previous working set by working order (or null if beyond previous count).
     */
    fun previousSet(index: Int, sets: List<SetEntity>, previous: List<SetEntity>): SetEntity? {
        val mine = sets.getOrNull(index) ?: return null
        return if (mine.type == SetType.WARMUP) {
            val warmupIndex = sets.take(index).count { it.type == SetType.WARMUP }
            val prevWarmups = previous.filter { it.type == SetType.WARMUP }
            prevWarmups.getOrNull(warmupIndex)
        } else {
            val workingIndex = sets.take(index).count { it.type != SetType.WARMUP }
            val prevWorking = previous.filter { it.type != SetType.WARMUP }
            prevWorking.getOrNull(workingIndex)
        }
    }

    /**
     * The set whose numbers the set at [index] of [sets] should suggest:
     * - For a warm-up set: the matching previous warm-up set; if none last time, the nearest earlier warm-up
     *   with data in this workout; else null (blank). A warm-up NEVER suggests working set numbers.
     * - For a working set: the matching previous working set; if beyond last time's count, last time's
     *   final working set (preferring a previous drop/failure set if this set is of that type), else
     *   the nearest earlier working set in this workout with data; else null.
     */
    fun placeholder(index: Int, sets: List<SetEntity>, previous: List<SetEntity>): SetEntity? {
        val mine = sets.getOrNull(index) ?: return null
        val exact = previousSet(index, sets, previous)
        if (exact != null) return exact

        return if (mine.type == SetType.WARMUP) {
            // Never suggest working set numbers for a warmup set!
            sets.take(index).lastOrNull { hasData(it) && it.type == SetType.WARMUP }
        } else {
            val prevWorking = previous.filter { it.type != SetType.WARMUP }
            if (mine.type == SetType.DROP) {
                prevWorking.lastOrNull { it.type == SetType.DROP }?.let { return it }
            }
            if (mine.type == SetType.FAILURE) {
                prevWorking.lastOrNull { it.type == SetType.FAILURE }?.let { return it }
            }
            prevWorking.lastOrNull() ?: sets.take(index).lastOrNull { hasData(it) && it.type != SetType.WARMUP }
        }
    }

    /** [set] with the numbers of [from] copied in for real (weight and reps, or the time), replacing whatever was there. */
    fun take(set: SetEntity, from: SetEntity, track: TrackType?): SetEntity =
        if (track == TrackType.DURATION) set.copy(durationSec = from.durationSec) else set.copy(weightKg = from.weightKg, reps = from.reps)

    /** [set] with every empty field taken from [placeholder]; fields you typed are left alone. */
    fun fill(set: SetEntity, placeholder: SetEntity?, track: TrackType?): SetEntity {
        if (placeholder == null) return set
        return if (track == TrackType.DURATION) {
            if (set.durationSec == 0) set.copy(durationSec = placeholder.durationSec) else set
        } else {
            var s = set
            if (s.reps == 0) s = s.copy(reps = placeholder.reps)
            if (s.weightKg == 0.0) s = s.copy(weightKg = placeholder.weightKg)
            s
        }
    }
}
