package com.naryzach.ironlog.data.repo

import androidx.room.withTransaction
import com.naryzach.ironlog.data.db.AppDatabase
import com.naryzach.ironlog.data.db.RoutineEntity
import com.naryzach.ironlog.data.db.RoutineExerciseEntity
import com.naryzach.ironlog.data.db.RoutineFull
import com.naryzach.ironlog.domain.PlannedSet
import com.naryzach.ironlog.domain.RoutineSupersets
import com.naryzach.ironlog.domain.SetPlan
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** Editable draft of a routine item; ids are regenerated on save. */
data class RoutineDraftItem(
    val exerciseId: String,
    val targetSets: Int = 3,
    val repsMin: Int = 8,
    val repsMax: Int = 12,
    val restSeconds: Int? = null,
    val notes: String = "",
    /** Detailed mode: every set spelled out (warm-ups, weights, reps). Null = simple mode, just sets and reps. */
    val plan: List<PlannedSet>? = null,
    /** The detailed sets of an item switched to simple, so switching back in the editor brings them back. Never saved. */
    val stashedPlan: List<PlannedSet>? = null,
    val uid: String = UUID.randomUUID().toString(),
    /** Neighbors that share this id are one superset (see [RoutineSupersets]); null = a normal exercise. */
    val supersetId: String? = null,
) {
    companion object {
        fun from(e: RoutineExerciseEntity) = RoutineDraftItem(
            e.exerciseId, e.targetSets, e.repsMin, e.repsMax, e.restSeconds, e.notes, plan = SetPlan.decode(e.setPlan), uid = e.id,
            supersetId = e.supersetId,
        )
    }
}

/** Switches an exercise to detailed mode: its stashed sets if it had any, otherwise one working set per simple set. */
fun RoutineDraftItem.toDetailed(): RoutineDraftItem =
    if (plan != null) this else copy(plan = stashedPlan ?: List(targetSets.coerceAtLeast(1)) { PlannedSet(reps = repsMax) }, stashedPlan = null)

/** Back to simple mode: the working sets and their rep range stay, the warm-ups go (a simple routine copies them from last time). */
fun RoutineDraftItem.toSimple(): RoutineDraftItem {
    val p = plan ?: return this
    val range = SetPlan.repsRange(p)
    return copy(
        plan = null, stashedPlan = p, targetSets = SetPlan.workingSets(p).coerceAtLeast(1),
        repsMin = range?.first ?: repsMin, repsMax = range?.last ?: repsMax,
    )
}

class RoutineRepository(private val db: AppDatabase) {
    private val dao = db.routineDao()

    val routines: Flow<List<RoutineFull>> = dao.observeAll()

    suspend fun get(id: String): RoutineFull? = dao.get(id)

    suspend fun save(id: String?, name: String, notes: String, items: List<RoutineDraftItem>): String =
        db.withTransaction {
            val now = System.currentTimeMillis()
            val routineId = id ?: UUID.randomUUID().toString()
            val created = id?.let { dao.get(it)?.routine?.createdAt } ?: now
            dao.upsertRoutine(RoutineEntity(routineId, name.trim().ifBlank { "Untitled routine" }, notes, created, now))
            dao.deleteItems(routineId)
            val supersets = RoutineSupersets.normalize(items.map { it.supersetId })
            dao.upsertItems(items.mapIndexed { i, it ->
                // a detailed item keeps the plain numbers in step with its sets, so everything that only knows
                // "3 sets of 8-12" (the routine list, the start sheet, an export read by an older app) stays right
                val plan = it.plan?.takeIf { p -> p.isNotEmpty() }
                val range = plan?.let(SetPlan::repsRange)
                val sets = plan?.let { p -> SetPlan.workingSets(p).coerceAtLeast(1) } ?: it.targetSets
                val min = (range?.first ?: it.repsMin).coerceIn(1, 100)
                val max = (range?.last ?: it.repsMax).coerceIn(min, 100)
                RoutineExerciseEntity(
                    id = UUID.randomUUID().toString(),
                    routineId = routineId,
                    exerciseId = it.exerciseId,
                    position = i,
                    targetSets = sets.coerceIn(1, 20),
                    repsMin = min,
                    repsMax = max,
                    restSeconds = it.restSeconds,
                    notes = it.notes,
                    setPlan = plan?.let(SetPlan::encode),
                    supersetId = supersets[i],
                )
            })
            routineId
        }

    suspend fun delete(id: String) = dao.deleteRoutine(id)

    suspend fun duplicate(id: String): String? {
        val src = dao.get(id) ?: return null
        return save(
            null, src.routine.name + " (copy)", src.routine.notes,
            src.orderedItems.map { RoutineDraftItem.from(it) },
        )
    }
}
