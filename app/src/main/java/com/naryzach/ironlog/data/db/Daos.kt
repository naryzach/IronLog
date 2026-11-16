package com.naryzach.ironlog.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises")
    suspend fun getAll(): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun get(id: String): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE id = :id")
    fun observe(id: String): Flow<ExerciseEntity?>

    @Upsert
    suspend fun upsert(exercise: ExerciseEntity)

    @Upsert
    suspend fun upsertAll(exercises: List<ExerciseEntity>)

    @Query("DELETE FROM exercises WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM exercises WHERE isBuiltIn = 0")
    suspend fun deleteCustom()

    @Query("UPDATE exercises SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("SELECT COUNT(*) FROM workout_exercises WHERE exerciseId = :id")
    suspend fun usageCount(id: String): Int

    @Query("SELECT COUNT(*) FROM exercises WHERE isBuiltIn = 1")
    suspend fun builtInCount(): Int

    @Query("UPDATE workout_exercises SET exerciseId = :newId WHERE exerciseId = :oldId")
    suspend fun reassignWorkoutExercises(oldId: String, newId: String)

    @Query("UPDATE routine_exercises SET exerciseId = :newId WHERE exerciseId = :oldId")
    suspend fun reassignRoutineExercises(oldId: String, newId: String)
}

@Dao
interface WorkoutDao {
    @Upsert suspend fun upsertWorkout(workout: WorkoutEntity)
    @Upsert suspend fun upsertWorkouts(workouts: List<WorkoutEntity>)
    @Upsert suspend fun upsertEntry(entry: WorkoutExerciseEntity)
    @Upsert suspend fun upsertEntries(entries: List<WorkoutExerciseEntity>)
    @Upsert suspend fun upsertSet(set: SetEntity)
    @Upsert suspend fun upsertSets(sets: List<SetEntity>)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun deleteWorkout(id: String)

    @Query("DELETE FROM workouts")
    suspend fun deleteAllWorkouts()

    @Query("DELETE FROM workout_exercises WHERE id = :id")
    suspend fun deleteEntry(id: String)

    @Query("DELETE FROM sets WHERE id = :id")
    suspend fun deleteSet(id: String)

