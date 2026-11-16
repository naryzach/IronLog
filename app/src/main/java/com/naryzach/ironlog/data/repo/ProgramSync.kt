package com.naryzach.ironlog.data.repo

import androidx.room.withTransaction
import com.naryzach.ironlog.data.db.AppDatabase
import com.naryzach.ironlog.data.db.RoutineEntity
import com.naryzach.ironlog.data.db.RoutineExerciseEntity
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.LoggedLiftSession
import com.naryzach.ironlog.domain.LoggedSetSnapshot
import com.naryzach.ironlog.domain.PresetDay
import com.naryzach.ironlog.domain.ProgramInfo
import com.naryzach.ironlog.domain.Programs

/**
 * Keeps the single active built-in or custom preset program's routines synchronized inside the `routines` table
 * without disturbing any standalone custom or imported routines.
 */
object ProgramSync {
    private const val RECENT_WINDOW_MS = 90L * 24L * 60L * 60L * 1000L

    suspend fun sync(db: AppDatabase, activeProgramId: String?, forceRefresh: Boolean = false) {
        db.withTransaction {
            val overrides = db.programDao().getAll()
            Programs.setOverrides(overrides)

            val routineDao = db.routineDao()
            val existing = routineDao.getAll()
            val existingById = existing.associateBy { it.routine.id }

            val activeProgram: ProgramInfo? = Programs.findProgram(activeProgramId, overrides)
            val desiredIds = HashSet<String>()
            val desiredEntries = ArrayList<Triple<ProgramInfo, PresetDay, String>>()
            if (activeProgram != null) {
                for (day in activeProgram.days) {
                    val rId = Programs.routineId(activeProgram.id, day.id)
                    desiredIds.add(rId)
                    desiredEntries.add(Triple(activeProgram, day, rId))
                }
            }

            // Remove preset routines belonging to programs or days that are no longer active
            for (r in existing) {
                if (Programs.isPresetRoutine(r.routine.id) && r.routine.id !in desiredIds) {
                    routineDao.deleteRoutine(r.routine.id)
                }
            }

            val now = System.currentTimeMillis()
            for ((_, day, rId) in desiredEntries) {
                if (!forceRefresh && rId in existingById) continue
                val prev = existingById[rId]?.routine
                routineDao.upsertRoutine(
                    RoutineEntity(
                        id = rId,
                        name = day.name,
                        notes = day.notes,
                        createdAt = prev?.createdAt ?: now,
                        updatedAt = now,
                    ),
                )
                routineDao.deleteItems(rId)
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
                        setPlan = ex.setPlan ?: ex.stages.firstOrNull()?.setPlan,
                    )
                }
                routineDao.upsertItems(items)
            }
        }
    }

    /**
     * Estimates current 1RMs (in kg) for Squat, Bench, Deadlift, and OHP from workout history,
     * preferring the last 90 days when available so program transitions reflect current strength.
     */
    suspend fun estimateRecentOneRepMaxesKg(
        db: AppDatabase,
        settings: AppSettings,
        nowMs: Long = System.currentTimeMillis(),
    ): Map<String, Double> {
        val workoutDao = db.workoutDao()
        val cutoff = nowMs - RECENT_WINDOW_MS
        val out = LinkedHashMap<String, Double>()
        for ((exerciseId, _) in Programs.CORE_LIFTS) {
            val workouts = workoutDao.recentFinishedForExercise(exerciseId, excludeWorkoutId = "")
            if (workouts.isEmpty()) continue
            val sessions = workouts.map { wf ->
                val exSets = wf.orderedEntries
                    .filter { it.entry.exerciseId == exerciseId }
                    .flatMap { it.orderedSets }
                    .map { LoggedSetSnapshot(it.type, it.weightKg, it.reps, it.completed) }
                LoggedLiftSession(wf.workout.routineId, wf.workout.startedAt, exSets)
            }
            val recent = sessions.filter { it.startedAt >= cutoff }
            val pool = recent.ifEmpty { sessions }
            val oneRm = Programs.estimateOneRepMaxKg(pool, settings.oneRmFormula)
            if (oneRm != null && oneRm > 0.0) out[exerciseId] = oneRm
        }
        return out
    }

    /** Estimates 90% Training Maxes (in kg) for Squat, Bench, Deadlift, and OHP from workout history. */
    suspend fun estimateTrainingMaxesFromHistory(
        db: AppDatabase,
        settings: AppSettings,
    ): Map<String, Double> =
        estimateRecentOneRepMaxesKg(db, settings).mapValues { (_, oneRm) -> oneRm * 0.90 }
}
