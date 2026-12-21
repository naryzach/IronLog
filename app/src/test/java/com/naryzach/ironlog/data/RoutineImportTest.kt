package com.naryzach.ironlog.data

import com.naryzach.ironlog.data.io.ImportException
import com.naryzach.ironlog.data.io.RoutineImporter
import com.naryzach.ironlog.domain.PercentBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutineImportTest {

    @Test
    fun parsesMarkdownFencedClaudeJsonWithUnitsAndSetTypes() {
        val raw = """
            ```json
            {
              "unit": "lb",
              "routines": [
                {
                  "name": "Push Day",
                  "notes": "From Strong screenshot",
                  "exercises": [
                    {
                      "name": "Bench Press (Barbell)",
                      "restSeconds": 150,
                      "sets": [
                        { "type": "WARMUP", "weight": 95, "reps": 8 },
                        { "type": "NORMAL", "weight": 185, "reps": 5 },
                        { "type": "DROP", "weight": 135, "reps": 10 },
                        { "type": "FAILURE", "weight": 115, "reps": 12 }
                      ]
                    },
                    {
                      "name": "Lateral Raise (Dumbbell)",
                      "sets": 3,
                      "reps": "12-15",
                      "restSeconds": 60
                    }
                  ]
                }
              ]
            }
            ```
        """.trimIndent()

        val routines = RoutineImporter.parse(raw, WeightUnit.KG)
        assertEquals(1, routines.size)
        val push = routines.single()
        assertEquals("Push Day", push.name)
        assertEquals("From Strong screenshot", push.notes)
        assertEquals(2, push.exercises.size)

        val bench = push.exercises[0]
        assertEquals("Bench Press (Barbell)", bench.exerciseName)
        assertEquals(150, bench.restSeconds)
        assertEquals(3, bench.targetSets) // 3 non-warmup sets
        assertEquals(4, bench.plannedSets.size)
        assertEquals(SetType.WARMUP, bench.plannedSets[0].type)
        assertEquals(WeightUnit.LB.toKg(95.0), bench.plannedSets[0].weightKg, 1e-6)
        assertEquals(SetType.DROP, bench.plannedSets[2].type)
        assertEquals(SetType.FAILURE, bench.plannedSets[3].type)

        val raises = push.exercises[1]
        assertEquals(3, raises.targetSets)
        assertEquals(12, raises.repsMin)
        assertEquals(15, raises.repsMax)
        assertTrue(raises.plannedSets.isEmpty())
    }

    @Test
    fun parsesTopLevelArrayAndSingleRoutineObject() {
        val arrayJson = """
            [
              { "name": "Day A", "exercises": [{ "exercise": "Squat", "sets": 3, "reps": 5 }] },
              { "name": "Day B", "exercises": [{ "exercise": "Deadlift", "sets": 1, "reps": 5 }] }
            ]
        """.trimIndent()
        val fromArray = RoutineImporter.parse(arrayJson, WeightUnit.KG)
        assertEquals(listOf("Day A", "Day B"), fromArray.map { it.name })

        val singleObj = """{ "title": "Arms", "items": [{ "name": "Barbell Curl", "sets": 4, "repsMin": 8, "repsMax": 12 }] }"""
        val fromObj = RoutineImporter.parse(singleObj, WeightUnit.LB)
        assertEquals(1, fromObj.size)
        assertEquals("Arms", fromObj[0].name)
        assertEquals(8, fromObj[0].exercises[0].repsMin)
        assertEquals(12, fromObj[0].exercises[0].repsMax)
    }

    @Test(expected = ImportException::class)
    fun rejectsInvalidJsonCleanly() {
        RoutineImporter.parse("not json at all", WeightUnit.KG)
    }

    @Test
    fun readsSupersetLabelsFromAnyOfTheKeys() {
        val raw = """
            { "name": "Abs", "exercises": [
              { "name": "V Up", "sets": 1, "reps": 15, "supersetId": "ss-1" },
              { "name": "Crunch", "sets": 1, "reps": 25, "superset": 1 },
              { "name": "Plank", "sets": 1, "reps": 1, "supersetGroup": "A" },
              { "name": "Stretching", "sets": 1, "reps": 1, "superset": false },
              { "name": "Row Boats", "sets": 1, "reps": 19, "supersetId": "" },
              { "name": "Flutter Kicks", "sets": 2, "reps": 30 }
            ] }
        """.trimIndent()
        val labels = RoutineImporter.parse(raw, WeightUnit.KG).single().exercises.map { it.supersetLabel }
        assertEquals(listOf("ss-1", "1", "A", null, null, null), labels)
    }

    @Test
    fun anIronLogExportItemKeepsItsSupersetId() {
        val item = com.naryzach.ironlog.data.io.ExportRoutineItem("push_up", "Push-Up", 0, 1, 20, 20, null, "", null, "s1")
        val text = com.naryzach.ironlog.data.io.ExportJson.encodeToString(com.naryzach.ironlog.data.io.ExportRoutineItem.serializer(), item)
        val back = com.naryzach.ironlog.data.io.ExportJson.decodeFromString(com.naryzach.ironlog.data.io.ExportRoutineItem.serializer(), text)
        assertEquals("s1", back.supersetId)
        // a file from before supersets existed has no such key and still loads
        val old = com.naryzach.ironlog.data.io.ExportJson.decodeFromString(
            com.naryzach.ironlog.data.io.ExportRoutineItem.serializer(), """{"exerciseId":"push_up","targetSets":3}""",
        )
        assertEquals(null, old.supersetId)
    }

    @Test
    fun parsesPercentOfOneRmSetsInJson() {
        val raw = """
            {
              "unit": "lb",
              "name": "Heavy Day",
              "exercises": [
                {
                  "name": "Barbell Back Squat",
                  "sets": [
                    { "type": "WARMUP", "percent1RM": 50, "reps": 5 },
                    { "type": "NORMAL", "percent1RM": 82.5, "oneRm": 300, "reps": 3 },
                    { "type": "NORMAL", "percentTM": 85, "reps": 5 },
                    { "type": "WARMUP", "percentTrainingWeight": 60, "reps": 5 }
                  ]
                }
              ]
            }
        """.trimIndent()
        val parsed = RoutineImporter.parse(raw, WeightUnit.KG).single().exercises.single().plannedSets
        assertEquals(4, parsed.size)
        assertEquals(50.0, parsed[0].oneRmPercent!!, 1e-6)
        assertEquals(PercentBase.ONE_RM, parsed[0].percentBase)
        assertEquals(82.5, parsed[1].oneRmPercent!!, 1e-6)
        assertEquals(WeightUnit.LB.toKg(300.0), parsed[1].referenceOneRmKg!!, 1e-6)
        assertEquals(85.0, parsed[2].oneRmPercent!!, 1e-6)
        assertEquals(PercentBase.TRAINING_MAX, parsed[2].percentBase)
        assertEquals(60.0, parsed[3].oneRmPercent!!, 1e-6)
        assertEquals(PercentBase.WORKING_WEIGHT, parsed[3].percentBase)
    }
}
