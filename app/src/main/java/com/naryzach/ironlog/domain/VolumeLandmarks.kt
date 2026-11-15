package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.settings.VolumeSortOrder

/**
 * Evidence-based weekly set volume landmarks per muscle group:
 * - [mev]: Minimum Effective Volume (maintenance-to-growth threshold)
 * - [mavLow]..[mavHigh]: Maximum Adaptive Volume (sweet-spot hypertrophy range)
 * - [mrv]: Maximum Recoverable Volume (upper sustainable weekly limit)
 */
data class VolumeLandmark(
    val muscle: Muscle,
    val mev: Int,
    val mavLow: Int,
    val mavHigh: Int,
    val mrv: Int,
) {
    init {
        require(mev in 1 until mavLow) { "Invalid MEV/MAV_low for $muscle" }
        require(mavLow < mavHigh && mavHigh < mrv) { "Invalid MAV/MRV ordering for $muscle" }
    }
}

enum class VolumeZone(val label: String) {
    BELOW_MEV("Below MEV"),
    MEV_TO_MAV("MEV–MAV"),
    MAV_OPTIMAL("In MAV"),
    HIGH_MAV("MAV–MRV"),
    OVER_MRV("Over MRV"),
}

object VolumeLandmarks {
    val all: Map<Muscle, VolumeLandmark> = listOf(
        VolumeLandmark(Muscle.CHEST, mev = 8, mavLow = 12, mavHigh = 20, mrv = 22),
        VolumeLandmark(Muscle.LATS, mev = 8, mavLow = 14, mavHigh = 22, mrv = 25),
        VolumeLandmark(Muscle.UPPER_BACK, mev = 8, mavLow = 14, mavHigh = 22, mrv = 25),
        VolumeLandmark(Muscle.TRAPS, mev = 4, mavLow = 10, mavHigh = 16, mrv = 22),
        VolumeLandmark(Muscle.LOWER_BACK, mev = 2, mavLow = 4, mavHigh = 8, mrv = 12),
        VolumeLandmark(Muscle.FRONT_DELTS, mev = 4, mavLow = 6, mavHigh = 12, mrv = 16),
        VolumeLandmark(Muscle.SIDE_DELTS, mev = 8, mavLow = 16, mavHigh = 22, mrv = 26),
        VolumeLandmark(Muscle.REAR_DELTS, mev = 6, mavLow = 12, mavHigh = 18, mrv = 24),
        VolumeLandmark(Muscle.BICEPS, mev = 8, mavLow = 14, mavHigh = 20, mrv = 26),
        VolumeLandmark(Muscle.TRICEPS, mev = 6, mavLow = 10, mavHigh = 16, mrv = 20),
        VolumeLandmark(Muscle.FOREARMS, mev = 4, mavLow = 8, mavHigh = 14, mrv = 20),
        VolumeLandmark(Muscle.ABS, mev = 4, mavLow = 10, mavHigh = 16, mrv = 22),
        VolumeLandmark(Muscle.OBLIQUES, mev = 2, mavLow = 6, mavHigh = 12, mrv = 16),
        VolumeLandmark(Muscle.GLUTES, mev = 4, mavLow = 10, mavHigh = 16, mrv = 20),
        VolumeLandmark(Muscle.QUADS, mev = 8, mavLow = 12, mavHigh = 18, mrv = 22),
        VolumeLandmark(Muscle.HAMSTRINGS, mev = 6, mavLow = 10, mavHigh = 16, mrv = 20),
        VolumeLandmark(Muscle.ADDUCTORS, mev = 4, mavLow = 8, mavHigh = 12, mrv = 16),
        VolumeLandmark(Muscle.ABDUCTORS, mev = 4, mavLow = 8, mavHigh = 14, mrv = 18),
        VolumeLandmark(Muscle.CALVES, mev = 8, mavLow = 12, mavHigh = 16, mrv = 20),
    ).associateBy { it.muscle }

    fun of(muscle: Muscle): VolumeLandmark = all.getValue(muscle)

    fun zoneFor(weeklySets: Double, landmark: VolumeLandmark): VolumeZone = when {
        weeklySets < landmark.mev - 1e-6 -> VolumeZone.BELOW_MEV
        weeklySets < landmark.mavLow - 1e-6 -> VolumeZone.MEV_TO_MAV
        weeklySets <= landmark.mavHigh + 1e-6 -> VolumeZone.MAV_OPTIMAL
        weeklySets <= landmark.mrv + 1e-6 -> VolumeZone.HIGH_MAV
        else -> VolumeZone.OVER_MRV
    }

    private fun classicTier(sets: Double, target: Double): Int = when {
        sets <= 1e-6 -> 0
        sets < target * 0.4 - 1e-6 -> 1
        sets < target - 1e-6 -> 2
        else -> 3
    }

    fun sortMuscles(
        muscleSets: Map<Muscle, Double>,
        order: VolumeSortOrder,
        useLandmarks: Boolean,
        classicTarget: Double = 10.0,
    ): List<Pair<Muscle, Double>> {
        val entries = Muscle.entries.map { m -> m to (muscleSets[m] ?: 0.0) }
        val comparator = when (order) {
            VolumeSortOrder.SETS -> compareByDescending<Pair<Muscle, Double>> { it.second }.thenBy { it.first.label }
            VolumeSortOrder.GROUP -> compareBy<Pair<Muscle, Double>> { it.first.group.ordinal }.thenBy { it.first.ordinal }
            VolumeSortOrder.ZONE -> compareByDescending<Pair<Muscle, Double>> { (m, sets) ->
                if (useLandmarks) zoneFor(sets, of(m)).ordinal else classicTier(sets, classicTarget)
            }.thenByDescending { it.second }.thenBy { it.first.label }
        }
        return entries.sortedWith(comparator)
    }
}
