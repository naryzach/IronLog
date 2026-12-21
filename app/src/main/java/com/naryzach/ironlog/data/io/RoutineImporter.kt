package com.naryzach.ironlog.data.io

import androidx.room.withTransaction
import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.AppDatabase
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.RoutineEntity
import com.naryzach.ironlog.data.db.RoutineExerciseEntity
import com.naryzach.ironlog.domain.PercentBase
import com.naryzach.ironlog.domain.PlannedSet
import com.naryzach.ironlog.domain.RoutineSupersets
import com.naryzach.ironlog.domain.SetPlan
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import java.util.UUID

/**
 * Parses and imports standalone routine JSON in flexible shapes:
 * - An `ExportFile` / wrapper object: `{ "routines": [ ... ] }`
 * - A JSON array of routine objects: `[ { "name": "Push", "exercises": [ ... ] } ]`
 * - A single routine object: `{ "name": "Push", "exercises": [ ... ] }`
 * - Markdown-fenced code blocks (e.g., ```json ... ```) pasted directly from an LLM like Claude.
 */
class RoutineImporter(private val db: AppDatabase) {

    data class ParsedSet(
        val type: SetType,
        val weightKg: Double,
        val reps: Int,
        val oneRmPercent: Double? = null,
        val referenceOneRmKg: Double? = null,
        val percentBase: PercentBase = PercentBase.ONE_RM,
    )

    data class ParsedExercise(
        val exerciseId: String?,
        val exerciseName: String,
        val targetSets: Int,
        val repsMin: Int,
        val repsMax: Int,
        val restSeconds: Int?,
        val notes: String,
        val plannedSets: List<ParsedSet>,
        /** Neighboring exercises of one routine with the same label are a superset (any text or number works as the label). */
        val supersetLabel: String? = null,
    )

    data class ParsedRoutine(
        val id: String?,
        val name: String,
        val notes: String,
        val exercises: List<ParsedExercise>,
    )

    suspend fun importText(text: String, assumedUnit: WeightUnit): ImportReport {
        val parsed = parse(text, assumedUnit)
        if (parsed.isEmpty()) throw ImportException("No routines found in the pasted or selected text.")

        var exercisesCreated = 0
        var routinesSaved = 0
        var setsTotal = 0

        db.withTransaction {
            val exerciseDao = db.exerciseDao()
            val routineDao = db.routineDao()
            val known = exerciseDao.getAll().toMutableList()
            val matcher = ExerciseMatcher(known)
            val createdByName = HashMap<String, String>()
            val existingRoutines = routineDao.getAll()
            val now = System.currentTimeMillis()

            for (r in parsed) {
                val matchedExisting = existingRoutines.firstOrNull {
                    (r.id != null && it.routine.id == r.id) ||
                        it.routine.name.trim().equals(r.name.trim(), ignoreCase = true)
                }
                val routineId = r.id?.takeIf { it.isNotBlank() }
                    ?: matchedExisting?.routine?.id
                    ?: deterministicId("routine:${r.name.trim().lowercase()}")
                routineDao.upsertRoutine(
                    RoutineEntity(
                        id = routineId,
                        name = r.name.trim(),
                        notes = r.notes.trim(),
                        createdAt = matchedExisting?.routine?.createdAt ?: now,
                        updatedAt = now,
                    ),
                )
                routineDao.deleteItems(routineId)

                // labels in the file become ids of their own, so two routines that both say "A" never mix
                val supersetIds = RoutineSupersets.normalize(
                    r.exercises.map { ex -> ex.supersetLabel?.let { deterministicId("routine:$routineId:superset:$it") } },
                )
                val items = ArrayList<RoutineExerciseEntity>(r.exercises.size)
                r.exercises.forEachIndexed { idx, ex ->
                    val resolvedId = when {
                        ex.exerciseId != null && known.any { it.id == ex.exerciseId } -> ex.exerciseId
                        else -> matcher.match(ex.exerciseName)?.id ?: createdByName[ex.exerciseName.lowercase()]
                    } ?: run {
                        val newId = UUID.randomUUID().toString()
                        val entity = ExerciseEntity(
                            id = newId,
                            name = ex.exerciseName.trim(),
                            equipment = inferEquipment(ex.exerciseName),
                            trackType = TrackType.WEIGHT_REPS,
                            isBuiltIn = false,
                            updatedAt = now,
                        )
                        exerciseDao.upsert(entity)
                        known.add(entity)
                        createdByName[ex.exerciseName.lowercase()] = newId
                        exercisesCreated++
                        newId
                    }

                    val encodedPlan = if (ex.plannedSets.isNotEmpty()) {
                        setsTotal += ex.plannedSets.size
                        SetPlan.encode(ex.plannedSets.map {
                            PlannedSet(
                                type = it.type,
                                weightKg = if (it.oneRmPercent == null) it.weightKg.takeIf { w -> w > 0.0 } else null,
                                reps = it.reps.takeIf { r -> r > 0 },
                                oneRmPercent = it.oneRmPercent?.takeIf { p -> p > 0.0 },
                                referenceOneRmKg = it.referenceOneRmKg?.takeIf { r -> r > 0.0 },
                                percentBase = it.percentBase,
                            )
                        })
                    } else {
                        setsTotal += ex.targetSets
                        null
                    }

                    items.add(
                        RoutineExerciseEntity(
                            id = deterministicId("routine:$routineId:$idx:$resolvedId"),
                            routineId = routineId,
                            exerciseId = resolvedId,
                            position = idx,
                            targetSets = ex.targetSets.coerceAtLeast(1),
                            repsMin = ex.repsMin.coerceAtLeast(0),
                            repsMax = ex.repsMax.coerceAtLeast(ex.repsMin.coerceAtLeast(0)),
                            restSeconds = ex.restSeconds,
                            notes = ex.notes,
                            setPlan = encodedPlan,
                            supersetId = supersetIds[idx],
                        ),
                    )
                }
                routineDao.upsertItems(items)
                routinesSaved++
            }
        }

        return ImportReport(
            workouts = 0,
            sets = setsTotal,
            exercisesCreated = exercisesCreated,
            routines = routinesSaved,
        )
    }

