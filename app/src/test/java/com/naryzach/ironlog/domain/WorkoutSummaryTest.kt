package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseFull
import com.naryzach.ironlog.data.db.WorkoutFull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class WorkoutSummaryTest {
    private val bench = ExerciseEntity(
        "bench", "Bench Press", Equipment.BARBELL,
        primaryMuscles = listOf(Muscle.CHEST), secondaryMuscles = listOf(Muscle.TRICEPS),
    )
    private val curl = ExerciseEntity("curl", "Curl", Equipment.DUMBBELL, primaryMuscles = listOf(Muscle.BICEPS))

    private fun set(id: String, pos: Int, kg: Double, reps: Int, done: Boolean = true, type: SetType = SetType.NORMAL) =
        SetEntity(id, "e1", pos, weightKg = kg, reps = reps, type = type, completed = done)

    private fun workout(vararg entries: WorkoutExerciseFull) = WorkoutFull(
        WorkoutEntity("w1", "Push", startedAt = 1_000, finishedAt = 1_000 + 3_600_000),
        entries.toList(),
    )

    private fun entry(id: String, exerciseId: String, pos: Int, vararg sets: SetEntity) =
        WorkoutExerciseFull(WorkoutExerciseEntity(id, "w1", exerciseId, pos), sets.toList())

    @Test fun `headline numbers count done sets and leave warm-ups out of volume`() {
        val w = workout(
            entry(
                "e1", "bench", 0,
                set("a", 0, 40.0, 10, type = SetType.WARMUP),
                set("b", 1, 100.0, 5),
                set("c", 2, 100.0, 8),
                set("d", 3, 120.0, 3, done = false),
            ),
        )
        val s = WorkoutSummary.of(w, mapOf("bench" to bench), emptyMap())
        assertEquals(3_600_000L, s.durationMs)
        assertEquals(3, s.sets)
        assertEquals(1, s.warmupSets)
        assertEquals(13, s.reps)
        assertEquals(1300.0, s.volumeKg, 1e-9)
        assertEquals(1, s.exercises.size)
        assertEquals(listOf("a", "b", "c"), s.exercises[0].sets.map { it.id })
    }

    @Test fun `best set is the strongest by estimated one rep max`() {
        // 100 x 8 (est 126.7) beats 100 x 5 (116.7) and a heavier but incomplete 120 x 3
        val w = workout(entry("e1", "bench", 0, set("b", 1, 100.0, 5), set("c", 2, 100.0, 8), set("d", 3, 120.0, 3, done = false)))
        assertEquals("c", WorkoutSummary.of(w, mapOf("bench" to bench), emptyMap()).exercises[0].best?.id)
    }

    @Test fun `a record is attached to the set that earned it`() {
        val w = workout(entry("e1", "bench", 0, set("b", 1, 100.0, 5), set("c", 2, 105.0, 3)))
        val pr = PrEvent("bench", LocalDate.of(2026, 10, 5), 105.0, 3, null, weightPr = true, e1rmPr = false, workoutId = "w1")
        val s = WorkoutSummary.of(w, mapOf("bench" to bench), mapOf("bench" to pr))
        assertEquals(1, s.records)
        assertEquals("c", s.exercises[0].recordSetId)
    }

    @Test fun `muscle load is hard sets, half for assisting muscles, and ignores warm-ups`() {
        val w = workout(
            entry("e1", "bench", 0, set("a", 0, 40.0, 10, type = SetType.WARMUP), set("b", 1, 100.0, 5), set("c", 2, 100.0, 5)),
            entry("e2", "curl", 1, set("x", 0, 15.0, 10)),
        )
        val load = WorkoutSummary.of(w, mapOf("bench" to bench, "curl" to curl), emptyMap()).muscleLoad
        assertEquals(2.0, load.getValue(Muscle.CHEST), 1e-9)
        assertEquals(1.0, load.getValue(Muscle.TRICEPS), 1e-9)
        assertEquals(1.0, load.getValue(Muscle.BICEPS), 1e-9)
        assertNull(load[Muscle.QUADS])
    }

    @Test fun `an exercise with nothing done has no sets and no best`() {
        val w = workout(entry("e1", "bench", 0, set("d", 0, 120.0, 3, done = false)))
        val ex = WorkoutSummary.of(w, mapOf("bench" to bench), emptyMap()).exercises[0]
        assertEquals(emptyList<SetEntity>(), ex.sets)
        assertNull(ex.best)
        assertNull(ex.recordSetId)
    }
}
