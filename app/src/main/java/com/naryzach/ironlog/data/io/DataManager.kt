package com.naryzach.ironlog.data.io

import android.content.Context
import androidx.room.withTransaction
import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.AppDatabase
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.ProgramEntity
import com.naryzach.ironlog.data.db.RoutineEntity
import com.naryzach.ironlog.data.db.RoutineExerciseEntity
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseEntity
import com.naryzach.ironlog.data.repo.ExerciseRepository
import com.naryzach.ironlog.data.repo.ProgramSync
import com.naryzach.ironlog.data.settings.SettingsRepository
import com.naryzach.ironlog.domain.Programs
import com.naryzach.ironlog.domain.RoutineSupersets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class ImportMode { MERGE, REPLACE }

/** Reads and writes the whole database as portable JSON / zip / CSV. */
class DataManager(
    private val context: Context,
    private val db: AppDatabase,
    private val settings: SettingsRepository,
    private val appVersion: String,
) {
    private val mediaDir get() = File(context.filesDir, ExerciseRepository.MEDIA_DIR)
    private val csvImporter = CsvImporter(db)

    // =========================================================================================
    // Export
    // =========================================================================================

    suspend fun buildExport(forZip: Boolean, includeSettings: Boolean = true): ExportFile = withContext(Dispatchers.IO) {
        val exercises = db.exerciseDao().getAll()
        val nameById = exercises.associate { it.id to it.name }
        ExportFile(
            exportedAt = System.currentTimeMillis(),
            appVersion = appVersion,
            settings = if (includeSettings) settings.snapshot() else emptyMap(),
            exercises = exercises
                .filter { !it.isBuiltIn || it.isModified || it.isArchived || !it.mediaUri.isNullOrBlank() || it.demoSpec != null }
                .map { e ->
                    ExportExercise(
                        id = e.id, name = e.name, equipment = e.equipment.name, trackType = e.trackType.name,
                        primaryMuscles = e.primaryMuscles.map { it.name }, secondaryMuscles = e.secondaryMuscles.map { it.name },
                        instructions = e.instructions, tips = e.tips, animationKey = e.animationKey,
                        demoSpec = e.demoSpec,
                        media = mediaReference(e.mediaUri, forZip),
                        isBuiltIn = e.isBuiltIn, isModified = e.isModified, modifiedFields = e.modifiedFields,
                        isFavorite = e.isFavorite, isArchived = e.isArchived,
                    )
                },
            favoriteBuiltIns = exercises.filter { it.isBuiltIn && it.isFavorite }.map { it.id },
            programs = db.programDao().getAll().map { p ->
                ExportProgram(p.id, p.name, p.groupName, p.summary, p.daysJson, p.isBuiltIn, p.isRemoved, p.updatedAt)
            },
            routines = db.routineDao().getAll().map { r ->
                ExportRoutine(
                    r.routine.id, r.routine.name, r.routine.notes, r.routine.createdAt, r.routine.updatedAt,
                    r.orderedItems.map {
                        ExportRoutineItem(it.exerciseId, nameById[it.exerciseId].orEmpty(), it.position, it.targetSets, it.repsMin, it.repsMax, it.restSeconds, it.notes, it.setPlan, it.supersetId)
                    },
                )
            },
            workouts = db.workoutDao().getAllFull().filter { it.workout.finishedAt != null }.map { w ->
                ExportWorkout(
                    w.workout.id, w.workout.name, w.workout.startedAt, w.workout.finishedAt, w.workout.notes, w.workout.routineId,
                    w.orderedEntries.map { e -> e.entry.toExport(nameById[e.entry.exerciseId].orEmpty(), e.orderedSets) },
                )
            },
        )
    }

    private fun mediaReference(uri: String?, forZip: Boolean): String? = when {
        uri.isNullOrBlank() -> null
        uri.startsWith("http://") || uri.startsWith("https://") -> uri
        forZip && File(uri).exists() -> File(uri).name
        else -> null // a local file cannot travel inside a bare .json
    }

    suspend fun writeJson(out: OutputStream) = withContext(Dispatchers.IO) {
        val text = ExportJson.encodeToString(ExportFile.serializer(), buildExport(forZip = false))
        out.write(text.toByteArray(Charsets.UTF_8))
        out.flush()
    }

    /**
     * Exports custom routines, custom programs, and modified/removed built-in programs (alongside any referenced
     * custom or modified exercises) without workout logs — ideal for sharing templates across devices.
     */
    suspend fun buildTemplatesExport(): ExportFile = withContext(Dispatchers.IO) {
        val allExercises = db.exerciseDao().getAll()
        val nameById = allExercises.associate { it.id to it.name }
        val customRoutines = db.routineDao().getAll().filter { !Programs.isPresetRoutine(it.routine.id) }
        val programs = db.programDao().getAll()

        val referencedExerciseIds = HashSet<String>()
        customRoutines.forEach { r -> r.orderedItems.forEach { referencedExerciseIds.add(it.exerciseId) } }
        programs.forEach { p ->
            Programs.decodeDays(p.daysJson).forEach { d ->
                d.exercises.forEach { referencedExerciseIds.add(it.exerciseId) }
            }
        }

        ExportFile(
            exportedAt = System.currentTimeMillis(),
            appVersion = appVersion,
            exercises = allExercises
                .filter { e -> !e.isBuiltIn || e.isModified || e.isArchived || e.demoSpec != null }
                .map { e ->
                    ExportExercise(
                        id = e.id, name = e.name, equipment = e.equipment.name, trackType = e.trackType.name,
                        primaryMuscles = e.primaryMuscles.map { it.name }, secondaryMuscles = e.secondaryMuscles.map { it.name },
                        instructions = e.instructions, tips = e.tips, animationKey = e.animationKey,
                        demoSpec = e.demoSpec,
                        media = mediaReference(e.mediaUri, forZip = false),
                        isBuiltIn = e.isBuiltIn, isModified = e.isModified, modifiedFields = e.modifiedFields,
                        isFavorite = e.isFavorite, isArchived = e.isArchived,
                    )
                },
            programs = programs.map { p ->
                ExportProgram(p.id, p.name, p.groupName, p.summary, p.daysJson, p.isBuiltIn, p.isRemoved, p.updatedAt)
            },
            routines = customRoutines.map { r ->
                ExportRoutine(
                    r.routine.id, r.routine.name, r.routine.notes, r.routine.createdAt, r.routine.updatedAt,
                    r.orderedItems.map {
                        ExportRoutineItem(it.exerciseId, nameById[it.exerciseId].orEmpty(), it.position, it.targetSets, it.repsMin, it.repsMax, it.restSeconds, it.notes, it.setPlan, it.supersetId)
                    },
                )
            },
        )
    }

    suspend fun writeTemplatesJson(out: OutputStream) = withContext(Dispatchers.IO) {
        val text = ExportJson.encodeToString(ExportFile.serializer(), buildTemplatesExport())
        out.write(text.toByteArray(Charsets.UTF_8))
        out.flush()
    }

    /** Full backup: data.json plus every attached exercise media file. */
    suspend fun writeBackupZip(out: OutputStream) = withContext(Dispatchers.IO) {
        val export = buildExport(forZip = true)
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(DATA_ENTRY))
            zip.write(ExportJson.encodeToString(ExportFile.serializer(), export).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            export.exercises.mapNotNull { it.media }.filter { !it.startsWith("http") }.distinct().forEach { name ->
                val f = File(mediaDir, name)
                if (f.exists()) {
                    zip.putNextEntry(ZipEntry("$MEDIA_PREFIX$name"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    suspend fun writeCsv(out: OutputStream, unit: WeightUnit, zone: ZoneId = ZoneId.systemDefault()) = withContext(Dispatchers.IO) {
        val names = db.exerciseDao().getAll().associateBy { it.id }
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        val rows = ArrayList<List<String>>()
        rows.add(listOf("Date", "Workout Name", "Duration (min)", "Exercise Name", "Equipment", "Set Order", "Set Type", "Weight", "Unit", "Reps", "Seconds", "RPE", "Workout Notes"))
        for (w in db.workoutDao().getAllFull().filter { it.workout.finishedAt != null }.sortedBy { it.workout.startedAt }) {
            val date = Instant.ofEpochMilli(w.workout.startedAt).atZone(zone).format(fmt)
            val minutes = ((w.workout.finishedAt!! - w.workout.startedAt) / 60_000).toString()
            for (e in w.orderedEntries) {
                val ex = names[e.entry.exerciseId]
                for ((i, s) in e.orderedSets.withIndex()) {
                    rows.add(
                        listOf(
                            date, w.workout.name, minutes, ex?.name ?: "Unknown exercise", ex?.equipment?.label ?: "",
                            (i + 1).toString(), s.type.name.lowercase(), com.naryzach.ironlog.data.formatWeight(unit.fromKg(s.weightKg)), unit.label,
                            s.reps.toString(), s.durationSec.toString(), s.rpe?.let { com.naryzach.ironlog.data.formatWeight(it) } ?: "", w.workout.notes,
                        )
                    )
                }
            }
        }
        out.write(0xFEFF.toChar().toString().toByteArray(Charsets.UTF_8)) // BOM so Excel opens it as UTF-8
        out.write(Csv.write(rows).toByteArray(Charsets.UTF_8))
        out.flush()
    }

    /** Deletes every workout, routine and custom exercise. Built-in exercises stay. */
    suspend fun eraseAll() {
        db.withTransaction {
            db.workoutDao().deleteAllWorkouts()
            db.routineDao().deleteAllRoutines()
            db.programDao().deleteAll()
            db.exerciseDao().deleteCustom()
        }
        Programs.setOverrides(emptyList())
        withContext(Dispatchers.IO) { mediaDir.listFiles()?.forEach { it.delete() } }
    }

    // =========================================================================================
    // Import
    // =========================================================================================

    /**
     * Imports a JSON export, a backup zip or a CSV; the type is sniffed from the content.
     * [openStream] is invoked once.
     */
    suspend fun importAny(
        openStream: () -> InputStream,
        mode: ImportMode,
        csvUnit: WeightUnit,
    ): ImportReport = withContext(Dispatchers.IO) {
        BufferedInputStream(openStream()).use { input ->
            input.mark(4)
            val head = ByteArray(2)
            val n = input.read(head)
            input.reset()
            if (n == 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()) {
                importZip(input, mode)
            } else {
                val text = input.readBytes().toString(Charsets.UTF_8).removePrefix(0xFEFF.toChar().toString())
                val trimmed = text.trimStart()
                when {
                    trimmed.startsWith("{") -> importJsonTextOrRoutines(text, mode, emptyMap(), csvUnit)
                    trimmed.startsWith("[") || trimmed.startsWith("```") -> importRoutines(text, mode, csvUnit)
                    else -> csvImporter.import(text, csvUnit)
                }
            }
        }
    }

    private suspend fun importZip(input: InputStream, mode: ImportMode): ImportReport {
        var json: String? = null
        val extracted = HashMap<String, String>() // media file name -> absolute path
        mediaDir.mkdirs()
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                when {
                    entry.isDirectory -> {}
                    name == DATA_ENTRY -> json = zip.readBytes().toString(Charsets.UTF_8)
                    name.startsWith(MEDIA_PREFIX) -> {
                        val safe = File(name).name // strip any path components (zip-slip guard)
                        if (safe.isNotBlank() && !safe.startsWith(".")) {
                            val target = File(mediaDir, safe)
                            target.outputStream().use { zip.copyTo(it) }
                            extracted[safe] = target.absolutePath
                        }
                    }
                }
                entry = zip.nextEntry
            }
        }
        return importJsonText(json ?: throw ImportException("This zip is not an IronLog backup (no $DATA_ENTRY found)."), mode, extracted)
    }

    /** Imports raw text (pasted IronLog JSON, program/routine JSON, Markdown-fenced JSON, or CSV). */
    suspend fun importText(
        rawText: String,
        mode: ImportMode,
        assumedUnit: WeightUnit,
    ): ImportReport = withContext(Dispatchers.IO) {
        val cleaned = stripMarkdownFence(rawText).removePrefix(0xFEFF.toChar().toString())
        val trimmed = cleaned.trimStart()
        when {
            trimmed.startsWith("{") -> importJsonTextOrRoutines(cleaned, mode, emptyMap(), assumedUnit)
            trimmed.startsWith("[") -> importRoutines(cleaned, mode, assumedUnit)
            else -> csvImporter.import(cleaned, assumedUnit)
        }
    }

    private fun stripMarkdownFence(text: String): String {
        val trimmed = text.trim()
        if (!trimmed.startsWith("```")) return text
        val lines = trimmed.lines()
        val endIdx = lines.indexOfLast { it.trim() == "```" }
        return if (endIdx > 0) lines.subList(1, endIdx).joinToString("\n") else lines.drop(1).joinToString("\n")
    }

    private suspend fun importJsonTextOrRoutines(
        text: String,
        mode: ImportMode,
        media: Map<String, String>,
        assumedUnit: WeightUnit,
    ): ImportReport {
        // A file that names itself an IronLog export is one. Anything else is read as routines if it looks like them.
        if (!ImportGuard.isIronLogExport(text)) {
            val decoded = runCatching { ExportJson.decodeFromString(ExportFile.serializer(), text) }.getOrNull()
            val logOrPrograms = decoded != null && (decoded.workouts.isNotEmpty() || decoded.programs.isNotEmpty())
            if (!logOrPrograms && !runCatching { RoutineImporter.parse(text, assumedUnit) }.getOrNull().isNullOrEmpty()) {
                return importRoutines(text, mode, assumedUnit)
            }
        }
        return importJsonText(text, mode, media)
    }

    /** Routine files only ever add to what is here, so say so if the user had asked to replace everything. */
    private suspend fun importRoutines(text: String, mode: ImportMode, unit: WeightUnit): ImportReport {
        val report = RoutineImporter(db).importText(text, unit)
        return if (mode != ImportMode.REPLACE) report
        else report.copy(warnings = report.warnings + "This was a routine file, so it was added to what you have. Nothing was replaced.")
    }

    suspend fun importJsonText(text: String, mode: ImportMode, media: Map<String, String>): ImportReport {
        val file = try {
            ExportJson.decodeFromString(ExportFile.serializer(), text)
        } catch (e: Exception) {
            throw ImportException("That file isn't valid IronLog data (${e.message?.take(120)}).")
        }
        // before the transaction below: "replace everything" deletes first and reads the file second
        ImportGuard.refusal(file, ImportGuard.isIronLogExport(text), mode, db.workoutDao().finishedCount())
            ?.let { throw ImportException(it) }
        if (file.schemaVersion > ExportFile.SCHEMA_VERSION) {
            throw ImportException("This file was created by a newer version of IronLog (schema ${file.schemaVersion}). Update the app and try again.")
        }

        val warnings = ArrayList<String>()
        var recreated = 0
        var newCustom = 0
        var setCount = 0
        db.withTransaction {
            val exerciseDao = db.exerciseDao()
            val workoutDao = db.workoutDao()
            val routineDao = db.routineDao()
            val programDao = db.programDao()
            if (mode == ImportMode.REPLACE) {
                workoutDao.deleteAllWorkouts(); routineDao.deleteAllRoutines(); programDao.deleteAll(); exerciseDao.deleteCustom()
            }
            val existingById = exerciseDao.getAll().associateBy { it.id }
            newCustom = file.exercises.count { !it.isBuiltIn && it.id !in existingById }
            val now = System.currentTimeMillis()
            exerciseDao.upsertAll(file.exercises.map { e ->
                val prev = existingById[e.id]
                val builtIn = prev?.isBuiltIn ?: e.isBuiltIn
                ExerciseEntity(
                    id = e.id, name = e.name,
                    equipment = enumOr(e.equipment, prev?.equipment ?: Equipment.OTHER),
                    trackType = enumOr(e.trackType, prev?.trackType ?: TrackType.WEIGHT_REPS),
                    primaryMuscles = e.primaryMuscles.mapNotNull { n -> Muscle.entries.firstOrNull { it.name == n } },
                    secondaryMuscles = e.secondaryMuscles.mapNotNull { n -> Muscle.entries.firstOrNull { it.name == n } },
                    instructions = e.instructions, tips = e.tips, animationKey = e.animationKey,
                    demoSpec = e.demoSpec,
                    mediaUri = e.media?.let { m -> if (m.startsWith("http")) m else media[m] } ?: prev?.mediaUri?.takeIf { mode == ImportMode.MERGE },
                    isBuiltIn = builtIn,
                    isModified = if (builtIn) e.isModified || (e.modifiedFields.isNotBlank()) else false,
                    modifiedFields = if (builtIn) e.modifiedFields else "",
                    isFavorite = e.isFavorite, isArchived = e.isArchived, updatedAt = now,
                )
            })
            file.favoriteBuiltIns.forEach { exerciseDao.setFavorite(it, true) }

            // Make sure everything referenced by programs, routines, or workouts exists; recreate lost custom exercises from their names.
            val known = exerciseDao.getAll()
            val knownIds = known.mapTo(HashSet()) { it.id }
            val matcher = ExerciseMatcher(known)
            val placeholders = ArrayList<ExerciseEntity>()
            val idMap = HashMap<String, String>()
            fun resolve(id: String, name: String): String = idMap.getOrPut(id) {
                if (id in knownIds) id
                else matcher.match(name)?.id ?: run {
                    placeholders.add(ExerciseEntity(id = id, name = name.ifBlank { id.replace('_', ' ') }, equipment = Equipment.OTHER, updatedAt = now))
                    knownIds.add(id)
                    recreated++
                    id
                }
            }

            val programsToSave = file.programs.map { p ->
                val days = Programs.decodeDays(p.daysJson)
                val resolvedDays = days.map { day ->
                    day.copy(
                        exercises = day.exercises.map { ex ->
                            ex.copy(exerciseId = resolve(ex.exerciseId, ex.exerciseId.replace('_', ' ')))
                        },
                    )
                }
                val resolvedJson = if (resolvedDays.isNotEmpty() || p.daysJson.trim() == "[]") {
                    Programs.encodeDays(resolvedDays)
                } else p.daysJson
                ProgramEntity(p.id, p.name, p.groupName, p.summary, resolvedJson, p.isBuiltIn, p.isRemoved, p.updatedAt)
            }

            val routines = file.routines.map { r ->
                RoutineEntity(r.id, r.name, r.notes, r.createdAt, r.updatedAt) to
                    r.items.map { RoutineExerciseEntity(UUID.randomUUID().toString(), r.id, resolve(it.exerciseId, it.exerciseName), it.position, it.targetSets, it.repsMin, it.repsMax, it.restSeconds, it.notes, it.setPlan, it.supersetId) }
                        .let { items -> val ss = RoutineSupersets.normalize(items.map { it.supersetId }); items.mapIndexed { i, e -> e.copy(supersetId = ss[i]) } }
            }
            val workouts = file.workouts
            val entries = ArrayList<WorkoutExerciseEntity>()
            val sets = ArrayList<SetEntity>()
            for (w in workouts) for (e in w.exercises) {
                entries.add(e.toEntity(w.id, resolve(e.exerciseId, e.exerciseName)))
                for (s in e.sets) sets.add(s.toEntity(e.id))
            }
            if (placeholders.isNotEmpty()) exerciseDao.upsertAll(placeholders)
            if (programsToSave.isNotEmpty()) programDao.upsertAll(programsToSave)

            workoutDao.upsertWorkouts(workouts.map { WorkoutEntity(it.id, it.name, it.startedAt, it.finishedAt ?: it.startedAt, it.notes, it.routineId) })
            workoutDao.upsertEntries(entries)
            workoutDao.upsertSets(sets)
            setCount = sets.size
            routines.forEach { (r, items) ->
                routineDao.upsertRoutine(r); routineDao.deleteItems(r.id); routineDao.upsertItems(items)
            }
            if (mode == ImportMode.REPLACE && file.settings.isNotEmpty()) settings.restoreSnapshot(file.settings)
        }
        val activeProgramId = settings.current().activeProgramId
        Programs.setOverrides(db.programDao().getAll())
        if (activeProgramId != null) ProgramSync.sync(db, activeProgramId, forceRefresh = true)
        if (recreated > 0) warnings.add("$recreated exercise(s) referenced by the file were missing and were re-created from their names.")
        return ImportReport(
            workouts = file.workouts.size, sets = setCount, exercisesCreated = newCustom + recreated,
            routines = file.routines.size, programs = file.programs.size, warnings = warnings,
        )
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String, fallback: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: fallback

    companion object {
        const val DATA_ENTRY = "data.json"
        const val MEDIA_PREFIX = "media/"
    }
}
