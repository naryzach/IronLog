package com.naryzach.ironlog.data.io

import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseEntity

// The logged workout, database row <-> export file. Both directions live together so that a new column is hard to
// add to one and forget in the other (ExportMappingTest fails if a round trip loses anything).

fun SetEntity.toExport() = ExportSet(
    id = id, position = position, weightKg = weightKg, reps = reps, durationSec = durationSec, rpe = rpe,
    type = type.name, completed = completed, completedAt = completedAt,
    isTrainingWeight = isTrainingWeight, trainingWeightPercent = trainingWeightPercent, trainingMaxPercent = trainingMaxPercent,
)

fun ExportSet.toEntity(entryId: String) = SetEntity(
    id = id, workoutExerciseId = entryId, position = position, weightKg = weightKg, reps = reps, durationSec = durationSec, rpe = rpe,
    type = SetType.entries.firstOrNull { it.name == type } ?: SetType.NORMAL, completed = completed, completedAt = completedAt,
    isTrainingWeight = isTrainingWeight, trainingWeightPercent = trainingWeightPercent, trainingMaxPercent = trainingMaxPercent,
)

fun WorkoutExerciseEntity.toExport(exerciseName: String, sets: List<SetEntity>) = ExportWorkoutExercise(
    id = id, exerciseId = exerciseId, exerciseName = exerciseName, position = position, notes = notes, restSeconds = restSeconds,
    sets = sets.map { it.toExport() }, supersetId = supersetId,
    trainingMaxKg = trainingMaxKg, defaultTrainingMaxKg = defaultTrainingMaxKg,
)

/** [exerciseId] is passed in because an import may have to point the entry at a different exercise than the file names. */
fun ExportWorkoutExercise.toEntity(workoutId: String, exerciseId: String) = WorkoutExerciseEntity(
    id = id, workoutId = workoutId, exerciseId = exerciseId, position = position, notes = notes, restSeconds = restSeconds,
    supersetId = supersetId, trainingMaxKg = trainingMaxKg, defaultTrainingMaxKg = defaultTrainingMaxKg,
)
