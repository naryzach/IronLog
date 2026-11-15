package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.settings.VolumeSortOrder
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.SetRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset

class VolumeLandmarksTest {
    private val zone = ZoneOffset.UTC
    private fun ts(y: Int, m: Int, d: Int) =
        LocalDate.of(y, m, d).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test
    fun allMusclesHaveStrictlyOrderedLandmarks() {
        for (m in Muscle.entries) {
            val lm = VolumeLandmarks.of(m)
            assertTrue("$m MEV < MAV low", lm.mev < lm.mavLow)
            assertTrue("$m MAV low < MAV high", lm.mavLow < lm.mavHigh)
            assertTrue("$m MAV high < MRV", lm.mavHigh < lm.mrv)
        }
    }

    @Test
    fun zoneClassificationTransitionsAtExactBoundaries() {
        val chest = VolumeLandmarks.of(Muscle.CHEST) // 8, 12..20, 22
        assertEquals(VolumeZone.BELOW_MEV, VolumeLandmarks.zoneFor(7.5, chest))
        assertEquals(VolumeZone.MEV_TO_MAV, VolumeLandmarks.zoneFor(8.0, chest))
        assertEquals(VolumeZone.MEV_TO_MAV, VolumeLandmarks.zoneFor(11.5, chest))
        assertEquals(VolumeZone.MAV_OPTIMAL, VolumeLandmarks.zoneFor(12.0, chest))
        assertEquals(VolumeZone.MAV_OPTIMAL, VolumeLandmarks.zoneFor(20.0, chest))
        assertEquals(VolumeZone.HIGH_MAV, VolumeLandmarks.zoneFor(20.5, chest))
        assertEquals(VolumeZone.HIGH_MAV, VolumeLandmarks.zoneFor(22.0, chest))
        assertEquals(VolumeZone.OVER_MRV, VolumeLandmarks.zoneFor(22.5, chest))
    }

    @Test
    fun directOnlyExcludesSecondaryMusclesWhileHalfIncludesThemAtPointFive() {
        val bench = ExerciseEntity(
            "bench", "Bench", Equipment.BARBELL,
            primaryMuscles = listOf(Muscle.CHEST),
            secondaryMuscles = listOf(Muscle.TRICEPS, Muscle.FRONT_DELTS),
        )
        val now = ts(2026, 10, 14) // Wednesday
        val records = listOf(
            SetRecord("s1", "w1", "bench", ts(2026, 10, 12), 100.0, 5, 0, SetType.NORMAL), // Monday
            SetRecord("s2", "w1", "bench", ts(2026, 10, 12), 100.0, 5, 0, SetType.NORMAL),
            SetRecord("s3", "w1", "bench", ts(2026, 10, 12), 60.0, 8, 0, SetType.WARMUP), // excluded
            SetRecord("s4", "w0", "bench", ts(2026, 10, 10), 100.0, 5, 0, SetType.NORMAL), // Saturday (prior week)
        )
        val exMap = mapOf("bench" to bench)

        val withHalf = Analytics.currentWeekMuscleSets(records, exMap, now, DayOfWeek.MONDAY, zone, secondaryWeight = 0.5)
        assertEquals(2.0, withHalf[Muscle.CHEST]!!, 1e-9)
        assertEquals(1.0, withHalf[Muscle.TRICEPS]!!, 1e-9)
        assertEquals(1.0, withHalf[Muscle.FRONT_DELTS]!!, 1e-9)

        val directOnly = Analytics.currentWeekMuscleSets(records, exMap, now, DayOfWeek.MONDAY, zone, secondaryWeight = 0.0)
        assertEquals(2.0, directOnly[Muscle.CHEST]!!, 1e-9)
        assertNull(directOnly[Muscle.TRICEPS])
        assertNull(directOnly[Muscle.FRONT_DELTS])

        val tricepsExcluded = Analytics.currentWeekMuscleSets(
            records, exMap, now, DayOfWeek.MONDAY, zone,
            secondaryWeight = 0.5,
            excludedSecondary = setOf(Muscle.TRICEPS),
        )
        assertEquals(2.0, tricepsExcluded[Muscle.CHEST]!!, 1e-9)
        assertNull(tricepsExcluded[Muscle.TRICEPS])
        assertEquals(1.0, tricepsExcluded[Muscle.FRONT_DELTS]!!, 1e-9)
    }

    @Test
    fun sortMusclesBySetsGroupAndZone() {
        val sets = mapOf(
            Muscle.CALVES to 21.0,      // OVER_MRV (> 20), LEGS, classic tier 3
            Muscle.LOWER_BACK to 9.0,   // HIGH_MAV (8..12), BACK, classic tier 2
            Muscle.CHEST to 14.0,       // MAV_OPTIMAL (12..20), CHEST, classic tier 3
            Muscle.QUADS to 8.0,        // MEV_TO_MAV (8..12), LEGS, classic tier 2
            Muscle.TRICEPS to 2.0,      // BELOW_MEV (< 6), ARMS, classic tier 1
        )

        val bySets = VolumeLandmarks.sortMuscles(sets, VolumeSortOrder.SETS, useLandmarks = true)
        assertEquals(
            listOf(Muscle.CALVES, Muscle.CHEST, Muscle.LOWER_BACK, Muscle.QUADS, Muscle.TRICEPS),
            bySets.take(5).map { it.first },
        )

        val byGroup = VolumeLandmarks.sortMuscles(sets, VolumeSortOrder.GROUP, useLandmarks = true)
        assertEquals(Muscle.entries.toList(), byGroup.map { it.first })

        val byZone = VolumeLandmarks.sortMuscles(sets, VolumeSortOrder.ZONE, useLandmarks = true)
        assertEquals(
            listOf(Muscle.CALVES, Muscle.LOWER_BACK, Muscle.CHEST, Muscle.QUADS, Muscle.TRICEPS),
            byZone.take(5).map { it.first },
        )

        // Classic mode sorting by status tier (target = 10.0)
        val classicZone = VolumeLandmarks.sortMuscles(sets, VolumeSortOrder.ZONE, useLandmarks = false, classicTarget = 10.0)
        assertEquals(
            listOf(Muscle.CALVES, Muscle.CHEST, Muscle.LOWER_BACK, Muscle.QUADS, Muscle.TRICEPS),
            classicZone.take(5).map { it.first },
        )
    }
}