    companion object {
        @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            allowTrailingComma = true
        }

        /** Prompt users can copy straight to Claude with Strong / Hevy screenshots. */
        val CLAUDE_PROMPT: String = """
Convert the workout routine(s) in these screenshot(s) into IronLog routine JSON.
Return ONLY raw JSON matching this schema (use `"unit": "lb"` or `"kg"` to match the screenshots):

{
  "unit": "lb",
  "routines": [
    {
      "name": "Push Day",
      "notes": "",
      "exercises": [
        {
          "name": "Bench Press (Barbell)",
          "restSeconds": 150,
          "notes": "",
          "sets": [
            { "type": "WARMUP", "weight": 95, "reps": 8 },
            { "type": "NORMAL", "weight": 185, "reps": 5 },
            { "type": "NORMAL", "weight": 185, "reps": 5 },
            { "type": "NORMAL", "weight": 185, "reps": 5 }
          ]
        },
        {
          "name": "Lateral Raise (Dumbbell)",
          "sets": 3,
          "repsMin": 12,
          "repsMax": 15,
          "restSeconds": 60
        }
      ]
    }
  ]
}

Rules:
- Set types may be WARMUP, NORMAL, DROP, or FAILURE.
- If exact weights/reps per set are shown in the screenshot, include the `"sets"` array; otherwise use `"sets"` as a count with `"repsMin"` / `"repsMax"`.
- If a weight is bodyweight or blank, use `0`.
- Exercises done as a superset (Strong shows a coloured bar beside them) get the same `"supersetId"` (any text, like "A"), and sit next to each other in the list.
""".trimIndent()

        fun parse(rawText: String, assumedUnit: WeightUnit): List<ParsedRoutine> {
            val cleaned = stripMarkdownFences(rawText).trim()
            if (cleaned.isEmpty()) throw ImportException("Nothing to import.")
            val root = runCatching { json.parseToJsonElement(cleaned) }
                .getOrElse { throw ImportException("Not valid JSON: ${it.message ?: "parse error"}") }

            return when (root) {
                is JsonArray -> root.mapNotNull { parseRoutineElement(it, assumedUnit) }
                is JsonObject -> {
                    val fileUnit = parseUnit(root.str("unit")) ?: assumedUnit
                    val routinesArray = root["routines"] as? JsonArray
                    if (routinesArray != null) {
                        routinesArray.mapNotNull { parseRoutineElement(it, fileUnit) }
                    } else if (root["exercises"] is JsonArray || root["items"] is JsonArray) {
                        listOfNotNull(parseRoutineObject(root, fileUnit))
                    } else {
                        throw ImportException("Expected a JSON routine object, a list of routines, or {\"routines\": [...]}.")
                    }
                }
                else -> throw ImportException("Expected a JSON object or array.")
            }
        }

