package com.naryzach.ironlog.data.repo

import com.naryzach.ironlog.data.db.AppDatabase
import com.naryzach.ironlog.data.db.ProgramEntity
import com.naryzach.ironlog.data.settings.SettingsRepository
import com.naryzach.ironlog.domain.PresetDay
import com.naryzach.ironlog.domain.PresetProgram
import com.naryzach.ironlog.domain.ProgramInfo
import com.naryzach.ironlog.domain.Programs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import java.util.UUID

/** Manages custom programs and modifications/hiding of built-in preset programs. */
class ProgramRepository(
    private val db: AppDatabase,
    private val settings: SettingsRepository,
) {
    private val dao = db.programDao()

    val overrides: Flow<List<ProgramEntity>> = dao.observeAll().onEach { Programs.setOverrides(it) }

    suspend fun loadIntoCatalog(): List<ProgramEntity> {
        val list = dao.getAll()
        Programs.setOverrides(list)
        return list
    }

    suspend fun getAll(): List<ProgramEntity> = loadIntoCatalog()

    suspend fun getInfo(id: String): ProgramInfo? {
        val list = loadIntoCatalog()
        return Programs.findProgram(id, list, includeRemoved = true)
    }

    fun newId(): String = "prog_" + UUID.randomUUID().toString().take(12)

    suspend fun save(
        id: String?,
        name: String,
        group: String,
        summary: String,
        days: List<PresetDay>,
    ): String {
        val builtIn = PresetProgram.entries.firstOrNull { it.id == id }
        val resolvedId = id ?: newId()
        val now = System.currentTimeMillis()
        val normalizedDays = days.mapIndexed { idx, day ->
            day.copy(
                id = day.id.ifBlank { "day_${idx + 1}" },
                name = day.name.ifBlank { "Day ${idx + 1}" },
            )
        }
        val entity = ProgramEntity(
            id = resolvedId,
            name = name.trim().ifBlank { builtIn?.label ?: "Custom Program" },
            groupName = group.trim().ifBlank { builtIn?.group ?: "Custom" },
            summary = summary.trim(),
            daysJson = Programs.encodeDays(normalizedDays),
            isBuiltIn = builtIn != null,
            isRemoved = false,
            updatedAt = now,
        )
        dao.upsert(entity)
        loadIntoCatalog()
        if (settings.current().activeProgramId == resolvedId) {
            ProgramSync.sync(db, resolvedId, forceRefresh = true)
        }
        return resolvedId
    }

    suspend fun remove(id: String) {
        val activeId = settings.current().activeProgramId
        if (activeId == id) {
            settings.switchProgram(programId = null)
            ProgramSync.sync(db, null)
        }
        val builtIn = PresetProgram.entries.firstOrNull { it.id == id }
        if (builtIn != null) {
            val existing = dao.get(id)
            dao.upsert(
                (existing ?: ProgramEntity(
                    id = builtIn.id,
                    name = builtIn.label,
                    groupName = builtIn.group,
                    summary = builtIn.summary,
                    daysJson = Programs.encodeDays(Programs.daysFor(builtIn)),
                    isBuiltIn = true,
                )).copy(isRemoved = true, updatedAt = System.currentTimeMillis()),
            )
        } else {
            dao.delete(id)
        }
        loadIntoCatalog()
    }

    suspend fun restoreBuiltIn(id: String) {
        val existing = dao.get(id) ?: return
        if (existing.isBuiltIn && existing.isRemoved) {
            // If it has no user customization, simply remove the override row; otherwise unhide.
            val builtIn = PresetProgram.entries.firstOrNull { it.id == id }
            if (builtIn != null &&
                existing.name == builtIn.label &&
                existing.groupName == builtIn.group &&
                existing.summary == builtIn.summary &&
                existing.daysJson == Programs.encodeDays(Programs.daysFor(builtIn))
            ) {
                dao.delete(id)
            } else {
                dao.upsert(existing.copy(isRemoved = false, updatedAt = System.currentTimeMillis()))
            }
            loadIntoCatalog()
        }
    }

    suspend fun resetBuiltIn(id: String) {
        if (PresetProgram.entries.none { it.id == id }) return
        dao.delete(id)
        loadIntoCatalog()
        if (settings.current().activeProgramId == id) {
            ProgramSync.sync(db, id, forceRefresh = true)
        }
    }
}
