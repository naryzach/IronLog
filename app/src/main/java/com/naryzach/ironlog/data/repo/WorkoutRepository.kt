package com.naryzach.ironlog.data.repo

import androidx.room.withTransaction
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.db.AppDatabase
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.SetRecord
import com.naryzach.ironlog.data.db.WorkoutEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseEntity
import com.naryzach.ironlog.data.db.WorkoutFull
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.LoggedLiftSession
import com.naryzach.ironlog.domain.LoggedSetSnapshot
import com.naryzach.ironlog.domain.Programs
import com.naryzach.ironlog.domain.SetFill
import com.naryzach.ironlog.domain.SetPlan
import com.naryzach.ironlog.domain.SetStructure
import com.naryzach.ironlog.domain.Supersets
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * @param sameWorkoutPrevious the "previous" column setting: when on, an exercise's previous numbers come from the
 *   last time you did this same workout (same routine or name), falling back to its last time anywhere.
 */
class WorkoutRepository(
    private val db: AppDatabase,
    private val sameWorkoutPrevious: suspend () -> Boolean = { false },
    private val currentSettings: suspend () -> AppSettings = { AppSettings() },
) {
    private val dao = db.workoutDao()
    private val exerciseDao = db.exerciseDao()
    private val routineDao = db.routineDao()

    val activeWorkout: Flow<WorkoutEntity?> = dao.observeActive()
    val finishedWorkouts: Flow<List<WorkoutFull>> = dao.observeFinishedFull()
    val setRecords: Flow<List<SetRecord>> = dao.observeSetRecords()
    // more than the picker shows: it drops the ones already in the workout, and still wants a full list
    val recentExerciseIds: Flow<List<String>> = dao.observeRecentExerciseIds(30)

    fun observe(id: String): Flow<WorkoutFull?> = dao.observeFull(id)
    suspend fun get(id: String): WorkoutFull? = dao.getFull(id)
    suspend fun activeId(): String? = dao.getActive()?.id

    private fun id() = UUID.randomUUID().toString()

    // ---- starting ----------------------------------------------------------------------------

    /** Starts a blank workout, or returns the id of the one already in progress. */
    suspend fun startEmpty(name: String = "Workout"): String = db.withTransaction {
        dao.getActive()?.id ?: id().also { dao.upsertWorkout(WorkoutEntity(it, name, System.currentTimeMillis())) }
    }

    /**
     * Starts a workout from a routine. Sets start empty: the numbers from your last session show as placeholders
     * (and are taken when you tick a set without typing).
     */
    suspend fun startFromRoutine(routineId: String): String = db.withTransaction {
        dao.getActive()?.id?.let { return@withTransaction it }
        val routine = routineDao.get(routineId) ?: return@withTransaction startEmpty()
        val presetMatch = Programs.lookup(routineId)
        val settingsSnapshot = if (presetMatch != null) currentSettings() else null
        val workoutId = id()
        dao.upsertWorkout(WorkoutEntity(workoutId, routine.routine.name, System.currentTimeMillis(), routineId = routineId))
        routine.orderedItems.forEachIndexed { index, item ->
            val entryId = id()
            dao.upsertEntry(WorkoutExerciseEntity(entryId, workoutId, item.exerciseId, index, item.notes, item.restSeconds))
            val prev = previousFor(item.exerciseId, workoutId)
            val dynamicSeeds = if (presetMatch != null && settingsSnapshot != null) {
                val presetEx = presetMatch.second.exercises.getOrNull(index)
                    ?.takeIf { it.exerciseId == item.exerciseId }
                    ?: presetMatch.second.exercises.firstOrNull { it.exerciseId == item.exerciseId }
                if (presetEx != null) {
                    val history = dao.recentFinishedForExercise(item.exerciseId, workoutId).map { wf ->
                        val exSets = wf.orderedEntries
                            .filter { it.entry.exerciseId == item.exerciseId }
                            .flatMap { it.orderedSets }
                            .map { LoggedSetSnapshot(it.type, it.weightKg, it.reps, it.completed) }
                        LoggedLiftSession(wf.workout.routineId, wf.workout.startedAt, exSets)
                    }
                    val prevSnap = prev.map { LoggedSetSnapshot(it.type, it.weightKg, it.reps, it.completed) }
                    Programs.generateSets(
                        scheme = presetEx.scheme,
                        exerciseId = item.exerciseId,
                        targetSets = item.targetSets,
                        repsMin = item.repsMin,
                        repsMax = item.repsMax,
                        currentRoutineId = routineId,
                        settings = settingsSnapshot,
                        exerciseHistory = history,
                        previousFallback = prevSnap,
                    )
                } else null
            } else null
            // detailed: exactly the sets the routine spells out; simple: last time's warm-ups plus the working sets,
            // each remembering whether it was a drop set or a failure set
            val seeds = dynamicSeeds ?: SetStructure.forRoutine(SetPlan.decode(item.setPlan), item.targetSets, prev)
            dao.upsertSets(seeds.mapIndexed { i, s -> SetEntity(id(), entryId, i, weightKg = s.weightKg, reps = s.reps, type = s.type) })
        }
        workoutId
    }

    /**
     * Starts a workout from routine-style [items] without saving a routine - for a one-off suggestion that should not
     * pile up in "Your routines". Sets start the same way as in [startFromRoutine].
     */
    suspend fun startFromItems(name: String, items: List<RoutineDraftItem>): String = db.withTransaction {
        dao.getActive()?.id?.let { return@withTransaction it }
        val workoutId = id()
        dao.upsertWorkout(WorkoutEntity(workoutId, name, System.currentTimeMillis()))
        items.forEachIndexed { index, item ->
            val entryId = id()
            dao.upsertEntry(WorkoutExerciseEntity(entryId, workoutId, item.exerciseId, index, item.notes, item.restSeconds))
            val seeds = SetStructure.forRoutine(item.plan, item.targetSets, previousFor(item.exerciseId, workoutId))
            dao.upsertSets(seeds.mapIndexed { i, s -> SetEntity(id(), entryId, i, weightKg = s.weightKg, reps = s.reps, type = s.type) })
        }
        workoutId
    }

    /** Repeats a previous workout: same exercises, supersets, set count and set types; the numbers start empty like any new workout. */
    suspend fun startFromWorkout(sourceId: String): String = db.withTransaction {
        dao.getActive()?.id?.let { return@withTransaction it }
        val src = dao.getFull(sourceId) ?: return@withTransaction startEmpty()
        val workoutId = id()
        dao.upsertWorkout(WorkoutEntity(workoutId, src.workout.name, System.currentTimeMillis(), routineId = src.workout.routineId))
        val groups = HashMap<String, String>()
        src.orderedEntries.forEachIndexed { index, e ->
            val entryId = id()
            val group = e.entry.supersetId?.let { groups.getOrPut(it) { id() } }
            dao.upsertEntry(WorkoutExerciseEntity(entryId, workoutId, e.entry.exerciseId, index, e.entry.notes, e.entry.restSeconds, group))
            dao.upsertSets(e.orderedSets.mapIndexed { i, s -> SetEntity(id(), entryId, i, type = s.type) })
        }
        workoutId
    }

    // ---- editing the workout -----------------------------------------------------------------

    suspend fun rename(workoutId: String, name: String) {
        dao.getFull(workoutId)?.let { dao.upsertWorkout(it.workout.copy(name = name)) }
    }

    suspend fun setNotes(workoutId: String, notes: String) {
        dao.getFull(workoutId)?.let { dao.upsertWorkout(it.workout.copy(notes = notes)) }
    }

    suspend fun setStartTime(workoutId: String, startedAt: Long) {
        dao.getFull(workoutId)?.let { w ->
            val finished = w.workout.finishedAt?.let { maxOf(it, startedAt) }
            dao.upsertWorkout(w.workout.copy(startedAt = startedAt, finishedAt = finished))
        }
    }

    /** Logs a workout that already happened (empty - add exercises to it afterwards). */
    suspend fun createPast(startedAt: Long, name: String = "Workout"): String {
        val workoutId = id()
        dao.upsertWorkout(WorkoutEntity(workoutId, name, startedAt, finishedAt = startedAt + 45 * 60_000L))
        return workoutId
    }

    /** Adds exercises to the end of the workout; with [superset] (and two or more) they form one superset. */
    suspend fun addExercises(workoutId: String, exerciseIds: List<String>, superset: Boolean = false) = db.withTransaction {
        val group = if (superset && exerciseIds.size > 1) id() else null
        exerciseIds.forEach { addExercise(workoutId, it, group) }
    }

    suspend fun addExercise(workoutId: String, exerciseId: String, supersetId: String? = null): String = db.withTransaction {
        val entryId = id()
        val position = dao.maxEntryPosition(workoutId) + 1
        // a workout that is already finished has no "tick it off" step: its new sets count as done and carry real numbers
        val alreadyDone = dao.finishedAt(workoutId) != null
        dao.upsertEntry(WorkoutExerciseEntity(entryId, workoutId, exerciseId, position, supersetId = supersetId))
        val prev = previousFor(exerciseId, workoutId)
        val now = System.currentTimeMillis()
        // the same shape as last time - how many sets, and which were warm-ups, drop sets or failure sets
        dao.upsertSets(SetStructure.fromPrevious(prev).mapIndexed { i, seed ->
            val p = if (alreadyDone) prev.getOrNull(i) ?: prev.lastOrNull() else null
            SetEntity(
                id(), entryId, i, weightKg = p?.weightKg ?: 0.0, reps = p?.reps ?: if (alreadyDone) 10 else 0,
                durationSec = p?.durationSec ?: 0, type = seed.type, completed = alreadyDone, completedAt = if (alreadyDone) now else null,
            )
        })
        entryId
    }

    suspend fun removeEntry(workoutId: String, entryId: String) = db.withTransaction {
        dao.deleteEntry(entryId)
        clearBrokenSupersets(workoutId)
    }

    suspend fun setEntryNotes(entryId: String, notes: String) {
        dao.getEntry(entryId)?.let { dao.upsertEntry(it.copy(notes = notes)) }
    }

    /** Swaps the exercise on [entryId] while keeping all of its existing sets, notes, and superset membership intact. */
    suspend fun replaceExercise(entryId: String, newExerciseId: String) {
        val entry = dao.getEntry(entryId) ?: return
        if (entry.exerciseId == newExerciseId) return
        dao.upsertEntry(entry.copy(exerciseId = newExerciseId))
    }

    suspend fun moveEntry(workoutId: String, entryId: String, delta: Int) = db.withTransaction {
        val entries = dao.getFull(workoutId)?.orderedEntries?.map { it.entry } ?: return@withTransaction
        val from = entries.indexOfFirst { it.id == entryId }
        val to = (from + delta).coerceIn(0, entries.lastIndex)
        if (from < 0 || from == to) return@withTransaction
        val reordered = entries.toMutableList().apply { add(to, removeAt(from)) }
        dao.upsertEntries(reordered.mapIndexed { i, e -> e.copy(position = i) })
        clearBrokenSupersets(workoutId)
    }

    /** Commits a new order of exercise entries after drag-reordering. */
    suspend fun reorderEntries(workoutId: String, orderedEntryIds: List<String>) = db.withTransaction {
        val entries = dao.getFull(workoutId)?.orderedEntries?.map { it.entry } ?: return@withTransaction
        val byId = entries.associateBy { it.id }
        val seen = orderedEntryIds.toSet()
        val reordered = orderedEntryIds.mapNotNull { byId[it] } + entries.filter { it.id !in seen }
        dao.upsertEntries(reordered.mapIndexed { i, e -> e.copy(position = i) })
        clearBrokenSupersets(workoutId)
    }

    /** Joins [entryId] with the exercise below it into one superset (or into the superset that exercise is already in). */
    suspend fun linkWithNext(workoutId: String, entryId: String) = db.withTransaction {
        val entries = dao.getFull(workoutId)?.orderedEntries?.map { it.entry } ?: return@withTransaction
        val i = entries.indexOfFirst { it.id == entryId }
        if (i < 0) return@withTransaction
        val next = entries.getOrNull(i + 1) ?: return@withTransaction
        val group = entries[i].supersetId ?: next.supersetId ?: id()
        // the neighbour's old group (if different) is merged in so no one is left behind
        val absorbed = setOfNotNull(entries[i].supersetId, next.supersetId)
        dao.upsertEntries(entries.filter { it.id == entryId || it.id == next.id || it.supersetId in absorbed }.map { it.copy(supersetId = group) })
        clearBrokenSupersets(workoutId)
    }

    /** Takes [entryId] out of its superset. */
    suspend fun leaveSuperset(workoutId: String, entryId: String) = db.withTransaction {
        dao.getEntry(entryId)?.let { dao.upsertEntry(it.copy(supersetId = null)) }
        clearBrokenSupersets(workoutId)
    }

    /** Clears the superset id from entries that no longer sit next to a partner. */
    private suspend fun clearBrokenSupersets(workoutId: String) {
        val full = dao.getFull(workoutId) ?: return
        val broken = Supersets.orphans(full.orderedEntries)
        if (broken.isNotEmpty()) dao.upsertEntries(broken.map { it.entry.copy(supersetId = null) })
    }

    /**
     * Adds a set. In a workout in progress it starts empty (the placeholder suggests last time's numbers); in a
     * finished workout it copies the previous set, since there is no tick step to fill it in.
     */
    suspend fun addSet(entryId: String): String = db.withTransaction {
        val sets = dao.getSets(entryId)
        val last = sets.lastOrNull()
        val setId = id()
        val alreadyDone = dao.finishedAtForEntry(entryId) != null
        val copy = if (alreadyDone) last else null
        dao.upsertSet(
            SetEntity(setId, entryId, (last?.position ?: -1) + 1,
                weightKg = copy?.weightKg ?: 0.0, reps = copy?.reps ?: if (alreadyDone) 10 else 0, durationSec = copy?.durationSec ?: 0,
                type = if (last?.type == SetType.WARMUP) SetType.NORMAL else last?.type ?: SetType.NORMAL,
                completed = alreadyDone, completedAt = if (alreadyDone) System.currentTimeMillis() else null)
        )
        setId
    }

    /** Inserts a new warm-up set right after any existing warm-ups (before the working sets). */
    suspend fun addWarmup(entryId: String): String = db.withTransaction {
        val sets = dao.getSets(entryId).sortedBy { it.position }
        val insertAt = sets.takeWhile { it.type == SetType.WARMUP }.size
        val shifted = sets.filter { it.position >= insertAt }.map { it.copy(position = it.position + 1) }
        dao.upsertSets(shifted)
        val setId = id()
        dao.upsertSet(
            SetEntity(
                id = setId,
                workoutExerciseId = entryId,
                position = insertAt,
                type = SetType.WARMUP,
            )
        )
        setId
    }

    suspend fun updateSet(set: SetEntity) = dao.upsertSet(set)

    suspend fun deleteSet(setId: String) = dao.deleteSet(setId)

    /** Convenience for the set row's "done" tick; records when it was completed. */
    suspend fun setCompleted(set: SetEntity, completed: Boolean) =
        dao.upsertSet(set.copy(completed = completed, completedAt = if (completed) System.currentTimeMillis() else null))

    // ---- finishing ---------------------------------------------------------------------------

    fun incompleteSetCount(w: WorkoutFull): Int = w.entries.sumOf { e -> e.sets.count { !it.completed } }

    /**
     * Finishes the workout. Unfinished sets are either ticked off ([completeAll], taking last time's numbers for
     * anything left empty; a set with no numbers at all is dropped) or discarded; exercises left with no sets are
     * dropped. A workout with nothing in it is deleted and null returned.
     */
    suspend fun finish(workoutId: String, completeAll: Boolean): WorkoutFull? = db.withTransaction {
        val w = dao.getFull(workoutId) ?: return@withTransaction null
        val now = System.currentTimeMillis()
        for (e in w.orderedEntries) {
            val track = exerciseDao.get(e.entry.exerciseId)?.trackType
            val prev = if (completeAll) previousFor(e.entry.exerciseId, workoutId) else emptyList()
            val ordered = e.orderedSets.toMutableList()
            ordered.forEachIndexed { i, s ->
                if (s.completed) return@forEachIndexed
                if (!completeAll) { dao.deleteSet(s.id); return@forEachIndexed }
                val filled = SetFill.fill(s, SetFill.placeholder(i, ordered, prev), track)
                if (SetFill.isBlank(filled)) dao.deleteSet(s.id)
                else {
                    ordered[i] = filled.copy(completed = true, completedAt = now)
                    dao.upsertSet(ordered[i])
                }
            }
        }
        for (e in dao.getFull(workoutId)!!.entries) if (e.sets.isEmpty()) dao.deleteEntry(e.entry.id)
        clearBrokenSupersets(workoutId)
        val after = dao.getFull(workoutId)!!
        if (after.entries.isEmpty()) {
            dao.deleteWorkout(workoutId); null
        } else {
            dao.upsertWorkout(after.workout.copy(finishedAt = maxOf(now, after.workout.startedAt)))
            dao.getFull(workoutId)
        }
    }

    suspend fun discard(workoutId: String) = dao.deleteWorkout(workoutId)

    suspend fun delete(workoutId: String) = dao.deleteWorkout(workoutId)

    // ---- derived lookups ---------------------------------------------------------------------

    /**
     * Completed sets of the last finished session of this exercise, for the "previous" column. With the
     * same-workout setting on, the last time you did this exercise in this same workout wins; if there is none,
     * it is simply the last time you did the exercise.
     */
    suspend fun previousSets(exerciseId: String, excludeWorkoutId: String): List<SetEntity> = previousFor(exerciseId, excludeWorkoutId)

    private suspend fun previousFor(exerciseId: String, workoutId: String): List<SetEntity> {
        if (sameWorkoutPrevious()) {
            val w = dao.getWorkout(workoutId)
            // an unnamed "Workout" with no routine is not a recurring workout, so it narrows nothing
            if (w != null && (w.routineId != null || !w.name.trim().equals("Workout", ignoreCase = true))) {
                val scoped = dao.previousSetsInSameWorkout(exerciseId, workoutId, w.name, w.routineId)
                if (scoped.isNotEmpty()) return scoped
            }
        }
        return dao.previousSets(exerciseId, workoutId)
    }

    suspend fun saveAsRoutine(workoutId: String, name: String, routines: RoutineRepository): String? {
        val w = dao.getFull(workoutId) ?: return null
        return routines.save(
            null, name, "",
            w.orderedEntries.map { e ->
                val reps = e.sets.map { it.reps }.filter { it > 0 }
                RoutineDraftItem(
                    exerciseId = e.entry.exerciseId,
                    targetSets = e.sets.count { it.type != SetType.WARMUP }.coerceAtLeast(1),
                    repsMin = reps.minOrNull() ?: 8,
                    repsMax = reps.maxOrNull() ?: 12,
                    restSeconds = e.entry.restSeconds,
                    notes = e.entry.notes,
                )
            },
        )
    }
}
