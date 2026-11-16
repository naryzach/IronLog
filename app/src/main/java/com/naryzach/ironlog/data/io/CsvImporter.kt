package com.naryzach.ironlog.data.io

import androidx.room.withTransaction
import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.AppDatabase
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.UUID

class ImportException(message: String) : Exception(message)

data class ImportReport(
    val workouts: Int = 0,
    val sets: Int = 0,
    val exercisesCreated: Int = 0,
    val routines: Int = 0,
    val programs: Int = 0,
    val skippedRows: Int = 0,
    val warnings: List<String> = emptyList(),
) {
    val summary: String
        get() = buildString {
            val parts = ArrayList<String>()
            if (workouts > 0 || (routines == 0 && programs == 0 && exercisesCreated == 0)) {
                parts += "$workouts workout${if (workouts == 1) "" else "s"}"
                parts += "$sets set${if (sets == 1) "" else "s"}"
            } else if (sets > 0) {
                parts += "$sets set${if (sets == 1) "" else "s"}"
            }
            if (programs > 0) parts += "$programs program${if (programs == 1) "" else "s"}"
            if (routines > 0) parts += "$routines routine${if (routines == 1) "" else "s"}"
            if (exercisesCreated > 0) parts += "$exercisesCreated new exercise${if (exercisesCreated == 1) "" else "s"}"
            append(parts.joinToString(", "))
            if (skippedRows > 0) append(" ($skippedRows rows skipped)")
        }
}

/**
 * Imports a set-per-row CSV. It is deliberately forgiving about column names so that exports from
 * other tracking apps (Strong / Hevy style headers) and this app's own CSV export all load.
 * Re-importing the same file is safe: ids are derived from the content, so rows overwrite themselves.
 */
class CsvImporter(private val db: AppDatabase) {

    private class Cols(val index: Map<String, Int>) {
        fun find(vararg aliases: String): Int? = aliases.firstNotNullOfOrNull { index[norm(it)] }
    }

