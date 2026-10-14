package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.SetRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset

class AnalyticsTest {
    private val zone = ZoneOffset.UTC
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private var n = 0
    private fun rec(workout: String, exercise: String, date: Long, kg: Double, reps: Int, type: SetType = SetType.NORMAL) =
        SetRecord("s${n++}", workout, exercise, date, kg, reps, 0, type)

    @Test fun epleyAndLimits() {
        assertEquals(100.0, OneRepMax.epley(100.0, 1), 1e-9)
        assertEquals(116.6667, OneRepMax.epley(100.0, 5), 1e-3)
        assertNull(OneRepMax.estimate(100.0, 20))
        assertNull(OneRepMax.estimate(0.0, 5))
        assertEquals(100.0, OneRepMax.weightForReps(OneRepMax.epley(100.0, 5), 5), 1e-9)
    }

    @Test fun overviewCountsWorkoutsVolumeAndIgnoresWarmups() {
        val now = day(2026, 10, 14) // a Wednesday
        val records = listOf(
            rec("w1", "bench", day(2026, 10, 12), 100.0, 5),
            rec("w1", "bench", day(2026, 10, 12), 60.0, 10, SetType.WARMUP),
            rec("w2", "bench", day(2026, 10, 5), 90.0, 5),
        )
        val o = Analytics.overview(records, now, zone, DayOfWeek.MONDAY)
        assertEquals(2, o.totalWorkouts)
        assertEquals(2, o.totalSets)
        assertEquals(100.0 * 5 + 90.0 * 5, o.totalVolumeKg, 1e-9)
        assertEquals(12, o.weeks.size)
        assertEquals(1, o.weeks.last().workouts)
        assertEquals(500.0, o.weeks.last().volumeKg, 1e-9)
        assertEquals(2, o.currentStreakWeeks)
    }

    @Test fun streakSurvivesAnEmptyCurrentWeekButNotAGap() {
        val monday = day(2026, 10, 12)
        val records = listOf(
            rec("a", "x", day(2026, 10, 7), 50.0, 5),  // last week
            rec("b", "x", day(2026, 9, 30), 50.0, 5),  // week before
            rec("c", "x", day(2026, 9, 9), 50.0, 5),   // gap
        )
        val o = Analytics.overview(records, monday, zone, DayOfWeek.MONDAY)
        assertEquals(2, o.currentStreakWeeks)
        assertEquals(2, o.longestStreakWeeks)
    }

    @Test fun personalRecordsSkipTheFirstSessionAndReportImprovements() {
        val records = listOf(
            rec("w1", "squat", day(2026, 1, 1), 100.0, 5),
            rec("w2", "squat", day(2026, 1, 8), 100.0, 5),   // no change -> not a PR
            rec("w3", "squat", day(2026, 1, 15), 105.0, 5),  // PR
            rec("w4", "squat", day(2026, 1, 22), 90.0, 8),   // e1RM 114 > 122.5? no: 105x5=122.5 vs 90x8=114 -> not PR
        )
        val events = Analytics.personalRecordEvents(records, zone)
        assertEquals(1, events.size)
        assertEquals(105.0, events[0].weightKg, 1e-9)
        assertTrue(events[0].weightPr && events[0].e1rmPr)
    }

    @Test fun muscleSetsWeightsPrimaryAndSecondary() {
        val bench = ExerciseEntity("bench", "Bench", Equipment.BARBELL, primaryMuscles = listOf(Muscle.CHEST), secondaryMuscles = listOf(Muscle.TRICEPS))
        val now = day(2026, 10, 14)
        val records = listOf(
            rec("w", "bench", day(2026, 10, 13), 80.0, 5), rec("w", "bench", day(2026, 10, 13), 80.0, 5),
            rec("w", "bench", day(2026, 10, 13), 40.0, 10, SetType.WARMUP),
            rec("old", "bench", day(2026, 8, 1), 80.0, 5),
        )
        val m = Analytics.muscleSets(records, mapOf("bench" to bench), now, 7, zone)
        assertEquals(2.0, m[Muscle.CHEST]!!, 1e-9)
        assertEquals(1.0, m[Muscle.TRICEPS]!!, 1e-9)
        assertNull(m[Muscle.BICEPS])
    }

    @Test fun exerciseStatsBuildSessionsAndRepRecords() {
        val records = listOf(
            rec("w1", "dl", day(2026, 3, 1), 140.0, 5), rec("w1", "dl", day(2026, 3, 1), 160.0, 3),
            rec("w2", "dl", day(2026, 3, 8), 170.0, 3),
        )
        val s = Analytics.exerciseStats(records, "dl", zone)
        assertEquals(2, s.sessions.size)
        assertEquals(170.0, s.heaviestKg, 1e-9)
        assertEquals(170.0, s.repRecords.first { it.reps == 3 }.weightKg, 1e-9)
        assertNotNull(s.bestE1rmKg)
        assertEquals(140.0 * 5 + 160.0 * 3, s.sessions[0].volumeKg, 1e-9)
    }
}
