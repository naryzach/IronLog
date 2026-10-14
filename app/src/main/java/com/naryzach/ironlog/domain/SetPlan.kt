package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.db.SetEntity

/** One set of a detailed routine exercise. A missing weight or reps means "use what you did last time". */
data class PlannedSet(val type: SetType = SetType.NORMAL, val weightKg: Double? = null, val reps: Int? = null)

/** A set a new workout starts with. */
data class SetSeed(val type: SetType = SetType.NORMAL, val weightKg: Double = 0.0, val reps: Int = 0)

/**
 * Detailed routines spell out every set. They are stored in one text column as `type:weightKg:reps` separated by
 * semicolons - `W:60:8;N:100:5;N::;D:80:10` - where the type is N(ormal), W(arm-up), D(rop) or F(ailure) and an empty
 * weight or reps means "not set".
 */
object SetPlan {
    private fun code(t: SetType) = when (t) { SetType.NORMAL -> "N"; SetType.WARMUP -> "W"; SetType.DROP -> "D"; SetType.FAILURE -> "F" }
    private fun type(c: String) = when (c.trim().uppercase()) { "W" -> SetType.WARMUP; "D" -> SetType.DROP; "F" -> SetType.FAILURE; else -> SetType.NORMAL }

    fun encode(sets: List<PlannedSet>): String = sets.joinToString(";") { s ->
        val w = s.weightKg?.let { kg -> if (kg == Math.rint(kg)) kg.toLong().toString() else "%.4f".format(java.util.Locale.US, kg).trimEnd('0').trimEnd('.') } ?: ""
        "${code(s.type)}:$w:${s.reps ?: ""}"
    }

    /** The sets in [text], or null when there is no plan (null, blank or unreadable). */
    fun decode(text: String?): List<PlannedSet>? {
        if (text.isNullOrBlank()) return null
        val sets = text.split(';').filter { it.isNotBlank() }.map { part ->
            val bits = part.split(':')
            PlannedSet(
                type = type(bits.getOrElse(0) { "N" }),
                weightKg = bits.getOrNull(1)?.takeIf { it.isNotBlank() }?.toDoubleOrNull()?.takeIf { it > 0 },
                reps = bits.getOrNull(2)?.takeIf { it.isNotBlank() }?.toIntOrNull()?.takeIf { it > 0 },
            )
        }
        return sets.takeIf { it.isNotEmpty() }
    }

    /** Sets that are not warm-ups: what "3 sets" means everywhere else in the app. */
    fun workingSets(sets: List<PlannedSet>): Int = sets.count { it.type != SetType.WARMUP }

    /** The lowest and highest planned reps of the working sets, or null when none say. */
    fun repsRange(sets: List<PlannedSet>): IntRange? {
        val reps = sets.filter { it.type != SetType.WARMUP }.mapNotNull { it.reps }
        return if (reps.isEmpty()) null else reps.min()..reps.max()
    }
}

/** What sets a new exercise starts with. Set types (warm-up, drop, failure) are carried over so you can see them at a glance. */
object SetStructure {
    /** An exercise added on its own takes the shape of last time - how many sets and what kind - or a single working set. */
    fun fromPrevious(previous: List<SetEntity>, max: Int = 12): List<SetSeed> =
        previous.take(max).map { SetSeed(it.type) }.ifEmpty { listOf(SetSeed()) }

    /**
     * Sets for one routine exercise. A detailed routine gives exactly its plan. A simple one gives last time's
     * warm-ups followed by [targetSets] working sets, each of the kind (working, drop, failure) it was last time.
     */
    fun forRoutine(plan: List<PlannedSet>?, targetSets: Int, previous: List<SetEntity>): List<SetSeed> {
        if (plan != null) return plan.map { SetSeed(it.type, it.weightKg ?: 0.0, it.reps ?: 0) }
        val warmups = previous.count { it.type == SetType.WARMUP }.coerceAtMost(5)
        val working = previous.filter { it.type != SetType.WARMUP }.map { it.type }
        return List(warmups) { SetSeed(SetType.WARMUP) } + List(targetSets.coerceAtLeast(1)) { SetSeed(working.getOrNull(it) ?: SetType.NORMAL) }
    }
}
