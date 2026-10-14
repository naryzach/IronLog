package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseFull
import com.naryzach.ironlog.data.db.WorkoutFull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ExerciseSessionsTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 10, 12)

    private fun millis(date: LocalDate) = date.atTime(18, 0).toInstant(zone).toEpochMilli()

    private fun set(i: Int, kg: Double, reps: Int, done: Boolean = true, type: SetType = SetType.NORMAL, rpe: Double? = null) =
        SetEntity("s$i-$kg-$reps", "e", i, kg, reps, rpe = rpe, type = type, completed = done)

    private fun workout(id: String, name: String, date: LocalDate, vararg entries: Triple<String, String, List<SetEntity>>) = WorkoutFull(
        WorkoutEntity(id, name, millis(date), millis(date) + 3_600_000),
        entries.mapIndexed { i, (exercise, note, sets) -> WorkoutExerciseFull(WorkoutExerciseEntity("$id-$i", id, exercise, i, notes = note), sets) },
    )

    private val workouts = listOf(
        workout("w1", "Push", LocalDate.of(2026, 10, 7), Triple("bench", "felt strong", listOf(set(0, 60.0, 10, type = SetType.WARMUP), set(1, 100.0, 5, rpe = 8.0), set(2, 100.0, 20)))),
        workout("w2", "Chest day", LocalDate.of(2026, 4, 1), Triple("bench", "", listOf(set(0, 90.0, 8))), Triple("fly", "", listOf(set(0, 20.0, 12)))),
        workout("w3", "Legs", LocalDate.of(2026, 10, 9), Triple("squat", "", listOf(set(0, 140.0, 5)))),
        workout("w4", "Push", LocalDate.of(2025, 1, 5), Triple("bench", "", listOf(set(0, 80.0, 5, done = false)))),
    )

    @Test fun `sessions list the workout, newest first, with only the sets that were done`() {
        val s = ExerciseSessions.of(workouts, "bench", today = today, zone = zone)
        assertEquals(listOf("w1", "w2"), s.map { it.workoutId }) // w4 has no completed bench set
        assertEquals("Push", s[0].workoutName)
        assertEquals(LocalDate.of(2026, 10, 7), s[0].date)
        assertEquals(3, s[0].sets.size)
        assertEquals("felt strong", s[0].note)
    }

    @Test fun `each set carries its estimated one rep max`() {
        val sets = ExerciseSessions.of(workouts, "bench", today = today, zone = zone)[0].sets
        assertNull("warm-ups have no estimate", sets[0].e1rmKg)
        assertEquals(100.0 * (1 + 5 / 30.0), sets[1].e1rmKg!!, 1e-9)
        assertNull("too many reps to trust", sets[2].e1rmKg)
        assertEquals(8.0, sets[1].set.rpe!!, 0.0)
    }

    @Test fun `volume skips warm-ups and the best estimate is the session's highest`() {
        val s = ExerciseSessions.of(workouts, "bench", today = today, zone = zone)[0]
        assertEquals(100.0 * 5 + 100.0 * 20, s.volumeKg, 1e-9)
        assertEquals(100.0 * (1 + 5 / 30.0), s.bestE1rmKg!!, 1e-9)
    }

    @Test fun `a timeframe narrows the sessions`() {
        val lastMonth = Timeframe(TimeframePreset.DAYS_30)
        assertEquals(listOf("w1"), ExerciseSessions.of(workouts, "bench", lastMonth, today, zone).map { it.workoutId })
        val april = Timeframe(TimeframePreset.CUSTOM, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30))
        assertEquals(listOf("w2"), ExerciseSessions.of(workouts, "bench", april, today, zone).map { it.workoutId })
    }

    @Test fun `an exercise never done gives nothing`() {
        assertTrue(ExerciseSessions.of(workouts, "deadlift", today = today, zone = zone).isEmpty())
    }
}
