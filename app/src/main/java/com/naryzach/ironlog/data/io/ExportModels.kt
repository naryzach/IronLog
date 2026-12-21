package com.naryzach.ironlog.data.io

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The on-disk interchange format. Plain JSON, versioned, human readable. Weights are kilograms.
 * Enum values are stored by name and decoded leniently so a file from a newer app version still loads.
 */
@Serializable
data class ExportFile(
    val format: String = FORMAT,
    val schemaVersion: Int = SCHEMA_VERSION,
    val exportedAt: Long = 0L,
    val appVersion: String = "",
    val settings: Map<String, String> = emptyMap(),
    val exercises: List<ExportExercise> = emptyList(),
    /** Built-in exercises the user starred (kept for backwards compatibility with older exports). */
    val favoriteBuiltIns: List<String> = emptyList(),
    /** Custom programs and modifications/removals to built-in preset programs. */
    val programs: List<ExportProgram> = emptyList(),
    val routines: List<ExportRoutine> = emptyList(),
    val workouts: List<ExportWorkout> = emptyList(),
) {
    companion object {
        const val FORMAT = "ironlog"
        const val SCHEMA_VERSION = 1
    }
}

@Serializable
data class ExportExercise(
    val id: String,
    val name: String,
    val equipment: String,
    val trackType: String = "WEIGHT_REPS",
    val primaryMuscles: List<String> = emptyList(),
    val secondaryMuscles: List<String> = emptyList(),
    val instructions: String = "",
    val tips: String = "",
    val animationKey: String? = null,
    val demoSpec: String? = null,
    /** Either an http(s) URL, or a file name inside the zip's media/ folder. */
    val media: String? = null,
    val isBuiltIn: Boolean = false,
    val isModified: Boolean = false,
    val modifiedFields: String = "",
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
)

@Serializable
data class ExportProgram(
    val id: String,
    val name: String,
    val groupName: String = "Custom",
    val summary: String = "",
    val daysJson: String = "[]",
    val isBuiltIn: Boolean = false,
    val isRemoved: Boolean = false,
    val updatedAt: Long = 0L,
)

@Serializable
data class ExportRoutine(
    val id: String,
    val name: String,
    val notes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val items: List<ExportRoutineItem> = emptyList(),
)

@Serializable
data class ExportRoutineItem(
    val exerciseId: String,
    val exerciseName: String = "",
    val position: Int = 0,
    val targetSets: Int = 3,
    val repsMin: Int = 8,
    val repsMax: Int = 12,
    val restSeconds: Int? = null,
    val notes: String = "",
    /** Detailed mode: every set spelled out, as `type:weightKg:reps;...`. Null = just sets and reps. */
    val setPlan: String? = null,
    /** Neighboring items of one routine that share this id are a superset. Any label works in a hand-written file. */
    val supersetId: String? = null,
)

@Serializable
data class ExportWorkout(
    val id: String,
    val name: String,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val notes: String = "",
    val routineId: String? = null,
    val exercises: List<ExportWorkoutExercise> = emptyList(),
)

@Serializable
data class ExportWorkoutExercise(
    val id: String,
    val exerciseId: String,
    /** Redundant, but lets an import recover if the referenced custom exercise is missing. */
    val exerciseName: String = "",
    val position: Int = 0,
    val notes: String = "",
    val restSeconds: Int? = null,
    val sets: List<ExportSet> = emptyList(),
    /** Exercises of one workout that share this id are a superset. */
    val supersetId: String? = null,
    val trainingMaxKg: Double? = null,
    val defaultTrainingMaxKg: Double? = null,
)

@Serializable
data class ExportSet(
    val id: String,
    val position: Int = 0,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val durationSec: Int = 0,
    val rpe: Double? = null,
    val type: String = "NORMAL",
    val completed: Boolean = true,
    val completedAt: Long? = null,
    val isTrainingWeight: Boolean = false,
    val trainingWeightPercent: Double? = null,
    val trainingMaxPercent: Double? = null,
)

val ExportJson = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
    isLenient = true
}