    suspend fun import(text: String, assumedUnit: WeightUnit, zone: ZoneId = ZoneId.systemDefault()): ImportReport {
        val rows = Csv.parse(text)
        if (rows.size < 2) throw ImportException("The file has no data rows.")
        val header = rows.first().map { norm(it) }
        val cols = Cols(header.withIndex().associate { it.value to it.index })

        val cDate = cols.find("date", "start time", "starttime", "start", "started at", "workout start", "workout date")
        val cEnd = cols.find("end time", "endtime", "end", "workout end", "finished at")
        val cWorkout = cols.find("workout name", "workout", "title", "workoutname")
        val cExercise = cols.find("exercise name", "exercise", "exercise title", "exercisename", "movement")
        val cSetOrder = cols.find("set order", "set", "set index", "set number", "setorder")
        val cType = cols.find("set type", "settype", "type")
        val cWeightGeneric = cols.find("weight")
        val cWeightKg = cols.find("weight kg", "weight kgs", "weightkg")
        val cWeightLb = cols.find("weight lb", "weight lbs", "weightlb")
        val cUnit = cols.find("unit", "weight unit")
        val cReps = cols.find("reps", "rep", "repetitions")
        val cSeconds = cols.find("seconds", "duration seconds", "duration sec", "time seconds")
        val cRpe = cols.find("rpe")
        val cDuration = cols.find("duration", "workout duration")
        val cNotes = cols.find("workout notes", "description", "notes")
        // a per-set / per-exercise note column, when the file has both kinds of notes
        val cSetNotes = cols.find("notes", "note", "exercise notes")?.takeIf { it != cNotes }
        val cDistance = cols.find("distance")
        val cDistanceUnit = cols.find("distance unit")

        if (cDate == null || cExercise == null) {
            throw ImportException("Couldn't find the required columns. A CSV needs at least a date column and an exercise column.")
        }
        if (cReps == null && cSeconds == null && cWeightGeneric == null && cWeightKg == null && cWeightLb == null) {
            throw ImportException("Couldn't find any weight, reps or time column.")
        }

        class Row(
            val start: Long, val end: Long?, val workout: String, val exercise: String, val order: Int?,
            val type: SetType, val weightKg: Double, val reps: Int, val seconds: Int, val rpe: Double?, val notes: String,
            /** Per-set note and/or cardio distance, kept as free text on the exercise. */
            val setNote: String = "",
        )

        val parsed = ArrayList<Row>()
        var skipped = 0
        val warnings = ArrayList<String>()
        for (r in rows.drop(1)) {
            fun cell(i: Int?) = if (i == null) "" else clean(r.getOrNull(i))
            val start = parseDate(cell(cDate), zone)
            val exercise = cell(cExercise)
            if (start == null || exercise.isBlank()) { skipped++; continue }
            val rowUnit = when {
                cWeightKg != null && cell(cWeightKg).isNotBlank() -> WeightUnit.KG
                cWeightLb != null && cell(cWeightLb).isNotBlank() -> WeightUnit.LB
                else -> when (cell(cUnit).lowercase()) { "kg", "kgs" -> WeightUnit.KG; "lb", "lbs" -> WeightUnit.LB; else -> assumedUnit }
            }
            val weightText = cell(cWeightKg).ifBlank { cell(cWeightLb) }.ifBlank { cell(cWeightGeneric) }
            val weight = weightText.replace(",", ".").toDoubleOrNull() ?: 0.0
            val reps = cell(cReps).replace(",", ".").toDoubleOrNull()?.toInt() ?: 0
            val seconds = cell(cSeconds).replace(",", ".").toDoubleOrNull()?.toInt() ?: 0
            if (reps == 0 && seconds == 0 && weight == 0.0) { skipped++; continue }
            parsed.add(
                Row(
                    start = start,
                    end = parseDate(cell(cEnd), zone)?.takeIf { it >= start } ?: parseDurationMs(cell(cDuration))?.let { start + it },
                    workout = cell(cWorkout).ifBlank { "Workout" },
                    exercise = exercise.trim(),
                    order = cell(cSetOrder).toIntOrNull(),
                    type = parseType(cell(cType), cell(cSetOrder)),
                    weightKg = rowUnit.toKg(weight),
                    reps = reps, seconds = seconds,
                    rpe = cell(cRpe).replace(",", ".").toDoubleOrNull(),
                    notes = cell(cNotes),
                    setNote = listOfNotNull(
                        cell(cSetNotes).ifBlank { null },
                        cell(cDistance).replace(",", ".").toDoubleOrNull()?.takeIf { it > 0 }
                            ?.let { "${com.naryzach.ironlog.data.formatWeight(it)} ${cell(cDistanceUnit).trimEnd('.').ifBlank { "distance" }}" },
                    ).joinToString(", "),
                )
            )
        }
        if (parsed.isEmpty()) throw ImportException("No usable rows were found in the file.")

        return db.withTransaction {
            val exerciseDao = db.exerciseDao()
            val workoutDao = db.workoutDao()
            val all = exerciseDao.getAll().toMutableList()
            var matcher = ExerciseMatcher(all)
            var created = 0
            val resolved = HashMap<String, ExerciseEntity>()

            suspend fun resolve(name: String, sample: List<Row>): ExerciseEntity {
                resolved[name]?.let { return it }
                val found = matcher.match(name) ?: run {
                    val noWeight = sample.all { it.weightKg == 0.0 }
                    val timed = sample.all { it.reps == 0 && it.seconds > 0 }
                    val guess = ExerciseGuesser.guess(name)
                    val e = ExerciseEntity(
                        id = "csv_" + UUID.nameUUIDFromBytes(("csv-exercise|" + name.lowercase()).toByteArray()).toString().take(12),
                        name = name,
                        equipment = ExerciseMatcher.equipmentIn(name) ?: if (noWeight) Equipment.BODYWEIGHT else Equipment.OTHER,
                        trackType = if (timed) TrackType.DURATION else if (noWeight) TrackType.BODYWEIGHT_REPS else TrackType.WEIGHT_REPS,
                        primaryMuscles = guess.primary,
                        secondaryMuscles = guess.secondary,
                        animationKey = guess.animationKey,
                        updatedAt = System.currentTimeMillis(),
                    )
                    exerciseDao.upsert(e)
                    all.add(e); matcher = ExerciseMatcher(all); created++
                    e
                }
                resolved[name] = found
                return found
            }

            var sets = 0
            val workoutGroups = parsed.groupBy { it.start to it.workout }
            for ((key, workoutRows) in workoutGroups) {
                val (start, name) = key
                val workoutId = stableId("workout|$start|$name")
                val end = workoutRows.firstNotNullOfOrNull { it.end } ?: (start + maxOf(20L, workoutRows.size * 2L) * 60_000L)
                workoutDao.upsertWorkout(
                    WorkoutEntity(workoutId, name, start, end, workoutRows.firstNotNullOfOrNull { it.notes.ifBlank { null } } ?: "")
                )
                val byExercise = workoutRows.groupBy { it.exercise }
                byExercise.entries.forEachIndexed { exIndex, (exerciseName, exRows) ->
                    val exercise = resolve(exerciseName, exRows)
                    val entryId = stableId("entry|$workoutId|$exIndex")
                    val entryNotes = exRows.map { it.setNote }.filter { it.isNotBlank() }.distinct().joinToString(" · ").take(400)
                    workoutDao.upsertEntry(WorkoutExerciseEntity(entryId, workoutId, exercise.id, exIndex, entryNotes))
                    val ordered = exRows
                    workoutDao.upsertSets(ordered.mapIndexed { i, s ->
                        SetEntity(
                            id = stableId("set|$entryId|$i"), workoutExerciseId = entryId, position = i,
                            weightKg = s.weightKg, reps = s.reps, durationSec = s.seconds, rpe = s.rpe, type = s.type,
                            completed = true, completedAt = start,
                        )
                    })
                    sets += ordered.size
                }
            }
            if (skipped > 0) warnings.add("$skipped row(s) had no usable date, exercise or numbers and were skipped.")
            ImportReport(workouts = workoutGroups.size, sets = sets, exercisesCreated = created, skippedRows = skipped, warnings = warnings)
        }
    }

