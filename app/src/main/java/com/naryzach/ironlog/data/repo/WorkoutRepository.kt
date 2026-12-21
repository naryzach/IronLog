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
import com.naryzach.ironlog.domain.PercentBase
import com.naryzach.ironlog.domain.PlannedSet
import com.naryzach.ironlog.domain.Programs
import com.naryzach.ironlog.domain.RoutineSupersets
import com.naryzach.ironlog.domain.SetFill
import com.naryzach.ironlog.domain.SetPlan
import com.naryzach.ironlog.domain.SetSeed
import com.naryzach.ironlog.domain.SetStructure
import com.naryzach.ironlog.domain.Supersets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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
    val exerciseWorkoutCounts: Flow<Map<String, Int>> = dao.observeExerciseWorkoutCounts()
        .map { list -> list.associate { it.exerciseId to it.count } }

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
        val programOverrides = if (Programs.isPresetRoutine(routineId)) db.programDao().getAll() else emptyList()
        if (programOverrides.isNotEmpty()) Programs.setOverrides(programOverrides)
        val presetMatch = Programs.lookup(routineId, programOverrides)
        val decodedPlans = routine.orderedItems.map { SetPlan.decode(it.setPlan) }
        val needsSettings = presetMatch != null || decodedPlans.any { p -> p?.any { it.oneRmPercent != null || it.isTrainingWeight } == true }
        val settingsSnapshot = if (needsSettings) currentSettings() else null
        val workoutId = id()
        dao.upsertWorkout(WorkoutEntity(workoutId, routine.routine.name, System.currentTimeMillis(), routineId = routineId))
        // a routine's superset ids only mean something inside that routine: each workout gets its own
        val supersetIds = RoutineSupersets.normalize(routine.orderedItems.map { it.supersetId })
        val supersetGroups = HashMap<String, String>()
        routine.orderedItems.forEachIndexed { index, item ->
            val entryId = id()
            val prev = previousFor(item.exerciseId, workoutId)
            var resolvedTmKg: Double? = null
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
                    val equipment = exerciseDao.get(item.exerciseId)?.equipment
                    resolvedTmKg = Programs.resolvePresetTrainingMaxKg(presetEx, settingsSnapshot, history, currentRoutineId = routineId)
                    Programs.generateSets(
                        presetExercise = presetEx,
                        equipment = equipment,
                        currentRoutineId = routineId,
                        settings = settingsSnapshot,
                        exerciseHistory = history,
                        previousFallback = prevSnap,
                    )
                } else null
            } else null
            val resolved = if (dynamicSeeds != null) {
                ResolvedEntrySeeds(dynamicSeeds, resolvedTmKg)
            } else {
                resolvePlannedSeeds(
                    exerciseId = item.exerciseId,
                    plan = decodedPlans[index],
                    targetSets = item.targetSets,
                    previous = prev,
                    excludeWorkoutId = workoutId,
                    settings = settingsSnapshot,
                )
            }
            dao.upsertEntry(
                WorkoutExerciseEntity(
                    entryId, workoutId, item.exerciseId, index, item.notes, item.restSeconds,
                    supersetId = supersetIds[index]?.let { supersetGroups.getOrPut(it) { id() } },
                    trainingMaxKg = resolved.trainingMaxKg,
                    defaultTrainingMaxKg = resolved.trainingMaxKg,
                ),
            )
            dao.upsertSets(resolved.seeds.mapIndexed { i, s ->
                SetEntity(
                    id(), entryId, i,
                    weightKg = s.weightKg, reps = s.reps, type = s.type,
                    isTrainingWeight = s.isTrainingWeight,
                    trainingWeightPercent = s.trainingWeightPercent,
                    trainingMaxPercent = s.trainingMaxPercent,
                )
            })
        }
        workoutId
    }

    /**
     * Starts a workout from routine-style [items] without saving a routine - for a one-off suggestion that should not
     * pile up in "Your routines". Sets start the same way as in [startFromRoutine].
     */
    suspend fun startFromItems(name: String, items: List<RoutineDraftItem>): String = db.withTransaction {
        dao.getActive()?.id?.let { return@withTransaction it }
        val needsSettings = items.any { item -> item.plan?.any { it.oneRmPercent != null || it.isTrainingWeight } == true }
        val settingsSnapshot = if (needsSettings) currentSettings() else null
        val workoutId = id()
        dao.upsertWorkout(WorkoutEntity(workoutId, name, System.currentTimeMillis()))
        val supersetIds = RoutineSupersets.normalize(items.map { it.supersetId })
        val supersetGroups = HashMap<String, String>()
        items.forEachIndexed { index, item ->
            val entryId = id()
            val resolved = resolvePlannedSeeds(
                exerciseId = item.exerciseId,
                plan = item.plan,
                targetSets = item.targetSets,
                previous = previousFor(item.exerciseId, workoutId),
                excludeWorkoutId = workoutId,
                settings = settingsSnapshot,
            )
            dao.upsertEntry(
                WorkoutExerciseEntity(
                    entryId, workoutId, item.exerciseId, index, item.notes, item.restSeconds,
                    supersetId = supersetIds[index]?.let { supersetGroups.getOrPut(it) { id() } },
                    trainingMaxKg = resolved.trainingMaxKg,
                    defaultTrainingMaxKg = resolved.trainingMaxKg,
                ),
            )
            dao.upsertSets(resolved.seeds.mapIndexed { i, s ->
                SetEntity(
                    id(), entryId, i,
                    weightKg = s.weightKg, reps = s.reps, type = s.type,
                    isTrainingWeight = s.isTrainingWeight,
                    trainingWeightPercent = s.trainingWeightPercent,
                    trainingMaxPercent = s.trainingMaxPercent,
                )
            })
        }
        workoutId
    }

    private class ResolvedEntrySeeds(val seeds: List<SetSeed>, val trainingMaxKg: Double? = null)

    private suspend fun resolvePlannedSeeds(
        exerciseId: String,
        plan: List<PlannedSet>?,
        targetSets: Int,
        previous: List<SetEntity>,
        excludeWorkoutId: String,
        settings: AppSettings?,
    ): ResolvedEntrySeeds {
        val usesPercent = plan?.any { it.oneRmPercent != null } == true
        if (!usesPercent || settings == null) {
            return ResolvedEntrySeeds(SetStructure.forRoutine(plan, targetSets, previous))
        }
        val allTmSets = plan.orEmpty().filter { it.oneRmPercent != null && it.percentBase == PercentBase.TRAINING_MAX }
        val unresolvedSets = plan.orEmpty().filter { it.oneRmPercent != null && (it.referenceOneRmKg == null || it.referenceOneRmKg <= 0.0) }
        val needsOneRm = unresolvedSets.any { it.percentBase == PercentBase.ONE_RM }
        val needsTm = unresolvedSets.any { it.percentBase == PercentBase.TRAINING_MAX }
        val needsWorking = unresolvedSets.any { it.percentBase == PercentBase.WORKING_WEIGHT }
        val prevWorkingMax = if (needsWorking) {
            previous.filter { it.type != SetType.WARMUP && it.weightKg > 0.0 }.maxOfOrNull { it.weightKg } ?: 0.0
        } else 0.0
        val equipment = exerciseDao.get(exerciseId)?.equipment
        val autoOneRmKg = if (needsOneRm || needsTm || (needsWorking && prevWorkingMax <= 0.0)) {
            resolveOneRmForExerciseKg(exerciseId, excludeWorkoutId, settings)
        } else 0.0
        val autoTrainingMaxKg = if (needsTm && autoOneRmKg > 0.0) {
            SetStructure.deriveTrainingMaxKg(autoOneRmKg, equipment, settings)
        } else 0.0
        val autoWorkingWeightKg = if (needsWorking) {
            prevWorkingMax.takeIf { it > 0.0 } ?: SetStructure.deriveWorkingWeightKg(autoOneRmKg, plan, equipment, settings)
        } else 0.0
        val entryTmKg = if (allTmSets.isNotEmpty()) {
            allTmSets.firstNotNullOfOrNull { it.referenceOneRmKg?.takeIf { kg -> kg > 0.0 } } ?: autoTrainingMaxKg
        } else null
        return ResolvedEntrySeeds(
            seeds = SetStructure.forRoutine(
                plan = plan,
                targetSets = targetSets,
                previous = previous,
                autoOneRmKg = autoOneRmKg,
                autoTrainingMaxKg = autoTrainingMaxKg,
                autoWorkingWeightKg = autoWorkingWeightKg,
                equipment = equipment,
                settings = settings,
            ),
            trainingMaxKg = entryTmKg,
        )
    }

    private suspend fun resolveOneRmForExerciseKg(
        exerciseId: String,
        excludeWorkoutId: String,
        settings: AppSettings,
    ): Double {
        val cutoff = System.currentTimeMillis() - 90L * 24 * 60 * 60 * 1000
        val workouts = dao.recentFinishedForExercise(exerciseId, excludeWorkoutId)
        if (workouts.isNotEmpty()) {
            val sessions = workouts.map { wf ->
                val exSets = wf.orderedEntries
                    .filter { it.entry.exerciseId == exerciseId }
                    .flatMap { it.orderedSets }
                    .map { LoggedSetSnapshot(it.type, it.weightKg, it.reps, it.completed) }
                LoggedLiftSession(wf.workout.routineId, wf.workout.startedAt, exSets)
            }
            val recent = sessions.filter { it.startedAt >= cutoff }
            val estimated = Programs.estimateOneRepMaxKg(recent.ifEmpty { sessions }, settings.oneRmFormula)
            if (estimated != null && estimated > 0.0) return estimated
        }
        settings.programOneRmKg[exerciseId]?.takeIf { it > 0.0 }?.let { return it }
        settings.trainingMaxKg[exerciseId]?.takeIf { it > 0.0 }?.div(0.90)?.let { return it }
        return 0.0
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

    /** Logs a workout that already happened (empty - add exercises to it afterward). */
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

    /**
     * Updates [entryId]'s Training Max during a workout and recalculates uncompleted `%TM` sets (including warm-ups).
     * When [saveAsDefault] is true, updates `defaultTrainingMaxKg` and persists the custom TM back to the custom
     * routine if the workout came from one; returns true when saved to a custom routine (so callers only save to
     * global program TM settings when false).
     */
    suspend fun updateEntryTrainingMax(
        entryId: String,
        trainingMaxKg: Double,
        saveAsDefault: Boolean = false,
    ): Boolean = db.withTransaction {
        val entry = dao.getEntry(entryId) ?: return@withTransaction false
        val nextTmKg = trainingMaxKg.coerceAtLeast(0.0)
        val nextDefault = if (saveAsDefault && nextTmKg > 0.0) nextTmKg else entry.defaultTrainingMaxKg
        dao.upsertEntry(entry.copy(trainingMaxKg = nextTmKg, defaultTrainingMaxKg = nextDefault))
        val sets = dao.getSets(entryId)
        val equipment = exerciseDao.get(entry.exerciseId)?.equipment
        val updated = SetStructure.syncFromTrainingMax(sets, nextTmKg, equipment, currentSettings())
        if (updated.isNotEmpty()) dao.upsertSets(updated)

        if (!saveAsDefault || nextTmKg <= 0.0) return@withTransaction false
        val workout = dao.getWorkout(entry.workoutId) ?: return@withTransaction false
        val routineId = workout.routineId ?: return@withTransaction false
        if (Programs.lookup(routineId) != null) return@withTransaction false

        val routine = routineDao.get(routineId) ?: return@withTransaction false
        val items = routine.orderedItems
        val targetItem = items.getOrNull(entry.position)?.takeIf { it.exerciseId == entry.exerciseId }
            ?: items.firstOrNull { it.exerciseId == entry.exerciseId }
            ?: return@withTransaction false
        val decoded = SetPlan.decode(targetItem.setPlan) ?: return@withTransaction false
        if (decoded.none { it.percentBase == PercentBase.TRAINING_MAX }) return@withTransaction false
        val updatedPlan = decoded.map { s ->
            if (s.oneRmPercent != null && s.percentBase == PercentBase.TRAINING_MAX) s.copy(referenceOneRmKg = nextTmKg) else s
        }
        routineDao.upsertItems(listOf(targetItem.copy(setPlan = SetPlan.encode(updatedPlan))))
        true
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
        // the neighbor's old group (if different) is merged in so no one is left behind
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

    suspend fun updateSet(set: SetEntity) = db.withTransaction {
        dao.upsertSet(set)
        if (set.isTrainingWeight) {
            syncTrainingWeightDependents(set.workoutExerciseId, set.weightKg)
        }
    }

    suspend fun deleteSet(setId: String) = dao.deleteSet(setId)

    /** Convenience for the set row's "done" tick; records when it was completed. */
    suspend fun setCompleted(set: SetEntity, completed: Boolean) = db.withTransaction {
        dao.upsertSet(set.copy(completed = completed, completedAt = if (completed) System.currentTimeMillis() else null))
        if (set.isTrainingWeight) {
            syncTrainingWeightDependents(set.workoutExerciseId, set.weightKg)
        }
    }

    /** Recalculates uncompleted percentage-based sets (including warm-ups) from the Training Weight anchor set. */
    private suspend fun syncTrainingWeightDependents(entryId: String, trainingWeightKg: Double) {
        val sets = dao.getSets(entryId)
        val entry = dao.getEntry(entryId) ?: return
        val equipment = exerciseDao.get(entry.exerciseId)?.equipment
        val updated = SetStructure.syncFromTrainingWeight(sets, trainingWeightKg, equipment, currentSettings())
        if (updated.isNotEmpty()) dao.upsertSets(updated)
    }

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
                    supersetId = e.entry.supersetId,
                )
            },
        )
    }
}
