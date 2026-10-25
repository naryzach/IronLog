package com.naryzach.ironlog.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** Broad regions used to group muscles in filters and charts. */
enum class MuscleGroup(val label: String) {
    CHEST("Chest"), BACK("Back"), SHOULDERS("Shoulders"), ARMS("Arms"), CORE("Core"), LEGS("Legs")
}

enum class Muscle(val label: String, val group: MuscleGroup) {
    CHEST("Chest", MuscleGroup.CHEST),
    LATS("Lats", MuscleGroup.BACK),
    UPPER_BACK("Mid back", MuscleGroup.BACK),
    TRAPS("Traps", MuscleGroup.BACK),
    LOWER_BACK("Lower back", MuscleGroup.BACK),
    FRONT_DELTS("Front delts", MuscleGroup.SHOULDERS),
    SIDE_DELTS("Side delts", MuscleGroup.SHOULDERS),
    REAR_DELTS("Rear delts", MuscleGroup.SHOULDERS),
    BICEPS("Biceps", MuscleGroup.ARMS),
    TRICEPS("Triceps", MuscleGroup.ARMS),
    FOREARMS("Forearms", MuscleGroup.ARMS),
    ABS("Abs", MuscleGroup.CORE),
    OBLIQUES("Obliques", MuscleGroup.CORE),
    GLUTES("Glutes", MuscleGroup.LEGS),
    QUADS("Quads", MuscleGroup.LEGS),
    HAMSTRINGS("Hamstrings", MuscleGroup.LEGS),
    ADDUCTORS("Adductors", MuscleGroup.LEGS),
    ABDUCTORS("Abductors", MuscleGroup.LEGS),
    CALVES("Calves", MuscleGroup.LEGS);
}

/** Which bar (if any) the weight is loaded onto - drives the plate visual and default bar weight. */
enum class Equipment(val label: String) {
    BARBELL("Barbell"),
    EZ_BAR("EZ bar"),
    TRAP_BAR("Trap bar"),
    SMITH("Smith machine"),
    PLATE_LOADED("Plate loaded"),
    DUMBBELL("Dumbbell"),
    KETTLEBELL("Kettlebell"),
    MACHINE("Machine"),
    CABLE("Cable"),
    BODYWEIGHT("Bodyweight"),
    BAND("Band"),
    OTHER("Other");

    /** Equipment whose load is built from plates on a bar or sled. */
    val isBarLoaded: Boolean get() = this == BARBELL || this == EZ_BAR || this == TRAP_BAR || this == SMITH || this == PLATE_LOADED
}

/** What gets recorded for each set of an exercise. */
enum class TrackType(val label: String) {
    WEIGHT_REPS("Weight & reps"),
    BODYWEIGHT_REPS("Bodyweight reps (+ optional weight)"),
    DURATION("Duration")
}

enum class SetType(val label: String, val short: String) {
    NORMAL("Working set", ""),
    WARMUP("Warm-up", "W"),
    DROP("Drop set", "D"),
    FAILURE("To failure", "F")
}

enum class WeightUnit(val label: String, val perKg: Double) {
    KG("kg", 1.0),
    LB("lb", 2.2046226218);

    fun fromKg(kg: Double): Double = kg * perKg
    fun toKg(value: Double): Double = value / perKg

    companion object {
        fun localeDefault(): WeightUnit = when (Locale.getDefault().country) {
            "US", "LR", "MM" -> LB
            else -> KG
        }
    }
}

/** Formats a weight in the display unit without trailing zeros (e.g. 62.5, 135). */
fun formatWeight(value: Double): String {
    val rounded = (value * 100).roundToLong() / 100.0
    return if (abs(rounded - rounded.roundToLong()) < 1e-9) rounded.roundToLong().toString()
    else String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
}

fun formatWeightKg(kg: Double, unit: WeightUnit): String = formatWeight(unit.fromKg(kg))

fun formatDuration(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
}
