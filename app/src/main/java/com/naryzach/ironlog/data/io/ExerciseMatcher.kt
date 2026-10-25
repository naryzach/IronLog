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
        return if (equipment != null) {
            candidates.firstOrNull { it.equipment == equipment }
                ?: candidates.firstOrNull { sameFamily(it.equipment, equipment) }
        } else {
            candidates.sortedByDescending { it.isBuiltIn }.first()
        }
    }

    private fun isBarFamily(e: Equipment) =
        e == Equipment.BARBELL || e == Equipment.SMITH || e == Equipment.EZ_BAR || e == Equipment.TRAP_BAR

    private fun sameFamily(a: Equipment, b: Equipment) =
        (isBarFamily(a) && isBarFamily(b)) || (a == Equipment.CABLE && b == Equipment.MACHINE) || (a == Equipment.MACHINE && b == Equipment.CABLE)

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
            if ("plate" in t && "loaded" in t) {
                t.remove("plate")
                t.remove("loaded")
            }
            for (i in t.indices) {
                when (t[i]) {
                    "abductor" -> t[i] = "abduction"
                    "adductor" -> t[i] = "adduction"
                    "flye" -> t[i] = "fly"
                }
            }
            if ("skullcrusher" in t) {
                t.remove("skullcrusher")
                t.add("skull")
                t.add("crusher")
            }
            if ("squat" in t) t.remove("back")
            if ("curl" in t) {
                t.remove("bicep")
                t.remove("biceps")
                if ("cross" in t && "body" in t) t.remove("hammer")
            }
            if ("incline" in t && "press" in t) {
                t.remove("bench")
                t.remove("chest")
            }
            if ("press" in t && "shoulder" in t) {
                t.remove("shoulder")
                t.add("overhead")
            }
            if ("fly" in t) {
                t.remove("chest")
                if ("rear" in t && "delt" in t) {
                    t.remove("rear")
                    t.remove("delt")
                    t.add("reverse")
                }
            }
            if ("leg" in t && "raise" in t && "flat" in t) {
                t.remove("flat")
                t.add("lying")
            }
            return t.filter { it !in equipmentWords && it !in noise }.toSet()
        }

        fun equipmentIn(name: String): Equipment? {
            val t = tokens(name)
            if (t.zipWithNext().any { (a, b) -> a == "plate" && b == "loaded" }) return Equipment.PLATE_LOADED
            return t.firstNotNullOfOrNull { equipmentWords[it] }
        }
    }
}
