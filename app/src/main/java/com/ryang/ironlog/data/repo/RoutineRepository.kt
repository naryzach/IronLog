package com.ryang.ironlog.data.repo

import androidx.room.withTransaction
import com.ryang.ironlog.data.db.AppDatabase
import com.ryang.ironlog.data.db.RoutineEntity
import com.ryang.ironlog.data.db.RoutineExerciseEntity
import com.ryang.ironlog.data.db.RoutineFull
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
)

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
            dao.upsertItems(items.mapIndexed { i, it ->
                RoutineExerciseEntity(
                    id = UUID.randomUUID().toString(),
                    routineId = routineId,
                    exerciseId = it.exerciseId,
                    position = i,
                    targetSets = it.targetSets.coerceIn(1, 20),
                    repsMin = it.repsMin.coerceIn(1, 100),
                    repsMax = it.repsMax.coerceIn(it.repsMin.coerceIn(1, 100), 100),
                    restSeconds = it.restSeconds,
                    notes = it.notes,
                )
            })
            routineId
        }

    suspend fun delete(id: String) = dao.deleteRoutine(id)

    suspend fun duplicate(id: String): String? {
        val src = dao.get(id) ?: return null
        return save(
            null, src.routine.name + " (copy)", src.routine.notes,
            src.orderedItems.map { RoutineDraftItem(it.exerciseId, it.targetSets, it.repsMin, it.repsMax, it.restSeconds, it.notes) },
        )
    }
}
