package com.naryzach.ironlog.data.repo

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.naryzach.ironlog.data.ExerciseLibrary
import com.naryzach.ironlog.data.ExerciseSeed
import com.naryzach.ironlog.ui.figure.FigureAnimations
import com.naryzach.ironlog.data.db.ExerciseDao
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.io.AnimationMatcher
import com.naryzach.ironlog.data.io.ExerciseMatcher
import com.naryzach.ironlog.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class ExerciseRepository(
    private val context: Context,
    private val dao: ExerciseDao,
    private val settings: SettingsRepository,
) {
    val exercises: Flow<List<ExerciseEntity>> = dao.observeAll()

    fun observe(id: String): Flow<ExerciseEntity?> = dao.observe(id)
    suspend fun get(id: String): ExerciseEntity? = dao.get(id)
    suspend fun getAll(): List<ExerciseEntity> = dao.getAll()

    /**
     * Inserts / refreshes the built-in library (the curated list plus the large asset library), preserving the user's
     * favourites, archive flag and attached media. An exercise the user already has under another id - typically one
     * imported from another app - is filled in with the library's steps and demo instead of being duplicated.
     */
    suspend fun syncBuiltIns() = withContext(Dispatchers.IO) {
        val previousVersion = settings.seededVersion()
        // Fast path for every normal launch: nothing to parse or read.
        if (previousVersion >= ExerciseSeed.VERSION && dao.builtInCount() >= ExerciseSeed.all.size) return@withContext

        val library = runCatching { ExerciseLibrary.load(context) }.getOrDefault(emptyList())
        val existing = dao.getAll().associateBy { it.id }
        val now = System.currentTimeMillis()
        val adoptable = ExerciseMatcher(existing.values.filter { !it.isBuiltIn })

        val curatedIds = ExerciseSeed.all.mapTo(HashSet()) { it.id }
        val rows = ArrayList<ExerciseEntity>(ExerciseSeed.all.size + library.size)
        val customUpdates = HashMap<String, ExerciseEntity>()
        for (seed in ExerciseSeed.all + library) {
            val old = existing[seed.id]
            val own = if (old == null && seed.id !in curatedIds) adoptable.match(seed.name) else null
            if (own != null) {
                val base = customUpdates[own.id] ?: own
                customUpdates[own.id] = base.copy(
                    equipment = if (base.equipment == com.naryzach.ironlog.data.Equipment.OTHER) seed.equipment else base.equipment,
                    instructions = base.instructions.ifBlank { seed.instructions },
                    tips = base.tips.ifBlank { seed.tips },
                    animationKey = base.animationKey ?: seed.animationKey,
                    primaryMuscles = base.primaryMuscles.ifEmpty { seed.primaryMuscles },
                    secondaryMuscles = base.secondaryMuscles.ifEmpty { seed.secondaryMuscles },
                    updatedAt = now,
                )
            } else {
                val isStretch = seed.id == "stretching" || seed.name.contains("stretch", ignoreCase = true) || FigureAnimations.isStretchAnimation(seed.animationKey)
                val baseSeed = seed.copy(
                    primaryMuscles = if (isStretch) emptyList() else seed.primaryMuscles,
                    secondaryMuscles = if (isStretch) emptyList() else seed.secondaryMuscles,
                )
                if (old != null && old.isModified) {
                    val edited = old.modifiedFields.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                    val allEdited = edited.isEmpty()
                    rows += baseSeed.copy(
                        name = if (allEdited || "name" in edited) old.name else baseSeed.name,
                        equipment = if (allEdited || "equipment" in edited) old.equipment else baseSeed.equipment,
                        trackType = if (allEdited || "trackType" in edited) old.trackType else baseSeed.trackType,
                        primaryMuscles = if (allEdited || "primaryMuscles" in edited) old.primaryMuscles else baseSeed.primaryMuscles,
                        secondaryMuscles = if (allEdited || "secondaryMuscles" in edited) old.secondaryMuscles else baseSeed.secondaryMuscles,
                        instructions = if (allEdited || "instructions" in edited) old.instructions else baseSeed.instructions,
                        tips = if (allEdited || "tips" in edited) old.tips else baseSeed.tips,
                        animationKey = if (allEdited || "animationKey" in edited) old.animationKey else baseSeed.animationKey,
                        demoSpec = if (allEdited || "demoSpec" in edited) old.demoSpec else baseSeed.demoSpec,
                        isFavorite = old.isFavorite,
                        isArchived = old.isArchived,
                        mediaUri = old.mediaUri,
                        isModified = true,
                        modifiedFields = old.modifiedFields,
                        updatedAt = now,
                    )
                } else {
                    rows += baseSeed.copy(
                        isFavorite = old?.isFavorite ?: false,
                        isArchived = old?.isArchived ?: false,
                        mediaUri = old?.mediaUri,
                        demoSpec = old?.demoSpec ?: baseSeed.demoSpec,
                        updatedAt = now,
                    )
                }
            }
        }

        // Demos that an older, cruder name guesser picked for imported exercises ("Russian Twist" got a crunch) and
        // CSV fallback exercises that now match a curated built-in exercise are upgraded when moving past DEMOS_REFRESHED_IN.
        if (previousVersion < ExerciseSeed.DEMOS_REFRESHED_IN) {
            val rowsById = rows.associateByTo(HashMap()) { it.id }
            val curatedMatcher = ExerciseMatcher(ExerciseSeed.all)
            val curatedByName = ExerciseSeed.all.associateBy { it.name.trim().lowercase() }
            val curatedByKey = ExerciseSeed.all.associateBy { ExerciseLibrary.normName(it.name, it.equipment) to it.equipment }
            val toDelete = ArrayList<String>()
            for (e in existing.values) {
                if (e.isBuiltIn && e.id.startsWith("x_")) {
                    val key = ExerciseLibrary.normName(e.name, e.equipment) to e.equipment
                    val target = curatedByName[e.name.trim().lowercase()] ?: curatedByKey[key] ?: curatedByKey[ExerciseLibrary.aliases[key]]
                    if (target != null) {
                        dao.reassignWorkoutExercises(e.id, target.id)
                        dao.reassignRoutineExercises(e.id, target.id)
                        toDelete += e.id
                        continue
                    }
                }
                if (!e.isBuiltIn && !e.id.startsWith("csv_") && e.animationKey == null) {
                    val eq = ExerciseMatcher.equipmentIn(e.name) ?: e.equipment
                    val demo = AnimationMatcher.animationFor(e.name, eq, e.primaryMuscles, stretch = "stretch" in e.name.lowercase() || e.trackType == com.naryzach.ironlog.data.TrackType.DURATION)
                    if (demo != null) {
                        customUpdates[e.id] = (customUpdates[e.id] ?: e).copy(animationKey = demo, updatedAt = now)
                    }
                    continue
                }
                if (!e.id.startsWith("csv_")) continue
                val matchedCurated = curatedMatcher.match(e.name)
                if (matchedCurated != null && matchedCurated.id in rowsById) {
                    dao.reassignWorkoutExercises(e.id, matchedCurated.id)
                    dao.reassignRoutineExercises(e.id, matchedCurated.id)
                    val target = rowsById[matchedCurated.id]!!
                    rowsById[matchedCurated.id] = target.copy(
                        isFavorite = target.isFavorite || e.isFavorite,
                        mediaUri = target.mediaUri ?: e.mediaUri,
                    )
                    customUpdates.remove(e.id)
                    toDelete += e.id
                    continue
                }
                val base = customUpdates[e.id] ?: e
                val eq = ExerciseMatcher.equipmentIn(e.name) ?: base.equipment
                val demo = AnimationMatcher.animationFor(e.name, eq, base.primaryMuscles, stretch = "stretch" in e.name.lowercase() || base.trackType == com.naryzach.ironlog.data.TrackType.DURATION)
                customUpdates[e.id] = base.copy(
                    equipment = if (base.equipment == com.naryzach.ironlog.data.Equipment.OTHER && eq != com.naryzach.ironlog.data.Equipment.OTHER) eq else base.equipment,
                    animationKey = demo ?: base.animationKey,
                    updatedAt = now,
                )
            }
            rows.clear()
            rows.addAll(rowsById.values)
            for (id in toDelete) dao.delete(id)
        }

        // Built-ins that were just reseeded are already right: writing their old row back would undo the refresh.
        val reseeded = rows.mapTo(HashSet()) { it.id }
        for (e in existing.values) {
            if (e.id in reseeded) continue
            val isStretch = e.id == "stretching" || e.name.contains("stretch", ignoreCase = true) || FigureAnimations.isStretchAnimation(e.animationKey)
            if (isStretch && !e.isModified && (e.primaryMuscles.isNotEmpty() || e.secondaryMuscles.isNotEmpty())) {
                customUpdates[e.id] = (customUpdates[e.id] ?: e).copy(primaryMuscles = emptyList(), secondaryMuscles = emptyList(), updatedAt = now)
            }
        }

        dao.upsertAll(rows + customUpdates.values)
        settings.setSeededVersion(ExerciseSeed.VERSION)
    }

    suspend fun save(exercise: ExerciseEntity): ExerciseEntity {
        val toSave = exercise.copy(updatedAt = System.currentTimeMillis())
        dao.upsert(toSave)
        return toSave
    }

    /** Returns the original seeded/library definition for a built-in exercise, or null if not built-in. */
    suspend fun builtInDefault(id: String): ExerciseEntity? = withContext(Dispatchers.IO) {
        val seed = ExerciseSeed.all.firstOrNull { it.id == id }
            ?: runCatching { ExerciseLibrary.load(context) }.getOrDefault(emptyList()).firstOrNull { it.id == id }
            ?: return@withContext null
        val isStretch = seed.id == "stretching" || seed.name.contains("stretch", ignoreCase = true) || FigureAnimations.isStretchAnimation(seed.animationKey)
        if (isStretch) seed.copy(primaryMuscles = emptyList(), secondaryMuscles = emptyList()) else seed
    }

    /** Computes which editable fields on a built-in exercise differ from its [baseline] seed. */
    fun diffModifiedFields(current: ExerciseEntity, baseline: ExerciseEntity): Set<String> {
        val diff = linkedSetOf<String>()
        if (current.name.trim() != baseline.name.trim()) diff += "name"
        if (current.equipment != baseline.equipment) diff += "equipment"
        if (current.trackType != baseline.trackType) diff += "trackType"
        if (current.primaryMuscles != baseline.primaryMuscles) diff += "primaryMuscles"
        if (current.secondaryMuscles != baseline.secondaryMuscles) diff += "secondaryMuscles"
        if (current.instructions.trim() != baseline.instructions.trim()) diff += "instructions"
        if (current.tips.trim() != baseline.tips.trim()) diff += "tips"
        if (current.animationKey != baseline.animationKey) diff += "animationKey"
        if (current.demoSpec != baseline.demoSpec) diff += "demoSpec"
        return diff
    }

    suspend fun newId(): String = "custom_" + UUID.randomUUID().toString().take(12)

    suspend fun setFavorite(id: String, favorite: Boolean) = dao.setFavorite(id, favorite)

    /**
     * Deletes a custom exercise that was never logged; archives it (hides it) if it has history, so past
     * workouts keep their names. Returns true if actually deleted.
     */
    suspend fun deleteOrArchive(id: String): Boolean {
        val ex = dao.get(id) ?: return true
        val used = dao.usageCount(id) > 0
        return if (used || ex.isBuiltIn) {
            dao.upsert(ex.copy(isArchived = true, updatedAt = System.currentTimeMillis())); false
        } else {
            dao.delete(id); true
        }
    }

    suspend fun restore(id: String) {
        dao.get(id)?.let { dao.upsert(it.copy(isArchived = false, updatedAt = System.currentTimeMillis())) }
    }

    /** Copies a picked GIF / image / video into app-private storage so it survives the original being moved. */
    suspend fun importMedia(uri: Uri): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin"
        val dir = File(context.filesDir, MEDIA_DIR).apply { mkdirs() }
        val out = File(dir, "${UUID.randomUUID()}.$ext")
        resolver.openInputStream(uri)?.use { input -> out.outputStream().use { input.copyTo(it) } }
            ?: error("Could not open the selected file")
        out.absolutePath
    }

    /** Removes an app-private media file when it is replaced / cleared. URLs are left alone. */
    fun discardMedia(path: String?) {
        if (path.isNullOrBlank() || path.startsWith("http")) return
        runCatching {
            val f = File(path)
            if (f.parentFile?.name == MEDIA_DIR && f.exists()) f.delete()
        }
    }

    companion object {
        const val MEDIA_DIR = "media"
    }
}
