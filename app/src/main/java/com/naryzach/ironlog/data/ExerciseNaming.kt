package com.naryzach.ironlog.data

import com.naryzach.ironlog.data.db.ExerciseEntity

/** An exercise's name as shown in lists and workouts, with the equipment pulled out into its own line. */
data class ExerciseTitle(val name: String, val equipment: String)

/**
 * One naming convention for every exercise, wherever it came from. Strong-style names put the equipment in
 * parentheses ("Leg Press (Machine)") and the built-in ones put it first ("Dumbbell Bench Press"); both show as
 * the movement ("Leg Press", "Bench Press") with the equipment on the info line underneath. The stored name is
 * never changed, so imports, exports and search still see the original.
 */
object ExerciseNaming {
    private val trailing = Regex("""^(.*\S)\s*\(([^()]+)\)\s*$""")

    /** Parenthesised words that are equipment, not part of the movement (lower case, '-' and '_' read as spaces). */
    private val equipmentTerms = mapOf(
        "barbell" to "Barbell",
        "dumbbell" to "Dumbbell", "dumbbells" to "Dumbbell",
        "machine" to "Machine",
        "cable" to "Cable",
        "kettlebell" to "Kettlebell", "kettlebells" to "Kettlebell",
        "band" to "Band", "bands" to "Band", "resistance band" to "Band",
        "bodyweight" to "Bodyweight", "body weight" to "Bodyweight",
        "smith machine" to "Smith machine", "smith" to "Smith machine",
        "plate loaded" to "Plate loaded",
        "ez bar" to "EZ bar", "ez curl bar" to "EZ bar", "e z curl bar" to "EZ bar",
        "trap bar" to "Trap bar", "hex bar" to "Trap bar",
    )

    /** Leading words that name the equipment, per equipment type. */
    private val leading = mapOf(
        Equipment.BARBELL to listOf("barbell"),
        Equipment.DUMBBELL to listOf("dumbbell"),
        Equipment.CABLE to listOf("cable"),
        Equipment.MACHINE to listOf("machine"),
        Equipment.SMITH to listOf("smith machine", "smith"),
        Equipment.PLATE_LOADED to listOf("plate-loaded", "plate loaded"),
        Equipment.EZ_BAR to listOf("ez-bar", "ez bar", "e-z curl bar", "ez curl bar"),
    )

    /**
     * One-word movements that are unambiguous on their own ("Squat", "Deadlift"). A bare "Curl", "Row" or "Press"
     * says too little without its equipment, so those keep the equipment word.
     */
    private val standalone = setOf("squat", "deadlift", "lunge", "shrug", "shrugs", "clean", "snatch")

    private fun key(term: String) = term.lowercase().replace('-', ' ').replace('_', ' ').trim().replace(Regex("\\s+"), " ")

    fun title(name: String, equipment: Equipment): ExerciseTitle {
        val trimmed = name.trim()

        trailing.matchEntire(trimmed)?.let { m ->
            val label = equipmentTerms[key(m.groupValues[2])]
            if (label != null) return ExerciseTitle(m.groupValues[1].trim(), label)
        }

        leading[equipment]?.forEach { word ->
            if (trimmed.length > word.length + 1 && trimmed.startsWith(word, ignoreCase = true) && trimmed[word.length] == ' ') {
                val rest = trimmed.substring(word.length + 1).trim()
                val words = rest.split(' ').filter { it.isNotBlank() }
                if (words.size >= 2 || (words.size == 1 && words[0].lowercase() in standalone)) {
                    return ExerciseTitle(rest.replaceFirstChar { it.uppercase() }, equipment.label)
                }
            }
        }
        return ExerciseTitle(trimmed, equipment.label)
    }
}

/** The name to show for this exercise: the movement, without equipment in parentheses or up front. */
val ExerciseEntity.displayName: String get() = ExerciseNaming.title(name, equipment).name

/** The equipment line that goes under [displayName] ("Machine", "Plate loaded", ...). */
val ExerciseEntity.equipmentLabel: String get() = ExerciseNaming.title(name, equipment).equipment