        internal fun stripMarkdownFences(raw: String): String {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("```")) return trimmed
            val lines = trimmed.lines()
            if (lines.size >= 2 && lines.first().startsWith("```")) {
                val endIdx = lines.indexOfLast { it.trim() == "```" }
                val body = if (endIdx > 0) lines.subList(1, endIdx) else lines.drop(1)
                return body.joinToString("\n").trim()
            }
            return trimmed
        }

        private fun parseRoutineElement(el: JsonElement, defaultUnit: WeightUnit): ParsedRoutine? =
            (el as? JsonObject)?.let { parseRoutineObject(it, defaultUnit) }

        private fun parseRoutineObject(obj: JsonObject, defaultUnit: WeightUnit): ParsedRoutine? {
            val name = obj.str("name") ?: obj.str("title") ?: obj.str("routineName") ?: return null
            if (name.isBlank()) return null
            val unit = parseUnit(obj.str("unit")) ?: defaultUnit
            val notes = obj.str("notes") ?: obj.str("note") ?: obj.str("description") ?: ""
            val id = obj.str("id")
            val rawExercises = (obj["exercises"] as? JsonArray) ?: (obj["items"] as? JsonArray) ?: JsonArray(emptyList())
            val exercises = rawExercises.mapNotNull { (it as? JsonObject)?.let { exObj -> parseExercise(exObj, unit) } }
            return ParsedRoutine(id = id, name = name, notes = notes, exercises = exercises)
        }

        private fun parseExercise(obj: JsonObject, routineUnit: WeightUnit): ParsedExercise? {
            val exId = obj.str("exerciseId")
            val exName = obj.str("exerciseName") ?: obj.str("name") ?: obj.str("exercise")
                ?: exId ?: return null
            val unit = parseUnit(obj.str("unit")) ?: routineUnit
            val notes = obj.str("notes") ?: obj.str("note") ?: ""
            val rest = obj.int("restSeconds") ?: obj.int("rest") ?: obj.int("restSec")

            // 1) IronLog encoded setPlan string
            val setPlanRaw = obj.str("setPlan")
            val planFromString = setPlanRaw?.let { SetPlan.decode(it) }?.map {
                ParsedSet(it.type, it.weightKg ?: 0.0, it.reps ?: 0, it.oneRmPercent, it.referenceOneRmKg, it.percentBase)
            }.orEmpty()

            // 2) Explicit "sets" array
            val setsEl = obj["sets"]
            val parsedSets = when {
                planFromString.isNotEmpty() -> planFromString
                setsEl is JsonArray -> setsEl.mapNotNull { (it as? JsonObject)?.let { sObj -> parseSet(sObj, unit) } }
                else -> emptyList()
            }

            val explicitTargetSets = obj.int("targetSets")
                ?: (setsEl as? JsonPrimitive)?.intOrNull
                ?: obj.int("setsCount")
            val workingCount = parsedSets.count { it.type != SetType.WARMUP }
            val targetSets = (explicitTargetSets ?: if (workingCount > 0) workingCount else parsedSets.size).coerceAtLeast(1)

            val (parsedMin, parsedMax) = parseRepRange(obj["reps"])
            val repsMin = obj.int("repsMin") ?: parsedMin ?: parsedSets.filter { it.type != SetType.WARMUP && it.reps > 0 }.minOfOrNull { it.reps } ?: 8
            val repsMax = obj.int("repsMax") ?: parsedMax ?: parsedSets.filter { it.type != SetType.WARMUP && it.reps > 0 }.maxOfOrNull { it.reps } ?: repsMin

            return ParsedExercise(
                exerciseId = exId,
                exerciseName = exName,
                targetSets = targetSets,
                repsMin = repsMin,
                repsMax = repsMax.coerceAtLeast(repsMin),
                restSeconds = rest,
                notes = notes,
                plannedSets = parsedSets,
                supersetLabel = supersetLabel(obj),
            )
        }

        /** "supersetId" (what an IronLog export writes), "superset" or "supersetGroup": a label, or a number. true/false/empty mean none. */
        private fun supersetLabel(obj: JsonObject): String? {
            for (key in listOf("supersetId", "superset", "supersetGroup")) {
                val p = obj[key] as? JsonPrimitive ?: continue
                if (p.booleanOrNull != null) continue
                val text = p.content.trim()
                if (text.isNotEmpty() && !text.equals("null", ignoreCase = true)) return text
            }
            return null
        }

        private fun parseSet(obj: JsonObject, fallbackUnit: WeightUnit): ParsedSet {
            val type = parseSetType(obj.str("type") ?: obj.str("setType") ?: obj.str("kind"))
            val unit = parseUnit(obj.str("unit")) ?: fallbackUnit
            val pctTm = (obj.double("percentTM") ?: obj.double("tmPercent"))?.takeIf { it > 0.0 }
            val pctWork = (obj.double("percentTrainingWeight") ?: obj.double("trainingWeightPercent") ?: obj.double("workingWeightPercent"))?.takeIf { it > 0.0 }
            val pctOneRm = (obj.double("oneRmPercent") ?: obj.double("percent1RM") ?: obj.double("percent"))?.takeIf { it > 0.0 }
            val pct = pctTm ?: pctWork ?: pctOneRm
            val percentBase = when {
                pctTm != null -> PercentBase.TRAINING_MAX
                pctWork != null -> PercentBase.WORKING_WEIGHT
                else -> obj.str("percentBase")?.let(PercentBase::fromCode)
                    ?: obj.str("base")?.let(PercentBase::fromCode)
                    ?: PercentBase.ONE_RM
            }
            val refOneRmKg = (
                obj.double("referenceOneRmKg")
                    ?: obj.double("oneRmKg")
                    ?: (
                        obj.double("oneRm")
                            ?: obj.double("trainingMax")
                            ?: obj.double("trainingWeight")
                        )?.let { unit.toKg(it) }
                )?.takeIf { it > 0.0 }
            val weightKg = obj.double("weightKg")
                ?: obj.double("weightLb")?.let { WeightUnit.LB.toKg(it) }
                ?: obj.double("weight")?.let { unit.toKg(it) }
                ?: 0.0
            val reps = obj.int("reps") ?: parseRepRange(obj["reps"]).first ?: 0
            return ParsedSet(type = type, weightKg = weightKg, reps = reps, oneRmPercent = pct, referenceOneRmKg = refOneRmKg, percentBase = percentBase)
        }

        private fun parseSetType(raw: String?): SetType = when (raw?.trim()?.uppercase()) {
            null, "", "NORMAL", "WORKING", "N", "REGULAR" -> SetType.NORMAL
            "WARMUP", "WARM_UP", "WARM UP", "W" -> SetType.WARMUP
            "DROP", "DROPSET", "DROP_SET", "DROP SET", "D" -> SetType.DROP
            "FAILURE", "FAIL", "AMRAP", "F", "TO_FAILURE" -> SetType.FAILURE
            else -> SetType.NORMAL
        }

        private fun parseRepRange(el: JsonElement?): Pair<Int?, Int?> {
            val prim = el as? JsonPrimitive ?: return null to null
            prim.intOrNull?.let { return it to it }
            val text = prim.content.trim()
            val nums = Regex("\\d+").findAll(text).mapNotNull { it.value.toIntOrNull() }.toList()
            return when {
                nums.isEmpty() -> null to null
                nums.size == 1 -> nums[0] to nums[0]
                else -> nums[0] to nums[1].coerceAtLeast(nums[0])
            }
        }

        private fun parseUnit(raw: String?): WeightUnit? = when (raw?.trim()?.lowercase()) {
            "kg", "kgs", "kilogram", "kilograms" -> WeightUnit.KG
            "lb", "lbs", "pound", "pounds" -> WeightUnit.LB
            else -> null
        }

        private fun inferEquipment(name: String): Equipment {
            val lower = name.lowercase()
            return when {
                "barbell" in lower || "bb " in lower -> Equipment.BARBELL
                "dumbbell" in lower || "db " in lower -> Equipment.DUMBBELL
                "kettlebell" in lower -> Equipment.KETTLEBELL
                "cable" in lower -> Equipment.CABLE
                "machine" in lower || "smith" in lower -> Equipment.MACHINE
                "band" in lower -> Equipment.BAND
                "bodyweight" in lower -> Equipment.BODYWEIGHT
                else -> Equipment.OTHER
            }
        }

        private fun deterministicId(key: String): String =
            UUID.nameUUIDFromBytes(key.toByteArray(Charsets.UTF_8)).toString()

        private fun JsonObject.str(key: String): String? =
            (this[key] as? JsonPrimitive)?.takeIf { it.isString || it.booleanOrNull != null || it.doubleOrNull != null }?.content

        private fun JsonObject.int(key: String): Int? {
            val prim = this[key] as? JsonPrimitive ?: return null
            return prim.intOrNull ?: prim.doubleOrNull?.toInt()
        }

        private fun JsonObject.double(key: String): Double? =
            (this[key] as? JsonPrimitive)?.doubleOrNull
    }
}
