package com.naryzach.ironlog.data.repo

import androidx.room.withTransaction
import com.naryzach.ironlog.data.db.AppDatabase
import com.naryzach.ironlog.data.db.RoutineEntity
import com.naryzach.ironlog.data.db.RoutineExerciseEntity
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.LoggedLiftSession
import com.naryzach.ironlog.domain.LoggedSetSnapshot
import com.naryzach.ironlog.domain.PresetProgram
import com.naryzach.ironlog.domain.Programs

/**
 * Keeps enabled built-in preset program routines synchronized inside the `routines` table
 * without disturbing any custom or imported routines.
 */
object ProgramSync {
    suspend fun sync(db: AppDatabase, enabledProgramIds: Set<String>) {
        db.withTransaction {
            val routineDao = db.routineDao()
            val existing = routineDao.getAll()
            val existingById = existing.associateBy { it.routine.id }

            val enabledPrograms = PresetProgram.entries.filter { it.id in enabledProgramIds }
            val desiredIds = HashSet<String>()
            val desiredEntries = ArrayList<Triple<PresetProgram, com.naryzach.ironlog.domain.PresetDay, String>>()
            for (prog in enabledPrograms) {
                for (day in Programs.daysFor(prog)) {
                    val rId = Programs.routineId(prog, day.id)
                    desiredIds.add(rId)
                    desiredEntries.add(Triple(prog, day, rId))
                }
            }

            // Remove preset routines belonging to programs that were unchecked
            for (r in existing) {
                if (Programs.isPresetRoutine(r.routine.id) && r.routine.id !in desiredIds) {
                    routineDao.deleteRoutine(r.routine.id)
                }
            }

            val now = System.currentTimeMillis()
            for ((_, day, rId) in desiredEntries) {
                if (rId in existingById) continue
                routineDao.upsertRoutine(
                    RoutineEntity(
                        id = rId,
                        name = day.name,
                        notes = day.notes,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
                val items = day.exercises.mapIndexed { idx, ex ->
                    RoutineExerciseEntity(
                        id = "${rId}_$idx",
                        routineId = rId,
                        exerciseId = ex.exerciseId,
                        position = idx,
                        targetSets = ex.targetSets,
                        repsMin = ex.repsMin,
                        repsMax = ex.repsMax,
                        restSeconds = ex.restSeconds,
                        notes = ex.notes,
                        setPlan = null,
                    )
                }
                routineDao.upsertItems(items)
            }
        }
    }

    /** Estimates 90% Training Maxes (in kg) for Squat, Bench, Deadlift, and OHP from workout history. */
    suspend fun estimateTrainingMaxesFromHistory(
        db: AppDatabase,
        settings: AppSettings,
    ): Map<String, Double> {
        val workoutDao = db.workoutDao()
        val out = LinkedHashMap<String, Double>()
        for ((exerciseId, _) in Programs.CORE_LIFTS) {
            val sets = workoutDao.allCompletedWorkingSetsFor(exerciseId)
            if (sets.isEmpty()) continue
            val session = LoggedLiftSession(
                routineId = null,
                startedAt = 0L,
                sets = sets.map { LoggedSetSnapshot(it.type, it.weightKg, it.reps, it.completed) },
            )
            val tm = Programs.estimateTrainingMaxKg(listOf(session), settings.oneRmFormula)
            if (tm != null && tm > 0.0) out[exerciseId] = tm
        }
        return out
    }
}
