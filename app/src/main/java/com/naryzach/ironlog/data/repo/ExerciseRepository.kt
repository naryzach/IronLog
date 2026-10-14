package com.naryzach.ironlog.data.repo

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.naryzach.ironlog.data.ExerciseLibrary
import com.naryzach.ironlog.data.ExerciseSeed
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
                    instructions = base.instructions.ifBlank { seed.instructions },
                    tips = base.tips.ifBlank { seed.tips },
                    animationKey = base.animationKey ?: seed.animationKey,
                    primaryMuscles = base.primaryMuscles.ifEmpty { seed.primaryMuscles },
                    secondaryMuscles = base.secondaryMuscles.ifEmpty { seed.secondaryMuscles },
                    updatedAt = now,
                )
            } else {
                rows += seed.copy(
                    isFavorite = old?.isFavorite ?: false,
                    isArchived = old?.isArchived ?: false,
                    mediaUri = old?.mediaUri,
                    updatedAt = now,
                )
            }
        }

        // Demos that an older, cruder name guesser picked for imported exercises ("Russian Twist" got a crunch) are
        // recomputed once when upgrading past DEMOS_REFRESHED_IN; imports made afterwards already use the new matcher.
        if (previousVersion < ExerciseSeed.DEMOS_REFRESHED_IN) {
            for (e in existing.values) {
                if (!e.id.startsWith("csv_")) continue
                val base = customUpdates[e.id] ?: e
                val demo = AnimationMatcher.animationFor(e.name, ExerciseMatcher.equipmentIn(e.name), e.primaryMuscles)
                if (demo != null && demo != base.animationKey) customUpdates[e.id] = base.copy(animationKey = demo, updatedAt = now)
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
