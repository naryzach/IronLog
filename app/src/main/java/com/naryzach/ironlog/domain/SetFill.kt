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
     * The set whose numbers the set at [index] of [sets] should suggest: the same-numbered set from last time,
     * else last time's final set, else (an exercise with no history) the nearest earlier set in this workout.
     */
    fun placeholder(index: Int, sets: List<SetEntity>, previous: List<SetEntity>): SetEntity? {
        previous.getOrNull(index)?.let { return it }
        previous.lastOrNull()?.let { return it }
        val mine = sets.getOrNull(index) ?: return null
        val warmup = mine.type == SetType.WARMUP
        return sets.take(index).lastOrNull { hasData(it) && (it.type == SetType.WARMUP) == warmup }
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