    @Query("SELECT * FROM workouts WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeActive(): Flow<WorkoutEntity?>

    @Query("SELECT * FROM workouts WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActive(): WorkoutEntity?

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    fun observeFull(id: String): Flow<WorkoutFull?>

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun getFull(id: String): WorkoutFull?

    @Transaction
    @Query("SELECT * FROM workouts WHERE finishedAt IS NOT NULL ORDER BY startedAt DESC")
    fun observeFinishedFull(): Flow<List<WorkoutFull>>

    @Transaction
    @Query("SELECT * FROM workouts ORDER BY startedAt DESC")
    suspend fun getAllFull(): List<WorkoutFull>

    @Query("SELECT * FROM workout_exercises WHERE id = :id")
    suspend fun getEntry(id: String): WorkoutExerciseEntity?

    @Query("SELECT * FROM sets WHERE workoutExerciseId = :entryId ORDER BY position")
    suspend fun getSets(entryId: String): List<SetEntity>

    @Query("SELECT COALESCE(MAX(position), -1) FROM workout_exercises WHERE workoutId = :workoutId")
    suspend fun maxEntryPosition(workoutId: String): Int

    @Query("SELECT COUNT(*) FROM workouts WHERE finishedAt IS NOT NULL")
    suspend fun finishedCount(): Int

    @Query("SELECT finishedAt FROM workouts WHERE id = :workoutId")
    suspend fun finishedAt(workoutId: String): Long?

    @Query(
        """
        SELECT w.finishedAt FROM workouts w JOIN workout_exercises we ON we.workoutId = w.id
        WHERE we.id = :entryId
        """
    )
    suspend fun finishedAtForEntry(entryId: String): Long?

    /** Every completed set in a finished workout - the raw material for analytics. */
    @Query(
        """
        SELECT s.id AS setId, w.id AS workoutId, we.exerciseId AS exerciseId, w.startedAt AS date,
               s.weightKg AS weightKg, s.reps AS reps, s.durationSec AS durationSec, s.type AS type
        FROM sets s
        JOIN workout_exercises we ON s.workoutExerciseId = we.id
        JOIN workouts w ON we.workoutId = w.id
        WHERE s.completed = 1 AND w.finishedAt IS NOT NULL
        ORDER BY w.startedAt ASC, we.position ASC, s.position ASC
        """
    )
    fun observeSetRecords(): Flow<List<SetRecord>>

    /** Most recent exercises used across all workouts, ordered by workout date descending. */
    @Query(
        """
        SELECT we.exerciseId
        FROM workout_exercises we
        JOIN workouts w ON we.workoutId = w.id
        GROUP BY we.exerciseId
        ORDER BY MAX(w.startedAt) DESC, MAX(we.position) DESC
        LIMIT :limit
        """
    )
    fun observeRecentExerciseIds(limit: Int = 10): Flow<List<String>>

    /** Number of finished workouts each exercise has been logged in. */
    @Query(
        """
        SELECT we.exerciseId AS exerciseId, COUNT(DISTINCT we.workoutId) AS count
        FROM workout_exercises we
        JOIN workouts w ON we.workoutId = w.id
        WHERE w.finishedAt IS NOT NULL
        GROUP BY we.exerciseId
        """
    )
    fun observeExerciseWorkoutCounts(): Flow<List<ExerciseWorkoutCount>>

    /** The completed sets of the most recent finished workout that contains [exerciseId]. */
    @Query(
        """
        SELECT s.* FROM sets s
        WHERE s.completed = 1 AND s.workoutExerciseId = (
            SELECT we.id FROM workout_exercises we
            JOIN workouts w ON we.workoutId = w.id
            WHERE we.exerciseId = :exerciseId AND w.finishedAt IS NOT NULL AND w.id != :excludeWorkoutId
              AND EXISTS (SELECT 1 FROM sets x WHERE x.workoutExerciseId = we.id AND x.completed = 1)
            ORDER BY w.startedAt DESC LIMIT 1
        )
        ORDER BY s.position
        """
    )
    suspend fun previousSets(exerciseId: String, excludeWorkoutId: String): List<SetEntity>

    /**
     * Like [previousSets], but only looks at finished workouts that are "the same workout" as the current one:
     * started from the same routine, or given the same name (case-insensitive).
     */
    @Query(
        """
        SELECT s.* FROM sets s
        WHERE s.completed = 1 AND s.workoutExerciseId = (
            SELECT we.id FROM workout_exercises we
            JOIN workouts w ON we.workoutId = w.id
            WHERE we.exerciseId = :exerciseId AND w.finishedAt IS NOT NULL AND w.id != :excludeWorkoutId
              AND (LOWER(TRIM(w.name)) = LOWER(TRIM(:name)) OR (:routineId IS NOT NULL AND w.routineId = :routineId))
              AND EXISTS (SELECT 1 FROM sets x WHERE x.workoutExerciseId = we.id AND x.completed = 1)
            ORDER BY w.startedAt DESC LIMIT 1
        )
        ORDER BY s.position
        """
    )
    suspend fun previousSetsInSameWorkout(exerciseId: String, excludeWorkoutId: String, name: String, routineId: String?): List<SetEntity>

    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun getWorkout(id: String): WorkoutEntity?

    @Transaction
    @Query(
        """
        SELECT * FROM workouts
        WHERE finishedAt IS NOT NULL AND id != :excludeWorkoutId
          AND EXISTS (
              SELECT 1 FROM workout_exercises we
              WHERE we.workoutId = workouts.id AND we.exerciseId = :exerciseId
          )
        ORDER BY startedAt DESC
        LIMIT 25
        """
    )
    suspend fun recentFinishedForExercise(exerciseId: String, excludeWorkoutId: String): List<WorkoutFull>

    @Query(
        """
        SELECT s.* FROM sets s
        JOIN workout_exercises we ON s.workoutExerciseId = we.id
        JOIN workouts w ON we.workoutId = w.id
        WHERE we.exerciseId = :exerciseId AND w.finishedAt IS NOT NULL AND s.completed = 1 AND s.type != 'WARMUP'
        """
    )
    suspend fun allCompletedWorkingSetsFor(exerciseId: String): List<SetEntity>
}

@Dao
interface RoutineDao {
    @Upsert suspend fun upsertRoutine(routine: RoutineEntity)
    @Upsert suspend fun upsertItems(items: List<RoutineExerciseEntity>)

    @Query("DELETE FROM routine_exercises WHERE routineId = :routineId")
    suspend fun deleteItems(routineId: String)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteRoutine(id: String)

    @Query("DELETE FROM routines")
    suspend fun deleteAllRoutines()

    @Transaction
    @Query("SELECT * FROM routines ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<RoutineFull>>

    @Transaction
    @Query("SELECT * FROM routines ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<RoutineFull>

    @Transaction
    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun get(id: String): RoutineFull?

    @Transaction
    @Query("SELECT * FROM routines WHERE id = :id")
    fun observe(id: String): Flow<RoutineFull?>
}

@Dao
interface ProgramDao {
    @Query("SELECT * FROM programs ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<ProgramEntity>>

    @Query("SELECT * FROM programs")
    suspend fun getAll(): List<ProgramEntity>

    @Query("SELECT * FROM programs WHERE id = :id")
    suspend fun get(id: String): ProgramEntity?

    @Query("SELECT * FROM programs WHERE id = :id")
    fun observe(id: String): Flow<ProgramEntity?>

    @Upsert
    suspend fun upsert(program: ProgramEntity)

    @Upsert
    suspend fun upsertAll(programs: List<ProgramEntity>)

    @Query("DELETE FROM programs WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM programs")
    suspend fun deleteAll()
}
