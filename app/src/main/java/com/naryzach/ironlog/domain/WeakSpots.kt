package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.db.ExerciseEntity

/** The least-worked muscles and one exercise for each, ready to become a routine. */
data class WeakSpotSuggestion(
    val targetMuscles: List<Pair<Muscle, Double>>,
    val exercises: List<Pair<Muscle, ExerciseEntity>>,
)

/** Picks what a "weak spot" workout should contain. Pure logic, so it is tested without a device. */
object WeakSpots {
    /** How many muscles (and so exercises) a suggestion has. */
    const val MAX_MUSCLES = 5

    /**
     * @param muscleSets hard sets per muscle over the period being looked at (missing = none)
     * @param exercises everything that could be suggested (archived ones are ignored)
     * @param loggedCounts how many sets the person has logged per exercise id, ever: what they actually do wins
     * @param target the sets per muscle that count as "enough" for the period
     */
    fun suggest(
        muscleSets: Map<Muscle, Double>,
        exercises: Collection<ExerciseEntity>,
        loggedCounts: Map<String, Int>,
        target: Double,
    ): WeakSpotSuggestion {
        val allRankedAsc = Muscle.entries
            .map { it to (muscleSets[it] ?: 0.0) }
            .sortedWith(compareBy<Pair<Muscle, Double>> { it.second }.thenBy { it.first.ordinal })
        val weakMuscles = allRankedAsc.filter { it.second < target * 0.75 }.take(MAX_MUSCLES).ifEmpty { allRankedAsc.take(MAX_MUSCLES) }
        val weakSet = weakMuscles.map { it.first }.toSet()
        val available = exercises.filter { !it.isArchived }
        val chosenIds = HashSet<String>()
        val chosen = ArrayList<Pair<Muscle, ExerciseEntity>>()

        for ((muscle, _) in weakMuscles) {
            val best = available
                .filter { it.id !in chosenIds && muscle in it.primaryMuscles }
                .map { it to score(it, muscle, weakSet, loggedCounts) }
                // equal scores: alphabetical, so the answer never depends on the order the database returned things in
                .maxWithOrNull(compareBy<Pair<ExerciseEntity, Int>>({ it.second }).thenByDescending { it.first.name })
                ?.first
            if (best != null) {
                chosenIds.add(best.id)
                chosen.add(muscle to best)
            }
        }
        return WeakSpotSuggestion(weakMuscles, chosen)
    }

    /** Higher is a better pick for [muscle]. */
    internal fun score(ex: ExerciseEntity, muscle: Muscle, weakSet: Set<Muscle>, loggedCounts: Map<String, Int>): Int {
        var s = 0
        if (ex.primaryMuscles.firstOrNull() == muscle) s += 50
        s += (loggedCounts[ex.id] ?: 0).coerceAtMost(40) * 2          // what the person already does (up to 80)
        if (ex.isFavorite) s += 15
        if (isCurated(ex)) s += 30                                     // the hand-picked core list beats the big library
        s += equipmentScore(ex.equipment)
        // a movement that also hits another weak muscle is a bonus, but not a reason to pick something obscure
        s += (ex.primaryMuscles + ex.secondaryMuscles).count { it != muscle && it in weakSet }.coerceAtMost(2) * 10
        if (ex.trackType == TrackType.DURATION) s -= 15                // a "3 x 8-12" routine is for lifts, not holds
        if ("stretch" in ex.name.lowercase()) s -= 60
        return s
    }

    /** The hand-picked exercises (plain ids). The big library is "x_", imported ones "csv_", the person's own "custom_". */
    private fun isCurated(ex: ExerciseEntity) = !ex.id.startsWith("x_") && !ex.id.startsWith("csv_") && !ex.id.startsWith("custom_")

    /** Common gym equipment scores well; "Other" is usually something unusual (atlas stones, sandbags, ...). */
    private fun equipmentScore(eq: Equipment): Int = when (eq) {
        Equipment.BARBELL, Equipment.DUMBBELL, Equipment.CABLE, Equipment.MACHINE, Equipment.SMITH,
        Equipment.EZ_BAR, Equipment.PLATE_LOADED, Equipment.BODYWEIGHT -> 20
        Equipment.TRAP_BAR, Equipment.KETTLEBELL, Equipment.BAND -> 5
        Equipment.OTHER -> -25
    }
}