    private fun stableId(seed: String) = UUID.nameUUIDFromBytes(("ironlog-csv|$seed").toByteArray()).toString()

    private fun clean(cell: String?): String {
        val c = cell?.trim() ?: return ""
        // undo the spreadsheet-injection guard applied by our own exporter
        return if (c.length > 1 && c[0] == '\'' && c[1] in "=+@") c.substring(1) else c
    }

    private fun parseType(type: String, setOrder: String): SetType = Companion.parseType(type, setOrder)

    private fun parseDurationMs(text: String): Long? {
        if (text.isBlank()) return null
        Regex("""(?:(\d+)\s*h)?\s*(?:(\d+)\s*m)?\s*(?:(\d+)\s*s)?""").matchEntire(text.trim().lowercase())?.let { m ->
            val (h, mi, s) = m.destructured
            if (h.isNotEmpty() || mi.isNotEmpty() || s.isNotEmpty()) {
                return ((h.toLongOrNull() ?: 0) * 3600 + (mi.toLongOrNull() ?: 0) * 60 + (s.toLongOrNull() ?: 0)) * 1000
            }
        }
        val parts = text.split(':').mapNotNull { it.trim().toLongOrNull() }
        if (parts.size == 3 && parts.size == text.split(':').size) return (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000
        if (parts.size == 2 && parts.size == text.split(':').size) return (parts[0] * 60 + parts[1]) * 1000
        return text.trim().toLongOrNull()?.let { it * 1000 }
    }

    companion object {
        private val WARMUP_ORDER_REGEX = Regex("""^(?:w|wu|\d+w|w\d+)$""", RegexOption.IGNORE_CASE)
        private val DROP_ORDER_REGEX = Regex("""^(?:d|ds|\d+d|d\d+)$""", RegexOption.IGNORE_CASE)
        private val FAILURE_ORDER_REGEX = Regex("""^(?:f|fs|\d+f|f\d+)$""", RegexOption.IGNORE_CASE)

        fun parseType(type: String, setOrder: String): SetType {
            val t = type.lowercase(Locale.ROOT).replace(" ", "").replace("_", "").replace("-", "")
            val so = setOrder.trim()
            return when {
                t.contains("warm") || t == "w" || t == "wu" || WARMUP_ORDER_REGEX.matches(so) -> SetType.WARMUP
                t.contains("drop") || t == "d" || t == "ds" || DROP_ORDER_REGEX.matches(so) -> SetType.DROP
                t.contains("fail") || t == "f" || t == "fs" || FAILURE_ORDER_REGEX.matches(so) -> SetType.FAILURE
                else -> SetType.NORMAL
            }
        }

        private fun norm(s: String) = s.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), " ").trim()

        private val patterns = listOf(
            "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm",
            "d MMM yyyy, HH:mm", "dd MMM yyyy, HH:mm", "MMM d, yyyy, h:mm a", "MMM d, yyyy h:mm a", "M/d/yyyy H:mm", "M/d/yyyy h:mm a",
            "M/d/yyyy H:mm:ss", "d/M/yyyy H:mm", "yyyy/MM/dd HH:mm:ss",
        ).map { DateTimeFormatter.ofPattern(it, Locale.ENGLISH) }

        fun parseDate(text: String, zone: ZoneId): Long? {
            val t = text.trim()
            if (t.isEmpty()) return null
            runCatching { return OffsetDateTime.parse(t).toInstant().toEpochMilli() }
            runCatching { return java.time.Instant.parse(t).toEpochMilli() }
            for (p in patterns) {
                try { return LocalDateTime.parse(t, p).atZone(zone).toInstant().toEpochMilli() } catch (_: DateTimeParseException) {}
            }
            return try {
                LocalDate.parse(t.take(10)).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
            } catch (_: DateTimeParseException) { null }
        }
    }
}
