package com.naryzach.ironlog.data

import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseEntity
import com.naryzach.ironlog.data.io.ExportJson
import com.naryzach.ironlog.data.io.ExportWorkoutExercise
import com.naryzach.ironlog.data.io.toEntity
import com.naryzach.ironlog.data.io.toExport
import org.junit.Assert.assertEquals
import org.junit.Test

class ExportMappingTest {
    // every column set to something other than its default, so a dropped one shows up
    private val entry = WorkoutExerciseEntity(
        id = "e1", workoutId = "w1", exerciseId = "barbell_back_squat", position = 2, notes = "belt on", restSeconds = 210,
        supersetId = "s1", trainingMaxKg = 140.0, defaultTrainingMaxKg = 137.5,
    )
    private val set = SetEntity(
        id = "x1", workoutExerciseId = "e1", position = 1, weightKg = 119.0, reps = 3, durationSec = 4, rpe = 8.5,
        type = SetType.FAILURE, completed = true, completedAt = 5_000L,
        isTrainingWeight = true, trainingWeightPercent = 90.0, trainingMaxPercent = 85.0,
    )

    @Test fun aLoggedExerciseSurvivesTheExportFile() {
        val text = ExportJson.encodeToString(ExportWorkoutExercise.serializer(), entry.toExport("Back Squat", listOf(set)))
        val back = ExportJson.decodeFromString(ExportWorkoutExercise.serializer(), text)
        assertEquals(entry, back.toEntity("w1", back.exerciseId))
        assertEquals(listOf(set), back.sets.map { it.toEntity(back.id) })
    }

    @Test fun olderFilesWithoutTheTrainingMaxFieldsStillLoad() {
        val old = """{"id":"e1","exerciseId":"a","sets":[{"id":"x1","weightKg":100.0,"reps":5}]}"""
        val back = ExportJson.decodeFromString(ExportWorkoutExercise.serializer(), old)
        assertEquals(null, back.toEntity("w1", "a").trainingMaxKg)
        assertEquals(false, back.sets.single().toEntity("e1").isTrainingWeight)
    }
}
