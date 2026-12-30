package com.naryzach.ironlog.notify

import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseFull
import com.naryzach.ironlog.data.db.WorkoutFull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StaleWorkoutReminderTest {
    @Test fun `formatIdle formats minutes and hours cleanly`() {
        assertEquals("1 min", StaleWorkoutReminder.formatIdle(0L))
        assertEquals("30 min", StaleWorkoutReminder.formatIdle(30 * 60_000L))
        assertEquals("1 hour", StaleWorkoutReminder.formatIdle(60 * 60_000L))
        assertEquals("1h 30m", StaleWorkoutReminder.formatIdle(90 * 60_000L))
        assertEquals("2 hours", StaleWorkoutReminder.formatIdle(120 * 60_000L))
    }

    @Test fun `a set timer only counts as activity until it has run for the reminder time`() {
        val hour = 60 * 60_000L
        assertNull(StaleWorkoutReminder.timerGraceMs(null, hour))
        assertEquals(50 * 60_000L, StaleWorkoutReminder.timerGraceMs(10 * 60_000L, hour))
        // forgotten: it has run as long as the reminder time, or longer, or is all but there
        assertNull(StaleWorkoutReminder.timerGraceMs(hour, hour))
        assertNull(StaleWorkoutReminder.timerGraceMs(3 * hour, hour))
        assertNull(StaleWorkoutReminder.timerGraceMs(hour - 2_000L, hour))
    }

    @Test fun `baselineActivityTime picks latest of startedAt and completedAt`() {
        val w = WorkoutFull(
            workout = WorkoutEntity(id = "w1", name = "Push", startedAt = 1_000L),
            entries = listOf(
                WorkoutExerciseFull(
                    entry = WorkoutExerciseEntity(id = "e1", workoutId = "w1", exerciseId = "bench", position = 0),
                    sets = listOf(
                        SetEntity(id = "s1", workoutExerciseId = "e1", position = 0, completed = true, completedAt = 5_000L),
                        SetEntity(id = "s2", workoutExerciseId = "e1", position = 1, completed = false, completedAt = null),
                    ),
                ),
            ),
        )
        assertEquals(5_000L, StaleWorkoutReminder.baselineActivityTime(w))
    }

    @Test fun `workoutSignature changes when sets are edited or completed`() {
        val base = WorkoutFull(
            workout = WorkoutEntity(id = "w1", name = "Push", startedAt = 1_000L),
            entries = listOf(
                WorkoutExerciseFull(
                    entry = WorkoutExerciseEntity(id = "e1", workoutId = "w1", exerciseId = "bench", position = 0),
                    sets = listOf(SetEntity(id = "s1", workoutExerciseId = "e1", position = 0, weightKg = 60.0, reps = 5)),
                ),
            ),
        )
        val edited = base.copy(
            entries = listOf(
                base.entries.first().copy(
                    sets = listOf(base.entries.first().sets.first().copy(weightKg = 65.0)),
                ),
            ),
        )
        assertEquals(StaleWorkoutReminder.workoutSignature(base), StaleWorkoutReminder.workoutSignature(base.copy()))
        assertNotEquals(StaleWorkoutReminder.workoutSignature(base), StaleWorkoutReminder.workoutSignature(edited))
    }
}
