package com.naryzach.ironlog.data.io

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.db.ExerciseEntity

/**
 * Fuzzy-matches exercise names from other apps / CSV files onto the library, so that
 * "Bench Press (Barbell)" lands on "Barbell Bench Press" instead of creating a duplicate.
 */
class ExerciseMatcher(private val exercises: List<ExerciseEntity>) {

    private val byExactName = exercises.groupBy { it.name.trim().lowercase() }
    private val byCore: Map<Set<String>, List<ExerciseEntity>> =
        exercises.groupBy { core(it.name) }.filterKeys { it.isNotEmpty() }

    fun match(name: String): ExerciseEntity? {
        byExactName[name.trim().lowercase()]?.let { return it.first() }
        val wanted = core(name)
        if (wanted.isEmpty()) return null
        val candidates = byCore[wanted] ?: return null
        val equipment = equipmentIn(name)
        return if (equipment != null) candidates.firstOrNull { it.equipment == equipment || sameFamily(it.equipment, equipment) }
        else candidates.sortedByDescending { it.isBuiltIn }.first()
    }

    private fun sameFamily(a: Equipment, b: Equipment) =
        (a.isBarLoaded && b.isBarLoaded) || (a == Equipment.CABLE && b == Equipment.MACHINE) || (a == Equipment.MACHINE && b == Equipment.CABLE)

    companion object {
        private val equipmentWords = mapOf(
            "barbell" to Equipment.BARBELL, "bb" to Equipment.BARBELL,
            "dumbbell" to Equipment.DUMBBELL, "dumbell" to Equipment.DUMBBELL, "db" to Equipment.DUMBBELL,
            "cable" to Equipment.CABLE, "machine" to Equipment.MACHINE, "smith" to Equipment.SMITH,
            "ez" to Equipment.EZ_BAR, "kettlebell" to Equipment.KETTLEBELL, "bodyweight" to Equipment.BODYWEIGHT,
            "band" to Equipment.BAND, "trap" to Equipment.TRAP_BAR, "hex" to Equipment.TRAP_BAR,
        )
        private val noise = setOf("the", "a", "an", "with", "bar", "weighted", "assisted", "on", "of", "and", "straight", "rope", "bent", "over")

        fun tokens(name: String): List<String> =
            name.lowercase().split(Regex("[^a-z]+")).filter { it.isNotEmpty() }.map { singular(it) }

        private fun singular(word: String) = if (word.length > 3 && word.endsWith("s") && !word.endsWith("ss")) word.dropLast(1) else word

        /** Equipment-free, order-free set of the words that identify the movement. */
        fun core(name: String): Set<String> {
            val t = tokens(name).toMutableList()
            if ("squat" in t) t.remove("back")
            if ("curl" in t) { t.remove("bicep"); t.remove("biceps") }
            return t.filter { it !in equipmentWords && it !in noise }.toSet()
        }

        fun equipmentIn(name: String): Equipment? = tokens(name).firstNotNullOfOrNull { equipmentWords[it] }
    }
}
