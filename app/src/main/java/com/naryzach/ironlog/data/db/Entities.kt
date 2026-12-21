package com.naryzach.ironlog.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.TrackType

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val equipment: Equipment,
    val trackType: TrackType = TrackType.WEIGHT_REPS,
    val primaryMuscles: List<Muscle> = emptyList(),
    val secondaryMuscles: List<Muscle> = emptyList(),
    /** One step per line. */
    val instructions: String = "",
    val tips: String = "",
    /** Key of a built-in procedural animation (see ExerciseAnimations); null = none. */
    val animationKey: String? = null,
    /** JSON-encoded structured Demo Builder settings, for modifying or synthesizing demos. */
    val demoSpec: String? = null,
    /** User supplied GIF / video / image: an app-private file path or an http(s) URL. */
    val mediaUri: String? = null,
    val isBuiltIn: Boolean = false,
    /** True when the user edited a built-in exercise's details (name, muscles, demo, etc.). */
    val isModified: Boolean = false,
    /** Comma-separated field names customized on a built-in exercise. */
    val modifiedFields: String = "",
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val updatedAt: Long = 0L,
)

@Entity(tableName = "workouts", indices = [Index("startedAt"), Index("finishedAt")])
data class WorkoutEntity(
    @PrimaryKey val id: String,
    val name: String,
    val startedAt: Long,
    /** null while the workout is still in progress. */
    val finishedAt: Long? = null,
    val notes: String = "",
    val routineId: String? = null,
)

@Entity(
    tableName = "workout_exercises",
    foreignKeys = [ForeignKey(
        entity = WorkoutEntity::class,
        parentColumns = ["id"],
        childColumns = ["workoutId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("workoutId"), Index("exerciseId")],
)
data class WorkoutExerciseEntity(
    @PrimaryKey val id: String,
    val workoutId: String,
    val exerciseId: String,
    val position: Int,
    val notes: String = "",
    val restSeconds: Int? = null,
    /** Entries that share this id (and sit next to each other) are one superset; null = a normal exercise. */
    val supersetId: String? = null,
    val trainingMaxKg: Double? = null,
    val defaultTrainingMaxKg: Double? = null,
)

@Entity(
    tableName = "sets",
    foreignKeys = [ForeignKey(
        entity = WorkoutExerciseEntity::class,
        parentColumns = ["id"],
        childColumns = ["workoutExerciseId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("workoutExerciseId")],
)
data class SetEntity(
    @PrimaryKey val id: String,
    val workoutExerciseId: String,
    val position: Int,
    /** Always stored in kilograms (per dumbbell for dumbbell exercises, added weight for bodyweight). */
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val durationSec: Int = 0,
    val rpe: Double? = null,
    val type: SetType = SetType.NORMAL,
    val completed: Boolean = false,
    val completedAt: Long? = null,
    val isTrainingWeight: Boolean = false,
    val trainingWeightPercent: Double? = null,
    val trainingMaxPercent: Double? = null,
)

@Entity(tableName = "programs")
data class ProgramEntity(
    @PrimaryKey val id: String,
    val name: String,
    val groupName: String = "Custom",
    val summary: String = "",
    val daysJson: String = "[]",
    val isBuiltIn: Boolean = false,
    val isRemoved: Boolean = false,
    val updatedAt: Long = 0L,
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val notes: String = "",
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "routine_exercises",
    foreignKeys = [ForeignKey(
        entity = RoutineEntity::class,
        parentColumns = ["id"],
        childColumns = ["routineId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("routineId")],
)
data class RoutineExerciseEntity(
    @PrimaryKey val id: String,
    val routineId: String,
    val exerciseId: String,
    val position: Int,
    val targetSets: Int = 3,
    val repsMin: Int = 8,
    val repsMax: Int = 12,
    val restSeconds: Int? = null,
    val notes: String = "",
    /**
     * Detailed mode: every set spelled out (see SetPlan), including warm-ups and weights. Null = simple mode, where only
     * [targetSets] and the rep range matter. [targetSets] and the reps always describe the working sets either way.
     */
    val setPlan: String? = null,
    /** Items that share this id and sit next to each other are one superset (done back to back); null = a normal exercise. */
    val supersetId: String? = null,
) {
    /** All the sets the routine starts this exercise with, warm-ups included. */
    val totalSets: Int get() = com.naryzach.ironlog.domain.SetPlan.decode(setPlan)?.size ?: targetSets
}

// ---- relation holders -------------------------------------------------------------------------

data class WorkoutExerciseFull(
    @Embedded val entry: WorkoutExerciseEntity,
    @Relation(parentColumn = "id", entityColumn = "workoutExerciseId") val sets: List<SetEntity>,
) {
    val orderedSets: List<SetEntity> get() = sets.sortedBy { it.position }
}

data class WorkoutFull(
    @Embedded val workout: WorkoutEntity,
    @Relation(entity = WorkoutExerciseEntity::class, parentColumn = "id", entityColumn = "workoutId")
    val entries: List<WorkoutExerciseFull>,
) {
    val orderedEntries: List<WorkoutExerciseFull> get() = entries.sortedBy { it.entry.position }
}

data class RoutineFull(
    @Embedded val routine: RoutineEntity,
    @Relation(parentColumn = "id", entityColumn = "routineId") val items: List<RoutineExerciseEntity>,
) {
    val orderedItems: List<RoutineExerciseEntity> get() = items.sortedBy { it.position }
}

/** Flat row used by analytics: one completed set together with its workout date + exercise. */
data class SetRecord(
    val setId: String,
    val workoutId: String,
    val exerciseId: String,
    val date: Long,
    val weightKg: Double,
    val reps: Int,
    val durationSec: Int,
    val type: SetType,
)

/** Number of finished workouts in which each exercise was logged. */
data class ExerciseWorkoutCount(
    val exerciseId: String,
    val count: Int,
)
